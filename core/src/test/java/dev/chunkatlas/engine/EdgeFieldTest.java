package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class EdgeFieldTest {
   private static EdgeField field(ExploredChunks e, int level, int hole) {
      return EdgeField.of(-3, -3, 6, 6, level, hole, k -> e.bits((int)(k >> 32), (int)(long)k));
   }

   private static ExploredChunks square(int x0, int z0, int x1, int z1) {
      ExploredChunks e = new ExploredChunks();
      for (int z = z0; z <= z1; z++) {
         for (int x = x0; x <= x1; x++) {
            e.add(x, z);
         }
      }

      return e;
   }

   @Test
   void itIsAsFarAsTheNearestChunkOfTheOtherKind() {
      Random r = new Random(5);
      ExploredChunks e = square(-20, -14, 12, 17);
      for (int i = 0; i < 25; i++) {
         e.add(r.nextInt(60) - 30, r.nextInt(60) - 30);
      }

      EdgeField f = field(e, 0, 0);
      for (int i = 0; i < 4000; i++) {
         int x = r.nextInt(1200) - 600;
         int z = r.nextInt(1200) - 600;
         boolean known = e.has(x >> 4, z >> 4);
         double best = Double.MAX_VALUE;
         for (int cz = -75; cz < 75; cz++) {
            for (int cx = -75; cx < 75; cx++) {
               if (e.has(cx, cz) != known) {
                  double dx = Math.max(0, Math.max(cx * 16 - x, x - cx * 16 - 15));
                  double dz = Math.max(0, Math.max(cz * 16 - z, z - cz * 16 - 15));
                  best = Math.min(best, Math.hypot(dx, dz));
               }
            }
         }

         assertEquals(known ? best : -best, f.inside(x, z), 0.5, x + ", " + z);
      }
   }

   @Test
   void aChunkAddedAtARegionsCornerChangesTheEdgeInAllFour() {
      ExploredChunks e = square(-40, -40, 40, 40);
      ExploredChunks without = new ExploredChunks();
      for (int z = -40; z <= 40; z++) {
         for (int x = -40; x <= 40; x++) {
            if (x < -6 || z < -6 || x > -1 || z > -1) {
               without.add(x, z);
            }
         }
      }

      EdgeField before = field(without, 0, 16);
      without.add(-1, -1);
      EdgeField after = field(without, 0, 16);
      int[][] spots = {{-5, -5}, {4, -5}, {-5, 4}, {4, 4}};
      for (int[] s : spots) {
         assertTrue(after.inside(s[0], s[1]) > before.inside(s[0], s[1]) + 5.0, s[0] + ", " + s[1]);
         int rx = Math.floorDiv(s[0], 512);
         int rz = Math.floorDiv(s[1], 512);
         assertTrue(before.shows(rx, rz, 1.0, false) && after.shows(rx, rz, 90.0, false));
      }

      assertEquals(e.count() - 35, without.count());
   }

   @Test
   void smallHolesHaveNoEdgeAndTheirCellsSaySo() {
      ExploredChunks e = new ExploredChunks();
      for (int z = -30; z <= 30; z++) {
         for (int x = -30; x <= 30; x++) {
            if (!(x >= -20 && x < -15 && z >= 0 && z < 3) && !(x >= 10 && x < 14 && z >= 0 && z < 4)) {
               e.add(x, z);
            }
         }
      }

      EdgeField f = field(e, 0, EdgeField.HOLE);
      assertTrue(f.inside(-21 * 16 + 8, 24) > 90.0);
      assertEquals(8.0, f.inside(9 * 16 + 8, 24));
      assertEquals(8.0, field(e, 0, 0).inside(-21 * 16 + 8, 24));
      int side = 6 * 32;
      assertEquals(128, f.cells[(96 + 1) * side + 96 - 18] >> 16 & 255);
      assertEquals(0, f.cells[(96 + 1) * side + 96 + 11] >> 16 & 255);
   }

   @Test
   void regionsFarInsideAreLeftOut() {
      EdgeField f = field(square(-64, -64, 63, 63), 0, 16);
      assertFalse(f.shows(0, 0, 160.0, false));
      assertTrue(f.shows(1, 0, 160.0, false));
      assertFalse(f.shows(1, 0, 0.0, false));
      assertTrue(f.shows(2, 0, 0.0, false));
      assertTrue(f.shows(1, 1, 0.0, true));
      assertTrue(f.shows(-9, 0, 0.0, false));
   }

   @Test
   void fromFarOffACellIsWhatHalfOfItsChunksAre() {
      ExploredChunks e = square(-32, -32, 31, 31);
      EdgeField f = field(e, 2, 16);
      assertEquals(6 * 8 * 6 * 8, f.cells.length);
      assertEquals(100.0, f.inside(512 - 100, 0), 0.5);
      assertEquals(-101.0, f.inside(512 + 100, 0), 0.5);
      e.add(40, 0);
      assertArrayEquals(f.cells, field(e, 2, 16).cells);
   }
}
