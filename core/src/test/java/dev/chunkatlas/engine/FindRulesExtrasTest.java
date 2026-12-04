package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FindRulesExtrasTest {
   private static final ChunkFilter.Context CTX = new ChunkFilter.Context(null, null, null, null, 4000, 0L);

   private static ChunkFilter.Condition chunkX(ChunkFilter.Op op, long v, int group) {
      return new ChunkFilter.Condition(ChunkFilter.Field.CHUNK_X, op, v, "", group);
   }

   private static ChunkFilter.Condition nbt(ChunkFilter.Op op, String path, String text, int group) {
      return new ChunkFilter.Condition(ChunkFilter.Field.NBT, op, 0L, path, group, text);
   }

   private static ChunkContents chunk() {
      Map<String, Object> heights = new LinkedHashMap<>();
      heights.put("WORLD_SURFACE", 7);
      Map<String, Object> root = new LinkedHashMap<>();
      root.put("DataVersion", 4000);
      root.put("Status", "minecraft:full");
      root.put("InhabitedTime", 120L);
      root.put("Heightmaps", heights);
      root.put("sections", List.of(Map.of("Y", (byte)1)));
      return ChunkContents.of(root);
   }

   private static boolean test(ChunkFilter.Condition c) {
      return c.test(chunk());
   }

   @Test
   void chunkXAndZCompareTheChunksOwnCoordinatesIncludingNegatives() {
      ChunkFilter f = new ChunkFilter(List.of(
         chunkX(ChunkFilter.Op.AT_LEAST, -3L, 0),
         chunkX(ChunkFilter.Op.AT_MOST, 5L, 0),
         new ChunkFilter.Condition(ChunkFilter.Field.CHUNK_Z, ChunkFilter.Op.LESS, 0L)
      ), true);
      ChunkRule rule = f.toRule(CTX);
      assertFalse(rule.needsFacts());
      assertTrue(rule.matches(-3, -1, null, 0));
      assertTrue(rule.matches(5, -9, null, 0));
      assertFalse(rule.matches(-4, -1, null, 0));
      assertFalse(rule.matches(6, -1, null, 0));
      assertFalse(rule.matches(0, 0, null, 0));
      assertFalse(f.deep());
   }

   @Test
   void nbtComparesNumbersNumericallyAndStringsExactly() {
      assertTrue(test(nbt(ChunkFilter.Op.EQUALS, "Status", "minecraft:full", 0)));
      assertFalse(test(nbt(ChunkFilter.Op.EQUALS, "Status", "full", 0)));
      assertTrue(test(nbt(ChunkFilter.Op.NOT_EQUALS, "Status", "full", 0)));
      assertFalse(test(nbt(ChunkFilter.Op.LESS, "Status", "5", 0)));
      assertTrue(test(nbt(ChunkFilter.Op.EQUALS, "InhabitedTime", "120.0", 0)));
      assertTrue(test(nbt(ChunkFilter.Op.MORE, "InhabitedTime", "99", 0)));
      assertFalse(test(nbt(ChunkFilter.Op.LESS, "InhabitedTime", "99", 0)));
      assertFalse(test(nbt(ChunkFilter.Op.MORE, "InhabitedTime", "abc", 0)));
      assertTrue(test(nbt(ChunkFilter.Op.EQUALS, "Heightmaps.WORLD_SURFACE", "7", 0)));
      assertTrue(test(nbt(ChunkFilter.Op.EQUALS, "sections.0.Y", "1", 0)));
   }

   @Test
   void nbtHasAndHasntWorkOnListsAndCompoundsWhichHaveNoValueToCompare() {
      assertTrue(test(nbt(ChunkFilter.Op.HAS, "Heightmaps", "", 0)));
      assertFalse(test(nbt(ChunkFilter.Op.LACKS, "Heightmaps", "", 0)));
      assertTrue(test(nbt(ChunkFilter.Op.HAS, "sections", "", 0)));
      assertTrue(test(nbt(ChunkFilter.Op.LACKS, "Nope.Nothing", "", 0)));
      assertFalse(test(nbt(ChunkFilter.Op.HAS, "Nope", "", 0)));
      assertFalse(test(nbt(ChunkFilter.Op.EQUALS, "Heightmaps", "1", 0)));
      assertFalse(test(nbt(ChunkFilter.Op.NOT_EQUALS, "sections", "1", 0)));
      assertFalse(test(nbt(ChunkFilter.Op.MORE, "sections", "0", 0)));
   }

   @Test
   void nbtRuleUsesTheCustomNbtPathSyntaxAndAsksForThosePathsToBeRead() {
      ChunkFilter f = new ChunkFilter(List.of(nbt(ChunkFilter.Op.HAS, "Heightmaps/MOTION_BLOCKING", "", 0)), true);
      assertEquals("Heightmaps.MOTION_BLOCKING", f.conditions().get(0).id());
      assertTrue(f.deep());
      assertFalse(f.toSearch(CTX).need().skip().contains("Heightmaps"));
      assertTrue(new ChunkFilter(List.of(nbt(ChunkFilter.Op.HAS, "Status", "", 0)), true).toSearch(CTX).need().skip().contains("Heightmaps"));
   }

   @Test
   void nbtRuleIsFoundBySearchAndNeverMatchesAChunkThatWasNotRead() {
      ChunkFilter.Search search = new ChunkFilter(List.of(nbt(ChunkFilter.Op.EQUALS, "Status", "minecraft:full", 0)), true).toSearch(CTX);
      assertTrue(search.maybe().matches(0, 0, null, 0));
      assertFalse(search.sure().matches(0, 0, null, 0));
      assertTrue(search.matches(chunk(), 0, 0, null, 0));
      assertFalse(search.matches(null, 0, 0, null, 0));
      ChunkFilter.Search hasnt = new ChunkFilter(List.of(nbt(ChunkFilter.Op.LACKS, "Status", "", 0)), true).toSearch(CTX);
      assertFalse(hasnt.matches(null, 0, 0, null, 0));
      assertFalse(hasnt.matches(chunk(), 0, 0, null, 0));
   }

   @Test
   void noneOfGroupMatchesWhenNoneOfItsRulesDo() {
      ChunkFilter f = new ChunkFilter(List.of(
         chunkX(ChunkFilter.Op.LESS, 0L, 1),
         chunkX(ChunkFilter.Op.MORE, 10L, 1)
      ), true).withGroupModes(List.of(ChunkFilter.GroupMode.NONE));
      ChunkRule rule = f.toRule(CTX);
      assertTrue(rule.matches(0, 0, null, 0));
      assertTrue(rule.matches(10, 0, null, 0));
      assertFalse(rule.matches(-1, 0, null, 0));
      assertFalse(rule.matches(11, 0, null, 0));
   }

   @Test
   void allOfAndAnyOfGroupsStillWorkAndAnyIsTheDefault() {
      List<ChunkFilter.Condition> rules = List.of(chunkX(ChunkFilter.Op.AT_LEAST, 0L, 1), chunkX(ChunkFilter.Op.AT_MOST, 5L, 1));
      ChunkFilter any = new ChunkFilter(rules, true);
      assertEquals(ChunkFilter.GroupMode.ANY, any.groupMode(1));
      assertTrue(any.toRule(CTX).matches(99, 0, null, 0));
      ChunkFilter all = any.withGroupModes(List.of(ChunkFilter.GroupMode.ALL));
      assertFalse(all.toRule(CTX).matches(99, 0, null, 0));
      assertTrue(all.toRule(CTX).matches(3, 0, null, 0));
   }

   @Test
   void noneOfAroundARuleThatReadsChunksIsReadInTheRightDirection() {
      ChunkFilter f = new ChunkFilter(List.of(nbt(ChunkFilter.Op.EQUALS, "Status", "minecraft:full", 1)), true).withGroupModes(List.of(ChunkFilter.GroupMode.NONE));
      ChunkFilter.Search s = f.toSearch(CTX);
      assertTrue(s.maybe().matches(0, 0, null, 0));
      assertFalse(s.sure().matches(0, 0, null, 0));
      assertFalse(s.matches(chunk(), 0, 0, null, 0));
      Map<String, Object> other = new LinkedHashMap<>();
      other.put("DataVersion", 4000);
      other.put("Status", "minecraft:empty");
      assertTrue(s.matches(ChunkContents.of(other), 0, 0, null, 0));
      assertFalse(s.matches(null, 0, 0, null, 0));
   }

   @Test
   void noneOfNeverMatchesAnUnreadableChunkWhenTheRulesInsideNeedWhatIsKnownAboutIt() {
      ChunkFilter f = new ChunkFilter(List.of(new ChunkFilter.Condition(ChunkFilter.Field.CHESTS, ChunkFilter.Op.AT_LEAST, 1L, "", 1)), true)
         .withGroupModes(List.of(ChunkFilter.GroupMode.NONE));
      RegionFacts facts = new RegionFacts();
      facts.state[0] = RegionFacts.FULL;
      facts.state[1] = 3;
      ChunkRule rule = f.toRule(CTX);
      assertTrue(rule.matches(0, 0, facts, 0));
      assertFalse(rule.matches(1, 0, facts, 1));
   }

   @Test
   void newRulesAndGroupModesRoundTripAndOldTextsLoadUnchanged() {
      ChunkFilter f = new ChunkFilter(List.of(
         chunkX(ChunkFilter.Op.AT_LEAST, -12L, 0),
         new ChunkFilter.Condition(ChunkFilter.Field.CHUNK_Z, ChunkFilter.Op.MORE, 4L),
         new ChunkFilter.Condition(ChunkFilter.Field.DISTANCE_SPAWN, ChunkFilter.Op.LESS, 8L, "", 1),
         nbt(ChunkFilter.Op.EQUALS, "Status", "a;b:c=d%e", 2),
         nbt(ChunkFilter.Op.LACKS, "Heightmaps.X", "", 2)
      ), false).withGroupModes(List.of(ChunkFilter.GroupMode.NONE, ChunkFilter.GroupMode.ALL));
      String text = f.encode();
      ChunkFilter back = ChunkFilter.decode(text);
      assertEquals(text, back.encode());
      assertEquals(5, back.conditions().size());
      assertEquals(-12L, back.conditions().get(0).value());
      assertEquals("Status", back.conditions().get(3).id());
      assertEquals("a;b:c=d%e", back.conditions().get(3).text());
      assertEquals(ChunkFilter.Op.LACKS, back.conditions().get(4).op());
      assertEquals(ChunkFilter.GroupMode.NONE, back.groupMode(1));
      assertEquals(ChunkFilter.GroupMode.ALL, back.groupMode(2));
      assertFalse(back.matchAll());
      assertTrue(text.contains(";NONE~"));
      assertTrue(text.contains("NBT:"));

      String old = "f1;any;buffer=2;MOBS:AT_LEAST:50;group=1;BLOCK:HAS:0:minecraft:chest;BIOME:HAS:0:minecraft:plains";
      ChunkFilter o = ChunkFilter.decode(old);
      assertEquals(old, o.encode());
      assertEquals(ChunkFilter.GroupMode.ANY, o.groupMode(1));
   }
}
