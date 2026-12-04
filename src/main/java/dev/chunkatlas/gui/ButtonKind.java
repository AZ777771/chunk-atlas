package dev.chunkatlas.gui;

import dev.chunkatlas.theme.Drawn;

public enum ButtonKind {
   NORMAL,
   MAIN,
   DANGER,
   GO;

   Drawn box(boolean usable, boolean hover) {
      if (!usable) {
         return UiPieces.BUTTON_OFF;
      }

      if (hover && Glass.held) {
         return switch (this) {
            case NORMAL -> UiPieces.BUTTON_PRESSED;
            case MAIN -> UiPieces.BUTTON_MAIN_PRESSED;
            case DANGER -> UiPieces.BUTTON_DANGER_PRESSED;
            case GO -> UiPieces.BUTTON_GO_PRESSED;
         };
      }

      return switch (this) {
         case NORMAL -> hover ? UiPieces.BUTTON_HOVER : UiPieces.BUTTON;
         case MAIN -> hover ? UiPieces.BUTTON_MAIN_HOVER : UiPieces.BUTTON_MAIN;
         case DANGER -> hover ? UiPieces.BUTTON_DANGER_HOVER : UiPieces.BUTTON_DANGER;
         case GO -> hover ? UiPieces.BUTTON_GO_HOVER : UiPieces.BUTTON_GO;
      };
   }
}
