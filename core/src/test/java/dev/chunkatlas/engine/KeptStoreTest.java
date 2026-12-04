package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KeptStoreTest {
   @TempDir
   Path dir;

   private KeptStore store(int cap) {
      return new KeptStore(this.dir.resolve("dim"), cap, m -> {
      });
   }

   private static int[] picture(int seed) {
      int[] px = new int[256];
      for (int i = 0; i < px.length; i++) {
         px[i] = 0xFF000000 | (seed * 7 + i % 5) * 1237;
      }

      return px;
   }

   private static long ck(int x, int z) {
      return (long)x << 32 | z & 0xFFFFFFFFL;
   }

   private static Map<Integer, int[]> chunks(int from, int to) {
      Map<Integer, int[]> m = new HashMap<>();
      for (int i = from; i < to; i++) {
         m.put(i, picture(i));
      }

      return m;
   }

   @Test
   void removingFromMoreRegionsThanTheCapKeepsEveryFileThatStillHasChunks() throws IOException {
      KeptStore s = this.store(2);
      s.open();
      for (int r = 0; r < 3; r++) {
         s.add(r, 0, chunks(0, 2));
      }

      List<Long> gone = new ArrayList<>();
      for (int r = 0; r < 3; r++) {
         gone.add(ck(r * 32, 0));
      }

      assertEquals(3, s.remove(gone, true));
      for (int r = 0; r < 3; r++) {
         assertEquals(1, s.count(r, 0), "region " + r);
         assertTrue(Files.exists(this.dir.resolve("dim").resolve("r." + r + ".0.bin")), "file of region " + r);
      }

      KeptStore again = this.store(2);
      again.open();
      assertEquals(3, again.count());
   }

   @Test
   void fiveHundredRegionsOfFullChunksNeverHoldMoreThanTheCap() {
      KeptStore s = this.store(KeptStore.CAP);
      s.open();
      int most = 0;
      for (int r = 0; r < 512; r++) {
         s.add(r % 32 - 16, r / 32 - 8, chunks(0, 1024));
         most = Math.max(most, s.heldChunks());
      }

      assertEquals(0, most, "keeping holds nothing afterwards");
      assertEquals(512 * 1024, s.count());
      assertEquals(512, s.regions().size());
      for (long r : s.regions()) {
         assertNotNull(s.load((int)(r >> 32), (int)r));
         assertTrue(s.heldRegions() <= KeptStore.CAP, "regions held " + s.heldRegions());
         assertTrue(s.heldChunks() <= KeptStore.CAP * 1024, "chunks held " + s.heldChunks());
         most = Math.max(most, s.heldChunks());
      }

      assertEquals(KeptStore.CAP, s.heldRegions());
      assertEquals(KeptStore.CAP * 1024, most);
   }

   @Test
   void theLeastRecentlyUsedRegionGoesFirst() {
      KeptStore s = this.store(2);
      s.add(0, 0, chunks(0, 3));
      s.add(1, 0, chunks(0, 3));
      s.add(2, 0, chunks(0, 3));
      s.load(0, 0);
      s.load(1, 0);
      assertNotNull(s.cached(0, 0));
      s.load(2, 0);
      assertNull(s.cached(1, 0), "1 was used least recently after 0 was touched");
      assertNotNull(s.cached(0, 0));
      assertNotNull(s.cached(2, 0));
      assertEquals(2, s.heldRegions());
   }

   @Test
   void aNewStoreKnowsWhatIsKeptWithoutReadingPictures() {
      KeptStore a = this.store(4);
      a.add(-3, -7, chunks(0, 10));
      a.add(2, 5, chunks(5, 8));
      KeptStore b = this.store(4);
      b.open();
      assertEquals(13, b.count());
      assertEquals(10, b.count(-3, -7));
      assertEquals(0, b.heldRegions());
      assertNull(b.cached(2, 5));
      assertEquals(3, b.load(2, 5).count());
   }

   @Test
   void removingChunksWritesTheFileAndAnEmptyRegionLeaves() {
      KeptStore a = this.store(4);
      a.add(0, 0, chunks(0, 3));
      assertEquals(2, a.remove(List.of(ck(0, 0), ck(1, 0)), true));
      KeptStore b = this.store(4);
      b.open();
      assertEquals(1, b.count());
      assertEquals(1, a.remove(List.of(ck(2, 0)), true));
      assertEquals(0, a.count());
      assertFalse(Files.exists(this.dir.resolve("dim").resolve("r.0.0.bin")));
   }

   @Test
   void aChangedRegionIsWrittenWhenItIsPushedOut() {
      KeptStore a = this.store(1);
      a.add(0, 0, chunks(0, 3));
      a.add(1, 0, chunks(0, 3));
      a.remove(List.of(ck(0, 0)), true);
      a.remove(List.of(ck(32, 0)), false);
      a.load(1, 0);
      a.load(0, 0);
      assertNull(a.cached(1, 0));
      KeptStore b = this.store(1);
      b.open();
      assertEquals(2, b.count(0, 0));
      assertEquals(2, b.count(1, 0));
   }

   @Test
   void getAnswersNullUntilTheRegionHasBeenRead() throws Exception {
      KeptStore a = this.store(4);
      a.add(0, 0, chunks(0, 3));
      KeptStore b = this.store(4);
      b.open();
      int[] px = b.get(1, 0);
      for (int i = 0; px == null && i < 500; i++) {
         Thread.sleep(10);
         px = b.get(1, 0);
      }

      assertNotNull(px);
      assertEquals(picture(1)[0], px[0]);
   }

   @Test
   void aFileThatIsNotARegionIsSetAsideAndNotCounted() throws IOException {
      Files.createDirectories(this.dir.resolve("dim"));
      Files.write(this.dir.resolve("dim").resolve("r.0.0.bin"), new byte[]{1, 2, 3, 4, 5});
      KeptStore s = this.store(4);
      s.open();
      assertEquals(0, s.count());
      assertTrue(Files.exists(this.dir.resolve("dim").resolve("r.0.0.bin.broken")));
   }

   @Test
   void clearRemovesTheFilesAndTheIndex() {
      KeptStore s = this.store(4);
      s.add(0, 0, chunks(0, 3));
      s.clear();
      assertEquals(0, s.count());
      assertEquals(0, s.heldRegions());
      List<String> left = new ArrayList<>();
      try (var files = Files.list(this.dir.resolve("dim"))) {
         files.forEach(f -> left.add(f.getFileName().toString()));
      } catch (IOException e) {
         throw new IllegalStateException(e);
      }

      assertTrue(left.isEmpty(), left.toString());
   }
}
