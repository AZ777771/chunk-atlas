package dev.chunkatlas.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.chunkatlas.ChunkAtlas;
import dev.chunkatlas.engine.OutsideFiles;
import dev.chunkatlas.port.AtlasScreen;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Keys;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class OutsideCard extends AtlasScreen {
   private static final int CARD_W = 300;
   private static final int PAD = 13;
   private static final int ROW = 16;
   private final Minecraft mc = Minecraft.getInstance();
   private final MapScreen map;
   private final OutsideView.Found found;
   private final List<Ui.Hit> hits = new ArrayList<>();
   private volatile int chunks = -1;
   private volatile boolean done;

   OutsideCard(MapScreen map, OutsideView.Found found) {
      super(Component.translatable("chunkatlas.open.title"));
      this.map = map;
      this.found = found;
      Thread t = new Thread(() -> this.chunks = found.files().chunks(() -> this.done), "Chunk Atlas chunk count");
      t.setDaemon(true);
      t.start();
   }

   private void view() {
      this.done = true;
      Game.open(this.mc, this.found.map(this.map));
   }

   private void importChunks() {
      this.done = true;
      this.map.importFrom(this.found);
   }

   @Override
   public void onClose() {
      Game.open(this.mc, this.map);
   }

   @Override
   public void removed() {
      if (!this.done) {
         this.done = true;
         OutsideView.close(this.found.files(), ChunkAtlas.home(), null);
      }
   }

   @Override
   public boolean isPauseScreen() {
      return Ui.pausesWithMap();
   }

   @Override
   protected boolean onKey(int keyCode, int scanCode, int modifiers) {
      if (MapScreen.tourDeaf) {
         return true;
      }

      if (Keys.confirm(keyCode)) {
         if (this.map.noImport(this.found.files()) == null) {
            this.importChunks();
         }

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

   private void row(Gfx g, int left, int right, int y, String what, String value) {
      g.text(this.font, what, left, y, Glass.LABEL);
      g.text(this.font, value, right - this.font.width(value), y, Ui.WHITE);
   }

   @Override
   protected void draw(Gfx g, int mouseX, int mouseY, float partial) {
      this.map.drawUnder(g, partial);
      UiPieces.BACKDROP.draw(g, 0, 0, this.width, this.height);
      this.hits.clear();
      OutsideFiles f = this.found.files();
      int cardW = Math.min(this.width - 20, CARD_W);
      int h = PAD + 20 + 2 * ROW + 12 + Glass.BUTTON_H + PAD;
      int cardX = (this.width - cardW) / 2;
      int y = Math.max(10, (this.height - h) / 2);
      int left = cardX + PAD;
      int right = cardX + cardW - PAD;
      Glass.card(g, cardX, y, cardW, h);
      y += PAD;
      g.text(this.font, Ui.fit(this.font, OutsideView.name(f), right - left), left, y, Ui.WHITE);
      y += 20;
      String version = Ui.version(f.version());
      int dims = f.layout().dimensions().size();
      this.row(g, left, right, y, Ui.t(f.world() ? "chunkatlas.open.world" : "chunkatlas.open.region_files"), !f.world() ? version : version + ", " + Ui.plural("chunkatlas.open.dimensions", dims));
      y += ROW;
      this.row(g, left, right, y, Ui.t("chunkatlas.open.chunks"), this.chunks < 0 ? "…" : Ui.count(this.chunks));
      y += ROW + 12;
      String no = Ui.t("chunkatlas.confirm.cancel");
      String view = Ui.t("chunkatlas.open.view");
      String yes = Ui.t("chunkatlas.open.import");
      String why = this.map.noImport(f);
      int nw = Math.max(60, this.font.width(no) + 18);
      int vw = Math.max(60, this.font.width(view) + 18);
      int yw = Math.max(60, this.font.width(yes) + 18);
      Glass.button(g, this.font, this.hits, right - yw, y, yw, Glass.BUTTON_H, yes, ButtonKind.MAIN, mouseX, mouseY, why == null ? this::importChunks : null);
      Glass.button(g, this.font, this.hits, right - yw - 8 - vw, y, vw, Glass.BUTTON_H, view, ButtonKind.NORMAL, mouseX, mouseY, this::view);
      Glass.button(g, this.font, this.hits, right - yw - 8 - vw - 8 - nw, y, nw, Glass.BUTTON_H, no, ButtonKind.NORMAL, mouseX, mouseY, this::onClose);
      if (why != null && Glass.over(mouseX, mouseY, right - yw, y, yw, Glass.BUTTON_H)) {
         g.tooltip(this.font, Glass.tip(why, null), mouseX, mouseY);
      }

      super.draw(g, mouseX, mouseY, partial);
   }

   boolean tourCounted() {
      return this.chunks >= 0;
   }

   void tourImport() {
      this.importChunks();
   }
}
