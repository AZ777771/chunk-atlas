package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LiveTurnsTest {
   @Test
   void regionsWithSomethingToShowMeanwhileHaveTheirTurnsSpreadOverFrames() {
      LiveTurns turns = new LiveTurns(4);
      int made = 0;
      for (int frame = 1; frame <= 3; frame++) {
         turns.frame();
         int now = 0;
         for (int region = 0; region < 40; region++) {
            if (turns.due(0L, 7L, true)) {
               now++;
            }
         }

         assertEquals(4, now);
         made += now;
      }

      assertEquals(12, made);
   }

   @Test
   void regionsWithNothingToShowAlwaysHaveTheirTurn() {
      LiveTurns turns = new LiveTurns(4);
      turns.frame();
      int now = 0;
      for (int region = 0; region < 40; region++) {
         if (turns.due(0L, 7L, false)) {
            now++;
         }
      }

      assertEquals(40, now);
   }

   @Test
   void regionsAlreadyMadeFromWhatIsWantedNeverTakeATurnEvenWithSomethingToShowMeanwhile() {
      LiveTurns turns = new LiveTurns(4);
      turns.frame();
      int now = 0;
      for (int region = 0; region < 40; region++) {
         if (turns.due(7L, 7L, true)) {
            now++;
         }
      }

      assertEquals(0, now);
   }
}
