package dev.chunkatlas.gui;

import dev.chunkatlas.MapStyles;

enum PictureView {
   FLAT("chunkatlas.settings.view.flat"),
   LEANING("chunkatlas.settings.view.leaning");

   final String label;

   PictureView(String label) {
      this.label = label;
   }

   boolean usable() {
      return this != LEANING || MapStyles.canLean();
   }
}
