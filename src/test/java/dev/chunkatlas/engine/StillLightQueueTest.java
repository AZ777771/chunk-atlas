package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.chunkatlas.StillLight;
import org.junit.jupiter.api.Test;

class StillLightQueueTest {
   @Test
   void picturesGivenUpAreLetGoAtOnceNotWhenTheMinimapIsDrawnAgain() {
      int side = 16;
      LiveLand land = new LiveLand(new int[side * side], new int[0], side + 2 * LiveLand.AROUND, 0, new int[0], new int[0]);
      for (int i = 0; i < 50; i++) {
         StillLight.ask(new int[side * side], land, side, new int[LiveNumbers.MANY], 0).drop();
      }

      assertEquals(0, StillLight.waiting());
   }
}
