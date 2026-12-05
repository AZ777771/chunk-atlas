package dev.chunkatlas.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.chunkatlas.Settings;
import dev.chunkatlas.engine.PictureSize;
import dev.chunkatlas.port.AtlasScreen;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Keys;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class PictureScreen extends AtlasScreen {
   private static final int CARD_W = 330;
   private static final int BUTTON_W = 110;

   private final Minecraft mc = Minecraft.getInstance();
   private final MapScreen map;
   private PictureView view;
   private final List<Ui.Hit> hits = new ArrayList<>();

   PictureScreen(MapScreen map) {
      super(Component.translatable("chunkatlas.picture.save"));
      this.map = map;
      this.view = map.pictureView();
   }

   private int cardW() {
      return Math.min(this.width - 20, CARD_W);
   }

   private int cardH() {
      return 14 + 12 + 10 + Glass.segmentsHeight() + 10 + 10 + Glass.segmentsHeight() + 10 + 10 + Glass.segmentsHeight() + 10 + 8 + 10 + 11 + 10 + 20 + 14;
   }

   private int area() {
      int a = Settings.pictureArea();
      return a == 2 && !this.map.pictureHasSelection() ? 0 : a;
   }

   private PictureSize size() {
      return this.map.pictureSize(this.area(), Settings.pictureScale(), this.view);
   }

   private boolean canGo() {
      PictureSize s = this.size();
      return s != null && s.fits();
   }

   private void go() {
      if (this.canGo()) {
         int area = this.area();
         Game.open(this.mc, this.map);
         this.map.savePicture(area, Settings.pictureScale(), Settings.pictureMarks(), this.view);
      }
   }

   @Override
   protected boolean onKey(int keyCode, int scanCode, int modifiers) {
      if (Keys.confirm(keyCode)) {
         this.go();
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
   public void onClose() {
      Game.open(this.mc, this.map);
   }

   @Override
   public boolean isPauseScreen() {
      return Ui.pausesWithMap();
   }

   @Override
   protected void draw(Gfx g, int mouseX, int mouseY, float partial) {
      this.map.drawUnder(g, partial);
      UiPieces.BACKDROP.draw(g, 0, 0, this.width, this.height);
      this.hits.clear();
      int cardW = this.cardW();
      int h = this.cardH();
      int cardX = (this.width - cardW) / 2;
      int y = Math.max(10, (this.height - h) / 2);
      Glass.card(g, cardX, y, cardW, h);
      int left = cardX + 16;
      int right = cardX + cardW - 16;
      int top = y;
      y += 14;
      g.centered(this.font, Component.literal(Ui.t("chunkatlas.picture.save")).withStyle(ChatFormatting.BOLD), this.width / 2, y, Ui.WHITE);
      y += 22;

      g.text(this.font, Ui.t("chunkatlas.settings.view"), left, y, Glass.NOTE);
      y += 10;
      PictureView[] views = PictureView.values();
      String[] names = new String[views.length];
      boolean[] usable = new boolean[views.length];
      for (int n = 0; n < views.length; n++) {
         names[n] = Ui.t(views[n].label);
         usable[n] = views[n].usable();
      }

      Glass.segments(g, this.font, this.hits, left, y, names, this.view.ordinal(), usable, n -> this.view = views[n], mouseX, mouseY, false);
      y += Glass.segmentsHeight() + 10;

      g.text(this.font, Ui.t("chunkatlas.picture.area"), left, y, Glass.NOTE);
      y += 10;
      String[] areas = {Ui.t("chunkatlas.picture.area.all"), Ui.t("chunkatlas.picture.area.view"), Ui.t("chunkatlas.picture.area.selection")};
      Glass.segments(g, this.font, this.hits, left, y, areas, this.area(), new boolean[]{true, true, this.map.pictureHasSelection()}, Settings::pictureArea, mouseX, mouseY, false);
      y += Glass.segmentsHeight() + 10;

      g.text(this.font, Ui.t("chunkatlas.picture.scale"), left, y, Glass.NOTE);
      y += 10;
      String[] scales = {Ui.t("chunkatlas.picture.scale.fit"), Ui.t("chunkatlas.picture.scale.shown"), "1", "2", "4", "8"};
      boolean[] all = {true, true, true, true, true, true};
      Glass.segments(g, this.font, this.hits, left, y, scales, Settings.pictureScale(), all, Settings::pictureScale, mouseX, mouseY, false);
      y += Glass.segmentsHeight() + 10;

      boolean marks = Settings.pictureMarks();
      Glass.check(g, this.font, this.hits, left, y, Ui.t("chunkatlas.picture.marks"), marks, () -> Settings.pictureMarks(!marks));
      y += 18;

      PictureSize size = this.size();
      if (size != null) {
         boolean fits = size.fits();
         String line = fits ? size.width() + " × " + size.height() : Ui.t("chunkatlas.picture.too_big", PictureSize.MAX_SIDE);
         g.text(this.font, this.font.plainSubstrByWidth(line, cardW - 32), left, y, fits ? Ui.GREY : Ui.YELLOW);
      }

      int by = top + h - 14 - 20;
      String yes = Ui.t("chunkatlas.picture.go");
      String no = Ui.t("chunkatlas.confirm.cancel");
      int yw = Math.max(BUTTON_W, this.font.width(yes) + 24);
      int nw = Math.max(80, this.font.width(no) + 24);
      Glass.button(g, this.font, this.hits, right - yw, by, yw, Glass.BUTTON_H, yes, ButtonKind.MAIN, mouseX, mouseY, this.canGo() ? this::go : null);
      Glass.button(g, this.font, this.hits, right - yw - 8 - nw, by, nw, Glass.BUTTON_H, no, ButtonKind.NORMAL, mouseX, mouseY, this::onClose);
      super.draw(g, mouseX, mouseY, partial);
   }

   PictureView tourView() {
      return this.view;
   }

   void tourPick(int view) {
      this.view = PictureView.values()[view];
   }

   String tourSize() {
      PictureSize size = this.size();
      return size == null ? "none" : size.width() + " x " + size.height();
   }

   void tourGo() {
      this.go();
   }
}
