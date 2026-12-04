package dev.chunkatlas.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.chunkatlas.GameColours;
import dev.chunkatlas.MapStyles;
import dev.chunkatlas.Settings;
import dev.chunkatlas.engine.CloseUpPlan;
import dev.chunkatlas.engine.RecentSeeds;
import dev.chunkatlas.port.AtlasScreen;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Input;
import dev.chunkatlas.port.Keys;
import dev.chunkatlas.port.Seeds;
import dev.chunkatlas.port.Tex;
import dev.chunkatlas.seed.SeedCache;
import dev.chunkatlas.seed.SeedSampler;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.WorldOptions;

public final class SeedPreviewScreen extends AtlasScreen {
   private static final String K = "chunkatlas.preview.";
   private static final List<String> DIMENSIONS = List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end");
   private static final int PANEL_W = 230;
   private static final int PAD = 6;
   private static final int ROW_STRUCT = 18;
   private static final int ROW_BIOME = 14;
   private static final int BAR_H = 26;
   private static final double MIN_ZOOM = 1.0 / 64.0;
   private static final double MAX_ZOOM = 4.0;

   private final CreateWorldScreen parent;
   private final String startSeed;
   private String rolled;
   private final Minecraft mc = Minecraft.getInstance();
   private final GameColours colours = GameColours.get();
   private final Map<SeedCache.Job, Tex> textures = new java.util.LinkedHashMap<>(256, 0.75F, true);
   private final Map<Tex, Integer> sides = new HashMap<>();
   private final List<Ui.Hit> hits = new ArrayList<>();
   private final Map<String, Boolean> kindChoice = new HashMap<>();
   private final Set<Integer> biomes = new TreeSet<>();
   private final CloseUps closeUps = new CloseUps((key, t) -> this.cache.pixels(key, t, MapStyles.flat(), Settings.lookBits()));
   private String closeKey = "";
   private String madeKey = "";
   private int builds;
   private volatile SeedCache cache;
   private volatile boolean building;
   private volatile String failed;
   private long seed;
   private String dimension = DIMENSIONS.get(0);
   private boolean biomesTab;
   private boolean dimensionMenu;
   private boolean recentMenu;
   private List<String> recent = List.of();
   private double cx;
   private double cz;
   private double zoom = 0.25;
   private double zoomTarget = 0.25;
   private double anchorX = Double.NaN;
   private double anchorY;
   private long lastFrame;
   private List<SeedCache.Job> asked = List.of();
   private EditBox seedBox;
   private boolean dragging;
   private double lastX;
   private double lastY;
   private int listScroll;
   private List<SeedPreviewScreen.Biome> biomeList;
   private SeedSampler biomeListFor;

   private record Biome(int id, String name) {
   }

   public SeedPreviewScreen(CreateWorldScreen parent) {
      super(Component.translatable(K + "title"));
      this.parent = parent;
      this.startSeed = parent.getUiState().getSeed();
      OptionalLong typed = WorldOptions.parseSeed(this.startSeed);
      this.seed = typed.isPresent() ? typed.getAsLong() : WorldOptions.randomSeed();
      this.rolled = typed.isPresent() ? null : Long.toString(this.seed);
   }

   private int panelW() {
      SeedCache c = this.cache;
      int widest = 0;
      if (c != null) {
         for (String kind : c.world().kinds()) {
            widest = Math.max(widest, this.font.width(SeedMapLayer.kindName(kind)));
         }
      }

      int need = 2 * (32 + widest + 6) + 2 * PAD;
      return Math.min(Math.max(PANEL_W, Math.min(need, this.width * 3 / 5)), this.width - 2 * Glass.MARGIN);
   }

   private int panelX() {
      return this.width - Glass.MARGIN - this.panelW();
   }

   private int barTop() {
      return this.height - Glass.MARGIN - BAR_H;
   }

   private int randomW() {
      return this.font.width(Ui.t(K + "random")) + 12;
   }

   private int[] seedBoxBox() {
      int x = this.panelX() + PAD;
      int w = this.panelW() - 2 * PAD - Glass.TILE - 2 - this.randomW() - 2;
      return new int[]{x, Glass.MARGIN + Glass.INSET + 14 + 2, w, 16};
   }

   private int listTop() {
      return Glass.MARGIN + Glass.INSET + 14 + 20 + 20;
   }

   private int listH() {
      int room = this.barTop() - Glass.MARGIN - this.listTop() - Glass.INSET;
      return Math.max(40, Math.min(room, this.listNeeded()));
   }

   private int panelH() {
      return this.listOpen ? this.listTop() - Glass.MARGIN + this.listH() + Glass.INSET : this.listTop() - Glass.MARGIN - 20 + Glass.INSET;
   }

   private boolean listOpen;

   @Override
   protected void init() {
      int[] box = this.seedBoxBox();
      this.seedBox = new TextBox(this.font, box[0], box[1], box[2], box[3], Component.translatable(K + "seed"));
      this.seedBox.setMaxLength(64);
      this.seedBox.setValue(Long.toString(this.seed));
      this.addRenderableWidget(this.seedBox);
      this.recent = RecentSeeds.load(dev.chunkatlas.ChunkAtlas.home());
      if (this.cache == null && !this.building) {
         this.rebuild();
      }
   }

   private void rebuild() {
      OptionalLong typed = WorldOptions.parseSeed(this.seedBox == null ? Long.toString(this.seed) : this.seedBox.getValue());
      if (typed.isPresent()) {
         this.seed = typed.getAsLong();
      }

      this.parent.getUiState().setSeed(Long.toString(this.seed));
      SeedCache old = this.cache;
      this.cache = null;
      if (old != null) {
         old.close();
      }

      this.releaseAll();
      this.parts = 0;
      this.filledParts = 0;
      this.builds++;
      this.asked = List.of();
      this.failed = null;
      this.building = true;
      long s = this.seed;
      String dim = this.dimension;
      var ctx = this.parent.getUiState().getSettings();
      Thread t = new Thread(() -> {
         SeedCache made = null;
         String why = null;
         try {
            SeedSampler w = Seeds.preview(ctx, s, dim, this.colours);
            if (w == null) {
               why = Ui.t(K + "unavailable");
            } else {
               w.keepHeightsIn(dev.chunkatlas.ChunkAtlas.home());
               made = new SeedCache(w);
            }
         } catch (RuntimeException e) {
            why = Ui.t(K + "unavailable");
            org.slf4j.LoggerFactory.getLogger("Chunk Atlas").warn("Seed preview: the world could not be set up", e);
         }

         SeedCache c = made;
         String w2 = why;
         this.mc.execute(() -> {
            this.building = false;
            if (s == this.seed && dim.equals(this.dimension)) {
               this.cache = c;
               this.failed = w2;
            } else if (c != null) {
               c.close();
            }
         });
      }, "Chunk Atlas seed preview");
      t.setDaemon(true);
      t.start();
   }

   private void setDimension(String id) {
      this.dimensionMenu = false;
      if (!id.equals(this.dimension)) {
         this.dimension = id;
         this.biomes.clear();
         this.listScroll = 0;
         this.rebuild();
      }
   }

   private double mapCy() {
      return this.height / 2.0;
   }

   private double sx(double bx) {
      return this.width / 2.0 + (bx - this.cx) * this.zoom;
   }

   private double sy(double bz) {
      return this.mapCy() + (bz - this.cz) * this.zoom;
   }

   private double bx(double screenX) {
      return this.cx + (screenX - this.width / 2.0) / this.zoom;
   }

   private double bz(double screenY) {
      return this.cz + (screenY - this.mapCy()) / this.zoom;
   }

   private void ease() {
      long now = System.nanoTime();
      float dt = this.lastFrame == 0L ? 0.016F : Math.min(0.1F, (now - this.lastFrame) / 1.0E9F);
      this.lastFrame = now;
      this.cx += this.tourPan * dt / this.zoom;
      if (this.zoom == this.zoomTarget) {
         return;
      }

      double ax = Double.isNaN(this.anchorX) ? this.width / 2.0 : this.anchorX;
      double ay = Double.isNaN(this.anchorX) ? this.mapCy() : this.anchorY;
      double bx = this.bx(ax);
      double bz = this.bz(ay);
      double k = Settings.smoothZoom() ? 1.0 - Math.exp(-dt * 16.0F) : 1.0;
      this.zoom = Math.exp(Math.log(this.zoom) + (Math.log(this.zoomTarget) - Math.log(this.zoom)) * k);
      if (Math.abs(this.zoom / this.zoomTarget - 1.0) < 0.003) {
         this.zoom = this.zoomTarget;
      }

      this.cx = bx - (ax - this.width / 2.0) / this.zoom;
      this.cz = bz - (ay - this.mapCy()) / this.zoom;
   }

   private void zoomBy(double factor, double atX, double atY) {
      this.anchorX = atX;
      this.anchorY = atY;
      this.zoomTarget = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, this.zoomTarget * factor));
   }

   private boolean shown(String kind) {
      return this.kindChoice.getOrDefault(kind, false);
   }

   private boolean anyShown() {
      return this.kindChoice.containsValue(true);
   }

   private boolean overControls(double x, double y) {
      for (Ui.Hit h : this.hits) {
         if (h.has(x, y)) {
            return true;
         }
      }

      return Glass.over((int)x, (int)y, this.panelX(), Glass.MARGIN, this.panelW(), this.panelH()) || y >= this.barTop();
   }

   @Override
   protected void draw(Gfx g, int mouseX, int mouseY, float partial) {
      DevTour.frame();
      this.ease();
      this.hits.clear();
      g.fill(0, 0, this.width, this.height, MapScreen.NOT_MADE);
      SeedCache c = this.cache;
      SeedSampler.Found hover = null;
      boolean flat = c != null && c.world().flat();
      int px = this.panelX();
      int ph = this.panelH();
      boolean inMap = !Glass.over(mouseX, mouseY, px, Glass.MARGIN, this.panelW(), ph) && mouseY < this.barTop() && !this.dimensionMenu;
      if (c != null && !flat) {
         g.scissor(0, 0, this.width, this.height);
         hover = this.drawTerrain(g, c, inMap ? mouseX : -1000, mouseY);
         g.unscissor();
         int ox = (int)this.sx(0.5);
         int oy = (int)this.sy(0.5);
         if (!Glass.over(ox, oy, px - 8, Glass.MARGIN - 8, this.panelW() + 16, ph + 16) && oy < this.barTop() - 8) {
            MapMarkers.star(g, ox, oy);
            String spawn = Ui.t(K + "spawn");
            int tw = this.font.width(spawn) + 4;
            int tx = ox + 7;
            int ty = Math.max(5, oy);
            if (tx + tw > this.width || tx + tw > px && ty - 5 < Glass.MARGIN + ph) {
               tx = ox - 7 - tw;
            }

            MapMarkers.tag(g, this.font, spawn, tx, ty, Glass.TAG_TEXT);
         }

         SeedMapLayer.scaleBar(g, this.font, this.zoom, Glass.MARGIN + 4, this.barTop() - 8);
      }

      String note = this.failed != null ? this.failed : flat ? Ui.t(K + "flat") : null;
      if (note != null) {
         g.centered(this.font, note, (Glass.MARGIN + px) / 2, this.height / 2 - 4, Ui.GREY);
      }

      List<Component> tip = this.drawBack(g, mouseX, mouseY);
      List<Component> t2 = this.drawPanel(g, c, mouseX, mouseY);
      if (t2 != null) {
         tip = t2;
      }

      super.draw(g, mouseX, mouseY, partial);
      String biome = inMap ? this.biomeAt(c, (int)Math.floor(this.bx(mouseX)), (int)Math.floor(this.bz(mouseY))) : null;
      String where = inMap ? "X " + (int)Math.floor(this.bx(mouseX)) + "  Z " + (int)Math.floor(this.bz(mouseY)) : "";
      t2 = this.drawBar(g, where, biome, mouseX, mouseY);
      if (t2 != null) {
         tip = t2;
      }

      if (this.building || c != null && !flat && !this.filled) {
         String text = this.building || this.parts == 0 ? Ui.t(K + "working") : Ui.t(K + "progress", Ui.count(this.filledParts), Ui.count(this.parts));
         int[] at = this.chipAt(Ui.chipWidth(this.font, text), px, ph);
         Ui.chip(g, this.font, text, at[0], at[1], Glass.QUIET);
      }

      if (this.dimensionMenu) {
         this.drawDimensionMenu(g, mouseX, mouseY);
      }

      if (this.recentMenu) {
         this.drawRecentMenu(g, mouseX, mouseY);
      }

      if (hover != null && inMap) {
         this.drawCard(g, hover, mouseX, mouseY);
      } else if (tip != null && !tip.isEmpty()) {
         g.tooltip(this.font, tip, mouseX, mouseY);
      }
   }

   private int[] chipAt(int w, int px, int ph) {
      int left = Glass.MARGIN + this.font.width(Ui.t(K + "back")) + 14 + 4;
      int right = px - 4;
      if (right - left >= w) {
         return new int[]{(left + right - w) / 2, Glass.MARGIN + 3};
      }

      int y = Glass.MARGIN + 16 + 4;
      return new int[]{Glass.MARGIN, Glass.MARGIN + w + 4 > px ? Math.max(y, Glass.MARGIN + ph + 4) : y};
   }

   private List<Component> drawBack(Gfx g, int mouseX, int mouseY) {
      String back = Ui.t(K + "back");
      int w = this.font.width(back) + 14;
      Glass.button(g, this.font, this.hits, Glass.MARGIN, Glass.MARGIN, w, Glass.CONTROL_H, back, ButtonKind.NORMAL, mouseX, mouseY, this::cancel);
      return null;
   }

   private List<Component> drawPanel(Gfx g, SeedCache c, int mouseX, int mouseY) {
      int px = this.panelX();
      int pw = this.panelW();
      int ph = this.panelH();
      Glass.panel(g, px, Glass.MARGIN, pw, ph);
      int y = Glass.MARGIN + Glass.INSET;
      g.text(this.font, Component.literal(Ui.t(K + "title")).withStyle(ChatFormatting.BOLD), px + PAD, y + 3, Ui.WHITE);
      String dim = Ui.dimension(this.dimension) + " ▾";
      int dw = this.font.width(dim) + 8;
      int dx = px + pw - PAD - dw;
      boolean hot = Glass.over(mouseX, mouseY, dx, y, dw, 14);
      if (hot || this.dimensionMenu) {
         g.fill(dx, y, dx + dw, y + 14, Glass.TINT);
      }

      g.text(this.font, dim, dx + 4, y + 3, Glass.ACCENT);
      this.hits.add(new Ui.Hit(dx, y, dx + dw, y + 14, () -> this.dimensionMenu = !this.dimensionMenu));
      String fold = this.listOpen ? "▴" : "▾";
      int fx = dx - 14;
      if (Glass.over(mouseX, mouseY, fx, y, 12, 14)) {
         g.fill(fx, y, fx + 12, y + 14, Glass.TINT);
      }

      g.text(this.font, fold, fx + 3, y + 3, Glass.SOFT);
      this.hits.add(new Ui.Hit(fx, y, fx + 12, y + 14, () -> this.listOpen = !this.listOpen));
      y += 14;

      List<Component> tip = null;
      int[] box = this.seedBoxBox();
      int tx = box[0] + box[2] + 2;
      int ty = box[1] - 2;
      boolean copyHot = Glass.over(mouseX, mouseY, tx, ty, Glass.TILE, Glass.TILE);
      if (copyHot) {
         g.fill(tx, ty, tx + Glass.TILE, ty + Glass.TILE, Glass.TINT);
         g.outline(tx, ty, Glass.TILE, Glass.TILE, Glass.HOVER_EDGE);
         tip = Glass.tip(Ui.t(K + "copy"), null);
      }

      Glass.icon(g, "copy", tx + 2, ty + 2, Glass.ICON, Glass.tint(Ui.WHITE));
      this.hits.add(new Ui.Hit(tx, ty, tx + Glass.TILE, ty + Glass.TILE, () -> this.mc.keyboardHandler.setClipboard(this.seedBox.getValue())));
      int rx = tx + Glass.TILE + 2;
      int rw = this.randomW();
      Glass.button(g, this.font, this.hits, rx, ty, rw, Glass.TILE, Ui.t(K + "random"), ButtonKind.NORMAL, mouseX, mouseY, () -> {
         this.seed = WorldOptions.randomSeed();
         this.rolled = Long.toString(this.seed);
         this.seedBox.setValue(this.rolled);
         this.rebuild();
      });
      y += 20;
      if (!this.listOpen) {
         return tip;
      }

      String[] tabs = {Ui.t(K + "tab.structures"), Ui.t(K + "tab.biomes")};
      int tabX = px + PAD;
      for (int i = 0; i < tabs.length; i++) {
         int w = this.font.width(tabs[i]) + 10;
         boolean on = this.biomesTab == (i == 1);
         if (on) {
            g.fill(tabX, y, tabX + w, y + 16, Glass.HOT);
            g.fill(tabX, y + 14, tabX + w, y + 16, Glass.ACCENT);
         } else if (Glass.over(mouseX, mouseY, tabX, y, w, 16)) {
            g.fill(tabX, y, tabX + w, y + 16, Glass.TINT);
         }

         g.text(this.font, tabs[i], tabX + 5, y + 4, on ? Ui.WHITE : Glass.SOFT);
         boolean biomesTab = i == 1;
         this.hits.add(new Ui.Hit(tabX, y, tabX + w, y + 16, () -> {
            this.biomesTab = biomesTab;
            this.listScroll = 0;
         }));
         tabX += w + 2;
      }

      String none = Ui.t("chunkatlas.seed.types.none");
      int nw = this.font.width(none) + 8;
      int nx = px + pw - PAD - nw;
      this.word(g, nx, y, nw, none, mouseX, mouseY, c == null ? null : () -> {
         if (this.biomesTab) {
            this.biomes.clear();
            this.releaseAll();
         } else {
            for (String kind : c.world().kinds()) {
               this.kindChoice.put(kind, false);
            }
         }
      });
      if (!this.biomesTab) {
         String all = Ui.t("chunkatlas.seed.types.all");
         int aw = this.font.width(all) + 8;
         this.word(g, nx - 2 - aw, y, aw, all, mouseX, mouseY, c == null ? null : () -> {
            for (String kind : c.world().kinds()) {
               this.kindChoice.put(kind, true);
            }
         });
      }

      y += 20;

      int lh = this.listH();
      int needed = this.listNeeded();
      this.listScroll = Math.max(0, Math.min(this.listScroll, needed - lh));
      g.scissor(px + 1, y, px + pw - 1, y + lh);
      boolean over = Glass.over(mouseX, mouseY, px, y, pw, lh);
      int before = this.hits.size();
      List<Component> t2 = this.biomesTab ? this.drawBiomes(g, c, px + PAD, y - this.listScroll, pw - 2 * PAD, over ? mouseX : -1000, mouseY) : this.drawKinds(g, c, px + PAD, y - this.listScroll, pw - 2 * PAD, over ? mouseX : -1000, mouseY);
      g.unscissor();
      for (int i = this.hits.size() - 1; i >= before; i--) {
         Ui.Hit h = this.hits.get(i);
         if (h.y0() < y || h.y1() > y + lh) {
            this.hits.remove(i);
         }
      }

      if (needed > lh) {
         int barH = Math.max(8, lh * lh / needed);
         int barY = y + (lh - barH) * this.listScroll / Math.max(1, needed - lh);
         Glass.scrollMark(g, px + pw - 3, y, lh, barY, barH);
      }

      return t2 != null ? t2 : tip;
   }

   private void word(Gfx g, int x, int y, int w, String text, int mouseX, int mouseY, Runnable action) {
      if (action != null && Glass.over(mouseX, mouseY, x, y, w, 16)) {
         g.fill(x, y, x + w, y + 16, Glass.TINT);
      }

      g.text(this.font, text, x + 4, y + 4, action == null ? Glass.OFF : Glass.SOFT);
      if (action != null) {
         this.hits.add(new Ui.Hit(x, y, x + w, y + 16, action));
      }
   }

   private int listNeeded() {
      SeedCache c = this.cache;
      if (c == null) {
         return 40;
      }

      if (this.biomesTab) {
         return Math.max(1, this.biomeList(c).size()) * ROW_BIOME + 4;
      }

      int structures = 0;
      int features = 0;
      for (String kind : c.world().kinds()) {
         if (SeedSampler.isFeature(kind)) {
            features++;
         } else {
            structures++;
         }
      }

      return (structures + 1) / 2 * ROW_STRUCT + (features > 0 ? 14 + (features + 1) / 2 * ROW_STRUCT : 0) + 4;
   }

   private List<Component> drawKinds(Gfx g, SeedCache c, int x, int y, int w, int mouseX, int mouseY) {
      if (c == null) {
         return null;
      }

      List<String> structures = new ArrayList<>();
      List<String> features = new ArrayList<>();
      for (String kind : c.world().kinds()) {
         (SeedSampler.isFeature(kind) ? features : structures).add(kind);
      }

      List<Component> tip = this.kindRows(g, structures, x, y, w, mouseX, mouseY);
      y += (structures.size() + 1) / 2 * ROW_STRUCT;
      if (!features.isEmpty()) {
         g.fill(x, y + 2, x + w, y + 3, Glass.RULE);
         g.text(this.font, Ui.t("chunkatlas.seed.types.features"), x, y + 5, Glass.NOTE);
         y += 14;
         List<Component> t2 = this.kindRows(g, features, x, y, w, mouseX, mouseY);
         if (t2 != null) {
            tip = t2;
         }
      }

      return tip;
   }

   private List<Component> kindRows(Gfx g, List<String> kinds, int x, int y, int w, int mouseX, int mouseY) {
      int colW = w / 2;
      int nameW = colW - 12 - 16 - 4;
      List<Component> tip = null;
      for (int i = 0; i < kinds.size(); i++) {
         String kind = kinds.get(i);
         int cx = x + (i % 2) * colW;
         int cy = y + (i / 2) * ROW_STRUCT;
         boolean on = this.shown(kind);
         String name = SeedMapLayer.kindName(kind);
         String fit = this.font.width(name) <= nameW ? name : this.font.plainSubstrByWidth(name, nameW - this.font.width("…")) + "…";
         boolean hot = Glass.over(mouseX, mouseY, cx, cy, colW, ROW_STRUCT);
         if (hot) {
            g.fill(cx - 2, cy, cx + colW - 2, cy + ROW_STRUCT, Glass.TINT);
            if (!fit.equals(name)) {
               tip = List.of(Component.literal(name));
            }
         }

         int by = cy + (ROW_STRUCT - 8) / 2;
         Glass.box(g, cx, by, on, true);

         SeedMapLayer.icon(g, kind, cx + 12, cy + (ROW_STRUCT - 16) / 2);
         if (!on) {
            g.fill(cx + 12, cy + (ROW_STRUCT - 16) / 2, cx + 28, cy + (ROW_STRUCT - 16) / 2 + 16, Glass.ITEM_VEIL);
         }

         g.text(this.font, fit, cx + 32, cy + (ROW_STRUCT - 8) / 2, on ? Ui.WHITE : Glass.OFF);
         this.hits.add(new Ui.Hit(cx - 2, cy, cx + colW - 2, cy + ROW_STRUCT, () -> this.kindChoice.put(kind, !on)));
      }

      return tip;
   }

   private List<SeedPreviewScreen.Biome> biomeList(SeedCache c) {
      if (this.biomeList == null || this.biomeListFor != c.world()) {
         List<SeedPreviewScreen.Biome> list = new ArrayList<>();
         for (int id : c.world().possibleBiomes()) {
            String bid = c.world().biomeId(id);
            if (bid != null) {
               list.add(new SeedPreviewScreen.Biome(id, SeedMapLayer.biomeName(bid)));
            }
         }

         list.sort(Comparator.comparing(SeedPreviewScreen.Biome::name, String.CASE_INSENSITIVE_ORDER));
         this.biomeList = list;
         this.biomeListFor = c.world();
      }

      return this.biomeList;
   }

   private List<Component> drawBiomes(Gfx g, SeedCache c, int x, int y, int w, int mouseX, int mouseY) {
      if (c == null) {
         return null;
      }

      for (SeedPreviewScreen.Biome b : this.biomeList(c)) {
         boolean on = this.biomes.contains(b.id());
         if (Glass.over(mouseX, mouseY, x, y, w, ROW_BIOME)) {
            g.fill(x - 2, y, x + w - 2, y + ROW_BIOME, Glass.TINT);
         }

         int by = y + 3;
         Glass.box(g, x, by, on, true);

         g.text(this.font, this.font.plainSubstrByWidth(b.name(), w - 16), x + 12, y + 3, on ? Glass.ACCENT : Ui.WHITE);
         this.hits.add(new Ui.Hit(x - 2, y, x + w - 2, y + ROW_BIOME, () -> {
            if (!this.biomes.remove(b.id())) {
               this.biomes.add(b.id());
            }

            this.releaseAll();
         }));
         y += ROW_BIOME;
      }

      return null;
   }

   private void drawRecentMenu(Gfx g, int mouseX, int mouseY) {
      List<Ui.Item> items = new ArrayList<>();
      for (String seed : this.recent) {
         items.add(new Ui.Item(seed, null, () -> {
            this.recentMenu = false;
            this.seedBox.setValue(seed);
            this.rebuild();
         }));
      }

      items.add(Ui.Item.separator());
      items.add(new Ui.Item(Ui.t(K + "forget"), null, () -> {
         this.recentMenu = false;
         RecentSeeds.forget(dev.chunkatlas.ChunkAtlas.home());
         this.recent = List.of();
      }));
      g.layer();
      Glass.menu(g, this.font, this.hits, items, this.seedBox.getX(), this.seedBox.getY() + this.seedBox.getHeight() + 1, mouseX, mouseY);
   }

   private void remember() {
      if (!this.seedBox.getValue().strip().equals(this.rolled)) {
         this.recent = RecentSeeds.remember(dev.chunkatlas.ChunkAtlas.home(), this.seedBox.getValue());
      }
   }

   private void drawDimensionMenu(Gfx g, int mouseX, int mouseY) {
      List<Ui.Item> items = new ArrayList<>();
      for (String id : DIMENSIONS) {
         items.add(Ui.Item.radio(Ui.dimension(id), id.equals(this.dimension), () -> this.setDimension(id)));
      }

      int w = Glass.menuWidth(this.font, items);
      int x = this.panelX() + this.panelW() - PAD - w;
      g.layer();
      Glass.menu(g, this.font, this.hits, items, x, Glass.MARGIN + Glass.INSET + 15, mouseX, mouseY);
   }

   private List<Component> drawBar(Gfx g, String where, String biome, int mouseX, int mouseY) {
      int y = this.barTop();
      int x0 = Glass.MARGIN;
      int w = this.width - 2 * Glass.MARGIN;
      Glass.panel(g, x0, y, w, BAR_H);
      int by = y + Glass.INSET;
      int right = x0 + w - Glass.INSET;

      String spawn = Ui.t(K + "spawn");
      int sw = this.font.width(spawn) + 12;
      right -= sw;
      this.barWord(g, right, by, sw, spawn, mouseX, mouseY, () -> {
         this.cx = 0.5;
         this.cz = 0.5;
      });
      right -= 7;
      g.fill(right + 3, by + 3, right + 4, by + Glass.TILE - 3, Glass.RULE);
      int plusW = this.font.width("+") + 12;
      right -= plusW;
      this.barWord(g, right, by, plusW, "+", mouseX, mouseY, () -> this.zoomBy(Math.pow(2.0, 0.5), (Glass.MARGIN + this.panelX()) / 2.0, this.mapCy()));
      String zoomText = zoomText(this.zoom);
      int zw = Math.max(this.font.width("1:5.7"), this.font.width(zoomText)) + 8;
      right -= zw;
      g.text(this.font, zoomText, right + (zw - this.font.width(zoomText)) / 2, by + (Glass.TILE - 8) / 2, Glass.QUIET);
      int minusW = this.font.width("-") + 12;
      right -= minusW;
      this.barWord(g, right, by, minusW, "-", mouseX, mouseY, () -> this.zoomBy(Math.pow(2.0, -0.5), (Glass.MARGIN + this.panelX()) / 2.0, this.mapCy()));
      right -= 7;
      g.fill(right + 3, by + 3, right + 4, by + Glass.TILE - 3, Glass.RULE);

      String use = Ui.t(K + "done");
      int uw = this.font.width(use) + 24;
      right -= uw;
      Glass.button(g, this.font, this.hits, right, by, uw, Glass.TILE, use, ButtonKind.MAIN, mouseX, mouseY, this::use);
      String cancel = Ui.t("chunkatlas.confirm.cancel");
      int cw = this.font.width(cancel) + 24;
      right -= cw + 4;
      Glass.button(g, this.font, this.hits, right, by, cw, Glass.TILE, cancel, ButtonKind.NORMAL, mouseX, mouseY, this::cancel);

      int room = right - 8 - (x0 + PAD);
      if (!where.isEmpty() && room > 40) {
         String text = where;
         if (biome != null) {
            String head = where + " · ";
            int left = room - this.font.width(head);
            text = left >= this.font.width("…") + 12 ? head + this.fit(biome, left) : where;
         }

         g.text(this.font, this.fit(text, room), x0 + PAD, by + (Glass.TILE - 8) / 2, Ui.WHITE);
      }

      return null;
   }

   static String zoomText(double zoom) {
      double v = zoom >= 1.0 ? zoom : 1.0 / zoom;
      String n = v >= 10.0 || Math.abs(v - Math.round(v)) < 0.05 ? Long.toString(Math.round(v)) : String.format(Locale.ROOT, "%.1f", v);
      return zoom >= 1.0 ? n + ":1" : "1:" + n;
   }

   private void barWord(Gfx g, int x, int y, int w, String text, int mouseX, int mouseY, Runnable action) {
      if (Glass.over(mouseX, mouseY, x, y, w, Glass.TILE)) {
         g.fill(x, y, x + w, y + Glass.TILE, Glass.TINT);
         g.outline(x, y, w, Glass.TILE, Glass.HOVER_EDGE);
      }

      g.text(this.font, text, x + 6, y + (Glass.TILE - 8) / 2, Ui.WHITE);
      this.hits.add(new Ui.Hit(x, y, x + w, y + Glass.TILE, action));
   }

   private String fit(String text, int w) {
      return this.font.width(text) <= w ? text : this.font.plainSubstrByWidth(text, w - this.font.width("…")) + "…";
   }

   private void drawCard(Gfx g, SeedSampler.Found f, int mouseX, int mouseY) {
      String name = SeedMapLayer.kindName(f.kind());
      int dist = (int)Math.round(Math.hypot(f.x(), f.z()));
      String line2 = Ui.t(K + "card", f.x(), f.z(), Ui.count(dist));
      int w = Math.max(this.font.width(name), this.font.width(line2)) + 12;
      int x = Math.min(this.width - w - 4, mouseX + 12);
      int y = Math.max(4, mouseY - 26);
      g.fill(x, y, x + w, y + 26, Glass.BAND);
      g.text(this.font, name, x + 6, y + 4, Ui.WHITE);
      g.text(this.font, line2, x + 6, y + 15, Ui.GREY);
   }

   private long biomeCell = Long.MIN_VALUE;
   private SeedCache biomeFrom;
   private String biomeName;

   private String biomeAt(SeedCache c, int bx, int bz) {
      if (c == null) {
         return null;
      }

      long cell = (long)(bx >> 2) << 32 | (bz >> 2) & 0xFFFFFFFFL;
      if (cell != this.biomeCell || c != this.biomeFrom) {
         this.biomeCell = cell;
         this.biomeFrom = c;
         String id = c.world().biomeId(c.world().biomeAt(bx, bz));
         this.biomeName = id == null ? null : SeedMapLayer.biomeName(id);
      }

      return this.biomeName;
   }

   private static final long TEXTURE_PIXELS = 32L << 20;
   private final List<Tex> retired = new ArrayList<>();
   private Set<Tex> used = new java.util.HashSet<>();
   private Set<Tex> usedBefore = new java.util.HashSet<>();
   private long texturePixels;
   private int budget;
   private long deadline;
   private boolean filled;
   private int filledParts;
   private int parts;
   private boolean gaps;
   private long askedAgain;

   private SeedSampler.Found drawTerrain(Gfx g, SeedCache c, int mouseX, int mouseY) {
      for (Tex id : this.retired) {
         this.sides.remove(id);
         id.close();
      }

      this.retired.clear();
      Set<Tex> spare = this.usedBefore;
      this.usedBefore = this.used;
      this.used = spare;
      this.used.clear();
      this.closeUps.frame();
      double regionPx = 512.0 * this.zoom;
      int n = regionPx < 40 ? 32 : regionPx < 80 ? 64 : 128;
      int samples = SeedMapLayer.samples(this.zoom, this.mc.getWindow().getGuiScale());
      boolean far = SeedMapLayer.far(samples);
      int[] sizes = SeedMapLayer.sheetSizes(samples);
      int finest = sizes[sizes.length - 1];
      int[] view = {
         (int)Math.floor(this.bx(0) / 512.0), (int)Math.floor(this.bz(0) / 512.0),
         (int)Math.floor(this.bx(this.width) / 512.0), (int)Math.floor(this.bz(this.height) / 512.0)
      };
      int s = SeedCache.SHEET;
      int[] sheetView = SeedMapLayer.sheets(new int[]{view[0], view[1], view[2], view[3], 0, 0});
      int rx0 = view[0] - 1;
      int rx1 = view[2] + 1;
      int rz0 = view[1] - 1;
      int rz1 = view[3] + 1;
      List<SeedCache.Job> want = new ArrayList<>();
      boolean icons = this.zoom >= 1.0 / 8.0 && this.anyShown();
      for (int rz = rz0; rz <= rz1; rz++) {
         for (int rx = rx0; rx <= rx1; rx++) {
            if (!far) {
               want.add(new SeedCache.Job(SeedCache.Type.BASE, rx, rz, Math.max(4, n / 8)));
               want.add(new SeedCache.Job(SeedCache.Type.BASE, rx, rz, n));
            }

            if (icons) {
               want.add(new SeedCache.Job(SeedCache.Type.QUICK, rx, rz, 0));
            }
         }
      }

      double fx = this.cx / 512.0;
      double fz = this.cz / 512.0;
      int coarse = Math.max(4, n / 8);
      want.sort(Comparator.<SeedCache.Job>comparingInt(j -> j.type() == SeedCache.Type.BASE && j.n() > coarse ? 1 : 0)
         .thenComparingDouble(j -> (j.rx() + 0.5 - fx) * (j.rx() + 0.5 - fx) + (j.rz() + 0.5 - fz) * (j.rz() + 0.5 - fz)));
      List<int[]> sheetOrder = CloseUpPlan.nearestFirst(sheetView, fx / s, fz / s);
      if (far) {
         List<SeedCache.Job> sheets = new ArrayList<>();
         for (int size : sizes) {
            for (int[] a : sheetOrder) {
               sheets.add(new SeedCache.Job(SeedCache.Type.SHEET, a[0], a[1], size));
            }
         }

         sheets.addAll(want);
         want = sheets;
      }

      boolean detail = !far && this.closeUpsOn(c);
      int[] chunkView = null;
      if (detail) {
         double halfW = this.width / 2.0 / this.zoom;
         double halfH = this.mapCy() / this.zoom;
         chunkView = CloseUpPlan.chunkView(this.cx, this.cz, halfW, halfH);
         c.view(chunkView);
         int workers = dev.chunkatlas.engine.Background.threads(6);
         for (int[] r : CloseUpPlan.nearestFirst(view, fx, fz)) {
            for (int k = 0; k < workers; k++) {
               want.add(new SeedCache.Job(SeedCache.Type.DETAIL, r[0], r[1], k, SeedSampler.NO_CAVE));
            }
         }
      }

      if (!want.equals(this.asked) || detail && !java.util.Arrays.equals(chunkView, this.lastView)) {
         c.want(want);
         this.asked = want;
         this.lastView = chunkView;
      }

      this.budget = SeedMapLayer.UPLOAD_PIXELS;
      this.deadline = System.nanoTime() + SeedMapLayer.FRAME_WORK;
      this.tourCover = new int[4];
      this.tourDrawn = 0;
      int parts = 0;
      int filledParts = 0;
      boolean unmade = false;
      if (far || this.gaps) {
         for (int[] a : sheetOrder) {
            Tex tex = null;
            int drawn = 0;
            for (int size : SeedMapLayer.SHEET_SIZES) {
               if (size <= finest) {
                  tex = this.texture(c, new SeedCache.Job(SeedCache.Type.SHEET, a[0], a[1], size), size * s, far);
                  if (tex != null) {
                     drawn = size;
                     break;
                  }
               }
            }

            boolean fine = drawn == finest;
            if (far) {
               int best = 0;
               for (int i = sizes.length - 1; i >= 0 && best == 0; i--) {
                  best = c.failed(new SeedCache.Job(SeedCache.Type.SHEET, a[0], a[1], sizes[i])) ? 0 : sizes[i];
               }

               parts++;
               filledParts += drawn == best || best == 0 ? 1 : 0;
               this.tourCover[0]++;
               this.tourCover[1] += tex != null ? 1 : 0;
               this.tourCover[2] += fine ? 1 : 0;
            }

            if (tex != null) {
               this.blit(g, tex, a[0] * s * 512.0, a[1] * s * 512.0, s * 512.0);
            }
         }
      }

      if (far) {
         this.gaps = true;
         for (SeedCache.Job k : this.closeUps.keptKeys()) {
            if (k.rx() >= view[0] && k.rx() <= view[2] && k.rz() >= view[1] && k.rz() <= view[3]) {
               this.closeUp(g, null, k);
            }
         }
      } else {
         boolean gaps = false;
         for (int rz = view[1]; rz <= view[3]; rz++) {
            for (int rx = view[0]; rx <= view[2]; rx++) {
               Tex tex = this.texture(c, new SeedCache.Job(SeedCache.Type.BIOMES, rx, rz, n), n, true);
               boolean fine = tex != null;
               boolean settled = fine;
               if (tex == null) {
                  tex = this.texture(c, new SeedCache.Job(SeedCache.Type.BIOMES, rx, rz, coarse), coarse, true);
                  settled = c.failed(new SeedCache.Job(SeedCache.Type.BASE, rx, rz, n))
                     && (tex != null || c.failed(new SeedCache.Job(SeedCache.Type.BASE, rx, rz, coarse)));
               }

               this.tourCover[0]++;
               this.tourCover[1] += tex != null ? 1 : 0;
               this.tourCover[2] += fine ? 1 : 0;
               if (tex != null) {
                  this.blit(g, tex, rx * 512.0, rz * 512.0, 512.0);
               } else {
                  gaps = true;
               }

               SeedCache.Job dk = new SeedCache.Job(SeedCache.Type.DETAIL, rx, rz, 0, SeedSampler.NO_CAVE);
               CloseUps.Pic d = this.closeUps.held(dk);
               boolean made = true;
               if (detail) {
                  SeedSampler.Terrain chunks = c.detail(rx, rz, SeedSampler.NO_CAVE);
                  this.closeUps.meet(c, dk);
                  if (chunks != null && this.closeUps.stale(dk, chunks, null) && this.budget > 0 && System.nanoTime() < this.deadline) {
                     CloseUps.Pic fresh = this.closeUps.take(dk, chunks, null);
                     if (fresh != null) {
                        d = fresh;
                        this.budget -= 512 * 512;
                     }
                  }

                  boolean all = c.madeAll(rx, rz, SeedSampler.NO_CAVE);
                  unmade |= !all;
                  made = all && chunks != null && !this.closeUps.stale(dk, chunks, null);
                  this.tourCover[3] += chunks != null && this.closeUps.stale(dk, chunks, null) ? 1 : 0;
               }

               this.closeUp(g, d, dk);
               parts++;
               filledParts += settled && made ? 1 : 0;
            }
         }

         this.gaps = gaps;
      }

      boolean idle = c.idle();
      this.parts = parts;
      this.filledParts = filledParts;
      this.filled = idle && filledParts == parts;
      long now = System.currentTimeMillis();
      if (idle && unmade && now - this.askedAgain > 500L) {
         this.askedAgain = now;
         this.asked = List.of();
         this.tourAskedAgain++;
      }

      SeedSampler.Found hover = null;
      if (icons) {
         int px = this.panelX();
         int ph = this.panelH();
         int size = SeedMapLayer.iconSize();
         int half = size / 2;
         for (int rz = rz0; rz <= rz1; rz++) {
            for (int rx = rx0; rx <= rx1; rx++) {
               List<SeedSampler.Found> found = c.structures(rx, rz);
               if (found == null) {
                  continue;
               }

               for (SeedSampler.Found f : found) {
                  if (!this.shown(f.kind())) {
                     continue;
                  }

                  int x = (int)this.sx(f.x() + 0.5);
                  int y = (int)this.sy(f.z() + 0.5);
                  if (x < -half || x > this.width + half || y < -half || y > this.barTop() + half || Glass.over(x, y, px - 8, Glass.MARGIN - 8, this.panelW() + 16, ph + 16)) {
                     continue;
                  }

                  SeedMapLayer.icon(g, f.kind(), x - half, y - half, size);
                  if (Math.abs(mouseX - x) <= half && Math.abs(mouseY - y) <= half) {
                     hover = f;
                  }
               }
            }
         }
      }

      if (hover != null) {
         int x = (int)this.sx(hover.x() + 0.5);
         int y = (int)this.sy(hover.z() + 0.5);
         int e = SeedMapLayer.iconSize() / 2 + 2;
         g.fill(x - e, y - e, x + e, y - e + 1, Ui.WHITE);
         g.fill(x - e, y + e - 1, x + e, y + e, Ui.WHITE);
         g.fill(x - e, y - e, x - e + 1, y + e, Ui.WHITE);
         g.fill(x + e - 1, y - e, x + e, y + e, Ui.WHITE);
      }

      this.trim();
      return hover;
   }

   private void blit(Gfx g, Tex tex, double x, double z, double blocks) {
      int x0 = (int)Math.floor(this.sx(x));
      int z0 = (int)Math.floor(this.sy(z));
      int x1 = (int)Math.floor(this.sx(x + blocks));
      int z1 = (int)Math.floor(this.sy(z + blocks));
      int side = this.sides.getOrDefault(tex, 64);
      g.blit(tex, x0, z0, 0.0F, 0.0F, x1 - x0, z1 - z0, side, side, side, side);
      this.tourDrawn++;
   }

   private void closeUp(Gfx g, CloseUps.Pic d, SeedCache.Job key) {
      if (d != null || this.closeUps.kept(key) != null) {
         int x0 = (int)Math.floor(this.sx(key.rx() * 512.0));
         int z0 = (int)Math.floor(this.sy(key.rz() * 512.0));
         int x1 = (int)Math.floor(this.sx(key.rx() * 512.0 + 512.0));
         int z1 = (int)Math.floor(this.sy(key.rz() * 512.0 + 512.0));
         this.closeUps.draw(g, d, key, x0, z0, x1 - x0, z1 - z0);
         this.tourDrawn++;
      }
   }

   private void trim() {
      this.closeUps.trim();
      var it = this.textures.values().iterator();
      while (this.texturePixels > TEXTURE_PIXELS && it.hasNext()) {
         Tex t = it.next();
         if (this.used.contains(t) || this.usedBefore.contains(t)) {
            continue;
         }

         int side = this.sides.getOrDefault(t, 0);
         this.texturePixels -= (long)side * side;
         this.retired.add(t);
         it.remove();
      }
   }

   private int[] lastView;

   private boolean closeUpsOn(SeedCache c) {
      boolean features = Settings.seedFeatures();
      String made = CloseUpPlan.key(this.seed, this.dimension, features, 0, "", true, this.builds);
      if (!made.equals(this.madeKey)) {
         this.madeKey = made;
         c.dropDetails();
         this.asked = List.of();
      }

      String key = CloseUpPlan.key(this.seed, this.dimension, features, Settings.lookBits(), MapStyles.flat().write(), this.biomes.isEmpty(), this.builds);
      if (!key.equals(this.closeKey)) {
         this.closeKey = key;
         this.closeUps.drop();
         this.asked = List.of();
      }

      if (!this.biomes.isEmpty() || !CloseUpPlan.on(features, true, this.zoom, this.mc.getWindow().getGuiScale())) {
         return false;
      }

      SeedSampler w = c.world();
      return w.hasTerrain() && w.canMakeChunks();
   }

   private Tex texture(SeedCache c, SeedCache.Job key, int side, boolean make) {
      Tex have = this.textures.get(key);
      if (have != null) {
         this.used.add(have);
         return have;
      }

      if (!make || this.budget <= 0 || System.nanoTime() > this.deadline) {
         return null;
      }

      boolean sheet = key.type() == SeedCache.Type.SHEET;
      SeedSampler.Terrain t = sheet ? c.picture(key) : c.terrain(key.rx(), key.rz(), key.n());
      if (t != null && t.slim()) {
         c.again(key);
         if (!sheet) {
            c.again(new SeedCache.Job(SeedCache.Type.BASE, key.rx(), key.rz(), key.n()));
         }

         this.asked = List.of();
         return null;
      }

      if (t == null) {
         return null;
      }

      int[] argb = this.painted.remove(key);
      if (argb == null) {
         if (this.painting.add(key)) {
            int mine = this.paintRun;
            String in = this.dimension;
            SeedMapLayer.SHADING.execute(() -> {
               try {
                  int[] done = t.pixels(MapStyles.flat(), Settings.lookBits(), in);
                  if (mine == this.paintRun) {
                     this.painted.put(key, done);
                  }
               } finally {
                  this.painting.remove(key);
               }
            });
         }

         return null;
      }

      Tex image = Tex.create("Chunk Atlas seed preview", side, side);
      boolean dim = !this.biomes.isEmpty();
      int blocks = sheet ? SeedCache.SHEET * 512 : 512;
      for (int i = 0; i < Math.min(argb.length, side * side); i++) {
         int colour = argb[i];
         if (dim && !this.biomes.contains(t.biomeAt((i % side) * blocks / side, (i / side) * blocks / side))) {
            colour = dim(colour);
         }

         image.set(i % side, i / side, colour);
      }

      image.upload();
      Tex id = image;
      this.textures.put(key, id);
      this.sides.put(id, side);
      this.texturePixels += (long)side * side;
      this.budget -= side * side;
      this.used.add(id);
      return id;
   }

   private static int dim(int argb) {
      int a = Glass.DIMMER >>> 24;
      int r = (argb >> 16 & 0xFF) * (255 - a) / 255;
      int gr = (argb >> 8 & 0xFF) * (255 - a) / 255;
      int b = (argb & 0xFF) * (255 - a) / 255;
      return argb & 0xFF000000 | r << 16 | gr << 8 | b;
   }

   private final Map<SeedCache.Job, int[]> painted = new java.util.concurrent.ConcurrentHashMap<>();
   private final Set<SeedCache.Job> painting = java.util.concurrent.ConcurrentHashMap.newKeySet();
   private volatile int paintRun;

   private void releaseAll() {
      this.paintRun++;
      this.painted.clear();
      this.closeUps.close();
      this.closeKey = "";
      for (Tex id : this.textures.values()) {
         id.close();
      }

      for (Tex id : this.retired) {
         id.close();
      }

      this.retired.clear();

      this.textures.clear();
      this.sides.clear();
      this.texturePixels = 0L;
      this.used.clear();
      this.usedBefore.clear();
      this.filled = false;
   }

   @Override
   protected boolean onClick(double mouseX, double mouseY, int mouseButton, boolean doubleClick) {
      if (MapScreen.tourDeaf) {
         return true;
      }

      if (mouseButton == InputConstants.MOUSE_BUTTON_LEFT && this.recentMenu) {
         for (int n = this.hits.size() - 1; n >= 0; n--) {
            if (this.hits.get(n).has(mouseX, mouseY)) {
               this.hits.get(n).action().run();
               return true;
            }
         }
      }

      boolean inBox = Glass.over((int)mouseX, (int)mouseY, this.seedBox.getX(), this.seedBox.getY(), this.seedBox.getWidth(), this.seedBox.getHeight());
      this.recentMenu = inBox && !this.recent.isEmpty();
      if (super.onClick(mouseX, mouseY, mouseButton, doubleClick)) {
         return true;
      }

      if (mouseButton == InputConstants.MOUSE_BUTTON_LEFT) {
         for (int n = this.hits.size() - 1; n >= 0; n--) {
            if (this.hits.get(n).has(mouseX, mouseY)) {
               this.hits.get(n).action().run();
               return true;
            }
         }
      }

      if (this.dimensionMenu) {
         this.dimensionMenu = false;
         return true;
      }

      if (!this.overControls(mouseX, mouseY)) {
         this.dragging = true;
         this.lastX = mouseX;
         this.lastY = mouseY;
         return true;
      }

      return false;
   }

   @Override
   protected boolean onDrag(double mouseX, double mouseY, int mouseButton, double dx, double dy) {
      if (this.dragging) {
         this.cx -= (mouseX - this.lastX) / this.zoom;
         this.cz -= (mouseY - this.lastY) / this.zoom;
         this.lastX = mouseX;
         this.lastY = mouseY;
         this.anchorX = Double.NaN;
         return true;
      }

      return super.onDrag(mouseX, mouseY, mouseButton, dx, dy);
   }

   @Override
   protected boolean onRelease(double mouseX, double mouseY, int mouseButton) {
      this.dragging = false;
      return super.onRelease(mouseX, mouseY, mouseButton);
   }

   @Override
   protected boolean onScroll(double mouseX, double mouseY, double scrollX, double scrollY) {
      if (Glass.over((int)mouseX, (int)mouseY, this.panelX(), Glass.MARGIN, this.panelW(), this.panelH())) {
         int max = Math.max(0, this.listNeeded() - this.listH());
         this.listScroll = Math.max(0, Math.min(max, this.listScroll - (int)Math.round(scrollY * 16.0)));
         return true;
      }

      if (mouseY >= this.barTop()) {
         return true;
      }

      this.zoomBy(Math.pow(2.0, Math.max(-4.0, Math.min(4.0, scrollY)) * 0.5), mouseX, mouseY);
      return true;
   }

   @Override
   protected boolean onKey(int keyCode, int scanCode, int modifiers) {
      if (MapScreen.tourDeaf) {
         return true;
      }

      if (Keys.confirm(keyCode) && this.getFocused() == this.seedBox) {
         this.recentMenu = false;
         this.remember();
         this.rebuild();
         return true;
      }

      return super.onKey(keyCode, scanCode, modifiers);
   }

   public boolean tourIdle() {
      return this.cache != null && this.filled && !this.building && this.zoom == this.zoomTarget;
   }

   public void tourZoom(double pixelsPerBlock) {
      this.zoomTarget = pixelsPerBlock;
   }

   public int tourCloseUps() {
      return this.closeUps.heldCount() + this.closeUps.keptCount();
   }

   private double tourPan;
   private int[] tourCover = new int[4];
   private int tourDrawn;
   private int tourAskedAgain;

   public void tourPan(double pixelsPerSecond) {
      this.tourPan = pixelsPerSecond;
   }

   public void tourDrag(double dx, double dy) {
      this.cx -= dx / this.zoom;
      this.cz -= dy / this.zoom;
      this.anchorX = Double.NaN;
   }

   public void tourScroll(double notches) {
      this.onScroll((Glass.MARGIN + this.panelX()) / 2.0, this.mapCy(), 0.0, notches);
   }

   public void tourSeed(String text) {
      this.seedBox.setValue(text);
      this.remember();
      this.rebuild();
   }

   public int[] tourCover() {
      return this.tourCover.clone();
   }

   public double[] tourCentre() {
      return new double[]{this.cx, this.cz};
   }

   public void tourCentre(double x, double z) {
      this.cx = x;
      this.cz = z;
   }

   public double tourZoomNow() {
      return this.zoom;
   }

   public String tourHeld() {
      return this.textures.size() + " pictures (" + (this.texturePixels >> 20) + " Glass.MARGIN pixels), " + this.tourDrawn + " drawn, filled " + this.filledParts + " of " + this.parts
         + ", asked again " + this.tourAskedAgain + ", fine " + this.tourCover[2] + ", " + this.tourCloseUps() + " close-ups, building " + this.building + ", seed " + this.seed + ", centre " + Math.round(this.cx) + ", " + Math.round(this.cz)
         + ", failures " + (this.cache == null ? "-" : this.cache.tourFailures());
   }

   public SeedCache tourCache() {
      return this.cache;
   }

   private void close(boolean keepSeed) {
      if (keepSeed) {
         this.remember();
         OptionalLong typed = WorldOptions.parseSeed(this.seedBox.getValue());
         this.parent.getUiState().setSeed(typed.isPresent() ? Long.toString(typed.getAsLong()) : Long.toString(this.seed));
      } else {
         this.parent.getUiState().setSeed(this.startSeed);
      }

      SeedCache old = this.cache;
      this.cache = null;
      if (old != null) {
         old.close();
      }

      this.releaseAll();
      Game.open(this.mc, this.parent);
   }

   private void use() {
      this.close(true);
   }

   private void cancel() {
      this.close(false);
   }

   @Override
   public void onClose() {
      this.cancel();
   }
}
