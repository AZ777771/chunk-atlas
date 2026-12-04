package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ShaderTest {
   private static final long STONE = Look.of(0x8A8A8A, 255, Look.TINT_NONE, 0L, 0);
   private static final long LEAF = Look.of(0x808080, 255, Look.TINT_FOLIAGE, Look.LEAVES, 0);
   private static final long GRASS = Look.of(0x939393, 255, Look.TINT_GRASS, 0L, 0);
   private static final long GLOWSTONE = Look.of(0xC0A060, 255, Look.TINT_NONE, 0L, 15);
   private static final long LAVA = Look.of(0xD45A12, 255, Look.TINT_NONE, Look.LAVA, 15);
   private static final long LILY = Look.of(0x40802A, 160, Look.TINT_NONE, Look.CLEAR, 0);
   private static final long FLOWER = Look.of(0xE04030, 90, Look.TINT_NONE, Look.COVER | Look.PLANT, 0);

   private static Surface land(int side, boolean gaps) {
      long[] grounds = {GRASS, STONE, LEAF, GLOWSTONE, LAVA};
      Random r = new Random(11);
      Surface s = new Surface(side);
      for (int z = 0; z < side; z++) {
         for (int x = 0; x < side; x++) {
            int i = z * side + x;
            int h = (int)(70 + 12 * Math.sin(x / 9.0) + 9 * Math.cos(z / 7.0)) + r.nextInt(3);
            int kind = r.nextInt(12);
            long g = grounds[kind < 6 ? 0 : kind < 8 ? 1 : kind < 10 ? 2 : kind - 7];
            boolean wet = h < 62;
            boolean plant = r.nextInt(5) == 0;
            if (gaps && (x >> 4) + (z >> 4) * 3 == 5) {
               continue;
            }

            s.top[i] = Surface.top(g) | (plant ? Surface.plantMark(FLOWER, wet) : 0);
            s.height[i] = (short)(wet ? 62 : h + (g == LEAF ? 5 : 0));
            s.depth[i] = (byte)(wet ? h < 52 ? 255 : 62 - h : 0);
            s.biome[i] = (short)((x / 20 + z / 20) % 3);
            s.light[i] = (byte)r.nextInt(16);
            if (plant) {
               s.cover[i] = Surface.cover(wet ? LILY : FLOWER, wet);
            }
         }
      }

      return s;
   }

   private static int tint(int biome, int kind) {
      return kind == Look.TINT_WATER ? 0x3F76E4 - biome * 0x10 : (kind == Look.TINT_GRASS ? 0x91BD59 : 0x77AB2F) + biome * 0x080400;
   }

   @Test
   void picturesAreUnchanged() {
      int hash = 0;
      for (int mode = 0; mode < 512; mode++) {
         Surface s = land(48, (mode & 1) != 0);
         Shader.Options o = new Shader.Options(mode >> 1 & 3, (mode & 8) == 0, (mode & 16) == 0, (mode & 32) != 0, (mode & 64) != 0, (mode & 128) != 0,
            mode % 7 == 0, mode % 5 == 0 ? 4 : 1, 0xB0B0B0, ShaderTest::tint, mode % 3 == 0 ? mode / 3 % 3 : 0, (mode & 256) != 0);
         hash = hash * 31 + Arrays.hashCode(Shader.shade(s, mode % 3, o, new int[(48 - mode % 3 * 2) * (48 - mode % 3 * 2)]));
      }

      assertEquals(BEFORE, hash);
   }

   private static final int BEFORE = 209361918;
}
