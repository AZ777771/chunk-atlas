package dev.chunkatlas.engine;

final class Patterns {
   static final int SIDE = 512;
   static final int MASK = SIDE - 1;
   static final int SECOND = 360;
   static final int[] LAND = new int[SIDE * SIDE];
   static final int[] SHORE = new int[SIDE * SIDE];
   static final byte[] NET = new byte[SIDE * SIDE];
   private static final double[][] WAVES = {
      {0.13, 0.21, 0.46}, {-0.19, 0.31, 0.26}, {0.43, 0.17, 0.15}, {-0.37, 0.62, 0.10}, {0.71, 0.83, 0.055}, {1.3, -0.55, 0.035}
   };
   static final float HEIGHT = 200.0F;
   static final float SLOPE = 800.0F;
   static final int HEIGHT_ZERO = 256;
   static final int SLOPE_ZERO = 512;

   static final class Waves {
      final int[] first;
      final int[] second;

      private Waves(double scale) {
         this.first = waves(SIDE, 0, scale);
         this.second = waves(SECOND, 1, scale);
      }
   }

   static final class Close {
      static final Waves WAVES = new Waves(1.0);
   }

   static final class Small {
      static final Waves WAVES = new Waves(0.62);
   }

   static final class Moving {
      static final int[] ALL = new int[SIDE * SIDE];

      static {
         for (int i = 0; i < ALL.length; i++) {
            int x = i % SIDE;
            int z = i / SIDE;
            ALL[i] = turn(x, z, 0) | turn(x, z, 1) << 8 | level(noise(x, z, 10.0, SIDE, 0)) << 16 | level(noise(x, z, 44.0, SIDE, 0)) << 24;
         }
      }

      private static int turn(int x, int z, int wave) {
         return (int)Math.floor(front(WAVES[wave], x, z, SIDE, 1.0, wave) * 128.0 / Math.PI) & 255;
      }
   }

   static {
      for (int z = 0; z < SIDE; z++) {
         for (int x = 0; x < SIDE; x++) {
            int i = z * SIDE + x;
            LAND[i] = level(0.6 * noise(x, z, 23.0, SIDE, 0) + 0.4 * noise(x, z, 6.0, SIDE, 0)) | level(noise(x, z, 5.5, SIDE, 0)) << 8;
            SHORE[i] = level(noise(x, z, 5.0, SIDE, 0)) | level(noise(x, z, 14.0, SIDE, 0)) << 8 | level(noise(x, z, 22.0, SIDE, 0)) << 16
               | level(noise(x, z, 3.2, SIDE, 0)) << 24;
            NET[i] = (byte)level(net(x * 0.5, z * 0.5));
         }
      }
   }

   private Patterns() {
   }

   private static int level(double v) {
      return (int)Math.max(0.0, Math.min(255.0, v * 255.0));
   }

   private static double lattice(int x, int z) {
      int n = x * 374761393 + z * 668265263;
      n = (n ^ n >>> 13) * 1274126177;
      return ((n ^ n >>> 16) & 0xFFFF) / 65535.0;
   }

   private static double noise(double x, double z, double wide, int side, int seed) {
      int cells = Math.max(2, (int)Math.round(side / wide));
      double fx = x * cells / side;
      double fz = z * cells / side;
      int a = (int)Math.floor(fx);
      int b = (int)Math.floor(fz);
      double u = fx - a;
      double v = fz - b;
      u = u * u * (3.0 - 2.0 * u);
      v = v * v * (3.0 - 2.0 * v);
      int a0 = Math.floorMod(a, cells) + seed * 1000;
      int a1 = Math.floorMod(a + 1, cells) + seed * 1000;
      int b0 = Math.floorMod(b, cells);
      int b1 = Math.floorMod(b + 1, cells);
      return (lattice(a0, b0) * (1.0 - u) + lattice(a1, b0) * u) * (1.0 - v) + (lattice(a0, b1) * (1.0 - u) + lattice(a1, b1) * u) * v;
   }

   private static double net(double x, double z) {
      double t = Math.PI * 2.0 / (SIDE / 2);
      double a = Math.sin(37.0 * t * x + Math.sin(29.0 * t * z) * 1.3);
      double b = Math.sin(41.0 * t * z + Math.sin(33.0 * t * x) * 1.3);
      double c = Math.sin(25.0 * t * (x + z) + Math.sin(20.0 * t * (x - z)) * 1.1);
      return Math.max(0.0, (1.0 - Math.abs(a + b + c) / 3.0 - 0.78) / 0.22);
   }

   private static double wide(double[] w, double scale) {
      return 2.2 / Math.hypot(w[0], w[1]) * 2.0 / scale;
   }

   private static double front(double[] w, int x, int z, int side, double scale, int k) {
      double turn = Math.PI * 2.0 / side;
      return Math.rint(w[0] * scale * 0.5 / turn) * turn * x + Math.rint(w[1] * scale * 0.5 / turn) * turn * z
         + (noise(x, z, wide(w, scale), side, k * 2 + 1) - 0.5) * 9.0;
   }

   private static int[] waves(int side, int first, double scale) {
      int[] out = new int[side * side];
      for (int z = 0; z < side; z++) {
         for (int x = 0; x < side; x++) {
            double h = 0.0;
            double gx = 0.0;
            double gz = 0.0;
            for (int k = first; k < WAVES.length; k += 2) {
               double[] w = WAVES[k];
               double f = front(w, x, z, side, scale, k);
               double tall = w[2] * Math.max(0.0, Math.min(1.35, (noise(x, z, wide(w, scale) * 2.2, side, k * 2 + 2) - 0.3) * 2.6));
               h += tall * (Math.sin(f) + 0.25 * Math.cos(2.0 * f));
               double g = tall * (Math.cos(f) - 0.5 * Math.sin(2.0 * f));
               gx += g * w[0];
               gz += g * w[1];
            }

            out[z * side + x] = lane(h * HEIGHT, HEIGHT_ZERO) << 22 | lane(gx * SLOPE, SLOPE_ZERO) << 11 | lane(gz * SLOPE, SLOPE_ZERO);
         }
      }

      return out;
   }

   private static int lane(double v, int zero) {
      return (int)Math.max(0.0, Math.min(zero * 2.0 - 1.0, Math.rint(v) + zero));
   }
}
