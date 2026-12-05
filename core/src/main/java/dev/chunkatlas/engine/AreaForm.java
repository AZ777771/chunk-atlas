package dev.chunkatlas.engine;

public final class AreaForm {
   private Area.Shape shape;
   private double cx;
   private double cz;
   private double width;
   private double length;
   private boolean both = true;

   public AreaForm(Area.Shape shape, double cx, double cz, double size) {
      this.shape = shape;
      this.cx = cx;
      this.cz = cz;
      this.width = size;
      this.length = size;
   }

   public static int fits(double blocks) {
      int best = 20;
      for (int ten = 10; ten <= 10_000_000; ten *= 10) {
         for (int n : new int[]{1, 2, 5}) {
            if (n * ten <= blocks) {
               best = Math.max(best, n * ten);
            }
         }
      }

      return best;
   }

   public Area.Shape shape() {
      return this.shape;
   }

   public void shape(Area.Shape set) {
      this.shape = set;
   }

   public double cx() {
      return this.cx;
   }

   public double cz() {
      return this.cz;
   }

   public double width() {
      return this.width;
   }

   public double length() {
      return this.length;
   }

   public void centreX(double x) {
      this.cx = x;
   }

   public void centreZ(double z) {
      this.cz = z;
   }

   public void width(double blocks) {
      this.width = blocks;
      if (this.both) {
         this.length = blocks;
      }
   }

   public void length(double blocks) {
      this.length = blocks;
      this.both = false;
   }

   public void move(double x, double z) {
      this.cx = Math.rint(x);
      this.cz = Math.rint(z);
   }

   public double[] corner(int i) {
      return new double[]{this.cx + (i == 1 || i == 2 ? this.width : -this.width) / 2.0, this.cz + (i >= 2 ? this.length : -this.length) / 2.0};
   }

   public void stretch(double fixedX, double fixedZ, double x, double z) {
      double w = Math.max(2.0, 2.0 * Math.rint(Math.abs(x - fixedX) / 2.0));
      double l = Math.max(2.0, 2.0 * Math.rint(Math.abs(z - fixedZ) / 2.0));
      this.width = w;
      this.length = l;
      this.cx = fixedX + (x < fixedX ? -w : w) / 2.0;
      this.cz = fixedZ + (z < fixedZ ? -l : l) / 2.0;
      this.both = false;
   }

   public void stretch(double fixedX, double fixedZ, double x, double z, double ratio) {
      double w = Math.max(Math.abs(x - fixedX), Math.abs(z - fixedZ) / ratio);
      this.stretch(fixedX, fixedZ, fixedX + (x < fixedX ? -w : w), fixedZ + (z < fixedZ ? -w : w) * ratio);
   }

   public void take(Area a) {
      this.shape = a.shape();
      this.cx = a.cx();
      this.cz = a.cz();
      this.width = a.rx() * 2.0;
      this.length = a.rz() * 2.0;
      this.both = this.width == this.length;
   }

   public boolean complete() {
      return this.width >= 1.0 && this.length >= 1.0 && this.width <= 2.0 * Area.MAX_RADIUS && this.length <= 2.0 * Area.MAX_RADIUS
         && Math.abs(this.cx) <= Area.MAX_RADIUS && Math.abs(this.cz) <= Area.MAX_RADIUS;
   }

   public Area area() {
      return new Area(this.shape, this.cx, this.cz, this.width / 2.0, this.length / 2.0);
   }
}
