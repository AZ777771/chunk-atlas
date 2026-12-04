package dev.chunkatlas.engine;

public final class ChunkScan {
   private ChunkScan() {
   }

   public static boolean asked(boolean readable, boolean present, boolean complete, boolean finishPartial, boolean load) {
      if (!readable) {
         return false;
      }

      return load || !present || finishPartial && !complete;
   }
}
