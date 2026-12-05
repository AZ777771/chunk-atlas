package dev.chunkatlas.engine;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class Style {
   public static final class Key {
      public final String name;
      public final double normal;
      public final double least;
      public final double most;
      public final boolean colour;
      public final boolean motion;
      private final int at;

      private Key(String name, double normal, double least, double most, boolean colour, boolean motion) {
         this.name = name;
         this.normal = normal;
         this.least = least;
         this.most = most;
         this.colour = colour;
         this.motion = motion;
         this.at = ALL.size();
         ALL.add(this);
      }
   }

   private static final List<Key> ALL = new ArrayList<>();

   public static final Key LEAN = part("lean", 0.5, 1.0);
   public static final Key MAP_TOPS = part("map-tops", 1.0, 1.0);
   public static final Key SUN_EAST = key("sun-east", -0.7, -1.0, 1.0);
   public static final Key SUN_UP = key("sun-up", 0.66, 0.2, 1.0);
   public static final Key SUN_SOUTH = key("sun-south", 0.3, -1.0, 1.0);
   public static final Key FLAT_SUN_SOUTH = key("flat-sun-south", -0.4, -1.0, 1.0);
   public static final Key SHADOWS = part("shadows", 0.0, 1.0);
   public static final Key SHADE_COLOUR = colour("shade-colour", 0x6187BD);
   public static final Key WATER_SHADE = part("water-shade", 0.55, 1.0);
   public static final Key SUN_COLOUR = colour("sun-colour", 0xFFFFFF);
   public static final Key SUN_LIGHT = key("sun-light", 1.05, 0.3, 2.0);
   public static final Key WALLS = key("walls", 0.705, 0.3, 1.2);
   public static final Key SUN_WALLS = key("sun-walls", 1.12, 0.5, 2.0);
   public static final Key LEAF_WALLS = key("leaf-walls", 0.6, 0.2, 1.2);
   public static final Key UNDER = key("under", 0.83, 0.2, 1.2);
   public static final Key WALL_FOOT = key("wall-foot", 0.86, 0.2, 1.0);
   public static final Key COVER_SHADE = part("cover-shade", 0.0, 1.0);
   public static final Key GRASS_SIDES = part("grass-sides", 0.5, 1.0);
   public static final Key GRASS_EARTH = part("grass-earth", 1.0, 1.0);
   public static final Key CORNERS = part("corners", 0.0, 2.0);
   public static final Key SMOOTH_LIGHT = part("smooth-light", 0.0, 2.0);
   public static final Key STEPS_NORTH = part("steps-north", 0.0, 0.5);
   public static final Key STEPS_WEST = part("steps-west", 0.0, 0.5);
   public static final Key STEPS_BRIGHT = part("steps-bright", 0.14, 1.0);
   public static final Key STEPS_DARK = part("steps-dark", 0.2, 0.8);
   public static final Key RELIEF = part("relief", 0.0, 3.0);
   public static final Key EDGES = part("edges", 0.0, 2.0);
   public static final Key GRAIN = part("grain", 0.0, 3.0);
   public static final Key INK = part("ink", 0.0, 1.0);
   public static final Key INK_COLOUR = colour("ink-colour", 0x2A1C12);
   public static final Key INK_DROP = key("ink-drop", 2.2, 1.0, 32.0);
   public static final Key SATURATION = key("saturation", 1.15, 0.0, 2.0);
   public static final Key BRIGHTNESS = key("brightness", 1.0, 0.3, 2.0);
   public static final Key CONTRAST = part("contrast", 0.0, 1.0);
   public static final Key EVEN_COLOURS = part("even-colours", 0.0, 1.0);
   public static final Key SOFT_HIGHLIGHTS = part("soft-highlights", 0.0, 1.0);
   public static final Key SNOW = part("snow", 0.0, 1.0);
   public static final Key GRASS = part("grass", 0.0, 2.0);
   public static final Key LEAVES = part("leaves", 0.0, 1.0);
   public static final Key PLANTS = part("plants", 0.0, 2.0);
   public static final Key LOW_SHADES = key("low-shades", 0.0, 0.0, 4.0);
   public static final Key GRASS_TUFTS = part("grass-tufts", 1.0, 1.0);
   public static final Key PLANT_SATURATION = key("plant-saturation", 1.15, 0.0, 2.0);
   public static final Key PLANT_BRIGHTNESS = key("plant-brightness", 1.12, 0.3, 2.0);
   public static final Key LEAF_LIGHT = key("leaf-light", 1.0, 0.3, 2.0);
   public static final Key LEAF_GRAIN = part("leaf-grain", 0.0, 1.0);
   public static final Key GLOW = part("glow", 1.0, 1.5);
   public static final Key GLOW_SHADE = part("glow-shade", 1.0, 1.0);
   public static final Key GLASS = part("glass", 0.0, 2.0);
   public static final Key NIGHT = part("night", 0.0, 1.0);
   public static final Key MOON_COLOUR = colour("moon-colour", 0x7087CC);
   public static final Key LAMP_COLOUR = colour("lamp-colour", 0xE6B848);
   public static final Key CLEAR_WATER = key("clear-water", 1.0, 0.0, 4.0);
   public static final Key WAVES = part("waves", 0.0, 2.0);
   public static final Key SURF = part("surf", 0.0, 1.0);
   public static final Key MIRROR = part("mirror", 0.0, 2.0);
   public static final Key LIGHT_NET = part("light-net", 0.0, 2.0);
   public static final Key PLAIN_WATER = part("plain-water", 0.0, 1.0);
   public static final Key WATER_COVER = part("water-cover", 0.6, 1.0);
   public static final Key WATER_COVER_DEEPER = part("water-cover-deeper", 0.018, 1.0);
   public static final Key WATER_COVER_MOST = part("water-cover-most", 0.94, 1.0);
   public static final Key WATER_DIM = part("water-dim", 0.045, 1.0);
   public static final Key WATER_LIGHT = key("water-light", 1.25, 0.3, 2.0);
   public static final Key WATER_GRAIN = part("water-grain", 0.16, 1.0);
   public static final Key HAZE = part("haze", 0.0, 1.0);
   public static final Key HAZE_USUAL = part("haze-usual", 0.07, 1.0);
   public static final Key HAZE_OWN = part("haze-own", 0.1, 1.0);
   public static final Key HAZE_MOST = part("haze-most", 0.6, 1.0);
   public static final Key HAZE_NEAR = part("haze-near", 55.0, 1000.0);
   public static final Key HAZE_LAMPS = part("haze-lamps", 0.35, 1.0);
   public static final Key LIGHT_TINT = part("light-tint", 0.0, 1.0);
   public static final Key SKYBOX_TINT = part("skybox-tint", 0.25, 1.0);
   public static final Key AMBIENT_TINT = part("ambient-tint", 0.6, 1.0);
   public static final Key SKYBOX_GLOW = part("skybox-glow", 0.0, 1.0);
   public static final Key SKYBOX_LIGHT = part("skybox-light", 0.62, 2.0);
   public static final Key DEEP_TINT = part("deep-tint", 0.0, 1.0);
   public static final Key DEEP_FROM = key("deep-from", 15.65, 1.0, 64.0);
   public static final Key MOTION_WATER = motion("motion-water", 0.0, 2.0);
   public static final Key MOTION_WATER_SPEED = motion("motion-water-speed", 1.0, 3.0);
   public static final Key LIVE_LIGHT = part("live-light", 0.0, 1.0);
   public static final Key LIVE_TIME = new Key("live-time", 12.5, -1.0, 24.0, false, true);
   public static final Key LIVE_WATER = motion("live-water", 1.0, 2.0);
   public static final Key LIVE_CLOUDS = motion("live-clouds", 0.0, 2.0);
   public static final Key LIVE_WIND = motion("live-wind", 0.0, 2.0);
   public static final Key LIVE_SPEED = motion("live-speed", 1.0, 3.0);
   public static final Key CLOUDS = motion("clouds", 0.0, 1.0);
   public static final Key CLOUD_THROUGH = motion("cloud-through", 0.65, 1.0);
   public static final Key MINIMAP_CLOUDS = motion("minimap-clouds", 0.6, 1.0);
   public static final Key LIVE_WAVES = motion("live-waves", 0.0, 1.0);
   public static final Key LIVE_DEPTHS = motion("live-depths", 0.0, 1.0);
   public static final Key SHORE_LINES = motion("shore-lines", 0.0, 1.0);
   public static final Key SHORE_FOAM = motion("shore-foam", 1.0, 1.0);
   public static final Key LIVE_SHIMMER = motion("live-shimmer", 0.0, 2.0);
   public static final Key EFFECT_PIXEL = new Key("effect-pixel", 1.0, 0.125, 4.0, false, true);
   public static final Key NIGHT_WATER = motion("night-water", 1.0, 1.0);
   public static final Key GAME_LIGHT = part("game-light", 0.0, 1.0);
   public static final Key GAME_SHADE = motion("game-shade", 0.7, 1.0);
   public static final Key GAME_SOUTH = new Key("game-south", 0.45, -1.0, 1.0, false, true);
   public static final Key GAME_LOW = new Key("game-low", 0.42, 0.2, 1.0, false, true);
   public static final Key GAME_WARM = motion("game-warm", 0.4, 1.0);
   public static final Key GAME_NIGHT = new Key("game-night", 2.0, 0.5, 5.0, false, true);
   public static final Key GAME_NET = motion("game-net", 0.5, 1.0);
   public static final Key GAME_FOAM = motion("game-foam", 0.3, 1.0);
   public static final Key GAME_CLEAR = motion("game-clear", 0.0, 1.0);
   public static final Key GAME_COLOUR = motion("game-colour", 1.0, 2.0);
   public static final Key GAME_BRIGHT = motion("game-bright", 1.0, 2.0);
   public static final Key PATH_LIGHT = part("path-light", 0.0, 1.0);
   public static final Key PATH_MIRROR = part("path-mirror", 0.0, 1.0);
   public static final Key RAIN = motion("rain", 1.0, 2.0);
   public static final Key SNOWFALL = motion("snowfall", 1.0, 2.0);
   public static final Key RAIN_DARK = motion("rain-dark", 0.12, 1.0);
   public static final Key OVERCAST = motion("overcast", 1.0, 1.5);
   public static final Key GUSTS = motion("gusts", 1.0, 2.0);
   public static final Key GUST_VEIL = motion("gust-veil", 1.0, 2.0);
   public static final Key PUDDLES = motion("puddles", 1.0, 2.0);
   public static final Key THUNDER = motion("thunder", 0.7, 2.0);
   public static final Key BOLT_LENGTH = motion("bolt-length", 90.0, 200.0);
   public static final Key BOLT_BRANCHES = motion("bolt-branches", 4.0, 4.0);
   public static final Key BOLT_LIGHT = motion("bolt-light", 1.0, 2.0);
   public static final Key BOLT_REACH = motion("bolt-reach", 24.0, 64.0);
   public static final Key END_FLASH = motion("end-flash", 0.7, 2.0);
   public static final Key END_FLASH_COLOUR = new Key("end-flash-colour", 0xC58CFF, 0.0, 0xFFFFFF, true, true);
   public static final Key END_FLASH_SHADOW = motion("end-flash-shadow", 0.8, 1.0);
   public static final Key FOG = motion("fog", 0.6, 1.0);
   public static final Key FOG_TOP = motion("fog-top", 11.0, 64.0);
   public static final Key LAVA_GLOW = motion("lava-glow", 0.6, 2.0);
   public static final Key FIREFLIES = motion("fireflies", 1.0, 2.0);
   public static final Key PARTICLES = motion("particles", 1.0, 2.0);
   private static final Map<Key, Double> BARE = Map.ofEntries(
      Map.entry(MAP_TOPS, 0.0), Map.entry(SHADOWS, 0.0), Map.entry(WALLS, 1.0), Map.entry(SUN_WALLS, 1.0), Map.entry(LEAF_WALLS, 1.0), Map.entry(UNDER, 1.0),
      Map.entry(WALL_FOOT, 1.0), Map.entry(COVER_SHADE, 0.0), Map.entry(SMOOTH_LIGHT, 0.0), Map.entry(STEPS_NORTH, 0.0), Map.entry(STEPS_WEST, 0.0),
      Map.entry(RELIEF, 0.0), Map.entry(EDGES, 0.0), Map.entry(INK, 0.0), Map.entry(CONTRAST, 0.0), Map.entry(NIGHT, 0.0), Map.entry(HAZE, 0.0),
      Map.entry(LIGHT_TINT, 0.0), Map.entry(SKYBOX_GLOW, 0.0), Map.entry(DEEP_TINT, 0.0), Map.entry(PLAIN_WATER, 1.0)
   );

   private static final Map<Key, Double> OWN = Map.of(
      WALLS, 1.0, SUN_WALLS, 1.0, LEAF_WALLS, 1.0, LOW_SHADES, 0.0, GLOW_SHADE, 1.0, CONTRAST, 0.0
   );

   public static final List<String> SHIPPED = List.of("default", "classic", "trailer", "vanilla", "vanilla-game", "vibrant", "storybook", "moonlit", "misty", "comic", "soft", "golden", "realistic");
   public static final List<String> OFFERED = List.of("default", "vanilla", "vanilla-game", "golden", "realistic");
   private static final Style CLASSIC = new Style(normal(), Hours.NONE);

   private final double[] values;
   private final Hours hours;
   private final boolean bare;
   private final Style own;

   private final String edge;

   private Style(double[] values, Hours hours) {
      this(values, hours, false, null, "");
   }

   private Style(double[] values, Hours hours, boolean bare, Style own, String edge) {
      this.values = values;
      this.hours = hours;
      this.bare = bare;
      this.own = own;
      this.edge = edge;
   }

   private static Key key(String name, double normal, double least, double most) {
      return new Key(name, normal, least, most, false, false);
   }

   private static Key part(String name, double normal, double most) {
      return new Key(name, normal, 0.0, most, false, false);
   }

   private static Key colour(String name, int rgb) {
      return new Key(name, rgb, 0.0, 0xFFFFFF, true, false);
   }

   private static Key motion(String name, double normal, double most) {
      return new Key(name, normal, 0.0, most, false, true);
   }

   private static double[] normal() {
      double[] v = new double[ALL.size()];
      for (Key k : ALL) {
         v[k.at] = k.normal;
      }

      return v;
   }

   public static List<Key> keys() {
      return Collections.unmodifiableList(ALL);
   }

   public static Style classic() {
      return CLASSIC;
   }

   public static Style shipped(String name) {
      if (!SHIPPED.contains(name)) {
         return CLASSIC;
      }

      try (InputStream in = Style.class.getResourceAsStream("styles/" + name + ".json")) {
         return in == null ? CLASSIC : read(new String(in.readAllBytes(), StandardCharsets.UTF_8));
      } catch (IOException e) {
         return CLASSIC;
      }
   }

   public double get(Key key) {
      return this.values[key.at];
   }

   public String edge() {
      return this.edge;
   }

   int rgb(Key key) {
      return (int)this.values[key.at];
   }

   public Style with(Key key, double value) {
      double[] v = this.values.clone();
      v[key.at] = within(key, value);
      return new Style(v, this.hours, this.bare, this.own, this.edge);
   }

   public Hours hours() {
      return this.hours;
   }

   public Style with(Hours hours) {
      return new Style(this.values, hours, this.bare, this.own, this.edge);
   }

   public double[] light(double hour) {
      double[] v = this.hours.at(hour);
      v[Hours.FOAM.at()] *= this.get(SHORE_FOAM);
      if (this.get(GAME_LIGHT) <= 0.0) {
         return v;
      }

      boolean day = hour >= 5.4 && hour < 18.8;
      double way = (day ? hour - 6.0 : (hour < 12.0 ? hour + 24.0 : hour) - 18.0) / 12.0 * Math.PI;
      v[Hours.SUN.at()] = Math.cos(way);
      v[Hours.SUN.at() + 1] = Math.max(Math.sin(way), this.get(GAME_LOW));
      v[Hours.SUN.at() + 2] = this.get(GAME_SOUTH);
      double more = 1.0 + (this.get(GAME_NIGHT) - 1.0) * (1.0 - v[Hours.SKY_LIGHT.at() + 2]) / 0.76;
      for (int k = 0; k < 3; k++) {
         v[Hours.SKY_LIGHT.at() + k] = Math.min(1.0, v[Hours.SKY_LIGHT.at() + k] * more);
      }

      v[Hours.DUSK.at()] *= this.get(GAME_WARM);
      v[Hours.FOAM.at()] = this.get(GAME_FOAM) * this.get(SHORE_FOAM);
      v[Hours.SATURATION.at()] = this.get(GAME_COLOUR);
      v[Hours.BRIGHTNESS.at()] = this.get(GAME_BRIGHT);
      v[Hours.CLOUDS.at()] = 1.0;
      v[Hours.CLOUD_SHADOWS.at()] = 1.0;
      return v;
   }

   Style sunless() {
      return this.get(GAME_LIGHT) > 0.0 ? this.with(LIVE_LIGHT, 0.0).with(GAME_LIGHT, 0.0) : this;
   }

   public Style flat() {
      return this.with(LEAN, 0.0).with(SUN_SOUTH, this.get(FLAT_SUN_SOUTH));
   }

   Style bare() {
      if (this.get(LIVE_LIGHT) <= 0.0) {
         return this;
      }

      Style s = this;
      for (Map.Entry<Key, Double> e : BARE.entrySet()) {
         s = s.with(e.getKey(), e.getValue());
      }

      return new Style(s.values, Hours.NONE, true, null, "");
   }

   Style ownBare() {
      Style s = this;
      for (Map.Entry<Key, Double> e : OWN.entrySet()) {
         s = s.with(e.getKey(), e.getValue());
      }

      s = s.with(SHADOWS, Daylight.shadows(this) ? 1.0 : 0.0);
      if (this.get(MAP_TOPS) >= 0.5) {
         double sun = this.sunOnWalls();
         s = s.with(WALLS, this.get(WALLS) * sun).with(LEAF_WALLS, this.get(LEAF_WALLS) * sun);
      }

      return new Style(s.values, Hours.NONE, true, this, "");
   }

   double sunOnWalls() {
      return Daylight.shadows(this) && this.get(SUN_SOUTH) > 0.0 ? this.get(SUN_WALLS) : 1.0;
   }

   public boolean isBare() {
      return this.bare;
   }

   public boolean isOwnBare() {
      return this.own != null;
   }

   public Style own() {
      return this.own;
   }

   boolean casts() {
      return this.bare && (this.own == null || this.get(SHADOWS) > 0.0);
   }

   public Style still() {
      Style s = this;
      for (Key k : ALL) {
         s = k.motion && s.get(k) != k.normal ? s.with(k, k.normal) : s;
      }

      return s.hours == Hours.NONE && s.edge.isEmpty() ? s : new Style(s.values, Hours.NONE, s.bare, s.own, "");
   }

   private static double within(Key key, double value) {
      if (Double.isNaN(value)) {
         return key.normal;
      }

      double v = Math.max(key.least, Math.min(key.most, value));
      return key.colour ? Math.rint(v) : v;
   }

   @Override
   public boolean equals(Object o) {
      return o instanceof Style && Arrays.equals(this.values, ((Style)o).values) && this.bare == ((Style)o).bare && Objects.equals(this.own, ((Style)o).own) && this.hours.equals(((Style)o).hours) && this.edge.equals(((Style)o).edge);
   }

   @Override
   public int hashCode() {
      return Arrays.hashCode(this.values);
   }

   public String write() {
      return this.write(true);
   }

   String writeStill() {
      return this.write(false);
   }

   private String write(boolean motion) {
      StringBuilder s = new StringBuilder("{");
      for (Key k : ALL) {
         if (k.motion && !motion || (k == LIVE_LIGHT || k == GAME_LIGHT || k == PATH_LIGHT || k == PATH_MIRROR) && this.values[k.at] == 0.0) {
            continue;
         }

         s.append(k.at == 0 ? "\n" : ",\n").append(this.line(k));
      }

      if (motion && !this.edge.isEmpty()) {
         s.append(",\n  \"edge\": \"").append(this.edge).append('"');
      }

      if (motion && !this.hours.equals(Hours.NONE)) {
         s.append(",\n  \"hours\": ").append(this.hours.write());
      }

      return s.append("\n}\n").toString();
   }

   String line(Key k) {
      double v = this.values[k.at];
      return "  \"" + k.name + "\": " + (k.colour ? String.format(Locale.ROOT, "\"#%06X\"", (int)v) : v == Math.rint(v) ? Long.toString((long)v) : Double.toString(v));
   }

   public static Style read(String json) {
      try {
         return read(json, null, Map.of());
      } catch (RuntimeException e) {
         return CLASSIC;
      }
   }

   static Style read(String json, Style on, Map<String, List<String>> words) {
      double[] v = on == null ? normal() : on.values.clone();
      Text text = new Text(json, on == null ? Hours.NONE : on.hours, words);
      text.object(v);
      return new Style(v, text.hours.isEmpty() ? text.on : text.on.with(text.hours), false, null, text.edge.isEmpty() && on != null ? on.edge : text.edge);
   }

   private static final class Text {
      private final String s;
      private final Hours on;
      private final Map<String, List<String>> words;
      private final List<Hours.Hour> hours = new ArrayList<>();
      private String edge = "";
      private int at;

      Text(String s, Hours on, Map<String, List<String>> words) {
         this.s = s;
         this.on = on;
         this.words = words;
      }

      private char next() {
         while (Character.isWhitespace(this.s.charAt(this.at)) || this.s.charAt(this.at) == '﻿') {
            this.at++;
         }

         return this.s.charAt(this.at);
      }

      private void expect(char c) {
         if (this.next() != c) {
            throw new IllegalArgumentException();
         }

         this.at++;
      }

      void object(double[] into) {
         this.expect('{');
         if (this.next() == '}') {
            return;
         }

         while (true) {
            String name = this.string();
            this.expect(':');
            this.value(name, into);
            if (this.next() == '}') {
               return;
            }

            this.expect(',');
         }
      }

      private String string() {
         this.expect('"');
         StringBuilder b = new StringBuilder();
         for (char c = this.s.charAt(this.at++); c != '"'; c = this.s.charAt(this.at++)) {
            b.append(c == '\\' ? this.s.charAt(this.at++) : c);
         }

         return b.toString();
      }

      private void value(String name, double[] into) {
         char c = this.next();
         if (c == '[' && name.equals("hours")) {
            this.hours();
            return;
         } else if (this.words.containsKey(name) && (c == '[' || c == '"')) {
            this.words(this.words.get(name));
            return;
         } else if (c == '{' || c == '[') {
            this.skip();
            return;
         }

         Key key = null;
         for (Key k : ALL) {
            key = k.name.equals(name) ? k : key;
         }

         double value = Double.NaN;
         try {
            if (c == '"') {
               String text = this.string();
               this.edge = name.equals("edge") && text.matches("[a-z0-9_-]{1,40}") ? text : this.edge;
               value = key != null && key.colour && text.matches("#[0-9A-Fa-f]{6}") ? Integer.parseInt(text.substring(1), 16) : Double.NaN;
            } else {
               int from = this.at;
               while (",}]".indexOf(this.s.charAt(this.at)) < 0 && !Character.isWhitespace(this.s.charAt(this.at))) {
                  this.at++;
               }

               value = key == null ? Double.NaN : Double.parseDouble(this.s.substring(from, this.at));
            }
         } catch (NumberFormatException e) {
         }

         if (key != null && !Double.isNaN(value)) {
            into[key.at] = within(key, value);
         }
      }

      private void words(List<String> into) {
         if (this.next() == '"') {
            into.add(this.string());
            return;
         }

         this.expect('[');
         while (this.next() != ']') {
            if (this.next() == '"') {
               into.add(this.string());
            } else {
               int from = this.at;
               while (",]".indexOf(this.s.charAt(this.at)) < 0) {
                  this.at++;
               }

               into.add(this.s.substring(from, this.at).strip());
            }

            if (this.next() == ',') {
               this.at++;
            }
         }

         this.at++;
      }

      private void hours() {
         this.expect('[');
         while (this.next() != ']') {
            this.hour();
            if (this.next() == ',') {
               this.at++;
            }
         }

         this.at++;
      }

      private void hour() {
         double hour = 12.0;
         double[] v = new double[Hours.MANY];
         Arrays.fill(v, Double.NaN);
         this.expect('{');
         while (this.next() != '}') {
            String name = this.string();
            this.expect(':');
            double[] numbers = this.numbers();
            if (name.equals("hour") && numbers.length == 1) {
               hour = Math.max(-1.0, Math.min(24.0, numbers[0]));
            }

            for (Hours.Part p : Hours.parts()) {
               for (int k = 0; p.name().equals(name) && k < Math.min(p.many(), numbers.length); k++) {
                  v[p.at() + k] = Math.max(p.least(), Math.min(p.most(), numbers[k]));
               }
            }

            if (this.next() == ',') {
               this.at++;
            }
         }

         this.at++;
         double[] there = this.on.times().length == 0 ? Hours.normal() : this.on.at(hour);
         for (int i = 0; i < v.length; i++) {
            v[i] = Double.isNaN(v[i]) ? there[i] : v[i];
         }

         this.hours.add(new Hours.Hour(hour, v));
      }

      private double[] numbers() {
         int from = this.next() == '[' ? ++this.at : this.at;
         boolean list = from > 0 && this.s.charAt(from - 1) == '[';
         while ((list ? "]" : ",}").indexOf(this.s.charAt(this.at)) < 0) {
            this.at++;
         }

         String[] parts = this.s.substring(from, this.at).split(",");
         this.at += list ? 1 : 0;
         double[] out = new double[parts.length];
         for (int i = 0; i < out.length; i++) {
            out[i] = Double.parseDouble(parts[i].strip());
            if (!Double.isFinite(out[i])) {
               throw new NumberFormatException();
            }
         }

         return out;
      }

      private void skip() {
         int depth = 0;
         do {
            char c = this.next();
            if (c == '"') {
               this.string();
               continue;
            }

            depth += c == '{' || c == '[' ? 1 : c == '}' || c == ']' ? -1 : 0;
            this.at++;
         } while (depth > 0);
      }
   }
}
