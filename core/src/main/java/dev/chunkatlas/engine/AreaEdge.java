package dev.chunkatlas.engine;

import java.util.Arrays;

public final class AreaEdge {
   private static final int PARTS = 1024;
   private static final double[] PLACES = {0.1127016653792583, 0.5, 0.8872983346207417};
   private static final double[] WEIGHTS = {5.0 / 18.0, 8.0 / 18.0, 5.0 / 18.0};
   private static final int LEAST_ROUND = 8;

   private final Area area;
   private final double[] corners;
   private final double[] along;

   AreaEdge(Area area) {
      this.area = area;
      boolean round = area.shape() == Area.Shape.CIRCLE;
      this.corners = round ? null : area.outline();
      int n = round ? PARTS : this.corners.length / 2;
      this.along = new double[n + 1];
      for (int i = 0; i < n; i++) {
         int j = (i + 1) % n;
         this.along[i + 1] = this.along[i]
            + (round ? this.length(i, 1.0) : Math.hypot(this.corners[2 * j] - this.corners[2 * i], this.corners[2 * j + 1] - this.corners[2 * i + 1]));
      }
   }

   public double length() {
      return this.along[this.along.length - 1];
   }

   public double startX() {
      return this.corners == null ? this.area.cx() : this.corners[0];
   }

   public double[] within(double minX, double minZ, double maxX, double maxZ, double off) {
      Found found = new Found(minX, minZ, maxX, maxZ);
      if (this.corners == null) {
         for (int i = 0; i < LEAST_ROUND; i++) {
            this.round((double)i / LEAST_ROUND, (double)(i + 1) / LEAST_ROUND, off, found);
         }
      } else {
         int n = this.corners.length / 2;
         for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            found.add(this.corners[2 * i], this.corners[2 * i + 1], this.along[i], this.corners[2 * j], this.corners[2 * j + 1], this.along[i + 1]);
         }
      }

      return Arrays.copyOf(found.out, found.n);
   }

   private void round(double from, double to, double off, Found found) {
      double turn = (to - from) * 2.0 * Math.PI;
      double bulge = Math.max(this.area.rx(), this.area.rz()) * turn * turn / 8.0;
      double x0 = this.x(from);
      double z0 = this.z(from);
      double x1 = this.x(to);
      double z1 = this.z(to);
      if (Math.max(x0, x1) + bulge < found.minX || Math.min(x0, x1) - bulge > found.maxX || Math.max(z0, z1) + bulge < found.minZ || Math.min(z0, z1) - bulge > found.maxZ) {
         return;
      }

      if (bulge > off && turn > 1.0E-7) {
         double middle = (from + to) / 2.0;
         this.round(from, middle, off, found);
         this.round(middle, to, off, found);
      } else {
         found.add(x0, z0, this.roundAlong(from), x1, z1, this.roundAlong(to));
      }
   }

   private double x(double part) {
      return this.area.cx() + Math.sin(2.0 * Math.PI * part) * this.area.rx();
   }

   private double z(double part) {
      return this.area.cz() - Math.cos(2.0 * Math.PI * part) * this.area.rz();
   }

   private double roundAlong(double part) {
      double at = part * PARTS;
      int i = Math.min(PARTS - 1, (int)at);
      return this.along[i] + this.length(i, at - i);
   }

   private double length(int i, double share) {
      double turn = 2.0 * Math.PI / PARTS;
      double sum = 0.0;
      for (int k = 0; k < PLACES.length; k++) {
         double a = (i + share * PLACES[k]) * turn;
         sum += WEIGHTS[k] * Math.hypot(Math.cos(a) * this.area.rx(), Math.sin(a) * this.area.rz());
      }

      return sum * share * turn;
   }

   private static final class Found {
      final double minX;
      final double minZ;
      final double maxX;
      final double maxZ;
      double[] out = new double[48];
      int n;

      Found(double minX, double minZ, double maxX, double maxZ) {
         this.minX = minX;
         this.minZ = minZ;
         this.maxX = maxX;
         this.maxZ = maxZ;
      }

      void add(double x0, double z0, double a0, double x1, double z1, double a1) {
         if (this.n + 6 > this.out.length) {
            this.out = Arrays.copyOf(this.out, this.out.length * 2);
         }

         double[] p = cut(new double[]{x0, z0, a0, x1, z1, a1}, 0, this.minX, this.minZ, this.maxX, this.maxZ);
         if (p != null) {
            System.arraycopy(p, 0, this.out, this.n, 6);
            this.n += 6;
         }
      }
   }

   static double[] cut(double[] p, int i, double minX, double minZ, double maxX, double maxZ) {
      double dx = p[i + 3] - p[i];
      double dz = p[i + 4] - p[i + 1];
      double da = p[i + 5] - p[i + 2];
      double from = 0.0;
      double to = 1.0;
      for (int side = 0; side < 4; side++) {
         double way = side == 0 ? -dx : side == 1 ? dx : side == 2 ? -dz : dz;
         double room = side == 0 ? p[i] - minX : side == 1 ? maxX - p[i] : side == 2 ? p[i + 1] - minZ : maxZ - p[i + 1];
         if (way == 0.0) {
            if (room < 0.0) {
               return null;
            }
         } else if (way < 0.0) {
            from = Math.max(from, room / way);
         } else {
            to = Math.min(to, room / way);
         }
      }

      return from >= to ? null
         : new double[]{p[i] + dx * from, p[i + 1] + dz * from, p[i + 2] + da * from, p[i] + dx * to, p[i + 1] + dz * to, p[i + 2] + da * to};
   }
}
