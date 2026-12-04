package dev.chunkatlas.minimap.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.StillLight;
import dev.chunkatlas.engine.BlockColours;
import dev.chunkatlas.engine.LiveLand;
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
         return new LookColours(new LookColours.Dimension(fog, -1, -1, -1, -1, 0.0, false, false, 0, 32), java.util.Map.of());
      }
   }

   private static final StillLight.Lighter LIGHT = (argb, land, side, numbers, place) -> {
      int[] out = argb.clone();
      double x = number(numbers, 0);
      double up = number(numbers, 1);
      double z = number(numbers, 2);
      for (int i = 0; i < out.length; i++) {
         int fog = land.air.length == 0 ? 0 : land.air[(i / side / 4 * (side / 4) + i % side / 4) * 2];
         int c = out[i];
         for (int k = 0; k < 3; k++) {
            int had = c >> 16 - k * 8 & 255;
            int now = had + ((fog >> k * 8 & 255) - had) * (fog >>> 24) / 255;
            c = c & ~(255 << 16 - k * 8) | now << 16 - k * 8;
         }

         double flat = Math.sqrt(x * x + z * z);
         boolean shade = false;
         for (int far = 1; far < 60 && land.heights.length > 0 && flat > 0.1 && !shade; far++) {
            int row = (int)Math.floor(i / side + 0.5 + z / flat * far) - land.from;
            int at = row * land.wide + (int)Math.floor(i % side + 0.5 + x / flat * far) + LiveLand.AROUND;
            shade = row >= 0 && row < land.rows() && (land.heights[at] & 0xFFFF) > (land.pixels[i] & 0xFFFF) + 32 + far * 16 * up / flat;
         }

         out[i] = argb[i] == 0 ? 0 : shade ? StillLight.SHADED << 24 | c >> 1 & 0x7F7F7F : c;
      }

      return new StillLight.Asked() {
         int asked;

         @Override
         public int[] pixels() {
            return ++this.asked < 4 ? null : out;
         }

         @Override
         public void drop() {
         }
      };
   };

   private static double number(int[] numbers, int i) {
      return (numbers[i] & 0xFFFFFFFFL) / 65536.0 - 32768.0;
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
         if (tiles.values().stream().allMatch(t -> t.painted || t.layer != layer)) {
            return n;
         }

         Thread.sleep(5L);
      }

      return -1;
   }

   @Test
   void aSquareWhosePaintingFailedIsPaintedLater() throws Exception {
      Colours colours = new Colours();
      TilePainter p = new TilePainter(colours, LIGHT);
      p.look(Style.classic().flat(), Style.classic(), 0, "minecraft:overworld", 12.5, true);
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
      TilePainter p = new TilePainter(new Colours(), LIGHT);
      p.look(Style.classic().flat(), Style.classic(), 0, "minecraft:overworld", 12.5, true);
      Long2ObjectOpenHashMap<Tile> tiles = new Long2ObjectOpenHashMap<>();
      for (int i = 0; i < 4000; i++) {
         put(tiles, i % 80 - 10, i / 80 - 10, i % 37 == 0 ? 20 : 21);
      }

      p.again(tiles, 20, 0, 0);
      assertTrue(ticks(p, tiles, 20, 4000) > 0);
      assertFalse(tiles.values().stream().anyMatch(t -> t.painted && t.layer != 20));
   }

   @Test
   void aDimensionsAirIsOnTheMinimap() throws Exception {
      int[] seen = new int[2];
      for (int i = 0; i < 2; i++) {
         TilePainter p = new TilePainter(new Colours(), LIGHT);
         Long2ObjectOpenHashMap<Tile> tiles = new Long2ObjectOpenHashMap<>();
         put(tiles, 0, 0, 0);
         p.look(Style.shipped("vanilla").flat(), Style.shipped("vanilla"), 0, i == 0 ? "minecraft:the_nether" : "minecraft:the_end", 12.5, true);
         p.changed(tiles, 0, 0, 0);
         assertTrue(ticks(p, tiles, 0, 2000) > 0);
         seen[i] = tiles.get(Tile.key(0, 0)).pixels[100];
      }

      assertTrue((seen[0] >> 16 & 255) > (seen[1] >> 16 & 255) + 40, Integer.toHexString(seen[0]));
      assertTrue((seen[1] & 255) > (seen[0] & 255) + 40, Integer.toHexString(seen[1]));
   }

   @Test
   void emptyChunksHaveTheAirOfTheirNeighbours() throws Exception {
      TilePainter p = new TilePainter(new Colours(), LIGHT);
      Long2ObjectOpenHashMap<Tile> tiles = new Long2ObjectOpenHashMap<>();
      put(tiles, 0, 0, 0);
      put(tiles, 1, 0, 0);
      java.util.Arrays.fill(tiles.get(Tile.key(0, 0)).columns.top, 0, 128, 0);
      java.util.Arrays.fill(tiles.get(Tile.key(1, 0)).columns.top, 0);
      p.look(Style.shipped("vanilla").flat(), Style.shipped("vanilla"), 0, "minecraft:the_nether", 12.5, true);
      p.changed(tiles, 0, 0, 0);
      p.changed(tiles, 0, 1, 0);
      assertTrue(ticks(p, tiles, 0, 2000) > 0);
      assertEquals(0xFFFF0000, tiles.get(Tile.key(0, 0)).pixels[20]);
      assertEquals(0xFFFF0000, tiles.get(Tile.key(1, 0)).pixels[20]);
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
         TilePainter p = new TilePainter(new Colours(), LIGHT);
         p.look(Style.shipped(name).flat(), Style.shipped(name), 0, "minecraft:overworld", 12.5, true);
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

         TilePainter once = new TilePainter(new Colours(), LIGHT);
         once.look(Style.shipped(name).flat(), Style.shipped(name), 0, "minecraft:overworld", 12.5, true);
         once.again(all, 0, 0, 0);
         assertTrue(ticks(once, all, 0, 4000) > 0);
         for (Tile t : tiles.values()) {
            org.junit.jupiter.api.Assertions.assertArrayEquals(all.get(Tile.key(t.cx, t.cz)).pixels, t.pixels, name + " " + t.cx + ", " + t.cz);
            org.junit.jupiter.api.Assertions.assertArrayEquals(all.get(Tile.key(t.cx, t.cz)).water, t.water, name + " water " + t.cx + ", " + t.cz);
         }
      }
   }
}
