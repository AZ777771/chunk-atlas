package dev.chunkatlas.engine;

import java.util.List;

public final class TopView {
   public static final int SIZE = 16;
   private static final int LAYERS = 4;
   private static final int GROUPS = 8;
   private static final float EPS = 1.0E-4F;
   private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);

   private TopView() {
   }

   public record Quad(String texture, float[] pos, float[] uv, int tintIndex) {
   }

   public record Texture(int width, int height, int[] argb) {
      public static final int KEEP = 32;

      public static Texture frame(int width, int height, int[] argb) {
         int h = Math.min(height, width);
         int w = width;
         int[] p = argb.length == w * h ? argb : java.util.Arrays.copyOf(argb, w * h);
         while (w > KEEP && w % 2 == 0 && h % 2 == 0) {
            int[] half = new int[w / 2 * (h / 2)];
            for (int y = 0; y < h / 2; y++) {
               for (int x = 0; x < w / 2; x++) {
                  long r = 0, g = 0, b = 0, a = 0;
                  for (int k = 0; k < 4; k++) {
                     int c = p[(y * 2 + (k >> 1)) * w + x * 2 + (k & 1)];
                     int alpha = c >>> 24;
                     r += (long)(c >> 16 & 255) * alpha;
                     g += (long)(c >> 8 & 255) * alpha;
                     b += (long)(c & 255) * alpha;
                     a += alpha;
                  }

                  half[y * (w / 2) + x] = a == 0 ? 0 : (int)(a / 4) << 24 | (int)(r / a) << 16 | (int)(g / a) << 8 | (int)(b / a);
               }
            }

            p = half;
            w /= 2;
            h /= 2;
         }

         return new Texture(w, h, p);
      }
   }

   public record Tint(int kind, int colour) {
   }

   public record Result(int rgb, int fill, int tint) {
   }

   public interface Pictures {
      Texture get(String name);
   }

   public interface Tints {
      Tint of(int tintIndex);
   }

   public static Result view(List<Quad> quads, Pictures pictures, Tints tints, int[] grid) {
      Scratch s = SCRATCH.get();
      s.reset();
      for (Quad q : quads) {
         if (q.pos().length < 12 || q.uv().length < 8) {
            continue;
         }

         Texture t = pictures.get(q.texture());
         if (t == null) {
            continue;
         }

         float[] p = q.pos();
         float area = 0.0F;
         for (int i = 0; i < 4; i++) {
            int j = i + 1 & 3;
            area += (p[i * 3 + 2] - p[j * 3 + 2]) * (p[i * 3] + p[j * 3]);
         }

         if (area > EPS) {
            s.draw(q, t, s.group(tints, q.tintIndex()));
         }
      }

      return s.finish(quads, pictures, tints, grid);
   }

   private static int ref(int kind) {
      return BlockColours.defaultTint(kind);
   }

   private static int mul(int c, int by) {
      return (c >> 16 & 255) * (by >> 16 & 255) / 255 << 16 | (c >> 8 & 255) * (by >> 8 & 255) / 255 << 8 | (c & 255) * (by & 255) / 255;
   }

   private static final class Scratch {
      final float[] y = new float[SIZE * SIZE * LAYERS];
      final int[] argb = new int[SIZE * SIZE * LAYERS];
      final int[] group = new int[SIZE * SIZE * LAYERS];
      final int[] count = new int[SIZE * SIZE];
      final int[] kind = new int[GROUPS];
      final int[] colour = new int[GROUPS];
      final long[] sr = new long[GROUPS];
      final long[] sg = new long[GROUPS];
      final long[] sb = new long[GROUPS];
      final long[] sa = new long[GROUPS];
      int groups;
      long texels;

      void reset() {
         java.util.Arrays.fill(this.count, 0);
         java.util.Arrays.fill(this.sr, 0L);
         java.util.Arrays.fill(this.sg, 0L);
         java.util.Arrays.fill(this.sb, 0L);
         java.util.Arrays.fill(this.sa, 0L);
         this.groups = 0;
         this.texels = 0L;
      }

      int group(Tints tints, int tintIndex) {
         Tint t = tintIndex < 0 ? null : tints.of(tintIndex);
         int k = t == null ? 0 : t.kind();
         int c = k > 0 || t == null || t.colour() == -1 ? -1 : t.colour() & 0xFFFFFF;

         for (int i = 0; i < this.groups; i++) {
            if (this.kind[i] == k && this.colour[i] == c) {
               return i;
            }
         }

         int i = Math.min(this.groups, GROUPS - 1);
         if (this.groups < GROUPS) {
            this.kind[i] = k;
            this.colour[i] = c;
            this.groups++;
         }

         return i;
      }

      void draw(Quad q, Texture t, int group) {
         this.triangle(q, t, group, 0, 1, 2, false);
         this.triangle(q, t, group, 0, 2, 3, true);
      }

      private void triangle(Quad q, Texture t, int group, int a, int b, int c, boolean exclusive) {
         float[] p = q.pos();
         float[] uv = q.uv();
         float ax = p[a * 3] * SIZE, az = p[a * 3 + 2] * SIZE;
         float bx = p[b * 3] * SIZE, bz = p[b * 3 + 2] * SIZE;
         float cx = p[c * 3] * SIZE, cz = p[c * 3 + 2] * SIZE;
         float twice = (bx - ax) * (cz - az) - (bz - az) * (cx - ax);
         if (Math.abs(twice) < 1.0E-6F) {
            return;
         }

         int x0 = Math.max(0, (int)Math.floor(Math.min(ax, Math.min(bx, cx))));
         int x1 = Math.min(SIZE - 1, (int)Math.ceil(Math.max(ax, Math.max(bx, cx))));
         int z0 = Math.max(0, (int)Math.floor(Math.min(az, Math.min(bz, cz))));
         int z1 = Math.min(SIZE - 1, (int)Math.ceil(Math.max(az, Math.max(bz, cz))));
         for (int pz = z0; pz <= z1; pz++) {
            float fz = pz + 0.5F;
            for (int px = x0; px <= x1; px++) {
               float fx = px + 0.5F;
               float wa = ((bx - fx) * (cz - fz) - (bz - fz) * (cx - fx)) / twice;
               float wb = ((cx - fx) * (az - fz) - (cz - fz) * (ax - fx)) / twice;
               float wc = 1.0F - wa - wb;
               float low = exclusive ? EPS : -EPS;
               if (wa < -EPS || wb < -EPS || wc < -EPS || exclusive && wc < low) {
                  continue;
               }

               float u = wa * uv[a * 2] + wb * uv[b * 2] + wc * uv[c * 2];
               float v = wa * uv[a * 2 + 1] + wb * uv[b * 2 + 1] + wc * uv[c * 2 + 1];
               int tx = Math.max(0, Math.min(t.width() - 1, (int)Math.floor(u * t.width())));
               int ty = Math.max(0, Math.min(t.height() - 1, (int)Math.floor(v * t.height())));
               int texel = t.argb()[ty * t.width() + tx];
               if (texel >>> 24 != 0) {
                  this.put(pz * SIZE + px, wa * p[a * 3 + 1] + wb * p[b * 3 + 1] + wc * p[c * 3 + 1], texel, group);
               }
            }
         }
      }

      private void put(int pixel, float height, int texel, int group) {
         int base = pixel * LAYERS;
         int n = this.count[pixel];
         int at = 0;
         while (at < n && this.y[base + at] >= height) {
            at++;
         }

         if (at >= LAYERS) {
            return;
         }

         for (int i = Math.min(n, LAYERS - 1); i > at; i--) {
            this.y[base + i] = this.y[base + i - 1];
            this.argb[base + i] = this.argb[base + i - 1];
            this.group[base + i] = this.group[base + i - 1];
         }

         this.y[base + at] = height;
         this.argb[base + at] = texel;
         this.group[base + at] = group;
         n = Math.min(n + 1, LAYERS);
         for (int i = 0; i < n; i++) {
            if (this.argb[base + i] >>> 24 == 255) {
               n = i + 1;
               break;
            }
         }

         this.count[pixel] = n;
      }

      Result finish(List<Quad> quads, Pictures pictures, Tints tints, int[] grid) {
         long seen = 0L;
         if (grid != null) {
            java.util.Arrays.fill(grid, 0);
         }

         for (int pixel = 0; pixel < SIZE * SIZE; pixel++) {
            int base = pixel * LAYERS;
            int rem = 255;
            long pr = 0, pg = 0, pb = 0, pa = 0;
            for (int l = 0; l < this.count[pixel] && rem > 0; l++) {
               int c = this.argb[base + l];
               int alpha = c >>> 24;
               int w = alpha * rem / 255;
               int gi = this.group[base + l];
               this.sr[gi] += (long)(c >> 16 & 255) * w;
               this.sg[gi] += (long)(c >> 8 & 255) * w;
               this.sb[gi] += (long)(c & 255) * w;
               this.sa[gi] += w;
               seen += w;
               if (grid != null) {
                  int shown = this.kind[gi] > 0 ? mul(c, ref(this.kind[gi])) : this.colour[gi] >= 0 ? mul(c, this.colour[gi]) : c & 0xFFFFFF;
                  pr += (long)(shown >> 16 & 255) * w;
                  pg += (long)(shown >> 8 & 255) * w;
                  pb += (long)(shown & 255) * w;
                  pa += w;
               }

               rem = rem * (255 - alpha) / 255;
            }

            if (grid != null && pa > 0) {
               grid[pixel] = (int)Math.min(255, pa) << 24 | (int)(pr / pa) << 16 | (int)(pg / pa) << 8 | (int)(pb / pa);
            }
         }

         long total = SIZE * SIZE;
         if (seen == 0L) {
            for (Quad q : quads) {
               Texture t = pictures.get(q.texture());
               if (t == null || q.uv().length < 8) {
                  continue;
               }

               float[] uv = q.uv();
               float u0 = Math.min(Math.min(uv[0], uv[2]), Math.min(uv[4], uv[6]));
               float u1 = Math.max(Math.max(uv[0], uv[2]), Math.max(uv[4], uv[6]));
               float v0 = Math.min(Math.min(uv[1], uv[3]), Math.min(uv[5], uv[7]));
               float v1 = Math.max(Math.max(uv[1], uv[3]), Math.max(uv[5], uv[7]));
               int tx0 = Math.max(0, Math.min(t.width() - 1, (int)Math.floor(u0 * t.width() + 0.001F)));
               int tx1 = Math.max(tx0 + 1, Math.min(t.width(), (int)Math.ceil(u1 * t.width() - 0.001F)));
               int ty0 = Math.max(0, Math.min(t.height() - 1, (int)Math.floor(v0 * t.height() + 0.001F)));
               int ty1 = Math.max(ty0 + 1, Math.min(t.height(), (int)Math.ceil(v1 * t.height() - 0.001F)));
               int gi = this.group(tints, q.tintIndex());
               for (int y = ty0; y < ty1; y++) {
                  for (int x = tx0; x < tx1; x++) {
                     int c = t.argb()[y * t.width() + x];
                     int alpha = c >>> 24;
                     this.texels++;
                     this.sr[gi] += (long)(c >> 16 & 255) * alpha;
                     this.sg[gi] += (long)(c >> 8 & 255) * alpha;
                     this.sb[gi] += (long)(c & 255) * alpha;
                     this.sa[gi] += alpha;
                     seen += alpha;
                  }
               }
            }

            total = this.texels;
         }

         if (seen == 0L) {
            return null;
         }

         return this.combine(seen, total);
      }

      private Result combine(long seen, long total) {
         long[] byKind = new long[8];
         for (int i = 0; i < this.groups; i++) {
            byKind[this.kind[i] & 7] += this.sa[i];
         }

         int dom = 0;
         for (int k = 1; k < 8; k++) {
            if (byKind[k] > (dom == 0 ? 0L : byKind[dom])) {
               dom = k;
            }
         }

         long r = 0, g = 0, b = 0;
         for (int i = 0; i < this.groups; i++) {
            long a = this.sa[i];
            if (a == 0L) {
               continue;
            }

            int c = (int)(this.sr[i] / a) << 16 | (int)(this.sg[i] / a) << 8 | (int)(this.sb[i] / a);
            if (this.kind[i] != dom || dom == 0) {
               c = this.kind[i] > 0 ? mul(c, ref(this.kind[i])) : this.colour[i] >= 0 ? mul(c, this.colour[i]) : c;
               if (dom > 0) {
                  int d = ref(dom);
                  c = Math.min(255, (c >> 16 & 255) * 255 / Math.max(1, d >> 16 & 255)) << 16 | Math.min(255, (c >> 8 & 255) * 255 / Math.max(1, d >> 8 & 255)) << 8
                     | Math.min(255, (c & 255) * 255 / Math.max(1, d & 255));
               }
            }

            r += (c >> 16 & 255) * a;
            g += (c >> 8 & 255) * a;
            b += (c & 255) * a;
         }

         int rgb = (int)(r / seen) << 16 | (int)(g / seen) << 8 | (int)(b / seen);
         return new Result(rgb, (int)Math.min(255L, seen / Math.max(1L, total)), dom);
      }
   }
}
