package dev.chunkatlas.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.port.Texts;
import java.nio.file.Path;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

class PictureLinkTest {
   private static final Path GAME = Path.of("game").toAbsolutePath();

   @Test
   void theLinkOpensExactlyThatFile() {
      Path file = GAME.resolve("screenshots").resolve("chunk-atlas").resolve("world_overworld_2026-12-04_10.00.00.png");
      Style style = PictureLink.style(file);
      assertEquals(file.toString(), Texts.openedFile(style));
      assertTrue(style.isUnderlined());
   }

   @Test
   void aStyleWithoutAFileOpensNothing() {
      assertNull(Texts.openedFile(Style.EMPTY));
   }

   @Test
   void onlyPicturesInTheFolderCountAsLinks() {
      Path dir = GAME.resolve("screenshots").resolve("chunk-atlas");
      assertTrue(PictureLink.allowed(GAME, dir.resolve("a.png")));
      assertFalse(PictureLink.allowed(GAME, GAME.resolve("screenshots").resolve("a.png")));
      assertFalse(PictureLink.allowed(GAME, dir.resolve("..").resolve("a.png")));
      assertFalse(PictureLink.allowed(GAME, dir.resolve("a.exe")));
      assertFalse(PictureLink.allowed(GAME, Path.of("/etc/passwd")));
   }
}
