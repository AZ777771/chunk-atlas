package dev.chunkatlas.engine;

public final class SelectionLimit {
   public static final int CHUNKS = 1_874_999;

   private SelectionLimit() {
   }

   public static boolean allowed(int chunkX, int chunkZ) {
      return Math.abs((long)chunkX) <= CHUNKS && Math.abs((long)chunkZ) <= CHUNKS;
   }

   public static long[] region(int rx, int rz) {
      return ChunkSelection.mask(rx, rz, -CHUNKS, -CHUNKS, CHUNKS, CHUNKS);
   }
}
