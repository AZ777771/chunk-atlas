package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class SouthEdgesTest {
   private static final String DIM = "minecraft:overworld";
   private static final int STONE = 1;

   private static int tower(int x, int y, int z) {
      if (y <= 60) {
         return STONE;
      }

      return x == 4 && z == 15 && y >= 90 && y <= 100 ? STONE : 0;
   }

   private static long look(PainterTest.World w, int x, int y, int z) {
      int id = w.at(x, y, z);
      return id == 0 ? 0L : PainterTest.COLOURS.look(BlockColours.legacyName(id, 0));
   }

   private static Sides.Chunk saved(int cz, boolean south) {
      return saved(SouthEdgesTest::tower, 0, cz, south);
   }

   static Sides.Chunk saved(PainterTest.World w, int cx, int cz, boolean south) {
      ChunkDecoder d = new ChunkDecoder(PainterTest.COLOURS);
      d.withSides = true;
      if (south) {
         Map<String, Object> low = PainterTest.chunk(w, cx, cz + 1);
         assertTrue(d.decode(low, ChunkDecoder.facts(low)));
         d.openSouth = d.openNorth.clone();
      }

      Map<String, Object> root = PainterTest.chunk(w, cx, cz);
      assertTrue(d.decode(root, ChunkDecoder.facts(root)));
      return d.sides();
   }

   private static SouthEdges.Result live(SouthEdges edges, ChunkDecoder reader, int cz) {
      return live(edges, reader, SouthEdgesTest::tower, 0, cz);
   }

   static SouthEdges.Result live(SouthEdges edges, ChunkDecoder reader, PainterTest.World w, int cx, int cz) {
      ChunkDecoder d = new ChunkDecoder(PainterTest.COLOURS);
      d.withSides = true;
      Map<String, Object> root = PainterTest.chunk(w, cx, cz);
      assertTrue(d.decode(root, ChunkDecoder.facts(root)));
      Surface s = new Surface(16);
      short[] height = new short[256];
      byte[] depth = new byte[256];
      int[] clearY = new int[256];
      for (int i = 0; i < 256; i++) {
         height[i] = (short)d.height[i];
         depth[i] = (byte)d.water[i];
         clearY[i] = Integer.MIN_VALUE;
      }

      s.putChunk(0, 0, d.top, d.cover, height, depth, d.biome, d.light);
      int x = cx * 16;
      int z = cz * 16;
      return edges.read(reader, cx, cz, s, clearY, (column, y) -> look(w, x + (column & 15), y, z + (column >> 4)), 0, 128);
   }

   static void same(Sides.Chunk want, Sides.Chunk have) {
      assertArrayEquals(want.count, have.count);
      assertArrayEquals(want.runs, have.runs);
      assertArrayEquals(want.palette, have.palette);
   }

   @Test
   void aLiveChunkWithItsSouthernNeighbourHasTheSidesOfTheSavedOne() {
      SouthEdges edges = new SouthEdges();
      edges.use(DIM);
      ChunkDecoder reader = new ChunkDecoder(null);
      live(edges, reader, 1);
      SouthEdges.Result r = live(edges, reader, 0);
      assertFalse(r.northAgain());
      same(saved(0, true), r.sides());
      assertFalse(java.util.Arrays.equals(saved(0, false).runs, r.sides().runs));
   }

   @Test
   void withoutANeighbourItIsReadBlind() {
      SouthEdges edges = new SouthEdges();
      edges.use(DIM);
      same(saved(0, false), live(edges, new ChunkDecoder(null), 0).sides());
   }

   @Test
   void theOrderOfReadingMakesNoDifference() {
      ChunkDecoder reader = new ChunkDecoder(null);
      SouthEdges southFirst = new SouthEdges();
      southFirst.use(DIM);
      live(southFirst, reader, 1);
      Sides.Chunk want = live(southFirst, reader, 0).sides();

      SouthEdges northFirst = new SouthEdges();
      northFirst.use(DIM);
      SouthEdges.Result blind = live(northFirst, reader, 0);
      assertFalse(blind.northAgain());
      assertTrue(live(northFirst, reader, 1).northAgain());
      SouthEdges.Result again = live(northFirst, reader, 0);
      assertFalse(again.northAgain());
      same(want, again.sides());
      assertFalse(live(northFirst, reader, 1).northAgain());
      assertTrue(northFirst.known(0, 0));
      assertEquals(false, northFirst.known(0, 5));
   }
}
