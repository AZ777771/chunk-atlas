package dev.chunkatlas.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ThemeFilesTest {
   @TempDir
   Path dir;

   private Path theme(String id, String text) throws IOException {
      Path folder = Files.createDirectories(this.dir.resolve("themes").resolve(id));
      Files.writeString(folder.resolve("theme.json"), text);
      return folder;
   }

   @Test
   void everySaveOfAThemeInUseChangesTheStateAndOthersDoNot() throws IOException {
      Path mine = this.theme("mine", "{\"name\": \"Mine\"}");
      this.theme("other", "{}");
      Path themes = this.dir.resolve("themes");
      Path choice = this.dir.resolve("theme.json");
      List<String> ids = List.of("mine", "simple");
      String before = ThemeFiles.state(themes, ids, choice);
      assertEquals(before, ThemeFiles.state(themes, ids, choice));

      this.theme("other", "{\"name\": \"Changed\"}");
      assertEquals(before, ThemeFiles.state(themes, ids, choice));

      this.theme("mine", "{\"name\": \"Mine too\"}");
      String json = ThemeFiles.state(themes, ids, choice);
      assertNotEquals(before, json);

      Files.createDirectories(mine.resolve("icons"));
      Files.write(mine.resolve("icons/copy.png"), new byte[]{1});
      String icon = ThemeFiles.state(themes, ids, choice);
      assertNotEquals(json, icon);

      Files.writeString(choice, "{\"theme\": \"mine\"}");
      assertNotEquals(icon, ThemeFiles.state(themes, ids, choice));
   }

   @Test
   void aHalfWrittenFileIsTrouble() throws IOException {
      Path mine = this.theme("mine", "{\"name\": \"Mine\"}");
      Path themes = this.dir.resolve("themes");
      Path choice = this.dir.resolve("theme.json");
      assertNull(ThemeFiles.trouble(themes, List.of("mine"), choice));

      Files.writeString(mine.resolve("theme.json"), "{\"name\": \"Mi");
      assertEquals("mine/theme.json", ThemeFiles.trouble(themes, List.of("mine"), choice));
      assertNull(ThemeFiles.trouble(themes, List.of("simple"), choice));

      this.theme("mine", "{}");
      Path png = Files.createDirectories(mine.resolve("icons")).resolve("copy.png");
      ImageIO.write(new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB), "png", png.toFile());
      assertNull(ThemeFiles.trouble(themes, List.of("mine"), choice));
      byte[] whole = Files.readAllBytes(png);
      Files.write(png, java.util.Arrays.copyOf(whole, 20));
      assertEquals("mine/icons/copy.png", ThemeFiles.trouble(themes, List.of("mine"), choice));
      Files.write(png, whole);

      Files.writeString(choice, "{");
      assertEquals("theme.json", ThemeFiles.trouble(themes, List.of("mine"), choice));
   }

   @Test
   void themesAreListedByTheNameTheyGiveThemselves() throws IOException {
      this.theme("b", "{\"name\": \"Blue\"}");
      this.theme("a", "broken");
      this.theme("Not An Id", "{}");
      Files.createDirectories(this.dir.resolve("themes/empty"));
      assertEquals(List.of(new ThemeFiles.Named("a", "a"), new ThemeFiles.Named("b", "Blue")), ThemeFiles.named(this.dir.resolve("themes"), "theme.json"));
      assertEquals(List.of(), ThemeFiles.named(this.dir.resolve("nothing"), "theme.json"));
   }
}
