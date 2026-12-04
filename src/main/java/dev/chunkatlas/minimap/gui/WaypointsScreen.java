package dev.chunkatlas.minimap.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.chunkatlas.engine.ColourMath;
import dev.chunkatlas.engine.TopLayout.Box;
import dev.chunkatlas.engine.WaypointEditorLayout;
import dev.chunkatlas.gui.ColourPicker;
import dev.chunkatlas.gui.TextBox;
import dev.chunkatlas.gui.ButtonKind;
import dev.chunkatlas.gui.Glass;
import dev.chunkatlas.gui.MapInk;
import dev.chunkatlas.gui.MapMarkers;
import dev.chunkatlas.gui.MapScreen;
import dev.chunkatlas.gui.Ui;
import dev.chunkatlas.gui.UiPieces;
import dev.chunkatlas.minimap.Config;
import dev.chunkatlas.minimap.Minimap;
import dev.chunkatlas.minimap.waypoint.Waypoint;
import dev.chunkatlas.minimap.waypoint.Waypoints;
import dev.chunkatlas.port.AtlasScreen;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Ids;
import dev.chunkatlas.port.Input;
import dev.chunkatlas.port.Keys;
import dev.chunkatlas.port.Texts;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class WaypointsScreen extends AtlasScreen {
   private static final String K = "chunkatlas.waypoints.";
   private static final int PAD = 10;
   private static final int HEADER = 28;
   private static final int FOOTER = 30;
   private static final int ROW = 22;
   private static final int CONTROL = 20;
   private static final int MAX_W = 480;
   private static final int MAX_H = 300;
   private static final int RING = 11;

   private enum Sort {
      NEAREST,
      NAME,
      NEWEST;

      String label() {
         return Ui.t(K + "sort." + this.name().toLowerCase(Locale.ROOT));
      }
   }

   private static Sort sort = Sort.NEAREST;

   private final Minecraft mc = Minecraft.getInstance();
   private final Screen parent;
   private final MapScreen map;
   private final List<Ui.Hit> hits = new ArrayList<>();
   private final List<Ui.Hit> menuHits = new ArrayList<>();
   private Waypoint selected;
   private Waypoint fresh;
   private boolean focusName;
   private boolean loading;
   private String search = "";
   private enum Menu { NONE, SORT, SETS, EDIT_SET }

   private Menu menu = Menu.NONE;
   private int scroll;
   private List<Waypoint> shown = List.of();
   private String note;
   private Waypoint deleted;

   private int x0;
   private int y0;
   private int w;
   private int h;
   private int listX;
   private int listY;
   private int listW;
   private int listH;
   private int rightX;
   private int rightY;
   private int rightW;
   private int sortX;
   private int sortW;
   private int setsX;
   private int setsW;
   private int editSetBottom;
   private int detailScroll;
   private int detailOverflow;
   private int chipY;

   private EditBox searchBox;
   private EditBox setBox;
   private EditBox name;
   private ColourPicker picker;
   private EditBox letter;
   private EditBox x;
   private EditBox y;
   private EditBox z;

   public WaypointsScreen(Screen parent) {
      this(parent, null);
   }

   public WaypointsScreen(Screen parent, Waypoint select) {
      super(Component.translatable(K + "title"));
      this.parent = parent;
      this.map = parent instanceof MapScreen m ? m : null;
      this.selected = select;
   }

   public static WaypointsScreen adding(Screen parent, int x, int y, int z, String dimension) {
      Waypoint made = Waypoints.create(x, y, z, dimension);
      WaypointsScreen screen = new WaypointsScreen(parent, made);
      screen.fresh = made;
      screen.focusName = true;
      return screen;
   }

   public static WaypointsScreen addingHere(Screen parent, Minecraft mc) {
      return adding(parent, mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ(), Ids.of(mc.level.dimension()));
   }

   @Override
   protected void init() {
      this.w = Math.min(this.width - 16, MAX_W);
      this.h = Math.min(this.height - 16, MAX_H);
      this.x0 = (this.width - this.w) / 2;
      this.y0 = (this.height - this.h) / 2;
      int body = this.y0 + HEADER;
      int inner = this.w - 2 * PAD;
      this.rightW = Math.max(150, Math.min(188, inner * 2 / 5));
      this.listW = inner - this.rightW - 14;
      this.listX = this.x0 + PAD;
      this.rightX = this.listX + this.listW + 14;
      this.rightY = body;

      this.sortW = 0;
      for (Sort s : Sort.values()) {
         this.sortW = Math.max(this.sortW, this.font.width(s.label() + " ▾") + 14);
      }

      this.sortX = this.listX + this.listW - this.sortW;
      this.searchBox = new TextBox(this.font, this.listX, body, this.listW - this.sortW - 6, CONTROL, Component.translatable(K + "search"));
      this.searchBox.setHint(Component.translatable(K + "search"));
      this.searchBox.setValue(this.search);
      this.searchBox.setResponder(s -> {
         this.search = s;
         this.scroll = 0;
         this.refill();
      });
      this.addRenderableWidget(this.searchBox);
      this.setsW = 0;
      this.setBox = new TextBox(this.font, this.x0 + PAD + this.font.width(this.title) + 10, this.y0 + 3, 110, 16, Component.translatable(K + "set.new"));
      this.setBox.setHint(Component.translatable(K + "set.new"));
      this.setBox.setMaxLength(24);
      this.setBox.visible = false;
      this.addRenderableWidget(this.setBox);
      this.listY = body + CONTROL + 4;
      this.listH = this.y0 + this.h - FOOTER - 6 - this.listY;

      int px = this.rightX;
      int pw = this.rightW;
      int y = body;
      this.letter = this.box(px, y, 26, "letter", 2);
      this.name = this.box(px + 30, y, pw - 30, "name", 32);
      y += CONTROL + 4;
      this.chipY = y;
      this.picker = new ColourPicker(this.font);
      this.addWidget(this.picker.box());
      y += CONTROL + 4;
      y += 9;
      int third = (pw - 8) / 3;
      this.x = this.box(px, y, third, "x", 9);
      this.y = this.box(px + third + 4, y, third, "y", 5);
      this.z = this.box(px + 2 * (third + 4), y, pw - 2 * (third + 4), "z", 9);

      this.refill();
      this.load();
      if (this.focusName) {
         this.focusName = false;
         this.setInitialFocus(this.name);
         Input.cursorToEnd(this.name);
         this.name.setHighlightPos(0);
      } else {
         this.setInitialFocus(this.searchBox);
      }
   }

   private EditBox box(int x, int y, int w, String key, int max) {
      EditBox b = new TextBox(this.font, x, y, w, CONTROL, Component.translatable(K + key));
      b.setHint(Component.translatable(K + key));
      b.setMaxLength(max);
      b.setResponder(s -> this.changed());
      return this.addRenderableWidget(b);
   }

   private String here() {
      return this.mc.level == null ? "minecraft:overworld" : Ids.of(this.mc.level.dimension());
   }

   private Double distance(Waypoint w) {
      if (this.mc.player == null) {
         return null;
      }

      double[] p = w.placeIn(this.here());
      if (p == null) {
         return null;
      }

      return Math.hypot(p[0] - this.mc.player.getX(), p[2] - this.mc.player.getZ());
   }

   private void refill() {
      String find = this.search.trim().toLowerCase(Locale.ROOT);
      List<Waypoint> list = new ArrayList<>();
      for (Waypoint w : Waypoints.all()) {
         if (w.inShownSet() && (find.isEmpty() || w.name.toLowerCase(Locale.ROOT).contains(find))) {
            list.add(w);
         }
      }

      switch (sort) {
         case NEAREST -> list.sort(Comparator.comparingDouble(w -> {
            Double d = this.distance(w);
            return d == null ? Double.MAX_VALUE : d;
         }));
         case NAME -> list.sort(Comparator.comparing(w -> w.name.toLowerCase(Locale.ROOT)));
         case NEWEST -> list.sort(Comparator.comparingLong((Waypoint w) -> w.created).reversed());
      }

      this.shown = list;
      this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll()));
   }

   private int maxScroll() {
      return Math.max(0, this.shown.size() * ROW - this.listH);
   }

   private void load() {
      this.loading = true;
      Waypoint w = this.selected;
      this.name.setValue(w == null ? "" : w.name);
      this.letter.setValue(w == null ? "" : w.initials);
      this.letter.setHint(Component.literal(w == null ? "" : Waypoint.initialsOf(w.name)));
      this.x.setValue(w == null ? "" : Integer.toString(w.x));
      this.y.setValue(w == null ? "" : Integer.toString(w.y));
      this.z.setValue(w == null ? "" : Integer.toString(w.z));
      this.loading = false;
      for (EditBox b : new EditBox[]{this.name, this.letter, this.x, this.y, this.z}) {
         b.setEditable(w != null);
      }
   }

   private void changed() {
      Waypoint w = this.selected;
      if (this.loading || w == null) {
         return;
      }

      w.name = this.name.getValue();
      w.initials = this.letter.getValue().trim().toUpperCase(Locale.ROOT);
      this.letter.setHint(Component.literal(Waypoint.initialsOf(w.name)));
      int nx = number(this.x, w.x);
      int ny = number(this.y, w.y);
      int nz = number(this.z, w.z);
      if (nx != w.x || ny != w.y || nz != w.z) {
         w.armed = false;
      }

      w.x = nx;
      w.y = ny;
      w.z = nz;
      Waypoints.save();
   }

   private static int number(EditBox box, int otherwise) {
      try {
         return Integer.parseInt(box.getValue().trim());
      } catch (NumberFormatException e) {
         return otherwise;
      }
   }

   private void select(Waypoint w) {
      this.selected = w;
      if (w != this.fresh) {
         this.fresh = null;
      }

      this.load();
      this.showOnMap(w);
   }

   private void showOnMap(Waypoint w) {
      if (this.map == null || w == null) {
         return;
      }

      int[] spot = this.freeSpot();
      this.map.centreOn(w.dimension, w.x + 0.5, w.z + 0.5, spot[0], spot[1]);
      String shown = this.map.shownDimension();
      if (shown != null && !shown.equals(w.dimension)) {
         double[] p = w.placeIn(shown);
         if (p != null) {
            this.map.centreOn(shown, p[0], p[2], spot[0], spot[1]);
         }
      }
   }

   private int[] freeSpot() {
      int left = this.x0;
      int right = this.width - (this.x0 + this.w);
      int top = this.y0;
      int bottom = this.height - (this.y0 + this.h);
      int best = Math.max(Math.max(left, right), Math.max(top, bottom));
      if (best < 40) {
         return new int[]{-1, -1};
      } else if (best == right) {
         return new int[]{this.x0 + this.w + right / 2, this.height / 2};
      } else if (best == left) {
         return new int[]{left / 2, this.height / 2};
      } else if (best == bottom) {
         return new int[]{this.width / 2, this.y0 + this.h + bottom / 2};
      } else {
         return new int[]{this.width / 2, top / 2};
      }
   }

   private boolean canTeleport(Waypoint w) {
      return w != null
         && this.mc.player != null
         && this.mc.player.connection != null
         && this.mc.player.connection.getCommands().getRoot().getChild("tp") != null;
   }

   private void teleport() {
      Waypoint w = this.selected;
      if (this.canTeleport(w)) {
         if (Waypoints.teleportCommandRefused()) {
            Texts.overlay(this.mc, Component.translatable(K + "command_refused"));
         }

         this.mc.player.connection.sendCommand(Waypoints.teleportCommand(w.x, w.y, w.z, w.dimension, w.name));
         this.onClose();
      }
   }

   private void share() {
      if (this.selected != null && this.mc.player != null) {
         this.mc.player.connection.sendChat(Waypoints.shareText(this.selected));
         this.note = Ui.t(K + "shared", this.selected.name);
      }
   }

   private void delete() {
      Waypoint w = this.selected;
      if (w != null) {
         Waypoints.remove(w);
         this.deleted = w;
         this.note = Ui.t(K + "deleted", w.name);
         this.selected = null;
         this.load();
         this.refill();
      }
   }

   private void undoDelete() {
      Waypoint w = this.deleted;
      if (w != null) {
         Waypoints.add(w);
         this.deleted = null;
         this.note = null;
         this.refill();
         this.select(w);
      }
   }

   private void addHere() {
      if (this.mc.player != null && this.mc.level != null) {
         Waypoint w = Waypoints.create(this.mc.player.getBlockX(), this.mc.player.getBlockY(), this.mc.player.getBlockZ(), this.here());
         this.fresh = w;
         this.search = "";
         this.searchBox.setValue("");
         this.refill();
         this.select(w);
         this.setFocused(this.name);
         Input.cursorToEnd(this.name);
         this.name.setHighlightPos(0);
         this.scrollTo(w);
      }
   }

   private void scrollTo(Waypoint w) {
      int i = this.shown.indexOf(w);
      if (i >= 0) {
         int top = i * ROW;
         if (top < this.scroll) {
            this.scroll = top;
         } else if (top + ROW > this.scroll + this.listH) {
            this.scroll = Math.min(this.maxScroll(), top + ROW - this.listH);
         }
      }
   }

   private void whereIStand() {
      Waypoint w = this.selected;
      if (w != null && this.mc.player != null) {
         w.x = this.mc.player.getBlockX();
         w.y = this.mc.player.getBlockY();
         w.z = this.mc.player.getBlockZ();
         w.dimension = this.here();
         w.armed = false;
         Waypoints.save();
         this.load();
         this.showOnMap(w);
      }
   }

   private void openPicker() {
      Waypoint w = this.selected;
      if (w != null) {
         this.menu = Menu.NONE;
         this.setFocused(null);
         this.picker.open(w.rgb(), this.rightX, this.chipY, this.rightW, CONTROL, this.width, this.height, rgb -> {
            w.setRgb(rgb);
            if (!this.picker.dragging()) {
               Waypoints.save();
            }
         });
      }
   }

   private void closePicker() {
      this.picker.close();
      if (this.getFocused() == this.picker.box()) {
         this.setFocused(null);
      }

      Waypoints.save();
   }

   public void tourPicker() {
      this.openPicker();
   }

   public ColourPicker tourPickerWidget() {
      return this.picker;
   }

   public void tourClick(int x, int y) {
      this.onClick(x, y, InputConstants.MOUSE_BUTTON_LEFT, false);
      this.onRelease(x, y, InputConstants.MOUSE_BUTTON_LEFT);
   }

   public void tourHex(String text) {
      this.picker.box().setValue(text);
   }

   public String tourColour() {
      return this.selected == null ? "none" : ColourMath.hex(this.selected.rgb()).substring(1);
   }

   public Waypoint editing() {
      return this.selected;
   }

   @Override
   public void tick() {
      if (this.selected != null && !Waypoints.all().contains(this.selected)) {
         this.closePicker();
         this.selected = null;
         this.fresh = null;
         this.load();
         this.refill();
      }

      if (sort == Sort.NEAREST && this.mc.player != null) {
         this.refill();
      }
   }

   @Override
   protected boolean onClick(double mouseX, double mouseY, int mouseButton, boolean doubleClick) {
      if (this.picker.isOpen()) {
         if (mouseButton == InputConstants.MOUSE_BUTTON_LEFT && !this.picker.click(mouseX, mouseY)) {
            return super.onClick(mouseX, mouseY, mouseButton, doubleClick);
         }

         if (!this.picker.isOpen()) {
            this.closePicker();
         }

         return true;
      }

      if (mouseButton == InputConstants.MOUSE_BUTTON_LEFT) {
         if (this.menu != Menu.NONE) {
            this.menu = Menu.NONE;
            for (int n = this.menuHits.size() - 1; n >= 0; n--) {
               if (this.menuHits.get(n).has(mouseX, mouseY)) {
                  this.menuHits.get(n).action().run();
                  break;
               }
            }

            return true;
         }

         for (int n = this.hits.size() - 1; n >= 0; n--) {
            if (this.hits.get(n).has(mouseX, mouseY)) {
               this.hits.get(n).action().run();
               return true;
            }
         }
      }

      return super.onClick(mouseX, mouseY, mouseButton, doubleClick);
   }

   @Override
   protected boolean onDrag(double mouseX, double mouseY, int mouseButton, double dx, double dy) {
      return this.picker.drag(mouseX, mouseY) || super.onDrag(mouseX, mouseY, mouseButton, dx, dy);
   }

   @Override
   protected boolean onRelease(double mouseX, double mouseY, int mouseButton) {
      if (this.picker.release()) {
         Waypoints.save();
         return true;
      }

      return super.onRelease(mouseX, mouseY, mouseButton);
   }

   @Override
   protected boolean onScroll(double mouseX, double mouseY, double scrollX, double scrollY) {
      if (this.detailOverflow > 0 && Glass.over((int)mouseX, (int)mouseY, this.rightX, this.rightY, this.rightW, this.listY + this.listH - this.rightY)) {
         this.detailScroll = Math.max(0, Math.min(this.detailOverflow, this.detailScroll - (int)Math.round(scrollY * 12)));
         return true;
      }

      if (Glass.over((int)mouseX, (int)mouseY, this.listX, this.listY, this.listW + 8, this.listH)) {
         this.scroll = Math.max(0, Math.min(this.maxScroll(), this.scroll - (int)Math.round(scrollY * ROW)));
         return true;
      }

      return super.onScroll(mouseX, mouseY, scrollX, scrollY);
   }

   @Override
   protected boolean onKey(int keyCode, int scanCode, int modifiers) {
      if (this.picker.isOpen()) {
         if (ColourPicker.tab(keyCode)) {
            this.setFocused(this.picker.box());
            return true;
         }

         if (this.picker.key(keyCode)) {
            this.closePicker();
            return true;
         }

         return super.onKey(keyCode, scanCode, modifiers);
      }

      if (Keys.escape(keyCode)) {
         if (this.setBox.visible) {
            this.setBox.visible = false;
            this.setBox.setValue("");
            this.setFocused(null);
         } else if (this.menu != Menu.NONE) {
            this.menu = Menu.NONE;
         } else {
            this.onClose();
         }

         return true;
      }

      if (this.setBox.visible && Keys.confirm(keyCode)) {
         this.newSet();
         return true;
      }

      if (super.onKey(keyCode, scanCode, modifiers)) {
         return true;
      }

      if (Keys.confirm(keyCode)) {
         this.onClose();
         return true;
      }

      return false;
   }

   private void newSet() {
      String name = this.setBox.getValue().trim();
      this.setBox.visible = false;
      this.setBox.setValue("");
      this.setFocused(null);
      if (!name.isEmpty()) {
         this.useSet(Waypoints.sets().stream().filter(name::equalsIgnoreCase).findFirst().orElse(name));
      }
   }

   private void useSet(String name) {
      Waypoints.showSet(name);
      this.scroll = 0;
      this.refill();
      if (this.selected != null && !this.shown.contains(this.selected) && this.selected != this.fresh) {
         this.selected = null;
         this.load();
      }
   }

   @Override
   public void onClose() {
      Waypoints.save();
      Game.open(this.mc, this.parent);
   }

   @Override
   public boolean isPauseScreen() {
      return this.map != null && Ui.pausesWithMap();
   }

   @Override
   protected void drawBackground(Gfx g, int mouseX, int mouseY, float partial) {
      if (this.map == null) {
         super.drawBackground(g, mouseX, mouseY, partial);
         return;
      }

      this.map.drawUnder(g, partial);
      Waypoint w = this.selected;
      String shown = this.map.shownDimension();
      double[] p = w == null || shown == null ? null : w.placeIn(shown);
      double[] at = p == null ? null : this.map.screenOf(shown, p[0], p[2]);
      if (at != null) {
         int px = (int)Math.floor(at[0]);
         int py = (int)Math.floor(at[1]);
         MapMarkers.ring(g, px, py - MapMarkers.PIN_H / 2, RING, MapInk.INK);
         MapMarkers.ring(g, px, py - MapMarkers.PIN_H / 2, RING - 1, Glass.ACCENT);
         Double d = this.distance(w);
         if (d != null) {
            MapMarkers.tagCentred(g, this.font, Waypoints.distance(d), px, py + 9, Glass.TAG_TEXT);
         }
      }
   }

   @Override
   protected void draw(Gfx g, int mouseX, int mouseY, float partial) {
      this.hits.clear();
      boolean covered = this.menu != Menu.NONE || this.picker.isOpen();
      int x1 = this.x0 + this.w;
      int y1 = this.y0 + this.h;
      Glass.card(g, this.x0, this.y0, this.w, this.h);
      Glass.parts(g, this.x0, this.y0, this.w, this.h, this.y0 + HEADER - 6, y1 - FOOTER);

      g.text(this.font, this.title, this.x0 + PAD, this.y0 + 9, Ui.WHITE);
      int n = (int)Waypoints.all().stream().filter(Waypoint::inShownSet).count();
      if (n > 0) {
         String count = Ui.plural(K + "count", n);
         g.text(this.font, count, this.listX + this.listW - this.font.width(count), this.y0 + 9, Glass.NOTE);
      }

      this.setsX = this.x0 + PAD + this.font.width(this.title) + 10;
      String current = Waypoints.shownSet();
      String shownSet = this.font.plainSubstrByWidth(current == null ? Ui.t(K + "set.all") : current, 90) + " ▾";
      this.setsW = this.font.width(shownSet) + 14;
      this.setBox.setX(this.setsX);
      if (!this.setBox.visible) {
         Glass.button(g, this.font, this.hits, this.setsX, this.y0 + 3, this.setsW, Glass.CONTROL_H, shownSet, ButtonKind.NORMAL, mouseX, mouseY, covered ? null : () -> this.menu = Menu.SETS);
      }

      Glass.button(g, this.font, this.hits, this.sortX, this.rightY, this.sortW, CONTROL, sort.label() + " ▾", ButtonKind.NORMAL, mouseX, mouseY, () -> this.menu = Menu.SORT);
      this.drawList(g, mouseX, mouseY, covered);
      this.drawDetails(g, mouseX, mouseY, covered);

      int by = y1 - FOOTER + 5;
      String done = Ui.t("gui.done");
      int doneW = Math.max(60, this.font.width(done) + 20);
      Glass.button(g, this.font, this.hits, x1 - PAD - doneW, by, doneW, CONTROL, done, ButtonKind.MAIN, mouseX, mouseY, covered ? null : this::onClose);
      String add = Ui.t(K + "new");
      int addW = this.font.width(add) + 16;
      int addX = x1 - PAD - doneW - 6 - addW;
      Glass.button(g, this.font, this.hits, addX, by, addW, CONTROL, add, ButtonKind.GO, mouseX, mouseY, covered || this.mc.player == null ? null : this::addHere);
      if (this.note != null) {
         int nx = this.x0 + PAD;
         int room = addX - 8 - nx;
         if (this.deleted != null) {
            String undo = Ui.t(K + "undo");
            int undoW = this.font.width(undo) + 14;
            room -= undoW + 6;
            if (room > 30) {
               Glass.button(g, this.font, this.hits, nx + Math.min(room, this.font.width(this.note)) + 6, by, undoW, CONTROL, undo, ButtonKind.NORMAL, mouseX, mouseY, covered ? null : this::undoDelete);
            }
         }

         if (room > 30) {
            g.text(this.font, this.font.plainSubstrByWidth(this.note, room), nx, by + 6, Glass.LABEL);
         }
      }

      super.draw(g, mouseX, mouseY, partial);

      this.menuHits.clear();
      List<Ui.Item> items = new ArrayList<>();
      int menuX = 0;
      int menuY = 0;
      switch (this.menu) {
         case SORT -> {
            for (Sort s : Sort.values()) {
               items.add(Ui.Item.radio(s.label(), s == sort, () -> {
                  sort = s;
                  this.scroll = 0;
                  this.refill();
               }));
            }

            menuX = this.sortX + this.sortW - Glass.menuWidth(this.font, items);
            menuY = this.rightY + CONTROL + 1;
         }
         case SETS -> {
            items.add(Ui.Item.radio(Ui.t(K + "set.all"), Waypoints.shownSet() == null, () -> this.useSet(null)));
            for (String set : Waypoints.sets()) {
               items.add(Ui.Item.radio(set, set.equalsIgnoreCase(Waypoints.shownSet()), () -> this.useSet(set)));
            }

            items.add(new Ui.Item(Ui.t(K + "set.new"), null, () -> {
               this.setBox.visible = true;
               this.setBox.setValue("");
               this.setFocused(this.setBox);
            }));
            menuX = this.setsX;
            menuY = this.y0 + 3 + 17;
         }
         case EDIT_SET -> {
            Waypoint w = this.selected;
            for (String set : Waypoints.sets()) {
               items.add(Ui.Item.radio(set, w != null && set.equalsIgnoreCase(w.set), () -> {
                  if (w != null) {
                     w.set = set;
                     Waypoints.save();
                     this.refill();
                  }
               }));
            }

            menuX = this.rightX + this.rightW - Glass.menuWidth(this.font, items);
            menuY = this.editSetBottom + 1;
         }
         default -> {
         }
      }

      if (!items.isEmpty()) {
         g.layer();
         Glass.menu(g, this.font, this.menuHits, items, menuX, menuY, mouseX, mouseY);
      }

      this.picker.draw(g, mouseX, mouseY, partial);
   }

   private void drawList(Gfx g, int mouseX, int mouseY, boolean covered) {
      int lx = this.listX;
      int ly = this.listY;
      int lw = this.listW;
      int lh = this.listH;
      if (this.shown.isEmpty()) {
         String first = Ui.t(Waypoints.all().isEmpty() ? K + "empty" : "chunkatlas.search.none");
         List<FormattedCharSequence> lines = new ArrayList<>();
         if (Waypoints.all().isEmpty()) {
            lines.addAll(this.font.split(Component.translatable(K + "empty.how", Minimap.keyName("new_waypoint").getString()), lw - 16));
         }

         int th = 9 + (lines.isEmpty() ? 0 : 4 + lines.size() * 10);
         int ty = ly + Math.max(10, (lh - th) / 3);
         g.centered(this.font, first, lx + lw / 2, ty, Glass.LABEL);
         ty += 13;
         for (FormattedCharSequence line : lines) {
            g.centered(this.font, line, lx + lw / 2, ty, Glass.NOTE);
            ty += 10;
         }

         return;
      }

      boolean inList = !covered && Glass.over(mouseX, mouseY, lx, ly, lw, lh);
      int first = Math.max(0, this.scroll / ROW);
      int last = Math.min(this.shown.size(), (this.scroll + lh) / ROW + 1);
      g.scissor(lx, ly, lx + lw, ly + lh);
      for (int i = first; i < last; i++) {
         Waypoint w = this.shown.get(i);
         int ry = ly + i * ROW - this.scroll;
         boolean picked = w == this.selected;
         boolean hover = inList && mouseY >= ry && mouseY < ry + ROW;
         if (picked) {
            g.fill(lx, ry, lx + lw, ry + ROW, Glass.HOT);
            g.fill(lx, ry, lx + 2, ry + ROW, Glass.ACCENT);
         } else if (hover) {
            g.fill(lx, ry, lx + lw, ry + ROW, Glass.TINT);
         }

         int alpha = w.visible ? 0xFF : 0x70;
         int text = w.visible ? Ui.WHITE : Glass.OFF;
         int soft = w.visible ? Glass.NOTE : Glass.OFF;
         MapMarkers.pin(g, this.font, lx + 10, ry + 18, w, alpha);

         int eyeX = lx + lw - 16;
         this.eye(g, eyeX, ry + 8, w.visible, hover && mouseX >= eyeX - 4);
         Double d = this.distance(w);
         String far = d == null ? "" : Waypoints.distance(d);
         int farW = this.font.width(far);
         g.text(this.font, far, eyeX - 6 - farW, ry + 7, soft);

         int tx = lx + 22;
         int room = eyeX - 6 - farW - 6 - tx;
         String shownName = this.font.width(w.name) <= room ? w.name : this.font.plainSubstrByWidth(w.name, Math.max(10, room - this.font.width("…"))) + "…";
         g.text(this.font, shownName, tx, ry + 3, text);
         List<String> parts = new ArrayList<>();
         if (!Config.get().hideCoordinates) {
            parts.add(w.x + " " + w.y + " " + w.z);
         }

         if (w.death) {
            String ago = Ui.ago(w.created / 1000L);
            if (!ago.isEmpty()) {
               parts.add(ago);
            }
         } else if (!w.dimension.equals(this.here())) {
            parts.add(Ui.dimension(w.dimension));
         }

         String where = String.join(" · ", parts);

         where = this.font.plainSubstrByWidth(where, Math.max(10, room - (w.type == Waypoint.Type.GLOBAL ? 11 : 0)));
         g.text(this.font, where, tx, ry + 12, soft);
         if (w.type == Waypoint.Type.GLOBAL) {
            this.globe(g, tx + this.font.width(where) + 4, ry + 12, soft);
         }

         if (!covered) {
            int top = Math.max(ry, ly);
            int bottom = Math.min(ry + ROW, ly + lh);
            if (bottom > top) {
               this.hits.add(new Ui.Hit(lx, top, eyeX - 4, bottom, () -> this.select(w)));
               this.hits.add(new Ui.Hit(eyeX - 4, top, lx + lw, bottom, () -> {
                  w.visible = !w.visible;
                  Waypoints.save();
               }));
            }
         }
      }

      g.unscissor();
      int max = this.maxScroll();
      if (max > 0) {
         int sx = lx + lw + 4;
         int knob = Math.max(12, lh * lh / Math.max(1, this.shown.size() * ROW));
         int at = ly + (lh - knob) * this.scroll / max;
         Glass.scrollbar(g, sx, ly, lh, at, knob, false);
      }
   }

   private void eye(Gfx g, int x, int y, boolean open, boolean hover) {
      int c = hover ? Ui.WHITE : (open ? Glass.SOFT : Glass.OFF);
      if (open) {
         g.fill(x + 2, y, x + 7, y + 1, c);
         g.fill(x + 1, y + 1, x + 2, y + 2, c);
         g.fill(x + 7, y + 1, x + 8, y + 2, c);
         g.fill(x, y + 2, x + 1, y + 3, c);
         g.fill(x + 8, y + 2, x + 9, y + 3, c);
         g.fill(x + 3, y + 1, x + 6, y + 4, c);
         g.fill(x + 1, y + 3, x + 2, y + 4, c);
         g.fill(x + 7, y + 3, x + 8, y + 4, c);
         g.fill(x + 2, y + 4, x + 7, y + 5, c);
      } else {
         g.fill(x, y + 2, x + 1, y + 3, c);
         g.fill(x + 8, y + 2, x + 9, y + 3, c);
         g.fill(x + 1, y + 3, x + 2, y + 4, c);
         g.fill(x + 7, y + 3, x + 8, y + 4, c);
         g.fill(x + 2, y + 4, x + 7, y + 5, c);
      }
   }

   private void globe(Gfx g, int x, int y, int c) {
      g.fill(x + 2, y, x + 5, y + 1, c);
      g.fill(x + 1, y + 1, x + 2, y + 2, c);
      g.fill(x + 3, y + 1, x + 4, y + 2, c);
      g.fill(x + 5, y + 1, x + 6, y + 2, c);
      g.fill(x, y + 2, x + 1, y + 5, c);
      g.fill(x + 3, y + 2, x + 4, y + 3, c);
      g.fill(x + 6, y + 2, x + 7, y + 5, c);
      g.fill(x, y + 3, x + 7, y + 4, c);
      g.fill(x + 3, y + 4, x + 4, y + 5, c);
      g.fill(x + 1, y + 5, x + 2, y + 6, c);
      g.fill(x + 3, y + 5, x + 4, y + 6, c);
      g.fill(x + 5, y + 5, x + 6, y + 6, c);
      g.fill(x + 2, y + 6, x + 5, y + 7, c);
   }

   private void drawDetails(Gfx g, int mouseX, int mouseY, boolean covered) {
      Waypoint w = this.selected;
      boolean any = w != null;
      int px = this.rightX;
      int pw = this.rightW;

      int colour = any ? w.rgb() : 0;
      boolean chipHover = any && !covered && Glass.over(mouseX, mouseY, px, this.chipY, pw, CONTROL);
      g.fill(px, this.chipY, px + pw, this.chipY + CONTROL, (any ? 0xFF000000 : Glass.SWATCH_OFF) | colour);
      g.outline(px, this.chipY, pw, CONTROL, chipHover ? Ui.WHITE : (any ? Glass.OUTLINE : Glass.FAINT));
      if (any) {
         String code = ColourMath.hex(colour);
         boolean light = (colour >> 16 & 0xFF) * 3 + (colour >> 8 & 0xFF) * 6 + (colour & 0xFF) > 1280;
         g.text(this.font, code, px + (pw - this.font.width(code)) / 2, this.chipY + (CONTROL - 8) / 2, light ? MapInk.INK : MapInk.EDGE, !light);
         if (!covered) {
            this.hits.add(new Ui.Hit(px, this.chipY, px + pw, this.chipY + CONTROL, this::openPicker));
         }
      }

      int y = this.chipY + CONTROL + 4;
      int third = (pw - 8) / 3;
      g.text(this.font, Ui.t(K + "x"), px, y, Glass.NOTE);
      g.text(this.font, Ui.t(K + "y"), px + third + 4, y, Glass.NOTE);
      g.text(this.font, Ui.t(K + "z"), px + 2 * (third + 4), y, Glass.NOTE);
      y += 9 + CONTROL + 4;
      String[] ticks = {Ui.t(K + "show_map"), Ui.t(K + "show_world"), Ui.t(K + "show_every"), Ui.t(K + "temporary")};
      int[] tickW = new int[ticks.length];
      for (int i = 0; i < ticks.length; i++) {
         tickW[i] = 12 + this.font.width(ticks[i]);
      }

      boolean move = w == null || w != this.fresh;
      String moveText = Ui.t(K + "move_here");
      int moveW = move ? this.font.width(moveText) + 14 : 0;
      WaypointEditorLayout.Result lay = WaypointEditorLayout.layout(px, pw, y, this.y0 + this.h - FOOTER - 4, moveW, tickW, this.detailScroll);
      this.detailOverflow = lay.overflow();
      this.detailScroll = Math.min(this.detailScroll, lay.overflow());
      Box set = lay.of(WaypointEditorLayout.SET);
      if (set != null) {
         this.editSetBottom = set.bottom();
         String setText = this.font.plainSubstrByWidth(Ui.t(K + "set") + ": " + (any ? w.set : ""), set.w() - 20) + " ▾";
         Glass.button(g, this.font, this.hits, set.x(), set.y(), set.w(), set.h(), setText, ButtonKind.NORMAL, mouseX, mouseY, any && !covered ? () -> this.menu = Menu.EDIT_SET : null);
      }

      Box here = lay.of(WaypointEditorLayout.MOVE);
      if (here != null) {
         Glass.button(g, this.font, this.hits, here.x(), here.y(), here.w(), here.h(), moveText, ButtonKind.NORMAL, mouseX, mouseY, any && !covered && this.mc.player != null ? this::whereIStand : null);
      }

      Runnable[] flips = {
         () -> w.visible = !w.visible,
         () -> w.inWorld = !w.inWorld,
         () -> w.type = w.type == Waypoint.Type.GLOBAL ? Waypoint.Type.LOCAL : Waypoint.Type.GLOBAL,
         () -> w.temporary = !w.temporary
      };
      boolean[] on = {any && w.visible, any && w.inWorld, any && w.type == Waypoint.Type.GLOBAL, any && w.temporary};
      for (int i = 0; i < ticks.length; i++) {
         Box t = lay.of(WaypointEditorLayout.TICK + i);
         if (t != null) {
            Runnable flip = flips[i];
            Glass.check(g, this.font, this.hits, t.x(), t.y(), ticks[i], on[i], any && !covered ? () -> {
               flip.run();
               Waypoints.save();
            } : null);
         }
      }

      Box tp = lay.of(WaypointEditorLayout.TELEPORT);
      if (tp != null) {
         Glass.button(g, this.font, this.hits, tp.x(), tp.y(), tp.w(), tp.h(), Ui.t(K + "teleport"), ButtonKind.NORMAL, mouseX, mouseY, !covered && this.canTeleport(w) ? this::teleport : null);
      }

      Box sh = lay.of(WaypointEditorLayout.SHARE);
      if (sh != null) {
         Glass.button(g, this.font, this.hits, sh.x(), sh.y(), sh.w(), sh.h(), Ui.t(K + "share"), ButtonKind.NORMAL, mouseX, mouseY, any && !covered && this.mc.player != null ? this::share : null);
      }

      Box del = lay.of(WaypointEditorLayout.DELETE);
      if (del != null) {
         Glass.button(g, this.font, this.hits, del.x(), del.y(), del.w(), del.h(), Ui.t(K + "delete"), ButtonKind.DANGER, mouseX, mouseY, any && !covered ? this::delete : null);
      }
   }
}
