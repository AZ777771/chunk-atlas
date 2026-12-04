package dev.chunkatlas.engine;

import java.util.Arrays;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

public final class SeenColumns {
   private static final short NONE = Short.MIN_VALUE;
   private static final int SEA = 63;
   private final int wide;
   private final int tall;
   private final short[] south;

   private SeenColumns(int wide, int tall, short[] south) {
      this.wide = wide;
      this.tall = tall;
      this.south = south;
   }

   public Integer row(double dx, double dz, int blocks) {
      int x = Math.max(0, Math.min(this.wide - 1, (int)Math.floor(dx * this.wide / blocks)));
      int z = Math.max(0, Math.min(this.tall - 1, (int)Math.floor(dz * this.tall / blocks)));
      short s = this.south[z * this.wide + x];
      return s == NONE ? null : (int)Math.floor((z + 0.5) * blocks / this.tall) + s;
   }

   SeenColumns every(int n) {
      int w = this.wide / n;
      int t = this.tall / n;
      short[] out = new short[w * t];
      for (int z = 0; z < t; z++) {
         int from = z * n + n / 2;
         int block = from * this.wide / this.tall;
         int own = (int)Math.floor((z + 0.5) * this.wide / t);
         for (int x = 0; x < w; x++) {
            short s = this.south[from * this.wide + x * n + n / 2];
            out[z * w + x] = s == NONE ? NONE : (short)(s + block - own);
         }
      }

      return new SeenColumns(w, t, out);
   }

   SeenColumns copy() {
      return new SeenColumns(this.wide, this.tall, this.south.clone());
   }

   void put(SeenColumns part, int dx, int dz) {
      int to = dz * (this.tall / this.wide) * this.wide + dx;
      for (int z = 0; z < part.tall; z++) {
         System.arraycopy(part.south, z * part.wide, this.south, to + z * this.wide, part.wide);
      }
   }

   byte[] pack() {
      byte[] raw = new byte[8 + this.south.length * 2];
      put(raw, 0, this.wide);
      put(raw, 4, this.tall);
      int n = this.south.length;
      for (int i = 0; i < n; i++) {
         int v = this.south[i] - (i >= this.wide ? this.south[i - this.wide] : 0);
         raw[8 + i] = (byte)v;
         raw[8 + n + i] = (byte)(v >> 8);
      }

      Deflater d = new Deflater(1);
      try {
         d.setInput(raw);
         d.finish();
         byte[] out = new byte[raw.length + 1024];
         int at = 0;
         while (!d.finished()) {
            at += d.deflate(out, at, out.length - at);
         }

         return Arrays.copyOf(out, at);
      } finally {
         d.end();
      }
   }

   private static void put(byte[] to, int at, int v) {
      to[at] = (byte)(v >> 24);
      to[at + 1] = (byte)(v >> 16);
      to[at + 2] = (byte)(v >> 8);
      to[at + 3] = (byte)v;
   }

   private static int get(byte[] from, int at) {
      return from[at] << 24 | (from[at + 1] & 255) << 16 | (from[at + 2] & 255) << 8 | from[at + 3] & 255;
   }

   public static SeenColumns unpack(byte[] packed) {
      Inflater in = new Inflater();
      try {
         in.setInput(packed);
         byte[] head = new byte[8];
         if (in.inflate(head) != 8) {
            return null;
         }

         int wide = get(head, 0);
         int tall = get(head, 4);
         if (wide <= 0 || tall <= 0 || wide > 4096 || tall > 8192) {
            return null;
         }

         int n = wide * tall;
         byte[] raw = new byte[n * 2];
         int at = 0;
         while (at < raw.length && !in.finished()) {
            int got = in.inflate(raw, at, raw.length - at);
            if (got == 0) {
               break;
            }

            at += got;
         }

         if (at != raw.length) {
            return null;
         }

         short[] south = new short[n];
         for (int i = 0; i < n; i++) {
            south[i] = (short)((raw[i] & 255 | raw[n + i] << 8) + (i >= wide ? south[i - wide] : 0));
         }

         return new SeenColumns(wide, tall, south);
      } catch (DataFormatException e) {
         return null;
      } finally {
         in.end();
      }
   }

   static SeenColumns of(Land land, int x, int z, int blocks, int pixels, Style style) {
      return new Walk(land, x, z, blocks, pixels, style).go();
   }

   private static final class Walk {
      private final Land l;
      private final int x;
      private final int z;
      private final int blocks;
      private final int px;
      private final int tall;
      private final int rise;
      private final boolean mapTops;
      private final short[] solid;
      private final short[] wet;
      private final int[] low;
      private int col;
      private int row;
      private int at;
      private int front;

      Walk(Land land, int x, int z, int blocks, int pixels, Style style) {
         this.l = land;
         this.x = x;
         this.z = z;
         this.blocks = blocks;
         this.px = pixels;
         this.tall = blocks * pixels;
         this.rise = (int)Math.round(style.get(Style.LEAN) * 64.0 * pixels);
         this.mapTops = style.get(Style.MAP_TOPS) >= 0.5;
         this.solid = new short[blocks * this.tall];
         this.wet = new short[blocks * this.tall];
         this.low = new int[blocks];
         Arrays.fill(this.solid, NONE);
         Arrays.fill(this.wet, NONE);
         Arrays.fill(this.low, this.tall);
      }

      SeenColumns go() {
         int x0 = this.x - this.l.x;
         int[] runAt = new int[(x0 + this.blocks - 1 >> 4) + 1];
         double lean = this.rise / 64.0 / this.px;
         int to = Math.min(this.l.deep - Painter.AWAY, this.z + this.blocks - this.l.z + (int)Math.ceil((Land.HIGHEST - SEA) * lean) + 1);
         int from = Math.max(Painter.AWAY, this.z - this.l.z - (int)Math.ceil((SEA - Land.LOWEST) * lean) - 1);
         int chunksWide = this.l.wide >> 4;
         for (int r = to - 1; r >= from; r--) {
            int in = r & 15;
            if (in == 15 || r == to - 1) {
               for (int cx = x0 >> 4; cx <= x0 + this.blocks - 1 >> 4; cx++) {
                  runAt[cx] = Sides.runsSouthOf(this.l.sides[(r >> 4) * chunksWide + cx], in);
               }
            }

            this.row = r;
            this.front = (this.l.z + r + 1 - this.z) * 64 * this.px - 32;
            for (int cx = x0 >> 4; cx <= x0 + this.blocks - 1 >> 4; cx++) {
               Sides.Chunk c = this.l.sides[(r >> 4) * chunksWide + cx];
               int run = runAt[cx];
               for (int k = 0; k < 16; k++) {
                  int wx = cx * 16 + k;
                  int many = c == null ? 0 : c.count[in * 16 + k] & 255;
                  if (wx >= x0 && wx < x0 + this.blocks) {
                     this.col = wx - x0;
                     this.column(wx, c, run, run + many);
                  }

                  run += many;
               }

               runAt[cx] = run;
            }
         }

         short[] south = new short[this.solid.length];
         for (int i = 0; i < south.length; i++) {
            short r = this.wet[i] != NONE ? this.wet[i] : this.solid[i];
            south[i] = r == NONE ? NONE : (short)(r + this.l.z - this.z - i / this.blocks / this.px);
         }

         return new SeenColumns(this.blocks, this.tall, south);
      }

      private int rowOf(int y) {
         return this.front - (y - SEA) * this.rise + 63 >> 6;
      }

      private void solid(int a, int b) {
         int from = Math.max(0, a);
         int to = Math.min(b, this.low[this.col]);
         if (from >= to) {
            return;
         }

         for (int i = from * this.blocks + this.col; i < to * this.blocks; i += this.blocks) {
            if (this.solid[i] == NONE) {
               this.solid[i] = (short)this.row;
            }
         }

         int low = b >= this.low[this.col] ? from : this.low[this.col];
         while (low > 0 && this.solid[(low - 1) * this.blocks + this.col] != NONE) {
            low--;
         }

         this.low[this.col] = low;
      }

      private void wet(int a, int b) {
         for (int r = Math.max(0, a); r < Math.min(b, this.low[this.col]); r++) {
            int i = r * this.blocks + this.col;
            if (this.wet[i] == NONE && this.solid[i] == NONE) {
               this.wet[i] = (short)this.row;
            }
         }
      }

      private void top(int y) {
         this.solid(this.rowOf(y) - this.px, this.rowOf(y));
      }

      private void tops(int ground, int height) {
         if (!this.mapTops && height > ground) {
            this.wet(this.rowOf(height) - this.px, this.rowOf(height));
         }

         this.top(this.mapTops ? height : ground);
      }

      private void wall(int y, int end) {
         if (y > end) {
            this.solid(this.rowOf(y), this.rowOf(end));
         }
      }

      private boolean hidden(int y) {
         return this.rowOf(y) - this.px >= this.low[this.col];
      }

      private void column(int wx, Sides.Chunk c, int run, int end) {
         int i = this.row * this.l.wide + wx;
         int ground = this.l.ground[i];
         if (ground == Land.NOTHING) {
            return;
         }

         int height = this.l.height[i];
         int last = this.rise > 0 ? Painter.last(this.l, wx, this.row) : Painter.NO;
         if (last != Painter.NO) {
            this.low[this.col] = Math.min(this.low[this.col], Math.max(0, this.rowOf(Painter.end(last, ground, height, this.rise, this.px))));
         }

         if (this.hidden(height)) {
            return;
         }

         this.at = i;
         if (last == Painter.UNKNOWN) {
            int front = this.front;
            int row = this.row;
            for (int k = Painter.on(height, this.rise, this.px); k > 0; k--) {
               this.front = front + k * 64 * this.px;
               this.row = row - Painter.back(this.l, i, k);
               this.tops(ground, height);
            }

            this.front = front;
            this.row = row;
         }

         int south = this.l.height[i + this.l.wide];
         if (!this.mapTops && last < Painter.UNKNOWN && south < height && south != Land.NOTHING) {
            int b = this.rowOf(height);
            this.wet(b - this.px, b);
            this.wet(b, this.rowOf(Math.max(south, ground)));
         }

         this.tops(ground, height);
         if (last >= Painter.UNKNOWN) {
            return;
         }

         if (this.mapTops && height > ground) {
            this.wall(height, Math.min(height - 1, Math.max(ground, south)));
         }

         run = Sides.below(c, run, end);
         int top = this.l.top[i];
         if (top == 0 || this.rise == 0 || this.hidden(ground)) {
            return;
         }

         if (c == null) {
            this.guess(ground, top);
         } else {
            this.sides(c, run, end, ground);
         }
      }

      private void sides(Sides.Chunk c, int run, int end, int ground) {
         this.wall(ground, ground - 1);
         int y = ground - 1;
         boolean open = false;
         for (; run < end && y > Land.LOWEST; run++) {
            if (this.hidden(y)) {
               return;
            }

            int n = c.runs[run] >> 8 & 255;
            int t = c.palette[c.runs[run] & 255];
            if (t == 0 && n == 0) {
               return;
            } else if (t == 0) {
               open = true;
            } else if (t == Sides.WATER && this.mapTops) {
               if (open) {
                  this.top(y);
               }

               this.wall(y, Math.max(Land.LOWEST, Sides.end(c, run, end, y)));
               return;
            } else if (t == Sides.WATER) {
               if (open) {
                  this.wet(this.rowOf(y) - this.px, this.rowOf(y));
               }

               this.wet(this.rowOf(y), this.rowOf(Math.max(Land.LOWEST, y - n)));
               open = true;
            } else if ((t & Sides.CLEAR) != 0) {
               open = true;
            } else {
               if (open) {
                  this.top(y);
               }

               this.wall(y, y - 1);
               this.wall(y - 1, Math.max(Land.LOWEST, y - n));
               open = false;
            }

            y -= n;
         }

         if (y > Land.LOWEST) {
            if (open) {
               this.top(y);
            }

            this.wall(y, Land.LOWEST);
         }
      }

      private void guess(int ground, int top) {
         if ((top & Surface.LEAVES) == 0) {
            this.wall(ground, Land.LOWEST);
            return;
         }

         int below = this.groundNear(this.at);
         int foot = below < 0 ? ground - 7 : this.l.ground[below];
         this.wall(ground, Math.max(Land.LOWEST, Math.max(ground - 4, foot + 1)));
         if (foot > Land.LOWEST && !this.hidden(foot)) {
            this.top(foot);
            this.wall(foot, Land.LOWEST);
         }
      }

      private int groundNear(int i) {
         for (int k = 0; k < NEAR.length; k += 2) {
            int j = i + NEAR[k] * this.l.wide + NEAR[k + 1];
            if (this.l.ground[j] != Land.NOTHING && this.l.ground[j] == this.l.height[j] && (this.l.top[j] & Surface.LEAVES) == 0
               && this.l.ground[j] < this.l.ground[i] - 2) {
               return j;
            }
         }

         return -1;
      }

      private static final int[] NEAR = {0, 3, 3, 0, 0, -3, -3, 0, 5, 5, 5, -5, -5, 5, -5, -5, 0, 9, 9, 0, 0, -9, -9, 0};
   }
}
