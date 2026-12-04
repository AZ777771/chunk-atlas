package dev.chunkatlas.engine;

public final class Motion {
   static final int VERSION = 1;
   public static final int WATER = 1;
   public static final int FALLING = 2;
   public static final int STEPS = 256;
   public static final int REPEAT = 6;
   public static final int SIDE = Patterns.SIDE;
   private static final double PACE = 8.0;
   private static final int SHORE_MOST = 96;
   private static final int DEPTH_MOST = 72;

   private Motion() {
   }

   static int water(int water, int depth, int open) {
      if ((water & WaterSheet.COVERED) != 0) {
         return 0;
      }

      boolean falls = (water & WaterSheet.FALL) != 0;
      return (falls ? FALLING : WATER) | (water >> 10 & 15) << 4 | (falls ? 0 : Math.min(SHORE_MOST, water & 255) << 8 | Math.min(DEPTH_MOST, depth) << 16)
         | ((water & WaterSheet.SUN) != 0 ? 1 << 24 : 0) | (falls ? 0 : Math.min(15, open) << 25);
   }

   public static int step(long nanos, double speed) {
      return (int)Math.floorMod((long)Math.floor(nanos / 1.0E9 * PACE * speed), (long)STEPS);
   }

   public static int place(int rx, int rz) {
      return Math.floorMod(rz, REPEAT) * REPEAT + Math.floorMod(rx, REPEAT);
   }

   public static int[] patterns(Style style) {
      int[] out = java.util.Arrays.copyOf(Patterns.Moving.ALL, SIDE * (SIDE + 1));
      int[] light = light(style);
      System.arraycopy(light, 0, out, SIDE * SIDE, light.length);
      return out;
   }

   public static int[] light(Style style) {
      double night = style.get(Style.NIGHT);
      int moon = style.rgb(Style.MOON_COLOUR);
      int lamp = style.rgb(Style.LAMP_COLOUR);
      int[] out = {0xFF000000, 0xFF000000};
      for (int k = 0; k < 3; k++) {
         out[0] |= (int)Math.round(255.0 + night * ((moon >> 16 - k * 8 & 255) - 255.0)) << k * 8;
         out[1] |= (int)Math.round(night * (lamp >> 16 - k * 8 & 255)) << k * 8;
      }

      return out;
   }
}
