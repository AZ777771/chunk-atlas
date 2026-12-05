package dev.chunkatlas.gui;

import dev.chunkatlas.GameColours;
import dev.chunkatlas.GameWeather;
import dev.chunkatlas.MapStyles;
import dev.chunkatlas.Settings;
import dev.chunkatlas.engine.Background;
import dev.chunkatlas.engine.BiomeSky;
import dev.chunkatlas.engine.EndFlash;
import dev.chunkatlas.engine.LiveLand;
import dev.chunkatlas.engine.LiveNumbers;
import dev.chunkatlas.engine.LiveTurns;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.engine.Weather;
import dev.chunkatlas.port.CardPicture;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Tex;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.IntBinaryOperator;
import net.minecraft.client.Minecraft;

final class MapWeather {
   private static final LiveTurns TURNS = new LiveTurns(4);
   private static final int TRIES = 16;

   private static Weather.Shown shown = Weather.Shown.NOTHING;
   private static BiomeSky sky;
   private static EndFlash flash;
   private static Tex numbers;
   private static int[] sent;
   private static CardPicture everywhere;
   private static long bolt;
   private static double[] boltAt;

   static long tourSpent;

   private MapWeather() {
   }

   static final class Region implements AutoCloseable {
      private final int[] squares;
      private final int across;
      private final int side;
      private BiomeSky of;
      private int kinds;
      private Tex tex;
      private CompletableFuture<int[]> coming;
      private CardPicture flash;
      private long flashOf;

      Region(LiveLand land, int side) {
         this.squares = land.squares;
         this.across = (int)Math.round(Math.sqrt(land.squares.length));
         this.side = side;
      }

      private int falls(int x, int z) {
         return this.squares.length == 0 || sky == null ? 0 : sky.falls(LiveLand.biome(this.squares[z * this.across / 512 * this.across + x * this.across / 512]), x, 64, z);
      }

      private void dropFlash() {
         if (this.flash != null) {
            this.flash.close();
            this.flash = null;
         }

         this.flashOf = 0L;
      }

      @Override
      public void close() {
         this.tex = drop(this.tex);
         this.dropFlash();
      }
   }

   static boolean flashes() {
      return sky != null && sky.ownSky() && Settings.flashes();
   }

   static boolean any() {
      return shown.any() || shown.flash() > 0.0;
   }

   static void none() {
      shown = Weather.Shown.NOTHING;
      flash = null;
   }

   static void closed() {
      none();
      sky = null;
      numbers = drop(numbers);
      sent = null;
      if (everywhere != null) {
         everywhere.close();
         everywhere = null;
      }
   }

   private static Tex drop(Tex t) {
      if (t != null) {
         t.close();
      }

      return null;
   }

   static double[] overcast(Minecraft mc, String dimension, boolean playing, boolean under) {
      Weather.On on = GameWeather.on();
      Weather.Now now = on.rain() && (playing || GameWeather.tour != null) ? GameWeather.now(mc, dimension) : Weather.Now.NOTHING;
      BiomeSky of = now.rain() > 0.0 ? GameColours.get().sky(dimension) : null;
      return of == null ? LiveLight.FAIR : Weather.overcast(MapStyles.live(), on, now, of, under);
   }

   static void frame(Minecraft mc, Style painted, String dimension, boolean playing, boolean sun, boolean under, double blockPixels, double[] view, BiFunction<Integer, Integer, LiveLight.Region> regions) {
      Weather.On on = GameWeather.on();
      none();
      sky = on.equals(Weather.On.NOTHING) ? null : GameColours.get().sky(dimension);
      if (sky == null) {
         return;
      }

      Style look = MapStyles.live();
      Weather.Now now = playing || GameWeather.tour != null ? GameWeather.now(mc, dimension) : Weather.Now.NOTHING;
      double hour = GameWeather.hour(mc, painted, Settings.lookBits(), under);
      shown = Weather.shown(look, on, now, sky, hour, under, GameWeather.hidesFlashes(mc), blockPixels);
      if (shown.bolt() != bolt) {
         bolt = shown.bolt();
         boltAt = bolt == 0L ? null : place(bolt, view, (x, z) -> {
            LiveLight.Region in = regions.apply(x >> 9, z >> 9);
            return in == null ? 0 : in.weather.falls(x & 511, z & 511);
         });
      }

      shown = boltAt == null ? shown.withoutBolt() : shown;
      if (!any()) {
         return;
      }

      TURNS.frame();
      flash = shown.flash() > 0.0 ? EndFlash.at(now.time()) : null;
      double light = Weather.light(look, look.light(sun ? LiveTurns.still(hour) : -1.0), painted.isOwnBare() ? painted.own() : null);
      LiveNumbers.Features f = LiveNumbers.Features.of(look, Double.NaN, blockPixels, blockPixels / mc.getWindow().getGuiScale());
      int[] to = Weather.of(look, painted, shown, sky, flash, f, LiveLight.seconds(), light, boltAt == null ? 0.0 : boltAt[0], boltAt == null ? 0.0 : boltAt[1]);
      if (numbers == null) {
         sent = null;
         numbers = Tex.create("Chunk Atlas map weather", LiveNumbers.MANY, 1);
      }

      if (!Arrays.equals(to, sent)) {
         sent = to;
         numbers.putAbgr(to);
         numbers.upload();
      }
   }

   static double[] place(long bolt, double[] view, IntBinaryOperator falls) {
      Random r = new Random(bolt * 31L);
      for (int i = 0; i < TRIES; i++) {
         int x = (int)Math.floor(view[0] + (view[2] - view[0]) * (0.15 + 0.7 * r.nextDouble()));
         int z = (int)Math.floor(view[1] + (view[3] - view[1]) * (0.35 + 0.5 * r.nextDouble()));
         if (falls.applyAsInt(x, z) == 1) {
            return new double[]{x, z};
         }
      }

      return null;
   }

   static void prepare(LiveLight.Region live, Tex land, int rx, int rz) {
      Region r = live.weather;
      if (r.of != sky) {
         r.of = sky;
         r.tex = drop(r.tex);
         r.coming = null;
         r.kinds = sky.kinds(r.squares);
      }

      if (r.tex == null && r.squares.length > 0 && shown.over(r.kinds)) {
         if (r.coming == null) {
            BiomeSky of = sky;
            r.coming = CompletableFuture.supplyAsync(() -> of.picture(r.squares, r.across, rx, rz), Background::start);
         } else if (r.coming.isDone() && !r.coming.isCompletedExceptionally()) {
            r.tex = Tex.create("Chunk Atlas map biomes", r.across * BiomeSky.EACH, r.across);
            r.tex.putAbgr(r.coming.join());
            r.tex.upload();
            r.coming = null;
         }
      }

      if (flash == null) {
         r.dropFlash();
         return;
      }

      if (everywhere == null) {
         everywhere = CardPicture.create(1);
         if (everywhere != null) {
            everywhere.fill(1.0F, 0.0F, 0.5F, 1.0F);
         }
      }

      long of = flash.number() * 2L + 1L;
      if (live.heights() != null && r.flashOf != of && TURNS.due(r.flashOf, of, true)) {
         r.flash = r.flash == null ? CardPicture.create(r.side) : r.flash;
         if (r.flash != null) {
            Gfx.sunlight(r.flash, land, live.heights(), numbers, live.from());
         }

         r.flashOf = of;
      }
   }

   static void draw(Gfx g, LiveLight.Region live, Tex land, int place, int x, int y, float u, float v, int w, int h, int regionW, int regionH) {
      for (int i = 0; i < LiveLight.tourTimes; i++) {
         once(g, live, land, place, x, y, u, v, w, h, regionW, regionH);
      }
   }

   private static void once(Gfx g, LiveLight.Region live, Tex land, int place, int x, int y, float u, float v, int w, int h, int regionW, int regionH) {
      Region r = live.weather;
      int side = land.width();
      CardPicture lit = flash == null ? null : r.flash == null ? everywhere : r.flash;
      if (lit != null) {
         g.flash(land, lit, numbers, x, y, u, v, w, h, regionW, regionH, side);
      }

      if (r.tex != null && shown.over(r.kinds)) {
         g.weather(land, r.tex, numbers, x, y, u, v, w, h, regionW, regionH, side, place);
      }
   }
}
