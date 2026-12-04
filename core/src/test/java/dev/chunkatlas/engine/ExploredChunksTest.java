package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ExploredChunksTest {
   @Test
   void addAndHasWorkAcrossNegativeCoordinates() {
      ExploredChunks e = new ExploredChunks();
      assertTrue(e.add(-1, -1));
      assertTrue(e.add(0, 0));
      assertTrue(e.add(-33, 31));
      assertFalse(e.add(-1, -1));
      assertTrue(e.has(-1, -1));
      assertTrue(e.has(0, 0));
      assertTrue(e.has(-33, 31));
      assertFalse(e.has(1, 1));
      assertFalse(e.has(-2, -1));
      assertFalse(e.has(-32, 31));
      assertEquals(3, e.count());
      assertEquals(3, e.regions().size());
   }

   @Test
   void roundTripsThroughBytes() throws IOException {
      ExploredChunks e = new ExploredChunks();
      for (int x = -40; x < 40; x += 3) {
         for (int z = -35; z < 70; z += 5) {
            e.add(x, z);
         }
      }

      ExploredChunks back = ExploredChunks.fromBytes(e.toBytes());
      assertEquals(e.count(), back.count());
      assertEquals(e.regions(), back.regions());
      for (long r : e.regions()) {
         assertTrue(Arrays.equals(e.bits((int)(r >> 32), (int)r), back.bits((int)(r >> 32), (int)r)));
      }
   }

   @Test
   void mergeAddsTheOthersChunks() {
      ExploredChunks a = new ExploredChunks();
      a.add(1, 1);
      a.add(-70, 4);
      ExploredChunks b = new ExploredChunks();
      b.add(1, 1);
      b.add(2, 2);
      a.merge(b);
      assertEquals(3, a.count());
      assertTrue(a.has(2, 2));
      assertEquals(1, b.count() - 1);
   }

   @Test
   void aTruncatedOrWrongFileIsUnreadable() {
      ExploredChunks e = new ExploredChunks();
      e.add(5, 5);
      e.add(100, 100);
      byte[] whole = e.toBytes();
      assertThrows(IOException.class, () -> ExploredChunks.fromBytes(Arrays.copyOf(whole, whole.length - 1)));
      assertThrows(IOException.class, () -> ExploredChunks.fromBytes(Arrays.copyOf(whole, 6)));
      assertThrows(IOException.class, () -> ExploredChunks.fromBytes(new byte[0]));
      assertThrows(IOException.class, () -> ExploredChunks.fromBytes(new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12}));
   }

   @Test
   void aSolidThousandBy1000SquareHoldsOneRegionPerThirtyTwoBy32AndCountsUnder300Kb() {
      ExploredChunks e = new ExploredChunks();
      for (int x = 0; x < 1000; x++) {
         for (int z = 0; z < 1000; z++) {
            e.add(x - 500, z - 500);
         }
      }

      assertEquals(1_000_000, e.count());
      assertEquals(32 * 32, e.regions().size());
      assertTrue(e.bytesHeld() < 300_000, "held " + e.bytesHeld());
   }
}
