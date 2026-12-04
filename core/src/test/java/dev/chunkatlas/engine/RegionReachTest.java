package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RegionReachTest {
   @Test
   void theRegionTheChunkIsInIsAlwaysWithinReach() {
      assertTrue(RegionReach.within(0, 0, 10, 20, 2));
      assertTrue(RegionReach.within(-1, -1, -1, -1, 0));
   }

   @Test
   void reachIsViewDistancePlusOneRegionFromTheNearestChunkOfTheRegion() {
      assertTrue(RegionReach.within(1, 0, 0, 0, 12));
      assertTrue(RegionReach.within(-2, 0, 0, 0, 12));
      assertFalse(RegionReach.within(2, 0, 0, 0, 12));
      assertFalse(RegionReach.within(0, -3, 0, 0, 12));
   }

   @Test
   void theEdgeIsExact() {
      assertTrue(RegionReach.within(2, 0, 32, 0, 0));
      assertFalse(RegionReach.within(2, 0, 31, 0, 0));
      assertTrue(RegionReach.within(2, 0, 31, 0, 1));
      assertFalse(RegionReach.within(2, 5, 32, 0, 0));
   }
}
