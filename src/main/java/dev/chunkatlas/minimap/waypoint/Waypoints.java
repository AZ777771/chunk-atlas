package dev.chunkatlas.minimap.waypoint;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import dev.chunkatlas.engine.WaypointRules;
import dev.chunkatlas.gui.Ui;
import dev.chunkatlas.minimap.Config;
import dev.chunkatlas.minimap.Minimap;
import dev.chunkatlas.port.Ids;
import dev.chunkatlas.port.Loader;
import dev.chunkatlas.port.Texts;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.storage.LevelResource;

public final class Waypoints {
   public static final String DEFAULT_SET = "Default";
   public static final double REACHED = 4.0;
   public static final Pattern SHARED = Pattern.compile("\\[Waypoint\\] (.{1,32}) @ (-?\\d{1,8}), (-?\\d{1,4}), (-?\\d{1,8}) \\(([a-z0-9_.-]+:[a-z0-9_/.-]+)\\)");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

   private static final List<Waypoint> ALL = new ArrayList<>();
   private static String worldKey;
   private static String shown;

   private Waypoints() {
   }

   public static List<Waypoint> all() {
      return ALL;
   }

   public static void sync(Minecraft mc) {
      String key = mc.level == null ? null : key(mc);
      if (key == null ? worldKey == null : key.equals(worldKey)) {
         return;
      }

      ALL.clear();
      shown = null;
      worldKey = key;
      if (key == null) {
         return;
      }

      Loaded loaded = load(file(key));
      if (loaded != null) {
         shown = loaded.set();
         ALL.addAll(loaded.list());
      }
   }

   public static void save() {
      if (worldKey == null) {
         return;
      }

      write(file(worldKey), shown, ALL);
   }

   public static void add(Waypoint w) {
      ALL.add(w.checked());
      save();
   }

   public static void remove(Waypoint w) {
      ALL.remove(w);
      save();
   }

   public static List<String> sets() {
      TreeSet<String> sets = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
      sets.add(DEFAULT_SET);
      if (shown != null) {
         sets.add(shown);
      }

      for (Waypoint w : ALL) {
         sets.add(w.set);
      }

      return new ArrayList<>(sets);
   }

   public static String shownSet() {
      return shown;
   }

   public static void showSet(String set) {
      shown = set;
      save();
   }

   public static String distance(double blocks) {
      return WaypointRules.distance(blocks, Config.get().distanceUnits == Config.Units.BLOCKS_KM, Ui.t("chunkatlas.waypoints.metres", "%s"), Ui.t("chunkatlas.waypoints.km", "%s"));
   }

   public static String teleportCommand(int x, int y, int z, String dimension, String name) {
      return WaypointRules.command(Config.get().teleportCommand, x, y, z, dimension, name);
   }

   public static boolean teleportCommandRefused() {
      return !WaypointRules.valid(Config.get().teleportCommand);
   }

   public static Waypoint create(int x, int y, int z, String dimension) {
      int n = ALL.size();
      int next = n + 1;
      while (nameTaken(Ui.t("chunkatlas.waypoints.default_name", next))) {
         next++;
      }

      Waypoint w = new Waypoint(Ui.t("chunkatlas.waypoints.default_name", next), x, y, z, dimension);
      w.initials = "";
      w.setRgb(Config.get().waypointColour);
      w.set = shown == null ? DEFAULT_SET : shown;
      add(w);
      return w;
   }

   private static boolean nameTaken(String name) {
      for (Waypoint w : ALL) {
         if (name.equals(w.name)) {
            return true;
         }
      }

      return false;
   }

   public static void quick(Minecraft mc) {
      if (mc.player == null || mc.level == null) {
         return;
      }

      String here = Ids.of(mc.level.dimension());
      for (Waypoint o : ALL) {
         if (o.temporary && o.dimension.equals(here) && WaypointRules.reached(o.x + 0.5 - mc.player.getX(), o.y - mc.player.getY(), o.z + 0.5 - mc.player.getZ(), 2.0)) {
            return;
         }
      }

      Waypoint w = create(mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ(), Ids.of(mc.level.dimension()));
      w.temporary = true;
      save();
      Texts.overlay(mc, Component.translatable("chunkatlas.waypoints.quick_made", w.name));
   }

   public static void removeReached(String here, double px, double py, double pz, Waypoint editing) {
      boolean deaths = Config.get().deathRemoveReached;
      boolean any = ALL.removeIf(w -> {
         if (w == editing || !w.temporary && !(w.death && deaths) || !here.equals(w.dimension)) {
            return false;
         }

         boolean near = WaypointRules.reached(w.x + 0.5 - px, w.y - py, w.z + 0.5 - pz, REACHED);
         if (!near) {
            w.armed = true;
         }

         return near && w.armed;
      });
      if (any) {
         save();
      }
   }

   private static final String[] XAERO_COLOURS = {
      "#000000", "#0000AA", "#00AA00", "#00AAAA", "#AA0000", "#AA00AA", "#FFAA00", "#AAAAAA",
      "#555555", "#5555FF", "#55FF55", "#55FFFF", "#FF5555", "#FF55FF", "#FFFF55", "#FFFFFF"
   };

   public record XaeroScan(Map<String, List<Waypoint>> found, int unreadable) {
      public int count() {
         int n = 0;
         for (List<Waypoint> list : this.found.values()) {
            n += list.size();
         }

         return n;
      }
   }

   public record Imported(int added, int skipped) {
      @Override
      public String toString() {
         return this.added + " added" + (this.skipped > 0 ? ", " + this.skipped + " skipped (file not readable)" : "");
      }
   }

   public static XaeroScan scanXaero(Path gameDir) {
      return scan(gameDir, worldKey, List.copyOf(ALL));
   }

   public static void scanXaeroAsync(Path gameDir, Consumer<XaeroScan> done) {
      String key = worldKey;
      List<Waypoint> mine = List.copyOf(ALL);
      Thread t = new Thread(() -> done.accept(scan(gameDir, key, mine)), "Chunk Atlas Xaero scan");
      t.setDaemon(true);
      t.start();
   }

   private static XaeroScan scan(Path gameDir, String current, List<Waypoint> mine) {
      Map<String, List<Waypoint>> out = new TreeMap<>();
      int unreadable = 0;
      Path root = gameDir.resolve("XaeroWaypoints");
      if (!Files.isDirectory(root)) {
         return new XaeroScan(out, 0);
      }

      try (var worlds = Files.list(root)) {
         for (Path folder : worlds.filter(Files::isDirectory).toList()) {
            String name = folder.getFileName().toString();
            String key = name.startsWith("Multiplayer_") ? "server-" + clean(name.substring("Multiplayer_".length())) : "world-" + clean(name);
            List<Waypoint> have = key.equals(current) ? mine : listOf(load(file(key)));
            if (have == null) {
               unreadable++;
               continue;
            }

            List<Waypoint> found = new ArrayList<>();
            try (var walk = Files.walk(folder, 3)) {
               for (Path f : walk.filter(p -> p.getFileName().toString().endsWith(".txt")).toList()) {
                  String dim = xaeroDimension(f.getParent().getFileName().toString());
                  if (dim == null) {
                     continue;
                  }

                  for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                     Waypoint w = xaeroLine(line, dim);
                     if (w != null && Stream.concat(have.stream(), found.stream()).noneMatch(o -> o.name.equals(w.name) && o.x == w.x && o.z == w.z && o.dimension.equals(w.dimension))) {
                        found.add(w.checked());
                     }
                  }
               }
            } catch (IOException | RuntimeException e) {
               Minimap.LOG.warn("Could not read Xaero's waypoints for {}: {}", name, e.toString());
            }

            if (!found.isEmpty()) {
               out.put(key, found);
            }
         }
      } catch (IOException | RuntimeException e) {
         Minimap.LOG.warn("Could not read Xaero's waypoints: {}", e.toString());
      }

      return new XaeroScan(out, unreadable);
   }

   public static Imported importXaero(XaeroScan scan) {
      int added = 0;
      int skipped = scan.unreadable();
      for (Map.Entry<String, List<Waypoint>> e : scan.found().entrySet()) {
         if (e.getKey().equals(worldKey)) {
            added += e.getValue().size();
            ALL.addAll(e.getValue());
            save();
            continue;
         }

         Path file = file(e.getKey());
         Loaded have = load(file);
         if (have == null) {
            skipped++;
            continue;
         }

         List<Waypoint> all = new ArrayList<>(have.list());
         all.addAll(e.getValue());
         if (write(file, have.set(), all)) {
            added += e.getValue().size();
         }
      }

      Imported done = new Imported(added, skipped);
      Minimap.LOG.info("Xaero's waypoints imported: {}", done);
      return done;
   }

   record Loaded(String set, List<Waypoint> list) {
   }

   private static List<Waypoint> listOf(Loaded loaded) {
      return loaded == null ? null : loaded.list();
   }

   private static Loaded load(Path file) {
      if (!Files.isRegularFile(file)) {
         return new Loaded(null, List.of());
      }

      try {
         Loaded loaded = fromText(Files.readString(file, StandardCharsets.UTF_8));
         if (loaded == null) {
            Minimap.LOG.warn("Could not read waypoints {}: not a waypoint file", file.getFileName());
         }

         return loaded;
      } catch (IOException | RuntimeException e) {
         Minimap.LOG.warn("Could not read waypoints {}: {}", file.getFileName(), e.toString());
         return null;
      }
   }

   static Loaded fromText(String text) {
      if (text.startsWith("\uFEFF")) {
         text = text.substring(1);
      }

      if (text.isBlank()) {
         return new Loaded(null, List.of());
      }

      JsonElement root = JsonParser.parseString(text);
      String set = null;
      JsonElement array = root;
      if (root.isJsonObject()) {
         JsonObject object = root.getAsJsonObject();
         JsonElement chosen = object.get("set");
         if (chosen != null && chosen.isJsonPrimitive() && chosen.getAsJsonPrimitive().isString() && !chosen.getAsString().isBlank()) {
            set = chosen.getAsString();
         }

         array = object.get("waypoints");
      }

      if (array == null || !array.isJsonArray()) {
         return null;
      }

      List<Waypoint> out = new ArrayList<>();
      List<Waypoint> read = GSON.fromJson(array, new TypeToken<List<Waypoint>>() {}.getType());
      if (read != null) {
         for (Waypoint w : read) {
            if (w != null) {
               out.add(w.checked());
            }
         }
      }

      return new Loaded(set, out);
   }

   private static boolean write(Path file, String set, List<Waypoint> list) {
      try {
         Files.createDirectories(file.getParent());
         if (Files.isRegularFile(file) && load(file) == null) {
            Path aside = file.resolveSibling(file.getFileName() + ".broken");
            Files.move(file, aside, StandardCopyOption.REPLACE_EXISTING);
            Minimap.LOG.warn("Waypoints {} could not be read; kept as {}", file.getFileName(), aside.getFileName());
         }

         JsonElement array = GSON.toJsonTree(list, new TypeToken<List<Waypoint>>() {}.getType());
         JsonElement out = array;
         if (set != null) {
            JsonObject object = new JsonObject();
            object.addProperty("set", set);
            object.add("waypoints", array);
            out = object;
         }

         Files.writeString(file, GSON.toJson(out), StandardCharsets.UTF_8);
         return true;
      } catch (IOException e) {
         Minimap.LOG.warn("Could not save waypoints {}: {}", file.getFileName(), e.toString());
         return false;
      }
   }

   private static String xaeroDimension(String folder) {
      return switch (folder) {
         case "dim%0" -> "minecraft:overworld";
         case "dim%-1" -> "minecraft:the_nether";
         case "dim%1" -> "minecraft:the_end";
         default -> folder.startsWith("dim%") && folder.indexOf('$') > 0 ? folder.substring(4).replace('$', ':') : null;
      };
   }

   private static Waypoint xaeroLine(String line, String dimension) {
      if (!line.startsWith("waypoint:")) {
         return null;
      }

      String[] f = line.split(":", -1);
      if (f.length < 10) {
         return null;
      }

      try {
         String name = f[1].replace("§§", ":");
         int x = Integer.parseInt(f[3]);
         int y = f[4].equals("~") ? 64 : Integer.parseInt(f[4]);
         int z = Integer.parseInt(f[5]);
         boolean death = f[8].equals("1") || name.equals("gui.xaero_deathpoint");
         Waypoint w = new Waypoint(death ? "Deathpoint" : name.startsWith("gui.xaero_") ? "Waypoint" : name, x, y, z, dimension);
         w.initials = f[2].length() <= 2 ? f[2] : f[2].substring(0, 2);
         int colour = Integer.parseInt(f[6]);
         w.colour = XAERO_COLOURS[Math.floorMod(colour, 16)];
         w.visible = !Boolean.parseBoolean(f[7]);
         w.death = death;
         w.set = f[9].isBlank() || f[9].startsWith("gui.xaero_") ? DEFAULT_SET : f[9];
         return w;
      } catch (NumberFormatException e) {
         return null;
      }
   }

   public static void died(int x, int y, int z, String dimension) {
      int keep = Config.get().deathKeep;
      List<String> names = ALL.stream().map(o -> o.name).toList();
      Waypoint w = new Waypoint(WaypointRules.deathName(names, Ui.t("chunkatlas.waypoints.death"), Ui.t("chunkatlas.waypoints.death.numbered", "%s"), keep), x, y, z, dimension);
      w.initials = "X";
      w.death = true;
      w.colour = DyeColor.RED.getSerializedName();
      ALL.add(w);
      ALL.removeAll(WaypointRules.oldestToRemove(ALL.stream().filter(o -> o.death).toList(), o -> o.created, keep));
      save();
   }

   public static String shareText(Waypoint w) {
      String name = w.name.replace('[', '(').replace(']', ')');
      if (name.length() > 32) {
         name = name.substring(0, 32);
      }

      return String.format(Locale.ROOT, "[Waypoint] %s @ %d, %d, %d (%s)", name.isBlank() ? "Waypoint" : name, w.x, w.y, w.z, w.dimension);
   }

   public static Waypoint parse(String text) {
      Matcher m = SHARED.matcher(text);
      if (!m.find()) {
         return null;
      }

      try {
         Waypoint w = new Waypoint(m.group(1).trim(), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4)), m.group(5));
         w.setRgb(Config.get().waypointColour);
         return w;
      } catch (NumberFormatException e) {
         return null;
      }
   }

   private static String key(Minecraft mc) {
      IntegratedServer server = mc.getSingleplayerServer();
      if (server != null) {
         return "world-" + clean(server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString());
      }

      ServerData data = mc.getCurrentServer();
      return data == null ? "server-unknown" : "server-" + clean(data.ip);
   }

   private static String clean(String s) {
      String out = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
      return out.isEmpty() ? "_" : out;
   }

   private static Path file(String key) {
      return Loader.configDir().resolve("chunkatlas-minimap").resolve("waypoints").resolve(key + ".json");
   }
}
