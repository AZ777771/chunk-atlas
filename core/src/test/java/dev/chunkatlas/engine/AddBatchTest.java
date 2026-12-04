package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class AddBatchTest {
   private static final List<String> THREE = List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end");

   @Test
   void countsStartedOnesAndIsDoneWhenEveryDimensionAnswered() {
      AddBatch b = new AddBatch(THREE);
      assertFalse(b.answer("minecraft:overworld", null));
      assertFalse(b.answer("minecraft:the_nether", null));
      assertTrue(b.answer("minecraft:the_end", null));
      assertEquals(3, b.started());
      assertNull(b.firstRefusedDimension());
   }

   @Test
   void remembersTheFirstRefusalOnly() {
      AddBatch b = new AddBatch(THREE);
      b.answer("minecraft:overworld", null);
      b.answer("minecraft:the_nether", "chunkatlas.tasks.too_many");
      assertTrue(b.answer("minecraft:the_end", "chunkatlas.tasks.failed"));
      assertEquals(1, b.started());
      assertEquals(3, b.total());
      assertEquals("minecraft:the_nether", b.firstRefusedDimension());
      assertEquals("chunkatlas.tasks.too_many", b.firstReason());
   }

   @Test
   void aDimensionThatNeverAnswersEndsAsNoAnswer() {
      AddBatch b = new AddBatch(THREE);
      b.answer("minecraft:overworld", null);
      b.answer("minecraft:the_end", null);
      assertFalse(b.done());
      assertTrue(b.giveUp());
      assertEquals(2, b.started());
      assertEquals("minecraft:the_nether", b.firstRefusedDimension());
      assertEquals(AddBatch.NO_ANSWER, b.firstReason());
   }

   @Test
   void aRefusalIsKeptOverALaterNoAnswer() {
      AddBatch b = new AddBatch(THREE);
      b.answer("minecraft:overworld", "chunkatlas.tasks.too_big");
      b.answer("minecraft:the_nether", null);
      assertTrue(b.giveUp());
      assertEquals("minecraft:overworld", b.firstRefusedDimension());
      assertEquals("chunkatlas.tasks.too_big", b.firstReason());
   }

   @Test
   void lateOrRepeatedAnswersChangeNothing() {
      AddBatch b = new AddBatch(THREE);
      b.answer("minecraft:overworld", null);
      assertFalse(b.answer("minecraft:overworld", null));
      assertTrue(b.giveUp());
      assertFalse(b.giveUp());
      assertFalse(b.answer("minecraft:the_end", null));
      assertEquals(1, b.started());
   }
}
