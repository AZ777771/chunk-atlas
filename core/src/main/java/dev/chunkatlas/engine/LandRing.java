package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class LandRing {
   private static final int MOST = 1024;
   private static final int LEVELS = 4;
   private static final int SHADE = 4;
   private static final int RIM = 1;
   private static final long EMPTY = Long.MIN_VALUE;

   private int side;
   private int level = -1;
   private int cells;
   private long[] land = new long[0];
   private long[] sun = land;
   private long[] lit = land;
   private boolean[] kept = new boolean[0];
   private final int[] seen = {0, 0, -1, -1};
   private final int[] known = {0, 0, -1, -1};
   private boolean missing;

   public static long key(int cx, int cz) {
      return (long)cx << 32 | cz & 0xFFFFFFFFL;
   }

   static int level(double density) {
      int l = 0;
      while (l < LEVELS && density * (2 << l) <= 1.0) {
         l++;
      }

      return l;
   }

   public boolean fit(double blocks, double density) {
      int l = level(density);
      int around = 2 * (RIM + SHADE);
      int want;
      while ((want = this.want(blocks, l, around)) > MOST) {
         if (around > 2 * RIM) {
            around = 2 * RIM;
         } else if (l < LEVELS) {
            l++;
            around = 2 * (RIM + SHADE);
         } else {
            want = MOST;
            break;
         }
      }

      if (want == this.side && l == this.level) {
         return false;
      }

      this.side = want;
      this.level = l;
      this.cells = want * (1 << l) / 16;
      this.land = new long[this.cells * this.cells];
      this.sun = this.land.clone();
      this.lit = this.land.clone();
      this.kept = new boolean[this.land.length];
      this.forget();
      return true;
   }

   private int want(double blocks, int level, int around) {
      int chunks = ((int)Math.ceil(blocks) >> 4) + 2 + around;
      int least = Math.max(512 >> level, chunks * 16 >> level);
      return Integer.highestOneBit(least * 2 - 1);
   }

   public int side() {
      return this.side;
   }

   public int level() {
      return this.level;
   }

   public int chunk() {
      return 16 >> this.level;
   }

   public int place(int c) {
      return c & this.cells - 1;
   }

   private int cell(int cx, int cz) {
      return this.place(cz) * this.cells + this.place(cx);
   }

   public void forget() {
      this.again();
      Arrays.fill(this.lit, EMPTY);
   }

   public void again() {
      Arrays.fill(this.land, EMPTY);
      Arrays.fill(this.sun, EMPTY);
      this.missing = true;
   }

   public void changed(int cx, int cz) {
      if (this.cells == 0) {
         return;
      }

      int c = this.cell(cx, cz);
      if (this.land[c] == key(cx, cz)) {
         this.land[c] = EMPTY;
         this.missing = true;
      }
   }

   public void look(int c0x, int c0z, int c1x, int c1z) {
      int[] now = {c0x - RIM, c0z - RIM, c1x + RIM, c1z + RIM};
      for (int k = 0; k < 2; k++) {
         int over = Math.max(0, now[k + 2] - now[k] + 1 - this.cells);
         now[k] += over / 2;
         now[k + 2] -= over - over / 2;
      }

      if (!Arrays.equals(now, this.seen)) {
         System.arraycopy(now, 0, this.seen, 0, 4);
         for (int k = 0; k < 2; k++) {
            int more = Math.max(0, Math.min(SHADE, (this.cells - (now[k + 2] - now[k] + 1)) / 2));
            this.known[k] = now[k] - more;
            this.known[k + 2] = Math.min(now[k + 2] + more, now[k] - more + this.cells - 1);
         }

         this.missing = true;
      }
   }

   public boolean seen(int cx, int cz) {
      return cx >= this.seen[0] && cz >= this.seen[1] && cx <= this.seen[2] && cz <= this.seen[3];
   }

   public List<int[]> missing() {
      if (!this.missing) {
         return List.of();
      }

      this.missing = false;
      return this.those(this.known, (c, key) -> {
         if (this.land[c] == key) {
            return false;
         }

         this.land[c] = key;
         this.kept[c] = false;
         return true;
      });
   }

   public boolean hasLight(int cx, int cz) {
      return this.lit[this.cell(cx, cz)] == key(cx, cz);
   }

   public void keep(int cx, int cz) {
      this.kept[this.cell(cx, cz)] = true;
   }

   public void put(int cx, int cz, double sunX, double sunZ) {
      int x0 = cx - (sunX > 0.0 ? SHADE : 1);
      int x1 = cx + (sunX < 0.0 ? SHADE : 1);
      int z0 = cz - (sunZ > 0.0 ? SHADE : 1);
      int z1 = cz + (sunZ < 0.0 ? SHADE : 1);
      for (int z = z0; z <= z1; z++) {
         for (int x = x0; x <= x1; x++) {
            int c = this.cell(x, z);
            this.sun[c] = this.sun[c] == key(x, z) ? EMPTY : this.sun[c];
         }
      }
   }

   public void sunMoved() {
      Arrays.fill(this.sun, EMPTY);
   }

   public List<int[]> dark() {
      return this.those(this.seen, (c, key) -> {
         if (this.sun[c] == key || this.kept[c]) {
            return false;
         }

         this.sun[c] = key;
         this.lit[c] = EMPTY;
         return true;
      });
   }

   public List<int[]> unlit(boolean all) {
      return this.those(this.seen, (c, key) -> {
         if (this.kept[c] || !all && this.lit[c] == key) {
            return false;
         }

         this.lit[c] = key;
         return true;
      });
   }

   private interface Which {
      boolean test(int cell, long key);
   }

   private List<int[]> those(int[] in, Which which) {
      List<int[]> out = new ArrayList<>();
      for (int cz = in[1]; cz <= in[3]; cz++) {
         for (int cx = in[0]; cx <= in[2]; cx++) {
            if (which.test(this.cell(cx, cz), key(cx, cz))) {
               out.add(new int[]{cx, cz});
            }
         }
      }

      return out;
   }

   public List<int[]> together(List<int[]> chunks) {
      List<int[]> out = new ArrayList<>();
      for (int i = 0; i < chunks.size();) {
         int cx = chunks.get(i)[0];
         int cz = chunks.get(i)[1];
         int n = 1;
         while (i + n < chunks.size() && chunks.get(i + n)[1] == cz && chunks.get(i + n)[0] == cx + n && this.place(cx + n) != 0) {
            n++;
         }

         int[] over = null;
         for (int k = out.size() - 1; k >= 0 && this.place(cz) != 0 && over == null; k--) {
            int[] r = out.get(k);
            over = r[0] == cx && r[2] == n && r[1] + r[3] == cz ? r : null;
         }

         if (over != null) {
            over[3]++;
         } else {
            out.add(new int[]{cx, cz, n, 1});
         }

         i += n;
      }

      return out;
   }

   public int[] first() {
      int regions = this.side * (1 << this.level) / 512;
      return new int[]{Math.floorDiv(this.seen[0] >> 5, regions) * regions, Math.floorDiv(this.seen[1] >> 5, regions) * regions};
   }

   public float[] corners(List<int[]> rectangles) {
      int[] first = this.first();
      float[] out = new float[rectangles.size() * 16];
      int at = 0;
      for (int[] r : rectangles) {
         for (int k = 0; k < 4; k++) {
            int x = k < 2 ? 0 : r[2];
            int z = k == 1 || k == 2 ? r[3] : 0;
            out[at++] = (this.place(r[0]) + x) * 2.0F / this.cells - 1.0F;
            out[at++] = (this.place(r[1]) + z) * 2.0F / this.cells - 1.0F;
            out[at++] = (r[0] - first[0] * 32 + x) / 32.0F;
            out[at++] = (r[1] - first[1] * 32 + z) / 32.0F;
         }
      }

      return out;
   }
}
