package dev.chunkatlas.gui;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.chunkatlas.engine.Profiles;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProfileMenuTest {
   @Test
   void theProfileMenuWithAllSavedProfilesFitsA427By240Screen() {
      List<Ui.Item> items = new ArrayList<>();
      items.add(Ui.Item.radio("Vanilla", false, () -> {
      }));
      items.add(Ui.Item.radio("Full", false, () -> {
      }));
      items.add(new Ui.Item("Save as…", null, () -> {
      }));
      for (int i = 0; i < Profiles.SAVED_MAX; i++) {
         items.add(Ui.Item.radio("P" + i, false, () -> {
         }));
      }

      items.add(new Ui.Item("Delete…", null, () -> {
      }));
      assertTrue(items.size() == 16);
      assertTrue(Glass.menuHeight(items) <= 240, "height " + Glass.menuHeight(items));
   }
}
