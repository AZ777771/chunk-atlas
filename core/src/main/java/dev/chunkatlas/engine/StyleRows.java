package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

public final class StyleRows {
   public static final String MORE = "more";

   public enum Needs {
      ALWAYS(s -> true),
      OWN(s -> !lit(s)),
      LIT(StyleRows::lit),
      HOURS(s -> lit(s) && s.get(Style.GAME_LIGHT) <= 0.0),
      GAME(s -> lit(s) && s.get(Style.GAME_LIGHT) > 0.0),
      PAINTED(s -> lit(s) || s.get(Style.MAP_TOPS) < 0.5),
      OWN_PAINTED(s -> !lit(s) && s.get(Style.MAP_TOPS) < 0.5),
      CLEAR_WATER(s -> !lit(s) && s.get(Style.MAP_TOPS) < 0.5 && s.get(Style.PLAIN_WATER) < 1.0),
      PLAIN_WATER(s -> !lit(s) && s.get(Style.MAP_TOPS) < 0.5 && s.get(Style.PLAIN_WATER) > 0.0),
      NEVER(s -> false);

      private final Predicate<Style> when;

      Needs(Predicate<Style> when) {
         this.when = when;
      }

      public boolean met(Style s) {
         return this.when.test(s);
      }
   }

   public enum Kind {
      NUMBER, PERCENT, BLOCKS,
      CHECK,
      COLOUR,
      TINT,
      FULL,
      LIGHT, STRENGTH,
      FROM, HEIGHT, FLAT_FROM,
      SWITCH, OTHER
   }

   public static final String TIME = "time";
   public static final String HOUR = "hour";
   public static final String LIGHT_AT = "light-at";
   public static final String HOURS = "hours";
   public static final String WATER_KIND = "water-kind";

   private record Part(Style.Key key, double off, double on, Needs needs, boolean along) {
      boolean isOn(Style s) {
         double v = s.get(this.key);
         return this.off >= 1.0 ? v < this.off : v > this.off;
      }
   }

   public record Switch(String name, List<Part> parts) {
      Style off(Style s) {
         for (Part p : this.parts) {
            s = p.isOn(s) ? s.with(p.key, p.off) : s;
         }

         return s;
      }

      private static boolean counts(Part p, StyleFile f) {
         return !p.along && p.needs.met(f.style());
      }

      public boolean isOn(StyleFile f) {
         return !f.off().contains(this.name) && this.parts.stream().allMatch(p -> !counts(p, f) || p.isOn(f.style()));
      }

      public StyleFile turn(StyleFile f, boolean on, Style base) {
         f = f.off(this.name, !on);
         for (Part p : this.parts) {
            if (on && counts(p, f) && !p.isOn(f.style())) {
               f = f.with(f.style().with(p.key, base != null && p.isOn(base) ? base.get(p.key) : p.on));
            }
         }

         return f;
      }
   }

   public record Row(String group, String name, Kind kind, Style.Key key, Hours.Part part, int index, Needs needs, Switch toggle, String under) {
      public boolean live() {
         return this.part != null || this.key != null && this.key.motion;
      }

      public boolean isColour() {
         return this.kind == Kind.COLOUR || this.kind == Kind.TINT || this.kind == Kind.FULL || this.kind == Kind.LIGHT;
      }

      public double least() {
         return this.kind == Kind.FROM ? 0.0 : this.kind == Kind.HEIGHT ? LOWEST : this.part != null ? this.part.least() : this.key.least;
      }

      public double most() {
         return this.kind == Kind.FROM ? 355.0 : this.kind == Kind.HEIGHT ? HIGHEST : this.part != null ? this.part.most() : this.key.most;
      }

      public double step() {
         double far = this.most() - this.least();
         return this.kind == Kind.FROM ? 5.0 : this.kind == Kind.HEIGHT ? 1.0 : far <= 1.0 ? 0.01 : far <= 2.0 ? 0.02 : far <= 5.0 ? 0.05 : far <= 10.0 ? 0.1 : far <= 64.0 ? 0.5 : 5.0;
      }

      public double value(StyleFile f, double hour) {
         double[] v = this.numbers(f, hour);
         return switch (this.kind) {
            case FROM -> degrees(v[0], v[2]);
            case HEIGHT -> height(v);
            case STRENGTH -> Math.max(v[0], Math.max(v[1], v[2]));
            default -> v[this.index];
         };
      }

      public StyleFile with(StyleFile f, double hour, double value) {
         value = Math.max(this.least(), Math.min(this.most(), value));
         double[] v = this.numbers(f, hour);
         switch (this.kind) {
            case FROM -> v = way(value, Math.max(LOWEST, Math.min(HIGHEST, height(v))));
            case HEIGHT -> v = way(degrees(v[0], v[2]), value);
            case STRENGTH -> {
               double most = Math.max(v[0], Math.max(v[1], v[2]));
               for (int k = 0; k < 3; k++) {
                  v[k] = most == 0.0 ? value : round(v[k] / most * value);
               }
            }
            default -> v[this.index] = value;
         }

         return this.numbers(f, hour, v);
      }

      public int rgb(StyleFile f, double hour) {
         double[] v = this.numbers(f, hour);
         if (this.kind == Kind.COLOUR) {
            return (int)v[0];
         }

         double most = Math.max(v[0], Math.max(v[1], v[2]));
         double all = this.kind == Kind.LIGHT ? most : Math.max(1.0, most);
         int rgb = 0;
         for (int k = 0; k < 3; k++) {
            double part = all == 0.0 ? 1.0 : v[k] / all;
            rgb = rgb << 8 | (int)Math.round((this.kind == Kind.TINT ? part : Math.sqrt(part)) * 255.0);
         }

         return rgb;
      }

      public StyleFile withRgb(StyleFile f, double hour, int rgb) {
         if (rgb == this.rgb(f, hour)) {
            return f;
         } else if (this.kind == Kind.COLOUR) {
            return this.numbers(f, hour, new double[]{rgb});
         }

         double[] v = this.numbers(f, hour);
         double most = Math.max(v[0], Math.max(v[1], v[2]));
         double top = 0.0;
         double[] to = new double[3];
         for (int k = 0; k < 3; k++) {
            double part = (rgb >> 16 - k * 8 & 255) / 255.0;
            to[k] = this.kind == Kind.TINT ? part : part * part;
            top = Math.max(top, to[k]);
         }

         double all = this.kind != Kind.LIGHT ? Math.max(1.0, most) : top == 0.0 ? 0.0 : most / top;
         for (int k = 0; k < 3; k++) {
            to[k] = round(to[k] * all);
         }

         return this.numbers(f, hour, to);
      }

      public boolean changed(StyleFile f, StyleFile base, double hour) {
         if (base == null) {
            return false;
         }

         double[] v = this.numbers(f, hour);
         double[] was = this.numbers(base, hour);
         return this.shared() ? !this.same(v, was, this.kind) : !Arrays.equals(this.own(v), this.own(was));
      }

      public StyleFile undone(StyleFile f, StyleFile base, double hour) {
         double[] v = this.numbers(f, hour);
         double[] was = this.numbers(base, hour);
         if (this.shared()) {
            Kind other = this.kind == Kind.FROM ? Kind.HEIGHT : this.kind == Kind.HEIGHT ? Kind.FROM : this.kind == Kind.LIGHT ? Kind.STRENGTH : Kind.LIGHT;
            if (!this.same(v, was, other)) {
               return this.kind == Kind.LIGHT ? this.withRgb(f, hour, this.rgb(base, hour)) : this.with(f, hour, this.value(base, hour));
            }
         } else if (this.part != null && this.kind == Kind.NUMBER) {
            v[this.index] = was[this.index];
            was = v;
         }

         return this.numbers(f, hour, was);
      }

      private boolean shared() {
         return this.kind == Kind.FROM || this.kind == Kind.HEIGHT || this.kind == Kind.LIGHT || this.kind == Kind.STRENGTH;
      }

      private boolean same(double[] a, double[] b, Kind kind) {
         if (Arrays.equals(a, b)) {
            return true;
         }

         double most = Math.max(a[0], Math.max(a[1], a[2]));
         double was = Math.max(b[0], Math.max(b[1], b[2]));
         switch (kind) {
            case FROM -> {
               double far = Math.abs(degrees(a[0], a[2]) - degrees(b[0], b[2]));
               return Math.min(far, 360.0 - far) < 0.2;
            }
            case HEIGHT -> {
               return Math.abs(height(a) - height(b)) < 0.2;
            }
            case STRENGTH -> {
               return Math.abs(most - was) < 0.004;
            }
            default -> {
               for (int k = 0; k < 3 && most > 0.0 && was > 0.0; k++) {
                  if (Math.abs(Math.sqrt(a[k] / most) - Math.sqrt(b[k] / was)) > 0.01) {
                     return false;
                  }
               }

               return true;
            }
         }
      }

      private double[] own(double[] v) {
         return this.part != null && this.kind == Kind.NUMBER ? new double[]{v[this.index]} : v;
      }

      private double[] numbers(StyleFile f, double hour) {
         if (this.part != null) {
            return Arrays.copyOfRange(f.style().hours().at(hour), this.part.at(), this.part.at() + this.part.many());
         }

         Style s = f.style();
         return this.kind == Kind.FROM || this.kind == Kind.HEIGHT ? new double[]{s.get(Style.SUN_EAST), s.get(Style.SUN_UP), s.get(Style.SUN_SOUTH)} : new double[]{s.get(this.key)};
      }

      private StyleFile numbers(StyleFile f, double hour, double[] v) {
         Style s = f.style();
         return f.with(this.part != null ? s.with(s.hours().with(hour, this.part, v))
            : v.length == 3 ? s.with(Style.SUN_EAST, v[0]).with(Style.SUN_UP, v[1]).with(Style.SUN_SOUTH, v[2]) : s.with(this.key, v[0]));
      }
   }

   private static final double LOWEST = 12.0;
   private static final double HIGHEST = 85.0;

   private static double height(double[] way) {
      return Math.toDegrees(Math.atan2(way[1], Math.hypot(way[0], way[2])));
   }

   public static double degrees(double east, double south) {
      double d = Math.toDegrees(Math.atan2(east, -south));
      return Math.round((d < 0.0 ? d + 360.0 : d) * 100.0) / 100.0 % 360.0;
   }

   private static double[] way(double from, double height) {
      double a = Math.toRadians(from);
      double h = Math.toRadians(height);
      return new double[]{round(Math.sin(a) * Math.cos(h)), round(Math.sin(h)), round(-Math.cos(a) * Math.cos(h))};
   }

   private static double round(double v) {
      return Math.round(v * 10000.0) / 10000.0;
   }

   private static final List<Row> TABLE = new ArrayList<>();
   private static final List<Switch> SWITCHES = new ArrayList<>();
   private static String group;
   private static Row above;

   private static Switch toggle(String name, Part... parts) {
      Switch w = new Switch(name, List.of(parts));
      SWITCHES.add(w);
      return w;
   }

   private static Part part(Style.Key key, double off, double on, Needs needs) {
      return new Part(key, off, on, needs, false);
   }

   private static Part along(Style.Key key) {
      return new Part(key, 0.0, 0.0, Needs.ALWAYS, true);
   }

   private static void group(String name, Needs needs, Switch toggle) {
      group = name;
      above = null;
      TABLE.add(new Row(name, name, Kind.SWITCH, null, null, 0, needs, toggle, null));
   }

   private static void row(Style.Key key, Kind kind, Needs needs) {
      above = new Row(group, key.name, kind, key, null, 0, needs, null, null);
      TABLE.add(above);
   }

   private static void sub(Style.Key key, Kind kind, Needs needs) {
      TABLE.add(new Row(group, key.name, kind, key, null, 0, needs, null, above.name));
   }

   private static void toggled(Switch w, Needs needs) {
      above = new Row(group, w.name, Kind.SWITCH, null, null, 0, needs, w, null);
      TABLE.add(above);
   }

   private static void other(String name, Needs needs) {
      above = new Row(group, name, Kind.OTHER, null, null, 0, needs, null, null);
      TABLE.add(above);
   }

   private static void at(Hours.Part part, Kind kind, Needs needs) {
      TABLE.add(new Row(group, "hour." + part.name() + (kind == Kind.STRENGTH || kind == Kind.HEIGHT ? ".much" : ""), kind, null, part, 0, needs, null, LIGHT_AT));
   }

   static {
      group("movement", Needs.ALWAYS, toggle("movement", part(Style.MOTION_WATER, 0.0, 1.0, Needs.NEVER), part(Style.LIVE_WATER, 0.0, 1.0, Needs.NEVER),
         part(Style.LIVE_WIND, 0.0, 1.0, Needs.NEVER), part(Style.LIVE_CLOUDS, 0.0, 0.5, Needs.NEVER), part(Style.CLOUDS, 0.0, 1.0, Needs.NEVER),
         part(Style.LIVE_SPEED, 0.0, 1.0, Needs.NEVER)));
      toggled(toggle("water", part(Style.MOTION_WATER, 0.0, 1.0, Needs.OWN), part(Style.LIVE_WATER, 0.0, 1.0, Needs.LIT),
         along(Style.LIVE_WAVES), along(Style.SHORE_LINES), along(Style.SHORE_FOAM)), Needs.ALWAYS);
      sub(Style.LIVE_WATER, Kind.NUMBER, Needs.LIT);
      sub(Style.MOTION_WATER, Kind.NUMBER, Needs.OWN);
      sub(Style.MOTION_WATER_SPEED, Kind.NUMBER, Needs.OWN);
      sub(Style.LIVE_WAVES, Kind.NUMBER, Needs.ALWAYS);
      sub(Style.LIVE_DEPTHS, Kind.NUMBER, Needs.OWN);
      sub(Style.SHORE_LINES, Kind.NUMBER, Needs.ALWAYS);
      sub(Style.SHORE_FOAM, Kind.NUMBER, Needs.LIT);
      toggled(toggle("wind", part(Style.LIVE_WIND, 0.0, 0.6, Needs.ALWAYS)), Needs.ALWAYS);
      sub(Style.LIVE_WIND, Kind.NUMBER, Needs.ALWAYS);
      toggled(toggle("clouds", part(Style.CLOUDS, 0.0, 1.0, Needs.ALWAYS)), Needs.ALWAYS);
      sub(Style.CLOUDS, Kind.PERCENT, Needs.ALWAYS);
      sub(Style.CLOUD_THROUGH, Kind.PERCENT, Needs.ALWAYS);
      sub(Style.MINIMAP_CLOUDS, Kind.PERCENT, Needs.ALWAYS);
      toggled(toggle("cloud-shadows", part(Style.LIVE_CLOUDS, 0.0, 0.5, Needs.ALWAYS)), Needs.ALWAYS);
      sub(Style.LIVE_CLOUDS, Kind.NUMBER, Needs.ALWAYS);
      row(Style.LIVE_SHIMMER, Kind.NUMBER, Needs.ALWAYS);
      row(Style.EFFECT_PIXEL, Kind.NUMBER, Needs.ALWAYS);
      row(Style.LIVE_SPEED, Kind.NUMBER, Needs.ALWAYS);

      group("weather", Needs.ALWAYS, null);
      row(Style.RAIN, Kind.NUMBER, Needs.ALWAYS);
      row(Style.SNOWFALL, Kind.NUMBER, Needs.ALWAYS);
      row(Style.RAIN_DARK, Kind.NUMBER, Needs.ALWAYS);
      row(Style.OVERCAST, Kind.NUMBER, Needs.ALWAYS);
      row(Style.GUSTS, Kind.NUMBER, Needs.ALWAYS);
      sub(Style.GUST_VEIL, Kind.NUMBER, Needs.ALWAYS);
      row(Style.PUDDLES, Kind.NUMBER, Needs.ALWAYS);
      row(Style.THUNDER, Kind.NUMBER, Needs.ALWAYS);
      sub(Style.BOLT_LENGTH, Kind.BLOCKS, Needs.ALWAYS);
      sub(Style.BOLT_BRANCHES, Kind.NUMBER, Needs.ALWAYS);
      sub(Style.BOLT_LIGHT, Kind.NUMBER, Needs.ALWAYS);
      sub(Style.BOLT_REACH, Kind.BLOCKS, Needs.ALWAYS);
      row(Style.END_FLASH, Kind.NUMBER, Needs.ALWAYS);
      row(Style.END_FLASH_COLOUR, Kind.COLOUR, Needs.ALWAYS);
      row(Style.END_FLASH_SHADOW, Kind.NUMBER, Needs.ALWAYS);
      row(Style.FOG, Kind.NUMBER, Needs.ALWAYS);
      row(Style.FOG_TOP, Kind.BLOCKS, Needs.ALWAYS);
      row(Style.LAVA_GLOW, Kind.NUMBER, Needs.ALWAYS);
      row(Style.FIREFLIES, Kind.NUMBER, Needs.ALWAYS);
      row(Style.PARTICLES, Kind.NUMBER, Needs.ALWAYS);

      group("sun", Needs.OWN, toggle("sun", part(Style.SHADOWS, 0.0, 0.5, Needs.ALWAYS)));
      row(Style.SHADOWS, Kind.NUMBER, Needs.OWN);
      row(Style.SHADE_COLOUR, Kind.COLOUR, Needs.OWN);
      row(Style.WATER_SHADE, Kind.NUMBER, Needs.CLEAR_WATER);
      row(Style.SUN_EAST, Kind.FROM, Needs.OWN);
      row(Style.FLAT_SUN_SOUTH, Kind.FLAT_FROM, Needs.OWN);
      row(Style.SUN_UP, Kind.HEIGHT, Needs.OWN);
      row(Style.SUN_COLOUR, Kind.COLOUR, Needs.OWN);
      row(Style.SUN_LIGHT, Kind.NUMBER, Needs.OWN);
      row(Style.WALLS, Kind.NUMBER, Needs.OWN);
      row(Style.SUN_WALLS, Kind.NUMBER, Needs.OWN);
      row(Style.LEAF_WALLS, Kind.NUMBER, Needs.OWN);
      row(Style.UNDER, Kind.NUMBER, Needs.OWN);
      row(Style.WALL_FOOT, Kind.NUMBER, Needs.OWN);
      row(Style.COVER_SHADE, Kind.NUMBER, Needs.OWN);
      row(Style.LOW_SHADES, Kind.BLOCKS, Needs.OWN);

      group("day", Needs.ALWAYS, toggle("day", part(Style.LIVE_LIGHT, 0.0, 1.0, Needs.ALWAYS)));
      other(TIME, Needs.LIT);
      other(HOUR, Needs.LIT);
      other(LIGHT_AT, Needs.LIT);
      at(Hours.SUN, Kind.FROM, Needs.HOURS);
      at(Hours.SUN, Kind.HEIGHT, Needs.HOURS);
      at(Hours.SUN_LIGHT, Kind.LIGHT, Needs.HOURS);
      at(Hours.SUN_LIGHT, Kind.STRENGTH, Needs.HOURS);
      at(Hours.SHADE_LIGHT, Kind.LIGHT, Needs.HOURS);
      at(Hours.SHADE_LIGHT, Kind.STRENGTH, Needs.HOURS);
      at(Hours.RIM_LIGHT, Kind.LIGHT, Needs.HOURS);
      at(Hours.RIM_LIGHT, Kind.STRENGTH, Needs.HOURS);
      at(Hours.DEEP_WATER, Kind.FULL, Needs.HOURS);
      at(Hours.MIDDLE_WATER, Kind.FULL, Needs.HOURS);
      at(Hours.SHALLOW_WATER, Kind.FULL, Needs.HOURS);
      at(Hours.SKY, Kind.NUMBER, Needs.HOURS);
      at(Hours.SKY_COLOUR, Kind.FULL, Needs.HOURS);
      at(Hours.SKY_LIGHT, Kind.TINT, Needs.GAME);
      at(Hours.CLOUD_COLOUR, Kind.TINT, Needs.GAME);
      at(Hours.DUSK, Kind.NUMBER, Needs.GAME);
      at(Hours.LAMPS, Kind.NUMBER, Needs.HOURS);
      at(Hours.LAMP_LIGHT, Kind.LIGHT, Needs.HOURS);
      at(Hours.LAMP_LIGHT, Kind.STRENGTH, Needs.HOURS);
      at(Hours.MIST, Kind.NUMBER, Needs.LIT);
      at(Hours.MIST_COLOUR, Kind.FULL, Needs.LIT);
      at(Hours.FOAM, Kind.NUMBER, Needs.HOURS);
      at(Hours.GLINTS, Kind.NUMBER, Needs.HOURS);
      at(Hours.ROUND, Kind.NUMBER, Needs.HOURS);
      at(Hours.BED, Kind.NUMBER, Needs.HOURS);
      at(Hours.SATURATION, Kind.NUMBER, Needs.HOURS);
      at(Hours.CONTRAST, Kind.NUMBER, Needs.HOURS);
      at(Hours.BRIGHTNESS, Kind.NUMBER, Needs.HOURS);
      at(Hours.PALE, Kind.NUMBER, Needs.HOURS);
      at(Hours.CLOUD_SHADOWS, Kind.NUMBER, Needs.HOURS);
      at(Hours.CLOUDS, Kind.NUMBER, Needs.HOURS);
      row(Style.NIGHT_WATER, Kind.NUMBER, Needs.LIT);
      row(Style.PATH_LIGHT, Kind.NUMBER, Needs.ALWAYS);
      row(Style.PATH_MIRROR, Kind.NUMBER, Needs.ALWAYS);
      other(HOURS, Needs.LIT);

      group("game", Needs.LIT, toggle("game", part(Style.GAME_LIGHT, 0.0, 1.0, Needs.ALWAYS)));
      row(Style.GAME_SHADE, Kind.NUMBER, Needs.GAME);
      row(Style.GAME_SOUTH, Kind.NUMBER, Needs.GAME);
      row(Style.GAME_LOW, Kind.NUMBER, Needs.GAME);
      row(Style.GAME_WARM, Kind.NUMBER, Needs.GAME);
      row(Style.GAME_NIGHT, Kind.NUMBER, Needs.GAME);
      row(Style.GAME_NET, Kind.NUMBER, Needs.GAME);
      row(Style.GAME_FOAM, Kind.NUMBER, Needs.GAME);
      row(Style.GAME_CLEAR, Kind.NUMBER, Needs.GAME);
      row(Style.GAME_COLOUR, Kind.NUMBER, Needs.GAME);
      row(Style.GAME_BRIGHT, Kind.NUMBER, Needs.GAME);

      group("land", Needs.ALWAYS, null);
      row(Style.LEAN, Kind.NUMBER, Needs.ALWAYS);
      row(Style.MAP_TOPS, Kind.CHECK, Needs.OWN);
      row(Style.RELIEF, Kind.NUMBER, Needs.OWN_PAINTED);
      row(Style.EDGES, Kind.NUMBER, Needs.OWN_PAINTED);
      row(Style.GRAIN, Kind.NUMBER, Needs.ALWAYS);
      row(Style.CORNERS, Kind.NUMBER, Needs.ALWAYS);
      row(Style.SMOOTH_LIGHT, Kind.NUMBER, Needs.OWN);
      row(Style.STEPS_NORTH, Kind.NUMBER, Needs.OWN_PAINTED);
      row(Style.STEPS_WEST, Kind.NUMBER, Needs.OWN_PAINTED);
      row(Style.STEPS_BRIGHT, Kind.NUMBER, Needs.OWN_PAINTED);
      row(Style.STEPS_DARK, Kind.NUMBER, Needs.OWN_PAINTED);
      row(Style.GRASS_SIDES, Kind.NUMBER, Needs.ALWAYS);
      row(Style.GRASS_EARTH, Kind.NUMBER, Needs.ALWAYS);
      row(Style.GRASS, Kind.NUMBER, Needs.PAINTED);
      row(Style.SNOW, Kind.NUMBER, Needs.PAINTED);
      row(Style.GLASS, Kind.NUMBER, Needs.ALWAYS);

      group("plants", Needs.PAINTED, toggle("plants", part(Style.PLANTS, 0.0, 1.0, Needs.ALWAYS), part(Style.LEAVES, 0.0, 0.0, Needs.NEVER), part(Style.LEAF_GRAIN, 0.0, 0.0, Needs.NEVER)));
      row(Style.PLANTS, Kind.NUMBER, Needs.PAINTED);
      row(Style.GRASS_TUFTS, Kind.NUMBER, Needs.PAINTED);
      row(Style.PLANT_SATURATION, Kind.NUMBER, Needs.PAINTED);
      row(Style.PLANT_BRIGHTNESS, Kind.NUMBER, Needs.PAINTED);
      row(Style.LEAVES, Kind.NUMBER, Needs.PAINTED);
      row(Style.LEAF_LIGHT, Kind.NUMBER, Needs.PAINTED);
      row(Style.LEAF_GRAIN, Kind.NUMBER, Needs.PAINTED);

      group("outlines", Needs.OWN, toggle("outlines", part(Style.INK, 0.0, 0.25, Needs.ALWAYS)));
      row(Style.INK, Kind.NUMBER, Needs.OWN);
      row(Style.INK_COLOUR, Kind.COLOUR, Needs.OWN);
      row(Style.INK_DROP, Kind.BLOCKS, Needs.OWN);

      group("water-look", Needs.OWN, null);
      other(WATER_KIND, Needs.OWN_PAINTED);
      row(Style.CLEAR_WATER, Kind.NUMBER, Needs.CLEAR_WATER);
      row(Style.WAVES, Kind.NUMBER, Needs.CLEAR_WATER);
      row(Style.SURF, Kind.NUMBER, Needs.CLEAR_WATER);
      row(Style.MIRROR, Kind.NUMBER, Needs.CLEAR_WATER);
      row(Style.LIGHT_NET, Kind.NUMBER, Needs.CLEAR_WATER);
      row(Style.DEEP_TINT, Kind.NUMBER, Needs.CLEAR_WATER);
      row(Style.DEEP_FROM, Kind.BLOCKS, Needs.CLEAR_WATER);
      row(Style.WATER_COVER, Kind.NUMBER, Needs.PLAIN_WATER);
      sub(Style.WATER_COVER_DEEPER, Kind.NUMBER, Needs.PLAIN_WATER);
      sub(Style.WATER_COVER_MOST, Kind.NUMBER, Needs.PLAIN_WATER);
      sub(Style.WATER_DIM, Kind.NUMBER, Needs.PLAIN_WATER);
      sub(Style.WATER_LIGHT, Kind.NUMBER, Needs.PLAIN_WATER);
      sub(Style.WATER_GRAIN, Kind.NUMBER, Needs.PLAIN_WATER);

      group("colours", Needs.ALWAYS, null);
      row(Style.BRIGHTNESS, Kind.NUMBER, Needs.PAINTED);
      row(Style.SATURATION, Kind.NUMBER, Needs.ALWAYS);
      row(Style.CONTRAST, Kind.NUMBER, Needs.OWN);
      row(Style.EVEN_COLOURS, Kind.NUMBER, Needs.PAINTED);
      row(Style.SOFT_HIGHLIGHTS, Kind.NUMBER, Needs.OWN);

      group("haze", Needs.OWN, toggle("haze", part(Style.HAZE, 0.0, 1.0, Needs.ALWAYS), part(Style.LIGHT_TINT, 0.0, 0.0, Needs.NEVER), part(Style.SKYBOX_GLOW, 0.0, 0.0, Needs.NEVER)));
      row(Style.HAZE, Kind.NUMBER, Needs.OWN);
      sub(Style.HAZE_USUAL, Kind.NUMBER, Needs.OWN);
      sub(Style.HAZE_OWN, Kind.NUMBER, Needs.OWN);
      sub(Style.HAZE_MOST, Kind.NUMBER, Needs.OWN);
      sub(Style.HAZE_NEAR, Kind.NUMBER, Needs.OWN);
      sub(Style.HAZE_LAMPS, Kind.NUMBER, Needs.OWN);
      row(Style.LIGHT_TINT, Kind.NUMBER, Needs.OWN);
      sub(Style.SKYBOX_TINT, Kind.NUMBER, Needs.OWN);
      sub(Style.AMBIENT_TINT, Kind.NUMBER, Needs.OWN);
      row(Style.SKYBOX_GLOW, Kind.NUMBER, Needs.OWN);
      sub(Style.SKYBOX_LIGHT, Kind.NUMBER, Needs.OWN);

      group("night", Needs.PAINTED, null);
      row(Style.NIGHT, Kind.NUMBER, Needs.OWN);
      row(Style.MOON_COLOUR, Kind.COLOUR, Needs.OWN);
      row(Style.LAMP_COLOUR, Kind.COLOUR, Needs.OWN);
      row(Style.GLOW, Kind.NUMBER, Needs.PAINTED);
      row(Style.GLOW_SHADE, Kind.NUMBER, Needs.OWN);
   }

   private static final Set<String> ELSEWHERE = Set.of(Style.SUN_SOUTH.name, Style.LIVE_TIME.name, Style.LIVE_LIGHT.name, Style.GAME_LIGHT.name, Style.PLAIN_WATER.name);

   private StyleRows() {
   }

   private static boolean lit(Style s) {
      return s.get(Style.LIVE_LIGHT) > 0.0;
   }

   public static Switch named(String name) {
      for (Switch w : SWITCHES) {
         if (w.name.equals(name)) {
            return w;
         }
      }

      return null;
   }

   public static List<Row> all() {
      return all(TABLE, Style.keys(), Hours.parts());
   }

   static List<Row> table() {
      return List.copyOf(TABLE);
   }

   static List<Row> all(List<Row> table, List<Style.Key> keys, List<Hours.Part> parts) {
      Set<Object> known = new HashSet<>(ELSEWHERE);
      for (Row r : table) {
         known.add(r.key == null ? r.part : r.key.name);
      }

      List<Row> out = new ArrayList<>(table);
      List<Row> more = new ArrayList<>();
      for (Style.Key k : keys) {
         if (!known.contains(k.name)) {
            more.add(new Row(MORE, k.name, k.colour ? Kind.COLOUR : Kind.NUMBER, k, null, 0, Needs.ALWAYS, null, null));
         }
      }

      for (Hours.Part p : parts) {
         if (known.contains(p)) {
            continue;
         }

         String name = "hour." + p.name();
         if (p.many() == 3 && p.least() >= 0.0) {
            more.add(new Row(MORE, name, p.most() > 1.0 ? Kind.LIGHT : Kind.TINT, null, p, 0, Needs.LIT, null, null));
            if (p.most() > 1.0) {
               more.add(new Row(MORE, name + ".much", Kind.STRENGTH, null, p, 0, Needs.LIT, null, null));
            }
         } else {
            for (int i = 0; i < p.many(); i++) {
               more.add(new Row(MORE, p.many() == 1 ? name : name + "." + (i + 1), Kind.NUMBER, null, p, i, Needs.LIT, null, null));
            }
         }
      }

      if (!more.isEmpty()) {
         out.add(new Row(MORE, MORE, Kind.SWITCH, null, null, 0, Needs.ALWAYS, null, null));
         out.addAll(more);
      }

      return out;
   }
}
