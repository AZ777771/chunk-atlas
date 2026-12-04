package dev.chunkatlas.engine;

import java.util.Arrays;

final class FreeMemory {
   private static final long WINDOW_NS = 500_000_000L;
   private static final long[] LEAST = new long[4];
   private static int window;
   private static long since = System.nanoTime() - LEAST.length * WINDOW_NS;

   private FreeMemory() {
   }

   static synchronized long now() {
      Runtime r = Runtime.getRuntime();
      long used = r.totalMemory() - r.freeMemory();
      long now = System.nanoTime();
      if (now - since >= LEAST.length * WINDOW_NS) {
         Arrays.fill(LEAST, used);
         since = now;
      } else if (now - since >= WINDOW_NS) {
         window = (window + 1) % LEAST.length;
         LEAST[window] = used;
         since = now;
      }

      LEAST[window] = Math.min(LEAST[window], used);
      long least = used;
      for (long l : LEAST) {
         least = Math.min(least, l);
      }

      return Math.max(0L, r.maxMemory() - least);
   }
}
