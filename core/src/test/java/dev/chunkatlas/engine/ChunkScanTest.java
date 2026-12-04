package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ChunkScanTest {
   @Test
   void anUnreadableChunkIsNeverAskedForWhateverTheMode() {
      assertFalse(ChunkScan.asked(false, false, false, false, false));
      assertFalse(ChunkScan.asked(false, true, false, true, false));
      assertFalse(ChunkScan.asked(false, true, true, false, true));
      assertFalse(ChunkScan.asked(false, false, false, true, true));
   }

   @Test
   void loadModeAsksForEveryReadableChunk() {
      assertTrue(ChunkScan.asked(true, true, true, false, true));
      assertTrue(ChunkScan.asked(true, true, false, false, true));
      assertTrue(ChunkScan.asked(true, false, false, false, true));
   }

   @Test
   void skipModeAsksForMissingChunksAndHalfMadeOnesOnlyWhenFinishing() {
      assertTrue(ChunkScan.asked(true, false, false, false, false));
      assertFalse(ChunkScan.asked(true, true, true, false, false));
      assertFalse(ChunkScan.asked(true, true, false, false, false));
      assertTrue(ChunkScan.asked(true, true, false, true, false));
      assertFalse(ChunkScan.asked(true, true, true, true, false));
   }
}
