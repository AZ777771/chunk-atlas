package dev.chunkatlas.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.chunkatlas.engine.ColourMath;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Keys;
import dev.chunkatlas.port.Tex;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;

public final class ColourPicker {
   public static final int OUTER = 72;
   public static final int BAND = 8;
   public static final int SQUARE = 38;
   private static final int PAD = 6;
   private static final int SWATCH = 10;
   private static final int GAP = 2;
   private static final int CHIP_H = 16;
   private static final int SIDE_W = 4 * SWATCH + 3 * GAP;
   private static final int WIDTH = PAD + OUTER + 8 + SIDE_W + PAD;
   private static final int HEIGHT = PAD + OUTER + 4 + 16 + PAD;
   private static final int INNER = OUTER / 2 - BAND;
   private static final int BOX_W = OUTER + 8 + SIDE_W;

   private enum Drag { NONE, RING, SQUARE }

   private static Tex ring;
   private static Tex square;
   private static int squareHue = -1;

   private final Font font;
   private final EditBox hex;
   private final DyeColor[] dyes = DyeColor.values();
   private boolean open;
   private int opened;
   private IntConsumer listener = rgb -> {
   };
   private double hue;
   private double sat;
   private double bright;
   private int rgb;
   private Drag drag = Drag.NONE;
   private boolean typing;
   private int x;
   private int y;

   public ColourPicker(Font font) {
      this.font = font;
      this.hex = new TextBox(font, 0, 0, BOX_W, 16, Component.translatable("chunkatlas.waypoints.hex"));
      this.hex.setHint(Component.translatable("chunkatlas.waypoints.hex"));
      this.hex.setMaxLength(7);
      this.hex.setResponder(this::typed);
      this.hex.visible = false;
   }

   public EditBox box() {
      return this.hex;
   }

   public boolean isOpen() {
      return this.open;
   }

   public boolean dragging() {
      return this.drag != Drag.NONE;
   }

   public int rgb() {
      return this.rgb;
   }

   public void open(int rgb, int ax, int ay, int aw, int ah, int sw, int sh, IntConsumer onChange) {
      this.open = true;
      this.opened = rgb & 0xFFFFFF;
      this.listener = onChange;
      this.drag = Drag.NONE;
      this.set(this.opened);
      this.x = Math.max(2, Math.min(sw - WIDTH - 2, ax + aw - WIDTH));
      this.y = ay + ah + 3 + HEIGHT <= sh - 2 ? ay + ah + 3 : Math.max(2, ay - 3 - HEIGHT);
      this.hex.setX(this.ringX());
      this.hex.setY(this.ringY() + OUTER + 4);
      this.hex.setWidth(BOX_W);
      this.hex.visible = true;
   }

   public void close() {
      this.open = false;
      this.drag = Drag.NONE;
      this.hex.visible = false;
      this.hex.setFocused(false);
   }

   public void cancel() {
      if (this.open) {
         this.listener.accept(this.opened);
      }

      this.close();
   }

   private void set(int value) {
      this.rgb = value & 0xFFFFFF;
      double[] hsv = ColourMath.toHsv(this.rgb);
      if (hsv[1] > 0.0 && hsv[2] > 0.0) {
         this.hue = hsv[0];
      }

      if (hsv[2] > 0.0) {
         this.sat = hsv[1];
      }

      this.bright = hsv[2];
      this.showHex();
   }

   private void showHex() {
      this.typing = true;
      this.hex.setValue(ColourMath.hex(this.rgb));
      this.hex.setTextColor(Ui.WHITE);
      this.typing = false;
   }

   private void typed(String text) {
      if (this.typing) {
         return;
      }

      int value = ColourMath.parseHex(text);
      if (value == ColourMath.INVALID) {
         this.hex.setTextColor(Ui.YELLOW);
         return;
      }

      this.hex.setTextColor(Ui.WHITE);
      int was = this.rgb;
      this.set(value);
      this.typing = true;
      this.hex.setValue(text);
      this.typing = false;
      if (this.rgb != was) {
         this.listener.accept(this.rgb);
      }
   }

   private void picked() {
      this.rgb = ColourMath.fromHsv(this.hue, this.sat, this.bright);
      this.showHex();
      this.listener.accept(this.rgb);
   }

   private int ringX() {
      return this.x + PAD;
   }

   private int ringY() {
      return this.y + PAD;
   }

   private int squareX() {
      return this.ringX() + (OUTER - SQUARE) / 2;
   }

   private int squareY() {
      return this.ringY() + (OUTER - SQUARE) / 2;
   }

   private int sideX() {
      return this.ringX() + OUTER + 8;
   }

   private int swatchX(int i) {
      return this.sideX() + i % 4 * (SWATCH + GAP);
   }

   private int swatchY(int i) {
      return this.ringY() + CHIP_H + 6 + i / 4 * (SWATCH + GAP);
   }

   private boolean inside(double mx, double my) {
      return mx >= this.x && mx < this.x + WIDTH && my >= this.y && my < this.y + HEIGHT;
   }

   public boolean click(double mx, double my) {
      if (!this.open) {
         return false;
      }

      if (!this.inside(mx, my)) {
         this.close();
         return true;
      }

      if (mx >= this.hex.getX() && mx < this.hex.getX() + this.hex.getWidth() && my >= this.hex.getY() && my < this.hex.getY() + this.hex.getHeight()) {
         return false;
      }

      double dx = mx - (this.ringX() + OUTER / 2.0);
      double dy = my - (this.ringY() + OUTER / 2.0);
      switch (ColourMath.partAt(dx, dy, OUTER / 2.0, INNER, SQUARE)) {
         case RING -> {
            this.drag = Drag.RING;
            this.drag(mx, my);
            return true;
         }
         case SQUARE -> {
            this.drag = Drag.SQUARE;
            this.drag(mx, my);
            return true;
         }
         default -> {
         }
      }

      for (int i = 0; i < this.dyes.length; i++) {
         if (Glass.over((int)mx, (int)my, this.swatchX(i), this.swatchY(i), SWATCH, SWATCH)) {
            this.set(Game.dyeRgb(this.dyes[i]));
            this.listener.accept(this.rgb);
            break;
         }
      }

      return true;
   }

   public boolean drag(double mx, double my) {
      switch (this.drag) {
         case RING -> {
            this.hue = ColourMath.ringHue(mx - (this.ringX() + OUTER / 2.0), my - (this.ringY() + OUTER / 2.0));
            this.picked();
            return true;
         }
         case SQUARE -> {
            double[] sv = ColourMath.squareSv(mx - this.squareX(), my - this.squareY(), SQUARE);
            this.sat = sv[0];
            this.bright = sv[1];
            this.picked();
            return true;
         }
         default -> {
            return false;
         }
      }
   }

   public boolean release() {
      boolean was = this.drag != Drag.NONE;
      this.drag = Drag.NONE;
      return was;
   }

   public boolean key(int keyCode) {
      if (!this.open) {
         return false;
      }

      if (Keys.escape(keyCode)) {
         this.cancel();
         return true;
      }

      if (Keys.confirm(keyCode)) {
         this.close();
         return true;
      }

      return false;
   }

   public static boolean tab(int keyCode) {
      return keyCode == InputConstants.KEY_TAB;
   }

   public int[] tourRingAt(double hueTurn) {
      double a = hueTurn * 2.0 * Math.PI;
      double r = (OUTER / 2.0 + INNER) / 2.0;
      return new int[]{(int)Math.round(this.ringX() + OUTER / 2.0 + Math.sin(a) * r), (int)Math.round(this.ringY() + OUTER / 2.0 - Math.cos(a) * r)};
   }

   public int[] tourSquareAt(double s, double v) {
      return new int[]{(int)Math.round(this.squareX() + s * (SQUARE - 1)), (int)Math.round(this.squareY() + (1.0 - v) * (SQUARE - 1))};
   }

   private static void makeRing() {
      if (ring != null) {
         return;
      }

      ring = Tex.create("Chunk Atlas colour ring", OUTER, OUTER);
      for (int j = 0; j < OUTER; j++) {
         for (int i = 0; i < OUTER; i++) {
            double dx = i + 0.5 - OUTER / 2.0;
            double dy = j + 0.5 - OUTER / 2.0;
            double d = Math.hypot(dx, dy);
            ring.set(i, j, d >= INNER && d <= OUTER / 2.0 ? 0xFF000000 | ColourMath.fromHsv(ColourMath.ringHue(dx, dy), 1.0, 1.0) : 0);
         }
      }

      ring.upload();
   }

   private void makeSquare() {
      int turn = (int)Math.round(this.hue * 360.0) % 360;
      if (square != null && turn == squareHue) {
         return;
      }

      if (square == null) {
         square = Tex.create("Chunk Atlas colour square", SQUARE, SQUARE);
      }

      squareHue = turn;
      for (int j = 0; j < SQUARE; j++) {
         for (int i = 0; i < SQUARE; i++) {
            double[] sv = ColourMath.squareSv(i, j, SQUARE);
            square.set(i, j, 0xFF000000 | ColourMath.fromHsv(turn / 360.0, sv[0], sv[1]));
         }
      }

      square.upload();
   }

   private static void marker(Gfx g, int cx, int cy) {
      g.outline(cx - 3, cy - 3, 7, 7, Glass.FIELD);
      g.outline(cx - 2, cy - 2, 5, 5, Ui.WHITE);
   }

   public void draw(Gfx g, int mouseX, int mouseY, float partial) {
      if (!this.open) {
         return;
      }

      makeRing();
      this.makeSquare();
      g.layer();
      UiPieces.MENU.draw(g, this.x, this.y, WIDTH, HEIGHT);
      g.blit(ring, this.ringX(), this.ringY(), 0, 0, OUTER, OUTER, OUTER, OUTER);
      g.blit(square, this.squareX(), this.squareY(), 0, 0, SQUARE, SQUARE, SQUARE, SQUARE);
      int[] on = this.tourRingAt(this.hue);
      marker(g, on[0], on[1]);
      on = this.tourSquareAt(this.sat, this.bright);
      marker(g, on[0], on[1]);

      int sx = this.sideX();
      g.fill(sx, this.ringY(), sx + SIDE_W, this.ringY() + CHIP_H, 0xFF000000 | this.rgb);
      g.outline(sx, this.ringY(), SIDE_W, CHIP_H, Glass.OUTLINE);
      for (int i = 0; i < this.dyes.length; i++) {
         int c = Game.dyeRgb(this.dyes[i]) & 0xFFFFFF;
         int px = this.swatchX(i);
         int py = this.swatchY(i);
         boolean hover = Glass.over(mouseX, mouseY, px, py, SWATCH, SWATCH);
         g.fill(px, py, px + SWATCH, py + SWATCH, 0xFF000000 | c);
         g.outline(px, py, SWATCH, SWATCH, c == this.rgb ? Ui.WHITE : (hover ? Glass.HOVER_EDGE : Glass.FIELD));
      }

      g.widget(this.hex, mouseX, mouseY, partial);
   }
}
