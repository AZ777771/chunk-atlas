package dev.chunkatlas.engine;

public record PictureSize(int x0, int z0, int bpp, int width, int height) {
   public static final int MAX_SIDE = 4096;
   public static final int[] SCALES = {0, -1, 1, 2, 4, 8};

   public static PictureSize of(int x0, int z0, int x1, int z1, int bpp) {
      int sx = Math.floorDiv(x0, bpp) * bpp;
      int sz = Math.floorDiv(z0, bpp) * bpp;
      return new PictureSize(sx, sz, bpp, pixels((long)x1 - sx, bpp), pixels((long)z1 - sz, bpp));
   }

   private static int pixels(long blocks, int bpp) {
      return (int)Math.max(1L, Math.min(Integer.MAX_VALUE, (blocks + bpp - 1) / bpp));
   }

   public static PictureSize forScale(int scale, int x0, int z0, int x1, int z1, double zoom) {
      int bpp = blocksPerPixel(scale, (int)Math.min(Integer.MAX_VALUE, (long)x1 - x0), (int)Math.min(Integer.MAX_VALUE, (long)z1 - z0), zoom);
      PictureSize size = of(x0, z0, x1, z1, bpp);
      while (SCALES[Math.max(0, Math.min(SCALES.length - 1, scale))] == 0 && !size.fits() && bpp < 512) {
         bpp *= 2;
         size = of(x0, z0, x1, z1, bpp);
      }

      return size;
   }

   public boolean fits() {
      return this.width <= MAX_SIDE && this.height <= MAX_SIDE;
   }

   public static int blocksPerPixel(int scale, int acrossBlocks, int downBlocks, double zoom) {
      int s = SCALES[Math.max(0, Math.min(SCALES.length - 1, scale))];
      if (s > 0) {
         return s;
      }

      int bpp = 1;
      if (s == 0) {
         while (bpp < 512 && Math.max(acrossBlocks, downBlocks) > (long)bpp * MAX_SIDE) {
            bpp *= 2;
         }

         return bpp;
      }

      if (zoom >= 1.0) {
         return 1;
      }

      while (bpp < 512 && bpp * 1.4142 < 1.0 / zoom) {
         bpp *= 2;
      }

      return bpp;
   }
}
