package dev.chunkatlas.engine;

public final class Unexplored {
   public static final int SHOWN = 0;
   public static final int GREYED = 1;
   public static final int HIDDEN = 2;

   private Unexplored() {
   }

   public static boolean hidden(int mode, boolean editing, boolean saved, boolean explored) {
      return mode == HIDDEN && !editing && saved && !explored;
   }

   public static boolean dimmed(int mode, boolean editing, boolean saved, boolean explored) {
      return mode == GREYED && !editing && saved && !explored;
   }

   public static boolean hidden(int mode, boolean editing, long[] saved, long[] explored, int chunkX, int chunkZ) {
      int i = ChunkSelection.index(chunkX, chunkZ);
      return hidden(mode, editing, bit(saved, i), bit(explored, i));
   }

   public static boolean dimmed(int mode, boolean editing, long[] saved, long[] explored, int chunkX, int chunkZ) {
      int i = ChunkSelection.index(chunkX, chunkZ);
      return dimmed(mode, editing, bit(saved, i), bit(explored, i));
   }

   public static long[] hiddenBits(int mode, boolean editing, long[] saved, long[] explored) {
      return mode == HIDDEN ? unexplored(editing, saved, explored) : null;
   }

   public static long[] dimmedBits(int mode, boolean editing, long[] saved, long[] explored) {
      return mode == GREYED ? unexplored(editing, saved, explored) : null;
   }

   private static long[] unexplored(boolean editing, long[] saved, long[] explored) {
      if (editing || saved == null) {
         return null;
      }

      long[] out = new long[ChunkSelection.WORDS];
      long any = 0L;
      for (int w = 0; w < out.length; w++) {
         out[w] = saved[w] & (explored == null ? -1L : ~explored[w]);
         any |= out[w];
      }

      return any == 0L ? null : out;
   }

   private static boolean bit(long[] bits, int i) {
      return bits != null && (bits[i >> 6] & 1L << (i & 63)) != 0L;
   }
}
