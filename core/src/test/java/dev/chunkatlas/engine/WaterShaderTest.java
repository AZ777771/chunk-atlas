package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class WaterShaderTest {
   private static final int N = 1024;
   private static WaterShader shader;
   private static int[] patterns;

   @BeforeAll
   static void read() throws Exception {
      shader = WaterShader.read();
      patterns = Motion.patterns(Style.shipped("trailer"));
   }

   private static int[] sea() {
      int[] mask = new int[N * N];
      for (int i = 0; i < mask.length; i++) {
         double away = Math.hypot(i % N % 200 - 100, i / N % 200 - 100) / 2.0 - 10.0;
         mask[i] = i % N < 40 ? Motion.FALLING | 1 << 24 : away <= 0.0 ? 0 : Motion.WATER | (int)Math.min(96.0, away * 8.0) << 8 | (int)Math.min(72.0, away * 2.0) << 16 | 25 << 24;
      }

      return mask;
   }

   private static int[] blue() {
      int[] argb = new int[N * N];
      for (int i = 0; i < argb.length; i++) {
         argb[i] = 0xFF3060B0 + (i * 7919 >> 4 & 7);
      }

      return argb;
   }

   private static int[] at(int[] mask, int place, int step) {
      int[] out = blue();
      shader.draw(blue(), mask, patterns, N, place, step, 1.0F, out);
      return out;
   }

   private static double far(int a, int b) {
      return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255));
   }

   private static double change(int[] a, int[] b) {
      double sum = 0.0;
      for (int i = 0; i < a.length; i++) {
         sum += far(a[i], b[i]);
      }

      return sum / a.length;
   }

   @Test
   void theLastStepLeadsToTheFirst() {
      int[] mask = sea();
      int[] first = at(mask, 7, 0);
      double same = change(first, at(mask, 7, Motion.STEPS));
      assertTrue(same < 0.01, "a whole loop on: " + same);
      double most = 0.0;
      for (int step = 100; step < 110; step++) {
         double c = change(at(mask, 7, step), at(mask, 7, step + 1));
         assertTrue(c > 0.5, "step " + step + " moves: " + c);
         most = Math.max(most, c);
      }

      double back = change(at(mask, 7, Motion.STEPS - 1), first);
      assertTrue(back > 0.5 && back < most * 1.2, back + " against " + most);
   }

   @Test
   void onlyWaterChanges() {
      int[] mask = sea();
      int[] still = blue();
      int[] moved = at(mask, 0, 33);
      int changed = 0;
      for (int i = 0; i < still.length; i++) {
         assertTrue(mask[i] != 0 || moved[i] == still[i]);
         changed += moved[i] != still[i] ? 1 : 0;
      }

      assertTrue(changed > N * N / 4, changed + " pixels");
      int[] off = blue();
      assertEquals(0, shader.draw(blue(), mask, patterns, N, 0, 33, 0.0F, off));
      assertArrayEquals(still, off);
   }

   @Test
   void neighboursMeet() {
      int[] mask = new int[N * N];
      Arrays.fill(mask, Motion.WATER | 70 << 8 | 4 << 16 | 25 << 24);
      for (int rx = 0; rx < Motion.REPEAT; rx++) {
         int[] here = at(mask, Motion.place(rx, 4), 50);
         int[] east = at(mask, Motion.place(rx + 1, 4), 50);
         int[] south = at(mask, Motion.place(4, rx), 50);
         int[] farther = at(mask, Motion.place(4, rx + 1), 50);
         double inside = 0.0;
         double across = 0.0;
         for (int i = 0; i < N; i++) {
            inside += (far(here[i * N + 501], here[i * N + 502]) + far(south[501 * N + i], south[502 * N + i])) / N;
            across += (far(here[i * N + N - 1], east[i * N]) + far(south[(N - 1) * N + i], farther[i])) / N;
         }

         assertTrue(across < inside * 1.5 + 2.0, rx + ": " + across + " against " + inside);
      }
   }
}
