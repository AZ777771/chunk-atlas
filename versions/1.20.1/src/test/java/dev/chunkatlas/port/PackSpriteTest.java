package dev.chunkatlas.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class PackSpriteTest {
   private static final PackSprite WHOLE = new PackSprite(PackSprite.Kind.STRETCH, 160, 32, 0, 0, 0, 0, false);

   private static PackSprite of(String scaling) {
      return PackSprite.of("{\"gui\":{\"scaling\":" + scaling + "}}", WHOLE);
   }

   @Test
   void cutInNine() {
      assertEquals(new PackSprite(PackSprite.Kind.NINE, 160, 32, 4, 4, 4, 4, false), of("{\"type\":\"nine_slice\",\"width\":160,\"height\":32,\"border\":4}"));
      assertEquals(new PackSprite(PackSprite.Kind.NINE, 200, 20, 20, 4, 18, 3, true),
         of("{\"type\":\"nine_slice\",\"width\":200,\"height\":20,\"border\":{\"left\":20,\"top\":4,\"right\":18,\"bottom\":3},\"stretch_inner\":true}"));
      assertEquals(new PackSprite(PackSprite.Kind.TILE, 8, 8, 0, 0, 0, 0, false), of("{\"type\":\"tile\",\"width\":8,\"height\":8}"));
   }

   @Test
   void whatCantBeCutIsWhole() {
      assertSame(WHOLE, PackSprite.of("{\"animation\":{}}", WHOLE));
      assertSame(WHOLE, of("{\"type\":\"stretch\"}"));
      assertSame(WHOLE, of("{\"type\":\"nine_slice\",\"width\":8,\"height\":8,\"border\":4}"));
      assertSame(WHOLE, of("{\"type\":\"nine_slice\",\"width\":0,\"height\":8,\"border\":1}"));
   }
}
