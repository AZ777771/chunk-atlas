package dev.chunkatlas.gui;

import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.theme.Drawn;
import dev.chunkatlas.theme.Icon;
import dev.chunkatlas.theme.Keys;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

public final class Glass {
   public static int PANEL = Keys.PANEL.normal;
   public static int EDGE = Keys.PANEL_EDGE.normal;
   public static int CHIP = Keys.CHIP.normal;
   public static int MENU = Keys.MENU.normal;
   public static int MENU_EDGE = Keys.MENU_EDGE.normal;
   public static int TINT = Keys.TINT.normal;
   public static int HOT = Keys.HOT.normal;
   public static int RULE = Keys.RULE.normal;
   public static int ACCENT = Keys.ACCENT.normal;
   public static int DESELECT = Keys.DESELECT.normal;
   public static int WARNING = Keys.WARNING.normal;
   public static int DANGER = Keys.DANGER.normal;
   public static int DANGER_HOT = Keys.DANGER_HOT.normal;
   public static int GO = Keys.GO.normal;
   public static int LABEL = Keys.LABEL.normal;
   public static int NOTE = Keys.NOTE.normal;
   public static int SOFT = Keys.SOFT.normal;
   public static int OFF = Keys.OFF.normal;
   public static int QUIET = Keys.QUIET.normal;
   public static int ICON_REST = Keys.ICON_REST.normal;
   public static int ICON_OFF = Keys.ICON_OFF.normal;
   public static int SHADOW = Keys.SHADOW.normal;
   public static int SCRIM = Keys.SCRIM.normal;
   public static int WASH = Keys.WASH.normal;
   public static int DIMMER = Keys.DIMMER.normal;
   public static int BAND = Keys.BAND.normal;
   public static int ITEM_OFF = Keys.ITEM_OFF.normal;
   public static int ITEM_REST = Keys.ITEM_REST.normal;
   public static int ITEM_VEIL = Keys.ITEM_VEIL.normal;
   public static int OUTLINE = Keys.OUTLINE.normal;
   public static int EDGE_SOFT = Keys.EDGE_SOFT.normal;
   public static int LIFT = Keys.LIFT.normal;
   public static int FADE = Keys.FADE.normal;
   public static int TAG = Keys.TAG.normal;
   public static int TAG_WORLD = Keys.TAG_WORLD.normal;
   public static int WORLD_BORDER = Keys.WORLD_BORDER.normal;
   public static int HOVER_EDGE = Keys.HOVER_EDGE.normal;
   public static int FAINT = Keys.FAINT.normal;
   public static int GHOST = Keys.GHOST.normal;
   public static int ROW = Keys.ROW.normal;
   public static int LINE = Keys.LINE.normal;
   public static int SPLIT = Keys.SPLIT.normal;
   public static int TRACK = Keys.TRACK.normal;
   public static int KNOB = Keys.KNOB.normal;
   public static int BOX_EDGE = Keys.BOX_EDGE.normal;
   public static int BOX_OFF = Keys.BOX_OFF.normal;
   public static int BOX_GROUND = Keys.BOX_GROUND.normal;
   public static int FIELD = Keys.FIELD.normal;
   public static int FIELD_EDGE = Keys.FIELD_EDGE.normal;
   public static int ROW_LIT = Keys.ROW_LIT.normal;
   public static int DANGER_LIT = Keys.DANGER_LIT.normal;
   public static int ARROW = Keys.ARROW.normal;
   public static int KEY_EDGE = Keys.KEY_EDGE.normal;
   public static int KEY_LIP = Keys.KEY_LIP.normal;
   public static int VEIL = Keys.VEIL.normal;
   public static int COVER = Keys.COVER.normal;
   public static int SWATCH_OFF = Keys.SWATCH_OFF.normal;
   public static int ICON_SHADOW = Keys.ICON_SHADOW.normal;
   public static int MAP_RULE = Keys.MAP_RULE.normal;
   public static int SCALE = Keys.SCALE.normal;
   public static int SCALE_EDGE = Keys.SCALE_EDGE.normal;
   public static int DEPTH_LINE = Keys.DEPTH_LINE.normal;
   public static int DEPTH_EDGE = Keys.DEPTH_EDGE.normal;
   public static int DEPTH_SEA = Keys.DEPTH_SEA.normal;
   public static int DEPTH_KNOB = Keys.DEPTH_KNOB.normal;
   public static int DEPTH_KNOB_EDGE = Keys.DEPTH_KNOB_EDGE.normal;
   public static int TAG_TEXT = Keys.TAG_TEXT.normal;
   public static int TILE = Keys.TILE.normal;
   public static int ICON = Keys.ICON.normal;
   public static int CHIP_H = Keys.CHIP_H.normal;
   public static int INSET = Keys.INSET.normal;
   public static int GAP = Keys.GAP.normal;
   public static int MARGIN = Keys.MARGIN.normal;
   public static int MAP_ROOM = Keys.MAP_ROOM.normal;
   public static int MAP_GAP = Keys.MAP_GAP.normal;
   public static int MAP_PAD = Keys.MAP_PAD.normal;
   public static int MAP_WORDS_PAD = Keys.MAP_WORDS_PAD.normal;
   public static int MAP_TAB_PAD = Keys.MAP_TAB_PAD.normal;
   public static int MAP_TAB_GAP = Keys.MAP_TAB_GAP.normal;
   public static int MAP_TABS_PAD = Keys.MAP_TABS_PAD.normal;
   public static int MAP_TAB_H = Keys.MAP_TAB_H.normal;
   public static int SIDE_TAB_GAP = Keys.SIDE_TAB_GAP.normal;
   public static int SCROLL_W = Keys.SCROLL_W.normal;
   public static int SLIDER_H = Keys.SLIDER_H.normal;
   public static int KNOB_W = Keys.KNOB_W.normal;
   public static int KNOB_H = Keys.KNOB_H.normal;
   public static int ROW_CHECK_W = Keys.ROW_CHECK_W.normal;
   public static int ROW_CHECK_H = Keys.ROW_CHECK_H.normal;
   public static int SEGMENT_H = Keys.SEGMENT_H.normal;
   public static int ROW_H = Keys.ROW_H.normal;
   public static int HEADING_H = Keys.HEADING_H.normal;
   public static int RULE_H = Keys.RULE_H.normal;
   public static int BUTTON_H = Keys.BUTTON_H.normal;
   public static int ROW_BUTTON_H = Keys.ROW_BUTTON_H.normal;
   public static int CONTROL_H = Keys.CONTROL_H.normal;
   public static int SMALL_BUTTON_H = Keys.SMALL_BUTTON_H.normal;
   public static int STEP_BUTTON = Keys.STEP_BUTTON.normal;
   public static int TINY_BUTTON = Keys.TINY_BUTTON.normal;
   public static int PANEL_EDGE_W = Keys.PANEL_EDGE_W.normal;
   public static int LINE_H = Keys.LINE_H.normal;
   public static int TITLE_CENTRED = Keys.TITLE_CENTRED.normal;
   public static int TITLE_CROSS = Keys.TITLE_CROSS.normal;
   public static int SETTING_ROW = Keys.SETTING_ROW.normal;
   public static int SETTING_W = Keys.SETTING_W.normal;
   public static int SETTING_H = Keys.SETTING_H.normal;
   public static int DROP_ARROW = Keys.DROP_ARROW.normal;
   public static int SLIDER_VALUE = Keys.SLIDER_VALUE.normal;
   public static int CHECK_WORDS = Keys.CHECK_WORDS.normal;
   public static int TAB_LINE_W = Keys.TAB_LINE_W.normal;
   public static int TAB_LINE_UP = Keys.TAB_LINE_UP.normal;
   public static int ICON_OUTLINE = Keys.ICON_OUTLINE.normal;
   public static int TEXT_OUTLINE = Keys.TEXT_OUTLINE.normal;
   public static boolean held;
   public static int MAP_ICON_WANTED = Keys.MAP_ICON.normal;
   static final int FADED = 0x80 << 24 | 0xFFFFFF;
   private static int tabH = Keys.MAP_TAB_H.normal;
   private static int tabPad = Keys.MAP_TAB_PAD.normal;
   private static int mapIcon = Keys.MAP_ICON.normal;
   public static int ICONS_TINTED = Keys.ICONS_TINTED.normal;
   private static final String ICONS_NORMAL = "chunkatlas:icon/white/";
   private static volatile Map<String, Icon> ICON_SET = Map.of();

   private Glass() {
   }

   public static void icon(Gfx g, String name, int x, int y, int size, int argb) {
      Icon icon = ICON_SET.get(name);
      if (icon != null) {
         icon.draw(g, x, y, size, argb);
      } else {
         g.sprite(ICONS_NORMAL + name, x, y, size, size, argb);
      }
   }

   public static void useIcons(Map<String, Icon> icons) {
      ICON_SET = icons;
   }

   public static int tint(int colour) {
      return ICONS_TINTED != 0 ? colour : colour | 0x00FFFFFF;
   }

   public static List<Component> tip(String label, String key) {
      Component line = Component.literal(label);
      if (key != null && !key.isEmpty()) {
         line = line.copy().append(Component.literal("  " + key).withStyle(ChatFormatting.GRAY));
      }

      return List.of(line);
   }

   public static List<Component> tip2(String first, String second) {
      return List.of(Component.literal(first), Component.literal(second).withStyle(ChatFormatting.GRAY));
   }

   public static void panel(Gfx g, int x, int y, int w, int h) {
      UiPieces.PANEL.draw(g, x, y, w, h);
   }

   public static void card(Gfx g, int x, int y, int w, int h) {
      card(g, x, y, w, h, UiPieces.CARD);
   }

   static void card(Gfx g, int x, int y, int w, int h, Drawn on) {
      if (!on.picture()) {
         panel(g, x, y, w, h);
      }

      on.draw(g, x, y, w, h);
   }

   static Drawn control(Gfx g, int x, int y, int w, int h, boolean usable, boolean hover) {
      Drawn piece = !usable ? UiPieces.CONTROL_OFF : !hover ? UiPieces.CONTROL : held ? UiPieces.CONTROL_PRESSED : UiPieces.CONTROL_HOVER;
      piece.draw(g, x, y, w, h);
      return piece;
   }

   static Drawn drop(Gfx g, int x, int y, int w, int h, boolean usable, boolean hover) {
      Drawn piece = !usable ? UiPieces.DROP_OFF : hover ? UiPieces.DROP_HOVER : UiPieces.DROP;
      piece.draw(g, x, y, w, h);
      return piece;
   }

   public static void parts(Gfx g, int x, int y, int w, int h, int headLine, int footLine) {
      int in = x + PANEL_EDGE_W;
      int wide = w - 2 * PANEL_EDGE_W;
      if (headLine >= 0) {
         UiPieces.PANEL_HEAD.draw(g, x, y, w, headLine + 1 - y);
         UiPieces.PANEL_BODY.draw(g, in, headLine + 1, wide, (footLine < 0 ? y + h - PANEL_EDGE_W : footLine) - headLine - 1);
         UiPieces.HEAD_LINE.draw(g, in, headLine + 1 - LINE_H, wide, LINE_H);
      }

      if (footLine >= 0) {
         UiPieces.PANEL_FOOT.draw(g, x, footLine, w, y + h - footLine);
         UiPieces.FOOT_LINE.draw(g, in, footLine, wide, LINE_H);
      }
   }

   public static void title(Gfx g, Font font, String text, int x, int w, int left, int right, int y) {
      int mid = x + (w - font.width(text)) / 2;
      g.text(font, text, TITLE_CENTRED != 0 && mid >= left && mid + font.width(text) <= right ? mid : left, y, Ui.WHITE);
   }

   public static void scrollbar(Gfx g, int x, int y, int h, int at, int knob, boolean hot) {
      int left = x + 1 - SCROLL_W / 2;
      UiPieces.SCROLL_TRACK.draw(g, left, y, SCROLL_W, h);
      (hot ? UiPieces.SCROLL_KNOB_HOVER : UiPieces.SCROLL_KNOB).draw(g, left, at, SCROLL_W, knob);
   }

   static void scrollMark(Gfx g, int x, int y, int h, int at, int knob) {
      if (UiPieces.SCROLL_TRACK.picture()) {
         scrollbar(g, x, y, h, at, knob, false);
      } else {
         UiPieces.SCROLL_KNOB.draw(g, x, at, 2, knob);
      }
   }

   static void sliderTrack(Gfx g, int x, int midY, int w, boolean usable) {
      (usable ? UiPieces.SLIDER_TRACK : UiPieces.SLIDER_TRACK_OFF).draw(g, x, midY - SLIDER_H / 2, w, SLIDER_H);
   }

   static void sliderFill(Gfx g, int x, int midY, int w, boolean hot) {
      (hot ? UiPieces.SLIDER_FILL_HOVER : UiPieces.SLIDER_FILL).draw(g, x, midY - SLIDER_H / 2, w, SLIDER_H);
   }

   static boolean sliderKnob(Gfx g, int x, int w, int at, int midY, boolean usable) {
      Drawn knob = UiPieces.SLIDER_KNOB;
      if (!knob.picture()) {
         return false;
      }

      int kw = KNOB_W > 0 ? KNOB_W : 6;
      knob.draw(g, Math.max(x, Math.min(x + w - kw, at - kw / 2)), midY - KNOB_H / 2, kw, KNOB_H, usable ? -1 : FADED);
      return true;
   }

   static void stepSlider(Gfx g, int x, int midY, int w, int steps, int index, boolean usable) {
      sliderTrack(g, x, midY, w, usable);
      int last = Math.max(1, steps - 1);
      int at = x + (int)Math.round(index / (double)last * (w - 1));
      if (UiPieces.SLIDER_KNOB.picture()) {
         if (usable && UiPieces.SLIDER_FILL.picture()) {
            sliderFill(g, x, midY, at - x + 1, false);
         }

         sliderKnob(g, x, w, at, midY, usable);
         return;
      }

      for (int i = 0; i < steps; i++) {
         int mark = x + (int)Math.round(i / (double)last * (w - 1));
         (usable ? UiPieces.SLIDER_TRACK : UiPieces.SLIDER_TRACK_OFF).draw(g, mark, midY - 2, 1, 4);
      }

      g.fill(at - 2, midY - 5, at + 3, midY + 5, UiPieces.SLIDER_KNOB.fill);
      g.fill(at - 1, midY - 4, at + 2, midY + 4, usable ? ACCENT : OFF);
   }

   public static boolean over(int mouseX, int mouseY, int x, int y, int w, int h) {
      return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
   }

   public static int chipWidth(Font font, String text) {
      return font.width(text) + 2 * UiPieces.CHIP.pad;
   }

   public static int chip(Gfx g, Font font, String text, int x, int y, int colour) {
      int w = chipWidth(font, text);
      Drawn piece = UiPieces.CHIP;
      piece.draw(g, x, y, w, CHIP_H);
      g.text(font, text, x + piece.pad, y + (CHIP_H - 8) / 2, colour, piece.shadow);
      return w;
   }

   public static int segmentsWidth(Font font, String[] labels) {
      int w = 2 * INSET + (labels.length - 1) * 2;
      for (String label : labels) {
         w += font.width(label) + 14;
      }

      return w;
   }

   public static int segmentsHeight() {
      return SEGMENT_H + 2 * INSET;
   }

   public static int segments(
      Gfx g, Font font, List<Ui.Hit> hits, int x, int y, String[] labels, int chosen, boolean[] usable, IntConsumer pick, int mouseX, int mouseY, boolean covered
   ) {
      UiPieces.SWITCH.draw(g, x, y, segmentsWidth(font, labels), segmentsHeight());
      int sx = x + INSET;
      int sy = y + INSET;
      int hovered = -1;
      for (int i = 0; i < labels.length; i++) {
         int w = font.width(labels[i]) + 14;
         boolean on = i == chosen;
         if (!covered && over(mouseX, mouseY, sx, sy, w, SEGMENT_H)) {
            hovered = i;
         }

         Drawn look = on ? UiPieces.SEGMENT : hovered == i && usable[i] ? UiPieces.SEGMENT_HOVER : UiPieces.SEGMENT_IDLE;
         (!on && !usable[i] && UiPieces.SEGMENT_OFF.picture() ? UiPieces.SEGMENT_OFF : look).draw(g, sx, sy, w, SEGMENT_H);
         if (on) {
            UiPieces.UNDERLINE.draw(g, sx, sy + SEGMENT_H - 2, w, 2);
            g.text(font, labels[i], sx + look.pad, sy + 4, look.text, look.shadow);
         } else if (usable[i]) {
            g.text(font, labels[i], sx + look.pad, sy + 4, look.text, look.shadow);
            int n = i;
            hits.add(new Ui.Hit(sx, sy, sx + w, sy + SEGMENT_H, () -> pick.accept(n)));
         } else {
            int lx = sx + 2;
            int ly = sy + 4;
            g.fill(lx + 1, ly, lx + 4, ly + 1, OFF);
            g.fill(lx, ly + 1, lx + 1, ly + 3, OFF);
            g.fill(lx + 4, ly + 1, lx + 5, ly + 3, OFF);
            g.fill(lx, ly + 3, lx + 5, ly + 7, OFF);
            g.text(font, labels[i], sx + 8, sy + 4, OFF, false);
         }

         sx += w + 2;
      }

      return hovered;
   }

   public static void button(Gfx g, Font font, List<Ui.Hit> hits, int x, int y, int w, int h, String text, ButtonKind kind, int mouseX, int mouseY, Runnable action) {
      boolean usable = action != null;
      Drawn piece = kind.box(usable, usable && over(mouseX, mouseY, x, y, w, h));
      piece.draw(g, x, y, w, h);
      g.text(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2, piece.text, piece.shadow);
      if (usable) {
         hits.add(new Ui.Hit(x, y, x + w, y + h, action));
      }
   }

   public static void check(Gfx g, Font font, List<Ui.Hit> hits, int x, int y, String label, boolean on, Runnable action) {
      boolean usable = action != null;
      box(g, x, y, on, usable);
      g.text(font, label, x + 12, y, usable ? Ui.WHITE : OFF);
      if (usable) {
         hits.add(new Ui.Hit(x, y - 2, x + 12 + font.width(label), y + 10, action));
      }
   }

   public static void box(Gfx g, int x, int y, boolean on, boolean usable) {
      Drawn piece = usable ? (on ? UiPieces.CHECK_ON : UiPieces.CHECK) : (on ? UiPieces.CHECK_ON_OFF : UiPieces.CHECK_OFF);
      piece.draw(g, x, y, 8, 8);
      if (on && piece.mark) {
         tick(g, x, y, piece.text);
      }
   }

   static void rowCheck(Gfx g, int x, int y, int w, boolean on, boolean usable) {
      Drawn piece = usable ? (on ? UiPieces.ROW_CHECK_ON : UiPieces.ROW_CHECK) : (on ? UiPieces.ROW_CHECK_ON_OFF : UiPieces.ROW_CHECK_OFF);
      piece.draw(g, x, y, w, ROW_CHECK_H);
      if (CHECK_WORDS != 0) {
         Font font = net.minecraft.client.Minecraft.getInstance().font;
         String word = Ui.t(on ? "options.on" : "options.off");
         g.text(font, word, x + (w - font.width(word)) / 2, y + (ROW_CHECK_H - 8) / 2, piece.text, piece.shadow);
      } else if (on && piece.mark) {
         tick(g, x + (w - 8) / 2, y + (ROW_CHECK_H - 8) / 2, piece.text);
      }
   }

   static void tick(Gfx g, int x, int y, int c) {
      g.fill(x + 2, y + 4, x + 3, y + 5, c);
      g.fill(x + 3, y + 5, x + 4, y + 6, c);
      g.fill(x + 4, y + 4, x + 5, y + 5, c);
      g.fill(x + 5, y + 3, x + 6, y + 4, c);
      g.fill(x + 6, y + 2, x + 7, y + 3, c);
   }

   public static int iconSize() {
      return mapIcon;
   }

   static int iconCell() {
      return mapIcon + MAP_ROOM * mapIcon / Math.max(1, MAP_ICON_WANTED);
   }

   public static void fitMap(com.mojang.blaze3d.platform.Window window) {
      int scale = Math.max(1, (int)Math.round(window.getGuiScale()));
      boolean fits = window.getGuiScaledWidth() >= 600 && window.getGuiScaledHeight() >= 400;
      mapIcon = MAP_ICON_WANTED == 16 || MAP_ICON_WANTED * scale % 16 == 0 && fits ? MAP_ICON_WANTED : 16;
      tabH = MAP_TAB_H * mapIcon / Math.max(1, MAP_ICON_WANTED);
      tabPad = MAP_TAB_PAD * mapIcon / Math.max(1, MAP_ICON_WANTED);
   }

   public static void floatingIcon(Gfx g, String name, int x, int y, int colour) {
      int alpha = colour >>> 24;
      boolean own = ICONS_TINTED == 0;
      int shadow = own ? 0 : (ICON_SHADOW >>> 24) * alpha / 0xFF;
      if (shadow > 0) {
         icon(g, name, x + 1, y + 1, mapIcon, shadow << 24 | ICON_SHADOW & 0xFFFFFF);
      }

      int line = own ? 0 : (ICON_OUTLINE >>> 24) * alpha / 0xFF;
      if (line > 0) {
         int c = line << 24 | ICON_OUTLINE & 0xFFFFFF;
         icon(g, name, x - 1, y, mapIcon, c);
         icon(g, name, x + 1, y, mapIcon, c);
         icon(g, name, x, y - 1, mapIcon, c);
         icon(g, name, x, y + 1, mapIcon, c);
      }

      icon(g, name, x, y, mapIcon, tint(colour));
   }

   public static void plain(Gfx g, Font font, String text, int x, int y, int colour) {
      Drawn box = UiPieces.MAP_TEXT;
      if (box.shows()) {
         box.draw(g, x - 4, y - 2, font.width(text) + 7, 12);
      }

      mapText(g, font, text, x, y, colour, box.shadow);
   }

   static void mapText(Gfx g, Font font, String text, int x, int y, int colour, boolean shadow) {
      int line = (TEXT_OUTLINE >>> 24) * (colour >>> 24) / 0xFF;
      if (line > 0) {
         int c = line << 24 | TEXT_OUTLINE & 0xFFFFFF;
         for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
               if (dx != 0 || dy != 0) {
                  g.text(font, text, x + dx, y + dy, c, false);
               }
            }
         }

         g.text(font, text, x, y, colour, false);
      } else {
         g.text(font, text, x, y, colour, shadow);
      }
   }

   static boolean tabBoxes() {
      return tabPad > 0;
   }

   public static int tabsWidth(Font font, String[] labels) {
      int w = 0;
      for (String label : labels) {
         w += font.width(label) + (tabBoxes() ? 2 * tabPad + MAP_TAB_GAP : 10);
      }

      return tabBoxes() ? w - MAP_TAB_GAP + 2 * MAP_TABS_PAD : w + 8;
   }

   static int tabsLeft() {
      return tabBoxes() ? MARGIN : MARGIN + 2;
   }

   static int tabsTop() {
      return tabBoxes() ? MARGIN + Math.max(0, barWidth() - tabsHeight()) / 2 : MARGIN + 2;
   }

   static int barLeft(Font font, String[] labels) {
      return MARGIN + tabsWidth(font, labels) + (tabBoxes() ? 10 : 4);
   }

   static int barTop() {
      return tabBoxes() ? MARGIN + Math.max(0, tabsHeight() - barWidth()) / 2 : MARGIN - 1;
   }

   static int barWidth() {
      return iconCell() + 2 * MAP_PAD;
   }

   static int beside() {
      return UiPieces.MAP_BAR.shows() ? 8 : 2;
   }

   public static int tabsHeight() {
      return tabH + 2 * MAP_TABS_PAD;
   }

   public static int tabs(
      Gfx g, Font font, List<Ui.Hit> hits, int x, int y, String[] labels, int chosen, boolean[] usable, IntConsumer pick, int mouseX, int mouseY, boolean covered
   ) {
      boolean boxes = tabBoxes();
      if (boxes) {
         UiPieces.MAP_TABS.draw(g, x, y, tabsWidth(font, labels), tabsHeight());
      }

      int beside = boxes ? tabPad : 3;
      int sx = x + (boxes ? MAP_TABS_PAD + tabPad : 2);
      int top = y + MAP_TABS_PAD;
      int ty = boxes ? top + (tabH - 8) / 2 : y + 2;
      int hovered = -1;
      for (int i = 0; i < labels.length; i++) {
         boolean lock = !usable[i] && i != chosen;
         int word = font.width(labels[i]);
         int w = word + (lock && !boxes ? 7 : 0);
         if (!covered && over(mouseX, mouseY, sx - beside, top, w + 2 * beside, tabH)) {
            hovered = i;
         }

         if (boxes) {
            (i == chosen ? UiPieces.MAP_TAB_CHOSEN : lock ? UiPieces.MAP_TAB_OFF : hovered == i ? UiPieces.MAP_TAB_HOVER : UiPieces.MAP_TAB)
               .draw(g, sx - beside, top, w + 2 * beside, tabH);
            if (i == chosen) {
               int line = TAB_LINE_W > 0 ? Math.min(TAB_LINE_W, w) : w;
               UiPieces.MAP_TAB_LINE.draw(g, sx + (w - line) / 2, top + tabH - TAB_LINE_UP, line, 1);
            }
         }

         Drawn look = i == chosen ? UiPieces.TAB : lock ? UiPieces.TAB_OFF : hovered == i && !boxes ? UiPieces.TAB : UiPieces.TAB_IDLE;
         int tx = sx;
         if (lock) {
            int lx = boxes ? sx - 4 : sx;
            g.fill(lx + 1, ty, lx + 4, ty + 1, look.text);
            g.fill(lx, ty + 1, lx + 1, ty + 3, look.text);
            g.fill(lx + 4, ty + 1, lx + 5, ty + 3, look.text);
            g.fill(lx, ty + 3, lx + 5, ty + 7, look.text);
            tx = lx + 7;
         }

         mapText(g, font, labels[i], tx, ty, look.text, look.shadow);
         if (i == chosen && !boxes) {
            UiPieces.TAB.draw(g, sx, y + 12, w, 1);
         } else if (i != chosen && !lock) {
            int n = i;
            hits.add(new Ui.Hit(sx - beside, top, sx + w + beside, top + tabH, () -> pick.accept(n)));
         }

         sx += w + (boxes ? 2 * tabPad + MAP_TAB_GAP : 10);
      }

      return hovered;
   }

   static void panelTabs(
      Gfx g, Font font, List<Ui.Hit> hits, int x, int y, String[] labels, int chosen, boolean[] usable, IntConsumer pick, int mouseX, int mouseY, boolean covered
   ) {
      if (tabBoxes()) {
         segments(g, font, hits, x, y - INSET, labels, chosen, usable, pick, mouseX, mouseY, covered);
      } else {
         tabs(g, font, hits, x, y, labels, chosen, usable, pick, mouseX, mouseY, covered);
      }
   }

   static int signColour() {
      return ICONS_TINTED == 0 ? SOFT : ICON_REST;
   }

   private static final int[][] CUBE = {{7, 0, 2, 1}, {5, 1, 6, 1}, {3, 2, 10, 1}, {1, 3, 14, 10}, {3, 13, 10, 1}, {5, 14, 6, 1}, {7, 15, 2, 1}};
   private static final int[][] SQUARE = {{0, 0, 16, 16}};

   static void floatingItem(Gfx g, Item item, int x, int y, int veil) {
      int[][] shape = ItemPictures.drawable(item) ? CUBE : SQUARE;
      MapMarkers.shadow(g, x, y, shape, 0xFF);
      ItemPictures.draw(g, item, x, y);
      if (veil != 0) {
         for (int[] r : shape) {
            g.fill(x + r[0], y + r[1], x + r[0] + r[2], y + r[1] + r[3], veil);
         }
      }
   }

   private static void mapItem(Gfx g, Item item, int x, int y, int veil) {
      if (mapIcon == 16) {
         floatingItem(g, item, x, y, veil);
         return;
      }

      g.push();
      g.translate(x, y);
      g.scale(mapIcon / 16.0F, mapIcon / 16.0F);
      floatingItem(g, item, 0, 0, veil);
      g.pop();
   }

   public static final class Bar {
      private final boolean column;
      private boolean floating;
      private boolean inCard;
      private final List<Bar.Entry> entries = new ArrayList<>();
      private final Map<String, int[]> boxes = new HashMap<>();
      private final Map<String, Item> items = new HashMap<>();

      Bar(boolean column) {
         this.column = column;
      }

      Bar floating() {
         this.floating = true;
         return this;
      }

      private boolean words() {
         for (Bar.Entry e : this.entries) {
            if (e.kind() == Bar.Kind.LABEL || e.kind() == Bar.Kind.WORD) {
               return true;
            }
         }

         return false;
      }

      private Drawn cell(boolean usable, boolean chosen, boolean hover) {
         return chosen ? UiPieces.MAP_CELL_CHOSEN : !usable ? UiPieces.MAP_CELL_OFF : !hover ? UiPieces.MAP_CELL : held ? UiPieces.MAP_CELL_PRESSED : UiPieces.MAP_CELL_HOVER;
      }

      private static boolean lined(boolean usable, boolean hover) {
         return usable && hover && !UiPieces.MAP_CELL_HOVER.shows();
      }

      private int cell() {
         return this.inCard ? ICON + Keys.MAP_ROOM.normal : iconCell();
      }

      private int pad() {
         return this.inCard || this.entries.isEmpty() ? 0 : this.words() ? MAP_WORDS_PAD : MAP_PAD;
      }

      Bar inCard() {
         this.inCard = true;
         return this;
      }

      Bar tile(String id, List<Component> tip, boolean active, int tint, Runnable action) {
         this.entries.add(new Bar.Entry(Bar.Kind.TILE, id, tip, active, tint, action));
         return this;
      }

      Bar item(String id, Item item, List<Component> tip, Runnable action) {
         this.entries.add(new Bar.Entry(Bar.Kind.ITEM, id, tip, false, Ui.WHITE, action));
         this.items.put(id, item);
         return this;
      }

      Bar button(String icon, String text, List<Component> tip, boolean active, Runnable action) {
         this.entries.add(new Bar.Entry(Bar.Kind.BUTTON, icon, tip, active, Ui.WHITE, action, text));
         return this;
      }

      Bar label(String text, int colour) {
         this.entries.add(new Bar.Entry(Bar.Kind.LABEL, text, null, false, colour, null));
         return this;
      }

      Bar word(String text, int colour, Runnable action) {
         this.entries.add(new Bar.Entry(Bar.Kind.WORD, text, null, false, colour, action));
         return this;
      }

      Bar toggle(String text, List<Component> tip, boolean on, Runnable action) {
         this.entries.add(new Bar.Entry(Bar.Kind.WORD, text, tip, on, on ? Ui.WHITE : SOFT, action));
         return this;
      }

      Bar rule() {
         if (!this.entries.isEmpty() && this.entries.get(this.entries.size() - 1).kind() != Bar.Kind.RULE) {
            this.entries.add(new Bar.Entry(Bar.Kind.RULE, "", null, false, 0, null));
         }

         return this;
      }

      boolean isEmpty() {
         return this.entries.isEmpty();
      }

      private int along(Font font, Bar.Entry e) {
         if (this.floating) {
            return switch (e.kind()) {
               case BUTTON, TILE, ITEM -> this.cell();
               case LABEL, WORD -> font.width(e.id()) + 8;
               case RULE -> 8;
            };
         }

         return switch (e.kind()) {
            case BUTTON -> TILE + font.width(e.text()) + 6;
            case TILE, ITEM -> TILE;
            case LABEL -> font.width(e.id()) + 8;
            case WORD -> font.width(e.id()) + 12;
            case RULE -> 7;
         };
      }

      private List<Bar.Entry> shown() {
         List<Bar.Entry> out = new ArrayList<>(this.entries);
         while (!out.isEmpty() && out.get(out.size() - 1).kind() == Bar.Kind.RULE) {
            out.remove(out.size() - 1);
         }

         return out;
      }

      private int length(Font font) {
         List<Bar.Entry> shown = this.shown();
         int n = 0;
         for (Bar.Entry e : shown) {
            n += this.along(font, e);
         }

         return n + Math.max(0, shown.size() - 1) * (this.floating ? MAP_GAP : GAP);
      }

      int width(Font font) {
         if (this.floating) {
            return 2 * this.pad() + (this.column ? this.cell() : this.length(font));
         }

         return 2 * INSET + (this.column ? TILE : this.length(font));
      }

      int height(Font font) {
         if (this.floating) {
            return 2 * this.pad() + (this.column ? this.length(font) : this.cell());
         }

         return 2 * INSET + (this.column ? this.length(font) : TILE);
      }

      int[] box(String id) {
         return this.boxes.get(id);
      }

      java.util.Collection<int[]> boxes() {
         return this.boxes.values();
      }

      List<Component> draw(Gfx g, Font font, List<Ui.Hit> hits, int x, int y, int mouseX, int mouseY, boolean covered) {
         this.boxes.clear();
         if (this.floating) {
            return this.drawFloating(g, font, hits, x, y, mouseX, mouseY, covered);
         }

         UiPieces.BAR.draw(g, x, y, this.width(font), this.height(font));
         int at = this.column ? y + INSET : x + INSET;
         List<Component> tip = null;
         for (Bar.Entry e : this.shown()) {
            int size = this.along(font, e);
            int ex = this.column ? x + INSET : at;
            int ey = this.column ? at : y + INSET;
            int ew = this.column ? TILE : size;
            int eh = this.column ? size : TILE;
            boolean hover = !covered && over(mouseX, mouseY, ex, ey, ew, eh);
            switch (e.kind()) {
               case TILE -> {
                  this.boxes.put(e.id(), new int[]{ex, ey, ew, eh});
                  boolean usable = e.action() != null;
                  if (e.active()) {
                     UiPieces.TILE_CHOSEN.draw(g, ex, ey, ew, eh);
                     UiPieces.UNDERLINE.draw(g, ex + 2, ey + eh - 1, ew - 4, 2);
                  }

                  if (hover && usable) {
                     UiPieces.TILE_HOVER.draw(g, ex, ey, ew, eh);
                  }

                  int colour = !usable ? OFF : (e.active() && e.colour() == Ui.WHITE ? UiPieces.TILE_CHOSEN.text : e.colour());
                  icon(g, e.id(), ex + (ew - ICON) / 2, ey + (eh - ICON) / 2, ICON, tint(colour));
                  if (usable) {
                     hits.add(new Ui.Hit(ex, ey, ex + ew, ey + eh, e.action()));
                  }

                  if (hover) {
                     tip = e.tip();
                  }
               }
               case BUTTON -> {
                  this.boxes.put(e.id(), new int[]{ex, ey, ew, eh});
                  boolean usable = e.action() != null;
                  if (e.active()) {
                     UiPieces.TILE_CHOSEN.draw(g, ex, ey, ew, eh);
                     UiPieces.UNDERLINE.draw(g, ex + 2, ey + eh - 1, ew - 4, 2);
                  }

                  if (hover && usable) {
                     UiPieces.TILE_HOVER.draw(g, ex, ey, ew, eh);
                  }

                  icon(g, e.id(), ex + 2, ey + (eh - ICON) / 2, ICON, tint(usable ? Ui.WHITE : OFF));
                  g.text(font, e.text(), ex + ICON + 5, ey + (eh - 8) / 2, usable ? Ui.WHITE : OFF, usable);
                  if (usable) {
                     hits.add(new Ui.Hit(ex, ey, ex + ew, ey + eh, e.action()));
                  }

                  if (hover) {
                     tip = e.tip();
                  }
               }
               case ITEM -> {
                  this.boxes.put(e.id(), new int[]{ex, ey, ew, eh});
                  boolean usable = e.action() != null;
                  if (hover && usable) {
                     UiPieces.TILE_HOVER.draw(g, ex, ey, ew, eh);
                  }

                  floatingItem(g, this.items.get(e.id()), ex + (ew - ICON) / 2, ey + (eh - ICON) / 2, usable ? 0 : ITEM_OFF);
                  if (usable) {
                     hits.add(new Ui.Hit(ex, ey, ex + ew, ey + eh, e.action()));
                  }

                  if (hover) {
                     tip = e.tip();
                  }
               }
               case LABEL -> g.text(font, e.id(), ex + 4, ey + (eh - 8) / 2, e.colour());
               case WORD -> {
                  this.boxes.put(e.id(), new int[]{ex, ey, ew, eh});
                  if (e.active() && e.action() != null) {
                     UiPieces.TILE_CHOSEN.draw(g, ex, ey, ew, eh);
                     UiPieces.UNDERLINE.draw(g, ex + 2, ey + eh - 1, ew - 4, 2);
                  }

                  if (hover && e.action() != null) {
                     UiPieces.TILE_HOVER.draw(g, ex, ey, ew, eh);
                  }

                  g.text(font, e.id(), ex + 6, ey + (eh - 8) / 2, e.action() == null ? OFF : e.colour());
                  if (e.action() != null) {
                     hits.add(new Ui.Hit(ex, ey, ex + ew, ey + eh, e.action()));
                  }

                  if (hover && e.tip() != null) {
                     tip = e.tip();
                  }
               }
               case RULE -> {
                  if (this.column) {
                     g.fill(ex + 3, ey + 3, ex + ew - 3, ey + 4, RULE);
                  } else {
                     g.fill(ex + 3, ey + 3, ex + 4, ey + eh - 3, RULE);
                  }
               }
            }

            at += size + GAP;
         }

         return tip;
      }

      private List<Component> drawFloating(Gfx g, Font font, List<Ui.Hit> hits, int x, int y, int mouseX, int mouseY, boolean covered) {
         List<Bar.Entry> shown = this.shown();
         if (shown.isEmpty()) {
            return null;
         }

         boolean words = this.words();
         Drawn ground = words ? UiPieces.MAP_BOX : UiPieces.MAP_BAR;
         if (!this.inCard && ground.shows()) {
            ground.draw(g, x, y, this.width(font), this.height(font));
         }

         int pad = this.pad();
         x += pad;
         y += pad;
         int at = this.column ? y : x;
         int cell = this.cell();
         int icon = iconSize();
         List<Component> tip = null;
         int run = 0;
         for (int n = 0; n < shown.size(); n++) {
            Bar.Entry e = shown.get(n);
            int size = this.along(font, e);
            int ex = this.column ? x : at;
            int ey = this.column ? at : y;
            int ew = this.column ? cell : size;
            int eh = this.column ? size : cell;
            boolean hover = !covered && over(mouseX, mouseY, ex, ey, ew, eh);
            if (words && !this.inCard && UiPieces.MAP_CELLS.shows() && run == 0 && e.icon()) {
               while (n + run < shown.size() && shown.get(n + run).icon()) {
                  run++;
               }

               int along = run * cell + (run - 1) * MAP_GAP;
               UiPieces.MAP_CELLS.draw(g, ex, ey, this.column ? cell : along, this.column ? along : cell);
            }

            run = Math.max(0, run - 1);
            switch (e.kind()) {
               case TILE, BUTTON -> {
                  this.boxes.put(e.id(), new int[]{ex, ey, ew, eh});
                  boolean usable = e.action() != null;
                  int ix = ex + (ew - icon) / 2;
                  int iy = ey + (eh - icon) / 2;
                  this.cell(usable, e.active(), hover).draw(g, ex, ey, ew, eh);

                  int colour = !usable ? ICON_OFF : e.active() && e.colour() == Ui.WHITE ? ACCENT : hover ? e.colour() : (e.colour() == Ui.WHITE ? ICON_REST : e.colour());
                  floatingIcon(g, e.id(), ix, iy, colour);
                  if (e.active() || lined(usable, hover)) {
                     UiPieces.UNDERLINE.draw(g, ix, iy + icon + 1, icon, 1);
                  }

                  if (usable) {
                     hits.add(new Ui.Hit(ex, ey, ex + ew, ey + eh, e.action()));
                  }

                  if (hover) {
                     tip = e.kind() == Bar.Kind.BUTTON && (e.tip() == null || e.tip().isEmpty()) ? List.of(Component.literal(e.text())) : e.tip();
                  }
               }
               case ITEM -> {
                  this.boxes.put(e.id(), new int[]{ex, ey, ew, eh});
                  boolean usable = e.action() != null;
                  this.cell(usable, false, hover).draw(g, ex, ey, ew, eh);

                  mapItem(g, this.items.get(e.id()), ex + (ew - icon) / 2, ey + (eh - icon) / 2, !usable ? ITEM_OFF : hover ? 0 : ITEM_REST);
                  if (lined(usable, hover)) {
                     UiPieces.UNDERLINE.draw(g, ex + (ew - icon) / 2, ey + (eh - icon) / 2 + icon + 1, icon, 1);
                  }
                  if (usable) {
                     hits.add(new Ui.Hit(ex, ey, ex + ew, ey + eh, e.action()));
                  }

                  if (hover) {
                     tip = e.tip();
                  }
               }
               case LABEL -> mapText(g, font, e.id(), ex + 4, ey + (eh - 8) / 2, e.colour(), ground.shadow);
               case WORD -> {
                  this.boxes.put(e.id(), new int[]{ex, ey, ew, eh});
                  boolean usable = e.action() != null;
                  mapText(g, font, e.id(), ex + 4, ey + (eh - 8) / 2, usable ? e.colour() : OFF, ground.shadow);
                  if (hover && usable) {
                     g.fill(ex + 4, ey + (eh - 8) / 2 + 9, ex + ew - 4, ey + (eh - 8) / 2 + 10, e.colour());
                  }

                  if (usable) {
                     hits.add(new Ui.Hit(ex, ey, ex + ew, ey + eh, e.action()));
                  }
               }
               case RULE -> {
                  if (MAP_RULE >>> 24 != 0) {
                     int mid = size / 2;
                     g.fill(this.column ? ex + 2 : ex + mid, this.column ? ey + mid : ey + 2, this.column ? ex + ew - 2 : ex + mid + 1, this.column ? ey + mid + 1 : ey + eh - 2, MAP_RULE);
                  }
               }
            }

            at += size + MAP_GAP;
         }

         return tip;
      }

      private enum Kind {
         BUTTON,
         TILE,
         ITEM,
         LABEL,
         WORD,
         RULE;
      }

      private record Entry(Bar.Kind kind, String id, List<Component> tip, boolean active, int colour, Runnable action, String text) {
         Entry(Bar.Kind kind, String id, List<Component> tip, boolean active, int colour, Runnable action) {
            this(kind, id, tip, active, colour, action, null);
         }

         boolean icon() {
            return this.kind == Bar.Kind.TILE || this.kind == Bar.Kind.BUTTON || this.kind == Bar.Kind.ITEM;
         }
      }
   }

   public static int[] columnsSize(Font font, List<List<Ui.Item>> columns) {
      int w = 0;
      int h = 0;
      for (List<Ui.Item> col : columns) {
         w += menuWidth(font, col);
         h = Math.max(h, menuHeight(col));
      }

      return new int[]{w + Math.max(0, columns.size() - 1) * 2, h};
   }

   public static void columns(Gfx g, Font font, List<Ui.Hit> hits, List<List<Ui.Item>> columns, int x, int y, int mouseX, int mouseY) {
      int[] size = columnsSize(font, columns);
      UiPieces.MENU.draw(g, x, y, size[0], size[1]);
      int at = x;
      for (int i = 0; i < columns.size(); i++) {
         List<Ui.Item> col = columns.get(i);
         int w = menuWidth(font, col);
         if (i > 0) {
            g.fill(at - 1, y + 4, at, y + size[1] - 4, RULE);
         }

         menuRows(g, font, hits, col, at, y, w, mouseX, mouseY);
         at += w + 2;
      }
   }

   public static Ui.Item itemAt(Font font, List<List<Ui.Item>> columns, int x, int y, int mouseX, int mouseY) {
      int at = x;
      for (List<Ui.Item> col : columns) {
         int w = menuWidth(font, col);
         int row = y + INSET;
         for (Ui.Item item : col) {
            if (over(mouseX, mouseY, at, row, w, rowHeight(item))) {
               return item;
            }

            row += rowHeight(item);
         }

         at += w + 2;
      }

      return null;
   }

   private static int rowHeight(Ui.Item item) {
      return switch (item.kind()) {
         case SEPARATOR -> RULE_H;
         case HEADING -> HEADING_H;
         default -> ROW_H;
      };
   }

   public static int menuWidth(Font font, List<Ui.Item> items) {
      int w = 100;
      for (Ui.Item item : items) {
         if (item.kind() != Ui.Kind.SEPARATOR) {
            boolean boxed = item.kind() == Ui.Kind.CHECK || item.kind() == Ui.Kind.RADIO;
            w = Math.max(w, font.width(item.label()) + (item.note() == null || boxed ? 0 : font.width(item.note()) + 12) + (boxed ? 25 : 14));
         }
      }

      return w;
   }

   public static int menuHeight(List<Ui.Item> items) {
      int h = 2 * INSET;
      for (Ui.Item item : items) {
         h += rowHeight(item);
      }

      return h;
   }

   public static void menu(Gfx g, Font font, List<Ui.Hit> hits, List<Ui.Item> items, int x, int y, int mouseX, int mouseY) {
      int w = menuWidth(font, items);
      int h = menuHeight(items);
      UiPieces.MENU.draw(g, x, y, w, h);
      menuRows(g, font, hits, items, x, y, w, mouseX, mouseY);
   }

   static int menuPart(Gfx g, Font font, List<Ui.Hit> hits, List<Ui.Item> items, int first, int x, int y, int h, int mouseX, int mouseY) {
      int w = menuWidth(font, items) + 6;
      int last = first;
      while (last < items.size() && menuHeight(items.subList(first, last + 1)) <= h) {
         last++;
      }

      List<Ui.Item> shown = items.subList(first, last);
      int all = menuHeight(items);
      UiPieces.MENU.draw(g, x, y, w, h);
      menuRows(g, font, hits, shown, x, y, w - 6, mouseX, mouseY);
      int knob = Math.max(12, h * h / all);
      scrollbar(g, x + w - 5, y + 2, h - 4, y + 2 + (h - 4 - knob) * first / Math.max(1, items.size() - shown.size()), knob, false);
      return shown.size();
   }

   private static void menuRows(Gfx g, Font font, List<Ui.Hit> hits, List<Ui.Item> items, int x, int y, int w, int mouseX, int mouseY) {
      int row = y + INSET;
      for (Ui.Item item : items) {
         int rh = rowHeight(item);
         switch (item.kind()) {
            case SEPARATOR -> g.fill(x + 1, row + 2, x + w - 1, row + 3, RULE);
            case HEADING -> g.text(font, item.label(), x + 7, row + 3, NOTE);
            case INFO -> {
               g.text(font, item.label(), x + 7, row + 3, LABEL);
               if (item.note() != null) {
                  g.text(font, item.note(), x + w - 7 - font.width(item.note()), row + 3, NOTE);
               }
            }
            default -> {
               boolean on = item.action() != null;
               boolean hover = over(mouseX, mouseY, x + 1, row, w - 2, rh);
               if (on && hover) {
                  UiPieces.ROW_HOVER.draw(g, x + 1, row, w - 2, rh);
               }

               if (hover && item.tip() != null) {
                  g.tooltip(font, Component.literal(item.tip()), mouseX, mouseY);
               }

               int colour = !on ? Ui.DIM : (item.kind() == Ui.Kind.DANGER ? DANGER : Ui.WHITE);
               boolean boxed = item.kind() == Ui.Kind.CHECK || item.kind() == Ui.Kind.RADIO;
               if (boxed) {
                  int bx = x + 6;
                  int by = row + 3;
                  boolean ticked = item.note() != null;
                  if (ticked && item.kind() == Ui.Kind.RADIO) {
                     box(g, bx, by, false, on);
                     g.fill(bx + 2, by + 2, bx + 6, by + 6, on ? ACCENT : Ui.DIM);
                  } else {
                     box(g, bx, by, ticked, on);
                  }

                  g.text(font, item.label(), x + 18, row + 3, colour);
               } else {
                  g.text(font, item.label(), x + 7, row + 3, colour);
               }

               if (item.note() != null && !boxed) {
                  int noteColour = !on ? Ui.DIM : NOTE;
                  g.text(font, item.note(), x + w - 7 - font.width(item.note()), row + 3, noteColour);
               }

               if (on) {
                  hits.add(new Ui.Hit(x, row, x + w, row + rh, item.action()));
               }
            }
         }

         row += rh;
      }
   }
}
