package dev.chunkatlas.theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Keys {
   public static final class Key {
      public final String name;
      public final String fields;
      public final boolean colour;
      public final int normal;
      public final int least;
      public final int most;
      public final int at;

      private Key(String name, String fields, boolean colour, int normal, int least, int most) {
         this.name = name;
         this.fields = fields;
         this.colour = colour;
         this.normal = normal;
         this.least = least;
         this.most = most;
         this.at = ALL.size();
         ALL.add(this);
         BY_NAME.put(name, this);
      }

      public int limit(int value) {
         return this.colour ? value : Math.max(this.least, Math.min(this.most, value));
      }
   }

   private static final List<Key> ALL = new ArrayList<>();
   private static final Map<String, Key> BY_NAME = new HashMap<>();

   public static final Key PANEL = colour("panel", "Glass.PANEL", 0x99000000);
   public static final Key PANEL_EDGE = colour("panel-edge", "Glass.EDGE", 0x66000000);
   public static final Key CHIP = colour("chip", "Glass.CHIP", 0x8C000000);
   public static final Key MENU = colour("menu", "Glass.MENU", 0xD1000000);
   public static final Key MENU_EDGE = colour("menu-edge", "Glass.MENU_EDGE", 0x80000000);
   public static final Key TINT = colour("tint", "Glass.TINT", 0x24FFFFFF);
   public static final Key HOT = colour("hot", "Glass.HOT", 0x29FFFFFF);
   public static final Key RULE = colour("rule", "Glass.RULE", 0x2EFFFFFF);
   public static final Key ACCENT = colour("accent", "Glass.ACCENT,Ui.LIGHT_BLUE", 0xFF8FB8FF);
   public static final Key DESELECT = colour("deselect", "Glass.DESELECT,Ui.RED", 0xFFFF6B6B);
   public static final Key WARNING = colour("warning", "Glass.WARNING,Ui.YELLOW", 0xFFFFD84A);
   public static final Key DANGER = colour("danger", "Glass.DANGER", 0xFFFF7A7A);
   public static final Key DANGER_HOT = colour("danger-hot", "Glass.DANGER_HOT", 0xFFFF9A9A);
   public static final Key GO = colour("go", "Glass.GO", 0xFF7EE07E);
   public static final Key TEXT = colour("text", "Ui.WHITE", 0xFFFFFFFF);
   public static final Key LABEL = colour("label", "Glass.LABEL,Ui.GREY", 0xFFA8A8A8);
   public static final Key NOTE = colour("note", "Glass.NOTE", 0xFF8A8A8A);
   public static final Key SOFT = colour("soft", "Glass.SOFT", 0xFFB8B8B8);
   public static final Key OFF = colour("off", "Glass.OFF", 0xFF858585);
   public static final Key QUIET = colour("quiet", "Glass.QUIET", 0xFFB0B0B0);
   public static final Key DIM = colour("dim", "Ui.DIM", 0xFF707070);
   public static final Key GREEN = colour("green", "Ui.GREEN", 0xFF4CC38A);
   public static final Key ICON_REST = colour("icon", "Glass.ICON_REST", 0xFFE2E2E2);
   public static final Key ICON_OFF = colour("icon-off", "Glass.ICON_OFF", 0x66FFFFFF);
   public static final Key SHADOW = colour("shadow", "Glass.SHADOW", 0x73000000);
   public static final Key SCRIM = colour("scrim", "Glass.SCRIM", 0x66000000);
   public static final Key WASH = colour("wash", "Glass.WASH", 0x40000000);
   public static final Key DIMMER = colour("dimmer", "Glass.DIMMER", 0xB8000000);
   public static final Key BAND = colour("band", "Glass.BAND", 0xD0000000);
   public static final Key ITEM_OFF = colour("item-off", "Glass.ITEM_OFF", 0x99000000);
   public static final Key ITEM_REST = colour("item-rest", "Glass.ITEM_REST", 0x1E000000);
   public static final Key ITEM_VEIL = colour("item-veil", "Glass.ITEM_VEIL", 0x90000000);
   public static final Key OUTLINE = colour("outline", "Glass.OUTLINE", 0x66FFFFFF);
   public static final Key EDGE_SOFT = colour("edge-soft", "Glass.EDGE_SOFT", 0xB0FFFFFF);
   public static final Key LIFT = colour("lift", "Glass.LIFT", 0x40FFFFFF);
   public static final Key FADE = colour("fade", "Glass.FADE", 0xC0000000);
   public static final Key TAG = colour("tag", "Glass.TAG", 0x99000000);
   public static final Key TAG_WORLD = colour("tag-world", "Glass.TAG_WORLD", 0x90000000);
   public static final Key WORLD_BORDER = colour("world-border", "Glass.WORLD_BORDER", 0xFF20A0FF);
   public static final Key HOVER_EDGE = colour("hover-edge", "Glass.HOVER_EDGE", 0xC0FFFFFF);
   public static final Key FAINT = colour("faint", "Glass.FAINT", 0x1AFFFFFF);
   public static final Key GHOST = colour("ghost", "Glass.GHOST", 0x10FFFFFF);
   public static final Key ROW = colour("row", "Glass.ROW", 0x14FFFFFF);
   public static final Key LINE = colour("line", "Glass.LINE", 0x30FFFFFF);
   public static final Key SPLIT = colour("split", "Glass.SPLIT", 0xFF262A30);
   public static final Key TRACK = colour("track", "Glass.TRACK", 0x20FFFFFF);
   public static final Key KNOB = colour("knob", "Glass.KNOB", 0x80FFFFFF);
   public static final Key BOX_EDGE = colour("box-edge", "Glass.BOX_EDGE", 0xFFA0A0A0);
   public static final Key BOX_OFF = colour("box-off", "Glass.BOX_OFF", 0xFF555555);
   public static final Key BOX_GROUND = colour("box-ground", "Glass.BOX_GROUND", 0xFF1E1E1E);
   public static final Key FIELD = colour("field", "Glass.FIELD", 0xFF000000);
   public static final Key FIELD_EDGE = colour("field-edge", "Glass.FIELD_EDGE", 0xFF6A6A6A);
   public static final Key ROW_LIT = colour("row-lit", "Glass.ROW_LIT", 0x12FFFFFF);
   public static final Key DANGER_LIT = colour("danger-lit", "Glass.DANGER_LIT", 0xFFFFB0B0);
   public static final Key ARROW = colour("arrow", "Glass.ARROW", 0xFFB8B8B8);
   public static final Key KEY_EDGE = colour("key-edge", "Glass.KEY_EDGE", 0x50FFFFFF);
   public static final Key KEY_LIP = colour("key-lip", "Glass.KEY_LIP", 0x40000000);
   public static final Key VEIL = colour("veil", "Glass.VEIL", 0x55000000);
   public static final Key COVER = colour("cover", "Glass.COVER", 0xAA000000);
   public static final Key SWATCH_OFF = colour("swatch-off", "Glass.SWATCH_OFF", 0x80000000);
   public static final Key GOLD = colour("gold", "Ui.GOLD", 0xFFF2C14E);
   public static final Key ICON_OUTLINE = colour("icon-outline", "Glass.ICON_OUTLINE", 0x00000000);
   public static final Key ICON_SHADOW = colour("icon-shadow", "Glass.ICON_SHADOW", 0x73000000);
   public static final Key TEXT_OUTLINE = colour("text-outline", "Glass.TEXT_OUTLINE", 0x00000000);
   public static final Key MAP_RULE = colour("map-rule", "Glass.MAP_RULE", 0x00000000);
   public static final Key SCALE = colour("scale-bar", "Glass.SCALE", 0xFFFFFFFF);
   public static final Key SCALE_EDGE = colour("scale-bar-edge", "Glass.SCALE_EDGE", 0x80000000);
   public static final Key DEPTH_LINE = colour("height-line", "Glass.DEPTH_LINE", 0xB3FFFFFF);
   public static final Key DEPTH_EDGE = colour("height-edge", "Glass.DEPTH_EDGE", 0x66000000);
   public static final Key DEPTH_SEA = colour("height-sea", "Glass.DEPTH_SEA", 0x99FFFFFF);
   public static final Key DEPTH_KNOB = colour("height-knob", "Glass.DEPTH_KNOB", 0xFF8FB8FF);
   public static final Key DEPTH_KNOB_EDGE = colour("height-knob-edge", "Glass.DEPTH_KNOB_EDGE", 0xFF000000);
   public static final Key TAG_TEXT = colour("tag-text", "Glass.TAG_TEXT", 0xFFFFFFFF);
   public static final Key MINIMAP_BLANK = colour("minimap-blank", "MinimapHud.PAPER", 0xFF14161B);
   public static final Key MINIMAP_CAVE_BLANK = colour("minimap-cave-blank", "MinimapHud.CAVE_BLANK", 0xFF101010);
   public static final Key MINIMAP_CENTRE = colour("minimap-centre", "MinimapHud.CENTRE_LINE", 0x70FFFFFF);
   public static final Key COMPASS_NORTH = colour("compass-north", "MinimapHud.COMPASS_NORTH", 0xFFFFFFFF);
   public static final Key COMPASS = colour("compass", "MinimapHud.COMPASS", 0xFFC8C8C8);
   public static final Key COMPASS_BAR = colour("compass-bar", "MinimapHud.BAR", 0x8C000000);
   public static final Key COMPASS_MARK = colour("compass-mark", "MinimapHud.BAR_MARK", 0xFF8D8F94);
   public static final Key COMPASS_BETWEEN = colour("compass-between", "MinimapHud.BAR_BETWEEN", 0xFFB9BCC2);
   public static final Key TILE = number("tile", "Glass.TILE", 20, 16, 32);
   public static final Key ICON = number("icon-size", "Glass.ICON", 16, 8, 32);
   public static final Key CHIP_H = number("chip-height", "Glass.CHIP_H", 12, 8, 24);
   public static final Key INSET = number("inset", "Glass.INSET", 3, 0, 12);
   public static final Key GAP = number("gap", "Glass.GAP", 1, 0, 8);
   public static final Key MARGIN = number("margin", "Glass.MARGIN", 4, 0, 16);
   public static final Key TEXT_SHADOW = number("text-shadow", "Gfx.SHADOW", 1, 0, 1);
   public static final Key MAP_ICON = number("map-icon-size", "Glass.MAP_ICON_WANTED", 16, 16, 32);
   public static final Key MAP_ROOM = number("map-icon-room", "Glass.MAP_ROOM", 4, 0, 16);
   public static final Key MAP_GAP = number("map-icon-gap", "Glass.MAP_GAP", 1, 0, 8);
   public static final Key MAP_PAD = number("map-bar-pad", "Glass.MAP_PAD", 0, 0, 12);
   public static final Key MAP_WORDS_PAD = number("map-box-pad", "Glass.MAP_WORDS_PAD", 0, 0, 12);
   public static final Key MAP_TAB_PAD = number("map-tab-pad", "Glass.MAP_TAB_PAD", 0, 0, 24);
   public static final Key MAP_TAB_GAP = number("map-tab-gap", "Glass.MAP_TAB_GAP", 0, 0, 8);
   public static final Key MAP_TABS_PAD = number("map-tabs-pad", "Glass.MAP_TABS_PAD", 0, 0, 12);
   public static final Key MAP_TAB_H = number("map-tab-height", "Glass.MAP_TAB_H", 14, 10, 32);
   public static final Key SIDE_TAB_GAP = number("side-tab-gap", "Glass.SIDE_TAB_GAP", 0, 0, 4);
   public static final Key SCROLL_W = number("scroll-width", "Glass.SCROLL_W", 2, 2, 6);
   public static final Key SLIDER_H = number("slider-height", "Glass.SLIDER_H", 2, 1, 22);
   public static final Key KNOB_W = number("slider-knob-width", "Glass.KNOB_W", 0, 0, 20);
   public static final Key KNOB_H = number("slider-knob-height", "Glass.KNOB_H", 10, 4, 22);
   public static final Key ROW_CHECK_W = number("row-check-width", "Glass.ROW_CHECK_W", 8, 8, 120);
   public static final Key ROW_CHECK_H = number("row-check-height", "Glass.ROW_CHECK_H", 8, 8, 22);
   public static final Key SEGMENT_H = number("segment-height", "Glass.SEGMENT_H", 16, 14, 24);
   public static final Key ROW_H = number("menu-row-height", "Glass.ROW_H", 14, 12, 24);
   public static final Key HEADING_H = number("menu-heading-height", "Glass.HEADING_H", 12, 10, 24);
   public static final Key RULE_H = number("menu-rule-height", "Glass.RULE_H", 5, 3, 12);
   public static final Key BUTTON_H = number("button-height", "Glass.BUTTON_H", 20, 16, 22);
   public static final Key ROW_BUTTON_H = number("row-button-height", "Glass.ROW_BUTTON_H", 18, 14, 18);
   public static final Key CONTROL_H = number("control-height", "Glass.CONTROL_H", 16, 14, 18);
   public static final Key SMALL_BUTTON_H = number("small-button-height", "Glass.SMALL_BUTTON_H", 14, 12, 16);
   public static final Key STEP_BUTTON = number("step-button-size", "Glass.STEP_BUTTON", 15, 12, 16);
   public static final Key TINY_BUTTON = number("tiny-button-size", "Glass.TINY_BUTTON", 12, 10, 14);
   public static final Key HEADER = number("header-height", "Ui.HEADER", 26, 20, 40);
   public static final Key FOOTER = number("footer-height", "Ui.FOOTER", 28, 24, 40);
   public static final Key PILL_H = number("plain-button-height", "Ui.PILL_H", 20, 16, 24);
   public static final Key INFO = number("info-height", "Ui.INFO", 14, 10, 24);
   public static final Key PANEL_EDGE_W = number("panel-edge-width", "Glass.PANEL_EDGE_W", 1, 0, 8);
   public static final Key LINE_H = number("panel-line-height", "Glass.LINE_H", 1, 1, 4);
   public static final Key TITLE_CENTRED = number("title-centred", "Glass.TITLE_CENTRED", 0, 0, 1);
   public static final Key TITLE_CROSS = number("title-cross", "Glass.TITLE_CROSS", 0, 0, 1);
   public static final Key SETTING_ROW = number("setting-row-height", "Glass.SETTING_ROW", 0, 0, 28);
   public static final Key SETTING_W = number("setting-control-width", "Glass.SETTING_W", 0, 0, 120);
   public static final Key SETTING_H = number("setting-control-height", "Glass.SETTING_H", 0, 0, 22);
   public static final Key DROP_ARROW = number("drop-arrow", "Glass.DROP_ARROW", 1, 0, 1);
   public static final Key SLIDER_VALUE = number("slider-value-inside", "Glass.SLIDER_VALUE", 0, 0, 1);
   public static final Key CHECK_WORDS = number("row-check-words", "Glass.CHECK_WORDS", 0, 0, 1);
   public static final Key TAB_LINE_W = number("map-tab-line-width", "Glass.TAB_LINE_W", 0, 0, 40);
   public static final Key TAB_LINE_UP = number("map-tab-line-up", "Glass.TAB_LINE_UP", 4, 1, 12);
   public static final Key MINIMAP_FRAME = number("minimap-frame-width", "MinimapHud.FRAME", 2, 0, 8);
   public static final Key MINIMAP_FADE_SQUARE = number("minimap-fade-square", "MinimapHud.FADE_SQUARE", 0, 0, 24);
   public static final Key MINIMAP_FADE_SQUARE_STEPS = number("minimap-fade-square-steps", "MinimapHud.FADE_SQUARE_STEPS", 5, 1, 24);
   public static final Key MINIMAP_FADE_ROUND = number("minimap-fade-round", "MinimapHud.FADE_ROUND", 0, 0, 24);
   public static final Key MINIMAP_FADE_ROUND_STEPS = number("minimap-fade-round-steps", "MinimapHud.FADE_ROUND_STEPS", 6, 1, 24);
   public static final Key MINIMAP_BLOCK_DARK = number("minimap-block-dark", "MinimapHud.BLOCK_DARK", 25, 0, 90);
   public static final Key ICONS_TINTED = number("icons-tinted", "Glass.ICONS_TINTED", 1, 0, 1);

   private Keys() {
   }

   private static Key colour(String name, String fields, int normal) {
      return new Key(name, fields, true, normal, 0, 0);
   }

   private static Key number(String name, String fields, int normal, int least, int most) {
      return new Key(name, fields, false, normal, least, most);
   }

   public static List<Key> all() {
      return Collections.unmodifiableList(ALL);
   }

   public static Key named(String name) {
      return BY_NAME.get(name);
   }

   public static int count() {
      return ALL.size();
   }
}
