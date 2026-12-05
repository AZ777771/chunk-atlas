package dev.chunkatlas.minimap;

import dev.chunkatlas.engine.Clamp;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.annotations.SerializedName;
import dev.chunkatlas.engine.InfoLines;
import dev.chunkatlas.engine.MinimapRules;
import dev.chunkatlas.engine.RadarRules;
import dev.chunkatlas.engine.WaypointRules;
import dev.chunkatlas.port.Game;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.DyeColor;

public final class Config {
   public enum Shape { SQUARE, CIRCLE }

   public enum Size {
      SMALL(80), MEDIUM(110), LARGE(140), HUGE(180), AUTO(0),
      CUSTOM(0);

      public final int px;

      Size(int px) {
         this.px = px;
      }
   }

   public enum Cave { OFF, AUTO, ALWAYS }

   public enum TextSize { AUTO, SMALL, NORMAL, LARGE }

   public enum Align { LEFT, CENTRE, RIGHT }

   public enum Clock { H12, H24 }

   public static final int[] INFO_BACKGROUNDS = {0, 20, 40, 60, 80, 100};

   private enum RadarStyle {
      @SerializedName(value = "FACES", alternate = "ICONS")
      FACES(RadarRules.Mark.FACES),
      DOTS(RadarRules.Mark.DOTS),
      ARROWS(RadarRules.Mark.ARROWS);

      final RadarRules.Mark mark;

      RadarStyle(RadarRules.Mark mark) {
         this.mark = mark;
      }
   }

   public enum RadarSize {
      SMALL(-2), NORMAL(0), LARGE(2);

      public final int step;

      RadarSize(int step) {
         this.step = step;
      }
   }

   public enum WaypointSize {
      SMALL(0.75F), NORMAL(1.0F), LARGE(1.5F);

      public final float scale;

      WaypointSize(float scale) {
         this.scale = scale;
      }
   }

   public enum CompassSize {
      SMALL(0.75F), NORMAL(1.0F), LARGE(1.5F);

      public final float scale;

      CompassSize(float scale) {
         this.scale = scale;
      }
   }

   public enum WaypointLabels { ALWAYS, LOOKED_AT }

   public enum Units { BLOCKS, BLOCKS_KM }

   public static final int[] NEARER = {0, 4, 8, 16, 32};
   public static final int[] FARTHER = {0, 256, 1000, 5000, 10000};
   public static final int[] KEEP_DEATHS = {1, 3, 5, 0};

   public enum Enlarge { HOLD, TOGGLE }

   public enum EnlargeView { CENTRED, IN_PLACE }

   public enum EnlargeZoom {
      SAME(1), OUT_2(2), OUT_4(4), FULLY_OUT(MinimapRules.FULLY_OUT);

      public final int factor;

      EnlargeZoom(int factor) {
         this.factor = factor;
      }

      static EnlargeZoom of(int factor) {
         return factor == 2 ? OUT_2 : factor == 4 ? OUT_4 : factor == MinimapRules.FULLY_OUT ? FULLY_OUT : SAME;
      }
   }

   public enum NeedsItem { OFF, COMPASS, MAP }

   public enum LightLevel { ZERO, SEVEN }

   public enum MarkerSize {
      SMALL(6), NORMAL(8), LARGE(12);

      public final int face;

      MarkerSize(int face) {
         this.face = face;
      }
   }

   public static final double[] ZOOMS = {0.25, 0.5, 1.0, 2.0, 3.0, 4.0, 6.0};

   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static Config current;

   public boolean enabled = true;
   public Shape shape = Shape.SQUARE;
   public Size size = Size.MEDIUM;
   public int customSize = 0;
   public int zoom = 2;
   public boolean northLock = true;
   public static final int COMPASS_BAR = 3;
   public int compass = 1;
   public CompassSize compassSize = CompassSize.NORMAL;
   public boolean frame = true;
   public static final String FRAME_BLOCK = "minecraft:dark_oak_planks";
   public String frameBlock = FRAME_BLOCK;
   public int frameColour = -1;
   public float opacity = 1.0F;
   public boolean centreLines = false;
   public boolean smoothScaling = false;

   public boolean live = true;
   public boolean liveWaves = true;
   public boolean liveClouds = true;
   public boolean liveWeather = true;
   public boolean liveFlicker = true;

   public boolean hideScreen = true;
   public boolean hideDebug = false;
   public boolean hideChat = false;
   public NeedsItem needsItem = NeedsItem.OFF;
   public boolean moveForEffects = true;

   public boolean anchorRight = true;
   public boolean anchorBottom = false;
   public int offsetX = 6;
   public int offsetY = 6;

   public Enlarge enlargeMode = Enlarge.HOLD;
   public EnlargeView enlargeView = EnlargeView.CENTRED;
   public EnlargeZoom enlargeZoom = EnlargeZoom.SAME;
   public boolean enlargeKeepRotation = true;
   private Boolean enlargeZoomOut;

   public List<InfoLines.Entry> infoLines = InfoLines.defaults();
   private Boolean showCoords;
   private Boolean showBiome;
   private Boolean showLight;
   private Boolean showTime;
   private Boolean showAngle;
   public TextSize infoText = TextSize.AUTO;
   public int infoColour = 0xFFFFFF;
   public Align infoAlign = Align.CENTRE;
   public int infoBackground = 0;
   public Clock clock = Clock.H24;

   public Cave cave = Cave.AUTO;
   public int caveRoof = 3;

   public boolean radar = true;
   public boolean worldSpawn = false;
   private RadarStyle radarStyle;
   public List<RadarRules.Group> radarGroups = RadarRules.defaults();
   public boolean radarNames = true;
   private Boolean radarPlayers;
   private Boolean radarHostile;
   private Boolean radarFriendly;
   public int radarRange = 0;
   public int radarHeight = 16;
   public RadarRules.Filter radarFilter = RadarRules.Filter.OFF;
   public List<String> radarFilterList = new java.util.ArrayList<>();
   private transient int filterStamp;
   public boolean radarFade = true;
   public RadarSize radarSize = RadarSize.NORMAL;
   public boolean radarSneaking = false;

   public boolean waypointsOnMap = true;
   public boolean waypointsInWorld = true;
   public boolean deathpoints = true;
   public boolean waypointNames = true;
   public boolean waypointDistance = true;
   public WaypointLabels waypointLabels = WaypointLabels.ALWAYS;
   public WaypointSize waypointSize = WaypointSize.NORMAL;
   public boolean waypointBackground = true;
   public float waypointOpacity = 1.0F;
   public int hideNearer = 0;
   public int hideFarther = 0;
   public boolean waypointBeam = false;
   public int waypointColour = Game.dyeRgb(DyeColor.WHITE) & 0xFFFFFF;
   public Units distanceUnits = Units.BLOCKS_KM;
   public int deathKeep = 1;
   public boolean deathRemoveReached = false;
   public boolean hideCoordinates = false;
   public String teleportCommand = WaypointRules.DEFAULT_COMMAND;

   public boolean chunkGrid = false;
   public boolean slimeChunks = false;
   public boolean lightOverlay = false;
   public LightLevel lightLevel = LightLevel.ZERO;
   public int lightColour = 0xFF2828;
   public int gridColour = 0x000000;
   public int gridWidth = 1;
   public long slimeSeed = 0L;

   public boolean seedMap = false;
   public boolean seedMapAgreed = false;
   public boolean xaeroAsked = false;
   public boolean smartZoom = false;
   public MarkerSize markerSize = MarkerSize.NORMAL;
   public int markerColour = 0xFFFFFF;
   public int version = 3;

   private static int changes;

   public static synchronized int changes() {
      return changes;
   }

   public static Config get() {
      if (current == null) {
         current = load();
         changes++;
      }

      return current;
   }

   public static Config reset() {
      current = new Config();
      changes++;
      current.save();
      return current;
   }

   public static Config replace(Config next) {
      current = next;
      changes++;
      current.save();
      return current;
   }

   public static Config swap(Config next) {
      current = next;
      changes++;
      return current;
   }

   public dev.chunkatlas.gui.MinimapLight.On liveMap() {
      return new dev.chunkatlas.gui.MinimapLight.On(this.live, this.liveWaves, this.liveClouds, this.liveWeather, this.liveFlicker);
   }

   public static Path file() {
      return dev.chunkatlas.ChunkAtlas.settingsDir().resolve(dev.chunkatlas.engine.SettingsFiles.MINIMAP);
   }

   private static Config load() {
      Path file = file();
      if (Files.isRegularFile(file)) {
         try {
            Config read = fromText(Files.readString(file, StandardCharsets.UTF_8));
            if (read != null) {
               return read;
            }
         } catch (IOException | RuntimeException e) {
            Minimap.LOG.warn("Could not read {}, using defaults: {}", file.getFileName(), e.toString());
         }
      }

      return new Config();
   }

   static Config fromText(String text) {
      Config read = GSON.fromJson(text, Config.class);
      if (read == null) {
         return null;
      }

      if (!text.contains("\"version\"")) {
         read.smartZoom = false;
      }

      if (!text.contains("\"enlargeZoom\"")) {
         read.enlargeZoom = EnlargeZoom.of(MinimapRules.enlargedOut(false, 1, read.enlargeZoomOut));
      }

      if (!text.contains("\"infoLines\"")) {
         read.infoLines = InfoLines.fromFlags(!Boolean.FALSE.equals(read.showCoords), Boolean.TRUE.equals(read.showBiome), Boolean.TRUE.equals(read.showLight),
            Boolean.TRUE.equals(read.showTime), Boolean.TRUE.equals(read.showAngle));
      }

      if (!text.contains("\"radarGroups\"")) {
         read.radarGroups = RadarRules.fromFlags(read.radarPlayers, read.radarHostile, read.radarFriendly, read.radarStyle == null ? null : read.radarStyle.mark);
      } else {
         read.radarGroups = RadarRules.checked(read.radarGroups, read.radarStyle == null ? null : read.radarStyle.mark);
      }

      if (!text.contains("\"version\"") || read.version < 3) {
         RadarRules.Group players = read.radar(RadarRules.Kind.PLAYERS);
         read.radar(RadarRules.Kind.PLAYERS, new RadarRules.Group(players.id(), players.on(), players.colour(), false, players.mark()));
         read.version = 3;
      }

      if (!text.contains("\"seedMapAgreed\"")) {
         read.seedMapAgreed = read.seedMap;
      }

      return read.checked();
   }

   static final java.util.Set<String> NOT_IN_PROFILES = java.util.Set.of("version", "seedMapAgreed", "xaeroAsked", "slimeSeed");
   private static final String RADAR_KEY = "radarGroups.";

   public Map<String, String> options() {
      Map<String, String> m = new LinkedHashMap<>();
      for (Map.Entry<String, JsonElement> e : GSON.toJsonTree(this).getAsJsonObject().entrySet()) {
         if (!NOT_IN_PROFILES.contains(e.getKey()) && !e.getKey().equals("radarGroups")) {
            m.put("m." + e.getKey(), e.getValue().toString());
         }
      }

      for (RadarRules.Group g : this.radarGroups) {
         m.put("m." + RADAR_KEY + g.id() + ".on", Boolean.toString(g.on()));
         m.put("m." + RADAR_KEY + g.id() + ".colour", Integer.toString(g.colour()));
         m.put("m." + RADAR_KEY + g.id() + ".names", Boolean.toString(g.names()));
         m.put("m." + RADAR_KEY + g.id() + ".style", g.mark().name());
      }

      return m;
   }

   public static Config withOptions(Config now, Map<String, String> profile) {
      JsonObject tree = GSON.toJsonTree(now).getAsJsonObject();
      Map<String, String> radar = new LinkedHashMap<>();
      for (Map.Entry<String, String> e : dev.chunkatlas.engine.Profiles.upgraded(profile).entrySet()) {
         if (!e.getKey().startsWith("m.")) {
            continue;
         }

         String name = e.getKey().substring(2);
         if (name.startsWith(RADAR_KEY)) {
            radar.put(name.substring(RADAR_KEY.length()), e.getValue());
         } else if (!NOT_IN_PROFILES.contains(name) && !name.equals("radarGroups") && tree.has(name)) {
            try {
               JsonElement value = JsonParser.parseString(e.getValue());
               Config probe = fromText(GSON.toJson(withField(tree, name, value)));
               JsonElement kept = probe == null ? null : GSON.toJsonTree(probe).getAsJsonObject().get(name);
               JsonElement asField = GSON.toJsonTree(GSON.fromJson(value, Config.class.getDeclaredField(name).getGenericType()));
               if (kept != null && sameKind(value, kept) && kept.equals(asField)) {
                  tree.add(name, kept);
               }
            } catch (RuntimeException | NoSuchFieldException ignored) {
            }
         }
      }

      Config out = fromText(GSON.toJson(tree));
      if (out.seedMap && !out.seedMapAgreed) {
         out.seedMap = now.seedMap;
      }

      for (RadarRules.Kind kind : RadarRules.Kind.values()) {
         RadarRules.Group g = out.radar(kind);
         boolean on = flag(radar.get(kind.id + ".on"), g.on());
         boolean names = flag(radar.get(kind.id + ".names"), g.names());
         int colour = g.colour();
         try {
            colour = radar.containsKey(kind.id + ".colour") ? Integer.parseInt(radar.get(kind.id + ".colour")) & 0xFFFFFF : colour;
         } catch (NumberFormatException ignored) {
         }

         RadarRules.Mark mark = g.mark();
         try {
            mark = radar.containsKey(kind.id + ".style") ? RadarRules.Mark.valueOf(radar.get(kind.id + ".style")) : mark;
         } catch (IllegalArgumentException ignored) {
         }

         out.radar(kind, new RadarRules.Group(g.id(), on, colour, names, mark));
      }

      return out;
   }

   private static boolean sameKind(JsonElement a, JsonElement b) {
      if (a.isJsonPrimitive() && b.isJsonPrimitive()) {
         return a.getAsJsonPrimitive().isString() == b.getAsJsonPrimitive().isString()
            && a.getAsJsonPrimitive().isBoolean() == b.getAsJsonPrimitive().isBoolean();
      }

      return a.isJsonArray() == b.isJsonArray() && a.isJsonObject() == b.isJsonObject();
   }

   private static JsonObject withField(JsonObject tree, String name, JsonElement value) {
      JsonObject copy = tree.deepCopy();
      copy.add(name, value);
      return copy;
   }

   private static boolean flag(String text, boolean otherwise) {
      return "true".equals(text) || !"false".equals(text) && otherwise;
   }

   public static Config adopt(Map<String, String> profile) {
      current = withOptions(get(), profile);
      changes++;
      current.save();
      return current;
   }

   String toText() {
      return GSON.toJson(this);
   }

   private Config checked() {
      Config d = new Config();
      if (this.shape == null) this.shape = d.shape;
      if (this.size == null) this.size = d.size;
      if (this.cave == null) this.cave = d.cave;
      if (this.radarSize == null) this.radarSize = d.radarSize;
      this.radarPlayers = this.radarHostile = this.radarFriendly = null;
      this.radarStyle = null;
      this.radarGroups = RadarRules.checked(this.radarGroups, null);
      if (this.radarFilter == null) this.radarFilter = d.radarFilter;
      this.radarFilterList = this.radarFilterList == null ? new java.util.ArrayList<>() : new java.util.ArrayList<>(this.radarFilterList);
      this.radarFilterList.removeIf(java.util.Objects::isNull);
      this.radarRange = WaypointRules.oneOf(RadarRules.RANGES, this.radarRange, d.radarRange);
      this.radarHeight = WaypointRules.oneOf(RadarRules.HEIGHTS, this.radarHeight, d.radarHeight);
      if (this.enlargeMode == null) this.enlargeMode = d.enlargeMode;
      if (this.enlargeView == null) this.enlargeView = d.enlargeView;
      this.enlargeZoom = EnlargeZoom.of(MinimapRules.enlargedOut(true, this.enlargeZoom == null ? 1 : this.enlargeZoom.factor, null));
      this.enlargeZoomOut = null;
      if (this.needsItem == null) this.needsItem = d.needsItem;
      if (this.lightLevel == null) this.lightLevel = d.lightLevel;
      if (this.markerSize == null) this.markerSize = d.markerSize;
      this.frameColour = this.frameColour < 0 ? -1 : this.frameColour & 0xFFFFFF;
      this.frameBlock = this.frameBlock == null || this.frameBlock.isBlank() ? FRAME_BLOCK : this.frameBlock.strip();
      this.lightColour &= 0xFFFFFF;
      this.gridColour &= 0xFFFFFF;
      this.markerColour &= 0xFFFFFF;
      this.gridWidth = this.gridWidth >= 2 ? 2 : 1;
      if (this.infoText == null) this.infoText = d.infoText;
      if (this.infoAlign == null) this.infoAlign = d.infoAlign;
      if (this.clock == null) this.clock = d.clock;
      this.showCoords = this.showBiome = this.showLight = this.showTime = this.showAngle = null;
      this.infoLines = InfoLines.checked(this.infoLines);
      this.infoColour &= 0xFFFFFF;
      this.infoBackground = WaypointRules.oneOf(INFO_BACKGROUNDS, this.infoBackground, d.infoBackground);
      if (this.waypointLabels == null) this.waypointLabels = d.waypointLabels;
      if (this.waypointSize == null) this.waypointSize = d.waypointSize;
      if (this.compassSize == null) this.compassSize = d.compassSize;
      if (this.distanceUnits == null) this.distanceUnits = d.distanceUnits;
      if (this.teleportCommand == null) this.teleportCommand = d.teleportCommand;
      this.waypointOpacity = Clamp.clamp(this.waypointOpacity, 0.2F, 1.0F);
      this.hideNearer = WaypointRules.oneOf(NEARER, this.hideNearer, d.hideNearer);
      this.hideFarther = WaypointRules.oneOf(FARTHER, this.hideFarther, d.hideFarther);
      this.deathKeep = WaypointRules.oneOf(KEEP_DEATHS, this.deathKeep, d.deathKeep);
      this.waypointColour &= 0xFFFFFF;
      this.customSize = Clamp.clamp(this.customSize, 0, 1024);
      if (this.size == Size.CUSTOM && this.customSize == 0) {
         this.size = d.size;
      }

      this.zoom = Clamp.clamp(this.zoom, 0, ZOOMS.length - 1);
      this.caveRoof = Clamp.clamp(this.caveRoof, 1, 15);
      this.opacity = Clamp.clamp(this.opacity, 0.2F, 1.0F);
      return this;
   }

   public void save() {
      synchronized (Config.class) {
         changes++;
      }

      try {
         Files.createDirectories(file().getParent());
         Files.writeString(file(), this.toText(), StandardCharsets.UTF_8);
      } catch (IOException e) {
         Minimap.LOG.warn("Could not save {}: {}", file().getFileName(), e.toString());
      }
   }

   public boolean lineOn(String id) {
      for (InfoLines.Entry e : this.infoLines) {
         if (e.id().equals(id)) {
            return e.on();
         }
      }

      return false;
   }

   public void lineOn(String id, boolean on) {
      this.infoLines = new java.util.ArrayList<>(this.infoLines);
      this.infoLines.replaceAll(e -> e.id().equals(id) ? new InfoLines.Entry(id, on) : e);
   }

   public RadarRules.Group radar(RadarRules.Kind kind) {
      return RadarRules.get(this.radarGroups, kind);
   }

   public void radar(RadarRules.Kind kind, RadarRules.Group group) {
      this.radarGroups = RadarRules.with(this.radarGroups, kind, group);
   }

   public void radarFilter(RadarRules.Filter filter) {
      this.radarFilter = filter;
      this.filterStamp++;
   }

   public boolean addRadarFilterEntry(String typed) {
      List<String> now = RadarRules.withEntry(this.radarFilterList, typed);
      if (now.size() == this.radarFilterList.size()) {
         return false;
      }

      this.radarFilterList = now;
      this.filterStamp++;
      return true;
   }

   public void removeRadarFilterEntry(int index) {
      if (index >= 0 && index < this.radarFilterList.size()) {
         this.radarFilterList = new java.util.ArrayList<>(this.radarFilterList);
         this.radarFilterList.remove(index);
         this.filterStamp++;
      }
   }

   public int radarFilterStamp() {
      return this.filterStamp;
   }

   public boolean radarNamed(RadarRules.Kind kind) {
      return this.radarNames && this.radar(kind).names();
   }

   public boolean infoColoured() {
      return this.infoColour != 0xFFFFFF;
   }

   public int frameRgb() {
      return this.frameColour >= 0 ? this.frameColour : this.shape == Shape.CIRCLE ? 0x14161B : 0x000000;
   }

   public double scale() {
      return ZOOMS[this.zoom];
   }
}
