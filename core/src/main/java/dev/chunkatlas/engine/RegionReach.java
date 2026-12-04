package dev.chunkatlas.engine;

public final class RegionReach {
   private static final int REGION_CHUNKS = 32;

   private RegionReach() {
   }

   public static boolean within(int rx, int rz, int px, int pz, int viewChunks) {
      return gap(rx, px) <= viewChunks + REGION_CHUNKS && gap(rz, pz) <= viewChunks + REGION_CHUNKS;
   }

   private static long gap(int region, int chunk) {
      long low = (long)region * REGION_CHUNKS;
      long high = low + REGION_CHUNKS - 1L;
      return chunk < low ? low - chunk : chunk > high ? chunk - high : 0L;
   }
}
