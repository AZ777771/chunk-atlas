package dev.chunkatlas.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class BlockSideTest {
   private static int[] plain(int n, int argb) {
      int[] out = new int[n];
      Arrays.fill(out, argb);
      return out;
   }

   @Test
   void whiteWordsCanBeReadOnAnyBlock() {
      for (int c : new int[]{0xFFFFFFFF, 0xFFF0E68C, 0xFF30C0FF, 0xFF808080, 0xFF403020, 0xFF000000}) {
         assertTrue(BlockSide.contrast(BlockSide.of(16, 16, plain(256, c), 0)) >= 4.5, Integer.toHexString(c));
      }
   }

   @Test
   void aDarkBlockIsOnlyAsMuchDarkerAsTheThemeSays() {
      assertEquals(0xFF303030, BlockSide.of(16, 16, plain(256, 0xFF404040), 25)[0]);
   }

   @Test
   void anyPictureBecomesOneBlock() {
      int[] big = plain(32 * 64, 0xFFFFFFFF);
      Arrays.fill(big, 0, 32 * 32, 0xFF400000);
      int[] side = BlockSide.of(32, 64, big, 0);
      assertEquals(256, side.length);
      assertTrue(Arrays.stream(side).allMatch(c -> c == 0xFF400000));
      assertEquals(0xFF000000, BlockSide.of(16, 16, plain(256, 0x00FFFFFF), 0)[0], "a hole is dark");
      assertEquals(256, BlockSide.of(8, 8, plain(64, 0xFF101010), 0).length);
   }

   @Test
   void theEdgeIsLitAboveAndShadedBelow() {
      int[] e = BlockSide.edged(plain(256, 0xFF404040));
      assertEquals(18 * 18, e.length);
      assertTrue((e[5] & 0xFF) > 0x40 && (e[17 * 18 + 5] & 0xFF) < 0x40 && e[5 * 18 + 5] == 0xFF404040);
   }
}
