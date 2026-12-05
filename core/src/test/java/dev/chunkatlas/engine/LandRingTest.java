package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LandRingTest {
   private static LandRing ring(double blocks, double density) {
      LandRing r = new LandRing();
      assertTrue(r.fit(blocks, density));
      assertFalse(r.fit(blocks, density));
      return r;
   }

   private static void settle(LandRing r) {
      for (int[] c : r.missing()) {
         r.put(c[0], c[1], 0.5, -0.5);
      }

      r.dark();
      r.unlit(false);
   }

   @Test
   void itIsAsFineAsTheMapOrFiner() {
      double[] density = {6.0, 1.0, 0.75, 0.5, 0.49, 0.25, 0.07, 0.01};
      int[] level = {0, 0, 0, 1, 1, 2, 3, 4};
      for (int i = 0; i < level.length; i++) {
         assertEquals(level[i], LandRing.level(density[i]), "at " + density[i]);
      }
   }

   @Test
   void noTwoChunksKnownAtOnceShareAPlace() {
      for (double density : new double[]{2.0, 1.0, 0.5, 0.25, 0.1, 0.0625}) {
         for (double across : new double[]{110.0, 300.0, 900.0, 2000.0}) {
            double blocks = across / density;
            LandRing r = ring(blocks, density);
            int c0 = -1234;
            int c1 = c0 + ((int)Math.ceil(blocks) >> 4) + 1;
            r.look(c0, c0, c1, c1);
            Set<Integer> places = new HashSet<>();
            List<int[]> all = r.missing();
            for (int[] c : all) {
               assertTrue(places.add(r.place(c[1]) * 4096 + r.place(c[0])), "two in one place at " + density + " over " + blocks);
            }

            assertTrue(all.size() >= Math.min(1024, c1 - c0 + 1) * Math.min(1024, c1 - c0 + 1));
            assertTrue(r.side() <= 1024);
         }
      }
   }

   @Test
   void standingStillCostsNothing() {
      LandRing r = ring(200.0, 1.0);
      r.look(-6, -6, 6, 6);
      settle(r);
      r.look(-6, -6, 6, 6);
      assertEquals(0, r.missing().size());
      assertEquals(0, r.dark().size());
      assertEquals(0, r.unlit(false).size());
      assertEquals(15 * 15, r.unlit(true).size(), "what moves is lit in view and one chunk round it");
   }

   @Test
   void aStepDrawsOnlyWhatComesIntoView() {
      LandRing r = ring(200.0, 1.0);
      r.look(-6, -6, 6, 6);
      settle(r);
      r.look(-5, -6, 7, 6);
      List<int[]> land = r.missing();
      assertTrue(land.size() > 0 && land.stream().allMatch(c -> c[0] == land.get(0)[0]), "one column of land");
      for (int[] c : land) {
         r.put(c[0], c[1], -0.5, -0.5);
      }

      assertTrue(r.dark().stream().allMatch(c -> c[0] == 8), "its shadow falls away from what was lit");
      assertEquals(15, r.unlit(false).size());
   }

   @Test
   void aChunksShadowFallsAwayFromTheSun() {
      LandRing r = ring(400.0, 1.0);
      r.look(-12, -12, 12, 12);
      settle(r);
      r.changed(0, 0);
      assertEquals(1, r.missing().size());
      r.put(0, 0, 0.7, 0.0);
      Set<Integer> dark = new HashSet<>();
      r.dark().forEach(c -> dark.add(c[0]));
      assertEquals(Set.of(-4, -3, -2, -1, 0, 1), dark);
      assertEquals(18, r.unlit(false).size());
   }

   @Test
   void landThatIsNotReadyKeepsItsPicture() {
      LandRing r = ring(200.0, 1.0);
      r.look(0, 0, 5, 5);
      settle(r);
      r.again();
      for (int[] c : r.missing()) {
         if (c[0] == 2 && c[1] == 2) {
            assertTrue(r.hasLight(2, 2));
            r.keep(2, 2);
         } else {
            r.put(c[0], c[1], 0.5, 0.5);
         }
      }

      r.dark();
      assertTrue(r.unlit(true).stream().noneMatch(c -> c[0] == 2 && c[1] == 2));
      r.changed(2, 2);
      assertEquals(1, r.missing().size());
      r.put(2, 2, 0.5, 0.5);
      r.dark();
      assertTrue(r.unlit(false).stream().anyMatch(c -> c[0] == 2 && c[1] == 2));
   }

   @Test
   void aChunkSeenAgainElsewhereIsDrawnAgain() {
      LandRing r = ring(200.0, 1.0);
      r.look(0, 0, 5, 5);
      settle(r);
      r.look(r.side() / 16, 0, r.side() / 16 + 5, 5);
      assertFalse(r.hasLight(r.side() / 16, 0));
      settle(r);
      assertFalse(r.hasLight(0, 0));
      r.look(0, 0, 5, 5);
      assertTrue(r.missing().stream().anyMatch(c -> c[0] == 0 && c[1] == 0));
   }

   @Test
   void cornersAreWhereTheChunksAre() {
      for (double density : new double[]{1.0, 0.5, 0.25, 0.0625}) {
         LandRing r = ring(300.0 / density, density);
         int n = (int)(300.0 / density) >> 4;
         r.look(-n / 2 - 3, 29 - n / 2, n / 2 - 3, 29 + n / 2);
         List<int[]> chunks = r.missing();
         List<int[]> all = r.together(chunks);
         assertTrue(all.size() <= 4, all.size() + " rectangles");
         assertEquals(chunks.size(), all.stream().mapToInt(c -> c[2] * c[3]).sum());
         chunks = r.unlit(true);
         all = r.together(chunks);
         float[] xyuv = r.corners(all);
         int[] first = r.first();
         double regions = r.side() * (1 << r.level()) / 512.0;
         for (int i = 0; i < xyuv.length; i += 4) {
            for (int k = 0; k < 2; k++) {
               double at = (xyuv[i + k] + 1.0) / 2.0;
               double in = xyuv[i + 2 + k] / regions;
               assertTrue(at >= 0.0 && at <= 1.0 && in >= 0.0);
               assertEquals(0.0, Math.abs(at - in - Math.rint(at - in)), 1.0E-5, "the same place, some pictures on");
            }
         }

         assertEquals(0, Math.floorMod(first[0], (int)regions));
      }
   }

   @Test
   void chunksMayChangeBeforeTheFirstFrame() {
      LandRing ring = new LandRing();
      ring.changed(-22, 5);
      ring.again();
      ring.changed(3, -7);
      org.junit.jupiter.api.Assertions.assertFalse(ring.seen(3, -7));
      org.junit.jupiter.api.Assertions.assertTrue(ring.fit(200.0, 1.0));
      ring.look(-25, 0, -18, 8);
      org.junit.jupiter.api.Assertions.assertTrue(ring.missing().stream().anyMatch(c -> c[0] == -22 && c[1] == 5));
   }
}
