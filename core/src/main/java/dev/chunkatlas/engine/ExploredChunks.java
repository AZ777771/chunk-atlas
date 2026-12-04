package dev.chunkatlas.engine;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public final class ExploredChunks {
   public static final int VEIL_ALPHA = 0xA0;
   private static final int MAGIC = 0x43415850;
   private static final int VERSION = 1;
   private static final int REGION_OVERHEAD = 100;
   private final Map<Long, long[]> regions = new HashMap<>();
   private int count;
   private static final java.util.concurrent.atomic.AtomicLong NEXT = new java.util.concurrent.atomic.AtomicLong();
   private volatile long generation = NEXT.incrementAndGet();

   private static long key(int rx, int rz) {
      return (long)rx << 32 | rz & 0xFFFFFFFFL;
   }

   public boolean add(int chunkX, int chunkZ) {
      long[] bits = this.regions.computeIfAbsent(key(chunkX >> 5, chunkZ >> 5), k -> new long[ChunkSelection.WORDS]);
      int i = ChunkSelection.index(chunkX, chunkZ);
      long bit = 1L << (i & 63);
      if ((bits[i >> 6] & bit) != 0L) {
         return false;
      }

      bits[i >> 6] |= bit;
      this.count++;
      this.generation = NEXT.incrementAndGet();
      return true;
   }

   public long generation() {
      return this.generation;
   }

   public boolean has(int chunkX, int chunkZ) {
      long[] bits = this.regions.get(key(chunkX >> 5, chunkZ >> 5));
      if (bits == null) {
         return false;
      }

      int i = ChunkSelection.index(chunkX, chunkZ);
      return (bits[i >> 6] & 1L << (i & 63)) != 0L;
   }

   public int count() {
      return this.count;
   }

   public Set<Long> regions() {
      return this.regions.keySet();
   }

   public long[] bits(int rx, int rz) {
      return this.regions.get(key(rx, rz));
   }

   public void merge(ExploredChunks other) {
      for (Map.Entry<Long, long[]> e : other.regions.entrySet()) {
         long[] mine = this.regions.computeIfAbsent(e.getKey(), k -> new long[ChunkSelection.WORDS]);
         for (int i = 0; i < ChunkSelection.WORDS; i++) {
            this.count += Long.bitCount(e.getValue()[i] & ~mine[i]);
            mine[i] |= e.getValue()[i];
         }
      }

      this.generation = NEXT.incrementAndGet();
   }

   public void merge(Map<Long, long[]> other) {
      ExploredChunks add = new ExploredChunks();
      for (Map.Entry<Long, long[]> e : other.entrySet()) {
         add.regions.put(e.getKey(), e.getValue().clone());
      }

      this.merge(add);
   }

   public long bytesHeld() {
      return (long)this.regions.size() * (ChunkSelection.WORDS * 8L + REGION_OVERHEAD);
   }

   public byte[] toBytes() {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream(12 + this.regions.size() * (8 + ChunkSelection.WORDS * 8));
      try (DataOutputStream out = new DataOutputStream(bytes)) {
         out.writeInt(MAGIC);
         out.writeInt(VERSION);
         out.writeInt(this.regions.size());
         for (Map.Entry<Long, long[]> e : this.regions.entrySet()) {
            out.writeInt((int)(e.getKey() >> 32));
            out.writeInt((int)(long)e.getKey());
            for (long word : e.getValue()) {
               out.writeLong(word);
            }
         }
      } catch (IOException e) {
         throw new IllegalStateException(e);
      }

      return bytes.toByteArray();
   }

   public static ExploredChunks fromBytes(byte[] data) throws IOException {
      ExploredChunks out = new ExploredChunks();
      try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
         if (in.readInt() != MAGIC || in.readInt() != VERSION) {
            throw new IOException("Not an explored record");
         }

         int n = in.readInt();
         if (n < 0 || (long)n * (8 + ChunkSelection.WORDS * 8L) != data.length - 12L) {
            throw new IOException("Explored record has the wrong length");
         }

         for (int i = 0; i < n; i++) {
            int rx = in.readInt();
            int rz = in.readInt();
            long[] bits = new long[ChunkSelection.WORDS];
            for (int w = 0; w < bits.length; w++) {
               bits[w] = in.readLong();
               out.count += Long.bitCount(bits[w]);
            }

            if (out.regions.put(key(rx, rz), bits) != null) {
               throw new IOException("Explored record repeats a region");
            }
         }
      }

      return out;
   }
}
