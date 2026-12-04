package dev.chunkatlas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SettingsMapOptionsTest {
   private static Path home;

   private static void file(String... lines) throws IOException, ReflectiveOperationException {
      home = Files.createTempDirectory("map-options");
      System.setProperty("chunkatlas.home", home.toString());
      Files.writeString(home.resolve("settings.properties"), String.join("\n", lines) + "\n");
      forget();
   }

   private static void forget() throws ReflectiveOperationException {
      java.lang.reflect.Field f = Settings.class.getDeclaredField("values");
      f.setAccessible(true);
      f.set(null, null);
   }

   @BeforeEach
   void clean() throws Exception {
      file();
   }

   @AfterAll
   static void leave() throws ReflectiveOperationException {
      forget();
   }

   @Test
   void theNewOptionsStartWhereTheMapWasBefore() {
      assertTrue(Settings.mapPause());
      assertEquals(0, Settings.closestZoom());
      assertFalse(Settings.zoomButtons());
      assertFalse(Settings.openAnimation());
      assertTrue(Settings.scaleBar());
      assertEquals(1, Settings.panSpeed());
      assertEquals(0, Settings.gridMode());
   }

   @Test
   void aFileOfThreeLinesKeepsThemAndTheRestIsDefault() throws Exception {
      file("grid=false", "map.pan_speed=2", "map.scale_bar=false");
      assertEquals(2, Settings.panSpeed());
      assertFalse(Settings.scaleBar());
      assertEquals(0, Settings.gridMode());
      assertTrue(Settings.mapPause());
      assertEquals(0, Settings.closestZoom());
      assertEquals("TERRAIN", Settings.mapView());
   }

   @Test
   void anEmptyFileIsAllDefaults() throws Exception {
      Files.writeString(home.resolve("settings.properties"), "");
      forget();
      assertTrue(Settings.mapPause());
      assertEquals(1, Settings.panSpeed());
      assertTrue(Settings.scaleBar());
   }

   @Test
   void anOldGridThatWasOnDrawsBothKindsOfLine() throws Exception {
      file("grid=true");
      assertEquals(3, Settings.gridMode());
      Settings.gridMode(1);
      assertEquals(1, Settings.gridMode());
      file("grid=false");
      assertEquals(0, Settings.gridMode());
   }

   @Test
   void theScaleBarKeepsAnOldChoiceFromTheSeedMapTab() throws Exception {
      file("seed.scale_bar=false");
      assertFalse(Settings.scaleBar());
      Settings.scaleBar(true);
      assertTrue(Settings.scaleBar());
      assertTrue(Settings.options().containsKey("s.map.scale_bar"));
      file("seed.scale_bar=true");
      assertTrue(Settings.scaleBar());
   }

   @Test
   void numbersOutsideTheirChoicesAreHeldInside() {
      Settings.closestZoom(7);
      Settings.panSpeed(-3);
      Settings.gridMode(9);
      assertEquals(2, Settings.closestZoom());
      assertEquals(0, Settings.panSpeed());
      assertEquals(3, Settings.gridMode());
   }

   @Test
   void everyNewOptionIsInAProfile() {
      var options = Settings.options();
      for (String key : new String[]{"map.pause", "map.closest_zoom", "map.zoom_buttons", "map.open_animation", "map.scale_bar", "map.pan_speed", "map.grid"}) {
         assertTrue(options.containsKey("s." + key), key);
      }
   }

   @Test
   void olderLooksAreReadAsStyles() throws Exception {
      file("look.detailed=false\nlook.night=true");
      assertEquals("vanilla", Settings.mapStyle());
      assertEquals("vanilla", Settings.options().get("s.look.style"));
      org.junit.jupiter.api.Assertions.assertFalse(Settings.mapLeans());
      assertTrue(Settings.night());
      file("look.detailed=true\nlook.style=\nlook.leans=true");
      assertEquals("classic", Settings.mapStyle());
      org.junit.jupiter.api.Assertions.assertFalse(Settings.mapLeans());
      file("look.detailed=true\nlook.style=storybook\nlook.leans=true");
      assertEquals("storybook", Settings.mapStyle());
      assertTrue(Settings.mapLeans());
      file("look.night=true");
      assertEquals("classic", Settings.mapStyle());
   }

   @Test
   void theMinimapMatchIsOnAndTheViewTheTerrainUntilChosen() throws Exception {
      file("look.night=true");
      assertTrue(Settings.minimapMatch());
      assertEquals("TERRAIN", Settings.mapView());
      assertEquals("true", Settings.options().get("s.map.minimap_match"));
      assertEquals("TERRAIN", Settings.options().get("s.map.view"));
      Settings.minimapMatch(false);
      Settings.mapView("LAST_CHANGED");
      assertEquals("LAST_CHANGED", Settings.options().get("s.map.view"));
      Settings.reset("map.minimap_match", "map.view");
      assertTrue(Settings.minimapMatch());
      assertEquals("TERRAIN", Settings.mapView());
   }
}
