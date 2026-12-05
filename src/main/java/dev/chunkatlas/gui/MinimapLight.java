package dev.chunkatlas.gui;

import dev.chunkatlas.GameColours;
import dev.chunkatlas.GameWeather;
import dev.chunkatlas.MapStyles;
import dev.chunkatlas.Settings;
import dev.chunkatlas.StillLight;
import dev.chunkatlas.engine.BiomeSky;
import dev.chunkatlas.engine.EndFlash;
import dev.chunkatlas.engine.Hours;
import dev.chunkatlas.engine.LiveNumbers;
import dev.chunkatlas.engine.LiveTurns;
import dev.chunkatlas.engine.LookColours;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.engine.Weather;
import dev.chunkatlas.port.Tex;
import java.util.Arrays;
import java.util.function.IntBinaryOperator;
import net.minecraft.client.Minecraft;

public final class MinimapLight implements AutoCloseable {
   private static final long EACH = 50_000_000L;

   public record Land(Style painted, LookColours air, boolean sky, double clouds, String dimension, boolean under) {
   }

   public record On(boolean live, boolean waves, boolean clouds, boolean weather, boolean flicker) {
   }

   private record Scene(Land land, On on, Style look, int level, double blockPixels, int liveLight) {
   }

   private final LiveLight.Sheet sheet = new LiveLight.Sheet("Chunk Atlas minimap light");
   private Scene scene;
   private Style of;
   private On onOf;
   private Style look;
   private long last;
   private double[] sun = {0.0, 0.0};
   private Tex weather;
   private int[] weatherSent;
   private Weather.Shown shown = Weather.Shown.NOTHING;
   private BiomeSky sky;
   private EndFlash flash;
   private long bolt;
   private double[] boltAt;

   private Style look(On on) {
      Style s = MapStyles.live();
      if (s != this.of || !on.equals(this.onOf)) {
         this.of = s;
         this.onOf = on;
         s = s.with(Style.PATH_LIGHT, 0.0).with(Style.PATH_MIRROR, 0.0).with(Style.LIVE_WIND, 0.0).with(Style.CLOUDS, on.clouds() ? s.get(Style.CLOUDS) * s.get(Style.MINIMAP_CLOUDS) : 0.0);
         s = on.clouds() ? s : s.with(Style.LIVE_CLOUDS, 0.0);
         s = on.waves() ? s : s.with(Style.LIVE_WAVES, 0.0).with(Style.SHORE_LINES, 0.0).with(Style.LIVE_WATER, 0.0).with(Style.MOTION_WATER, 0.0);
         this.look = on.flicker() ? s : s.with(Style.LIVE_SHIMMER, 0.0);
      }

      return this.look;
   }

   public boolean frame(Minecraft mc, Land land, On on, int level, double blockPixels, double[] view, IntBinaryOperator falls) {
      LiveLight.tick(mc);
      Style s = this.look(on);
      Scene now = new Scene(land, on, s, level, blockPixels, Settings.liveLight());
      long nanos = System.nanoTime();
      if (now.equals(this.scene) && nanos - this.last < EACH) {
         return false;
      }

      this.scene = now;
      this.last = nanos;
      boolean live = on.live() && Settings.liveLight() > 0;
      double hour = StillLight.hour(mc, Settings.lookBits(), land.under());
      double clouds = land.under() ? Double.NaN : land.clouds();
      int[] to;
      if (live) {
         to = LiveLight.moving(this.sheet, s, land.painted(), land.air(), land.sky(), hour, clouds, blockPixels, 1.0, moves(s, land, hour, clouds) ? LiveLight.seconds() : 0.0);
      } else {
         to = LiveNumbers.still(s, land.painted(), land.air(), land.sky(), hour, 0.0, 0.0, 0);
         this.sheet.sun = LiveLight.sun(s, land.painted(), land.sky(), hour);
      }

      double[] way = LiveNumbers.sun(to);
      this.sun = new double[]{way[0], way[2]};
      double[] overcast = live && on.weather() ? MapWeather.overcast(mc, land.dimension(), true, land.under()) : LiveLight.FAIR;
      boolean others = this.sheet.send(LiveNumbers.repeating(LiveNumbers.overcast(to, overcast[0], overcast[1]), level));
      return this.weather(mc, land, live && on.weather() ? GameWeather.on() : Weather.On.NOTHING, s, hour, level, blockPixels, view, falls) || others;
   }

   private static boolean moves(Style s, Land land, double hour, double clouds) {
      boolean own = land.painted().isOwnBare();
      boolean sky = !Double.isNaN(clouds) && s.get(Style.CLOUDS) + s.get(Style.LIVE_CLOUDS) > 0.0;
      return sky || s.get(Style.LIVE_WAVES) + s.get(Style.SHORE_LINES) + s.get(Style.LIVE_SHIMMER) + s.get(own ? Style.MOTION_WATER : Style.LIVE_WATER) > 0.0
         || !own && s.light(land.sky() ? hour : -1.0)[Hours.MIST.at()] > 0.0;
   }

   private boolean weather(Minecraft mc, Land land, Weather.On on, Style s, double lightHour, int level, double blockPixels, double[] view, IntBinaryOperator falls) {
      boolean had = this.weathers();
      this.shown = Weather.Shown.NOTHING;
      this.flash = null;
      this.sky = on.equals(Weather.On.NOTHING) ? null : GameColours.get().sky(land.dimension());
      if (this.sky == null) {
         return had;
      }

      Weather.Now now = GameWeather.now(mc, land.dimension());
      double hour = GameWeather.hour(mc, land.painted(), Settings.lookBits(), land.under());
      this.shown = Weather.shown(s, on, now, this.sky, hour, land.under(), GameWeather.hidesFlashes(mc), blockPixels);
      if (this.shown.bolt() != this.bolt) {
         this.bolt = this.shown.bolt();
         this.boltAt = this.bolt == 0L ? null : MapWeather.place(this.bolt, view, falls);
      }

      this.shown = this.boltAt == null ? this.shown.withoutBolt() : this.shown;
      if (!this.weathers()) {
         return had;
      }

      this.flash = this.shown.flash() > 0.0 ? EndFlash.at(now.time()) : null;
      double light = Weather.light(s, s.light(land.sky() ? LiveTurns.still(lightHour) : -1.0), land.painted().isOwnBare() ? land.painted().own() : null);
      LiveNumbers.Features f = LiveNumbers.Features.of(s, Double.NaN, blockPixels, 1.0);
      int[] to = LiveNumbers.repeating(Weather.of(s, land.painted(), this.shown, this.sky, this.flash, f, LiveLight.seconds(), light, this.boltAt == null ? 0.0 : this.boltAt[0],
         this.boltAt == null ? 0.0 : this.boltAt[1]), level);
      if (this.weather == null) {
         this.weatherSent = null;
         this.weather = Tex.create("Chunk Atlas minimap weather", LiveNumbers.MANY, 1);
      }

      if (Arrays.equals(to, this.weatherSent)) {
         return !had;
      }

      this.weatherSent = to;
      this.weather.putAbgr(to);
      this.weather.upload();
      return true;
   }

   public boolean weathers() {
      return this.shown.any() || this.shown.flash() > 0.0;
   }

   public Weather.Shown shown() {
      return this.shown;
   }

   public BiomeSky sky() {
      return this.sky;
   }

   public long flash() {
      return this.flash == null ? 0L : this.flash.number() + 1L;
   }

   public Tex numbers() {
      return this.sheet.numbers;
   }

   public Tex weatherNumbers() {
      return this.weather;
   }

   public long sun() {
      return this.sheet.sun;
   }

   public double[] way() {
      return this.sun;
   }

   @Override
   public void close() {
      this.sheet.close();
      this.scene = null;
      this.shown = Weather.Shown.NOTHING;
      if (this.weather != null) {
         this.weather.close();
         this.weather = null;
      }
   }
}
