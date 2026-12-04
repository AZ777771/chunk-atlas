package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ChunkFilterTest {
   @Test
   void encodeAndDecodeKeepRulesAndGroups() {
      ChunkFilter f = new ChunkFilter(List.of(
         new ChunkFilter.Condition(ChunkFilter.Field.TIME_PLAYED, ChunkFilter.Op.AT_MOST, 5L, null, 0),
         new ChunkFilter.Condition(ChunkFilter.Field.BLOCK, ChunkFilter.Op.AT_LEAST, 8L, "minecraft:diamond_ore", 1),
         new ChunkFilter.Condition(ChunkFilter.Field.BIOME, ChunkFilter.Op.HAS, 0L, "minecraft:plains", 1)
      ), true);
      ChunkFilter back = ChunkFilter.decode(f.encode());
      assertEquals(f.encode(), back.encode());
      assertEquals(3, back.conditions().size());
      assertEquals(1, back.conditions().get(1).group());
      assertEquals("minecraft:diamond_ore", back.conditions().get(1).id());
      assertEquals(ChunkFilter.Op.AT_MOST, back.conditions().get(0).op());
   }

   @Test
   void oldStringsStillRead() {
      ChunkFilter f = ChunkFilter.decode("f1;all;TIME_PLAYED:AT_MOST:5");
      assertEquals(1, f.conditions().size());
      assertEquals(ChunkFilter.Field.TIME_PLAYED, f.conditions().get(0).field());
   }

   private static boolean decodedMatches(String text, boolean hasStatus) {
      Map<String, Object> root = new LinkedHashMap<>();
      root.put("DataVersion", 4000);
      if (hasStatus) {
         root.put("Status", "minecraft:full");
      }

      ChunkFilter.Context ctx = new ChunkFilter.Context(null, null, null, null, 4000, 0L);
      return ChunkFilter.decode(text).toSearch(ctx).matches(ChunkContents.of(root), 0, 0, null, 0);
   }

   @Test
   void aTagRuleThisBuildCantReadAnswersUnknownInEveryKindOfGroup() {
      for (String broken : List.of("NBT:HAS:0:=", "NBT:EQUALS:0:Status")) {
         assertFalse(decodedMatches("f1;all;NBT:HAS:0:Status=;" + broken, true), broken);
         assertFalse(decodedMatches("f1;any;" + broken, true), broken);
         assertFalse(decodedMatches("f1;all;NBT:HAS:0:Status=;group=1;NONE~" + broken, true), broken);
         assertFalse(decodedMatches("f1;all;NBT:HAS:0:Status=;group=1;" + broken, true), broken);
         assertFalse(decodedMatches("f1;all;group=1;ALL~NBT:HAS:0:Status=;" + broken, true), broken);
         assertTrue(decodedMatches("f1;any;NBT:HAS:0:Status=;" + broken, true), broken);
         assertFalse(decodedMatches("f1;any;NBT:HAS:0:Status=;" + broken, false), broken);
         assertTrue(decodedMatches("f1;all;group=1;NBT:HAS:0:Status=;" + broken, true), broken);
         assertFalse(decodedMatches("f1;all;group=1;NBT:HAS:0:Status=;" + broken, false), broken);
      }
   }

   @Test
   void everyRuleThisBuildCantReadStaysAsAnUnknownRuleAndIsWrittenBackAsItWas() {
      for (String broken : List.of("FUTURE:HAS:0:x", "NBT:FUTUREOP:0:Status=", "BLOCK:HAS:0", "XOR~NBT:LACKS:0:Status=")) {
         String all = "f1;all;NBT:HAS:0:Status=;" + broken;
         String none = "f1;all;NBT:HAS:0:Status=;group=1;NONE~" + broken;
         String nested = "f1;all;group=1;ALL~NBT:HAS:0:Status=;ALL~" + broken;
         assertFalse(decodedMatches(all, true), all);
         assertFalse(decodedMatches(none, true), none);
         assertFalse(decodedMatches(nested, true), nested);
         for (String text : List.of(all, none, nested)) {
            assertEquals(text, ChunkFilter.decode(text).encode(), text);
         }

         String any = "f1;any;NBT:HAS:0:Status=;" + broken;
         assertTrue(decodedMatches(any, true), any);
         assertFalse(decodedMatches(any, false), any);
         assertEquals(any, ChunkFilter.decode(any).encode(), any);
      }
   }

   @Test
   void aTagRuleTheEncoderWroteStillRoundTrips() {
      ChunkFilter f = new ChunkFilter(List.of(
         new ChunkFilter.Condition(ChunkFilter.Field.NBT, ChunkFilter.Op.HAS, 0L, "Status", 0),
         new ChunkFilter.Condition(ChunkFilter.Field.NBT, ChunkFilter.Op.EQUALS, 0L, "Status", 1, "a=b;c%d"),
         new ChunkFilter.Condition(ChunkFilter.Field.NBT, ChunkFilter.Op.NOT_EQUALS, 0L, "Heightmaps.WORLD_SURFACE", 1, "")
      ), true);
      assertEquals(f.encode(), ChunkFilter.decode(f.encode()).encode());
      assertEquals(3, ChunkFilter.decode(f.encode()).conditions().size());
      assertEquals("a=b;c%d", ChunkFilter.decode(f.encode()).conditions().get(1).text());
   }

   private static ChunkContents chunkWith(String... ids) {
      List<Object> list = new ArrayList<>();
      for (String id : ids) {
         Map<String, Object> e = new LinkedHashMap<>();
         e.put("id", id);
         list.add(e);
      }

      Map<String, Object> root = new LinkedHashMap<>();
      root.put("DataVersion", 4000);
      root.put("Entities", list);
      return ChunkContents.of(root);
   }

   private static ChunkFilter.Condition entityRule(ChunkFilter.Op op, long n, String id) {
      return new ChunkFilter.Condition(ChunkFilter.Field.MOBS, op, n, id);
   }

   @Test
   void entityRuleMatchesByTypeAndCount() {
      ChunkContents c = chunkWith("minecraft:villager", "minecraft:villager", "minecraft:cow");
      assertTrue(entityRule(ChunkFilter.Op.AT_LEAST, 1L, "villager").test(c));
      assertFalse(entityRule(ChunkFilter.Op.AT_LEAST, 1L, "minecraft:pig").test(c));
      assertTrue(entityRule(ChunkFilter.Op.AT_LEAST, 2L, "minecraft:villager").test(c));
      assertFalse(entityRule(ChunkFilter.Op.AT_LEAST, 3L, "minecraft:villager").test(c));
      assertTrue(entityRule(ChunkFilter.Op.AT_MOST, 0L, "minecraft:pig").test(c));
      assertFalse(entityRule(ChunkFilter.Op.AT_MOST, 0L, "minecraft:cow").test(c));
   }

   @Test
   void entitiesFromTheEntitiesFileAreAddedToTheChunksOwn() {
      ChunkContents c = chunkWith("minecraft:villager").withEntities(Map.of("minecraft:villager", 4, "minecraft:cow", 1));
      assertTrue(entityRule(ChunkFilter.Op.AT_LEAST, 5L, "minecraft:villager").test(c));
      assertTrue(entityRule(ChunkFilter.Op.AT_LEAST, 1L, "minecraft:cow").test(c));
   }

   @Test
   void onlyEntityRulesAskToReadEntities() {
      ChunkFilter.Context ctx = new ChunkFilter.Context(null, null, null, null, 4000, 0L);
      ChunkFilter withEntity = new ChunkFilter(List.of(entityRule(ChunkFilter.Op.AT_LEAST, 5L, "minecraft:villager")), true);
      ChunkFilter withBlock = new ChunkFilter(List.of(new ChunkFilter.Condition(ChunkFilter.Field.BLOCK, ChunkFilter.Op.HAS, 0L, "stone")), true);
      assertTrue(withEntity.deep());
      assertTrue(withEntity.toSearch(ctx).need().entities());
      assertFalse(withBlock.toSearch(ctx).need().entities());
   }

   @Test
   void entityRuleSurvivesSavingAndLoadingAndReadsAsASentence() {
      ChunkFilter f = new ChunkFilter(List.of(
         entityRule(ChunkFilter.Op.AT_LEAST, 1L, "minecraft:villager"),
         entityRule(ChunkFilter.Op.AT_LEAST, 5L, "minecraft:cow")
      ), true);
      ChunkFilter back = ChunkFilter.decode(f.encode());
      assertEquals(f.encode(), back.encode());
      assertEquals(ChunkFilter.Field.MOBS, back.conditions().get(0).field());
      assertEquals(5L, back.conditions().get(1).value());
      assertEquals("minecraft:cow", back.conditions().get(1).id());
      assertEquals("chunkatlas.rules.say.mobs.has", f.conditions().get(0).describe().key());
      assertEquals("chunkatlas.rules.say.mobs.at_least", f.conditions().get(1).describe().key());
      assertEquals("chunkatlas.rules.say.mobs.lacks", entityRule(ChunkFilter.Op.AT_MOST, 0L, "minecraft:pig").describe().key());
      assertEquals("chunkatlas.filter.say.mobs.has", new ChunkFilter.Condition(ChunkFilter.Field.MOBS, ChunkFilter.Op.AT_LEAST, 1L).describe().key());
      assertEquals("chunkatlas.filter.say.mobs.at_least", new ChunkFilter.Condition(ChunkFilter.Field.MOBS, ChunkFilter.Op.AT_LEAST, 50L).describe().key());
   }

   @Test
   void bothOldEncodingsLoadAsTheOneEntitiesRule() {
      ChunkFilter old = ChunkFilter.decode("f1;all;MOBS:AT_LEAST:50;ENTITY:HAS:0:minecraft:villager;ENTITY:AT_LEAST:5:minecraft:cow;ENTITY:LACKS:0:minecraft:pig");
      List<ChunkFilter.Condition> c = old.conditions();
      assertEquals(4, c.size());
      assertEquals("", c.get(0).id());
      assertEquals(50L, c.get(0).value());
      for (int i = 1; i < 4; i++) {
         assertEquals(ChunkFilter.Field.MOBS, c.get(i).field());
      }

      assertEquals(ChunkFilter.Op.AT_LEAST, c.get(1).op());
      assertEquals(1L, c.get(1).value());
      assertEquals("minecraft:villager", c.get(1).id());
      assertEquals(5L, c.get(2).value());
      assertEquals(ChunkFilter.Op.AT_MOST, c.get(3).op());
      assertEquals(0L, c.get(3).value());
      assertFalse(old.encode().contains("ENTITY"));
      assertEquals(old.encode(), ChunkFilter.decode(old.encode()).encode());
   }

   @Test
   void entitiesOfAnyTypeUseTheCheapCountAndNeedNoEntitiesFile() {
      ChunkFilter.Context ctx = new ChunkFilter.Context(null, null, null, null, 4000, 0L);
      ChunkFilter any = new ChunkFilter(List.of(new ChunkFilter.Condition(ChunkFilter.Field.MOBS, ChunkFilter.Op.AT_LEAST, 2L)), true);
      assertFalse(any.deep());
      assertFalse(any.toSearch(ctx).need().entities());
      RegionFacts facts = new RegionFacts();
      facts.state[0] = RegionFacts.FULL;
      facts.state[1] = RegionFacts.FULL;
      facts.entities[0] = 3;
      facts.entities[1] = 1;
      ChunkRule rule = any.toRule(ctx);
      assertTrue(rule.matches(0, 0, facts, 0));
      assertFalse(rule.matches(1, 0, facts, 1));
      assertTrue(new ChunkFilter(List.of(entityRule(ChunkFilter.Op.AT_LEAST, 1L, "villager")), true).toSearch(ctx).need().entities());
   }

   @Test
   void aQuickPickOnlyReplacesARuleOfTheSameFieldAndType() {
      ChunkFilter.Condition pick = new ChunkFilter.Condition(ChunkFilter.Field.MOBS, ChunkFilter.Op.AT_LEAST, 50L);
      assertFalse(ChunkFilter.replacedByQuick(pick, ChunkFilter.Field.MOBS, "minecraft:villager"));
      assertTrue(ChunkFilter.replacedByQuick(pick, ChunkFilter.Field.MOBS, ""));
      assertFalse(ChunkFilter.replacedByQuick(pick, ChunkFilter.Field.TIME_PLAYED, ""));
      ChunkFilter.Condition village = new ChunkFilter.Condition(ChunkFilter.Field.STRUCTURE, ChunkFilter.Op.HAS, 0L, "#village");
      assertTrue(ChunkFilter.replacedByQuick(village, ChunkFilter.Field.STRUCTURE, village.id()));
      assertFalse(ChunkFilter.replacedByQuick(village, ChunkFilter.Field.STRUCTURE, "minecraft:ancient_city"));
   }
}
