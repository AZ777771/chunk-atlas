package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CloudCellsTest {
   private static final int SIDE = CloudSky.SIDE;

   @Test
   void cellsJoinAcrossTheEdgesOfThePicture() {
      double step = 0.0;
      for (int i = 100; i < 500; i++) {
         step = Math.max(step, Math.abs(CloudSky.fieldAt(i, 300) - CloudSky.fieldAt(i + 1, 300)));
         step = Math.max(step, Math.abs(CloudSky.fieldAt(300, i) - CloudSky.fieldAt(300, i + 1)));
      }

      for (int along = 0; along < SIDE; along++) {
         double x = Math.abs(CloudSky.fieldAt(SIDE - 1, along) - CloudSky.fieldAt(SIDE, along));
         double z = Math.abs(CloudSky.fieldAt(along, SIDE - 1) - CloudSky.fieldAt(along, SIDE));
         assertTrue(x <= step * 1.5 + 0.02, "across x at " + along + ": " + x + " > " + step);
         assertTrue(z <= step * 1.5 + 0.02, "across z at " + along + ": " + z + " > " + step);
         assertEquals(CloudSky.fieldAt(0, along), CloudSky.fieldAt(SIDE, along), 1.0E-9);
         assertEquals(CloudSky.fieldAt(along, 0), CloudSky.fieldAt(along, SIDE), 1.0E-9);
      }
   }

   @Test
   void theTableGivesTheFieldOfEveryCell() {
      float[] all = CloudSky.field();
      for (int i = 0; i < 4000; i++) {
         int x = i * 37 % SIDE;
         int y = i * 91 % SIDE;
         assertEquals(CloudSky.fieldAt(x, y), all[y * SIDE + x], 1.0E-5, x + "," + y);
      }
   }

   @Test
   void theCoverIsWhatWasAskedAndCellsAreWholeBytes() {
      for (double cover : new double[]{0.1, 0.22, 0.4}) {
         int[] picture = CloudSky.picture(cover);
         assertEquals(SIDE * SIDE, picture.length);
         int clouds = 0;
         for (int abgr : picture) {
            assertTrue(abgr == 0xFF000000 || abgr == 0xFFFFFFFF, Integer.toHexString(abgr));
            clouds += abgr == 0xFFFFFFFF ? 1 : 0;
         }

         assertEquals(cover, clouds / (double)(SIDE * SIDE), 0.01);
      }
   }

   @Test
   void nothingIsMadeWhenCloudsAndTheirShadowsAreOff() {
      assertFalse(CloudSky.needed(0.0, 0.0));
      assertTrue(CloudSky.needed(0.5, 0.0));
      assertTrue(CloudSky.needed(0.0, 0.3));
   }

   @Test
   void drawnCloudsFadeInWholeStepsFromThreeToFourPixelsABlock() {
      assertEquals(1.0, CloudSky.fade(1.0), 0.0);
      assertEquals(1.0, CloudSky.fade(2.99), 0.0);
      assertEquals(1.0, CloudSky.fade(3.0), 0.0);
      assertEquals(0.75, CloudSky.fade(3.3), 0.0);
      assertEquals(0.5, CloudSky.fade(3.6), 0.0);
      assertEquals(0.25, CloudSky.fade(3.99), 0.0);
      assertEquals(0.0, CloudSky.fade(4.0), 0.0);
      assertEquals(0.0, CloudSky.fade(16.0), 0.0);
   }
}
