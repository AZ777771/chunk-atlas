package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class PlantsTest {
   private static final long GRASS = Look.of(0x7FB238, 255, Look.TINT_GRASS, 0L, 0);
   private static final long POPPY = Look.of(0xC02020, 128, Look.TINT_NONE, Look.COVER | Look.PLANT, 0);
   private static final long TALL_GRASS = Look.of(0x6AA030, 128, Look.TINT_GRASS, Look.COVER | Look.PLANT, 0);
   private static final long SAPLING = Look.of(0x3E7A2A, 128, Look.TINT_NONE, Look.COVER | Look.PLANT, 0);
   private static final long WHEAT = Look.of(0xB8A04A, 128, Look.TINT_NONE, Look.COVER | Look.PLANT, 0);
   private static final long SNOW_LAYER = Look.of(0xF0FBFB, 255, Look.TINT_NONE, 0L, 0);
   private static final long TORCH = Look.of(0xE0B040, 128, Look.TINT_NONE, Look.COVER, 14);
   private static final int GREEN = 0x4C9B30;
   private static final int GROUND = multiply(0x7FB238, GREEN);

   private static Shader.Options options(boolean plants, int shading, boolean contours) {
      return new Shader.Options(shading, true, true, false, false, contours, false, 1, 0x3F76E4, (b, k) -> k == Look.TINT_GRASS ? GREEN : 0xFFFFFF,
         Shader.RAMP_NONE, plants);
   }

   private static int middle(long ground, long cover, boolean plants) {
      Surface s = new Surface(5);
      for (int i = 0; i < 25; i++) {
         s.top[i] = Surface.top(ground);
         s.height[i] = 64;
         s.biome[i] = 1;
      }

      s.top[12] |= Surface.plantMark(cover, false);
      s.cover[12] = Surface.cover(cover, false);
      return Shader.shade(s, 1, options(plants, Shader.SHADE_SOFT, false), new int[9])[4] & 0xFFFFFF;
   }

   @Test
   void poppyOnGrassIsThePoppyShownAndTheGrassHidden() {
      assertEquals(Shader.saturate(Shader.mix(GROUND, 0xC02020, 0.5), 1.15), middle(GRASS, POPPY, true));
      int hidden = middle(GRASS, POPPY, false);
      assertNotEquals(middle(GRASS, POPPY, true), hidden);
      Surface s = new Surface(5);
      for (int i = 0; i < 25; i++) {
         s.top[i] = Surface.top(GRASS);
         s.height[i] = 64;
         s.biome[i] = 1;
         s.cover[i] = i == 12 ? Surface.cover(POPPY, false) : 0;
      }

      assertEquals(Shader.shade(s, 1, options(false, Shader.SHADE_SOFT, false), new int[9])[4] & 0xFFFFFF, hidden);
   }

   @Test
   void tallGrassTakesTheBiomeTint() {
      int shown = middle(GRASS, TALL_GRASS, true);
      int untinted = middle(GRASS, Look.of(0x6AA030, 128, Look.TINT_NONE, Look.COVER | Look.PLANT, 0), true);
      assertNotEquals(untinted, shown);
      assertEquals(Shader.saturate(Shader.mix(GROUND, multiply(0x6AA030, GREEN), 0.5), 1.15), shown);
   }

   @Test
   void saplingAndCropAreDrawn() {
      assertEquals(Shader.saturate(Shader.mix(GROUND, 0x3E7A2A, 0.5), 1.15), middle(GRASS, SAPLING, true));
      assertEquals(Shader.saturate(Shader.mix(GROUND, 0xB8A04A, 0.5), 1.15), middle(GRASS, WHEAT, true));
   }

   @Test
   void snowLayerTorchAndRailAreNotPlants() {
      assertEquals(0, Surface.plantMark(Look.fromColour("minecraft:torch", 0xFFE0B040), false));
      assertEquals(0, Surface.plantMark(Look.fromColour("minecraft:rail", 0xFF808080), false));
      assertEquals(0, Surface.plantMark(Look.fromColour("minecraft:snow", 0xFFF0FBFB), false));
      assertEquals(0, Surface.plantMark(TORCH, false));
      assertEquals(0, Surface.plantMark(SNOW_LAYER, false));
      assertEquals(middle(GRASS, TORCH, false), middle(GRASS, TORCH, true));
      assertFalse(Look.plantName("minecraft:redstone_wire"));
      assertFalse(Look.plantName("minecraft:snow"));
      assertFalse(Look.plantName("minecraft:oak_sign"));
      assertTrue(Look.plantName("minecraft:poppy"));
      assertTrue(Look.plantName("minecraft:oak_sapling"));
      assertTrue(Look.plantName("minecraft:wheat"));
      assertTrue(Look.plantName("minecraft:tall_grass"));
      assertEquals(Surface.PLANT, Surface.plantMark(Look.fromColour("minecraft:short_grass", 0xFF6AA030), false));
   }

   @Test
   void plantUnderWaterIsLeftToTheWaterRule() {
      assertEquals(0, Surface.plantMark(POPPY, true));
      assertEquals(0, Surface.plantMark(Look.fromColour("minecraft:seagrass", 0xFF3A8A30), false));
   }

   @Test
   void plantsKeepTheGroundsHeightForShading() {
      Surface withPlants = new Surface(6);
      Surface painted = new Surface(6);
      for (int i = 0; i < 36; i++) {
         int h = 60 + (i % 6) * 2;
         withPlants.top[i] = Surface.top(GRASS) | Surface.plantMark(POPPY, false);
         withPlants.cover[i] = Surface.cover(POPPY, false);
         painted.top[i] = Surface.top(Look.of(Shader.mix(GROUND, 0xC02020, 0.5), 255, Look.TINT_NONE, 0L, 0));
         withPlants.height[i] = painted.height[i] = (short)h;
         withPlants.biome[i] = painted.biome[i] = 1;
      }

      int[] a = Shader.shade(withPlants, 1, options(true, Shader.SHADE_STRONG, false), new int[16]);
      int[] b = Shader.shade(painted, 1, options(true, Shader.SHADE_STRONG, false), new int[16]);
      assertTrue(java.util.Arrays.equals(a, b));
      assertNotEquals(a[0], Shader.saturate(Shader.mix(GROUND, 0xC02020, 0.5), 1.15) | 0xFF000000);
   }

   private static int[] stepped(int shading) {
      Surface s = new Surface(8);
      for (int i = 0; i < 64; i++) {
         s.top[i] = Surface.top(GRASS);
         s.height[i] = (short)(60 + (i % 8) * 2 + (i / 8) % 3 * 2);
         s.biome[i] = 1;
      }

      return Shader.shade(s, 1, options(false, shading, false), new int[36]);
   }

   private static int red(int argb) {
      return argb >> 16 & 255;
   }

   @Test
   void mediumShadingIsHalfwayBetweenSoftAndStrong() {
      int[] soft = stepped(Shader.SHADE_SOFT);
      int[] medium = stepped(Shader.SHADE_MEDIUM);
      int[] strong = stepped(Shader.SHADE_STRONG);
      int between = 0;
      for (int i = 0; i < soft.length; i++) {
         int lo = Math.min(red(soft[i]), red(strong[i]));
         int hi = Math.max(red(soft[i]), red(strong[i]));
         assertTrue(red(medium[i]) >= lo && red(medium[i]) <= hi);
         if (red(soft[i]) != red(strong[i])) {
            assertNotEquals(medium[i], soft[i]);
            assertNotEquals(medium[i], strong[i]);
            assertTrue(Math.abs(red(medium[i]) * 2 - red(soft[i]) - red(strong[i])) <= 4);
            between++;
         }
      }

      assertTrue(between > 0);
   }

   @Test
   void hiddenPicturesAreUnchanged() {
      long[] grounds = {GRASS, SNOW_LAYER, Look.of(0x8A8A8A, 255, Look.TINT_NONE, 0L, 0), Look.of(0x3E7A2A, 255, Look.TINT_FOLIAGE, Look.LEAVES, 0),
         Look.of(0xE8D8A0, 255, Look.TINT_NONE, 0L, 0)};
      long[] covers = {0L, POPPY, TALL_GRASS, SAPLING, WHEAT, TORCH, Look.of(0xA0D0E8, 80, Look.TINT_NONE, Look.CLEAR, 0)};
      int side = 40;
      Random r = new Random(7);
      Surface old = new Surface(side);
      Surface marked = new Surface(side);
      for (int i = 0; i < side * side; i++) {
         long g = grounds[r.nextInt(grounds.length)];
         long c = covers[r.nextInt(covers.length)];
         int h = 55 + r.nextInt(14);
         int wet = r.nextInt(6) == 0 ? 1 + r.nextInt(20) : 0;
         for (Surface s : new Surface[]{old, marked}) {
            s.top[i] = Surface.top(g);
            s.height[i] = (short)h;
            s.depth[i] = (byte)wet;
            s.biome[i] = (short)(r.nextInt(3));
         }

         if (c != 0L) {
            old.cover[i] = marked.cover[i] = Surface.cover(c, false);
            marked.top[i] |= Surface.plantMark(c, wet != 0);
         }

      }

      int hash = 0;
      for (int shading = 0; shading < 3; shading++) {
         for (int mode = 0; mode < 4; mode++) {
            Shader.Options o = new Shader.Options(shading, (mode & 1) == 0, true, (mode & 2) != 0, false, mode == 3, false, 1, 0x3F76E4,
               (b, k) -> k == Look.TINT_GRASS ? GREEN : k == Look.TINT_FOLIAGE ? 0x59AE30 : k == Look.TINT_WATER ? 0x3F76E4 : 0xFFFFFF, Shader.RAMP_NONE);
            int[] a = Shader.shade(old, 2, o, new int[(side - 4) * (side - 4)]);
            int[] b = Shader.shade(marked, 2, o, new int[(side - 4) * (side - 4)]);
            assertTrue(java.util.Arrays.equals(a, b));
            hash = hash * 31 + java.util.Arrays.hashCode(a);
         }
      }

      assertEquals(HIDDEN_PICTURES, hash);
   }

   private static final int HIDDEN_PICTURES = 908793769;

   private static int multiply(int a, int b) {
      return (a >> 16 & 255) * (b >> 16 & 255) / 255 << 16 | (a >> 8 & 255) * (b >> 8 & 255) / 255 << 8 | (a & 255) * (b & 255) / 255;
   }
}
