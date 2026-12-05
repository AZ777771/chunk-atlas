package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

class LabelPlacerTest {
   @Test
   void twoMarksThreePixelsApartKeepTheNearerName() {
      boolean[] out = LabelPlacer.place(new boolean[]{true, true}, new int[]{50, 53}, new int[]{40, 40}, new int[]{30, 40}, 8);
      assertArrayEquals(new boolean[]{true, false}, out);
   }

   @Test
   void farApartMarksKeepBothNames() {
      boolean[] out = LabelPlacer.place(new boolean[]{true, true}, new int[]{20, 120}, new int[]{40, 40}, new int[]{30, 40}, 8);
      assertArrayEquals(new boolean[]{true, true}, out);
   }

   @Test
   void aSkippedNameDoesNotUseAPlace() {
      boolean[] wanted = {true, true, true};
      boolean[] out = LabelPlacer.place(wanted, new int[]{50, 52, 150}, new int[]{40, 40, 40}, new int[]{30, 30, 30}, 2);
      assertArrayEquals(new boolean[]{true, false, true}, out);
   }

   @Test
   void theLimitStopsThePlacing() {
      boolean[] out = LabelPlacer.place(new boolean[]{true, true, true}, new int[]{0, 100, 200}, new int[]{0, 0, 0}, new int[]{20, 20, 20}, 2);
      assertArrayEquals(new boolean[]{true, true, false}, out);
   }

   @Test
   void unwantedNamesAreNeverPlaced() {
      boolean[] out = LabelPlacer.place(new boolean[]{false, true}, new int[]{50, 50}, new int[]{40, 40}, new int[]{30, 30}, 8);
      assertArrayEquals(new boolean[]{false, true}, out);
   }

   @Test
   void stackedRowsThatTouchOnlyAtAnEdgeDoNotOverlap() {
      boolean[] out = LabelPlacer.place(new boolean[]{true, true}, new int[]{50, 50}, new int[]{40, 50}, new int[]{30, 30}, 8);
      assertArrayEquals(new boolean[]{true, true}, out);
   }

   @Test
   void aNameNeverCoversAKeptClearBox() {
      boolean[] out = LabelPlacer.place(new boolean[]{true, true}, new int[]{50, 150}, new int[]{40, 40}, new int[]{30, 30}, 8, new int[][]{{45, 38, 10, 10}});
      assertArrayEquals(new boolean[]{false, true}, out);
   }

   @Test
   void aSkippedNameBesideAKeptClearBoxUsesNoPlace() {
      boolean[] out = LabelPlacer.place(new boolean[]{true, true}, new int[]{50, 150}, new int[]{40, 40}, new int[]{30, 30}, 1, new int[][]{{45, 38, 10, 10}});
      assertArrayEquals(new boolean[]{false, true}, out);
   }
}
