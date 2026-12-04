package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RectCornersTest {
   @Test
   void theCornersAreInclusiveBlocks() {
      Area a = RectCorners.area(0, 0, 5, 7);
      assertEquals(6.0, a.rx() * 2.0);
      assertEquals(8.0, a.rz() * 2.0);
      assertEquals(3.0, a.cx());
      assertEquals(4.0, a.cz());
      assertArrayEquals(new int[]{0, 0, 5, 7}, RectCorners.corners(a));
   }

   @Test
   void twoEqualCornersAreOneBlock() {
      Area a = RectCorners.area(5, 5, 5, 5);
      assertEquals(1.0, a.rx() * 2.0);
      assertEquals(1.0, a.rz() * 2.0);
      assertArrayEquals(new int[]{5, 5, 5, 5}, RectCorners.corners(a));
   }

   @Test
   void theOrderOfTheCornersDoesNotMatter() {
      Area a = RectCorners.area(10, 20, 110, 220);
      assertEquals(a, RectCorners.area(110, 220, 10, 20));
      assertEquals(a, RectCorners.area(110, 20, 10, 220));
      assertEquals(a, RectCorners.area(10, 220, 110, 20));
   }

   @Test
   void everySizeFromOneToFortyRoundTripsAtNegativeAndPositivePositions() {
      for (int start : new int[]{-100, -41, -7, -1, 0, 1, 9, 250}) {
         for (int size = 1; size <= 40; size++) {
            int end = start + size - 1;
            Area a = RectCorners.area(start, start - 3, end, end + 5);
            assertEquals((double)size, a.rx() * 2.0);
            assertArrayEquals(new int[]{start, start - 3, end, end + 5}, RectCorners.corners(a), "size " + size + " at " + start);
            assertEquals(a, RectCorners.area(start, start - 3, end, end + 5));
         }
      }
   }

   @Test
   void centreAndSizeGiveTheCornersAndBack() {
      Area a = new Area(Area.Shape.RECTANGLE, 300, -120, 64, 32);
      int[] c = RectCorners.corners(a);
      assertArrayEquals(new int[]{236, -152, 363, -89}, c);
      assertEquals(a, RectCorners.area(c[0], c[1], c[2], c[3]));
   }
}
