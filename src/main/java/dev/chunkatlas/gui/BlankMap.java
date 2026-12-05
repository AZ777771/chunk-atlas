package dev.chunkatlas.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.chunkatlas.ChunkAtlas;
import dev.chunkatlas.engine.Background;
import dev.chunkatlas.engine.RecentFiles;
import dev.chunkatlas.port.AtlasScreen;
import dev.chunkatlas.port.FileDialogs;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Keys;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

public final class BlankMap extends AtlasScreen {
   private static final int REGION = 64;
   private static final int GAP = 8;
   private static final int ROWS_W = 280;
   private static final int ROW_STEP = 22;
   private static final int ABOVE = 116;
   private final Minecraft mc = Minecraft.getInstance();
   private final Screen parent;
   private final List<Ui.Hit> hits = new ArrayList<>();
   private List<RecentFiles.Entry> recent = List.of();
   private int reading;
   private boolean busy;
   private volatile int percent;
   private String problem;

   public BlankMap(Screen parent) {
      super(Component.translatable("chunkatlas.map.title"));
      this.parent = parent;
   }

   @Override
   protected void init() {
      Glass.fitMap(this.mc.getWindow());
      this.recent = RecentFiles.load(ChunkAtlas.home());
   }

   @Override
   public void removed() {
      this.stop();
   }

   private void stop() {
      this.reading++;
      this.busy = false;
   }

   @Override
   public void onClose() {
      Game.open(this.mc, MapScreen.backTo(this.parent));
   }

   @Override
   public boolean isPauseScreen() {
      return Ui.pausesWithMap();
   }

   private void pickWorld() {
      FileDialogs.folder(this.mc, Ui.t("chunkatlas.open.open_world"), this::picked);
   }

   private void pickRegions() {
      FileDialogs.files(this.mc, Ui.t("chunkatlas.open.open_regions"), Ui.t("chunkatlas.open.kinds"), List.of("mca", "zip"), this::picked);
   }

   private void picked(List<Path> paths) {
      if (!paths.isEmpty() && Game.screen(this.mc) == this) {
         this.onFilesDrop(paths);
      }
   }

   @Override
   public void onFilesDrop(List<Path> dropped) {
      if (this.busy) {
         return;
      }

      int mine = ++this.reading;
      this.busy = true;
      this.percent = 0;
      this.problem = null;
      OutsideView.read(dropped, p -> this.percent = p, () -> mine != this.reading, found -> Game.open(this.mc, found.map(this)), why -> {
         this.busy = false;
         this.problem = why;
      });
   }

   private void open(RecentFiles.Entry e) {
      if (Files.exists(e.path())) {
         this.onFilesDrop(e.paths());
      } else {
         this.problem = Ui.t("chunkatlas.open.gone", String.valueOf(e.path().getFileName()));
         this.recent = this.recent.stream().filter(r -> r != e).toList();
         Background.start(() -> RecentFiles.forget(ChunkAtlas.home(), e));
      }
   }

   @Override
   protected boolean onKey(int keyCode, int scanCode, int modifiers) {
      if (MapScreen.tourDeaf) {
         return true;
      }

      if (Keys.escape(keyCode) && this.busy) {
         this.stop();
         return true;
      }

      return super.onKey(keyCode, scanCode, modifiers);
   }

   @Override
   protected boolean onClick(double mouseX, double mouseY, int mouseButton, boolean doubleClick) {
      if (MapScreen.tourDeaf) {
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

      return super.onClick(mouseX, mouseY, mouseButton, doubleClick);
   }

   @Override
   protected void drawBackground(Gfx g, int mouseX, int mouseY, float partial) {
      g.fill(0, 0, this.width, this.height, MapInk.NOT_MADE);
      for (int x = 0; x < this.width; x += REGION) {
         g.fill(x, 0, x + 1, this.height, MapInk.GRID);
      }

      for (int y = 0; y < this.height; y += REGION) {
         g.fill(0, y, this.width, y + 1, MapInk.GRID);
      }
   }

   @Override
   protected void draw(Gfx g, int mouseX, int mouseY, float partial) {
      this.hits.clear();
      List<Component> tip = this.drawControls(g, mouseX, mouseY);
      int mid = this.width / 2;
      int y = Math.max(Glass.MARGIN + Glass.tabsHeight() + 6, this.height / 2 - 98);
      int rows = y + ABOVE;
      Glass.icon(g, "folder", mid - Glass.ICON / 2, y, Glass.ICON, Glass.tint(Ui.WHITE));
      String drop = Ui.t("chunkatlas.open.drop");
      Glass.plain(g, this.font, drop, mid - this.font.width(drop) / 2, y + 26, Ui.WHITE);
      String world = Ui.t("chunkatlas.open.open_world");
      String regions = Ui.t("chunkatlas.open.open_regions");
      int bw = Math.max(this.font.width(world), this.font.width(regions)) + 12;
      Glass.button(g, this.font, this.hits, mid - GAP / 2 - bw, y + 46, bw, Glass.BUTTON_H, world, ButtonKind.NORMAL, mouseX, mouseY, this.busy ? null : this::pickWorld);
      Glass.button(g, this.font, this.hits, mid + GAP / 2, y + 46, bw, Glass.BUTTON_H, regions, ButtonKind.NORMAL, mouseX, mouseY, this.busy ? null : this::pickRegions);
      String said = this.busy ? Ui.t("chunkatlas.open.reading") + (this.percent > 0 ? "  " + this.percent + "%" : "") : this.problem;
      if (said != null) {
         int at = y + 46 + Glass.BUTTON_H + 5;
         for (FormattedText part : this.font.getSplitter().splitLines(said, Math.min(this.width - 24, 2 * ROWS_W), Style.EMPTY)) {
            String line = part.getString().strip();
            Ui.chip(g, this.font, line, mid - Ui.chipWidth(this.font, line) / 2, at, this.busy ? Ui.WHITE : Ui.YELLOW);
            at += Glass.CHIP_H + 1;
         }
      }

      int n = Math.min(this.recent.size(), (this.height - Glass.MARGIN - rows) / ROW_STEP);
      if (n > 0) {
         this.drawRecent(g, n, rows, mouseX, mouseY);
      }

      if (tip != null) {
         g.tooltip(this.font, tip, mouseX, mouseY);
      }

      super.draw(g, mouseX, mouseY, partial);
   }

   private void drawRecent(Gfx g, int n, int top, int mouseX, int mouseY) {
      int w = Math.min(ROWS_W, this.width - 2 * (Glass.MARGIN + Glass.barWidth() + 6));
      int x = (this.width - w) / 2;
      int kindX = x + w * 13 / 28;
      Glass.plain(g, this.font, Ui.t("chunkatlas.open.recent"), x + 9, top - 16, Glass.QUIET);
      for (int i = 0; i < n; i++) {
         RecentFiles.Entry e = this.recent.get(i);
         int y = top + i * ROW_STEP;
         if (!this.busy) {
            if (Glass.over(mouseX, mouseY, x, y, w, ROW_STEP - 2)) {
               UiPieces.ROW_HOVER.draw(g, x, y, w, ROW_STEP - 2);
            }

            this.hits.add(new Ui.Hit(x, y, x + w, y + ROW_STEP - 2, () -> this.open(e)));
         }

         String more = e.world() || e.count() < 2 ? "" : " + " + (e.count() - 1);
         String name = Ui.fit(this.font, e.name(), kindX - x - 9 - 10 - this.font.width(more)) + more;
         String version = Ui.version(e.version());
         Glass.plain(g, this.font, name, x + 9, y + 6, Ui.WHITE);
         Glass.plain(g, this.font, Ui.t(e.world() ? "chunkatlas.open.world" : "chunkatlas.open.region_files"), kindX, y + 6, Glass.QUIET);
         Glass.plain(g, this.font, version, x + w - 9 - this.font.width(version), y + 6, Glass.QUIET);
      }
   }

   private List<Component> drawControls(Gfx g, int mouseX, int mouseY) {
      List<Component> tip = null;
      if (dev.chunkatlas.Settings.editMode()) {
         String[] modes = {Ui.t("chunkatlas.map.mode.map"), Ui.t("chunkatlas.map.mode.edit")};
         int over = Glass.tabs(g, this.font, this.hits, Glass.tabsLeft(), Glass.tabsTop(), modes, 0, new boolean[]{true, false}, i -> {
         }, mouseX, mouseY, false);
         tip = over == 1 ? Glass.tip(Ui.t("chunkatlas.open.first"), null) : null;
      }

      Glass.Bar column = new Glass.Bar(true).floating();
      column.tile("layers", first("chunkatlas.map.layers"), false, Ui.WHITE, null);
      column.tile("cave", first("chunkatlas.map.cave"), false, Ui.WHITE, null);
      column.tile("seed", first("chunkatlas.seed.pill"), false, Ui.WHITE, null);
      column.tile("dimension", first("chunkatlas.open.dimension"), false, Ui.WHITE, null);
      List<Component> t = column.draw(g, this.font, this.hits, this.width - Glass.MARGIN - column.width(this.font), Glass.MARGIN, mouseX, mouseY, false);
      tip = t != null ? t : tip;
      Glass.Bar lower = new Glass.Bar(true).floating();
      lower.tile("settings", Glass.tip(Ui.t("chunkatlas.settings.open"), null), false, Ui.WHITE, () -> Game.open(this.mc, new SettingsScreen(this)));
      t = lower.draw(
         g, this.font, this.hits, this.width - Glass.MARGIN - lower.width(this.font), this.height - Glass.MARGIN - lower.height(this.font), mouseX, mouseY, false
      );
      return t != null ? t : tip;
   }

   private static List<Component> first(String key) {
      return Glass.tip2(Ui.t(key), Ui.t("chunkatlas.open.first"));
   }
}
