package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ScaleBarTest {
   private static boolean round(long n) {
      while (n >= 10L && n % 10L == 0L) {
         n /= 10L;
      }

      return n == 1L || n == 2L || n == 5L;
   }

   @Test
   void everyZoomFromOneToOneToOneIn512GetsARoundNumberNearTheRange() {
      for (int d = 1; d <= 512; d++) {
         double z = 1.0 / d;
         long n = ScaleBar.blocks(z);
         int px = ScaleBar.length(n, z);
         assertTrue(round(n), "1:" + d + " gave " + n);
         assertTrue(px >= 50 && px <= 150, "1:" + d + " drew " + px + " px");
      }
   }

   @Test
   void alwaysBetween50And150PxFromASixty4thTo16() {
      for (double z = 1.0 / 64.0; z <= 16.0; z *= 1.05) {
         long n = ScaleBar.blocks(z);
         int px = ScaleBar.length(n, z);
         assertTrue(round(n), "zoom " + z + " gave " + n);
         assertTrue(px >= 50 && px <= 150, "zoom " + z + " drew " + px + " px");
      }
   }

   @Test
   void inRangeWheneverARoundNumberFits() {
      assertEquals(100L, ScaleBar.blocks(1.0));
      assertEquals(50L, ScaleBar.blocks(2.0));
      assertEquals(50000L, ScaleBar.blocks(1.0 / 512.0));
      for (double z : new double[]{1.0, 0.5, 0.25, 1.0 / 8, 1.0 / 16, 1.0 / 64, 1.0 / 256, 1.0 / 512}) {
         int px = ScaleBar.length(ScaleBar.blocks(z), z);
         assertTrue(px >= 50 && px <= 150, "zoom " + z + " drew " + px);
      }
   }

   @Test
   void closeInTakesSmallNumbers() {
      assertEquals(5L, ScaleBar.blocks(16.0));
      assertEquals(1L, ScaleBar.blocks(100.0));
      assertEquals(1L, ScaleBar.blocks(0.0));
   }
}
