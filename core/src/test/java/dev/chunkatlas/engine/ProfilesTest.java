package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ProfilesTest {
   private static Map<String, String> base() {
      Map<String, String> m = new LinkedHashMap<>();
      m.put("s.map.unexplored", "0");
      m.put("s.map.explore_range", "8");
      m.put("s.map.mobs", "true");
      m.put("s.edit_mode", "true");
      m.put("s.look.style", "vanilla");
      m.put("m.seedMap", "true");
      m.put("m.slimeChunks", "true");
      m.put("m.shape", "\"CIRCLE\"");
      for (String id : new String[]{"players", "hostile", "passive", "neutral", "villagers", "tamed"}) {
         m.put("m.radarGroups." + id + ".on", "false");
         m.put("m.radarGroups." + id + ".colour", "16777215");
      }

      return m;
   }

   private static Map<String, String> applied(Map<String, String> profile) {
      Map<String, String> m = base();
      m.putAll(profile);
      return m;
   }

   private static String match(Map<String, String> now) {
      return Profiles.match(now, Map.of());
   }

   private static Map<String, String> looks(String... saved) {
      Map<String, String> m = new LinkedHashMap<>();
      for (int i = 0; i < saved.length; i += 2) {
         m.put("look." + saved[i], saved[i + 1]);
      }

      Profiles.looks(m, "");
      return m;
   }

   @Test
   void theTwoOlderLooksAreStylesSeenFromAbove() {
      Map<String, String> classic = Map.of("look.style", "classic", "look.leans", "false");
      Map<String, String> vanilla = Map.of("look.style", "vanilla", "look.leans", "false");
      assertEquals(classic, looks("detailed", "true"));
      assertEquals(vanilla, looks("detailed", "false"));
      assertEquals(classic, looks("style", "", "leans", "true"));
      assertEquals(classic, looks("detailed", "true", "style", " ", "leans", "true"));
      assertEquals(vanilla, looks("detailed", "false", "style", "storybook", "leans", "true"));
      assertEquals(Map.of("look.style", "storybook", "look.leans", "true"), looks("detailed", "true", "style", "storybook", "leans", "true"));
      assertEquals(Map.of("look.style", "soft"), looks("style", "soft"));
      assertEquals(Map.of("look.night", "true"), looks("night", "true"));
      assertEquals(Map.of("s.look.style", "vanilla", "s.look.leans", "false"), Profiles.upgraded(Map.of("s.look.detailed", "false", "s.look.style", "")));
   }

   @Test
   void vanillaAppliedMatchesVanillaAndOneOptionChangedIsCustom() {
      Map<String, String> now = applied(Profiles.VANILLA);
      assertEquals("Vanilla", match(now));
      for (String key : Profiles.VANILLA.keySet()) {
         Map<String, String> changed = new LinkedHashMap<>(now);
         changed.put(key, "changed");
         assertEquals(Profiles.CUSTOM, match(changed), key);
      }
   }

   @Test
   void fullAppliedMatchesFullAndOneOptionChangedIsCustom() {
      Map<String, String> now = applied(Profiles.FULL);
      assertEquals("Full", match(now));
      for (String key : Profiles.FULL.keySet()) {
         Map<String, String> changed = new LinkedHashMap<>(now);
         changed.put(key, "changed");
         assertEquals(Profiles.CUSTOM, match(changed), key);
      }
   }

   @Test
   void vanillaHidesUnexploredLandAndSpoilersAndDoesNotTouchTheMapLook() {
      assertEquals("2", Profiles.VANILLA.get("s.map.unexplored"));
      assertEquals("0", Profiles.VANILLA.get("s.map.explore_range"));
      assertEquals("false", Profiles.VANILLA.get("s.edit_mode"));
      assertEquals("false", Profiles.VANILLA.get("m.seedMap"));
      assertEquals("false", Profiles.VANILLA.get("m.slimeChunks"));
      assertEquals("false", Profiles.VANILLA.get("s.map.mobs"));
      assertEquals("true", Profiles.VANILLA.get("m.radarGroups.players.on"));
      for (String id : new String[]{"hostile", "passive", "neutral", "villagers", "tamed"}) {
         assertEquals("false", Profiles.VANILLA.get("m.radarGroups." + id + ".on"), id);
      }

      for (String key : Profiles.VANILLA.keySet()) {
         assertFalse(key.contains("look") || key.contains("shape") || key.contains("frame") || key.contains("northLock"), key);
      }
   }

   @Test
   void fullShowsEverythingAndIsTheModsDefaultsForTheRest() {
      assertEquals("0", Profiles.FULL.get("s.map.unexplored"));
      assertEquals("true", Profiles.FULL.get("s.edit_mode"));
      assertEquals(Profiles.VANILLA.keySet(), Profiles.FULL.keySet());
   }

   @Test
   void aSavedProfileMatchesOnlyWhenEveryOptionItHoldsIsAsItIs() {
      Map<String, String> now = base();
      Map<String, String> mine = Map.of("s.map.explore_range", "8", "m.shape", "\"CIRCLE\"");
      assertEquals("Mine", Profiles.match(now, Map.of("Mine", mine)));
      Map<String, String> other = new LinkedHashMap<>(now);
      other.put("m.shape", "\"SQUARE\"");
      assertEquals(Profiles.CUSTOM, Profiles.match(other, Map.of("Mine", mine)));
      Map<String, String> absent = new LinkedHashMap<>(now);
      absent.remove("s.map.explore_range");
      assertEquals(Profiles.CUSTOM, Profiles.match(absent, Map.of("Mine", mine)));
   }

   @Test
   void anEmptyProfileMatchesNothing() {
      assertEquals(Profiles.CUSTOM, Profiles.match(base(), Map.of("Empty", Map.of())));
   }

   @Test
   void theBuiltInWinsWhenASavedProfileMatchesToo() {
      Map<String, String> now = applied(Profiles.VANILLA);
      Map<String, Map<String, String>> saved = new LinkedHashMap<>();
      saved.put("A copy", now);
      assertEquals("Vanilla", Profiles.match(now, saved));
      Map<String, String> full = applied(Profiles.FULL);
      saved.put("A full copy", full);
      assertEquals("Full", Profiles.match(full, saved));
   }

   @Test
   void twoSavedProfilesThatMatchGiveTheFirstByName() {
      Map<String, Map<String, String>> saved = new LinkedHashMap<>();
      saved.put("Zed", Map.of("m.shape", "\"CIRCLE\""));
      saved.put("Abe", Map.of("m.shape", "\"CIRCLE\""));
      assertEquals("Abe", Profiles.match(base(), saved));
   }

   @Test
   void namesAreOneToTwentyFourLettersDigitsSpacesDashesAndUnderscores() {
      assertEquals("Tour", Profiles.name("Tour"));
      assertEquals("my profile-2_x", Profiles.name("  my profile-2_x "));
      assertEquals("Ünï 1", Profiles.name("Ünï 1"));
      assertEquals("a".repeat(24), Profiles.name("a".repeat(24)));
      assertNull(Profiles.name("a".repeat(25)));
      assertNull(Profiles.name(""));
      assertNull(Profiles.name("   "));
      assertNull(Profiles.name(null));
      for (String bad : List.of("a/b", "a\\b", "..", "a.b", "a:b", "a\tb", "a\nb", "a*b", "a\"b", "a%b")) {
         assertNull(Profiles.name(bad), bad);
      }
   }

   @Test
   void vanillaFullAndCustomAreRefusedInAnyLetterCase() {
      for (String reserved : List.of("Vanilla", "vanilla", "VANILLA", "Full", "fULL", "Custom", "custom", "CUSTOM", " custom ")) {
         assertNull(Profiles.name(reserved), reserved);
      }

      assertEquals("Vanilla 2", Profiles.name("Vanilla 2"));
   }

   @Test
   void aNameIsFoundIgnoringLetterCase() {
      assertEquals("Tour", Profiles.same(List.of("Mine", "Tour"), "tOUR"));
      assertNull(Profiles.same(List.of("Mine"), "Tour"));
   }

   @Test
   void aProfileRoundTripsThroughItsFileText() {
      Map<String, String> p = new LinkedHashMap<>();
      p.put("s.border.message", "Back, you shall: not = pass \\ \"now\"\nline two");
      p.put("m.infoLines", "[{\"id\":\"coords\",\"on\":true}]");
      p.put("m.shape", "\"CIRCLE\"");
      Map<String, String> read = Profiles.fromText(Profiles.toText(p));
      assertEquals(p, read);
   }

   @Test
   void textThatIsNotAProfileIsUnreadable() {
      assertNull(Profiles.fromText(""));
      assertNull(Profiles.fromText("hello"));
      assertNull(Profiles.fromText("s.map.unexplored=2\n"));
      assertNull(Profiles.fromText(null));
   }

   @Test
   void aFileHoldsOnlyOptionKeys() {
      Map<String, String> read = Profiles.fromText(Profiles.FILE_MARK + "\ns.map.unexplored=2\nstray=1\nm.shape=\"CIRCLE\"\n");
      assertEquals(Map.of("s.map.unexplored", "2", "m.shape", "\"CIRCLE\""), read);
   }

   @Test
   void theProfileChosenLastShowsWhileItsOptionsStillHold() {
      Map<String, String> full = applied(Profiles.FULL);
      Map<String, Map<String, String>> saved = new LinkedHashMap<>();
      saved.put("Mine", new LinkedHashMap<>(full));
      assertEquals("Full", Profiles.match(full, saved, null));
      assertEquals("Mine", Profiles.match(full, saved, "Mine"));
      assertEquals("Full", Profiles.match(full, saved, "Gone"));
      Map<String, String> vanilla = applied(Profiles.VANILLA);
      assertEquals("Vanilla", Profiles.match(vanilla, saved, "Mine"));
      Map<String, String> changed = new LinkedHashMap<>(full);
      changed.put("m.shape", "\"CIRCLE\"");
      saved.put("Mine", new LinkedHashMap<>(changed));
      assertEquals("Mine", Profiles.match(changed, saved, "Mine"));
      changed.put("s.map.unexplored", "1");
      assertEquals(Profiles.CUSTOM, Profiles.match(changed, saved, "Mine"));
   }

   @Test
   void windowsDeviceNamesAreRefusedInAnyCase() {
      for (String n : new String[]{"CON", "con", "Prn", "AUX", "nul", "COM1", "com9", "LPT1", "lpt9", " CON "}) {
         assertNull(Profiles.name(n), n);
      }

      for (String n : new String[]{"COM0", "COM10", "LPT", "Console", "CON 1", "Nulls"}) {
         assertEquals(n, Profiles.name(n), n);
      }
   }

   @Test
   void theNameLimitCountsCharactersAsSeen() {
      String letters = "\uD835\uDC00".repeat(Profiles.NAME_MAX);
      assertEquals(letters, Profiles.name(letters));
      assertNull(Profiles.name(letters + "\uD835\uDC00"));
   }

   @Test
   void aProfileSavedBeforeMarksHoldsOnceItsOldStyleIsTheMarkOfTheSixOlderCategories() {
      Map<String, String> old = new LinkedHashMap<>();
      old.put("m.radarStyle", "\"ARROWS\"");
      old.put("m.radarGroups.hostile.on", "false");
      Map<String, String> up = Profiles.upgraded(old);
      assertFalse(up.containsKey("m.radarStyle"));
      for (String id : new String[]{"players", "hostile", "passive", "neutral", "villagers", "tamed"}) {
         assertEquals("ARROWS", up.get("m.radarGroups." + id + ".style"), id);
      }

      assertFalse(up.containsKey("m.radarGroups.items.style"));
      assertEquals("false", up.get("m.radarGroups.hostile.on"));
      assertEquals("FACES", Profiles.upgraded(Map.of("m.radarStyle", "\"ICONS\"")).get("m.radarGroups.tamed.style"));
      assertEquals("DOTS", Profiles.upgraded(Map.of("m.radarStyle", "\"ARROWS\"", "m.radarGroups.tamed.style", "DOTS")).get("m.radarGroups.tamed.style"));
      assertEquals(Map.of(), Profiles.upgraded(Map.of("m.radarStyle", "\"SIDEWAYS\"")));
      assertEquals(Profiles.FULL, Profiles.upgraded(Profiles.FULL));
   }

   @Test
   void aSnapshotSavedBeforeTheEntityFilterMeansFilterOff() {
      Map<String, String> old = new LinkedHashMap<>();
      old.put("m.radarRange", "0");
      assertEquals("\"OFF\"", Profiles.upgraded(old).get("m.radarFilter"));
      Map<String, String> now = Map.of("m.radarRange", "0", "m.radarFilter", "\"HIDE\"");
      assertEquals("\"HIDE\"", Profiles.upgraded(now).get("m.radarFilter"), "a profile that holds the filter keeps it");
      assertEquals(Profiles.FULL, Profiles.upgraded(Profiles.FULL), "a built-in leaves the filter alone");
   }
}
