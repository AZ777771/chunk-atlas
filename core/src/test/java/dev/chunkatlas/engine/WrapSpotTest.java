package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class WrapSpotTest {
   private static byte[] column(int height, byte... from) {
      byte[] c = new byte[height];
      Arrays.fill(c, 0, 5, WrapSpot.SOLID);
      for (int i = 0; i < from.length; i++) {
         c[5 + i] = from[i];
      }

      return c;
   }

   @Test
   void openAirKeepsY() {
      byte[] c = column(40);
      assertEquals(30, WrapSpot.stand(c, 30, true, false, c.length));
   }

   @Test
   void solidAtYLandsOnTheSurface() {
      byte[] c = new byte[40];
      Arrays.fill(c, 0, 20, WrapSpot.SOLID);
      assertEquals(20, WrapSpot.stand(c, 10, true, false, c.length));
      assertEquals(20, WrapSpot.stand(c, 10, false, false, c.length));
      assertEquals(20, WrapSpot.stand(c, 30, false, false, c.length));
   }

   @Test
   void aCaveFloorIsNotTheSurface() {
      byte[] c = new byte[40];
      Arrays.fill(c, 0, 10, WrapSpot.SOLID);
      Arrays.fill(c, 15, 20, WrapSpot.SOLID);
      assertEquals(20, WrapSpot.stand(c, 10, false, false, c.length));
      assertEquals(10, WrapSpot.stand(c, 10, false, true, c.length));
   }

   @Test
   void lavaSurfaceHasNoSpot() {
      byte[] c = new byte[40];
      Arrays.fill(c, 0, 10, WrapSpot.SOLID);
      Arrays.fill(c, 10, 40, WrapSpot.DEADLY);
      assertEquals(-1, WrapSpot.stand(c, 20, false, false, c.length));
      assertEquals(-1, WrapSpot.stand(c, 20, true, false, c.length));
   }

   @Test
   void noRoomOrNothingHasNoSpot() {
      byte[] solid = new byte[40];
      Arrays.fill(solid, WrapSpot.SOLID);
      assertEquals(-1, WrapSpot.stand(solid, 20, true, false, solid.length));
      byte[] air = new byte[40];
      assertEquals(-1, WrapSpot.stand(air, 20, false, false, air.length));
      byte[] low = column(7);
      assertEquals(5, WrapSpot.stand(low, 5, false, false, low.length));
      assertEquals(-1, WrapSpot.stand(column(6), 5, false, false, column(6).length));
   }

   @Test
   void waterIsStoodOnButNotInside() {
      byte[] c = new byte[40];
      Arrays.fill(c, 0, 10, WrapSpot.SOLID);
      Arrays.fill(c, 10, 20, WrapSpot.WATER);
      assertEquals(20, WrapSpot.stand(c, 15, true, false, c.length));
   }

   @Test
   void searchStartsAtTheCrossingAndGoesOutward() {
      int[][] o = WrapSpot.offsets(WrapSpot.SEARCH);
      assertEquals(17 * 17, o.length);
      assertEquals(0, o[0][0] + o[0][1]);
      assertEquals(1, o[1][0] * o[1][0] + o[1][1] * o[1][1]);
   }

   @Test
   void aRoofIsNeverLandedOn() {
      byte[] c = new byte[256];
      Arrays.fill(c, 0, 31, WrapSpot.SOLID);
      Arrays.fill(c, 40, 128, WrapSpot.SOLID);
      int feet = WrapSpot.stand(c, 110, false, true, 128);
      assertEquals(31, feet);
      byte[] full = new byte[256];
      Arrays.fill(full, 0, 128, WrapSpot.SOLID);
      assertEquals(-1, WrapSpot.stand(full, 110, false, true, 128));
      assertEquals(-1, WrapSpot.stand(full, 110, true, true, 128));
   }

   @Test
   void aKeptHeightNeedsOpenAirAndStaysUnderTheRoof() {
      byte[] air = new byte[256];
      assertEquals(100, WrapSpot.stand(air, 100, true, true, 256));
      assertEquals(-1, WrapSpot.stand(air, 100, true, true, 100));
      assertEquals(-1, WrapSpot.stand(air, 127, true, true, 128));
   }

   @Test
   void notFlyingOverNothingHasNoSpot() {
      assertEquals(-1, WrapSpot.stand(new byte[256], 100, false, false, 256));
      assertEquals(100, WrapSpot.stand(new byte[256], 100, true, false, 256));
   }

   @Test
   void notKeepingTheHeightOverLavaGoesToTheNextColumn() {
      byte[] c = new byte[40];
      Arrays.fill(c, 0, 10, WrapSpot.SOLID);
      Arrays.fill(c, 10, 40, WrapSpot.DEADLY);
      assertEquals(-1, WrapSpot.stand(c, 20, false, false, 40));
      byte[] open = new byte[40];
      Arrays.fill(open, 0, 10, WrapSpot.SOLID);
      assertEquals(10, WrapSpot.stand(open, 20, false, false, 40));
   }
}
