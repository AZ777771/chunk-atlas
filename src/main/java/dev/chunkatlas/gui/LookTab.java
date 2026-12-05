package dev.chunkatlas.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.chunkatlas.MapStyles;
import dev.chunkatlas.Settings;
import dev.chunkatlas.StillLight;
import dev.chunkatlas.engine.Clamp;
import dev.chunkatlas.engine.ColourMath;
import dev.chunkatlas.engine.Profiles;
import dev.chunkatlas.engine.Style;
import dev.chunkatlas.engine.StyleFile;
import dev.chunkatlas.engine.StyleRows;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Keys;
import dev.chunkatlas.theme.Drawn;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

final class LookTab {
   private static final int CONTROL_W = 104;
   private static final int NARROW_W = 84;
   private static final int NARROW = 270;
   private static final int VALUE_W = 32;
   private static final int CHIP = 18;
   private static final int UNDO = 20;
   private static final int INDENT = 10;
   private static final int HEAD = 18;
   private static final int GAP = 3;
   private static final long NOTE_MS = 3000L;
   private static final String KEY = "chunkatlas.look.";
   private static final List<String> OPEN = List.of("movement", "sun", "day");

   private enum Naming { NO, NEW, RENAME }

   private record Spot(String id, int x0, int y0, int x1, int y1, boolean once, Runnable type) {
      boolean has(double x, double y) {
         return x >= this.x0 && x < this.x1 && y >= this.y0 && y < this.y1;
      }
   }

   private final SettingsScreen s;
   private final Minecraft mc = Minecraft.getInstance();
   private final Font font;
   private final List<Spot> spots = new ArrayList<>();
   private EditBox box;
   private EditBox still;
   private String typing;
   private Consumer<String> typed;
   private Naming naming = Naming.NO;
   private double lightAt = Double.NaN;
   private StyleFile draft;
   private StyleFile pressed;
   private StyleFile before;
   private String moved;
   private String movedBefore;
   private boolean unsaved;
   private String note;
   private long noteUntil;

   LookTab(SettingsScreen s, Font font) {
      this.s = s;
      this.font = font;
   }

   EditBox init() {
      String text = this.box == null ? "" : this.box.getValue();
      this.box = new TextBox(this.font, 0, 0, CONTROL_W, Glass.CONTROL_H, Component.translatable(KEY + "value"));
      this.box.setMaxLength(Profiles.NAME_MAX * 2);
      this.box.setValue(text);
      this.box.visible = false;
      this.still = new TextBox(this.font, 0, 0, CONTROL_W, Glass.CONTROL_H, Component.translatable(KEY + "value"));
      return this.box;
   }

   void begin() {
      this.spots.clear();
      this.box.visible = false;
   }

   void open() {
      MapStyles.reload();
      this.lightAt = Double.NaN;
   }

   void close() {
      this.release();
      this.stopTyping();
      this.naming = Naming.NO;
      MapStyles.hold(Double.NaN);
   }

   private StyleFile file() {
      return this.draft != null ? this.draft : MapStyles.file();
   }

   private void set(StyleFile f, boolean live, boolean done) {
      if (live || done) {
         MapStyles.show(f);
         this.draft = null;
      } else {
         this.draft = f;
      }

      this.unsaved = true;
      if (done) {
         this.keep();
      }
   }

   private void keep() {
      if (this.draft != null) {
         MapStyles.show(this.draft);
         this.draft = null;
      }

      if (this.unsaved || MapStyles.unsaved()) {
         this.unsaved = false;
         if (!MapStyles.save()) {
            this.say(Ui.t(KEY + "not_saved"));
         }

         this.s.changed();
      }
   }

   void release() {
      if (this.pressed != null) {
         this.before = this.pressed;
         this.movedBefore = this.moved;
         this.pressed = null;
      }

      this.keep();
   }

   private StyleFile press(String id) {
      this.pressed = this.pressed == null ? this.file() : this.pressed;
      this.moved = id;
      return this.pressed;
   }

   int top(int y) {
      int x0 = this.s.cx0;
      int x1 = this.s.cx1;
      int h = Math.max(Glass.ROW_BUTTON_H, Glass.SETTING_H);
      int mx = this.s.covered ? -100 : this.s.mouseX;
      y += GAP;
      this.s.g.text(this.font, Ui.t(KEY + "profile"), x0, y + (h - 8) / 2, Ui.WHITE);
      int left = x0 + this.font.width(Ui.t(KEY + "profile")) + 12;
      if (this.naming != Naming.NO) {
         this.place(x1 - Math.min(x1 - left, 190), y + (h - Glass.CONTROL_H) / 2, Math.min(x1 - left, 190));
         String name = MapStyles.free(this.box.getValue());
         y += h + GAP;
         String save = Ui.t(KEY + "save");
         String cancel = Ui.t("gui.cancel");
         int w = Math.max(this.font.width(save), this.font.width(cancel)) + 20;
         Glass.button(this.s.g, this.font, this.s.hits, x1 - w, y, w, h, save, ButtonKind.MAIN, mx, this.s.mouseY, name == null ? null : this::named);
         Glass.button(this.s.g, this.font, this.s.hits, x1 - 2 * w - GAP, y, w, h, cancel, ButtonKind.NORMAL, mx, this.s.mouseY, this::stopNaming);
         if (name == null && Glass.over(mx, this.s.mouseY, x1 - w, y, w, h)) {
            String t = Profiles.name(this.box.getValue());
            this.s.tip = Ui.t(t == null ? "chunkatlas.settings.profile.name.tip" : KEY + "taken");
         }
      } else {
         int w = Math.min(x1 - left, 190);
         this.drop(x1 - w, y, w, h, MapStyles.name(MapStyles.chosen()), true, Glass.over(mx, this.s.mouseY, x1 - w, y, w, h));
         int by = y + h + 1;
         this.s.hits.add(new Ui.Hit(x1 - w, y, x1, y + h, () -> this.s.list(this.looks(), x1, by)));
         y += h + GAP;
         this.buttons(x0, x1, y, h, mx);
      }

      y += h + GAP;
      String[] views = {Ui.t("chunkatlas.settings.view.flat"), Ui.t("chunkatlas.settings.view.leaning")};
      this.s.g.text(this.font, Ui.t("chunkatlas.settings.view"), x0, y + (Glass.segmentsHeight() - 8) / 2, Ui.WHITE);
      boolean leans = MapStyles.canLean();
      Glass.segments(this.s.g, this.font, this.s.hits, right(x1) - Glass.segmentsWidth(this.font, views), y, views, leans && Settings.mapLeans() ? 1 : 0, new boolean[]{true, leans}, i -> {
         Settings.mapLeans(i == 1);
         this.s.changed();
      }, mx, this.s.mouseY, this.s.covered);
      y += Glass.segmentsHeight() + GAP;
      if (this.note != null && System.currentTimeMillis() < this.noteUntil) {
         this.s.tip = this.note;
      }

      return y;
   }

   private void drop(int x, int y, int w, int h, String text, boolean usable, boolean over) {
      boolean arrow = Glass.DROP_ARROW != 0;
      Drawn piece = Glass.drop(this.s.g, x, y, w, h, usable, over);
      String shown = Ui.fit(this.font, text, w - (arrow ? 22 : 12));
      this.s.g.text(this.font, shown, arrow ? x + 6 : x + (w - this.font.width(shown)) / 2, y + (h - 8) / 2, piece.text, piece.shadow);
      if (arrow) {
         this.arrow(x + w - 13, y + h / 2 - 2, true, usable ? Glass.ARROW : Glass.OFF);
      }
   }

   private List<Ui.Item> looks() {
      List<Ui.Item> items = new ArrayList<>();
      for (String id : MapStyles.ids()) {
         items.add(Ui.Item.radio(MapStyles.name(id), id.equals(MapStyles.chosen()), () -> {
            this.change();
            Settings.mapStyle(id);
            this.other();
         }));
      }

      for (String name : MapStyles.broken()) {
         items.add(Ui.Item.radio(name, false, null).withTip(Ui.t(KEY + "unreadable")));
      }

      return items;
   }

   private void change() {
      this.stopTyping();
      this.release();
      this.before = null;
      MapStyles.hold(Double.NaN);
      this.lightAt = Double.NaN;
   }

   private void other() {
      this.s.rowsChanged();
      this.s.changed();
   }

   private void buttons(int x0, int x1, int y, int h, int mx) {
      boolean own = MapStyles.isOwn(MapStyles.chosen());
      String[] names = {"new", "rename", "copy", "paste", "delete"};
      Runnable[] does = {() -> this.name(Naming.NEW), own ? () -> this.name(Naming.RENAME) : null, this::copy, this::paste, own ? this::askDelete : null};
      int words = 0;
      for (String n : names) {
         words += this.font.width(Ui.t(KEY + n));
      }

      int room = x1 - x0 - 4 * GAP - words;
      int x = x0;
      for (int i = 0; i < names.length; i++) {
         String word = Ui.t(KEY + names[i]);
         int w = i == 4 ? x1 - x : this.font.width(word) + room / 5;
         Glass.button(this.s.g, this.font, this.s.hits, x, y, w, h, word, i == 4 ? ButtonKind.DANGER : ButtonKind.NORMAL, mx, this.s.mouseY, does[i]);
         if (Glass.over(mx, this.s.mouseY, x, y, w, h)) {
            this.s.tip = Ui.t(KEY + names[i] + (does[i] == null ? ".shipped" : ".tip"));
         }

         x += w + GAP;
      }
   }

   private void name(Naming what) {
      this.stopTyping();
      this.naming = what;
      String now = MapStyles.name(MapStyles.chosen());
      this.box.setValue(what == Naming.RENAME ? now : MapStyles.freeLike(MapStyles.isOwn(MapStyles.chosen()) ? now : Ui.t(KEY + "my", now)));
      this.focus();
   }

   private void focus() {
      this.box.setHighlightPos(0);
      this.box.visible = true;
      this.s.setFocused(this.box);
   }

   private void stopNaming() {
      this.naming = Naming.NO;
      this.s.setFocused(null);
   }

   private void named() {
      String name = MapStyles.free(this.box.getValue());
      if (name == null) {
         return;
      }

      boolean made = this.naming == Naming.NEW ? MapStyles.add(name, this.file()) : MapStyles.rename(name);
      this.stopNaming();
      if (made) {
         this.other();
      } else {
         this.say(Ui.t(KEY + "not_saved"));
      }
   }

   private void copy() {
      this.mc.keyboardHandler.setClipboard(this.file().write(MapStyles.name(MapStyles.chosen())));
      this.say(Ui.t(KEY + "copied"));
   }

   private void paste() {
      String text = this.mc.keyboardHandler.getClipboard();
      StyleFile f = MapStyles.pasted(text);
      if (f == null) {
         this.say(Ui.t(KEY + "no_look"));
         return;
      }

      String name = StyleFile.name(text);
      this.change();
      if (MapStyles.add(MapStyles.freeLike(name.isBlank() ? Ui.t(KEY + "pasted") : name), f)) {
         this.other();
      } else {
         this.say(Ui.t(KEY + "not_saved"));
      }
   }

   private void say(String what) {
      this.note = what;
      this.noteUntil = System.currentTimeMillis() + NOTE_MS;
   }

   private void askDelete() {
      this.s.ask(Ui.t(KEY + "delete.title", MapStyles.name(MapStyles.chosen())), Ui.t(KEY + "delete.detail"), Ui.t(KEY + "delete"), () -> {
         this.change();
         MapStyles.delete();
         this.other();
      });
   }

   private void askUndo() {
      this.s.ask(Ui.t(KEY + "undo_all.title", MapStyles.name(MapStyles.chosen())), Ui.t(KEY + "undo_all.detail"), Ui.t(KEY + "undo_all.yes"), () -> {
         this.change();
         StyleFile base = MapStyles.base();
         this.set(new StyleFile(base.style(), base.off(), MapStyles.file().from()), true, true);
         this.s.rowsChanged();
      });
   }

   void footer(int x, int y) {
      StyleFile base = MapStyles.base();
      StyleFile f = this.file();
      boolean changed = base != null && !(f.style().equals(base.style()) && f.off().equals(base.off()));
      String undo = Ui.t(KEY + "undo_all");
      Glass.button(this.s.g, this.font, this.s.hits, x, y, this.font.width(undo) + 16, Glass.BUTTON_H, undo, ButtonKind.NORMAL, this.s.covered ? -100 : this.s.mouseX, this.s.mouseY, changed ? this::askUndo : null);
   }

   private static int rowH() {
      return Math.max(Glass.CONTROL_H, Glass.SLIDER_VALUE != 0 ? Glass.SLIDER_H : 0) + 2;
   }

   void rows() {
      StyleFile f = this.file();
      StyleFile base = MapStyles.base();
      Style shown = f.style();
      this.findHour(f);
      boolean open = true;
      boolean groupOn = true;
      boolean on = true;
      String above = null;
      for (StyleRows.Row r : StyleRows.all()) {
         if (!r.needs().met(shown)) {
            continue;
         }

         if (r.kind() == StyleRows.Kind.SWITCH && r.group().equals(r.name())) {
            groupOn = r.toggle() == null || this.isOn(r.toggle(), f);
            above = Ui.t(KEY + "group." + r.name());
            if (this.s.indexing()) {
               if (r.toggle() != null) {
                  this.toggled(r, above, f, base, true);
               }

               open = true;
            } else {
               open = this.group(r, f, base);
            }

            on = true;
            continue;
         } else if (!open) {
            continue;
         }

         String name = this.label(r);
         if (r.under() == null) {
            on = true;
            above = name;
         } else if (this.s.indexing()) {
            name = above + ": " + name;
         }

         if (r.toggle() != null) {
            this.toggled(r, name, f, base, groupOn);
            on = this.isOn(r.toggle(), f);
         } else if (r.kind() == StyleRows.Kind.OTHER) {
            this.other(r, name, f, base, groupOn);
         } else {
            this.number(r, name, f, base, groupOn && on);
         }
      }
   }

   private String label(StyleRows.Row r) {
      String key = KEY + (r.toggle() != null ? "switch." : "") + r.name();
      String text = I18n.get(key);
      if (!text.equals(key)) {
         return text;
      }

      text = r.name().replaceFirst("^hour\\.", "").replace('-', ' ').replace('.', ' ');
      return text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
   }

   private void arrow(int x, int y, boolean down, int colour) {
      for (int k = 0; k < 4; k++) {
         if (down) {
            this.s.g.fill(x + k, y + k, x + 7 - k, y + k + 1, colour);
         } else {
            this.s.g.fill(x + 1 + k, y - 1 + k, x + 2 + k, y + 6 - k, colour);
         }
      }
   }

   private boolean group(StyleRows.Row r, StyleFile f, StyleFile base) {
      boolean open = Settings.lookGroup(r.name(), OPEN.contains(r.name()));
      this.s.y += this.s.first ? 0 : 4;
      this.s.first = false;
      if (this.s.visible(HEAD)) {
         Gfx g = this.s.g;
         int y = this.s.y;
         int x0 = this.s.cx0 - 4;
         int x1 = this.s.cx1 + 4;
         g.fill(x0, y, x1, y + HEAD, this.s.hover(HEAD) ? Glass.TINT : Glass.ROW_LIT);
         g.fill(x0, y, x1, y + 1, Glass.RULE);
         this.arrow(this.s.cx0, y + 7, open, Glass.ARROW);
         g.text(this.font, Ui.t(KEY + "group." + r.name()), this.s.cx0 + 12, y + 5, Ui.WHITE);
         this.s.add(new Ui.Hit(x0, y, x1, y + HEAD, () -> Settings.openLookGroup(r.name(), !open)));
         if (r.toggle() != null) {
            this.check(y, HEAD, this.isOn(r.toggle(), f), true, () -> this.turn(r.toggle()));
            this.undo(y, HEAD, this.s.cx1 - checkW(), this.turned(r, f, base) ? () -> this.turnBack(r) : null);
         }
      }

      this.s.y += HEAD + 3;
      return open;
   }

   private static boolean everywhere(StyleRows.Switch w) {
      return w.name().equals("movement") ? Settings.motion() : !w.name().equals("clouds") || Settings.clouds();
   }

   private boolean isOn(StyleRows.Switch w, StyleFile f) {
      return everywhere(w) && w.isOn(f);
   }

   private void turn(StyleRows.Switch w) {
      this.stopTyping();
      StyleFile f = this.file();
      boolean on = !this.isOn(w, f);
      if (on && !everywhere(w)) {
         if (w.name().equals("movement")) {
            Settings.motion(true);
         } else {
            Settings.clouds(true);
         }
      }

      StyleFile base = MapStyles.base();
      this.letGo(null);
      this.set(w.turn(f, on, base == null ? null : base.style()), true, true);
      this.s.rowsChanged();
   }

   private boolean turned(StyleRows.Row r, StyleFile f, StyleFile base) {
      return base != null && r.toggle().isOn(f) != r.toggle().isOn(base);
   }

   private void turnBack(StyleRows.Row r) {
      StyleFile base = MapStyles.base();
      this.set(r.toggle().turn(this.file(), r.toggle().isOn(base), base.style()), true, true);
      this.s.rowsChanged();
   }

   private void toggled(StyleRows.Row r, String name, StyleFile f, StyleFile base, boolean usable) {
      if (!this.s.gate(name)) {
         return;
      }

      int h = rowH();
      if (this.s.visible(h)) {
         Runnable turn = () -> this.turn(r.toggle());
         if (usable) {
            this.lit(h);
            this.s.add(new Ui.Hit(this.s.cx0 - 4, this.s.y, this.s.cx1 + 4, this.s.y + h, turn));
         }

         this.check(this.s.y, h, this.isOn(r.toggle(), f), usable, turn);
         this.name(r, name, h, usable, this.s.cx1 - checkW() - UNDO);
         this.undo(this.s.y, h, this.s.cx1 - checkW(), this.turned(r, f, base) ? () -> this.turnBack(r) : null);
      }

      this.s.rowEnd(h);
   }

   private void lit(int h) {
      if (this.s.hover(h)) {
         this.s.g.fill(this.s.cx0 - 4, Math.max(this.s.y, this.s.cy0), this.s.cx1 + 4, Math.min(this.s.y + h, this.s.cy1), Glass.ROW_LIT);
      }
   }

   private static int checkW() {
      return Glass.CHECK_WORDS != 0 ? Glass.CONTROL_H : Glass.ROW_CHECK_W;
   }

   private void check(int y, int h, boolean on, boolean usable, Runnable turn) {
      int w = checkW();
      int x = this.s.cx1 - w;
      if (Glass.CHECK_WORDS != 0) {
         Drawn piece = usable ? (on ? UiPieces.CHECK_ON : UiPieces.CHECK) : (on ? UiPieces.CHECK_ON_OFF : UiPieces.CHECK_OFF);
         piece.draw(this.s.g, x, y + (h - Glass.CONTROL_H) / 2, w, Glass.CONTROL_H);
         if (on && piece.mark) {
            Glass.tick(this.s.g, x + (w - 8) / 2, y + (h - 8) / 2, piece.text);
         }
      } else {
         Glass.rowCheck(this.s.g, x, y + (h - Glass.ROW_CHECK_H) / 2, w, on, usable);
      }

      if (usable) {
         this.s.add(new Ui.Hit(x, y, this.s.cx1 + 4, y + h, turn));
      }
   }

   private int controlW() {
      return this.s.cx1 - this.s.cx0 < NARROW ? NARROW_W : CONTROL_W;
   }

   private int sliderLeft(String value) {
      int x = this.s.cx1 - this.controlW();
      return Glass.SLIDER_VALUE != 0 ? x : Math.min(x, x + VALUE_W - 6 - this.font.width(value));
   }

   private void name(StyleRows.Row r, String text, int h, boolean usable, int to) {
      int in = r.under() == null || this.s.indexing() ? 0 : INDENT;
      int room = to - this.s.cx0 - in;
      if (this.s.searching()) {
         this.s.label(text, h, usable, room);
      } else {
         this.s.g.text(this.font, Ui.fit(this.font, text, room), this.s.cx0 + in, this.s.y + (h - 8) / 2, !usable ? Glass.OFF : in > 0 ? Glass.LABEL : Ui.WHITE);
      }

      boolean cut = this.font.width(text) > room;
      if (cut && this.s.hover(h) && this.s.mouseX < to) {
         this.s.tip = text;
      } else if (this.s.mouseX < to) {
         this.s.tip(KEY + r.name(), this.s.hover(h));
      }
   }

   private void undo(int y, int h, int x, Runnable back) {
      if (back == null) {
         return;
      }

      int ax = x - UNDO;
      boolean over = !this.s.covered && Glass.over(this.s.mouseX, this.s.mouseY, ax, y, Glass.ICON, h) && this.s.mouseY >= this.s.cy0 && this.s.mouseY < this.s.cy1;
      if (over) {
         this.s.g.fill(ax, y + (h - Glass.ICON) / 2, ax + Glass.ICON, y + (h + Glass.ICON) / 2, Glass.TINT);
         this.s.tip = Ui.t(KEY + "undo");
      }

      Glass.icon(this.s.g, "undo", ax, y + (h - Glass.ICON) / 2, Glass.ICON, Glass.tint(Ui.WHITE));
      this.s.add(new Ui.Hit(ax, y, ax + Glass.ICON, y + h, () -> {
         this.stopTyping();
         back.run();
      }));
   }

   private void number(StyleRows.Row r, String name, StyleFile f, StyleFile base, boolean usable) {
      if (!this.s.gate(name)) {
         return;
      }

      int h = rowH();
      if (this.s.visible(h)) {
         double hour = this.lightAt;
         int x = this.s.cx1 - this.controlW();
         boolean changed = r.changed(f, base, hour);
         boolean slides = !r.isColour() && r.kind() != StyleRows.Kind.CHECK;
         int left = slides && !r.name().equals(this.typing) ? this.sliderLeft(this.text(r, f, hour)) : x;
         this.name(r, name, h, usable, left - (changed ? UNDO : GAP));
         this.undo(this.s.y, h, left, changed ? () -> {
            this.letGo(r);
            this.set(r.undone(this.file(), MapStyles.base(), hour), true, true);
         } : null);
         if (r.isColour()) {
            this.colour(r, f, hour, x, h, usable);
         } else if (r.kind() == StyleRows.Kind.CHECK) {
            this.check(this.s.y, h, r.value(f, hour) >= 0.5, usable, () -> {
               this.set(r.with(this.file(), hour, r.value(this.file(), hour) >= 0.5 ? 0.0 : 1.0), true, true);
               this.s.rowsChanged();
            });
         } else {
            this.slider(r.name(), this.text(r, f, hour), () -> plain(r, r.value(this.file(), hour)), r.least(), r.most(), r.step(), r.value(f, hour), h, usable, v -> {
               this.letGo(r);
               this.set(r.with(this.press(r.name()), hour, v), r.live(), false);
            }, v -> {
               this.letGo(r);
               this.set(r.with(this.file(), hour, r.kind() == StyleRows.Kind.PERCENT ? v / 100.0 : v), true, true);
            });
         }
      }

      this.s.rowEnd(h);
   }

   private void letGo(StyleRows.Row r) {
      MapStyles.hold(r != null && r.part() != null ? this.lightAt : Double.NaN);
   }

   private void slider(String id, String value, Supplier<String> plain, double least, double most, double step, double now, int h, boolean usable, DoubleConsumer drag, DoubleConsumer type) {
      boolean inside = Glass.SLIDER_VALUE != 0;
      int x0 = this.s.cx1 - this.controlW();
      int x = inside ? x0 : x0 + VALUE_W;
      int w = this.s.cx1 - x;
      int y = this.s.y;
      Runnable open = () -> this.type(id, plain.get(), t -> {
         double v = number(t);
         if (!Double.isNaN(v)) {
            type.accept(v);
         }
      });
      if (this.typingHere(id, x0, this.controlW(), h)) {
         return;
      }

      int steps = (int)Math.round((most - least) / step);
      double k = Clamp.clamp((now - least) / (most - least), 0.0, 1.0);
      int mid = y + h / 2;
      Glass.sliderTrack(this.s.g, x, mid, w, usable);
      int at = x + (int)Math.round(k * (w - 1));
      if (UiPieces.SLIDER_KNOB.picture()) {
         if (usable && UiPieces.SLIDER_FILL.picture() && !inside) {
            Glass.sliderFill(this.s.g, x, mid, at - x + 1, false);
         }

         Glass.sliderKnob(this.s.g, x, w, at, mid, usable);
      } else {
         this.s.g.fill(at - 2, mid - 5, at + 3, mid + 5, UiPieces.SLIDER_KNOB.fill);
         this.s.g.fill(at - 1, mid - 4, at + 2, mid + 4, usable ? Glass.ACCENT : Glass.OFF);
      }

      int tx = inside ? x + (w - this.font.width(value)) / 2 : x - 6 - this.font.width(value);
      this.s.g.text(this.font, value, tx, y + (h - 8) / 2, !usable ? Glass.OFF : inside ? Ui.WHITE : Glass.SOFT);
      if (usable) {
         this.s.slider(x, w, h, steps + 1, i -> drag.accept(Math.round((least + i * step) * 1000.0) / 1000.0));
         this.spots.add(new Spot(id, x, Math.max(y, this.s.cy0), this.s.cx1, Math.min(y + h, this.s.cy1), false, open));
         if (!inside) {
            this.spots.add(new Spot(id, x0, Math.max(y, this.s.cy0), x - 4, Math.min(y + h, this.s.cy1), true, open));
         }
      }
   }

   private void colour(StyleRows.Row r, StyleFile f, double hour, int x, int h, boolean usable) {
      int rgb = r.rgb(f, hour);
      int w = this.controlW() - CHIP - 2;
      int y = this.s.y;
      if (!this.typingHere(r.name(), x, w, h)) {
         this.still.setX(x);
         this.still.setY(y + (h - Glass.CONTROL_H) / 2);
         this.still.setWidth(w);
         this.still.setValue(ColourMath.hex(rgb));
         this.still.setTextColor(usable ? UiPieces.EDIT_BOX.text : Glass.OFF);
         this.s.g.widget(this.still, -100, -100, 0.0F);
         if (usable) {
            this.spots.add(new Spot(r.name(), x, Math.max(y, this.s.cy0), x + w, Math.min(y + h, this.s.cy1), true, () -> this.type(r.name(), ColourMath.hex(r.rgb(this.file(), hour)), t -> {
               int to = ColourMath.parseHex(t);
               if (to != ColourMath.INVALID && to != r.rgb(this.file(), hour)) {
                  this.letGo(r);
                  this.set(r.withRgb(this.file(), hour, to), true, true);
               }
            })));
         }
      }

      int cx = this.s.cx1 - CHIP;
      int cy = y + (h - CHIP) / 2;
      boolean over = usable && this.s.hover(h) && this.s.mouseX >= cx;
      this.s.g.fill(cx, cy, cx + CHIP, cy + CHIP, (usable ? 0xFF000000 : Glass.SWATCH_OFF) | rgb);
      this.s.g.outline(cx, cy, CHIP, CHIP, over ? Ui.WHITE : Glass.OUTLINE);
      if (usable) {
         this.s.add(new Ui.Hit(cx, cy, cx + CHIP, cy + CHIP, () -> {
            StyleFile was = this.file();
            this.letGo(r);
            this.s.picker.open(rgb, cx, cy, CHIP, CHIP, this.s.width, this.s.height, to -> this.set(to == rgb ? was : r.withRgb(was, hour, to), r.live(), !this.s.picker.dragging()));
         }));
      }
   }

   private String text(StyleRows.Row r, StyleFile f, double hour) {
      double v = r.value(f, hour);
      return switch (r.kind()) {
         case PERCENT -> Ui.t(KEY + "percent", plain(r, v));
         case BLOCKS -> v == 1.0 ? Ui.t(KEY + "block") : Ui.t(KEY + "blocks", plain(r, v));
         case FROM -> side(v);
         case FLAT_FROM -> side(StyleRows.degrees(f.style().get(Style.SUN_EAST), v));
         case HEIGHT -> Ui.t(KEY + "degrees", plain(r, v));
         default -> plain(r, v);
      };
   }

   private static String side(double degrees) {
      String[] sides = {"north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west"};
      return Ui.t(KEY + "side." + sides[(int)Math.round(degrees / 45.0) % 8]);
   }

   private static String plain(StyleRows.Row r, double v) {
      boolean whole = r.kind() == StyleRows.Kind.FROM || r.kind() == StyleRows.Kind.HEIGHT;
      v = whole ? Math.rint(v) : r.kind() == StyleRows.Kind.PERCENT ? v * 100.0 : v;
      String s = String.format(Locale.ROOT, "%.3f", v).replaceAll("0+$", "");
      if (!s.endsWith(".")) {
         return s;
      }

      return whole || r.kind() == StyleRows.Kind.PERCENT || r.kind() == StyleRows.Kind.BLOCKS || r.most() > 10.0 ? s.substring(0, s.length() - 1) : s + "0";
   }

   static String hour(double hour) {
      if (hour < 0.0) {
         return Ui.t(KEY + "no_sky");
      }

      int minutes = (int)Math.round(hour * 60.0);
      return String.format(Locale.ROOT, "%d:%02d", minutes / 60, minutes % 60);
   }

   static double number(String typed) {
      String t = typed.strip().replace(',', '.').replaceAll("\\s*[%°]$", "");
      int colon = t.indexOf(':');
      try {
         double v = colon < 0 ? Double.parseDouble(t) : Integer.parseInt(t.substring(0, colon)) + Integer.parseInt(t.substring(colon + 1)) / 60.0;
         return Double.isFinite(v) ? v : Double.NaN;
      } catch (NumberFormatException e) {
         return Double.NaN;
      }
   }

   private static double[] times(StyleFile f) {
      double[] times = f.style().hours().times();
      return times.length == 0 ? new double[]{12.0} : times;
   }

   private void findHour(StyleFile f) {
      double[] times = times(f);
      if (Arrays.stream(times).anyMatch(t -> t == this.lightAt)) {
         return;
      }

      double now = Double.isNaN(this.lightAt) ? StillLight.hour(this.mc, 0, false) : this.lightAt;
      double best = times[times.length - 1];
      for (double t : times) {
         boolean nearer = Math.min(Math.abs(t - now), 24.0 - Math.abs(t - now)) < Math.min(Math.abs(best - now), 24.0 - Math.abs(best - now));
         best = t < 0.0 == now < 0.0 && (nearer || best < 0.0 && now >= 0.0) ? t : best;
      }

      this.lightAt = best;
   }

   private static double time(StyleFile f) {
      return Settings.liveTime() == Settings.OWN_TIME ? f.style().get(Style.LIVE_TIME) : Settings.liveTime() / 10.0;
   }

   private void time(double to, boolean done) {
      StyleFile f = this.file();
      if (Settings.liveTime() != Settings.OWN_TIME) {
         MapStyles.show(f.with(f.style().with(Style.LIVE_TIME, time(f))));
         Settings.liveTime(Settings.OWN_TIME);
      }

      MapStyles.hold(Double.NaN);
      f = done ? MapStyles.file() : this.press(StyleRows.HOUR);
      this.set(f.with(f.style().with(Style.LIVE_TIME, to)), true, done);
   }

   private void other(StyleRows.Row r, String name, StyleFile f, StyleFile base, boolean usable) {
      double time = time(f);
      if (r.name().equals(StyleRows.HOUR) && time < 0.0 || !this.s.gate(name)) {
         return;
      }

      int h = Math.max(rowH(), r.name().equals(StyleRows.TIME) || r.name().equals(StyleRows.WATER_KIND) ? Glass.segmentsHeight() + 2 : 0);
      if (this.s.visible(h)) {
         int x = this.s.cx1 - this.controlW();
         double was = base == null ? time : base.style().get(Style.LIVE_TIME);
         switch (r.name()) {
            case StyleRows.TIME -> {
               x = this.choice(h, usable, time < 0.0 ? 0 : 1, i -> this.time(i == 0 ? -1.0 : was >= 0.0 ? was : 12.0, true), "clock", "fixed");
               this.undo(this.s.y, h, x, time < 0.0 != was < 0.0 ? () -> this.time(was, true) : null);
            }
            case StyleRows.HOUR -> {
               this.slider(r.name(), hour(time), () -> hour(time(this.file())), 0.0, 24.0, 0.25, time, h, usable, v -> this.time(v, false), v -> this.time(Clamp.clamp(v, 0.0, 24.0), true));
               this.undo(this.s.y, h, x, was >= 0.0 && time != was ? () -> this.time(was, true) : null);
            }
            case StyleRows.LIGHT_AT -> {
               int dy = this.s.y + (h - Glass.CONTROL_H) / 2;
               this.drop(x, dy, this.controlW(), Glass.CONTROL_H, hour(this.lightAt), usable, usable && this.s.hover(h) && this.s.mouseX >= x);
               if (usable) {
                  this.s.add(new Ui.Hit(x, dy, this.s.cx1, dy + Glass.CONTROL_H, () -> this.s.list(this.hours(), this.s.cx1, dy + Glass.CONTROL_H + 1)));
               }
            }
            case StyleRows.HOURS -> this.button(h, usable, Ui.t(KEY + "hours.change"), () -> {
               this.stopTyping();
               Game.open(this.mc, new LookHours(this.s, this.s.map, this));
            });
            case StyleRows.WATER_KIND -> {
               x = this.choice(h, usable, f.style().get(Style.PLAIN_WATER) >= 0.5 ? 1 : 0, i -> {
                  this.letGo(null);
                  this.set(this.file().with(this.file().style().with(Style.PLAIN_WATER, i)), true, true);
                  this.s.rowsChanged();
               }, "clear", "game");
               this.undo(this.s.y, h, x, base != null && base.style().get(Style.PLAIN_WATER) != f.style().get(Style.PLAIN_WATER) ? () -> {
                  this.set(this.file().with(this.file().style().with(Style.PLAIN_WATER, base.style().get(Style.PLAIN_WATER))), true, true);
                  this.s.rowsChanged();
               } : null);
            }
            default -> {
            }
         }

         this.name(r, name, h, usable, x - (r.name().equals(StyleRows.LIGHT_AT) || r.name().equals(StyleRows.HOURS) ? GAP : UNDO));
      }

      this.s.rowEnd(h);
   }

   private static int right(int x) {
      return UiPieces.SWITCH.shows() ? x : x + Glass.INSET;
   }

   private List<Ui.Item> hours() {
      List<Ui.Item> items = new ArrayList<>();
      for (double t : times(this.file())) {
         items.add(Ui.Item.radio(hour(t), t == this.lightAt, () -> {
            this.stopTyping();
            this.lightAt = t;
            MapStyles.hold(t);
         }));
      }

      return items;
   }

   private int choice(int h, boolean usable, int chosen, IntConsumer pick, String... words) {
      String[] labels = Arrays.stream(words).map(w -> Ui.t(KEY + "kind." + w)).toArray(String[]::new);
      boolean[] use = new boolean[labels.length];
      Arrays.fill(use, usable);
      int x = right(this.s.cx1) - Glass.segmentsWidth(this.font, labels);
      List<Ui.Hit> made = new ArrayList<>();
      Glass.segments(this.s.g, this.font, made, x, this.s.y + (h - Glass.segmentsHeight()) / 2, labels, chosen, use, pick, this.s.mouseX, this.s.mouseY, !this.s.hover(h));
      this.s.add(made);
      return x;
   }

   private void button(int h, boolean usable, String word, Runnable does) {
      List<Ui.Hit> made = new ArrayList<>();
      int mx = this.s.hover(h) ? this.s.mouseX : -100;
      Glass.button(this.s.g, this.font, made, this.s.cx1 - this.controlW(), this.s.y + (h - Glass.CONTROL_H) / 2, this.controlW(), Glass.CONTROL_H, word, ButtonKind.NORMAL, mx, this.s.mouseY, usable ? does : null);
      this.s.add(made);
   }

   double[] times() {
      return times(this.file());
   }

   void hour(double hour, boolean add) {
      StyleFile f = this.file();
      if (add || times(f).length > 1) {
         this.set(f.with(f.style().with(add ? f.style().hours().with(hour) : f.style().hours().without(hour))), true, true);
         this.lightAt = add ? hour : this.lightAt;
      }
   }

   private void type(String id, String text, Consumer<String> done) {
      this.stopTyping();
      this.typing = id;
      this.typed = done;
      this.box.setValue(text);
      this.focus();
   }

   private boolean typingHere(String id, int x, int w, int h) {
      if (!id.equals(this.typing)) {
         return false;
      }

      this.place(x, this.s.y + (h - Glass.CONTROL_H) / 2, w);
      return true;
   }

   private void place(int x, int y, int w) {
      this.box.setX(x);
      this.box.setY(y);
      this.box.setWidth(w);
      this.box.visible = true;
      this.s.g.widget(this.box, this.s.covered ? -100 : this.s.mouseX, this.s.mouseY, this.s.partial);
   }

   private void stopTyping() {
      if (this.typing != null) {
         Consumer<String> take = this.typed;
         this.typing = null;
         this.typed = null;
         take.accept(this.box.getValue());
         this.s.setFocused(null);
      }
   }

   boolean boxAt(double x, double y) {
      return this.box.visible && y >= (this.naming != Naming.NO ? 0 : this.s.cy0) && y < this.s.cy1
         && Glass.over((int)x, (int)y, this.box.getX(), this.box.getY(), this.box.getWidth(), this.box.getHeight());
   }

   boolean click(double x, double y, int button, boolean twice) {
      this.note = null;
      this.stopTyping();
      boolean left = button == InputConstants.MOUSE_BUTTON_LEFT;
      boolean again = twice && this.before != null;
      for (Spot p : this.spots) {
         if (p.has(x, y) && (left ? p.once || again && p.id.equals(this.movedBefore) : button == InputConstants.MOUSE_BUTTON_RIGHT)) {
            if (left && !p.once) {
               this.set(this.before, true, true);
            }

            p.type.run();
            return true;
         }
      }

      this.before = null;
      return false;
   }

   boolean key(int keyCode) {
      if (this.s.getFocused() != this.box || !Keys.escape(keyCode) && !Keys.confirm(keyCode)) {
         return false;
      }

      if (this.naming != Naming.NO) {
         if (Keys.escape(keyCode)) {
            this.stopNaming();
         } else {
            this.named();
         }
      } else {
         if (Keys.escape(keyCode)) {
            this.typed = t -> {
            };
         }

         this.stopTyping();
      }

      return true;
   }

   void tourName(boolean made) {
      this.name(made ? Naming.NEW : Naming.RENAME);
   }

   void tourMake() {
      this.named();
   }

   void tourList() {
      this.s.list(this.looks(), this.s.cx1, this.s.cy0);
   }

   void tourAsk(boolean undo) {
      if (undo) {
         this.askUndo();
      } else {
         this.askDelete();
      }
   }

   void tourHours() {
      Game.open(this.mc, new LookHours(this.s, this.s.map, this));
   }

   void tourTwice() {
      this.copy();
      this.paste();
   }

   int[] tourSpot(String id) {
      for (Spot p : this.spots) {
         if (p.id.equals(id)) {
            return new int[]{p.x0, p.x1, (p.y0 + p.y1) / 2};
         }
      }

      return null;
   }
}
