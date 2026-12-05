package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class Patch {
   private final LandPictures.Picture had;
   private final int x;
   private final int z;
   private final int blocks;
   private final int px;
   private LandPictures.Picture now;
   private LiveLand live;

   Patch(LandPictures.Picture had, int x, int z, int blocks, int pixels) {
      this.had = had;
      this.now = had;
      this.x = x;
      this.z = z;
      this.blocks = blocks;
      this.px = pixels;
   }

   void put(LandPictures.Picture part, int x, int z, int n) {
      if (n == this.blocks) {
         this.now = part;
         return;
      }

      if (this.now == this.had) {
         this.now = new LandPictures.Picture(
            this.had.argb().clone(), this.had.seen() == null ? null : this.had.seen().copy(), this.had.motion() == null ? null : this.had.motion().clone(),
            this.had.live() == null ? null : this.had.live().with(this.had.live().pixels.clone(), this.had.live().air.clone(), this.had.live().squares.clone())
         );
      }

      int at = (z - this.z) * this.px * this.blocks * this.px + (x - this.x) * this.px;
      this.copy(part.argb(), this.now.argb(), at, n);
      if (this.now.seen() != null) {
         this.now.seen().put(part.seen(), x - this.x, z - this.z);
      }

      if (this.now.motion() != null || part.motion() != null) {
         if (this.now.motion() == null) {
            this.now = new LandPictures.Picture(this.now.argb(), this.now.seen(), new int[this.now.argb().length], this.now.live());
         }

         this.copy(part.motion() == null ? new int[part.argb().length] : part.motion(), this.now.motion(), at, n);
      }

      if (this.now.live() != null) {
         this.copy(part.live().pixels, this.now.live().pixels, at, n);
         int squares = this.blocks / LiveLand.SQUARE;
         int many = n / LiveLand.SQUARE;
         for (int row = 0; row < many; row++) {
            int to = ((z - this.z) / LiveLand.SQUARE + row) * squares + (x - this.x) / LiveLand.SQUARE;
            System.arraycopy(part.live().squares, row * many, this.now.live().squares, to, many);
            if (part.live().air.length > 0) {
               System.arraycopy(part.live().air, row * many * 2, this.now.live().air, to * 2, many * 2);
            }
         }
      }
   }

   private void copy(int[] from, int[] to, int at, int n) {
      for (int row = 0; row < n * this.px; row++) {
         System.arraycopy(from, row * n * this.px, to, at + row * this.blocks * this.px, n * this.px);
      }
   }

   int[] argb() {
      return this.now.argb();
   }

   List<int[]> wanted(Style style, int[] around, long[] was, long[] now) {
      List<int[]> out = new ArrayList<>();
      if (this.had == null || this.had.live() == null || !style.casts() || this.now != this.had && this.now.live().heights != this.had.live().heights) {
         return out;
      }

      LiveLand had = this.had.live();
      int[] pixels = this.now.live().pixels;
      int[] rows = LiveLand.rows(pixels, this.z, this.blocks, this.px, style, around[1], around[3]);
      this.live = this.now.live().with(pixels, rows[0], rows[1]);
      int wide = around[2] >> 4;
      for (int i = 0; i < now.length; i++) {
         int cx = (around[0] >> 4) + i % wide;
         int cz = (around[1] >> 4) + i / wide;
         int dx = cx * 16 - this.x;
         int dz = cz * 16 - this.z;
         boolean here = dx + 16 > -LiveLand.AROUND && dx < this.blocks + LiveLand.AROUND && dz >= rows[0] && dz < rows[1];
         if (here && (was[i] != now[i] || now[i] != 0L && (dz < had.from || dz >= had.from + had.rows()))) {
            out.add(new int[]{cx, cz});
         }
      }

      return out;
   }

   void columns(int cx, int cz, Surface s, Sides.Chunk sides) {
      this.live.put(s, sides, cx * 16 - this.x, cz * 16 - this.z);
   }

   LandPictures.Picture picture() {
      LiveLand lit = this.live == null ? this.now.live() : this.live;
      if (this.now == this.had) {
         return lit == null || lit.equals(this.had.live()) ? this.had : new LandPictures.Picture(this.had.argb(), this.had.seen(), this.had.motion(), lit);
      }

      int[] motion = this.now.motion();
      boolean moves = motion != null && Arrays.stream(motion).anyMatch(m -> m != 0);
      return new LandPictures.Picture(this.now.argb(), this.now.seen(), moves ? motion : null, lit);
   }
}
