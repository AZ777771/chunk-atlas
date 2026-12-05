package dev.chunkatlas.gui;

import dev.chunkatlas.UiThemes;
import dev.chunkatlas.engine.Background;
import dev.chunkatlas.engine.Clamp;
import com.mojang.blaze3d.platform.InputConstants;
import dev.chunkatlas.ChunkAtlas;
import dev.chunkatlas.InGame;
import dev.chunkatlas.ProfileStore;
import dev.chunkatlas.ServerLink;
import dev.chunkatlas.ServerSeed;
import dev.chunkatlas.MapStyles;
import dev.chunkatlas.Settings;
import dev.chunkatlas.engine.ChunkEdits;
import dev.chunkatlas.engine.InfoLines;
import dev.chunkatlas.engine.Profiles;
import dev.chunkatlas.engine.RadarRules;
import dev.chunkatlas.engine.RecentSeeds;
import dev.chunkatlas.engine.SeedMapSettings;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.engine.TaskBook;
import dev.chunkatlas.minimap.Config;
import dev.chunkatlas.minimap.Minimap;
import dev.chunkatlas.minimap.gui.PositionScreen;
import dev.chunkatlas.minimap.gui.WaypointsScreen;
import dev.chunkatlas.minimap.hud.MinimapHud;
import dev.chunkatlas.minimap.waypoint.Waypoints;
import dev.chunkatlas.port.AtlasScreen;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Input;
import dev.chunkatlas.port.Keys;
import dev.chunkatlas.port.Texts;
import dev.chunkatlas.theme.Edge;
import dev.chunkatlas.theme.Choice;
import dev.chunkatlas.theme.Drawn;
import dev.chunkatlas.theme.ThemeFiles;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

public final class SettingsScreen extends AtlasScreen {
   public static final int GENERAL = 0;
   public static final int LOOK = 1;
   public static final int MAP = 2;
   public static final int MINIMAP = 3;
   public static final int WAYPOINTS = 4;
   public static final int SEED = 5;
   public static final int EDITOR = 6;
   public static final int BACKUPS = 7;
   public static final int KEYS = 8;
   private static final String[] TABS = {"general", "look", "map", "minimap", "waypoints", "seed", "editor", "backups", "keys"};
   public static final int TAB_COUNT = TABS.length;
   private static final int[] CACHE_MB = {128, 256, 384, 512, 768, 1024, 2048, Settings.NO_LIMIT};
   private static final int[] WORKERS = {0, 1, 2, 3, 4, 6, 8, 12, 16};
   private static final int[] ROOFS = {1, 3, 5, 7, 9};
   private static final int[] OPACITIES = {20, 40, 60, 80, 100};
   private static final int[] OLDER_DAYS = {7, 30, 90};
   private static final String[] FADES = {"off", "1s", "5s", "15s", "30s", "1m", "5m", "never"};
   private static final int PANEL_W = 400;
   private static final int PANEL_H = 262;
   private static final int SIDE_W = 354;
   private static final int SIDE_MAP = 200;
   private static final int CARD_W = 136;
   private static final int CARD_GAP = 8;
   private static final int TABS_W = 78;
   private static final int HEADER_H = 26;
   private static final int FOOTER_H = 30;
   private static final int STACK_H = 22;
   private static final int ROW = 18;
   private static final int HEAD = 18;
   private static final int SLIDER_W = 90;
   private static final int SEARCH_W = 108;
   private static final int CROSS = 20;
   private static final int PROFILE_BOX_W = 104;
   private static final long DAY_MS = 86400000L;

   private final Minecraft mc = Minecraft.getInstance();
   private final Screen parent;
   final MapScreen map;
   private LookTab look;
   final List<Ui.Hit> hits = new ArrayList<>();
   private final List<Ui.Hit> menuHits = new ArrayList<>();
   private final List<Ui.Hit> confirmHits = new ArrayList<>();
   private final List<SettingsScreen.Slider> sliders = new ArrayList<>();
   private final int[] scroll = new int[TABS.length + 1];
   private final int[] contentH = new int[TABS.length + 1];
   private int tab;
   private Object listening;
   private SettingsScreen.Slider dragging;
   private boolean scrollDrag;
   private List<Ui.Item> menu;
   private List<Ui.Item> menuScrolled;
   private int menuFirst;
   private boolean menuLast;
   private int menuX;
   private int menuY;
   private EditBox seedBox;
   private EditBox teleportBox;
   private EditBox filterBox;
   private Suggest suggest;
   private EditBox searchBox;
   private EditBox profileBox;
   private boolean naming;
   ColourPicker picker;
   private BlockCard blocks;
   private SettingsScreen.Confirm confirm;
   private int older = 1;

   private List<SettingsScreen.Found> index;
   private List<SettingsScreen.Found> collect;
   private String query = "";
   private String[] terms = new String[0];
   private final int[] counts = new int[TABS.length];
   private int matches;
   private final int[] resultAt = new int[TABS.length];
   private int running;

   Gfx g;
   int mouseX;
   int mouseY;
   float partial;
   boolean covered;
   String tip;
   private String hint;
   int y;
   boolean first;
   private int px;
   private int py;
   private int pw;
   private int ph;
   int cx0;
   int cx1;
   int cy0;
   int cy1;

   public SettingsScreen(Screen parent) {
      this(parent, parent instanceof MapScreen ? MAP : GENERAL);
   }

   public SettingsScreen(Screen parent, int tab) {
      super(Component.translatable("chunkatlas.settings.title"));
      this.parent = parent;
      this.map = parent instanceof MapScreen m ? m : null;
      this.tab = Clamp.clamp(tab, 0, TABS.length - 1);
      if (this.hidden(this.tab)) {
         this.tab = 0;
      }
   }

   private boolean hidden(int i) {
      if (i != SEED || dev.chunkatlas.port.Seeds.available()) {
         return false;
      }

      net.minecraft.client.Minecraft now = net.minecraft.client.Minecraft.getInstance();
      return now.level == null || now.getSingleplayerServer() != null;
   }

   @Override
   protected void init() {
      Minimap.HUD.hideForScreen(true);
      ProfileStore.reload();
      this.recent = RecentSeeds.load(ChunkAtlas.home());
      Long seed = this.onServer() ? ServerSeed.get() : null;
      String typed = this.seedBox == null ? (seed == null ? "" : Long.toString(seed)) : this.seedBox.getValue();
      this.seedBox = new TextBox(this.font, 0, 0, 90, 16, Component.translatable("chunkatlas.settings.server_seed"));
      this.seedBox.setMaxLength(24);
      this.seedBox.setValue(typed);
      this.seedBox.setResponder(s -> this.seedTyped = true);
      this.seedBox.visible = false;
      this.addWidget(this.seedBox);
      String command = this.teleportBox == null ? Config.get().teleportCommand : this.teleportBox.getValue();
      this.teleportBox = new TextBox(this.font, 0, 0, 150, 16, Component.translatable("chunkatlas_minimap.settings.teleport_command"));
      this.teleportBox.setMaxLength(160);
      this.teleportBox.setValue(command);
      this.teleportBox.setResponder(text -> {
         if (this.resettingAll) {
            return;
         }

         Config.get().teleportCommand = text;
         Config.get().save();
      });
      this.teleportBox.visible = false;
      this.addWidget(this.teleportBox);
      this.suggest = new Suggest(this.font);
      String entry = this.filterBox == null ? "" : this.filterBox.getValue();
      this.filterBox = new TextBox(this.font, 0, 0, 90, 16, Component.translatable("chunkatlas_minimap.settings.radar_filter_add"));
      this.filterBox.setMaxLength(80);
      this.filterBox.setValue(entry);
      this.filterBox.setResponder(t -> {
         if (this.filterBox.isFocused()) {
            this.suggest.edit(this.filterBox, Suggest.entities());
         }
      });
      this.filterBox.visible = false;
      this.addWidget(this.filterBox);
      String named = this.profileBox == null ? "" : this.profileBox.getValue();
      this.profileBox = new TextBox(this.font, 0, 0, PROFILE_BOX_W, 16, Component.translatable("chunkatlas.settings.profile"));
      this.profileBox.setMaxLength(Profiles.NAME_MAX * 2);
      this.profileBox.setResponder(t -> {
         if (t.codePointCount(0, t.length()) > Profiles.NAME_MAX) {
            this.profileBox.setValue(t.substring(0, t.offsetByCodePoints(0, Profiles.NAME_MAX)));
         }
      });
      this.profileBox.setHint(Component.translatable("chunkatlas.settings.profile.hint"));
      this.profileBox.setValue(named);
      this.profileBox.visible = false;
      this.addWidget(this.profileBox);
      String search = this.searchBox == null ? "" : this.searchBox.getValue();
      this.searchBox = new TextBox(this.font, 0, 0, SEARCH_W, 16, Component.translatable("chunkatlas.settings.search"));
      this.searchBox.setMaxLength(40);
      this.searchBox.setHint(Texts.searchHint(Component.translatable("chunkatlas.settings.search")));
      this.searchBox.setValue(search);
      this.searchBox.setResponder(s -> this.scroll[TABS.length] = 0);
      this.addWidget(this.searchBox);
      if (this.blocks != null) {
         this.blocks.free();
      }

      this.blocks = new BlockCard(this.font);
      this.addWidget(this.blocks.box());
      this.picker = new ColourPicker(this.font);
      this.addWidget(this.picker.box());
      boolean begun = this.look != null;
      this.look = begun ? this.look : new LookTab(this, this.font);
      this.addWidget(this.look.init());
      if (!begun && this.tab == LOOK) {
         this.look.open();
      }
   }

   private boolean onServer() {
      return this.mc.level != null && this.mc.getSingleplayerServer() == null;
   }

   private boolean seedTyped;
   private List<String> recent = List.of();

   static String tabName(int i) {
      return TABS[i];
   }

   void tourTab(int i) {
      this.show(i);
   }

   void tourPage(int n) {
      this.scroll[this.slot()] = n * (this.cy1 - this.cy0 - 20);
   }

   LookTab tourLook() {
      return this.look;
   }

   boolean tourDrawn() {
      return this.contentH[this.slot()] > 0;
   }

   void tourSlide(String row, double k, boolean twice) {
      int[] at = this.look.tourSpot(row);
      if (at == null) {
         org.slf4j.LoggerFactory.getLogger("Chunk Atlas").warn("tour: no row {}", row);
         return;
      }

      double x = at[0] + k * (at[1] - at[0]);
      this.tourClick(x, at[2], false);
      if (twice) {
         this.tourLetGo();
         this.tourClick(x, at[2], true);
         this.tourLetGo();
      }
   }

   private void tourClick(double x, double y, boolean twice) {
      boolean deaf = MapScreen.tourDeaf;
      MapScreen.tourDeaf = false;
      this.onClick(x, y, InputConstants.MOUSE_BUTTON_LEFT, twice);
      MapScreen.tourDeaf = deaf;
   }

   void tourLetGo() {
      this.onRelease(0.0, 0.0, InputConstants.MOUSE_BUTTON_LEFT);
   }

   void tourChip(String row) {
      int[] at = this.look.tourSpot(row);
      if (at != null) {
         this.tourClick(this.cx1 - 4, at[2], false);
         this.tourLetGo();
      }
   }

   void tourScrollToEnd() {
      this.scroll[this.slot()] = Integer.MAX_VALUE / 2;
   }

   void tourScroll(int pixels) {
      this.scroll[this.slot()] = pixels;
   }

   void tourOpenChoice() {
      for (Ui.Hit h : new ArrayList<>(this.hits)) {
         if (h.x1() == this.cx1 && h.y0() > this.cy0 && h.y1() - h.y0() >= 16) {
            h.action().run();
            if (this.menu != null) {
               return;
            }
         }
      }
   }

   void tourOpenColour() {
      Config c = Config.get();
      this.picker.open(c.frameRgb(), this.cx1 - 40, this.cy0 + 40, 40, 18, this.width, this.height, rgb -> {
      });
   }

   int[] tourFirstControl() {
      for (Ui.Hit h : this.hits) {
         if (h.x0() >= this.cx0 - 4 && h.y0() > this.cy0 && h.x1() <= this.cx1 + 6) {
            return new int[]{h.x1() - 6, (h.y0() + h.y1()) / 2};
         }
      }

      return null;
   }

   void tourSearch(String text) {
      this.searchBox.setValue(text);
   }

   void tourConfirm(boolean olderOnes) {
      this.show(BACKUPS);
      List<ChunkEdits.Backup> all = DiskFacts.backups();
      if (all != null && !all.isEmpty()) {
         if (olderOnes) {
            this.askOlder(all, OLDER_DAYS[this.older]);
         } else {
            this.askOne(all.get(0));
         }
      }
   }

   void tourResetAll(boolean yes) {
      if (!yes) {
         this.askResetAll();
      } else if (this.confirm != null) {
         SettingsScreen.Confirm c = this.confirm;
         this.confirm = null;
         c.action().run();
      }
   }

   static int tourDiffering() {
      int n = Settings.stored();
      Map<String, String> fresh = new Config().options();
      for (Map.Entry<String, String> e : Config.get().options().entrySet()) {
         if (!e.getValue().equals(fresh.get(e.getKey()))) {
            n++;
         }
      }

      return n;
   }

   void tourListen(MapKey key) {
      this.show(KEYS);
      this.listening = key;
   }

   private void show(int i) {
      this.look.close();
      this.tab = this.hidden(i) ? 0 : Clamp.clamp(i, 0, TABS.length - 1);
      if (this.tab == LOOK) {
         this.look.open();
      }

      this.listening = null;
      this.menu = null;
      this.confirm = null;
      this.naming = false;
      this.picker.close();
      this.blocks.close();
      this.suggest.close();
      this.setFocused(null);
   }

   @Override
   public void tick() {
      if (this.tab == LOOK && this.map != null) {
         this.map.tick();
      }
   }

   @Override
   public void onClose() {
      Game.open(this.mc, this.parent);
   }

   @Override
   public void removed() {
      this.look.close();
      this.blocks.free();
      Minimap.HUD.hideForScreen(false);
      Config.get().save();
      if (this.seedTyped && this.onServer()) {
         this.seedTyped = false;
         ServerSeed.set(SeedMapSettings.parseSeed(this.seedBox.getValue()), this.seedBox.getValue());
         if (this.map != null) {
            this.map.seedLayer().seedTyped();
         }
      }
   }

   @Override
   public boolean isPauseScreen() {
      return Ui.pausesWithMap();
   }

   @Override
   protected void drawBackground(Gfx g, int mouseX, int mouseY, float partial) {
      if (this.map == null) {
         super.drawBackground(g, mouseX, mouseY, partial);
      }
   }

   void changed() {
      if (this.map != null) {
         this.map.settingsChanged();
      }
   }

   private void saved(Runnable change) {
      change.run();
      Config.get().save();
      this.changed();
   }

   private boolean colourUnsaved;

   private void savedColour(Runnable change) {
      change.run();
      this.changed();
      if (this.picker.dragging()) {
         this.colourUnsaved = true;
      } else {
         Config.get().save();
      }
   }

   private void buildIndex() {
      this.index = new ArrayList<>();
      this.collect = this.index;
      int was = this.running;
      try {
         for (int t = 0; t < TABS.length; t++) {
            if (!this.hidden(t)) {
               this.running = t;
               this.runTab(t);
            }
         }
      } finally {
         this.running = was;
         this.collect = null;
      }
   }

   private void readQuery() {
      String q = this.searchBox.getValue().trim().toLowerCase(Locale.ROOT);
      if (q.equals(this.query) && this.index != null) {
         return;
      }

      this.query = q;
      this.terms = q.isEmpty() ? new String[0] : q.split("\\s+");
      if (this.index == null) {
         this.buildIndex();
      }

      Arrays.fill(this.counts, 0);
      this.matches = 0;
      if (!q.isEmpty()) {
         for (SettingsScreen.Found f : this.index) {
            if (this.matches(f.label())) {
               this.counts[f.tab()]++;
               this.matches++;
            }
         }
      }
   }

   boolean searching() {
      return !this.query.isEmpty();
   }

   boolean indexing() {
      return this.collect != null || this.searching();
   }

   void rowsChanged() {
      this.index = null;
   }

   private boolean matches(String label) {
      String lower = label.toLowerCase(Locale.ROOT);
      for (String t : this.terms) {
         if (!lower.contains(t)) {
            return false;
         }
      }

      return true;
   }

   private boolean[] hot(String label) {
      boolean[] hot = new boolean[label.length()];
      String lower = label.toLowerCase(Locale.ROOT);
      if (lower.length() != label.length()) {
         return hot;
      }

      for (String t : this.terms) {
         for (int at = lower.indexOf(t); at >= 0 && !t.isEmpty(); at = lower.indexOf(t, at + 1)) {
            for (int i = at; i < at + t.length(); i++) {
               hot[i] = true;
            }
         }
      }

      return hot;
   }

   boolean gate(String label) {
      if (this.collect != null) {
         this.collect.add(new SettingsScreen.Found(this.running, label));
         return false;
      }

      if (this.searching()) {
         if (!this.matches(label)) {
            return false;
         }

         if (this.resultAt[this.running] < 0) {
            this.resultAt[this.running] = this.y + this.scroll[this.slot()] - this.cy0;
         }
      }

      return true;
   }

   private int slot() {
      return this.searching() ? TABS.length : this.tab;
   }

   private void runTab(int t) {
      switch (t) {
         case GENERAL -> this.generalTab();
         case LOOK -> this.look.rows();
         case MAP -> this.mapTab();
         case MINIMAP -> this.minimapTab();
         case WAYPOINTS -> this.waypointsTab();
         case SEED -> this.seedTab();
         case EDITOR -> this.editorTab();
         case BACKUPS -> this.backupsTab();
         default -> this.keysTab();
      }
   }

   @Override
   protected void draw(Gfx g, int mouseX, int mouseY, float partial) {
      if (this.map != null) {
         this.map.drawUnder(g, partial);
         g.layer();
      }

      this.g = g;
      this.mouseX = mouseX;
      this.mouseY = mouseY;
      this.partial = partial;
      this.covered = this.menu != null || this.confirm != null || this.picker.isOpen() || this.blocks.isOpen();
      this.tip = null;
      this.hits.clear();
      this.sliders.clear();
      this.seedBox.visible = false;
      this.teleportBox.visible = false;
      this.filterBox.visible = false;
      this.profileBox.visible = false;
      this.look.begin();
      this.readQuery();
      boolean card = this.tab == MINIMAP && !this.searching() && this.width >= 300;
      int group = Math.min(this.width - 2 * Glass.MARGIN - 8, PANEL_W + (card ? CARD_GAP + CARD_W : 0));
      this.pw = card ? group - CARD_GAP - CARD_W : group;
      this.ph = Math.min(this.height - 2 * Glass.MARGIN - 8, PANEL_H);
      this.px = (this.width - group) / 2;
      this.py = (this.height - this.ph) / 2;
      boolean side = this.tab == LOOK && this.map != null;
      if (side) {
         this.pw = Math.min(this.width - 2 * Glass.MARGIN, Math.max(SIDE_W, Math.min(PANEL_W, this.width - SIDE_MAP)));
         this.ph = this.height - 2 * Glass.MARGIN;
         this.px = this.width - Glass.MARGIN - this.pw;
         this.py = Glass.MARGIN;
      }

      this.cx0 = this.px + TABS_W + 10;
      this.cx1 = this.px + this.pw - 14;
      this.cy0 = this.py + HEADER_H;
      this.cy1 = this.py + this.ph - FOOTER_H - (this.stacked() ? STACK_H : 0);
      if (!side) {
         UiPieces.BEHIND_SETTINGS.draw(g, 0, 0, this.width, this.height);
      }

      Glass.card(g, this.px, this.py, this.pw, this.ph);
      Glass.parts(g, this.px, this.py, this.pw, this.ph, this.cy0 - 1, this.cy1);
      Glass.title(g, this.font, Ui.t("chunkatlas.settings.open"), this.px, this.pw, this.px + 8, this.searchX() - 4, this.py + 9);
      if (Glass.TITLE_CROSS != 0) {
         int x = this.px + this.pw - CROSS;
         boolean over = !this.covered && Glass.over(mouseX, mouseY, x, this.py + 4, CROSS - 4, 18);
         g.text(this.font, "✕", x + 3, this.py + 9, over ? Ui.WHITE : Glass.SOFT);
         this.hits.add(new Ui.Hit(x, this.py + 4, x + CROSS - 4, this.py + 22, this::onClose));
      }

      this.drawTabs();
      if (this.tab == LOOK && !this.searching()) {
         this.cy0 = this.look.top(this.cy0);
      }

      this.drawContent();
      this.drawSearch();
      this.drawFooter();
      if (card) {
         this.drawPreview(this.px + this.pw + CARD_GAP, this.py, CARD_W, this.ph);
      }

      if (this.menu != null) {
         this.menuHits.clear();
         int mw = Glass.menuWidth(this.font, this.menu);
         int mh = Glass.menuHeight(this.menu);
         int mx = Math.max(0, Math.min(this.width - mw, this.menuX));
         int my = this.menuY + mh > this.height ? Math.max(0, this.menuY - mh - 18) : this.menuY;
         g.layer();
         if (this.menu != this.menuScrolled) {
            this.menuScrolled = this.menu;
            this.menuFirst = 0;
         }

         if (mh <= this.height) {
            Glass.menu(g, this.font, this.menuHits, this.menu, mx, my, mouseX, mouseY);
         } else {
            int shown = Glass.menuPart(g, this.font, this.menuHits, this.menu, this.menuFirst, Math.max(0, mx - 6), 0, this.height, mouseX, mouseY);
            this.menuLast = shown == this.menu.size() - this.menuFirst;
         }
      } else if (this.confirm != null) {
         this.drawConfirm();
      } else if (this.tip != null) {
         g.tooltip(this.font, Component.literal(this.tip), mouseX, mouseY);
      }

      this.picker.draw(g, mouseX, mouseY, partial);
      this.blocks.draw(g, mouseX, mouseY, partial);
      super.draw(g, mouseX, mouseY, partial);
      this.suggest.draw(g, this.width, this.height, mouseX, mouseY);
      this.g = null;
   }

   private int searchX() {
      return this.px + this.pw - 8 - (Glass.TITLE_CENTRED != 0 ? 0 : 18) - SEARCH_W - (Glass.TITLE_CROSS != 0 ? CROSS - 8 : 0);
   }

   private void drawSearch() {
      int bx = this.searchX();
      this.searchBox.setX(bx);
      this.searchBox.setY(this.py + 5);
      this.searchBox.setWidth(SEARCH_W);
      this.searchBox.visible = true;
      this.g.widget(this.searchBox, this.covered ? -100 : this.mouseX, this.mouseY, this.partial);
      if (this.searchBox.getValue().isEmpty()) {
         return;
      }

      int cx = bx + SEARCH_W + (Glass.TITLE_CENTRED != 0 ? -17 : 2);
      boolean over = !this.covered && Glass.over(this.mouseX, this.mouseY, cx, this.py + 5, 16, 16);
      Glass.icon(this.g, "close", cx, this.py + 5, Glass.ICON, Glass.tint(over ? Ui.WHITE : Glass.EDGE_SOFT));
      this.hits.add(new Ui.Hit(cx, this.py + 5, cx + 16, this.py + 21, this::clearSearch));
   }

   private void clearSearch() {
      this.searchBox.setValue("");
      this.setFocused(null);
   }

   private void drawTabs() {
      int x = this.px + 4;
      int w = TABS_W - 6;
      int ty = this.cy0 + 4;
      int shown = TABS.length - (this.hidden(SEED) ? 1 : 0);
      int th = Clamp.clamp((this.cy1 - this.cy0 - 6) / shown, 10, 18);
      boolean search = this.searching();
      for (int i = 0; i < TABS.length; i++) {
         if (this.hidden(i)) {
            continue;
         }

         boolean on = !search && i == this.tab;
         boolean none = search && this.counts[i] == 0;
         boolean hover = !this.covered && !none && Glass.over(this.mouseX, this.mouseY, x, ty, w, th);
         Drawn piece = on ? UiPieces.SIDE_TAB_CHOSEN : none ? UiPieces.SIDE_TAB_OFF : hover ? UiPieces.SIDE_TAB_HOVER : UiPieces.SIDE_TAB;
         piece.draw(this.g, x, ty, w, th - Glass.SIDE_TAB_GAP);
         if (on) {
            UiPieces.SIDE_TAB_LINE.draw(this.g, x, ty, 2, th);
         }

         this.g.text(this.font, Ui.t("chunkatlas.settings.tab." + TABS[i]), x + 8, ty + (th - Glass.SIDE_TAB_GAP - 8) / 2, piece.text, piece.shadow);
         if (search && !none) {
            String n = Integer.toString(this.counts[i]);
            this.g.text(this.font, n, x + w - 6 - this.font.width(n), ty + (th - 8) / 2, Glass.ACCENT);
         }

         if (!on && !none) {
            int n = i;
            this.hits.add(new Ui.Hit(x, ty, x + w, ty + th, () -> this.pickTab(n)));
         }

         ty += th;
      }

      this.g.fill(this.px + TABS_W, this.cy0 + 3, this.px + TABS_W + 1, this.cy1 - 3, Glass.RULE);
   }

   private void pickTab(int i) {
      if (this.searching()) {
         if (this.resultAt[i] >= 0) {
            this.scroll[TABS.length] = Math.max(0, this.resultAt[i] - 4);
         }
      } else {
         this.show(i);
      }
   }

   private void drawContent() {
      int viewH = this.cy1 - this.cy0;
      int slot = this.slot();
      this.scroll[slot] = Math.max(0, Math.min(this.scroll[slot], this.maxScroll()));
      this.y = this.cy0 + 4 - this.scroll[slot];
      this.first = true;
      this.g.scissor(this.px + TABS_W + 1, this.cy0, this.px + this.pw - 1, this.cy1);
      if (this.searching()) {
         Arrays.fill(this.resultAt, -1);
         for (int t = 0; t < TABS.length; t++) {
            if (!this.hidden(t)) {
               this.running = t;
               this.runTab(t);
            }
         }

         if (this.matches == 0) {
            String none = Ui.t("chunkatlas.settings.found.none");
            this.g.text(this.font, none, this.cx0, this.cy0 + 10, Glass.NOTE);
            this.y += 24;
         }
      } else {
         this.running = this.tab;
         this.runTab(this.tab);
      }

      this.g.unscissor();
      this.contentH[slot] = this.y + this.scroll[slot] - this.cy0 + 4;
      int max = this.maxScroll();
      if (max > 0) {
         int sx = this.px + this.pw - 7;
         int track = viewH - 4;
         int knob = Math.max(12, track * viewH / Math.max(1, this.contentH[slot]));
         int at = this.cy0 + 2 + (track - knob) * this.scroll[slot] / max;
         boolean hot = this.scrollDrag || !this.covered && this.overScrollBar(this.mouseX, this.mouseY);
         Glass.scrollbar(this.g, sx, this.cy0 + 2, track, at, knob, hot);
      }
   }

   private boolean overScrollBar(double x, double y) {
      return this.maxScroll() > 0 && x >= this.px + this.pw - 10 && x < this.px + this.pw && y >= this.cy0 && y < this.cy1;
   }

   private int maxScroll() {
      return Math.max(0, this.contentH[this.slot()] - (this.cy1 - this.cy0));
   }

   private boolean stacked() {
      String all = Ui.t("chunkatlas.settings.reset_all");
      if ((this.tab == BACKUPS || this.tab == LOOK) && !this.searching() || this.listening != null && !this.searching() || this.searching() && !this.matches(all)) {
         return false;
      }

      int dw = Math.max(70, this.font.width(Ui.t("gui.done")) + 24);
      int aw = this.font.width(all) + 16;
      int before = this.searching()
         ? 10 + this.font.width(Ui.t("chunkatlas.settings.found", Ui.count(this.matches))) + 10
         : 8 + this.font.width(Ui.t("chunkatlas.settings.reset_tab")) + 16 + 6;
      return before + aw + 6 + dw + 8 > this.pw;
   }

   private void drawFooter() {
      int by = this.cy1 + 5;
      String done = Ui.t("gui.done");
      int dw = Math.max(70, this.font.width(done) + 24);
      int mx = this.covered ? -100 : this.mouseX;
      Glass.button(this.g, this.font, this.hits, this.px + this.pw - 8 - dw, by, dw, Glass.BUTTON_H, done, ButtonKind.MAIN, mx, this.mouseY, this::onClose);
      if (this.searching()) {
         String found = Ui.t("chunkatlas.settings.found", Ui.count(this.matches));
         this.g.text(this.font, found, this.px + 10, by + 6, Glass.NOTE);
         String all = Ui.t("chunkatlas.settings.reset_all");
         if (this.matches(all)) {
            int aw = this.font.width(all) + 16;
            boolean stacked = this.stacked();
            Glass.button(this.g, this.font, this.hits, stacked ? this.px + 8 : this.px + 10 + this.font.width(found) + 10, stacked ? by + STACK_H : by, aw, Glass.BUTTON_H, all, ButtonKind.NORMAL, mx, this.mouseY, this::askResetAll);
         }

         return;
      }

      if (this.tab == BACKUPS) {
         return;
      }

      if (this.tab == LOOK) {
         this.look.footer(this.cx0, by);
         return;
      }

      String reset = Ui.t("chunkatlas.settings.reset_tab");
      int rw = this.font.width(reset) + 16;
      Glass.button(this.g, this.font, this.hits, this.px + 8, by, rw, Glass.BUTTON_H, reset, ButtonKind.NORMAL, mx, this.mouseY, this::resetTab);
      if (this.listening == null) {
         String all = Ui.t("chunkatlas.settings.reset_all");
         int aw = this.font.width(all) + 16;
         boolean stacked = this.stacked();
         Glass.button(this.g, this.font, this.hits, stacked ? this.px + 8 : this.px + 8 + rw + 6, stacked ? by + STACK_H : by, aw, Glass.BUTTON_H, all, ButtonKind.NORMAL, mx, this.mouseY, this::askResetAll);
      } else {
         String hint = Ui.t("chunkatlas.settings.keys.hint");
         int room = this.pw - 16 - rw - dw - 16;
         this.g.text(this.font, this.font.plainSubstrByWidth(hint, Math.max(0, room)), this.px + 8 + rw + 8 + (room - Math.min(room, this.font.width(hint))) / 2, by + 6, Glass.NOTE);
      }
   }

   private void drawPreview(int x, int y, int w, int maxH) {
      Config c = Config.get();
      MinimapHud.Layout size = Minimap.HUD.layout(this.width, this.height, c);
      int bar = size.bar();
      maxH -= bar;
      int box = Math.max(32, Math.min(size.box(), Math.min(w - 16, maxH - 20 - size.infoHeight() - 10)));
      int infoH = Minimap.HUD.infoHeightFor(c, box);
      box = Math.max(32, Math.min(box, maxH - 20 - infoH - 10));
      infoH = Minimap.HUD.infoHeightFor(c, box);
      int h = 20 + bar + box + infoH + 10;
      Glass.card(this.g, x, y, w, h);
      this.g.text(this.font, Ui.t("chunkatlas.settings.preview"), x + 8, y + 7, Glass.NOTE);
      MinimapHud.Layout at = new MinimapHud.Layout(x + (w - box) / 2, y + 20 + bar, box, infoH, false, bar);
      if (this.mc.player != null && this.mc.level != null) {
         Minimap.HUD.draw(this.g, this.mc, c, at, this.partial);
      } else {
         Minimap.HUD.drawSample(this.g, this.mc, c, at);
      }

      if (!c.enabled) {
         this.g.fill(at.x(), at.y(), at.x() + box, at.y() + box + infoH, Glass.COVER);
      }
   }

   private record Confirm(String title, String detail, String yes, Runnable action) {
   }

   void ask(String title, String detail, String yes, Runnable action) {
      this.confirm = new SettingsScreen.Confirm(title, detail, yes, action);
   }

   private void askOne(ChunkEdits.Backup b) {
      this.confirm = new SettingsScreen.Confirm(
         Ui.t("chunkatlas.settings.backups.confirm"),
         Ui.t("chunkatlas.settings.backups.confirm.detail", this.when(b.createdMillis()), this.what(b), Ui.size(b.bytes())),
         Ui.t("chunkatlas.settings.backups.delete"),
         () -> DiskFacts.deleteBackups(List.of(b), null)
      );
   }

   private void askOlder(List<ChunkEdits.Backup> all, int days) {
      List<ChunkEdits.Backup> old = this.olderThan(all, days);
      if (old.isEmpty()) {
         return;
      }

      long bytes = 0L;
      for (ChunkEdits.Backup b : old) {
         bytes += b.bytes();
      }

      this.confirm = new SettingsScreen.Confirm(
         Ui.plural("chunkatlas.settings.backups.confirm_older", old.size(), Ui.plural("chunkatlas.settings.backups.days", days)),
         Ui.t("chunkatlas.settings.backups.confirm_older.detail", Ui.size(bytes)),
         Ui.t("chunkatlas.settings.backups.delete"),
         () -> DiskFacts.deleteBackups(old, null)
      );
   }

   private void askClear(boolean thisWorld, long bytes) {
      Path world = this.map == null ? null : this.map.worldFolder();
      Path open = world;
      Runnable empty = this.map == null ? null : this.map::cacheCleared;
      this.confirm = new SettingsScreen.Confirm(
         Ui.t(thisWorld ? "chunkatlas.settings.cache_clear.world" : "chunkatlas.settings.cache_clear.all"),
         Ui.t("chunkatlas.settings.cache_clear.detail", Ui.size(Math.max(0L, bytes))),
         Ui.t("chunkatlas.settings.cache_clear"),
         () -> DiskFacts.clearCache(thisWorld ? world : null, open, empty, null)
      );
   }

   private void askExplored(String key, Runnable action) {
      String k = "chunkatlas.settings." + key;
      Game.open(this.mc, new ChoiceCard(this, Ui.t(k + ".title"), Ui.t(k + ".text"), Ui.t("gui.cancel"), null, Ui.t(k + ".button"), action));
   }

   private void askRemembered() {
      String k = "chunkatlas.settings.remember_forget";
      Background.start(() -> {
         int n = this.map.rememberedCount();
         this.mc.execute(() -> Game.open(this.mc, new ChoiceCard(this, Ui.t(k + ".title"), Ui.plural(k + ".text", n), Ui.t("gui.cancel"), null, Ui.t(k + ".button"), this.map::forgetRemembered)));
      });
   }

   private void drawConfirm() {
      Gfx g = this.g;
      g.layer();
      g.fill(0, 0, this.width, this.height, Glass.VEIL);
      SettingsScreen.Confirm c = this.confirm;
      String cancel = Ui.t("gui.cancel");
      int bw = Math.max(this.font.width(cancel), this.font.width(c.yes())) + 20;
      int w = Math.min(this.width - 16, Math.max(180, Math.max(this.font.width(c.title()), Math.max(this.font.width(c.detail()), bw * 2 + 8)) + 28));
      int h = 14 + 12 + 6 + 10 + 12 + 20 + 12;
      int x = (this.width - w) / 2;
      int y = (this.height - h) / 2;
      Glass.card(g, x, y, w, h, UiPieces.CARD_SOLID);
      g.text(this.font, this.font.plainSubstrByWidth(c.title(), w - 16), x + 8, y + 10, Ui.WHITE);
      g.text(this.font, this.font.plainSubstrByWidth(c.detail(), w - 16), x + 8, y + 10 + 12 + 6, Glass.LABEL);
      this.confirmHits.clear();
      int by = y + h - 12 - 20;
      Glass.button(g, this.font, this.confirmHits, x + w - 8 - bw, by, bw, Glass.BUTTON_H, c.yes(), ButtonKind.DANGER, this.mouseX, this.mouseY, () -> {
         this.confirm = null;
         c.action().run();
      });
      Glass.button(g, this.font, this.confirmHits, x + w - 8 - bw * 2 - 6, by, bw, Glass.BUTTON_H, cancel, ButtonKind.NORMAL, this.mouseX, this.mouseY, () -> this.confirm = null);
   }

   private static int row(int own) {
      return Math.max(own, Glass.SETTING_ROW);
   }

   private int controlW(int own) {
      return Math.max(own, Math.min(Glass.SETTING_W, (this.cx1 - this.cx0) * 2 / 5));
   }

   private static int buttonH() {
      return Math.max(Glass.ROW_BUTTON_H, Glass.SETTING_H);
   }

   void rowEnd(int h) {
      this.y += h;
      if (UiPieces.ROW_LINE.shows() && this.y > this.cy0 && this.y < this.cy1 + 2) {
         UiPieces.ROW_LINE.draw(this.g, this.px + TABS_W + 1, this.y - 1, this.pw - TABS_W - 1 - Glass.PANEL_EDGE_W, 2);
      }
   }

   boolean visible(int h) {
      return this.y + h > this.cy0 && this.y < this.cy1;
   }

   boolean hover(int h) {
      return !this.covered
         && this.mouseX >= this.cx0 - 4
         && this.mouseX < this.cx1 + 6
         && this.mouseY >= Math.max(this.y, this.cy0)
         && this.mouseY < Math.min(this.y + h, this.cy1);
   }

   void add(Ui.Hit hit) {
      int y0 = Math.max(hit.y0(), this.cy0);
      int y1 = Math.min(hit.y1(), this.cy1);
      if (y1 > y0) {
         this.hits.add(new Ui.Hit(hit.x0(), y0, hit.x1(), y1, hit.action()));
      }
   }

   void add(List<Ui.Hit> made) {
      for (Ui.Hit h : made) {
         this.add(h);
      }
   }

   void tip(String key, boolean hover) {
      if (hover && this.hint != null) {
         this.tip = this.hint;
      } else if (hover) {
         String k = key + ".tip";
         String t = I18n.get(k);
         if (!t.equals(k)) {
            this.tip = t;
         }
      }
   }

   private void name(String key, int h, boolean usable, int room) {
      this.label(Ui.t(key), h, usable, room);
   }

   void list(List<Ui.Item> items, int right, int top) {
      this.menu = items;
      this.menuX = right - Glass.menuWidth(this.font, items);
      this.menuY = top;
   }

   void slider(int x, int w, int h, int steps, IntConsumer pick) {
      this.sliders.add(new SettingsScreen.Slider(x, Math.max(this.y, this.cy0), Math.min(this.y + h, this.cy1), w, steps, pick));
   }

   void label(String text, int h, boolean usable, int room) {
      int ty = this.y + (h - 8) / 2;
      int colour = usable ? Ui.WHITE : Glass.OFF;
      String shown = this.font.plainSubstrByWidth(text, Math.max(12, room));
      if (!this.searching()) {
         this.g.text(this.font, shown, this.cx0, ty, colour);
         return;
      }

      boolean[] hot = this.hot(text);
      int x = this.cx0;
      int i = 0;
      while (i < shown.length()) {
         boolean lit = i < hot.length && hot[i];
         int j = i;
         while (j < shown.length() && j < hot.length && hot[j] == lit) {
            j++;
         }

         String part = shown.substring(i, Math.max(j, i + 1));
         this.g.text(this.font, part, x, ty, lit ? Glass.ACCENT : colour);
         x += this.font.width(part);
         i += part.length();
      }

      String where = Ui.t("chunkatlas.settings.tab." + TABS[this.running]);
      if (shown.length() == text.length() && x + 8 + this.font.width(where) <= this.cx0 + room) {
         this.g.text(this.font, where, x + 8, ty, Glass.NOTE, false);
      }
   }

   private void heading(String key) {
      if (this.indexing()) {
         return;
      }

      if (!this.first) {
         this.y += 6;
      }

      this.first = false;
      if (this.visible(HEAD)) {
         this.g.text(this.font, Ui.t(key), this.cx0, this.y + 5, Glass.NOTE);
      }

      this.y += HEAD;
   }

   private void check(String key, boolean on, Runnable action) {
      if (!this.gate(Ui.t(key))) {
         return;
      }

      int h = row(ROW);
      boolean usable = action != null;
      if (this.visible(h)) {
         boolean hover = this.hover(h);
         if (hover && usable) {
            this.g.fill(this.cx0 - 4, Math.max(this.y, this.cy0), this.cx1 + 6, Math.min(this.y + h, this.cy1), Glass.ROW_LIT);
         }

         int w = Glass.CHECK_WORDS != 0 ? Math.min(Glass.ROW_CHECK_W, this.controlW(30)) : Glass.ROW_CHECK_W;
         this.name(key, h, usable, this.cx1 - 6 - w - this.cx0);
         Glass.rowCheck(this.g, this.cx1 - w, this.y + (h - Glass.ROW_CHECK_H) / 2, w, on, usable);
         if (usable) {
            this.add(new Ui.Hit(this.cx0 - 4, this.y, this.cx1 + 6, this.y + h, action));
         }

         this.tip(key, hover);
      }

      this.rowEnd(h);
   }

   private void choice(String key, String[] labels, int chosen, boolean usable, IntConsumer pick) {
      if (!this.gate(Ui.t(key))) {
         return;
      }

      int h = row(Glass.segmentsHeight() + 2);
      if (this.visible(h)) {
         int sw = Glass.segmentsWidth(this.font, labels);
         int sx = this.cx1 - sw;
         int sy = this.y + (h - Glass.segmentsHeight()) / 2;
         boolean hover = this.hover(h);
         this.name(key, h, usable, sx - 6 - this.cx0);
         if (usable) {
            boolean[] use = new boolean[labels.length];
            Arrays.fill(use, true);
            List<Ui.Hit> made = new ArrayList<>();
            Glass.segments(this.g, this.font, made, sx, sy, labels, chosen, use, pick, this.mouseX, this.mouseY, this.covered || !this.hover(h));
            this.add(made);
         } else {
            UiPieces.SWITCH.draw(this.g, sx, sy, sw, Glass.segmentsHeight());
            int at = sx + Glass.INSET;
            for (int i = 0; i < labels.length; i++) {
               int w = this.font.width(labels[i]) + 14;
               if (i == chosen) {
                  UiPieces.SEGMENT_OFF.draw(this.g, at, sy + Glass.INSET, w, Glass.CONTROL_H);
                  UiPieces.UNDERLINE_OFF.draw(this.g, at, sy + Glass.INSET + Glass.CONTROL_H - 2, w, 2);
               } else {
                  UiPieces.SEGMENT_IDLE.draw(this.g, at, sy + Glass.INSET, w, Glass.CONTROL_H, Glass.FADED);
               }

               this.g.text(this.font, labels[i], at + 7, sy + Glass.INSET + 4, Glass.OFF, false);
               at += w + 2;
            }
         }

         this.tip(key, hover);
      }

      this.rowEnd(h);
   }

   private String[] words(String key, String... names) {
      String[] out = new String[names.length];
      for (int i = 0; i < names.length; i++) {
         out[i] = Ui.t(key + "." + names[i]);
      }

      return out;
   }

   private static <T extends Enum<T>> String[] enumWords(String key, T[] values) {
      String[] out = new String[values.length];
      for (int i = 0; i < values.length; i++) {
         out[i] = Ui.t(key + "." + values[i].name().toLowerCase(Locale.ROOT));
      }

      return out;
   }

   private void slider(String key, String value, int steps, int index, boolean usable, IntConsumer pick) {
      if (!this.gate(Ui.t(key))) {
         return;
      }

      int h = row(ROW + 2);
      if (this.visible(h)) {
         int sw = this.controlW(SLIDER_W);
         int tx = this.cx1 - sw;
         int ty = this.y + h / 2;
         boolean hover = this.hover(h);
         int vw = Glass.SLIDER_VALUE != 0 ? -8 : this.font.width(value);
         if (vw >= 0) {
            this.g.text(this.font, value, tx - 8 - vw, this.y + (h - 8) / 2, usable ? Glass.SOFT : Glass.OFF);
         }

         this.name(key, h, usable, tx - 14 - vw - this.cx0);
         Glass.stepSlider(this.g, tx, ty, sw, steps, Clamp.clamp(index, 0, steps - 1), usable);
         if (vw < 0) {
            this.g.text(this.font, value, tx + (sw - this.font.width(value)) / 2, this.y + (h - 8) / 2, usable ? Ui.WHITE : Glass.OFF, true);
         }

         if (usable) {
            this.sliders.add(new SettingsScreen.Slider(tx, Math.max(this.y, this.cy0), Math.min(this.y + h, this.cy1), sw, steps, pick));
         }

         this.tip(key, hover);
      }

      this.rowEnd(h);
   }

   private int dropBox(int right, String[] labels, int chosen, boolean usable, IntConsumer pick) {
      return this.dropBox(right, labels, chosen, labels[Clamp.clamp(chosen, 0, labels.length - 1)], usable, pick);
   }

   private int dropBox(int right, String[] labels, int chosen, String shown, boolean usable, IntConsumer pick) {
      return this.dropBox(right, labels, shown, usable, () -> {
         List<Ui.Item> items = new ArrayList<>();
         for (int i = 0; i < labels.length; i++) {
            int n = i;
            items.add(Ui.Item.radio(labels[i], i == chosen, () -> pick.accept(n)));
         }

         return items;
      });
   }

   private int dropBox(int right, String[] labels, String shown, boolean usable, java.util.function.Supplier<List<Ui.Item>> list) {
      int widest = this.font.width(shown);
      for (String l : labels) {
         widest = Math.max(widest, this.font.width(l));
      }

      int w = this.controlW(widest + 24);
      int bx = right - w;
      int bh = Math.max(Glass.CONTROL_H, Glass.SETTING_H);
      int h = row(ROW + 2);
      int by = this.y + (h - bh) / 2;
      boolean over = this.hover(h) && Glass.over(this.mouseX, this.mouseY, bx, by, w, bh);
      Drawn piece = Glass.drop(this.g, bx, by, w, bh, usable, over);
      boolean arrow = Glass.DROP_ARROW != 0;
      this.g.text(this.font, shown, arrow ? bx + 6 : bx + (w - this.font.width(shown)) / 2, by + (bh - 8) / 2, piece.text, piece.shadow);
      if (arrow) {
         int ax = bx + w - 11;
         int ay = by + (bh - 2) / 2;
         int c = usable ? Glass.ARROW : Glass.OFF;
         this.g.fill(ax, ay, ax + 5, ay + 1, c);
         this.g.fill(ax + 1, ay + 1, ax + 4, ay + 2, c);
         this.g.fill(ax + 2, ay + 2, ax + 3, ay + 3, c);
      }

      if (usable) {
         this.add(new Ui.Hit(bx, by, bx + w, by + bh, () -> {
            List<Ui.Item> items = list.get();
            this.menu = items;
            this.menuX = bx + w - Glass.menuWidth(this.font, items);
            this.menuY = by + bh + 1;
         }));
      }

      return bx;
   }

   private void dropdown(String key, String[] labels, int chosen, boolean usable, IntConsumer pick) {
      if (!this.gate(Ui.t(key))) {
         return;
      }

      int h = row(ROW + 2);
      if (this.visible(h)) {
         boolean hover = this.hover(h);
         int left = this.dropBox(this.cx1, labels, chosen, usable, pick);
         this.name(key, h, usable, left - 6 - this.cx0);
         this.tip(key, hover);
      }

      this.rowEnd(h);
   }

   private void colour(String key, int rgb, IntConsumer pick) {
      if (!this.gate(Ui.t(key))) {
         return;
      }

      int h = row(ROW + 4);
      if (this.visible(h)) {
         int w = 40;
         int bx = this.cx1 - w;
         int by = this.y + (h - 18) / 2;
         boolean hover = this.hover(h);
         boolean over = hover && Glass.over(this.mouseX, this.mouseY, bx, by, w, 18);
         this.name(key, h, true, bx - 6 - this.cx0);
         this.g.fill(bx, by, bx + w, by + 18, 0xFF000000 | rgb);
         this.g.outline(bx, by, w, 18, over ? Ui.WHITE : Glass.OUTLINE);
         this.add(new Ui.Hit(bx, by, bx + w, by + 18, () -> this.picker.open(rgb, bx, by, w, 18, this.width, this.height, c -> this.savedColour(() -> pick.accept(c)))));
         this.tip(key, hover);
      }

      this.rowEnd(h);
   }

   private void colourOr(String key, int rgb, String none, java.util.function.IntSupplier first, IntConsumer pick) {
      if (!this.gate(Ui.t(key) + " " + none)) {
         return;
      }

      int h = row(ROW + 4);
      if (this.visible(h)) {
         boolean own = rgb >= 0;
         int w = own ? this.font.width(none) + 16 : this.controlW(this.font.width(none) + 16);
         int chip = own ? 40 : 0;
         int by = this.y + (h - buttonH()) / 2;
         boolean hover = this.hover(h);
         this.name(key, h, true, this.cx1 - w - chip - 6 - this.cx0);
         List<Ui.Hit> made = new ArrayList<>();
         IntConsumer saved = c -> this.savedColour(() -> pick.accept(c));
         int bx = this.cx1 - w - (own ? chip + 4 : 0);
         Glass.button(this.g, this.font, made, bx, by, w, buttonH(), none, ButtonKind.NORMAL, this.covered ? -100 : this.mouseX, this.mouseY, () -> {
            if (own) {
               pick.accept(-1);
            } else {
               this.picker.open(first.getAsInt(), bx, by, w, buttonH(), this.width, this.height, saved);
            }
         });
         this.add(made);
         if (own) {
            int cx = this.cx1 - chip;
            int cy = this.y + (h - 18) / 2;
            boolean over = hover && Glass.over(this.mouseX, this.mouseY, cx, cy, chip, 18);
            this.g.fill(cx, cy, cx + chip, cy + 18, 0xFF000000 | rgb);
            this.g.outline(cx, cy, chip, 18, over ? Ui.WHITE : Glass.OUTLINE);
            this.add(new Ui.Hit(cx, cy, cx + chip, cy + 18, () -> this.picker.open(rgb, cx, cy, chip, 18, this.width, this.height, saved)));
         }

         this.tip(key, hover);
      }

      this.rowEnd(h);
   }

   private void infoList(Config c, boolean usable) {
      String k = "chunkatlas_minimap.settings.line.";
      for (int i = 0; i < c.infoLines.size(); i++) {
         InfoLines.Entry e = c.infoLines.get(i);
         String key = k + e.id();
         if (!this.gate(Ui.t(key))) {
            continue;
         }

         int h = ROW;
         if (this.visible(h)) {
            boolean hover = this.hover(h);
            int arrows = this.cx1 - 2 * 14;
            boolean first = i == 0;
            boolean last = i == c.infoLines.size() - 1;
            Runnable toggle = usable ? () -> this.saved(() -> c.lineOn(e.id(), !e.on())) : null;
            if (hover && usable && Glass.over(this.mouseX, this.mouseY, this.cx0 - 4, this.y, arrows - this.cx0 + 2, h)) {
               this.g.fill(this.cx0 - 4, Math.max(this.y, this.cy0), arrows - 2, Math.min(this.y + h, this.cy1), Glass.ROW_LIT);
            }

            List<Ui.Hit> made = new ArrayList<>();
            Glass.check(this.g, this.font, made, this.cx0, this.y + 5, "", e.on(), toggle);
            int left = this.cx0;
            this.cx0 = left + 14;
            this.label(Ui.t(key), h, usable, arrows - 8 - this.cx0);
            this.cx0 = left;
            if (usable) {
               this.add(new Ui.Hit(this.cx0 - 4, this.y, arrows - 2, this.y + h, toggle));
            }

            final int at = i;
            this.arrow(arrows, true, usable && !first, () -> this.saved(() -> c.infoLines = InfoLines.move(c.infoLines, at, -1)));
            this.arrow(arrows + 14, false, usable && !last, () -> this.saved(() -> c.infoLines = InfoLines.move(c.infoLines, at, 1)));
            this.tip("chunkatlas_minimap.settings.lines", hover);
         }

         this.rowEnd(h);
      }
   }

   private void radarList(Config c, boolean usable) {
      String k = "chunkatlas_minimap.settings.";
      String names = Ui.t(k + "radar_names");
      int namesX = this.cx1 - 12 - this.font.width(names) - 2;
      int chipW = 20;
      int chipX = namesX - 6 - chipW;
      for (RadarRules.Kind kind : RadarRules.Kind.values()) {
         String key = k + "radar_" + kind.id;
         if (!this.gate(Ui.t(key))) {
            continue;
         }

         int line = ROW + 2;
         int h = line + ROW;
         if (this.visible(h)) {
            RadarRules.Group group = c.radar(kind);
            boolean hover = this.hover(h);
            Runnable toggle = usable ? () -> this.saved(() -> c.radar(kind, new RadarRules.Group(group.id(), !group.on(), group.colour(), group.names(), group.mark()))) : null;
            if (hover && usable && Glass.over(this.mouseX, this.mouseY, this.cx0 - 4, this.y, chipX - this.cx0, line)) {
               this.g.fill(this.cx0 - 4, Math.max(this.y, this.cy0), chipX - 4, Math.min(this.y + line, this.cy1), Glass.ROW_LIT);
            }

            Glass.check(this.g, this.font, new ArrayList<>(), this.cx0, this.y + 6, "", group.on(), toggle);
            int left = this.cx0;
            this.cx0 = left + 14;
            this.label(Ui.t(key), line, usable, chipX - 4 - this.cx0);
            this.cx0 = left;
            int by = this.y + 3;
            boolean over = usable && hover && Glass.over(this.mouseX, this.mouseY, chipX, by, chipW, 16);
            this.g.fill(chipX, by, chipX + chipW, by + 16, (usable ? 0xFF000000 : Glass.SWATCH_OFF) | group.colour());
            this.g.outline(chipX, by, chipW, 16, over ? Ui.WHITE : usable ? Glass.OUTLINE : Glass.FAINT);
            Runnable names1 = usable ? () -> this.saved(() -> c.radar(kind, new RadarRules.Group(group.id(), group.on(), group.colour(), !group.names(), group.mark()))) : null;
            List<Ui.Hit> made = new ArrayList<>();
            Glass.check(this.g, this.font, made, namesX, this.y + 6, names, group.names(), names1);
            if (usable) {
               this.add(new Ui.Hit(this.cx0 - 4, this.y, chipX - 4, this.y + line, toggle));
               this.add(new Ui.Hit(chipX, by, chipX + chipW, by + 16, () -> this.picker.open(group.colour(), chipX, by, chipW, 16, this.width, this.height,
                  rgb -> this.savedColour(() -> c.radar(kind, new RadarRules.Group(group.id(), group.on(), rgb & 0xFFFFFF, group.names(), group.mark()))))));
            }

            RadarRules.Mark[] marks = RadarRules.Mark.values();
            int markW = 0;
            for (RadarRules.Mark m : marks) {
               markW = Math.max(markW, this.font.width(markWord(kind, m)) + 12);
            }

            RadarRules.Mark next = marks[(group.mark().ordinal() + 1) % marks.length];
            Glass.button(this.g, this.font, made, this.cx0 + 14, this.y + line, markW, Glass.CONTROL_H, markWord(kind, group.mark()), ButtonKind.NORMAL, this.covered ? -1 : this.mouseX, this.mouseY,
               usable ? () -> this.saved(() -> c.radar(kind, new RadarRules.Group(group.id(), group.on(), group.colour(), group.names(), next))) : null);

            this.add(made);
            this.tip(k + "radar_groups", hover);
         }

         this.rowEnd(h);
      }
   }

   private void radarFilter(Config c, boolean usable) {
      String k = "chunkatlas_minimap.settings.";
      this.dropdown(k + "radar_filter", enumWords(k + "radar_filter", RadarRules.Filter.values()), c.radarFilter.ordinal(), usable,
         i -> this.saved(() -> c.radarFilter(RadarRules.Filter.values()[i])));
      if (c.radarFilter == RadarRules.Filter.OFF) {
         return;
      }

      if (this.collect == null && !this.searching()) {
         for (int n = 0; n < c.radarFilterList.size(); n++) {
            String entry = c.radarFilterList.get(n);
            int at = n;
            if (this.visible(ROW)) {
               int tx = this.cx0 + 10;
               boolean valid = RadarRules.entry(entry) != null;
               this.g.text(this.font, this.font.plainSubstrByWidth(entry, this.cx1 - 20 - tx), tx, this.y + (ROW - 8) / 2, usable && valid ? Ui.WHITE : Glass.OFF);
               int cx = this.cx1 - 16;
               boolean over = usable && !this.covered && Glass.over(this.mouseX, this.mouseY, cx, this.y + 1, 16, 16) && this.mouseY >= this.cy0 && this.mouseY < this.cy1;
               Glass.icon(this.g, "close", cx, this.y + 1, Glass.ICON, Glass.tint(over ? Ui.WHITE : Glass.EDGE_SOFT));
               if (usable) {
                  this.add(new Ui.Hit(cx, this.y + 1, cx + 16, this.y + 17, () -> this.saved(() -> c.removeRadarFilterEntry(at))));
               }
            }

            this.y += ROW;
         }
      }

      String key = k + "radar_filter_add";
      if (!this.gate(Ui.t(key))) {
         return;
      }

      int h = ROW + 4;
      if (this.visible(h)) {
         boolean hover = this.hover(h);
         int plus = 16;
         int w = Math.max(60, Math.min(150, this.cx1 - this.cx0 - this.font.width(Ui.t(key)) - 6 - 4 - plus));
         int bx = this.cx1 - plus - 4 - w;
         int by = this.y + 3;
         this.filterBox.setX(bx);
         this.filterBox.setY(by);
         this.filterBox.setWidth(w);
         this.filterBox.visible = by >= this.cy0 && by + 16 <= this.cy1;
         this.filterBox.active = usable;
         this.filterBox.setEditable(usable);
         this.name(key, h, usable, bx - 6 - this.cx0);
         this.g.widget(this.filterBox, this.covered ? -100 : this.mouseX, this.mouseY, this.partial);
         List<Ui.Hit> made = new ArrayList<>();
         Glass.button(this.g, this.font, made, this.cx1 - plus, by, plus, Glass.CONTROL_H, "+", ButtonKind.GO, this.covered ? -100 : this.mouseX, this.mouseY, usable ? this::addFilterEntry : null);
         this.add(made);
         this.tip(key, hover);
      }

      this.rowEnd(h);
   }

   private void frameBlockRow(String key, boolean usable) {
      if (!this.gate(Ui.t(key))) {
         return;
      }

      int h = row(ROW + 4);
      if (this.visible(h)) {
         int w = 40;
         int bx = this.cx1 - w;
         int by = this.y + (h - 18) / 2;
         boolean hover = this.hover(h);
         boolean over = hover && Glass.over(this.mouseX, this.mouseY, bx, by, w, 18);
         this.name(key, h, usable, bx - 6 - this.cx0);
         String id = Config.get().frameBlock;
         this.blocks.fill(this.g, id, bx, by, w, 18);
         this.g.outline(bx, by, w, 18, over && usable ? Ui.WHITE : Glass.OUTLINE);
         if (usable) {
            this.add(new Ui.Hit(bx, by, bx + w, by + 18, () -> this.blocks.open(id, bx, by, w, 18, this.width, this.height, pick -> this.saved(() -> Config.get().frameBlock = pick))));
         }

         this.tip(key, hover);
      }

      this.rowEnd(h);
   }

   private void addFilterEntry() {
      Config c = Config.get();
      if (c.addRadarFilterEntry(this.filterBox.getValue())) {
         this.filterBox.setValue("");
         this.suggest.close();
         c.save();
         this.changed();
      }
   }

   private static String markWord(RadarRules.Kind kind, RadarRules.Mark mark) {
      boolean icons = mark == RadarRules.Mark.FACES && (kind == RadarRules.Kind.ITEMS || kind == RadarRules.Kind.OTHER);
      return Ui.t("chunkatlas_minimap.settings.radar_style." + (icons ? "icons" : mark.name().toLowerCase(Locale.ROOT)));
   }

   private static String[] radarRangeWords() {
      String[] out = new String[RadarRules.RANGES.length];
      for (int i = 0; i < out.length; i++) {
         out[i] = RadarRules.RANGES[i] == 0 ? Ui.t("chunkatlas_minimap.settings.radar_range.edge") : Ui.t("chunkatlas.waypoints.metres", Ui.count(RadarRules.RANGES[i]));
      }

      return out;
   }

   private void arrow(int x, boolean up, boolean usable, Runnable action) {
      int y = this.y + 3;
      boolean over = usable && !this.covered && Glass.over(this.mouseX, this.mouseY, x, y, 12, 12);
      int c = Glass.control(this.g, x, y, Glass.TINY_BUTTON, Glass.TINY_BUTTON, usable, over).text;
      for (int r = 0; r < 3; r++) {
         int half = up ? r : 2 - r;
         this.g.fill(x + 5 - half, y + 4 + r, x + 7 + half, y + 5 + r, c);
      }

      if (usable) {
         this.add(new Ui.Hit(x, y, x + 12, y + 12, action));
      }
   }

   private void where(String key, String placeKey) {
      if (!this.gate(Ui.t(key))) {
         return;
      }

      int h = ROW;
      if (this.visible(h)) {
         String place = Ui.t(placeKey);
         int w = this.font.width(place);
         this.name(key, h, true, this.cx1 - w - 6 - this.cx0);
         this.g.text(this.font, place, this.cx1 - w, this.y + (h - 8) / 2, Glass.NOTE);
         this.tip(key, this.hover(h));
      }

      this.rowEnd(h);
   }

   private void button(String key, String textKey, boolean usable, Runnable action) {
      this.buttonText(key, Ui.t(textKey), usable, action);
   }

   private void buttonText(String key, String text, boolean usable, Runnable action) {
      if (!this.gate(Ui.t(key))) {
         return;
      }

      int h = row(ROW + 4);
      if (this.visible(h)) {
         int w = this.controlW(this.font.width(text) + 16);
         boolean hover = this.hover(h);
         this.name(key, h, usable, this.cx1 - w - 6 - this.cx0);
         List<Ui.Hit> made = new ArrayList<>();
         Glass.button(this.g, this.font, made, this.cx1 - w, this.y + (h - buttonH()) / 2, w, buttonH(), text, ButtonKind.NORMAL, this.covered ? -100 : this.mouseX, this.mouseY, usable ? action : null);
         this.add(made);
         this.tip(key, hover);
      }

      this.rowEnd(h);
   }

   private void textBox(String key, EditBox box, boolean usable, int w) {
      if (!this.gate(Ui.t(key))) {
         return;
      }

      int h = row(ROW + 4);
      int bx = this.cx1 - w;
      int by = this.y + (h - 16) / 2;
      boolean shown = this.visible(h);
      box.setX(bx);
      box.setY(by);
      box.setWidth(w);
      box.visible = shown && by >= this.cy0 && by + 16 <= this.cy1;
      box.active = usable;
      box.setEditable(usable);
      if (shown) {
         boolean hover = this.hover(h);
         this.name(key, h, usable, bx - 6 - this.cx0);
         this.g.widget(box, this.covered ? -100 : this.mouseX, this.mouseY, this.partial);
         this.tip(key, hover);
      }

      this.rowEnd(h);
   }

   private void sized(String key, long bytes, String buttonKey, Runnable action) {
      if (!this.gate(Ui.t(key))) {
         return;
      }

      int h = row(ROW + 4);
      if (this.visible(h)) {
         String text = Ui.t(buttonKey);
         int w = this.font.width(text) + 16;
         String size = bytes < 0L ? "…" : Ui.size(bytes);
         int sw = this.font.width(size);
         boolean hover = this.hover(h);
         boolean usable = bytes > 0L && !DiskFacts.busy();
         this.name(key, h, true, this.cx1 - w - 10 - sw - 6 - this.cx0);
         this.g.text(this.font, size, this.cx1 - w - 6 - sw, this.y + (h - 8) / 2, Glass.LABEL);
         List<Ui.Hit> made = new ArrayList<>();
         Glass.button(this.g, this.font, made, this.cx1 - w, this.y + (h - buttonH()) / 2, w, buttonH(), text, ButtonKind.NORMAL, this.covered ? -100 : this.mouseX, this.mouseY, usable ? action : null);
         this.add(made);
         this.tip(key, hover);
      }

      this.rowEnd(h);
   }

   private record Found(int tab, String label) {
   }

   private void generalTab() {
      this.heading("chunkatlas.settings.group.look");
      this.themeRows();
      this.heading("chunkatlas.settings.group.playstyle");
      this.profileRow();
      this.heading("chunkatlas.settings.group.buttons");
      this.check("chunkatlas.settings.pause_button", Settings.pauseButton(), () -> Settings.pauseButton(!Settings.pauseButton()));
      this.check("chunkatlas.settings.world_list_button", Settings.worldListButton(), () -> Settings.worldListButton(!Settings.worldListButton()));
   }

   private void themeRows() {
      Choice now = UiThemes.choice();
      List<ThemeFiles.Named> themes = UiThemes.themes();
      this.named("chunkatlas.settings.theme", themes, 0, now.theme(), null, true, id -> UiThemes.choose(now.withTheme(id)));
      this.named("chunkatlas.settings.icons", UiThemes.iconSets(), 1, now.icons(), Ui.t("chunkatlas.settings.from_theme"), true, id -> UiThemes.choose(now.withIcons(id)));
   }

   private void named(String key, List<ThemeFiles.Named> list, int before, String chosen, String none, boolean usable, java.util.function.Consumer<String> pick) {
      String[] labels = new String[list.size() + before];
      int at = 0;
      if (before > 0) {
         labels[0] = none;
      }

      for (int i = 0; i < list.size(); i++) {
         labels[i + before] = list.get(i).name();
         if (list.get(i).id().equals(chosen)) {
            at = i + before;
         }
      }

      this.dropdown(key, labels, at, usable, i -> pick.accept(i < before ? null : list.get(i - before).id()));
   }

   private void profileRow() {
      String key = "chunkatlas.settings.profile";
      Map<String, Map<String, String>> saved = ProfileStore.saved();
      List<String> names = new ArrayList<>(saved.keySet());
      String words = Ui.t(key) + " " + Ui.t(key + ".vanilla") + " " + Ui.t(key + ".full") + " " + String.join(" ", names);
      if (!this.gate(words)) {
         return;
      }

      int h = row(ROW + 2);
      if (!this.visible(h)) {
         this.y += h;
         return;
      }

      boolean hover = this.hover(h);
      if (this.naming) {
         String save = Ui.t(key + ".save");
         int bw = this.font.width(save) + 16;
         String name = Profiles.name(this.profileBox.getValue());
         int bx = this.cx1 - PROFILE_BOX_W - 4 - bw;
         this.name(key, h, true, bx - 6 - this.cx0);
         this.profileBox.setX(bx);
         this.profileBox.setY(this.y + 1);
         this.profileBox.setWidth(PROFILE_BOX_W);
         this.profileBox.visible = this.y + 1 >= this.cy0 && this.y + 17 <= this.cy1;
         this.g.widget(this.profileBox, this.covered ? -100 : this.mouseX, this.mouseY, this.partial);
         List<Ui.Hit> made = new ArrayList<>();
         Glass.button(this.g, this.font, made, this.cx1 - bw, this.y + 1, bw, Glass.ROW_BUTTON_H, save, ButtonKind.MAIN, this.covered ? -100 : this.mouseX, this.mouseY, name == null ? null : this::submitProfileName);
         this.add(made);
         this.tip(key + ".name", hover);
         this.y += h;
         return;
      }

      String now = ProfileStore.matching();
      String[] labels = new String[names.size() + 3];
      labels[0] = Ui.t(key + ".vanilla");
      labels[1] = Ui.t(key + ".full");
      labels[2] = Ui.t(key + ".save_as");
      for (int i = 0; i < names.size(); i++) {
         labels[3 + i] = names.get(i);
      }

      String shown = now.equals(Profiles.CUSTOM) ? Ui.t(key + ".custom") : now;
      int left = this.dropBox(this.cx1, labels, shown, true, () -> {
         List<Ui.Item> items = new ArrayList<>();
         items.add(Ui.Item.radio(labels[0], now.equals(Profiles.VANILLA_NAME), () -> this.applyProfile(Profiles.VANILLA_NAME, Profiles.VANILLA)));
         items.add(Ui.Item.radio(labels[1], now.equals(Profiles.FULL_NAME), () -> this.applyProfile(Profiles.FULL_NAME, Profiles.FULL)));
         boolean room = names.size() < Profiles.SAVED_MAX;
         Ui.Item saveAs = new Ui.Item(labels[2], null, room ? () -> {
            this.naming = true;
            this.profileBox.setValue("");
            this.setFocused(this.profileBox);
         } : null);
         items.add(room ? saveAs : saveAs.withTip(Ui.t(key + ".full_list", Profiles.SAVED_MAX)));
         for (String name : names) {
            items.add(Ui.Item.radio(name, name.equals(now), () -> this.applyProfile(name, saved.get(name))));
         }

         if (!names.isEmpty()) {
            items.add(new Ui.Item(Ui.t(key + ".delete_menu"), null, () -> {
               List<Ui.Item> only = new ArrayList<>();
               for (String name : names) {
                  only.add(Ui.Item.danger(name, null, () -> this.askDeleteProfile(name)));
               }

               this.menuX += Glass.menuWidth(this.font, items) - Glass.menuWidth(this.font, only);
               this.menu = only;
            }));
         }

         return items;
      });
      int room = left - 6;
      this.name(key, h, true, room - this.cx0);
      this.tip(key, hover);
      this.y += h;
   }

   private void applyProfile(String name, Map<String, String> profile) {
      ProfileStore.apply(name, profile);
      if (profile == Profiles.VANILLA) {
         if (this.map != null) {
            this.map.seedLayer().hide();
         }

         SeedMapSettings.hideLast(ChunkAtlas.home());
      }

      this.teleportBox.setValue(Config.get().teleportCommand);
      this.changed();
   }

   private void submitProfileName() {
      String name = Profiles.name(this.profileBox.getValue());
      if (name == null) {
         return;
      }

      String old = ProfileStore.existing(name);
      if (old == null) {
         this.saveProfile(name);
      } else {
         String k = "chunkatlas.settings.profile.replace";
         Game.open(this.mc, new ChoiceCard(this, Ui.t(k + ".title", old), null, Ui.t("gui.cancel"), null, Ui.t(k + ".button"), () -> this.saveProfile(name)));
      }
   }

   private void saveProfile(String name) {
      if (ProfileStore.save(name, ProfileStore.now())) {
         Settings.lastProfile(ProfileStore.existing(name));
         this.naming = false;
         this.profileBox.setValue("");
         this.setFocused(null);
      }
   }

   private void askDeleteProfile(String name) {
      String k = "chunkatlas.settings.profile.delete";
      Game.open(this.mc, new ChoiceCard(this, Ui.t(k + ".title", name), null, Ui.t("gui.cancel"), null, Ui.t(k + ".button"), () -> ProfileStore.delete(name)));
   }

   void tourProfile(String name) {
      Map<String, String> p = Profiles.builtIn(name);
      this.applyProfile(name, p != null ? p : ProfileStore.saved().get(name));
   }

   void tourSaveProfile(String name) {
      if (ProfileStore.save(name, ProfileStore.now())) {
         Settings.lastProfile(ProfileStore.existing(name));
      }
   }

   void tourDeleteProfile(String name) {
      ProfileStore.delete(name);
   }

   static String tourProfileText() {
      String now = ProfileStore.matching();
      return Profiles.CUSTOM.equals(now) ? Ui.t("chunkatlas.settings.profile.custom") : now;
   }

   private void mapTab() {
      boolean detailed = MapStyles.detailedTops();
      this.heading("chunkatlas.settings.group.look");
      List<String> styles = MapStyles.ids();
      this.dropdown("chunkatlas.settings.look", styles.stream().map(MapStyles::name).toArray(String[]::new), styles.indexOf(MapStyles.chosen()), true, i -> {
         Settings.mapStyle(styles.get(i));
         this.changed();
      });
      this.choice("chunkatlas.settings.view", this.words("chunkatlas.settings.view", "flat", "leaning"), MapStyles.canLean() && Settings.mapLeans() ? 1 : 0, MapStyles.canLean(), i -> {
         Settings.mapLeans(i == 1);
         this.changed();
      });
      this.choice("chunkatlas.settings.water", this.words("chunkatlas.settings.water", "solid", "clear"), Settings.clearWater() ? 1 : 0, detailed, i -> {
         Settings.clearWater(i == 1);
         this.changed();
      });
      int[] levels = {0, 1, 3, 2};
      this.choice("chunkatlas.settings.shading", this.words("chunkatlas.settings.shading", "off", "soft", "medium", "strong"), Settings.shading() == 3 ? 2 : Settings.shading() == 2 ? 3 : Settings.shading(), detailed, i -> {
         Settings.shading(levels[i]);
         this.changed();
      });
      this.choice("chunkatlas.settings.plants", this.words("chunkatlas.settings.plants", "hidden", "shown"), Settings.plants() ? 1 : 0, detailed, i -> {
         Settings.plants(i == 1);
         this.changed();
      });
      this.check("chunkatlas.settings.biome_colours", Settings.biomeColours(), detailed ? () -> {
         Settings.biomeColours(!Settings.biomeColours());
         this.changed();
      } : null);
      this.check("chunkatlas.settings.height_tint", Settings.heightTint(), detailed ? () -> {
         Settings.heightTint(!Settings.heightTint());
         this.changed();
      } : null);
      this.check("chunkatlas.settings.night", Settings.night(), () -> {
         Settings.night(!Settings.night());
         this.changed();
      });
      this.check("chunkatlas.settings.motion", Settings.motion(), () -> {
         Settings.motion(!Settings.motion());
         this.changed();
      });
      boolean hours = MapStyles.now().get(Style.LIVE_LIGHT) > 0.0 || !detailed;
      this.choice("chunkatlas.settings.live", this.words("chunkatlas.settings.live", "off", "low", "high"), Settings.liveLight(), true, i -> {
         Settings.liveLight(i);
         this.changed();
      });
      this.choice("chunkatlas.settings.quality", this.words("chunkatlas.settings.quality", "low", "high", "ultra"), Settings.quality(), MapStyles.live().get(Style.PATH_LIGHT) > 0.0, i -> {
         Settings.quality(i);
         this.changed();
      });
      int time = 0;
      double own = Settings.liveTime() == Settings.OWN_TIME ? MapStyles.live().get(Style.LIVE_TIME) : Settings.liveTime() / 10.0;
      for (int i = 1; i < LiveLight.TIMES.length; i++) {
         time = own == LiveLight.TIMES[i] ? i : time;
      }

      this.dropdown("chunkatlas.settings.time", this.words("chunkatlas.settings.time", "clock", "morning", "day", "golden", "night"), time, hours, i -> {
         Settings.liveTime((int)Math.round(LiveLight.TIMES[i] * 10.0));
         this.changed();
      });
      this.check("chunkatlas.settings.clouds", Settings.clouds(), () -> {
         Settings.clouds(!Settings.clouds());
         this.changed();
      });
      this.check("chunkatlas.settings.cloud_shadows", Settings.cloudShadows(), () -> {
         Settings.cloudShadows(!Settings.cloudShadows());
         this.changed();
      });
      this.check("chunkatlas.settings.waves", Settings.waves(), () -> {
         Settings.waves(!Settings.waves());
         this.changed();
      });
      this.check("chunkatlas.settings.shore_lines", Settings.shoreLines(), () -> {
         Settings.shoreLines(!Settings.shoreLines());
         this.changed();
      });
      this.check("chunkatlas.settings.shimmer", Settings.shimmer(), () -> {
         Settings.shimmer(!Settings.shimmer());
         this.changed();
      });
      for (String what : new String[]{"rain", "thunder", "flashes", "fog", "lava", "particles", "fireflies"}) {
         this.check("chunkatlas.settings.moves." + what, Settings.motion() && Settings.moves(what), Settings.motion() ? () -> {
            Settings.moves(what, !Settings.moves(what));
            this.changed();
         } : null);
      }

      Config c = Config.get();
      this.heading("chunkatlas.settings.group.underground");
      this.choice("chunkatlas.settings.underground", this.words("chunkatlas.settings.underground", "surface", "caves"), Settings.undergroundCaves() ? 1 : 0, true, i -> {
         Settings.undergroundCaves(i == 1);
         this.saved(() -> c.cave = i == 1 ? Config.Cave.AUTO : Config.Cave.OFF);
      });
      int roof = StepSlider.nearest(ROOFS, c.caveRoof);
      this.slider("chunkatlas_minimap.settings.cave_roof", ROOFS[roof] + "×" + ROOFS[roof], ROOFS.length, roof, Settings.undergroundCaves(), i -> {
         if (c.caveRoof != ROOFS[i]) {
            this.saved(() -> c.caveRoof = ROOFS[i]);
         }
      });

      this.heading("chunkatlas.settings.group.on_map");
      this.check("chunkatlas.settings.coordinates", Settings.coordinates(), () -> {
         Settings.coordinates(!Settings.coordinates());
         this.changed();
      });
      this.check("chunkatlas.settings.players", Settings.players(), () -> {
         Settings.players(!Settings.players());
         this.changed();
      });
      this.check("chunkatlas.settings.mobs", Settings.mobs(), () -> {
         Settings.mobs(!Settings.mobs());
         this.changed();
      });
      this.check("chunkatlas.settings.all_players", Settings.allPlayers(), () -> {
         Settings.allPlayers(!Settings.allPlayers());
         this.changed();
      });
      this.check("chunkatlas.settings.protected", Settings.protectedShown(), () -> {
         Settings.protectedShown(!Settings.protectedShown());
         this.changed();
      });
      this.choice("chunkatlas.settings.grid", this.words("chunkatlas.settings.grid", "off", "chunks", "regions", "both"), Settings.gridMode(), true, i -> {
         Settings.gridMode(i);
         this.changed();
      });
      this.where("chunkatlas.settings.minimap_match", "chunkatlas.settings.minimap_match.where");
      this.check("chunkatlas.settings.scale_bar", Settings.scaleBar(), () -> {
         Settings.scaleBar(!Settings.scaleBar());
         this.changed();
      });
      this.check("chunkatlas.settings.smooth_zoom", Settings.smoothZoom(), () -> Settings.smoothZoom(!Settings.smoothZoom()));
      this.check("chunkatlas.settings.zoom_buttons", Settings.zoomButtons(), () -> {
         Settings.zoomButtons(!Settings.zoomButtons());
         this.changed();
      });
      this.choice("chunkatlas.settings.closest_zoom", new String[]{"16:1", "32:1", "64:1"}, Settings.closestZoom(), true, i -> {
         Settings.closestZoom(i);
         this.changed();
      });
      this.choice("chunkatlas.settings.pan_speed", this.words("chunkatlas.settings.pan_speed", "slow", "normal", "fast"), Settings.panSpeed(), true, Settings::panSpeed);
      this.check("chunkatlas.settings.open_animation", Settings.openAnimation(), () -> Settings.openAnimation(!Settings.openAnimation()));
      this.check("chunkatlas.settings.map_pause", Settings.mapPause(), this.onServer() ? null : () -> Settings.mapPause(!Settings.mapPause()));
      int fade = 0;
      if (Settings.footsteps()) {
         fade = 1 + StepSlider.nearest(Settings.FOOTSTEP_FADES, Settings.footstepsFade());
      }

      this.slider("chunkatlas.settings.footsteps_fade", Ui.t("chunkatlas.settings.footsteps_fade." + FADES[fade]), FADES.length, fade, true, i -> {
         if (i == 0) {
            Settings.footsteps(false);
         } else {
            Settings.footsteps(true);
            Settings.footstepsFade(Settings.FOOTSTEP_FADES[i - 1]);
         }

         this.changed();
      });

      this.heading("chunkatlas.settings.group.explored");
      this.choice("chunkatlas.settings.unexplored", this.words("chunkatlas.settings.unexplored", "shown", "greyed", "hidden"), Settings.unexplored(), true, i -> {
         Settings.unexplored(i);
         this.changed();
      });
      this.named("chunkatlas.settings.map_edge", UiThemes.edges(), 1, Settings.mapEdge(), Ui.t("chunkatlas.settings.map_edge.look"), true, id -> {
         Settings.mapEdge(id == null ? "" : id);
         this.changed();
      });
      this.colourOr("chunkatlas.settings.edge_colour", Settings.edgeColour(), Ui.t("chunkatlas.settings.edge_colour.made"), () -> {
         Edge edge = UiThemes.edge(Settings.mapEdge(), MapStyles.live().edge());
         return edge == null || edge.beyond.strength() == 0.0 ? MapScreen.NOT_MADE & 0xFFFFFF : edge.ground();
      }, Settings::edgeColour);
      this.choice("chunkatlas.settings.edge_in_edit", this.words("chunkatlas.settings.edge_in_edit", "none", "same"), Settings.edgeInEdit() ? 1 : 0, true, i -> {
         Settings.edgeInEdit(i == 1);
         this.changed();
      });
      int range = StepSlider.nearest(Settings.EXPLORE_RANGES, Settings.exploreRange());
      int chunks = Settings.EXPLORE_RANGES[range];
      this.slider("chunkatlas.settings.explore_range", chunks == 0 ? Ui.t("chunkatlas.settings.explore_range.render") : Ui.plural("chunkatlas.count.chunks", chunks), Settings.EXPLORE_RANGES.length, range, true, i -> {
         if (Settings.EXPLORE_RANGES[i] != Settings.exploreRange()) {
            Settings.exploreRange(Settings.EXPLORE_RANGES[i]);
         }
      });
      this.button("chunkatlas.settings.explored_mark", "chunkatlas.settings.explored_mark.button", this.map != null, () -> this.askExplored("explored_mark", this.map::markExplored));
      this.button("chunkatlas.settings.explored_forget", "chunkatlas.settings.explored_forget.button", this.map != null, () -> this.askExplored("explored_forget", this.map::forgetExplored));
      this.check("chunkatlas.settings.remember_explored", Settings.rememberExplored(), () -> Settings.rememberExplored(!Settings.rememberExplored()));
      this.button("chunkatlas.settings.remember_forget", "chunkatlas.settings.remember_forget.button", this.map != null, this::askRemembered);

      this.heading("chunkatlas.settings.group.performance");
      int cache = Settings.cacheMb() == Settings.NO_LIMIT ? CACHE_MB.length - 1 : StepSlider.nearest(Arrays.copyOf(CACHE_MB, CACHE_MB.length - 1), Settings.cacheMb());
      String limit = CACHE_MB[cache] == Settings.NO_LIMIT ? Ui.t("chunkatlas.settings.cache.none") : Ui.t("chunkatlas.settings.cache.value", CACHE_MB[cache]);
      long used = this.indexing() ? -1L : CacheSize.bytes();
      this.slider("chunkatlas.settings.cache", used < 0L ? limit : Ui.t("chunkatlas.settings.cache.used", Ui.size(used), limit), CACHE_MB.length, cache, true, i -> {
         if (CACHE_MB[i] != Settings.cacheMb()) {
            Settings.cacheMb(CACHE_MB[i]);
         }
      });
      int workers = StepSlider.nearest(WORKERS, Settings.workers());
      this.slider("chunkatlas.settings.workers", WORKERS[workers] == 0 ? Ui.t("chunkatlas.settings.workers.auto") : Integer.toString(WORKERS[workers]), WORKERS.length, workers, true, i -> {
         if (WORKERS[i] != Settings.workers()) {
            Settings.workers(WORKERS[i]);
         }
      });
   }

   private void minimapTab() {
      Config c = Config.get();
      String k = "chunkatlas_minimap.settings.";
      boolean on = c.enabled;
      this.heading("chunkatlas.settings.group.size_position");
      Config.Size[] sizes = c.customSize > 0 ? Config.Size.values() : Arrays.copyOf(Config.Size.values(), Config.Size.CUSTOM.ordinal());
      String[] sizeWords = enumWords(k + "size", sizes);
      if (c.customSize > 0) {
         sizeWords[Config.Size.CUSTOM.ordinal()] = Ui.t(k + "size.custom_px", c.customSize);
      }

      this.dropdown(k + "size", sizeWords, Math.min(c.size.ordinal(), sizes.length - 1), on, i -> this.saved(() -> {
         c.size = sizes[i];
         if (c.size != Config.Size.CUSTOM) {
            c.customSize = 0;
         }
      }));
      this.button(k + "position", k + "position.button", true, () -> Game.open(this.mc, new PositionScreen(this)));
      this.check(k + "move_for_effects", c.moveForEffects, on ? () -> this.saved(() -> c.moveForEffects = !c.moveForEffects) : null);

      this.heading("chunkatlas.settings.group.minimap");
      this.check(k + "enabled", c.enabled, () -> this.saved(() -> c.enabled = !c.enabled));
      this.choice(k + "shape", enumWords(k + "shape", Config.Shape.values()), c.shape.ordinal(), on, i -> this.saved(() -> c.shape = Config.Shape.values()[i]));
      this.slider(k + "zoom", zoomName(c.zoom), Config.ZOOMS.length, c.zoom, on, i -> {
         if (c.zoom != i) {
            this.saved(() -> c.zoom = i);
         }
      });
      this.check("chunkatlas.settings.minimap.smart_zoom", c.smartZoom, on ? () -> this.saved(() -> c.smartZoom = !c.smartZoom) : null);
      this.check(k + "north_lock", c.northLock, on ? () -> this.saved(() -> c.northLock = !c.northLock) : null);
      this.choice(k + "compass", new String[]{Ui.t(k + "compass.off"), Ui.t(k + "compass.north"), Ui.t(k + "compass.all"), Ui.t(k + "compass.bar")}, Math.max(0, Math.min(Config.COMPASS_BAR, c.compass)), on, i -> this.saved(() -> c.compass = i));
      this.choice(k + "compass_size", enumWords(k + "compass_size", Config.CompassSize.values()), c.compassSize.ordinal(), on && c.compass > 0 && c.compass != Config.COMPASS_BAR, i -> this.saved(() -> c.compassSize = Config.CompassSize.values()[i]));
      Choice look = UiThemes.choice();
      this.named(k + "frame", UiThemes.frames(), 1, look.frame(), Ui.t("chunkatlas.settings.from_theme"), on, id -> UiThemes.choose(UiThemes.choice().withFrame(id)));
      if (UiThemes.frameOfBlock()) {
         this.frameBlockRow(k + "frame_block", on);
      } else if (MinimapHud.plainFrame(c)) {
         this.colour(k + "frame_colour", c.frameRgb(), rgb -> c.frameColour = rgb);
      }

      int opacity = StepSlider.nearest(OPACITIES, Math.round(c.opacity * 100.0F));
      this.slider(k + "opacity", OPACITIES[opacity] + "%", OPACITIES.length, opacity, on, i -> {
         if (Math.round(c.opacity * 100.0F) != OPACITIES[i]) {
            this.saved(() -> c.opacity = OPACITIES[i] / 100.0F);
         }
      });
      this.check(k + "centre_lines", c.centreLines, on ? () -> this.saved(() -> c.centreLines = !c.centreLines) : null);
      this.check(k + "smooth_scaling", c.smoothScaling, on ? () -> this.saved(() -> c.smoothScaling = !c.smoothScaling) : null);

      boolean live = on && Settings.liveLight() > 0;
      this.liveRow("live", c.live, live, () -> c.live = !c.live);
      live &= c.live;
      this.liveRow("live_waves", c.liveWaves, live, () -> c.liveWaves = !c.liveWaves);
      this.liveRow("live_clouds", c.liveClouds, live, () -> c.liveClouds = !c.liveClouds);
      this.liveRow("live_weather", c.liveWeather, live, () -> c.liveWeather = !c.liveWeather);
      this.liveRow("live_flicker", c.liveFlicker, live, () -> c.liveFlicker = !c.liveFlicker);

      this.heading("chunkatlas.settings.group.marker");
      this.choice(k + "marker_size", enumWords(k + "marker_size", Config.MarkerSize.values()), c.markerSize.ordinal(), true, i -> this.saved(() -> c.markerSize = Config.MarkerSize.values()[i]));
      this.colour(k + "marker_colour", c.markerColour, rgb -> c.markerColour = rgb);

      this.heading("chunkatlas.settings.group.hide_when");
      this.check(k + "hide_screen", c.hideScreen, on ? () -> this.saved(() -> c.hideScreen = !c.hideScreen) : null);
      this.check(k + "hide_debug", c.hideDebug, on ? () -> this.saved(() -> c.hideDebug = !c.hideDebug) : null);
      this.check(k + "hide_chat", c.hideChat, on ? () -> this.saved(() -> c.hideChat = !c.hideChat) : null);
      this.choice(k + "needs_item", enumWords(k + "needs_item", Config.NeedsItem.values()), c.needsItem.ordinal(), on, i -> this.saved(() -> c.needsItem = Config.NeedsItem.values()[i]));

      this.heading("chunkatlas.settings.group.under_minimap");
      this.infoList(c, on);
      this.colour(k + "info_colour", c.infoColour, rgb -> c.infoColour = rgb & 0xFFFFFF);
      this.choice(k + "info_align", enumWords(k + "info_align", Config.Align.values()), c.infoAlign.ordinal(), on, i -> this.saved(() -> c.infoAlign = Config.Align.values()[i]));
      int back = StepSlider.nearest(Config.INFO_BACKGROUNDS, c.infoBackground);
      this.slider(k + "info_background", Config.INFO_BACKGROUNDS[back] + "%", Config.INFO_BACKGROUNDS.length, back, on, i -> {
         if (c.infoBackground != Config.INFO_BACKGROUNDS[i]) {
            this.saved(() -> c.infoBackground = Config.INFO_BACKGROUNDS[i]);
         }
      });
      this.choice(k + "clock", enumWords(k + "clock", Config.Clock.values()), c.clock.ordinal(), on, i -> this.saved(() -> c.clock = Config.Clock.values()[i]));
      this.choice(k + "info_text", enumWords(k + "info_text", Config.TextSize.values()), c.infoText.ordinal(), on, i -> this.saved(() -> c.infoText = Config.TextSize.values()[i]));

      this.heading("chunkatlas.settings.group.radar");
      boolean radar = on && c.radar;
      this.check(k + "radar_names_all", c.radarNames, radar ? () -> this.saved(() -> c.radarNames = !c.radarNames) : null);
      this.check(k + "radar", c.radar, on ? () -> this.saved(() -> c.radar = !c.radar) : null);
      this.radarList(c, radar);
      this.radarFilter(c, radar);
      this.dropdown(k + "radar_range", radarRangeWords(), indexOf(RadarRules.RANGES, c.radarRange), radar, i -> this.saved(() -> c.radarRange = RadarRules.RANGES[i]));
      this.dropdown(k + "radar_height", blocksWords(RadarRules.HEIGHTS), indexOf(RadarRules.HEIGHTS, c.radarHeight), radar, i -> this.saved(() -> c.radarHeight = RadarRules.HEIGHTS[i]));
      this.check(k + "radar_fade", c.radarFade, radar ? () -> this.saved(() -> c.radarFade = !c.radarFade) : null);
      this.choice(k + "radar_size", enumWords(k + "radar_size", Config.RadarSize.values()), c.radarSize.ordinal(), radar, i -> this.saved(() -> c.radarSize = Config.RadarSize.values()[i]));
      this.check(k + "radar_sneaking", c.radarSneaking, radar ? () -> this.saved(() -> c.radarSneaking = !c.radarSneaking) : null);

      this.heading("chunkatlas.settings.group.overlays");
      this.hint = Settings.minimapMatch() ? Ui.t("chunkatlas_minimap.settings.same_as_map") : null;
      this.check(k + "chunk_grid", Minimap.chunkGrid(), on ? () -> this.saved(Minimap::flipChunkGrid) : null);
      this.check(k + "slime_chunks", Minimap.slimeChunks(), on ? () -> this.saved(Minimap::flipSlimeChunks) : null);
      this.check(k + "spawnable_blocks", Minimap.spawnableBlocks(), on ? () -> this.saved(Minimap::flipSpawnableBlocks) : null);
      this.hint = null;
      this.check(k + "world_spawn", c.worldSpawn, on ? () -> this.saved(() -> c.worldSpawn = !c.worldSpawn) : null);
      this.choice(k + "light_level", enumWords(k + "light_level", Config.LightLevel.values()), c.lightLevel.ordinal(), on, i -> this.saved(() -> c.lightLevel = Config.LightLevel.values()[i]));
      this.colour(k + "light_colour", c.lightColour, rgb -> c.lightColour = rgb);
      this.colour(k + "grid_colour", c.gridColour, rgb -> c.gridColour = rgb);
      this.choice(k + "grid_width", new String[]{Ui.t(k + "grid_width.1"), Ui.t(k + "grid_width.2")}, c.gridWidth - 1, on, i -> this.saved(() -> c.gridWidth = i + 1));

      this.heading("chunkatlas.settings.group.enlarge");
      this.choice(k + "enlarge_mode", enumWords(k + "enlarge_mode", Config.Enlarge.values()), c.enlargeMode.ordinal(), on, i -> this.saved(() -> c.enlargeMode = Config.Enlarge.values()[i]));
      this.choice(k + "enlarge_view", enumWords(k + "enlarge_view", Config.EnlargeView.values()), c.enlargeView.ordinal(), on, i -> this.saved(() -> c.enlargeView = Config.EnlargeView.values()[i]));
      this.choice(k + "enlarge_zoom", enumWords(k + "enlarge_zoom", Config.EnlargeZoom.values()), c.enlargeZoom.ordinal(), on, i -> this.saved(() -> c.enlargeZoom = Config.EnlargeZoom.values()[i]));
      this.check(k + "enlarge_keep_rotation", c.enlargeKeepRotation, on ? () -> this.saved(() -> c.enlargeKeepRotation = !c.enlargeKeepRotation) : null);
   }

   private void liveRow(String key, boolean on, boolean usable, Runnable flip) {
      this.check("chunkatlas_minimap.settings." + key, on, usable ? () -> this.saved(flip) : null);
   }

   private void waypointsTab() {
      Config c = Config.get();
      String k = "chunkatlas_minimap.settings.";
      this.heading("chunkatlas.settings.group.waypoints");
      this.check(k + "waypoints_map", c.waypointsOnMap, () -> this.saved(() -> c.waypointsOnMap = !c.waypointsOnMap));
      this.check(k + "waypoints_world", c.waypointsInWorld, () -> this.saved(() -> c.waypointsInWorld = !c.waypointsInWorld));
      this.check(k + "waypoint_names", c.waypointNames, () -> this.saved(() -> c.waypointNames = !c.waypointNames));
      this.check(k + "waypoint_distance", c.waypointDistance, () -> this.saved(() -> c.waypointDistance = !c.waypointDistance));
      this.choice(k + "distance_units", enumWords(k + "distance_units", Config.Units.values()), c.distanceUnits.ordinal(), true, i -> this.saved(() -> c.distanceUnits = Config.Units.values()[i]));
      this.choice(k + "waypoint_labels", enumWords(k + "waypoint_labels", Config.WaypointLabels.values()), c.waypointLabels.ordinal(), true, i -> this.saved(() -> c.waypointLabels = Config.WaypointLabels.values()[i]));
      this.check(k + "waypoint_background", c.waypointBackground, () -> this.saved(() -> c.waypointBackground = !c.waypointBackground));
      this.choice(k + "waypoint_size", enumWords(k + "waypoint_size", Config.WaypointSize.values()), c.waypointSize.ordinal(), true, i -> this.saved(() -> c.waypointSize = Config.WaypointSize.values()[i]));
      int opacity = StepSlider.nearest(OPACITIES, Math.round(c.waypointOpacity * 100.0F));
      this.slider(k + "waypoint_opacity", OPACITIES[opacity] + "%", OPACITIES.length, opacity, true, i -> {
         if (Math.round(c.waypointOpacity * 100.0F) != OPACITIES[i]) {
            this.saved(() -> c.waypointOpacity = OPACITIES[i] / 100.0F);
         }
      });
      this.colour(k + "waypoint_colour", c.waypointColour, rgb -> c.waypointColour = rgb);
      this.dropdown(k + "hide_nearer", blocksWords(Config.NEARER), indexOf(Config.NEARER, c.hideNearer), true, i -> this.saved(() -> c.hideNearer = Config.NEARER[i]));
      this.dropdown(k + "hide_farther", blocksWords(Config.FARTHER), indexOf(Config.FARTHER, c.hideFarther), true, i -> this.saved(() -> c.hideFarther = Config.FARTHER[i]));
      this.check(k + "waypoint_beam", c.waypointBeam, () -> this.saved(() -> c.waypointBeam = !c.waypointBeam));
      this.check(k + "hide_coordinates", c.hideCoordinates, () -> this.saved(() -> c.hideCoordinates = !c.hideCoordinates));
      this.button(k + "waypoint_list", k + "waypoint_list.button", true, () -> Game.open(this.mc, new WaypointsScreen(this)));
      this.heading("chunkatlas.settings.group.deathpoints");
      this.check(k + "deathpoints", c.deathpoints, () -> this.saved(() -> c.deathpoints = !c.deathpoints));
      String[] keeps = {"1", "3", "5", Ui.t(k + "death_keep.all")};
      this.choice(k + "death_keep", keeps, indexOf(Config.KEEP_DEATHS, c.deathKeep), c.deathpoints, i -> this.saved(() -> c.deathKeep = Config.KEEP_DEATHS[i]));
      this.check(k + "death_remove", c.deathRemoveReached, c.deathpoints ? () -> this.saved(() -> c.deathRemoveReached = !c.deathRemoveReached) : null);
      this.heading("chunkatlas.settings.group.teleport");
      this.textBox(k + "teleport_command", this.teleportBox, true, 150);
      if (Waypoints.teleportCommandRefused() && !this.indexing() && !this.searching()) {
         if (this.visible(ROW)) {
            this.g.text(this.font, Ui.t("chunkatlas.waypoints.command_refused"), this.cx0, this.y + (ROW - 8) / 2, Glass.DANGER);
         }

         this.y += ROW;
      }

      Waypoints.XaeroScan scan = this.xaeroScan;
      if (scan == null) {
         if (!this.xaeroScanning) {
            this.xaeroScanning = true;
            Waypoints.scanXaeroAsync(this.mc.gameDirectory.toPath(), found -> this.xaeroScan = found);
         }

         return;
      }

      this.heading("chunkatlas.settings.group.import");
      this.buttonText(k + "xaero_import", Ui.plural(k + "xaero_import.button", scan.count()), scan.count() > 0, () -> {
         Waypoints.importXaero(scan);
         this.xaeroScan = null;
         this.xaeroScanning = false;
      });
   }

   private static void keepWaypointOptions(Config from, Config to) {
      to.waypointsOnMap = from.waypointsOnMap;
      to.waypointsInWorld = from.waypointsInWorld;
      to.deathpoints = from.deathpoints;
      to.waypointNames = from.waypointNames;
      to.waypointDistance = from.waypointDistance;
      to.waypointLabels = from.waypointLabels;
      to.waypointSize = from.waypointSize;
      to.waypointBackground = from.waypointBackground;
      to.waypointOpacity = from.waypointOpacity;
      to.waypointColour = from.waypointColour;
      to.hideNearer = from.hideNearer;
      to.hideFarther = from.hideFarther;
      to.waypointBeam = from.waypointBeam;
      to.distanceUnits = from.distanceUnits;
      to.deathKeep = from.deathKeep;
      to.deathRemoveReached = from.deathRemoveReached;
      to.hideCoordinates = from.hideCoordinates;
      to.teleportCommand = from.teleportCommand;
   }

   private static String[] blocksWords(int[] blocks) {
      String[] out = new String[blocks.length];
      for (int i = 0; i < out.length; i++) {
         out[i] = blocks[i] == 0 ? Ui.t("chunkatlas_minimap.settings.range.off") : Ui.t("chunkatlas.waypoints.metres", Ui.count(blocks[i]));
      }

      return out;
   }

   private static int indexOf(int[] values, int value) {
      for (int i = 0; i < values.length; i++) {
         if (values[i] == value) {
            return i;
         }
      }

      return 0;
   }

   private volatile Waypoints.XaeroScan xaeroScan;
   private boolean xaeroScanning;

   static String zoomName(int i) {
      double z = Config.ZOOMS[Clamp.clamp(i, 0, Config.ZOOMS.length - 1)];
      return z >= 1.0 ? "×" + (int)z : "×1/" + Math.round(1.0 / z);
   }

   private void seedTab() {
      Config c = Config.get();
      this.heading("chunkatlas.settings.group.seed");
      this.textBox("chunkatlas.settings.server_seed", this.seedBox, this.onServer(), 76);
      this.recentSeeds();
      if (dev.chunkatlas.port.Seeds.available()) {
         this.heading("chunkatlas.settings.group.seed_map");
         this.check("chunkatlas_minimap.settings.seed_map", c.seedMap && c.seedMapAgreed, () -> this.toggleSeedMap(c));
         this.check("chunkatlas.settings.seed_features", Settings.seedFeatures(), () -> {
            Settings.seedFeatures(!Settings.seedFeatures());
            this.changed();
         });
         this.choice("chunkatlas.settings.seed_icons", this.words("chunkatlas.settings.seed_icons", "small", "normal", "large"), Settings.seedIcons(), true, i -> {
            Settings.seedIcons(i);
            this.changed();
         });
      }
   }

   private void recentSeeds() {
      List<String> seeds = this.recent;
      if (!this.onServer() || seeds.isEmpty() || !this.seedBox.visible) {
         return;
      }

      int w = 14;
      int bx = this.cx1 - w;
      int by = this.seedBox.getY();
      boolean over = !this.covered && Glass.over(this.mouseX, this.mouseY, bx, by, w, 16);
      Drawn piece = Glass.control(this.g, bx, by, w, Glass.CONTROL_H, true, over);
      this.g.text(this.font, "▾", bx + 4, by + 4, piece.text, piece.shadow);
      this.add(new Ui.Hit(bx, by, bx + w, by + 16, () -> {
         List<Ui.Item> items = new ArrayList<>();
         for (String seed : seeds) {
            items.add(new Ui.Item(seed, null, () -> {
               this.seedBox.setValue(seed);
               this.seedTyped = true;
            }));
         }

         items.add(Ui.Item.separator());
         items.add(new Ui.Item(Ui.t("chunkatlas.preview.forget"), null, () -> {
            RecentSeeds.forget(ChunkAtlas.home());
            this.recent = List.of();
         }));
         this.menu = items;
         this.menuX = bx + w - Glass.menuWidth(this.font, items);
         this.menuY = by + 17;
      }));
   }

   private void toggleSeedMap(Config c) {
      if (c.seedMap && c.seedMapAgreed) {
         this.saved(() -> c.seedMap = false);
      } else if (c.seedMapAgreed) {
         this.saved(() -> c.seedMap = true);
      } else {
         Game.open(this.mc, new ChoiceCard(
            this, Ui.t("chunkatlas.seed.warning.title"), Ui.t("chunkatlas.seed.warning.text"), Ui.t("chunkatlas.seed.warning.cancel"), null,
            Ui.t("chunkatlas.seed.warning.show"), () -> this.saved(() -> {
               c.seedMapAgreed = true;
               c.seedMap = true;
            })
         ));
      }
   }

   private boolean editorUsable() {
      return this.mc.level == null || this.mc.getSingleplayerServer() != null || ServerLink.hasMod();
   }

   private void editorTab() {
      boolean usable = this.editorUsable();
      this.heading("chunkatlas.settings.group.editing");
      this.choice("chunkatlas.settings.edit_mode", this.words("chunkatlas.settings.edit_mode", "shown", "hidden"), Settings.editMode() ? 0 : 1, true, i -> {
         Settings.editMode(i == 0);
         this.changed();
      });
      this.check("chunkatlas.settings.edit_without_cheats", Settings.editWithoutCheats(), usable ? () -> Settings.editWithoutCheats(!Settings.editWithoutCheats()) : null);
      this.check("chunkatlas.settings.backups", Settings.backups(), usable ? () -> Settings.backups(!Settings.backups()) : null);
      this.check("chunkatlas.settings.keep_structures", Settings.keepStructures(), usable ? () -> Settings.keepStructures(!Settings.keepStructures()) : null);
      this.heading("chunkatlas.settings.group.tasks");
      int atOnce = dev.chunkatlas.TaskClient.atOnce();
      this.slider(
         "chunkatlas.settings.tasks_at_once", Integer.toString(atOnce), TaskBook.MAX_AT_ONCE, atOnce - 1, dev.chunkatlas.TaskClient.usable(), i -> dev.chunkatlas.TaskClient.atOnce(i + 1)
      );
      String[] rejoin = {Ui.t("chunkatlas.settings.tasks_rejoin.continue"), Ui.t("chunkatlas.settings.tasks_rejoin.pause")};
      this.choice("chunkatlas.settings.tasks_rejoin", rejoin, Settings.tasksRejoin(), true, Settings::tasksRejoin);
      this.check("chunkatlas.settings.tasks_hud", Settings.tasksHud(), () -> Settings.tasksHud(!Settings.tasksHud()));
      String[] corners = {
         Ui.t("chunkatlas.settings.corner.top_left"), Ui.t("chunkatlas.settings.corner.top_right"), Ui.t("chunkatlas.settings.corner.bottom_left"),
         Ui.t("chunkatlas.settings.corner.bottom_right")
      };
      this.dropdown("chunkatlas.settings.tasks_hud_corner", corners, Settings.tasksHudCorner(), Settings.tasksHud(), Settings::tasksHudCorner);
      String[] widths = {
         Ui.t("chunkatlas.settings.tasks_hud_width.small"), Ui.t("chunkatlas.settings.tasks_hud_width.normal"), Ui.t("chunkatlas.settings.tasks_hud_width.wide")
      };
      this.choice("chunkatlas.settings.tasks_hud_width", widths, Settings.tasksHudWidth(), Settings.tasksHud(), Settings::tasksHudWidth);
      boolean single = this.mc.level == null || this.mc.getSingleplayerServer() != null;
      this.heading("chunkatlas.settings.group.tasks_pause");
      this.check("chunkatlas.settings.tasks_pause_players", Settings.tasksPausePlayers(), single ? () -> Settings.tasksPausePlayers(!Settings.tasksPausePlayers()) : null);
      String[] slow = {
         Ui.t("chunkatlas.settings.tasks_pause_slow.off"), Ui.t("chunkatlas.settings.tasks_pause_slow.40"), Ui.t("chunkatlas.settings.tasks_pause_slow.50")
      };
      this.choice("chunkatlas.settings.tasks_pause_slow", slow, Settings.tasksPauseSlow(), single, Settings::tasksPauseSlow);
      String[] memory = {
         Ui.t("chunkatlas.settings.tasks_pause_memory.off"), Ui.t("chunkatlas.settings.tasks_pause_memory.10"), Ui.t("chunkatlas.settings.tasks_pause_memory.20")
      };
      this.choice("chunkatlas.settings.tasks_pause_memory", memory, Settings.tasksPauseMemory(), single, Settings::tasksPauseMemory);
      this.heading("chunkatlas.settings.group.borders");
      this.check("chunkatlas.settings.border_in_world", Settings.borderInWorld(), () -> Settings.borderInWorld(!Settings.borderInWorld()));
      this.check("chunkatlas.settings.border_ops_cross", Settings.borderOpsCross(), single ? () -> Settings.borderOpsCross(!Settings.borderOpsCross()) : null);
      this.check("chunkatlas.settings.border_mobs_outside", Settings.borderMobsOutside(), single ? () -> Settings.borderMobsOutside(!Settings.borderMobsOutside()) : null);
   }

   private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.getDefault());
   private static final DateTimeFormatter DAY_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault());

   private Path world() {
      return this.map == null ? null : this.map.worldFolder();
   }

   private String when(long millis) {
      LocalDateTime t = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault());
      return (t.getYear() == LocalDateTime.now().getYear() ? DAY_TIME : DAY_YEAR).format(t);
   }

   private String what(ChunkEdits.Backup b) {
      String kind = b.kind() == null ? null : switch (b.kind()) {
         case DELETE -> "delete";
         case KEEP_ONLY -> "keep_only";
         case DELETE_MOBS -> "delete_mobs";
         case COPY -> "copy";
      };
      String text = kind == null || b.chunks() <= 0
         ? Ui.t("chunkatlas.settings.backups.kind.edit")
         : Ui.plural("chunkatlas.settings.backups.kind." + kind, b.chunks());
      boolean other = b.dimension() != null && !b.dimension().isEmpty() && !b.dimension().equals("minecraft:overworld");
      return other ? text + " · " + Ui.dimension(b.dimension()) : text;
   }

   private List<ChunkEdits.Backup> olderThan(List<ChunkEdits.Backup> all, int days) {
      long before = System.currentTimeMillis() - days * DAY_MS;
      List<ChunkEdits.Backup> out = new ArrayList<>();
      for (ChunkEdits.Backup b : all) {
         if (b.createdMillis() < before) {
            out.add(b);
         }
      }

      return out;
   }

   private void backupsTab() {
      List<ChunkEdits.Backup> all = this.indexing() ? null : DiskFacts.backups();
      this.olderRow(all);
      if (!this.indexing()) {
         this.backupList(all);
         this.heading("chunkatlas.settings.group.cache");
      }

      Path world = this.world();
      if (world != null) {
         long bytes = this.indexing() ? -1L : DiskFacts.cacheWorld(world);
         this.sized("chunkatlas.settings.cache_world", bytes, "chunkatlas.settings.cache_clear", () -> this.askClear(true, bytes));
      }

      long every = this.indexing() ? -1L : DiskFacts.cacheAll();
      this.sized("chunkatlas.settings.cache_all", every, "chunkatlas.settings.cache_clear", () -> this.askClear(false, every));
   }

   private void olderRow(List<ChunkEdits.Backup> all) {
      String key = "chunkatlas.settings.backups.older";
      if (!this.gate(Ui.t(key))) {
         return;
      }

      int h = row(ROW + 4);
      if (this.visible(h)) {
         int days = OLDER_DAYS[this.older];
         List<ChunkEdits.Backup> old = all == null ? List.of() : this.olderThan(all, days);
         String text = Ui.t("chunkatlas.settings.backups.delete_n", Ui.count(old.size()));
         int w = this.font.width(text) + 16;
         boolean hover = this.hover(h);
         List<Ui.Hit> made = new ArrayList<>();
         boolean usable = !old.isEmpty() && !DiskFacts.busy();
         Glass.button(this.g, this.font, made, this.cx1 - w, this.y + 2, w, Glass.ROW_BUTTON_H, text, ButtonKind.DANGER, this.covered ? -100 : this.mouseX, this.mouseY, usable ? () -> this.askOlder(all, days) : null);
         this.add(made);
         String[] labels = new String[OLDER_DAYS.length];
         for (int i = 0; i < labels.length; i++) {
            labels[i] = Ui.plural("chunkatlas.settings.backups.days", OLDER_DAYS[i]);
         }

         int left = this.dropBox(this.cx1 - w - 6, labels, this.older, true, i -> this.older = i);
         this.name(key, h, true, left - 6 - this.cx0);
         this.tip(key, hover);
      }

      this.y += h;
   }

   private void backupList(List<ChunkEdits.Backup> all) {
      if (all == null || all.isEmpty()) {
         String none = Ui.t(all == null ? "chunkatlas.settings.backups.counting" : "chunkatlas.settings.backups.none");
         this.first = false;
         if (this.visible(ROW)) {
            this.g.text(this.font, none, this.cx0, this.y + 12, Glass.NOTE);
         }

         this.y += ROW + 6;
         return;
      }

      Map<String, List<ChunkEdits.Backup>> worlds = new LinkedHashMap<>();
      for (ChunkEdits.Backup b : all) {
         worlds.computeIfAbsent(b.worldKey(), x -> new ArrayList<>()).add(b);
      }

      String delete = Ui.t("chunkatlas.settings.backups.delete");
      int dw = this.font.width(delete);
      int dateW = this.font.width("00 Mmm 00:00") + 8;
      for (List<ChunkEdits.Backup> group : worlds.values()) {
         this.y += 6;
         long total = 0L;
         for (ChunkEdits.Backup b : group) {
            total += b.bytes();
         }

         if (this.visible(ROW)) {
            String name = group.get(0).world().isEmpty() ? Ui.t("chunkatlas.settings.backups.unknown_world") : group.get(0).world();
            String size = Ui.size(total);
            int sw = this.font.width(size);
            this.g.text(this.font, this.font.plainSubstrByWidth(name, this.cx1 - this.cx0 - sw - 12), this.cx0, this.y + 6, Ui.WHITE);
            this.g.text(this.font, size, this.cx1 - sw, this.y + 6, Glass.LABEL);
            this.g.fill(this.cx0 - 4, this.y + ROW - 1, this.cx1 + 6, this.y + ROW, Glass.ROW);
         }

         this.y += ROW;
         for (ChunkEdits.Backup b : group) {
            this.backupRow(b, dateW, dw, delete);
         }
      }

      this.y += 4;
   }

   private void backupRow(ChunkEdits.Backup b, int dateW, int dw, String delete) {
      int h = 16;
      if (this.visible(h)) {
         boolean hover = this.hover(h);
         if (hover) {
            this.g.fill(this.cx0 - 4, Math.max(this.y, this.cy0), this.cx1 + 6, Math.min(this.y + h, this.cy1), Glass.ROW_LIT);
         }

         int ty = this.y + 4;
         String size = Ui.size(b.bytes());
         int sw = this.font.width(size);
         int dx = this.cx1 - dw;
         boolean overDelete = hover && this.mouseX >= dx - 4;
         this.g.text(this.font, this.when(b.createdMillis()), this.cx0, ty, Glass.LABEL);
         int ex = this.cx0 + dateW;
         int room = dx - 10 - sw - 8 - ex;
         this.g.text(this.font, this.font.plainSubstrByWidth(this.what(b), Math.max(12, room)), ex, ty, Ui.WHITE);
         this.g.text(this.font, size, dx - 10 - sw, ty, Glass.LABEL);
         this.g.text(this.font, delete, dx, ty, overDelete ? Glass.DANGER_LIT : Glass.DANGER);
         this.add(new Ui.Hit(dx - 4, this.y, this.cx1 + 6, this.y + h, () -> this.askOne(b)));
      }

      this.y += h;
   }

   private static List<KeyMapping> inGameKeys() {
      List<KeyMapping> keys = new ArrayList<>();
      if (InGame.openKey() != null) {
         keys.add(InGame.openKey());
      }

      keys.addAll(Minimap.keys());
      return keys;
   }

   private void keysTab() {
      this.heading("chunkatlas.settings.keys.in_game");
      for (KeyMapping key : inGameKeys()) {
         this.keyRow(key);
      }

      this.heading("chunkatlas.settings.keys.map");
      for (MapKey key : MapKey.values()) {
         if (key.map) {
            this.keyRow(key);
         }
      }

      this.heading("chunkatlas.settings.keys.editor");
      for (MapKey key : MapKey.values()) {
         if (!key.map) {
            this.keyRow(key);
         }
      }
   }

   private void keyRow(Object key) {
      int h = ROW + 2;
      String name = key instanceof MapKey mk ? mk.label().getString() : Component.translatable(((KeyMapping)key).getName()).getString();
      if (!this.gate(name)) {
         return;
      }

      if (!this.visible(h)) {
         this.y += h;
         return;
      }

      boolean set;
      boolean isDefault;
      String text;
      String clash;
      String defaultName;
      Runnable reset;
      if (key instanceof MapKey k) {
         set = k.isSet();
         isDefault = k.isDefault();
         text = k.keyName();
         clash = this.clash(k);
         defaultName = MapKey.keyName(k.defaultCombo());
         reset = () -> k.set(null);
      } else {
         KeyMapping m = (KeyMapping)key;
         set = !m.isUnbound();
         isDefault = m.isDefault();
         text = m.getTranslatedKeyMessage().getString();
         clash = this.clash(m);
         defaultName = m.getDefaultKey().getDisplayName().getString();
         reset = () -> {
            m.setKey(m.getDefaultKey());
            this.keysChanged();
         };
      }

      boolean listen = this.listening == key;
      boolean hover = this.hover(h);
      int ax = this.cx1 - 10;
      boolean lit = !isDefault;
      boolean overArrow = hover && this.mouseX >= ax - 3;
      if (lit && overArrow) {
         this.g.fill(ax - 2, this.y + 2, ax + 12, this.y + h - 2, Glass.TINT);
      }

      if (lit) {
         Glass.icon(this.g, "undo", ax - 4, this.y + (h - 16) / 2, Glass.ICON, Glass.tint(Ui.WHITE));
         this.add(new Ui.Hit(ax - 3, this.y, this.cx1 + 6, this.y + h, () -> {
            reset.run();
            if (this.listening == key) {
               this.listening = null;
            }
         }));
         if (overArrow) {
            this.tip = Ui.t("chunkatlas.settings.keys.reset_to", defaultName.isEmpty() ? Ui.t("chunkatlas.settings.keys.not_set") : defaultName);
         }
      }

      int right = ax - 8;
      int left;
      int capTop = this.y + 3;
      if (listen) {
         left = this.cap(right, capTop, Ui.t("chunkatlas.settings.keys.press"), Glass.ACCENT, Glass.ACCENT, false);
      } else if (!set) {
         left = this.cap(right, capTop, Ui.t("chunkatlas.settings.keys.not_set"), Glass.OFF, Glass.OUTLINE, true);
      } else {
         int colour = clash != null ? Glass.DANGER : Ui.WHITE;
         int edge = clash != null ? Glass.DANGER : Glass.KEY_EDGE;
         String[] parts = text.split(" \\+ ");
         left = right;
         for (int i = parts.length - 1; i >= 0; i--) {
            left = this.cap(left, capTop, parts[i], colour, edge, false);
            if (i > 0) {
               left -= 10;
               this.g.text(this.font, "+", left + 2, this.y + 6, Glass.SOFT);
            }
         }
      }

      if (!listen) {
         this.add(new Ui.Hit(left - 2, this.y, right + 2, this.y + h, () -> {
            this.listening = key;
            this.setFocused(null);
         }));
         if (hover && !overArrow && this.mouseX >= left - 2 && this.mouseX < right + 2) {
            this.tip = Ui.t("chunkatlas.settings.keys.change");
         }
      }

      int nameW = this.font.width(name);
      int room = left - 8 - this.cx0;
      if (clash != null && !listen) {
         String note = Ui.t("chunkatlas.settings.keys.same_as", clash);
         int noteRoom = room - nameW - 8;
         if (noteRoom > 20) {
            String shown = this.font.plainSubstrByWidth(note, noteRoom);
            this.g.text(this.font, shown, left - 8 - this.font.width(shown), this.y + 6, Glass.DANGER);
            room = Math.min(room, left - 8 - this.font.width(shown) - 8 - this.cx0);
         }
      }

      this.label(name, h, true, room);
      this.y += h;
   }

   private int cap(int right, int top, String text, int colour, int edge, boolean dashed) {
      int w = this.font.width(text) + 10;
      int x = right - w;
      int h = 14;
      if (!dashed || !UiPieces.KEY_CAP.picture()) {
         UiPieces.KEY_CAP.draw(this.g, x, top, w, h);
      }

      if (dashed) {
         this.dashed(x, top, w, h, edge);
      } else {
         this.g.outline(x, top, w, h, edge);
         this.g.fill(x + 1, top + h - 2, x + w - 1, top + h - 1, Glass.KEY_LIP);
      }

      this.g.text(this.font, text, x + 5, top + 3, colour, !dashed);
      return x;
   }

   private void dashed(int x, int y, int w, int h, int c) {
      for (int i = 0; i < w; i += 4) {
         int e = Math.min(i + 2, w);
         this.g.fill(x + i, y, x + e, y + 1, c);
         this.g.fill(x + i, y + h - 1, x + e, y + h, c);
      }

      for (int i = 0; i < h; i += 4) {
         int e = Math.min(i + 2, h);
         this.g.fill(x, y + i, x + 1, y + e, c);
         this.g.fill(x + w - 1, y + i, x + w, y + e, c);
      }
   }

   private String clash(MapKey key) {
      if (!key.isSet()) {
         return null;
      }

      for (MapKey other : MapKey.values()) {
         if (other != key && other.combo().equals(key.combo())) {
            return other.label().getString();
         }
      }

      return null;
   }

   private String clash(KeyMapping key) {
      if (key.isUnbound()) {
         return null;
      }

      for (KeyMapping other : this.mc.options.keyMappings) {
         if (other != key && !other.isUnbound() && key.same(other) && !other.getName().startsWith("key.debug.")) {
            return Component.translatable(other.getName()).getString();
         }
      }

      return null;
   }

   private void keysChanged() {
      KeyMapping.resetMapping();
      this.mc.options.save();
   }

   private void resetTab() {
      this.resetTab(this.tab, true);
      this.changed();
   }

   private void askResetAll() {
      this.listening = null;
      this.menu = null;
      this.confirm = new SettingsScreen.Confirm(
         Ui.t("chunkatlas.settings.reset_all.confirm"),
         Ui.t("chunkatlas.settings.reset_all.detail"),
         Ui.t("chunkatlas.settings.reset_all.yes"),
         this::resetAll
      );
   }

   private boolean resettingAll;

   private void resetAll() {
      this.resettingAll = true;
      try {
      Settings.together(() -> {
         for (int t = 0; t < TAB_COUNT; t++) {
            if (t != BACKUPS && t != KEYS) {
               this.resetTab(t, false);
            }
         }

         Config.replace(sweep(Config.get()));
      });
      } finally {
         this.resettingAll = false;
      }

      this.changed();
   }

   static Config sweep(Config now) {
      Settings.resetEveryOption();
      Settings.applyLimits();
      Config swept = Config.withOptions(now, new Config().options());
      swept.slimeSeed = now.slimeSeed;
      swept.seedMapAgreed = now.seedMapAgreed;
      swept.xaeroAsked = now.xaeroAsked;
      return swept;
   }

   static Config resetOptions(int tab, Config now) {
      switch (tab) {
         case GENERAL -> {
            Settings.reset("pause_button", "world_list_button");
            UiThemes.reset();
         }
         case MAP -> {
            Settings.reset(
               "look.style", "look.leans", "look.clear_water", "look.shading", "look.plants", "look.biome_colours", "look.height_tint", "look.night", "look.motion", "look.live", "look.time", "look.clouds", "look.cloud_shadows", "look.waves", "look.shore_lines", "look.shimmer",
               "look.moves.rain", "look.moves.thunder", "look.moves.flashes", "look.moves.fog", "look.moves.lava", "look.moves.particles", "look.moves.fireflies", "underground_caves",
               "coordinates", "players", "map.mobs", "players.all", "protected", "grid", "map.grid", "map.scale_bar", Settings.OLD_SCALE_BAR, "map.zoom_buttons", "map.closest_zoom",
               "map.minimap_match", "map.view", "map.pan_speed", "map.open_animation", "map.pause", "smooth_zoom", "footsteps", "footsteps.fade", "map.unexplored", "map.edge", "map.edge_colour", "map.edge_in_edit", "map.explore_range", "map.remember_explored",
               "cache_mb", "workers"
            );
            Settings.applyLimits();
            Config d = new Config();
            now.cave = d.cave;
            now.caveRoof = d.caveRoof;
         }
         case MINIMAP -> {
            UiThemes.resetFrame();
            Config next = new Config();
            next.slimeSeed = now.slimeSeed;
            next.seedMap = now.seedMap;
            next.seedMapAgreed = now.seedMapAgreed;
            next.xaeroAsked = now.xaeroAsked;
            keepWaypointOptions(now, next);
            return next;
         }
         case WAYPOINTS -> {
            Config d = new Config();
            now.waypointsOnMap = d.waypointsOnMap;
            now.waypointsInWorld = d.waypointsInWorld;
            now.deathpoints = d.deathpoints;
            now.waypointNames = d.waypointNames;
            now.waypointDistance = d.waypointDistance;
            now.waypointLabels = d.waypointLabels;
            now.waypointSize = d.waypointSize;
            now.waypointBackground = d.waypointBackground;
            now.waypointOpacity = d.waypointOpacity;
            now.waypointColour = d.waypointColour;
            now.hideNearer = d.hideNearer;
            now.hideFarther = d.hideFarther;
            now.waypointBeam = d.waypointBeam;
            now.distanceUnits = d.distanceUnits;
            now.deathKeep = d.deathKeep;
            now.deathRemoveReached = d.deathRemoveReached;
            now.hideCoordinates = d.hideCoordinates;
            now.teleportCommand = d.teleportCommand;
         }
         case SEED -> {
            Settings.reset("seed.features", "seed.icons");
            now.seedMap = new Config().seedMap;
         }
         case EDITOR -> {
            Settings.reset(
               "edit_mode", "edit_without_cheats", "backups", "keep_structures", "tasks.rejoin", "tasks.hud", "tasks.hud.corner", "tasks.hud.width",
               "tasks.pause.players", "tasks.pause.slow", "tasks.pause.memory", "border.in_world", "border.ops_cross", "border.mobs_outside"
            );
            Settings.applyLimits();
         }
         default -> {
         }
      }

      return now;
   }

   private void resetTab(int tab, boolean save) {
      this.listening = null;
      this.menu = null;
      if (tab == KEYS) {
         for (MapKey key : MapKey.values()) {
            key.set(null);
         }

         for (KeyMapping key : inGameKeys()) {
            key.setKey(key.getDefaultKey());
         }

         this.keysChanged();
         return;
      }

      Config next = resetOptions(tab, Config.get());
      if (save) {
         Config.replace(next);
      } else {
         Config.swap(next);
      }

      switch (tab) {
         case MINIMAP -> {
            this.filterBox.setValue("");
            this.blocks.close();
            Minimap.CACHE.clear();
         }
         case WAYPOINTS -> this.teleportBox.setValue(next.teleportCommand);
         default -> {
         }
      }
   }

   @Override
   protected boolean onClick(double mouseX, double mouseY, int mouseButton, boolean doubleClick) {
      if (MapScreen.tourDeaf) {
         return true;
      }

      double x = mouseX;
      double y = mouseY;
      boolean left = mouseButton == InputConstants.MOUSE_BUTTON_LEFT;
      if (this.blocks.isOpen()) {
         if (left && !this.blocks.click(x, y)) {
            return super.onClick(mouseX, mouseY, mouseButton, doubleClick);
         }

         if (!left) {
            this.blocks.close();
         }

         if (!this.blocks.isOpen()) {
            this.closeBlocks();
         }

         return true;
      }

      if (this.picker.isOpen()) {
         if (left && !this.picker.click(x, y)) {
            return super.onClick(mouseX, mouseY, mouseButton, doubleClick);
         }

         if (!this.picker.isOpen()) {
            this.closePicker();
         }

         return true;
      }

      if (this.confirm != null) {
         if (left) {
            for (int n = this.confirmHits.size() - 1; n >= 0; n--) {
               if (this.confirmHits.get(n).has(x, y)) {
                  this.confirmHits.get(n).action().run();
                  break;
               }
            }
         }

         return true;
      }

      if (this.listening != null) {
         this.listening = null;
         return true;
      }

      if (this.menu != null) {
         if (left) {
            for (int n = this.menuHits.size() - 1; n >= 0; n--) {
               if (this.menuHits.get(n).has(x, y)) {
                  List<Ui.Item> was = this.menu;
                  this.menuHits.get(n).action().run();
                  if (this.menu != was) {
                     return true;
                  }

                  break;
               }
            }
         }

         this.menu = null;
         return true;
      }

      if (this.suggest.mouseClicked(x, y, this.width, this.height)) {
         return true;
      }

      if (!this.look.boxAt(x, y) && this.look.click(x, y, mouseButton, doubleClick)) {
         return true;
      }

      if (!left) {
         return true;
      }

      if (this.look.boxAt(x, y)
         || Glass.over((int)x, (int)y, this.searchBox.getX(), this.searchBox.getY(), this.searchBox.getWidth(), this.searchBox.getHeight())
         || this.seedBox.visible && Glass.over((int)x, (int)y, this.seedBox.getX(), this.seedBox.getY(), this.seedBox.getWidth(), this.seedBox.getHeight())
         || this.teleportBox.visible && Glass.over((int)x, (int)y, this.teleportBox.getX(), this.teleportBox.getY(), this.teleportBox.getWidth(), this.teleportBox.getHeight())
         || this.filterBox.visible && Glass.over((int)x, (int)y, this.filterBox.getX(), this.filterBox.getY(), this.filterBox.getWidth(), this.filterBox.getHeight())
         || this.profileBox.visible && Glass.over((int)x, (int)y, this.profileBox.getX(), this.profileBox.getY(), this.profileBox.getWidth(), this.profileBox.getHeight())) {
         boolean taken = super.onClick(mouseX, mouseY, mouseButton, doubleClick);
         if (this.filterBox.isFocused()) {
            this.suggest.edit(this.filterBox, Suggest.entities());
         } else {
            this.suggest.close();
         }

         return taken;
      }

      this.suggest.close();
      this.setFocused(null);
      if (this.overScrollBar(x, y)) {
         this.scrollDrag = true;
         this.scrollTo(y);
         return true;
      }

      for (int n = this.hits.size() - 1; n >= 0; n--) {
         if (this.hits.get(n).has(x, y)) {
            this.hits.get(n).action().run();
            return true;
         }
      }

      for (SettingsScreen.Slider s : this.sliders) {
         if (s.has(x, y)) {
            this.dragging = s;
            s.apply(x);
            return true;
         }
      }

      return true;
   }

   private void closeBlocks() {
      this.blocks.close();
      if (this.getFocused() == this.blocks.box()) {
         this.setFocused(null);
      }
   }

   private void closePicker() {
      this.picker.close();
      if (this.getFocused() == this.picker.box()) {
         this.setFocused(null);
      }
   }

   private void scrollTo(double y) {
      int viewH = this.cy1 - this.cy0;
      int track = viewH - 4;
      int knob = Math.max(12, track * viewH / Math.max(1, this.contentH[this.slot()]));
      double k = (y - this.cy0 - 2 - knob / 2.0) / Math.max(1, track - knob);
      this.scroll[this.slot()] = (int)Math.round(Clamp.clamp(k, 0.0, 1.0) * this.maxScroll());
   }

   @Override
   protected boolean onDrag(double mouseX, double mouseY, int mouseButton, double dx, double dy) {
      if (this.blocks.drag(mouseY) || this.picker.drag(mouseX, mouseY)) {
         return true;
      }

      if (this.dragging != null) {
         this.dragging.apply(mouseX);
         return true;
      }

      if (this.scrollDrag) {
         this.scrollTo(mouseY);
         return true;
      }

      return super.onDrag(mouseX, mouseY, mouseButton, dx, dy);
   }

   @Override
   protected boolean onRelease(double mouseX, double mouseY, int mouseButton) {
      if (this.blocks.release()) {
         return true;
      }

      if (this.picker.release()) {
         if (this.colourUnsaved) {
            this.colourUnsaved = false;
            Config.get().save();
         }

         this.look.release();
         return true;
      }

      if (this.dragging != null || this.scrollDrag) {
         this.look.release();
         this.dragging = null;
         this.scrollDrag = false;
         return true;
      }

      return super.onRelease(mouseX, mouseY, mouseButton);
   }

   @Override
   protected boolean onScroll(double x, double y, double scrollX, double scrollY) {
      if (this.blocks.isOpen()) {
         this.blocks.scroll(x, y, scrollY);
         if (!this.blocks.isOpen()) {
            this.closeBlocks();
         }

         return true;
      }

      if (this.menu != null && scrollY != 0.0 && Glass.menuHeight(this.menu) > this.height) {
         this.menuFirst = scrollY > 0.0 ? Math.max(0, this.menuFirst - 1) : this.menuLast ? this.menuFirst : this.menuFirst + 1;
         return true;
      }

      if (this.menu == null && this.confirm == null && !this.picker.isOpen() && x >= this.px && x < this.px + this.pw && y >= this.cy0 && y < this.cy1) {
         int s = this.slot();
         this.scroll[s] = Math.max(0, Math.min(this.maxScroll(), this.scroll[s] - (int)Math.round(scrollY * 16.0)));
      }

      return true;
   }

   @Override
   protected boolean onChar(int codepoint, int mods) {
      if (this.blocks.isOpen() && this.getFocused() == null) {
         this.setFocused(this.blocks.box());
      }

      if (this.getFocused() == null && this.listening == null && this.menu == null && this.confirm == null && !this.picker.isOpen() && !this.blocks.isOpen() && codepoint >= 32) {
         this.setFocused(this.searchBox);
      }

      return super.onChar(codepoint, mods);
   }

   @Override
   protected boolean onKey(int keyCode, int scanCode, int modifiers) {
      if (MapScreen.tourDeaf) {
         return true;
      }

      int key = keyCode;
      if (this.blocks.isOpen()) {
         if (this.blocks.key(keyCode)) {
            this.closeBlocks();
            return true;
         }

         return super.onKey(keyCode, scanCode, modifiers);
      }

      if (this.picker.isOpen()) {
         if (ColourPicker.tab(keyCode)) {
            this.setFocused(this.picker.box());
            return true;
         }

         if (this.picker.key(keyCode)) {
            this.closePicker();
            return true;
         }

         return super.onKey(keyCode, scanCode, modifiers);
      }

      if (this.confirm != null) {
         if (Keys.escape(keyCode)) {
            this.confirm = null;
         } else if (Keys.confirm(keyCode)) {
            SettingsScreen.Confirm c = this.confirm;
            this.confirm = null;
            c.action().run();
         }

         return true;
      }

      if (this.listening != null) {
         if (key == InputConstants.KEY_ESCAPE) {
            this.listening = null;
         } else if (key == InputConstants.KEY_BACKSPACE) {
            this.bind(null, modifiers);
         } else if (!isModifier(key)) {
            this.bind(Keys.key(key), modifiers);
         }

         return true;
      }

      if (this.menu != null) {
         if (Keys.escape(keyCode)) {
            this.menu = null;
         }

         return true;
      }

      if (this.suggest.keyPressed(keyCode, scanCode, modifiers)) {
         return true;
      }

      if (Keys.confirm(keyCode) && this.getFocused() == this.filterBox) {
         this.addFilterEntry();
         return true;
      }

      if (this.naming && this.getFocused() == this.profileBox) {
         if (Keys.escape(keyCode)) {
            this.naming = false;
            this.setFocused(null);
            return true;
         } else if (Keys.confirm(keyCode)) {
            this.submitProfileName();
            return true;
         }
      }

      if (this.look.key(keyCode)) {
         return true;
      }

      if (Keys.escape(keyCode) && !this.searchBox.getValue().isEmpty()) {
         this.clearSearch();
         return true;
      }

      if (Keys.confirm(keyCode) && this.getFocused() == null) {
         this.onClose();
         return true;
      }

      return super.onKey(keyCode, scanCode, modifiers);
   }

   private void bind(InputConstants.Key key, int mods) {
      if (this.listening instanceof MapKey k) {
         k.set(key == null ? MapKey.NONE : new MapKey.Combo(key.getValue(), Keys.shortcut(mods)));
      } else if (this.listening instanceof KeyMapping m) {
         m.setKey(key == null ? InputConstants.UNKNOWN : key);
         this.keysChanged();
      }

      this.listening = null;
   }

   private static boolean isModifier(int key) {
      return key == InputConstants.KEY_LCONTROL
         || key == InputConstants.KEY_RCONTROL
         || key == InputConstants.KEY_LSHIFT
         || key == InputConstants.KEY_RSHIFT
         || key == InputConstants.KEY_LALT
         || key == InputConstants.KEY_RALT
         || key == Keys.LEFT_SUPER
         || key == Keys.RIGHT_SUPER;
   }

   private record Slider(int x, int y0, int y1, int w, int steps, IntConsumer pick) {
      boolean has(double mx, double my) {
         return mx >= this.x - 4 && mx < this.x + this.w + 4 && my >= this.y0 && my < this.y1;
      }

      void apply(double mx) {
         double k = Clamp.clamp((mx - this.x) / (double)Math.max(1, this.w - 1), 0.0, 1.0);
         this.pick.accept((int)Math.round(k * (this.steps - 1)));
      }
   }
}
