package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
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

class MotionTest {
   private static final String DIM = "minecraft:overworld";
   private static final List<Long> FOUR = List.of(WorldLayout.key(0, 0), WorldLayout.key(1, 0), WorldLayout.key(0, 1), WorldLayout.key(1, 1));

   @TempDir
   Path dir;

   private static int land(int x, int y, int z) {
      int id = PainterTest.varied(x, y, z);
      return id == 9 && x < 512 && z < 512 ? 1 : id;
   }

   private Path world() throws Exception {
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
               chunks.put(i, ClipArchive.deflate(Nbt.write(PainterTest.chunk(MotionTest::land, cx, cz))));
            }
         }

         RegionWriter.write(world.resolve("region/r." + rx + "." + rz + ".mca"), chunks, 1);
      }

      return world;
   }

   private WorldMap open(Path world, Style style) {
      WorldMap m = WorldMap.open(world, this.dir.resolve("home"), PainterTest.COLOURS);
      m.style(TileRenderer.SHADE_MEDIUM | TileRenderer.PLANTS);
      m.paint(style);
      return m;
   }

   private static Map<Long, Tile> ask(WorldMap m, int level, boolean motion) throws InterruptedException {
      m.request(m.index(DIM), level, FOUR, motion);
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

   private static int[] joined(Map<Long, Tile> tiles, boolean motion) {
      int n = tiles.get(FOUR.get(3)).size;
      int[] out = new int[n * n * 4];
      for (int k = 0; k < 4; k++) {
         Tile t = tiles.get(FOUR.get(k));
         int[] from = motion ? t.motion : t.argb;
         for (int z = 0; z < n && from != null; z++) {
            System.arraycopy(from, z * n, out, ((k >> 1) * n + z) * n * 2 + (k & 1) * n, n);
         }
      }

      return out;
   }

   @Test
   void masksOfRegionsJoinMadeAndKept() throws Exception {
      Path world = this.world();
      for (Style style : new Style[]{Style.shipped("trailer"), Style.shipped("storybook").flat(), Style.classic().with(Style.MOTION_WATER, 1.0)}) {
         for (int level = -1; level <= 0; level++) {
            WorldMap m = this.open(world, style);
            WorldMap.Index index = m.index(DIM);
            SavedLand files = new SavedLand(PainterTest.COLOURS);
            LandPictures.Picture whole = new LandPictures(PainterTest.COLOURS).paint((around, land) -> {
               for (WorldLayout.RegionInfo r : index.regions().values()) {
                  files.region(r, () -> false).put(land, r.rx() * 512, r.rz() * 512);
               }

               return true;
            }, 0, 0, 1024, level < 0 ? 2 : 1, style, m.style(), null, true);
            Map<Long, Tile> made = ask(m, level, true);
            m.close();
            assertArrayEquals(whole.argb(), joined(made, false));
            assertArrayEquals(whole.motion(), joined(made, true));
            WorldMap again = this.open(world, style);
            Map<Long, Tile> kept = ask(again, level, true);
            assertArrayEquals(new long[5], again.counts(), "nothing was read again");
            again.close();
            assertArrayEquals(whole.motion(), joined(kept, true));
            assertTrue(kept.get(FOUR.get(0)).masked && made.get(FOUR.get(0)).masked);
            assertNull(made.get(FOUR.get(0)).motion, "no water, no mask");
            assertNull(kept.get(FOUR.get(0)).motion, "no water, no mask");
         }
      }
   }

   @Test
   void aPictureKeptWithoutItsMaskGetsOne() throws Exception {
      Path world = this.world();
      WorldMap m = this.open(world, Style.shipped("trailer").with(Style.MOTION_WATER, 0.0));
      Map<Long, Tile> still = ask(m, -1, false);
      m.close();
      for (Tile t : still.values()) {
         assertNull(t.motion);
      }

      WorldMap same = this.open(world, Style.shipped("trailer").with(Style.MOTION_WATER, 2.0).with(Style.MOTION_WATER_SPEED, 0.5));
      assertArrayEquals(joined(still, false), joined(ask(same, -1, false), false));
      assertArrayEquals(new long[5], same.counts(), "nothing was read again");
      Map<Long, Tile> moving = ask(same, -1, true);
      assertArrayEquals(joined(still, false), joined(moving, false));
      assertNotNull(moving.get(FOUR.get(3)).motion);
      same.close();
   }

   @Test
   void onlyClosePicturesOfTheLandHaveMasks() throws Exception {
      WorldMap m = this.open(this.world(), Style.shipped("trailer"));
      for (Tile t : ask(m, 1, true).values()) {
         assertTrue(!t.masked && t.motion == null);
      }

      m.style(m.style() | TileRenderer.BIOMES);
      for (Tile t : ask(m, 0, true).values()) {
         assertTrue(!t.masked && t.motion == null);
      }

      m.close();
   }

   @Test
   void stepsGoRound() {
      for (double speed : new double[]{0.5, 1.0, 3.0}) {
         long one = (long)(1.0E9 / 8.0 / speed);
         List<Integer> seen = new ArrayList<>();
         for (int k = 0; k < 600; k++) {
            seen.add(Motion.step(one * k + one / 2L, speed));
         }

         for (int k = 1; k < 600; k++) {
            assertEquals((seen.get(k - 1) + 1) % Motion.STEPS, seen.get(k), "at " + k);
         }
      }

      assertEquals(Motion.step(5L, 0.0), Motion.step(1L << 50, 0.0));
   }
}
