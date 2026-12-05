package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class RepaintTest {
   private static final int SIDE = 256;
   private static final int BEFORE = 20;
   private static final int CHUNKS = 64;

   private record Chunk(Surface land, Sides sides, long like) {
   }

   private static Chunk chunk(PainterTest.World w, int cx, int cz) {
      ChunkDecoder d = new ChunkDecoder(PainterTest.COLOURS);
      d.withSides = true;
      Map<String, Object> root = PainterTest.chunk(w, cx, cz);
      boolean any = d.decode(root, ChunkDecoder.facts(root));
      Surface s = new Surface(16);
      short[] height = new short[256];
      byte[] depth = new byte[256];
      for (int i = 0; i < 256; i++) {
         height[i] = (short)d.height[i];
         depth[i] = (byte)d.water[i];
      }

      if (any) {
         s.putChunk(0, 0, d.top, d.cover, height, depth, d.biome, d.light);
      }

      Sides sides = new Sides(16);
      sides.put(0, 0, d.sides());
      return new Chunk(s, sides, RegionMarks.like(PackedChunk.of(s), s, d.sides()));
   }

   private static Chunk other(Random r, int cx, int cz) {
      int kind = r.nextInt(9);
      int a = 40 + r.nextInt(80);
      int b = r.nextInt(16);
      PainterTest.World w = switch (kind) {
         case 0 -> null;
         case 1 -> (x, y, z) -> 0;
         case 2 -> (x, y, z) -> y < a ? 1 : 0;
         case 3 -> (x, y, z) -> y < a - 20 ? 1 : y < a ? 9 : 0;
         case 4 -> (x, y, z) -> (x & 15) == b && (z & 15) == b && y < 126 ? 5 : PainterTest.varied(x, y, z);
         case 5 -> (x, y, z) -> y < 30 || y > a && y < a + 4 && (x & 15) > 3 ? 1 : 0;
         case 6 -> (x, y, z) -> y == 125 && (z & 15) < b ? 20 : PainterTest.varied(x, y, z);
         case 7 -> (x, y, z) -> y < 62 ? 2 : y == 70 && (x + z & 3) < 2 ? 18 : y < 70 && y > 61 && (x & 15) == 7 && (z & 15) == 7 ? 17 : 0;
         default -> (x, y, z) -> PainterTest.varied(x + 16 * b, y, z + 16 * b);
      };
      return w == null ? null : chunk(w, cx, cz);
   }

   private static LandPictures.Source source(Chunk[] land) {
      return (around, to) -> {
         for (int i = 0; i < land.length; i++) {
            if (land[i] != null) {
               to.put(land[i].land(), land[i].sides(), (i % CHUNKS - BEFORE) * 16, (i / CHUNKS - BEFORE) * 16);
            }
         }

         return true;
      };
   }

   private static long[] like(Chunk[] land, int[] around) {
      int wide = around[2] >> 4;
      long[] out = new long[wide * (around[3] >> 4)];
      for (int i = 0; i < out.length; i++) {
         Chunk c = land[((around[1] >> 4) + BEFORE + i / wide) * CHUNKS + (around[0] >> 4) + BEFORE + i % wide];
         out[i] = c == null ? 0L : c.like();
      }

      return out;
   }

   @Test
   void aPicturePaintedInPartsIsTheOnePaintedWhole() {
      Random r = new Random(22L);
      Chunk[] land = new Chunk[CHUNKS * CHUNKS];
      for (int i = 0; i < land.length; i++) {
         int cx = i % CHUNKS - BEFORE;
         int cz = i / CHUNKS - BEFORE;
         land[i] = cx + cz > 26 ? null : chunk(PainterTest::varied, cx, cz);
      }

      List<Style> styles = new ArrayList<>();
      for (String name : Style.SHIPPED) {
         styles.add(Style.shipped(name));
         styles.add(Style.shipped(name).flat());
      }

      styles.add(Style.shipped("storybook").with(Style.LEAN, 1.0).with(Style.SUN_EAST, 0.2).with(Style.SUN_SOUTH, -0.9).with(Style.SUN_UP, 0.4));
      LookColours air = new LookColours(new LookColours.Dimension(0x80A060, 0x78A7FF, 0x203010, LookColours.NONE, LookColours.NONE, 0.0, true, false, -64, 63, CloudSky.HEIGHT),
         Map.of(1, new LookColours.Biome(0xFF0000, 0x00FF00, 0x0000FF)));
      LandPictures pictures = new LandPictures(PainterTest.COLOURS);
      double painted = 0.0;
      int rounds = 0;
      for (int px = 1; px <= 2; px++) {
         for (Style style : styles) {
            LookColours with = Painter.airy(style) ? air : null;
            int[] around = Painter.around(style, 0, 0, SIDE);
            Chunk[] now = land.clone();
            LandPictures.Picture had = pictures.paint(source(now), 0, 0, SIDE, px, style, TileRenderer.SHADE_MEDIUM, with);
            for (int round = 0; round < 6; round++) {
               long[] was = like(now, around);
               int cx = (around[0] >> 4) + BEFORE + r.nextInt(around[2] >> 4);
               int cz = (around[1] >> 4) + BEFORE + r.nextInt(around[3] >> 4);
               for (int k = r.nextInt(3); k >= 0; k--) {
                  int i = Math.min(CHUNKS - 1, cz + r.nextInt(2)) * CHUNKS + Math.min(CHUNKS - 1, cx + r.nextInt(3));
                  now[i] = other(r, i % CHUNKS - BEFORE, i / CHUNKS - BEFORE);
               }

               LandPictures.Picture whole = pictures.paint(source(now), 0, 0, SIDE, px, style, TileRenderer.SHADE_MEDIUM, with);
               int[] parts = had.argb().clone();
               SeenColumns seen = had.seen() == null ? null : had.seen().copy();
               for (int[] s : Repaint.squares(style, with != null, 0, 0, SIDE, around, was, like(now, around))) {
                  LandPictures.Picture p = pictures.paint(source(now), s[0], s[1], s[2], px, style, TileRenderer.SHADE_MEDIUM, with);
                  int n = s[2] * px;
                  for (int z = 0; z < n; z++) {
                     System.arraycopy(p.argb(), z * n, parts, (s[1] * px + z) * SIDE * px + s[0] * px, n);
                  }

                  if (seen != null) {
                     seen.put(p.seen(), s[0], s[1]);
                  }

                  painted += (double)s[2] * s[2] / SIDE / SIDE;
               }

               String what = style.write() + ", " + px + " px, round " + round;
               int wrong = 0;
               for (int i = 0; i < parts.length; i++) {
                  wrong += parts[i] != whole.argb()[i] ? 1 : 0;
               }

               assertEquals(0, wrong, what);
               if (seen != null) {
                  assertArrayEquals(whole.seen().pack(), seen.pack(), what);
               }

               had = whole;
               rounds++;
            }
         }
      }

      assertTrue(painted < rounds * 0.6, painted + " of " + rounds + " pictures painted");
   }

   @Test
   void everyPartOfAPicturePaintedInPartsIsThatOfTheOnePaintedWhole() {
      Random r = new Random(34L);
      Chunk[] land = new Chunk[CHUNKS * CHUNKS];
      for (int i = 0; i < land.length; i++) {
         int cx = i % CHUNKS - BEFORE;
         int cz = i / CHUNKS - BEFORE;
         land[i] = cx + cz > 26 ? null : chunk(PainterTest::varied, cx, cz);
      }

      LandPictures pictures = new LandPictures(PainterTest.COLOURS);
      int unseen = 0;
      int moving = 0;
      LookColours air = new LookColours(new LookColours.Dimension(0x80A060, 0x78A7FF, 0x203010, LookColours.NONE, LookColours.NONE, 0.0, true, false, -64, 63, CloudSky.HEIGHT),
         Map.of(1, new LookColours.Biome(0xFF0000, 0x00FF00, 0x0000FF)));
      for (Style style : List.of(Style.shipped("golden").bare(), Style.shipped("storybook"), Style.shipped("storybook").flat(), Style.shipped("classic").flat(),
         Style.shipped("storybook").ownBare(), Style.shipped("misty").ownBare(), Style.shipped("misty").flat().ownBare(), Style.shipped("classic").ownBare(), Style.shipped("vanilla").ownBare())) {
         LookColours with = style.isOwnBare() && Painter.airy(style) ? air : null;
         for (int px = 1; px <= 2; px++) {
            int[] around = Painter.around(style, 0, 0, SIDE, true);
            Chunk[] now = land.clone();
            LandPictures.Picture had = pictures.paint(source(now), 0, 0, SIDE, px, style, TileRenderer.SHADE_MEDIUM, with, true);
            assertEquals(style.isBare(), had.live() != null);
            for (int round = 0; round < 24; round++) {
               long[] was = like(now, around);
               int cx = (around[0] >> 4) + BEFORE + r.nextInt(around[2] >> 4);
               int cz = (around[1] >> 4) + BEFORE + r.nextInt(around[3] >> 4);
               for (int k = r.nextInt(3); k >= 0; k--) {
                  int i = Math.min(CHUNKS - 1, cz + r.nextInt(2)) * CHUNKS + Math.min(CHUNKS - 1, cx + r.nextInt(3));
                  now[i] = other(r, i % CHUNKS - BEFORE, i / CHUNKS - BEFORE);
               }

               long[] is = like(now, around);
               LandPictures.Picture whole = pictures.paint(source(now), 0, 0, SIDE, px, style, TileRenderer.SHADE_MEDIUM, with, true);
               Patch patch = new Patch(had, 0, 0, SIDE, px);
               List<int[]> squares = Repaint.squares(style, with != null, 0, 0, SIDE, around, was, is);
               for (int[] s : squares) {
                  patch.put(pictures.paint(source(now), s[0], s[1], s[2], px, style, TileRenderer.SHADE_MEDIUM, with, true), s[0], s[1], s[2]);
               }

               for (int[] c : patch.wanted(style, around, was, is)) {
                  Chunk of = now[(c[1] + BEFORE) * CHUNKS + c[0] + BEFORE];
                  patch.columns(c[0], c[1], of == null ? null : of.land(), of == null ? null : of.sides().chunk(0, 0));
               }

               LandPictures.Picture parts = patch.picture();
               String what = (style.isBare() ? "bare " : "") + style.get(Style.LEAN) + " " + style.get(Style.MAP_TOPS) + ", " + px + " px, round " + round;
               assertArrayEquals(whole.argb(), parts.argb(), what);
               assertArrayEquals(whole.motion(), parts.motion(), what);
               assertEquals(whole.live(), parts.live(), what);
               if (whole.seen() != null) {
                  assertArrayEquals(whole.seen().pack(), parts.seen().pack(), what);
               }

               unseen += squares.isEmpty() && parts != had ? 1 : 0;
               moving += whole.motion() != null ? 1 : 0;
               had = parts;
            }
         }
      }

      assertTrue(unseen > 0, "land that isn't seen, but stands in the light");
      assertTrue(moving > 0, "water");
   }

   @Test
   void aSquareOfTheMinimapPaintedInPartsIsTheOnePaintedWhole() {
      Random r = new Random(23L);
      Chunk[] land = new Chunk[CHUNKS * CHUNKS];
      for (int i = 0; i < land.length; i++) {
         land[i] = above(chunk(PainterTest::varied, i % CHUNKS - BEFORE, i / CHUNKS - BEFORE));
      }

      LandPictures pictures = new LandPictures(PainterTest.COLOURS);
      for (String name : Style.SHIPPED) {
         Style style = Style.shipped(name).flat();
         int[] around = Painter.around(style, 64, 64, 64);
         Chunk[] now = land.clone();
         int[] had = pictures.paint(source(now), 64, 64, 64, 1, style, TileRenderer.SHADE_MEDIUM, null).argb();
         for (int round = 0; round < 60; round++) {
            long[] was = like(now, around);
            int cx = r.nextInt(4) == 0 ? r.nextInt(around[2] >> 4) : 3 - (around[0] >> 4) + r.nextInt(6);
            int cz = r.nextInt(4) == 0 ? r.nextInt(around[3] >> 4) : 3 - (around[1] >> 4) + r.nextInt(6);
            int i = ((around[1] >> 4) + BEFORE + cz) * CHUNKS + (around[0] >> 4) + BEFORE + cx;
            now[i] = above(other(r, i % CHUNKS - BEFORE, i / CHUNKS - BEFORE));
            int[] whole = pictures.paint(source(now), 64, 64, 64, 1, style, TileRenderer.SHADE_MEDIUM, null).argb();
            for (int[] s : Repaint.squares(style, false, 64, 64, 64, around, was, like(now, around))) {
               int[] part = pictures.paint(source(now), s[0], s[1], s[2], 1, style, TileRenderer.SHADE_MEDIUM, null).argb();
               for (int z = 0; z < s[2]; z++) {
                  System.arraycopy(part, z * s[2], had, (s[1] - 64 + z) * 64 + s[0] - 64, s[2]);
               }
            }

            assertArrayEquals(whole, had, name + ", round " + round);
         }
      }
   }

   @Test
   void whatOnlyAShadowReachesIsLitAgain() {
      Chunk flat = above(chunk((x, y, z) -> y < 64 ? 1 : 0, 0, 0));
      Chunk tall = above(chunk((x, y, z) -> y < 120 ? 1 : 0, 0, 0));
      LandPictures pictures = new LandPictures(PainterTest.COLOURS);
      int far = 0;
      for (String name : List.of("storybook", "vibrant", "trailer")) {
         Style style = Style.shipped(name).flat();
         Style bare = style.ownBare();
         int[] numbers = LiveNumbers.of(style, null, new LiveNumbers.Moving(0.0, 0.0, 0.0, 0.0), 0.0, 0);
         int[] around = Painter.around(bare, 0, 0, 128);
         for (int at = 0; at < 4; at++) {
            Chunk[] land = new Chunk[CHUNKS * CHUNKS];
            java.util.Arrays.fill(land, flat);
            int[] before = pictures.paint(source(land), 0, 0, 128, 1, style, TileRenderer.SHADE_MEDIUM, null).argb();
            long[] was = like(land, around);
            land[(BEFORE + (at >> 1) * 7) * CHUNKS + BEFORE + (at & 1) * 7] = tall;
            int[] after = pictures.paint(source(land), 0, 0, 128, 1, style, TileRenderer.SHADE_MEDIUM, null).argb();
            List<int[]> again = Repaint.lit(bare, numbers, false, 0, 0, 128, around, was, like(land, around));
            List<int[]> bareOnes = Repaint.squares(bare, false, 0, 0, 128, around, was, like(land, around));
            for (int i = 0; i < after.length; i++) {
               if (before[i] != after[i]) {
                  int x = i % 128;
                  int z = i / 128;
                  assertTrue(within(again, x, z), name + " " + x + ", " + z);
                  far += within(bareOnes, x, z) ? 0 : 1;
               }
            }
         }
      }

      assertTrue(far > 100, "shadows past what is painted otherwise: " + far);
   }

   private static boolean within(List<int[]> squares, int x, int z) {
      return squares.stream().anyMatch(s -> x >= s[0] && z >= s[1] && x < s[0] + s[2] && z < s[1] + s[2]);
   }

   private static Chunk above(Chunk c) {
      return c == null ? null : new Chunk(c.land(), null, Repaint.like(c.land()));
   }

   @Test
   void nothingIsPaintedWhenNothingChanged() {
      Style style = Style.shipped("storybook");
      int[] around = Painter.around(style, 0, 0, 512);
      long[] like = new long[(around[2] >> 4) * (around[3] >> 4)];
      java.util.Arrays.fill(like, chunk(PainterTest::varied, 0, 0).like());
      assertEquals(List.of(), Repaint.squares(style, true, 0, 0, 512, around, like, like.clone()));
   }
}
