package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TurnOrderTest {
   private static long key(int x, int z) {
      return (long)x << 32 | z & 0xFFFFFFFFL;
   }

   @Test
   void everyWaitingRegionIsServedWithinFourPassesEvenWhenNearOnesAreAddedAgain() {
      TurnOrder order = new TurnOrder();
      List<Long> waiting = new ArrayList<>();
      for (int x = 0; x < 200; x++) {
         waiting.add(key(x, 0));
      }

      Set<Long> served = new HashSet<>();
      for (int pass = 0; pass < 4; pass++) {
         List<Long> picked = order.pick(waiting, 0.5, 0.5, 64);
         assertEquals(64, picked.size());
         served.addAll(picked);
      }

      assertEquals(200, served.size());
   }

   @Test
   void nearestFirstWithinAPassAndSmallQueuesAreServedWhole() {
      TurnOrder order = new TurnOrder();
      List<Long> picked = order.pick(List.of(key(9, 0), key(1, 0), key(5, 0)), 0.5, 0.5, 2);
      assertEquals(List.of(key(1, 0), key(5, 0)), picked);
      assertEquals(key(9, 0), (long)order.pick(List.of(key(9, 0), key(1, 0), key(5, 0)), 0.5, 0.5, 1).get(0));
      assertEquals(3, order.pick(List.of(key(9, 0), key(1, 0), key(5, 0)), 0.5, 0.5, 64).size());
      assertTrue(order.pick(List.of(), 0, 0, 64).isEmpty());
   }
}
