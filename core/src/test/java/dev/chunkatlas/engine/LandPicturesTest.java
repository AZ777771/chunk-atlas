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
import java.nio.file.attribute.FileTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LandPicturesTest {
   private static final String DIM = "minecraft:overworld";
   private static final Style.Key[] OFF = {
      Style.SHADOWS, Style.INK, Style.CORNERS, Style.RELIEF, Style.EDGES, Style.NIGHT, Style.GRAIN, Style.MIRROR, Style.WAVES, Style.SURF, Style.LIGHT_NET, Style.GLASS,
      Style.LEAVES, Style.GRASS, Style.SNOW, Style.CONTRAST
   };

   @TempDir
   Path dir;

   private static Land land(PainterTest.Read r, boolean sides, Style style, int bit) {
      Surface s = r.surface().copy();
      Sides all = sides ? new Sides(s.side) : null;
      int plain = sides ? ~(7 << 24 | Surface.LEAVES) : -1;
      for (int i = 0; i < s.top.length; i++) {
         s.top[i] = other(s.top[i] & plain, marked(i / s.side, bit));
         s.cover[i] = other(s.cover[i] & (sides ? ~(7 << 24) : -1), marked(i / s.side, bit));
      }

      for (int cz = 0; sides && cz < all.chunks; cz++) {
         for (int cx = 0; cx < all.chunks; cx++) {
            Sides.Chunk c = r.sides().chunk(cx, cz);
            if (c == null) {
               continue;
            }

            int n = c.palette.length;
            int[] palette = new int[n * 2];
            for (int k = 1; k < n; k++) {
               palette[k] = c.palette[k] == Sides.WATER ? c.palette[k] : c.palette[k] & plain;
               palette[n + k] = c.palette[k] == Sides.WATER ? c.palette[k] : other(c.palette[k] & plain, true);
            }

            short[] runs = c.runs.clone();
            int at = 0;
            for (int z = 15; z >= 0 && runs.length > 0; z--) {
               for (int x = 0; x < 16; x++) {
                  for (int k = c.count[z * 16 + x] & 255; k > 0; k--, at++) {
                     int e = runs[at] & 255;
                     if (marked(cz * 16 + z, bit) && e > 0 && e <= Sides.MOST && palette[e] != Sides.WATER) {
                        runs[at] = (short)(runs[at] & 0xFF00 | e + n);
                     }
                  }
               }
            }

            all.put(cx, cz, new Sides.Chunk(c.count, runs, runs.length, palette, palette.length));
         }
      }

      Land l = new Land();
      l.start(Painter.around(style, 96, 96, 64));
      l.put(s, all, 0, 0);
      return l;
   }

   private static boolean marked(int z, int bit) {
      return bit >= 0 && (z >> bit & 1) != 0;
   }

   private static int other(int colour, boolean marked) {
      return colour == 0 || !marked ? colour : colour ^ 0x808080;
   }

   private static int[] paint(Land l, Style style, int pixels) {
      int[] out = new int[64 * 64 * pixels * pixels];
      new Painter().paint(l, 96, 96, 64, pixels, 1, style, PainterTest.PLAIN, out, null);
      return out;
   }

   @Test
   void theBlockSaidToBeDrawnAtAPixelIsTheOneDrawnThere() {
      this.saysWhatIsDrawn(PainterTest.read(PainterTest::varied), 3);
   }

   @Test
   void theBlockSaidToBeDrawnIsRightAtEveryKindOfEdge() {
      PainterTest.World w = (x, y, z) -> z >= 136 && x < 128 ? 0 : y < 60 + x % 9 && y >= 50 || y >= 80 && y < 84 && z % 24 < 9 ? 1 : y == 90 && x % 16 < 4 ? 20 : 0;
      this.saysWhatIsDrawn(PainterTest.read(w), 9);
      this.saysWhatIsDrawn(PainterTest.read(w, 0, Integer.MIN_VALUE, 9), 9);
   }

   private void saysWhatIsDrawn(PainterTest.Read r, int part) {
      for (String name : List.of("classic", "storybook")) {
         for (int pixels = 1; pixels <= 2; pixels++) {
            for (double lean : new double[]{0.3, 0.5, 1.0}) {
               Style style = Style.shipped(name).with(Style.LEAN, lean).with(Style.CLEAR_WATER, 0.0);
               for (Style.Key k : OFF) {
                  style = style.with(k, 0.0);
               }

               String what = name + ", " + pixels + " px, " + lean;
               Land plain = land(r, true, style, -1);
               SeenColumns seen = SeenColumns.unpack(SeenColumns.of(plain, 96, 96, 64, pixels, style).pack());
               int[] was = paint(plain, style, pixels);
               int[] row = new int[was.length];
               for (int bit = 0; bit < 8; bit++) {
                  int[] now = paint(land(r, true, style, bit), style, pixels);
                  for (int i = 0; i < now.length; i++) {
                     row[i] |= now[i] != was[i] ? 1 << bit : 0;
                  }
               }

               int checked = 0;
               for (int i = 0; i < was.length; i++) {
                  Integer z = seen.row((i % (64 * pixels) + 0.5) / pixels, (i / (64 * pixels) + 0.5) / pixels, 64);
                  assertEquals(was[i] != 0, z != null, what + " at " + i);
                  int column = z == null ? -1 : (z + 96) * 256 + 96 + i % (64 * pixels) / pixels;
                  if (z != null && r.surface().depth[column] == 0 && !water(r, column)) {
                     assertEquals(row[i], z + 96, what + " at " + i % (64 * pixels) + ", " + i / (64 * pixels));
                     checked++;
                  }
               }

               assertTrue(checked > was.length / part, what + ": " + checked);
            }
         }
      }
   }

   private static boolean water(PainterTest.Read r, int column) {
      Sides.Chunk c = r.sides().chunk(column % 256 >> 4, column / 256 >> 4);
      return c != null && c.over != null && (c.over[column / 256 & 15] >> (column & 15) & 1) != 0;
   }

   @Test
   void fewerPixelsSayNearlyTheSameBlock() {
      PainterTest.Read r = PainterTest.read(PainterTest::varied);
      Style style = Style.shipped("classic").with(Style.LEAN, 0.5);
      Land l = new Land();
      l.start(Painter.around(style, 64, 64, 128));
      l.put(r.surface(), r.sides(), 0, 0);
      SeenColumns fine = SeenColumns.of(l, 64, 64, 128, 1, style);
      SeenColumns small = SeenColumns.unpack(fine.every(4).pack());
      for (int z = 2; z < 128; z += 4) {
         for (int x = 2; x < 128; x += 4) {
            assertEquals(fine.row(x + 0.5, z + 0.5, 128), small.row(x + 0.5, z + 0.5, 128), x + ", " + z);
         }
      }

      assertNull(SeenColumns.unpack(new byte[]{1, 2, 3}));
   }

   private Path world(PainterTest.World w) throws Exception {
      Path world = this.dir.resolve("world");
      for (int rz = 0; rz < 2; rz++) {
         for (int rx = 0; rx < 2; rx++) {
            this.region(world, rx, rz, w);
         }
      }

      return world;
   }

   private void region(Path world, int rx, int rz, PainterTest.World w) throws Exception {
      Map<Integer, byte[]> chunks = new HashMap<>();
      for (int i = 0; i < 1024; i++) {
         int cx = rx * 32 + (i & 31);
         int cz = rz * 32 + (i >> 5);
         if (cx >= 16 && cx < 48 && cz >= 16 && cz < 48) {
            chunks.put(i, ClipArchive.deflate(Nbt.write(PainterTest.chunk(w, cx, cz))));
         }
      }

      Files.createDirectories(world.resolve("region"));
      RegionWriter.write(world.resolve("region/r." + rx + "." + rz + ".mca"), chunks, 1);
   }

   private static void age(Path world, int rx, int rz, long at) throws Exception {
      Files.setLastModifiedTime(world.resolve("region/r." + rx + "." + rz + ".mca"), FileTime.fromMillis(at));
   }

   private WorldMap open(Path world) {
      WorldMap m = WorldMap.open(world, this.dir.resolve("home"), PainterTest.COLOURS);
      m.style(TileRenderer.SHADE_MEDIUM | TileRenderer.PLANTS);
      return m;
   }

   private static int[] joined(WorldMap m, WorldMap.Index index, int level) {
      int n = level < 0 ? 1024 : 512;
      int[] out = new int[n * n];
      for (int part = 0; part < 4; part++) {
         int[] one = m.tileNow(index, WorldLayout.key(part & 1, part >> 1), level).argb;
         for (int z = 0; z < n / 2; z++) {
            System.arraycopy(one, ((part >> 1 ^ 1) * n / 2 + z) * n + ((part & 1) ^ 1) * n / 2, out, ((part >> 1) * n / 2 + z) * n + (part & 1) * n / 2, n / 2);
         }
      }

      return out;
   }

   @Test
   void storedNeighboursAreOnePicture() throws Exception {
      Path world = this.world(PainterTest::varied);
      for (String name : List.of("classic", "storybook", "vanilla", "flat")) {
         Style style = name.equals("flat") ? Style.classic().flat() : Style.shipped(name);
         WorldMap m = this.open(world);
         m.paint(style);
         WorldMap.Index index = m.index(DIM);
         SavedLand files = new SavedLand(PainterTest.COLOURS);
         for (int level = 0; level >= (m.finer() ? -1 : 0); level--) {
            LandPictures.Picture whole = new LandPictures(PainterTest.COLOURS).paint((around, land) -> {
               for (WorldLayout.RegionInfo r : index.regions().values()) {
                  SavedLand.Region s = files.region(r, () -> false);
                  s.put(land, r.rx() * 512, r.rz() * 512);
               }

               return true;
            }, 256, 256, 512, level < 0 ? 2 : 1, style, m.style(), null);
            assertArrayEquals(whole.argb(), joined(m, index, level), name + " made, level " + level);
         }

         m.close();
         WorldMap again = this.open(world);
         again.paint(style);
         int[] kept = joined(again, again.index(DIM), 0);
         assertArrayEquals(new long[]{0L, 0L, 0L, 0L, 0L}, again.counts(), "nothing was read, painted or written again");
         WorldMap fresh = WorldMap.open(world, this.dir.resolve("other"), PainterTest.COLOURS);
         fresh.style(m.style());
         fresh.paint(style);
         assertArrayEquals(joined(fresh, fresh.index(DIM), 0), kept, name);
         again.close();
         fresh.close();
      }
   }

   @Test
   void aPictureIsMadeAgainWhenANeighboursFileChanges() throws Exception {
      Path world = this.world(PainterTest::varied);
      WorldMap m = this.open(world);
      m.paint(Style.shipped("classic"));
      long north = WorldLayout.key(0, 0);
      WorldMap.Index index = m.index(DIM);
      Tile before = m.tileNow(index, north, 0);
      assertEquals(before.land, m.landStamp(index, 0, 0));
      this.region(world, 0, 1, (x, y, z) -> z == 513 && y < 120 ? 5 : PainterTest.varied(x, y, z));
      age(world, 0, 1, 1_700_000_000_000L);
      WorldMap.Index now = m.index(DIM);
      assertNotEquals(before.land, m.landStamp(now, 0, 0));
      Tile after = m.tileNow(now, north, 0);
      assertNotEquals(before.argb[500 * 512 + 400], after.argb[500 * 512 + 400]);
      m.close();
   }

   @Test
   void landLeansIntoARegionWithoutAFile() throws Exception {
      Path world = this.dir.resolve("world");
      this.region(world, 1, 1, (x, y, z) -> y < 100 ? 1 : 0);
      this.region(world, 1, 0, (x, y, z) -> 0);
      Files.delete(world.resolve("region/r.1.0.mca"));
      WorldMap m = this.open(world);
      m.paint(Style.shipped("classic"));
      Tile t = m.tileNow(m.index(DIM), WorldLayout.key(1, 0), 0);
      assertNotEquals(0, t.argb[505 * 512 + 100]);
      assertEquals(0, t.argb[480 * 512 + 100]);
      m.paint(Style.shipped("classic").flat());
      assertEquals(0L, java.util.Arrays.stream(m.tileNow(m.index(DIM), WorldLayout.key(1, 0), 0).argb).filter(c -> c != 0).count());
      m.close();
   }

   @Test
   void chunksJustMadeAreInThePictureAsTheyWillBeOnceSaved() throws Exception {
      Path world = this.world(PainterTest::varied);
      WorldMap saved = this.open(world);
      saved.paint(Style.shipped("storybook"));
      int[] want = joined(saved, saved.index(DIM), 0);
      saved.close();

      Map<Long, Map<String, Object>> made = new HashMap<>();
      for (int rz = 0; rz < 2; rz++) {
         for (int rx = 0; rx < 2; rx++) {
            Map<Integer, byte[]> chunks = new HashMap<>();
            for (int i = 0; i < 1024; i++) {
               int cx = rx * 32 + (i & 31);
               int cz = rz * 32 + (i >> 5);
               if (cx >= 30 && cx < 34 && cz >= 30 && cz < 34) {
                  made.put(WorldLayout.key(cx, cz), PainterTest.chunk(PainterTest::varied, cx, cz));
               } else if (cx >= 16 && cx < 48 && cz >= 16 && cz < 48) {
                  chunks.put(i, ClipArchive.deflate(Nbt.write(PainterTest.chunk(PainterTest::varied, cx, cz))));
               }
            }

            RegionWriter.write(world.resolve("region/r." + rx + "." + rz + ".mca"), chunks, 1);
         }
      }

      WorldMap m = this.open(world);
      m.paint(Style.shipped("storybook"));
      WorldMap.Index index = m.index(DIM);
      ChunkDecoder d = new ChunkDecoder(PainterTest.COLOURS);
      d.night = true;
      d.withSides = true;
      long stamp = m.landStamp(index, 0, 0);
      for (Map.Entry<Long, Map<String, Object>> e : made.entrySet()) {
         assertTrue(d.decode(e.getValue(), ChunkDecoder.facts(e.getValue())));
         Surface s = new Surface(16);
         short[] height = new short[256];
         byte[] depth = new byte[256];
         for (int i = 0; i < 256; i++) {
            height[i] = (short)d.height[i];
            depth[i] = (byte)d.water[i];
         }

         s.putChunk(0, 0, d.top, d.cover, height, depth, d.biome, d.light);
         m.made(DIM, (int)(e.getKey() >> 32), (int)e.getKey().longValue(), s, d.sides(), false, Long.MAX_VALUE);
      }

      assertNotEquals(stamp, m.landStamp(index, 0, 0));
      int[] now = joined(m, index, 0);
      int other = 0;
      for (int i = 0; i < want.length; i++) {
         other += want[i] != now[i] ? 1 : 0;
      }

      assertTrue(other * 1000L <= want.length, other + " pixels");
      for (int part = 0; part < 4; part++) {
         long[] all = new long[16];
         java.util.Arrays.fill(all, -1L);
         m.madeSaved(DIM, part & 1, part >> 1, all);
      }

      assertEquals(stamp, m.landStamp(index, 0, 0));
      int[] gone = joined(m, index, 0);
      assertEquals(0, gone[256 * 512 + 256]);
      m.close();
   }

   @Test
   void loadedChunksHaveTheSidesOfSavedOnes() {
      PainterTest.World w = PainterTest::varied;
      ChunkDecoder d = new ChunkDecoder(PainterTest.COLOURS);
      d.withSides = true;
      ChunkDecoder other = new ChunkDecoder(null);
      int runs = 0;
      for (int cz = 0; cz < 16; cz++) {
         for (int cx = 0; cx < 16; cx++) {
            Map<String, Object> root = PainterTest.chunk(w, cx, cz);
            assertTrue(d.decode(root, ChunkDecoder.facts(root)));
            Sides.Chunk want = d.sides();
            Surface s = new Surface(16);
            short[] height = new short[256];
            byte[] depth = new byte[256];
            int[] clearY = new int[256];
            for (int i = 0; i < 256; i++) {
               height[i] = (short)d.height[i];
               depth[i] = (byte)d.water[i];
               clearY[i] = Integer.MIN_VALUE;
               for (int y = 127; y > height[i] - d.water[i] && clearY[i] == Integer.MIN_VALUE; y--) {
                  clearY[i] = Look.is(look(w, cx * 16 + (i & 15), y, cz * 16 + (i >> 4)), Look.CLEAR) ? y : Integer.MIN_VALUE;
               }
            }

            s.putChunk(0, 0, d.top, d.cover, height, depth, d.biome, d.light);
            int x = cx * 16;
            int z = cz * 16;
            Sides.Chunk have = other.sides(s, clearY, (column, y) -> look(w, x + (column & 15), y, z + (column >> 4)), 0, 128);
            assertArrayEquals(want.count, have.count);
            assertArrayEquals(want.runs, have.runs);
            assertArrayEquals(want.palette, have.palette);
            runs += have.runs.length;
         }
      }

      assertTrue(runs > 1000, runs + " runs");
   }

   private static long look(PainterTest.World w, int x, int y, int z) {
      int id = w.at(x, y, z);
      return id == 0 ? 0L : PainterTest.COLOURS.look(BlockColours.legacyName(id, id == 31 ? 1 : 0));
   }

   @Test
   void glassDeepBelowZeroIsDrawn() throws Exception {
      Map<Integer, byte[]> chunks = new HashMap<>();
      for (int i = 0; i < 1024; i++) {
         Map<String, Object> root = PainterTest.chunk((x, y, z) -> y <= 100 - z % 8 ? 1 : y == 110 && (x & 4) == 0 ? 20 : 0, i & 31, i >> 5);
         for (Object s : Nbt.list(Nbt.map(root, "Level"), "Sections")) {
            @SuppressWarnings("unchecked")
            Map<String, Object> section = (Map<String, Object>)s;
            section.put("Y", (byte)((Byte)section.get("Y") - 8));
         }

         long[] highest = new long[37];
         java.util.Arrays.fill(highest, 111L * 0x40201008040201L);
         Nbt.map(root, "Level").put("Heightmaps", new HashMap<>(Map.of("WORLD_SURFACE", highest)));
         chunks.put(i, ClipArchive.deflate(Nbt.write(root)));
      }

      Path world = this.dir.resolve("world");
      Files.createDirectories(world.resolve("region"));
      RegionWriter.write(world.resolve("region/r.0.0.mca"), chunks, 1);
      WorldMap m = this.open(world);
      m.paint(Style.shipped("storybook"));
      Tile t = m.tileNow(m.index(DIM), 0L, 0);
      assertNotNull(t);
      assertNotEquals(0, t.argb[256 * 512 + 256]);
      m.close();
   }

   @Test
   void chunksWithoutBlocksAreKnown() throws Exception {
      Path world = this.dir.resolve("world");
      this.region(world, 1, 1, (x, y, z) -> y >= 90 && y < 100 && z < 600 && z >= 528 ? 1 : 0);
      WorldMap m = this.open(world);
      SavedLand.Region r = new SavedLand(PainterTest.COLOURS).region(m.index(DIM).regions().get(WorldLayout.key(1, 1)), () -> false);
      assertNotNull(r.sides.chunk(3, 10));
      assertNull(r.sides.chunk(20, 10));
      Sides.Chunk edge = r.sides.chunk(3, 5);
      assertEquals(89, Sides.end(edge, 0, edge.count[7 * 16] & 255, 98));
      m.close();
   }

   private static int[] view(WorldMap m, Style style, int more) {
      int bits = m.style();
      m.style(bits | more);
      m.paint(style);
      int[] out = m.tileNow(m.index(DIM), 0L, 0).argb;
      m.style(bits);
      return out;
   }

   @Test
   void viewsAreTheSameWhateverTheStyleAndSeenFromAbove() throws Exception {
      WorldMap m = this.open(this.world(PainterTest::varied));
      int[] land = view(m, Style.classic().flat(), 0);
      for (int bit : new int[]{TileRenderer.BIOMES, TileRenderer.DRY, TileRenderer.HEIGHTMAP, TileRenderer.DEPTHMAP}) {
         int[] classic = view(m, Style.classic().flat(), bit);
         assertArrayEquals(classic, view(m, Style.shipped("storybook"), bit));
         for (int i = 0; i < land.length; i++) {
            assertEquals(land[i] == 0, classic[i] == 0, "the same land is drawn, at " + i);
         }

         assertFalse(java.util.Arrays.equals(land, classic), "bit " + bit);
      }

      m.close();
   }

   @Test
   void contoursAndNightAreInEveryStyle() throws Exception {
      WorldMap m = this.open(this.world(PainterTest::varied));
      for (String name : Style.SHIPPED) {
         for (Style style : new Style[]{Style.shipped(name), Style.shipped(name).flat()}) {
            if (style.get(Style.LIVE_LIGHT) > 0.0) {
               continue;
            }

            int[] plain = view(m, style, 0);
            for (int bit : new int[]{TileRenderer.CONTOURS, TileRenderer.NIGHT}) {
               int[] now = view(m, style, bit);
               long was = 0;
               long is = 0;
               for (int i = 0; i < now.length; i++) {
                  was += plain[i] >> 8 & 255;
                  is += now[i] >> 8 & 255;
               }

               assertTrue(is < was, name + ", bit " + bit);
            }
         }
      }

      m.close();
   }

   @Test
   void caveViewIsFlatAndHasTheStylesColours() throws Exception {
      WorldMap m = this.open(this.world((x, y, z) -> y < 60 && (y < 30 || y > 39) ? 1 : 0));
      m.cave(35);
      m.paint(Style.shipped("storybook"));
      assertEquals(0.0, m.painted().get(Style.LEAN));
      int[] story = m.tileNow(m.index(DIM), 0L, 0).argb;
      m.paint(Style.shipped("classic"));
      int[] classic = m.tileNow(m.index(DIM), 0L, 0).argb;
      assertNotEquals(0, story[400 * 512 + 400]);
      assertNotEquals(0, classic[400 * 512 + 400]);
      assertEquals(0, classic[100 * 512 + 100]);
      m.cave(Integer.MIN_VALUE);
      m.paint(Style.shipped("storybook"));
      assertTrue(m.painted().get(Style.LEAN) > 0.0);
      m.close();
   }

   @Test
   void aRegionsPictureAloneIsTheMaps() throws Exception {
      Path world = this.world(PainterTest::varied);
      WorldMap m = this.open(world);
      Style style = Style.shipped("storybook").flat();
      int[] want = view(m, style, 0);
      assertArrayEquals(want, new RegionPictures(PainterTest.COLOURS, DIM, style, m.style()).region(world.resolve("region"), 0, 0, () -> false));
      m.close();
   }

   @Test
   void landWorkedOutCoarselyIsPainted() {
      PainterTest.Read r = PainterTest.read(PainterTest::varied);
      LandPictures pictures = new LandPictures(PainterTest.COLOURS);
      int bits = TileRenderer.SHADE_MEDIUM | TileRenderer.PLANTS;
      for (int n : new int[]{4, 16, 128}) {
         for (int scale : new int[]{1, 4, 64}) {
            Surface s = r.surface().part(40, 40, n + 12);
            int[] classic = pictures.paint(s, 6, scale, Style.classic(), bits, DIM);
            assertArrayEquals(Shader.shade(s, 6, TileRenderer.options(bits, scale, PainterTest.COLOURS), new int[n * n]), classic, n + " by " + scale);
            for (String name : Style.SHIPPED) {
               int[] now = pictures.paint(s, 6, scale, Style.shipped(name), bits, DIM);
               for (int i = 0; i < now.length; i++) {
                  assertEquals(classic[i] == 0, now[i] == 0, name + ", " + n + " by " + scale + " at " + i);
               }
            }
         }
      }
   }

   @Test
   void landEndsWithoutALineWhereMoreIsNotKnown() {
      Surface s = new Surface(128);
      java.util.Arrays.fill(s.top, Surface.top(PainterTest.COLOURS.look("minecraft:stone")));
      java.util.Arrays.fill(s.height, (short)70);
      LandPictures pictures = new LandPictures(PainterTest.COLOURS);
      for (String name : Style.SHIPPED) {
         int[] known = pictures.paint(s, 32, 1, Style.shipped(name), 0, DIM);
         assertArrayEquals(known, pictures.paint(s.part(32, 32, 64), 0, 1, Style.shipped(name), 0, DIM), name);
      }
   }

   private static double brightness(int[] argb, int row) {
      double sum = 0.0;
      for (int x = 16; x < 48; x++) {
         int c = argb[row * 64 + x];
         sum += (c >> 16 & 255) + (c >> 8 & 255) + (c & 255);
      }

      return sum / 96.0;
   }

   @Test
   void landPaintedInPartsMeets() {
      PainterTest.Read r = PainterTest.read(PainterTest::varied);
      LandPictures pictures = new LandPictures(PainterTest.COLOURS);
      int n = r.surface().side / 2;
      Surface west = r.surface().part(0, 0, n);
      List<LandPictures.Beside> beside = List.of(new LandPictures.Beside(r.surface().part(n, 0, n), 0, 1, n, 0),
         new LandPictures.Beside(r.surface().part(0, n, n), 0, 1, 0, n), new LandPictures.Beside(r.surface().part(n, n, n), 0, 1, n, n));
      for (String name : Style.SHIPPED) {
         int[] whole = pictures.paint(r.surface(), 0, 1, Style.shipped(name), 0, DIM);
         int[] part = pictures.paint(west, 0, beside, Style.shipped(name), 0, DIM);
         for (int i = 0; i < part.length; i++) {
            assertEquals(whole[i / n * 2 * n + i % n], part[i], name + " at " + i % n + ", " + i / n);
         }
      }

      Surface tower = new Surface(16);
      java.util.Arrays.fill(tower.top, Surface.top(PainterTest.COLOURS.look("minecraft:stone")));
      java.util.Arrays.fill(tower.height, (short)160);
      Surface flat = new Surface(64);
      java.util.Arrays.fill(flat.top, 0, 64 * 32, Surface.top(PainterTest.COLOURS.look("minecraft:stone")));
      java.util.Arrays.fill(flat.height, (short)70);
      Style soft = Style.shipped("soft");
      int[] alone = pictures.paint(flat, 0, List.of(), soft, 0, DIM);
      int[] shaded = pictures.paint(flat, 0, List.of(new LandPictures.Beside(tower, 0, 4, -64, 0), new LandPictures.Beside(tower, 0, 4, 0, 0)), soft, 0, DIM);
      assertNotEquals(alone[16 * 64 + 8], shaded[16 * 64 + 8]);
      assertEquals(0, shaded[40 * 64 + 8]);

      Surface low = new Surface(16);
      java.util.Arrays.fill(low.top, Surface.top(PainterTest.COLOURS.look("minecraft:stone")));
      java.util.Arrays.fill(low.height, (short)69);
      for (String name : List.of("storybook", "soft")) {
         int[] lower = pictures.paint(flat, 0, List.of(new LandPictures.Beside(low, 0, 4, 0, -64), new LandPictures.Beside(low, 0, 4, 0, 0)), Style.shipped(name), 0, DIM);
         assertTrue(brightness(lower, 0) - brightness(lower, 8) < 4.0, name + ": " + brightness(lower, 0) + " beside " + brightness(lower, 8));
      }
   }

   @Test
   void landSeenOnAServerIsPainted() throws Exception {
      Path world = this.dir.resolve("seen");
      Files.createDirectories(world.resolve(LiveRegion.folder(DIM)));
      LiveRegion r = new LiveRegion(0, 0);
      int[] top = new int[256];
      short[] height = new short[256];
      java.util.Arrays.fill(top, Surface.top(PainterTest.COLOURS.look("minecraft:stone")));
      java.util.Arrays.fill(height, (short)70);
      r.put(3, 3, height, new byte[256], top, new int[256], new short[256], new byte[256]);
      Files.writeString(world.resolve(LiveRegion.INFO), "");
      r.write(world.resolve(LiveRegion.folder(DIM)).resolve(LiveRegion.name(0, 0)));
      WorldMap m = this.open(world);
      assertTrue(m.fromLiveMap());
      for (String name : Style.SHIPPED) {
         m.paint(Style.shipped(name));
         Tile t = m.tileNow(m.index(DIM), 0L, 0);
         assertNotEquals(0, t.argb[52 * 512 + 56], name);
         assertEquals(0, t.argb[200 * 512 + 56], name);
      }

      m.close();
   }

   private static final class Airy implements BlockColours {
      LookColours air;

      @Override
      public int colour(String name) {
         return PainterTest.COLOURS.colour(name);
      }

      @Override
      public String id() {
         return PainterTest.COLOURS.id();
      }

      @Override
      public long look(String name) {
         return PainterTest.COLOURS.look(name);
      }

      @Override
      public int tint(String biome, int kind) {
         return PainterTest.COLOURS.tint(biome, kind);
      }

      @Override
      public LookColours air(String dimension) {
         return dimension.equals(DIM) ? this.air : null;
      }
   }

   private static LookColours air(int fog, Map<Integer, LookColours.Biome> biomes) {
      return new LookColours(new LookColours.Dimension(fog, 0xD05020, 0x10E010, LookColours.NONE, LookColours.NONE, 0.0, true, false, -64, 63, CloudSky.HEIGHT), biomes);
   }

   @Test
   void theGamesColoursAreInStoredPicturesUntilTheyChange() throws Exception {
      Path world = this.world(PainterTest::varied);
      Airy colours = new Airy();
      Map<String, int[]> plain = new HashMap<>();
      Map<String, Long> stamps = new HashMap<>();
      for (LookColours air : new LookColours[]{null, air(0xE02010, Map.of()), air(0x20E010, Map.of())}) {
         colours.air = air;
         for (int twice = 0; twice < 2; twice++) {
            WorldMap m = WorldMap.open(world, this.dir.resolve("airy"), colours);
            for (String name : Style.SHIPPED) {
               m.paint(Style.shipped(name));
               WorldMap.Index index = m.index(DIM);
               int[] now = m.tileNow(index, WorldLayout.key(0, 0), 0).argb;
               long stamp = m.landStamp(index, 0, 0);
               String what = name + " " + twice;
               if (air == null || name.equals("classic") || m.painted().isBare()) {
                  assertArrayEquals(plain.computeIfAbsent(name, k -> now), now, what);
                  assertEquals(stamps.computeIfAbsent(name, k -> stamp), stamp, what);
               } else if (twice == 0) {
                  assertFalse(java.util.Arrays.equals(plain.put(name, now), now), what);
                  assertNotEquals(stamps.put(name, stamp), stamp, what);
               } else {
                  assertArrayEquals(plain.get(name), now, what);
                  assertEquals(stamps.get(name), stamp, what);
               }
            }

            m.close();
         }
      }
   }

   @Test
   void coloursAreNamedByWhatTheyAre() {
      LookColours.Biome red = new LookColours.Biome(0xE02010, LookColours.NONE, LookColours.NONE);
      LookColours.Biome none = new LookColours.Biome(LookColours.NONE, LookColours.NONE, LookColours.NONE);
      int a = BiomeIndex.of("test:air_a");
      int b = BiomeIndex.of("test:air_b");
      long id = air(1, Map.of(a, red)).id();
      assertEquals(id, air(1, Map.of(a, red)).id());
      assertEquals(id, air(1, Map.of(a, red, b, none)).id());
      assertEquals(id, air(1, Map.of(a, red, b, new LookColours.Biome(1, 0xD05020, 0x10E010))).id());
      assertNotEquals(id, air(2, Map.of(a, red)).id());
      assertNotEquals(id, air(1, Map.of(b, red)).id());
      assertNotEquals(id, air(1, Map.of(a, red, b, red)).id());
   }

   private static Surface slope(int n, int x0, int one, int two, int height) {
      Surface s = new Surface(n);
      java.util.Arrays.fill(s.top, Surface.top(PainterTest.COLOURS.look("minecraft:stone")));
      java.util.Arrays.fill(s.height, (short)height);
      for (int i = 0; i < n * n; i++) {
         s.biome[i] = (short)(x0 + i % n < 0 ? one : two);
      }

      return s;
   }

   @Test
   void coarseLandHasTheAirOfRealHeightsAndMeets() {
      int one = BiomeIndex.of("test:air_a");
      int two = BiomeIndex.of("test:air_b");
      Airy colours = new Airy();
      colours.air = air(0x0000FF, Map.of(one, new LookColours.Biome(0xE02010, LookColours.NONE, LookColours.NONE), two, new LookColours.Biome(0x20E010, 0x10FF10, LookColours.NONE)));
      LandPictures pictures = new LandPictures(colours);
      Style style = Style.shipped("vanilla").with(Style.HAZE_OWN, 1.0).with(Style.HAZE, 1.0).with(Style.GRAIN, 0.0);
      for (int height : new int[]{63, 85, 108, 140}) {
         int fine = pictures.paint(slope(76, 1, one, two, height), 6, 1, style, 0, DIM)[40 * 64 + 40];
         for (int scale : new int[]{4, 16, 64}) {
            int coarse = pictures.paint(slope(76, 1, one, two, height), 6, scale, style, 0, DIM)[40 * 64 + 40];
            for (int shift = 0; shift < 24; shift += 8) {
               assertEquals(fine >> shift & 255, coarse >> shift & 255, 4.0 + 255.0 * scale / 2 / 46 * (scale > 1 ? 1 : 0), height + " by " + scale);
            }
         }
      }

      for (int scale : new int[]{1, 4, 64}) {
         int[] alone = pictures.paint(slope(64, 1, one, two, 63), 0, scale, style, 0, DIM);
         int[] wide = pictures.paint(slope(128, 1, one, two, 63), 32, scale, style, 0, DIM);
         assertArrayEquals(wide, alone, "by " + scale);
      }

      int[] big = pictures.paint(slope(140, -80, one, two, 63), 6, 4, style, 0, DIM);
      int[] west = pictures.paint(slope(76, -80, one, two, 63), 6, 4, style, 0, DIM);
      int[] east = pictures.paint(slope(76, -16, one, two, 63), 6, 4, style, 0, DIM);
      for (int i = 0; i < 64 * 64; i++) {
         assertEquals(big[i / 64 * 128 + i % 64], west[i], "west " + i);
         assertEquals(big[i / 64 * 128 + 64 + i % 64], east[i], "east " + i);
      }
   }
}
