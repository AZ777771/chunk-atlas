package dev.chunkatlas.engine;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class LiveLand {
   static final int VERSION = 8;
   public static final int AROUND = 64;
   public static final int LOW = -128;
   static final int LEAF = 16;
   static final int WALL = 32;
   static final int GLOW = 64;
   static final int SUNNY = 128;
   static final int EAST_WALL = WALL | SUNNY;
   static final int FALLS = 16;
   static final int RUNS = 1 << 15;
   private static final int OUT = 40;
   static final int FOAM = 128;
   private static final int FINE = 2;
   private static final int STEP = 16;

   static final int CROWN = 0x8000;

   public static final int NO_BIOME = 0x7FFF;
   static final int FIREFLIES = 0x8000;

   static final int SQUARE = 4;
   private static final int SQUARES = 128;

   public final int[] pixels;
   public final int[] heights;
   public final int wide;
   public final int from;
   public final int[] air;
   public final int[] squares;
   public final boolean painted;
   private final int[] lights;
   private final boolean crowns;

   LiveLand(int[] pixels, int[] heights, int wide, int from, int[] air, int[] squares, int[] lights) {
      this(pixels, heights, wide, from, air, squares, lights, false);
   }

   private LiveLand(int[] pixels, int[] heights, int wide, int from, int[] air, int[] squares, int[] lights, boolean crowns) {
      this.crowns = crowns;
      this.pixels = pixels;
      this.heights = heights;
      this.wide = wide;
      this.from = from;
      this.air = air;
      this.squares = squares;
      this.lights = lights;
      this.painted = lights.length > 0;
   }

   LiveLand chunk(int size, int blocks, int x, int z) {
      return new LiveLand(cut(this.pixels, size, 1, blocks, x, z), new int[0], 0, 0, cut(this.air, (int)Math.round(Math.sqrt(this.air.length / 2.0)), 2, blocks, x, z),
         cut(this.squares, (int)Math.round(Math.sqrt(this.squares.length)), 1, blocks, x, z), this.lights);
   }

   static int[] cut(int[] from, int side, int each, int blocks, int x, int z) {
      int n = side * 16 / blocks;
      int[] out = new int[n * n * each];
      for (int row = 0; row < n; row++) {
         System.arraycopy(from, ((z * side / blocks + row) * side + x * side / blocks) * each, out, row * n * each, n * each);
      }

      return out;
   }

   int[] columns(int blocks, int x, int z) {
      if (this.heights.length == 0) {
         return this.heights;
      }

      int across = this.painted ? this.wide : this.wide * 2;
      int n = across * 16 / (blocks + 2 * AROUND);
      int[] out = new int[n * n];
      for (int i = 0; i < out.length; i++) {
         int row = (z - this.from) * n / 16 + i / n;
         int at = (x + AROUND) * n / 16 + i % n;
         if (row >= 0 && row < this.rows()) {
            int h = this.heights[row * this.wide + (this.painted ? at : at >> 1)];
            out[i] = this.painted ? h : h >>> (at & 1) * 16 & (this.crowns ? CROWN - 1 : 0xFFFF);
         }
      }

      return out;
   }

   public static int squares(int side) {
      return Math.min(SQUARES, side);
   }

   public int[] air(int side) {
      int had = (int)Math.round(Math.sqrt(this.air.length / 2.0));
      int step = had / side;
      if (step < 2) {
         return this.air;
      }

      int[] out = new int[side * side * 2];
      for (int i = 0; i < side * side; i++) {
         int at = (i / side * step + step / 2) * had + i % side * step + step / 2;
         out[i * 2] = this.air[at * 2];
         out[i * 2 + 1] = this.air[at * 2 + 1];
      }

      return out;
   }

   public static int biome(int square) {
      return (square & NO_BIOME) == NO_BIOME ? -1 : square & NO_BIOME;
   }

   public int among(int pixel) {
      return this.painted && !wet(pixel) ? pixel & ~(WALL << 24) : pixel;
   }

   static int fog(int rgb, double strength) {
      return rgb >> 16 & 255 | rgb & 0xFF00 | (rgb & 255) << 16 | (int)Math.round(strength * 255.0) << 24;
   }

   static int hue(float[] of, int at) {
      int out = 0xFF000000;
      for (int k = 0; k < 3; k++) {
         out |= (int)Math.min(255, Math.round(of[at + k] * 127.5F)) << k * 8;
      }

      return out;
   }

   public int rows() {
      return this.heights.length / this.wide;
   }

   public int highest() {
      int most = 0;
      for (int h : this.heights) {
         most = Math.max(most, this.painted ? h & 0xFFFF : this.crowns ? Math.max(h & CROWN - 1, h >>> 16 & CROWN - 1) : Math.max(h & 0xFFFF, h >>> 16));
      }

      return (most >> 4) + 1 + LOW;
   }

   long bytes() {
      return (this.pixels.length + this.heights.length + this.air.length + this.squares.length) * 4L;
   }

   static int flow(int water) {
      return (water & RUNS) != 0 ? water >> 11 & 15 : 0;
   }

   static final int EAST = 1;
   static final int SOUTH = 3;

   static int flow(int east, int south) {
      return east == 0 && south == 0 ? 0 : EAST + (int)Math.floorMod(Math.round(Math.atan2(south, east) / (Math.PI / 4.0)), 8L);
   }

   static int land(int tall, int kind) {
      return Math.max(1, Math.min(0xFFFF, tall - LOW * 16)) | kind << 24;
   }

   static int water(int height, int near, int deep, int light, boolean falls, int shore, int flow) {
      return Math.max(1, Math.min(511, height - LOW)) | near << 9 | (flow > 0 ? RUNS | flow << 11 : far(shore)) | Math.max(1, Math.min(255, deep)) << 16
         | (light | (falls ? FALLS : 0)) << 24;
   }

   private static int far(int shore) {
      int s = Math.min(127, shore);
      return (s & 15) << 11 | s >> 4 << 29;
   }

   double shore(int p) {
      if (!this.painted) {
         return (p & RUNS) != 0 ? -1.0 : (p >> 11 & 15 | p >>> 29 << 4) / (double)Daylight.STEP;
      }

      int near = p >> 9 & 63;
      return near < OUT ? near / 4.0 : OUT / 4.0 + ((near - OUT) * 16 + (p >> 15 & 1 | p >>> 29 << 1)) / 16.0;
   }

   static int painted(int height, int shore, int deep, int open, int light, boolean falls) {
      int wide = Math.min(15, open);
      int near = shore * 4 / Daylight.STEP;
      if (near >= OUT) {
         int more = Math.min((64 - OUT) * 16 - 1, (shore * 16 - OUT * 4 * Daylight.STEP) / Daylight.STEP);
         near = OUT + (more >> 4);
         wide = more & 15;
      }

      return Math.max(1, Math.min(511, height - LOW)) | near << 9 | (wide & 1) << 15 | Math.max(1, Math.min(127, deep)) << 16
         | (light | (falls ? FALLS : 0) | wide >> 1 << 5) << 24;
   }

   static double high(int p) {
      return wet(p) ? (p & 511) + LOW : (p & 0xFFFF) / 16.0 + LOW;
   }

   static boolean side(int p) {
      return !wet(p) && (p >> 24 & WALL) != 0;
   }

   static boolean eastSide(int p) {
      return side(p) && (p >> 24 & EAST_WALL) == EAST_WALL;
   }

   private static boolean wet(int p) {
      return (p >> 16 & 255) != 0;
   }

   static int[] rows(int[] pixels, int z, int blocks, int px, Style style, int landZ, int deep) {
      int rise = (int)Math.round(style.get(Style.LEAN) * 64.0 * px);
      int n = blocks * px;
      int first = blocks;
      int last = 0;
      for (int i = 0; i < pixels.length; i++) {
         int p = pixels[i];
         if (p != 0) {
            int low = wet(p) ? (p & 511) << 4 : p & 0xFFFF;
            int along = i / n * 64 + 32;
            first = Math.min(first, shown(along, low, rise, px));
            last = Math.max(last, shown(along, wet(p) ? low | 15 : low, rise, px) + 1);
         }
      }

      int from = Math.floorDiv(Math.max(first - AROUND, landZ - z), STEP) * STEP;
      int to = -Math.floorDiv(-Math.min(last + AROUND, landZ + deep - z), STEP) * STEP;
      return new int[]{from, Math.max(from + STEP, to)};
   }

   private static int shown(int along, int high, int rise, int px) {
      return Math.floorDiv(along + ((high + (LOW - Painter.SEA) * 16) * rise >> 4), 64 * px);
   }

   static LiveLand of(int[] pixels, int[] air, int[] squares, Land l, int x, int z, int blocks, int px, Style style) {
      if (!style.casts()) {
         return new LiveLand(pixels, new int[0], blocks + 2 * AROUND, 0, air, squares, lights(style));
      } else if (style.isOwnBare()) {
         return hanging(pixels, air, squares, l, x, z, blocks, rows(pixels, z, blocks, px, style, l.z, l.deep), lights(style));
      }

      int[] rows = rows(pixels, z, blocks, px, style, l.z, l.deep);
      int from = rows[0];
      int to = rows[1];
      int across = blocks + 2 * AROUND;
      int wide = across / 2;
      int[] heights = new int[wide * (to - from)];
      boolean crowns = style.get(Style.PATH_LIGHT) > 0.0;
      for (int row = Math.max(0, l.z - z - from); row < Math.min(to - from, l.z + l.deep - z - from); row++) {
         int at = (z + from + row - l.z) * l.wide + x - AROUND - l.x;
         for (int k = 0; k < across; k++) {
            int h = l.height[at + k];
            if (h != Land.NOTHING) {
               heights[row * wide + (k >> 1)] |= (crowns ? column(h, (l.top[at + k] & Surface.LEAVES) != 0) : (h - LOW) * 16) << (k & 1) * 16;
            }
         }
      }

      return new LiveLand(pixels, heights, wide, from, air, squares, new int[0], crowns);
   }

   private static int column(int high, boolean leaves) {
      return Math.min(CROWN - 1, (high - LOW) * 16) | (leaves ? CROWN : 0);
   }

   private static int[] lights(Style bare) {
      return bare.isOwnBare() ? LiveNumbers.lights(bare.own()) : new int[0];
   }

   private static LiveLand hanging(int[] pixels, int[] air, int[] squares, Land l, int x, int z, int blocks, int[] rows, int[] lights) {
      LiveLand out = new LiveLand(pixels, new int[(blocks + 2 * AROUND) * (rows[1] - rows[0])], blocks + 2 * AROUND, rows[0], air, squares, lights);
      int chunks = l.wide >> 4;
      for (int cz = Math.max(0, z + rows[0] - l.z >> 4); cz < Math.min(l.deep, z + rows[1] - l.z) >> 4; cz++) {
         for (int cx = x - AROUND - l.x >> 4; cx < x + blocks + AROUND - l.x + 15 >> 4; cx++) {
            int from = cz * 16 * l.wide + cx * 16;
            out.put(l.sides[cz * chunks + cx], l.x + cx * 16 - x, l.z + cz * 16 - z, i -> l.ground[from + (i >> 4) * l.wide + (i & 15)],
               i -> (l.top[from + (i >> 4) * l.wide + (i & 15)] & Surface.LEAVES) != 0);
         }
      }

      return out;
   }

   private void put(Sides.Chunk c, int dx, int dz, java.util.function.IntUnaryOperator ground, java.util.function.IntPredicate leaves) {
      int run = 0;
      for (int row = 15; row >= 0; row--) {
         for (int k = 0; k < 16; k++) {
            int i = row * 16 + k;
            int end = run + (c == null ? 0 : c.count[i] & 255);
            int at = dx + AROUND + k;
            if (at >= 0 && at < this.wide) {
               int g = ground.applyAsInt(i);
               this.heights[(dz - this.from + row) * this.wide + at] = g == Land.NOTHING ? 0 : (g - LOW) * 16 | Daylight.hangs(c, run, end, g, leaves.test(i)) << 16;
            }

            run = end;
         }
      }
   }

   LiveLand with(int[] pixels, int[] air, int[] squares) {
      return new LiveLand(pixels, this.heights, this.wide, this.from, air, squares, this.lights, this.crowns);
   }

   LiveLand with(int[] pixels, int from, int to) {
      int[] out = new int[this.wide * (to - from)];
      int first = Math.max(from, this.from);
      int last = Math.min(to, this.from + this.rows());
      if (first < last) {
         System.arraycopy(this.heights, (first - this.from) * this.wide, out, (first - from) * this.wide, (last - first) * this.wide);
      }

      return new LiveLand(pixels, out, this.wide, from, this.air, this.squares, this.lights, this.crowns);
   }

   void put(Surface s, Sides.Chunk c, int dx, int dz) {
      if (this.painted) {
         this.put(c, dx, dz, i -> s == null || !s.drawn(i) ? Land.NOTHING : Land.ground(s, i), i -> (s.top[i] & Surface.LEAVES) != 0);
         return;
      }

      for (int i = 0; i < 256; i++) {
         int at = dx + AROUND + (i & 15);
         if (at >= 0 && at < this.wide * 2) {
            int to = (dz - this.from + (i >> 4)) * this.wide + (at >> 1);
            int h = s == null || !s.drawn(i) ? 0 : this.crowns ? column(Land.height(s, i), (s.top[i] & Surface.LEAVES) != 0) : (Land.height(s, i) - LOW) * 16;
            this.heights[to] = this.heights[to] & ~(0xFFFF << (at & 1) * 16) | h << (at & 1) * 16;
         }
      }
   }

   LiveLand half(int[] from, int size, int[] argb) {
      int n = size / 2;
      int[] out = new int[n * n];
      for (int z = 0; z < n; z++) {
         for (int x = 0; x < n; x++) {
            int at = z * 2 * size + x * 2;
            int wet = 0;
            int land = 0;
            for (int k = 0; k < 4; k++) {
               int i = at + (k >> 1) * size + (k & 1);
               wet += from[i] != 0 && wet(this.pixels[i]) ? 1 : 0;
               land += from[i] != 0 && !wet(this.pixels[i]) ? 1 : 0;
            }

            if (wet + land > 0) {
               out[z * n + x] = this.four(from, size, at, wet >= land, Math.max(wet, land), argb, z * n + x);
            }
         }
      }

      boolean keep = this.heights.length == 0 || this.painted && this.wide * 512 <= FINE * n * (512 + 2 * AROUND);
      return new LiveLand(out, keep ? this.heights : this.lower(), keep ? this.wide : this.wide / 2, this.from, this.air.length > n * n * 2 ? this.fewer() : this.air,
         this.squares.length > n * n ? new int[0] : this.squares, this.lights, this.crowns);
   }

   private int[] fewer() {
      int side = (int)Math.round(Math.sqrt(this.air.length / 2.0));
      int n = side / 2;
      int[] out = new int[n * n * 2];
      for (int i = 0; i < n * n; i++) {
         for (int k = 3; k >= 0; k--) {
            int at = (i / n * 2 + (k >> 1)) * side + i % n * 2 + (k & 1);
            if (this.air[at * 2 + 1] != 0) {
               out[i * 2] = this.air[at * 2];
               out[i * 2 + 1] = this.air[at * 2 + 1];
            }
         }
      }

      return out;
   }

   private int four(int[] from, int size, int at, boolean water, int many, int[] argb, int to) {
      int all = 0;
      int r = 0;
      int g = 0;
      int b = 0;
      int high = 0;
      int deep = 0;
      int light = 0;
      int near = 0;
      int wide = 0;
      int out = 0;
      int still = 0;
      int foam = 0;
      int sunny = 0;
      int[] marks = new int[3];
      for (int k = 0; k < 4; k++) {
         int i = at + (k >> 1) * size + (k & 1);
         int p = this.pixels[i];
         if (from[i] == 0 || !this.painted && wet(p) != water) {
            continue;
         }

         int sun = this.lightOn(p);
         all++;
         r += (from[i] >> 16 & 255) * (sun & 1023);
         g += (from[i] >> 8 & 255) * (sun >> 10 & 1023);
         b += (from[i] & 255) * (sun >> 20);
         if (wet(p) != water) {
            continue;
         }

         high += water ? p & 511 : p & 0xFFFF;
         deep += p >> 16 & (this.painted ? FOAM - 1 : 255);
         foam += this.painted && water ? p >> 23 & 1 : 0;
         near = Math.max(near, water ? p >> 9 & (this.painted ? 63 : 3) : 0);
         int open = p >> 15 & 1 | p >>> 29 << 1;
         wide = Math.max(wide, open);
         if (this.painted) {
            out = Math.max(out, (p >> 9 & 63) << 4 | open);
         } else if (water && (p & RUNS) == 0) {
            out += p >> 11 & 15 | p >>> 29 << 4;
            still++;
         }

         light = Math.max(light, p >> 24 & 15);
         sunny += p >>> 31;
         for (int m = 0; m < 3; m++) {
            marks[m] += p >> 28 + m & 1;
         }
      }

      int kind = light;
      for (int m = 0; m < 3; m++) {
         kind |= marks[m] * 2 > many ? 16 << m : 0;
      }

      kind |= !water && sunny * 2 >= many && (this.painted || (kind & WALL) != 0) ? SUNNY : 0;
      if (this.painted && !water) {
         kind &= ~WALL;
      }

      int on = this.lightOn(water ? 1 << 16 : kind << 24);
      argb[to] = 0xFF000000 | Math.min(255, r / (all * (on & 1023))) << 16 | Math.min(255, g / (all * (on >> 10 & 1023))) << 8 | Math.min(255, b / (all * (on >> 20)));

      if (water && this.painted) {
         wide = near >= OUT ? out & 15 : wide;
         return high / many | near << 9 | (wide & 1) << 15 | (deep / many | (foam * 2 > many ? FOAM : 0)) << 16 | (kind & 31 | wide >> 1 << 5) << 24;
      }

      return water ? high / many | near << 9 | (still == 0 ? RUNS : far(out / still)) | deep / many << 16 | (kind & (FALLS | 15)) << 24 : high / many | kind << 24;
   }

   private int lightOn(int p) {
      return this.lights.length == 0 ? 1 | 1 << 10 | 1 << 20 : wet(p) ? 512 | 512 << 10 | 512 << 20 : this.lights[p >> 28 & 3];
   }

   private int[] lower() {
      if (this.painted) {
         return this.lowerHanging();
      }

      int across = this.wide * 2;
      int rows = this.rows() / 2;
      int w = this.wide / 2;
      int[] out = new int[w * rows];
      for (int z = 0; z < rows; z++) {
         for (int x = 0; x < across / 2; x++) {
            int sum = 0;
            int many = 0;
            int leaves = 0;
            for (int k = 0; k < 4; k++) {
               int h = this.heights[(z * 2 + (k >> 1)) * this.wide + x] >>> (k & 1) * 16 & 0xFFFF;
               leaves += this.crowns ? h >> 15 : 0;
               h = this.crowns ? h & CROWN - 1 : h;
               sum += h;
               many += h != 0 ? 1 : 0;
            }

            out[z * w + (x >> 1)] |= many == 0 ? 0 : (sum / many | (this.crowns && leaves * 2 >= many ? CROWN : 0)) << (x & 1) * 16;
         }
      }

      return out;
   }

   private int[] lowerHanging() {
      int w = this.wide / 2;
      int rows = this.rows() / 2;
      int[] out = new int[w * rows];
      for (int i = 0; i < out.length; i++) {
         int sum = 0;
         int many = 0;
         int over = 0;
         int gap = 0;
         int hang = 0;
         for (int k = 0; k < 4; k++) {
            int h = this.heights[(i / w * 2 + (k >> 1)) * this.wide + i % w * 2 + (k & 1)];
            sum += h & 0xFFFF;
            many += (h & 0xFFFF) != 0 ? 1 : 0;
            over += h >> 16 & 255;
            gap += h >>> 24;
            hang += h >>> 16 != 0 ? 1 : 0;
         }

         out[i] = many == 0 ? 0 : sum / many | (hang * 2 < many ? 0 : over / hang << 16 | gap / hang << 24);
      }

      return out;
   }

   byte[] write() {
      ByteArrayOutputStream names = new ByteArrayOutputStream();
      int[] squares = this.named(names);
      byte[] out = new byte[HEAD + (this.pixels.length + this.heights.length + this.air.length + squares.length) * 4 + names.size()];
      put(out, 0, this.from);
      put(out, 4, this.wide);
      put(out, 8, this.air.length);
      for (int i = 0; i < this.lights.length; i++) {
         put(out, 12 + i * 4, this.lights[i]);
      }

      if (this.crowns) {
         put(out, 16, 1);
      }

      put(out, 28, squares.length);
      put(out, 32, names.size());

      split(this.pixels, out, HEAD);
      split(this.heights, out, HEAD + this.pixels.length * 4);
      split(this.air, out, HEAD + (this.pixels.length + this.heights.length) * 4);
      split(squares, out, HEAD + (this.pixels.length + this.heights.length + this.air.length) * 4);
      System.arraycopy(names.toByteArray(), 0, out, out.length - names.size(), names.size());
      return out;
   }

   private int[] named(ByteArrayOutputStream names) {
      List<Integer> found = new ArrayList<>();
      int[] out = new int[this.squares.length];
      int before = -1;
      int at = 0;
      for (int i = 0; i < out.length; i++) {
         int b = this.squares[i] & NO_BIOME;
         if (b != before) {
            before = b;
            at = b == NO_BIOME ? NO_BIOME : found.indexOf(b);
            if (at < 0) {
               at = found.size();
               found.add(b);
            }
         }

         out[i] = this.squares[i] & ~NO_BIOME | at;
      }

      try (DataOutputStream to = new DataOutputStream(names)) {
         for (int b : found) {
            String name = BiomeIndex.name(b);
            to.writeUTF(name == null ? "" : name);
         }

         while (to.size() % 4 != 0) {
            to.writeByte(0);
         }
      } catch (IOException e) {
         throw new UncheckedIOException(e);
      }

      return out;
   }

   private static int[] numbered(int[] squares, byte[] b, int from, int many) {
      List<Integer> found = new ArrayList<>();
      try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(b, from, many))) {
         while (in.available() > 3) {
            String name = in.readUTF();
            found.add(name.isEmpty() ? NO_BIOME : BiomeIndex.of(name) & NO_BIOME);
         }
      } catch (IOException e) {
         return null;
      }

      for (int i = 0; i < squares.length; i++) {
         int at = squares[i] & NO_BIOME;
         if (at != NO_BIOME && at >= found.size()) {
            return null;
         }

         squares[i] = squares[i] & ~NO_BIOME | (at == NO_BIOME ? NO_BIOME : found.get(at));
      }

      return squares;
   }

   private static final int HEAD = 36;

   static LiveLand read(byte[] b, int many) {
      if (b.length % 4 != 0 || b.length < HEAD) {
         return null;
      }

      int wide = take(b, 4);
      int air = take(b, 8);
      int squares = take(b, 28);
      int names = take(b, 32);
      int heights = (b.length - HEAD - names) / 4 - many - air - squares;
      if (wide <= 0 || air < 0 || squares < 0 || names < 0 || heights < 0 || heights % wide != 0) {
         return null;
      }

      int[] land = numbered(join(b, HEAD + (many + heights + air) * 4, squares), b, b.length - names, names);
      return land == null ? null : new LiveLand(join(b, HEAD, many), join(b, HEAD + many * 4, heights), wide, take(b, 0), join(b, HEAD + (many + heights) * 4, air), land,
         take(b, 12) == 0 ? new int[0] : new int[]{take(b, 12), take(b, 16), take(b, 20), take(b, 24)}, take(b, 12) == 0 && take(b, 16) == 1);
   }

   private static void put(byte[] b, int at, int v) {
      for (int k = 0; k < 4; k++) {
         b[at + k] = (byte)(v >> k * 8);
      }
   }

   private static int take(byte[] b, int at) {
      return b[at] & 255 | (b[at + 1] & 255) << 8 | (b[at + 2] & 255) << 16 | b[at + 3] << 24;
   }

   private static void split(int[] v, byte[] out, int at) {
      int n = v.length;
      for (int i = 0; i < n; i++) {
         out[at + i] = (byte)v[i];
         out[at + n + i] = (byte)(v[i] >> 8);
         out[at + n * 2 + i] = (byte)(v[i] >> 16);
         out[at + n * 3 + i] = (byte)(v[i] >> 24);
      }
   }

   private static int[] join(byte[] b, int at, int n) {
      int[] out = new int[n];
      for (int i = 0; i < n; i++) {
         out[i] = b[at + i] & 255 | (b[at + n + i] & 255) << 8 | (b[at + n * 2 + i] & 255) << 16 | b[at + n * 3 + i] << 24;
      }

      return out;
   }

   @Override
   public boolean equals(Object o) {
      return o instanceof LiveLand l && this.from == l.from && this.wide == l.wide && Arrays.equals(this.pixels, l.pixels) && Arrays.equals(this.heights, l.heights)
         && Arrays.equals(this.air, l.air) && Arrays.equals(this.squares, l.squares) && Arrays.equals(this.lights, l.lights);
   }

   @Override
   public int hashCode() {
      return Arrays.hashCode(this.pixels) * 31 + Arrays.hashCode(this.heights);
   }
}
