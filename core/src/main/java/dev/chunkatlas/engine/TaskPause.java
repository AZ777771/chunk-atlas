package dev.chunkatlas.engine;

public final class TaskPause {
   public static final long HOLD_MS = 10_000L;

   public enum Reason {
      NONE,
      MANUAL,
      PLAYERS,
      SLOW,
      MEMORY;

      public static Reason of(int n) {
         Reason[] all = values();
         return all[Math.max(0, Math.min(all.length - 1, n))];
      }
   }

   public record Rules(boolean players, int slowMillis, int memoryPercent) {
      public static final Rules OFF = new Rules(false, 0, 0);
   }

   public record Conditions(int otherPlayers, double tickMillis, double freeShare) {
   }

   public static double freeShare(long used, long max) {
      if (used < 0L || max <= 0L) {
         return 1.0;
      }

      return Math.max(0.0, (max - used) / (double)max);
   }

   private static final Reason[] AUTO = {Reason.PLAYERS, Reason.SLOW, Reason.MEMORY};
   private final boolean[] held = new boolean[AUTO.length];
   private final long[] clearSince = new long[AUTO.length];

   public Reason decide(long now, boolean manual, Rules rules, Conditions c) {
      if (manual) {
         java.util.Arrays.fill(this.held, false);
         return Reason.MANUAL;
      }

      boolean[] on = {rules.players(), rules.slowMillis() > 0, rules.memoryPercent() > 0};
      boolean[] now0 = {
         rules.players() && c.otherPlayers() > 0,
         rules.slowMillis() > 0 && c.tickMillis() > rules.slowMillis(),
         rules.memoryPercent() > 0 && c.freeShare() < rules.memoryPercent() / 100.0
      };
      Reason out = Reason.NONE;
      for (int i = 0; i < AUTO.length; i++) {
         if (!on[i]) {
            this.held[i] = false;
         } else if (now0[i]) {
            this.held[i] = true;
            this.clearSince[i] = -1L;
         } else if (this.held[i]) {
            if (this.clearSince[i] < 0L) {
               this.clearSince[i] = now;
            }

            if (now - this.clearSince[i] >= HOLD_MS) {
               this.held[i] = false;
            }
         }

         if (this.held[i] && out == Reason.NONE) {
            out = AUTO[i];
         }
      }

      return out;
   }
}
