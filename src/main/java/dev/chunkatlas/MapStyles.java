package dev.chunkatlas;

import dev.chunkatlas.engine.Profiles;
import dev.chunkatlas.engine.Safe;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.engine.StyleFile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.resources.language.I18n;

public final class MapStyles {
   public static final long MOST_BYTES = 1L << 20;
   private static final String MY = "my:";
   private static final String END = ".json";
   private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Chunk Atlas");

   private static Map<String, StyleFile> styles;
   private static final Map<String, Path> CHANGES = new HashMap<>();
   private static final Map<String, StyleFile> SHIPPED = new HashMap<>();
   private static final Map<String, Long> SAID = new HashMap<>();
   private static int edits;
   private static int[] nowFor;
   private static Style now;
   private static Style flat;
   private static Style leaning;
   private static Style live;
   private static double water;
   private static double waterSpeed;
   private static double held = Double.NaN;

   private MapStyles() {
   }

   private static Path folder() {
      return ChunkAtlas.settingsDir().resolve("styles");
   }

   private static Path changes(String id, int n) {
      return folder().resolve("changes").resolve(id + (n == 1 ? "" : "-" + n) + END);
   }

   private static Path own(String name) {
      return folder().resolve(name + END);
   }

   private static final Map<String, StyleFile> UNSAVED = new LinkedHashMap<>();
   private static List<String> broken = List.of();

   public static synchronized boolean unsaved() {
      return !UNSAVED.isEmpty();
   }

   public static synchronized List<String> broken() {
      styles();
      return broken;
   }

   private static synchronized StyleFile shipped(String id) {
      return SHIPPED.computeIfAbsent(id, StyleFile::shipped);
   }

   public static synchronized void reload() {
      Map<String, StyleFile> found = new LinkedHashMap<>();
      for (String id : Style.SHIPPED) {
         StyleFile s = shipped(id);
         int n = 1;
         Path file = changes(id, n);
         while (Files.exists(file)) {
            try {
               s = s.on(read(file));
               break;
            } catch (IOException | RuntimeException e) {
               skipped(file, e);
               file = changes(id, ++n);
            }
         }

         CHANGES.put(id, file);
         found.put(id, s);
      }

      List<String> bad = new ArrayList<>();
      Path folder = folder();
      if (Files.isDirectory(folder)) {
         List<Path> files = new ArrayList<>();
         try (Stream<Path> list = Files.list(folder)) {
            list.filter(p -> p.getFileName().toString().endsWith(END)).sorted().forEach(files::add);
         } catch (IOException | RuntimeException e) {
            skipped(folder, e);
         }

         for (Path p : files) {
            String name = p.getFileName().toString();
            name = name.substring(0, name.length() - END.length());
            try {
               found.put(MY + name, StyleFile.read(read(p)));
            } catch (IOException | RuntimeException e) {
               skipped(p, e);
               bad.add(name);
            }
         }
      }

      found.putAll(UNSAVED);
      broken = List.copyOf(bad);
      styles = found;
      edits++;
      takeOver();
   }

   public static StyleFile pasted(String text) {
      if (text.length() > MOST_BYTES) {
         return null;
      }

      try {
         com.google.gson.JsonElement json = com.google.gson.JsonParser.parseString(text);
         boolean any = json.isJsonObject() && (json.getAsJsonObject().has("hours") || Style.keys().stream().anyMatch(k -> json.getAsJsonObject().has(k.name)));
         return any ? StyleFile.read(text) : null;
      } catch (IOException | RuntimeException e) {
         return null;
      }
   }

   private static String read(Path file) throws IOException {
      if (Files.size(file) > MOST_BYTES) {
         throw new IOException("too big");
      }

      String text = Files.readString(file, StandardCharsets.UTF_8);
      if (!com.google.gson.JsonParser.parseString(text).isJsonObject()) {
         throw new IOException("not a JSON object");
      }

      return text;
   }

   private static void skipped(Path file, Exception e) {
      long when = 0L;
      try {
         when = Files.getLastModifiedTime(file).toMillis();
      } catch (IOException ignored) {
      }

      if (!Long.valueOf(when).equals(SAID.put(file.toString(), when))) {
         LOG.warn("Map style {} can't be read and is left out ({})", file.getFileName(), e.getClass().getSimpleName());
      }
   }

   private static void takeOver() {
      Settings.oldStyleChanges().forEach((id, changes) -> {
         StyleFile f = styles.get(id);
         if (f == null) {
            return;
         }

         for (Style.Key k : Style.keys()) {
            String v = changes.get(k.name);
            if (v != null) {
               try {
                  f = f.with(f.style().with(k, k.colour && v.startsWith("#") ? Integer.parseInt(v.substring(1), 16) : Double.parseDouble(v)));
               } catch (NumberFormatException ignored) {
               }
            }
         }

         styles.put(id, f);
         if (save(id)) {
            Settings.forgetStyleChanges(id, changes.keySet());
         }
      });
   }

   private static synchronized Map<String, StyleFile> styles() {
      if (styles == null) {
         reload();
      }

      return styles;
   }

   public static List<String> ids() {
      String chosen = chosen();
      return styles().keySet().stream().filter(id -> id.startsWith("my:") || id.equals(chosen) || Style.OFFERED.contains(id)).toList();
   }

   public static String name(String id) {
      String key = "chunkatlas.style." + id;
      if (isOwn(id)) {
         return id.substring(MY.length());
      } else if (net.minecraft.locale.Language.getInstance().has(key)) {
         return I18n.get(key);
      }

      return id.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + id.substring(1).replace('-', ' ');
   }

   public static synchronized Style now() {
      styles();
      int[] from = {Settings.changes(), edits};
      if (nowFor == null || !java.util.Arrays.equals(nowFor, from)) {
         Style s = file().shown();
         boolean moves = Settings.motion() && s.get(Style.MOTION_WATER_SPEED) > 0.0;
         water = moves ? s.get(Style.MOTION_WATER) : 0.0;
         waterSpeed = s.get(Style.MOTION_WATER_SPEED);
         live = switched(s);
         leaning = s.still();
         s = (Settings.mapLeans() ? s : s.flat()).still();
         if (!s.equals(now)) {
            now = s;
            flat = s.flat().equals(flat) ? flat : s.flat();
         }

         nowFor = from;
      }

      return now;
   }

   private static Style switched(Style s) {
      s = Settings.clouds() ? s : s.with(Style.CLOUDS, 0.0);
      s = Settings.cloudShadows() ? s : s.with(Style.LIVE_CLOUDS, 0.0);
      s = Settings.waves() ? s : s.with(Style.LIVE_WAVES, 0.0);
      s = Settings.shoreLines() ? s : s.with(Style.SHORE_LINES, 0.0).with(Style.SHORE_FOAM, 0.0);
      return Settings.shimmer() ? s : s.with(Style.LIVE_SHIMMER, 0.0);
   }

   public static synchronized Style leaning() {
      now();
      return leaning;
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
      return styles().containsKey(id) ? id : Style.OFFERED.get(0);
   }

   public static boolean canLean() {
      StyleFile base = base();
      return file().style().get(Style.LEAN) > 0.0 || base != null && base.style().get(Style.LEAN) > 0.0;
   }

   public static boolean detailedTops() {
      return now().get(Style.MAP_TOPS) >= 0.5;
   }

   public static double held() {
      return held;
   }

   public static void hold(double hour) {
      held = hour;
   }

   public static boolean isOwn(String id) {
      return id.startsWith(MY);
   }

   public static StyleFile file() {
      return styles().get(chosen());
   }

   public static StyleFile base() {
      String from = isOwn(chosen()) ? file().from() : chosen();
      return Style.SHIPPED.contains(from) ? shipped(from) : null;
   }

   public static synchronized void show(StyleFile f) {
      styles().put(chosen(), f);
      edits++;
   }

   public static synchronized boolean save() {
      styles();
      boolean all = save(chosen());
      for (String id : List.copyOf(UNSAVED.keySet())) {
         all &= id.equals(chosen()) || save(id);
      }

      return all;
   }

   private static boolean save(String id) {
      Path file = isOwn(id) ? own(id.substring(MY.length())) : CHANGES.get(id);
      StyleFile f = styles.get(id);
      try {
         String text = isOwn(id) ? f.write("") : f.changes(shipped(id));
         if (text.isEmpty()) {
            Files.deleteIfExists(file);
         } else {
            Safe.write(file, text.getBytes(StandardCharsets.UTF_8));
         }

         UNSAVED.remove(id);
         return true;
      } catch (IOException | RuntimeException e) {
         UNSAVED.put(id, f);
         LOG.warn("Could not save the map style {} ({})", id, e.getClass().getSimpleName());
         return false;
      }
   }

   public static String free(String typed) {
      String name = Profiles.name(typed);
      return name == null || taken(name) ? null : name;
   }

   private static boolean taken(String name) {
      if (Files.exists(own(name)) || !Files.isDirectory(folder())) {
         return Files.exists(own(name));
      }

      try (Stream<Path> list = Files.list(folder())) {
         return list.anyMatch(p -> p.getFileName().toString().equalsIgnoreCase(name + END));
      } catch (IOException | RuntimeException e) {
         return true;
      }
   }

   public static String freeLike(String wanted) {
      StringBuilder s = new StringBuilder();
      wanted.codePoints().filter(c -> Character.isLetterOrDigit(c) || c == ' ' || c == '-' || c == '_').forEach(s::appendCodePoint);
      String name = s.toString().strip();
      for (int n = 1; n < 1000; n++) {
         String end = n == 1 ? "" : " " + n;
         int most = Math.min(name.codePointCount(0, name.length()), Profiles.NAME_MAX - end.length());
         String free = free(name.substring(0, name.offsetByCodePoints(0, most)).strip() + end);
         if (free != null) {
            return free;
         }
      }

      return "";
   }

   public static synchronized boolean add(String name, StyleFile f) {
      styles().put(MY + name, f);
      if (!save(MY + name)) {
         styles.remove(MY + name);
         UNSAVED.remove(MY + name);
         return false;
      }

      Settings.mapStyle(MY + name);
      reload();
      return true;
   }

   public static synchronized boolean rename(String name) {
      String id = chosen();
      if (!isOwn(id)) {
         return false;
      }

      try {
         Files.move(own(id.substring(MY.length())), own(name));
      } catch (IOException | RuntimeException e) {
         LOG.warn("Could not rename the map style {} ({})", id, e.getClass().getSimpleName());
         return false;
      }

      StyleFile kept = UNSAVED.remove(id);
      if (kept != null) {
         UNSAVED.put(MY + name, kept);
      }

      Settings.mapStyle(MY + name);
      reload();
      return true;
   }

   public static synchronized boolean delete() {
      String id = chosen();
      if (!isOwn(id)) {
         return false;
      }

      String from = file().from();
      try {
         Files.deleteIfExists(own(id.substring(MY.length())));
      } catch (IOException | RuntimeException e) {
         LOG.warn("Could not delete the map style {} ({})", id, e.getClass().getSimpleName());
         return false;
      }

      UNSAVED.remove(id);

      Settings.mapStyle(Style.SHIPPED.contains(from) ? from : Style.SHIPPED.get(0));
      reload();
      return true;
   }
}
