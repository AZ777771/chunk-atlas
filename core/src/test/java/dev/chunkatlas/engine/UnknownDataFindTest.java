package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class UnknownDataFindTest {
   private static final ChunkFilter.Context CTX = new ChunkFilter.Context(null, null, null, null, 4000, 0L);
   private static final int YES = 0;
   private static final int NO = 1;
   private static final int UNKNOWN = 2;
   private static final int DEEP_YES = 3;
   private static final int DEEP_NO = 4;

   private static RegionFacts facts() {
      RegionFacts f = new RegionFacts();
      f.state[0] = RegionFacts.FULL;
      return f;
   }

   private static ChunkContents chunk() {
      Map<String, Object> root = new LinkedHashMap<>();
      root.put("DataVersion", 4000);
      root.put("Status", "minecraft:full");
      root.put("F", 0.1f);
      return ChunkContents.of(root);
   }

   private static ChunkFilter none(ChunkFilter.Condition c) {
      return new ChunkFilter(List.of(c.withGroup(1)), true).withGroupModes(List.of(ChunkFilter.GroupMode.NONE));
   }

   @Test
   void noneOfAnUnknownMobCountDoesNotMatch() {
      ChunkFilter f = none(new ChunkFilter.Condition(ChunkFilter.Field.MOBS, ChunkFilter.Op.AT_LEAST, 50L));
      assertFalse(f.toRule(CTX).matches(0, 0, facts(), 0));
      RegionFacts known = facts();
      known.entities[0] = 3;
      assertTrue(f.toRule(CTX).matches(0, 0, known, 0));
   }

   @Test
   void noneOfAnUnreadableEntitiesFileDoesNotMatch() {
      ChunkFilter f = none(new ChunkFilter.Condition(ChunkFilter.Field.MOBS, ChunkFilter.Op.AT_LEAST, 1L, "minecraft:cow"));
      ChunkFilter.Search s = f.toSearch(CTX);
      assertFalse(s.matches(chunk().withUnreadableEntities(), 0, 0, facts(), 0));
      assertTrue(s.matches(chunk(), 0, 0, facts(), 0));
   }

   @Test
   void noneOfDistanceToAnUnknownSpawnDoesNotMatch() {
      ChunkFilter f = ChunkFilter.decode("f1;all;group=1;NONE~DISTANCE_SPAWN:LESS:128");
      assertEquals(1, f.conditions().size());
      assertFalse(f.toRule(CTX).matches(0, 0, facts(), 0));
      ChunkFilter.Context spawn = new ChunkFilter.Context(0.0, 0.0, null, null, 4000, 0L);
      assertFalse(f.toRule(spawn).matches(0, 0, facts(), 0));
      assertTrue(f.toRule(spawn).matches(100, 100, facts(), 0));
   }

   @Test
   void noneOfLastSavedWithNoSavedTimeDoesNotMatch() {
      ChunkFilter f = none(new ChunkFilter.Condition(ChunkFilter.Field.LAST_SAVED, ChunkFilter.Op.LESS, 5L));
      ChunkFilter.Context now = new ChunkFilter.Context(null, null, null, null, 4000, 10_000_000L);
      assertFalse(f.toRule(now).matches(0, 0, facts(), 0));
      RegionFacts saved = facts();
      saved.savedAt[0] = 1_000_000;
      assertTrue(f.toRule(now).matches(0, 0, saved, 0));
   }

   @Test
   void noneOfOlderVersionWithNoWorldVersionDoesNotMatch() {
      ChunkFilter f = none(new ChunkFilter.Condition(ChunkFilter.Field.OLDER_VERSION, ChunkFilter.Op.IS, 0L));
      ChunkFilter.Context noVersion = new ChunkFilter.Context(null, null, null, null, 0, 0L);
      RegionFacts current = facts();
      current.dataVersion[0] = 4000;
      assertFalse(f.toRule(noVersion).matches(0, 0, current, 0));
      assertTrue(f.toRule(CTX).matches(0, 0, current, 0));
   }

   private static ChunkFilter.Condition leaf(int kind, int group) {
      return switch (kind) {
         case YES -> new ChunkFilter.Condition(ChunkFilter.Field.CHUNK_X, ChunkFilter.Op.EQUALS, 0L, "", group);
         case NO -> new ChunkFilter.Condition(ChunkFilter.Field.CHUNK_X, ChunkFilter.Op.EQUALS, 1L, "", group);
         case UNKNOWN -> new ChunkFilter.Condition(ChunkFilter.Field.DISTANCE_SPAWN, ChunkFilter.Op.LESS, 128L, "", group);
         case DEEP_YES -> new ChunkFilter.Condition(ChunkFilter.Field.NBT, ChunkFilter.Op.EQUALS, 0L, "Status", group, "minecraft:full");
         default -> new ChunkFilter.Condition(ChunkFilter.Field.NBT, ChunkFilter.Op.EQUALS, 0L, "Status", group, "minecraft:empty");
      };
   }

   private static int value(int kind) {
      return kind == YES || kind == DEEP_YES ? YES : kind == NO || kind == DEEP_NO ? NO : UNKNOWN;
   }

   private static int combine(ChunkFilter.GroupMode mode, List<Integer> values) {
      boolean yes = false;
      boolean no = false;
      boolean unknown = false;
      for (int v : values) {
         yes |= v == YES;
         no |= v == NO;
         unknown |= v == UNKNOWN;
      }

      return switch (mode) {
         case ALL -> no ? NO : unknown ? UNKNOWN : YES;
         case ANY -> yes ? YES : unknown ? UNKNOWN : NO;
         case NONE -> yes ? NO : unknown ? UNKNOWN : YES;
      };
   }

   private static void check(List<Integer> top, List<Integer> grouped, ChunkFilter.GroupMode mode, boolean matchAll) {
      List<ChunkFilter.Condition> list = new ArrayList<>();
      List<Integer> topLevel = new ArrayList<>();
      for (int k : top) {
         list.add(leaf(k, 0));
         topLevel.add(value(k));
      }

      List<Integer> inGroup = new ArrayList<>();
      for (int k : grouped) {
         list.add(leaf(k, 1));
         inGroup.add(value(k));
      }

      List<Integer> rootKids = new ArrayList<>(topLevel);
      if (!grouped.isEmpty()) {
         rootKids.add(combine(mode, inGroup));
      }

      boolean expected = combine(matchAll ? ChunkFilter.GroupMode.ALL : ChunkFilter.GroupMode.ANY, rootKids) == YES;
      ChunkFilter f = new ChunkFilter(list, matchAll).withGroupModes(List.of(mode));
      String what = f.encode();
      ChunkFilter.Search s = f.toSearch(CTX);
      boolean maybe = s.maybe().matches(0, 0, null, 0);
      boolean sure = s.sure().matches(0, 0, null, 0);
      boolean full = s.matches(chunk(), 0, 0, null, 0);
      assertEquals(expected, full, what);
      assertTrue(!full || maybe, "cheap pass dropped a match: " + what);
      assertTrue(!sure || full, "sure took a chunk the full pass refuses: " + what);
      if (!f.deep()) {
         assertEquals(expected, f.toRule(CTX).matches(0, 0, null, 0), what);
      }
   }

   @Test
   void everyGroupOfTwoAndThreeRulesInEveryModeIsAThreeValuedAnswer() {
      int kinds = 5;
      List<List<Integer>> sets = new ArrayList<>();
      for (int a = 0; a < kinds; a++) {
         for (int b = 0; b < kinds; b++) {
            sets.add(List.of(a, b));
            for (int c = 0; c < kinds; c++) {
               sets.add(List.of(a, b, c));
            }
         }
      }

      int cases = 0;
      for (ChunkFilter.GroupMode mode : ChunkFilter.GroupMode.values()) {
         for (boolean all : new boolean[]{true, false}) {
            for (List<Integer> set : sets) {
               check(List.of(), set, mode, all);
               cases++;
               for (int t = 0; t < kinds; t++) {
                  check(List.of(t), set, mode, all);
                  cases++;
               }
            }
         }
      }

      assertEquals(3 * 2 * (25 + 125) * 6, cases);
   }

   @Test
   void aMissingTagMatchesOnlyHasntAndAFloatTagComparesAsAFloat() {
      ChunkContents c = chunk();
      ChunkFilter.Condition missingNe = new ChunkFilter.Condition(ChunkFilter.Field.NBT, ChunkFilter.Op.NOT_EQUALS, 0L, "Nope", 0, "1");
      ChunkFilter.Condition missingEq = new ChunkFilter.Condition(ChunkFilter.Field.NBT, ChunkFilter.Op.EQUALS, 0L, "Nope", 0, "1");
      ChunkFilter.Condition missingLacks = new ChunkFilter.Condition(ChunkFilter.Field.NBT, ChunkFilter.Op.LACKS, 0L, "Nope", 0, "");
      assertFalse(missingNe.test(c));
      assertFalse(missingEq.test(c));
      assertTrue(missingLacks.test(c));
      assertTrue(new ChunkFilter.Condition(ChunkFilter.Field.NBT, ChunkFilter.Op.EQUALS, 0L, "F", 0, "0.1").test(c));
      assertFalse(new ChunkFilter.Condition(ChunkFilter.Field.NBT, ChunkFilter.Op.NOT_EQUALS, 0L, "F", 0, "0.1").test(c));
      assertFalse(new ChunkFilter.Condition(ChunkFilter.Field.NBT, ChunkFilter.Op.MORE, 0L, "F", 0, "0.1").test(c));
      assertFalse(new ChunkFilter.Condition(ChunkFilter.Field.NBT, ChunkFilter.Op.NOT_EQUALS, 0L, "F", 0, "abc").test(c));
   }
}
