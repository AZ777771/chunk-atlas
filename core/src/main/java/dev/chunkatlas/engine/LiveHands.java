package dev.chunkatlas.engine;

import java.util.Set;
import java.util.function.LongSupplier;

public final class LiveHands {
   public interface Work {
      boolean left(String dimension, Set<Long> regions);
   }

   public static final long BREAK_MS = 1500L;
   public static final long MOST_MS = 30_000L;
   private final LongSupplier clock;
   private final Work work;
   private String dimension;
   private Set<Long> regions;
   private boolean asked;
   private long at;

   public LiveHands(LongSupplier clock, Work work) {
      this.clock = clock;
      this.work = work;
   }

   public boolean due() {
      long now = this.clock.getAsLong();
      if (this.regions != null && (now - this.at >= MOST_MS || this.asked && !this.work.left(this.dimension, this.regions))) {
         this.regions = null;
         this.at = now;
      }

      return this.regions == null && now - this.at >= BREAK_MS;
   }

   public void handed(String dimension, Set<Long> regions) {
      this.dimension = dimension;
      this.regions = regions;
      this.asked = false;
      this.at = this.clock.getAsLong();
   }

   public void asked() {
      this.asked = true;
   }
}
