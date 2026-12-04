package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.engine.RadarRules.Group;
import dev.chunkatlas.engine.RadarRules.Kind;
import dev.chunkatlas.engine.RadarRules.Mark;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RadarRulesTest {
   private static Kind kind(boolean player, boolean hostile, boolean villager, boolean tamed, boolean neutral) {
      return RadarRules.classify(player, hostile, villager, tamed, neutral);
   }

   @Test
   void eachCategoryFromItsOwnFacts() {
      assertEquals(Kind.PLAYERS, kind(true, false, false, false, false));
      assertEquals(Kind.TAMED, kind(false, false, false, true, false));
      assertEquals(Kind.VILLAGERS, kind(false, false, true, false, false));
      assertEquals(Kind.HOSTILE, kind(false, true, false, false, false));
      assertEquals(Kind.NEUTRAL, kind(false, false, false, false, true));
      assertEquals(Kind.PASSIVE, kind(false, false, false, false, false));
   }

   @Test
   void aTamedWolfIsTamedAndAnUntamedOneIsNeutral() {
      assertEquals(Kind.TAMED, kind(false, false, false, true, true));
      assertEquals(Kind.NEUTRAL, kind(false, false, false, false, true));
   }

   @Test
   void aZombifiedPiglinAndAnIronGolemAreNeutral() {
      assertEquals(Kind.NEUTRAL, kind(false, false, false, false, true));
      assertEquals(Kind.HOSTILE, kind(false, true, false, false, false));
   }

   @Test
   void aVillagerIsAVillagerEvenIfZombieOrAngerable() {
      assertEquals(Kind.VILLAGERS, kind(false, false, true, false, false));
      assertEquals(Kind.VILLAGERS, kind(false, false, true, false, true));
   }

   @Test
   void playersWinOverEverything() {
      assertEquals(Kind.PLAYERS, kind(true, true, true, true, true));
   }

   @Test
   void precedenceIsPlayersTamedVillagersHostileNeutralPassive() {
      assertEquals(Kind.TAMED, kind(false, true, true, true, true));
      assertEquals(Kind.VILLAGERS, kind(false, true, true, false, true));
      assertEquals(Kind.HOSTILE, kind(false, true, false, false, false));
   }

   @Test
   void defaultsAreMobsOnItemsAndOthersOffWithNamesOnlyForPlayers() {
      List<Group> d = RadarRules.defaults();
      assertEquals(Kind.values().length, d.size());
      for (Kind k : Kind.values()) {
         Group g = RadarRules.get(d, k);
         assertEquals(k.id, g.id());
         assertEquals(k != Kind.ITEMS && k != Kind.OTHER, g.on(), k.id);
         assertEquals(k == Kind.PLAYERS, g.names());
         assertEquals(k == Kind.ITEMS ? Mark.FACES : k == Kind.OTHER ? Mark.ARROWS : Mark.FACES, g.mark(), k.id);
      }

      assertEquals(Kind.OTHER, Kind.values()[Kind.values().length - 1]);
      assertEquals(Kind.ITEMS, Kind.values()[Kind.values().length - 2]);
      assertEquals(Kind.TAMED, Kind.values()[Kind.values().length - 3]);
      List<Integer> old = new ArrayList<>();
      for (Kind k : Kind.values()) {
         if (k != Kind.ITEMS && k != Kind.OTHER) {
            old.add(RadarRules.get(d, k).colour());
         }
      }

      int items = RadarRules.get(d, Kind.ITEMS).colour();
      int other = RadarRules.get(d, Kind.OTHER).colour();
      assertNotEquals(items, other);
      assertFalse(old.contains(items) || old.contains(other));

      assertEquals(0xFF6B6B, RadarRules.get(d, Kind.HOSTILE).colour());
      assertEquals(0xFFD84A, RadarRules.get(d, Kind.NEUTRAL).colour());
      assertEquals(0x7FE07F, RadarRules.get(d, Kind.PASSIVE).colour());
   }

   @Test
   void oldFlagsFoldIntoTodaysLook() {
      List<Group> offFriendly = RadarRules.fromFlags(true, true, false);
      assertTrue(RadarRules.get(offFriendly, Kind.PLAYERS).on());
      assertTrue(RadarRules.get(offFriendly, Kind.HOSTILE).on());
      for (Kind k : List.of(Kind.PASSIVE, Kind.NEUTRAL, Kind.VILLAGERS, Kind.TAMED)) {
         assertFalse(RadarRules.get(offFriendly, k).on());
      }

      List<Group> offHostile = RadarRules.fromFlags(false, false, true);
      assertFalse(RadarRules.get(offHostile, Kind.PLAYERS).on());
      assertFalse(RadarRules.get(offHostile, Kind.HOSTILE).on());
      assertTrue(RadarRules.get(offHostile, Kind.TAMED).on());
      assertTrue(RadarRules.get(offHostile, Kind.PLAYERS).names());
      assertFalse(RadarRules.get(offHostile, Kind.PASSIVE).names());
      assertEquals(RadarRules.defaults(), RadarRules.fromFlags(null, null, null));
   }

   @Test
   void aListReadFromAFileIsRepaired() {
      assertEquals(RadarRules.defaults(), RadarRules.checked(null, null));
      List<Group> read = new ArrayList<>();
      read.add(new Group("tamed", false, 0xFF123456, true, Mark.DOTS));
      read.add(new Group("nonsense", true, 0, true, Mark.DOTS));
      read.add(null);
      read.add(new Group("tamed", true, 0, false, null));
      List<Group> out = RadarRules.checked(read, null);
      assertEquals(Kind.values().length, out.size());
      Group tamed = RadarRules.get(out, Kind.TAMED);
      assertFalse(tamed.on());
      assertEquals(0x123456, tamed.colour());
      assertTrue(tamed.names());
      assertTrue(RadarRules.get(out, Kind.HOSTILE).on());
      for (int i = 0; i < out.size(); i++) {
         assertEquals(Kind.values()[i].id, out.get(i).id());
      }
   }

   @Test
   void aListSavedBeforeItemsAndOtherEntitiesGetsThemOffAndKeepsTheRest() {
      List<Group> six = new ArrayList<>(RadarRules.defaults().subList(0, 6));
      six.set(1, new Group("hostile", false, 0x123456, true, Mark.ARROWS));
      List<Group> out = RadarRules.checked(six, null);
      assertEquals(Kind.values().length, out.size());
      assertEquals(six.get(1), RadarRules.get(out, Kind.HOSTILE));
      assertFalse(RadarRules.get(out, Kind.ITEMS).on());
      assertFalse(RadarRules.get(out, Kind.OTHER).on());
      assertEquals(Mark.ARROWS, RadarRules.get(out, Kind.OTHER).mark());
   }

   @Test
   void anOlderSingleStyleGoesToTheSixOlderCategoriesOnly() {
      for (List<Group> out : List.of(RadarRules.fromFlags(null, null, null, Mark.DOTS), RadarRules.checked(withoutMarks(), Mark.DOTS))) {
         for (Kind k : Kind.values()) {
            Mark want = k == Kind.ITEMS ? Mark.FACES : k == Kind.OTHER ? Mark.ARROWS : Mark.DOTS;
            assertEquals(want, RadarRules.get(out, k).mark(), k.id);
         }
      }

      List<Group> held = new ArrayList<>(withoutMarks());
      held.set(0, new Group("players", true, 0xFFFFFF, true, Mark.ARROWS));
      assertEquals(Mark.ARROWS, RadarRules.get(RadarRules.checked(held, Mark.DOTS), Kind.PLAYERS).mark());
      assertEquals(Mark.DOTS, RadarRules.get(RadarRules.checked(held, Mark.DOTS), Kind.HOSTILE).mark());
   }

   private static List<Group> withoutMarks() {
      List<Group> out = new ArrayList<>();
      for (Group g : RadarRules.defaults().subList(0, 6)) {
         out.add(new Group(g.id(), g.on(), g.colour(), g.names(), null));
      }

      return out;
   }

   @Test
   void someEntitiesAreNeverMarkedAndSomeHaveNoFacing() {
      for (String id : List.of("minecraft:marker", "minecraft:interaction", "minecraft:area_effect_cloud", "minecraft:lightning_bolt", "minecraft:block_display", "minecraft:painting", "minecraft:leash_knot")) {
         assertTrue(RadarRules.never(id), id);
      }

      for (String id : List.of("minecraft:tnt", "minecraft:chest_minecart", "minecraft:oak_boat", "minecraft:armor_stand", "minecraft:item")) {
         assertFalse(RadarRules.never(id), id);
      }

      assertFalse(RadarRules.facing("minecraft:tnt"));
      assertFalse(RadarRules.facing("minecraft:item"));
      assertTrue(RadarRules.facing("minecraft:oak_boat"));
      assertTrue(RadarRules.facing("minecraft:arrow"));
      assertFalse(RadarRules.facing("minecraft:minecart"));
      assertFalse(RadarRules.facing("minecraft:chest_minecart"));
   }

   @Test
   void aMarkFacesTheGamesYawOfItsMotionOrTheMirroredYawOfAProjectile() {
      assertEquals(0.0F, RadarRules.motionYaw(0, 1), 0.01F);
      assertEquals(90.0F, RadarRules.motionYaw(-1, 0), 0.01F);
      assertEquals(-90.0F, RadarRules.motionYaw(1, 0), 0.01F);
      assertEquals(180.0F, Math.abs(RadarRules.motionYaw(0, -1)), 0.01F);
      assertTrue(Float.isNaN(RadarRules.motionYaw(0.001, 0)));
      assertFalse(RadarRules.facing("minecraft:eye_of_ender"));
   }

   @Test
   void namesToggleTurnsEveryCategoryAtOnce() {
      List<Group> d = RadarRules.defaults();
      List<Group> all = RadarRules.withNames(d, true);
      assertTrue(all.stream().allMatch(Group::names));
      assertFalse(RadarRules.withNames(all, false).stream().anyMatch(Group::names));
      assertEquals(RadarRules.get(d, Kind.HOSTILE).colour(), RadarRules.get(all, Kind.HOSTILE).colour());
   }

   @Test
   void rangeAndHeightHideWhatIsFarther() {
      assertTrue(RadarRules.inReach(1000, 1000, 0, 500, 0));
      assertTrue(RadarRules.inReach(16, 0, 16, 0, 0));
      assertFalse(RadarRules.inReach(16.5, 0, 16, 0, 0));
      assertTrue(RadarRules.inReach(10, 10, 16, 0, 0));
      assertFalse(RadarRules.inReach(12, 12, 16, 0, 0));
      assertTrue(RadarRules.inReach(0, 0, 0, 7.9, 8));
      assertTrue(RadarRules.inReach(0, 0, 0, -7.9, 8));
      assertFalse(RadarRules.inReach(0, 0, 0, 8, 8));
      assertFalse(RadarRules.inReach(0, 0, 0, -9, 8));
   }

   @Test
   void playersAreNeverHiddenByHeight() {
      assertTrue(RadarRules.playerInReach(0, 0, 0));
      assertTrue(RadarRules.playerInReach(10, 10, 16));
      assertFalse(RadarRules.playerInReach(12, 12, 16));
   }

   @Test
   void theHeightRangeIsAppliedBeforeTheNearestAreKept() {
      List<double[]> all = new ArrayList<>(List.of(
         new double[]{5, 40}, new double[]{1, 30}, new double[]{2, -20}, new double[]{9, 0}, new double[]{7, 3}, new double[]{8, -2}, new double[]{20, 0}
      ));
      RadarRules.nearest(all, java.util.Comparator.<double[]>comparingDouble(a -> a[0]), a -> a[1], 16, 3);
      assertEquals(List.of(7.0, 8.0, 9.0), all.stream().map(a -> a[0]).toList());
      List<double[]> off = new ArrayList<>(List.of(new double[]{3, 99}, new double[]{1, 0}, new double[]{2, 0}, new double[]{4, 0}));
      RadarRules.nearest(off, java.util.Comparator.<double[]>comparingDouble(a -> a[0]), a -> a[1], 0, 3);
      assertEquals(List.of(1.0, 2.0, 3.0), off.stream().map(a -> a[0]).toList(), "height range 0 is off");
   }

   @Test
   void fadeDimsWithHeightDifferenceOnlyWhenOn() {
      assertEquals(0xFF, RadarRules.alpha(40, false));
      assertEquals(0xFF, RadarRules.alpha(0, true));
      assertEquals(0xFF, RadarRules.alpha(RadarRules.FADE_FROM, true));
      assertEquals(RadarRules.FADED, RadarRules.alpha(RadarRules.FADE_TO, true));
      assertEquals(RadarRules.FADED, RadarRules.alpha(-100, true));
      int mid = RadarRules.alpha(-(RadarRules.FADE_FROM + RadarRules.FADE_TO) / 2.0, true);
      assertTrue(mid > RadarRules.FADED && mid < 0xFF);
   }

   @Test
   void theChoicesListsStartOffOrAtTodaysBehaviour() {
      assertEquals(0, RadarRules.RANGES[RadarRules.RANGES.length - 1]);
      assertEquals(List.of(0, 8, 16, 32), java.util.Arrays.stream(RadarRules.HEIGHTS).boxed().toList());
      assertEquals(List.of(16, 32, 64, 128, 0), java.util.Arrays.stream(RadarRules.RANGES).boxed().toList());
   }

   private static Kind mob(boolean enemy, boolean angerable, boolean villager, boolean tamed, boolean provoked) {
      return RadarRules.classifyMob(enemy, angerable, villager, tamed, provoked);
   }

   @Test
   void eachAnimalLandsWhereARefuterExpects() {
      assertEquals(Kind.NEUTRAL, mob(false, true, false, false, false), "wolf, bee, iron golem");
      assertEquals(Kind.NEUTRAL, mob(true, true, false, false, false), "zombified piglin, enderman");
      assertEquals(Kind.HOSTILE, mob(true, false, false, false, false), "piglin, hoglin, witch, warden");
      assertEquals(Kind.TAMED, mob(false, true, false, true, false), "tamed wolf");
      assertEquals(Kind.TAMED, mob(false, false, false, true, false), "tamed cat, parrot, horse, donkey, mule, llama");
      assertEquals(Kind.PASSIVE, mob(false, false, false, false, false), "untamed horse, cat, snow golem");
      assertEquals(Kind.NEUTRAL, mob(false, false, false, false, true), "llama, trader llama, panda, dolphin");
      assertEquals(Kind.TAMED, mob(false, false, false, true, true), "a tamed llama is tamed");
      assertEquals(Kind.VILLAGERS, mob(false, false, true, false, false), "villager, wandering trader");
   }

   @Test
   void aNameLabelMustFitInsideTheRoundMap() {
      assertTrue(RadarRules.boxInCircle(50, 50, 40, 40, 45, 60, 55));
      assertFalse(RadarRules.boxInCircle(50, 50, 40, 70, 70, 100, 80));
      assertFalse(RadarRules.boxInCircle(50, 50, 40, 20, 12, 80, 20));
   }

   @Test
   void theFilterIsOffShowOnlyOrHideOverFullIdsAndNamespacePatterns() {
      List<String> list = List.of("minecraft:cow", "Cobblemon:*");
      assertTrue(RadarRules.passes(RadarRules.Filter.OFF, list, "minecraft:zombie"));
      assertTrue(RadarRules.passes(RadarRules.Filter.SHOW_ONLY, list, "minecraft:cow"));
      assertFalse(RadarRules.passes(RadarRules.Filter.SHOW_ONLY, list, "minecraft:pig"));
      assertTrue(RadarRules.passes(RadarRules.Filter.SHOW_ONLY, list, "cobblemon:pokemon"), "namespace pattern, case folded");
      assertFalse(RadarRules.passes(RadarRules.Filter.HIDE, list, "minecraft:cow"));
      assertTrue(RadarRules.passes(RadarRules.Filter.HIDE, list, "minecraft:pig"));
      assertFalse(RadarRules.passes(RadarRules.Filter.HIDE, list, "cobblemon:pokemon"));
      assertTrue(RadarRules.passes(RadarRules.Filter.SHOW_ONLY, List.of("minecraft:*"), "minecraft:zombie"));
      assertFalse(RadarRules.passes(RadarRules.Filter.SHOW_ONLY, List.of("minecraft:*"), "cobblemon:pokemon"));
      assertFalse(RadarRules.passes(RadarRules.Filter.SHOW_ONLY, List.of(), "minecraft:cow"), "nothing listed shows nothing");
      assertTrue(RadarRules.passes(RadarRules.Filter.HIDE, List.of(), "minecraft:cow"));
   }

   @Test
   void entriesAreTrimmedLowerCasedAndBadOnesRefusedOrIgnored() {
      assertEquals("minecraft:zombie", RadarRules.entry("  Minecraft:Zombie "));
      assertEquals("cobblemon:*", RadarRules.entry("cobblemon:*"));
      for (String bad : new String[]{"", "zombie", ":zombie", "minecraft:", "minecraft:zom bie", "a:b:c", "*:*", "min*:cow", "minecraft:co*", null}) {
         assertEquals(null, RadarRules.entry(bad), String.valueOf(bad));
      }

      assertEquals(List.of("minecraft:cow"), RadarRules.withEntry(List.of("minecraft:cow"), "MINECRAFT:cow"), "no repeat");
      assertEquals(List.of("minecraft:cow"), RadarRules.withEntry(List.of("minecraft:cow"), "cow"), "refused");
      assertEquals(List.of("minecraft:cow", "a:*"), RadarRules.withEntry(List.of("minecraft:cow"), "A:*"));
      assertFalse(RadarRules.passes(RadarRules.Filter.SHOW_ONLY, List.of("zombie", "minecraft:*x"), "minecraft:zombie"));
      assertTrue(RadarRules.passes(RadarRules.Filter.HIDE, List.of("zombie"), "minecraft:zombie"));
   }
}
