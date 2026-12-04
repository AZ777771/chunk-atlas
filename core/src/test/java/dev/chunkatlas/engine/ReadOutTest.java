package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ReadOutTest {
   private static int px(String s) {
      return s.length();
   }

   private static final List<String> PARTS = List.of("Chunk 34, -10", "Ocean", "inhabited 3 s", "just now");

   @Test
   void everythingFitsAndIsKept() {
      assertEquals("Chunk 34, -10 · Ocean · inhabited 3 s · just now", ReadOut.fit(PARTS, 200, ReadOutTest::px));
   }

   @Test
   void theLastPartsDropFirst() {
      assertEquals("Chunk 34, -10 · Ocean · inhabited 3 s", ReadOut.fit(PARTS, 40, ReadOutTest::px));
      assertEquals("Chunk 34, -10 · Ocean", ReadOut.fit(PARTS, 30, ReadOutTest::px));
      assertEquals("Chunk 34, -10", ReadOut.fit(PARTS, 20, ReadOutTest::px));
   }

   @Test
   void aFirstPartTooWideIsCutWithAnEllipsis() {
      String text = ReadOut.fit(PARTS, 8, ReadOutTest::px);
      assertEquals("Chunk 3…", text);
      assertTrue(px(text) <= 8);
   }

   @Test
   void noRoomGivesNothing() {
      assertEquals("", ReadOut.fit(PARTS, 0, ReadOutTest::px));
      assertEquals("", ReadOut.fit(List.of(), 50, ReadOutTest::px));
   }

   @Test
   void exactRoomFits() {
      assertEquals("Chunk 34, -10 · Ocean", ReadOut.fit(PARTS, 21, ReadOutTest::px));
   }

   @Test
   void theLineIsCentredButStaysBetweenTheControls() {
      assertEquals(40, ReadOut.left(50, 20, 0, 100));
      assertEquals(30, ReadOut.left(10, 20, 30, 100));
      assertEquals(70, ReadOut.left(95, 20, 30, 90));
      assertEquals(30, ReadOut.left(60, 80, 30, 90));
   }

   @Test
   void neverCutsThroughASurrogatePair() {
      assertEquals("a…", ReadOut.fit(List.of("a\uD83C\uDF0Ab"), 3, ReadOutTest::px));
   }
}
