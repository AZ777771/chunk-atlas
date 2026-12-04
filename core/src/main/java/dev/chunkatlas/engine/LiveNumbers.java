package dev.chunkatlas.engine;

public final class LiveNumbers {
   public static final int MANY = 52;
   private static final int REPEAT = 16;
   private static final double LOOP = 8192.0;

   public record Moving(double seconds, double water, double wind, double clouds) {
   }

   private LiveNumbers() {
   }

   public static int[] of(double[] hour, double[] sun, boolean sky, double lean, Moving m) {
      return pack(numbers(hour, sun, sky, lean, m));
   }

   public static int[] of(Style look, double[] hour, double[] sun, boolean sky, double lean, Moving m) {
      double[] v = numbers(hour, sun, sky, lean, m);
      if (look.get(Style.GAME_LIGHT) > 0.0) {
         for (int k = 0; k < 3; k++) {
            double warm = 1.0 + (WARM[k] - 1.0) * hour[Hours.DUSK.at()];
            v[4 + k] = hour[Hours.SKY_LIGHT.at() + k];
            v[8 + k] = warm;
            v[16 + k] = hour[Hours.CLOUD_COLOUR.at() + k] * warm;
         }

         v[12] = 1.0 - 0.62 * look.get(Style.GAME_SHADE);
         v[13] = look.get(Style.GAME_NET);
         v[14] = look.get(Style.GAME_CLEAR);
         v[50] = 1.0;
      }

      return pack(v);
   }

   private static final double[] WARM = {1.16, 0.86, 0.60};

   private static double[] numbers(double[] hour, double[] sun, boolean sky, double lean, Moving m) {
      double[] v = new double[MANY];
      double[] fourth = {
         lean, m.seconds() % LOOP, m.water(), m.wind(), m.clouds(), sky ? 1.0 : 0.0, hour[Hours.SATURATION.at()], hour[Hours.CONTRAST.at()],
         hour[Hours.BRIGHTNESS.at()], hour[Hours.LAMPS.at()]
      };
      for (int i = 0; i < 10; i++) {
         for (int k = 0; k < 3; k++) {
            v[i * 4 + k] = hour[i * 3 + k];
         }

         v[i * 4 + 3] = fourth[i];
      }

      double x = sun[Hours.SUN.at()];
      double y = Math.max(0.05, sun[Hours.SUN.at() + 1]);
      double z = sun[Hours.SUN.at() + 2];
      double long1 = Math.sqrt(x * x + y * y + z * z);
      v[0] = x / long1;
      v[1] = y / long1;
      v[2] = z / long1;
      for (int i = Hours.MIST.at(); i <= Hours.CLOUDS.at(); i++) {
         v[40 + i - Hours.MIST.at()] = hour[i];
      }

      return v;
   }

   public static int[] of(Style style, LookColours air, Moving m, double clouds, int step) {
      double[] v = new double[MANY];
      double[] sun = Daylight.sun(style);
      boolean shadows = Daylight.shadows(style);
      double dark = style.get(Style.SHADOWS);
      double light = shadows ? style.get(Style.SUN_LIGHT) : 1.0;
      boolean painted = style.get(Style.MAP_TOPS) < 0.5;
      double glow = shadows && air != null && air.glow != LookColours.NONE ? style.get(Style.SKYBOX_GLOW) : 0.0;
      for (int k = 0; k < 3; k++) {
         v[k] = sun[k];
         v[4 + k] = shadows ? part(style.rgb(Style.SUN_COLOUR), k) * light : 1.0;
         v[8 + k] = shadows ? 1.0 - dark * (1.0 - part(style.rgb(Style.SHADE_COLOUR), k)) : 1.0;
         v[12 + k] = part(style.rgb(Style.MOON_COLOUR), k);
         v[32 + k] = part(style.rgb(Style.LAMP_COLOUR), k);
         v[36 + k] = glow == 0.0 ? 0.0 : glow * style.get(Style.SKYBOX_LIGHT) * part(air.glow, k);
      }

      double plain = style.get(Style.PLAIN_WATER);
      double leaves = style.get(Style.LEAVES);
      put(v, 3, style.get(Style.LEAN), m.seconds() % LOOP, m.water(), m.wind(), m.clouds(), shadows ? 1.0 : 0.0);
      put(v, 27, style.get(Style.HAZE) > 0.0 && air != null ? 1.0 : 0.0, air != null && Painter.airy(style) ? 1.0 : 0.0, glow, step);
      v[16] = painted ? style.get(Style.WALLS) * style.sunOnWalls() : 1.0;
      v[17] = painted ? style.get(Style.LEAF_WALLS) * style.sunOnWalls() * (1.0 - leaves) + leaves : 1.0;
      v[18] = 1.0 / light;
      v[20] = style.get(Style.WATER_SHADE) * (1.0 - plain);
      v[21] = style.get(Style.GLOW_SHADE);
      v[22] = !painted || style.get(Style.SUN_SOUTH) > 0.0 ? 1.0 : 0.0;
      v[24] = style.get(Style.NIGHT);
      v[25] = 1.0 - 0.6 * style.get(Style.SOFT_HIGHLIGHTS);
      v[26] = style.get(Style.CONTRAST);
      v[28] = air == null ? 0.0 : air.hazeTop;
      v[29] = air == null ? 0.0 : 1.0 / air.hazeDeep;
      v[30] = style.get(Style.HAZE_LAMPS);
      v[40] = painted ? 1.0 - plain : 0.0;
      v[41] = 0.12 / Math.max(0.02, style.get(Style.CLEAR_WATER));
      v[42] = painted ? plain * (1.0 - style.get(Style.WATER_COVER)) : 0.0;
      v[44] = style.get(Style.LOW_SHADES);
      v[45] = m.clouds() > 0.0 ? 1.0 : 0.0;
      v[46] = painted && shadows ? Math.min(1.0, style.get(Style.EDGES) * Painter.BACK) : 0.0;
      v[48] = clouds;
      v[49] = 1.0;
      v[50] = painted ? 1.0 : 0.0;
      return pack(v);
   }

   static int[] lights(Style style) {
      boolean shadows = Daylight.shadows(style);
      boolean painted = style.get(Style.MAP_TOPS) < 0.5;
      double leaves = style.get(Style.LEAVES);
      double wall = painted ? style.get(Style.WALLS) * style.sunOnWalls() : 1.0;
      double leafWall = painted ? style.get(Style.LEAF_WALLS) * style.sunOnWalls() * (1.0 - leaves) + leaves : 1.0;
      int[] out = new int[4];
      for (int k = 0; k < 3; k++) {
         double sun = shadows ? part(style.rgb(Style.SUN_COLOUR), k) * style.get(Style.SUN_LIGHT) : 1.0;
         double beside = !shadows || !painted || style.get(Style.SUN_SOUTH) > 0.0 ? 1.0 : 1.0 - style.get(Style.SHADOWS) * (1.0 - part(style.rgb(Style.SHADE_COLOUR), k));
         double onWalls = beside * (shadows ? part(style.rgb(Style.SUN_COLOUR), k) : 1.0) * wall;
         double[] all = {sun, painted ? 1.0 : sun, onWalls, painted ? beside * leafWall : onWalls};
         for (int i = 0; i < 4; i++) {
            out[i] |= (int)Math.max(1, Math.min(1023, Math.round(all[i] * 512.0))) << k * 10;
         }
      }

      return out;
   }

   public static int[] still(Style look, Style painted, LookColours air, boolean sky, double hour, double seconds, double water, int step) {
      if (painted.isOwnBare()) {
         return of(painted.own(), air, new Moving(0.0, water, 0.0, 0.0), 0.0, step);
      }

      double[] light = look.light(sky ? LiveTurns.still(hour) : -1.0);
      light[Hours.CLOUDS.at()] = 0.0;
      light[Hours.CLOUD_SHADOWS.at()] = 0.0;
      return of(look, light, light, sky, painted.get(Style.LEAN), new Moving(seconds, look.get(Style.LIVE_WATER), 0.0, 0.0));
   }

   static double[] sun(int[] numbers) {
      return unpack(numbers[23]) < 0.5 ? new double[]{0.0, 1.0, 0.0} : new double[]{unpack(numbers[0]), unpack(numbers[1]), unpack(numbers[2])};
   }

   public static int[] part(int[] numbers, int x, int z, int blocks) {
      int[] out = numbers.clone();
      out[MANY - 1] = pack((blocks >> 5) * 256.0 + (x >> 5 & 15) * 16.0 + (z >> 5 & 15));
      return out;
   }

   private static double part(int rgb, int k) {
      return (rgb >> 16 - k * 8 & 255) / 255.0;
   }

   private static void put(double[] v, int at, double... what) {
      for (int i = 0; i < what.length; i++) {
         v[at + i * 4] = what[i];
      }
   }

   private static int[] pack(double[] v) {
      int[] out = new int[MANY];
      for (int i = 0; i < MANY; i++) {
         out[i] = pack(v[i]);
      }

      return out;
   }

   static int pack(double v) {
      return (int)(Math.round(Math.max(-32768.0, Math.min(32767.0, v)) * 65536.0) + (1L << 31));
   }

   static double unpack(int packed) {
      return (packed & 0xFFFFFFFFL) / 65536.0 - 32768.0;
   }

   public static int place(int rx, int rz) {
      return Math.floorMod(rx, REPEAT) | Math.floorMod(rz, REPEAT) << 4 | Motion.place(rx, rz) << 8;
   }
}
