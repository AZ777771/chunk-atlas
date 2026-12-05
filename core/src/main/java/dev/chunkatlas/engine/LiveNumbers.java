package dev.chunkatlas.engine;

public final class LiveNumbers {
   public static final int MANY = 56;
   static final int REPEATS = 51;
   private static final int FEATURES = 52;
   private static final int REPEAT = 16;
   static final double LOOP = 8192.0;
   static final int WORLD = 8192;

   public record Moving(double seconds, double water, double wind, double clouds) {
   }

   public record Features(double waves, double shore, double shimmer, double cloudsAt, double blockPixels, double pixel, double next) {
      public static final Features NONE = new Features(0.0, 0.0, 0.0, CloudSky.HEIGHT, 1.0, 1.0, 0.0);
      private static final double CLOSE = 4.0;
      private static final double FAR = 0.4;
      private static final double NEAR = 1.5;
      private static final double TRACE = 0.002;

      public static Features of(Style look, double cloudsAt, double blockPixels, double zoom) {
         double pixel = Math.max(0.125, Math.pow(2.0, Math.rint(Math.log(look.get(Style.EFFECT_PIXEL) * (zoom >= CLOSE ? 0.5 : 1.0)) / Math.log(2.0))));
         double shore = look.get(Style.SHORE_LINES);
         shore = shore > 0.0 && blockPixels > FAR ? Math.max(TRACE, shore * fade(blockPixels, 1.0, NEAR)) : 0.0;
         return new Features(look.get(Style.LIVE_WAVES) * fade(blockPixels, FAR, 1.0), shore, look.get(Style.LIVE_SHIMMER), cloudsAt, blockPixels, pixel, next(pixel, blockPixels, zoom));
      }

      public static double moves(double blockPixels) {
         return fade(blockPixels, 1.0, NEAR);
      }

      private static double fade(double v, double from, double to) {
         return Math.max(0.0, Math.min(1.0, (v - from) / (to - from)));
      }

      private static double next(double pixel, double blockPixels, double zoom) {
         double wide = pixel * blockPixels;
         while (wide < 1.0 && wide > 0.0) {
            wide *= 2.0;
         }

         double bigger = 1.0 - fade(wide, 1.0, 1.25);
         return bigger > 0.0 || zoom >= CLOSE || pixel <= 0.125 ? bigger : 0.0 - fade(zoom, 0.85 * CLOSE, CLOSE);
      }

      public Features withoutShore() {
         return new Features(this.waves, 0.0, this.shimmer, this.cloudsAt, this.blockPixels, this.pixel, this.next);
      }
   }

   public static int[] with(int[] numbers, Features f, double seconds) {
      int[] out = numbers.clone();
      out[19] = pack(CloudSky.went(seconds));
      out[FEATURES] = pack(Math.max(1.0, Math.min(1024.0, Math.ceil(2.0 / f.blockPixels - 1.0E-6))) + Math.min(0.999, f.waves));
      out[FEATURES + 1] = pack(Math.rint(f.pixel * 8.0) + Math.min(0.999, f.shore));
      out[FEATURES + 2] = pack(Math.rint(f.next * 1000.0) + f.shimmer * 0.25);
      out[FEATURES + 3] = pack(Double.isNaN(f.cloudsAt) ? CloudSky.HEIGHT : f.cloudsAt);
      return out;
   }

   static double dark(double hour) {
      double h = hour < 12.0 ? hour + 24.0 : hour;
      return Math.max(0.0, Math.min(1.0, Math.min((h - 18.0) / 1.5, (30.0 - h) / 1.5)));
   }

   public static Style at(Style look, Style own, double hour) {
      own = own.with(Style.NIGHT_WATER, look.get(Style.NIGHT_WATER)).with(Style.LIVE_DEPTHS, look.get(Style.LIVE_DEPTHS));
      double dark = own.get(Style.MAP_TOPS) < 0.5 ? dark(hour) : 0.0;
      return dark > own.get(Style.NIGHT) ? own.with(Style.NIGHT, dark) : own;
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
         double least = Math.min(1.0, 0.24 * look.get(Style.GAME_NIGHT));
         double night = least >= 1.0 ? 0.0 : Math.max(0.0, Math.min(1.0, (1.0 - hour[Hours.SKY_LIGHT.at() + 2]) / (1.0 - least)));
         v[20] = 1.0 - night * (1.0 - look.get(Style.NIGHT_WATER));
         v[50] = 1.0;
      }

      paths(v, look);
      return pack(v);
   }

   private static final double[] WARM = {1.16, 0.86, 0.60};

   private static double[] numbers(double[] hour, double[] sun, boolean sky, double lean, Moving m) {
      double[] v = new double[MANY];
      double[] fourth = {
         lean, m.seconds() % LOOP, m.water(), m.wind(), 0.0, sky ? 1.0 : 0.0, hour[Hours.SATURATION.at()], hour[Hours.CONTRAST.at()],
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

      v[45] *= m.clouds();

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
      put(v, 3, style.get(Style.LEAN), m.seconds() % LOOP, m.water(), m.wind(), 0.0, shadows ? 1.0 : 0.0);
      put(v, 27, style.get(Style.HAZE) > 0.0 && air != null ? 1.0 : 0.0, air != null && Painter.airy(style) ? 1.0 : 0.0, glow, step);
      v[16] = painted ? style.get(Style.WALLS) * style.sunOnWalls() : 1.0;
      v[17] = painted ? style.get(Style.LEAF_WALLS) * style.sunOnWalls() * (1.0 - leaves) + leaves : 1.0;
      v[18] = 1.0 / light;
      v[20] = style.get(Style.WATER_SHADE) * (1.0 - plain);
      v[21] = style.get(Style.GLOW_SHADE);
      v[22] = (!painted || style.get(Style.SUN_SOUTH) > 0.0 ? 1.0 : 0.0) + 0.4 * style.get(Style.LIVE_DEPTHS);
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
      v[45] = m.clouds();
      v[47] = style.get(Style.NIGHT_WATER);
      v[46] = painted && shadows ? Math.min(1.0, style.get(Style.EDGES) * Painter.BACK) : 0.0;
      v[48] = clouds;
      v[49] = 1.0;
      v[50] = painted ? 1.0 : 0.0;
      paths(v, style);
      return pack(v);
   }

   static void paths(double[] v, Style style) {
      v[49] += 0.4 * style.get(Style.PATH_LIGHT);
      v[50] += 0.2 * style.get(Style.PATH_MIRROR);
   }

   public static int[] closer(int[] numbers) {
      int[] out = numbers.clone();
      out[50] = pack(unpack(out[50]) + 0.25);
      return out;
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
      return still(look, painted, air, sky, hour, seconds, water, step, 0.0);
   }

   public static int[] still(Style look, Style painted, LookColours air, boolean sky, double hour, double seconds, double water, int step, double clouds) {
      if (painted.isOwnBare()) {
         return of(at(look, painted.own(), hour), air, new Moving(seconds, water, 0.0, clouds), 0.0, step);
      }

      double[] light = look.light(sky ? LiveTurns.still(hour) : -1.0);
      light[Hours.CLOUDS.at()] = 0.0;
      return of(look, light, light, sky, painted.get(Style.LEAN), new Moving(seconds, look.get(Style.LIVE_WATER), 0.0, clouds));
   }

   public static double[] sun(int[] numbers) {
      return unpack(numbers[23]) < 0.5 ? new double[]{0.0, 1.0, 0.0} : new double[]{unpack(numbers[0]), unpack(numbers[1]), unpack(numbers[2])};
   }

   public static int[] repeating(int[] numbers, int level) {
      int[] out = numbers.clone();
      out[REPEATS] = pack(-1.0 - level);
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

   private static final double SUN_LEFT = 0.33;
   private static final double[] GREY = {0.95, 1.0, 1.07};

   public static int[] overcast(int[] numbers, double much, double storm) {
      if (much <= 0.0) {
         return numbers;
      }

      double[] v = new double[MANY];
      for (int i = 0; i < MANY; i++) {
         v[i] = unpack(numbers[i]);
      }

      double sun = Math.max(0.0, 1.0 - (1.0 - SUN_LEFT) * much);
      double grey = Math.min(1.0, 0.75 * much);
      double all = (1.0 - 0.06 * Math.min(1.0, much)) * (1.0 - 0.26 * Math.min(1.0, storm));
      double most = 1.0 - 0.15 * Math.min(1.0, much);
      if (v[49] > 0.5) {
         for (int k = 0; k < 3; k++) {
            v[8 + k] = 1.0 - (1.0 - v[8 + k]) * sun;
         }

         grey(v, 4, grey, 1.0);
         v[43] = Math.rint(Math.min(0.9, 0.3 * much) * 1000.0) + 1.0 - all * most;
         v[46] *= sun;
      } else if (v[50] > 0.5) {
         grey(v, 4, grey, all * most);
         for (int k = 0; k < 3; k++) {
            v[8 + k] = 1.0 + (v[8 + k] - 1.0) * sun;
         }

         v[12] = 1.0 - (1.0 - v[12]) * sun;
         v[13] *= 1.0 - Math.min(1.0, much);
         grey(v, 16, grey, all);
         v[27] *= 1.0 - Math.min(0.9, 0.3 * much);
      } else {
         grey(v, 4, grey, sun * all);
         grey(v, 8, grey, all * (1.0 + 0.5 * Math.min(1.0, much)));
         grey(v, 12, grey, sun * all);
         grey(v, 28, grey, all);
         grey(v, 36, grey, all);
         v[27] *= 1.0 - Math.min(0.9, 0.3 * much);
      }

      if (v[49] < 0.5) {
         v[42] *= 1.0 - Math.min(1.0, much);
      }

      return pack(v);
   }

   private static void grey(double[] v, int at, double much, double times) {
      double mean = v[at] * 0.3 + v[at + 1] * 0.59 + v[at + 2] * 0.11;
      for (int k = 0; k < 3; k++) {
         v[at + k] = (v[at + k] + (mean * GREY[k] - v[at + k]) * much) * times;
      }
   }

   static int[] pack(double[] v) {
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
