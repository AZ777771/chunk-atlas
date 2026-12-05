package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ScreenGridTest {
   @Test
   void linesStayWithTheLand() {
      for (int scale = 1; scale <= 8; scale++) {
         for (double zoom = 0.02; zoom < 8.0; zoom *= 1.013) {
            for (int block = -1024; block <= 1024; block += 512) {
               double gui = 213.5 + (block - 37.3) * zoom;
               double off = ScreenGrid.at(gui, scale) - gui * scale;
               assertTrue(Math.abs(off) <= 0.5 + 1.0E-9, "scale " + scale + ", zoom " + zoom + ": " + off);
            }
         }
      }
   }

   @Test
   void marksMoveByPixelsOfTheScreen() {
      for (double x = -3.0; x < 3.0; x += 0.01) {
         int whole = (int)Math.floor(x);
         double there = (whole + ScreenGrid.rest(x, whole, 6.0)) * 6.0;
         assertEquals(Math.rint(there), there, 1.0E-4);
         assertEquals(x * 6.0, there, 0.5 + 1.0E-4);
      }
   }
}
