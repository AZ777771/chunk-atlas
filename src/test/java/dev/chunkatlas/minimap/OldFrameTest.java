package dev.chunkatlas.minimap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.UiThemes;
import dev.chunkatlas.theme.Choice;
import org.junit.jupiter.api.Test;

class OldFrameTest {
   @Test
   void offIsNoFrame() {
      Config old = Config.fromText("{\"frame\":false,\"frameColour\":12345}");
      Choice choice = UiThemes.withoutOldTick(Choice.read("{\"theme\":\"paper\"}"), old);
      assertEquals("none", choice.frame());
      assertEquals("paper", choice.theme());
      assertTrue(old.frame, "asked once only");
      assertEquals(12345, old.frameColour, "a colour picked stays");
      assertEquals("paper", UiThemes.withoutOldTick(choice.withFrame("paper"), old).frame(), "a frame picked after it stays");
   }

   @Test
   void onIsTheThemesFrameOrTheOnePicked() {
      Config old = Config.fromText("{\"frame\":true}");
      assertNull(UiThemes.withoutOldTick(Choice.read("{}"), old).frame());
      assertEquals("vanilla", UiThemes.withoutOldTick(Choice.read("{\"minimap-frame\":\"vanilla\"}"), old).frame());
   }

   @Test
   void aBlockThatSaysNothingIsTheNormalOne() {
      assertEquals(Config.FRAME_BLOCK, Config.fromText("{\"frameBlock\":\" \"}").frameBlock);
      assertEquals(Config.FRAME_BLOCK, Config.fromText("{\"frameBlock\":null}").frameBlock);
      assertEquals("minecraft:stone", Config.fromText("{\"frameBlock\":\"minecraft:stone\"}").frameBlock);
   }
}
