package dev.chunkatlas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.engine.Style;
import dev.chunkatlas.engine.StyleFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MapStylesTest {
   private Path home;

   private static void forget() throws ReflectiveOperationException {
      java.lang.reflect.Field f = Settings.class.getDeclaredField("values");
      f.setAccessible(true);
      f.set(null, null);
   }

   private void begin(String... lines) throws IOException, ReflectiveOperationException {
      Files.writeString(this.home.resolve("settings.properties"), String.join("\n", lines) + "\n");
      forget();
      MapStyles.reload();
   }

   @BeforeEach
   void clean() throws Exception {
      this.home = Files.createTempDirectory("map-styles");
      System.setProperty("chunkatlas.home", this.home.toString());
      this.begin("look.style=golden", "look.leans=true");
   }

   @AfterAll
   static void leave() throws Exception {
      System.setProperty("chunkatlas.home", Files.createTempDirectory("map-styles").toString());
      forget();
      MapStyles.reload();
   }

   private TreeMap<String, String> files() throws IOException {
      TreeMap<String, String> out = new TreeMap<>();
      Path styles = this.home.resolve("styles");
      if (Files.isDirectory(styles)) {
         try (var all = Files.walk(styles)) {
            for (Path p : all.filter(Files::isRegularFile).toList()) {
               out.put(styles.relativize(p).toString().replace('\\', '/'), Files.readString(p));
            }
         }
      }

      return out;
   }

   private static void grain(double v) {
      StyleFile f = MapStyles.file();
      MapStyles.show(f.with(f.style().with(Style.GRAIN, v)));
   }

   @Test
   void withoutAChangeEveryStyleIsTheShippedOneAndNothingIsWritten() throws Exception {
      Settings.clouds(true);
      Settings.cloudShadows(true);
      for (String id : Style.SHIPPED) {
         Settings.mapStyle(id);
         assertEquals(Style.shipped(id).still(), MapStyles.now(), id);
         assertEquals(Style.shipped(id).flat().still(), MapStyles.flat(), id);
         assertEquals(Style.shipped(id), MapStyles.live(), id);
         assertTrue(MapStyles.save());
      }

      Settings.clouds(false);
      Settings.cloudShadows(false);
      assertTrue(this.files().isEmpty());
   }

   @Test
   void changesToAShippedStyleAreAFileOfTheirOwn() throws Exception {
      Style before = MapStyles.now();
      grain(1.25);
      assertNotEquals(before, MapStyles.now());
      assertTrue(MapStyles.save());
      assertEquals("{\n  \"grain\": 1.25\n}\n", this.files().get("changes/golden.json"));
      assertEquals(1, this.files().size());
      MapStyles.reload();
      assertEquals(1.25, MapStyles.now().get(Style.GRAIN));
      assertEquals(Style.shipped("golden").get(Style.GRAIN), MapStyles.base().style().get(Style.GRAIN));
      MapStyles.show(MapStyles.base());
      MapStyles.save();
      assertTrue(this.files().isEmpty());
      assertEquals(before, MapStyles.now());
   }

   @Test
   void whatTheCardReadsPaintsNothingAgain() {
      Style before = MapStyles.now();
      StyleFile f = MapStyles.file();
      MapStyles.show(f.with(f.style().with(Style.LIVE_WIND, 1.9)));
      assertSame(before, MapStyles.now());
      assertEquals(1.9, MapStyles.live().get(Style.LIVE_WIND));
   }

   @Test
   void aStyleOfTheirOwnIsAWholeFileThatSaysWhereItIsFrom() throws Exception {
      grain(1.25);
      assertTrue(MapStyles.add("My look", MapStyles.file()));
      assertEquals("my:My look", MapStyles.chosen());
      String text = this.files().get("My look.json");
      assertTrue(text.contains("\"from\": \"golden\"") && text.contains("\"lean\"") && text.contains("\"hours\""));
      assertEquals(MapStyles.file(), StyleFile.read(text));
      assertEquals(StyleFile.shipped("golden"), MapStyles.base());
      assertNull(MapStyles.free("my LOOK"));
      assertEquals("My look 2", MapStyles.freeLike("My look"));
      assertEquals("My Vanilla game light", MapStyles.freeLike("My Vanilla (game light)"));
      assertTrue(MapStyles.rename("Other"));
      assertEquals(List.of("Other.json"), List.copyOf(this.files().keySet()));
      assertTrue(MapStyles.delete());
      assertEquals("golden", MapStyles.chosen());
      assertTrue(this.files().isEmpty());
      assertFalse(MapStyles.delete());
      assertFalse(MapStyles.rename("Golden"));
   }

   @Test
   void oldSettingsAreTakenOverOnce() throws Exception {
      this.begin("look.style=golden", "look.leans=true", "style.golden.grain=1.5", "style.golden.ink-colour=\\#102030", "style.golden.lean=nonsense", "style.gone.grain=1");
      assertEquals(1.5, MapStyles.now().get(Style.GRAIN));
      assertEquals(0.5, MapStyles.now().get(Style.LEAN));
      assertEquals("{\n  \"ink-colour\": \"#102030\",\n  \"grain\": 1.5\n}\n".length(), this.files().get("changes/golden.json").length());
      forget();
      String kept = Files.readString(this.home.resolve("settings.properties"));
      assertFalse(kept.contains("style.golden."));
      assertTrue(kept.contains("style.gone.grain"));
      MapStyles.show(MapStyles.base());
      MapStyles.save();
      MapStyles.reload();
      assertEquals(Style.shipped("golden").get(Style.GRAIN), MapStyles.now().get(Style.GRAIN));
   }

   @Test
   void whatCouldNotBeSavedStaysAndIsTriedAgain() throws Exception {
      Path styles = this.home.resolve("styles");
      Files.writeString(styles, "");
      grain(1.25);
      assertFalse(MapStyles.save());
      assertTrue(MapStyles.unsaved());
      MapStyles.reload();
      assertEquals(1.25, MapStyles.now().get(Style.GRAIN));
      Files.delete(styles);
      assertTrue(MapStyles.save());
      assertFalse(MapStyles.unsaved());
      MapStyles.reload();
      assertEquals(1.25, MapStyles.now().get(Style.GRAIN));
   }

   @Test
   void everyCopiedStyleCanBePasted() {
      for (String id : Style.SHIPPED) {
         StyleFile f = StyleFile.shipped(id);
         assertEquals(f, MapStyles.pasted(f.write("Any")), id);
      }

      for (String no : new String[]{"", "lean", "[]", "{}", "{\"name\": \"x\"}", "{\"lean\": "}) {
         assertNull(MapStyles.pasted(no), no);
      }
   }

   @Test
   void aBrokenOrHugeFileIsLeftOutAndNeverWrittenOver() throws Exception {
      Path styles = this.home.resolve("styles");
      Files.createDirectories(styles.resolve("changes"));
      String huge = "{\"lean\": 0.2}" + " ".repeat((int)MapStyles.MOST_BYTES);
      Files.writeString(styles.resolve("Broken.json"), "{\"lean\": ");
      Files.writeString(styles.resolve("Huge.json"), huge);
      Files.writeString(styles.resolve("Good.json"), "{\"lean\": 0.25}");
      Files.writeString(styles.resolve("changes/golden.json"), "{\"grain\": 1, \"hours\": [{\"hour\": \"x\"}]}");
      MapStyles.reload();
      assertEquals(List.of("my:Good"), MapStyles.ids().stream().filter(MapStyles::isOwn).toList());
      assertEquals(Style.shipped("golden").still(), MapStyles.now());
      assertEquals(List.of("Broken", "Huge"), MapStyles.broken());
      assertNull(MapStyles.free("Broken"));
      assertNull(MapStyles.free("huge"));
      grain(2.0);
      assertTrue(MapStyles.save());
      TreeMap<String, String> files = this.files();
      assertEquals("{\"lean\": ", files.get("Broken.json"));
      assertEquals(huge, files.get("Huge.json"));
      assertEquals("{\"grain\": 1, \"hours\": [{\"hour\": \"x\"}]}", files.get("changes/golden.json"));
      assertEquals("{\n  \"grain\": 2\n}\n", files.get("changes/golden-2.json"));
      MapStyles.reload();
      assertEquals(2.0, MapStyles.now().get(Style.GRAIN));
   }
}
