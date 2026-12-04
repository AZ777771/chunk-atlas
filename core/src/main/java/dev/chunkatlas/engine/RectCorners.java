package dev.chunkatlas.engine;

public final class RectCorners {
   private RectCorners() {
   }

   public static Area area(int x1, int z1, int x2, int z2) {
      long lx = Math.min(x1, x2);
      long lz = Math.min(z1, z2);
      long hx = Math.max(x1, x2);
      long hz = Math.max(z1, z2);
      return new Area(Area.Shape.RECTANGLE, (lx + hx + 1L) / 2.0, (lz + hz + 1L) / 2.0, (hx - lx + 1L) / 2.0, (hz - lz + 1L) / 2.0);
   }

   public static int[] corners(Area a) {
      return new int[]{
         (int)Math.round(a.cx() - a.rx()), (int)Math.round(a.cz() - a.rz()),
         (int)Math.round(a.cx() + a.rx()) - 1, (int)Math.round(a.cz() + a.rz()) - 1
      };
   }
}
