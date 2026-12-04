package dev.chunkatlas.engine;

import java.util.Arrays;

final class Air {
   static final int REACH = 28;
   private static final int SIZE = 2;
   private int size = SIZE;
   private static final int AWAY = 3;
   private static final float MANY = (float)Math.pow(2 * AWAY + 1, 4);
   private static final int MOST = 870;
   private static final float TINT = 250.0F;
   private static final int FOG = 0;
   private static final int DEEP = 1;
   private static final int LIGHT = 2;
   private static final int HAZE = 3;

   private int across;
   int[] fog = new int[0];
   int[] haze;
   int[] deep;
   float[] tint;

   private final long[][] sums = new long[4][0];
   private final long[][] own = new long[4][0];
   private boolean[] known = new boolean[0];
   private long[] other = new long[0];
   private LookColours look;
   private Style style;

   int at(int x, int z) {
      return (z >> this.size) * this.across + (x >> this.size);
   }

   void blend(Land land, LookColours look, Style style, int from, int to) {
      if (look != this.look || style != this.style) {
         this.look = look;
         this.style = style;
         Arrays.fill(this.known, false);
      }

      this.size = land.scale >> SIZE > 0 ? 0 : SIZE;
      this.across = land.wide >> this.size;
      int n = this.across * this.across;
      if (this.fog.length < n) {
         this.fog = new int[n];
         this.haze = new int[n];
         this.deep = new int[n];
         this.tint = new float[n * 3];
         this.other = new long[n];
         for (int k = 0; k < 4; k++) {
            this.sums[k] = new long[n];
         }
      }

      int first = Math.max(0, from - REACH >> this.size);
      int last = Math.min(land.deep >> this.size, to + REACH + 3 >> this.size);
      int one = this.biome(land, 0, first);
      boolean same = true;
      boolean blended = this.size > 0;
      for (int z = first; z < last; z++) {
         for (int x = 0; x < this.across; x++) {
            int b = this.biome(land, x, z);
            same &= b == one;
            for (int k = 0; k < 4; k++) {
               this.sums[k][z * this.across + x] = this.own[k][b];
            }
         }
      }

      for (int k = 0; k < 4 && blended && !same; k++) {
         for (int twice = 0; twice < 2; twice++) {
            this.alongX(this.sums[k], this.other, first, last);
            this.alongZ(this.other, this.sums[k], first, last);
         }
      }

      float share = same || !blended ? 1.0F : 1.0F / MANY;
      for (int i = first * this.across; i < last * this.across; i++) {
         this.fog[i] = colour(this.sums[FOG][i], share);
         this.deep[i] = colour(this.sums[DEEP][i], share);
         this.haze[i] = Math.round(part(this.sums[HAZE][i], 0) * share * (4096.0F / MOST));
         for (int k = 0; k < 3; k++) {
            this.tint[i * 3 + k] = part(this.sums[LIGHT][i], k) * share / TINT;
         }
      }
   }

   private int biome(Land land, int x, int z) {
      int b = land.biome[((z << this.size) + this.size) * land.wide + (x << this.size) + this.size];
      int i = b + 1;
      if (i >= this.known.length) {
         this.known = Arrays.copyOf(this.known, i + 64);
         for (int k = 0; k < 4; k++) {
            this.own[k] = Arrays.copyOf(this.own[k], i + 64);
         }
      }

      if (!this.known[i]) {
         this.known[i] = true;
         int fog = this.look.fog(b);
         int deep = this.look.waterFog(b);
         double[] light = this.look.shade(this.style, b);
         this.own[FOG][i] = three((fog >> 16 & 255) * 3, (fog >> 8 & 255) * 3, (fog & 255) * 3);
         this.own[DEEP][i] = three((deep >> 16 & 255) * 3, (deep >> 8 & 255) * 3, (deep & 255) * 3);
         this.own[LIGHT][i] = three(light[0] * TINT, light[1] * TINT, light[2] * TINT);
         this.own[HAZE][i] = three(this.look.haze(this.style, b) * MOST, 0.0, 0.0);
      }

      return i;
   }

   private static long three(double a, double b, double c) {
      return Math.min(MOST, Math.round(a)) | Math.min(MOST, Math.round(b)) << 21 | Math.min(MOST, Math.round(c)) << 42;
   }

   private static int part(long three, int which) {
      return (int)(three >>> which * 21) & 0x1FFFFF;
   }

   private static int colour(long three, float share) {
      return Math.round(part(three, 0) * share / 3.0F) << 16 | Math.round(part(three, 1) * share / 3.0F) << 8 | Math.round(part(three, 2) * share / 3.0F);
   }

   private void alongX(long[] from, long[] to, int first, int last) {
      int w = this.across;
      for (int z = first; z < last; z++) {
         int at = z * w;
         long sum = 0L;
         for (int x = -AWAY; x < w; x++) {
            sum += x + AWAY < w ? from[at + x + AWAY] : 0L;
            sum -= x - AWAY - 1 >= 0 ? from[at + x - AWAY - 1] : 0L;
            if (x >= 0) {
               to[at + x] = sum;
            }
         }
      }
   }

   private void alongZ(long[] from, long[] to, int first, int last) {
      int w = this.across;
      for (int z = first; z < last; z++) {
         for (int x = 0; x < w; x++) {
            to[z * w + x] = 0L;
         }

         for (int k = Math.max(first, z - AWAY); k <= Math.min(last - 1, z + AWAY); k++) {
            for (int x = 0; x < w; x++) {
               to[z * w + x] += from[k * w + x];
            }
         }
      }
   }
}
