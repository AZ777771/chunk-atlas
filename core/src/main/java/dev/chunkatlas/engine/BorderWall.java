package dev.chunkatlas.engine;

import java.util.Arrays;
import java.util.Comparator;

public final class BorderWall {
   static final double MOVE = 16.0;
   private static final double OFF = 0.02;
   private static final double PICTURE = 2.0;
   private static final float[] NONE = {};

   private final Area area;
   private double atX;
   private double atZ;
   private double reach = -1.0;
   private double[] near = {};
   private int looks;

   public BorderWall(Area area) {
      this.area = area;
   }

   public Area area() {
      return this.area;
   }

   public boolean look(double x, double z, double view) {
      double want = view + MOVE;
      if (want != this.reach || !(Math.abs(x - this.atX) <= MOVE) || !(Math.abs(z - this.atZ) <= MOVE)) {
         this.reach = want;
         this.atX = x;
         this.atZ = z;
         this.near = nearestFirst(this.area.edge().within(x - want, z - want, x + want, z + want, OFF), x, z);
         this.looks++;
      }

      return this.near.length > 0;
   }

   public int looks() {
      return this.looks;
   }

   public double atX() {
      return this.atX;
   }

   public double atZ() {
      return this.atZ;
   }

   public double distance(double x, double z) {
      double best = Double.MAX_VALUE;
      for (int i = 0; i < this.near.length; i += 6) {
         best = Math.min(best, away(this.near, i, x, z));
      }

      return best;
   }

   public double fade(double x, double z, double view) {
      return this.area.contains(x, z) ? Math.pow(Math.max(0.0, 1.0 - this.distance(x, z) / view), 4.0) : 1.0;
   }

   public float[] pieces(double x, double z, double view) {
      float[] out = new float[this.near.length];
      int n = 0;
      double start = -this.area.edge().startX() / PICTURE;
      double length = this.area.edge().length();
      double pictures = Math.max(1.0, Math.rint(length / PICTURE)) / length;
      for (int i = 0; i < this.near.length; i += 6) {
         double[] p = AreaEdge.cut(this.near, i, x - view, z - view, x + view, z + view);
         if (p == null) {
            continue;
         }

         double u0 = start - p[2] * pictures;
         double u1 = start - p[5] * pictures;
         double whole = Math.floor(u0);
         out[n++] = (float)(p[0] - x);
         out[n++] = (float)(p[1] - z);
         out[n++] = (float)(u0 - whole);
         out[n++] = (float)(p[3] - x);
         out[n++] = (float)(p[4] - z);
         out[n++] = (float)(u1 - whole);
      }

      return n == 0 ? NONE : Arrays.copyOf(out, n);
   }

   private static double[] nearestFirst(double[] p, double x, double z) {
      Integer[] order = new Integer[p.length / 6];
      double[] far = new double[order.length];
      for (int i = 0; i < order.length; i++) {
         order[i] = i;
         far[i] = away(p, 6 * i, x, z);
      }

      Arrays.sort(order, Comparator.comparingDouble(i -> far[i]));
      double[] out = new double[p.length];
      for (int i = 0; i < order.length; i++) {
         System.arraycopy(p, 6 * order[i], out, 6 * i, 6);
      }

      return out;
   }

   private static double away(double[] p, int i, double x, double z) {
      double dx = p[i + 3] - p[i];
      double dz = p[i + 4] - p[i + 1];
      double len = dx * dx + dz * dz;
      double t = len == 0.0 ? 0.0 : Math.max(0.0, Math.min(1.0, ((x - p[i]) * dx + (z - p[i + 1]) * dz) / len));
      return Math.hypot(p[i] + dx * t - x, p[i + 1] + dz * t - z);
   }
}
