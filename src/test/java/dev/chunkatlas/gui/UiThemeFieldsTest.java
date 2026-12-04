package dev.chunkatlas.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.minimap.hud.MinimapHud;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.theme.Drawn;
import dev.chunkatlas.theme.Keys;
import dev.chunkatlas.theme.Pieces;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class UiThemeFieldsTest {
   private static final Map<String, Class<?>> HOLDERS = Map.of("Glass", Glass.class, "Ui", Ui.class, "MinimapHud", MinimapHud.class, "Gfx", Gfx.class);

   @Test
   void everyKeyHasItsFieldsAndTheyStartAsSimple() throws ReflectiveOperationException {
      for (Keys.Key key : Keys.all()) {
         for (String target : key.fields.split(",")) {
            int dot = target.indexOf('.');
            Field f = HOLDERS.get(target.substring(0, dot)).getField(target.substring(dot + 1));
            assertEquals(int.class, f.getType(), target);
            assertFalse(Modifier.isFinal(f.getModifiers()), target + " must be a plain field a theme can set");
            assertEquals(key.normal, f.getInt(null), target);
         }
      }
   }

   @Test
   void everyPieceHasItsFieldAndStartsAsSimple() throws ReflectiveOperationException {
      for (String name : Pieces.names()) {
         Field f = UiPieces.class.getField(name.toUpperCase(Locale.ROOT).replace('-', '_'));
         assertEquals(Drawn.class, f.getType(), name);
         assertFalse(Modifier.isFinal(f.getModifiers()), name);
         Drawn d = (Drawn)f.get(null);
         assertNotNull(d, name);
         assertEquals(Pieces.normal(name).containsKey("sprite"), d.picture(), name);
      }

      assertEquals(Keys.PANEL.normal, UiPieces.PANEL.fill);
      assertEquals(Keys.ACCENT.normal, UiPieces.BUTTON_MAIN.edge);
   }

   @Test
   void drawingCodeLooksNothingUp() throws IOException {
      List<String> forbidden = List.of("Keys.named", "Themes.resolve", ".piece(", "Packs.", "Files.", "ImageIO", "UiThemes.");
      Path gui = Files.isDirectory(Path.of("src/main/java/dev/chunkatlas/gui")) ? Path.of("src/main/java/dev/chunkatlas/gui") : Path.of("../../src/main/java/dev/chunkatlas/gui");
      try (Stream<Path> files = Files.list(gui)) {
         for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
            String name = file.getFileName().toString();
            if (name.equals("UiPieces.java") || name.equals("DevTour.java") || name.equals("SeedTour.java")) {
               continue;
            }

            String text = Files.readString(file);
            for (String bad : forbidden) {
               if (name.equals("Glass.java") || name.equals("Ui.java")) {
                  assertFalse(text.contains(bad), name + " must not contain " + bad);
               }
            }
         }
      }

      assertTrue(Files.readString(core(gui).resolve("theme/Drawn.java")).contains("public void draw(Canvas g"));
   }

   @Test
   void theLookKnowsNoGame() throws IOException {
      Path here = Path.of("src/main/java/dev/chunkatlas/gui");
      Path gui = Files.isRegularFile(here.resolve("Glass.java")) ? here : Path.of("../../src/main/java/dev/chunkatlas/gui");
      try (Stream<Path> files = Files.walk(core(gui))) {
         for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
            boolean theme = file.getParent().endsWith("theme");
            if (theme || file.getFileName().toString().contains("Layout")) {
               String code = Files.readString(file);
               assertFalse(code.contains("net.minecraft") || theme && code.contains("dev.chunkatlas.port"), file.getFileName().toString());
            }
         }
      }

      for (String name : List.of("UiPieces", "ButtonKind", "MapInk", "NbtInk")) {
         assertFalse(Files.readString(gui.resolve(name + ".java")).contains("net.minecraft"), name);
      }
   }

   private static Path core(Path gui) {
      return gui.resolve("../../../../../../core/src/main/java/dev/chunkatlas").normalize();
   }
}
