package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class ExploredRectsTest {
   private static long[] bits(int... chunks) {
      long[] out = new long[ChunkSelection.WORDS];
      for (int k = 0; k < chunks.length; k += 2) {
         int i = ChunkSelection.index(chunks[k], chunks[k + 1]);
         out[i >> 6] |= 1L << (i & 63);
      }

      return out;
   }

   private static void assertExact(long[] bits, int[][] rects, boolean wanted) {
      int[] held = new int[1024];
      for (int[] r : rects) {
         assertTrue(r[2] > 0 && r[3] > 0 && r[0] >= 0 && r[1] >= 0 && r[0] + r[2] <= 32 && r[1] + r[3] <= 32);
         for (int z = r[1]; z < r[1] + r[3]; z++) {
            for (int x = r[0]; x < r[0] + r[2]; x++) {
               held[z * 32 + x]++;
            }
         }
      }

      for (int z = 0; z < 32; z++) {
         for (int x = 0; x < 32; x++) {
            int i = ChunkSelection.index(x, z);
            boolean set = bits != null && (bits[i >> 6] & 1L << (i & 63)) != 0L;
            assertEquals(set == wanted ? 1 : 0, held[z * 32 + x], "chunk " + x + "," + z);
         }
      }
   }

   @Test
   void emptyHasNoRectanglesAndOneComplement() {
      assertEquals(0, ExploredRects.covering(new long[16]).length);
      assertEquals(0, ExploredRects.covering(null).length);
      assertArrayEquals(new int[]{0, 0, 32, 32}, ExploredRects.complement(null)[0]);
      assertEquals(1, ExploredRects.complement(new long[16]).length);
   }

   @Test
   void fullIsOneRectangle() {
      long[] full = new long[16];
      java.util.Arrays.fill(full, -1L);
      int[][] r = ExploredRects.covering(full);
      assertEquals(1, r.length);
      assertArrayEquals(new int[]{0, 0, 32, 32}, r[0]);
      assertEquals(0, ExploredRects.complement(full).length);
   }

   @Test
   void aSingleChunk() {
      long[] one = bits(5, 7);
      int[][] r = ExploredRects.covering(one);
      assertEquals(1, r.length);
      assertArrayEquals(new int[]{5, 7, 1, 1}, r[0]);
      assertExact(one, ExploredRects.complement(one), false);
      assertEquals(1023, ExploredRects.chunks(ExploredRects.complement(one)));
   }

   @Test
   void anLShapeIsTwoRectangles() {
      long[] shape = bits(2, 2, 2, 3, 2, 4, 3, 4, 4, 4);
      int[][] r = ExploredRects.covering(shape);
      assertEquals(2, r.length);
      assertExact(shape, r, true);
      assertEquals(5, ExploredRects.chunks(r));
   }

   @Test
   void aCheckerboardIsFiveHundredAndTwelveRectangles() {
      long[] board = new long[16];
      for (int z = 0; z < 32; z++) {
         for (int x = 0; x < 32; x++) {
            if ((x + z) % 2 == 0) {
               int i = ChunkSelection.index(x, z);
               board[i >> 6] |= 1L << (i & 63);
            }
         }
      }

      int[][] r = ExploredRects.covering(board);
      assertEquals(512, r.length);
      assertExact(board, r, true);
      assertEquals(512, ExploredRects.complement(board).length);
   }

   @Test
   void randomBitsAreCoveredExactlyOnce() {
      Random random = new Random(7);
      for (int round = 0; round < 50; round++) {
         long[] bits = new long[16];
         int density = 1 + random.nextInt(20);
         for (int w = 0; w < 16; w++) {
            long word = -1L;
            for (int k = 0; k < density % 4; k++) {
               word &= random.nextLong();
            }

            bits[w] = density > 10 ? ~word : word;
         }

         int[][] in = ExploredRects.covering(bits);
         int[][] out = ExploredRects.complement(bits);
         assertExact(bits, in, true);
         assertExact(bits, out, false);
         int set = 0;
         for (long w : bits) {
            set += Long.bitCount(w);
         }

         assertEquals(set, ExploredRects.chunks(in));
         assertEquals(1024 - set, ExploredRects.chunks(out));
         assertFalse(in.length > 512 || out.length > 512);
      }
   }

   @Test
   void dimmedHoldsDrawnChunksNotExplored() {
      long[] saved = bits(1, 1, 2, 2, 3, 3);
      long[] live = bits(2, 2, 7, 7, 8, 8);
      long[] explored = bits(3, 3, 8, 8, 20, 20);
      assertArrayEquals(bits(1, 1, 2, 2, 7, 7), ExploredRects.dimmed(saved, live, explored));
   }

   @Test
   void dimmedNeverHoldsLandNeitherSavedNorLive() {
      long[] dim = ExploredRects.dimmed(bits(1, 1), bits(9, 9), bits());
      int[][] rects = ExploredRects.covering(dim);
      assertEquals(2, ExploredRects.chunks(rects));
      assertNull(ExploredRects.dimmed(bits(1, 1), bits(9, 9), bits(1, 1, 9, 9)));
      assertNull(ExploredRects.dimmed(null, null, null));
      assertArrayEquals(bits(4, 4), ExploredRects.dimmed(null, bits(4, 4), null));
   }
}
