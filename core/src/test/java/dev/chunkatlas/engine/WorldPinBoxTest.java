package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.engine.TopLayout.Box;
import org.junit.jupiter.api.Test;

class WorldPinBoxTest {
   private static final Box MINIMAP = new Box(300, 4, 100, 120);

   @Test
   void aPinWithoutWordsCoversTheTipAbove() {
      Box b = WorldPinBox.of(100, 50, 1.0F, 0);
      assertEquals(new Box(95, 36, 11, 14), b);
   }

   @Test
   void theLabelWidensAndLengthensTheBox() {
      Box b = WorldPinBox.of(100, 50, 1.0F, 60);
      assertEquals(68, b.x());
      assertEquals(64, b.bottom());
      assertEquals(133, b.right());
   }

   @Test
   void aLabelAcrossTheMinimapHidesTheWaypoint() {
      Box b = WorldPinBox.of(290, 60, 1.0F, 60);
      assertTrue(b.overlaps(MINIMAP));
      assertFalse(WorldPinBox.shown(b, MINIMAP));
   }

   @Test
   void clearOfTheMinimapItReappears() {
      assertTrue(WorldPinBox.shown(WorldPinBox.of(200, 60, 1.0F, 60), MINIMAP));
      assertTrue(WorldPinBox.shown(WorldPinBox.of(290, 60, 1.0F, 60), (Box)null));
   }

   @Test
   void theBoxGrowsWithTheWaypointSize() {
      Box small = WorldPinBox.of(100, 50, 1.0F, 40);
      Box big = WorldPinBox.of(100, 50, 2.0F, 40);
      assertTrue(big.w() > small.w() && big.h() > small.h());
   }
}
