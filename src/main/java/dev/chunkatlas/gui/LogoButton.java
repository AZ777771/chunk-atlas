package dev.chunkatlas.gui;

import dev.chunkatlas.ChunkAtlas;
import dev.chunkatlas.port.AtlasButton;
import dev.chunkatlas.port.BlockLooks;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Packs;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

public final class LogoButton extends AtlasButton {
   private static final int LOGO = 16;
   private static final int BUTTON_WIDE = 200;
   private static final int BUTTON_TALL = 20;
   private static final int MOST_CLEAR = 3;
   private static Object clearOf;
   private static int[] clear = new int[4];

   public LogoButton(Component tooltip, Button.OnPress onPress) {
      super(0, 0, 20, 20, tooltip, onPress);
      this.setTooltip(Tooltip.create(tooltip));
   }

   public void describe(Component tooltip) {
      if (!tooltip.equals(this.getMessage())) {
         this.setMessage(tooltip);
         this.setTooltip(Tooltip.create(tooltip));
      }
   }

   @Override
   protected void drawContents(Gfx g, int mouseX, int mouseY, float partial) {
      int[] c = clear();
      String face = !this.active ? "minecraft:widget/button_disabled" : this.isHoveredOrFocused() ? "minecraft:widget/button_highlighted" : "minecraft:widget/button";
      g.sprite(face, this.getX() - c[0], this.getY() - c[1], this.getWidth() + c[0] + c[2], this.getHeight() + c[1] + c[3]);
      int x = this.getX() + (this.getWidth() - LOGO) / 2;
      int y = this.getY() + (this.getHeight() - LOGO) / 2;
      g.sprite(ChunkAtlas.MAP_ICON, x, y, LOGO, LOGO);
      if (!this.active) {
         g.fill(x, y, x + LOGO, y + LOGO, Glass.ITEM_VEIL);
      }
   }

   private static int[] clear() {
      Object now = BlockLooks.models(Minecraft.getInstance());
      if (now != clearOf) {
         clearOf = now;
         clear = new int[4];
         byte[] png = Packs.bytes(Packs.BUTTON_FILE);
         try {
            BufferedImage image = png == null ? null : ImageIO.read(new ByteArrayInputStream(png));
            if (image != null) {
               clear = clear(image, Packs.BUTTON_FILE_WIDTH, Packs.BUTTON_ROW);
            }
         } catch (IOException e) {
         }
      }

      return clear;
   }

   static int[] clear(BufferedImage image, int wide, int row) {
      int s = Math.max(1, image.getWidth() / wide);
      int[] out = new int[4];
      while (out[0] < MOST_CLEAR && clear(image, out[0] * s, row * s, s, BUTTON_TALL * s)) {
         out[0]++;
      }

      while (out[1] < MOST_CLEAR && clear(image, 0, (row + out[1]) * s, BUTTON_WIDE * s, s)) {
         out[1]++;
      }

      while (out[2] < MOST_CLEAR && clear(image, (BUTTON_WIDE - 1 - out[2]) * s, row * s, s, BUTTON_TALL * s)) {
         out[2]++;
      }

      while (out[3] < MOST_CLEAR && clear(image, 0, (row + BUTTON_TALL - 1 - out[3]) * s, BUTTON_WIDE * s, s)) {
         out[3]++;
      }

      return out[0] == MOST_CLEAR && out[1] == MOST_CLEAR && out[2] == MOST_CLEAR && out[3] == MOST_CLEAR ? new int[4] : out;
   }

   private static boolean clear(BufferedImage image, int x, int y, int w, int h) {
      if (x + w > image.getWidth() || y + h > image.getHeight()) {
         return false;
      }

      for (int j = y; j < y + h; j++) {
         for (int i = x; i < x + w; i++) {
            if (image.getRGB(i, j) >>> 24 > 25) {
               return false;
            }
         }
      }

      return true;
   }
}
