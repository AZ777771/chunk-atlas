package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HeightTintTest {
   private static int grass(int y, boolean tint) {
      Surface s = new Surface(5);
      for (int i = 0; i < 25; i++) {
         s.top[i] = Surface.top(Look.of(0x7FB238, 255, Look.TINT_NONE, 0L, 0));
         s.height[i] = (short)y;
      }

      Shader.Options o = new Shader.Options(Shader.SHADE_SOFT, true, false, tint, false, false, false, 1, 0x3F76E4, (b, k) -> 0xFFFFFF, Shader.RAMP_NONE);
      return Shader.shade(s, 1, o, new int[9])[4] & 0xFFFFFF;
   }

   @Test
   void factorIsCentredOnSeaLevel() {
      assertEquals(0.75, Shader.heightFactor(-64), 1e-9);
      assertEquals(0.75, Shader.heightFactor(-33), 1e-9);
      assertEquals(1.0 - 0.25 * 63 / 96.0, Shader.heightFactor(0), 1e-9);
      assertEquals(1.0, Shader.heightFactor(63), 1e-9);
      assertEquals(1.25, Shader.heightFactor(159), 1e-9);
      assertEquals(1.25, Shader.heightFactor(320), 1e-9);
      assertEquals(1.0 + 0.25 * 37 / 96.0, Shader.heightFactor(100), 1e-9);
   }

   @Test
   void tintOffIsTheUntintedColour() {
      assertEquals(grass(64, false), grass(120, false));
      assertEquals(0x7BB62A, grass(64, false));
   }

   @Test
   void oneGrassColourAtY64AndY120() {
      int base = grass(64, false);
      assertEquals(scale(base, Shader.heightFactor(64)), grass(64, true));
      assertEquals(scale(base, Shader.heightFactor(120)), grass(120, true));
   }

   private static int scale(int c, double f) {
      int r = (int)Math.min(255, Math.max(0, Math.round((c >> 16 & 255) * f)));
      int g = (int)Math.min(255, Math.max(0, Math.round((c >> 8 & 255) * f)));
      int b = (int)Math.min(255, Math.max(0, Math.round((c & 255) * f)));
      return r << 16 | g << 8 | b;
   }
}
