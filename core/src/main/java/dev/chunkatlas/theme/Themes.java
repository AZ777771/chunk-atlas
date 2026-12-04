package dev.chunkatlas.theme;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;

public final class Themes {
   public static final String ROOT = "base";
   public static final String FLOATING = "floating";
   public static final String VANILLA = "vanilla";
   public static final String NORMAL = VANILLA;
   private static final String OLD_FLOATING = "simple";
   public static final int MOST_CHAIN = 8;
   private static final Pattern ID = Pattern.compile("[a-z0-9_-]{1,40}");
   private static final Pattern FILE = Pattern.compile("[A-Za-z0-9_-]{1,40}\\.png");
   private static final Pattern SPRITE = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_/.-]+");
   private static final Pattern ICONS = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_/.-]*/");

   private Themes() {
   }

   public static boolean validId(String id) {
      return id != null && ID.matcher(id).matches();
   }

   static String today(String id) {
      return OLD_FLOATING.equals(id) ? FLOATING : id;
   }

   public record Library(List<? extends Source> themes, List<? extends Source> frames, List<? extends Source> icons) {
   }

   public static final List<Keys.Key> FRAME_KEYS = List.of(
      Keys.MINIMAP_FRAME, Keys.MINIMAP_FADE_SQUARE, Keys.MINIMAP_FADE_SQUARE_STEPS, Keys.MINIMAP_FADE_ROUND, Keys.MINIMAP_FADE_ROUND_STEPS, Keys.MINIMAP_BLOCK_DARK, Keys.COMPASS_NORTH, Keys.COMPASS
   );
   public static final List<String> FRAME_PIECES = List.of(Pieces.MINIMAP_FRAME_ROUND, Pieces.MINIMAP_FRAME_SQUARE, Pieces.MINIMAP_OVERLAY, Pieces.INFO_BOX);
   private static final List<Keys.Key> ICON_KEYS = List.of(Keys.ICONS_TINTED);

   public static Look resolve(String id, List<? extends Source> sources, Map<String, String> changes, Consumer<String> log) {
      return resolve(new Choice(id, changes), new Library(sources, List.of(), List.of()), log);
   }

   public static Look resolve(Choice choice, Library library, Consumer<String> log) {
      List<Theme> chain = chain("Theme", choice.theme(), library.themes(), log);
      if (chain == null) {
         chain = chain("Theme", NORMAL, library.themes(), log);
      }

      return new Builder(library, log).build(chain == null ? List.of() : chain, choice);
   }

   private static List<Theme> chain(String what, String id, List<? extends Source> sources, Consumer<String> log) {
      List<Theme> out = new ArrayList<>();
      Set<String> seen = new HashSet<>();
      String at = today(id);
      while (at != null) {
         boolean first = out.isEmpty();
         if (!seen.add(at) || out.size() >= MOST_CHAIN) {
            log.accept(what + " " + id + ": its parents go round in a circle or are too many; using " + ROOT + " below " + at);
            break;
         }

         Theme theme = find(at, sources, log);
         if (theme == null) {
            if (at.equals(ROOT) || at.equals(FLOATING) || at.equals(NORMAL)) {
               break;
            } else if (first) {
               log.accept(what + " " + at + " is missing or can't be read; using " + ROOT);
               return null;
            }

            log.accept(what + " " + id + ": parent " + at + " is missing or can't be read; using " + ROOT + " instead");
            at = ROOT;
            continue;
         }

         out.add(theme);
         at = today(theme.parent);
      }

      return out;
   }

   private static Theme find(String id, List<? extends Source> sources, Consumer<String> log) {
      if (!validId(id)) {
         return null;
      }

      for (Source source : sources) {
         String text;
         try {
            text = source.text(id);
         } catch (RuntimeException e) {
            log.accept(source.file(id) + ": can't be read (" + e.getClass().getSimpleName() + ")");
            continue;
         }

         if (text != null) {
            try {
               return Theme.read(id, text, source);
            } catch (RuntimeException e) {
               log.accept(source.file(id) + ": not a theme file (" + e.getMessage() + ")");
               return null;
            }
         }
      }

      return null;
   }

   private record Layer(Map<String, Object> fields, Theme theme) {
   }

   private static final class Builder {
      private final Library library;
      private final Consumer<String> log;
      private final int[] values = new int[Keys.count()];
      private final Map<String, List<Layer>> layers = new LinkedHashMap<>();
      private final List<Look.Icons> icons = new ArrayList<>();

      Builder(Library library, Consumer<String> log) {
         this.library = library;
         this.log = log;
         for (Keys.Key key : Keys.all()) {
            this.values[key.at] = key.normal;
         }

         Pieces.names().forEach(this::clear);
      }

      private void clear(String piece) {
         List<Layer> list = new ArrayList<>();
         list.add(new Layer(Pieces.normal(piece), null));
         this.layers.put(piece, list);
      }

      Look build(List<Theme> chain, Choice choice) {
         for (int i = chain.size() - 1; i >= 0; i--) {
            Theme theme = chain.get(i);
            if (theme.frame != null) {
               this.frame(theme.frame);
            }

            List<Look.Icons> set = theme.icons != null && !theme.icons.contains(":") ? this.iconSet(theme.icons) : List.of();
            this.say(theme, null, null);
            List<Look.Icons> own = new ArrayList<>(List.of(new Look.Icons(theme.id, theme.source, "icons/", this.sprites(theme, theme.icons != null && theme.icons.contains(":") ? theme.icons : null))));
            own.addAll(set);
            this.icons.addAll(0, own);
         }

         if (choice.frame() != null) {
            this.frame(choice.frame());
         }

         if (choice.icons() != null) {
            this.icons.addAll(0, this.iconSet(choice.icons()));
         }

         this.changes(choice.changes());
         Map<String, Piece> pieces = new LinkedHashMap<>();
         for (Map.Entry<String, List<Layer>> e : this.layers.entrySet()) {
            String followed = Pieces.followed(e.getKey());
            if (followed != null && e.getValue().size() == 1) {
               e.setValue(this.layers.get(followed));
            }

            pieces.put(e.getKey(), piece(e.getKey(), e.getValue(), this.values, this.log));
         }

         return new Look(chain.isEmpty() ? ROOT : chain.get(0).id, chain.isEmpty() ? "Floating" : chain.get(0).name, this.values, pieces, List.copyOf(this.icons));
      }

      private void say(Theme theme, List<Keys.Key> keys, List<String> only) {
         for (Map<String, Object> given : List.of(theme.colours, theme.numbers)) {
            for (Map.Entry<String, Object> e : given.entrySet()) {
               Keys.Key key = Keys.named(e.getKey());
               if (key == null || key.colour != (given == theme.colours)) {
                  this.log.accept(theme.file() + ": " + e.getKey() + ": there is no such " + (given == theme.colours ? "colour" : "number"));
               } else if (keys != null && !keys.contains(key)) {
                  this.log.accept(theme.file() + ": " + e.getKey() + ": not part of " + (keys == ICON_KEYS ? "a set of icons" : "a minimap frame"));
               } else {
                  set(this.values, key, e.getValue(), theme.file(), this.log);
               }
            }
         }

         for (String name : theme.pieces.keySet()) {
            List<Layer> list = this.layers.get(name);
            if (list == null || only != null && !only.contains(name)) {
               this.log.accept(theme.file() + ": " + name + ": " + (list == null ? "there is no such piece" : "not part of " + (keys == ICON_KEYS ? "a set of icons" : "a minimap frame")));
            } else {
               list.add(new Layer(checked(theme.file() + ": " + name, fields(theme, name, 0, this.log), this.log), theme));
            }
         }
      }

      private void frame(String id) {
         List<Theme> chain = chain("Minimap frame", id, this.library.frames(), this.log);
         if (chain == null) {
            return;
         }

         FRAME_KEYS.forEach(key -> this.values[key.at] = key.normal);
         FRAME_PIECES.forEach(this::clear);
         for (int i = chain.size() - 1; i >= 0; i--) {
            this.say(chain.get(i), FRAME_KEYS, FRAME_PIECES);
         }
      }

      private List<Look.Icons> iconSet(String id) {
         List<Look.Icons> out = new ArrayList<>();
         List<Theme> chain = chain("Set of icons", id, this.library.icons(), this.log);
         if (chain != null) {
            ICON_KEYS.forEach(key -> this.values[key.at] = key.normal);
            for (int i = chain.size() - 1; i >= 0; i--) {
               this.say(chain.get(i), ICON_KEYS, List.of());
            }

            chain.forEach(set -> out.add(new Look.Icons(set.id, set.source, "", this.sprites(set, set.sprites))));
         }

         return out;
      }

      private String sprites(Theme theme, String sprites) {
         if (sprites != null && !ICONS.matcher(sprites).matches()) {
            this.log.accept(theme.file() + ": icons: " + sprites + " is not a folder of sprites such as chunkatlas:icon/coloured/");
            return null;
         }

         return sprites;
      }

      private void changes(Map<String, String> changes) {
         for (Map.Entry<String, String> e : changes.entrySet()) {
            String key = e.getKey();
            if (key.startsWith("piece.")) {
               String[] parts = key.split("\\.", 3);
               List<Layer> list = parts.length == 3 ? this.layers.get(parts[1]) : null;
               if (list == null || OF_PICTURE.contains(parts[2]) || !FIELDS.containsKey(parts[2])) {
                  this.log.accept(YOURS + ": " + key + ": there is no such piece or field");
               } else {
                  list.add(new Layer(checked(YOURS + ": piece." + parts[1], Map.of(parts[2], parse(e.getValue())), this.log), null));
               }
            } else if (Keys.named(key) != null) {
               set(this.values, Keys.named(key), e.getValue(), YOURS, this.log);
            } else {
               this.log.accept(YOURS + ": " + key + ": there is no such key");
            }
         }
      }
   }

   private static final String YOURS = "config/chunkatlas/theme.json";
   private static final Map<String, String> FIELDS = Map.ofEntries(
      Map.entry("fill", "colour"), Map.entry("edge", "colour"), Map.entry("text", "colour"), Map.entry("shadow", "true or false"), Map.entry("mark", "true or false"),
      Map.entry("pad", "number"), Map.entry("texture", "name"), Map.entry("sprite", "name"), Map.entry("size", "list of 2 numbers"), Map.entry("cut", "list of 4 numbers"),
      Map.entry("tile", "true or false"), Map.entry("unit", "number"), Map.entry("grow", "list of 4 numbers"), Map.entry("tint", "colour"), Map.entry("block", "name")
   );

   private static Map<String, Object> fields(Theme theme, String name, int depth, Consumer<String> log) {
      Map<String, Object> own = new LinkedHashMap<>(theme.pieces.get(name));
      Object like = own.remove("like");
      if (like == null) {
         return own;
      }

      if (!theme.pieces.containsKey(like) || depth >= MOST_CHAIN) {
         log.accept(theme.file() + ": " + name + ": like: this file has no piece " + like);
         return own;
      }

      Map<String, Object> out = fields(theme, (String)like, depth + 1, log);
      out.putAll(own);
      return out;
   }

   private static Map<String, Object> checked(String where, Map<String, Object> fields, Consumer<String> log) {
      Map<String, Object> out = new LinkedHashMap<>();
      for (Map.Entry<String, Object> e : fields.entrySet()) {
         String kind = FIELDS.get(e.getKey());
         Object v = e.getValue();
         boolean ok = kind != null && switch (kind) {
            case "colour" -> isColour(v);
            case "true or false" -> v instanceof Boolean;
            case "number" -> v instanceof Number;
            case "name" -> v instanceof String;
            case "list of 2 numbers" -> ints(v, 2, 0, Piece.MOST_SIZE) != null;
            default -> ints(v, 4, 0, Piece.MOST_SIZE) != null;
         };
         if (ok) {
            out.put(e.getKey(), v);
         } else {
            log.accept(where + ": " + e.getKey() + ": " + (kind == null ? "a piece has no such field" : v + " is not a " + kind));
         }
      }

      return out;
   }

   private static boolean isColour(Object v) {
      try {
         colour(v, NO_VALUES);
         return true;
      } catch (IllegalArgumentException e) {
         return false;
      }
   }

   private static final int[] NO_VALUES = new int[Keys.count()];

   private static Object parse(String text) {
      if (text.equals("true") || text.equals("false")) {
         return Boolean.valueOf(text);
      }

      try {
         return Double.valueOf(text);
      } catch (NumberFormatException e) {
         return text;
      }
   }

   private static void set(int[] values, Keys.Key key, Object value, String from, Consumer<String> log) {
      try {
         if (key.colour) {
            values[key.at] = colour(value, null);
         } else {
            double n = value instanceof Number x ? x.doubleValue() : Double.parseDouble(String.valueOf(value));
            if (Double.isNaN(n)) {
               throw new NumberFormatException();
            }

            values[key.at] = key.limit((int)Math.max(-1.0E9, Math.min(1.0E9, Math.round(n))));
         }
      } catch (IllegalArgumentException e) {
         log.accept(from + ": " + key.name + ": " + value + " is not a " + (key.colour ? "colour (#RRGGBB or #AARRGGBB)" : "number"));
      }
   }

   static int colour(Object v, int[] values) {
      if (v instanceof String s) {
         if (s.startsWith("@") && values != null) {
            Keys.Key key = Keys.named(s.substring(1));
            if (key != null && key.colour) {
               return values[key.at];
            }
         } else if (s.matches("#[0-9A-Fa-f]{6}")) {
            return 0xFF000000 | Integer.parseUnsignedInt(s.substring(1), 16);
         } else if (s.matches("#[0-9A-Fa-f]{8}")) {
            return (int)Long.parseLong(s.substring(1), 16);
         }
      }

      throw new IllegalArgumentException("colour");
   }

   private static final List<String> OF_PICTURE = List.of("texture", "sprite", "block", "size", "cut", "tile", "unit", "grow", "tint");

   private static boolean hasPicture(Map<String, Object> fields) {
      return fields.get("texture") instanceof String || fields.get("sprite") instanceof String || fields.get("block") instanceof String;
   }

   private static Piece piece(String name, List<Layer> list, int[] values, Consumer<String> log) {
      List<Layer> use = new ArrayList<>(list);
      while (true) {
         Map<String, Object> spec = new LinkedHashMap<>();
         Layer art = null;
         for (Layer layer : use) {
            if (hasPicture(layer.fields)) {
               if (layer.fields.get("sprite") instanceof String || spec.get("sprite") instanceof String || layer.fields.get("block") instanceof String || spec.get("block") instanceof String) {
                  OF_PICTURE.forEach(spec::remove);
               }

               art = layer;
            }

            spec.putAll(layer.fields);
         }

         String problem = null;
         Piece built = null;
         if (art != null && !"".equals(spec.get("texture"))) {
            problem = checkArt(name, spec, art);
         }

         if (problem == null) {
            built = make(name, spec, art, values);
            problem = "size [w, h] and cut [l, t, r, b] are missing or don't fit the picture";
         }

         if (built != null) {
            return built;
         }

         int at = use.indexOf(art);
         log.accept((art == null || art.theme == null ? YOURS : art.theme.file()) + ": " + name + ": " + problem + "; using the picture below it");
         Map<String, Object> without = new LinkedHashMap<>(art.fields);
         OF_PICTURE.forEach(without::remove);
         use.set(at, new Layer(without, art.theme));
      }
   }

   private static String checkArt(String name, Map<String, Object> spec, Layer art) {
      if (art.fields.get("block") instanceof String block) {
         return !FRAME_PIECES.contains(name)
            ? "only the minimap's frame can be made of a block"
            : block.equals(Piece.PLAYERS_BLOCK) || SPRITE.matcher(block).matches() ? null : "block " + block + " is not a name such as minecraft:oak_planks";
      }

      if (art.fields.get("sprite") instanceof String sprite) {
         if (!SPRITE.matcher(sprite).matches()) {
            return "sprite " + sprite + " is not a name such as minecraft:widget/button";
         } else if (!(art.fields.get("texture") instanceof String)) {
            return null;
         }
      }

      String file = (String)art.fields.get("texture");
      if (!FILE.matcher(file).matches()) {
         return "picture " + file + " is not a plain .png file name";
      } else if (art.theme == null || !art.theme.source.has(art.theme.id, file)) {
         return "picture " + file + " is missing";
      }

      return null;
   }

   private static int[] ints(Object v, int n, int least, int most) {
      if (v instanceof List<?> list && list.size() == n) {
         int[] out = new int[n];
         for (int i = 0; i < n; i++) {
            if (!(list.get(i) instanceof Number x)) {
               return null;
            }

            out[i] = (int)Math.max(least, Math.min(most, Math.round(x.doubleValue())));
         }

         return out;
      }

      return null;
   }

   private static Piece make(String name, Map<String, Object> spec, Layer art, int[] values) {
      Map<String, Object> normal = Pieces.normal(name);
      int fill = colour(spec.get("fill"), values);
      int edge = colour(spec.get("edge"), values);
      int text = colour(spec.get("text"), values);
      int tint = spec.containsKey("tint") ? colour(spec.get("tint"), values) : -1;
      boolean shadow = spec.get("shadow") instanceof Boolean b ? b : (Boolean)normal.get("shadow");
      boolean mark = spec.get("mark") instanceof Boolean b ? b : Boolean.TRUE.equals(normal.get("mark"));
      boolean tile = spec.get("tile") instanceof Boolean b && b;
      int pad = spec.get("pad") instanceof Number n ? (int)Math.max(0, Math.min(64, Math.round(n.doubleValue()))) : ((Number)normal.get("pad")).intValue();
      if (art == null || "".equals(spec.get("texture"))) {
         return new Piece(fill, edge, text, shadow, pad, mark, null, null, 0, 0, 0, 0, 0, 0, false, 0, Piece.Grow.NONE, -1, null);
      }

      if (spec.get("block") instanceof String block) {
         return new Piece(fill, edge, text, shadow, pad, mark, null, null, 0, 0, 0, 0, 0, 0, false, 0, Piece.Grow.NONE, -1, block);
      }

      int[] size = ints(spec.get("size"), 2, 1, Piece.MOST_SIZE);
      int[] cut = ints(spec.get("cut"), 4, 0, Piece.MOST_SIZE);
      int[] out = ints(spec.get("grow"), 4, 0, 32);
      Piece.Grow grow = out == null ? Piece.Grow.NONE : new Piece.Grow(out[0], out[1], out[2], out[3]);
      int unit = spec.get("unit") instanceof Number n ? (int)Math.max(0, Math.min(Piece.MOST_SIZE, Math.round(n.doubleValue()))) : 0;
      String sprite = spec.get("sprite") instanceof String s ? s : null;
      if (sprite != null && size == null && cut == null) {
         return new Piece(fill, edge, text, shadow, pad, mark, null, sprite, 0, 0, 0, 0, 0, 0, false, 0, grow, tint, null);
      }

      if (size == null || cut == null || cut[0] + cut[2] >= size[0] || cut[1] + cut[3] >= size[1]) {
         return null;
      }

      Piece.Art file = !(art.fields.get("texture") instanceof String) ? null : new Piece.Art(art.theme.id, (String)spec.get("texture"), art.theme.source);
      return new Piece(fill, edge, text, shadow, pad, mark, file, sprite, size[0], size[1], cut[0], cut[1], cut[2], cut[3], tile, unit, grow, tint, null);
   }
}
