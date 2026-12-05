package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LiveLandTest {
   private static final String DIM = "minecraft:overworld";
   private static final List<Long> FOUR = List.of(WorldLayout.key(0, 0), WorldLayout.key(1, 0), WorldLayout.key(0, 1), WorldLayout.key(1, 1));
   private static final Style GOLDEN = Style.shipped("golden");

   @TempDir
   Path dir;

   private Path world(PainterTest.World land) throws Exception {
      Path world = this.dir.resolve("world");
      Files.createDirectories(world.resolve("region"));
      for (long region : FOUR) {
         int rx = (int)(region >> 32);
         int rz = (int)region;
         Map<Integer, byte[]> chunks = new HashMap<>();
         for (int i = 0; i < 1024; i++) {
            int cx = rx * 32 + (i & 31);
            int cz = rz * 32 + (i >> 5);
            if (cx >= 24 && cx < 40 && cz >= 24 && cz < 40) {
               chunks.put(i, ClipArchive.deflate(Nbt.write(PainterTest.chunk(land, cx, cz))));
            }
         }

         RegionWriter.write(world.resolve("region/r." + rx + "." + rz + ".mca"), chunks, 1);
      }

      return world;
   }

   private WorldMap open(Path world, Style style) {
      return this.open(world, style, false);
   }

   private WorldMap open(Path world, Style style, boolean lit) {
      WorldMap m = WorldMap.open(world, this.dir.resolve("home"), PainterTest.COLOURS);
      m.style(TileRenderer.SHADE_MEDIUM | TileRenderer.PLANTS);
      m.paint(style, lit);
      return m;
   }

   private static Map<Long, Tile> ask(WorldMap m, int level) throws InterruptedException {
      m.request(m.index(DIM), level, FOUR);
      Map<Long, Tile> out = new HashMap<>();
      long until = System.currentTimeMillis() + 60_000L;
      while (out.size() < 4 && System.currentTimeMillis() < until) {
         Tile t = m.poll();
         if (t == null) {
            Thread.sleep(2L);
         } else if (!t.stale) {
            out.put(WorldLayout.key(t.rx, t.rz), t);
         }
      }

      assertEquals(4, out.size());
      while (m.busy() > 0) {
         Thread.sleep(2L);
      }

      return out;
   }

   private static int[] joined(Map<Long, Tile> tiles, boolean live) {
      int n = tiles.get(FOUR.get(3)).size;
      int[] out = new int[n * n * 4];
      for (int k = 0; k < 4; k++) {
         Tile t = tiles.get(FOUR.get(k));
         int[] from = live ? t.live.pixels : t.argb;
         for (int z = 0; z < n; z++) {
            System.arraycopy(from, z * n, out, ((k >> 1) * n + z) * n * 2 + (k & 1) * n, n);
         }
      }

      return out;
   }

   private static int high(LiveLand l, int cell, int x, int z) {
      int row = Math.floorDiv(z - l.from, cell);
      int at = (x + LiveLand.AROUND) / cell;
      return row < 0 || row >= l.rows() ? -1 : l.heights[row * l.wide + (at >> 1)] >>> (at & 1) * 16 & 0xFFFF;
   }

   @Test
   void regionsJoinMadeAndKept() throws Exception {
      Path world = this.world(PainterTest::varied);
      for (int level = -1; level <= 0; level++) {
         WorldMap m = this.open(world, GOLDEN);
         WorldMap.Index index = m.index(DIM);
         assertTrue(m.painted().isBare());
         SavedLand files = new SavedLand(PainterTest.COLOURS);
         LandPictures.Picture whole = new LandPictures(PainterTest.COLOURS).paint((around, land) -> {
            for (WorldLayout.RegionInfo r : index.regions().values()) {
               files.region(r, () -> false).put(land, r.rx() * 512, r.rz() * 512);
            }

            return true;
         }, 0, 0, 1024, level < 0 ? 2 : 1, m.painted(), m.style(), null, false);
         Map<Long, Tile> made = ask(m, level);
         m.close();
         assertArrayEquals(whole.argb(), joined(made, false));
         assertArrayEquals(whole.live().pixels, joined(made, true));
         WorldMap again = this.open(world, GOLDEN);
         Map<Long, Tile> kept = ask(again, level);
         assertArrayEquals(new long[5], again.counts(), "nothing was read again");
         again.close();
         for (long region : FOUR) {
            assertEquals(made.get(region).live, kept.get(region).live);
         }
      }
   }

   @Test
   void columnsAreTheSameFromEveryRegion() throws Exception {
      WorldMap m = this.open(this.world(PainterTest::varied), GOLDEN);
      for (int level = 0; level <= 4; level++) {
         Map<Long, Tile> tiles = ask(m, level);
         LiveLand west = tiles.get(FOUR.get(0)).live;
         LiveLand east = tiles.get(FOUR.get(1)).live;
         LiveLand south = tiles.get(FOUR.get(2)).live;
         int cell = 1 << level;
         int same = 0;
         for (int z = 380; z < 512; z += cell) {
            for (int x = 512 - 64; x < 512 + 64; x += cell) {
               assertEquals(high(west, cell, x, z), high(east, cell, x - 512, z), level + " at " + x + ", " + z);
               same += high(west, cell, x, z) > 0 ? 1 : 0;
            }
         }

         assertTrue(same > 1000 / cell / cell, "known columns at level " + level + ": " + same);
         for (int z = 512 - 64; z < 512 + 64; z += cell) {
            for (int x = 400; x < 512; x += cell) {
               int a = high(west, cell, x, z);
               int b = high(south, cell, x, z - 512);
               assertTrue(a > 0 && a == b, level + " at " + x + ", " + z + ": " + a + " and " + b);
            }
         }
      }

      m.close();
   }

   @Test
   void everyPixelSaysWhatItIs() throws Exception {
      WorldMap m = this.open(this.world((x, y, z) -> {
         if (x >= 420 && x < 430 && z >= 420 && z < 430 && y > 66) {
            return y <= 70 ? 9 : 0;
         } else if (z == 440 && x >= 420 && x < 430 && y > 70 && y <= 80) {
            return 1;
         } else if (z == 460 && x >= 420 && x < 430 && y > 70 && y <= 73) {
            return 18;
         }

         return y < 70 ? 1 : y == 70 ? x == 425 && z == 480 ? 89 : 2 : 0;
      }), GOLDEN);
      Tile t = ask(m, -1).get(FOUR.get(0));
      m.close();
      int pond = at(t, 425, 425 - 4);
      assertEquals(16, pond >> 16 & 255, "4 blocks deep");
      assertEquals(71 - LiveLand.LOW, pond & 511);
      assertEquals(0, pond >> 9 & 3, "the shore is far");
      assertEquals(1, at(t, 420, 425 - 4) >> 9 & 3, "the shore is there");
      int grass = at(t, 425, 400 - 4);
      assertEquals((71 - LiveLand.LOW) * 16, grass);
      int wall = at(t, 425, 441 - 4 - 2);
      assertEquals(LiveLand.WALL, wall >> 24 & (LiveLand.WALL | LiveLand.LEAF | LiveLand.GLOW));
      assertTrue((wall & 0xFFFF) > (71 - LiveLand.LOW) * 16 && (wall & 0xFFFF) < (81 - LiveLand.LOW) * 16);
      assertEquals(LiveLand.LEAF, at(t, 425, 460 - 6 + 1) >> 24 & (LiveLand.WALL | LiveLand.LEAF));
      assertEquals(LiveLand.GLOW | 15, at(t, 425, 480 - 4) >> 24 & 127);
      assertEquals((81 - LiveLand.LOW) * 16, high(t.live, 1, 425, 440));
      assertEquals((71 - LiveLand.LOW) * 16, high(t.live, 1, 425, 425), "the water's surface stands there");
      assertEquals(0, high(t.live, 1, 300, 420), "not known");
   }

   private static final BlockColours BUSHES = new BlockColours() {
      @Override
      public int colour(String name) {
         return PainterTest.COLOURS.colour(name);
      }

      @Override
      public String id() {
         return "bushes";
      }

      @Override
      public long look(String name) {
         long look = PainterTest.COLOURS.look(name);
         return Look.is(look, Look.PLANT) ? look | Look.FIREFLIES : look;
      }
   };

   @Test
   void firefliesAreAtBushesUnderOpenSky() throws Exception {
      Path world = this.world((x, y, z) -> {
         boolean bush = z == 426 && (x == 402 || x == 426 || x == 450);
         if (z == 420 && x >= 470 && x < 478 && y == 70) {
            return 9 | x - 470 << 8;
         }

         return y < 70 ? 1 : y == 70 ? 2 : y == 71 && bush ? 31 : y == 74 && x >= 420 && x < 432 && z >= 420 && z < 432 ? 1
            : y == 74 && x >= 444 && x < 456 && z >= 420 && z < 432 ? 18 : 0;
      });
      for (Style style : new Style[]{GOLDEN, GOLDEN.flat()}) {
         for (int level = -1; level <= 1; level++) {
            WorldMap m = WorldMap.open(world, this.dir.resolve("bushes"), BUSHES);
            m.style(TileRenderer.SHADE_MEDIUM | TileRenderer.PLANTS);
            m.paint(style, true);
            int[] squares = ask(m, level).get(FOUR.get(0)).live.squares;
            m.close();
            int side = (int)Math.sqrt(squares.length);
            List<String> at = new ArrayList<>();
            for (int i = 0; i < squares.length; i++) {
               if ((squares[i] & LiveLand.FIREFLIES) != 0) {
                  at.add(i % side * (512 / side) + ", " + i / side * (512 / side));
               }
            }

            assertEquals(List.of(style == GOLDEN ? "400, 420" : "400, 424"), at, "level " + level);
         }
      }
   }

   @Test
   void waterRunsTheWayItsLevelFalls() throws Exception {
      WorldMap m = this.open(this.world((x, y, z) -> {
         int level = z == 420 && x >= 420 && x <= 427 ? x - 420 : x == 440 && z >= 420 && z <= 427 ? z - 420 : -1;
         boolean pond = x >= 420 && x < 430 && z >= 450 && z < 460;
         return y < 70 ? 1 : y > 70 ? 0 : level >= 0 ? 9 | level << 8 : pond ? 9 : 2;
      }), GOLDEN);
      Tile t = ask(m, -1).get(FOUR.get(0));
      m.close();
      assertEquals(LiveLand.EAST, LiveLand.flow(at(t, 423, 420 - 4)));
      assertEquals(LiveLand.EAST, LiveLand.flow(at(t, 427, 420 - 4)));
      assertEquals(LiveLand.SOUTH, LiveLand.flow(at(t, 440, 424 - 4)));
      assertEquals(0, LiveLand.flow(at(t, 420, 420 - 4)), "the spring is full");
      assertEquals(0, LiveLand.flow(at(t, 425, 455 - 4)));
      assertEquals(71 - LiveLand.LOW, at(t, 423, 420 - 4) & 511);
   }

   @Test
   void theShoreIsAsFarOverTheEdgeOfARegion() throws Exception {
      WorldMap m = this.open(this.world((x, y, z) -> {
         boolean lake = z >= 392 && z < 448 ? x >= 504 && x < 560 : z >= 456 && z < 510 && x >= 460 && x < 521;
         return y < 66 ? 1 : y > 70 ? 0 : lake ? 9 : 2;
      }), GOLDEN);
      for (Style style : List.of(GOLDEN.flat(), Style.shipped("vanilla").flat())) {
         m.paint(style, true);
         for (int level = -1; level <= 0; level++) {
            Map<Long, Tile> tiles = ask(m, level);
            for (int x = 504; x < 521; x++) {
               LiveLand live = tiles.get(FOUR.get(x >> 9)).live;
               int n = level < 0 ? 1024 : 512;
               int px = n / 512;
               double east = live.shore(live.pixels[420 * px * n + (x & 511) * px]);
               assertEquals(Math.min(20.0, x - 504 + 0.5), east, 0.8, style.get(Style.LIVE_LIGHT) + " level " + level + " at " + x);
               double west = live.shore(live.pixels[482 * px * n + (x & 511) * px]);
               assertEquals(Math.min(20.0, 520 - x + 0.5), west, 0.8, style.get(Style.LIVE_LIGHT) + " level " + level + " before " + x);
            }

            LiveLand live = tiles.get(FOUR.get(1)).live;
            int n = level < 0 ? 1024 : 512;
            assertTrue(live.shore(live.pixels[420 * (n / 512) * n + 20 * (n / 512)]) > 19.4, "20 blocks and more");
         }
      }

      m.close();
   }

   @Test
   void waterKeepsHowFarTheShoreIs() {
      for (int shore = 0; shore <= 20 * Daylight.STEP; shore++) {
         LiveLand own = new LiveLand(new int[0], new int[0], 640, 0, new int[0], new int[0], new int[4]);
         int painted = LiveLand.painted(63, shore, 12, 7, 3, false);
         assertEquals(shore / (double)Daylight.STEP, own.shore(painted), 0.25);
         LiveLand golden = new LiveLand(new int[0], new int[0], 640, 0, new int[0], new int[0], new int[0]);
         int water = LiveLand.water(63, 1, 12, 3, false, shore, 0);
         assertEquals(shore / (double)Daylight.STEP, golden.shore(water), 0.001);
         assertEquals(0, LiveLand.flow(water));
         for (int p : new int[]{painted, water}) {
            assertEquals(63 - LiveLand.LOW, p & 511);
            assertEquals(12, p >> 16 & 255);
            assertEquals(3, p >> 24 & 15);
         }
      }

      int runs = LiveLand.water(63, 1, 12, 3, false, 9, LiveLand.SOUTH);
      assertEquals(LiveLand.SOUTH, LiveLand.flow(runs));
   }

   @Test
   void theLevelOfWaterIsReadFromItsProperties() {
      assertArrayEquals(new int[]{3, 0, 0}, levels("Name", "Properties"));
      assertArrayEquals(new int[]{3, 0, 0}, levels("id", "properties"), "as 26.3 writes them");
   }

   private static int[] levels(String name, String properties) {
      long[] blocks = new long[256];
      blocks[0] = 2L << 4 | 1L;
      Map<String, Object> section = new HashMap<>(Map.of("Y", (byte)0, "block_states", Map.of("data", blocks, "palette", List.of(
         Map.of(name, "minecraft:stone"),
         Map.of(name, "minecraft:water", properties, Map.of("level", "3")),
         Map.of(name, "minecraft:water", properties, Map.of("level", "8"))))));
      Map<String, Object> root = Map.of("DataVersion", 3465, "Status", "minecraft:full", "sections", List.of(section));
      ChunkDecoder d = new ChunkDecoder(PainterTest.COLOURS);
      d.night = true;
      d.caveY = 0;
      d.caveRoof = -1;
      d.decode(root, ChunkDecoder.facts(root));
      return new int[]{Surface.level(d.light[0]), Surface.level(d.light[1]), Surface.level(d.light[2])};
   }

   private static int at(Tile t, int x, int row) {
      return t.live.pixels[row * 2 * 1024 + x * 2];
   }

   @Test
   void smallerPicturesKeepWhatMostPixelsAre() {
      int water = LiveLand.water(63, 1, 12, 3, false, 5, 0);
      int grass = LiveLand.land(64 * 16, 5);
      int[] heights = new int[40];
      java.util.Arrays.fill(heights, 100 << 16 | 60);
      LiveLand l = new LiveLand(new int[]{water, water, grass, grass, water, grass, grass, grass, 0, 0, 0, grass, 0, 0, 0, 0}, heights, 4, 0, new int[0], new int[0], new int[0]);
      int[] small = new int[4];
      int[] argb = {0xFF0000FF, 0xFF0000FF, 0xFF00FF00, 0xFF00FF00, 0xFF0000FF, 0xFF00FF00, 0xFF00FF00, 0xFF00FF00, 0, 0, 0, 0xFF00FF00, 0, 0, 0, 0};
      LiveLand half = l.half(argb, 4, small);
      assertArrayEquals(new int[]{0xFF0000FF, 0xFF00FF00, 0, 0xFF00FF00}, small);
      assertArrayEquals(new int[]{water, grass, 0, grass}, half.pixels);
      assertEquals(2, half.wide);
      assertEquals(80 << 16 | 80, half.heights[0]);
   }

   @Test
   void onlyLeaningPicturesAreBare() throws Exception {
      Path world = this.world(PainterTest::varied);
      WorldMap m = this.open(world, GOLDEN.flat());
      assertFalse(m.painted().isBare());
      assertNull(ask(m, 0).get(FOUR.get(0)).live);
      m.paint(GOLDEN);
      assertNotNull(ask(m, 0).get(FOUR.get(0)).live);
      Style was = m.painted();
      m.paint(GOLDEN.with(Style.LIVE_TIME, 3.0).with(Style.LIVE_WIND, 0.0).with(Style.SHADOWS, 0.1));
      assertEquals(was, m.painted());
      m.cave(40);
      assertFalse(m.painted().isBare());
      m.cave(Integer.MIN_VALUE);
      m.paint(GOLDEN.flat(), true);
      assertTrue(m.painted().isBare() && !m.painted().isOwnBare());
      assertEquals(0.0, m.painted().get(Style.LEAN));
      assertNotNull(ask(m, 0).get(FOUR.get(0)).live);
      m.close();
   }

   @Test
   void looksWithoutHoursAreBareOnlyWhereTheCardLightsThem() throws Exception {
      Path world = this.world(PainterTest::varied);
      for (String name : List.of("storybook", "vanilla")) {
         for (Style style : List.of(Style.shipped(name), Style.shipped(name).flat())) {
            WorldMap m = this.open(world, style);
            assertFalse(m.painted().isBare());
            Tile old = ask(m, 0).get(FOUR.get(0));
            m.paint(style, true);
            assertTrue(m.painted().isOwnBare());
            assertEquals(style.still(), m.painted().own());
            Tile bare = ask(m, 0).get(FOUR.get(0));
            assertNotNull(bare.live);
            assertTrue(bare.live.painted && bare.live.heights.length > 0);
            assertFalse(java.util.Arrays.equals(old.argb, bare.argb), name + " has no light in it");
            m.style(m.style() | TileRenderer.BIOMES);
            assertFalse(m.painted().isBare(), "views have none");
            m.close();
            WorldMap again = this.open(world, style, true);
            assertEquals(bare.live, ask(again, 0).get(FOUR.get(0)).live, "kept");
            assertArrayEquals(new long[5], again.counts());
            again.close();
         }
      }
   }

   @Test
   void aLookWithoutShadowsTakesNoMore() throws Exception {
      Path world = this.world(PainterTest::varied);
      for (Style style : List.of(Style.classic(), Style.classic().flat())) {
         WorldMap m = this.open(world, style);
         int[] old = ask(m, 0).get(FOUR.get(0)).argb;
         m.paint(style, true);
         Tile t = ask(m, 0).get(FOUR.get(0));
         m.close();
         assertEquals(0, t.live.heights.length);
         assertEquals(0, t.live.air.length);
         int[] wall = LiveNumbers.lights(style);
         for (int i = 0; i < old.length; i++) {
            if ((t.live.pixels[i] >> 24 & LiveLand.WALL) == 0 || (t.live.pixels[i] >> 16 & 255) != 0) {
               assertEquals(old[i], t.argb[i], "at " + i);
            }
         }

         assertTrue((wall[2] & 1023) <= 512);
      }
   }

   @Test
   void ownRegionsJoin() throws Exception {
      Path world = this.world(PainterTest::varied);
      for (Style style : List.of(Style.shipped("storybook"), Style.shipped("vibrant").flat())) {
         WorldMap m = this.open(world, style, true);
         for (int level = -1; level <= 3; level++) {
            Map<Long, Tile> tiles = ask(m, level);
            LiveLand west = tiles.get(FOUR.get(0)).live;
            LiveLand east = tiles.get(FOUR.get(1)).live;
            LiveLand south = tiles.get(FOUR.get(2)).live;
            int cell = level < 2 ? 1 : 1 << level - 1;
            assertEquals((512 + 2 * LiveLand.AROUND) / cell, west.wide);
            int same = 0;
            for (int z = 388 / cell; z < 500 / cell; z++) {
               for (int x = -64 / cell; x < 64 / cell; x++) {
                  int a = west.heights[(z - west.from / cell) * west.wide + (512 + 64) / cell + x];
                  assertEquals(a, east.heights[(z - east.from / cell) * east.wide + 64 / cell + x], level + " at " + x + ", " + z);
                  assertEquals(west.heights[(512 / cell + x - west.from / cell) * west.wide + (64 + 400) / cell],
                     south.heights[(x - south.from / cell) * south.wide + (64 + 400) / cell], level + " south at " + x);
                  same += a != 0 ? 1 : 0;
               }
            }

            assertTrue(same > 500 / cell / cell);
         }

         m.close();
      }
   }

   @Test
   void brightEdgesCanBeTakenOutOfTheShade() throws Exception {
      Path world = this.world((x, y, z) -> y < 70 + Math.floorMod(z, 32) / 3 + (x > 480 ? Math.floorMod(z, 32) / 3 : 0) ? 2 : 0);
      for (Style style : List.of(Style.shipped("vibrant"), Style.shipped("storybook").flat())) {
         WorldMap m = this.open(world, style, true);
         WorldMap without = this.open(world, style.with(Style.EDGES, 0.0), true);
         double much = LiveNumbers.unpack(LiveNumbers.of(style, null, new LiveNumbers.Moving(0.0, 0.0, 0.0, 0.0), 0.0, 1)[46]);
         assertEquals(style.get(Style.EDGES) * 0.3, much, 0.001);
         for (int level = -1; level <= 1; level++) {
            Tile t = ask(m, level).get(FOUR.get(0));
            int[] plain = ask(without, level).get(FOUR.get(0)).argb;
            int sunny = 0;
            for (int i = 0; i < plain.length; i++) {
               if (t.live.pixels[i] >>> 31 == 0 || (t.live.pixels[i] >> 16 & 255) != 0) {
                  continue;
               }

               sunny++;
               for (int k = 0; k < 24 && level < 1; k += 8) {
                  double light = (style.rgb(Style.SUN_COLOUR) >> k & 255) / 255.0 * style.get(Style.SUN_LIGHT);
                  double edge = Math.min(255.0, (Painter.SUNNY >> k & 255) / light);
                  double was = edge + ((t.argb[i] >> k & 255) - edge) / (1.0 - much * (level < 0 ? 1.0 : 0.5));
                  assertEquals(plain[i] >> k & 255, was, level < 0 ? 3.0 : 25.0, level + " at " + i % t.size + ", " + i / t.size);
               }
            }

            assertTrue(sunny > 3000 >> Math.max(0, level) * 2, level + ": " + sunny);
         }

         m.close();
         without.close();
      }
   }

   @Test
   void smallerPicturesWithPaintedWaterMixAllPixels() {
      int[] lights = {1023 | 512 << 10 | 256 << 20, 512 | 512 << 10 | 512 << 20, 512 | 256 << 10 | 128 << 20, 256 | 256 << 10 | 256 << 20};
      int wall = LiveLand.land(64 * 16, LiveLand.WALL);
      int grass = LiveLand.land(64 * 16, 5);
      int water = LiveLand.painted(63, 16, 12, 5, 3, false);
      LiveLand l = new LiveLand(new int[]{grass, wall, grass, grass, grass, water, grass, water, 0, 0, water, water, 0, 0, water, water}, new int[0], 640, 0, new int[0], new int[0], lights);
      int c = 0xFF404040;
      int[] argb = new int[16];
      java.util.Arrays.fill(argb, c);
      argb[8] = argb[9] = argb[12] = argb[13] = 0;
      int[] small = new int[4];
      LiveLand half = l.half(argb, 4, small);
      assertEquals(grass, half.pixels[0], "what most are, without the light of walls");
      assertEquals((1023 * 2 + 512 + 512) / 4 * 64 / 1023, small[0] >> 16 & 255, 1);
      assertEquals((256 * 2 + 128 + 512) / 4 * 64 / 256, small[0] & 255, 1);
      assertEquals(0, small[2]);
      assertEquals(c, small[3]);
      assertEquals(water, half.pixels[3]);
      assertEquals(0, half.heights.length);
      LiveLand back = LiveLand.read(l.write(), 16);
      assertEquals(l, back);
      assertTrue(back.painted);
      int foam = water | LiveLand.FOAM << 16;
      LiveLand shore = new LiveLand(new int[]{foam, foam, foam, water}, new int[0], 640, 0, new int[0], new int[0], lights).half(new int[]{c, c, c, c}, 2, new int[1]);
      assertEquals(foam, shore.pixels[0]);
      int[] one = new int[1];
      LiveLand steep = new LiveLand(new int[]{wall, wall, wall, grass}, new int[0], 640, 0, new int[0], new int[0], lights).half(new int[]{c, c, c, c}, 2, one);
      assertEquals(0, steep.pixels[0] >> 24 & LiveLand.WALL, "its light is in the colour now");
      assertEquals((512 * 3 + 1023) / 4 * 64 / 1023, one[0] >> 16 & 255, 1);
   }

   @Test
   void anotherLightOnWallsIsAnotherPicture() throws Exception {
      Path world = this.world(PainterTest::varied);
      Style s = Style.shipped("storybook");
      WorldMap m = this.open(world, s, true);
      LiveLand had = ask(m, 3).get(FOUR.get(0)).live;
      m.close();
      m = this.open(world, s.with(Style.WALLS, s.get(Style.WALLS) * 0.5), true);
      assertNotEquals(had, ask(m, 3).get(FOUR.get(0)).live);
      m.close();
   }

   @Test
   void theAirOfASmallPictureIsThatInTheMiddle() {
      int[] air = new int[16 * 16 * 2];
      for (int i = 0; i < air.length; i++) {
         air[i] = i;
      }

      LiveLand l = new LiveLand(new int[0], new int[0], 640, 0, air, new int[0], new int[4]);
      int[] small = l.air(4);
      assertEquals(4 * 4 * 2, small.length);
      assertEquals((2 * 16 + 2) * 2, small[0]);
      assertEquals((2 * 16 + 2) * 2 + 1, small[1]);
      assertEquals((14 * 16 + 14) * 2, small[30]);
      assertEquals(air, l.air(16));
   }

   @Test
   void theNumbersOfALightOfItsOwn() {
      Style s = Style.shipped("storybook");
      LiveNumbers.Moving still = new LiveNumbers.Moving(0.0, 0.0, 0.0, 0.0);
      int[] n = LiveNumbers.of(s, null, still, 0.0, 7);
      double[] sun = Daylight.sun(s);
      for (int k = 0; k < 3; k++) {
         assertEquals(sun[k], LiveNumbers.unpack(n[k]), 1.0E-4);
         assertEquals((s.rgb(Style.SUN_COLOUR) >> 16 - k * 8 & 255) / 255.0 * s.get(Style.SUN_LIGHT), LiveNumbers.unpack(n[4 + k]), 1.0E-4);
         assertEquals(1.0 - s.get(Style.SHADOWS) * (1.0 - (s.rgb(Style.SHADE_COLOUR) >> 16 - k * 8 & 255) / 255.0), LiveNumbers.unpack(n[8 + k]), 1.0E-4);
      }

      assertEquals(s.get(Style.LEAN), LiveNumbers.unpack(n[3]), 1.0E-4);
      assertEquals(7.0, LiveNumbers.unpack(n[39]), 1.0E-4);
      assertEquals(1.0, LiveNumbers.unpack(n[49]));
      assertEquals(0.0, LiveNumbers.unpack(LiveNumbers.of(GOLDEN.hours().at(12.0), GOLDEN.hours().at(12.0), true, 0.5, still)[49]), "one with hours");
      int[] classic = LiveNumbers.of(Style.classic(), null, still, 0.0, 0);
      assertEquals(0.0, LiveNumbers.unpack(classic[23]), "no shadows in Classic");
      for (String name : List.of("classic", "comic", "moonlit")) {
         assertEquals(0.0, Style.shipped(name).get(Style.LIVE_CLOUDS), name);
         assertEquals(0.0, Style.shipped(name).get(Style.LIVE_WIND), name);
      }

      for (String name : List.of("trailer", "vibrant", "storybook", "soft", "vanilla", "misty", "golden")) {
         assertTrue(Style.shipped(name).get(Style.LIVE_CLOUDS) > 0.0, name);
         assertTrue(Style.shipped(name).get(Style.LIVE_WIND) > 0.0, name);
      }
   }

   @Test
   void oneChunkChangesTheLightBesideIt() throws Exception {
      WorldMap m = this.open(this.world(PainterTest::varied), GOLDEN);
      WorldMap.Index i = m.index(DIM);
      long[] before = FOUR.stream().mapToLong(k -> m.landStamp(i, (int)(k >> 32), (int)(long)k)).toArray();
      m.made(DIM, 40, 30, new Surface(16), null, false, Long.MAX_VALUE);
      for (int k = 0; k < 2; k++) {
         assertNotEquals(before[k], m.landStamp(i, (int)(FOUR.get(k) >> 32), (int)(long)FOUR.get(k)), "region " + k);
      }

      m.close();
   }

   @Test
   void theSunIsWorkedOutAFewAFrame() {
      LiveTurns turns = new LiveTurns(4);
      long[] of = new long[30];
      turns.frame();
      for (int i = 0; i < 30; i++) {
         assertTrue(turns.due(of[i], 7L), "one without any has its turn at once");
         of[i] = 7L;
      }

      for (int i = 0; i < 30; i++) {
         assertFalse(turns.due(of[i], 7L), "kept");
      }

      for (int frame = 0; frame < 8; frame++) {
         turns.frame();
         int now = 0;
         for (int i = 0; i < 30; i++) {
            if (turns.due(of[i], 9L)) {
               of[i] = 9L;
               now++;
            }
         }

         assertEquals(frame < 7 ? 4 : 2, now);
      }

      assertEquals(LiveTurns.still(18.01), LiveTurns.still(18.05));
      assertNotEquals(LiveTurns.still(18.0), LiveTurns.still(18.1));
      assertEquals(0.0, LiveTurns.still(23.99));
   }

   @Test
   void hoursBlendAllRoundTheClock() {
      Hours h = GOLDEN.hours();
      assertArrayEquals(new double[]{1.74, 1.02, 0.40}, java.util.Arrays.copyOfRange(h.at(18.0), 3, 6));
      double[] a = h.at(21.5);
      double[] b = h.at(0.0);
      double[] between = h.at(22.75);
      for (int i = 0; i < Hours.MANY; i++) {
         assertEquals((a[i] + b[i]) / 2.0, between[i], 1.0E-9);
      }

      assertArrayEquals(b, h.at(24.0));
      assertEquals(0.0, h.at(-1.0)[Hours.SUN_LIGHT.at()], "no sun where there is no sky");
      assertArrayEquals(Hours.normal(), Hours.NONE.at(12.0));
      assertEquals(GOLDEN, Style.read(GOLDEN.write()));
      assertNotEquals(GOLDEN, Style.read(GOLDEN.write().replace("\"hour\": 18", "\"hour\": 17")));
      assertEquals(Style.classic(), Style.read("{\"hours\": [{\"hour\": 3, \"sun\": [1, \"x\"]}]}"));
   }

   @Test
   void numbersGoThroughThePicture() {
      for (double v : new double[]{0.0, 1.0, -1.0, 0.001, -0.36, 8191.99, -32768.0, 127.5}) {
         assertEquals(v, LiveNumbers.unpack(LiveNumbers.pack(v)), 1.0 / 65536.0);
      }

      int[] n = LiveNumbers.of(GOLDEN.hours().at(18.0), GOLDEN.hours().at(17.0), true, 0.5, new LiveNumbers.Moving(8192.0 * 3 + 5.25, 1.0, 0.5, 0.25));
      assertEquals(LiveNumbers.MANY, n.length);
      double x = LiveNumbers.unpack(n[0]);
      double y = LiveNumbers.unpack(n[1]);
      double z = LiveNumbers.unpack(n[2]);
      assertEquals(1.0, x * x + y * y + z * z, 1.0E-3);
      double[] w = {0.5, 5.25, 1.0, 0.5, 0.0, 1.0, 1.12, 0.26, 1.06, 0.2, 1.0, 0.0};
      for (int i = 0; i < 10; i++) {
         assertEquals(w[i], LiveNumbers.unpack(n[i * 4 + 3]), 1.0E-4, "fourth of " + i);
      }

      assertEquals(GOLDEN.hours().at(18.0)[Hours.CLOUD_SHADOWS.at()] * 0.25, LiveNumbers.unpack(n[45]), 1.0E-4);
      assertEquals(GOLDEN.hours().at(18.0)[Hours.SKY.at()], LiveNumbers.unpack(n[47]), 1.0E-4);
      assertEquals(LiveNumbers.place(-1, 3), LiveNumbers.place(47, 51));
      assertEquals(LiveNumbers.place(-1, 3) & 255, LiveNumbers.place(15, 19) & 255);
      assertNotEquals(LiveNumbers.place(0, 1), LiveNumbers.place(1, 0));
   }
}
