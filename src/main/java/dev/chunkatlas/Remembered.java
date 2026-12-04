package dev.chunkatlas;

import dev.chunkatlas.engine.Background;
import dev.chunkatlas.engine.ChunkEdits;
import dev.chunkatlas.engine.ChunkSelection;
import dev.chunkatlas.engine.ExploredChunks;
import dev.chunkatlas.engine.KeptChunks;
import dev.chunkatlas.engine.KeptStore;
import dev.chunkatlas.engine.RegionPictures;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.port.Events;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

public final class Remembered {
   private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Chunk Atlas");
   private static final int FLUSH_TICKS = 200;
   private static final Map<String, Remembered.Dim> DIMS = new HashMap<>();
   private static int ticks;

   private Remembered() {
   }

   public record Snapshot(String worldKey, String dimension, ExploredChunks explored, Style style, int look) {
   }

   private static final class Dim {
      final String worldKey;
      final String dimension;
      final KeptStore store;
      final Map<Long, long[]> awaiting = new HashMap<>();
      final Set<Long> removing = new HashSet<>();
      volatile boolean loaded;
      volatile boolean loading;

      Dim(String worldKey, String dimension) {
         this.worldKey = worldKey;
         this.dimension = dimension;
         this.store = new KeptStore(folder(worldKey, dimension), KeptStore.CAP, LOG::warn);
      }
   }

   static void register() {
      Events.clientTick(mc -> {
         if (++ticks >= FLUSH_TICKS) {
            ticks = 0;
            flush(false);
         }
      });
      Events.clientStopping(() -> flush(true));
      Events.left(mc -> flush(true));
   }

   private static long chunkKey(int x, int z) {
      return (long)x << 32 | z & 0xFFFFFFFFL;
   }

   private static long regionKey(int rx, int rz) {
      return chunkKey(rx, rz);
   }

   private static synchronized Remembered.Dim dim(String worldKey, String dimension) {
      return DIMS.computeIfAbsent(worldKey + "\n" + dimension, k -> new Remembered.Dim(worldKey, dimension));
   }

   public static KeptStore get(String worldKey, String dimension) {
      Remembered.Dim d = dim(worldKey, dimension);
      open(d);
      return d.store;
   }

   public static KeptStore peek(String worldKey, String dimension) {
      Remembered.Dim d = dim(worldKey, dimension);
      if (!d.loaded) {
         if (!d.loading) {
            d.loading = true;
            Background.start(() -> open(d));
         }

         return null;
      }

      return d.store;
   }

   public static KeptStore live() {
      if (!Settings.rememberExplored()) {
         return null;
      }

      String key = Explored.worldKey();
      String dim = Explored.dimension();
      return key == null || dim == null ? null : peek(key, dim);
   }

   private static void open(Remembered.Dim d) {
      d.store.open();
      d.loaded = true;
   }

   public static boolean keep(Remembered.Snapshot snap, ChunkEdits.Plan plan, ChunkEdits.Progress progress, BooleanSupplier cancelled) {
      try {
         if (!plan.dimension().equals(snap.dimension())) {
            return true;
         }

         Remembered.Dim d = dim(snap.worldKey(), snap.dimension());
         open(d);
         List<ChunkEdits.FilePlan> files = new ArrayList<>();
         List<List<Integer>> mines = new ArrayList<>();
         for (ChunkEdits.FilePlan f : plan.files()) {
            if (!f.role().equals("region")) {
               continue;
            }

            List<Integer> mine = new ArrayList<>();
            for (int i : f.indices()) {
               if (snap.explored().has(f.rx() * 32 + (i & 31), f.rz() * 32 + (i >> 5))) {
                  mine.add(i);
               }
            }

            if (!mine.isEmpty()) {
               files.add(f);
               mines.add(mine);
            }
         }

         RegionPictures regions = new RegionPictures(GameColours.get(), snap.dimension(), snap.style(), snap.look());
         for (int n = 0; n < files.size(); n++) {
            if (cancelled.getAsBoolean()) {
               return false;
            }

            progress.at(n, files.size());
            ChunkEdits.FilePlan f = files.get(n);
            int[] picture = regions.region(f.file().getParent(), f.rx(), f.rz(), cancelled);
            if (picture == null) {
               continue;
            }

            Map<Integer, int[]> pictures = new HashMap<>();
            for (int i : mines.get(n)) {
               int[] px = new int[KeptChunks.PIXELS];
               int ox = (i & 31) * 16;
               int oz = (i >> 5) * 16;
               for (int z = 0; z < 16; z++) {
                  System.arraycopy(picture, (oz + z) * 512 + ox, px, z * 16, 16);
               }

               pictures.put(i, px);
            }

            synchronized (d) {
               long[] bits = d.awaiting.computeIfAbsent(regionKey(f.rx(), f.rz()), k -> new long[ChunkSelection.WORDS]);
               for (int i : pictures.keySet()) {
                  bits[i >> 6] |= 1L << (i & 63);
               }
            }

            d.store.add(f.rx(), f.rz(), pictures);
         }

         progress.at(files.size(), files.size());
      } catch (Throwable e) {
         LOG.warn("Could not keep the explored land of an edit: {}", e.toString());
      }

      return true;
   }

   public static int reconcile(String worldKey, String dimension, int rx, int rz, long[] saved) {
      Remembered.Dim d = dim(worldKey, dimension);
      if (!d.loaded) {
         return 0;
      }

      KeptChunks region = d.store.cached(rx, rz);
      long[] mine = region == null ? null : region.bits(rx, rz);
      if (mine == null) {
         return 0;
      }

      long[] have = saved == null ? new long[ChunkSelection.WORDS] : saved;
      List<Long> gone = new ArrayList<>();
      synchronized (d) {
         long[] waiting = d.awaiting.get(regionKey(rx, rz));
         for (int i = 0; i < 1024; i++) {
            if ((mine[i >> 6] & 1L << (i & 63)) == 0L) {
               continue;
            }

            long k = chunkKey(rx * 32 + (i & 31), rz * 32 + (i >> 5));
            boolean there = (have[i >> 6] & 1L << (i & 63)) != 0L;
            boolean waits = waiting != null && (waiting[i >> 6] & 1L << (i & 63)) != 0L;
            if (!there) {
               if (waits) {
                  waiting[i >> 6] &= ~(1L << (i & 63));
               }
            } else if (!waits && !d.removing.contains(k)) {
               gone.add(k);
            }
         }

         if (waiting != null && Arrays.stream(waiting).allMatch(w -> w == 0L)) {
            d.awaiting.remove(regionKey(rx, rz));
         }

         d.removing.addAll(gone);
      }

      if (!gone.isEmpty()) {
         Background.start(() -> {
            try {
               d.store.remove(gone, false);
            } catch (RuntimeException e) {
               LOG.warn("Could not drop remembered land: {}", e.toString());
            } finally {
               synchronized (d) {
                  d.removing.removeAll(gone);
               }
            }
         });
      }

      return gone.size();
   }

   public static void flush(boolean all) {
      List<Remembered.Dim> list;
      synchronized (Remembered.class) {
         list = new ArrayList<>(DIMS.values());
      }

      for (Remembered.Dim d : list) {
         if (d.loaded) {
            d.store.flush(all);
         }
      }
   }

   public static int count(String worldKey) {
      int n = 0;
      for (String dim : dimensions(worldKey)) {
         n += get(worldKey, dim).count();
      }

      return n;
   }

   public static void forget(String worldKey) {
      for (String dim : dimensions(worldKey)) {
         Remembered.Dim d = dim(worldKey, dim);
         d.store.clear();
         d.loaded = true;
         synchronized (d) {
            d.awaiting.clear();
         }
      }
   }

   private static List<String> dimensions(String worldKey) {
      Set<String> out = new HashSet<>();
      synchronized (Remembered.class) {
         for (Remembered.Dim d : DIMS.values()) {
            if (d.worldKey.equals(worldKey)) {
               out.add(d.dimension);
            }
         }
      }

      Path world = ChunkAtlas.home().resolve("remembered").resolve(worldKey);
      if (Files.isDirectory(world)) {
         try (Stream<Path> dirs = Files.list(world)) {
            for (Path p : dirs.filter(Files::isDirectory).toList()) {
               out.add(p.getFileName().toString().replace('@', ':').replace('+', '/'));
            }
         } catch (IOException e) {
            LOG.warn("Could not list remembered land: {}", e.toString());
         }
      }

      return new ArrayList<>(out);
   }

   private static Path folder(String worldKey, String dimension) {
      return ChunkAtlas.home().resolve("remembered").resolve(worldKey).resolve(dimension.replace(':', '@').replace('/', '+'));
   }
}
