package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PainterTest {
   private static final int STONE = 1;
   private static final int GRASS = 2;
   private static final int DIRT = 3;
   private static final int PLANKS = 5;
   private static final int WATER = 9;
   private static final int SAND = 12;
   private static final int LOG = 17;
   private static final int LEAVES = 18;
   private static final int GLASS = 20;
   private static final int PLANT = 31;
   private static final int ICE = 79;
   private static final int GLOWSTONE = 89;
   private static final List<String> STYLES = new ArrayList<>();

   static {
      for (String name : Style.SHIPPED) {
         STYLES.add(name);
         STYLES.add(name + ", 2D");
      }

      STYLES.add("classic, shadows");
      STYLES.add("classic, haze");
      STYLES.add("storybook, night");
   }

   private static Style style(String name) {
      Style s = Style.shipped(name.split(", ")[0]);
      return name.endsWith("2D") ? s.flat() : name.endsWith("shadows") ? s.with(Style.SHADOWS, 1.0) : name.endsWith("haze") ? s.with(Style.HAZE, 1.0)
         : name.endsWith("night") ? s.with(Style.NIGHT, 1.0) : s;
   }

   private static final int SIDE = 256;

   interface World {
      int at(int x, int y, int z);
   }

   record Read(Surface surface, Sides sides) {
   }

   static final BlockColours COLOURS = new BlockColours() {
      @Override
      public int colour(String name) {
         return BlockColours.builtIn().colour(name);
      }

      @Override
      public String id() {
         return "test";
      }

      @Override
      public long look(String name) {
         return switch (name.substring(name.indexOf(':') + 1)) {
            case "stone" -> Look.of(0x7F7F7F, 255, Look.TINT_NONE, 0L, 0);
            case "grass_block" -> Look.of(0x939393, 255, Look.TINT_GRASS, 0L, 0);
            case "dirt" -> Look.of(0x866043, 255, Look.TINT_NONE, 0L, 0);
            case "oak_planks" -> Look.of(0xA2834F, 255, Look.TINT_NONE, 0L, 0);
            case "water" -> Look.of(0xB0B0B0, 180, Look.TINT_WATER, Look.WATER, 0);
            case "sand" -> Look.of(0xDBCFA3, 255, Look.TINT_NONE, 0L, 0);
            case "oak_log" -> Look.of(0x6D5533, 255, Look.TINT_NONE, 0L, 0);
            case "oak_leaves" -> Look.of(0x909090, 200, Look.TINT_FOLIAGE, Look.LEAVES, 0);
            case "glass" -> Look.of(0xC0E0E8, 60, Look.TINT_NONE, Look.CLEAR, 0);
            case "ice" -> Look.of(0x91B7FD, 160, Look.TINT_NONE, Look.CLEAR, 0);
            case "glowstone" -> Look.of(0xAB8354, 255, Look.TINT_NONE, 0L, 15);
            case "short_grass", "grass" -> Look.of(0x909090, 120, Look.TINT_GRASS, Look.COVER | Look.PLANT, 0);
            case "air" -> 0L;
            default -> throw new IllegalArgumentException(name);
         };
      }
   };

   static Map<String, Object> chunk(World w, int cx, int cz) {
      return chunk(w, cx, cz, 0);
   }

   private static Map<String, Object> chunk(World w, int cx, int cz, int up) {
      List<Object> sections = new ArrayList<>();
      boolean any = false;
      for (int sy = 0; sy < 8; sy++) {
         byte[] blocks = new byte[4096];
         byte[] data = new byte[2048];
         for (int i = 0; i < 4096; i++) {
            int id = w.at(cx * 16 + (i & 15), sy * 16 + (i >> 8), cz * 16 + (i >> 4 & 15));
            any |= id != 0;
            blocks[i] = (byte)id;
            data[i >> 1] |= (byte)((id == PLANT ? 1 : id >> 8) << (i & 1) * 4);
         }

         Map<String, Object> s = new HashMap<>();
         s.put("Y", (byte)(sy + up));
         s.put("Blocks", blocks);
         s.put("Data", data);
         sections.add(s);
      }

      if (!any) {
         sections.clear();
      }

      byte[] biomes = new byte[256];
      Arrays.fill(biomes, (byte)(cx / 5 + 1));
      Map<String, Object> level = new HashMap<>();
      level.put("xPos", cx);
      level.put("zPos", cz);
      level.put("TerrainPopulated", (byte)1);
      level.put("Sections", sections);
      level.put("Biomes", biomes);
      if (up < 0) {
         long[] highest = new long[37];
         Arrays.fill(highest, 128L * 0x40201008040201L);
         level.put("Heightmaps", new HashMap<>(Map.of("WORLD_SURFACE", highest)));
      }

      Map<String, Object> root = new HashMap<>();
      root.put("DataVersion", 1343);
      root.put("Level", level);
      return root;
   }

   static Read read(World w) {
      return read(w, 0, Integer.MIN_VALUE, SIDE / 16);
   }

   static Read read(World w, int up, int caveY, int rows) {
      Surface s = new Surface(SIDE);
      Sides sides = new Sides(SIDE);
      ChunkDecoder d = new ChunkDecoder(COLOURS);
      d.withSides = true;
      d.caveY = caveY;
      short[][] open = new short[SIDE / 16][];
      short[] height = new short[256];
      byte[] depth = new byte[256];
      for (int cz = rows - 1; cz >= 0; cz--) {
         for (int cx = 0; cx < SIDE / 16; cx++) {
            Map<String, Object> root = chunk(w, cx, cz, up);
            d.openSouth = open[cx];
            d.decode(root, ChunkDecoder.facts(root));
            for (int i = 0; i < 256; i++) {
               height[i] = (short)d.height[i];
               depth[i] = (byte)d.water[i];
            }

            s.putChunk(cx * 16, cz * 16, d.top, d.cover, height, depth, d.biome, d.light);
            sides.put(cx, cz, d.sides());
            open[cx] = d.openNorth.clone();
         }
      }

      return new Read(s, sides);
   }

   private static Shader.Options options(int foliage, int grass, int water) {
      return new Shader.Options(Shader.SHADE_MEDIUM, true, true, false, false, false, false, 1, 0xB0B0B0,
         (b, k) -> k == Look.TINT_FOLIAGE ? foliage : k == Look.TINT_GRASS ? grass : k == Look.TINT_WATER ? water : 0xFFFFFF, Shader.RAMP_NONE, true);
   }

   static final Shader.Options PLAIN = options(0x77AB2F, 0x91BD59, 0x3F76E4);

   private static int[] paint(Read r, boolean sides, int x, int z, int blocks, int pixels, int step, Style style, Shader.Options options, WaterSheet sheet) {
      return paint(r, sides, x, z, blocks, pixels, step, style, options, null, sheet);
   }

   private static int[] paint(
      Read r, boolean sides, int x, int z, int blocks, int pixels, int step, Style style, Shader.Options options, LookColours look, WaterSheet sheet
   ) {
      Land land = new Land();
      land.start(Painter.around(style, x, z, blocks, sheet != null));
      land.put(r.surface(), sides ? r.sides() : null, 0, 0);
      int n = blocks * pixels / step;
      int[] out = new int[n * n];
      new Painter().paint(land, x, z, blocks, pixels, step, style, options, look, out, sheet);
      return out;
   }

   private static int[] middle(Read r, Style style) {
      return paint(r, true, 96, 96, 64, 2, 1, style, PLAIN, null);
   }

   private static int pixel(int[] middle, int x, int row) {
      return middle[(row - 96) * 2 * 128 + (x - 96) * 2];
   }

   private static int bright(int c) {
      return (c >> 16 & 255) + (c >> 8 & 255) + (c & 255);
   }

   static int varied(int x, int y, int z) {
      int h = (int)(62 + 12 * Math.sin(x / 11.0) + 9 * Math.cos(z / 9.0));
      if (y <= h) {
         return y == h ? h < 62 ? SAND : h > 76 ? STONE : GRASS : y > h - 3 ? DIRT : STONE;
      }

      if ((z == 126 || z == 127) && y == 84) {
         return PLANKS;
      }

      if (x >= 120 && x < 136 && z >= 140 && z < 150 && y <= 88) {
         return y == 88 || x == 120 || z == 149 ? (x + y) % 7 == 0 ? GLOWSTONE : GLASS : 0;
      }

      if (y <= 61) {
         return WATER;
      }

      int tx = Math.floorMod(x, 13) - 6;
      int tz = Math.floorMod(z, 11) - 5;
      int foot = (int)(62 + 12 * Math.sin((x - tx) / 11.0) + 9 * Math.cos((z - tz) / 9.0));
      if (foot >= 62 && foot < 74) {
         int up = y - foot - 6;
         if (tx == 0 && tz == 0 && up <= 0) {
            return LOG;
         }

         if (tx * tx + tz * tz + up * up < 8) {
            return LEAVES;
         }
      }

      return y == h + 1 && h >= 62 && h <= 76 && (x * 7 + z * 13) % 5 == 0 ? PLANT : 0;
   }

   private static Read varied;

   private static Read varied() {
      return varied = varied == null ? read(PainterTest::varied) : varied;
   }

   private static final java.util.Map<String, Long> BEFORE = java.util.Map.of(
      "classic", 2156023879L, "trailer", 1817800230L, "vanilla", 4286842028L, "vibrant", 1209492807L, "storybook", 583735119L, "moonlit", 3545296988L,
      "misty", 1593244945L, "comic", 1808055494L, "soft", 3131576602L, "default", 2977656484L
   );

   static long checksum(String look) {
      java.util.zip.CRC32 crc = new java.util.zip.CRC32();
      for (Style style : new Style[]{Style.shipped(look), Style.shipped(look).flat()}) {
         for (int pixels = 1; pixels <= 2; pixels++) {
            for (int c : paint(varied(), true, 64, 64, 128, pixels, 1, style, PLAIN, OPEN, null)) {
               for (int k = 0; k < 4; k++) {
                  crc.update(c >> k * 8);
               }
            }
         }
      }

      return crc.getValue();
   }

   @Test
   void looksWithoutLiveLightAreAsTheyWere() {
      for (String look : Style.SHIPPED) {
         if (Style.shipped(look).get(Style.LIVE_LIGHT) == 0.0) {
            assertEquals(BEFORE.get(look), checksum(look), look);
         }
      }
   }

   @Test
   void neighboursMakeUpOneBigPicture() {
      this.neighbours(null);
   }

   @Test
   void neighboursMeetInTheHazeAcrossBiomes() {
      this.neighbours(OPEN);
      this.neighbours(CLOSED);
      this.neighbours(OWN_SKY);
   }

   private void neighbours(LookColours look) {
      this.neighbours(varied(), look);
   }

   private void neighbours(Read r, LookColours look) {
      for (String name : STYLES) {
         for (int size = 0; size < 3; size++) {
            int pixels = size == 0 ? 2 : 1;
            int step = size == 2 ? 2 : 1;
            for (boolean sides : new boolean[]{true, false}) {
               Style style = style(name);
               WaterSheet whole = new WaterSheet();
               int n = 128 * pixels / step;
               int[] big = paint(r, sides, 64, 64, 128, pixels, step, style, PLAIN, look, whole);
               int[] joined = new int[n * n];
               int[] beds = new int[n * n];
               short[] waters = new short[n * n];
               for (int part = 0; part < 4; part++) {
                  WaterSheet sheet = new WaterSheet();
                  int[] one = paint(r, sides, 64 + (part & 1) * 64, 64 + (part >> 1) * 64, 64, pixels, step, style, PLAIN, look, sheet);
                  for (int row = 0; row < n / 2; row++) {
                     int to = ((part >> 1) * n / 2 + row) * n + (part & 1) * n / 2;
                     System.arraycopy(one, row * n / 2, joined, to, n / 2);
                     System.arraycopy(sheet.bed, row * n / 2, beds, to, n / 2);
                     System.arraycopy(sheet.water, row * n / 2, waters, to, n / 2);
                  }
               }

               String what = name + ", " + pixels + " px, step " + step + (sides ? "" : ", tops only");
               assertArrayEquals(big, joined, what);
               assertArrayEquals(whole.bed, beds, what);
               assertArrayEquals(whole.water, waters, what);
            }
         }
      }
   }

   @Test
   void masksOfNeighboursJoin() {
      for (String name : STYLES) {
         for (int pixels = 1; pixels <= 2; pixels++) {
            int n = 128 * pixels;
            WaterSheet whole = WaterSheet.moving();
            paint(varied(), true, 64, 64, 128, pixels, 1, style(name), PLAIN, whole);
            int[] joined = new int[n * n];
            for (int part = 0; part < 4; part++) {
               WaterSheet sheet = WaterSheet.moving();
               paint(varied(), true, 64 + (part & 1) * 64, 64 + (part >> 1) * 64, 64, pixels, 1, style(name), PLAIN, sheet);
               for (int row = 0; row < n / 2; row++) {
                  System.arraycopy(sheet.motion, row * n / 2, joined, ((part >> 1) * n / 2 + row) * n + (part & 1) * n / 2, n / 2);
               }
            }

            assertTrue(whole.any, name);
            assertArrayEquals(whole.motion, joined, name + ", " + pixels + " px");
         }
      }
   }

   @Test
   void theMaskSaysWhatTheSheetSays() {
      Read r = read((x, y, z) -> z < 120 ? y < 70 ? STONE : y == 70 ? WATER : 0 : y < 52 ? SAND : y < 62 ? WATER : y == 62 && x < 128 ? ICE : 0);
      for (String name : STYLES) {
         Style style = style(name);
         WaterSheet sheet = new WaterSheet();
         paint(r, true, 96, 96, 64, 2, 1, style, PLAIN, sheet);
         WaterSheet mask = WaterSheet.moving();
         paint(r, true, 96, 96, 64, 2, 1, style, PLAIN, mask);
         int[] kinds = new int[4];
         for (int i = 0; i < mask.motion.length; i++) {
            int w = sheet.water[i];
            int m = mask.motion[i];
            boolean falls = (w & WaterSheet.FALL) != 0;
            assertEquals((w & WaterSheet.WET) == 0 || (w & WaterSheet.COVERED) != 0 ? 0 : falls ? Motion.FALLING : Motion.WATER, m & 15, name);
            kinds[(w & WaterSheet.COVERED) != 0 ? 3 : m & 15]++;
            if ((m & 15) == Motion.WATER) {
               assertEquals(Math.min(96, w & 255), m >> 8 & 255, name);
               assertEquals(Math.min(72, sheet.bed[i] >>> 24), m >> 16 & 255, name);
               assertEquals((w & WaterSheet.SUN) != 0 ? 1 : 0, m >> 24 & 1, name);
            }
         }

         assertTrue(kinds[Motion.WATER] > 1000 && kinds[3] > 1000 && (style.get(Style.LEAN) == 0.0 || style.get(Style.MAP_TOPS) > 0.5 || kinds[Motion.FALLING] > 100), name + Arrays.toString(kinds));
      }
   }

   @Test
   void aPictureIsTheSameWithItsMask() {
      for (String name : STYLES) {
         for (int pixels = 1; pixels <= 2; pixels++) {
            int[] still = paint(varied(), true, 96, 96, 64, pixels, 1, style(name), PLAIN, OPEN, null);
            assertArrayEquals(still, paint(varied(), true, 96, 96, 64, pixels, 1, style(name), PLAIN, OPEN, WaterSheet.moving()), name);
         }
      }
   }

   @Test
   void landWithoutWaterHasNoMask() {
      WaterSheet mask = WaterSheet.moving();
      paint(read(PainterTest::field), true, 96, 96, 64, 2, 1, style("trailer"), PLAIN, mask);
      assertFalse(mask.any);
      assertEquals(null, mask.motion);
   }

   @Test
   void straightDownClassicIsTheDetailedMap() {
      Style style = Style.shipped("classic").flat();
      Surface s = new Surface(72);
      Surface all = varied().surface();
      for (int i = 0; i < 72 * 72; i++) {
         int j = (i / 72 + 92) * SIDE + i % 72 + 92;
         s.top[i] = all.top[j];
         s.cover[i] = all.cover[j];
         s.height[i] = all.height[j];
         s.depth[i] = all.depth[j];
         s.biome[i] = all.biome[j];
      }

      int[] today = Shader.shade(s, 4, PLAIN, new int[64 * 64]);
      assertArrayEquals(today, paint(varied(), true, 96, 96, 64, 1, 1, style, PLAIN, null));
      int[] twice = middle(varied(), style);
      for (int i = 0; i < twice.length; i++) {
         assertEquals(today[i / 256 * 64 + i % 128 / 2], twice[i]);
      }
   }

   @Test
   void columnsAreDrawnAtTheirOwnPlace() {
      for (String name : STYLES) {
         for (int top : new int[]{40, 63, 90}) {
            Read r = read((x, y, z) -> y < top ? STONE : y == top && x == 120 && z == 130 ? SAND : 0);
            Read bare = read((x, y, z) -> y < top ? STONE : 0);
            for (double lean : new double[]{0.0, 0.5}) {
               Style style = style(name).with(Style.LEAN, lean).with(Style.SHADOWS, 0.0).with(Style.INK, 0.0).with(Style.CORNERS, 0.0)
                  .with(Style.RELIEF, 0.0).with(Style.EDGES, 0.0).with(Style.NIGHT, 0.0).with(Style.SMOOTH_LIGHT, 0.0).with(Style.STEPS_NORTH, 0.0)
                  .with(Style.STEPS_WEST, 0.0);
               int[] with = middle(r, style);
               int[] without = middle(bare, style);
               int row = 260 - (int)Math.round((top + 1 - 63) * lean * 2) - 192;
               for (int k = 0; k < 4; k++) {
                  int at = (row + (k >> 1)) * 128 + 48 + (k & 1);
                  assertNotEquals(without[at], with[at], name + " " + top + " " + lean);
                  assertTrue(bright(with[at]) > bright(with[at - 4]), name + " " + top + " " + lean);
                  assertTrue(bright(with[at]) > bright(with[at + 4]), name + " " + top + " " + lean);
               }
            }
         }
      }
   }

   private static int bridge(int x, int y, int z) {
      return y == 79 && z == 130 ? PLANKS : y == 62 ? GRASS : y < 62 ? DIRT : 0;
   }

   private static int field(int x, int y, int z) {
      return y == 62 ? GRASS : y < 62 ? DIRT : 0;
   }

   @Test
   void groundShowsUnderABridge() {
      for (String name : STYLES) {
         Style style = style(name).with(Style.LEAN, 0.5).with(Style.SHADOWS, 0.0).with(Style.INK, 0.0).with(Style.CORNERS, 0.0)
            .with(Style.RELIEF, 0.0).with(Style.EDGES, 0.0).with(Style.COVER_SHADE, 0.0)
            .with(Style.SMOOTH_LIGHT, 0.0);
         Read r = read(PainterTest::bridge);
         int[] with = middle(r, style);
         int[] without = middle(read(PainterTest::field), style);
         int[] tops = paint(r, false, 96, 96, 64, 2, 1, style, PLAIN, null);
         for (int row = 124; row < 130; row++) {
            assertEquals(pixel(without, 120, row), pixel(with, 120, row), name + " " + row);
            assertNotEquals(pixel(without, 120, row), pixel(tops, 120, row), name + " " + row);
         }

         assertNotEquals(pixel(without, 120, 122), pixel(with, 120, 122), name);
      }
   }

   @Test
   void lightPassesUnderABridge() {
      Style style = Style.classic().with(Style.SHADOWS, 1.0).flat();
      Read r = read(PainterTest::bridge);
      int[] with = middle(r, style);
      int[] tops = paint(r, false, 96, 96, 64, 2, 1, style, PLAIN, null);
      int lit = pixel(middle(read(PainterTest::field), style), 120, 134);
      assertEquals(lit, pixel(with, 120, 134));
      assertTrue(bright(pixel(with, 120, 140)) < bright(lit) * 0.75);
      assertEquals(lit, pixel(with, 120, 145));
      assertTrue(bright(pixel(tops, 120, 134)) < bright(lit) * 0.75);
   }

   @Test
   void plantsCastNoShadeButStandInIt() {
      for (String name : STYLES) {
         Style style = style(name).flat().with(Style.GRASS_TUFTS, 1.0).with(Style.PLANTS, 2.0).with(Style.SHADOWS, 1.0);
         int[] bare = middle(read(PainterTest::field), style);
         int[] planted = middle(read((x, y, z) -> y == 63 && x == 120 && z == 130 ? PLANT : field(x, y, z)), style);
         int[] shaded = middle(read((x, y, z) -> y == 63 && x == 120 && z == 130 ? PLANT
            : y >= 63 && y < 80 && x >= 112 && x < 118 ? STONE : field(x, y, z)), style);
         for (int i = 0; i < bare.length; i++) {
            if (i % 128 / 2 != 24 || i / 256 != 34) {
               assertEquals(bare[i], planted[i], name + " " + i % 128 / 2.0 + ", " + i / 256.0);
            }
         }

         int own = 0;
         for (int k = 0; k < 4; k++) {
            int at = (68 + (k >> 1)) * 128 + 48 + (k & 1);
            own += bare[at] != planted[at] ? 1 : 0;
            assertTrue(bright(shaded[at]) < bright(planted[at]) * 0.8, name);
         }

         assertTrue(own > 0, name);
      }
   }

   @Test
   void landWithTopsOnlyIsFilledIn() {
      for (String name : STYLES) {
         int[] out = paint(varied(), false, 96, 96, 64, 2, 1, style(name), PLAIN, null);
         for (int c : out) {
            assertEquals(255, c >>> 24, name);
         }
      }
   }

   private static double[] mean(int[] pixels) {
      double[] m = new double[3];
      for (int c : pixels) {
         for (int k = 0; k < 3; k++) {
            m[k] += (c >> 16 - k * 8 & 255) / (double)pixels.length;
         }
      }

      return m;
   }

   @Test
   void leavesGrassAndWaterHaveTheirOwnColours() {
      Read[] lands = {
         read((x, y, z) -> y == 70 ? LEAVES : y < 60 ? STONE : 0), read(PainterTest::field), read((x, y, z) -> y < 30 ? SAND : y < 62 ? WATER : 0)
      };
      Shader.Options[] red = {options(0xD04020, 0x91BD59, 0x3F76E4), options(0x77AB2F, 0xD04020, 0x3F76E4), options(0x77AB2F, 0x91BD59, 0xD04020)};
      for (String name : STYLES) {
         Style style = style(name).with(Style.NIGHT, 0.0);
         for (int k = 0; k < 3; k++) {
            double[] normal = mean(paint(lands[k], true, 96, 96, 64, 2, 1, style, PLAIN, null));
            double[] changed = mean(paint(lands[k], true, 96, 96, 64, 2, 1, style, red[k], null));
            String what = name + " " + k + " " + Arrays.toString(normal) + " " + Arrays.toString(changed);
            assertTrue(normal[0] < Math.max(normal[1], normal[2]), what);
            assertTrue(changed[0] > changed[1] * 1.4 && changed[0] > changed[2] * 1.4, what);
         }
      }
   }

   @Test
   void sheetKnowsTheWater() {
      Read r = read((x, y, z) -> x < 128 ? y < 64 ? STONE : 0 : y < 52 ? SAND : y < 62 ? WATER : 0);
      for (String name : STYLES) {
         WaterSheet sheet = new WaterSheet();
         paint(r, true, 96, 96, 64, 2, 1, style(name).with(Style.LEAN, 0.0).with(Style.NIGHT, 0.0), PLAIN, sheet);
         assertTrue(sheet.any, name);
         int land = 64 * 128 + 20;
         int wet = 64 * 128 + 110;
         assertEquals(0, sheet.water[land], name);
         assertEquals(0, sheet.bed[land], name);
         assertEquals(WaterSheet.WET, sheet.water[wet] & WaterSheet.WET, name);
         assertEquals(40, sheet.bed[wet] >>> 24, 4, name);
         assertTrue((sheet.water[wet] & 255) > (sheet.water[wet - 30] & 255), name);
         assertTrue((sheet.bed[wet] >> 16 & 255) > (sheet.bed[wet] & 255), name);
      }
   }

   private static final int FOG = 0x40A040;
   private static final int DEEP = 0x803010;

   private static LookColours look(boolean skyLight, boolean ownSkybox, double fogEnd, LookColours.Biome first, LookColours.Biome second) {
      Map<Integer, LookColours.Biome> biomes = new HashMap<>();
      biomes.put((int)varied().surface().biome[100], first);
      biomes.put((int)varied().surface().biome[40], second);
      return new LookColours(new LookColours.Dimension(FOG, LookColours.NONE, DEEP, 0x302821, 0xAC60CD, fogEnd, skyLight, ownSkybox, 0, 40, CloudSky.HEIGHT), biomes);
   }

   private static LookColours.Biome biome(int fog, int sky, int waterFog) {
      return new LookColours.Biome(fog, sky, waterFog);
   }

   private static final LookColours.Biome NO_WORD = biome(LookColours.NONE, LookColours.NONE, LookColours.NONE);
   private static final LookColours.Biome RED = biome(0xE02010, 0xD05020, 0x102090);
   private static final LookColours OPEN = look(true, false, 0.0, RED, NO_WORD);
   private static final LookColours CLOSED = look(false, false, 96.0, RED, NO_WORD);
   private static final LookColours OWN_SKY = look(true, true, 0.0, RED, NO_WORD);

   private static int[] middle(Style style, LookColours look) {
      return paint(varied(), true, 96, 96, 64, 2, 1, style, PLAIN, look, null);
   }

   @Test
   void everyColourOfALookCounts() {
      for (String name : new String[]{"storybook", "storybook, 2D", "soft", "soft, 2D"}) {
         int[] before = middle(style(name), look(true, false, 0.0, NO_WORD, NO_WORD));
         assertTrue(!Arrays.equals(middle(style(name), null), before), name);
         for (LookColours.Biome b : new LookColours.Biome[]{
            biome(0xE02010, LookColours.NONE, LookColours.NONE), biome(LookColours.NONE, 0xD05020, LookColours.NONE),
            biome(LookColours.NONE, LookColours.NONE, 0x10E010)
         }) {
            assertTrue(!Arrays.equals(before, middle(style(name), look(true, false, 0.0, b, NO_WORD))), name + " " + b);
         }
      }
   }

   @Test
   void whatABiomeLeavesOutIsTheDimensions() {
      for (String name : STYLES) {
         assertArrayEquals(middle(style(name), look(true, false, 0.0, NO_WORD, NO_WORD)), middle(style(name), look(true, false, 0.0, biome(FOG, 0x78A7FF, DEEP), NO_WORD)), name);
      }

      LookColours nothing = new LookColours(new LookColours.Dimension(-1, -1, -1, -1, -1, 0.0, true, false, 0, 0, CloudSky.HEIGHT), Map.of());
      assertEquals(0xC0D8FF, nothing.fog(-1));
      assertEquals(0xC0D8FF, nothing.fog(7));
      for (int said : new int[]{-1, 0xC0D8FF}) {
         assertEquals(0x302821, new LookColours(new LookColours.Dimension(said, -1, -1, -1, -1, 0.0, false, false, 0, 32, CloudSky.HEIGHT), Map.of()).fog(-1));
      }

      assertEquals(0x1C2026, new LookColours(new LookColours.Dimension(0x1C2026, -1, -1, -1, -1, 0.0, false, true, 0, 0, CloudSky.HEIGHT), Map.of()).fog(-1), "the End's own");
      assertEquals(0x302821, new LookColours(new LookColours.Dimension(-1, -1, -1, 0x302821, -1, 0.0, false, false, 0, 0, CloudSky.HEIGHT), Map.of()).fog(3));
   }

   @Test
   void classicTakesNothingFromTheGame() {
      for (LookColours look : new LookColours[]{OPEN, CLOSED}) {
         assertArrayEquals(middle(Style.classic(), null), middle(Style.classic(), look));
      }
   }

   @Test
   void hazeLiesLow() {
      for (String name : new String[]{"vanilla", "storybook", "soft"}) {
         Style style = style(name).flat();
         double[] off = new double[2];
         for (int k = 0; k < 2; k++) {
            int top = k == 0 ? 30 : 100;
            Read r = read((x, y, z) -> y < top ? STONE : 0);
            double[] with = mean(paint(r, true, 96, 96, 64, 2, 1, style, PLAIN, look(false, false, 96.0, NO_WORD, NO_WORD), null));
            double[] without = mean(paint(r, true, 96, 96, 64, 2, 1, style, PLAIN, null));
            off[k] = without[0] - with[0];
         }

         assertTrue(off[0] > 20.0, name + " " + off[0]);
         assertEquals(0.0, off[1], 0.01, name);
      }
   }

   private static int island(int x, int y, int z) {
      return y >= 70 && y < 80 && x >= 112 && x < 144 && z >= 112 && z < 144 ? STONE : 0;
   }

   @Test
   void nothingIsUnderAnIsland() {
      Read r = read(PainterTest::island);
      for (String name : new String[]{"vanilla", "storybook", "soft"}) {
         int[] closed = paint(r, true, 96, 96, 64, 2, 1, style(name), PLAIN, OWN_SKY, null);
         int[] open = paint(r, true, 96, 96, 64, 2, 1, style(name), PLAIN, OPEN, null);
         assertEquals(255, pixel(open, 120, 138) >>> 24, name);
         assertEquals(0, pixel(open, 120, 142), name);
         int[] below = paint(r, true, 96, 96, 128, 1, 1, style(name), PLAIN, OPEN, null);
         for (int i = 50 * 128; i < below.length; i++) {
            assertEquals(0, below[i], name);
         }

         assertEquals(255, pixel(closed, 120, 142) >>> 24, name);
         assertEquals(0xFF000000 | FOG, paint(r, true, 176, 176, 16, 2, 1, style(name), PLAIN, OWN_SKY, null)[0], name);
         int[] beyond = paint(r, true, 224, 224, 64, 2, 1, style(name), PLAIN, OWN_SKY, null);
         assertTrue(beyond[0] != 0, name);
         assertEquals(0, beyond[127], name);
      }
   }

   @Test
   void grassSidesShowEarth() {
      Read r = read((x, y, z) -> y == 62 || y == 70 && z < 128 ? GRASS : y < 62 || y < 70 && z < 128 ? DIRT : 0);
      Style style = style("vanilla").with(Style.GRASS_SIDES, 0.28).with(Style.GRASS_EARTH, 1.0).with(Style.SMOOTH_LIGHT, 0.0).with(Style.HAZE, 0.0);
      int green = pixel(middle(r, style.with(Style.GRASS_SIDES, 1.0)), 120, 124);
      int earth = pixel(middle(r, style), 120, 124);
      assertTrue((green >> 8 & 255) > (green >> 16 & 255));
      assertTrue((earth >> 8 & 255) < (earth >> 16 & 255));
   }

   private static int islands(int x, int y, int z) {
      int ix = Math.floorDiv(x, 24);
      int iz = Math.floorDiv(z, 20);
      int top = 30 + Math.floorMod(ix * 37 + iz * 53, 80);
      int dx = Math.floorMod(x, 24) - 12;
      int dz = Math.floorMod(z, 20) - 10;
      int deep = 9 - Math.max(Math.abs(dx), Math.abs(dz));
      if (deep <= 0 || y > top || y <= top - deep * 2) {
         return 0;
      }

      return deep > 4 && y > top - 3 ? y == top && (x & 4) == 0 ? ICE : WATER : y == top ? GRASS : y == top - 4 && (dx & 1) == 0 ? 0 : y == top - 6 && dz > 0 ? WATER : STONE;
   }

   @Test
   void neighboursJoinOverNothing() {
      for (int rows : new int[]{16, 10}) {
         Read r = read(PainterTest::islands, 0, Integer.MIN_VALUE, rows);
         this.neighbours(r, null);
         this.neighbours(r, OWN_SKY);
      }

      this.neighbours(read((x, y, z) -> z < 122 && y >= 5 && y < 120 ? y % 8 < 4 ? STONE : DIRT : 0), null);
   }

   @Test
   void neighboursJoinBeforeUnexploredLand() {
      Read r = read((x, y, z) -> y < 110 - x % 3 ? y > 100 && (x + z) % 5 < 2 ? SAND : GRASS : 0, 0, Integer.MIN_VALUE, 9);
      this.neighbours(r, null);
      this.neighbours(r, OPEN);
      for (String name : STYLES) {
         int[] all = paint(r, true, 96, 96, 64, 1, 1, style(name), PLAIN, OPEN, null);
         int[] one = paint(r, true, 96, 142, 16, 1, 1, style(name), PLAIN, OPEN, null);
         for (int i = 0; i < 256; i++) {
            assertEquals(all[(i / 16 + 46) * 64 + i % 16], one[i], name + " " + i);
         }
      }
   }

   @Test
   void neighboursJoinOnIceAndFarFromTheShore() {
      this.neighbours(read((x, y, z) -> y < 50 ? STONE : x % 12 < 2 && z % 16 < 3 ? y < 90 ? STONE : 0 : y < 62 ? WATER : y == 62 ? ICE : 0), OPEN);
      this.neighbours(read((x, y, z) -> y < 50 || y < 70 && (x < 106 || z < 106) ? STONE : y < 62 ? WATER : 0), null);
   }

   @Test
   void neighboursJoinWhereWaterIsUnderWater() {
      this.neighbours(read((x, y, z) -> y < 50 ? STONE : y < 60 ? WATER : y == 80 && z % 32 < 14 ? PLANKS : y > 80 && y < 84 && z % 32 < 14 ? WATER
         : z % 32 == 0 && x % 16 < 8 && y < 100 ? y % 8 < 4 ? SAND : GRASS : 0), null);
   }

   @Test
   void treesOverHolesAreFilledInAtAnyLean() {
      Read r = new Read(new Surface(1024), null);
      Surface s = r.surface();
      for (int i = 0; i < s.top.length; i++) {
         boolean hole = i % 1024 % 40 == 0;
         s.top[i] = 1 << 31 | (hole ? 0x555555 : 0x909090 | Surface.LEAVES);
         s.height[i] = (short)(hole ? -64 : 70);
      }

      for (int k = 0; k <= 100; k++) {
         paint(r, false, 496, 496, 32, 1, 1, Style.classic().with(Style.LEAN, k / 100.0), PLAIN, null);
      }
   }

   private static int glassHouse(int x, int y, int z) {
      return y < 40 ? STONE : y == 50 && x >= 120 && x < 136 && z >= 120 && z < 136 ? GLASS : y >= 40 && y < 50 && x == 128 && z == 128 ? SAND : 0;
   }

   @Test
   void glassBelowZeroIsListedAndDrawn() {
      Read high = read(PainterTest::glassHouse);
      Read low = read(PainterTest::glassHouse, -4, Integer.MIN_VALUE, SIDE / 16);
      for (int c = 0; c < 256; c++) {
         assertArrayEquals(high.sides().chunk(c & 15, c >> 4).runs, low.sides().chunk(c & 15, c >> 4).runs);
      }

      for (String name : STYLES) {
         Style style = style(name).with(Style.HAZE, 0.0);
         boolean flat = style.get(Style.LEAN) == 0.0;
         Style plain = style.with(Style.LEAN, flat ? 0.0 : 0.5).with(Style.SHADOWS, 0.0).with(Style.GRAIN, 0.0).with(Style.GLASS, 1.0).with(Style.INK, 0.0);
         int[] a = middle(high, plain);
         int[] b = paint(low, true, 96, flat ? 96 : 128, 64, 2, 1, plain, PLAIN, null);
         int glass = 0;
         int[] bare = middle(read((x, y, z) -> y < 40 ? STONE : 0), plain);
         for (int i = 0; i < a.length; i++) {
            glass += b[i] != bare[i] ? 1 : 0;
         }

         assertTrue(glass > 100, name + " " + glass);
      }
   }

   @Test
   void aSheetLeavesThePictureAsItIs() {
      Read lakes = read((x, y, z) -> y < 50 ? STONE : y < 62 ? WATER : y == 70 && x > 110 && x < 140 && z > 110 && z < 140 ? GLASS : 0);
      for (Read r : new Read[]{varied(), lakes}) {
         for (String name : STYLES) {
            WaterSheet sheet = new WaterSheet();
            Style style = style(name).with(Style.GLASS, 1.0);
            assertArrayEquals(middle(r, style), paint(r, true, 96, 96, 64, 2, 1, style, PLAIN, sheet), name);
            assertTrue(sheet.any, name);
         }
      }
   }

   @Test
   void nothingHangsUnderGlassOverNothing() {
      Read r = read((x, y, z) -> y == 100 && x >= 112 && x < 144 && z >= 100 && z < 140 ? GLASS : 0);
      for (String name : STYLES) {
         if (style(name).get(Style.LEAN) == 0.0) {
            continue;
         }

         for (boolean sides : new boolean[]{true, false}) {
            int[] out = paint(r, sides, 96, 64, 128, 2, 1, style(name).with(Style.LEAN, 0.5), PLAIN, null);
            for (int row = 57 * 2; row < 256; row++) {
               assertEquals(0, out[row * 256 + 64], name + " " + sides + " " + row);
            }

            assertNotEquals(0, out[56 * 2 * 256 + 64], name);
         }
      }
   }

   @Test
   void aThickIslandEndsAtItsUndersideWhereverItIsCut() {
      World w = (x, y, z) -> y >= 20 && y < 100 && y != 60 ? STONE : 0;
      ChunkDecoder d = new ChunkDecoder(COLOURS);
      d.withSides = true;
      Map<String, Object> root = chunk(w, 0, 0);
      d.decode(root, ChunkDecoder.facts(root));
      Sides.Chunk c = d.sides();
      int run = 0;
      for (int i = 0; i < 256; i++) {
         int many = c.count[(15 - i / 16) * 16 + i % 16] & 255;
         assertTrue(many > 0);
         assertEquals(20, Sides.end(c, run, run + many, 99), "column " + i);
         run += many;
      }
   }

   private static int cave(int x, int y, int z) {
      return y >= 95 ? STONE : x < 108 || x >= 148 || z >= 150 ? STONE : bridge(x, y, z);
   }

   @Test
   void caveViewHasSides() {
      Read cave = read(PainterTest::cave, 0, 90, SIDE / 16);
      Read open = read((x, y, z) -> y >= 95 ? 0 : cave(x, y, z) == STONE ? 0 : bridge(x, y, z));
      for (String name : STYLES) {
         Style style = style(name).with(Style.SHADOWS, 0.0).with(Style.INK, 0.0).with(Style.CORNERS, 0.0).with(Style.RELIEF, 0.0).with(Style.EDGES, 0.0)
            .with(Style.SMOOTH_LIGHT, 0.0).with(Style.COVER_SHADE, 0.0);
         int[] a = middle(cave, style);
         int[] b = middle(open, style);
         for (int row = 110; row < 146; row++) {
            assertEquals(pixel(b, 128, row), pixel(a, 128, row), name + " " + row);
         }

         for (int row = 151; row < 160; row++) {
            assertEquals(0, pixel(a, 128, row), name + " " + row);
         }
      }
   }

   @Test
   void unexploredLandBeginsOnOneLine() {
      Read r = read((x, y, z) -> x < 112 ? y < 70 ? DIRT : y == 70 ? GRASS : y > 75 && y < 79 && x % 5 != 0 ? LEAVES : 0 : x < 128 ? y < 100 - z % 7 ? STONE : 0
         : x < 144 ? y < 40 - z % 9 ? SAND : y < 63 ? WATER : 0 : y < 50 ? DIRT : 0, 0, Integer.MIN_VALUE, 8);
      for (String name : STYLES) {
         for (boolean sides : new boolean[]{true, false}) {
            for (int pixels = 1; pixels <= 2; pixels++) {
               int[] out = paint(r, sides, 96, 96, 64, pixels, 1, style(name), PLAIN, null);
               int n = 64 * pixels;
               for (int i = 0; i < out.length; i++) {
                  assertEquals(i / n < 32 * pixels, out[i] != 0, name + " " + sides + " " + i % n + ", " + i / n);
               }
            }
         }
      }
   }

   @Test
   void mountainsEndAtTheirOwnFoot() {
      Read r = read((x, y, z) -> y < 120 ? STONE : 0, 0, Integer.MIN_VALUE, 8);
      Style style = style("storybook");
      double lean = style.get(Style.LEAN);
      int[] out = paint(r, true, 96, 32, 96, 1, 1, style, PLAIN, null);
      int last = 127 - 32 - (int)((120 - 63) * lean);
      for (int i = 0; i < out.length; i++) {
         int row = i / 96;
         if (row <= last) {
            assertTrue(out[i] != 0, "row " + row);
         } else if (row > last + 14) {
            assertEquals(0, out[i], "row " + row);
         }
      }
   }

   @Test
   void wallsLeaveOutTheBiomeAsTheTopsDo() {
      Shader.Options o = options(0x77AB2F, 0x91BD59, 0x3F76E4);
      Shader.Options[] off = new Shader.Options[2];
      for (int k = 0; k < 2; k++) {
         int biome = k * 0xFF00FF;
         off[k] = new Shader.Options(o.shading(), o.clearWater(), false, o.heightTint(), o.night(), o.contours(), o.dry(), o.step(), o.water(),
            (b, kind) -> b < 0 ? 0x80A060 : biome, o.ramp(), o.plants());
      }

      for (String name : STYLES) {
         assertArrayEquals(paint(varied(), true, 96, 96, 64, 2, 1, style(name), off[0], null), paint(varied(), true, 96, 96, 64, 2, 1, style(name), off[1], null), name);
      }
   }
}
