package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PicturesKeptTest {
   private static final String DIM = "minecraft:overworld";
   private static final long[] NOTHING = new long[5];

   @TempDir
   Path dir;
   private Path world;
   private int now = 1;

   @BeforeEach
   void world() throws Exception {
      this.world = this.dir.resolve("world");
      Files.createDirectories(this.world.resolve("region"));
      for (int r = 0; r < 4; r++) {
         Map<Integer, byte[]> chunks = new HashMap<>();
         for (int i = 0; i < 1024; i++) {
            int cx = (r & 1) * 32 + (i & 31);
            int cz = (r >> 1) * 32 + (i >> 5);
            if (cx >= 16 && cx < 48 && cz >= 16 && cz < 48) {
               chunks.put(i, ClipArchive.deflate(Nbt.write(PainterTest.chunk(PainterTest::varied, cx, cz))));
            }
         }

         RegionWriter.write(this.file(r & 1, r >> 1), chunks, 1);
      }
   }

   private Path file(int rx, int rz) {
      return this.world.resolve("region/r." + rx + "." + rz + ".mca");
   }

   private void save(int cx, int cz, PainterTest.World w) throws Exception {
      this.save(cx, cz, ClipArchive.deflate(Nbt.write(PainterTest.chunk(w, cx, cz))));
   }

   private void save(int cx, int cz, byte[] chunk) throws Exception {
      Path path = this.file(cx >> 5, cz >> 5);
      int index = (cz & 31) * 32 + (cx & 31);
      this.now++;
      try (RandomAccessFile f = new RandomAccessFile(path.toFile(), "rw")) {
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
         f.writeInt(this.now);
      }

      Files.setLastModifiedTime(path, FileTime.fromMillis(1_700_000_000_000L + this.now * 1000L));
   }

   private WorldMap open(String home, Style style, BlockColours colours) {
      WorldMap m = WorldMap.open(this.world, this.dir.resolve(home), colours);
      m.style(TileRenderer.SHADE_MEDIUM | TileRenderer.PLANTS);
      m.paint(style);
      return m;
   }

   private static int[][] look(WorldMap m) {
      WorldMap.Index index = m.index(DIM);
      int[][] out = new int[4][];
      for (int i = 0; i < 4; i++) {
         out[i] = m.tileNow(index, WorldLayout.key(i & 1, i >> 1), 0).argb;
      }

      return out;
   }

   private long[] visit(Style style, String what) {
      WorldMap m = this.open("home", style, PainterTest.COLOURS);
      int[][] now = look(m);
      long[] counts = m.counts();
      m.close();
      WorldMap fresh = this.open("fresh" + this.now + what, style, PainterTest.COLOURS);
      int[][] want = look(fresh);
      fresh.close();
      for (int i = 0; i < 4; i++) {
         assertArrayEquals(want[i], now[i], what + ", region " + i);
      }

      return counts;
   }

   private long size() throws Exception {
      this.written();
      long n = 0L;
      try (var files = Files.walk(this.dir.resolve("home"))) {
         for (Path p : (Iterable<Path>)files::iterator) {
            n += Files.isRegularFile(p) ? Files.size(p) : 0L;
         }
      }

      return n;
   }

   private void written() {
      WorldMap m = this.open("home", Style.classic(), PainterTest.COLOURS);
      m.landStamp(m.index(DIM), 0, 0);
      m.close();
   }

   private Path kept() throws Exception {
      try (var files = Files.list(TileCache.root(this.dir.resolve("home")))) {
         return files.filter(p -> p.toString().endsWith(".atlas")).findFirst().orElseThrow();
      }
   }

   @Test
   void onlyWhatChangedIsReadAndPainted() throws Exception {
      for (Style style : List.of(Style.shipped("storybook"), Style.shipped("classic"), Style.classic().flat())) {
         String what = style.get(Style.LEAN) + " " + style.hashCode();
         this.visit(style, what);
         assertArrayEquals(NOTHING, this.visit(style, what + " again"));

         int cx = 40;
         int cz = 41;
         PainterTest.World land = PainterTest::varied;
         this.save(cx, cz, land);
         this.visit(style, what + " first saved");
         this.save(cx, cz, land);
         long[] same = this.visit(style, what + " saved again");
         assertEquals(1L, same[0], "files read");
         assertTrue(same[1] <= 2L, same[1] + " chunks read");
         assertEquals(0L, same[2] + same[3], "painted");

         this.save(cx, cz, (x, y, z) -> (x & 15) > 4 && (x & 15) < 10 && (z & 15) > 4 && (z & 15) < 10 && y < 90 ? 5 : PainterTest.varied(x, y, z));
         long[] house = this.visit(style, what + " house");
         assertTrue(house[0] <= 8L, house[0] + " files read");
         assertTrue(house[1] < 1024L, house[1] + " chunks read");
         assertEquals(0L, house[2], "regions painted whole");
         assertTrue(house[3] > 0L && house[3] <= 512L * 512L / 4L, house[3] + " blocks painted");
         assertArrayEquals(NOTHING, this.visit(style, what + " house again"));
         this.save(cx, cz, land);
      }
   }

   private Path saveBig(int cx, int cz) throws Exception {
      this.save(cx, cz, new byte[0]);
      Path path = this.file(cx >> 5, cz >> 5);
      FileTime time = Files.getLastModifiedTime(path);
      try (RandomAccessFile f = new RandomAccessFile(path.toFile(), "rw")) {
         f.seek(f.length() / 4096L * 4096L - 4096L + 4L);
         f.writeByte(2 | 128);
      }

      Files.setLastModifiedTime(path, time);
      return RegionFile.external(path, cx >> 5, cz >> 5, (cz & 31) * 32 + (cx & 31));
   }

   private static final PainterTest.World HILL = (x, y, z) -> y < 100 ? 1 : 0;

   @Test
   void aPictureWithAChunkThatCouldNotBeReadIsMadeAgainOnceItCan() throws Exception {
      Style style = Style.shipped("storybook");
      byte[] hill = ClipArchive.deflate(Nbt.write(PainterTest.chunk(HILL, 32, 32)));
      for (boolean reopened : new boolean[]{true, false}) {
         String what = reopened ? "reopened" : "open";
         this.visit(style, what);
         Path own = this.saveBig(32, 32);
         WorldMap m = this.open("home", style, PainterTest.COLOURS);
         WorldMap.Index index = m.index(DIM);
         int[][] striped = look(m);
         long painted = m.counts()[2] + m.counts()[3];
         long asked = m.landStamp(index, 0, 0);
         assertEquals(asked, m.tileNow(index, WorldLayout.key(0, 0), 0).land, "not asked for again at once");
         m.land.retryMillis = 0L;
         look(m);
         look(m);
         assertEquals(painted, m.counts()[2] + m.counts()[3], "painted");
         m.land.retryMillis = 10_000L;
         if (reopened) {
            m.close();
            Files.write(own, hill);
            m = this.open("home", style, PainterTest.COLOURS);
         } else {
            Files.write(own, hill);
            m.land.retryMillis = 0L;
            assertNotEquals(asked, m.landStamp(index, 0, 0), "an open map asks again");
            assertNotEquals(asked, m.landStamp(index, 1, 1), "an open map asks again");
         }

         int[][] now = look(m);
         long once = m.counts()[2] + m.counts()[3];
         WorldMap fresh = this.open("fresh" + what, style, PainterTest.COLOURS);
         int[][] want = look(fresh);
         fresh.close();
         assertFalse(java.util.Arrays.equals(striped[3], want[3]));
         for (int i = 0; i < 4; i++) {
            assertArrayEquals(want[i], now[i], what + ", region " + i);
         }

         long stamp = m.landStamp(index, 0, 0);
         look(m);
         assertEquals(stamp, m.landStamp(index, 0, 0));
         assertEquals(once, m.counts()[2] + m.counts()[3], "painted");
         m.close();
         assertArrayEquals(NOTHING, this.visitCounts(style), what + " again");
         this.save(32, 32, PainterTest::varied);
         Files.delete(own);
      }
   }

   @Test
   void aChunkSavedWhileTheMapIsOpenIsPaintedWithThoseRoundIt() throws Exception {
      Style style = Style.shipped("storybook");
      this.save(40, 40, (x, y, z) -> y < 100 ? y / 4 % 2 + 1 : 0);
      this.save(40, 41, (x, y, z) -> y < 100 ? 1 : 0);
      WorldMap m = this.open("home", style, PainterTest.COLOURS);
      look(m);
      for (int deep : new int[]{60, 20, 100}) {
         this.save(40, 41, (x, y, z) -> y < deep ? 1 : 0);
         int[][] now = look(m);
         WorldMap fresh = this.open("fresh" + deep, style, PainterTest.COLOURS);
         assertArrayEquals(look(fresh), now, deep + " deep");
         fresh.close();
      }

      assertTrue(m.counts()[2] <= 4L, m.counts()[2] + " regions painted whole");
      m.close();
   }

   @Test
   void whatLeansOrThrowsItsShadowIntoTheNextRegionIsPaintedThere() throws Exception {
      for (String name : Style.SHIPPED) {
         Style style = Style.shipped(name);
         this.visit(style, name);
         this.save(32, 32, (x, y, z) -> x < 520 && z < 520 && y < 125 ? 5 : PainterTest.varied(x, y, z));
         long[] tower = this.visit(style, name + " tower");
         assertEquals(0L, tower[2], "regions painted whole");
         this.save(32, 32, (x, y, z) -> 0);
         this.visit(style, name + " hole");
         this.save(32, 32, PainterTest::varied);
      }
   }

   private static void make(WorldMap m, int cx, int cz, PainterTest.World w, boolean south) {
      make(m, cx, cz, w, PainterTest::varied, south);
   }

   private static void make(WorldMap m, int cx, int cz, PainterTest.World w, PainterTest.World below, boolean south) {
      ChunkDecoder d = new ChunkDecoder(PainterTest.COLOURS);
      d.night = true;
      d.withSides = true;
      for (int z = cz + 1; z >= cz; z--) {
         Map<String, Object> root = PainterTest.chunk(z == cz ? w : below, cx, z);
         d.openSouth = z == cz && south ? d.openNorth.clone() : null;
         assertTrue(d.decode(root, ChunkDecoder.facts(root)));
      }

      Surface s = new Surface(16);
      short[] height = new short[256];
      byte[] depth = new byte[256];
      for (int i = 0; i < 256; i++) {
         height[i] = (short)d.height[i];
         depth[i] = (byte)d.water[i];
      }

      s.putChunk(0, 0, d.top, d.cover, height, depth, d.biome, d.light);
      m.made(DIM, cx, cz, s, d.sides(), south, Long.MAX_VALUE);
   }

   @Test
   void chunksTheGameMadeAreInThePictureKept() throws Exception {
      Style style = Style.shipped("storybook");
      int cx = 40;
      int cz = 41;
      this.visit(style, "before");
      PainterTest.World hill = (x, y, z) -> y < 100 ? 1 : 0;
      WorldMap m = this.open("home", style, PainterTest.COLOURS);
      make(m, cx, cz, PainterTest::varied, true);
      make(m, cx + 1, cz, PainterTest::varied, false);
      look(m);
      assertEquals(0L, m.counts()[2] + m.counts()[3], "painted");
      make(m, cx, cz, hill, true);
      int[][] made = look(m);
      long[] counts = m.counts();
      assertEquals(0L, counts[2], "regions painted whole");
      assertTrue(counts[3] > 0L);
      m.close();

      this.save(cx, cz, hill);
      WorldMap again = this.open("home", style, PainterTest.COLOURS);
      int[][] saved = look(again);
      counts = again.counts();
      again.close();
      int other = 0;
      for (int i = 0; i < saved[3].length; i++) {
         other += made[3][i] != saved[3][i] ? 1 : 0;
      }

      assertTrue(other <= 64, other + " pixels");
      assertEquals(0L, counts[2], "regions painted whole");
      assertTrue(counts[3] <= 512L * 512L / 4L, counts[3] + " blocks painted");
   }

   private static Tile drawn(WorldMap m) {
      return m.tileNow(m.index(DIM), WorldLayout.key(0, 0), 0);
   }

   @Test
   void chunksTheGameMadeAreSaidToBeDrawnAfterARest() throws Exception {
      Style style = Style.shipped("golden");
      WorldMap m = this.open("home", style, PainterTest.COLOURS);
      make(m, 10, 10, HILL, true);
      Tile first = drawn(m);
      int i = 10 * 32 + 10;
      assertTrue((first.drawn[i >> 6] >> (i & 63) & 1L) != 0L);
      ask(m, 0, false);
      long until = System.currentTimeMillis() + 20_000L;
      long before = m.counts()[4];
      while (m.counts()[4] == before && System.currentTimeMillis() < until) {
         Thread.sleep(50L);
      }

      Thread.sleep(1_000L);
      m.restLand();
      long painted = m.counts()[2] + m.counts()[3];
      Tile again = drawn(m);
      assertArrayEquals(first.argb, again.argb);
      assertArrayEquals(first.drawn, again.drawn);
      assertEquals(painted, m.counts()[2] + m.counts()[3], "painted");
      m.close();
   }

   private static boolean changed(WorldMap m, int cx, int cz, PainterTest.World w, long at) {
      Loaded c = read(cx, cz, w);
      if (!m.changed(DIM, cx, cz, c.s, c.sides, true, at)) {
         return false;
      }

      m.made(DIM, cx, cz, c.s, c.sides, true, at);
      return true;
   }

   private record Loaded(Surface s, Sides.Chunk sides) {
   }

   private static Loaded read(int cx, int cz, PainterTest.World w) {
      ChunkDecoder d = new ChunkDecoder(PainterTest.COLOURS);
      d.night = true;
      d.withSides = true;
      Map<String, Object> south = PainterTest.chunk(PainterTest::varied, cx, cz + 1);
      assertTrue(d.decode(south, ChunkDecoder.facts(south)));
      d.openSouth = d.openNorth.clone();
      Map<String, Object> root = PainterTest.chunk(w, cx, cz);
      assertTrue(d.decode(root, ChunkDecoder.facts(root)));
      Surface s = new Surface(16);
      short[] height = new short[256];
      byte[] depth = new byte[256];
      for (int i = 0; i < 256; i++) {
         height[i] = (short)d.height[i];
         depth[i] = (byte)d.water[i];
      }

      s.putChunk(0, 0, d.top, d.cover, height, depth, d.biome, d.light);
      return new Loaded(s, d.sides());
   }

   @Test
   void whatWasReadBeforeTheMapWasOpenedIsNotShown() throws Exception {
      this.now = (int)(System.currentTimeMillis() / 1000L) - 60;
      for (String name : List.of("golden", "storybook", "classic")) {
         Style style = Style.shipped(name);
         long read = this.now * 1000L;
         this.save(40, 41, HILL);
         WorldMap m = this.open("left" + name, style, PainterTest.COLOURS);
         this.olderIsLeftOut(m, style, name, read);
         long since = System.currentTimeMillis();
         changed(m, 40, 41, PainterTest::varied, since + 1L);
         Thread.sleep(5L);
         m.forgetMade();
         this.olderIsLeftOut(m, style, name + " again", since + 1L);
         m.close();
         this.save(40, 41, PainterTest::varied);
      }
   }

   @Test
   void norOnAServer() throws Exception {
      Path folder = this.dir.resolve("seen").resolve(LiveRegion.folder(DIM));
      Files.createDirectories(folder);
      Files.writeString(this.dir.resolve("seen").resolve(LiveRegion.INFO), "");
      for (int rz = 0; rz < 2; rz++) {
         for (int rx = 0; rx < 2; rx++) {
            LiveRegion r = new LiveRegion(rx, rz);
            for (int i = 0; i < 1024; i++) {
               int cx = rx * 32 + (i & 31);
               int cz = rz * 32 + (i >> 5);
               if (cx >= 30 && cx < 44 && cz >= 30 && cz < 44) {
                  Surface s = read(cx, cz, cx == 40 && cz == 41 ? HILL : PainterTest::varied).s;
                  byte[] depth = new byte[256];
                  System.arraycopy(s.depth, 0, depth, 0, 256);
                  r.put(i & 31, i >> 5, s.height, depth, s.top, s.cover, s.biome, s.light);
               }
            }

            r.write(folder.resolve(LiveRegion.name(rx, rz)));
         }
      }

      this.world = this.dir.resolve("seen");
      for (String name : List.of("golden", "storybook", "classic")) {
         Style style = Style.shipped(name);
         WorldMap m = this.open("left" + name, style, PainterTest.COLOURS);
         assertTrue(m.fromLiveMap());
         this.olderIsLeftOut(m, style, name, System.currentTimeMillis() - 30_000L);
         m.close();
      }
   }

   private void olderIsLeftOut(WorldMap m, Style style, String what, long read) throws Exception {
      changed(m, 40, 41, PainterTest::varied, read);
      WorldMap fresh = this.open("fresh " + what, style, PainterTest.COLOURS);
      int[][] want = look(fresh);
      fresh.close();
      assertArrayEquals(want[3], look(m)[3], what);
   }

   @Test
   void aLoadedChunkReadAgainIsOnlyPaintedWhenItLooksDifferent() throws Exception {
      Style style = Style.shipped("golden");
      WorldMap m = this.open("home", style, PainterTest.COLOURS);
      this.now = (int)(System.currentTimeMillis() / 1000L) + 1;
      int[][] bare = look(m);
      int cx = 40;
      int cz = 41;
      int i = (cz & 31) * 32 + (cx & 31);
      long at = this.now * 1000L;
      assertTrue(changed(m, cx, cz, PainterTest::varied, at));
      look(m);
      assertTrue((m.madeInFile(DIM, 1, 1)[i >> 6] >> (i & 63) & 1L) != 0L, "as the file has it");
      long stamp = m.landStamp(m.index(DIM), 1, 1);
      assertFalse(changed(m, cx, cz, PainterTest::varied, at + 1000L));
      assertEquals(stamp, m.landStamp(m.index(DIM), 1, 1), "nothing is asked for");
      assertTrue(changed(m, cx, cz, HILL, at + 2000L));
      int[][] hill = look(m);
      assertFalse(java.util.Arrays.equals(bare[3], hill[3]));
      assertEquals(0L, m.madeInFile(DIM, 1, 1)[i >> 6] >> (i & 63) & 1L, "the file has the old one");
      this.now += 5;
      this.save(cx, cz, PainterTest::varied);
      this.save(45, 45, PainterTest::varied);
      assertArrayEquals(hill[3], look(m)[3], "still there");
      assertFalse(changed(m, cx, cz, HILL, at + 9000L));
      this.save(cx, cz, HILL);
      look(m);
      assertTrue((m.madeInFile(DIM, 1, 1)[i >> 6] >> (i & 63) & 1L) != 0L, "saved");
      this.now += 100;
      this.save(cx, cz, PainterTest::varied);
      assertArrayEquals(bare[3], look(m)[3]);
      assertTrue(changed(m, cx, cz, HILL, (this.now + 1) * 1000L));
      assertArrayEquals(hill[3], look(m)[3]);
      m.close();
   }

   private static PainterTest.World overhang(int row, int open) {
      return (x, y, z) -> y < 60 || y < 100 && (z & 15) < row || y >= 60 + open && y < 100 && (z & 15) == row ? 1 : 0;
   }

   @Test
   void wallsOfALoadedChunkThatAreOnlySeenFromTheSouthAreDrawn() throws Exception {
      Style style = Style.shipped("storybook");
      PainterTest.World flat = (x, y, z) -> y < 50 ? 1 : 0;
      for (int cz : new int[]{40, 31}) {
         for (int row : new int[]{8, 15}) {
            String what = cz + " " + row;
            this.save(40, cz + 1, flat);
            this.save(40, cz, overhang(row, 0));
            this.visit(style, "before " + what);
            for (boolean south : new boolean[]{true, false}) {
               WorldMap m = this.open("home", style, PainterTest.COLOURS);
               make(m, 40, cz, overhang(row, 20), flat, south);
               int[][] now = look(m);
               long painted = m.counts()[2] + m.counts()[3];
               m.close();
               if (south || row != 15) {
                  assertTrue(painted > 0L, what + ", land south of it known: " + south);
               } else {
                  assertEquals(0L, painted, what);
                  continue;
               }

               if (south) {
                  WorldMap fresh = this.open("fresh walls " + what, style, PainterTest.COLOURS);
                  make(fresh, 40, cz, overhang(row, 20), flat, true);
                  int[][] want = look(fresh);
                  fresh.close();
                  for (int i = 0; i < 4; i++) {
                     assertArrayEquals(want[i], now[i], what + ", region " + i);
                  }
               }

               this.visit(style, "after " + what + south);
            }

            this.save(40, cz + 1, PainterTest::varied);
            this.save(40, cz, PainterTest::varied);
         }
      }
   }

   private static final List<Long> FOUR = List.of(WorldLayout.key(0, 0), WorldLayout.key(1, 0), WorldLayout.key(0, 1), WorldLayout.key(1, 1));

   private static Map<Long, Tile> ask(WorldMap m, int level, boolean motion) throws InterruptedException {
      m.request(m.index(DIM), level, FOUR, motion);
      Map<Long, Tile> out = new HashMap<>();
      long until = System.currentTimeMillis() + 60_000L;
      while ((out.size() < 4 || m.busy() > 0) && System.currentTimeMillis() < until) {
         Tile t = m.poll();
         if (t == null) {
            Thread.sleep(2L);
         } else if (!t.stale) {
            out.put(WorldLayout.key(t.rx, t.rz), t);
         }
      }

      assertEquals(4, out.size());
      return out;
   }

   private void assertAsFresh(WorldMap m, Style style, int level, boolean motion, String what) throws Exception {
      Map<Long, Tile> now = ask(m, level, motion);
      WorldMap fresh = this.open("fresh " + what, style, PainterTest.COLOURS);
      Map<Long, Tile> want = ask(fresh, level, motion);
      fresh.close();
      for (long region : FOUR) {
         Tile a = want.get(region);
         Tile b = now.get(region);
         String of = what + ", region " + FOUR.indexOf(region);
         assertArrayEquals(a.argb, b.argb, of);
         assertArrayEquals(a.seen, b.seen, of);
         assertArrayEquals(a.motion, b.motion, of);
         assertEquals(a.live, b.live, of);
         assertEquals(motion, b.masked, of);
         assertEquals(style.get(Style.LIVE_LIGHT) > 0.0, b.live != null, of);
      }
   }

   @Test
   void allPartsOfAPictureChangeTogetherAcrossTheEdgeOfARegion() throws Exception {
      for (String name : List.of("golden", "storybook")) {
         Style style = Style.shipped(name);
         boolean motion = !name.equals("golden");
         for (int level = -1; level <= 0; level++) {
            String what = name + level;
            WorldMap m = this.open("home", style, PainterTest.COLOURS);
            this.assertAsFresh(m, style, level, motion, what);
            Map<String, PainterTest.World> changes = new java.util.LinkedHashMap<>();
            changes.put("tower", (x, y, z) -> x < 520 && z < 520 && y < 125 ? 5 : PainterTest.varied(x, y, z));
            changes.put("pond", (x, y, z) -> y < 60 ? 1 : y < 64 ? 9 : 0);
            changes.put("hole", (x, y, z) -> 0);
            changes.put("as it was", PainterTest::varied);
            for (boolean reopened : new boolean[]{false, true}) {
               for (Map.Entry<String, PainterTest.World> c : changes.entrySet()) {
                  this.save(32, 32, c.getValue());
                  if (reopened) {
                     m.close();
                     m = this.open("home", style, PainterTest.COLOURS);
                  }

                  long whole = m.counts()[2];
                  this.assertAsFresh(m, style, level, motion, what + reopened + c.getKey());
                  assertEquals(whole, m.counts()[2], what + " " + c.getKey() + ": regions painted whole");
               }
            }

            m.close();
            this.save(32, 32, changes.get("tower"));
            m = this.open("home", style, PainterTest.COLOURS);
            this.assertAsFresh(m, style, 2, false, what + " small");
            m.close();
            m = this.open("home", style, PainterTest.COLOURS);
            assertEquals(0L, m.counts()[2]);
            this.assertAsFresh(m, style, 2, false, what + " small again");
            assertArrayEquals(NOTHING, m.counts());
            m.close();
            this.save(32, 32, PainterTest::varied);
         }
      }
   }

   @Test
   void aTowerInTheNextRegionChangesWhatTheLightOfThisOneIsMadeFrom() throws Exception {
      Style style = Style.shipped("golden");
      WorldMap m = this.open("home", style, PainterTest.COLOURS);
      LiveLand before = ask(m, 0, false).get(FOUR.get(0)).live;
      long[] counts = m.counts();
      this.save(35, 24, (x, y, z) -> x >= 568 && x < 574 && z >= 388 && z < 394 && y < 120 ? 5 : PainterTest.varied(x, y, z));
      this.assertAsFresh(m, style, 0, false, "tower");
      LiveLand after = ask(m, 0, false).get(FOUR.get(0)).live;
      assertFalse(java.util.Arrays.equals(before.heights, after.heights));
      assertArrayEquals(before.pixels, after.pixels);
      assertEquals(counts[2], m.counts()[2], "regions painted whole");
      m.close();
   }

   @Test
   void aChunkSavedBetweenTheLookAndTheReadIsPaintedAgain() throws Exception {
      assertAll(List.of("golden", "storybook", "classic").stream().map(name -> () -> this.savedBetween(name)));
   }

   private void savedBetween(String name) throws Exception {
      Style style = Style.shipped(name);
      this.save(33, 33, PainterTest::varied);
      this.save(34, 33, PainterTest::varied);
      WorldMap m = this.open("between" + name, style, PainterTest.COLOURS);
      look(m);
      m.close();
      this.save(33, 33, (x, y, z) -> y < 70 ? 2 : 0);
      Runnable[] hook = new Runnable[1];
      BlockColours colours = new BlockColours() {
         @Override
         public int colour(String block) {
            return PainterTest.COLOURS.colour(block);
         }

         @Override
         public String id() {
            return PainterTest.COLOURS.id();
         }

         @Override
         public long look(String block) {
            Runnable run = hook[0];
            if (run != null && block.equals("minecraft:dirt")) {
               hook[0] = null;
               run.run();
            }

            return PainterTest.COLOURS.look(block);
         }

         @Override
         public int tint(String biome, int kind) {
            return PainterTest.COLOURS.tint(biome, kind);
         }
      };
      boolean[] saved = new boolean[1];
      m = this.open("between" + name, style, colours);
      hook[0] = () -> {
         try {
            this.save(34, 33, (x, y, z) -> (x & 15) > 3 && (x & 15) < 12 && (z & 15) > 3 && (z & 15) < 12 && y < 120 ? 5 : PainterTest.varied(x, y, z));
            saved[0] = true;
         } catch (Exception e) {
            throw new IllegalStateException(e);
         }
      };
      m.tileNow(m.index(DIM), FOUR.get(3), 0);
      m.close();
      assertTrue(saved[0]);
      this.save(34, 33, PainterTest::varied);
      for (int visit = 0; visit < 2; visit++) {
         m = this.open("between" + name, style, PainterTest.COLOURS);
         this.assertAsFresh(m, style, 0, false, name + " visit " + visit);
         m.close();
      }
   }

   @Test
   void asMuchIsWrittenWithManyThreadsAsWithOne() throws Exception {
      List<String> names = List.of("classic", "storybook", "golden");
      long[][] written = new long[2][names.size()];
      for (int many = 0; many < 2; many++) {
         List<WorldMap> maps = new java.util.ArrayList<>();
         WorldMap.limits(many == 0 ? 1 : 8, 384L << 20);
         try {
            this.save(32, 32, PainterTest::varied);
            for (String name : names) {
               WorldMap m = this.open("idle" + many + name, Style.shipped(name), PainterTest.COLOURS);
               maps.add(m);
               ask(m, -1, false);
            }

            Thread.sleep(6_000L);
            long[] before = maps.stream().mapToLong(m -> m.counts()[4]).toArray();
            this.save(32, 32, (x, y, z) -> y < 80 ? 1 : 0);
            for (WorldMap m : maps) {
               ask(m, -1, false);
            }

            Thread.sleep(9_000L);

            for (int i = 0; i < maps.size(); i++) {
               written[many][i] = maps.get(i).counts()[4] - before[i];
            }
         } finally {
            WorldMap.limits(0, 384L << 20);
            maps.forEach(WorldMap::close);
         }
      }

      assertAll(names.stream().map(name -> () -> {
         int i = names.indexOf(name);
         assertTrue(written[0][i] > 0L, name);
         assertEquals(written[0][i], written[1][i], written[0][i] / 10.0, name + ": bytes with 1 thread and with 8");
      }));
   }

   @Test
   void coloursKnownInTheGameStayGoodAtTheTitle() {
      LookColours[] air = new LookColours[1];
      boolean[] known = new boolean[1];
      BlockColours colours = new BlockColours() {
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
            return air[0];
         }

         @Override
         public boolean airKnown(String dimension) {
            return known[0];
         }
      };
      Style style = Style.shipped("storybook");
      air[0] = air(0xE02010);
      known[0] = true;
      WorldMap game = this.open("home", style, colours);
      int[][] want = look(game);
      game.close();
      for (LookColours guess : new LookColours[]{air(0x20E010), null}) {
         air[0] = guess;
         known[0] = false;
         WorldMap title = this.open("home", style, colours);
         int[][] now = look(title);
         assertArrayEquals(NOTHING, title.counts());
         title.close();
         assertArrayEquals(want[3], now[3]);
      }

      air[0] = air(0x20E010);
      known[0] = true;
      WorldMap other = this.open("home", style, colours);
      int[][] now = look(other);
      other.close();
      assertFalse(java.util.Arrays.equals(want[3], now[3]));
      air[0] = null;
      known[0] = false;
      WorldMap title = this.open("home", style, colours);
      assertArrayEquals(now[3], look(title)[3]);
      assertArrayEquals(NOTHING, title.counts());
      title.close();
   }

   private static LookColours air(int fog) {
      return new LookColours(new LookColours.Dimension(fog, 0xD05020, 0x10E010, LookColours.NONE, LookColours.NONE, 0.0, true, false, -64, 63, CloudSky.HEIGHT), Map.of());
   }

   @Test
   void aBrokenOrOlderFileIsLeftAside() throws Exception {
      Style style = Style.shipped("storybook");
      this.visit(style, "first");
      this.written();
      byte[] whole = Files.readAllBytes(this.kept());
      Random r = new Random(7);
      for (int i = 0; i < 24; i++) {
         byte[] b = whole.clone();
         if (i < 12) {
            b = java.util.Arrays.copyOf(b, i == 0 ? 0 : i == 1 ? 9 : 16 + r.nextInt(b.length - 16));
         } else {
            for (int k = 0; k < 40; k++) {
               b[16 + r.nextInt(i % 2 == 0 ? Math.min(b.length - 16, 4000) : b.length - 16)] = (byte)r.nextInt();
            }
         }

         Files.write(this.kept(), b);
         WorldMap m = this.open("home", style, PainterTest.COLOURS);
         int[][] now = look(m);
         m.close();
         if (i < 12) {
            WorldMap fresh = this.open("fresh", style, PainterTest.COLOURS);
            assertArrayEquals(look(fresh), now, "cut off " + i);
            fresh.close();
         }

         assertArrayEquals(i < 12 ? NOTHING : this.visitCounts(style), this.visitCounts(style), "kept again after " + i);
         assertTrue(this.size() < whole.length * 3L, this.size() + " bytes");
      }

      byte[] older = whole.clone();
      ByteBuffer.wrap(older).putInt(8, ByteBuffer.wrap(whole).getInt(8) - 1);
      Files.write(this.kept(), older);
      assertEquals(4L, this.visitCounts(style)[2], "regions painted");
      assertArrayEquals(NOTHING, this.visitCounts(style));
      assertTrue(this.size() < whole.length * 3L / 2L, this.size() + " bytes");
   }

   private long[] visitCounts(Style style) {
      WorldMap m = this.open("home", style, PainterTest.COLOURS);
      look(m);
      long[] counts = m.counts();
      m.close();
      return counts;
   }

   @Test
   void whatIsKeptDoesntGrowWhenNothingChanged() throws Exception {
      Style style = Style.shipped("storybook");
      this.visitCounts(style);
      long first = this.size();
      for (int i = 0; i < 5; i++) {
         this.visitCounts(style);
      }

      assertEquals(first, this.size());
   }
}
