package dev.chunkatlas.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class SlabStoreTest {
   @Test
   void keepsNoMoreThanItsCapOldestUsedOut() {
      SlabStore<int[]> s = new SlabStore<>(3);
      AtomicInteger makes = new AtomicInteger();
      for (int i = 0; i < 4; i++) {
         int x = i;
         s.get(x, 0, () -> new int[]{x, makes.incrementAndGet()});
      }

      assertEquals(3, s.size());
      assertEquals(5, s.get(0, 0, () -> new int[]{0, makes.incrementAndGet()})[1]);
      assertEquals(4, s.get(3, 0, () -> new int[]{3, makes.incrementAndGet()})[1]);
      assertEquals(5, makes.get());
   }

   @Test
   void threadsAskingAtOnceShareOneMaking() throws InterruptedException {
      SlabStore<Object> s = new SlabStore<>(16);
      AtomicInteger makes = new AtomicInteger();
      CountDownLatch go = new CountDownLatch(1);
      Object[] got = new Object[8];
      Thread[] threads = new Thread[8];
      for (int i = 0; i < 8; i++) {
         int k = i;
         threads[i] = new Thread(() -> {
            try {
               go.await();
            } catch (InterruptedException e) {
               return;
            }

            got[k] = s.get(-5, 7, () -> {
               makes.incrementAndGet();
               try {
                  Thread.sleep(50L);
               } catch (InterruptedException ignored) {
               }

               return new Object();
            });
         });
         threads[i].start();
      }

      go.countDown();
      for (Thread t : threads) {
         t.join();
      }

      assertEquals(1, makes.get());
      for (Object o : got) {
         assertSame(got[0], o);
      }
   }

   @Test
   void aSlabThatThrowsIsNotKept() {
      SlabStore<String> s = new SlabStore<>(4);
      assertThrows(IllegalStateException.class, () -> s.get(1, 1, () -> {
         throw new IllegalStateException("no");
      }));
      assertEquals(0, s.size());
      assertEquals("yes", s.get(1, 1, () -> "yes"));
   }

   @Test
   void chunksFarApartAreKeptApart() {
      SlabStore<String> s = new SlabStore<>(4);
      s.get(1, -1, () -> "a");
      assertEquals("b", s.get(-1, 1, () -> "b"));
      assertEquals("a", s.get(1, -1, () -> "c"));
   }
}
