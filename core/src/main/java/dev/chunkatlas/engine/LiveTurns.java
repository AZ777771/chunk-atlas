package dev.chunkatlas.engine;

public final class LiveTurns {
   private static final int STEPS = 8;
   private final int most;
   private int left;

   public LiveTurns(int most) {
      this.most = most;
   }

   public void frame() {
      this.left = this.most;
   }

   public boolean due(long of, long now) {
      return of == 0L || of != now && this.left-- > 0;
   }

   public boolean due(long of, long now, boolean meanwhile) {
      return meanwhile ? of != now && this.left-- > 0 : this.due(of, now);
   }

   public static double still(double hour) {
      return hour < 0.0 ? hour : Math.floor(hour * STEPS + 0.5) / STEPS % 24.0;
   }
}
