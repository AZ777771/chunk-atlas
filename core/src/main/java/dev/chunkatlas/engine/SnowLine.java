package dev.chunkatlas.engine;

import java.util.Random;

public final class SnowLine {
   public static final int NEVER = Integer.MAX_VALUE;
   public static final int ALWAYS = Integer.MIN_VALUE;
   private static final float COLD = 0.15F;
   private static final int OVER_SEA = 17;
   private static final double ROOT = Math.sqrt(3.0);
   private static final double SKEW = 0.5 * (ROOT - 1.0);
   private static final double BACK = (3.0 - ROOT) / 6.0;
   private static final int[][] WAYS = {{1, 1}, {-1, 1}, {1, -1}, {-1, -1}, {1, 0}, {-1, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {0, 1}, {0, -1}};
   private static final int[][] UNEVEN = {table(new Random(1234L))};
   private static final int[][] PATCHES = new int[3][];
   private static final int[][] SMALL = {table(new Random(2345L))};

   static {
      Random r = new Random(3456L);
      for (int i = 0; i < PATCHES.length; i++) {
         PATCHES[i] = table(r);
      }
   }

   private SnowLine() {
   }

   private static int[] table(Random r) {
      for (int i = 0; i < 3; i++) {
         r.nextDouble();
      }

      int[] p = new int[256];
      for (int i = 0; i < 256; i++) {
         p[i] = i;
      }

      for (int i = 0; i < 256; i++) {
         int j = i + r.nextInt(256 - i);
         int was = p[i];
         p[i] = p[j];
         p[j] = was;
      }

      return p;
   }

   private static double corner(int[] p, int i, int j, double x, double y) {
      double h = 0.5 - x * x - y * y;
      if (h < 0.0) {
         return 0.0;
      }

      int[] way = WAYS[p[i + p[j & 255] & 255] % 12];
      return h * h * h * h * (way[0] * x + way[1] * y);
   }

   private static double noise(int[] p, double x, double y) {
      double s = (x + y) * SKEW;
      int i = (int)Math.floor(x + s);
      int j = (int)Math.floor(y + s);
      double t = (i + j) * BACK;
      double a = x - (i - t);
      double b = y - (j - t);
      int n = a > b ? 1 : 0;
      int o = 1 - n;
      return 70.0 * (corner(p, i, j, a, b) + corner(p, i + n, j + o, a - n + BACK, b - o + BACK) + corner(p, i + 1, j + 1, a - 1.0 + 2.0 * BACK, b - 1.0 + 2.0 * BACK));
   }

   private static double noise(int[][] layers, double x, double y) {
      double sum = 0.0;
      double f = 1.0;
      double h = 1.0 / ((1 << layers.length) - 1);
      for (int[] p : layers) {
         sum += noise(p, x * f, y * f) * h;
         f /= 2.0;
         h *= 2.0;
      }

      return sum;
   }

   public static boolean patch(int x, int z) {
      double large = noise(PATCHES, x * 0.05, z * 0.05) * 7.0;
      return large + noise(SMALL, x * 0.2, z * 0.2) < 0.3 && noise(SMALL, x * 0.09, z * 0.09) < 0.8;
   }

   public static int of(float temperature, boolean patches, int sea, int x, int z) {
      float warm = patches && patch(x, z) ? 0.2F : temperature;
      if (warm < COLD) {
         return ALWAYS;
      }

      if ((warm - COLD) * 800.0F > 4096.0F) {
         return NEVER;
      }

      float uneven = (float)(noise(UNEVEN, x / 8.0F, z / 8.0F) * 8.0);
      int from = sea + OVER_SEA;
      int y = Math.max(from + 1, (int)Math.floor(from + (warm - COLD) * 800.0F - uneven) - 1);
      while (warm - (uneven + y - from) * 0.05F / 40.0F >= COLD) {
         y++;
      }

      return y;
   }
}
