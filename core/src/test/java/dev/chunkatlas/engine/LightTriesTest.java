package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class LightTriesTest {
   private static int frames(LightTries t, List<LightTries.Part> all) {
      int frames = 0;
      while (!t.next(all).isEmpty()) {
         frames++;
      }

      return frames;
   }

   @Test
   void aFrameHasItsShareAndADonePartNothing() {
      LightTries t = new LightTries();
      LightTries.Part a = new LightTries.Part(512);
      for (int i = 0; i < 200; i++) {
         t.took(20_000_000L, 1_000_000L);
      }

      long pixels = 0L;
      List<LightTries.Band> first = t.next(List.of(a));
      for (LightTries.Band b : first) {
         pixels += (b.to() - b.from()) * 512L;
      }

      assertEquals(LightTries.SHARE / 20.0, pixels, 512.0 * 9);
      frames(t, List.of(a));
      assertEquals(LightTries.MOST, a.tries());
      assertTrue(a.done() && t.next(List.of(a)).isEmpty());
   }

   @Test
   void rowsFollowEachOtherAndEveryTryIsWhole() {
      LightTries t = new LightTries();
      LightTries.Part a = new LightTries.Part(1024);
      int row = 0;
      int number = 0;
      for (int i = 0; i < 400; i++) {
         for (LightTries.Band b : t.next(List.of(a))) {
            assertEquals(row, b.from());
            assertEquals(number, b.number());
            assertTrue(b.to() > b.from() && b.to() <= 1024);
            row = b.to() % 1024;
            number += row == 0 ? 1 : 0;
         }
      }

      assertTrue(number > 1);
   }

   @Test
   void theFewestTriesComeFirst() {
      LightTries t = new LightTries();
      LightTries.Part a = new LightTries.Part(256);
      frames(t, List.of(a));
      a.at(12.5, 0, 0.0);
      assertEquals(LightTries.JUMP, a.tries());
      LightTries.Part b = new LightTries.Part(256);
      assertEquals(b, t.next(List.of(a, b)).get(0).part());
   }

   @Test
   void whenTheSunMovesOnLittleOfItIsLost() {
      LightTries t = new LightTries();
      LightTries.Part a = new LightTries.Part(64);
      a.at(23.9, 1, 0.0);
      frames(t, List.of(a));
      a.at(23.9, 1, 0.0);
      assertEquals(LightTries.MOST, a.tries());
      a.at(0.0, 1, 0.0);
      assertEquals(LightTries.STEP, a.tries());
      a.at(9.0, 1, 0.0);
      assertEquals(LightTries.JUMP, a.tries());
      frames(t, List.of(a));
      a.at(9.0, 2, 0.0);
      assertEquals(LightTries.JUMP, a.tries(), "more bounces");
   }

   @Test
   void whenItBeginsToRainLittleOfItIsLost() {
      LightTries t = new LightTries();
      LightTries.Part a = new LightTries.Part(64);
      a.at(12.0, 1, 0.0);
      frames(t, List.of(a));
      a.at(12.0, 1, 0.01);
      assertEquals(LightTries.MOST, a.tries(), "hardly any rain");
      a.at(12.0, 1, 1.0);
      assertEquals(LightTries.STEP, a.tries());
   }

   @Test
   void aDearCardGetsFewPixelsAtOnce() {
      LightTries t = new LightTries();
      for (int i = 0; i < 200; i++) {
         t.took(10_000_000L, 1_000_000L);
      }

      t.took(500_000_000L, 1_000_000L);
      long pixels = 0L;
      for (LightTries.Band b : t.next(List.of(new LightTries.Part(512)))) {
         pixels += (b.to() - b.from()) * 512L;
      }

      assertTrue(pixels <= LightTries.SHARE / 500.0 + 512 * 8, pixels + " pixels");
   }

   @Test
   void anyLookCanHaveIt() {
      LiveNumbers.Moving still = new LiveNumbers.Moving(0.0, 0.0, 0.0, 0.0);
      for (String name : Style.SHIPPED) {
         Style look = Style.shipped(name);
         boolean realistic = name.equals("realistic");
         assertEquals(realistic, look.get(Style.PATH_LIGHT) > 0.0, name);
         for (double much : new double[]{0.0, 0.5, 1.0}) {
            Style with = look.with(Style.PATH_LIGHT, much).with(Style.PATH_MIRROR, much / 2.0);
            Style painted = LandPictures.lit(with.still(), 0);
            int[] plain = LiveNumbers.still(look.with(Style.PATH_LIGHT, 0.0).with(Style.PATH_MIRROR, 0.0), LandPictures.lit(look.with(Style.PATH_LIGHT, 0.0).with(Style.PATH_MIRROR, 0.0).still(), 0), null, true, 12.0, 0.0, 0.0, 0);
            int[] n = LiveNumbers.still(with, painted, null, true, 12.0, 0.0, 0.0, 0);
            for (int i = 0; i < n.length; i++) {
               double more = i == 49 ? 0.4 * much : i == 50 ? 0.1 * much : 0.0;
               assertEquals(LiveNumbers.unpack(plain[i]) + more, LiveNumbers.unpack(n[i]), 2.0E-5, name + " " + i);
            }

            int[] closer = LiveNumbers.closer(n);
            assertEquals(LiveNumbers.unpack(n[50]) + 0.25, LiveNumbers.unpack(closer[50]), 2.0E-5, name);
            assertEquals(LiveNumbers.unpack(n[50]) > 0.5, LiveNumbers.unpack(closer[50]) > 0.5, name);
         }
      }
   }

   @Test
   void columnsSayWhereLeavesAre() {
      int top = LiveLand.land(70 * 16, 0);
      int[] pixels = new int[16 * 16];
      java.util.Arrays.fill(pixels, top);
      Land l = new Land();
      l.start(new int[]{-128, -128, 512, 512});
      java.util.Arrays.fill(l.height, (short)70);
      l.top[(3 + 128) * 512 + 5 + 128] = Surface.LEAVES | 0x336633;
      Style look = Style.shipped("golden");
      LiveLand plain = LiveLand.of(pixels, new int[0], new int[0], l, 0, 0, 16, 1, look.flat().bare());
      int[] squares = new int[16];
      java.util.Arrays.fill(squares, LiveLand.NO_BIOME);
      squares[5] |= LiveLand.FIREFLIES;
      LiveLand with = LiveLand.of(pixels, new int[0], squares, l, 0, 0, 16, 1, look.flat().with(Style.PATH_LIGHT, 1.0).bare());
      int crowns = 0;
      for (int i = 0; i < with.heights.length; i++) {
         assertEquals(plain.heights[i], with.heights[i] & 0x7FFF7FFF);
         if (plain.heights[i] != with.heights[i]) {
            crowns++;
            int column = (i % with.wide) * 2 + ((with.heights[i] & 0x8000) != 0 ? 0 : 1) - LiveLand.AROUND;
            assertEquals(5, column);
            assertEquals(3, i / with.wide + with.from);
         }
      }

      assertEquals(1, crowns);
      assertEquals(71, with.highest());
      LiveLand back = LiveLand.read(with.write(), pixels.length);
      assertEquals(with, back);
      org.junit.jupiter.api.Assertions.assertArrayEquals(squares, back.squares);
      assertEquals(71, back.with(pixels, new int[0], squares).highest(), "still known to have crowns");
      int[] argb = new int[64];
      int[] from = new int[256];
      java.util.Arrays.fill(from, -1);
      LiveLand half = back.half(from, 16, argb);
      for (int h : half.heights) {
         assertEquals((70 + 128) * 16, h & 0x7FFF, "a lone leaf doesn't make the four a crown");
         assertEquals(0, h & 0x80008000);
      }
   }
}
