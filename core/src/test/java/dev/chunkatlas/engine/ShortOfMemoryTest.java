package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShortOfMemoryTest {
   private static final String DIM = "minecraft:overworld";
   @TempDir
   Path dir;

   private Path world(int regions) throws Exception {
      Path world = this.dir.resolve("world");
      Files.createDirectories(world.resolve("region"));
      for (int rx = 0; rx < regions; rx++) {
         Map<Integer, byte[]> chunks = new HashMap<>();
         for (int i : new int[]{0, 31, 528, 529, 992, 1023}) {
            chunks.put(i, ClipArchive.deflate(Nbt.write(PainterTest.chunk(PainterTest::varied, rx * 32 + (i & 31), i >> 5))));
         }

         RegionWriter.write(world.resolve("region/r." + rx + ".0.mca"), chunks, 1);
      }

      return world;
   }

   private static final class Colours implements BlockColours {
      volatile boolean out;
      final AtomicInteger failed = new AtomicInteger();

      @Override
      public int colour(String name) {
         return PainterTest.COLOURS.colour(name);
      }

      @Override
      public String id() {
         return "short";
      }

      @Override
      public long look(String name) {
         if (this.out) {
            this.failed.incrementAndGet();
            throw new OutOfMemoryError("not really");
         }

         return PainterTest.COLOURS.look(name);
      }
   }

   private static long workers() {
      return Thread.getAllStackTraces().keySet().stream().filter(t -> t.getName().startsWith("World map ")).count();
   }

   @Test
   void everyRegionIsDrawnOnceThereIsMemoryAgain() throws Exception {
      Path world = this.world(12);
      Colours colours = new Colours();
      WorldMap m = WorldMap.open(world, this.dir.resolve("home"), colours);
      m.paint(Style.classic().flat());
      WorldMap.Index index = m.index(DIM);
      colours.out = true;
      List<Long> all = new ArrayList<>(index.regions().keySet());
      long others = workers();
      m.request(index, 0, all);
      long working = workers() - others;
      Thread.sleep(700L);
      assertTrue(colours.failed.get() > 0);
      m.request(index, 0, all);
      Thread.sleep(300L);
      assertTrue(colours.failed.get() < 40, colours.failed + " tries in a second");
      assertNull(m.poll(), "nothing is shown for a region that memory ran out on");
      assertEquals(12, m.busy());
      colours.out = false;
      Map<Long, Tile> got = new HashMap<>();
      long end = System.nanoTime() + 30_000_000_000L;
      while (got.size() < 12 && System.nanoTime() < end) {
         Tile t = m.poll();
         if (t == null) {
            Thread.sleep(5L);
         } else {
            got.put(WorldLayout.key(t.rx, t.rz), t);
            assertEquals(RegionFacts.FULL, t.facts.state[0]);
         }
      }

      assertEquals(12, got.size());
      assertEquals(working, workers() - others);
      m.close();
   }

   private static void settle(WorldMap m, int busy) throws Exception {
      long end = System.nanoTime() + 20_000_000_000L;
      while (m.busy() != busy && System.nanoTime() < end) {
         Thread.sleep(5L);
      }
   }

   @Test
   void picturesNobodyTakesAreFew() throws Exception {
      WorldMap m = WorldMap.open(this.world(30), null, PainterTest.COLOURS);
      m.paint(Style.classic().flat());
      m.land.limit = 6L << 20;
      WorldMap.Index index = m.index(DIM);
      List<Long> all = new ArrayList<>(index.regions().keySet());
      m.request(index, 0, all);
      Thread.sleep(3000L);
      int left = m.busy();
      assertTrue(left >= 30 - 3 - WorldMap.workers(), left + " still to draw");
      assertTrue(m.land.waiting > 0L);
      int got = 0;
      long end = System.nanoTime() + 30_000_000_000L;
      while (got < 30 && System.nanoTime() < end) {
         if (m.poll() == null) {
            Thread.sleep(2L);
         } else {
            got++;
         }
      }

      assertEquals(30, got);
      assertEquals(0L, m.land.waiting);
      m.close();
   }

   @Test
   void picturesLetGoAreDrawnAgainWhenAskedFor() throws Exception {
      WorldMap m = WorldMap.open(this.world(4), null, PainterTest.COLOURS);
      m.paint(Style.classic().flat());
      WorldMap.Index index = m.index(DIM);
      List<Long> all = new ArrayList<>(index.regions().keySet());
      m.request(index, 0, all);
      settle(m, 0);
      m.ranOut();
      assertNull(m.poll());
      assertEquals(0L, m.land.waiting);
      assertEquals(0L, m.landBytes());
      m.request(index, 0, all);
      settle(m, 0);
      for (int i = 0; i < 4; i++) {
         assertEquals(RegionFacts.FULL, m.poll().facts.state[0]);
      }

      m.close();
   }

   @Test
   void aRegionReadForItsNeighbourIsThereForItsOwnTurn() throws Exception {
      WorldMap m = WorldMap.open(this.world(3), null, PainterTest.COLOURS);
      List<WorldLayout.RegionInfo> r = new ArrayList<>(m.index(DIM).regions().values());
      SavedLand land = new SavedLand(PainterTest.COLOURS);
      int[] around = {r.get(0).rx() * 512 - 16, -16, 16, 544};
      Land to = new Land();
      to.start(around);
      land.beside(r.get(0), Integer.MIN_VALUE, 0, around, to, () -> false);
      SavedLand.Region own = land.region(r.get(0), () -> false);
      assertTrue(own.whole);
      assertSame(own, land.region(r.get(0), () -> false));
      m.close();
   }

   @Test
   void readingAgainCountsOnce() throws Exception {
      WorldMap m = WorldMap.open(this.world(3), null, PainterTest.COLOURS);
      List<WorldLayout.RegionInfo> r = new ArrayList<>(m.index(DIM).regions().values());
      SavedLand land = new SavedLand(PainterTest.COLOURS);
      SavedLand.Region one = land.region(r.get(0), () -> false);
      assertEquals(one.bytes, land.bytes());
      land.limit = one.bytes * 5L / 2L;
      long most = 0L;
      for (int i = 0; i < 30; i++) {
         land.region(r.get(i % 3), () -> false);
         most = Math.max(most, land.bytes());
         if (i == 5) {
            most = 0L;
         }
      }

      assertTrue(most <= land.limit, most + " of " + land.limit);
      land.limit = 0L;
      SavedLand.Region last = land.region(r.get(0), () -> false);
      for (int i = 1; i < 7; i++) {
         last = land.region(r.get(i % 3), () -> false);
      }

      assertEquals(last.bytes, land.bytes(), "only the latest");
      land.rest();
      assertEquals(0L, land.bytes());
      m.close();
   }

   @Test
   void packedChunksComeBackTheSame() {
      Random random = new Random(5L);
      assertNull(PackedChunk.of(new Surface(16)));
      for (int different : new int[]{1, 2, 3, 16, 17, 100, 1000}) {
         Surface s = new Surface(16);
         for (int i = 0; i < 256; i++) {
            int v = random.nextInt(different) * 0x9E3779B1;
            s.top[i] = v | Integer.MIN_VALUE;
            s.cover[i] = different == 3 ? 0 : Integer.rotateLeft(v, 7);
            s.height[i] = (short)(v >> 5);
            s.depth[i] = (byte)(v >> 3);
            s.biome[i] = (short)(v >> 9);
            s.light[i] = (byte)(v >> 11);
         }

         PackedChunk packed = PackedChunk.of(s);
         Surface back = new Surface(16);
         Arrays.fill(back.light, (byte)9);
         packed.to(back);
         assertArrayEquals(s.top, back.top);
         assertArrayEquals(s.cover, back.cover);
         assertArrayEquals(s.height, back.height);
         assertArrayEquals(s.depth, back.depth);
         assertArrayEquals(s.biome, back.biome);
         assertArrayEquals(s.light, back.light);
         assertFalse(different <= 3 && packed.bytes() > 256 * 14 / 3, different + ": " + packed.bytes());
      }
   }
}
