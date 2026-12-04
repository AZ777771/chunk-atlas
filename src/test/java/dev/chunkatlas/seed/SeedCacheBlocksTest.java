package dev.chunkatlas.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class SeedCacheBlocksTest {
   private static final class Fake {
      final List<int[]> blocks = Collections.synchronizedList(new ArrayList<>());
      final List<int[]> chunks = Collections.synchronizedList(new ArrayList<>());

      SeedSampler sampler(String blocks) {
         return (SeedSampler)Proxy.newProxyInstance(SeedSampler.class.getClassLoader(), new Class<?>[]{SeedSampler.class}, (p, m, a) -> {
            switch (m.getName()) {
               case "makeBlock" -> {
                  if (blocks.equals("throws")) {
                     throw new IllegalStateException("a block that won't make");
                  }

                  if (blocks.equals("unsupported")) {
                     return false;
                  }

                  this.blocks.add(new int[]{(Integer)a[0], (Integer)a[1], (Integer)a[2], (Integer)a[3], Long.bitCount((Long)a[4])});
                  return true;
               }
               case "makeChunk" -> {
                  this.chunks.add(new int[]{(Integer)a[0], (Integer)a[1]});
                  return true;
               }
               case "rings" -> {
                  return List.of();
               }
               case "hashCode" -> {
                  return System.identityHashCode(p);
               }
               case "equals" -> {
                  return p == a[0];
               }
               default -> {
                  return m.getReturnType() == boolean.class ? false : m.getReturnType() == int.class ? 0 : null;
               }
            }
         });
      }
   }

   private static SeedCache fill(SeedSampler world, int[] view, boolean failOne) throws InterruptedException {
      SeedCache cache = new SeedCache(world);
      cache.tourSides(8, 0, 8);
      if (failOne) {
         cache.tourFailFast();
      }

      cache.view(view);
      cache.want(List.of(new SeedCache.Job(SeedCache.Type.DETAIL, 0, 0, 0, SeedSampler.NO_CAVE)));
      long until = System.currentTimeMillis() + 10000L;
      while (!cache.madeAll(0, 0, SeedSampler.NO_CAVE) && System.currentTimeMillis() < until) {
         Thread.sleep(10L);
      }

      return cache;
   }

   private static final int[] SIXTEEN = {0, 0, 15, 15, 8, 8};

   @Test
   void chunksAreMadeInBlocksOfEightMiddleFirst() throws InterruptedException {
      Fake fake = new Fake();
      try (SeedCache cache = fill(fake.sampler("ok"), SIXTEEN, false)) {
         assertTrue(cache.madeAll(0, 0, SeedSampler.NO_CAVE));
         assertEquals(0, fake.chunks.size());
         assertEquals(4, fake.blocks.size());
         int[] first = fake.blocks.get(0);
         assertEquals(8, first[0]);
         assertEquals(8, first[1]);
         for (int[] b : fake.blocks) {
            assertEquals(0, b[0] % 8);
            assertEquals(0, b[1] % 8);
            assertEquals(8, b[2]);
            assertEquals(8, b[3]);
            assertEquals(64, b[4]);
         }

         assertTrue(cache.tourPaths().startsWith("fast 256, fallback 0 "), cache.tourPaths());
      }
   }

   @Test
   void blocksPartlyInViewAreMadeWhole() throws InterruptedException {
      Fake fake = new Fake();
      try (SeedCache cache = fill(fake.sampler("ok"), new int[]{2, 3, 9, 5, 6, 4}, false)) {
         assertTrue(cache.madeAll(0, 0, SeedSampler.NO_CAVE));
         assertEquals(2, fake.blocks.size());
         int[] a = fake.blocks.get(0);
         int[] b = fake.blocks.get(1);
         assertEquals(List.of(0, 0, 8, 8, 64), List.of(a[0], a[1], a[2], a[3], a[4]));
         assertEquals(List.of(8, 0, 8, 8, 64), List.of(b[0], b[1], b[2], b[3], b[4]));
         assertTrue(cache.tourPaths().startsWith("fast 128, fallback 0 "), cache.tourPaths());
      }
   }

   @Test
   void blocksNearTheMiddleAreSmaller() throws InterruptedException {
      Fake fake = new Fake();
      try (SeedCache cache = new SeedCache(fake.sampler("ok"))) {
         cache.tourSides(2, 2, 8);
         cache.view(SIXTEEN);
         cache.want(List.of(new SeedCache.Job(SeedCache.Type.DETAIL, 0, 0, 0, SeedSampler.NO_CAVE)));
         long until = System.currentTimeMillis() + 10000L;
         while (!cache.madeAll(0, 0, SeedSampler.NO_CAVE) && System.currentTimeMillis() < until) {
            Thread.sleep(10L);
         }

         assertTrue(cache.madeAll(0, 0, SeedSampler.NO_CAVE));
         int[] first = fake.blocks.get(0);
         assertEquals(List.of(8, 8, 2, 2, 4), List.of(first[0], first[1], first[2], first[3], first[4]));
         int chunks = 0;
         for (int[] b : fake.blocks) {
            chunks += b[4];
            assertEquals(0, b[0] % b[2]);
            assertEquals(0, b[1] % b[3]);
         }

         assertEquals(256, chunks);
         assertEquals(0, fake.chunks.size());
      }
   }

   @Test
   void aBlockThatThrowsIsMadeTheOldWay() throws InterruptedException {
      Fake fake = new Fake();
      try (SeedCache cache = fill(fake.sampler("throws"), SIXTEEN, false)) {
         assertTrue(cache.madeAll(0, 0, SeedSampler.NO_CAVE));
         assertEquals(256, fake.chunks.size());
         assertTrue(cache.tourPaths().startsWith("fast 0, fallback 256 "), cache.tourPaths());
      }
   }

   @Test
   void anotherGeneratorIsMadeTheOldWay() throws InterruptedException {
      Fake fake = new Fake();
      try (SeedCache cache = fill(fake.sampler("unsupported"), SIXTEEN, false)) {
         assertTrue(cache.madeAll(0, 0, SeedSampler.NO_CAVE));
         assertEquals(256, fake.chunks.size());
         assertTrue(cache.tourPaths().startsWith("fast 0, fallback 256 "), cache.tourPaths());
      }
   }

   @Test
   void theDevTourSwitchFailsOneBlock() throws InterruptedException {
      Fake fake = new Fake();
      try (SeedCache cache = fill(fake.sampler("ok"), SIXTEEN, true)) {
         assertTrue(cache.madeAll(0, 0, SeedSampler.NO_CAVE));
         assertEquals(3, fake.blocks.size());
         assertEquals(64, fake.chunks.size());
         assertTrue(cache.tourPaths().startsWith("fast 192, fallback 64 "), cache.tourPaths());
      }
   }
}
