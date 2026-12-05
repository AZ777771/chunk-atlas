package dev.chunkatlas.gui;

import dev.chunkatlas.LightSheet;
import dev.chunkatlas.MapStyles;
import dev.chunkatlas.Settings;
import dev.chunkatlas.StillLight;
import dev.chunkatlas.engine.Background;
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

   static final class Sheet {
      private final String label;
      Tex numbers;
      private int[] sent;
      private CompletableFuture<Tex> coming;
      long sun;

      Sheet(String label) {
         this.label = label;
      }

      boolean send(int[] to) {
         if (this.numbers == null) {
            this.sent = null;
            this.numbers = Tex.create(this.label, LiveNumbers.MANY, 1);
         }

         boolean others = !Arrays.equals(to, this.sent);
         this.sent = LiveLight.send(this.numbers, this.sent, to);
         return others;
      }

      private void nothingUnder() {
         if (this.numbers != null && this.numbers.height() > 1) {
            this.numbers = drop(this.numbers);
         }
      }

      private boolean under(boolean wanted) {
         if (!wanted) {
            this.nothingUnder();
            return false;
         } else if (this.numbers != null && this.numbers.height() > 1) {
            return true;
         } else if (this.coming == null) {
            this.coming = CompletableFuture.supplyAsync(() -> LightSheet.make(this.label), Background::start);
         } else if (this.coming.isDone() && !this.coming.isCompletedExceptionally()) {
            drop(this.numbers);
            this.numbers = this.coming.join();
            this.sent = null;
            this.coming = null;
            return true;
         }

         return false;
      }

      void again() {
         if (this.coming != null && this.coming.isCompletedExceptionally()) {
            this.coming = null;
         }
      }

      void close() {
         this.numbers = drop(this.numbers);
         if (this.coming != null) {
            this.coming.thenAccept(Tex::close);
            this.coming = null;
         }
      }
   }

   private static final Sheet MAP = new Sheet("Chunk Atlas map light");
   private static Tex aloneNumbers;
   private static int[] aloneSent;
   private static CardPicture plain;
   private static CardPicture shared;
   private static long still;
   private static double clock;
   private static long before;
   private static boolean full;

   private LiveLight() {
   }

   static void opened() {
      full = false;
      MAP.again();
   }

   static void closed() {
      LightTrace.closed();
      shared = drop(shared);
      MAP.close();
      aloneNumbers = drop(aloneNumbers);
   }

   static final class Region implements AutoCloseable {
      private Tex heights;
      private final boolean casts;
      private final boolean own;
      private final LightTrace.Region traced;
      private final long pixels;
      private final int from;
      private final int side;
      private final double lean = MapStyles.now().get(Style.LEAN);
      private CardPicture lit;
      private long sunOf;
      private CardPicture whole;
      final MapWeather.Region weather;
      private long wholeOf;

      Region(LiveLand land, int side, int[] argb) {
         this.side = side;
         this.from = land.from;
         this.own = land.painted;
         this.casts = land.heights.length > 0;
         this.weather = new MapWeather.Region(land, side);
         if (this.casts) {
            this.heights = StillLight.heights(land);
         }

         boolean traces = this.casts && MapStyles.now().get(Style.PATH_LIGHT) > 0.0;
         this.traced = traces ? new LightTrace.Region(land, side, argb) : null;
         this.pixels = land.air.length + (this.own && !traces && Settings.liveLight() > 0 && !MapWeather.flashes() ? 0 : land.heights.length)
            + (long)side * side * (traces && Settings.quality() > 0 ? 5L : this.casts ? 2L : 1L);
      }

      void after(Region r) {
         if (this.traced != null && r.traced != null && r.lit != null && r.lit.keeps() && r.lean == MapStyles.now().get(Style.LEAN)) {
            this.traced.after(r.traced, r.lit);
            r.lit = null;
         }
      }

      long pixels() {
         return this.pixels;
      }

      Tex heights() {
         return this.heights;
      }

      int from() {
         return this.from;
      }

      boolean lacksHeights() {
         return this.casts && this.heights == null && MapWeather.flashes();
      }

      @Override
      public void close() {
         this.weather.close();
         this.heights = drop(this.heights);
         if (this.lit != null) {
            this.lit.close();
         }

         if (this.whole != null) {
            this.whole.close();
         }

         if (this.traced != null) {
            this.traced.close();
         }
      }
   }

   static double seconds() {
      return tourSecond >= 0.0 ? tourSecond : clock;
   }

   static boolean can() {
      return !full && Gfx.lights();
   }

   static boolean works() {
      return !tourBare && can();
   }

   static final double[] FAIR = {0.0, 0.0};

   static void frame(Minecraft mc, Style painted, LookColours air, boolean sky, boolean under, double clouds, double blockPixels, double[] overcast) {
      Style s = MapStyles.live();
      tick(mc);
      TURNS.frame();
      int[] to;
      double hour = StillLight.hour(mc, Settings.lookBits(), under);
      double zoom = blockPixels / mc.getWindow().getGuiScale();
      boolean close = LightTrace.frame(painted.isOwnBare() ? painted.own() : s, painted.isOwnBare() ? 0.0 : LiveTurns.still(hour), zoom, overcast[0]);
      if (Settings.liveLight() == 0) {
         MAP.nothingUnder();
         to = still(painted, air, sky, hour);
      } else {
         to = moving(MAP, s, painted, air, sky, hour, clouds, blockPixels, zoom, seconds());
      }

      to = close ? LiveNumbers.closer(to) : to;
      MAP.send(LiveNumbers.overcast(to, overcast[0], overcast[1]));
   }

   static void tick(Minecraft mc) {
      long now = System.nanoTime();
      if (Settings.liveLight() > 0 && Settings.motion() && (mc.isWindowActive() || tourMoving)) {
         clock += Math.min(0.1, (now - before) / 1.0E9) * MapStyles.live().get(Style.LIVE_SPEED);
      }

      before = now;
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
      MAP.sun = sun(MapStyles.live(), painted, sky, hour);
      return to;
   }

   static long sun(Style s, Style painted, boolean sky, double hour) {
      return painted.isOwnBare() ? sun(painted.own()) : sun(s.light(sky ? LiveTurns.still(hour) : -1.0), painted.get(Style.LEAN), sky);
   }

   private static long sun(double[] there, double lean, boolean sky) {
      int way = Hours.SUN.at();
      return Arrays.hashCode(new double[]{there[way], there[way + 1], there[way + 2], lean, sky ? 1.0 : 2.0}) * 2L + 1L;
   }

   private static long sun(Style own) {
      return own.hashCode() * 2L + 1L;
   }

   static int[] moving(Sheet sheet, Style s, Style painted, LookColours air, boolean sky, double hour, double clouds, double blockPixels, double zoom, double second) {
      LiveNumbers.Features f = LiveNumbers.Features.of(s, clouds, blockPixels, zoom);
      if (painted.isOwnBare()) {
         return own(sheet, s, LiveNumbers.at(s, painted.own(), hour), air, sky ? clouds : Double.NaN, blockPixels, f, second);
      }

      double lean = painted.get(Style.LEAN);
      double[] there = s.light(sky ? LiveTurns.still(hour) : -1.0);
      double[] light = sky ? s.light(hour) : there.clone();
      boolean some = !Double.isNaN(clouds) && !tourNoSky;
      double drawn = some ? light[Hours.CLOUDS.at()] * s.get(Style.CLOUDS) * (1.0 - s.get(Style.CLOUD_THROUGH)) : 0.0;
      double shadows = some && light[Hours.CLOUD_SHADOWS.at()] > 0.0 ? s.get(Style.LIVE_CLOUDS) : 0.0;
      if (!sheet.under(drawn > 0.0 || shadows > 0.0 || f.shore() > 0.0)) {
         drawn = 0.0;
         shadows = 0.0;
         f = f.withoutShore();
      }

      light[Hours.CLOUDS.at()] = drawn;
      int[] to = LiveNumbers.of(s, light, there, sky, lean, new LiveNumbers.Moving(second, s.get(Style.LIVE_WATER), Settings.liveLight() < 2 ? 0.0 : s.get(Style.LIVE_WIND), shadows));
      sheet.sun = sun(there, lean, sky);
      return LiveNumbers.with(to, f, second);
   }

   private static int[] own(Sheet sheet, Style s, Style own, LookColours air, double clouds, double blockPixels, LiveNumbers.Features f, double second) {
      boolean some = !Double.isNaN(clouds) && !tourNoSky;
      double drawn = some ? s.get(Style.CLOUDS) * (1.0 - s.get(Style.CLOUD_THROUGH)) : 0.0;
      double shadows = some ? s.get(Style.LIVE_CLOUDS) : 0.0;
      double water = s.get(Style.MOTION_WATER) * LiveNumbers.Features.moves(blockPixels);
      if (!sheet.under(drawn > 0.0 || shadows > 0.0 || f.shore() > 0.0 || water > 0.0)) {
         drawn = 0.0;
         shadows = 0.0;
         water = 0.0;
         f = f.withoutShore();
      }

      int step = WaterMotion.tourStep >= 0 ? WaterMotion.tourStep : Motion.step((long)(second * 1.0E9), MapStyles.waterSpeed());
      double wind = Settings.liveLight() > 1 && Settings.motion() ? s.get(Style.LIVE_WIND) : 0.0;
      int[] to = LiveNumbers.of(own, air, new LiveNumbers.Moving(second, water, wind, shadows), drawn, step);
      sheet.sun = sun(own);
      return LiveNumbers.with(to, f, second);
   }

   static CardPicture sunIn(Region r) {
      return r == null ? null : r.lit;
   }

   static void prepare(Region r, Tex land, int place) {
      prepare(r, land, place, MAP.numbers);
   }

   static void prepareAlone(Region r, Tex land, int place) {
      prepare(r, land, place, aloneNumbers);
   }

   private static void prepare(Region r, Tex land, int place, Tex numbers) {
      boolean traces = r.traced != null && LightTrace.on(r.side);
      if (r.traced != null && r.lit != null && r.lit.keeps() != traces && Settings.liveLight() > 0) {
         r.lit = drop(r.lit);
         r.sunOf = 0L;
         r.traced.close();
      }

      if (Settings.liveLight() == 0) {
         if (!TURNS.due(r.wholeOf, still, r.lit != null)) {
            return;
         }

         r.whole = fitting(r.whole, r.side);
         if (r.own && r.lit != null && !r.lit.keeps() && r.whole != null) {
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

      if (traces && r.lit == null && r.heights != null && r.whole == null && !LightTrace.turn(r.traced)) {
         return;
      }

      if (r.own) {
         if (r.heights != null && r.sunOf == 0L && TURNS.due(0L, MAP.sun, r.whole != null)) {
            r.lit = fitting(r.lit, r.side, traces);
            if (r.lit != null) {
               Gfx.sunlight(r.lit, land, r.heights, numbers, r.from);
               r.sunOf = MAP.sun;
               tourSuns++;
            }
         }

         if (traces && r.lit != null) {
            LightTrace.seen(r.traced, r.lit, land, r.heights, numbers);
         } else if (r.traced == null && r.lit != null && !MapWeather.flashes()) {
            r.heights = drop(r.heights);
         }

         if (r.whole != null && (r.lit != null || !r.casts)) {
            r.whole = drop(r.whole);
            r.wholeOf = 0L;
         }

         return;
      }

      shared = drop(shared);
      if (TURNS.due(r.sunOf, MAP.sun, r.whole != null)) {
         known(r, land, numbers, traces);
      }

      if (traces && r.lit != null) {
         LightTrace.seen(r.traced, r.lit, land, r.heights, numbers);
      }
   }

   private static void known(Region r, Tex land, Tex numbers, boolean traces) {
      r.lit = fitting(r.lit, r.side, traces);
      if (r.lit != null) {
         Gfx.sunlight(r.lit, land, r.heights, numbers, r.from);
         r.sunOf = MAP.sun;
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

   private static CardPicture fitting(CardPicture p, int side, boolean keeps) {
      CardPicture made = keeps && (p == null || !p.keeps()) ? LightTrace.picture(side) : null;
      if (made != null) {
         drop(p);
         return made;
      }

      return fitting(p, side);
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
         once(g, r, land, MAP.numbers, place, x, y, u, v, w, h, regionW, regionH);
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
