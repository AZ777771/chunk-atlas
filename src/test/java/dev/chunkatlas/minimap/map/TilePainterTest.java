package dev.chunkatlas.minimap.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.engine.BlockColours;
import dev.chunkatlas.engine.Look;
import dev.chunkatlas.engine.LookColours;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.engine.Surface;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import org.junit.jupiter.api.Test;

class TilePainterTest {
   private static final class Colours implements BlockColours {
      volatile boolean broken;

      @Override
      public int colour(String name) {
         if (this.broken) {
            throw new OutOfMemoryError("not really");
         }

         return BlockColours.builtIn().colour(name);
      }

      @Override
      public String id() {
         return "test";
      }

      @Override
      public LookColours air(String dimension) {
         int fog = dimension.equals("minecraft:the_nether") ? 0xFF0000 : 0x0000FF;
         return new LookColours(new LookColours.Dimension(fog, -1, -1, -1, -1, 0.0, false, false, 0, 32, dev.chunkatlas.engine.CloudSky.HEIGHT), java.util.Map.of());
      }
   }

   private static void put(Long2ObjectOpenHashMap<Tile> tiles, int cx, int cz, int layer) {
      Tile t = new Tile(cx, cz);
      t.columns = new Surface(16);
      java.util.Arrays.fill(t.columns.top, Surface.top(Look.of(0x7FB238, 255, 0, 0L, 0)));
      t.layer = layer;
      tiles.put(Tile.key(cx, cz), t);
   }

   private static int ticks(TilePainter p, Long2ObjectOpenHashMap<Tile> tiles, int layer, int most) throws Exception {
      for (int n = 1; n <= most; n++) {
         p.take(tiles, layer, k -> {
         });
         p.ask(tiles, layer, 0, 0);
         if (tiles.values().stream().allMatch(t -> t.land != null || t.layer != layer)) {
            return n;
         }

         Thread.sleep(5L);
      }

      return -1;
   }

   @Test
   void aSquareWhosePaintingFailedIsPaintedLater() throws Exception {
      Colours colours = new Colours();
      TilePainter p = new TilePainter(colours);
      p.look(Style.classic().flat(), 0, "minecraft:overworld");
      Long2ObjectOpenHashMap<Tile> tiles = new Long2ObjectOpenHashMap<>();
      for (int cx = -6; cx < 6; cx++) {
         put(tiles, cx, -3, Tile.SURFACE);
         p.changed(tiles, Tile.SURFACE, cx, -3);
      }

      colours.broken = true;
      assertEquals(-1, ticks(p, tiles, Tile.SURFACE, 40));
      colours.broken = false;
      assertTrue(ticks(p, tiles, Tile.SURFACE, 4000) > 0);
   }

   @Test
   void allOfALayerIsPaintedAgain() throws Exception {
      TilePainter p = new TilePainter(new Colours());
      p.look(Style.classic().flat(), 0, "minecraft:overworld");
      Long2ObjectOpenHashMap<Tile> tiles = new Long2ObjectOpenHashMap<>();
      for (int i = 0; i < 4000; i++) {
         put(tiles, i % 80 - 10, i / 80 - 10, i % 37 == 0 ? 20 : 21);
      }

      p.again(tiles, 20, 0, 0);
      assertTrue(ticks(p, tiles, 20, 4000) > 0);
      assertFalse(tiles.values().stream().anyMatch(t -> t.land != null && t.layer != 20));
   }

   @Test
   void aDimensionsAirIsOnTheMinimap() throws Exception {
      int[] seen = new int[2];
      for (int i = 0; i < 2; i++) {
         TilePainter p = new TilePainter(new Colours());
         Long2ObjectOpenHashMap<Tile> tiles = new Long2ObjectOpenHashMap<>();
         put(tiles, 0, 0, 0);
         p.look(Style.shipped("vanilla").flat(), 0, i == 0 ? "minecraft:the_nether" : "minecraft:the_end");
         p.changed(tiles, 0, 0, 0);
         assertTrue(ticks(p, tiles, 0, 2000) > 0);
         seen[i] = tiles.get(Tile.key(0, 0)).land.air(1, 1, 4, 0);
      }

      assertTrue((seen[0] & 255) > (seen[1] & 255) + 40, Integer.toHexString(seen[0]));
      assertTrue((seen[1] >> 16 & 255) > (seen[0] >> 16 & 255) + 40, Integer.toHexString(seen[1]));
   }

   @Test
   void emptyChunksHaveTheAirOfTheirNeighbours() throws Exception {
      TilePainter p = new TilePainter(new Colours());
      Long2ObjectOpenHashMap<Tile> tiles = new Long2ObjectOpenHashMap<>();
      put(tiles, 0, 0, 0);
      put(tiles, 1, 0, 0);
      java.util.Arrays.fill(tiles.get(Tile.key(0, 0)).columns.top, 0, 128, 0);
      java.util.Arrays.fill(tiles.get(Tile.key(1, 0)).columns.top, 0);
      p.look(Style.shipped("vanilla").flat(), 0, "minecraft:the_nether");
      p.changed(tiles, 0, 0, 0);
      p.changed(tiles, 0, 1, 0);
      assertTrue(ticks(p, tiles, 0, 2000) > 0);
      dev.chunkatlas.engine.ChunkLand one = tiles.get(Tile.key(0, 0)).land;
      dev.chunkatlas.engine.ChunkLand other = tiles.get(Tile.key(1, 0)).land;
      assertEquals(one.colour(4, 1, 16), other.colour(4, 1, 16));
      assertEquals(one.what(4, 1, 16), other.what(4, 1, 16));
      assertEquals(one.air(1, 0, 4, 0), other.air(1, 0, 4, 0));
   }

   private static Surface land(java.util.Random r) {
      Surface s = new Surface(16);
      int kind = r.nextInt(5);
      int high = 60 + r.nextInt(60);
      for (int i = 0; i < 256; i++) {
         boolean water = kind == 0 && (i & 15) > 4;
         int height = kind == 1 && (i & 15) < 3 ? high + 50 : high + (i * 7 >> 4) % 5;
         s.top[i] = kind == 2 && i < 90 ? 0 : Surface.top(Look.of(kind == 3 ? 0x8F7748 : 0x7FB238, 255, 0, 0L, 0));
         s.height[i] = (short)height;
         s.depth[i] = (byte)(water ? 6 : 0);
      }

      return s;
   }

   private static void settle(TilePainter p, Long2ObjectOpenHashMap<Tile> tiles, int ms) throws Exception {
      for (int n = 0; n < ms / 10; n++) {
         p.take(tiles, 0, k -> {
         });
         p.ask(tiles, 0, 0, 0);
         Thread.sleep(10L);
      }
   }

   @Test
   void whatIsPaintedInPartsIsAsPaintedAtOnce() throws Exception {
      java.util.Random r = new java.util.Random(5L);
      for (String name : new String[]{"storybook", "classic"}) {
         TilePainter p = new TilePainter(new Colours());
         p.look(Style.shipped(name).flat(), 0, "minecraft:overworld");
         Long2ObjectOpenHashMap<Tile> tiles = new Long2ObjectOpenHashMap<>();
         for (int n = 0; n < 500; n++) {
            int cx = r.nextInt(18) - 9;
            int cz = r.nextInt(18) - 9;
            Tile t = tiles.computeIfAbsent(Tile.key(cx, cz), k -> new Tile(cx, cz));
            t.layer = 0;
            t.columns = land(r);
            p.changed(tiles, 0, cx, cz);
            if (n % 10 == 0) {
               settle(p, tiles, 40);
            }
         }

         settle(p, tiles, 6000);
         Long2ObjectOpenHashMap<Tile> all = new Long2ObjectOpenHashMap<>();
         for (Tile t : tiles.values()) {
            Tile copy = new Tile(t.cx, t.cz);
            copy.layer = 0;
            copy.columns = t.columns;
            all.put(Tile.key(t.cx, t.cz), copy);
         }

         TilePainter once = new TilePainter(new Colours());
         once.look(Style.shipped(name).flat(), 0, "minecraft:overworld");
         once.again(all, 0, 0, 0);
         assertTrue(ticks(once, all, 0, 4000) > 0);
         for (Tile t : tiles.values()) {
            assertTrue(t.land.same(all.get(Tile.key(t.cx, t.cz)).land), name + " " + t.cx + ", " + t.cz);
         }
      }
   }

   @Test
   void aChunkReadAgainIsNotDrawnAgain() throws Exception {
      TilePainter p = new TilePainter(new Colours());
      p.look(Style.shipped("default").flat(), 0, "minecraft:overworld");
      Long2ObjectOpenHashMap<Tile> tiles = new Long2ObjectOpenHashMap<>();
      put(tiles, 0, 0, 0);
      p.changed(tiles, 0, 0, 0);
      assertTrue(ticks(p, tiles, 0, 2000) > 0);
      dev.chunkatlas.engine.ChunkLand had = tiles.get(Tile.key(0, 0)).land;
      p.again(tiles, 0, 0, 0);
      settle(p, tiles, 1500);
      assertTrue(had == tiles.get(Tile.key(0, 0)).land);
   }
}
