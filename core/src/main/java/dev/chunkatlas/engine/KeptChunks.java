package dev.chunkatlas.engine;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import java.util.zip.ZipException;

public final class KeptChunks {
   public static final int PIXELS = 256;
   private static final int MAGIC = 0x4341504B;
   private static final int VERSION = 1;
   private static final java.util.concurrent.atomic.AtomicLong NEXT = new java.util.concurrent.atomic.AtomicLong();
   private final Map<Long, Map<Integer, int[]>> regions = new HashMap<>();
   private int count;
   private volatile long generation = NEXT.incrementAndGet();

   private static long key(int rx, int rz) {
      return (long)rx << 32 | rz & 0xFFFFFFFFL;
   }

   private static int index(int chunkX, int chunkZ) {
      return (chunkZ & 31) << 5 | chunkX & 31;
   }

   public synchronized void add(int chunkX, int chunkZ, int[] pixels) {
      if (pixels.length != PIXELS) {
         throw new IllegalArgumentException("A chunk picture is 16 by 16");
      }

      if (this.regions.computeIfAbsent(key(chunkX >> 5, chunkZ >> 5), k -> new HashMap<>()).put(index(chunkX, chunkZ), pixels.clone()) == null) {
         this.count++;
      }

      this.generation = NEXT.incrementAndGet();
   }

   public synchronized int[] get(int chunkX, int chunkZ) {
      Map<Integer, int[]> r = this.regions.get(key(chunkX >> 5, chunkZ >> 5));
      return r == null ? null : r.get(index(chunkX, chunkZ));
   }

   public synchronized boolean has(int chunkX, int chunkZ) {
      return this.get(chunkX, chunkZ) != null;
   }

   public synchronized boolean remove(int chunkX, int chunkZ) {
      long k = key(chunkX >> 5, chunkZ >> 5);
      Map<Integer, int[]> r = this.regions.get(k);
      if (r == null || r.remove(index(chunkX, chunkZ)) == null) {
         return false;
      }

      if (r.isEmpty()) {
         this.regions.remove(k);
      }

      this.count--;
      this.generation = NEXT.incrementAndGet();
      return true;
   }

   public synchronized int count() {
      return this.count;
   }

   public synchronized void clear() {
      this.regions.clear();
      this.count = 0;
      this.generation = NEXT.incrementAndGet();
   }

   public synchronized Set<Long> regions() {
      return new HashSet<>(this.regions.keySet());
   }

   public synchronized long[] bits(int rx, int rz) {
      Map<Integer, int[]> r = this.regions.get(key(rx, rz));
      if (r == null) {
         return null;
      }

      long[] out = new long[ChunkSelection.WORDS];
      for (int i : r.keySet()) {
         out[i >> 6] |= 1L << (i & 63);
      }

      return out;
   }

   public long generation() {
      return this.generation;
   }

   public synchronized byte[] regionBytes(int rx, int rz) {
      Map<Integer, int[]> r = this.regions.get(key(rx, rz));
      if (r == null) {
         return null;
      }

      Map<Integer, Integer> colours = new HashMap<>();
      for (int[] px : r.values()) {
         for (int c : px) {
            colours.putIfAbsent(c, colours.size());
         }
      }

      int[] palette = new int[colours.size()];
      for (Map.Entry<Integer, Integer> e : colours.entrySet()) {
         palette[e.getValue()] = e.getKey();
      }

      int width = palette.length <= 256 ? 1 : palette.length <= 65536 ? 2 : 4;
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      try (DataOutputStream out = new DataOutputStream(new java.io.BufferedOutputStream(new DeflaterOutputStream(bytes), 65536))) {
         out.writeInt(MAGIC);
         out.writeInt(VERSION);
         out.writeInt(rx);
         out.writeInt(rz);
         out.writeInt(r.size());
         out.writeByte(width);
         if (width != 4) {
            out.writeInt(palette.length);
            for (int c : palette) {
               out.writeInt(c);
            }
         }

         for (Map.Entry<Integer, int[]> e : r.entrySet()) {
            out.writeShort(e.getKey());
            for (int c : e.getValue()) {
               switch (width) {
                  case 1 -> out.writeByte(colours.get(c));
                  case 2 -> out.writeShort(colours.get(c));
                  default -> out.writeInt(c);
               }
            }
         }
      } catch (IOException e) {
         throw new IllegalStateException(e);
      }

      return bytes.toByteArray();
   }

   public static int[] readHeader(java.io.InputStream raw) throws IOException {
      try (DataInputStream in = new DataInputStream(new InflaterInputStream(raw))) {
         if (in.readInt() != MAGIC || in.readInt() != VERSION) {
            throw new IOException("Not a kept region");
         }

         int rx = in.readInt();
         int rz = in.readInt();
         int n = in.readInt();
         if (n < 1 || n > 1024) {
            throw new IOException("Kept region has the wrong shape");
         }

         return new int[]{rx, rz, n};
      } catch (ZipException e) {
         throw new IOException(e);
      }
   }

   public void readRegion(byte[] data) throws IOException {
      int rx;
      int rz;
      Map<Integer, int[]> read = new HashMap<>();
      try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(new InflaterInputStream(new ByteArrayInputStream(data)), 65536))) {
         if (in.readInt() != MAGIC || in.readInt() != VERSION) {
            throw new IOException("Not a kept region");
         }

         rx = in.readInt();
         rz = in.readInt();
         int n = in.readInt();
         int width = in.readByte();
         if (n < 1 || n > 1024 || width != 1 && width != 2 && width != 4) {
            throw new IOException("Kept region has the wrong shape");
         }

         int[] palette = null;
         if (width != 4) {
            int size = in.readInt();
            if (size < 1 || size > (width == 1 ? 256 : 65536)) {
               throw new IOException("Kept region has the wrong colours");
            }

            palette = new int[size];
            for (int i = 0; i < size; i++) {
               palette[i] = in.readInt();
            }
         }

         for (int c = 0; c < n; c++) {
            int at = in.readUnsignedShort();
            int[] px = new int[PIXELS];
            for (int i = 0; i < PIXELS; i++) {
               if (width == 4) {
                  px[i] = in.readInt();
               } else {
                  int p = width == 1 ? in.readUnsignedByte() : in.readUnsignedShort();
                  if (p >= palette.length) {
                     throw new IOException("Kept region has a wrong colour");
                  }

                  px[i] = palette[p];
               }
            }

            if (at > 1023 || read.put(at, px) != null) {
               throw new IOException("Kept region has a wrong chunk");
            }
         }

         if (in.read() != -1) {
            throw new IOException("Kept region has extra");
         }
      } catch (ZipException e) {
         throw new IOException(e);
      }

      synchronized (this) {
         Map<Integer, int[]> old = this.regions.remove(key(rx, rz));
         this.count -= old == null ? 0 : old.size();
         this.regions.put(key(rx, rz), read);
         this.count += read.size();
         this.generation = NEXT.incrementAndGet();
      }
   }
}
