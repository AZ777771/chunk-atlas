package dev.chunkatlas.engine;

public final class DownloadPieces {
   public static final int MAX_BYTES = (1024 + 2) << 20;
   private int next;
   private int total;
   private int received;

   public boolean take(int seq, int bytes, int length) {
      if (seq != this.next || bytes < 1 || bytes > MAX_BYTES || this.next > 0 && bytes != this.total
         || length < 0 || length > bytes - this.received) {
         return false;
      }

      this.next++;
      this.total = bytes;
      this.received += length;
      return true;
   }
}
