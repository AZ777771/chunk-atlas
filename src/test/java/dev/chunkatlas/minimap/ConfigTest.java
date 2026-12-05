package dev.chunkatlas.minimap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import dev.chunkatlas.engine.MinimapRules;
import dev.chunkatlas.engine.RadarRules;
import org.junit.jupiter.api.Test;

class ConfigTest {
   private static RadarRules.Mark markOf(String style, RadarRules.Kind kind) {
      return Config.fromText("{\"radarStyle\":\"" + style + "\"}").radar(kind).mark();
   }

   @Test
   void anOldSingleStyleGoesToTheSixOlderCategoriesOnceAndIsNotWrittenBack() {
      assertEquals(RadarRules.Mark.FACES, markOf("ICONS", RadarRules.Kind.HOSTILE));
      assertEquals(RadarRules.Mark.FACES, markOf("FACES", RadarRules.Kind.PLAYERS));
      assertEquals(RadarRules.Mark.DOTS, markOf("DOTS", RadarRules.Kind.TAMED));
      assertEquals(RadarRules.Mark.ARROWS, markOf("ARROWS", RadarRules.Kind.PLAYERS));
      assertEquals(RadarRules.Mark.FACES, markOf("DOTS", RadarRules.Kind.ITEMS));
      assertEquals(RadarRules.Mark.ARROWS, markOf("DOTS", RadarRules.Kind.OTHER));
      Config c = Config.fromText("{\"radarStyle\":\"DOTS\",\"radarHostile\":false}");
      assertFalse(c.toText().contains("radarStyle"));
      assertEquals(RadarRules.Mark.DOTS, Config.fromText(c.toText()).radar(RadarRules.Kind.PASSIVE).mark());
      Config g = Config.fromText("{\"radarStyle\":\"ARROWS\",\"radarGroups\":[{\"id\":\"hostile\",\"on\":true,\"colour\":1,\"names\":false},"
         + "{\"id\":\"passive\",\"on\":true,\"colour\":2,\"names\":false,\"mark\":\"DOTS\"}]}");
      assertEquals(RadarRules.Mark.ARROWS, g.radar(RadarRules.Kind.HOSTILE).mark());
      assertEquals(RadarRules.Mark.DOTS, g.radar(RadarRules.Kind.PASSIVE).mark());
      assertFalse(g.radar(RadarRules.Kind.ITEMS).on());
   }

   @Test
   void marksAndNewCategoriesSurviveASaveAndLoad() {
      Config c = new Config();
      c.radar(RadarRules.Kind.OTHER, new RadarRules.Group("other", true, 0x123456, true, RadarRules.Mark.DOTS));
      c.radar(RadarRules.Kind.PLAYERS, new RadarRules.Group("players", true, 0xFFFFFF, true, RadarRules.Mark.ARROWS));
      Config back = Config.fromText(c.toText());
      assertEquals(c.radarGroups, back.radarGroups);
      assertTrue(back.radar(RadarRules.Kind.OTHER).on());
      assertEquals(RadarRules.Mark.ARROWS, back.radar(RadarRules.Kind.PLAYERS).mark());
   }

   @Test
   void oldFilesWithItemsOnTheRadarStillRead() {
      Config c = new Gson().fromJson("{\"radarItems\":true,\"radarHostile\":false,\"size\":\"LARGE\"}", Config.class);
      assertEquals(RadarRules.defaults(), RadarRules.checked(c.radarGroups, null));
      assertEquals(Config.Size.LARGE, c.size);
      assertEquals(0, c.customSize);
   }

   @Test
   void aDraggedSizeIsKept() {
      Config c = new Gson().fromJson("{\"size\":\"CUSTOM\",\"customSize\":150}", Config.class);
      assertEquals(Config.Size.CUSTOM, c.size);
      assertEquals(150, dev.chunkatlas.minimap.hud.MinimapHud.boxSize(c, 427, 240));
      assertEquals(dev.chunkatlas.minimap.hud.MinimapHud.CUSTOM_MIN, dev.chunkatlas.minimap.hud.MinimapHud.customSize(10, 427, 240, 0));
      assertEquals(219, dev.chunkatlas.minimap.hud.MinimapHud.customSize(500, 427, 240, 13));
   }

   @Test
   void facesByDefaultAndTheNewCategoriesAreOff() {
      for (Config c : new Config[]{new Config(), Config.fromText("{}")}) {
         for (RadarRules.Kind k : RadarRules.Kind.values()) {
            assertEquals(k == RadarRules.Kind.OTHER ? RadarRules.Mark.ARROWS : RadarRules.Mark.FACES, c.radar(k).mark(), k.id);
         }

         assertFalse(c.radar(RadarRules.Kind.ITEMS).on() || c.radar(RadarRules.Kind.OTHER).on());
      }
   }

   @Test
   void everyMixOfTheThreeOldFlagsLoadsToItsCategories() {
      for (int mask = 0; mask < 8; mask++) {
         boolean players = (mask & 1) != 0;
         boolean hostile = (mask & 2) != 0;
         boolean friendly = (mask & 4) != 0;
         String text = "{\"radarPlayers\":" + players + ",\"radarHostile\":" + hostile + ",\"radarFriendly\":" + friendly + "}";
         Config c = Config.fromText(text);
         assertCategories(c, players, hostile, friendly, text);
         assertCategories(Config.fromText(c.toText()), players, hostile, friendly, "again " + text);
      }
   }

   @Test
   void anOldFileWithNoFlagsHasEverythingOn() {
      assertCategories(Config.fromText("{\"size\":\"LARGE\"}"), true, true, true, "no flags");
   }

   @Test
   void aSavedHideScreenKeepsItsValue() {
      assertFalse(Config.fromText("{\"hideScreen\":false}").hideScreen);
      assertTrue(Config.fromText("{\"hideScreen\":true}").hideScreen);
      assertTrue(Config.fromText("{\"size\":\"LARGE\"}").hideScreen);
   }

   @Test
   void namesAreOffByDefaultAndTheMasterSwitchGatesThem() {
      Config c = Config.fromText("{}");
      assertTrue(c.radarNames);
      assertFalse(c.radarNamed(RadarRules.Kind.PLAYERS));
      c.radar(RadarRules.Kind.PLAYERS, new RadarRules.Group("players", true, 0xFFFFFF, true, RadarRules.Mark.FACES));
      assertTrue(c.radarNamed(RadarRules.Kind.PLAYERS));
      assertFalse(c.radarNamed(RadarRules.Kind.HOSTILE));
      c.radarNames = false;
      assertFalse(Config.fromText(c.toText()).radarNamed(RadarRules.Kind.PLAYERS));
   }

   @Test
   void theOldZoomOutTickGivesTheSameEnlargedZoomAsBefore() {
      int out = Config.fromText("{\"enlargeZoomOut\":true}").enlargeZoom.factor;
      assertEquals(Config.ZOOMS[0], MinimapRules.enlargedScale(1.0, out, Config.ZOOMS[0]));
      assertEquals(Config.ZOOMS[0], MinimapRules.enlargedScale(6.0, out, Config.ZOOMS[0]));
      int none = Config.fromText("{}").enlargeZoom.factor;
      assertEquals(6.0, MinimapRules.enlargedScale(6.0, none, Config.ZOOMS[0]));
   }

   @Test
   void theOldZoomOutTickLoadsAsFullyOut() {
      assertEquals(Config.EnlargeZoom.FULLY_OUT, Config.fromText("{\"enlargeZoomOut\":true}").enlargeZoom);
      assertEquals(Config.EnlargeZoom.SAME, Config.fromText("{\"enlargeZoomOut\":false}").enlargeZoom);
      assertEquals(Config.EnlargeZoom.SAME, Config.fromText("{}").enlargeZoom);
      Config again = Config.fromText(Config.fromText("{\"enlargeZoomOut\":true}").toText());
      assertEquals(Config.EnlargeZoom.FULLY_OUT, again.enlargeZoom);
      assertFalse(again.toText().contains("enlargeZoomOut"));
      assertEquals(Config.EnlargeZoom.OUT_4, Config.fromText("{\"enlargeZoom\":\"OUT_4\",\"enlargeZoomOut\":true}").enlargeZoom);
      assertEquals(Config.EnlargeZoom.SAME, Config.fromText("{\"enlargeZoom\":\"SIDEWAYS\"}").enlargeZoom);
   }

   @Test
   void newOptionsStartAsTheMinimapHasAlwaysLooked() {
      Config c = Config.fromText("{\"size\":\"LARGE\"}");
      assertFalse(c.hideDebug || c.hideChat);
      assertTrue(c.hideScreen);
      assertEquals(Config.NeedsItem.OFF, c.needsItem);
      assertTrue(c.moveForEffects);
      assertTrue(c.enlargeKeepRotation);
      assertFalse(c.centreLines || c.smoothScaling);
      assertEquals(Config.LightLevel.ZERO, c.lightLevel);
      assertEquals(1, c.gridWidth);
      assertEquals(Config.MarkerSize.NORMAL, c.markerSize);
      assertEquals(0xFFFFFF, c.markerColour);
      assertEquals(0x000000, c.frameRgb());
      c.shape = Config.Shape.CIRCLE;
      assertEquals(0x14161B, c.frameRgb());
      c.frameColour = 0x123456;
      assertEquals(0x123456, c.frameRgb());
   }

   @Test
   void theSpawnStarIsOffByDefaultAndComesBackFromAFileAndAProfile() {
      assertFalse(new Config().worldSpawn);
      assertFalse(Config.fromText("{}").worldSpawn);
      Config c = new Config();
      c.worldSpawn = true;
      assertTrue(Config.fromText(c.toText()).worldSpawn);
      assertTrue(Config.withOptions(new Config(), c.options()).worldSpawn);
   }

   @Test
   void oddSavedValuesAreBroughtBackInRange() {
      Config c = Config.fromText("{\"gridWidth\":9,\"frameColour\":-5,\"markerColour\":-1,\"needsItem\":\"SWORD\",\"lightLevel\":\"X\",\"markerSize\":\"HUGE\"}");
      assertEquals(2, c.gridWidth);
      assertEquals(-1, c.frameColour);
      assertEquals(0xFFFFFF, c.markerColour);
      assertEquals(Config.NeedsItem.OFF, c.needsItem);
      assertEquals(Config.LightLevel.ZERO, c.lightLevel);
      assertEquals(Config.MarkerSize.NORMAL, c.markerSize);
   }

   private static void assertCategories(Config c, boolean players, boolean hostile, boolean friendly, String why) {
      for (RadarRules.Kind k : RadarRules.Kind.values()) {
         boolean want = k == RadarRules.Kind.PLAYERS ? players : k == RadarRules.Kind.HOSTILE ? hostile : k != RadarRules.Kind.ITEMS && k != RadarRules.Kind.OTHER && friendly;
         assertEquals(want, c.radar(k).on(), why + " " + k);
      }
   }

   @Test
   void mobsGoByHeightUnlessTheFileSaysOtherwise() {
      Config c = new Config();
      assertEquals(16, c.radarHeight);
      assertTrue(c.radarFade);
      assertFalse(RadarRules.inReach(0, 0, 0, 16, c.radarHeight) || RadarRules.inReach(0, 0, 0, -16, c.radarHeight));
      assertTrue(RadarRules.inReach(0, 0, 0, 8, c.radarHeight) && RadarRules.alpha(8, c.radarFade) < 0xFF && RadarRules.alpha(-8, c.radarFade) < 0xFF);
      Config old = Config.fromText("{\"radarHeight\": 0, \"radarFade\": false}");
      assertEquals(0, old.radarHeight);
      assertFalse(old.radarFade);
      assertEquals(16, Config.fromText("{}").radarHeight);
   }

   @Test
   void playerNamesAreOffByDefault() {
      assertFalse(new Config().radar(RadarRules.Kind.PLAYERS).names());
      assertFalse(Config.fromText("{\"version\":3}").radar(RadarRules.Kind.PLAYERS).names());
   }

   @Test
   void filesFromBeforeHaveThePlayerNamesSwitchedOffOnce() {
      String named = "\"radarGroups\":[{\"id\":\"players\",\"on\":true,\"colour\":16777215,\"names\":true}]";
      Config old = Config.fromText("{\"version\":2," + named + "}");
      assertFalse(old.radar(RadarRules.Kind.PLAYERS).names());
      assertEquals(3, old.version);
      assertFalse(Config.fromText("{" + named + "}").radar(RadarRules.Kind.PLAYERS).names());
      old.radar(RadarRules.Kind.PLAYERS, new RadarRules.Group("players", true, 0xFFFFFF, true, RadarRules.Mark.FACES));
      assertTrue(Config.fromText(old.toText()).radar(RadarRules.Kind.PLAYERS).names());
   }

   @Test
   void aLaterChoiceOfNamesIsKept() {
      String named = "\"radarGroups\":[{\"id\":\"players\",\"on\":true,\"colour\":16777215,\"names\":true}]";
      assertTrue(Config.fromText("{\"version\":3," + named + "}").radar(RadarRules.Kind.PLAYERS).names());
   }

   @Test
   void theLiveMapIsOnInFilesFromBeforeIt() {
      for (Config c : new Config[]{new Config(), Config.fromText("{\"version\": 3, \"zoom\": 1}")}) {
         assertEquals(new dev.chunkatlas.gui.MinimapLight.On(true, true, true, true, true), c.liveMap());
      }

      assertEquals(new dev.chunkatlas.gui.MinimapLight.On(false, true, false, true, true), Config.fromText("{\"version\": 3, \"live\": false, \"liveClouds\": false}").liveMap());
   }
}
