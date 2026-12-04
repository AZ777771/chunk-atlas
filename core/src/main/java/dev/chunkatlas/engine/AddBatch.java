package dev.chunkatlas.engine;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class AddBatch {
   public static final String NO_ANSWER = "chunkatlas.tasks.no_answer";

   private final int total;
   private final Set<String> waiting;
   private int started;
   private String refusedDimension;
   private String reason;
   private boolean done;

   public AddBatch(List<String> dimensions) {
      this.waiting = new LinkedHashSet<>(dimensions);
      this.total = this.waiting.size();
   }

   public boolean answer(String dimension, String why) {
      if (this.done || !this.waiting.remove(dimension)) {
         return false;
      }

      if (why == null) {
         this.started++;
      } else if (this.refusedDimension == null) {
         this.refusedDimension = dimension;
         this.reason = why;
      }

      this.done = this.waiting.isEmpty();
      return this.done;
   }

   public boolean giveUp() {
      if (this.done) {
         return false;
      }

      if (this.refusedDimension == null) {
         this.refusedDimension = this.waiting.iterator().next();
         this.reason = NO_ANSWER;
      }

      this.waiting.clear();
      this.done = true;
      return true;
   }

   public boolean done() {
      return this.done;
   }

   public int total() {
      return this.total;
   }

   public int started() {
      return this.started;
   }

   public String firstRefusedDimension() {
      return this.refusedDimension;
   }

   public String firstReason() {
      return this.reason;
   }
}
