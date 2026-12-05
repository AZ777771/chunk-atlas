package dev.chunkatlas.minimap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.Settings;
import dev.chunkatlas.engine.Profiles;
import dev.chunkatlas.engine.RadarRules;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ProfileOptionsTest {
   @BeforeAll
   static void home() throws IOException {
      System.setProperty("chunkatlas.home", Files.createTempDirectory("profile-options").toString());
   }

   private static Map<String, String> now(Config c) {
      Map<String, String> m = new LinkedHashMap<>(Settings.options());
      m.putAll(c.options());
      return m;
   }

   @Test
   void everyOptionTheBuiltInProfilesSetIsARealOption() {
      Map<String, String> all = now(new Config());
      for (Map<String, String> p : java.util.List.of(Profiles.VANILLA, Profiles.FULL)) {
         for (String key : p.keySet()) {
            assertTrue(all.containsKey(key), key);
         }
      }
   }

   @Test
   void whatAProfileNeverHoldsIsNotAmongTheOptions() {
      Map<String, String> all = now(new Config());
      for (String key : all.keySet()) {
         assertFalse(key.startsWith("s.key."), key);
         assertTrue(key.startsWith("s.") || key.startsWith("m."), key);
      }

      for (String never : new String[]{"m.version", "m.seedMapAgreed", "m.xaeroAsked", "m.slimeSeed"}) {
         assertFalse(all.containsKey(never), never);
      }
   }

   @Test
   void theOptionsOfAConfigApplyToAnotherAndComeBackTheSame() {
      Config a = new Config();
      a.shape = Config.Shape.CIRCLE;
      a.zoom = 4;
      a.opacity = 0.5F;
      a.radar(RadarRules.Kind.HOSTILE, new RadarRules.Group("hostile", false, 0x123456, true, RadarRules.Mark.DOTS));
      Config b = Config.withOptions(new Config(), a.options());
      assertEquals(a.toText(), b.toText());
      assertEquals(a.options(), b.options());
   }

   @Test
   void aProfileSavedBeforeMarksAppliesItsOldStyleToTheOlderCategoriesAndThenMatches() {
      for (RadarRules.Mark mark : new RadarRules.Mark[]{RadarRules.Mark.FACES, RadarRules.Mark.DOTS, RadarRules.Mark.ARROWS}) {
         Config c = new Config();
         Map<String, String> old = new LinkedHashMap<>(c.options());
         old.keySet().removeIf(k -> k.endsWith(".style"));
         old.put("m.radarStyle", "\"" + mark.name() + "\"");
         old.put("m.radarGroups.hostile.on", "false");
         Config got = Config.withOptions(c, old);
         for (RadarRules.Kind k : RadarRules.Kind.values()) {
            boolean older = k != RadarRules.Kind.ITEMS && k != RadarRules.Kind.OTHER;
            assertEquals(older ? mark : c.radar(k).mark(), got.radar(k).mark(), k + " " + mark);
         }

         assertFalse(got.radar(RadarRules.Kind.HOSTILE).on());
         assertTrue(dev.chunkatlas.engine.Profiles.holds(got.options(), old));
      }
   }

   @Test
   void aBadMarkInAProfileKeepsTheCurrentOne() {
      Config c = new Config();
      c.radar(RadarRules.Kind.PASSIVE, new RadarRules.Group("passive", true, 0x7FE07F, false, RadarRules.Mark.DOTS));
      Config got = Config.withOptions(c, Map.of("m.radarGroups.passive.style", "SIDEWAYS", "m.radarGroups.hostile.style", "SIDEWAYS"));
      assertEquals(RadarRules.Mark.DOTS, got.radar(RadarRules.Kind.PASSIVE).mark());
      assertEquals(RadarRules.Mark.FACES, got.radar(RadarRules.Kind.HOSTILE).mark());
      assertEquals(c.options(), got.options());
   }

   @Test
   void aProfileFromAnOlderBuildKeepsTheValuesItLacks() {
      Config c = new Config();
      c.size = Config.Size.LARGE;
      c.frame = false;
      Config got = Config.withOptions(c, Map.of("m.shape", "\"CIRCLE\"", "m.notAnOptionYet", "5"));
      assertEquals(Config.Shape.CIRCLE, got.shape);
      assertEquals(Config.Size.LARGE, got.size);
      assertFalse(got.frame);
   }

   @Test
   void aProfileNeverChangesWhatItMustNot() {
      Config c = new Config();
      c.slimeSeed = 77L;
      c.seedMapAgreed = true;
      c.xaeroAsked = true;
      Config got = Config.withOptions(c, Map.of("m.slimeSeed", "5", "m.seedMapAgreed", "false", "m.xaeroAsked", "false", "m.version", "9"));
      assertEquals(77L, got.slimeSeed);
      assertTrue(got.seedMapAgreed);
      assertTrue(got.xaeroAsked);
      assertEquals(new Config().version, got.version);
   }

   @Test
   void aValueThatDoesNotFitIsSkipped() {
      Config got = Config.withOptions(new Config(), Map.of("m.shape", "\"SIDEWAYS\"", "m.zoom", "\"deep\"", "m.size", "{"));
      assertEquals(Config.Shape.SQUARE, got.shape);
      assertEquals(new Config().zoom, got.zoom);
      assertEquals(Config.Size.MEDIUM, got.size);
   }

   @Test
   void vanillaThenFullOnTheMinimapOptionsKeepsCategoryColoursAndNames() {
      Config c = new Config();
      c.radar(RadarRules.Kind.HOSTILE, new RadarRules.Group("hostile", true, 0x123456, true, RadarRules.Mark.ARROWS));
      c.seedMap = true;
      c.slimeChunks = true;
      Config vanilla = Config.withOptions(c, minimap(Profiles.VANILLA));
      assertFalse(vanilla.seedMap);
      assertFalse(vanilla.slimeChunks);
      assertFalse(vanilla.radar(RadarRules.Kind.HOSTILE).on());
      assertEquals(0x123456, vanilla.radar(RadarRules.Kind.HOSTILE).colour());
      assertTrue(vanilla.radar(RadarRules.Kind.HOSTILE).names());
      assertEquals(RadarRules.Mark.ARROWS, vanilla.radar(RadarRules.Kind.HOSTILE).mark());
      assertTrue(vanilla.radar(RadarRules.Kind.PLAYERS).on());
      Config full = Config.withOptions(vanilla, minimap(Profiles.FULL));
      assertTrue(full.radar(RadarRules.Kind.HOSTILE).on());
      assertEquals(0x123456, full.radar(RadarRules.Kind.HOSTILE).colour());
   }

   private static Map<String, String> minimap(Map<String, String> profile) {
      Map<String, String> m = new LinkedHashMap<>(profile);
      m.keySet().removeIf(k -> !k.startsWith("m."));
      return m;
   }

   @Test
   void settingsAppliedFromAProfileReadBackAndKeepWhatTheProfileLacks() {
      Settings.unexplored(0);
      Settings.exploreRange(8);
      Settings.apply(Map.of("s.map.unexplored", "2", "s.edit_mode", "false", "s.key.edit_mode", "x", "s.notAnOption", "1"));
      assertEquals(2, Settings.unexplored());
      assertFalse(Settings.editMode());
      assertEquals(8, Settings.exploreRange());
      assertNull(Settings.key("edit_mode"));
      Settings.apply(Profiles.FULL);
      assertEquals(0, Settings.unexplored());
      assertTrue(Settings.editMode());
   }

   @Test
   void settingsOptionsAppliedBackChangeNothing() {
      Settings.exploreRange(12);
      Settings.borderOpsCross(true);
      Map<String, String> before = Settings.options();
      Settings.apply(before);
      assertEquals(before, Settings.options());
      assertTrue(Settings.borderOpsCross());
      Path file = Path.of(System.getProperty("chunkatlas.home")).resolve("settings.properties");
      assertTrue(Files.isRegularFile(file));
   }

   @Test
   void whatBordersNoLongerHaveIsPassedOver() {
      Settings.borderMobsOutside(true);
      Settings.apply(Map.of(
         "s.border.message", "keep out", "s.border.message_in", "1", "s.border.sound", "2", "s.border.effect", "3", "s.border.particles", "true", "s.border.edge_range", "2",
         "s.border.mobs_outside", "false"
      ));
      assertFalse(Settings.borderMobsOutside());
      for (String gone : new String[]{"message", "message_in", "sound", "effect", "particles", "edge_range"}) {
         assertFalse(Settings.options().containsKey("s.border." + gone), gone);
      }
   }

   @Test
   void aValueThatDoesNotFitLeavesTheCurrentOneForEveryKindOfOption() throws Exception {
      Config c = new Config();
      c.shape = Config.Shape.CIRCLE;
      c.size = Config.Size.LARGE;
      c.cave = Config.Cave.ALWAYS;
      c.radarSize = Config.RadarSize.values()[1];
      c.enlargeMode = Config.Enlarge.TOGGLE;
      c.enlargeView = Config.EnlargeView.IN_PLACE;
      c.needsItem = Config.NeedsItem.COMPASS;
      c.lightLevel = Config.LightLevel.SEVEN;
      c.markerSize = Config.MarkerSize.values()[1];
      c.infoText = Config.TextSize.LARGE;
      c.infoAlign = Config.Align.LEFT;
      c.clock = Config.Clock.H12;
      c.waypointLabels = Config.WaypointLabels.LOOKED_AT;
      c.waypointSize = Config.WaypointSize.values()[1];
      c.distanceUnits = Config.Units.BLOCKS;
      c.radarRange = 32;
      c.radarHeight = 8;
      c.infoBackground = 20;
      c.hideNearer = 4;
      c.hideFarther = 256;
      c.deathKeep = 3;
      c.waypointOpacity = 0.5F;
      c.zoom = 4;
      c.frame = false;
      Config now = Config.withOptions(c, Map.of());
      Map<String, String> bad = new LinkedHashMap<>();
      for (java.lang.reflect.Field f : Config.class.getFields()) {
         if (f.getType().isEnum() && f.getType() != Config.EnlargeZoom.class) {
            bad.put("m." + f.getName(), "\"SIDEWAYS\"");
         }
      }

      for (String n : new String[]{"radarRange", "radarHeight", "infoBackground", "hideNearer", "hideFarther", "deathKeep", "waypointOpacity"}) {
         bad.put("m." + n, "12345");
      }

      bad.put("m.frame", "\"yes\"");
      bad.put("m.zoom", "{");
      Config got = Config.withOptions(now, bad);
      assertEquals(now.toText(), got.toText());
      assertEquals(Config.Shape.CIRCLE, got.shape);
      assertEquals(32, got.radarRange);
   }

   @Test
   void theCompassSizeAndTheLabelBackgroundDefaultToTodaysLookAndComeBackFromAProfile() {
      Config d = new Config();
      assertEquals(Config.CompassSize.NORMAL, d.compassSize);
      assertTrue(d.waypointBackground);
      Config c = new Config();
      c.compassSize = Config.CompassSize.LARGE;
      c.waypointBackground = false;
      Config got = Config.withOptions(new Config(), c.options());
      assertEquals(Config.CompassSize.LARGE, got.compassSize);
      assertFalse(got.waypointBackground);
   }

   @Test
   void aValueThatFitsStillReplacesTheCurrentOne() {
      Config c = new Config();
      c.shape = Config.Shape.CIRCLE;
      c.radarRange = 32;
      Config got = Config.withOptions(c, Map.of("m.shape", "\"SQUARE\"", "m.radarRange", "64"));
      assertEquals(Config.Shape.SQUARE, got.shape);
      assertEquals(64, got.radarRange);
   }

   @Test
   void aProfileNeverTurnsTheMinimapSeedMapOnBeforeTheWarningWasAgreedTo() {
      Config c = new Config();
      assertFalse(c.seedMapAgreed);
      assertFalse(Config.withOptions(c, Map.of("m.seedMap", "true")).seedMap);
      c.seedMapAgreed = true;
      assertTrue(Config.withOptions(c, Map.of("m.seedMap", "true")).seedMap);
   }

   @Test
   void everyConfigFieldIsInAProfileOrOnTheShortExcludedList() {
      Map<String, String> all = new Config().options();
      java.util.Set<String> legacy = java.util.Set.of("radarPlayers", "radarHostile", "radarFriendly", "showCoords", "showBiome", "showLight", "showTime", "showAngle", "radarStyle");
      for (java.lang.reflect.Field f : Config.class.getDeclaredFields()) {
         int mod = f.getModifiers();
         if (java.lang.reflect.Modifier.isStatic(mod) || java.lang.reflect.Modifier.isTransient(mod) || f.getName().equals("enlargeZoomOut")) {
            continue;
         }

         String n = f.getName();
         boolean held = all.containsKey("m." + n) || n.equals("radarGroups") && all.keySet().stream().anyMatch(k -> k.startsWith("m.radarGroups."));
         assertTrue(held || Config.NOT_IN_PROFILES.contains(n) || legacy.contains(n), n);
      }

      assertEquals(4, Config.NOT_IN_PROFILES.size());
   }

   @Test
   void everyStepOfTheOpacitySlidersComesBackFromAProfileWhateverTheCurrentValue() {
      float[] steps = {0.2F, 0.4F, 0.6F, 0.8F, 1.0F};
      for (float from : steps) {
         for (float to : steps) {
            Config src = new Config();
            src.opacity = to;
            src.waypointOpacity = to;
            Config now = new Config();
            now.opacity = from;
            now.waypointOpacity = from;
            Config got = Config.withOptions(now, src.options());
            assertEquals(to, got.opacity, "opacity " + from + " to " + to);
            assertEquals(to, got.waypointOpacity, "waypoint opacity " + from + " to " + to);
            assertEquals(src.options(), got.options());
         }
      }
   }

   @Test
   void everyFloatOrDoubleFieldIsCoveredByTheOpacityStepsTest() {
      java.util.Set<String> covered = java.util.Set.of("opacity", "waypointOpacity");
      for (java.lang.reflect.Field f : Config.class.getDeclaredFields()) {
         if (!java.lang.reflect.Modifier.isStatic(f.getModifiers()) && (f.getType() == float.class || f.getType() == double.class)) {
            assertTrue(covered.contains(f.getName()), f.getName());
         }
      }
   }

   @Test
   void theEntityFilterRoundTripsThroughAProfileAndAnOldOneMeansOff() {
      Config a = new Config();
      a.radarFilter(RadarRules.Filter.SHOW_ONLY);
      assertTrue(a.addRadarFilterEntry("Minecraft:Cow"));
      assertTrue(a.addRadarFilterEntry("cobblemon:*"));
      assertFalse(a.addRadarFilterEntry("cow"));
      assertFalse(a.addRadarFilterEntry("minecraft:cow"));
      Config b = Config.withOptions(new Config(), a.options());
      assertEquals(RadarRules.Filter.SHOW_ONLY, b.radarFilter);
      assertEquals(java.util.List.of("minecraft:cow", "cobblemon:*"), b.radarFilterList);
      assertEquals(a.toText(), b.toText());
      Map<String, String> old = new LinkedHashMap<>(new Config().options());
      old.remove("m.radarFilter");
      old.remove("m.radarFilterList");
      assertEquals(RadarRules.Filter.OFF, Config.withOptions(a, old).radarFilter);
      assertEquals(RadarRules.Filter.OFF, Config.fromText("{}").radarFilter);
      Config bad = Config.fromText("{\"radarFilter\":\"SIDEWAYS\",\"radarFilterList\":[\"zombie\",null]}");
      assertEquals(RadarRules.Filter.OFF, bad.radarFilter);
      assertEquals(java.util.List.of("zombie"), bad.radarFilterList, "a bad entry is kept");
   }
}
