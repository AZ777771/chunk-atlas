package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IsoPainterTest {
   private static final Style GAME = Style.shipped("vanilla-game").bare();
   private static final Style GOLDEN = Style.shipped("golden").bare();
   private static final int CHUNKS = 16;

   private record Chunk(Surface surface, Sides.Chunk sides) {
   }

   private record Picture(int[] argb, LiveLand live, int x, int z) {
   }

   private static Chunk[] read(PainterTest.World w, boolean corner) {
      Chunk[] out = new Chunk[CHUNKS * CHUNKS];
      short[][] north = new short[out.length][];
      short[][] west = new short[out.length][];
      ChunkDecoder d = new ChunkDecoder(PainterTest.COLOURS);
      d.night = true;
      d.withSides = true;
      d.corner = corner;
      for (int i = out.length - 1; i >= 0; i--) {
         Map<String, Object> root = PainterTest.chunk(w, i % CHUNKS, i / CHUNKS);
         d.openSouth = i + CHUNKS < out.length ? north[i + CHUNKS] : null;
         d.openEast = corner && i % CHUNKS < CHUNKS - 1 ? west[i + 1] : null;
         d.decode(root, ChunkDecoder.facts(root));
         short[] height = new short[256];
         byte[] depth = new byte[256];
         for (int k = 0; k < 256; k++) {
            height[k] = (short)d.height[k];
            depth[k] = (byte)d.water[k];
         }

         Surface s = new Surface(16);
         s.putChunk(0, 0, d.top, d.cover, height, depth, d.biome, d.light);
         out[i] = new Chunk(s, d.sides());
         north[i] = d.openNorth.clone();
         west[i] = d.openWest;
      }

      return out;
   }

   private static Chunk[] varied;

   private static Chunk[] varied() {
      return varied = varied == null ? read(PainterTest::varied, true) : varied;
   }

   private static Picture paint(Chunk[] world, int u, int v, int side, int pixels, Style style) {
      Land land = new Land();
      land.start(IsoView.around(u, v, side));
      for (int i = 0; i < world.length; i++) {
         if (IsoView.needs(u, v, side, i % CHUNKS, i / CHUNKS)) {
            Sides one = new Sides(16);
            one.put(0, 0, world[i].sides());
            land.put(world[i].surface(), one, i % CHUNKS * 16, i / CHUNKS * 16);
         }
      }

      int[] out = new int[side * pixels * side * pixels];
      IsoPainter p = new IsoPainter();
      p.paint(land, u, v, side, pixels, style, PainterTest.PLAIN, out);
      return new Picture(out, p.live, p.x, p.z);
   }

   private static Picture fits(Chunk[] world, int tu, int tv, int side, int many, int pixels, Style style) {
      Picture whole = paint(world, tu * side, tv * side, side * many, pixels, style);
      int n = side * pixels;
      int[] argb = new int[whole.argb.length];
      int[] live = new int[argb.length];
      int heights = 0;
      for (int k = 0; k < many * many; k++) {
         Picture one = paint(world, (tu + k % many) * side, (tv + k / many) * side, side, pixels, style);
         for (int row = 0; row < n; row++) {
            int to = (k / many * n + row) * n * many + k % many * n;
            System.arraycopy(one.argb, row * n, argb, to, n);
            System.arraycopy(one.live.pixels, row * n, live, to, n);
         }

         for (int z = one.z; z < one.z + one.live.rows(); z += 3) {
            for (int x = one.x - LiveLand.AROUND; x < one.x - LiveLand.AROUND + one.live.wide * 2; x += 3) {
               int a = high(one, x, z);
               int b = high(whole, x, z);
               assertTrue(a == b || a <= 0 || b <= 0, "height at " + x + ", " + z);
               heights += a > 0 && a == b ? 1 : 0;
            }
         }
      }

      assertTrue(heights > 500, "heights compared: " + heights);
      assertArrayEquals(whole.argb, argb);
      assertArrayEquals(whole.live.pixels, live);
      return whole;
   }

   private static int high(Picture p, int x, int z) {
      int at = x - p.x + LiveLand.AROUND;
      int row = z - p.z - p.live.from;
      return at < 0 || at >= p.live.wide * 2 || row < 0 || row >= p.live.rows() ? -1 : p.live.heights[row * p.live.wide + (at >> 1)] >>> (at & 1) * 16 & 0xFFFF;
   }

   @Test
   void tilesSideBySideAndAboveEachOtherAreOnePicture() {
      for (int pixels = 1; pixels <= 4; pixels *= 2) {
         for (Style style : List.of(GAME, GOLDEN)) {
            Picture p = fits(varied(), -1, 1, 48, 3, pixels, style);
            assertTrue(Arrays.stream(p.argb).filter(c -> c != 0).count() > p.argb.length * 0.9, "land is drawn");
         }
      }
   }

   @Test
   void aTowerHigherThanATile() {
      Chunk[] world = read((x, y, z) -> y <= 63 || x >= 128 && x < 132 && z >= 128 && z < 132 && y <= 123 ? y == 63 ? 2 : 1 : 0, true);
      Picture p = fits(world, -2, 1, 32, 4, 2, GAME);
      for (int y = 64; y <= 123; y++) {
         assertArrayEquals(new int[]{130, 131}, at(p, -64, 32, 128, 2, IsoView.toMap(130.25, y + 0.5, 132.0)), "south side at " + y);
         assertArrayEquals(new int[]{131, 130}, at(p, -64, 32, 128, 2, IsoView.toMap(132.0, y + 0.5, 130.25)), "east side at " + y);
      }

      assertArrayEquals(new int[]{130, 130}, at(p, -64, 32, 128, 2, IsoView.toMap(130.5, 124.0, 130.5)));
      int foot = (int)Math.floor(IsoView.toMap(130.0, 64.0, 132.0)[1] / 32.0);
      int top = (int)Math.floor(IsoView.toMap(130.0, 124.0, 132.0)[1] / 32.0);
      assertTrue(foot - top >= 2, "over three tiles: " + top + " to " + foot);
   }

   @Test
   void whatATileNeeds() {
      Random r = new Random(7);
      int far = 0;
      for (int k = 0; k < 200000; k++) {
         double x = r.nextDouble() * 6000 - 3000;
         double y = Land.LOWEST + r.nextDouble() * (Land.HIGHEST - Land.LOWEST);
         double z = r.nextDouble() * 6000 - 3000;
         double[] map = IsoView.toMap(x, y, z);
         int u = IsoView.tile(map[0]) * IsoView.SIDE;
         int v = IsoView.tile(map[1]) * IsoView.SIDE;
         int cx = (int)Math.floor(x) >> 4;
         int cz = (int)Math.floor(z) >> 4;
         for (int i = 0; i < 9; i++) {
            assertTrue(IsoView.needs(u, v, IsoView.SIDE, cx + (i % 3 - 1) * 4, cz + (i / 3 - 1) * 4), x + ", " + y + ", " + z);
         }

         long[] chunks = IsoView.chunks(u, v, IsoView.SIDE, cx >> 5, cz >> 5);
         int at = (cz & 31) * 32 + (cx & 31);
         assertTrue((chunks[at >> 6] >> (at & 63) & 1L) != 0L);
         far += IsoView.tile(IsoView.toMap(x, 63, z)[1]) * IsoView.SIDE != v ? 1 : 0;
      }

      assertTrue(far > 10000, "seen in another tile than their place at sea level: " + far);
   }

   @Test
   void landAsHighAsCanBe() {
      Chunk[] world = new Chunk[CHUNKS * CHUNKS];
      for (int i = 0; i < world.length; i++) {
         Surface s = new Surface(16);
         for (int k = 0; k < 256; k++) {
            s.top[k] = Surface.top(PainterTest.COLOURS.look("minecraft:stone"));
            s.height[k] = (short)(i == 12 * CHUNKS + 12 && k % 16 < 4 && k / 16 < 4 ? Land.HIGHEST - 1 : 62);
         }

         world[i] = new Chunk(s, null);
      }

      Picture p = fits(world, -1, -2, 128, 4, 1, GAME);
      assertArrayEquals(new int[]{194, 194}, at(p, -128, -256, 512, 1, IsoView.toMap(194.5, Land.HIGHEST, 194.25)));
   }

   private static int[] at(Picture p, int u, int v, int side, int pixels, double[] map) {
      int x = (int)Math.floor((map[0] - u) * pixels);
      int y = (int)Math.floor((map[1] - v) * pixels);
      return IsoView.column(u + (x + 0.5) / pixels, v + (y + 0.5) / pixels, p.live.pixels[y * side * pixels + x]);
   }

   private static boolean solid(int id) {
      return id != 0 && id != 9 && id != 20 && id != 31 && id != 79;
   }

   @Test
   void everyPixelSaysWhatIsSeenThere() {
      PainterTest.World w = (x, y, z) -> PainterTest.varied(x, y, z) == 89 ? 20 : PainterTest.varied(x, y, z);
      int u = -64;
      int v = 64;
      int side = 128;
      int pixels = 2;
      Picture p = paint(read(w, true), u, v, side, pixels, GAME);
      int wrong = 0;
      int[] faces = new int[4];
      String first = "";
      for (int i = 0; i < p.argb.length; i++) {
         double mu = u + (i % (side * pixels) + 0.5) / pixels;
         double mv = v + (i / (side * pixels) + 0.5) / pixels;
         int[] want = look(w, mu, mv);
         int pixel = p.live.pixels[i];
         boolean wet = (pixel >> 16 & 255) != 0;
         int[] column = IsoView.column(mu, mv, pixel);
         boolean right;
         if (want[3] == 3 || wet) {
            right = wet && want[3] == 3;
         } else {
            int face = LiveLand.eastSide(pixel) ? 2 : LiveLand.side(pixel) ? 1 : 0;
            double[] at = IsoView.toWorld(mu, mv, pixel);
            right = at != null && face == want[3] && column[0] == want[0] && column[1] == want[2]
               && (face == 0 ? at[1] == want[1] + 1 : Math.abs(at[1] - want[1] - 0.5) < 0.501);
         }

         faces[want[3]]++;
         if (!right && wrong++ == 0) {
            first = mu + ", " + mv + ": " + Arrays.toString(want) + ", not " + Arrays.toString(column) + " " + Integer.toHexString(pixel);
         }
      }

      assertEquals(0, wrong, first);
      assertTrue(faces[0] > 10000 && faces[1] > 5000 && faces[2] > 5000 && faces[3] > 2000, Arrays.toString(faces));
   }

   private static int[] look(PainterTest.World w, double u, double v) {
      double sum = 2.0 * (v + (128 - 63) * IsoView.RISE);
      int x = (int)Math.floor((sum + u) / 2.0);
      int z = (int)Math.floor((sum - u) / 2.0);
      int y = 127;
      int face = 0;
      while (true) {
         int id = w.at(x, y, z);
         if (solid(id) || id == 9) {
            return new int[]{x, y, z, id == 9 ? 3 : face};
         }

         double nx = 2.0 * x - u;
         double nz = 2.0 * z + u;
         double ny = 2.0 * (v + (y - 63) * IsoView.RISE);
         if (ny >= nx && ny >= nz) {
            y--;
            face = 0;
         } else if (nx >= nz) {
            x--;
            face = 2;
         } else {
            z--;
            face = 1;
         }
      }
   }

   @Test
   void fromAPixelToTheWorldAndBack() {
      Random r = new Random(48);
      Picture p = paint(varied(), -64, 64, 128, 2, GAME);
      int sides = 0;
      for (int k = 0; k < 1000; k++) {
         int x = r.nextInt(256);
         int y = r.nextInt(256);
         double u = -64 + (x + 0.5) / 2;
         double v = 64 + (y + 0.5) / 2;
         int pixel = p.live.pixels[y * 256 + x];
         double[] at = IsoView.toWorld(u, v, pixel);
         double[] back = IsoView.toMap(at[0], at[1], at[2]);
         assertEquals(x + 0.5, (back[0] + 64) * 2, 0.5);
         assertEquals(y + 0.5, (back[1] - 64) * 2, 0.5);
         sides += LiveLand.side(pixel) ? 1 : 0;
         double wx = r.nextDouble() * 60000 - 30000;
         double wy = r.nextDouble() * 384 - 64;
         double wz = r.nextDouble() * 60000 - 30000;
         double[] map = IsoView.toMap(wx, wy, wz);
         double[] there = IsoView.toWorld(map[0], map[1], wy);
         assertEquals(wx, there[0], 1e-6);
         assertEquals(wz, there[1], 1e-6);
      }

      assertTrue(sides > 100, "sides among them: " + sides);
      assertNull(IsoView.toWorld(0.0, 0.0, 0));
      assertNull(IsoView.column(0.0, 0.0, 0));
   }

   private static int hidden(int x, int y, int z) {
      return y <= 60 ? 1 : y <= 80 && x >= 100 && x < 120 ? z == 110 ? y < 80 ? 5 : 1 : z > 110 && z < 120 ? 1 : 0 : 0;
   }

   @Test
   void eastSidesAreReadOnlyWhenAskedFor() {
      ChunkDecoder d = new ChunkDecoder(PainterTest.COLOURS);
      d.withSides = true;
      Map<String, Object> root = PainterTest.chunk(IsoPainterTest::hidden, 7, 6);
      d.decode(root, ChunkDecoder.facts(root));
      assertNull(d.openWest);
      int planks = Surface.top(PainterTest.COLOURS.look("minecraft:oak_planks"));
      Chunk[] plain = read(IsoPainterTest::hidden, false);
      Chunk[] corner = read(IsoPainterTest::hidden, true);
      int chunk = 6 * CHUNKS + 7;
      assertFalse(Arrays.stream(plain[chunk].sides().palette).anyMatch(c -> c == planks));
      assertTrue(Arrays.stream(corner[chunk].sides().palette).anyMatch(c -> c == planks));
      double[] map = IsoView.toMap(120.0, 70.5, 110.5);
      Picture p = paint(corner, -32, 64, 64, 2, GAME);
      int x = (int)Math.floor((map[0] + 32) * 2);
      int y = (int)Math.floor((map[1] - 64) * 2);
      assertEquals(LiveLand.EAST_WALL, p.live.pixels[y * 128 + x] >> 24 & LiveLand.EAST_WALL);
      assertEquals(0xFFA2834F, p.argb[y * 128 + x]);
      assertArrayEquals(new int[]{119, 110}, at(p, -32, 64, 64, 2, map));
   }

   @Test
   void smallerPicturesKeepWhichSideItIs() {
      int top = LiveLand.land(1000, 0);
      int south = LiveLand.land(990, LiveLand.WALL);
      int east = LiveLand.land(990, LiveLand.EAST_WALL);
      int[][] four = {{east, east, east, top}, {south, south, south, east}, {top, top, east, east}, {top, top, top, south}};
      int[] kinds = {LiveLand.EAST_WALL, LiveLand.WALL, 0, 0};
      for (int k = 0; k < four.length; k++) {
         LiveLand l = new LiveLand(four[k], new int[0], 4, 0, new int[0], new int[0], new int[0]);
         assertEquals(kinds[k], l.half(new int[]{-1, -1, -1, -1}, 2, new int[1]).pixels[0] >> 24 & LiveLand.EAST_WALL, "of " + k);
      }
   }

   @Test
   void onlyForLiveLight() {
      assertThrows(IllegalArgumentException.class, () -> paint(varied(), 0, 64, 32, 1, Style.shipped("golden")));
      assertThrows(IllegalArgumentException.class, () -> paint(varied(), 0, 64, 32, 1, Style.shipped("soft").ownBare()));
   }

   @TempDir
   Path dir;

   private WorldLayout.RegionInfo[] world() throws Exception {
      WorldLayout.RegionInfo[] out = new WorldLayout.RegionInfo[4];
      for (int r = 0; r < 4; r++) {
         Map<Integer, byte[]> chunks = new HashMap<>();
         for (int i = 0; i < 1024; i++) {
            int cx = (r & 1) * 32 + (i & 31);
            int cz = (r >> 1) * 32 + (i >> 5);
            if (cx >= 24 && cx < 40 && cz >= 24 && cz < 40) {
               chunks.put(i, ClipArchive.deflate(Nbt.write(PainterTest.chunk(PainterTest::varied, cx, cz))));
            }
         }

         RegionWriter.write(this.dir.resolve(RegionFile.name(r & 1, r >> 1)), chunks, 1);
         out[r] = this.info(r & 1, r >> 1);
      }

      return out;
   }

   private WorldLayout.RegionInfo info(int rx, int rz) throws Exception {
      Path f = this.dir.resolve(RegionFile.name(rx, rz));
      return new WorldLayout.RegionInfo(rx, rz, f, Files.size(f), Files.getLastModifiedTime(f).toMillis(), false);
   }

   private static LandPictures.IsoPicture tile(SavedLand files, WorldLayout.RegionInfo[] regions, int tu, int tv) {
      return new LandPictures(PainterTest.COLOURS).iso((around, land) -> {
         for (WorldLayout.RegionInfo r : regions) {
            long[] wanted = IsoView.chunks(tu * 512, tv * 512, 512, r.rx(), r.rz());
            if (wanted != null) {
               files.beside(r, Integer.MIN_VALUE, 0, wanted, land, () -> false);
            }
         }

         return true;
      }, tu, tv, 1, GAME, TileRenderer.SHADE_MEDIUM | TileRenderer.PLANTS);
   }

   @Test
   void tilesOfAWorldFit() throws Exception {
      WorldLayout.RegionInfo[] regions = this.world();
      int[] argb = new int[1024 * 1024];
      int[] live = new int[argb.length];
      SavedLand files = SavedLand.corner(PainterTest.COLOURS);
      for (int k = 0; k < 4; k++) {
         LandPictures.IsoPicture p = tile(SavedLand.corner(PainterTest.COLOURS), regions, k % 2 - 1, k / 2);
         LandPictures.IsoPicture again = tile(files, regions, k % 2 - 1, k / 2);
         assertArrayEquals(p.argb(), again.argb());
         assertEquals(p.live(), again.live());
         assertEquals(p.x(), again.x());
         assertEquals(p.z(), again.z());
         for (int row = 0; row < 512; row++) {
            System.arraycopy(p.argb(), row * 512, argb, (k / 2 * 512 + row) * 1024 + k % 2 * 512, 512);
            System.arraycopy(p.live().pixels, row * 512, live, (k / 2 * 512 + row) * 1024 + k % 2 * 512, 512);
         }
      }

      Land land = new Land();
      land.start(IsoView.around(-512, 0, 1024));
      for (WorldLayout.RegionInfo r : regions) {
         files.region(r, () -> false).put(land, r.rx() * 512, r.rz() * 512);
      }

      int[] whole = new int[argb.length];
      IsoPainter p = new IsoPainter();
      p.paint(land, -512, 0, 1024, 1, GAME, TileRenderer.options(TileRenderer.SHADE_MEDIUM | TileRenderer.PLANTS, 1, PainterTest.COLOURS), whole);
      assertTrue(Arrays.stream(whole).filter(c -> c != 0).count() > 50000);
      assertArrayEquals(whole, argb);
      assertArrayEquals(p.live.pixels, live);
   }

   private void save(PainterTest.World w, int cx, int cz) throws Exception {
      byte[] chunk = ClipArchive.deflate(Nbt.write(PainterTest.chunk(w, cx, cz)));
      int index = (cz & 31) * 32 + (cx & 31);
      try (RandomAccessFile f = new RandomAccessFile(this.dir.resolve(RegionFile.name(cx >> 5, cz >> 5)).toFile(), "rw")) {
         int at = (int)(f.length() / 4096L);
         int sectors = (chunk.length + 5 + 4095) / 4096;
         f.setLength((at + sectors) * 4096L);
         f.seek(at * 4096L);
         f.writeInt(chunk.length + 1);
         f.writeByte(2);
         f.write(chunk);
         f.seek(index * 4L);
         f.writeInt(at << 8 | sectors);
         f.seek(4096L + index * 4L);
         f.writeInt(2);
      }
   }

   @Test
   void aChunkDugAwayShowsTheOneToTheWest() throws Exception {
      WorldLayout.RegionInfo[] regions = this.world();
      SavedLand files = SavedLand.corner(PainterTest.COLOURS);
      files.region(regions[0], () -> false);
      long before = files.chunksRead.get();
      this.save((x, y, z) -> y < 30 ? 1 : 0, 28, 28);
      SavedLand.Region had = files.region(this.info(0, 0), () -> false);
      SavedLand.Region now = SavedLand.corner(PainterTest.COLOURS).region(this.info(0, 0), () -> false);
      for (int i = 0; i < 1024; i++) {
         Sides.Chunk b = now.sides.chunk(i & 31, i >> 5);
         if (b != null) {
            SouthEdgesTest.same(b, had.sides.chunk(i & 31, i >> 5));
         }
      }

      long read = files.chunksRead.get() - before;
      assertTrue(read >= 3 && read < 30, "it, and those north and west of it whose sides show: " + read);
   }

   @Test
   void liveChunksHaveTheSidesOfTheSavedOnes() {
      PainterTest.World w = (x, y, z) -> PainterTest.varied(x, y, z) == 31 ? 0 : PainterTest.varied(x, y, z);
      Chunk[] saved = read(w, true);
      SouthEdges edges = SouthEdges.corner();
      edges.use("minecraft:overworld");
      ChunkDecoder reader = new ChunkDecoder(null);
      assertFalse(SouthEdgesTest.live(edges, reader, w, 3, 3).south());
      boolean north = false;
      boolean west = false;
      for (int i = CHUNKS * CHUNKS - 1; i > 3 * CHUNKS + 3; i--) {
         SouthEdges.Result r = SouthEdgesTest.live(edges, reader, w, i % CHUNKS, i / CHUNKS);
         west |= i == 3 * CHUNKS + 4 && r.westAgain();
         north |= i == 4 * CHUNKS + 3 && r.northAgain();
      }

      assertTrue(west && north);
      SouthEdges.Result r = SouthEdgesTest.live(edges, reader, w, 3, 3);
      assertTrue(r.south());
      SouthEdgesTest.same(saved[3 * CHUNKS + 3].sides(), r.sides());
   }
}
