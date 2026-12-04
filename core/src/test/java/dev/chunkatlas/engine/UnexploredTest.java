package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class UnexploredTest {
   private static long[] bits(int... chunks) {
      long[] out = new long[ChunkSelection.WORDS];
      for (int k = 0; k < chunks.length; k += 2) {
         int i = ChunkSelection.index(chunks[k], chunks[k + 1]);
         out[i >> 6] |= 1L << (i & 63);
      }

      return out;
   }

   @Test
   void onlyASavedChunkNotExploredIsHidden() {
      long[] saved = bits(1, 1, 2, 2);
      long[] explored = bits(2, 2);
      assertTrue(Unexplored.hidden(Unexplored.HIDDEN, false, saved, explored, 1, 1));
      assertFalse(Unexplored.hidden(Unexplored.HIDDEN, false, saved, explored, 2, 2));
      assertFalse(Unexplored.hidden(Unexplored.HIDDEN, false, saved, explored, 3, 3));
      assertFalse(Unexplored.hidden(Unexplored.HIDDEN, false, null, null, 1, 1));
      assertTrue(Unexplored.hidden(Unexplored.HIDDEN, false, saved, null, 2, 2));
   }

   @Test
   void editingOrOtherModesHideNothing() {
      long[] saved = bits(1, 1);
      assertFalse(Unexplored.hidden(Unexplored.HIDDEN, true, saved, null, 1, 1));
      assertFalse(Unexplored.hidden(Unexplored.GREYED, false, saved, null, 1, 1));
      assertFalse(Unexplored.hidden(Unexplored.SHOWN, false, saved, null, 1, 1));
      assertNull(Unexplored.hiddenBits(Unexplored.GREYED, false, saved, null));
      assertNull(Unexplored.hiddenBits(Unexplored.HIDDEN, true, saved, null));
   }

   @Test
   void greyedDimsOnlySavedUnexploredChunks() {
      long[] saved = bits(1, 1, 2, 2);
      long[] explored = bits(2, 2);
      assertTrue(Unexplored.dimmed(Unexplored.GREYED, false, saved, explored, 1, 1));
      assertFalse(Unexplored.dimmed(Unexplored.GREYED, false, saved, explored, 2, 2));
      assertFalse(Unexplored.dimmed(Unexplored.GREYED, false, saved, explored, 5, 5));
      assertFalse(Unexplored.dimmed(Unexplored.HIDDEN, false, saved, explored, 1, 1));
      assertFalse(Unexplored.dimmed(Unexplored.GREYED, true, saved, explored, 1, 1));
   }

   @Test
   void negativeChunksAndBitsAgree() {
      long[] saved = bits(-1, -1, -33, 31, 0, 0);
      long[] explored = bits(0, 0);
      long[] hidden = Unexplored.hiddenBits(Unexplored.HIDDEN, false, saved, explored);
      assertArrayEquals(bits(-1, -1, -33, 31), hidden);
      assertArrayEquals(hidden, Unexplored.dimmedBits(Unexplored.GREYED, false, saved, explored));
      assertNull(Unexplored.hiddenBits(Unexplored.HIDDEN, false, saved, saved));
      assertNull(Unexplored.hiddenBits(Unexplored.HIDDEN, false, null, explored));
   }
}
