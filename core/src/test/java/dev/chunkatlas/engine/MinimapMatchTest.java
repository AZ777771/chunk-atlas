package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class MinimapMatchTest {
   private static final double[] RANGE = {0.0, 600.0};

   @Test
   void onlyTheChunkDataViewsCarryOver() {
      assertEquals(ChunkHeat.Kind.LAST_CHANGED, ChunkHeat.Kind.of("LAST_CHANGED"));
      assertEquals(ChunkHeat.Kind.STATUS, ChunkHeat.Kind.of("STATUS"));
      assertNull(ChunkHeat.Kind.of("TERRAIN"));
      assertNull(ChunkHeat.Kind.of("CUSTOM"));
      assertNull(ChunkHeat.Kind.of(""));
      assertNull(ChunkHeat.Kind.of(null));
   }

   @Test
   void aServerAllowsNoChunkDataView() {
      for (ChunkHeat.Kind k : ChunkHeat.Kind.values()) {
         assertEquals("TERRAIN", MinimapMatch.allowedView(k.name(), true));
         assertEquals(k.name(), MinimapMatch.allowedView(k.name(), false));
      }

      assertEquals("TERRAIN", MinimapMatch.allowedView("CUSTOM", true));
      assertEquals("TERRAIN", MinimapMatch.allowedView(null, true));
      assertEquals("TERRAIN", MinimapMatch.allowedView("TERRAIN", true));
      assertEquals("CUSTOM", MinimapMatch.allowedView("CUSTOM", false));
   }

   @Test
   void chunkLinesShowForChunksAndBothOnly() {
      assertEquals(false, MinimapMatch.chunkLines(0));
      assertEquals(true, MinimapMatch.chunkLines(1));
      assertEquals(false, MinimapMatch.chunkLines(2));
      assertEquals(true, MinimapMatch.chunkLines(3));
   }

   @Test
   void offAddsNothingToTheCacheKeyWhateverTheOtherInputsAre() {
      assertEquals(0, MinimapMatch.key(false, ChunkHeat.Kind.STATUS, RANGE, true, true, true));
      assertEquals(0, MinimapMatch.key(false, null, null, false, false, false));
   }

   @Test
   void onChangesTheKeyWithTheViewItsRangeAndEachLayer() {
      int base = MinimapMatch.key(true, ChunkHeat.Kind.TIME_PLAYED, RANGE, false, false, false);
      assertNotEquals(0, base);
      assertNotEquals(base, MinimapMatch.key(true, ChunkHeat.Kind.LAST_CHANGED, RANGE, false, false, false));
      assertNotEquals(base, MinimapMatch.key(true, ChunkHeat.Kind.TIME_PLAYED, new double[]{0.0, 601.0}, false, false, false));
      assertNotEquals(base, MinimapMatch.key(true, ChunkHeat.Kind.TIME_PLAYED, RANGE, true, false, false));
      assertNotEquals(base, MinimapMatch.key(true, ChunkHeat.Kind.TIME_PLAYED, RANGE, false, true, false));
      assertNotEquals(base, MinimapMatch.key(true, ChunkHeat.Kind.TIME_PLAYED, RANGE, false, false, true));
      assertNotEquals(base, MinimapMatch.key(true, null, null, false, false, false));
      assertEquals(base, MinimapMatch.key(true, ChunkHeat.Kind.TIME_PLAYED, RANGE.clone(), false, false, false));
   }

   @Test
   void theColourIsTheFullMapsRamp() {
      RegionFacts f = new RegionFacts();
      f.state[5] = RegionFacts.FULL;
      f.inhabited[5] = 1200L * 600;
      assertEquals(0xC0000000 | ChunkHeat.ramp(1.0), ChunkHeat.heat(ChunkHeat.Kind.TIME_PLAYED, f, 5, 0L, RANGE));
      assertEquals(0xC0EF4444, ChunkHeat.heat(ChunkHeat.Kind.TIME_PLAYED, f, 5, 0L, RANGE));
      f.state[6] = RegionFacts.FULL;
      assertEquals(0x90101418, ChunkHeat.heat(ChunkHeat.Kind.TIME_PLAYED, f, 6, 0L, RANGE));
      assertEquals(0, ChunkHeat.heat(ChunkHeat.Kind.TIME_PLAYED, f, 7, 0L, RANGE));
      assertEquals(0, ChunkHeat.heat(ChunkHeat.Kind.CHESTS, f, 5, 0L, ChunkHeat.defaultRange(ChunkHeat.Kind.CHESTS)));
   }

   @Test
   void lastChangedUsesDaysAgoAndDataVersionTheRangeOfWhatIsHeld() {
      RegionFacts f = new RegionFacts();
      f.state[0] = RegionFacts.FULL;
      f.savedAt[0] = 1000;
      f.dataVersion[0] = 100;
      f.state[1] = RegionFacts.FULL;
      f.dataVersion[1] = 300;
      long now = 1000 + 86400L * 365;
      assertEquals(0xC0000000 | ChunkHeat.ramp(0.0), ChunkHeat.heat(ChunkHeat.Kind.LAST_CHANGED, f, 0, now, ChunkHeat.defaultRange(ChunkHeat.Kind.LAST_CHANGED)));
      double[] r = ChunkHeat.dataVersionRange(java.util.List.of(f));
      assertEquals(100.0, r[0]);
      assertEquals(300.0, r[1]);
      assertEquals(0xC0000000 | ChunkHeat.ramp(1.0), ChunkHeat.heat(ChunkHeat.Kind.DATA_VERSION, f, 1, 0L, r));
   }

   @Test
   void aLayerUsesTheFullMapsValueOnlyWhileLinked() {
      for (boolean own : new boolean[]{false, true}) {
         for (boolean full : new boolean[]{false, true}) {
            assertEquals(full, MinimapMatch.layer(true, own, full));
            assertEquals(own, MinimapMatch.layer(false, own, full));
         }
      }
   }

   @Test
   void flippingChunkLinesKeepsTheRegionLines() {
      assertEquals(1, MinimapMatch.flipChunkLines(0));
      assertEquals(0, MinimapMatch.flipChunkLines(1));
      assertEquals(3, MinimapMatch.flipChunkLines(2));
      assertEquals(2, MinimapMatch.flipChunkLines(3));
   }
}
