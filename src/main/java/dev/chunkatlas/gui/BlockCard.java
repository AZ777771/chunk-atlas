package dev.chunkatlas.gui;

import dev.chunkatlas.BlockSides;
import dev.chunkatlas.UiThemes;
import dev.chunkatlas.minimap.Config;
import dev.chunkatlas.port.BlockLooks;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Keys;
import dev.chunkatlas.port.Reg;
import dev.chunkatlas.port.Tex;
import dev.chunkatlas.theme.BlockSide;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

public final class BlockCard {
   private static final int COLUMNS = 8;
   private static final int CELL = BlockSide.SIDE;
   private static final int GAP = 3;
   private static final int PAD = 6;
   private static final int ROWS = 4;
   private static final int BAR = 10;
   private static final int FIELD_H = 16;
   private static final int WIDTH = PAD + COLUMNS * CELL + (COLUMNS - 1) * GAP + BAR + PAD;
   private static final int KEEP = 64;

   private final Font font;
   private final EditBox search;
   private final Map<String, Tex> pictures = new HashMap<>();
   private List<String> cubes;
   private List<String> ids = List.of();
   private int generation = -1;
   private boolean open;
   private boolean typing;
   private boolean held;
   private String chosen = "";
   private Consumer<String> listener = id -> {
   };
   private int x;
   private int y;
   private int first;

   public BlockCard(Font font) {
      this.font = font;
      this.search = new TextBox(font, 0, 0, WIDTH - 2 * PAD, FIELD_H, Component.translatable("chunkatlas.settings.search"));
      this.search.setMaxLength(40);
      this.search.setHint(Component.translatable("chunkatlas.settings.search"));
      this.search.setResponder(this::typed);
      this.search.visible = false;
   }

   public EditBox box() {
      return this.search;
   }

   public boolean isOpen() {
      return this.open;
   }

   private static int height() {
      return PAD + FIELD_H + GAP + ROWS * CELL + (ROWS - 1) * GAP + PAD;
   }

   private int more() {
      return Math.max(0, (this.ids.size() + COLUMNS - 1) / COLUMNS - ROWS);
   }

   private void scrollTo(int line) {
      int first = COLUMNS * Math.max(0, Math.min(this.more(), line));
      if (first != this.first) {
         this.first = first;
         this.trim();
      }
   }

   private int barX() {
      return this.x + WIDTH - PAD - 4;
   }

   private int track() {
      return ROWS * CELL + (ROWS - 1) * GAP;
   }

   private int knob() {
      return Math.max(12, this.track() * ROWS / (ROWS + this.more()));
   }

   private boolean overBar(double mx, double my) {
      return this.more() > 0 && Glass.over((int)mx, (int)my, this.barX() - 4, this.cellY(0), BAR, this.track());
   }

   public boolean drag(double my) {
      if (!this.held) {
         return false;
      }

      this.scrollTo((int)Math.round((my - this.cellY(0) - this.knob() / 2.0) / Math.max(1, this.track() - this.knob()) * this.more()));
      return true;
   }

   public boolean release() {
      boolean was = this.held;
      this.held = false;
      return was;
   }

   public void open(String chosen, int ax, int ay, int aw, int ah, int sw, int sh, Consumer<String> onChoose) {
      this.open = true;
      this.chosen = chosen;
      this.listener = onChoose;
      this.typing = true;
      this.search.setValue("");
      this.typing = false;
      this.list();
      this.x = Math.max(2, Math.min(sw - WIDTH - 2, ax + aw - WIDTH));
      int h = height();
      this.y = ay + ah + 3 + h <= sh - 2 ? ay + ah + 3 : Math.max(2, ay - 3 - h);
      this.search.setX(this.x + PAD);
      this.search.setY(this.y + PAD);
      this.search.setWidth(WIDTH - 2 * PAD);
      this.search.visible = true;
   }

   public void close() {
      this.open = false;
      this.held = false;
      this.search.visible = false;
      this.search.setFocused(false);
   }

   public void free() {
      this.close();
      this.forget();
      this.cubes = null;
   }

   private void list() {
      if (this.cubes == null) {
         this.cubes = BlockSides.cubes();
      }

      String text = this.search.getValue();
      this.ids = BlockSides.matching(text, this.cubes);
      if (text.isBlank() && this.ids.contains(this.chosen) && !BlockSides.choices().contains(this.chosen)) {
         this.ids.remove(this.chosen);
         this.ids.add(0, this.chosen);
      }

      this.first = 0;
      this.trim();
   }

   private void typed(String text) {
      if (!this.typing) {
         this.list();
      }
   }

   private int cellX(int i) {
      return this.x + PAD + i % COLUMNS * (CELL + GAP);
   }

   private int cellY(int i) {
      return this.y + PAD + FIELD_H + GAP + i / COLUMNS * (CELL + GAP);
   }

   private int at(double mx, double my) {
      for (int i = 0; i < ROWS * COLUMNS; i++) {
         if (this.first + i < this.ids.size() && Glass.over((int)mx, (int)my, this.cellX(i), this.cellY(i), CELL, CELL)) {
            return this.first + i;
         }
      }

      return -1;
   }

   public boolean click(double mx, double my) {
      if (!this.open) {
         return false;
      }

      if (mx < this.x || mx >= this.x + WIDTH || my < this.y || my >= this.y + height()) {
         this.close();
         return true;
      }

      if (Glass.over((int)mx, (int)my, this.search.getX(), this.search.getY(), this.search.getWidth(), this.search.getHeight())) {
         return false;
      }

      if (this.overBar(mx, my)) {
         this.held = true;
         return this.drag(my);
      }

      int i = this.at(mx, my);
      if (i >= 0 && !this.ids.get(i).equals(this.chosen)) {
         this.chosen = this.ids.get(i);
         this.listener.accept(this.chosen);
      }

      return true;
   }

   public void scroll(double mx, double my, double notches) {
      if (!this.open) {
         return;
      }

      if (mx < this.x || mx >= this.x + WIDTH || my < this.y || my >= this.y + height()) {
         this.close();
         return;
      }

      this.scrollTo(this.first / COLUMNS - (int)Math.signum(notches));
   }

   public boolean key(int keyCode) {
      if (this.open && Keys.escape(keyCode)) {
         this.close();
         return true;
      }

      return false;
   }

   private static Tex made(String id) {
      BlockLooks.Picture picture = BlockSides.of(id);
      if (picture == null) {
         return null;
      }

      int[] side = BlockSide.square(picture.width(), picture.height(), picture.argb());
      Tex tex = Tex.create("Chunk Atlas frame block", CELL, CELL);
      for (int i = 0; i < side.length; i++) {
         tex.set(i % CELL, i / CELL, side[i]);
      }

      tex.upload();
      return tex;
   }

   private void forget() {
      this.pictures.values().forEach(t -> {
         if (t != null) {
            t.close();
         }
      });
      this.pictures.clear();
   }

   private void trim() {
      if (this.pictures.size() > KEEP) {
         this.forget();
      }
   }

   private Tex picture(String id) {
      if (this.generation != UiThemes.generation()) {
         this.forget();
         this.generation = UiThemes.generation();
      }

      if (!this.pictures.containsKey(id)) {
         this.pictures.put(id, made(id));
      }

      return this.pictures.get(id);
   }

   public void draw(Gfx g, int mouseX, int mouseY, float partial) {
      if (!this.open) {
         return;
      }

      g.layer();
      UiPieces.MENU.draw(g, this.x, this.y, WIDTH, height());
      int hover = this.at(mouseX, mouseY);
      for (int i = 0; i < ROWS * COLUMNS && this.first + i < this.ids.size(); i++) {
         String id = this.ids.get(this.first + i);
         int px = this.cellX(i);
         int py = this.cellY(i);
         Tex tex = this.picture(id);
         if (tex != null) {
            g.blit(tex, px, py, 0, 0, CELL, CELL, CELL, CELL);
         }

         if (id.equals(this.chosen)) {
            g.outline(px - 1, py - 1, CELL + 2, CELL + 2, Ui.WHITE);
         } else if (this.first + i == hover) {
            g.outline(px - 1, py - 1, CELL + 2, CELL + 2, Glass.HOVER_EDGE);
         }
      }

      if (this.more() > 0) {
         int at = this.cellY(0) + (this.track() - this.knob()) * (this.first / COLUMNS) / this.more();
         Glass.scrollbar(g, this.barX(), this.cellY(0), this.track(), at, this.knob(), this.held || this.overBar(mouseX, mouseY));
      }

      g.widget(this.search, mouseX, mouseY, partial);
      if (hover >= 0) {
         g.tooltip(this.font, Component.literal(Reg.blockName(this.ids.get(hover))), mouseX, mouseY);
      }
   }

   public void fill(Gfx g, String id, int cx, int cy, int cw, int ch) {
      Tex tex = this.picture(id);
      if (tex == null) {
         tex = this.picture(Config.FRAME_BLOCK);
      }

      if (tex == null) {
         g.fill(cx, cy, cx + cw, cy + ch, Glass.FIELD);
         return;
      }

      for (int dy = 0; dy < ch; dy += CELL) {
         for (int dx = 0; dx < cw; dx += CELL) {
            g.blit(tex, cx + dx, cy + dy, 0, 0, Math.min(CELL, cw - dx), Math.min(CELL, ch - dy), CELL, CELL);
         }
      }
   }
}
