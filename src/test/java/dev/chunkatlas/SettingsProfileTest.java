package dev.chunkatlas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.engine.Profiles;
import java.io.IOException;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SettingsProfileTest {
   private static final Set<String> NOT_IN_PROFILES = Set.of();

   @BeforeAll
   static void home() throws IOException {
      System.setProperty("chunkatlas.home", Files.createTempDirectory("settings-profile").toString());
      ProfileStore.reload();
   }

   private static final Set<String> NOT_OPTIONS = Set.of("key.", "profile.last");

   private static Set<String> keysInSource() throws IOException {
      java.nio.file.Path file = java.nio.file.Path.of("src/main/java/dev/chunkatlas/Settings.java");
      if (!Files.isRegularFile(file)) {
         file = java.nio.file.Path.of("../../").resolve(file);
      }

      String source = Files.readString(file);
      Set<String> keys = new java.util.TreeSet<>();
      java.util.regex.Matcher m = java.util.regex.Pattern
         .compile("\\b(?:flag|number|text|putFlag|putNumber|putText|reading|getProperty|setProperty|remove|containsKey)\\(\\s*\"([^\"]+)\"").matcher(source);
      while (m.find()) {
         keys.add(m.group(1));
      }

      return keys;
   }

   @Test
   void everyStoredSettingIsInAProfileOrOnTheExcludedList() throws IOException {
      Map<String, String> options = Settings.options();
      Set<String> stored = keysInSource();
      assertTrue(stored.size() > 40, "found " + stored.size());
      for (String key : stored) {
         assertTrue(options.containsKey("s." + key) || NOT_IN_PROFILES.contains(key) || NOT_OPTIONS.contains(key), key);
      }

      for (String key : new String[]{"seed.features", "seed.icons", "map.scale_bar", "map.grid", "map.pause", "map.closest_zoom", "map.zoom_buttons", "map.open_animation", "map.pan_speed", "map.unexplored", "edit_mode", "border.message"}) {
         assertTrue(options.containsKey("s." + key), key);
      }

      for (String key : options.keySet()) {
         assertFalse(key.startsWith("s.key.") || key.equals("s.profile.last"), key);
      }
   }

   @Test
   void aComputedGetterIsNeverAnOptionAndEachKeyIsWrittenOnceFromItsOwnGetter() {
      Settings.mapStyle("vanilla");
      Map<String, String> options = Settings.options();
      assertEquals("vanilla", options.get("s.look.style"));
      Settings.mapStyle("classic");
      Settings.apply(Map.of("s.look.style", "vanilla"));
      assertEquals("vanilla", Settings.mapStyle());
      Settings.apply(Map.of("s.look.detailed", "true", "s.look.style", ""));
      assertEquals("classic", Settings.mapStyle());
      Settings.apply(Map.of("s.look.detailed", "false"));
      assertEquals("vanilla", Settings.mapStyle());
      Map<String, String> again = Settings.options();
      assertEquals(options, again);
      assertEquals(new java.util.ArrayList<>(new java.util.TreeSet<>(again.keySet())), new java.util.ArrayList<>(again.keySet()));
   }

   @Test
   void aValueThatDoesNotFitLeavesTheCurrentOneForFlagsAndNumbers() {
      Settings.unexplored(1);
      Settings.exploreRange(8);
      Settings.gridMode(2);
      Settings.shading(2);
      Settings.footstepsFade(30);
      Settings.seedIcons(2);
      Settings.cacheMb(256);
      Map<String, String> bad = new LinkedHashMap<>();
      bad.put("s.map.unexplored", "9");
      bad.put("s.map.explore_range", "5");
      bad.put("s.map.grid", "maybe");
      bad.put("s.look.shading", "-4");
      bad.put("s.footsteps.fade", "20");
      bad.put("s.seed.icons", "x");
      bad.put("s.cache_mb", "3");
      Map<String, String> before = Settings.options();
      Settings.apply(bad);
      assertEquals(before, Settings.options());
      Settings.apply(Map.of("s.map.unexplored", "0", "s.map.grid", "0", "s.seed.icons", "0"));
      assertEquals(0, Settings.unexplored());
      assertEquals(0, Settings.gridMode());
      assertEquals(0, Settings.seedIcons());
      assertEquals(8, Settings.exploreRange());
   }

   @Test
   void shadingAndPlantsDefaultToTheInBetweenLookAndSavedLevelsKeepTheirMeaning() {
      int mask = dev.chunkatlas.engine.TileRenderer.SHADE_OFF | dev.chunkatlas.engine.TileRenderer.SHADE_STRONG | dev.chunkatlas.engine.TileRenderer.SHADE_MEDIUM
         | dev.chunkatlas.engine.TileRenderer.PLANTS;
      Settings.reset("look.shading", "look.plants");
      assertEquals(3, Settings.shading());
      assertTrue(Settings.plants());
      assertEquals(dev.chunkatlas.engine.TileRenderer.SHADE_MEDIUM | dev.chunkatlas.engine.TileRenderer.PLANTS, Settings.lookBits() & mask);
      Settings.apply(Map.of("s.look.shading", "2", "s.look.plants", "false"));
      assertEquals(2, Settings.shading());
      assertEquals(dev.chunkatlas.engine.TileRenderer.SHADE_STRONG, Settings.lookBits() & mask);
      Settings.apply(Map.of("s.look.shading", "1"));
      assertEquals(0, Settings.lookBits() & mask);
      Settings.reset("look.shading", "look.plants");
   }

   private static Map<String, String> now() {
      Map<String, String> m = new LinkedHashMap<>(Settings.options());
      m.putAll(new dev.chunkatlas.minimap.Config().options());
      return m;
   }

   private static String shown() {
      return Profiles.match(now(), ProfileStore.saved(), Settings.lastProfile());
   }

   @Test
   void aSavedProfileThatMatchesABuiltInIsStillShownOnceChosenAndCanBeDeleted() {
      Settings.apply(Profiles.FULL);
      Settings.lastProfile(null);
      assertTrue(ProfileStore.save("Mine", now()));
      assertEquals("Full", shown());
      Settings.lastProfile("Mine");
      assertEquals("Mine", shown());
      Settings.unexplored(2);
      assertEquals(Profiles.CUSTOM, shown());
      Settings.unexplored(0);
      assertEquals("Mine", shown());
      assertTrue(ProfileStore.delete("Mine"));
      assertNull(ProfileStore.saved().get("Mine"));
      assertNull(Settings.lastProfile());
   }

   @Test
   void atMostTwelveProfilesAreSavedButOneThatExistsCanBeReplaced() {
      for (String n : ProfileStore.saved().keySet().toArray(new String[0])) {
         ProfileStore.delete(n);
      }

      for (int i = 0; i < Profiles.SAVED_MAX; i++) {
         assertTrue(ProfileStore.save("P" + i, Map.of("s.grid", "true")));
      }

      assertFalse(ProfileStore.save("One more", Map.of("s.grid", "true")));
      assertTrue(ProfileStore.save("p3", Map.of("s.grid", "false")));
      assertEquals(Profiles.SAVED_MAX, ProfileStore.saved().size());
   }

   @Test
   void timeOfDayAndCloudsGoInProfilesAndComeBackFromThem() {
      Map<String, String> options = Settings.options();
      assertTrue(options.containsKey("s.look.time"));
      assertTrue(options.containsKey("s.look.clouds"));
      assertEquals(Integer.toString(Settings.OWN_TIME), options.get("s.look.time"));
      Settings.liveTime(60);
      Settings.clouds(false);
      Map<String, String> saved = Settings.options();
      Settings.liveTime(-10);
      Settings.clouds(true);
      Settings.apply(saved);
      assertEquals(60, Settings.liveTime());
      assertFalse(Settings.clouds());
      Settings.apply(options);
      assertEquals(Settings.OWN_TIME, Settings.liveTime());
      assertTrue(Settings.clouds());
   }
}
