package dev.chunkatlas;

import dev.chunkatlas.engine.Style;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import net.minecraft.client.resources.language.I18n;

public final class MapStyles {
   private static final long MOST_BYTES = 1L << 20;

   private static Map<String, Style> styles;
   private static Object[] nowFor;
   private static Style now;
   private static Style flat;
   private static Style live;
   private static double water;
   private static double waterSpeed;

   private MapStyles() {
   }

   private static Path folder() {
      return ChunkAtlas.settingsDir().resolve("styles");
   }

   public static synchronized void reload() {
      Map<String, Style> found = new LinkedHashMap<>();
      for (String id : Style.SHIPPED) {
         found.put(id, Style.shipped(id));
      }

      Path folder = folder();
      if (Files.isDirectory(folder)) {
         List<Path> files = new ArrayList<>();
         try (Stream<Path> list = Files.list(folder)) {
            list.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().forEach(files::add);
         } catch (IOException | RuntimeException e) {
            skipped("styles", e);
         }

         for (Path p : files) {
            String name = p.getFileName().toString();
            try {
               if (Files.size(p) > MOST_BYTES) {
                  throw new IOException("too big");
               }

               String text = Files.readString(p, StandardCharsets.UTF_8);
               if (!com.google.gson.JsonParser.parseString(text).isJsonObject()) {
                  throw new IOException("not a JSON object");
               }

               found.put("my:" + name.substring(0, name.length() - 5), Style.read(text));
            } catch (IOException | RuntimeException e) {
               skipped(name, e);
            }
         }
      }

      styles = found;
      nowFor = null;
   }

   private static void skipped(String name, Exception e) {
      org.slf4j.LoggerFactory.getLogger("Chunk Atlas").warn("Map style {} can't be read and is left out ({})", name, e.getClass().getSimpleName());
   }

   private static synchronized Map<String, Style> styles() {
      if (styles == null) {
         reload();
      }

      return styles;
   }

   public static List<String> ids() {
      return List.copyOf(styles().keySet());
   }

   public static String name(String id) {
      String key = "chunkatlas.style." + id;
      if (id.startsWith("my:")) {
         return id.substring(3);
      } else if (net.minecraft.locale.Language.getInstance().has(key)) {
         return I18n.get(key);
      }

      return id.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + id.substring(1).replace('-', ' ');
   }

   public static synchronized Style now() {
      Object[] from = {Settings.changes(), styles()};
      if (nowFor == null || !Objects.equals(nowFor[0], from[0]) || nowFor[1] != from[1]) {
         String id = chosen();
         Style s = styles().get(id);
         Map<String, String> changes = Settings.styleChanges(id);
         for (Style.Key k : changes.isEmpty() ? List.<Style.Key>of() : Style.keys()) {
            String v = changes.get(k.name);
            if (v != null) {
               try {
                  s = s.with(k, k.colour && v.startsWith("#") ? Integer.parseInt(v.substring(1), 16) : Double.parseDouble(v));
               } catch (NumberFormatException ignored) {
               }
            }
         }

         boolean moves = Settings.motion() && s.get(Style.MOTION_WATER_SPEED) > 0.0;
         water = moves ? s.get(Style.MOTION_WATER) : 0.0;
         waterSpeed = s.get(Style.MOTION_WATER_SPEED);
         live = s;
         s = (Settings.mapLeans() ? s : s.flat()).still();
         if (!s.equals(now)) {
            now = s;
            flat = s.flat().equals(flat) ? flat : s.flat();
         }

         nowFor = from;
      }

      return now;
   }

   public static synchronized Style flat() {
      now();
      return flat;
   }

   public static synchronized Style live() {
      now();
      return live;
   }

   public static synchronized double water() {
      now();
      return water;
   }

   public static synchronized double waterSpeed() {
      now();
      return waterSpeed;
   }

   public static String chosen() {
      String id = Settings.mapStyle();
      return styles().containsKey(id) ? id : Style.SHIPPED.get(0);
   }

   public static boolean canLean() {
      String id = chosen();
      return styles().get(id).get(Style.LEAN) > 0.0 || now().get(Style.LEAN) > 0.0 || Settings.styleChanges(id).containsKey(Style.LEAN.name);
   }

   public static boolean detailedTops() {
      return now().get(Style.MAP_TOPS) >= 0.5;
   }
}
