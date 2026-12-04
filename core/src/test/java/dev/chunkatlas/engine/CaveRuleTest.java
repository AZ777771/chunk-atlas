package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.IntPredicate;
import org.junit.jupiter.api.Test;

class CaveRuleTest {
   private static IntPredicate ground(int top, int lo, int hi) {
      return y -> y <= top && !(y >= lo && y <= hi);
   }

   private static final IntPredicate PLAIN = ground(70, 1000, 1000);

   @Test
   void aboveTheGroundTheSurfaceShows() {
      CaveRule.Floor f = CaveRule.find(PLAIN, 120, CaveRule.ROOF, 1, 96, -64, 70);
      assertEquals(70, f.y());
      assertTrue(f.surface());
      CaveRule.Floor coarse = CaveRule.find(PLAIN, 200, CaveRule.ROOF, 4, 96, -64, 70);
      assertTrue(coarse.surface());
      assertEquals(70, coarse.y(), 3);
   }

   @Test
   void inRockWithinTheRoofTheFloorBelowShows() {
      CaveRule.Floor f = CaveRule.find(ground(70, 40, 49), 52, CaveRule.ROOF, 1, 96, -64, 70);
      assertEquals(39, f.y());
      assertFalse(f.surface());
   }

   @Test
   void inRockBeyondTheRoofNothingShows() {
      assertTrue(CaveRule.find(PLAIN, 50, CaveRule.ROOF, 1, 96, -64, 70).none());
      assertTrue(CaveRule.find(ground(70, 40, 49), 60, CaveRule.ROOF, 1, 96, -64, 70).none());
      assertFalse(CaveRule.find(ground(70, 20, 49), 60, CaveRule.NETHER_ROOF, 1, 96, -64, 70).none());
   }

   @Test
   void insideACaveItsFloorShows() {
      CaveRule.Floor f = CaveRule.find(ground(70, 40, 49), 46, CaveRule.ROOF, 1, 96, -64, 70);
      assertEquals(39, f.y());
      assertFalse(f.surface());
   }

   @Test
   void aSliceDrawsTheBlockAtThatHeight() {
      CaveRule.Floor rock = CaveRule.find(PLAIN, 50, CaveRule.SLICE, 1, 96, -64, 70);
      assertEquals(50, rock.y());
      assertFalse(rock.surface());
      CaveRule.Floor top = CaveRule.find(PLAIN, 70, CaveRule.SLICE, 1, 96, -64, 70);
      assertEquals(70, top.y());
      assertTrue(top.surface());
      assertEquals(70, CaveRule.find(PLAIN, 90, CaveRule.SLICE, 1, 96, -64, 70).y());
   }

   @Test
   void aWrongGroundEstimateStillFindsTheSurface() {
      IntPredicate ground = ground(90, 1000, 1000);
      for (int estimate : new int[]{80, 60, 120}) {
         for (int y : new int[]{200, 300}) {
            for (int step : new int[]{1, 4}) {
               CaveRule.Floor f = CaveRule.find(ground, y, CaveRule.ROOF, step, 96, -64, estimate);
               assertFalse(f.none(), estimate + " " + y + " " + step);
               assertEquals(90, f.y(), step - 1);
            }
         }
      }
   }

   @Test
   void anOverhangAboveTheGroundIsDrawn() {
      IntPredicate ground = y -> y <= 90 || (y >= 110 && y <= 112);
      for (int estimate : new int[]{90, 80}) {
         CaveRule.Floor f = CaveRule.find(ground, 300, CaveRule.ROOF, 1, 96, -64, estimate);
         assertEquals(112, f.y());
      }
   }

   @Test
   void withoutAnEstimateTheWalkStartsAtTheCaveHeight() {
      IntPredicate ledge = y -> (y >= 66 && y <= 70) || y < 20;
      CaveRule.Floor f = CaveRule.find(ledge, 80, CaveRule.NETHER_ROOF, 1, 96, 0, CaveRule.NO_SURFACE);
      assertEquals(70, f.y());
      assertFalse(f.surface());
      CaveRule.Floor low = CaveRule.find(y -> y < 27, 80, CaveRule.NETHER_ROOF, 1, 96, 0, CaveRule.NO_SURFACE);
      assertEquals(26, low.y());
      assertFalse(low.surface());
   }

   @Test
   void theViewKeepsHeightAndRoof() {
      for (int y : new int[]{-64, -1, 0, 63, 320}) {
         for (int roof : new int[]{CaveRule.SLICE, CaveRule.ROOF, CaveRule.NETHER_ROOF}) {
            int v = CaveRule.view(y, roof);
            assertEquals(y, CaveRule.viewY(v));
            assertEquals(roof, CaveRule.viewRoof(v));
            assertTrue(v != Integer.MIN_VALUE);
         }
      }

      assertEquals(CaveRule.NETHER_ROOF, CaveRule.roof("minecraft:the_nether", false));
      assertEquals(CaveRule.SLICE, CaveRule.roof("minecraft:the_nether", true));
      assertEquals(CaveRule.ROOF, CaveRule.roof("minecraft:overworld", false));
   }
}
