package dev.chunkatlas.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class OwnThemesTest {
   private static final Path ROOT = Path.of("../src/main/resources/assets/chunkatlas/chunkatlas");

   private record Folder(String kind, String json) implements Source {
      @Override
      public String name() {
         return "the mod";
      }

      @Override
      public String text(String theme) {
         try {
            Path file = ROOT.resolve(this.kind).resolve(theme).resolve(this.json);
            return Files.isRegularFile(file) ? Files.readString(file) : null;
         } catch (IOException e) {
            throw new UncheckedIOException(e);
         }
      }

      @Override
      public boolean has(String theme, String file) {
         return Files.isRegularFile(ROOT.resolve(this.kind).resolve(theme).resolve(file));
      }

      @Override
      public String resource(String theme, String file) {
         return null;
      }

      @Override
      public byte[] bytes(String theme, String file) {
         return null;
      }
   }

   private static Look look(String theme) {
      List<String> log = new ArrayList<>();
      Look look = Themes.resolve(
         new Choice(theme, Map.of()),
         new Themes.Library(List.of(new Folder("themes", "theme.json")), List.of(new Folder("frames", "frame.json")), List.of(new Folder("icons", "icons.json"))),
         log::add
      );
      assertEquals(List.of(), log, theme);
      return look;
   }

   @Test
   void everyPictureIsAsBigAsItsSizeSays() throws IOException {
      for (String theme : List.of("vanilla", "bedrock", "modern", "floating", "paper")) {
         Look look = look(theme);
         for (String name : Pieces.names()) {
            Piece p = look.piece(name);
            if (p.art() != null) {
               String kind = Themes.FRAME_PIECES.contains(name) ? "frames" : "themes";
               BufferedImage image = ImageIO.read(ROOT.resolve(kind).resolve(p.art().theme()).resolve(p.art().file()).toFile());
               assertEquals(p.texW() + "x" + p.texH(), image.getWidth() + "x" + image.getHeight(), theme + " " + name);
            }
         }
      }
   }

   @Test
   void wordsCanBeRead() {
      for (String theme : List.of("vanilla", "bedrock", "modern", "paper")) {
         Look look = look(theme);
         int ground = look.piece(Pieces.PANEL).fill();
         for (Keys.Key key : List.of(Keys.TEXT, Keys.LABEL, Keys.NOTE, Keys.SOFT, Keys.QUIET, Keys.ACCENT, Keys.WARNING, Keys.DANGER, Keys.DESELECT, Keys.GO, Keys.GREEN, Keys.GOLD)) {
            assertTrue(contrast(look.value(key), ground) >= 4.5, theme + " " + key.name + " " + contrast(look.value(key), ground));
         }

         for (Keys.Key key : List.of(Keys.OFF, Keys.DIM)) {
            assertTrue(contrast(look.value(key), ground) >= 3.0, theme + " " + key.name + " " + contrast(look.value(key), ground));
         }
      }
   }

   private static double contrast(int a, int b) {
      double x = light(a);
      double y = light(b);
      return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
   }

   private static double light(int rgb) {
      double[] c = new double[3];
      for (int i = 0; i < 3; i++) {
         double v = (rgb >> 16 - 8 * i & 0xFF) / 255.0;
         c[i] = v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
      }

      return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
   }
}
