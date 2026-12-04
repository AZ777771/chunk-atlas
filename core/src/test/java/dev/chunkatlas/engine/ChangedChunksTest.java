package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChangedChunksTest {
   private static final long MS = 1_000_000L;
   private long now = 5_000L * MS;
   private final ChangedChunks changed = new ChangedChunks(() -> this.now);

   private List<String> due() {
      List<String> out = new ArrayList<>();
      this.changed.due((cx, cz, block) -> out.add(cx + " " + cz + (block ? "" : " south")));
      return out;
   }

   @Test
   void aChangedChunkIsReadOnceItsLightHasFollowed() {
      this.changed.add(-3, 7);
      this.changed.add(-3, 7);
      assertEquals(List.of(), this.due());
      this.now += 250L * MS;
      assertEquals(List.of("-3 7"), this.due());
      assertEquals(List.of(), this.due());
      assertEquals(0, this.changed.size());
   }

   @Test
   void oneThatNeverRestsIsReadOnceASecondAndNothingIsMissed() {
      int reads = 0;
      long last = Long.MIN_VALUE / 2L;
      boolean open = false;
      for (int tick = 0; tick < 1200; tick++) {
         this.changed.add(1, 1);
         this.changed.add(2, 1);
         open = true;
         for (String c : this.due()) {
            if (c.equals("1 1")) {
               assertTrue(this.now - last >= 1_000L * MS, (this.now - last) / MS + " ms");
               last = this.now;
               reads++;
               this.changed.read(1, 1);
               open = false;
            }
         }

         this.now += 50L * MS;
      }

      assertTrue(reads >= 55 && reads <= 60, reads + " reads");
      this.now += 1_000L * MS;
      assertEquals(open, this.due().contains("1 1"));
   }

   @Test
   void whatWasReadAnywayIsKnown() {
      this.changed.add(4, 4);
      this.now += 250L * MS;
      this.changed.read(4, 4);
      this.now += 2_000L * MS;
      assertEquals(List.of(), this.due());
      this.changed.add(4, 4);
      this.now += 2_000L * MS;
      assertEquals(List.of("4 4"), this.due());
   }

   @Test
   void whatChangedJustBeforeAReadIsReadAgain() {
      this.changed.add(4, 4);
      this.now += 250L * MS;
      this.changed.add(4, 4);
      assertEquals(List.of("4 4"), this.due());
      this.changed.read(4, 4);
      this.now += 1_000L * MS;
      assertEquals(List.of("4 4"), this.due());
      this.changed.read(4, 4);
      this.now += 2_000L * MS;
      assertEquals(List.of(), this.due());
      this.changed.add(4, 4);
      this.changed.read(4, 4);
      this.now += 1_000L * MS;
      assertEquals(List.of("4 4"), this.due());
   }

   @Test
   void theSouthAloneIsSaidToBeSo() {
      this.changed.read(0, 0);
      assertTrue(this.changed.justRead(0, 0));
      assertFalse(this.changed.justRead(0, 1));
      this.changed.southChanged(0, 0);
      this.now += 900L * MS;
      assertEquals(List.of(), this.due());
      this.now += 100L * MS;
      assertEquals(List.of("0 0 south"), this.due());
      this.changed.southChanged(0, 0);
      this.changed.add(0, 0);
      this.now += 1_000L * MS;
      assertEquals(List.of("0 0"), this.due());
   }
}
