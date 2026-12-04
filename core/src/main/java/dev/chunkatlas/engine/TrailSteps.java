package dev.chunkatlas.engine;

public final class TrailSteps {
   private TrailSteps() {
   }

   public static int[] between(int fromX, int fromZ, int toX, int toZ, int step) {
      int dx = toX - fromX;
      int dz = toZ - fromZ;
      int dist = Math.max(Math.abs(dx), Math.abs(dz));
      int n = dist / step;
      int[] out = new int[2 * n];
      for (int k = 1; k <= n; k++) {
         double t = (double)k * step / dist;
         out[2 * k - 2] = fromX + (int)Math.round(dx * t);
         out[2 * k - 1] = fromZ + (int)Math.round(dz * t);
      }

      return out;
   }
}
