package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NbtEditTest {
   private static Map<String, Object> again(Map<String, Object> root) throws IOException {
      return Nbt.read(Nbt.write(root));
   }

   @Test
   void everyTypeCanBeAddedToACompound() throws IOException {
      Map<String, Object> root = new LinkedHashMap<>();
      Object[] values = {(byte)1, (short)2, 3, 4L, 5.5f, 6.5, "seven", new byte[]{8}, new int[]{9}, new long[]{10L}, new ArrayList<>(), new LinkedHashMap<String, Object>()};
      NbtEdit.Type[] types = NbtEdit.Type.values();
      assertEquals(values.length, types.length);
      for (int i = 0; i < types.length; i++) {
         assertTrue(types[i].matches(values[i]), types[i].name());
         assertNull(NbtEdit.add(root, "t" + i, values[i]));
      }

      Map<String, Object> back = again(root);
      assertEquals((byte)1, back.get("t0"));
      assertEquals((short)2, back.get("t1"));
      assertEquals(3, back.get("t2"));
      assertEquals(4L, back.get("t3"));
      assertEquals(5.5f, back.get("t4"));
      assertEquals(6.5, back.get("t5"));
      assertEquals("seven", back.get("t6"));
      assertArrayEquals(new byte[]{8}, (byte[])back.get("t7"));
      assertArrayEquals(new int[]{9}, (int[])back.get("t8"));
      assertArrayEquals(new long[]{10L}, (long[])back.get("t9"));
      assertTrue(((List<?>)back.get("t10")).isEmpty());
      assertTrue(((Map<?, ?>)back.get("t11")).isEmpty());
   }

   @Test
   void blankValuesFitTheirOwnType() {
      for (NbtEdit.Type t : NbtEdit.Type.values()) {
         assertTrue(t.matches(t.blank()), t.name());
         assertEquals(t, NbtEdit.Type.of(t.blank()));
      }
   }

   @Test
   void aNameIsNeededAndMustBeUnused() {
      Map<String, Object> root = new LinkedHashMap<>();
      assertEquals(NbtEdit.Problem.NO_NAME, NbtEdit.add(root, "", 1));
      assertEquals(NbtEdit.Problem.NO_NAME, NbtEdit.add(root, "  ", 1));
      assertNull(NbtEdit.add(root, "a", 1));
      assertEquals(NbtEdit.Problem.NAME_USED, NbtEdit.add(root, "a", 2));
      assertEquals(1, root.get("a"));
      assertEquals(1, root.size());
   }

   @Test
   void aTypedListRefusesOtherTypes() throws IOException {
      Map<String, Object> root = new LinkedHashMap<>();
      List<Object> list = new ArrayList<>();
      root.put("l", list);
      assertNull(NbtEdit.add(list, 1));
      assertEquals(NbtEdit.Problem.WRONG_TYPE, NbtEdit.add(list, "x"));
      assertEquals(NbtEdit.Problem.WRONG_TYPE, NbtEdit.add(list, 2L));
      assertNull(NbtEdit.add(list, 7));
      assertEquals(List.of(1, 7), list);
      assertEquals(NbtEdit.Type.INT, NbtEdit.elementType(list));
      assertEquals(List.of(1, 7), again(root).get("l"));
   }

   @Test
   void anEmptyListTakesAnyTypeThenKeepsIt() throws IOException {
      Map<String, Object> root = new LinkedHashMap<>();
      root.put("a", new ArrayList<>());
      root.put("b", new ArrayList<>());
      List<Object> typed = new ArrayList<>(List.of("s"));
      root.put("c", typed);
      typed.clear();
      assertNull(NbtEdit.elementType(typed));
      assertNull(NbtEdit.add(Nbt.list(root, "a"), new LinkedHashMap<String, Object>()));
      assertEquals(NbtEdit.Problem.WRONG_TYPE, NbtEdit.add(Nbt.list(root, "a"), "x"));
      assertNull(NbtEdit.add(Nbt.list(root, "b"), "x"));
      assertNull(NbtEdit.add(typed, 5.0));
      Map<String, Object> back = again(root);
      assertEquals(1, Nbt.list(back, "a").size());
      assertEquals(List.of("x"), back.get("b"));
      assertEquals(List.of(5.0), back.get("c"));
   }

   @Test
   void deleteRemovesATagOrAnEntry() throws IOException {
      Map<String, Object> root = new LinkedHashMap<>();
      root.put("a", 1);
      root.put("b", 2);
      root.put("l", new ArrayList<>(List.of("x", "y", "z")));
      assertTrue(NbtEdit.delete(root, "a"));
      assertFalse(NbtEdit.delete(root, "a"));
      assertTrue(NbtEdit.delete(Nbt.list(root, "l"), 1));
      Map<String, Object> back = again(root);
      assertEquals(List.of("b", "l"), List.copyOf(back.keySet()));
      assertEquals(List.of("x", "z"), back.get("l"));
   }

   @Test
   void renameKeepsTheValueAndPlace() throws IOException {
      Map<String, Object> root = new LinkedHashMap<>();
      root.put("a", 1);
      root.put("b", "two");
      root.put("c", 3L);
      assertEquals(NbtEdit.Problem.NO_NAME, NbtEdit.rename(root, "b", ""));
      assertEquals(NbtEdit.Problem.NAME_USED, NbtEdit.rename(root, "b", "c"));
      assertNull(NbtEdit.rename(root, "b", "b"));
      assertNull(NbtEdit.rename(root, "b", "bee"));
      Map<String, Object> back = again(root);
      assertEquals(List.of("a", "bee", "c"), List.copyOf(back.keySet()));
      assertEquals("two", back.get("bee"));
   }

   @Test
   void anEditedDocumentWritesAndReadsBack() throws IOException {
      Map<String, Object> root = new LinkedHashMap<>();
      Map<String, Object> inner = new LinkedHashMap<>();
      root.put("inner", inner);
      root.put("old", (byte)1);
      assertNull(NbtEdit.add(inner, "fresh", "hello"));
      assertNull(NbtEdit.add(inner, "list", new ArrayList<>()));
      assertNull(NbtEdit.add(Nbt.list(inner, "list"), 42L));
      assertNull(NbtEdit.rename(root, "old", "new"));
      assertTrue(NbtEdit.delete(inner, "fresh"));
      Map<String, Object> back = again(root);
      assertEquals(back, again(back));
      assertEquals(List.of(42L), Nbt.list(Nbt.map(back, "inner"), "list"));
      assertEquals((byte)1, back.get("new"));
      assertFalse(Nbt.has(back, "old"));
      assertFalse(Nbt.has(Nbt.map(back, "inner"), "fresh"));
   }

   @Test
   void renamingAMissingKeyFails() {
      Map<String, Object> root = new LinkedHashMap<>();
      root.put("a", 1);
      assertEquals(NbtEdit.Problem.MISSING, NbtEdit.rename(root, "nope", "b"));
      assertEquals(List.of("a"), List.copyOf(root.keySet()));
   }

   @Test
   void aKeyIsOnlyRenamedWhenTheBoxDiffersFromIt() {
      String longKey = "k".repeat(300);
      assertFalse(NbtEdit.renamed("Foo ", "Foo "));
      assertFalse(NbtEdit.renamed(longKey, longKey));
      assertTrue(NbtEdit.renamed("Foo ", "Foo"));
      assertTrue(NbtEdit.renamed("Foo", " Foo"));
      Map<String, Object> root = new LinkedHashMap<>();
      root.put("Foo ", 1);
      root.put(longKey, 2);
      Map<String, Object> before = NbtEdit.copy(root);
      assertFalse(NbtEdit.differs(before, root));
      assertNull(NbtEdit.rename(root, "Foo ", " Foo"));
      assertEquals(List.of(" Foo", longKey), List.copyOf(root.keySet()));
   }

   private static List<Object> strings(int n) {
      List<Object> l = new ArrayList<>();
      for (int i = 0; i < n; i++) {
         l.add("s" + i);
      }

      return l;
   }

   private static List<Object> compounds(int n) {
      List<Object> l = new ArrayList<>();
      for (int i = 0; i < n; i++) {
         Map<String, Object> m = new LinkedHashMap<>();
         m.put("id", "e" + i);
         m.put("hp", i);
         m.put("pos", new ArrayList<>(List.of(1.0, 2.0, 3.0)));
         l.add(m);
      }

      return l;
   }

   private static Map<String, Object> holding(String key, Object value) {
      Map<String, Object> root = new LinkedHashMap<>();
      root.put(key, value);
      return root;
   }

   private static List<Object> chests(int n, int items) {
      List<Object> l = new ArrayList<>();
      for (int i = 0; i < n; i++) {
         Map<String, Object> chest = new LinkedHashMap<>();
         chest.put("id", "minecraft:chest");
         chest.put("x", i);
         List<Object> stacks = new ArrayList<>();
         for (int k = 0; k < items; k++) {
            Map<String, Object> stack = new LinkedHashMap<>();
            stack.put("id", "minecraft:stone");
            stack.put("count", 1);
            stack.put("Slot", (byte)k);
            stacks.add(stack);
         }

         chest.put("Items", stacks);
         l.add(chest);
      }

      return l;
   }

   @SuppressWarnings("unchecked")
   private static Map<String, Object> chest(Map<String, Object> root, int i) {
      return (Map<String, Object>)Nbt.list(root, "block_entities").get(i);
   }

   @SuppressWarnings("unchecked")
   private static Map<String, Object> stack(Map<String, Object> chest, int i) {
      return (Map<String, Object>)Nbt.list(chest, "Items").get(i);
   }

   private static void within(long ms, Runnable r) {
      long t = System.nanoTime();
      r.run();
      long took = (System.nanoTime() - t) / 1_000_000L;
      assertTrue(took < ms, took + " ms");
   }

   @SuppressWarnings("unchecked")
   private static Map<String, Object> entry(Map<String, Object> root, int i) {
      return (Map<String, Object>)Nbt.list(root, "l").get(i);
   }

   @Test
   void equalDocumentsDoNotDiffer() {
      Map<String, Object> root = holding("l", compounds(5));
      root.put("arr", new int[]{1, 2});
      assertFalse(NbtEdit.differs(root, NbtEdit.copy(root)));
      assertFalse(NbtEdit.differs(holding("l", new ArrayList<>()), holding("l", new Nbt.EmptyList(1))));
   }

   @Test
   void listEntriesDeletedInsertedOrMovedDiffer() {
      Map<String, Object> root = holding("l", strings(5));
      Map<String, Object> before = NbtEdit.copy(root);
      NbtEdit.delete(Nbt.list(root, "l"), 2);
      assertTrue(NbtEdit.differs(before, root));
      root = NbtEdit.copy(before);
      Nbt.list(root, "l").add(2, "new");
      assertTrue(NbtEdit.differs(before, root));
      root = NbtEdit.copy(before);
      Nbt.list(root, "l").add(Nbt.list(root, "l").remove(0));
      assertTrue(NbtEdit.differs(before, root));
   }

   @Test
   void valueTypesAreExact() {
      assertTrue(NbtEdit.differs(holding("n", 1), holding("n", 1L)));
      assertTrue(NbtEdit.differs(holding("n", 0.0), holding("n", -0.0)));
      assertTrue(NbtEdit.differs(holding("n", new int[]{1}), holding("n", new int[]{2})));
      assertFalse(NbtEdit.differs(holding("n", new int[]{1}), holding("n", new int[]{1})));
   }

   @Test
   void aChangeDeepInsideBlockEntitiesDiffers() {
      Map<String, Object> root = holding("block_entities", chests(3, 5));
      Map<String, Object> before = NbtEdit.copy(root);
      stack(chest(root, 2), 4).put("count", 9);
      assertTrue(NbtEdit.differs(before, root));
   }

   @Test
   void aRenameThereAndBackDoesNotDiffer() {
      Map<String, Object> root = holding("block_entities", chests(3, 5));
      Map<String, Object> before = NbtEdit.copy(root);
      assertNull(NbtEdit.rename(chest(root, 1), "x", "z"));
      assertTrue(NbtEdit.differs(before, root));
      assertNull(NbtEdit.rename(chest(root, 1), "z", "x"));
      assertFalse(NbtEdit.differs(before, root));
   }

   @Test
   void differsIsFastOnBigDocuments() {
      Map<String, Object> a = holding("block_entities", chests(200, 27));
      Map<String, Object> same = NbtEdit.copy(a);
      Map<String, Object> b = NbtEdit.copy(a);
      NbtEdit.delete(Nbt.list(chest(b, 0), "Items"), 1);
      stack(chest(b, 199), 26).put("count", 9);
      within(50, () -> assertTrue(NbtEdit.differs(a, b)));
      within(50, () -> assertFalse(NbtEdit.differs(a, same)));
   }

   @Test
   void nameLengthIsMeasuredAsItIsWritten() {
      assertFalse(NbtEdit.tooLong("a".repeat(65535)));
      assertTrue(NbtEdit.tooLong("a".repeat(65536)));
      assertTrue(NbtEdit.tooLong("\uD83D\uDE00".repeat(21846)));
      assertFalse(NbtEdit.tooLong("\uD83D\uDE00".repeat(10922)));
      assertTrue(NbtEdit.tooLong("\u0000".repeat(32768)));
      assertFalse(NbtEdit.tooLong("\u0000".repeat(32767)));
   }
}
