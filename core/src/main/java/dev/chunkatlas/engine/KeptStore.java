package dev.chunkatlas.engine;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

public final class KeptStore {
   public static final int CAP = 64;
   private static final long WRITE_MS = 30_000L;
   private final Path folder;
   private final int cap;
   private final Consumer<String> log;
   private final Object io = new Object();
   private final Map<Long, Integer> index = new HashMap<>();
   private final LinkedHashMap<Long, KeptChunks> cache = new LinkedHashMap<>(16, 0.75f, true);
   private final Set<Long> dirty = new HashSet<>();
   private final Set<Long> loading = new HashSet<>();
   private final Map<Long, Long> written = new HashMap<>();
   private final Set<Path> unreadable = new HashSet<>();
   private boolean indexed;
   private volatile long generation = 1L;

   public KeptStore(Path folder, int cap, Consumer<String> log) {
      this.folder = folder;
      this.cap = cap;
      this.log = log;
   }

   private static long key(int rx, int rz) {
      return (long)rx << 32 | rz & 0xFFFFFFFFL;
   }

   private Path file(int rx, int rz) {
      return this.folder.resolve("r." + rx + "." + rz + ".bin");
   }

   public void open() {
      synchronized (this.io) {
         synchronized (this) {
            if (this.indexed) {
               return;
            }
         }

         Map<Long, Integer> found = new HashMap<>();
         if (Files.isDirectory(this.folder)) {
            try (Stream<Path> files = Files.list(this.folder)) {
               for (Path f : files.filter(p -> p.getFileName().toString().endsWith(".bin")).toList()) {
                  this.scan(f, found);
               }
            } catch (IOException e) {
               this.log.accept("Could not read remembered land: " + e);
            }
         }

         synchronized (this) {
            this.index.putAll(found);
            this.indexed = true;
         }
      }
   }

   private void scan(Path f, Map<Long, Integer> found) {
      InputStream in;
      try {
         in = Files.newInputStream(f);
      } catch (IOException e) {
         this.leave(f, e);
         return;
      }

      try (in) {
         int[] h = KeptChunks.readHeader(in);
         found.put(key(h[0], h[1]), h[2]);
      } catch (IOException | RuntimeException e) {
         this.setAside(f, e);
      }
   }

   private void leave(Path f, IOException e) {
      if (this.unreadable.add(f)) {
         this.log.accept("Could not read remembered land " + f.getFileName() + ", leaving the file alone: " + e);
      }
   }

   private void setAside(Path f, Exception e) {
      try {
         Path aside = f.resolveSibling(f.getFileName() + ".broken");
         Files.move(f, aside, StandardCopyOption.REPLACE_EXISTING);
         this.log.accept("Remembered land " + f.getFileName() + " could not be read; kept as " + aside.getFileName());
      } catch (IOException moved) {
         this.log.accept("Remembered land " + f.getFileName() + " could not be read: " + e);
      }
   }

   public synchronized int count() {
      int n = 0;
      for (int c : this.index.values()) {
         n += c;
      }

      return n;
   }

   public synchronized int count(int rx, int rz) {
      return this.index.getOrDefault(key(rx, rz), 0);
   }

   public synchronized Set<Long> regions() {
      return new HashSet<>(this.index.keySet());
   }

   public long generation() {
      return this.generation;
   }

   public synchronized int heldRegions() {
      return this.cache.size();
   }

   public synchronized int heldChunks() {
      int n = 0;
      for (KeptChunks k : this.cache.values()) {
         n += k.count();
      }

      return n;
   }

   public synchronized KeptChunks cached(int rx, int rz) {
      return this.cache.get(key(rx, rz));
   }

   public int[] get(int chunkX, int chunkZ) {
      KeptChunks k = this.cached(chunkX >> 5, chunkZ >> 5);
      if (k == null) {
         this.request(chunkX >> 5, chunkZ >> 5);
         return null;
      }

      return k.get(chunkX, chunkZ);
   }

   public void request(int rx, int rz) {
      long k = key(rx, rz);
      synchronized (this) {
         if (this.cache.containsKey(k) || !this.index.containsKey(k) || !this.loading.add(k)) {
            return;
         }
      }

      Background.start(() -> {
         try {
            this.load(rx, rz);
         } finally {
            synchronized (this) {
               this.loading.remove(k);
            }
         }
      });
   }

   public KeptChunks load(int rx, int rz) {
      synchronized (this.io) {
         KeptChunks have = this.cached(rx, rz);
         if (have != null) {
            return have;
         }

         KeptChunks read = this.read(rx, rz);
         if (read == null) {
            return null;
         }

         this.hold(rx, rz, read);
         return read;
      }
   }

   private KeptChunks read(int rx, int rz) {
      Path f = this.file(rx, rz);
      byte[] data;
      try {
         data = Files.readAllBytes(f);
      } catch (java.nio.file.NoSuchFileException e) {
         this.forgetIndexed(rx, rz);
         return null;
      } catch (IOException e) {
         this.leave(f, e);
         this.forgetIndexed(rx, rz);
         return null;
      }

      KeptChunks k = new KeptChunks();
      try {
         k.readRegion(data);
      } catch (IOException | RuntimeException e) {
         this.setAside(f, e);
         this.forgetIndexed(rx, rz);
         return null;
      }

      synchronized (this) {
         this.index.put(key(rx, rz), k.count());
      }

      return k;
   }

   private synchronized void forgetIndexed(int rx, int rz) {
      this.index.remove(key(rx, rz));
      this.generation++;
   }

   private void hold(int rx, int rz, KeptChunks k) {
      synchronized (this) {
         this.cache.put(key(rx, rz), k);
         this.generation++;
      }

      while (true) {
         long out;
         synchronized (this) {
            if (this.cache.size() <= this.cap) {
               return;
            }

            out = this.cache.keySet().iterator().next();
            if (out == key(rx, rz)) {
               return;
            }
         }

         this.writeIfDirty((int)(out >> 32), (int)out);
         synchronized (this) {
            this.cache.remove(out);
            this.generation++;
         }
      }
   }

   private void writeIfDirty(int rx, int rz) {
      boolean d;
      synchronized (this) {
         d = this.dirty.contains(key(rx, rz));
      }

      if (d) {
         this.write(rx, rz);
      }
   }

   public void add(int rx, int rz, Map<Integer, int[]> chunks) {
      synchronized (this.io) {
         KeptChunks k = this.cached(rx, rz);
         if (k == null && this.count(rx, rz) > 0) {
            k = this.read(rx, rz);
         }

         if (k == null) {
            k = new KeptChunks();
         }

         for (Map.Entry<Integer, int[]> e : chunks.entrySet()) {
            int i = e.getKey();
            k.add(rx * 32 + (i & 31), rz * 32 + (i >> 5), e.getValue());
         }

         synchronized (this) {
            this.index.put(key(rx, rz), k.count());
            this.generation++;
         }

         this.write(rx, rz, k);
      }
   }

   public int remove(Collection<Long> chunks, boolean now) {
      Map<Long, KeptChunks> regions = new HashMap<>();
      int n = 0;
      synchronized (this.io) {
         for (long c : chunks) {
            int cx = (int)(c >> 32);
            int cz = (int)c;
            if (this.count(cx >> 5, cz >> 5) == 0) {
               continue;
            }

            KeptChunks k = this.load(cx >> 5, cz >> 5);
            if (k != null && k.remove(cx, cz)) {
               n++;
               regions.put(key(cx >> 5, cz >> 5), k);
            }
         }

         long at = System.currentTimeMillis();
         for (Map.Entry<Long, KeptChunks> e : regions.entrySet()) {
            long r = e.getKey();
            int rx = (int)(r >> 32);
            int rz = (int)r;
            KeptChunks k = e.getValue();
            boolean due;
            synchronized (this) {
               this.index.put(r, k.count());
               if (k.count() == 0) {
                  this.index.remove(r);
               }

               this.generation++;
               Long last = this.written.get(r);
               due = now || last == null || at - last >= WRITE_MS || k.count() == 0 || this.cache.get(r) != k;
               if (!due) {
                  this.dirty.add(r);
               }
            }

            if (due) {
               this.write(rx, rz, k);
            }
         }
      }

      return n;
   }

   public void flush(boolean all) {
      synchronized (this.io) {
         List<Long> due = new ArrayList<>();
         long at = System.currentTimeMillis();
         synchronized (this) {
            for (long r : this.dirty) {
               Long last = this.written.get(r);
               if (all || last == null || at - last >= WRITE_MS) {
                  due.add(r);
               }
            }
         }

         for (long r : due) {
            this.write((int)(r >> 32), (int)r);
         }
      }
   }

   private void write(int rx, int rz) {
      this.write(rx, rz, this.cached(rx, rz));
   }

   private void write(int rx, int rz, KeptChunks k) {
      long r = key(rx, rz);
      synchronized (this) {
         this.dirty.remove(r);
         this.written.put(r, System.currentTimeMillis());
      }

      Path f = this.file(rx, rz);
      if (this.unreadable.contains(f)) {
         return;
      }

      try {
         byte[] bytes = k == null ? null : k.regionBytes(rx, rz);
         if (bytes == null) {
            Files.deleteIfExists(f);
            synchronized (this) {
               this.cache.remove(r);
            }

            return;
         }

         Files.createDirectories(f.getParent());
         Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
         Files.write(tmp, bytes);
         Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
      } catch (IOException e) {
         this.log.accept("Could not save remembered land " + f.getFileName() + ": " + e);
      }
   }

   public void clear() {
      synchronized (this.io) {
         synchronized (this) {
            this.index.clear();
            this.cache.clear();
            this.dirty.clear();
            this.written.clear();
            this.indexed = true;
            this.generation++;
         }

         if (Files.isDirectory(this.folder)) {
            try (Stream<Path> files = Files.list(this.folder)) {
               for (Path f : files.filter(p -> p.getFileName().toString().endsWith(".bin")).toList()) {
                  Files.deleteIfExists(f);
               }
            } catch (IOException e) {
               this.log.accept("Could not forget remembered land: " + e);
            }
         }

         this.unreadable.clear();
      }
   }
}
