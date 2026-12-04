package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class InvertInRegionsTest {
   private static long[] all() {
      long[] m = new long[16];
      java.util.Arrays.fill(m, -1L);
      return m;
   }

   private static Map<Long, long[]> present(int... regions) {
      Map<Long, long[]> p = new HashMap<>();
      for (int i = 0; i < regions.length; i += 2) {
         p.put(WorldLayout.key(regions[i], regions[i + 1]), all());
      }

      return p;
   }

   @Test
   void onlyRegionsHoldingSelectedChunksAreFlipped() {
      Map<Long, long[]> present = present(0, 0, 1, 0, 5, 5);
      ChunkSelection sel = new ChunkSelection();
      sel.add(3, 4);
      sel.add(32 + 7, 2);
      ChunkSelection out = sel.invertedIn(present);
      assertFalse(out.contains(3, 4));
      assertTrue(out.contains(4, 4));
      assertFalse(out.contains(39, 2));
      assertTrue(out.contains(38, 2));
      assertEquals(2 * 1023, out.size());
      assertEquals(0, out.count(5, 5));
      assertEquals(2, out.regions().size());
   }

   @Test
   void aFullySelectedRegionEndsEmpty() {
      Map<Long, long[]> present = present(0, 0, 1, 0);
      ChunkSelection sel = new ChunkSelection();
      sel.add(0, 0, all());
      sel.add(32, 0);
      ChunkSelection out = sel.invertedIn(present);
      assertEquals(0, out.count(0, 0));
      assertEquals(1023, out.count(1, 0));
      assertEquals(1023, out.size());
   }

   @Test
   void chunksNotSavedStayUnselected() {
      Map<Long, long[]> present = new HashMap<>();
      long[] some = new long[16];
      some[0] = 0b111;
      present.put(WorldLayout.key(0, 0), some);
      ChunkSelection sel = new ChunkSelection();
      sel.add(0, 0);
      ChunkSelection out = sel.invertedIn(present);
      assertEquals(2, out.size());
      assertFalse(out.contains(0, 0));
      assertTrue(out.contains(1, 0));
      assertTrue(out.contains(2, 0));
   }

   @Test
   void nothingSelectedStaysNothingSelected() {
      assertTrue(new ChunkSelection().invertedIn(present(0, 0)).isEmpty());
   }

   @Test
   void theSelectionItselfIsLeftAlone() {
      ChunkSelection sel = new ChunkSelection();
      sel.add(1, 1);
      sel.invertedIn(present(0, 0));
      assertEquals(1, sel.size());
      assertTrue(sel.contains(1, 1));
   }
}
