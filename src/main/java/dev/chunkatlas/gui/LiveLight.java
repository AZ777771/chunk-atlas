package dev.chunkatlas.gui;

import dev.chunkatlas.MapStyles;
import dev.chunkatlas.Settings;
import dev.chunkatlas.StillLight;
import dev.chunkatlas.engine.Background;
import dev.chunkatlas.engine.CloudSky;
import dev.chunkatlas.engine.Hours;
import dev.chunkatlas.engine.LiveLand;
import dev.chunkatlas.engine.LiveNumbers;
import dev.chunkatlas.engine.LiveTurns;
import dev.chunkatlas.engine.LookColours;
import dev.chunkatlas.engine.Motion;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.port.CardPicture;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Tex;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

final class LiveLight {
   private static final LiveTurns TURNS = new LiveTurns(4);
   static final double[] TIMES = {-1.0, 6.7, 12.5, 18.0, 0.0};
   private static final int SMALL = 32;
   static double tourSecond = -1.0;
   static long tourSpent;
   static int tourSuns;

   static boolean tourBare;
   static boolean tourMoving;
   static int tourTimes = 1;

   static boolean tourNoSky;

   private record Under(double cover, boolean water) {
      static final Under NOTHING = new Under(-1.0, false);

      int rows() {
         return this.water ? CloudSky.SIDE + 1 + Motion.SIDE : CloudSky.SIDE + 1;
      }

      Tex make() {
         int[] all = new int[CloudSky.SIDE * this.rows()];
         if (this.cover >= 0.0) {
            System.arraycopy(CloudSky.picture(this.cover), 0, all, CloudSky.SIDE, CloudSky.SIDE * CloudSky.SIDE);
         }

         if (this.water) {
            int[] patterns = Motion.patterns(Style.classic());
            for (int row = 0; row < Motion.SIDE; row++) {
               System.arraycopy(patterns, row * Motion.SIDE, all, CloudSky.SIDE * (CloudSky.SIDE + 1 + row), Motion.SIDE);
            }
         }

         Tex t = Tex.create("Chunk Atlas map light", CloudSky.SIDE, this.rows());
         t.putAbgr(all);
         return t;
      }
   }

   private static Tex numbers;
   private static Under under = Under.NOTHING;
   private static int[] sent;
   private static CompletableFuture<Tex> coming;
   private static Under comingUnder;
   private static Tex aloneNumbers;
   private static int[] aloneSent;
   private static CardPicture plain;
   private static CardPicture shared;
   private static long sun;
   private static long still;
   private static double clock;
   private static long before;
   private static boolean full;

   private LiveLight() {
   }

   static void opened() {
      full = false;
      if (coming != null && coming.isCompletedExceptionally()) {
         coming = null;
      }
   }

   static void closed() {
      shared = drop(shared);
      numbers = drop(numbers);
      under = Under.NOTHING;
      aloneNumbers = drop(aloneNumbers);
      if (coming != null) {
         coming.thenAccept(Tex::close);
         coming = null;
      }
   }

   static final class Region implements AutoCloseable {
      private Tex heights;
      private final boolean casts;
      private final boolean own;
      private final long pixels;
      private final int from;
      private final int side;
      private CardPicture lit;
      private long sunOf;
      private CardPicture whole;
      private long wholeOf;

      Region(LiveLand land, int side) {
         this.side = side;
         this.from = land.from;
         this.own = land.painted;
         this.casts = land.heights.length > 0;
         if (this.casts) {
            this.heights = StillLight.heights(land);
         }

         this.pixels = land.air.length + (this.own && Settings.liveLight() > 0 ? 0 : land.heights.length) + (long)side * side * (this.casts ? 2L : 1L);
      }

      long pixels() {
         return this.pixels;
      }

      @Override
      public void close() {
         this.heights = drop(this.heights);
         if (this.lit != null) {
            this.lit.close();
         }

         if (this.whole != null) {
            this.whole.close();
         }
      }
   }

   static boolean can() {
      return !full && Gfx.lights();
   }

   static boolean works() {
      return !tourBare && can();
   }

   static void frame(Minecraft mc, Style painted, LookColours air, boolean sky, boolean under, boolean open, double blockPixels) {
      Style s = MapStyles.live();
      long now = System.nanoTime();
      if (Settings.liveLight() > 0 && Settings.motion() && (mc.isWindowActive() || tourMoving)) {
         clock += Math.min(0.1, (now - before) / 1.0E9) * s.get(Style.LIVE_SPEED);
      }

      before = now;
      TURNS.frame();
      int[] to;
      double hour = StillLight.hour(mc, Settings.lookBits(), under);
      if (Settings.liveLight() == 0) {
         nothingUnder();
         to = still(painted, air, sky, hour);
      } else if (painted.isOwnBare()) {
         to = ownNumbers(painted.own(), air, sky && open, blockPixels);
      } else {
         to = numbers(hour, painted.get(Style.LEAN), sky, open, blockPixels, () -> under(new Under(s.get(Style.CLOUD_COVER), false)));
      }

      if (numbers == null) {
         sent = null;
         numbers = Tex.create("Chunk Atlas map light", LiveNumbers.MANY, 1);
      }

      sent = send(numbers, sent, to);
   }

   static void alone(Minecraft mc, Style painted, LookColours air, boolean sky, boolean under) {
      int[] to = still(painted, air, sky, StillLight.hour(mc, Settings.lookBits(), under));
      if (aloneNumbers == null) {
         aloneSent = null;
         aloneNumbers = Tex.create("Chunk Atlas land light", LiveNumbers.MANY, 1);
      }

      aloneSent = send(aloneNumbers, aloneSent, to);
   }

   private static int[] send(Tex numbers, int[] sent, int[] to) {
      if (!Arrays.equals(to, sent)) {
         numbers.putAbgr(to);
         numbers.upload(0, 0, LiveNumbers.MANY, 1);
      }

      return to;
   }

   private static int[] still(Style painted, LookColours air, boolean sky, double hour) {
      int[] to = LiveNumbers.still(MapStyles.live(), painted, air, sky, hour, Math.max(0.0, tourSecond), 0.0, 0);
      still = Arrays.hashCode(to) * 2L + 1L;
      sun = painted.isOwnBare() ? sun(painted.own()) : sun(MapStyles.live().light(sky ? LiveTurns.still(hour) : -1.0), painted.get(Style.LEAN), sky);
      return to;
   }

   private static long sun(double[] there, double lean, boolean sky) {
      int way = Hours.SUN.at();
      return Arrays.hashCode(new double[]{there[way], there[way + 1], there[way + 2], lean, sky ? 1.0 : 2.0}) * 2L + 1L;
   }

   private static long sun(Style own) {
      return own.hashCode() * 2L + 1L;
   }

   private static int[] numbers(double hour, double lean, boolean sky, boolean open, double blockPixels, BooleanSupplier clouds) {
      Style s = MapStyles.live();
      double step = LiveTurns.still(hour);
      double[] there = s.light(sky ? step : -1.0);
      double[] light = sky ? s.light(hour) : there.clone();
      CloudSky.Shown shown = CloudSky.shown(s, open && clouded(), blockPixels);
      light[Hours.CLOUDS.at()] *= shown.drawn();
      double drift = shown.shadows();
      if (drift == 0.0) {
         light[Hours.CLOUD_SHADOWS.at()] = 0.0;
      }

      if (!CloudSky.needed(light[Hours.CLOUDS.at()], light[Hours.CLOUD_SHADOWS.at()] * drift)) {
         nothingUnder();
      } else if (!clouds.getAsBoolean()) {
         light[Hours.CLOUDS.at()] = 0.0;
         light[Hours.CLOUD_SHADOWS.at()] = 0.0;
      }

      LiveNumbers.Moving moving = new LiveNumbers.Moving(
         tourSecond >= 0.0 ? tourSecond : clock, s.get(Style.LIVE_WATER), Settings.liveLight() < 2 ? 0.0 : s.get(Style.LIVE_WIND), drift
      );
      int[] to = LiveNumbers.of(s, light, there, sky, lean, moving);
      sun = sun(there, lean, sky);
      return to;
   }

   private static boolean clouded() {
      return Settings.clouds() && !tourNoSky;
   }

   private static int[] ownNumbers(Style own, LookColours air, boolean open, double blockPixels) {
      Style s = MapStyles.live();
      CloudSky.Shown shown = CloudSky.shown(s, open && clouded(), blockPixels);
      double much = shown.shadows();
      double drawn = much == 0.0 ? 0.0 : shown.drawn();
      double water = blockPixels >= 1.0 ? MapStyles.water() : 0.0;
      Under wanted = new Under(CloudSky.needed(drawn, much) ? s.get(Style.CLOUD_COVER) : -1.0, water > 0.0);
      if (wanted.equals(Under.NOTHING)) {
         nothingUnder();
      } else if (!under(wanted)) {
         drawn = 0.0;
         much = 0.0;
         water = 0.0;
      }

      double second = tourSecond >= 0.0 ? tourSecond : clock;
      int step = WaterMotion.tourStep >= 0 ? WaterMotion.tourStep : Motion.step((long)(second * 1.0E9), MapStyles.waterSpeed());
      double wind = Settings.liveLight() > 1 && Settings.motion() ? s.get(Style.LIVE_WIND) : 0.0;
      int[] to = LiveNumbers.of(own, air, new LiveNumbers.Moving(second, water, wind, much), drawn, step);
      sun = sun(own);
      return to;
   }

   private static void nothingUnder() {
      if (numbers != null && numbers.height() > 1) {
         numbers = drop(numbers);
         under = Under.NOTHING;
      }
   }

   private static boolean under(Under wanted) {
      if (numbers != null && under.equals(wanted)) {
         return true;
      }

      boolean some = numbers != null && numbers.height() > 1 && under.water() == wanted.water() && under.cover() >= 0.0 == wanted.cover() >= 0.0;
      if (coming == null || !wanted.equals(comingUnder)) {
         if (coming != null) {
            coming.thenAccept(Tex::close);
         }

         comingUnder = wanted;
         coming = CompletableFuture.supplyAsync(wanted::make, Background::start);
      } else if (coming.isDone() && !coming.isCompletedExceptionally()) {
         drop(numbers);
         numbers = coming.join();
         sent = null;
         under = wanted;
         coming = null;
         return true;
      }

      return some;
   }

   static void prepare(Region r, Tex land, int place) {
      prepare(r, land, place, numbers);
   }

   static void prepareAlone(Region r, Tex land, int place) {
      prepare(r, land, place, aloneNumbers);
   }

   private static void prepare(Region r, Tex land, int place, Tex numbers) {
      if (Settings.liveLight() == 0) {
         if (!TURNS.due(r.wholeOf, still, r.lit != null)) {
            return;
         }

         r.whole = fitting(r.whole, r.side);
         if (r.own && r.lit != null && r.whole != null) {
            Gfx.lit(r.whole, land, r.lit, numbers, place);
            r.wholeOf = still;
            return;
         }

         shared = fitting(shared, r.side);
         if (shared != null && r.whole != null) {
            StillLight.draw(r.whole, shared, land, r.heights, r.from, numbers, place);
            r.wholeOf = still;
            r.lit = drop(r.lit);
            r.sunOf = 0L;
            tourSuns++;
         }

         return;
      }

      if (r.own) {
         if (r.heights != null && TURNS.due(0L, sun, r.whole != null)) {
            r.lit = fitting(r.lit, r.side);
            if (r.lit != null) {
               Gfx.sunlight(r.lit, land, r.heights, numbers, r.from);
               r.heights = drop(r.heights);
               tourSuns++;
            }
         }

         if (r.whole != null && (r.lit != null || !r.casts)) {
            r.whole = drop(r.whole);
            r.wholeOf = 0L;
         }

         return;
      }

      shared = drop(shared);
      if (!TURNS.due(r.sunOf, sun, r.whole != null)) {
         return;
      }

      r.lit = fitting(r.lit, r.side);
      if (r.lit != null) {
         Gfx.sunlight(r.lit, land, r.heights, numbers, r.from);
         r.sunOf = sun;
         r.whole = drop(r.whole);
         r.wholeOf = 0L;
         tourSuns++;
      }
   }

   private static Tex drop(Tex t) {
      if (t != null) {
         t.close();
      }

      return null;
   }

   private static CardPicture drop(CardPicture p) {
      if (p != null) {
         p.close();
      }

      return null;
   }

   private static CardPicture fitting(CardPicture p, int side) {
      if (p != null && p.side() == side) {
         return p;
      }

      drop(p);
      CardPicture made = CardPicture.create(side);
      if (made == null && !full) {
         full = true;
         LoggerFactory.getLogger("Chunk Atlas").warn(CardPicture.noMemory()
            ? "There is no graphics memory left for the light on the map: the land shows without light"
            : "The graphics card could not make a picture for the light on the map: the land shows without light");
      }

      return made;
   }

   static void draw(Gfx g, Region r, Tex land, int place, int x, int y, float u, float v, int w, int h, int regionW, int regionH) {
      for (int i = 0; i < tourTimes; i++) {
         once(g, r, land, numbers, place, x, y, u, v, w, h, regionW, regionH);
      }
   }

   static void drawAlone(Gfx g, Region r, Tex land, int place, int x, int y, int w, int h, int regionW, int regionH) {
      once(g, r, land, aloneNumbers, place, x, y, 0.0F, 0.0F, w, h, regionW, regionH);
   }

   private static void once(Gfx g, Region r, Tex land, Tex numbers, int place, int x, int y, float u, float v, int w, int h, int regionW, int regionH) {
      int side = land.width();
      if (r != null && r.whole != null && (Settings.liveLight() == 0 || r.lit == null)) {
         g.blit(r.whole, x, y, u, v, w, h, regionW, regionH);
         return;
      }

      CardPicture lit = r == null || !r.casts ? plain : r.lit;
      if (lit == null) {
         g.blit(land, x, y, u, v, w, h, regionW, regionH, side, land.height());
      } else {
         g.live(land, lit, numbers, x, y, u, v, w, h, regionW, regionH, side, place);
      }
   }

   static void preparePlain() {
      if (plain == null) {
         plain = fitting(null, SMALL);
         if (plain != null) {
            plain.fill(1.0F, 0.0F, 0.5F, 1.0F);
         }
      }
   }
}
