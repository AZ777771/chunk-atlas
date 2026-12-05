package dev.chunkatlas.engine;

import java.util.Random;

public final class Weather {
   private static final double ALL = 1.0;
   private static final double NONE = 0.25;
   private static final int STEPS = 8;
   private static final double CLOSE = 1.5;
   private static final double[] DAWN = {4.0, 5.5, 7.0, 9.0};
   private static final double RAINY = 0.2;
   private static final double CLOSED = 0.75;
   private static final int STORM = 160;
   private static final double[] FLICKER = {1.0, 0.75, 0.2, 0.1, 0.7, 0.45, 0.25, 0.1};
   private static final double[][] STROKE = {
      {0.35, 0.65, 0.0, 0.0, 0.0, 1.0, 0.0}, {0.7, 0.65, 0.0, 0.0, 0.0, 1.0, 0.0},
      {1.0, 1.0, 1.0, 1.0, 0.0, 1.0, 0.0}, {1.0, 1.0, 0.6, 0.75, 0.0, 1.0, 0.0}, {1.0, 0.35, 0.15, 0.5, 0.0, 0.0, 0.0}, {1.0, 0.0, 0.0, 0.25, 0.0, 0.0, 0.0},
      {1.0, 1.0, 0.7, 0.75, 1.0, 0.0, 0.0}, {1.0, 0.65, 0.35, 0.5, 1.0, 0.0, 0.0}, {1.0, 0.0, 0.05, 0.25, 1.0, 0.0, 0.0},
      {1.0, 1.0, 0.5, 0.75, 2.0, 0.0, 0.0}, {1.0, 0.65, 0.25, 0.5, 2.0, 0.0, 1.0}, {1.0, 0.35, 0.1, 0.5, 2.0, 0.0, 2.0},
      {1.0, 0.0, 0.0, 0.25, 2.0, 0.0, 3.0}, {1.0, 0.0, 0.0, 0.25, 2.0, 0.0, 4.0}, {1.0, 0.0, 0.0, 0.0, 2.0, 0.0, 5.0}, {1.0, 0.0, 0.0, 0.0, 2.0, 0.0, 6.0}
   };
   private static final int QUIET = 11;
   private static final double LEAST_LIGHT = 0.3;

   private Weather() {
   }

   public record On(boolean rain, boolean thunder, boolean flashes, boolean fog, boolean lava, boolean particles, boolean fireflies) {
      public static final On NOTHING = new On(false, false, false, false, false, false, false);
   }

   public record Now(double rain, double thunder, long time, double wet) {
      public static final Now NOTHING = new Now(0.0, 0.0, -1L, 0.0);
   }

   public record Bolt(double down, double bright, double ground, int shape, boolean branches, int sparks) {
      static final Bolt NONE = new Bolt(0.0, 0.0, 0.0, 0, false, 0);

      static Bolt at(int tick, boolean quiet) {
         double[] v = STROKE[tick];
         return !quiet ? new Bolt(v[0], v[1], v[3], (int)v[4], v[5] > 0.0, (int)v[6])
            : new Bolt(v[0], tick < QUIET ? 0.65 : tick < QUIET + 2 ? 0.35 : 0.0, 0.0, 0, true, 0);
      }
   }

   public record Shown(double rain, double snow, double dark, double lightning, long bolt, Bolt stroke, double fog, double lava, double particles, double flash, double gusts, double wet, double puddles, double fireflies) {
      public static final Shown NOTHING = new Shown(0.0, 0.0, 0.0, 0.0, 0L, Bolt.NONE, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);

      public Shown withoutBolt() {
         return this.bolt == 0L ? this : new Shown(this.rain, this.snow, this.dark, this.lightning, 0L, Bolt.NONE, this.fog, this.lava, this.particles, this.flash, this.gusts, this.wet, this.puddles, this.fireflies);
      }

      public boolean over(int kinds) {
         return (kinds & 1) != 0 && (this.rain > 0.0 || this.snow > 0.0 || this.gusts > 0.0 || this.wet > 0.0) || this.lightning > 0.0 || this.bolt != 0L || this.fog > 0.0
            || (kinds & 2) != 0 && this.particles > 0.0 || (kinds & 4) != 0 && this.lava > 0.0 || (kinds & 8) != 0 && this.fireflies > 0.0;
      }

      public boolean any() {
         return this.over(15);
      }
   }

   static double left(double blockPixels) {
      double left = (Math.min(ALL, blockPixels) - NONE) / (ALL - NONE);
      return left <= 0.0 ? 0.0 : Math.ceil(left * STEPS) / STEPS;
   }

   static double far(double blockPixels) {
      return left(blockPixels * 2.5);
   }

   public static double[] overcast(Style s, On on, Now now, BiomeSky sky, boolean under) {
      double rain = on.rain() && !under && sky.open() ? now.rain() * s.get(Style.OVERCAST) : 0.0;
      return new double[]{rain, on.thunder() ? rain * now.thunder() : 0.0};
   }

   private static final double WETS = 20.0;
   private static final double DRIES = 150.0;

   public static double wet(double before, double rain, double seconds, boolean paused) {
      return paused ? before : before < rain ? Math.min(rain, before + seconds / WETS) : Math.max(rain, before - seconds / DRIES);
   }

   static double dim(Now now, double hour) {
      double sun = 0.5 + 2.0 * Math.max(-0.25, Math.min(0.25, Math.cos((hour - 12.0) / 12.0 * Math.PI)));
      double lost = (1.0 - sun * (1.0 - now.rain() * 5.0 / 16.0) * (1.0 - now.thunder() * now.rain() * 5.0 / 16.0)) * 11.0;
      return Math.max(0.0, Math.min(1.0, lost - 1.5));
   }

   static double dawn(double hour) {
      double up = (hour - DAWN[0]) / (DAWN[1] - DAWN[0]);
      double down = (DAWN[3] - hour) / (DAWN[3] - DAWN[2]);
      return Math.max(0.0, Math.min(1.0, Math.min(up, down)));
   }

   public static Shown shown(Style s, On on, Now now, BiomeSky sky, double hour, boolean under, boolean hideFlashes, double blockPixels) {
      double left = left(blockPixels);
      double rain = under ? 0.0 : now.rain();
      double fog = !sky.open() ? CLOSED : under ? 0.0 : Math.min(1.0, dawn(hour) + RAINY * (on.rain() ? rain : 0.0));
      boolean low = sky.low() != Integer.MIN_VALUE && s.get(Style.FOG_TOP) > 0.0;
      double lightning = on.thunder() && !under && s.get(Style.THUNDER) > 0.0 ? now.thunder() * rain : 0.0;
      long struck = lightning > 0.0 ? struck(now.time()) : -1L;
      int tick = struck < 0L ? 0 : (int)(now.time() - struck);
      boolean bolt = struck >= 0L && left > 0.0 && bolt(struck);
      double flicker = struck < 0L ? 0.0 : bolt(struck) ? STROKE[tick][2] : tick < FLICKER.length ? FLICKER[tick] : 0.0;
      double flash = on.flashes() && !hideFlashes && !under && sky.ownSky() && now.time() >= 0L ? EndFlash.at(now.time()).strength(now.time()) : 0.0;
      return new Shown(
         on.rain() ? rain * s.get(Style.RAIN) * left : 0.0, on.rain() ? rain * s.get(Style.SNOWFALL) * left : 0.0,
         on.rain() ? rain * s.get(Style.RAIN_DARK) * left : 0.0, hideFlashes ? 0.0 : flicker * lightning * s.get(Style.THUNDER) * left,
         bolt ? struck / STORM + 1L : 0L, bolt ? Bolt.at(tick, hideFlashes) : Bolt.NONE,
         on.fog() && low ? fog * s.get(Style.FOG) * left : 0.0, on.lava() ? s.get(Style.LAVA_GLOW) * left : 0.0,
         on.particles() && blockPixels >= CLOSE ? s.get(Style.PARTICLES) * Math.min(1.0, Math.floor(blockPixels / CLOSE) / 2.0) : 0.0, flash * s.get(Style.END_FLASH),
         on.rain() ? rain * s.get(Style.GUSTS) * far(blockPixels) : 0.0, on.rain() && !under ? now.wet() * Math.min(1.0, s.get(Style.PUDDLES)) * left : 0.0,
         on.rain() && !under ? now.wet() * s.get(Style.PUDDLES) * left : 0.0,
         on.fireflies() && blockPixels >= CLOSE ? s.get(Style.FIREFLIES) * (under || !sky.open() ? 1.0 : dim(now, hour)) : 0.0
      );
   }

   static long struck(long time) {
      for (long turn = Math.max(0L, time) / STORM; turn >= 0L && time >= 0L; turn--) {
         Random r = new Random(turn * 31L + 7L);
         r.nextInt();
         long from = turn * STORM + r.nextInt(STORM - FLICKER.length);
         if (r.nextInt(3) != 0 && time >= from && time < from + STROKE.length) {
            return from;
         }

         if (turn * STORM <= time - STROKE.length) {
            break;
         }
      }

      return -1L;
   }

   private static boolean bolt(long time) {
      return (time / STORM & 1L) == 0L;
   }

   public static double light(Style look, double[] hour, Style own) {
      double light;
      if (own != null) {
         light = 1.0 - 0.6 * own.get(Style.NIGHT);
      } else if (look.get(Style.GAME_LIGHT) > 0.0) {
         light = mean(hour, Hours.SKY_LIGHT.at());
      } else {
         light = Math.sqrt(mean(hour, Hours.SHADE_LIGHT.at()) + 0.6 * mean(hour, Hours.SUN_LIGHT.at()));
      }

      return Math.max(LEAST_LIGHT, Math.min(1.0, light));
   }

   private static double mean(double[] v, int at) {
      return v[at] * 0.3 + v[at + 1] * 0.59 + v[at + 2] * 0.11;
   }

   public static int[] of(Style look, Style painted, Shown shown, BiomeSky sky, EndFlash flash, LiveNumbers.Features f, double seconds, double light, double boltX, double boltZ) {
      double[] v = new double[LiveNumbers.MANY];
      double[] to = flash == null ? new double[]{0.0, 1.0, 0.0} : flash.sun();
      int colour = look.rgb(Style.END_FLASH_COLOUR);
      for (int k = 0; k < 3; k++) {
         v[k] = to[k];
         v[4 + k] = (colour >> 16 - k * 8 & 255) / 255.0 * shown.flash();
      }

      v[3] = painted.get(Style.LEAN);
      v[7] = seconds % LiveNumbers.LOOP;
      v[8] = shown.rain();
      v[9] = shown.snow();
      v[10] = shown.dark();
      v[11] = shown.lightning();
      v[12] = shown.fog();
      v[13] = sky == null || sky.low() == Integer.MIN_VALUE ? 0.0 : sky.low() + look.get(Style.FOG_TOP);
      v[14] = Math.max(1.0, look.get(Style.FOG_TOP));
      v[15] = light;
      v[16] = shown.lava();
      v[17] = shown.particles();
      v[18] = 1.0 - look.get(Style.END_FLASH_SHADOW);
      v[20] = Math.floorMod((long)Math.floor(boltX), LiveNumbers.WORLD);
      v[21] = Math.floorMod((long)Math.floor(boltZ), LiveNumbers.WORLD);
      v[22] = shown.bolt() % 256L;
      v[30] = shown.stroke().down();
      v[31] = shown.stroke().bright();
      v[32] = shown.stroke().shape();
      v[33] = shown.stroke().branches() ? look.get(Style.BOLT_BRANCHES) : 0.0;
      v[34] = look.get(Style.BOLT_LENGTH);
      v[35] = shown.stroke().ground() * look.get(Style.BOLT_LIGHT);
      v[36] = look.get(Style.BOLT_REACH);
      v[37] = shown.stroke().sparks();
      v[24] = look.get(Style.GUSTS);
      v[25] = shown.gusts() * look.get(Style.GUST_VEIL);
      v[26] = shown.wet();
      v[27] = shown.puddles();
      v[29] = shown.fireflies();
      v[23] = 1.0;
      v[44] = (painted.isOwnBare() ? painted.own() : painted).get(Style.LOW_SHADES);
      v[49] = painted.isOwnBare() ? 1.0 : 0.0;
      LiveNumbers.paths(v, painted);
      return LiveNumbers.with(LiveNumbers.pack(v), f, seconds);
   }
}
