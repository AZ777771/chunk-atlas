package dev.chunkatlas.engine;

public final class ScaleBar {
   public static final int MIN_PX = 50;
   public static final int MAX_PX = 150;
   private static final int[] STEPS = {1, 2, 5};

   private ScaleBar() {
   }

   public static long blocks(double pxPerBlock) {
      if (!(pxPerBlock > 0.0) || Double.isInfinite(pxPerBlock)) {
         return 1L;
      }

      long best = 1L;
      double bestScore = Double.MAX_VALUE;
      for (long power = 1L; power > 0L && power <= 1_000_000_000L; power *= 10L) {
         for (int step : STEPS) {
            long n = power * step;
            double px = n * pxPerBlock;
            double score = px < MIN_PX ? MIN_PX - px + 1000.0 : px > MAX_PX ? px - MAX_PX + 1000.0 : Math.abs(px - 100.0);
            if (score < bestScore) {
               bestScore = score;
               best = n;
            }
         }
      }

      return best;
   }

   public static int length(long blocks, double pxPerBlock) {
      return (int)Math.max(1L, Math.round(blocks * pxPerBlock));
   }
}
