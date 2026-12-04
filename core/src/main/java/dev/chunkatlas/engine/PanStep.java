package dev.chunkatlas.engine;

public final class PanStep {
   private static final double[] SPEEDS = {240.0, 480.0, 960.0};

   private PanStep() {
   }

   public static double[] move(int dx, int dz, int speed, double zoom, float dt) {
      double step = SPEEDS[Math.max(0, Math.min(SPEEDS.length - 1, speed))] * dt / zoom;
      return new double[]{dx * step, dz * step};
   }
}
