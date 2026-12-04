package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TileCacheTest {
   private static final String DIM = "minecraft:overworld";

   @TempDir
   Path home;

   private static int[][] levels(long seed) {
      Random r = new Random(seed);
      int[] base = new int[512 * 512];
      for (int i = 0; i < base.length; i++) {
         base[i] = (i / 37 + i / 512 / 23) % 5 == 0 ? 0 : 0xFF000000 | (r.nextInt(4) * 0x203040 + 0x305020);
      }

      int[][] levels = new int[5][];
      levels[0] = base;
      for (int i = 1; i < 5; i++) {
         levels[i] = Tile.half(levels[i - 1], 512 >> i - 1);
      }

      return levels;
   }

   private static void store(TileCache c, int rx, int rz, long stamp, int[][] levels) {
      assertTrue(c.storePainted(DIM, rx, rz, stamp, stamp + 1L, 7L, "look", levels, new byte[]{1}, new byte[]{2}, new long[]{5L, -6L}));
   }

   private Path file(Path world) {
      return TileCache.root(this.home).resolve(TileCache.worldKey(world) + ".atlas");
   }

   @Test
   void everyLevelComesBackExactlyAfterReopening() {
      Path world = this.home.resolve("world");
      int[][] levels = levels(1);
      TileCache c = new TileCache(this.home, world);
      store(c, 3, -2, 100L, levels);
      c.close();

      TileCache again = new TileCache(this.home, world);
      for (int lv = 0; lv < 5; lv++) {
         TileCache.Painted t = again.loadPainted(DIM, 3, -2, 100L, "look", lv);
         assertNotNull(t, "level " + lv);
         assertTrue(t.current());
         assertArrayEquals(levels[lv], t.argb(), "level " + lv);
         assertArrayEquals(new byte[]{(byte)(lv < 2 ? 1 : 2)}, t.seen(), "level " + lv);
      }

      again.close();
   }

   @Test
   void outOfDateIsSaidAndOtherLookIsRefused() {
      Path world = this.home.resolve("world");
      TileCache c = new TileCache(this.home, world);
      store(c, 0, 0, 100L, levels(2));
      assertFalse(c.loadPainted(DIM, 0, 0, 999L, "look", 0).current(), "land changed");
      assertNull(c.loadPainted(DIM, 0, 0, 100L, "other", 0), "other look");
      assertNull(c.loadPainted(DIM, 0, 0, 100L, "look", -1), "the one of 2 pixels a block is its own");
      assertNull(c.loadPainted("minecraft:the_nether", 0, 0, 100L, "look", 0), "other dimension");
      c.close();
   }

   @Test
   void aRecordCutShortIsDropped() throws Exception {
      Path world = this.home.resolve("world");
      int[][] levels = levels(3);
      TileCache c = new TileCache(this.home, world);
      store(c, 1, 1, 10L, levels);
      c.close();
      Path f = this.file(world);
      long good = Files.size(f);
      try (FileChannel ch = FileChannel.open(f, StandardOpenOption.WRITE, StandardOpenOption.APPEND)) {
         ch.write(ByteBuffer.allocate(12).putInt(5000).putInt(1).putInt(2).flip());
      }

      TileCache again = new TileCache(this.home, world);
      TileCache.Painted t = again.loadPainted(DIM, 1, 1, 10L, "look", 2);
      assertNotNull(t);
      assertArrayEquals(levels[2], t.argb());
      again.close();
      assertEquals(good, Files.size(f), "the broken tail is cut off");
   }

   @Test
   void aFileDoesntGrowWithEachVisit() throws Exception {
      Path world = this.home.resolve("world");
      Random r = new Random(9L);
      int[][] levels = levels(9);
      long most = 0L;
      for (int visit = 0; visit < 80; visit++) {
         for (int i = 0; i < levels[0].length; i++) {
            levels[0][i] = r.nextInt() | 0xFF000000;
         }

         TileCache c = new TileCache(this.home, world);
         store(c, 2, 2, visit, levels);
         assertArrayEquals(levels[0], c.loadPainted(DIM, 2, 2, visit, "look", 0).argb());
         c.close();
         most = Math.max(most, Files.size(this.file(world)));
      }

      assertTrue(most < TileCache.LOOSE * 3L / 2L, most + " bytes");
   }

   @Test
   void compactingKeepsOnlyTheNewest() throws Exception {
      Path world = this.home.resolve("world");
      int[][] first = levels(4);
      int[][] second = levels(5);
      TileCache c = new TileCache(this.home, world);
      store(c, 0, 0, 10L, first);
      store(c, 0, 1, 10L, first);
      store(c, 0, 0, 11L, second);
      long before = Files.size(this.file(world));
      assertNotNull(c.loadPainted(DIM, 0, 0, 11L, "look", 0));
      c.compact();
      assertTrue(Files.size(this.file(world)) < before, "smaller after compacting");
      assertArrayEquals(second[0], c.loadPainted(DIM, 0, 0, 11L, "look", 0).argb());
      assertArrayEquals(first[1], c.loadPainted(DIM, 0, 1, 10L, "look", 1).argb());
      c.close();
      TileCache again = new TileCache(this.home, world);
      assertArrayEquals(second[0], again.loadPainted(DIM, 0, 0, 11L, "look", 0).argb());
      again.close();
   }

   @Test
   void aWorldsFileHasALimitAndTheLongestUnusedGoFirst() throws Exception {
      Path world = this.home.resolve("world");
      TileCache c = new TileCache(this.home, world);
      int[][] levels = levels(3);
      store(c, 0, 0, 1L, levels);
      long one = Files.size(this.file(world));
      c.limit = one * 4L;
      for (int rx = 1; rx < 12; rx++) {
         store(c, rx, 0, 1L, levels(rx + 20L));
         assertNotNull(c.loadPainted(DIM, 0, 0, 1L, "look", 0));
      }

      assertTrue(Files.size(this.file(world)) <= one * 4L, Files.size(this.file(world)) + " of " + one * 4L);
      assertNotNull(c.loadPainted(DIM, 0, 0, 1L, "look", 0), "the one in use stays");
      assertNotNull(c.loadPainted(DIM, 11, 0, 1L, "look", 0), "the newest stays");
      assertNull(c.loadPainted(DIM, 1, 0, 1L, "look", 0), "the longest unused went");
      c.close();
   }

   @Test
   void theFileOfTheWorldOpenIsNeverPruned() throws Exception {
      Path world = this.home.resolve("world");
      TileCache c = new TileCache(this.home, world);
      store(c, 0, 0, 1L, levels(1));
      Path other = TileCache.root(this.home).resolve("other.atlas");
      Files.write(other, new byte[1000]);
      Files.setLastModifiedTime(this.file(world), java.nio.file.attribute.FileTime.fromMillis(1000L));
      TileCache.prune(this.home, 0L);
      assertTrue(Files.exists(this.file(world)), "open");
      assertFalse(Files.exists(other));
      c.close();
      Files.write(other, new byte[1000]);
      TileCache.prune(this.home, 0L);
      assertFalse(Files.exists(this.file(world)), "closed it can go");
   }

   @Test
   void theLongestUnusedGoFirstAlsoAfterManyVisits() throws Exception {
      Path world = this.home.resolve("world");
      TileCache c = new TileCache(this.home, world);
      for (int rx = 0; rx < 6; rx++) {
         store(c, rx, 0, 1L, levels(3));
      }

      c.close();
      long six = Files.size(this.file(world));
      for (int visit = 0; visit < 3; visit++) {
         c = new TileCache(this.home, world);
         assertNotNull(c.loadPainted(DIM, 0, 0, 1L, "look", 0));
         c.close();
      }

      assertEquals(six, Files.size(this.file(world)));
      c = new TileCache(this.home, world);
      c.limit = six;
      store(c, 6, 0, 1L, levels(4));
      assertTrue(Files.size(this.file(world)) <= six);
      assertNull(c.loadPainted(DIM, 1, 0, 1L, "look", 0), "not looked at since it was made");
      assertNotNull(c.loadPainted(DIM, 0, 0, 1L, "look", 0), "looked at on each visit");
      c.close();
      c = new TileCache(this.home, world);
      c.limit = Files.size(this.file(world));
      store(c, 7, 0, 1L, levels(5));
      assertNotNull(c.loadPainted(DIM, 0, 0, 1L, "look", 0), "looked at last");
      c.close();
   }

   @Test
   void theLongestUnusedGoWhenTheFileIsFullWhateverTheyAre() throws Exception {
      Path world = this.home.resolve("world");
      TileCache c = new TileCache(this.home, world);
      assertTrue(c.store(DIM, 0, 0, "air", new byte[]{1, 2, 3}));
      store(c, 0, 0, 1L, levels(3));
      long one = Files.size(this.file(world));
      c.limit = one * 3L;
      for (int rx = 1; rx < 12; rx++) {
         store(c, rx, 0, 1L, levels(rx));
      }

      assertNull(c.loadPainted(DIM, 0, 0, 1L, "look", 0));
      Random r = new Random(1L);
      byte[] big = new byte[(int)one / 2];
      for (int i = 0; i < 20; i++) {
         r.nextBytes(big);
         assertTrue(c.store(DIM, 3, 0, "marks-cave" + i, big));
         assertNotNull(c.load(DIM, 3, 0, "marks-cave0"), "after " + i);
      }

      assertTrue(Files.size(this.file(world)) <= one * 4L, Files.size(this.file(world)) + " of " + one * 3L);
      assertNull(c.load(DIM, 3, 0, "marks-cave1"), "the longest unused went");
      assertNotNull(c.load(DIM, 3, 0, "marks-cave19"), "the newest stays");
      assertNull(c.loadPainted(DIM, 11, 0, 1L, "look", 0), "a picture unused for longer than those");
      assertArrayEquals(new byte[]{1, 2, 3}, c.load(DIM, 0, 0, "air"));
      c.close();
   }

   @Test
   void twoCachesOfAWorldShareItsFile() throws Exception {
      Path world = this.home.resolve("world");
      TileCache[] both = {new TileCache(this.home, world), new TileCache(this.home, world)};
      Throwable[] wrong = new Throwable[2];
      Thread[] threads = new Thread[2];
      for (int who = 0; who < 2; who++) {
         TileCache c = both[who];
         int me = who;
         threads[who] = new Thread(() -> {
            try {
               Random r = new Random(me);
               for (int i = 0; i < 400; i++) {
                  byte[] data = new byte[2000 + r.nextInt(20000)];
                  r.nextBytes(data);
                  assertTrue(c.store(DIM, i % 50, me, "marks", data));
                  byte[] back = both[r.nextInt(2)].load(DIM, i % 50, me, "marks");
                  if (back != null) {
                     assertArrayEquals(data, back, me + " " + i);
                  }

                  if (i % 100 == 99) {
                     c.compact();
                  }
               }
            } catch (Throwable e) {
               wrong[me] = e;
            }
         });
         threads[who].start();
      }

      for (Thread t : threads) {
         t.join();
      }

      assertNull(wrong[0], () -> wrong[0].toString());
      assertNull(wrong[1], () -> wrong[1].toString());
      both[0].close();
      for (int rx = 0; rx < 50; rx++) {
         assertNotNull(both[1].load(DIM, rx, 0, "marks"));
         assertNotNull(both[1].load(DIM, rx, 1, "marks"));
      }

      both[1].close();
   }

   @Test
   void clearingKeepsTheColoursOfTheAir() throws Exception {
      for (boolean open : new boolean[]{true, false}) {
         for (boolean all : new boolean[]{true, false}) {
            Path world = this.home.resolve("world" + open + all);
            Path other = this.home.resolve("other" + open + all);
            for (Path w : new Path[]{world, other}) {
               TileCache c = new TileCache(this.home, w);
               store(c, 0, 0, 1L, levels(3));
               assertTrue(w == other || c.store(DIM, 0, 0, "air", new byte[]{1, 2, 3}));
               c.close();
            }

            if (open) {
               TileCache c = new TileCache(this.home, world);
               c.clear();
               assertNull(c.loadPainted(DIM, 0, 0, 1L, "look", 0));
               assertArrayEquals(new byte[]{1, 2, 3}, c.load(DIM, 0, 0, "air"));
               store(c, 1, 0, 1L, levels(3));
               c.close();
            } else {
               TileCache.deleteFiles(this.home, all ? null : world, null);
               assertTrue(Files.size(this.file(world)) < 1000L);
            }

            TileCache c = new TileCache(this.home, world);
            assertNull(c.loadPainted(DIM, 0, 0, 1L, "look", 0));
            assertArrayEquals(new byte[]{1, 2, 3}, c.load(DIM, 0, 0, "air"));
            c.close();
            assertEquals(open || !all, Files.exists(this.file(other)), "nothing of use in it");
         }
      }
   }

   @Test
   void aWorldOpenTwiceIsOpenUntilBothAreClosed() throws Exception {
      Path world = this.home.resolve("world");
      TileCache first = new TileCache(this.home, world);
      store(first, 0, 0, 1L, levels(1));
      TileCache second = new TileCache(this.home, world);
      assertNotNull(second.loadPainted(DIM, 0, 0, 1L, "look", 0));
      TileCache never = new TileCache(this.home, world);
      Path other = TileCache.root(this.home).resolve("other.atlas");
      Files.write(other, new byte[1000]);
      Files.setLastModifiedTime(this.file(world), java.nio.file.attribute.FileTime.fromMillis(1000L));
      second.close();
      second.close();
      never.close();
      TileCache.prune(this.home, 0L);
      assertTrue(Files.exists(this.file(world)), "the first has it open");
      first.close();
      Files.write(other, new byte[1000]);
      TileCache.prune(this.home, 0L);
      assertFalse(Files.exists(this.file(world)), "closed it can go");
   }
}
