package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

class KeptChunksTest {
   private static int[] picture(Random random, int[] palette) {
      int[] px = new int[256];
      for (int i = 0; i < px.length; i++) {
         px[i] = palette[random.nextInt(palette.length)];
      }

      return px;
   }

   private static int[] palette(Random random, int n) {
      int[] p = new int[n];
      for (int i = 0; i < n; i++) {
         p[i] = 0xFF000000 | random.nextInt(0x1000000);
      }

      return p;
   }

   @Test
   void addHasGetAndRemoveWorkAcrossNegativeCoordinates() {
      KeptChunks k = new KeptChunks();
      int[] a = new int[256];
      Arrays.fill(a, 0xFF112233);
      k.add(-1, -1, a);
      k.add(0, 0, a);
      k.add(-33, 31, a);
      assertTrue(k.has(-1, -1));
      assertTrue(k.has(-33, 31));
      assertFalse(k.has(1, 1));
      assertFalse(k.has(-2, -1));
      assertEquals(3, k.count());
      assertEquals(3, k.regions().size());
      assertArrayEquals(a, k.get(-33, 31));
      assertNull(k.get(5, 5));
      assertTrue(k.remove(-1, -1));
      assertFalse(k.remove(-1, -1));
      assertFalse(k.has(-1, -1));
      assertEquals(2, k.count());
      k.remove(0, 0);
      k.remove(-33, 31);
      assertEquals(0, k.count());
      assertTrue(k.regions().isEmpty());
   }

   @Test
   void addingAgainReplacesThePictureWithoutCountingTwice() {
      KeptChunks k = new KeptChunks();
      int[] a = new int[256];
      int[] b = new int[256];
      Arrays.fill(b, 0xFF445566);
      k.add(3, 4, a);
      long before = k.generation();
      k.add(3, 4, b);
      assertEquals(1, k.count());
      assertArrayEquals(b, k.get(3, 4));
      assertTrue(k.generation() != before);
   }

   @Test
   void aRegionRoundTripsThroughBytesWithNegativeCoordinates() throws IOException {
      Random random = new Random(7);
      int[] palette = palette(random, 40);
      KeptChunks k = new KeptChunks();
      for (int x = -40; x < -20; x += 3) {
         for (int z = -35; z < -10; z += 4) {
            k.add(x, z, picture(random, palette));
         }
      }

      KeptChunks back = new KeptChunks();
      for (long key : k.regions()) {
         byte[] bytes = k.regionBytes((int)(key >> 32), (int)key);
         assertNotNull(bytes);
         back.readRegion(bytes);
      }

      assertEquals(k.count(), back.count());
      for (int x = -40; x < -20; x += 3) {
         for (int z = -35; z < -10; z += 4) {
            assertArrayEquals(k.get(x, z), back.get(x, z));
         }
      }

      assertNull(k.regionBytes(100, 100));
   }

   @Test
   void aPictureWithManyColoursRoundTrips() throws IOException {
      Random random = new Random(3);
      KeptChunks k = new KeptChunks();
      for (int c = 0; c < 8; c++) {
         int[] px = new int[256];
         for (int i = 0; i < 256; i++) {
            px[i] = random.nextInt();
         }

         k.add(c, 0, px);
      }

      KeptChunks back = new KeptChunks();
      back.readRegion(k.regionBytes(0, 0));
      for (int c = 0; c < 8; c++) {
         assertArrayEquals(k.get(c, 0), back.get(c, 0));
      }
   }

   @Test
   void aTruncatedOrDamagedFileIsUnreadable() {
      Random random = new Random(11);
      int[] palette = palette(random, 30);
      KeptChunks k = new KeptChunks();
      for (int i = 0; i < 20; i++) {
         k.add(i, 2, picture(random, palette));
      }

      byte[] bytes = k.regionBytes(0, 0);
      assertThrows(IOException.class, () -> new KeptChunks().readRegion(Arrays.copyOf(bytes, bytes.length / 2)));
      assertThrows(IOException.class, () -> new KeptChunks().readRegion(Arrays.copyOf(bytes, bytes.length - 3)));
      assertThrows(IOException.class, () -> new KeptChunks().readRegion(new byte[0]));
      assertThrows(IOException.class, () -> new KeptChunks().readRegion(new byte[]{1, 2, 3, 4, 5, 6, 7, 8}));
      KeptChunks none = new KeptChunks();
      try {
         none.readRegion(Arrays.copyOf(bytes, bytes.length / 2));
      } catch (IOException expected) {
      }

      assertEquals(0, none.count());
   }

   @Test
   void tenThousandChunksOfMapColoursTakeUnderSixMegabytes() {
      Random random = new Random(5);
      int[] palette = palette(random, 200);
      KeptChunks k = new KeptChunks();
      for (int i = 0; i < 10_000; i++) {
         k.add(i % 100 - 50, i / 100 - 50, picture(random, palette));
      }

      long total = 0;
      for (long key : k.regions()) {
         total += k.regionBytes((int)(key >> 32), (int)key).length;
      }

      assertTrue(total < 6L * 1024 * 1024, "took " + total);
   }

   @Test
   void flatChunksTakeFarLess() {
      KeptChunks k = new KeptChunks();
      int[] flat = new int[256];
      Arrays.fill(flat, 0xFF3A7D2B);
      for (int i = 0; i < 10_000; i++) {
         k.add(i % 100 - 50, i / 100 - 50, flat);
      }

      long total = 0;
      for (long key : k.regions()) {
         total += k.regionBytes((int)(key >> 32), (int)key).length;
      }

      assertTrue(total < 200L * 1024, "took " + total);
   }
}
