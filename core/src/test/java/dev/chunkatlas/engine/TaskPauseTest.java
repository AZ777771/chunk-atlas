package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.chunkatlas.engine.TaskPause.Conditions;
import dev.chunkatlas.engine.TaskPause.Reason;
import dev.chunkatlas.engine.TaskPause.Rules;
import org.junit.jupiter.api.Test;

class TaskPauseTest {
   private static final Rules ALL = new Rules(true, 40, 20);
   private static final Conditions FINE = new Conditions(0, 10.0, 0.9);

   @Test
   void nothingIsHeldWhileNothingIsWrongOrTheRulesAreOff() {
      TaskPause p = new TaskPause();
      assertEquals(Reason.NONE, p.decide(0L, false, ALL, FINE));
      assertEquals(Reason.NONE, p.decide(1000L, false, Rules.OFF, new Conditions(3, 500.0, 0.0)));
   }

   @Test
   void eachReasonHoldsTheTask() {
      assertEquals(Reason.PLAYERS, new TaskPause().decide(0L, false, ALL, new Conditions(1, 10.0, 0.9)));
      assertEquals(Reason.SLOW, new TaskPause().decide(0L, false, ALL, new Conditions(0, 41.0, 0.9)));
      assertEquals(Reason.MEMORY, new TaskPause().decide(0L, false, ALL, new Conditions(0, 10.0, 0.19)));
      assertEquals(Reason.NONE, new TaskPause().decide(0L, false, ALL, new Conditions(0, 40.0, 0.2)));
   }

   @Test
   void aRuleThatIsOffNeverHolds() {
      Rules onlyPlayers = new Rules(true, 0, 0);
      assertEquals(Reason.NONE, new TaskPause().decide(0L, false, onlyPlayers, new Conditions(0, 900.0, 0.0)));
      assertEquals(Reason.PLAYERS, new TaskPause().decide(0L, false, onlyPlayers, new Conditions(2, 900.0, 0.0)));
   }

   @Test
   void itResumesOnlyAfterTheConditionHasBeenClearForTenSeconds() {
      TaskPause p = new TaskPause();
      assertEquals(Reason.PLAYERS, p.decide(0L, false, ALL, new Conditions(1, 10.0, 0.9)));
      assertEquals(Reason.PLAYERS, p.decide(1000L, false, ALL, FINE));
      assertEquals(Reason.PLAYERS, p.decide(10_999L, false, ALL, FINE));
      assertEquals(Reason.NONE, p.decide(11_000L, false, ALL, FINE));
   }

   @Test
   void theTenSecondsStartOverWhenTheConditionComesBack() {
      TaskPause p = new TaskPause();
      p.decide(0L, false, ALL, new Conditions(1, 10.0, 0.9));
      p.decide(1000L, false, ALL, FINE);
      p.decide(9000L, false, ALL, new Conditions(1, 10.0, 0.9));
      assertEquals(Reason.PLAYERS, p.decide(10_000L, false, ALL, FINE));
      assertEquals(Reason.PLAYERS, p.decide(19_999L, false, ALL, FINE));
      assertEquals(Reason.NONE, p.decide(20_000L, false, ALL, FINE));
   }

   @Test
   void aPausePutByHandWinsAndIsNotLiftedByTheRules() {
      TaskPause p = new TaskPause();
      assertEquals(Reason.MANUAL, p.decide(0L, true, ALL, FINE));
      assertEquals(Reason.MANUAL, p.decide(5000L, true, ALL, new Conditions(4, 90.0, 0.0)));
      assertEquals(Reason.NONE, p.decide(6000L, false, ALL, FINE));
   }

   @Test
   void twoReasonsAtOnceAreEachHeldUntilTheirOwnTenSecondsHavePassed() {
      TaskPause p = new TaskPause();
      assertEquals(Reason.PLAYERS, p.decide(0L, false, ALL, new Conditions(1, 80.0, 0.9)));
      assertEquals(Reason.PLAYERS, p.decide(1000L, false, ALL, new Conditions(0, 80.0, 0.9)));
      assertEquals(Reason.PLAYERS, p.decide(5000L, false, ALL, FINE));
      assertEquals(Reason.SLOW, p.decide(11_000L, false, ALL, FINE));
      assertEquals(Reason.SLOW, p.decide(14_999L, false, ALL, FINE));
      assertEquals(Reason.NONE, p.decide(15_000L, false, ALL, FINE));
   }

   @Test
   void turningTheRuleOffReleasesAtOnce() {
      TaskPause p = new TaskPause();
      assertEquals(Reason.MEMORY, p.decide(0L, false, ALL, new Conditions(0, 10.0, 0.05)));
      assertEquals(Reason.NONE, p.decide(100L, false, Rules.OFF, new Conditions(0, 10.0, 0.05)));
   }

   @Test
   void freeShareIsWhatIsLeftOfTheMaximumAndAnUnknownReadingIsNotLow() {
      assertEquals(0.75, TaskPause.freeShare(250L, 1000L), 1e-9);
      assertEquals(0.0, TaskPause.freeShare(1500L, 1000L), 1e-9);
      assertEquals(1.0, TaskPause.freeShare(0L, 1000L), 1e-9);
      assertEquals(1.0, TaskPause.freeShare(-1L, 1000L), 1e-9);
      assertEquals(1.0, TaskPause.freeShare(500L, -1L), 1e-9);
      assertEquals(1.0, TaskPause.freeShare(500L, 0L), 1e-9);
   }
}
