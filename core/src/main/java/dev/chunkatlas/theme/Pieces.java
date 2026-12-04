package dev.chunkatlas.theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Pieces {
   private static final Map<String, Map<String, Object>> DEFAULTS = new LinkedHashMap<>();
   private static final Map<String, String> FOLLOWS = new LinkedHashMap<>();

   public static final String PANEL = piece("panel", "fill", "@panel", "edge", "@panel-edge", "text", "@text", "shadow", true, "pad", 3);
   public static final String BAR = piece("bar", "fill", "@panel", "edge", "@panel-edge", "text", "@text", "shadow", true, "pad", 3);
   public static final String MENU = piece("menu", "fill", "@menu", "edge", "@menu-edge", "text", "@text", "shadow", true, "pad", 3);
   public static final String CHIP = piece("chip", "fill", "@chip", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 5);
   public static final String INFO_BOX = piece("info-box", "fill", "@panel", "edge", "@panel-edge", "text", "@text", "shadow", true, "pad", 2);
   public static final String CARD = piece("card", "fill", "@scrim", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 8);
   public static final String SHEET = piece("sheet", "fill", "@wash", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 8);
   public static final String CARD_SOLID = piece("card-solid", "fill", "#F0000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 8);
   public static final String PAGE = piece("page", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String PANEL_BODY = piece("panel-body", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String PANEL_HEAD = piece("panel-head", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String PANEL_FOOT = piece("panel-foot", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String HEAD_LINE = piece("head-line", "fill", "@rule", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String FOOT_LINE = piece("foot-line", "fill", "@rule", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String ROW_LINE = piece("row-line", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String VEIL = piece("behind-settings", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String BACKDROP = piece("backdrop", "fill", "@scrim", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String TOOLTIP = piece("tooltip", "fill", "#F0101216", "edge", "#60FFFFFF", "text", "@text", "shadow", true, "pad", 3);
   public static final String BUTTON = piece("button", "fill", "@tint", "edge", "#38FFFFFF", "text", "@text", "shadow", true, "pad", 4);
   public static final String BUTTON_HOVER = piece("button-hover", "fill", "@tint", "edge", "#FFFFFFFF", "text", "@text", "shadow", true, "pad", 4);
   public static final String BUTTON_OFF = piece("button-off", "fill", "@ghost", "edge", "@faint", "text", "@off", "shadow", false, "pad", 4);
   public static final String BUTTON_MAIN = piece("button-main", "fill", "#488FB8FF", "edge", "@accent", "text", "@text", "shadow", true, "pad", 4);
   public static final String BUTTON_MAIN_HOVER = piece("button-main-hover", "fill", "#688FB8FF", "edge", "#FFFFFFFF", "text", "@text", "shadow", true, "pad", 4);
   public static final String BUTTON_DANGER = piece("button-danger", "fill", "#4DFF6B6B", "edge", "@danger", "text", "@text", "shadow", true, "pad", 4);
   public static final String BUTTON_DANGER_HOVER = piece("button-danger-hover", "fill", "#6DFF6B6B", "edge", "#FFFFFFFF", "text", "@text", "shadow", true, "pad", 4);
   public static final String BUTTON_GO = piece("button-go", "fill", "#487EE07E", "edge", "@go", "text", "@text", "shadow", true, "pad", 4);
   public static final String BUTTON_GO_HOVER = piece("button-go-hover", "fill", "#687EE07E", "edge", "#FFFFFFFF", "text", "@text", "shadow", true, "pad", 4);
   public static final String CONTROL = piece("control", "fill", "@tint", "edge", "#38FFFFFF", "text", "@text", "shadow", true, "pad", 4);
   public static final String CONTROL_HOVER = piece("control-hover", "fill", "@hot", "edge", "@hover-edge", "text", "@text", "shadow", true, "pad", 4);
   public static final String CONTROL_OFF = piece("control-off", "fill", "@ghost", "edge", "@faint", "text", "@off", "shadow", false, "pad", 4);
   public static final String WIDGET = piece("widget", "sprite", "minecraft:widget/button", "fill", "#FF6F6F6F", "edge", "#FF000000", "text", "@text", "shadow", true, "pad", 4);
   public static final String WIDGET_HOVER = piece("widget-hover", "sprite", "minecraft:widget/button_highlighted", "fill", "#FF6F6F6F", "edge", "#FFFFFFFF", "text", "@text", "shadow", true, "pad", 4);
   public static final String WIDGET_OFF = piece("widget-off", "sprite", "minecraft:widget/button_disabled", "fill", "#FF2B2B2B", "edge", "#FF000000", "text", "#FFA0A0A0", "shadow", true, "pad", 4);
   public static final String CHECK = piece("check", "fill", "@box-ground", "edge", "@box-edge", "text", "@text", "shadow", true, "pad", 4);
   public static final String CHECK_ON = piece("check-on", "fill", "@box-ground", "edge", "@box-edge", "text", "@text", "shadow", true, "pad", 4, "mark", true);
   public static final String CHECK_OFF = piece("check-off", "fill", "@box-ground", "edge", "@box-off", "text", "@dim", "shadow", true, "pad", 4);
   public static final String CHECK_ON_OFF = piece("check-on-off", "fill", "@box-ground", "edge", "@box-off", "text", "@dim", "shadow", true, "pad", 4, "mark", true);
   public static final String ROW_CHECK = piece("row-check", "fill", "@box-ground", "edge", "@box-edge", "text", "@text", "shadow", true, "pad", 4);
   public static final String ROW_CHECK_ON = piece("row-check-on", "fill", "@box-ground", "edge", "@box-edge", "text", "@text", "shadow", true, "pad", 4, "mark", true);
   public static final String ROW_CHECK_OFF = piece("row-check-off", "fill", "@box-ground", "edge", "@box-off", "text", "@dim", "shadow", true, "pad", 4);
   public static final String ROW_CHECK_ON_OFF = piece("row-check-on-off", "fill", "@box-ground", "edge", "@box-off", "text", "@dim", "shadow", true, "pad", 4, "mark", true);
   public static final String SWITCH = piece("switch", "fill", "@panel", "edge", "@panel-edge", "text", "@text", "shadow", true, "pad", 3);
   public static final String SEGMENT = piece("segment", "fill", "@hot", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 7);
   public static final String SEGMENT_IDLE = piece("segment-idle", "fill", "#00000000", "edge", "#00000000", "text", "@soft", "shadow", true, "pad", 7);
   public static final String SEGMENT_HOVER = piece("segment-hover", "fill", "@tint", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 7);
   public static final String SEGMENT_OFF = piece("segment-off", "fill", "@row", "edge", "#00000000", "text", "@off", "shadow", false, "pad", 7);
   public static final String UNDERLINE_OFF = piece("underline-off", "fill", "#FF4E4E4E", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String TAB = piece("tab", "fill", "@accent", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String TAB_IDLE = piece("tab-idle", "fill", "#00000000", "edge", "#00000000", "text", "@soft", "shadow", true, "pad", 0);
   public static final String TAB_OFF = piece("tab-off", "fill", "#00000000", "edge", "#00000000", "text", "@off", "shadow", false, "pad", 0);
   public static final String SIDE_TAB = piece("side-tab", "fill", "#00000000", "edge", "#00000000", "text", "@soft", "shadow", true, "pad", 0);
   public static final String SIDE_TAB_HOVER = piece("side-tab-hover", "fill", "@tint", "edge", "#00000000", "text", "@soft", "shadow", true, "pad", 0);
   public static final String SIDE_TAB_CHOSEN = piece("side-tab-chosen", "fill", "@hot", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String SIDE_TAB_LINE = piece("side-tab-line", "fill", "@accent", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String SIDE_TAB_OFF = piece("side-tab-off", "fill", "#00000000", "edge", "#00000000", "text", "@off", "shadow", true, "pad", 0);
   public static final String MAP_BAR = piece("map-bar", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String MAP_BOX = piece("map-box", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String MAP_CELLS = piece("map-cells", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String MAP_CELL_CHOSEN = piece("map-cell-chosen", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String MAP_CELL = piece("map-cell", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String MAP_CELL_OFF = piece("map-cell-off", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String MAP_CELL_HOVER = piece("map-cell-hover", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String MAP_TABS = piece("map-tabs", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String MAP_TAB = piece("map-tab", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String MAP_TAB_HOVER = piece("map-tab-hover", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String MAP_TAB_CHOSEN = piece("map-tab-chosen", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String MAP_TAB_LINE = piece("map-tab-line", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String MAP_TAB_OFF = piece("map-tab-off", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String MAP_TEXT = piece("map-text", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String TILE_CHOSEN = piece("tile-chosen", "fill", "@tint", "edge", "#00000000", "text", "@accent", "shadow", true, "pad", 2);
   public static final String TILE_HOVER = piece("tile-hover", "fill", "@tint", "edge", "@hover-edge", "text", "@text", "shadow", true, "pad", 2);
   public static final String UNDERLINE = piece("underline", "fill", "@accent", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String ROW_HOVER = piece("row-hover", "fill", "@hot", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 7);
   public static final String ROW = piece("row", "fill", "@row", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 6);
   public static final String ROW_ASK = piece("row-ask", "fill", "#30FF6B6B", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 6);
   public static final String FIELD = piece("field", "fill", "@field", "edge", "@field-edge", "text", "@text", "shadow", true, "pad", 3);
   public static final String EDIT_BOX = piece("edit-box", "sprite", "minecraft:widget/text_field", "fill", "#FF000000", "edge", "#FFA0A0A0", "text", "#FFE0E0E0", "shadow", true, "pad", 4);
   public static final String EDIT_BOX_FOCUS = piece("edit-box-focus", "sprite", "minecraft:widget/text_field_highlighted", "fill", "#FF000000", "edge", "#FFFFFFFF", "text", "#FFE0E0E0", "shadow", true, "pad", 4);
   public static final String COUNT_BOX = piece("count-box", "fill", "@field", "edge", "@box-edge", "text", "@text", "shadow", true, "pad", 3);
   public static final String KEY_CAP = piece("key-cap", "fill", "@tint", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 5);
   public static final String SLIDER_TRACK = piece("slider-track", "fill", "#33FFFFFF", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String SLIDER_TRACK_OFF = piece("slider-track-off", "fill", "@faint", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String SLIDER_FILL = piece("slider-fill", "fill", "#998FB8FF", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String SLIDER_FILL_HOVER = piece("slider-fill-hover", "fill", "@accent", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String SLIDER_KNOB = piece("slider-knob", "fill", "@field", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String SCROLL_TRACK = piece("scroll-track", "fill", "@track", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String SCROLL_KNOB = piece("scroll-knob", "fill", "@knob", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String SCROLL_KNOB_HOVER = piece("scroll-knob-hover", "fill", "@hover-edge", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);
   public static final String MINIMAP_FRAME_ROUND = piece("minimap-frame-round", "fill", "@panel", "edge", "@panel-edge", "text", "@text", "shadow", true, "pad", 3);
   public static final String MINIMAP_FRAME_SQUARE = piece("minimap-frame-square", "fill", "@panel", "edge", "@panel-edge", "text", "@text", "shadow", true, "pad", 3);
   public static final String MINIMAP_OVERLAY = piece("minimap-overlay", "fill", "#00000000", "edge", "#00000000", "text", "@text", "shadow", true, "pad", 0);

   public static final String BUTTON_PRESSED = follows("button-pressed", BUTTON_HOVER);
   public static final String BUTTON_MAIN_PRESSED = follows("button-main-pressed", BUTTON_MAIN_HOVER);
   public static final String BUTTON_DANGER_PRESSED = follows("button-danger-pressed", BUTTON_DANGER_HOVER);
   public static final String BUTTON_GO_PRESSED = follows("button-go-pressed", BUTTON_GO_HOVER);
   public static final String CONTROL_PRESSED = follows("control-pressed", CONTROL_HOVER);
   public static final String WIDGET_PRESSED = follows("widget-pressed", WIDGET_HOVER);
   public static final String MAP_CELL_PRESSED = follows("map-cell-pressed", MAP_CELL_HOVER);
   public static final String DROP = follows("drop", CONTROL);
   public static final String DROP_HOVER = follows("drop-hover", CONTROL_HOVER);
   public static final String DROP_OFF = follows("drop-off", CONTROL_OFF);

   private Pieces() {
   }

   private static String follows(String name, String other) {
      DEFAULTS.put(name, DEFAULTS.get(other));
      FOLLOWS.put(name, other);
      return name;
   }

   public static String followed(String name) {
      return FOLLOWS.get(name);
   }

   private static String piece(String name, Object... fields) {
      Map<String, Object> spec = new LinkedHashMap<>();
      for (int i = 0; i < fields.length; i += 2) {
         spec.put((String)fields[i], fields[i + 1]);
      }

      DEFAULTS.put(name, Collections.unmodifiableMap(spec));
      return name;
   }

   public static List<String> names() {
      return Collections.unmodifiableList(new ArrayList<>(DEFAULTS.keySet()));
   }

   public static Map<String, Object> normal(String name) {
      return DEFAULTS.get(name);
   }
}
