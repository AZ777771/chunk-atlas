package dev.chunkatlas.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.chunkatlas.port.AtlasScreen;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Keys;
import dev.chunkatlas.theme.Drawn;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class LookHours extends AtlasScreen {
   private static final int COLUMNS = 6;
   private static final int CELL_W = 44;
   private static final int GAP = 2;
   private final Screen parent;
   private final MapScreen map;
   private final LookTab look;
   private final List<Ui.Hit> hits = new ArrayList<>();

   LookHours(Screen parent, MapScreen map, LookTab look) {
      super(Component.translatable("chunkatlas.look.hours"));
      this.parent = parent;
      this.map = map;
      this.look = look;
   }

   @Override
   public void onClose() {
      Game.open(Minecraft.getInstance(), this.parent);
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

   @Override
   protected void draw(Gfx g, int mouseX, int mouseY, float partial) {
      this.hits.clear();
      if (this.map != null) {
         this.map.drawUnder(g, partial);
         g.layer();
      }

      UiPieces.BACKDROP.draw(g, 0, 0, this.width, this.height);
      double[] there = this.look.times();
      TreeSet<Double> all = new TreeSet<>();
      all.add(-1.0);
      for (int i = 0; i < 24; i++) {
         all.add((double)i);
      }

      TreeSet<Double> has = new TreeSet<>();
      for (double t : there) {
         has.add(t);
      }

      all.addAll(has);
      int cell = Glass.CONTROL_H + GAP;
      int rows = (all.size() + COLUMNS - 1) / COLUMNS;
      int w = COLUMNS * (CELL_W + GAP) - GAP + 20;
      int h = 24 + rows * cell + 8 + Glass.BUTTON_H + 8;
      int x = (this.width - w) / 2;
      int y = Math.max(2, (this.height - h) / 2);
      Glass.card(g, x, y, w, h);
      g.text(this.font, this.title.getString(), x + 10, y + 9, Ui.WHITE);
      int i = 0;
      for (double hour : all) {
         boolean on = has.contains(hour);
         boolean last = on && (there.length == 1 || hour >= 0.0 && has.tailSet(0.0).size() == 1);
         this.cell(g, x + 10 + i % COLUMNS * (CELL_W + GAP), y + 24 + i / COLUMNS * cell, LookTab.hour(hour), on, mouseX, mouseY, last ? null : () -> this.look.hour(hour, !on));
         i++;
      }

      String done = Ui.t("gui.done");
      int bw = this.font.width(done) + 40;
      Glass.button(g, this.font, this.hits, x + w - 10 - bw, y + h - 8 - Glass.BUTTON_H, bw, Glass.BUTTON_H, done, ButtonKind.NORMAL, mouseX, mouseY, this::onClose);
      super.draw(g, mouseX, mouseY, partial);
   }

   private void cell(Gfx g, int x, int y, String text, boolean on, int mouseX, int mouseY, Runnable action) {
      boolean over = action != null && Glass.over(mouseX, mouseY, x, y, CELL_W, Glass.CONTROL_H);
      Drawn piece = on ? UiPieces.SEGMENT : over ? UiPieces.SEGMENT_HOVER : UiPieces.SEGMENT_IDLE;
      piece.draw(g, x, y, CELL_W, Glass.CONTROL_H);
      if (on) {
         UiPieces.UNDERLINE.draw(g, x, y + Glass.CONTROL_H - 2, CELL_W, 2);
      }

      g.text(this.font, text, x + (CELL_W - this.font.width(text)) / 2, y + (Glass.CONTROL_H - 8) / 2, piece.text, piece.shadow);
      if (action != null) {
         this.hits.add(new Ui.Hit(x, y, x + CELL_W, y + Glass.CONTROL_H, action));
      }
   }

   @Override
   protected boolean onClick(double x, double y, int button, boolean doubleClick) {
      if (button == InputConstants.MOUSE_BUTTON_LEFT && !MapScreen.tourDeaf) {
         for (Ui.Hit h : new ArrayList<>(this.hits)) {
            if (h.has(x, y)) {
               h.action().run();
               break;
            }
         }
      }

      return true;
   }

   @Override
   protected boolean onKey(int keyCode, int scanCode, int modifiers) {
      if (Keys.confirm(keyCode)) {
         this.onClose();
         return true;
      }

      return super.onKey(keyCode, scanCode, modifiers);
   }
}
