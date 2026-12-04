package dev.chunkatlas.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ThemesTest {
   private static final class Mem implements Source {
      final String name;
      final Map<String, String> texts = new HashMap<>();
      final Set<String> files = new HashSet<>();

      Mem(String name) {
         this.name = name;
      }

      Mem theme(String id, String text, String... pictures) {
         this.texts.put(id, text);
         for (String f : pictures) {
            this.files.add(id + "/" + f);
         }

         return this;
      }

      @Override
      public String name() {
         return this.name;
      }

      @Override
      public String text(String theme) {
         return this.texts.get(theme);
      }

      @Override
      public boolean has(String theme, String file) {
         return this.files.contains(theme + "/" + file);
      }

      @Override
      public String resource(String theme, String file) {
         return "chunkatlas:themes/" + theme + "/" + file;
      }

      @Override
      public byte[] bytes(String theme, String file) {
         return null;
      }
   }

   private final List<String> log = new ArrayList<>();

   private Look resolve(String id, Map<String, String> changes, Source... sources) {
      return Themes.resolve(id, List.of(sources), changes, this.log::add);
   }

   @Test
   void withoutAnyThemeFileSimpleIsTheCodesNormalValues() {
      Look look = this.resolve(Themes.ROOT, Map.of());
      for (Keys.Key key : Keys.all()) {
         assertEquals(key.normal, look.value(key), key.name);
      }

      for (String name : Pieces.names()) {
         assertNotNull(look.piece(name), name);
         assertEquals(Pieces.normal(name).containsKey("sprite"), look.piece(name).picture(), name);
      }

      assertEquals(0x99000000, look.piece(Pieces.PANEL).fill());
      assertEquals(0x66000000, look.piece(Pieces.PANEL).edge());
      assertEquals(0xFF8FB8FF, look.piece(Pieces.BUTTON_MAIN).edge());
      assertTrue(this.log.isEmpty(), this.log.toString());
   }

   @Test
   void keysAndFieldsAreUnique() {
      Set<String> names = new HashSet<>();
      Set<String> fields = new HashSet<>();
      for (Keys.Key key : Keys.all()) {
         assertTrue(names.add(key.name), key.name);
         for (String f : key.fields.split(",")) {
            assertTrue(fields.add(f), f);
         }
      }
   }

   @Test
   void aThemeStatesOnlyWhatItChangesAndTheRestComesFromItsParents() {
      Mem mem = new Mem("mod")
         .theme("warm", "{\"name\":\"Warm\",\"colours\":{\"accent\":\"#FF8800\",\"panel\":\"#80102030\"},\"numbers\":{\"margin\":6}}")
         .theme("warmer", "{\"parent\":\"warm\",\"colours\":{\"accent\":\"#FF0000\"},\"pieces\":{\"panel\":{\"pad\":5}}}");
      Look look = this.resolve("warmer", Map.of(), mem);
      assertEquals("warmer", look.id());
      assertEquals(0xFFFF0000, look.value(Keys.ACCENT));
      assertEquals(0x80102030, look.value(Keys.PANEL));
      assertEquals(6, look.value(Keys.MARGIN));
      assertEquals(Keys.TILE.normal, look.value(Keys.TILE));
      assertEquals(0x80102030, look.piece(Pieces.PANEL).fill());
      assertEquals(5, look.piece(Pieces.PANEL).pad());
      assertTrue(look.piece(Pieces.PANEL).shadow());
      assertEquals(0xFFFF0000, look.piece(Pieces.UNDERLINE).fill());
      assertTrue(this.log.isEmpty(), this.log.toString());
   }

   @Test
   void numbersAreBroughtInsideTheirLimits() {
      Mem mem = new Mem("mod").theme("big", "{\"numbers\":{\"tile\":900,\"margin\":-5,\"icons-tinted\":7,\"gap\":2.6}}");
      Look look = this.resolve("big", Map.of(), mem);
      assertEquals(Keys.TILE.most, look.value(Keys.TILE));
      assertEquals(Keys.MARGIN.least, look.value(Keys.MARGIN));
      assertEquals(1, look.value(Keys.ICONS_TINTED));
      assertEquals(3, look.value(Keys.GAP));
   }

   @Test
   void aBrokenFileFallsBackToSimpleWithOneLogLine() {
      Mem mem = new Mem("config").theme("bad", "{\"colours\": {\"accent\": ");
      Look look = this.resolve("bad", Map.of(), mem);
      assertEquals(Themes.ROOT, look.id());
      assertEquals(Keys.ACCENT.normal, look.value(Keys.ACCENT));
      assertEquals(2, this.log.size(), this.log.toString());
   }

   @Test
   void aMissingThemeFallsBackToSimple() {
      Look look = this.resolve("nothing", Map.of(), new Mem("mod"));
      assertEquals(Themes.ROOT, look.id());
      assertEquals(1, this.log.size());
   }

   @Test
   void aBadValueKeepsTheThemesOtherValues() {
      Mem mem = new Mem("mod").theme("odd", "{\"colours\":{\"accent\":\"red\",\"warning\":\"#00FF00\"},\"numbers\":{\"tile\":\"wide\"},\"pieces\":{\"nothing\":{},\"panel\":{\"fill\":12}}}");
      Look look = this.resolve("odd", Map.of(), mem);
      assertEquals(Keys.ACCENT.normal, look.value(Keys.ACCENT));
      assertEquals(0xFF00FF00, look.value(Keys.WARNING));
      assertEquals(Keys.TILE.normal, look.value(Keys.TILE));
      assertEquals(Keys.PANEL.normal, look.piece(Pieces.PANEL).fill());
      assertEquals(4, this.log.size(), this.log.toString());
   }

   @Test
   void aParentThatIsMissingOrGoesRoundBecomesSimple() {
      Mem mem = new Mem("mod")
         .theme("orphan", "{\"parent\":\"gone\",\"colours\":{\"accent\":\"#112233\"}}")
         .theme("a", "{\"parent\":\"b\"}")
         .theme("b", "{\"parent\":\"a\",\"colours\":{\"soft\":\"#010101\"}}");
      assertEquals(0xFF112233, this.resolve("orphan", Map.of(), mem).value(Keys.ACCENT));
      assertEquals(1, this.log.size());
      this.log.clear();
      Look round = this.resolve("a", Map.of(), mem);
      assertEquals(0xFF010101, round.value(Keys.SOFT));
      assertFalse(this.log.isEmpty());
   }

   private static final String NINE = "{\"pieces\":{\"panel\":{\"texture\":\"panel.png\",\"size\":[16,16],\"cut\":[4,4,4,4],\"tile\":true}}}";

   @Test
   void aPieceCanBeACutPicture() {
      Mem mem = new Mem("mod").theme("art", NINE, "panel.png");
      Piece panel = this.resolve("art", Map.of(), mem).piece(Pieces.PANEL);
      assertTrue(panel.picture());
      assertEquals("panel.png", panel.art().file());
      assertEquals("art", panel.art().theme());
      assertEquals(16, panel.texW());
      assertEquals(4, panel.left());
      assertEquals(4, panel.bottom());
      assertTrue(panel.tile());
      assertEquals("chunkatlas:themes/art/panel.png", panel.art().source().resource("art", "panel.png"));
      assertTrue(this.log.isEmpty(), this.log.toString());
   }

   @Test
   void aPieceCanBeASpriteOfTheGame() {
      Mem mem = new Mem("mod")
         .theme("art", NINE, "panel.png")
         .theme("game", "{\"parent\":\"art\",\"pieces\":{\"panel\":{\"sprite\":\"minecraft:popup/background\"},"
            + "\"bar\":{\"sprite\":\"minecraft:hud/hotbar\",\"size\":[182,22],\"cut\":[1,1,1,1],\"tile\":true,\"grow\":[1,2,3,4]},\"menu\":{\"sprite\":\"No name\"}}}")
         .theme("back", "{\"parent\":\"game\",\"pieces\":{\"panel\":{\"texture\":\"p.png\",\"size\":[8,8],\"cut\":[1,1,1,1]},\"bar\":{\"texture\":\"\"}}}", "p.png");
      Look game = this.resolve("game", Map.of(), mem);
      Piece panel = game.piece(Pieces.PANEL);
      assertTrue(panel.picture());
      assertEquals("minecraft:popup/background", panel.sprite());
      assertEquals(0, panel.texW());
      assertFalse(panel.tile());
      assertEquals(null, panel.art());
      Piece bar = game.piece(Pieces.BAR);
      assertEquals(182, bar.texW());
      assertEquals(new Piece.Grow(1, 2, 3, 4), bar.grow());
      assertFalse(game.piece(Pieces.MENU).picture());
      assertEquals(1, this.log.size(), this.log.toString());
      this.log.clear();
      Look back = this.resolve("back", Map.of(), mem);
      assertEquals("p.png", back.piece(Pieces.PANEL).art().file());
      assertEquals(null, back.piece(Pieces.PANEL).sprite());
      assertFalse(back.piece(Pieces.BAR).picture());
   }

   @Test
   void aMissingPictureLeavesThePieceAsItsParentHadIt() {
      Mem mem = new Mem("mod")
         .theme("art", NINE, "panel.png")
         .theme("child", "{\"parent\":\"art\",\"pieces\":{\"panel\":{\"texture\":\"gone.png\",\"size\":[8,8],\"cut\":[2,2,2,2]}}}");
      Piece panel = this.resolve("child", Map.of(), mem).piece(Pieces.PANEL);
      assertEquals("panel.png", panel.art().file());
      assertEquals(1, this.log.size());
      this.log.clear();
      Mem alone = new Mem("mod").theme("art", NINE);
      Piece fill = this.resolve("art", Map.of(), alone).piece(Pieces.PANEL);
      assertFalse(fill.picture());
      assertEquals(Keys.PANEL.normal, fill.fill());
      assertEquals(1, this.log.size());
   }

   @Test
   void aPictureThatDoesntFitItsCutsIsLeftOut() {
      Mem mem = new Mem("mod").theme("art", "{\"pieces\":{\"menu\":{\"texture\":\"m.png\",\"size\":[8,8],\"cut\":[4,4,4,4]},\"panel\":{\"texture\":\"../x.png\",\"size\":[8,8],\"cut\":[1,1,1,1]}}}", "m.png", "../x.png");
      Look look = this.resolve("art", Map.of(), mem);
      assertFalse(look.piece(Pieces.MENU).picture());
      assertFalse(look.piece(Pieces.PANEL).picture());
      assertEquals(2, this.log.size(), this.log.toString());
   }

   @Test
   void theTexturesOfAnEarlierSourceHideALaterOnesTheme() {
      Mem config = new Mem("config").theme("same", "{\"colours\":{\"accent\":\"#0000FF\"}}");
      Mem pack = new Mem("pack").theme("same", "{\"colours\":{\"accent\":\"#00FF00\"}}").theme("only-pack", "{\"colours\":{\"accent\":\"#00FF00\"}}");
      Mem mod = new Mem("mod").theme("same", "{\"colours\":{\"accent\":\"#FF0000\"}}").theme("only-mod", "{\"colours\":{\"accent\":\"#FF0000\"}}");
      assertEquals(0xFF0000FF, this.resolve("same", Map.of(), config, pack, mod).value(Keys.ACCENT));
      assertEquals(0xFF00FF00, this.resolve("same", Map.of(), pack, mod).value(Keys.ACCENT));
      assertEquals(0xFFFF0000, this.resolve("same", Map.of(), mod, pack).value(Keys.ACCENT));
      assertEquals(0xFF00FF00, this.resolve("only-pack", Map.of(), config, pack, mod).value(Keys.ACCENT));
      assertEquals(0xFFFF0000, this.resolve("only-mod", Map.of(), config, pack, mod).value(Keys.ACCENT));
   }

   @Test
   void aBrokenThemeInAnEarlierSourceIsNotSkippedForALaterOne() {
      Mem config = new Mem("config").theme("same", "nonsense");
      Mem mod = new Mem("mod").theme("same", "{\"colours\":{\"accent\":\"#FF0000\"}}");
      assertEquals(Keys.ACCENT.normal, this.resolve("same", Map.of(), config, mod).value(Keys.ACCENT));
   }

   @Test
   void thePlayersChangesComeOnTopOfTheTheme() {
      Mem mem = new Mem("mod").theme("warm", "{\"colours\":{\"accent\":\"#FF8800\"},\"numbers\":{\"margin\":6}}");
      Map<String, String> changes = new HashMap<>();
      changes.put("accent", "#10203040");
      changes.put("margin", "99");
      changes.put("piece.panel.pad", "9");
      changes.put("piece.panel.fill", "@accent");
      changes.put("piece.panel.shadow", "false");
      Look look = this.resolve("warm", changes, mem);
      assertEquals(0x10203040, look.value(Keys.ACCENT));
      assertEquals(Keys.MARGIN.most, look.value(Keys.MARGIN));
      assertEquals(9, look.piece(Pieces.PANEL).pad());
      assertEquals(0x10203040, look.piece(Pieces.PANEL).fill());
      assertFalse(look.piece(Pieces.PANEL).shadow());
      assertTrue(this.log.isEmpty(), this.log.toString());
   }

   @Test
   void changesThatAreNotKeysAreIgnoredAndLogged() {
      Map<String, String> changes = new HashMap<>();
      changes.put("no-such-key", "1");
      changes.put("accent", "blue");
      changes.put("piece.panel.texture", "x.png");
      changes.put("piece.nothing.fill", "#000000");
      Look look = this.resolve(Themes.ROOT, changes, new Mem("mod"));
      assertEquals(Keys.ACCENT.normal, look.value(Keys.ACCENT));
      assertFalse(look.piece(Pieces.PANEL).picture());
      assertEquals(4, this.log.size(), this.log.toString());
   }

   @Test
   void theMinimapFrameCanComeFromAnotherTheme() {
      Choice c = Choice.read("{\"theme\":\"paper\",\"minimap-frame\":\"simple\"}");
      assertEquals("line", c.frame(), "what the line was called at first");
      assertEquals("line", Choice.read(c.write()).frame());
      assertFalse(Choice.normal().withFrame("paper").isNormal());
      assertTrue(Choice.normal().withFrame("paper").withFrame(null).isNormal());
      assertNull(Choice.read("{\"theme\":\"paper\",\"minimap-frame\":\"../etc\"}").frame());
   }

   @Test
   void theChoiceIsAFileOnlyWhenSomethingDiffers() {
      assertTrue(Choice.normal().isNormal());
      assertTrue(Choice.read("garbage").isNormal());
      assertTrue(Choice.read("{\"theme\":\"vanilla\"}").isNormal());
      assertEquals("vanilla", Choice.normal().theme(), "who never chose one has Minecraft's own look");
      assertEquals("vanilla", Choice.read("{}").theme());
      assertFalse(Choice.read("{\"theme\":\"floating\"}").isNormal(), "who chose Floating keeps it");
      assertFalse(Choice.read("{\"theme\":\"simple\"}").isNormal(), "simple is what Floating was called");
      assertEquals("floating", Choice.read("{\"theme\":\"simple\"}").theme());
      Choice c = Choice.read("{\"theme\":\"paper\",\"changes\":{\"accent\":\"#FF0000\",\"margin\":6,\"piece.panel.shadow\":false}}");
      assertEquals("paper", c.theme());
      assertEquals("6", c.changes().get("margin"));
      assertEquals("false", c.changes().get("piece.panel.shadow"));
      Choice again = Choice.read(c.write());
      assertEquals(c.theme(), again.theme());
      assertEquals(c.changes(), again.changes());
      assertEquals("vanilla", Choice.read("{\"theme\":\"../etc\"}").theme());
      assertNull(Choice.read("{\"theme\":\"x\"}").changes().get("accent"));
   }
}
