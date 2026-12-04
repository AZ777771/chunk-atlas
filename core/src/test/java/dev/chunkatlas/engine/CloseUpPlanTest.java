package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class CloseUpPlanTest {
   @Test
   void closeUpsStartWhereABlockIsTwoScreenPixels() {
      assertFalse(CloseUpPlan.on(true, true, 1.9 / 2.0, 2.0));
      assertTrue(CloseUpPlan.on(true, true, 1.0, 2.0));
      assertTrue(CloseUpPlan.on(true, true, 2.0, 1.0));
      assertFalse(CloseUpPlan.on(true, true, 1.0, 1.0));
   }

   @Test
   void generateFeaturesOffOrBiomesHiddenAsksForNone() {
      assertFalse(CloseUpPlan.on(false, true, 8.0, 2.0));
      assertFalse(CloseUpPlan.on(true, false, 8.0, 2.0));
   }

   @Test
   void chunkViewIsTheChunksUnderTheViewAndTheOneInTheMiddle() {
      assertArrayEquals(new int[]{-10, -5, 10, 5, 0, 0}, CloseUpPlan.chunkView(0.0, 0.0, 160.0, 80.0));
      int[] v = CloseUpPlan.chunkView(24.0, 40.0, 8.0, 8.0);
      assertEquals(1, v[0]);
      assertEquals(2, v[1]);
      assertEquals(2, v[2]);
      assertEquals(3, v[3]);
      assertEquals(1, v[4]);
      assertEquals(2, v[5]);
   }

   @Test
   void pictureKeyChangesWithEverySettingThatChangesThePicture() {
      String base = CloseUpPlan.key(42L, "minecraft:overworld", true, 7, "a", true, 1);
      assertEquals(base, CloseUpPlan.key(42L, "minecraft:overworld", true, 7, "a", true, 1));
      assertNotEquals(base, CloseUpPlan.key(43L, "minecraft:overworld", true, 7, "a", true, 1));
      assertNotEquals(base, CloseUpPlan.key(42L, "minecraft:the_nether", true, 7, "a", true, 1));
      assertNotEquals(base, CloseUpPlan.key(42L, "minecraft:overworld", false, 7, "a", true, 1));
      assertNotEquals(base, CloseUpPlan.key(42L, "minecraft:overworld", true, 8, "a", true, 1));
      assertNotEquals(base, CloseUpPlan.key(42L, "minecraft:overworld", true, 7, "b", true, 1));
      assertNotEquals(base, CloseUpPlan.key(42L, "minecraft:overworld", true, 7, "a", false, 1));
      assertNotEquals(base, CloseUpPlan.key(42L, "minecraft:overworld", true, 7, "a", true, 2));
   }

   @Test
   void regionsAreAskedNearestTheMiddleFirstAndOnlyThoseOnScreen() {
      List<int[]> order = CloseUpPlan.nearestFirst(new int[]{10, 20, 15, 24}, 12.5, 22.5);
      assertEquals(30, order.size());
      assertArrayEquals(new int[]{12, 22}, order.get(0));
      for (int[] r : order) {
         assertTrue(r[0] >= 10 && r[0] <= 15 && r[1] >= 20 && r[1] <= 24);
      }

      double last = -1.0;
      for (int[] r : order) {
         double d = (r[0] + 0.5 - 12.5) * (r[0] + 0.5 - 12.5) + (r[1] + 0.5 - 22.5) * (r[1] + 0.5 - 22.5);
         assertTrue(d >= last);
         last = d;
      }
   }
}
