package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LiveHandsTest {
   private static final String DIM = "minecraft:overworld";
   private static final Set<Long> HERE = Set.of(WorldLayout.key(0, 0));
   private long now = 1_000_000L;
   private boolean left;
   private final LiveHands hands = new LiveHands(() -> this.now, (dimension, regions) -> this.left);

   @TempDir
   Path dir;

   @Test
   void theBreakCountsFromTheEndOfThePaintingNotFromTheHand() {
      assertTrue(this.hands.due());
      this.hands.handed(DIM, HERE);
      for (int frame = 0; frame < 4; frame++) {
         this.now += 10L;
         assertFalse(this.hands.due());
      }

      this.left = true;
      this.hands.asked();
      for (int frame = 0; frame < 400; frame++) {
         this.now += 10L;
         assertFalse(this.hands.due(), "painting for " + frame * 10 + " ms");
      }

      this.left = false;
      assertFalse(this.hands.due());
      this.now += LiveHands.BREAK_MS - 1L;
      assertFalse(this.hands.due(), "the break isn't over");
      this.now++;
      assertTrue(this.hands.due());
   }

   @Test
   void aHandNothingIsPaintedForIsOverOnceTheMapHasAsked() {
      this.hands.handed(DIM, HERE);
      this.hands.asked();
      this.now += 10L;
      assertFalse(this.hands.due());
      this.now += LiveHands.BREAK_MS;
      assertTrue(this.hands.due());
   }

   @Test
   void paintingThatNeverEndsDoesntStopNewChunksForGood() {
      this.left = true;
      this.hands.handed(DIM, HERE);
      this.hands.asked();
      this.now += LiveHands.MOST_MS - 1L;
      assertFalse(this.hands.due());
      this.now++;
      this.hands.due();
      this.now += LiveHands.BREAK_MS;
      assertTrue(this.hands.due());
   }

   private static final class Colours implements BlockColours {
      volatile CountDownLatch held;

      @Override
      public int colour(String name) {
         return PainterTest.COLOURS.colour(name);
      }

      @Override
      public String id() {
         return "held";
      }

      @Override
      public long look(String name) {
         CountDownLatch h = this.held;
         if (h != null) {
            try {
               h.await();
            } catch (InterruptedException e) {
               Thread.currentThread().interrupt();
            }
         }

         return PainterTest.COLOURS.look(name);
      }
   }

   @Test
   void onlyThePicturesWithTheLandHandedCountNotALongBacklog() throws Exception {
      Path world = this.dir.resolve("world");
      Files.createDirectories(world.resolve("region"));
      RegionWriter.write(world.resolve("region/r.0.0.mca"), Map.of(0, ClipArchive.deflate(Nbt.write(PainterTest.chunk(PainterTest::varied, 0, 0)))), 1);
      Colours colours = new Colours();
      WorldMap m = WorldMap.open(world, null, colours);
      m.paint(Style.shipped("classic"));
      WorldMap.Index index = m.index(DIM);
      colours.held = new CountDownLatch(1);
      List<Long> far = new ArrayList<>();
      for (int i = 0; i < 40; i++) {
         far.add(WorldLayout.key(100 + i, 100));
      }

      m.request(index, 2, far);
      assertTrue(m.busy() > 0);
      assertFalse(m.painting(DIM, HERE), "none of them shows it");
      List<Long> last = new ArrayList<>(far);
      last.add(WorldLayout.key(0, 0));
      m.request(index, 2, last);
      assertFalse(m.painting(DIM, HERE), "it's behind the backlog");
      for (int rz = 0; rz >= -1; rz--) {
         List<Long> first = new ArrayList<>(far);
         first.add(0, WorldLayout.key(0, rz));
         m.request(index, 2, first);
         assertTrue(m.painting(DIM, HERE), "region 0, " + rz);
         assertFalse(m.painting("minecraft:the_nether", HERE));
      }

      colours.held.countDown();
      long end = System.nanoTime() + 60_000_000_000L;
      while (m.busy() > 0 && System.nanoTime() < end) {
         while (m.poll() != null) {
         }

         Thread.sleep(5L);
      }

      assertEquals(0, m.busy());
      assertFalse(m.painting(DIM, HERE));
      m.close();
   }
}
