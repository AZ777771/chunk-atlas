package dev.chunkatlas.engine;

public final class CloudSky {
   public static final String PICTURE = "minecraft:textures/environment/clouds.png";
   public static final int SIDE = 256;
   private static final int CELL = 12;
   private static final double SPEED = 0.6;
   public static final double HEIGHT = 192.0;
   private static final int CLEAR = 10;

   private CloudSky() {
   }

   static double went(double seconds) {
      return Math.floor(seconds * SPEED * 4.0) / 4.0 % (SIDE * CELL);
   }

   public static int[] cells(int[] argb, int w, int h) {
      int[] out = new int[SIDE * SIDE * 2];
      int[] now = new int[SIDE * SIDE];
      for (int i = 0; i < now.length; i++) {
         int c = argb[(int)((long)(i / SIDE) * h / SIDE) * w + (int)((long)(i % SIDE) * w / SIDE)];
         now[i] = c >>> 24 >= CLEAR ? 255 : 0;
         out[i / SIDE * SIDE * 2 + i % SIDE] = grey(now[i]);
      }

      int down = 0;
      for (int n = SIDE / 2; n > 0; n /= 2) {
         int[] less = new int[n * n];
         for (int i = 0; i < less.length; i++) {
            int at = i / n * 2 * n * 2 + i % n * 2;
            less[i] = (now[at] + now[at + 1] + now[at + n * 2] + now[at + n * 2 + 1] + 2) / 4;
            out[(down + i / n) * SIDE * 2 + SIDE + i % n] = grey(less[i]);
         }

         down += n;
         now = less;
      }

      return out;
   }

   private static int grey(int v) {
      return 0xFF000000 | v * 0x010101;
   }

   public static final int WIDE = SIDE * 2;
   public static final int ROWS = 1 + Motion.SIDE + SIDE;

   public static int[] sheet(int[] cells) {
      int[] out = new int[WIDE * ROWS];
      System.arraycopy(Motion.patterns(Style.classic()), 0, out, WIDE, Motion.SIDE * Motion.SIDE);
      if (cells != null) {
         System.arraycopy(cells, 0, out, WIDE * (1 + Motion.SIDE), cells.length);
      }

      return out;
   }
}
