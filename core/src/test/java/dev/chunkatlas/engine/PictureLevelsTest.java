package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PictureLevelsTest {
   @Test
   void pixelsAreNeverSmallerThanTheScreensNorTwiceAsBig() {
      for (double z = 0.13; z < 2.0; z *= 1.01) {
         int level = PictureLevels.level(z, true, Integer.MIN_VALUE);
         double pixel = z * Math.pow(2.0, level);
         assertTrue(pixel >= 0.9999 && pixel < 2.0, z + " has level " + level);
      }

      assertEquals(-1, PictureLevels.level(2.0, true, 0));
      assertEquals(-1, PictureLevels.level(24.0, true, 3));
      assertEquals(0, PictureLevels.level(24.0, false, 3));
      assertEquals(PictureLevels.LAST, PictureLevels.level(0.01, true, 0));
      assertEquals(PictureLevels.LAST - 1, PictureLevels.level(0.12, true, 0), "the smallest has too little in it");
   }

   @Test
   void aZoomThatComesBackHasTheSameSize() {
      double z = 1.0;
      for (int i = 0; i < 14; i++) {
         z *= Math.sqrt(0.5);
      }

      for (int i = 0; i < 14; i++) {
         z *= Math.sqrt(2.0);
      }

      assertEquals(0, PictureLevels.level(z, true, 1));
      assertEquals(0, PictureLevels.level(z, true, 0));
   }

   @Test
   void aZoomRestingOnAThresholdAsksOnce() {
      for (double at : new double[]{2.0, 1.0, 0.5, 0.25, 0.09375}) {
         int level = 4;
         int changes = 0;
         for (int i = 0; i < 100; i++) {
            int now = PictureLevels.level(at * (i % 2 == 0 ? 1.02 : 0.98), true, level);
            changes += now == level ? 0 : 1;
            level = now;
         }

         assertEquals(1, changes, "at " + at);
      }
   }

   @Test
   void theWantedSizeIsTakenFromBothSides() {
      assertTrue(PictureLevels.better(2, -1, 2), "zoomed out");
      assertTrue(PictureLevels.better(-1, 2, -1), "zoomed in");
      assertTrue(PictureLevels.better(2, 2, 2), "the land changed");
      assertTrue(PictureLevels.better(1, 3, 0), "on the way");
      assertFalse(PictureLevels.better(0, 2, 2), "late, for a zoom that is over");
      assertFalse(PictureLevels.better(4, 0, 1), "a first small one that comes after the big one");
   }
}
