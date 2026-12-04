package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SelectionLimitTest {
   private static int bits(long[] mask) {
      int n = 0;
      for (long w : mask) {
         n += Long.bitCount(w);
      }

      return n;
   }

   @Test
   void chunksAreAllowedUpToThirtyMillionBlocks() {
      assertTrue(SelectionLimit.allowed(1_874_999, -1_874_999));
      assertFalse(SelectionLimit.allowed(1_875_000, 0));
      assertFalse(SelectionLimit.allowed(0, -1_875_000));
      assertFalse(SelectionLimit.allowed(Integer.MIN_VALUE, 0));
   }

   @Test
   void aRegionAtTheEdgeIsClippedNotRefused() {
      assertEquals(1024, bits(SelectionLimit.region(0, 0)));
      assertEquals(1024, bits(SelectionLimit.region(-58_593, 58_592)));
      assertEquals(24 * 32, bits(SelectionLimit.region(58_593, 0)));
      assertEquals(23 * 32, bits(SelectionLimit.region(-58_594, 0)));
      assertEquals(23 * 23, bits(SelectionLimit.region(-58_594, -58_594)));
      assertNull(SelectionLimit.region(-58_595, 0));
      assertNull(SelectionLimit.region(0, 58_595));
   }

   @Test
   void everyChunkOfAClippedRegionAgreesWithAllowed() {
      long[] mask = SelectionLimit.region(58_593, 0);
      assertNotNull(mask);
      ChunkSelection sel = new ChunkSelection();
      sel.add(58_593, 0, mask);
      for (int x = 58_593 * 32; x < 58_593 * 32 + 32; x++) {
         assertEquals(SelectionLimit.allowed(x, 5), sel.contains(x, 5));
      }
   }

   @Test
   void withinKeepsOnlySavedChunks() {
      ChunkSelection sel = new ChunkSelection();
      sel.addRect(0, 0, 2, 2, allOf(0, 0));
      Map<Long, long[]> present = new HashMap<>();
      ChunkSelection saved = new ChunkSelection();
      saved.add(0, 0);
      saved.add(2, 2);
      saved.add(40, 40);
      present.put(WorldLayout.key(0, 0), saved.bits(0, 0));
      ChunkSelection kept = sel.within(present);
      assertEquals(2, kept.size());
      assertTrue(kept.contains(0, 0));
      assertTrue(kept.contains(2, 2));
      assertEquals(9, sel.size());
      assertEquals(0, sel.within(new HashMap<>()).size());
   }

   private static Map<Long, long[]> allOf(int rx, int rz) {
      Map<Long, long[]> all = new HashMap<>();
      long[] every = new long[16];
      java.util.Arrays.fill(every, -1L);
      all.put(WorldLayout.key(rx, rz), every);
      return all;
   }
}
