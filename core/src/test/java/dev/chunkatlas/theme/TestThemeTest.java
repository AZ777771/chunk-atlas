package dev.chunkatlas.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TestThemeTest {
   private static final class Resources implements Source {
      private static InputStream open(String theme, String file) {
         return TestThemeTest.class.getResourceAsStream("/dev/chunkatlas/theme/" + theme + "/" + file);
      }

      @Override
      public String name() {
         return "test resources";
      }

      @Override
      public String text(String theme) {
         byte[] b = bytes(theme, "theme.json");
         return b == null ? null : new String(b, StandardCharsets.UTF_8);
      }

      @Override
      public boolean has(String theme, String file) {
         return open(theme, file) != null;
      }

      @Override
      public String resource(String theme, String file) {
         return null;
      }

      @Override
      public byte[] bytes(String theme, String file) {
         try (InputStream in = open(theme, file)) {
            return in == null ? null : in.readAllBytes();
         } catch (IOException e) {
            return null;
         }
      }
   }

   @Test
   void everyColourKeyChangesAndEveryPieceIsACutPicture() {
      List<String> log = new ArrayList<>();
      Look look = Themes.resolve("test-all", List.of(new Resources()), Map.of(), log::add);
      assertTrue(log.isEmpty(), log.toString());
      assertEquals("Test all", look.name());
      for (Keys.Key key : Keys.all()) {
         if (key.colour) {
            assertNotEquals(key.normal, look.value(key), key.name);
         }
      }

      assertEquals(0, look.value(Keys.ICONS_TINTED));
      for (String name : Pieces.names()) {
         Piece p = look.piece(name);
         assertTrue(p.picture(), name);
         assertEquals(12, p.texW(), name);
         assertEquals(3, p.left(), name);
         assertEquals(0xFFF0E0A0, p.text(), name);
      }
   }
}
