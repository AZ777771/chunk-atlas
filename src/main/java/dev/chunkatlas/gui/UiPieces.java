package dev.chunkatlas.gui;

import dev.chunkatlas.theme.Drawn;
import dev.chunkatlas.theme.Look;
import dev.chunkatlas.theme.Pieces;
import dev.chunkatlas.theme.Themes;
import java.util.List;
import java.util.Map;

public final class UiPieces {
   public static volatile Drawn PANEL = simple(Pieces.PANEL);
   public static volatile Drawn BAR = simple(Pieces.BAR);
   public static volatile Drawn MENU = simple(Pieces.MENU);
   public static volatile Drawn CHIP = simple(Pieces.CHIP);
   public static volatile Drawn INFO_BOX = simple(Pieces.INFO_BOX);
   public static volatile Drawn CARD = simple(Pieces.CARD);
   public static volatile Drawn SHEET = simple(Pieces.SHEET);
   public static volatile Drawn CARD_SOLID = simple(Pieces.CARD_SOLID);
   public static volatile Drawn PAGE = simple(Pieces.PAGE);
   public static volatile Drawn PANEL_BODY = simple(Pieces.PANEL_BODY);
   public static volatile Drawn PANEL_HEAD = simple(Pieces.PANEL_HEAD);
   public static volatile Drawn PANEL_FOOT = simple(Pieces.PANEL_FOOT);
   public static volatile Drawn HEAD_LINE = simple(Pieces.HEAD_LINE);
   public static volatile Drawn FOOT_LINE = simple(Pieces.FOOT_LINE);
   public static volatile Drawn ROW_LINE = simple(Pieces.ROW_LINE);
   public static volatile Drawn BEHIND_SETTINGS = simple(Pieces.VEIL);
   public static volatile Drawn BACKDROP = simple(Pieces.BACKDROP);
   public static volatile Drawn TOOLTIP = simple(Pieces.TOOLTIP);
   public static volatile Drawn BUTTON = simple(Pieces.BUTTON);
   public static volatile Drawn BUTTON_HOVER = simple(Pieces.BUTTON_HOVER);
   public static volatile Drawn BUTTON_OFF = simple(Pieces.BUTTON_OFF);
   public static volatile Drawn BUTTON_MAIN = simple(Pieces.BUTTON_MAIN);
   public static volatile Drawn BUTTON_MAIN_HOVER = simple(Pieces.BUTTON_MAIN_HOVER);
   public static volatile Drawn BUTTON_DANGER = simple(Pieces.BUTTON_DANGER);
   public static volatile Drawn BUTTON_DANGER_HOVER = simple(Pieces.BUTTON_DANGER_HOVER);
   public static volatile Drawn BUTTON_GO = simple(Pieces.BUTTON_GO);
   public static volatile Drawn BUTTON_GO_HOVER = simple(Pieces.BUTTON_GO_HOVER);
   public static volatile Drawn BUTTON_PRESSED = simple(Pieces.BUTTON_PRESSED);
   public static volatile Drawn BUTTON_MAIN_PRESSED = simple(Pieces.BUTTON_MAIN_PRESSED);
   public static volatile Drawn BUTTON_DANGER_PRESSED = simple(Pieces.BUTTON_DANGER_PRESSED);
   public static volatile Drawn BUTTON_GO_PRESSED = simple(Pieces.BUTTON_GO_PRESSED);
   public static volatile Drawn CONTROL = simple(Pieces.CONTROL);
   public static volatile Drawn CONTROL_HOVER = simple(Pieces.CONTROL_HOVER);
   public static volatile Drawn CONTROL_OFF = simple(Pieces.CONTROL_OFF);
   public static volatile Drawn CONTROL_PRESSED = simple(Pieces.CONTROL_PRESSED);
   public static volatile Drawn DROP = simple(Pieces.DROP);
   public static volatile Drawn DROP_HOVER = simple(Pieces.DROP_HOVER);
   public static volatile Drawn DROP_OFF = simple(Pieces.DROP_OFF);
   public static volatile Drawn WIDGET = simple(Pieces.WIDGET);
   public static volatile Drawn WIDGET_HOVER = simple(Pieces.WIDGET_HOVER);
   public static volatile Drawn WIDGET_OFF = simple(Pieces.WIDGET_OFF);
   public static volatile Drawn WIDGET_PRESSED = simple(Pieces.WIDGET_PRESSED);
   public static volatile Drawn CHECK = simple(Pieces.CHECK);
   public static volatile Drawn CHECK_ON = simple(Pieces.CHECK_ON);
   public static volatile Drawn CHECK_OFF = simple(Pieces.CHECK_OFF);
   public static volatile Drawn CHECK_ON_OFF = simple(Pieces.CHECK_ON_OFF);
   public static volatile Drawn ROW_CHECK = simple(Pieces.ROW_CHECK);
   public static volatile Drawn ROW_CHECK_ON = simple(Pieces.ROW_CHECK_ON);
   public static volatile Drawn ROW_CHECK_OFF = simple(Pieces.ROW_CHECK_OFF);
   public static volatile Drawn ROW_CHECK_ON_OFF = simple(Pieces.ROW_CHECK_ON_OFF);
   public static volatile Drawn SWITCH = simple(Pieces.SWITCH);
   public static volatile Drawn SEGMENT = simple(Pieces.SEGMENT);
   public static volatile Drawn SEGMENT_IDLE = simple(Pieces.SEGMENT_IDLE);
   public static volatile Drawn SEGMENT_HOVER = simple(Pieces.SEGMENT_HOVER);
   public static volatile Drawn SEGMENT_OFF = simple(Pieces.SEGMENT_OFF);
   public static volatile Drawn UNDERLINE_OFF = simple(Pieces.UNDERLINE_OFF);
   public static volatile Drawn TAB = simple(Pieces.TAB);
   public static volatile Drawn TAB_IDLE = simple(Pieces.TAB_IDLE);
   public static volatile Drawn TAB_OFF = simple(Pieces.TAB_OFF);
   public static volatile Drawn SIDE_TAB = simple(Pieces.SIDE_TAB);
   public static volatile Drawn SIDE_TAB_HOVER = simple(Pieces.SIDE_TAB_HOVER);
   public static volatile Drawn SIDE_TAB_CHOSEN = simple(Pieces.SIDE_TAB_CHOSEN);
   public static volatile Drawn SIDE_TAB_LINE = simple(Pieces.SIDE_TAB_LINE);
   public static volatile Drawn SIDE_TAB_OFF = simple(Pieces.SIDE_TAB_OFF);
   public static volatile Drawn MAP_BAR = simple(Pieces.MAP_BAR);
   public static volatile Drawn MAP_BOX = simple(Pieces.MAP_BOX);
   public static volatile Drawn MAP_CELLS = simple(Pieces.MAP_CELLS);
   public static volatile Drawn MAP_CELL_CHOSEN = simple(Pieces.MAP_CELL_CHOSEN);
   public static volatile Drawn MAP_CELL_HOVER = simple(Pieces.MAP_CELL_HOVER);
   public static volatile Drawn MAP_CELL = simple(Pieces.MAP_CELL);
   public static volatile Drawn MAP_CELL_OFF = simple(Pieces.MAP_CELL_OFF);
   public static volatile Drawn MAP_CELL_PRESSED = simple(Pieces.MAP_CELL_PRESSED);
   public static volatile Drawn MAP_TABS = simple(Pieces.MAP_TABS);
   public static volatile Drawn MAP_TAB = simple(Pieces.MAP_TAB);
   public static volatile Drawn MAP_TAB_HOVER = simple(Pieces.MAP_TAB_HOVER);
   public static volatile Drawn MAP_TAB_CHOSEN = simple(Pieces.MAP_TAB_CHOSEN);
   public static volatile Drawn MAP_TAB_OFF = simple(Pieces.MAP_TAB_OFF);
   public static volatile Drawn MAP_TAB_LINE = simple(Pieces.MAP_TAB_LINE);
   public static volatile Drawn MAP_TEXT = simple(Pieces.MAP_TEXT);
   public static volatile Drawn TILE_CHOSEN = simple(Pieces.TILE_CHOSEN);
   public static volatile Drawn TILE_HOVER = simple(Pieces.TILE_HOVER);
   public static volatile Drawn UNDERLINE = simple(Pieces.UNDERLINE);
   public static volatile Drawn ROW_HOVER = simple(Pieces.ROW_HOVER);
   public static volatile Drawn ROW = simple(Pieces.ROW);
   public static volatile Drawn ROW_ASK = simple(Pieces.ROW_ASK);
   public static volatile Drawn FIELD = simple(Pieces.FIELD);
   public static volatile Drawn EDIT_BOX = simple(Pieces.EDIT_BOX);
   public static volatile Drawn EDIT_BOX_FOCUS = simple(Pieces.EDIT_BOX_FOCUS);
   public static volatile Drawn COUNT_BOX = simple(Pieces.COUNT_BOX);
   public static volatile Drawn KEY_CAP = simple(Pieces.KEY_CAP);
   public static volatile Drawn SLIDER_TRACK = simple(Pieces.SLIDER_TRACK);
   public static volatile Drawn SLIDER_TRACK_OFF = simple(Pieces.SLIDER_TRACK_OFF);
   public static volatile Drawn SLIDER_FILL = simple(Pieces.SLIDER_FILL);
   public static volatile Drawn SLIDER_FILL_HOVER = simple(Pieces.SLIDER_FILL_HOVER);
   public static volatile Drawn SLIDER_KNOB = simple(Pieces.SLIDER_KNOB);
   public static volatile Drawn SCROLL_TRACK = simple(Pieces.SCROLL_TRACK);
   public static volatile Drawn SCROLL_KNOB = simple(Pieces.SCROLL_KNOB);
   public static volatile Drawn SCROLL_KNOB_HOVER = simple(Pieces.SCROLL_KNOB_HOVER);
   public static volatile Drawn MINIMAP_FRAME_ROUND = simple(Pieces.MINIMAP_FRAME_ROUND);
   public static volatile Drawn MINIMAP_FRAME_SQUARE = simple(Pieces.MINIMAP_FRAME_SQUARE);
   public static volatile Drawn MINIMAP_OVERLAY = simple(Pieces.MINIMAP_OVERLAY);

   private UiPieces() {
   }

   private static Look simple;

   private static Drawn simple(String name) {
      if (simple == null) {
         simple = Themes.resolve(Themes.ROOT, List.of(), Map.of(), line -> {
         });
      }

      return new Drawn(simple.piece(name), null, null);
   }
}
