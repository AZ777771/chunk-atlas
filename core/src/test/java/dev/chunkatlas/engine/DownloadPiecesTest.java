package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DownloadPiecesTest {
   @Test
   void piecesStartAtZeroAndFinishAtTheTotal() {
      DownloadPieces pieces = new DownloadPieces();
      assertTrue(pieces.take(0, 5, 3));
      assertTrue(pieces.take(1, 5, 2));
      assertFalse(pieces.take(2, 5, 1));
   }

   @Test
   void sequenceAndTotalMustStayConsistent() {
      assertFalse(new DownloadPieces().take(1, 5, 1));
      assertFalse(new DownloadPieces().take(-1, 5, 1));
      DownloadPieces pieces = new DownloadPieces();
      assertTrue(pieces.take(0, 5, 1));
      assertFalse(pieces.take(0, 5, 1));
      assertFalse(pieces.take(2, 5, 1));
      assertFalse(pieces.take(1, 6, 1));
      assertFalse(pieces.take(1, 4, 1));
      assertTrue(pieces.take(1, 5, 4));
   }

   @Test
   void totalsAndLengthsAreBoundedBeforeKeepingBytes() {
      assertFalse(new DownloadPieces().take(0, 0, 0));
      assertFalse(new DownloadPieces().take(0, -1, 0));
      assertFalse(new DownloadPieces().take(0, DownloadPieces.MAX_BYTES + 1, 1));
      assertFalse(new DownloadPieces().take(0, Integer.MAX_VALUE, 1));
      assertFalse(new DownloadPieces().take(0, 5, 6));
      DownloadPieces pieces = new DownloadPieces();
      assertTrue(pieces.take(0, DownloadPieces.MAX_BYTES, DownloadPieces.MAX_BYTES - 1));
      assertFalse(pieces.take(1, DownloadPieces.MAX_BYTES, Integer.MAX_VALUE));
      assertTrue(pieces.take(1, DownloadPieces.MAX_BYTES, 1));
   }
}
