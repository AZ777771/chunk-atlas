package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TrailStepsTest {
   @Test
   void aShortMoveAddsNothing() {
      assertEquals(0, TrailSteps.between(0, 0, 3, 2, 4).length);
   }

   @Test
   void aPointEveryFourBlocksAlongTheWay() {
      assertArrayEquals(new int[]{4, 0, 8, 0, 12, 0}, TrailSteps.between(0, 0, 13, 0, 4));
   }

   @Test
   void theWayIsFollowedDiagonally() {
      assertArrayEquals(new int[]{4, 4, 8, 8}, TrailSteps.between(0, 0, 9, 9, 4));
   }

   @Test
   void theLastPointMayLieOnTheEnd() {
      assertArrayEquals(new int[]{-4, 0, -8, 0}, TrailSteps.between(0, 0, -8, 0, 4));
   }
}
