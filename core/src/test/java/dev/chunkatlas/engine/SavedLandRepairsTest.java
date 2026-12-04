package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SavedLandRepairsTest {
   @TempDir
   Path dir;

   private Path file() {
      return this.dir.resolve("r.0.0.mca");
   }

   private void write(int... at) throws Exception {
      Map<Integer, byte[]> chunks = new HashMap<>();
      for (int i : at) {
         chunks.put(i, ClipArchive.deflate(Nbt.write(PainterTest.chunk(PainterTest::varied, i & 31, i >> 5))));
      }

      RegionWriter.write(this.file(), chunks, 1);
   }

   private WorldLayout.RegionInfo info() throws Exception {
      return new WorldLayout.RegionInfo(0, 0, this.file(), Files.size(this.file()), Files.getLastModifiedTime(this.file()).toMillis(), false);
   }

   @Test
   void aThreadThatWaitedDoesNotTakeLandOfAnOlderFile() throws Exception {
      this.write(0, 1);
      WorldLayout.RegionInfo before = this.info();
      SavedLand land = new SavedLand(PainterTest.COLOURS);
      CountDownLatch started = new CountDownLatch(1);
      CountDownLatch go = new CountDownLatch(1);
      AtomicReference<SavedLand.Region> a = new AtomicReference<>();
      Thread reader = new Thread(() -> a.set(land.region(before, Integer.MIN_VALUE, 0, new long[]{-1L, -1L, -1L, -1L, -1L, -1L, -1L, -1L, -1L, -1L, -1L, -1L, -1L, -1L, -1L, -1L}, () -> {
         started.countDown();
         try {
            go.await();
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
         }

         return false;
      })));
      reader.start();
      started.await();
      this.write(0, 1, 2, 3, 4);
      WorldLayout.RegionInfo after = this.info();
      assertNotEquals(before.size(), after.size());
      AtomicReference<SavedLand.Region> b = new AtomicReference<>();
      Thread waiter = new Thread(() -> b.set(land.region(after, () -> false)));
      waiter.start();
      Thread.sleep(300L);
      go.countDown();
      reader.join(20_000L);
      waiter.join(20_000L);
      assertNotNull(b.get());
      assertEquals(after.size(), b.get().marks.size);
   }

   @Test
   void norWhenTheRegionWasReadAgainMeanwhile() throws Exception {
      this.write(0, 1);
      WorldLayout.RegionInfo before = this.info();
      SavedLand land = new SavedLand(PainterTest.COLOURS);
      long[] all = new long[16];
      java.util.Arrays.fill(all, -1L);
      java.lang.reflect.Field field = SavedLand.class.getDeclaredField("kept");
      field.setAccessible(true);
      Object lock = field.get(land);
      CountDownLatch started = new CountDownLatch(1);
      CountDownLatch go = new CountDownLatch(1);
      AtomicReference<WorldLayout.RegionInfo> after = new AtomicReference<>();
      Thread reader = new Thread(() -> {
         synchronized (lock) {
            land.region(before, Integer.MIN_VALUE, 0, all, () -> {
               started.countDown();
               try {
                  while (go.getCount() > 0L) {
                     lock.wait(5L);
                  }
               } catch (InterruptedException e) {
                  Thread.currentThread().interrupt();
               }

               return false;
            });
            land.region(after.get(), Integer.MIN_VALUE, 0, all, () -> false);
         }
      });
      reader.start();
      started.await();
      this.write(0, 1, 2, 3, 4);
      after.set(this.info());
      assertNotEquals(before.size(), after.get().size());
      AtomicReference<SavedLand.Region> got = new AtomicReference<>();
      Thread waiter = new Thread(() -> got.set(land.region(after.get(), () -> false)));
      waiter.start();
      Thread.sleep(300L);
      go.countDown();
      reader.join(20_000L);
      waiter.join(20_000L);
      assertNotNull(got.get());
      assertEquals(after.get().size(), got.get().marks.size);
   }

   @Test
   void aChunkThatCouldNotBeReadIsTriedAgainOnTheNextLookButNotEachFrame() throws Exception {
      Map<Integer, byte[]> chunks = new HashMap<>();
      chunks.put(0, new byte[]{1, 2, 3, 4, 5, 6, 7, 8});
      chunks.put(1, ClipArchive.deflate(Nbt.write(PainterTest.chunk(PainterTest::varied, 1, 0))));
      RegionWriter.write(this.file(), chunks, 1);
      WorldLayout.RegionInfo r = this.info();
      SavedLand land = new SavedLand(PainterTest.COLOURS);
      SavedLand.Region first = land.region(r, () -> false);
      assertEquals(RegionFacts.UNREADABLE, first.facts.state[0]);
      long read = land.chunksRead.get();
      land.region(r, () -> false);
      assertEquals(read, land.chunksRead.get(), "not read again at once");
      land.retryMillis = 0L;
      land.region(r, () -> false);
      assertEquals(read + 1L, land.chunksRead.get(), "only the one that failed");
   }

   @Test
   void aCaveAndASliceAtOneHeightAreKeptApart() throws Exception {
      this.write(0);
      WorldLayout.RegionInfo r = this.info();
      List<Integer> asked = new ArrayList<>();
      SavedLand land = new SavedLand(PainterTest.COLOURS, (info, cave) -> {
         asked.add(cave);
         return null;
      });
      land.region(r, 12, CaveRule.roof("minecraft:overworld", false), () -> false);
      land.rest();
      land.region(r, 12, CaveRule.roof("minecraft:overworld", true), () -> false);
      assertEquals(2, asked.size());
      assertNotEquals(asked.get(0), asked.get(1));
   }
}
