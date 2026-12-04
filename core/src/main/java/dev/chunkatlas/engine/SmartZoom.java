package dev.chunkatlas.engine;

public final class SmartZoom {
   public static final long HOLD_MS = 1000L;
   public static final long EASE_MS = 600L;
   public static final double EASE_SHARE = 0.95;
   public static final double SNAP = 0.01;

   private double scale = 1.0;
   private double held = 1.0;
   private double wanted = 1.0;
   private long wantedSince;
   private long last = -1L;

   public static double target(boolean caves, boolean gliding, boolean riding, double speed) {
      if (caves) {
         return 1.5;
      }

      if (gliding) {
         return speed > 1.2 ? 0.25 : 0.5;
      }

      return riding && speed > 0.45 ? 0.5 : 1.0;
   }

   public double update(boolean caves, boolean gliding, boolean riding, double speed, long nowMs) {
      double want = target(caves, gliding, riding, speed);
      if (want != this.wanted) {
         this.wanted = want;
         this.wantedSince = nowMs;
      }

      if (this.wanted != this.held && nowMs - this.wantedSince >= HOLD_MS) {
         this.held = this.wanted;
      }

      long dt = this.last < 0 ? 0L : Math.max(0L, nowMs - this.last);
      this.last = nowMs;
      double keep = Math.pow(1.0 - EASE_SHARE, (double) dt / EASE_MS);
      this.scale = this.held + (this.scale - this.held) * keep;
      if (Math.abs(this.scale - this.held) < SNAP) {
         this.scale = this.held;
      }

      return this.scale;
   }

   public double scale() {
      return this.scale;
   }

   public void reset() {
      this.scale = 1.0;
      this.held = 1.0;
      this.wanted = 1.0;
      this.wantedSince = 0L;
      this.last = -1L;
   }
}
