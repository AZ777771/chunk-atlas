package dev.chunkatlas.engine;

import java.util.Arrays;
import java.util.function.LongFunction;

public final class EdgeField {
   static final int FAR = 120;
   public static final int HOLE = 16;
   private static final int KNOWN = 255;
   private static final int SMALL = 128;
   public final int rx;
   public final int rz;
   public final int wide;
   public final int tall;
   public final int level;
   public final int[] cells;
   private final int across;
   private final int[] near;

   private EdgeField(int rx, int rz, int wide, int tall, int level, int[] cells) {
      this.rx = rx;
      this.rz = rz;
      this.wide = wide;
      this.tall = tall;
      this.level = level;
      this.cells = cells;
      this.across = wide * (32 >> level);
      this.near = new int[wide * tall];
      Arrays.fill(this.near, Integer.MAX_VALUE);
      int side = 32 >> level;
      for (int i = 0; i < cells.length; i++) {
         int r = i / this.across / side * wide + i % this.across / side;
         int c = cells[i];
         int away = Math.max(Math.abs((c & 255) - 128), Math.abs((c >> 8 & 255) - 128));
         this.near[r] = Math.min(this.near[r], (c >> 16 & 255) != KNOWN ? -1 : away > FAR ? Integer.MAX_VALUE : away - 1 << 4 + level);
      }
   }

   public static EdgeField of(int rx, int rz, int wide, int tall, int level, int hole, LongFunction<long[]> known) {
      int side = 32 >> level;
      int w = wide * side;
      int h = tall * side;
      byte[] state = new byte[w * h];
      for (int r = 0; r < wide * tall; r++) {
         long[] bits = known.apply((long)(rx + r % wide) << 32 | rz + r / wide & 0xFFFFFFFFL);
         if (bits == null) {
            continue;
         }

         int[] many = new int[side * side];
         for (int i = 0; i < 1024; i++) {
            if ((bits[i >> 6] & 1L << (i & 63)) != 0L) {
               many[(i >> 5 >> level) * side + ((i & 31) >> level)]++;
            }
         }

         for (int i = 0; i < many.length; i++) {
            if (many[i] * 2 >= 1 << level * 2) {
               state[(r / wide * side + i / side) * w + r % wide * side + i % side] = (byte)KNOWN;
            }
         }
      }

      holes(state, w, h, hole, level);
      int[] toUnknown = nearest(state, w, h, (byte)0);
      int[] toKnown = nearest(state, w, h, (byte)KNOWN);
      int[] out = new int[w * h];
      for (int i = 0; i < out.length; i++) {
         out[i] = 0xFF000000 | (state[i] & 255) << 16 | (state[i] == 0 ? toKnown[i] : toUnknown[i]);
      }

      return new EdgeField(rx, rz, wide, tall, level, out);
   }

   private static void holes(byte[] state, int w, int h, int hole, int level) {
      boolean[] seen = new boolean[state.length];
      int[] found = new int[state.length];
      for (int i = 0; i < state.length; i++) {
         if (seen[i] || state[i] != 0) {
            continue;
         }

         int many = 1;
         boolean open = false;
         found[0] = i;
         seen[i] = true;
         for (int at = 0; at < many; at++) {
            int c = found[at];
            int x = c % w;
            int z = c / w;
            open |= x == 0 || z == 0 || x == w - 1 || z == h - 1;
            for (int k = 0; k < 4; k++) {
               int nx = x + (k == 0 ? 1 : k == 1 ? -1 : 0);
               int nz = z + (k == 2 ? 1 : k == 3 ? -1 : 0);
               int n = nz * w + nx;
               if (nx >= 0 && nz >= 0 && nx < w && nz < h && !seen[n] && state[n] == 0) {
                  seen[n] = true;
                  found[many++] = n;
               }
            }
         }

         if (!open && many << level * 2 < hole) {
            for (int at = 0; at < many; at++) {
               state[found[at]] = (byte)SMALL;
            }
         }
      }
   }

   private static int[] nearest(byte[] state, int w, int h, byte what) {
      short[] dx = new short[state.length];
      short[] dz = new short[state.length];
      int none = 4 * FAR;
      for (int i = 0; i < state.length; i++) {
         dx[i] = dz[i] = (short)(state[i] == what ? 0 : none);
      }

      for (int way = 1; way >= -1; way -= 2) {
         for (int row = 0; row < h; row++) {
            int z = way > 0 ? row : h - 1 - row;
            for (int k = 0; k < w; k++) {
               int x = way > 0 ? k : w - 1 - k;
               take(dx, dz, w, h, x, z, -way, 0);
               take(dx, dz, w, h, x, z, 0, -way);
               take(dx, dz, w, h, x, z, -way, -way);
               take(dx, dz, w, h, x, z, way, -way);
            }

            for (int k = w - 1; k >= 0; k--) {
               take(dx, dz, w, h, way > 0 ? k : w - 1 - k, z, way, 0);
            }
         }
      }

      int[] out = new int[state.length];
      for (int i = 0; i < out.length; i++) {
         boolean far = Math.abs(dx[i]) > FAR || Math.abs(dz[i]) > FAR;
         out[i] = far ? 0xFFFF : dx[i] + 128 | dz[i] + 128 << 8;
      }

      return out;
   }

   private static void take(short[] dx, short[] dz, int w, int h, int x, int z, int ox, int oz) {
      int nx = x + ox;
      int nz = z + oz;
      if (nx < 0 || nz < 0 || nx >= w || nz >= h) {
         return;
      }

      int i = z * w + x;
      int n = nz * w + nx;
      int ax = dx[n] + ox;
      int az = dz[n] + oz;
      if (ax * ax + az * az < dx[i] * dx[i] + dz[i] * dz[i]) {
         dx[i] = (short)ax;
         dz[i] = (short)az;
      }
   }

   public boolean shows(int x, int z, double reach, boolean leans) {
      for (int k = leans ? -1 : 0; k <= (leans ? 1 : 0); k++) {
         int rx1 = x - this.rx;
         int rz1 = z + k - this.rz;
         if (rx1 < 0 || rz1 < 0 || rx1 >= this.wide || rz1 >= this.tall || this.near[rz1 * this.wide + rx1] < reach) {
            return true;
         }
      }

      return false;
   }

   public double inside(int x, int z) {
      int size = 16 << this.level;
      int bx = x - this.rx * 512;
      int bz = z - this.rz * 512;
      int cx = Math.floorDiv(bx, size);
      int cz = Math.floorDiv(bz, size);
      boolean known = this.known(this.cell(cx, cz));
      double best = Double.MAX_VALUE;
      for (int k = 0; k < 9; k++) {
         int nx = cx + k % 3 - 1;
         int nz = cz + k / 3 - 1;
         int c = this.cell(nx, nz);
         if (this.known(c) == known) {
            if ((c & 0xFFFF) == 0xFFFF) {
               continue;
            }

            nx += (c & 255) - 128;
            nz += (c >> 8 & 255) - 128;
         }

         double ax = Math.max(0, Math.max(nx * size - bx, bx - nx * size - size + 1));
         double az = Math.max(0, Math.max(nz * size - bz, bz - nz * size - size + 1));
         best = Math.min(best, Math.sqrt(ax * ax + az * az));
      }

      return known ? best : -best;
   }

   private int cell(int x, int z) {
      int down = this.cells.length / this.across;
      return this.cells[Math.max(0, Math.min(down - 1, z)) * this.across + Math.max(0, Math.min(this.across - 1, x))];
   }

   private boolean known(int cell) {
      return (cell >> 16 & 255) > 0;
   }
}
