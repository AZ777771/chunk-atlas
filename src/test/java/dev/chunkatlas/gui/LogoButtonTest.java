package dev.chunkatlas.gui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

class LogoButtonTest {
   private static BufferedImage button(int wide, int row, int scale, int left, int top, int right, int bottom) {
      BufferedImage image = new BufferedImage(wide * scale, (row + 20) * scale, BufferedImage.TYPE_INT_ARGB);
      for (int y = (row + top) * scale; y < (row + 20 - bottom) * scale; y++) {
         for (int x = left * scale; x < (200 - right) * scale; x++) {
            image.setRGB(x, y, 0xFF808080);
         }
      }

      return image;
   }

   @Test
   void clearSidesAreFound() {
      assertArrayEquals(new int[]{0, 0, 0, 0}, LogoButton.clear(button(200, 0, 1, 0, 0, 0, 0), 200, 0));
      assertArrayEquals(new int[]{2, 0, 2, 0}, LogoButton.clear(button(200, 0, 1, 2, 0, 2, 0), 200, 0));
      assertArrayEquals(new int[]{1, 1, 2, 0}, LogoButton.clear(button(256, 66, 2, 1, 1, 2, 0), 256, 66));
      assertArrayEquals(new int[]{0, 0, 0, 0}, LogoButton.clear(new BufferedImage(200, 20, BufferedImage.TYPE_INT_ARGB), 200, 0));
   }
}
