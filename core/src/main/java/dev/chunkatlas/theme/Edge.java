package dev.chunkatlas.theme;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

public final class Edge {
   public static final String JSON = "edge.json";
   public static final int MOST_WIDTH = 160;
   public static final int MOST_BANDS = 6;
   public static final int MOST_LINES = 2;
   public static final int MOST_SHADOWS = 2;
   public static final int MOST_PICTURE = 256;
   private static final int MOST_CHAIN = 8;
   private static final Pattern FILE = Pattern.compile("[A-Za-z0-9_-]{1,40}\\.png");
   private static final Set<String> KNOWN = Set.of(
      "name", "parent", "normal", "beyond", "width", "bands", "fray", "fray-width", "line", "shadow", "pixel", "above", "night", "air", "rain", "moves", "small-holes"
   );
   private static final Set<String> PAINT = Set.of("colour", "picture", "strength", "land", "width");

   public enum Land {
      COVER, TINT, GREY, PALE
   }

   public record Picture(int wide, int tall, int[] argb) {
   }

   public record Paint(int rgb, Picture picture, double strength, Land land) {
   }

   public record Band(double width, Paint paint) {
   }

   public record Line(double width, int rgb) {
   }

   public record Shadow(double x, double z, int rgb, double strength) {
   }

   public final String id;
   public final String name;
   public final boolean normal;
   public final Paint beyond;
   public final List<Band> bands;
   public final Picture fray;
   public final double frayWidth;
   public final List<Line> lines;
   public final List<Shadow> shadows;
   public final int pixel;
   public final boolean above;
   public final boolean night;
   public final boolean air;
   public final int rain;
   public final double movesX;
   public final double movesZ;
   public final boolean smallHoles;

   private Edge(String id, Top top) {
      this.id = id;
      this.name = top.get("name") instanceof String s && !s.isBlank() ? s.strip() : id;
      this.normal = top.flag("normal");
      this.pixel = (int)top.number("pixel", 1.0, 1.0, 16.0);
      if (Integer.bitCount(this.pixel) != 1) {
         throw new IllegalArgumentException("\"pixel\" is " + this.pixel + ", not 1, 2, 4, 8 or 16");
      }

      this.beyond = top.paint("beyond", top.get("beyond"), top.source("beyond"));
      boolean none = this.beyond.strength == 0.0;
      double width = top.number("width", none ? 0.0 : 24.0, 0.0, MOST_WIDTH);
      Object fray = top.get("fray");
      this.fray = fray instanceof String file && !file.equals("none") ? top.picture("fray", file, top.source("fray")) : fray == null && width > 0.0 ? normalFray() : null;
      if (fray != null && !(fray instanceof String)) {
         throw new IllegalArgumentException("\"fray\" isn't a picture's name in quotes, or \"none\"");
      }

      this.frayWidth = this.fray == null ? 0.0 : top.number("fray-width", width / 3.0, 0.0, MOST_WIDTH);
      this.bands = List.copyOf(this.bands(top, Math.max(0.0, width - this.frayWidth), none));
      List<Line> lines = new ArrayList<>();
      for (Object o : several(top.get("line"))) {
         lines.add(o instanceof Map<?, ?> m ? new Line(number("line: width", m.get("width"), 1.0, 0.0, 16.0), colour("line", m.get("colour"))) : new Line(1.0, colour("line", o)));
      }

      most("lines", lines.size(), MOST_LINES);
      this.lines = List.copyOf(lines);
      List<Shadow> shadows = new ArrayList<>();
      for (Object o : several(top.get("shadow"))) {
         if (!(o instanceof Map<?, ?> m)) {
            throw new IllegalArgumentException("\"shadow\" isn't in { } or a list of those");
         }

         shadows.add(
            new Shadow(
               number("shadow: x", m.get("x"), 2.0, -64.0, 64.0), number("shadow: z", m.get("z"), 2.0, -64.0, 64.0), m.get("colour") == null ? 0 : colour("shadow", m.get("colour")),
               number("shadow: strength", m.get("strength"), 0.3, 0.0, 1.0)
            )
         );
      }

      most("shadows", shadows.size(), MOST_SHADOWS);
      this.shadows = List.copyOf(shadows);
      this.above = top.flag("above");
      this.night = top.flag("night");
      this.air = top.flag("air");
      this.rain = top.get("rain") == null ? 0xFFFFFF : colour("rain", top.get("rain"));
      Object moves = top.get("moves");
      if (moves != null && !(moves instanceof List<?> l && l.size() == 2)) {
         throw new IllegalArgumentException("\"moves\" isn't two numbers in [ ]");
      }

      this.movesX = moves == null ? 0.0 : number("moves", ((List<?>)moves).get(0), 0.0, -64.0, 64.0);
      this.movesZ = moves == null ? 0.0 : number("moves", ((List<?>)moves).get(1), 0.0, -64.0, 64.0);
      this.smallHoles = top.flag("small-holes");
   }

   private List<Band> bands(Top top, double width, boolean none) {
      Object given = top.get("bands");
      if (given == null) {
         List<Band> out = new ArrayList<>();
         for (int i = 0; i < 3 && !none && width > 0.0; i++) {
            out.add(new Band(width / 3.0, new Paint(this.beyond.rgb, this.beyond.picture, this.beyond.strength * (0.75 - i * 0.25), Land.COVER)));
         }

         return out;
      } else if (!(given instanceof List<?> list)) {
         throw new IllegalArgumentException("\"bands\" isn't a list in [ ]");
      } else {
         most("bands", list.size(), MOST_BANDS);
         double[] wide = new double[list.size()];
         double left = width;
         int open = 0;
         for (int i = 0; i < wide.length; i++) {
            Object w = list.get(i) instanceof Map<?, ?> m ? m.get("width") : null;
            wide[i] = w == null ? -1.0 : number("band " + (i + 1) + ": width", w, 0.0, 0.0, MOST_WIDTH);
            left -= Math.max(0.0, wide[i]);
            open += wide[i] < 0.0 ? 1 : 0;
         }

         List<Band> out = new ArrayList<>();
         double all = this.frayWidth;
         for (int i = 0; i < wide.length; i++) {
            double w = wide[i] < 0.0 ? Math.max(0.0, left) / open : wide[i];
            all += w;
            out.add(new Band(w, top.paint("band " + (i + 1), list.get(i), top.source("bands"))));
         }

         if (all > MOST_WIDTH) {
            throw new IllegalArgumentException("the bands are " + Math.round(all) + " blocks wide together; " + MOST_WIDTH + " are the most");
         }

         return out;
      }
   }

   public double reach() {
      double out = this.frayWidth;
      for (Band b : this.bands) {
         out += b.width;
      }

      double thrown = 0.0;
      for (Shadow s : this.shadows) {
         thrown = Math.max(thrown, Math.hypot(s.x, s.z));
      }

      return Math.max(out, this.frayWidth + thrown);
   }

   public boolean isEmpty() {
      return this.beyond.strength == 0.0 && this.lines.isEmpty() && this.bands.stream().allMatch(b -> b.paint.strength == 0.0 || b.width == 0.0);
   }

   public boolean ofLand() {
      return this.bands.stream().anyMatch(b -> b.paint.land != Land.COVER && b.paint.strength > 0.0);
   }

   public static Edge read(String id, List<? extends Source> sources, Consumer<String> log) {
      Top top = new Top();
      Set<String> seen = new HashSet<>();
      for (String at = id; at != null; ) {
         if (!seen.add(at) || seen.size() > MOST_CHAIN) {
            throw new IllegalArgumentException("its parents go round in a circle or are too many");
         }

         Source from = null;
         String text = null;
         for (int i = 0; i < sources.size() && text == null && Themes.validId(at); i++) {
            from = sources.get(i);
            text = from.text(at);
         }

         if (text == null) {
            throw new IllegalArgumentException(at.equals(id) ? "there is no " + JSON + " that can be read" : "its parent " + at + " isn't there");
         }

         Object root;
         try {
            root = Json.parse(text);
         } catch (RuntimeException e) {
            throw new IllegalArgumentException(from.file(at) + ": " + (e instanceof IllegalArgumentException ? e.getMessage() : "ends too early"));
         }

         if (!(root instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException(from.file(at) + ": not an object");
         }

         for (Map.Entry<?, ?> e : map.entrySet()) {
            String key = (String)e.getKey();
            if (!KNOWN.contains(key)) {
               log.accept(from.file(at) + ": \"" + key + "\" means nothing in an edge");
            } else if (!key.equals("parent") && (at.equals(id) || !key.equals("name") && !key.equals("normal"))) {
               top.add(key, e.getValue(), at, from);
            }
         }

         at = map.get("parent") instanceof String s && !s.isBlank() ? s.strip() : null;
      }

      return new Edge(id, top);
   }

   private static List<?> several(Object o) {
      return o instanceof List<?> l ? l : o == null || o.equals("none") ? List.of() : List.of(o);
   }

   private static void most(String what, int many, int most) {
      if (many > most) {
         throw new IllegalArgumentException(many + " " + what + "; " + most + " are the most");
      }
   }

   private static double number(String what, Object o, double otherwise, double least, double most) {
      if (o == null) {
         return otherwise;
      } else if (o instanceof Double d && d >= least && d <= most) {
         return d;
      } else {
         throw new IllegalArgumentException(what + " isn't a number from " + plain(least) + " to " + plain(most));
      }
   }

   private static String plain(double v) {
      return v == Math.rint(v) ? String.valueOf((long)v) : String.valueOf(v);
   }

   public static double bright(int rgb) {
      return ((rgb >> 16 & 255) * 0.3 + (rgb >> 8 & 255) * 0.59 + (rgb & 255) * 0.11) / 255.0;
   }

   public int ground() {
      if (this.beyond.picture == null) {
         return this.beyond.rgb;
      }

      long[] sum = new long[3];
      for (int c : this.beyond.picture.argb) {
         for (int k = 0; k < 3; k++) {
            sum[k] += c >> k * 8 & 255;
         }
      }

      int out = 0;
      for (int k = 0; k < 3; k++) {
         out |= (int)(sum[k] / this.beyond.picture.argb.length * (this.beyond.rgb >> k * 8 & 255) / 255L) << k * 8;
      }

      return out;
   }

   private static int colour(String what, Object o) {
      if (o instanceof String s && s.matches("#[0-9A-Fa-f]{6}")) {
         return Integer.parseInt(s.substring(1), 16);
      } else {
         throw new IllegalArgumentException(what + ": " + o + " isn't a colour like \"#B9C7D6\"");
      }
   }

   private static final class Top {
      private record Said(Object value, String id, Source source) {
      }

      private final Map<String, Said> all = new LinkedHashMap<>();

      void add(String key, Object value, String id, Source source) {
         this.all.putIfAbsent(key, new Said(value, id, source));
      }

      Object get(String key) {
         Said s = this.all.get(key);
         return s == null ? null : s.value;
      }

      Said source(String key) {
         return this.all.get(key);
      }

      boolean flag(String key) {
         Object o = this.get(key);
         if (o != null && !(o instanceof Boolean)) {
            throw new IllegalArgumentException("\"" + key + "\" isn't true or false");
         }

         return o != null && (Boolean)o;
      }

      double number(String key, double otherwise, double least, double most) {
         return Edge.number("\"" + key + "\"", this.get(key), otherwise, least, most);
      }

      Paint paint(String what, Object o, Said from) {
         if (o == null || o.equals("none")) {
            return new Paint(0, null, 0.0, Land.COVER);
         } else if (o instanceof String s && s.startsWith("#")) {
            return new Paint(colour(what, s), null, 1.0, Land.COVER);
         } else if (o instanceof String s) {
            return new Paint(0xFFFFFF, this.picture(what, s, from), 1.0, Land.COVER);
         } else if (!(o instanceof Map<?, ?> m)) {
            throw new IllegalArgumentException(what + " isn't a colour, a picture's name or something in { }");
         } else {
            for (Object key : m.keySet()) {
               if (!PAINT.contains(key)) {
                  throw new IllegalArgumentException(what + ": \"" + key + "\" means nothing there");
               }
            }

            Object picture = m.get("picture");
            if (picture != null && !(picture instanceof String)) {
               throw new IllegalArgumentException(what + ": \"picture\" isn't a name in quotes");
            } else if (picture == null && m.get("colour") == null) {
               throw new IllegalArgumentException(what + " has no colour and no picture");
            }

            Land land = Land.COVER;
            if (m.get("land") != null) {
               try {
                  land = Land.valueOf(String.valueOf(m.get("land")).toUpperCase(Locale.ROOT));
               } catch (IllegalArgumentException e) {
                  throw new IllegalArgumentException(what + ": \"land\" is " + m.get("land") + ", not cover, tint, grey or pale");
               }
            }

            return new Paint(
               m.get("colour") == null ? 0xFFFFFF : colour(what, m.get("colour")), picture == null ? null : this.picture(what, (String)picture, from),
               Edge.number(what + ": strength", m.get("strength"), 1.0, 0.0, 1.0), land
            );
         }
      }

      Picture picture(String what, String file, Said from) {
         if (!FILE.matcher(file).matches()) {
            throw new IllegalArgumentException(what + ": " + file + " isn't a colour like \"#B9C7D6\" or the name of a .png in the folder");
         }

         byte[] png = from.source.has(from.id, file) ? from.source.bytes(from.id, file) : null;
         if (png == null) {
            throw new IllegalArgumentException(what + ": " + file + " isn't there, or is too big a file");
         }

         if (png.length >= 24 && (side(png, 16) > MOST_PICTURE || side(png, 20) > MOST_PICTURE)) {
            throw new IllegalArgumentException(what + ": " + file + " is " + side(png, 16) + " x " + side(png, 20) + "; " + MOST_PICTURE + " x " + MOST_PICTURE + " is the most");
         }

         BufferedImage image;
         try {
            image = ImageIO.read(new ByteArrayInputStream(png));
         } catch (IOException | RuntimeException e) {
            image = null;
         }

         if (image == null || image.getWidth() > MOST_PICTURE || image.getHeight() > MOST_PICTURE) {
            throw new IllegalArgumentException(what + ": " + file + " isn't a picture that can be read");
         }

         return new Picture(image.getWidth(), image.getHeight(), image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth()));
      }

      private static long side(byte[] png, int at) {
         return (png[at] & 255L) << 24 | (png[at + 1] & 255L) << 16 | (png[at + 2] & 255L) << 8 | png[at + 3] & 255L;
      }
   }

   private static Picture normalFray;

   private static synchronized Picture normalFray() {
      if (normalFray == null) {
         int n = 32;
         int[] out = new int[n * n];
         for (int i = 0; i < out.length; i++) {
            double v = patch(i % n, i / n, 4, 1) * 0.5 + patch(i % n, i / n, 8, 2) * 0.3 + patch(i % n, i / n, 16, 3) * 0.2;
            int grey = (int)Math.max(0, Math.min(4, Math.floor((v - 0.2) / 0.6 * 5.0))) * 63;
            out[i] = 0xFF000000 | grey * 0x10101;
         }

         normalFray = new Picture(n, n, out);
      }

      return normalFray;
   }

   private static double patch(int x, int z, int many, int seed) {
      double u = (double)x * many / 32.0;
      double v = (double)z * many / 32.0;
      int a = (int)u;
      int b = (int)v;
      u -= a;
      v -= b;
      double top = dot(a, b, many, seed) * (1.0 - u) + dot(a + 1, b, many, seed) * u;
      double bottom = dot(a, b + 1, many, seed) * (1.0 - u) + dot(a + 1, b + 1, many, seed) * u;
      return top * (1.0 - v) + bottom * v;
   }

   private static double dot(int a, int b, int many, int seed) {
      int n = (a % many + seed * 57) * 374761393 + (b % many) * 668265263;
      n = (n ^ n >>> 13) * 1274126177;
      return ((n ^ n >>> 16) & 0xFFFF) / 65535.0;
   }
}
