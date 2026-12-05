package dev.chunkatlas.engine;

public final class IsoView {
   public static final int SIDE = 512;
   static final int RISE_65536 = 80265;
   public static final double RISE = RISE_65536 / 65536.0;
   static final int AROUND = LiveLand.AROUND;
   private static final int NEARER = (int)Math.ceil((Land.HIGHEST - Painter.SEA) * RISE * 2.0);
   private static final int FARTHER = (int)Math.ceil((Painter.SEA - Land.LOWEST) * RISE * 2.0);

   private IsoView() {
   }

   public static double[] toMap(double x, double y, double z) {
      return new double[]{x - z, (x + z) / 2.0 - (y - Painter.SEA) * RISE};
   }

   public static double[] toWorld(double u, double v, double y) {
      double sum = 2.0 * (v + (y - Painter.SEA) * RISE);
      return new double[]{(sum + u) / 2.0, (sum - u) / 2.0};
   }

   public static double[] toWorld(double u, double v, int pixel) {
      if (pixel == 0) {
         return null;
      }

      double y = LiveLand.high(pixel);
      double[] at = toWorld(u, v, y);
      if (!LiveLand.side(pixel)) {
         return new double[]{at[0], y, at[1]};
      }

      double x = at[0];
      double z = at[1];
      if (LiveLand.eastSide(pixel)) {
         x = Math.rint(x);
         z = x - u;
      } else {
         z = Math.rint(z);
         x = z + u;
      }

      return new double[]{x, Painter.SEA + ((x + z) / 2.0 - v) / RISE, z};
   }

   public static int[] column(double u, double v, int pixel) {
      double[] at = toWorld(u, v, pixel);
      if (at == null) {
         return null;
      }

      boolean side = LiveLand.side(pixel);
      boolean east = side && LiveLand.eastSide(pixel);
      return new int[]{(int)Math.floor(at[0] - (east ? 0.5 : 0.0)), (int)Math.floor(at[2] - (side && !east ? 0.5 : 0.0))};
   }

   public static int tile(double u) {
      return (int)Math.floor(u / SIDE);
   }

   public static int[] around(int u, int v, int side) {
      int least = 2 * v - FARTHER - 2;
      int most = 2 * (v + side) + NEARER;
      int x0 = Math.floorDiv(least + u, 2) - AROUND & -16;
      int z0 = Math.floorDiv(least - u - side, 2) - AROUND & -16;
      int x1 = Math.floorDiv(most + u + side, 2) + 2 + AROUND + 15 & -16;
      int z1 = Math.floorDiv(most - u, 2) + 2 + AROUND + 15 & -16;
      return new int[]{x0, z0, x1 - x0, z1 - z0};
   }

   public static boolean needs(int u, int v, int side, int cx, int cz) {
      int x0 = cx * 16 - AROUND;
      int z0 = cz * 16 - AROUND;
      int x1 = cx * 16 + 16 + AROUND;
      int z1 = cz * 16 + 16 + AROUND;
      return x1 - z0 >= u && x0 - z1 <= u + side && x1 + z1 >= 2 * v - FARTHER && x0 + z0 <= 2 * (v + side) + NEARER
         && inside(around(u, v, side), cx * 16, cz * 16);
   }

   private static boolean inside(int[] around, int x, int z) {
      return x >= around[0] && z >= around[1] && x < around[0] + around[2] && z < around[1] + around[3];
   }

   public static long[] chunks(int u, int v, int side, int rx, int rz) {
      long[] out = new long[16];
      boolean any = false;
      for (int i = 0; i < 1024; i++) {
         if (needs(u, v, side, rx * 32 + (i & 31), rz * 32 + (i >> 5))) {
            out[i >> 6] |= 1L << (i & 63);
            any = true;
         }
      }

      return any ? out : null;
   }
}
