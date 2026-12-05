package dev.chunkatlas;

import dev.chunkatlas.engine.TileRenderer;
import dev.chunkatlas.engine.WorldMap;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;

public final class Settings {
   private static Properties values;

   private Settings() {
   }

   public static boolean backups() {
      return flag("backups", false);
   }

   public static void backups(boolean on) {
      putFlag("backups", on);
   }

   public static boolean keepStructures() {
      return flag("keep_structures", true);
   }

   public static void keepStructures(boolean on) {
      putFlag("keep_structures", on);
      applyLimits();
   }

   public static boolean editWithoutCheats() {
      return flag("edit_without_cheats", false);
   }

   public static void editWithoutCheats(boolean on) {
      putFlag("edit_without_cheats", on);
   }

   public static boolean editMode() {
      return flag("edit_mode", true);
   }

   public static void editMode(boolean on) {
      putFlag("edit_mode", on);
   }

   public static boolean pauseButton() {
      return flag("pause_button", true);
   }

   public static void pauseButton(boolean on) {
      putFlag("pause_button", on);
   }

   public static boolean worldListButton() {
      return flag("world_list_button", true);
   }

   public static void worldListButton(boolean on) {
      putFlag("world_list_button", on);
   }

   public static boolean smoothZoom() {
      return flag("smooth_zoom", true);
   }

   public static void smoothZoom(boolean on) {
      putFlag("smooth_zoom", on);
   }

   private static final String OLD_GRID = "grid";

   public static int gridMode() {
      return Math.max(0, Math.min(3, number("map.grid", Boolean.parseBoolean(load().getProperty(OLD_GRID, "false")) ? 3 : 0)));
   }

   public static void gridMode(int mode) {
      putNumber("map.grid", mode);
   }

   public static int closestZoom() {
      return Math.max(0, Math.min(2, number("map.closest_zoom", 0)));
   }

   public static void closestZoom(int step) {
      putNumber("map.closest_zoom", step);
   }

   public static boolean mapPause() {
      return flag("map.pause", true);
   }

   public static void mapPause(boolean on) {
      putFlag("map.pause", on);
   }

   public static boolean zoomButtons() {
      return flag("map.zoom_buttons", false);
   }

   public static void zoomButtons(boolean on) {
      putFlag("map.zoom_buttons", on);
   }

   public static boolean openAnimation() {
      return flag("map.open_animation", false);
   }

   public static void openAnimation(boolean on) {
      putFlag("map.open_animation", on);
   }

   public static int panSpeed() {
      return Math.max(0, Math.min(2, number("map.pan_speed", 1)));
   }

   public static void panSpeed(int speed) {
      putNumber("map.pan_speed", speed);
   }

   public static boolean players() {
      return flag("players", true);
   }

   public static boolean allPlayers() {
      return flag("players.all", false);
   }

   public static void allPlayers(boolean on) {
      putFlag("players.all", on);
   }

   public static void players(boolean on) {
      putFlag("players", on);
   }

   public static boolean protectedShown() {
      return flag("protected", true);
   }

   public static void protectedShown(boolean on) {
      putFlag("protected", on);
   }

   public static boolean portals() {
      return flag("map.portals", false);
   }

   public static void portals(boolean on) {
      putFlag("map.portals", on);
   }

   public static boolean loadedChunks() {
      return flag("map.loaded", false);
   }

   public static void loadedChunks(boolean on) {
      putFlag("map.loaded", on);
   }

   public static int loadedTab() {
      return Math.max(0, Math.min(2, number("map.loaded.tab", 0)));
   }

   public static void loadedTab(int tab) {
      putNumber("map.loaded.tab", tab);
   }

   public static boolean mobs() {
      return flag("map.mobs", false);
   }

   public static void mobs(boolean on) {
      putFlag("map.mobs", on);
   }

   public static boolean spawnable() {
      return flag("map.spawnable", false);
   }

   public static void spawnable(boolean on) {
      putFlag("map.spawnable", on);
   }

   public static boolean minimapMatch() {
      return flag("map.minimap_match", true);
   }

   public static void minimapMatch(boolean on) {
      putFlag("map.minimap_match", on);
   }

   public static String mapView() {
      reading("map.view");
      return load().getProperty("map.view", "TERRAIN");
   }

   public static void mapView(String name) {
      load().setProperty("map.view", name);
      save();
   }

   public static boolean undergroundCaves() {
      return flag("underground_caves", true);
   }

   public static void undergroundCaves(boolean on) {
      putFlag("underground_caves", on);
   }

   public static boolean footsteps() {
      return flag("footsteps", false);
   }

   public static void footsteps(boolean on) {
      putFlag("footsteps", on);
   }

   public static final int[] FOOTSTEP_FADES = {1, 5, 15, 30, 60, 300, -1};
   public static final int FADE_NEVER = -1;
   private static final int FADE_DEFAULT = 15;

   public static int footstepsFade() {
      int s = number("footsteps.fade", FADE_DEFAULT);
      if (s == FADE_NEVER) {
         return s;
      }

      int best = FADE_DEFAULT;
      for (int v : FOOTSTEP_FADES) {
         if (v != FADE_NEVER && Math.abs(v - s) < Math.abs(best - s)) {
            best = v;
         }
      }

      return best;
   }

   public static void footstepsFade(int seconds) {
      putNumber("footsteps.fade", seconds);
   }

   public static int unexplored() {
      return Math.max(0, Math.min(2, number("map.unexplored", 0)));
   }

   public static void unexplored(int mode) {
      putNumber("map.unexplored", mode);
   }

   public static String mapEdge() {
      reading("map.edge");
      return load().getProperty("map.edge", "").strip();
   }

   public static void mapEdge(String id) {
      if (id.isEmpty()) {
         load().remove("map.edge");
      } else {
         load().setProperty("map.edge", id);
      }

      save();
   }

   public static int edgeColour() {
      return Math.max(-1, Math.min(0xFFFFFF, number("map.edge_colour", -1)));
   }

   public static void edgeColour(int rgb) {
      putNumber("map.edge_colour", rgb);
   }

   public static boolean edgeInEdit() {
      return flag("map.edge_in_edit", false);
   }

   public static void edgeInEdit(boolean on) {
      putFlag("map.edge_in_edit", on);
   }

   public static final int[] EXPLORE_RANGES = {0, 4, 8, 12, 16};

   public static int exploreRange() {
      int n = number("map.explore_range", 0);
      for (int v : EXPLORE_RANGES) {
         if (v == n) {
            return n;
         }
      }

      return 0;
   }

   public static void exploreRange(int chunks) {
      putNumber("map.explore_range", chunks);
   }

   public static boolean rememberExplored() {
      return flag("map.remember_explored", false);
   }

   public static void rememberExplored(boolean on) {
      putFlag("map.remember_explored", on);
   }

   public static boolean coordinates() {
      return flag("coordinates", true);
   }

   public static void coordinates(boolean on) {
      putFlag("coordinates", on);
   }

   public static String mapStyle() {
      reading("look.style");
      return load().getProperty("look.style", dev.chunkatlas.engine.Style.OFFERED.get(0)).strip();
   }

   public static void mapStyle(String id) {
      load().setProperty("look.style", id);
      save();
   }

   public static boolean mapLeans() {
      return flag("look.leans", true);
   }

   public static void mapLeans(boolean on) {
      putFlag("look.leans", on);
   }

   public static boolean motion() {
      return flag("look.motion", true);
   }

   public static void motion(boolean on) {
      putFlag("look.motion", on);
   }

   public static int liveLight() {
      return Math.max(0, Math.min(2, number("look.live", 2)));
   }

   public static void liveLight(int much) {
      putNumber("look.live", much);
   }

   public static int quality() {
      return Math.max(0, Math.min(2, number("look.quality", 1)));
   }

   public static void quality(int much) {
      putNumber("look.quality", much);
   }

   public static final int OWN_TIME = 9999;

   public static int liveTime() {
      return Math.max(-10, Math.min(OWN_TIME, number("look.time", OWN_TIME)));
   }

   public static void liveTime(int tenths) {
      putNumber("look.time", tenths);
   }

   public static boolean clouds() {
      return flag("look.clouds", false);
   }

   public static void clouds(boolean on) {
      putFlag("look.clouds", on);
   }

   public static boolean cloudShadows() {
      return flag("look.cloud_shadows", false);
   }

   public static void cloudShadows(boolean on) {
      putFlag("look.cloud_shadows", on);
   }

   public static boolean waves() {
      return flag("look.waves", true);
   }

   public static void waves(boolean on) {
      putFlag("look.waves", on);
   }

   public static boolean shoreLines() {
      return flag("look.shore_lines", true);
   }

   public static void shoreLines(boolean on) {
      putFlag("look.shore_lines", on);
   }

   public static boolean shimmer() {
      return flag("look.shimmer", true);
   }

   public static void shimmer(boolean on) {
      putFlag("look.shimmer", on);
   }

   public static boolean rain() {
      return flag("look.moves.rain", true);
   }

   public static boolean thunder() {
      return flag("look.moves.thunder", true);
   }

   public static boolean flashes() {
      return flag("look.moves.flashes", true);
   }

   public static boolean fog() {
      return flag("look.moves.fog", true);
   }

   public static boolean lava() {
      return flag("look.moves.lava", true);
   }

   public static boolean particles() {
      return flag("look.moves.particles", true);
   }

   public static boolean fireflies() {
      return flag("look.moves.fireflies", true);
   }

   public static boolean moves(String what) {
      String key = "look.moves." + what;
      return flag(key, true);
   }

   public static void moves(String what, boolean on) {
      String key = "look.moves." + what;
      putFlag(key, on);
   }

   static synchronized Map<String, Map<String, String>> oldStyleChanges() {
      Map<String, Map<String, String>> out = new java.util.TreeMap<>();
      for (String key : load().stringPropertyNames()) {
         int dot = key.lastIndexOf('.');
         if (key.startsWith(OLD_STYLE) && dot >= OLD_STYLE.length()) {
            out.computeIfAbsent(key.substring(OLD_STYLE.length(), dot), k -> new java.util.TreeMap<>()).put(key.substring(dot + 1), load().getProperty(key).strip());
         }
      }

      return out;
   }

   static synchronized void forgetStyleChanges(String id, java.util.Set<String> names) {
      reset(names.stream().map(n -> OLD_STYLE + id + "." + n).toArray(String[]::new));
   }

   private static final String OLD_STYLE = "style.";

   public static boolean lookGroup(String group, boolean otherwise) {
      return Boolean.parseBoolean(load().getProperty("look.group." + group, Boolean.toString(otherwise)));
   }

   public static void openLookGroup(String group, boolean open) {
      putFlag("look.group." + group, open);
   }

   public static boolean clearWater() {
      return flag("look.clear_water", true);
   }

   public static void clearWater(boolean on) {
      putFlag("look.clear_water", on);
   }

   public static int pasteBlend() {
      int n = number("paste.blend", 0);
      return n == 2 || n == 4 || n == 8 ? n : 0;
   }

   public static void pasteBlend(int chunks) {
      putNumber("paste.blend", chunks);
   }

   public static boolean pasteSmart() {
      return flag("paste.smart", true);
   }

   public static void pasteSmart(boolean on) {
      putFlag("paste.smart", on);
   }

   public static int generateSpeed() {
      return Math.max(0, Math.min(2, number("generate.speed", 1)));
   }

   public static void generateSpeed(int speed) {
      putNumber("generate.speed", speed);
   }

   public static boolean generateFinish() {
      return flag("generate.finish", true);
   }

   public static void generateFinish(boolean on) {
      putFlag("generate.finish", on);
   }

   public static boolean generateBorder() {
      return flag("generate.border", false);
   }

   public static void generateBorder(boolean on) {
      putFlag("generate.border", on);
   }

   public static int tasksRejoin() {
      return Math.max(0, Math.min(1, number("tasks.rejoin", 0)));
   }

   public static void tasksRejoin(int n) {
      putNumber("tasks.rejoin", n);
   }

   public static boolean tasksHud() {
      return flag("tasks.hud", true);
   }

   public static void tasksHud(boolean on) {
      putFlag("tasks.hud", on);
   }

   public static int tasksHudCorner() {
      return Math.max(0, Math.min(3, number("tasks.hud.corner", 0)));
   }

   public static void tasksHudCorner(int n) {
      putNumber("tasks.hud.corner", n);
   }

   public static int tasksHudWidth() {
      return Math.max(0, Math.min(2, number("tasks.hud.width", 1)));
   }

   public static void tasksHudWidth(int n) {
      putNumber("tasks.hud.width", n);
   }

   public static boolean tasksPausePlayers() {
      return flag("tasks.pause.players", false);
   }

   public static void tasksPausePlayers(boolean on) {
      putFlag("tasks.pause.players", on);
   }

   public static int tasksPauseSlow() {
      return Math.max(0, Math.min(2, number("tasks.pause.slow", 0)));
   }

   public static void tasksPauseSlow(int n) {
      putNumber("tasks.pause.slow", n);
   }

   public static int tasksPauseMemory() {
      return Math.max(0, Math.min(2, number("tasks.pause.memory", 0)));
   }

   public static void tasksPauseMemory(int n) {
      putNumber("tasks.pause.memory", n);
   }

   public static boolean borderOpsCross() {
      return flag("border.ops_cross", false);
   }

   public static void borderOpsCross(boolean on) {
      putFlag("border.ops_cross", on);
   }

   public static boolean borderMobsOutside() {
      return flag("border.mobs_outside", true);
   }

   public static void borderMobsOutside(boolean on) {
      putFlag("border.mobs_outside", on);
   }

   public static boolean borderInWorld() {
      return flag("border.in_world", true);
   }

   public static void borderInWorld(boolean on) {
      putFlag("border.in_world", on);
   }

   public static int shading() {
      return Math.max(0, Math.min(3, number("look.shading", 3)));
   }

   public static void shading(int level) {
      putNumber("look.shading", level);
   }

   public static boolean biomeColours() {
      return flag("look.biome_colours", true);
   }

   public static void biomeColours(boolean on) {
      putFlag("look.biome_colours", on);
   }

   public static boolean heightTint() {
      return flag("look.height_tint", false);
   }

   public static void heightTint(boolean on) {
      putFlag("look.height_tint", on);
   }

   public static boolean plants() {
      return flag("look.plants", true);
   }

   public static void plants(boolean on) {
      putFlag("look.plants", on);
   }

   public static boolean night() {
      return flag("look.night", false);
   }

   public static void night(boolean on) {
      putFlag("look.night", on);
   }

   public static int lookBits() {
      int b = 0;
      if (!clearWater()) {
         b |= TileRenderer.SOLID_WATER;
      }

      int shade = shading();
      if (shade == 0) {
         b |= TileRenderer.SHADE_OFF;
      } else if (shade == 2) {
         b |= TileRenderer.SHADE_STRONG;
      } else if (shade == 3) {
         b |= TileRenderer.SHADE_MEDIUM;
      }

      if (!biomeColours()) {
         b |= TileRenderer.NO_BIOME_TINT;
      }

      if (heightTint()) {
         b |= TileRenderer.HEIGHT_TINT;
      }

      if (night()) {
         b |= TileRenderer.NIGHT;
      }

      if (plants()) {
         b |= TileRenderer.PLANTS;
      }

      return b;
   }

   public static final int LOOK_BITS = TileRenderer.SOLID_WATER | TileRenderer.SHADE_STRONG | TileRenderer.SHADE_MEDIUM | TileRenderer.SHADE_OFF
      | TileRenderer.NO_BIOME_TINT | TileRenderer.HEIGHT_TINT | TileRenderer.NIGHT | TileRenderer.PLANTS;

   public static final int NO_LIMIT = 0;

   public static int cacheMb() {
      int mb = number("cache_mb", NO_LIMIT);
      return mb <= NO_LIMIT ? NO_LIMIT : Math.max(64, mb);
   }

   public static void cacheMb(int mb) {
      putNumber("cache_mb", mb);
      applyLimits();
   }

   public static int workers() {
      return Math.max(0, Math.min(16, number("workers", 0)));
   }

   public static void workers(int n) {
      putNumber("workers", n);
      applyLimits();
   }

   public static boolean seedFeatures() {
      return flag("seed.features", true);
   }

   public static void seedFeatures(boolean on) {
      putFlag("seed.features", on);
   }

   public static int seedIcons() {
      return Math.max(0, Math.min(2, number("seed.icons", 1)));
   }

   public static void seedIcons(int size) {
      putNumber("seed.icons", size);
   }

   public static final String OLD_SCALE_BAR = "seed.scale_bar";

   public static boolean scaleBar() {
      return flag("map.scale_bar", Boolean.parseBoolean(load().getProperty(OLD_SCALE_BAR, "true")));
   }

   public static void scaleBar(boolean on) {
      putFlag("map.scale_bar", on);
   }

   public static int pictureArea() {
      return Math.max(0, Math.min(2, number("picture.area", 0)));
   }

   public static void pictureArea(int area) {
      putNumber("picture.area", area);
   }

   public static int pictureScale() {
      return Math.max(0, Math.min(5, number("picture.scale", 0)));
   }

   public static void pictureScale(int scale) {
      putNumber("picture.scale", scale);
   }

   public static boolean pictureMarks() {
      return flag("picture.marks", false);
   }

   public static void pictureMarks(boolean on) {
      putFlag("picture.marks", on);
   }

   public static void applyLimits() {
      WorldMap.limits(workers(), cacheMb() == NO_LIMIT ? Long.MAX_VALUE : (long)cacheMb() << 20);
      dev.chunkatlas.engine.ChunkCopy.keepStructures(keepStructures());
   }

   private static java.lang.reflect.Method[] getters;
   private static final java.util.Set<String> COMPUTED = java.util.Set.of("lookBits", "stored", "resetEveryOption");
   private static final ThreadLocal<java.util.List<String>> READING = new ThreadLocal<>();

   private static synchronized java.lang.reflect.Method[] getters() {
      if (getters == null) {
         java.util.List<java.lang.reflect.Method> found = new java.util.ArrayList<>();
         for (java.lang.reflect.Method m : Settings.class.getDeclaredMethods()) {
            Class<?> t = m.getReturnType();
            if (!COMPUTED.contains(m.getName()) && java.lang.reflect.Modifier.isPublic(m.getModifiers()) && java.lang.reflect.Modifier.isStatic(m.getModifiers())
               && m.getParameterCount() == 0 && (t == boolean.class || t == int.class || t == String.class)) {
               found.add(m);
            }
         }

         found.sort(java.util.Comparator.comparing(java.lang.reflect.Method::getName));
         getters = found.toArray(new java.lang.reflect.Method[0]);
      }

      return getters;
   }

   private static java.util.Map.Entry<java.util.List<String>, String> read(java.lang.reflect.Method getter) {
      java.util.List<String> keys = new java.util.ArrayList<>();
      READING.set(keys);
      try {
         Object v = getter.invoke(null);
         return java.util.Map.entry(keys, v == null ? "" : v.toString());
      } catch (ReflectiveOperationException e) {
         throw new IllegalStateException(e);
      } finally {
         READING.remove();
      }
   }

   private static void reading(String key) {
      java.util.List<String> keys = READING.get();
      if (keys != null) {
         keys.add(key);
      }
   }

   public static Map<String, String> options() {
      Map<String, String> m = new java.util.TreeMap<>();
      for (java.lang.reflect.Method getter : getters()) {
         java.util.Map.Entry<java.util.List<String>, String> r = read(getter);
         if (r.getKey().size() == 1) {
            m.putIfAbsent("s." + r.getKey().get(0), r.getValue());
         }
      }

      return m;
   }

   public static synchronized void apply(Map<String, String> profile) {
      profile = dev.chunkatlas.engine.Profiles.upgraded(profile);
      Map<String, String> known = options();
      Map<String, String> before = new java.util.HashMap<>();
      for (Map.Entry<String, String> e : profile.entrySet()) {
         if (known.containsKey(e.getKey())) {
            String key = e.getKey().substring(2);
            before.put(key, load().getProperty(key));
            load().setProperty(key, e.getValue());
         }
      }

      Map<String, String> after = options();
      for (Map.Entry<String, String> e : before.entrySet()) {
         String want = profile.get("s." + e.getKey());
         if (!want.equals(after.get("s." + e.getKey()))) {
            if (e.getValue() == null) {
               load().remove(e.getKey());
            } else {
               load().setProperty(e.getKey(), e.getValue());
            }
         }
      }

      save();
      applyLimits();
   }

   public static String lastProfile() {
      String name = load().getProperty("profile.last");
      return name == null || name.isBlank() ? null : name;
   }

   public static void lastProfile(String name) {
      if (name == null) {
         load().remove("profile.last");
      } else {
         load().setProperty("profile.last", name);
      }

      save();
   }

   public static String key(String id) {
      return load().getProperty("key." + id);
   }

   public static void key(String id, String value) {
      if (value == null) {
         load().remove("key." + id);
      } else {
         load().setProperty("key." + id, value);
      }

      save();
   }

   public static void reset(String... keys) {
      for (String key : keys) {
         load().remove(key);
      }

      save();
   }

   public static synchronized int stored() {
      int n = 0;
      for (String name : options().keySet()) {
         if (load().containsKey(name.substring(2))) {
            n++;
         }
      }

      return n;
   }

   private static boolean flag(String key, boolean otherwise) {
      reading(key);
      return Boolean.parseBoolean(load().getProperty(key, Boolean.toString(otherwise)));
   }

   private static void putFlag(String key, boolean on) {
      load().setProperty(key, Boolean.toString(on));
      save();
   }

   private static int number(String key, int otherwise) {
      reading(key);
      try {
         return Integer.parseInt(load().getProperty(key, Integer.toString(otherwise)).trim());
      } catch (NumberFormatException e) {
         return otherwise;
      }
   }

   private static void putNumber(String key, int value) {
      load().setProperty(key, Integer.toString(value));
      save();
   }

   private static final String SINCE = "look.since";

   private static synchronized Properties load() {
      if (values == null) {
         values = new Properties();
         Path file = file();
         if (Files.isRegularFile(file)) {
            try (InputStream in = Files.newInputStream(file)) {
               values.load(in);
            } catch (IOException | RuntimeException ignored) {
            }

            Map<String, String> saved = new java.util.HashMap<>();
            for (String key : values.stringPropertyNames()) {
               saved.put(key, values.getProperty(key));
            }

            dev.chunkatlas.engine.Profiles.looks(saved, "");
            if (!saved.containsKey(SINCE)) {
               saved.putIfAbsent("look.style", "classic");
            }

            values.keySet().retainAll(saved.keySet());
            values.putAll(saved);
         }
      }

      return values;
   }

   private static int changes;

   public static synchronized int changes() {
      return changes;
   }

   private static int holding;
   private static boolean due;

   public static synchronized void together(Runnable changes) {
      holding++;
      try {
         changes.run();
      } finally {
         holding--;
         if (holding == 0 && due) {
            due = false;
            save();
         }
      }
   }

   public static void resetEveryOption() {
      reset(options().keySet().stream().map(k -> k.substring(2)).toArray(String[]::new));
   }

   private static synchronized void save() {
      if (holding > 0) {
         due = true;
         return;
      }

      changes++;
      values.setProperty(SINCE, "2");
      Path file = file();
      try {
         Files.createDirectories(file.getParent());
         try (OutputStream out = Files.newOutputStream(file)) {
            values.store(out, "Chunk Atlas");
         }
      } catch (IOException | RuntimeException ignored) {
      }
   }

   private static Path file() {
      return ChunkAtlas.settingsDir().resolve(dev.chunkatlas.engine.SettingsFiles.MAP);
   }
}
