package dev.chunkatlas.engine;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EditFieldsFlagTest {
   private static ChunkEdits.Manifest manifest(boolean fields) {
      ChunkEdits.Manifest m = new ChunkEdits.Manifest();
      m.id = "20261127-120000-abcd";
      m.world = "w";
      m.kind = "COPY";
      m.state = "APPLIED";
      m.fields = fields;
      return m;
   }

   @Test
   void aChangeFieldsEditStaysOneWhenSavedAndRead() {
      assertTrue(ChunkEdits.parse(ChunkEdits.format(manifest(true))).fields);
      assertFalse(ChunkEdits.parse(ChunkEdits.format(manifest(false))).fields);
   }

   @Test
   void anEditSavedBeforeTheFlagWasKeptIsNotOne() {
      String old = ChunkEdits.format(manifest(false)).replace("fields=0\n", "").replace("fields=1\n", "");
      assertFalse(ChunkEdits.parse(old).fields);
      assertFalse(ChunkEdits.parse(old).fieldsKnown);
      assertTrue(ChunkEdits.parse(ChunkEdits.format(manifest(false))).fieldsKnown);
   }
}
