package dev.chunkatlas;

import dev.chunkatlas.engine.Background;
import dev.chunkatlas.theme.Drawn;
import dev.chunkatlas.gui.Glass;
import dev.chunkatlas.theme.Icon;
import dev.chunkatlas.gui.Ui;
import dev.chunkatlas.gui.UiPieces;
import dev.chunkatlas.minimap.Config;
import dev.chunkatlas.minimap.hud.MinimapHud;
import dev.chunkatlas.port.AtlasScreen;
import dev.chunkatlas.port.BlockLooks;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Packs;
import dev.chunkatlas.port.Tex;
import dev.chunkatlas.theme.BlockSide;
import dev.chunkatlas.theme.Choice;
import dev.chunkatlas.theme.Edge;
import dev.chunkatlas.theme.Keys;
import dev.chunkatlas.theme.Look;
import dev.chunkatlas.theme.Piece;
import dev.chunkatlas.theme.Pieces;
import dev.chunkatlas.theme.Source;
import dev.chunkatlas.theme.ThemeFiles;
import dev.chunkatlas.theme.Themes;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageIO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class UiThemes {
   private static final Logger LOG = LoggerFactory.getLogger("Chunk Atlas");
   private static final String THEMES = "themes";
   private static final String FRAMES = "frames";
   private static final String ICON_SETS = "icons";
   private static final String EDGES = "edges";
   private static final Map<String, String> JSON = Map.of(THEMES, "theme.json", FRAMES, "frame.json", ICON_SETS, "icons.json", EDGES, Edge.JSON);
   private static final long MOST_BYTES = 1L << 20;
   private static final long MOST_PICTURE_BYTES = 4L << 20;
   private static final String ICONS = "icon/white/";
   private static final Map<String, Class<?>> HOLDERS = Map.of("Glass", Glass.class, "Ui", Ui.class, "MinimapHud", MinimapHud.class, "Gfx", Gfx.class);

   private static Choice choice = Choice.normal();
   private static Look look;
   private static List<Tex> textures = List.of();
   private static boolean pending = true;
   private static boolean wasBusy = true;
   private static final long LOOK_EVERY = 500L;
   private static final ExecutorService WATCH = Executors.newSingleThreadExecutor(Background.named("Chunk Atlas theme files"));
   private static final AtomicBoolean WATCHING = new AtomicBoolean();
   private static long lookedAt;
   private static volatile String known = "";
   private static String refused;
   private static volatile List<String> used = List.of();
   private static Map<String, List<ThemeFiles.Named>> packed = Map.of(THEMES, List.of(), FRAMES, List.of(), ICON_SETS, List.of());
   private static volatile List<ThemeFiles.Named> themes = List.of(new ThemeFiles.Named(Themes.NORMAL, "Vanilla"));
   private static volatile List<ThemeFiles.Named> frames = List.of(new ThemeFiles.Named(Choice.LINE, "Line"));
   private static volatile List<ThemeFiles.Named> iconSets = List.of();
   private static volatile Map<String, Edge> edges = Map.of();
   private static volatile List<ThemeFiles.Named> edgeNames = List.of();
   private static volatile boolean edgesPending;
   private static volatile String knownEdges = "";
   private static final Map<String, List<String>> ORDER = Map.of(
      THEMES, List.of("floating", "vanilla", "bedrock", "modern", "paper"), FRAMES, List.of("none", "line", "soft", "block", "paper", "vanilla"), ICON_SETS, List.of("coloured", "white")
   );
   private static String block;
   private static boolean ofBlock;
   private static int made;
   private static final java.util.Set<String> SAID = new java.util.HashSet<>();

   private UiThemes() {
   }

   private static Path folder() {
      return ChunkAtlas.settingsDir();
   }

   private static Path choiceFile() {
      return ChunkAtlas.settingsDir().resolve("theme.json");
   }

   public static void tick(net.minecraft.client.Minecraft mc) {
      boolean busy = dev.chunkatlas.port.Game.busy(mc);
      Glass.held = mc.mouseHandler.isLeftPressed();
      if (!busy && (pending || wasBusy)) {
         pending = false;
         load();
      } else if (!busy && edgesPending) {
         loadEdges();
      } else if (!busy && Game.screen(mc) instanceof AtlasScreen && System.currentTimeMillis() - lookedAt >= LOOK_EVERY && WATCHING.compareAndSet(false, true)) {
         lookedAt = System.currentTimeMillis();
         WATCH.execute(UiThemes::watch);
      }

      if (!busy && look != null) {
         Config minimap = Config.get();
         if (!minimap.frame) {
            Choice without = withoutOldTick(choice, minimap);
            minimap.save();
            choose(without);
         } else if (ofBlock && !minimap.frameBlock.equals(block)) {
            use(choice);
         }
      }

      wasBusy = busy;
   }

   public static Choice withoutOldTick(Choice choice, Config minimap) {
      boolean off = !minimap.frame;
      minimap.frame = true;
      return off ? choice.withFrame(Choice.NO_FRAME) : choice;
   }

   private static void watch() {
      try {
         String state = ThemeFiles.state(folder(), used, choiceFile());
         if (!state.equals(known)) {
            String bad = ThemeFiles.trouble(folder(), used, choiceFile());
            if (bad == null) {
               pending = true;
            } else if (!state.equals(refused)) {
               refused = state;
               LOG.warn("Theme file {} can't be read; keeping the look as it was", bad);
            }
         }

         if (!edgesState().equals(knownEdges)) {
            edgesPending = true;
         }

         list();
      } finally {
         WATCHING.set(false);
      }
   }

   private static String edgesState() {
      Path all = folder().resolve(EDGES);
      return ThemeFiles.state(all, ThemeFiles.named(all, Edge.JSON).stream().map(ThemeFiles.Named::id).toList(), all);
   }

   private static void loadEdges() {
      edgesPending = false;
      knownEdges = edgesState();
      Resources all = new Resources(EDGES, false);
      List<Source> places = List.of(new Resources(EDGES, true), new Folder(folder().resolve(EDGES), EDGES, new java.util.HashSet<>()), all);
      java.util.Set<String> ids = new java.util.TreeSet<>();
      all.named().forEach(n -> ids.add(n.id()));
      ThemeFiles.named(folder().resolve(EDGES), Edge.JSON).forEach(n -> ids.add(n.id()));
      List<Edge> found = new ArrayList<>();
      for (String id : ids) {
         try {
            found.add(Edge.read(id, places, LOG::warn));
         } catch (RuntimeException e) {
            Edge before = edges.get(id);
            LOG.warn("Map edge {} can't be used{}: {}", id, before == null ? "" : ", keeping it as it was", e.getMessage());
            if (before != null) {
               found.add(before);
            }
         }
      }

      found.sort(java.util.Comparator.comparing((Edge e) -> e.name, String.CASE_INSENSITIVE_ORDER).thenComparing(e -> e.id));
      Map<String, Edge> next = new java.util.LinkedHashMap<>();
      found.forEach(e -> next.put(e.id, e));
      edges = next;
      edgeNames = found.stream().map(e -> new ThemeFiles.Named(e.id, e.name)).toList();
   }

   public static List<ThemeFiles.Named> edges() {
      return edgeNames;
   }

   public static Edge edge(String... ids) {
      Map<String, Edge> all = edges;
      for (String id : ids) {
         if (all.containsKey(id)) {
            return all.get(id);
         }
      }

      return all.values().stream().filter(e -> e.normal).findFirst().orElse(null);
   }

   private static void list() {
      themes = list(THEMES, themes);
      frames = list(FRAMES, frames);
      iconSets = list(ICON_SETS, iconSets);
   }

   private static List<ThemeFiles.Named> list(String kind, List<ThemeFiles.Named> before) {
      Map<String, ThemeFiles.Named> found = new java.util.TreeMap<>();
      ThemeFiles.named(folder().resolve(kind), JSON.get(kind)).forEach(n -> found.put(n.id(), n));
      packed.get(kind).forEach(n -> found.putIfAbsent(n.id(), n));
      List<ThemeFiles.Named> out = new ArrayList<>();
      for (String id : ORDER.get(kind)) {
         ThemeFiles.Named own = found.remove(id);
         if (own != null) {
            out.add(own);
         }
      }

      out.addAll(found.values());
      return out.equals(before) ? before : List.copyOf(out);
   }

   public static List<ThemeFiles.Named> themes() {
      return themes;
   }

   public static List<ThemeFiles.Named> frames() {
      return frames;
   }

   public static List<ThemeFiles.Named> iconSets() {
      return iconSets;
   }

   public static boolean frameOfBlock() {
      return ofBlock;
   }

   public static synchronized void load() {
      known = ThemeFiles.state(folder(), used, choiceFile());
      packed = Map.of(THEMES, new Resources(THEMES, false).named(), FRAMES, new Resources(FRAMES, false).named(), ICON_SETS, new Resources(ICON_SETS, false).named());
      list();
      loadEdges();
      try {
         Path file = choiceFile();
         choice = Files.isRegularFile(file) && Files.size(file) <= MOST_BYTES ? Choice.read(Files.readString(file, StandardCharsets.UTF_8)) : Choice.normal();
      } catch (IOException | RuntimeException e) {
         choice = Choice.normal();
         LOG.warn("The theme choice can't be read; using the normal one ({})", e.getClass().getSimpleName());
      }

      use(choice);
   }

   private static List<Source> places(String kind, java.util.Set<String> asked) {
      return List.of(new Resources(kind, true), new Folder(folder().resolve(kind), kind, asked), new Resources(kind, false));
   }

   public static synchronized void use(Choice next) {
      choice = next;
      Look made;
      try {
         String before = ThemeFiles.state(folder(), used, choiceFile());
         java.util.Set<String> ids = new java.util.TreeSet<>();
         made = Themes.resolve(choice, new Themes.Library(places(THEMES, ids), places(FRAMES, ids), places(ICON_SETS, ids)), LOG::warn);
         List<String> now = List.copyOf(ids);
         known = now.equals(used) ? before : ThemeFiles.state(folder(), now, choiceFile());
         used = now;
         apply(made);
      } catch (RuntimeException | LinkageError e) {
         LOG.warn("Theme {} can't be used; using {} ({})", choice.theme(), Themes.ROOT, e.getClass().getSimpleName());
         made = Themes.resolve(Themes.ROOT, List.of(), Map.of(), line -> {
         });
         apply(made);
      }

      look = made;
      LOG.info("Theme {} in use", look.id());
   }

   public static Look look() {
      return look;
   }

   public static Choice choice() {
      return choice;
   }

   public static synchronized void save(Choice next) {
      try {
         Path file = choiceFile();
         if (next.isNormal()) {
            Files.deleteIfExists(file);
         } else {
            Files.createDirectories(file.getParent());
            Files.writeString(file, next.write(), StandardCharsets.UTF_8);
         }

         known = ThemeFiles.state(folder(), used, file);
      } catch (IOException | RuntimeException e) {
         LOG.warn("The theme choice can't be saved ({})", e.getClass().getSimpleName());
      }
   }

   public static void choose(Choice next) {
      use(next);
      save(next);
   }

   public static void reset() {
      if (!choice.theme().equals(Themes.NORMAL) || choice.icons() != null) {
         choose(choice.withTheme(Themes.NORMAL).withIcons(null));
      }
   }

   public static void resetFrame() {
      if (choice.frame() != null) {
         choose(choice.withFrame(null));
      }
   }

   public static List<String> ids() {
      return themes.stream().map(ThemeFiles.Named::id).toList();
   }

   public static int generation() {
      return made;
   }

   private static void apply(Look next) {
      made++;
      List<Tex> made = new ArrayList<>();
      for (Keys.Key key : Keys.all()) {
         for (String target : key.fields.split(",")) {
            int dot = target.indexOf('.');
            setInt(HOLDERS.get(target.substring(0, dot)), target.substring(dot + 1), next.value(key));
         }
      }

      Glass.fitMap(net.minecraft.client.Minecraft.getInstance().getWindow());
      Glass.useIcons(icons(next.icons(), made));
      block = Config.get().frameBlock;
      ofBlock = false;
      for (String name : Pieces.names()) {
         Piece piece = next.piece(name);
         if (piece.block() != null) {
            ofBlock |= piece.block().equals(Piece.PLAYERS_BLOCK);
            int[] side = side(piece.block());
            setPiece(name.toUpperCase(java.util.Locale.ROOT).replace('-', '_'), side == null ? new Drawn(piece.plain(), null, null) : of(name, piece, side, made));
            continue;
         }

         setPiece(name.toUpperCase(java.util.Locale.ROOT).replace('-', '_'), bind(name, piece, made));
      }

      Piece round = next.piece(Pieces.MINIMAP_FRAME_ROUND);
      Piece square = next.piece(Pieces.MINIMAP_FRAME_SQUARE);
      MinimapHud.roundFrame(strip(round));
      MinimapHud.blockFrame(square.block() == null ? null : side(square.block()), round.block() == null ? null : side(round.block()));
      List<Tex> old = textures;
      textures = made;
      for (Tex t : old) {
         t.close();
      }
   }

   private static Map<String, Icon> icons(List<Look.Icons> from, List<Tex> made) {
      Map<String, Icon> out = new HashMap<>();
      List<String> files;
      try {
         files = Packs.list("textures/gui/sprites/" + ICONS.substring(0, ICONS.length() - 1), ".png");
      } catch (RuntimeException e) {
         LOG.warn("The icons can't be listed ({})", e.getClass().getSimpleName());
         return out;
      }

      for (String file : files) {
         String path = file.substring(file.indexOf(':') + 1);
         String name = path.substring(("textures/gui/sprites/" + ICONS).length(), path.length() - ".png".length());
         if (!name.contains("/")) {
            Icon icon = null;
            for (int i = 0; i < from.size() && icon == null; i++) {
               icon = icon(from.get(i), name, made);
            }

            out.put(name, icon == null ? Icon.sprite("chunkatlas:" + ICONS + name) : icon);
         }
      }

      return out;
   }

   private static Icon icon(Look.Icons from, String name, List<Tex> made) {
      String file = from.file(name);
      if (from.source().has(from.id(), file)) {
         String resource = from.source().resource(from.id(), file);
         if (resource != null) {
            return Icon.texture(resource);
         }

         BufferedImage image = read(from.source().bytes(from.id(), file));
         if (image != null && image.getWidth() == image.getHeight() && image.getWidth() % 16 == 0) {
            return Icon.picture(upload("icon " + name, image, made));
         }

         LOG.warn("{}: {}: can't be read or isn't 16x16 or a multiple of it; using the one below it", from.source().file(from.id()), file);
      }

      return from.sprites() != null && Packs.sprite(from.sprites() + name) ? Icon.sprite(from.sprites() + name) : null;
   }

   private static BufferedImage read(byte[] png) {
      try {
         return png == null ? null : ImageIO.read(new ByteArrayInputStream(png));
      } catch (IOException | RuntimeException e) {
         return null;
      }
   }

   private static Tex upload(String what, BufferedImage image, List<Tex> made) {
      Tex tex = Tex.create("chunkatlas theme " + what, image.getWidth(), image.getHeight());
      for (int y = 0; y < image.getHeight(); y++) {
         for (int x = 0; x < image.getWidth(); x++) {
            tex.set(x, y, image.getRGB(x, y));
         }
      }

      tex.upload();
      made.add(tex);
      return tex;
   }

   private static void setInt(Class<?> holder, String field, int value) {
      try {
         holder.getField(field).setInt(null, value);
      } catch (ReflectiveOperationException e) {
         throw new IllegalStateException("no field " + holder.getSimpleName() + "." + field, e);
      }
   }

   private static void setPiece(String field, Drawn drawn) {
      try {
         UiPieces.class.getField(field).set(null, drawn);
      } catch (ReflectiveOperationException e) {
         throw new IllegalStateException("no field UiPieces." + field, e);
      }
   }

   private static int[] side(String id) {
      BlockLooks.Picture picture = BlockSide.orNormal(id.equals(Piece.PLAYERS_BLOCK) ? block : id, Config.FRAME_BLOCK, BlockSides::of, line -> {
         if (SAID.add(line)) {
            LOG.warn(line);
         }
      });
      return picture == null ? null : MinimapHud.side(picture);
   }

   private static Drawn of(String name, Piece piece, int[] side, List<Tex> made) {
      Piece as = piece.made(BlockSide.SIDE);
      BufferedImage image = new BufferedImage(as.texW(), as.texH(), BufferedImage.TYPE_INT_ARGB);
      image.setRGB(0, 0, as.texW(), as.texH(), BlockSide.edged(side), 0, as.texW());
      return new Drawn(as, null, upload(name, image, made));
   }

   private static int[][] strip(Piece piece) {
      if (!piece.picture()) {
         return null;
      }

      String sprite = piece.sprite();
      byte[] png;
      if (sprite != null) {
         int colon = sprite.indexOf(':');
         png = Packs.bytes(sprite.substring(0, colon) + ":textures/gui/sprites/" + sprite.substring(colon + 1) + ".png");
         if (png == null && piece.art() != null) {
            return strip(piece.fileOnly());
         }

         piece = piece.gameOnly();
      } else {
         Piece.Art art = piece.art();
         String resource = art.source().resource(art.theme(), art.file());
         png = resource != null ? Packs.bytes(resource) : art.source().bytes(art.theme(), art.file());
      }

      BufferedImage image = read(png);
      if (image == null) {
         return null;
      }

      int times = piece.texW() > 0 ? Math.max(1, image.getWidth() / piece.texW()) : 1;
      int side = piece.texW() > 0 ? piece.left() : Math.min(4, image.getWidth() / 4);
      int across = piece.texW() > 0 ? piece.texW() - piece.left() - piece.right() : image.getWidth() - 2 * side;
      int rows = piece.texW() > 0 ? piece.top() : MinimapHud.FRAME;
      int[][] out = new int[Math.max(1, Math.min(rows, image.getHeight() / times))][Math.max(1, across)];
      for (int y = 0; y < out.length; y++) {
         for (int x = 0; x < out[y].length; x++) {
            out[y][x] = image.getRGB(Math.min(image.getWidth() - 1, (side + x) * times), y * times);
         }
      }

      return out;
   }

   private static Drawn bind(String name, Piece piece, List<Tex> made) {
      if (!piece.picture()) {
         return new Drawn(piece, null, null);
      }

      if (piece.sprite() != null) {
         boolean whole = piece.sprite().endsWith(".png");
         if (whole ? piece.texW() > 0 && Packs.bytes(piece.sprite()) != null : Packs.sprite(piece.sprite())) {
            return new Drawn(piece.gameOnly(), whole ? piece.sprite() : null, null);
         }

         LOG.info("Piece {}: this version of the game has no {}; using {}", name, piece.sprite(), piece.art() == null ? "a plain fill" : piece.art().file());
         if (piece.art() == null) {
            return new Drawn(piece.plain(), null, null);
         }

         piece = piece.fileOnly();
      }

      Piece.Art art = piece.art();
      String resource = art.source().resource(art.theme(), art.file());
      if (resource != null) {
         return new Drawn(piece, resource, null);
      }

      BufferedImage image = read(art.source().bytes(art.theme(), art.file()));
      if (image == null || image.getWidth() != piece.texW() || image.getHeight() != piece.texH()) {
         LOG.warn("{}: {}: picture {} can't be read or isn't as big as its size says; using a plain fill", art.source().file(art.theme()), name, art.file());
         return new Drawn(piece.plain(), null, null);
      }

      return new Drawn(piece, null, upload(name, image, made));
   }

   private record Folder(Path root, String kind, java.util.Set<String> asked) implements Source {
      @Override
      public String name() {
         return "the config folder";
      }

      @Override
      public String file(String theme) {
         return "config/chunkatlas/" + this.kind + "/" + theme + "/" + JSON.get(this.kind);
      }

      @Override
      public String text(String theme) {
         this.asked.add(this.kind + "/" + theme);
         Path file = this.root.resolve(theme).resolve(JSON.get(this.kind));
         try {
            return Files.isRegularFile(file) && Files.size(file) <= MOST_BYTES ? Files.readString(file, StandardCharsets.UTF_8) : null;
         } catch (IOException e) {
            throw new IllegalStateException(e.getClass().getSimpleName());
         }
      }

      @Override
      public boolean has(String theme, String file) {
         return Files.isRegularFile(this.root.resolve(theme).resolve(file));
      }

      @Override
      public String resource(String theme, String file) {
         return null;
      }

      @Override
      public byte[] bytes(String theme, String file) {
         Path path = this.root.resolve(theme).resolve(file);
         try {
            return Files.isRegularFile(path) && Files.size(path) <= MOST_PICTURE_BYTES ? Files.readAllBytes(path) : null;
         } catch (IOException e) {
            return null;
         }
      }
   }

   private static final class Resources implements Source {
      private static final String OWN = "chunkatlas";
      private final String kind;
      private final boolean packs;
      private final Map<String, String> namespaces = new HashMap<>();

      Resources(String kind, boolean packs) {
         this.kind = kind;
         this.packs = packs;
         String folder = "chunkatlas/" + kind + "/";
         String json = "/" + JSON.get(kind);
         for (String file : Packs.list("chunkatlas/" + kind, json)) {
            int colon = file.indexOf(':');
            String ns = file.substring(0, colon);
            String path = file.substring(colon + 1);
            if (path.startsWith(folder)) {
               String id = path.substring(folder.length(), path.length() - json.length());
               if (Themes.validId(id) && (!this.namespaces.containsKey(id) || !ns.equals(OWN)) && (!packs || !ns.equals(OWN) || !own(file))) {
                  this.namespaces.put(id, ns);
               }
            }
         }
      }

      private static boolean own(String file) {
         try (java.io.InputStream in = UiThemes.class.getResourceAsStream("/assets/" + file.replace(':', '/'))) {
            return in != null && java.util.Arrays.equals(in.readAllBytes(), Packs.bytes(file));
         } catch (IOException e) {
            return false;
         }
      }

      List<ThemeFiles.Named> named() {
         return this.namespaces.keySet().stream().map(id -> new ThemeFiles.Named(id, ThemeFiles.nameIn(this.text(id), id))).toList();
      }

      @Override
      public String name() {
         return this.packs ? "a resource pack" : "the mod";
      }

      private String path(String theme, String file) {
         return this.namespaces.get(theme) + ":chunkatlas/" + this.kind + "/" + theme + "/" + file;
      }

      @Override
      public String file(String theme) {
         return this.path(theme, JSON.get(this.kind));
      }

      @Override
      public String text(String theme) {
         return this.namespaces.containsKey(theme) ? Packs.text(this.path(theme, JSON.get(this.kind))) : null;
      }

      @Override
      public boolean has(String theme, String file) {
         return this.namespaces.containsKey(theme) && Tex.exists(this.path(theme, file));
      }

      @Override
      public String resource(String theme, String file) {
         return this.path(theme, file);
      }

      @Override
      public byte[] bytes(String theme, String file) {
         return this.namespaces.containsKey(theme) ? Packs.bytes(this.path(theme, file)) : null;
      }
   }
}
