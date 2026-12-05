package dev.chunkatlas.engine;

import java.util.Random;

public record EndFlash(long number, int offset, int lasts, float height, float way) {
   public static final int EVERY = 600;
   private static final double LOW = 0.3;

   public static EndFlash at(long time) {
      long number = time / EVERY;
      Random r = new Random(number);
      if (number == 0L) {
         return new EndFlash(0L, 0, 0, 0.0F, 0.0F);
      }

      r.nextFloat();
      int offset = r.nextInt(201);
      int lasts = 100 + r.nextInt(Math.min(380, EVERY - offset) - 100 + 1);
      return new EndFlash(number, offset, lasts, -60.0F + r.nextFloat() * 70.0F, -180.0F + r.nextFloat() * 360.0F);
   }

   public float strength(long time) {
      long in = time % EVERY;
      return this.lasts == 0 || in < this.offset || in > this.offset + this.lasts ? 0.0F : (float)Math.sin((in - this.offset) * (float)Math.PI / this.lasts);
   }

   public double[] sun() {
      double turn = Math.toRadians(180.0 - this.way);
      double tilt = Math.toRadians(-90.0 - this.height);
      double x = Math.sin(tilt) * Math.sin(turn);
      double y = Math.cos(tilt);
      double z = Math.sin(tilt) * Math.cos(turn);
      double flat = Math.hypot(x, z);
      double up = Math.max(LOW, y);
      double along = Math.sqrt(1.0 - up * up) / flat;
      return new double[]{x * along, up, z * along};
   }
}
