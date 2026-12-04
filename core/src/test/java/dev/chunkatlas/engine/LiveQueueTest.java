package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LiveQueueTest {
   private static final String DIM = "minecraft:overworld";

   private record Chunk(int cx, int cz) {
   }

   private static int towers(int x, int y, int z) {
      if (y <= 60) {
         return 1;
      }

      int low = 80 + Math.floorMod((x >> 4) * 3 + (z >> 4) * 5, 11);
      return (z & 15) == 15 && (x & 3) == 1 && y >= low && y <= low + 8 ? 1 : 0;
   }

   private static final class Land implements LiveQueue.Game<Chunk> {
      final SouthEdges edges = new SouthEdges();
      final ChunkDecoder reader = new ChunkDecoder(null);
      final Map<Chunk, Chunk> loaded = new HashMap<>();
      final Map<Chunk, Chunk> letGo = new HashMap<>();
      final Map<Chunk, Sides.Chunk> shown = new HashMap<>();
      final List<Chunk> lost = new ArrayList<>();
      long now = 1_000_000L;
      long cost = 1L;
      int reads;
      Chunk broken;

      Land() {
         this.edges.use(DIM);
      }

      @Override
      public Chunk loaded(int cx, int cz) {
         return this.loaded.get(new Chunk(cx, cz));
      }

      @Override
      public Chunk letGo(int cx, int cz) {
         return this.letGo.get(new Chunk(cx, cz));
      }

      @Override
      public boolean read(Chunk c) {
         this.reads++;
         this.now += this.cost;
         if (c.equals(this.broken)) {
            throw new IllegalStateException("broken");
         }

         SouthEdges.Result r = SouthEdgesTest.live(this.edges, this.reader, LiveQueueTest::towers, c.cx, c.cz);
         this.shown.put(c, r.sides());
         return r.northAgain();
      }

      @Override
      public void lost(int cx, int cz) {
         this.lost.add(new Chunk(cx, cz));
      }

      int wrong() {
         int wrong = 0;
         for (Map.Entry<Chunk, Sides.Chunk> e : this.shown.entrySet()) {
            Chunk c = e.getKey();
            Sides.Chunk want = SouthEdgesTest.saved(LiveQueueTest::towers, c.cx, c.cz, this.shown.containsKey(new Chunk(c.cx, c.cz + 1)));
            Sides.Chunk have = e.getValue();
            wrong += java.util.Arrays.equals(want.count, have.count) && java.util.Arrays.equals(want.runs, have.runs)
               && java.util.Arrays.equals(want.palette, have.palette) ? 0 : 1;
         }

         return wrong;
      }
   }

   private static Chunk put(Map<Chunk, Chunk> into, int cx, int cz) {
      Chunk c = new Chunk(cx, cz);
      into.put(c, c);
      return c;
   }

   @Test
   void aNorthernChunkNoLongerLoadedIsNotAskedForOverAndOver() {
      Land land = new Land();
      LiveQueue<Chunk> queue = new LiveQueue<>(land.edges, false, 4096, 1000L, 0L, () -> land.now);
      Chunk north = put(land.loaded, 0, 0);
      queue.add(0, 0, null, land);
      queue.read(land);
      assertEquals(1, land.reads);

      land.loaded.remove(north);
      put(land.loaded, 0, 1);
      queue.add(0, 1, null, land);
      int refreshes = 0;
      for (int tick = 0; tick < 12_000; tick++) {
         queue.read(land);
         if (tick % 100 == 0 && !land.lost.isEmpty()) {
            land.lost.clear();
            refreshes++;
            for (Chunk c : land.loaded.keySet()) {
               queue.add(c.cx, c.cz, null, land);
            }
         }
      }

      assertEquals(0, refreshes);
      assertEquals(2, land.reads);
   }

   @Test
   void chunksLetGoOfButInMemoryEndAsTheirFilesHaveThem() {
      Land land = new Land();
      LiveQueue<Chunk> queue = new LiveQueue<>(land.edges, true, 4096, 7L, 0L, () -> land.now);
      List<Chunk> all = new ArrayList<>();
      for (int cz = 0; cz < 12; cz++) {
         for (int cx = 0; cx < 4; cx++) {
            all.add(put(land.letGo, cx, cz));
         }
      }

      all.sort(Comparator.comparingInt(c -> (c.cx - 2) * (c.cx - 2) + (c.cz - 6) * (c.cz - 6)));
      List<Chunk> late = all.subList(0, 10);
      late.forEach(land.letGo::remove);
      all.subList(10, all.size()).forEach(c -> queue.addOldest(c.cx, c.cz, c, land));
      drain(queue, land);
      assertEquals(38, land.shown.size());
      for (Chunk c : late) {
         land.letGo.put(c, c);
         queue.add(c.cx, c.cz, c, land);
      }

      drain(queue, land);
      assertEquals(all.size(), land.shown.size());
      assertTrue(land.lost.isEmpty());
      assertEquals(0, land.wrong());
   }

   private static void drain(LiveQueue<Chunk> queue, Land land) {
      for (int i = 0; i < 1000 && !queue.isEmpty(); i++) {
         queue.read(land);
         land.now += LiveQueue.RETRY_NS;
      }

      assertTrue(queue.isEmpty());
   }

   @Test
   void aLongRunStopsWhenItsTimeIsUsedUpAndIsFinishedLater() {
      for (boolean newestFirst : new boolean[]{false, true}) {
         Land land = new Land();
         LiveQueue<Chunk> queue = new LiveQueue<>(land.edges, newestFirst, 4096, 5L, 0L, () -> land.now);
         for (int cz = 0; cz < 33; cz++) {
            put(land.loaded, 0, cz);
         }

         queue.add(0, 0, null, land);
         int windows = 0;
         for (int before = 0; !queue.isEmpty(); before = land.reads) {
            queue.read(land);
            assertTrue(land.reads - before >= 1 && land.reads - before <= 6, land.reads - before + " reads in one go");
            windows++;
         }

         assertEquals(7, windows);
         assertEquals(33, land.reads);
         assertEquals(33, land.shown.size());
         assertEquals(0, land.wrong());
      }
   }

   @Test
   void whatAWindowWentOverIsTakenOffTheNext() {
      Land land = new Land();
      land.cost = 4L;
      LiveQueue<Chunk> queue = new LiveQueue<>(land.edges, false, 4096, 5L, 100L, () -> land.now);
      for (int cx = 0; cx < 20; cx++) {
         put(land.loaded, cx, 0);
         queue.add(cx, 0, null, land);
      }

      int[] want = {2, 1, 1, 1, 2};
      for (int n : want) {
         int before = land.reads;
         queue.read(land);
         queue.read(land);
         assertEquals(n, land.reads - before);
         land.now += 100L;
      }

      land.cost = 1000L;
      queue.read(land);
      land.cost = 1L;
      int before = land.reads;
      land.now += 100L;
      queue.read(land);
      assertEquals(before, land.reads);
      land.now += 100L;
      queue.read(land);
      assertEquals(before + 5, land.reads);
   }

   @Test
   void aChunkWaitsOnceAndTheOldestGoesWhenThereAreTooMany() {
      Land land = new Land();
      LiveQueue<Chunk> queue = new LiveQueue<>(land.edges, true, 2, 5L, 0L, () -> land.now);
      Chunk a = new Chunk(0, 0);
      queue.add(0, 0, a, land);
      queue.add(5, 0, null, land);
      queue.add(0, 0, a, land);
      assertEquals(2, queue.size());
      queue.add(9, 0, null, land);
      assertEquals(List.of(new Chunk(5, 0)), land.lost);
      assertFalse(queue.waits(5, 0));
      queue.read(land);
      assertTrue(queue.waits(0, 0));
      land.now += LiveQueue.RETRY_NS;
      queue.read(land);
      assertEquals(Set.of(a), land.shown.keySet());
      assertTrue(queue.isEmpty());
   }

   @Test
   void aChunkThatCannotBeReadTakesNoOtherWithIt() {
      for (long budget : new long[]{1000L, 1L}) {
         for (boolean waits : new boolean[]{true, false}) {
            Land land = new Land();
            LiveQueue<Chunk> queue = new LiveQueue<>(land.edges, false, 4096, budget, 0L, () -> land.now);
            List<Chunk> all = new ArrayList<>();
            for (int cz = 0; cz < 5; cz++) {
               all.add(put(land.loaded, 0, cz));
            }

            land.broken = all.get(3);
            for (Chunk c : all) {
               if (waits || c != land.broken) {
                  queue.add(c.cx, c.cz, c, land);
               }
            }

            for (int i = 0; i < 20; i++) {
               queue.read(land);
            }

            String what = budget + " " + waits;
            assertTrue(queue.isEmpty(), what);
            assertEquals(waits ? List.of(land.broken) : List.of(), land.lost, what);
            assertEquals(java.util.Set.of(all.get(0), all.get(1), all.get(2), all.get(4)), land.shown.keySet(), what);
            assertTrue(land.reads <= 8, what + ": " + land.reads + " reads");
         }
      }
   }
}
