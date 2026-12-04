package dev.chunkatlas.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EasyThemesTest {
   private static final Path EXAMPLE = Path.of("src/test/resources/dev/chunkatlas/theme/example");
   @TempDir
   Path dir;
   private final List<String> log = new ArrayList<>();

   private record Folder(Path root, String json) implements Source {
      @Override
      public String name() {
         return "a folder";
      }

      @Override
      public String file(String theme) {
         return this.root.getFileName() + "/" + theme + "/" + this.json;
      }

      @Override
      public String text(String theme) {
         try {
            Path file = this.root.resolve(theme).resolve(this.json);
            return Files.isRegularFile(file) ? Files.readString(file) : null;
         } catch (IOException e) {
            throw new UncheckedIOException(e);
         }
      }

      @Override
      public boolean has(String theme, String file) {
         return Files.isRegularFile(this.root.resolve(theme).resolve(file));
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

   private Look resolve(Choice choice) {
      return Themes.resolve(
         choice,
         new Themes.Library(
            List.of(new Folder(this.dir.resolve("themes"), "theme.json"), new Folder(EXAMPLE.getParent(), "theme.json")),
            List.of(new Folder(this.dir.resolve("frames"), "frame.json")),
            List.of(new Folder(this.dir.resolve("icons"), "icons.json"))
         ),
         this.log::add
      );
   }

   private void write(String file, String text) throws IOException {
      Path path = this.dir.resolve(file);
      Files.createDirectories(path.getParent());
      Files.writeString(path, text);
   }

   @Test
   void aThemeSaysOnlyWhatDiffers() {
      Look look = this.resolve(new Choice("example", Map.of()));
      Look simple = this.resolve(new Choice("floating", Map.of()));
      assertEquals(List.of(), this.log);
      assertEquals("My theme", look.name());
      for (Keys.Key key : Keys.all()) {
         if (key == Keys.ACCENT) {
            assertEquals(0xFFFFB13D, look.value(key));
         } else if (key == Keys.MARGIN) {
            assertEquals(6, look.value(key));
         } else {
            assertEquals(simple.value(key), look.value(key), key.name);
         }
      }

      for (String name : Pieces.names()) {
         Piece mine = look.piece(name);
         if (name.equals(Pieces.MENU)) {
            assertEquals("menu.png", mine.art().file());
            assertEquals(simple.piece(name).text(), mine.text());
         } else if (Pieces.normal(name).containsValue("@accent")) {
            assertTrue(mine.fill() == 0xFFFFB13D || mine.edge() == 0xFFFFB13D || mine.text() == 0xFFFFB13D, name + " follows the colour");
         } else {
            assertEquals(simple.piece(name), mine, name);
         }
      }

      Look.Icons own = look.icons().get(0);
      assertTrue(own.source().has(own.id(), own.file("copy")));
      assertFalse(own.source().has(own.id(), own.file("paste")));
   }

   @Test
   void thePageAboutThemesIsUpToDate() throws IOException {
      Path root = Path.of("").toAbsolutePath().getParent();
      String page = Files.readString(root.resolve("docs/themes.md"));
      Keys.all().forEach(key -> assertTrue(page.contains("`" + key.name + "`"), key.name));
      Pieces.names().forEach(piece -> assertTrue(page.contains("`" + piece + "`"), piece));
   }

   @Test
   void simpleMeansFloating() throws IOException {
      this.write("themes/floating/theme.json", "{\"name\": \"Floating\", \"colours\": {\"compass\": \"#121212\"}}");
      this.write("themes/mine/theme.json", "{\"parent\": \"simple\"}");
      assertEquals(0xFF121212, this.resolve(new Choice("mine", Map.of())).value(Keys.COMPASS));
      Choice saved = Choice.read("{\"theme\": \"simple\"}");
      assertEquals("floating", saved.theme());
      assertEquals("floating", this.resolve(saved).id());
      assertTrue(saved.write().contains("floating"), "who chose it keeps it, though another theme is the normal one now");
      assertEquals("vanilla", Choice.read("{}").theme());
      assertEquals(List.of(), this.log);
   }

   @Test
   void thePlayersIconsGoOverTheThemes() throws IOException {
      this.write("themes/mine/theme.json", "{\"icons\": \"coloured\"}");
      this.write("themes/mine/icons/copy.png", "");
      this.write("icons/coloured/icons.json", "{\"sprites\": \"chunkatlas:icon/coloured/\", \"numbers\": {\"icons-tinted\": 0}}");
      this.write("icons/white/icons.json", "{\"sprites\": \"chunkatlas:icon/white/\"}");
      Choice choice = new Choice("mine", Map.of());
      assertEquals(0, this.resolve(choice).value(Keys.ICONS_TINTED), "a set says whether its icons take the theme's colour");
      Look look = this.resolve(Choice.read(choice.withIcons("white").write()));
      assertEquals("white", look.icons().get(0).id());
      assertEquals(1, look.value(Keys.ICONS_TINTED));
      assertEquals(List.of(), this.log);
   }

   @Test
   void onlyAFrameIsMadeOfABlock() throws IOException {
      this.write("themes/mine/theme.json", "{\"pieces\": {\"minimap-frame-square\": {\"block\": \"player\"}, \"info-box\": {\"block\": \"minecraft:stone\"}, \"panel\": {\"block\": \"minecraft:stone\"}, \"minimap-frame-round\": {\"block\": \"no name\"}}}");
      Look look = this.resolve(new Choice("mine", Map.of()));
      assertEquals("player", look.piece(Pieces.MINIMAP_FRAME_SQUARE).block());
      assertEquals("minecraft:stone", look.piece(Pieces.INFO_BOX).block());
      assertEquals(null, look.piece(Pieces.PANEL).block());
      assertEquals(null, look.piece(Pieces.MINIMAP_FRAME_ROUND).block());
      assertEquals(2, this.log.size(), this.log.toString());
   }

   @Test
   void aBlockThatIsGoneGivesTheNormalOne() {
      List<String> blocks = List.of("minecraft:dark_oak_planks", "minecraft:stone");
      assertEquals("minecraft:stone", BlockSide.orNormal("minecraft:stone", "minecraft:dark_oak_planks", n -> blocks.contains(n) ? n : null, this.log::add));
      assertEquals(List.of(), this.log);
      assertEquals("minecraft:dark_oak_planks", BlockSide.orNormal("gone:block", "minecraft:dark_oak_planks", n -> blocks.contains(n) ? n : null, this.log::add));
      assertEquals(1, this.log.size());
      assertEquals((String)null, BlockSide.orNormal("gone:block", "gone:too", n -> blocks.contains(n) ? n : null, this.log::add));
   }

   @Test
   void anyFrameAndAnyIconsGoWithAnyTheme() throws IOException {
      this.write("themes/mine/theme.json", "{\"minimap-frame\": \"thick\", \"icons\": \"mine\", \"colours\": {\"compass\": \"#111111\"}}");
      this.write("frames/thin/frame.json", "{\"numbers\": {\"minimap-frame-width\": 1}, \"pieces\": {\"minimap-frame-round\": {\"edge\": \"#222222\"}}}");
      this.write("frames/thick/frame.json", "{\"parent\": \"thin\", \"numbers\": {\"minimap-frame-width\": 7}, \"colours\": {\"compass\": \"#333333\", \"compass-north\": \"#444444\"}}");
      this.write("icons/base/icons.json", "{\"sprites\": \"chunkatlas:icon/coloured/\"}");
      this.write("icons/mine/icons.json", "{\"parent\": \"base\"}");
      this.write("icons/mine/copy.png", "");
      Look look = this.resolve(new Choice("mine", Map.of()));
      assertEquals(List.of(), this.log);
      assertEquals(7, look.value(Keys.MINIMAP_FRAME));
      assertEquals(0xFF222222, look.piece(Pieces.MINIMAP_FRAME_ROUND).edge());
      assertEquals(0xFF111111, look.value(Keys.COMPASS), "the theme's own say is over the frame it names");
      assertEquals(0xFF444444, look.value(Keys.COMPASS_NORTH));
      assertEquals(List.of("mine icons/", "mine ", "base "), look.icons().stream().map(i -> i.id() + " " + i.folder()).toList());
      assertEquals("chunkatlas:icon/coloured/", look.icons().get(2).sprites());

      Look chosen = this.resolve(new Choice("mine", Map.of()).withFrame("thin"));
      assertEquals(1, chosen.value(Keys.MINIMAP_FRAME));
      assertEquals(Keys.COMPASS.normal, chosen.value(Keys.COMPASS), "the player's frame is the whole frame");

      this.write("frames/line/frame.json", "{}");
      Look simple = this.resolve(new Choice("mine", Map.of()).withFrame("simple"));
      assertEquals(Keys.MINIMAP_FRAME.normal, simple.value(Keys.MINIMAP_FRAME));
      assertEquals(List.of(), this.log);
   }

   @Test
   void aWrongValueIsOneLineAndTheParentsValue() throws IOException {
      this.write("themes/below/theme.json", "{\"colours\": {\"accent\": \"#123456\"}, \"pieces\": {\"menu\": {\"pad\": 9, \"fill\": \"#654321\"}}}");
      this.write("themes/wrong/theme.json", "{\"parent\": \"below\", \"colours\": {\"accent\": \"blue\", \"none\": \"#000000\"}, \"pieces\": {\"menu\": {\"pad\": \"wide\", \"fill\": 7}}}");
      Look look = this.resolve(new Choice("wrong", Map.of()));
      assertEquals(0xFF123456, look.value(Keys.ACCENT));
      assertEquals(9, look.piece(Pieces.MENU).pad());
      assertEquals(0xFF654321, look.piece(Pieces.MENU).fill());
      assertEquals(4, this.log.size(), this.log.toString());
      assertTrue(this.log.contains("themes/wrong/theme.json: accent: blue is not a colour (#RRGGBB or #AARRGGBB)"), this.log.toString());
      assertTrue(this.log.contains("themes/wrong/theme.json: none: there is no such colour"), this.log.toString());
      assertTrue(this.log.contains("themes/wrong/theme.json: menu: pad: wide is not a number"), this.log.toString());
   }

   @Test
   void aPieceCanBeLikeAnotherOfTheSameFile() throws IOException {
      this.write("themes/t/theme.json", "{\"pieces\": {\"menu\": {\"fill\": \"#010101\", \"pad\": 5}, \"card\": {\"like\": \"menu\", \"pad\": 6}, \"bar\": {\"like\": \"nothing\"}, \"panel\": {\"like\": \"panel\"}}}");
      Look look = this.resolve(new Choice("t", Map.of()));
      assertEquals(0xFF010101, look.piece(Pieces.CARD).fill());
      assertEquals(6, look.piece(Pieces.CARD).pad());
      assertEquals(2, this.log.size(), this.log.toString());
   }
}
