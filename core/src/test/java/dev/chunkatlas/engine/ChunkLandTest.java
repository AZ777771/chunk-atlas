package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class ChunkLandTest {
   private static Surface land(int cx, int cz) {
      Surface s = new Surface(16);
      for (int i = 0; i < 256; i++) {
         int x = cx * 16 + (i & 15);
         int z = cz * 16 + (i >> 4);
         int h = (int)(66 + 9 * Math.sin(x / 9.0) + 8 * Math.cos(z / 7.0)) + ((x * 31 + z * 17) % 11 == 0 ? 6 : 0);
         s.top[i] = Surface.top(Look.of(x / 8 % 2 == 0 ? 0x7FB238 : 0x8F7748, 255, 0, 0L, x % 37 == 3 ? 15 : 0));
         s.height[i] = (short)Math.max(62, h);
         s.depth[i] = (byte)Math.max(0, 62 - h);
      }

      return s;
   }

   private static LandPictures.Picture paint(LandPictures p, int x, int z, int blocks, Style style) {
      return p.paint((around, to) -> {
         for (int cz = around[1] >> 4; cz < around[1] + around[3] >> 4; cz++) {
            for (int cx = around[0] >> 4; cx < around[0] + around[2] >> 4; cx++) {
               to.put(land(cx, cz), null, cx * 16, cz * 16);
               to.there(cx * 16, cz * 16);
            }
         }

         return true;
      }, x, z, blocks, 1, style, 0, null);
   }

   @Test
   void itIsTheSameFromAnyPictureAtAnyLevel() {
      LandPictures p = new LandPictures(BlockColours.builtIn());
      for (String name : new String[]{"default", "vanilla", "storybook", "classic"}) {
         Style style = LandPictures.lit(Style.shipped(name).flat(), 0);
         LandPictures.Picture region = paint(p, 0, 0, 512, style);
         LandPictures.Picture part = paint(p, 128, 256, 128, style);
         int[] argb = region.argb();
         LiveLand live = region.live();
         for (int level = 0, size = 512; level <= 4; level++, size /= 2) {
            int side = 16 >> level;
            for (int[] c : new int[][]{{0, 0}, {3, 5}, {7, 7}}) {
               String at = name + " level " + level + " chunk " + c[0] + ", " + c[1];
               ChunkLand far = ChunkLand.of(argb, live, size, 512, 128 + c[0] * 16, 256 + c[1] * 16, style);
               ChunkLand near = ChunkLand.of(part.argb(), part.live(), 128, 128, c[0] * 16, c[1] * 16, style).at(side);
               assertEquals(side, far.side);
               assertTrue(near.same(far), at);
               int n = side * 2;
               for (int i = 0; i < n * n; i++) {
                  assertEquals(far.column(i % n, i / n, n), near.column(i % n, i / n, n), at);
               }
            }

            if (level < 4) {
               int[] half = new int[size / 2 * (size / 2)];
               live = live.half(argb, size, half);
               argb = half;
            }
         }
      }
   }

   @Test
   void itsColumnsAreItsHeights() {
      Style style = LandPictures.lit(Style.shipped("default").flat(), 0);
      ChunkLand c = ChunkLand.of(paint(new LandPictures(BlockColours.builtIn()), 0, 0, 32, style).argb(), paint(new LandPictures(BlockColours.builtIn()), 0, 0, 32, style).live(), 32, 32, 16, 0, style);
      Surface s = land(1, 0);
      for (int i = 0; i < 256; i++) {
         assertEquals(Land.ground(s, i), (c.column(i & 15, i >> 4, 16) & 0xFFFF) / 16 + LiveLand.LOW);
      }
   }

   @Test
   void itsWeatherIsThatOfTheRegion() {
      java.util.Map<Integer, BiomeSky.Biome> biomes = new java.util.HashMap<>();
      biomes.put(0, new BiomeSky.Biome(true, 0.8F, false, 0, 0.0, 0.5));
      biomes.put(1, new BiomeSky.Biome(true, 0.0F, false, 0x123456, 0.5, 0.0));
      BiomeSky sky = new BiomeSky(new LookColours(new LookColours.Dimension(0x0000FF, -1, -1, -1, -1, 0.0, false, false, 0, 32, CloudSky.HEIGHT), java.util.Map.of()), 63, biomes);
      Random r = new Random(4L);
      int[] squares = new int[128 * 128];
      for (int i = 0; i < squares.length; i++) {
         squares[i] = (i % 128 / 24 + i / 128 / 24) % 2 | (r.nextInt(40) == 0 ? LiveLand.FIREFLIES : 0) | (r.nextInt(50) == 0 ? 1 << 20 : 0);
      }

      int[] all = sky.picture(squares, 128, -2, 3);
      for (int[] c : new int[][]{{1, 1}, {14, 20}, {30, 30}}) {
         int[] own = sky.chunk(-2 * 32 + c[0], 3 * 32 + c[1], (cx, cz) -> LiveLand.cut(squares, 128, 1, 512, (cx + 64) * 16, (cz - 96) * 16));
         assertArrayEquals(LiveLand.cut(all, 128, BiomeSky.EACH, 512, c[0] * 16, c[1] * 16), own);
      }
   }
}
