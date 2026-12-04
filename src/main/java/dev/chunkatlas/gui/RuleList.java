package dev.chunkatlas.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.chunkatlas.engine.ChunkContents;
import dev.chunkatlas.engine.ChunkFilter;
import dev.chunkatlas.engine.ChunkTags;
import dev.chunkatlas.engine.RuleIds;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Reg;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;

final class RuleList {
   static final int H = RulePanel.CTRL;
   static final int ROW = RulePanel.ROW;
   static final int GAP = 3;
   private static final int CARD_PAD = 4;
   private static final int CARD_EDGE = 6;
   private static final int SUGGEST_ROW = 12;
   private static final int SUGGEST_MAX = 6;
   private final Minecraft mc = Minecraft.getInstance();
   private final Font font;
   private final Runnable onChange;
   private final List<ChunkFilter.Field> fields = new ArrayList<>();
   private final boolean hasSpawn;
   private final boolean canLookInside;
   private final Map<ChunkFilter.Field, List<RuleList.Suggestion>> names = new EnumMap<>(ChunkFilter.Field.class);
   private final List<Object> items = new ArrayList<>();
   boolean matchAll = true;
   boolean dirty;
   private int left;
   private int width;
   private int matchY;
   private int addY;
   private int top;
   private int bottom;
   private RuleList.Row menuRow;
   private boolean menuOp;
   private boolean menuMatch;
   private RuleList.Group menuGroup;
   private int[] menuAt;
   private RuleList.Row suggesting;
   private List<RuleList.Suggestion> shown = List.of();
   private int highlighted;

   RuleList(Font font, boolean hasSpawn, boolean hasPlayer, int worldDataVersion, Runnable onChange) {
      this.font = font;
      this.onChange = onChange;
      this.hasSpawn = hasSpawn;
      this.canLookInside = worldDataVersion <= 0 || worldDataVersion >= ChunkContents.NAMED_BLOCKS_SINCE;
      for (ChunkFilter.Field f : ChunkFilter.Field.values()) {
         if ((f != ChunkFilter.Field.DISTANCE_SPAWN || hasSpawn) && (f != ChunkFilter.Field.DISTANCE_PLAYER || hasPlayer) && (!f.deep() || this.canLookInside)) {
            this.fields.add(f);
         }
      }

      if (this.canLookInside) {
         this.names.put(ChunkFilter.Field.BLOCK, this.blockNames());
         this.names.put(ChunkFilter.Field.BIOME, this.worldNames(Registries.BIOME, RuleIds.VANILLA_BIOMES, false));
         this.names.put(ChunkFilter.Field.STRUCTURE, this.worldNames(Registries.STRUCTURE, RuleIds.VANILLA_STRUCTURES, true));
         this.names.put(ChunkFilter.Field.MOBS, this.entityNames());
      }
   }

   private boolean named(ChunkFilter.Field field) {
      return field.deep() || field == ChunkFilter.Field.MOBS && this.canLookInside;
   }

   private boolean oldTyped(RuleList.Row r) {
      return r.field == ChunkFilter.Field.MOBS && !this.canLookInside && !r.id.isEmpty();
   }

   boolean canLookInside() {
      return this.canLookInside;
   }

   void load(ChunkFilter filter) {
      this.items.clear();
      ChunkFilter start = filter == null ? ChunkFilter.empty() : filter;
      this.matchAll = start.matchAll();
      Map<Integer, RuleList.Group> groups = new LinkedHashMap<>();
      for (ChunkFilter.Condition c : start.conditions()) {
         RuleList.Row row = this.row(c);
         if (c.group() == 0) {
            this.items.add(row);
         } else {
            groups.computeIfAbsent(c.group(), k -> {
               RuleList.Group g = new RuleList.Group();
               g.mode = start.groupMode(c.group());
               this.items.add(g);
               return g;
            }).rows.add(row);
         }
      }

      if (this.items.isEmpty()) {
         this.items.add(RuleList.Row.blank(ChunkFilter.Field.TIME_PLAYED));
      }

      this.dirty = true;
   }

   private RuleList.Row row(ChunkFilter.Condition c) {
      RuleList.Row row = new RuleList.Row(c.field(), c.op(), c.field().takesNumber(c.op()) ? Long.toString(c.value()) : "");
      row.id = c.id();
      row.idText = this.named(c.field()) ? c.id() : "";
      if (c.field() == ChunkFilter.Field.NBT) {
         row.text = c.text();
      }

      return row;
   }

   List<RuleList.Row> rows() {
      List<RuleList.Row> out = new ArrayList<>();
      for (Object it : this.items) {
         if (it instanceof RuleList.Row r) {
            out.add(r);
         } else if (it instanceof RuleList.Group g) {
            out.addAll(g.rows);
         }
      }

      return out;
   }

   int size() {
      return this.rows().size();
   }

   boolean canAdd() {
      return this.size() < ChunkFilter.MAX_CONDITIONS;
   }

   ChunkFilter filter(int buffer) {
      List<ChunkFilter.Condition> list = new ArrayList<>();
      List<ChunkFilter.GroupMode> modes = new ArrayList<>();
      int group = 0;
      for (Object it : this.items) {
         if (it instanceof RuleList.Row r) {
            ChunkFilter.Condition c = r.condition(0);
            if (c != null) {
               list.add(c);
            }
         } else if (it instanceof RuleList.Group g) {
            group++;
            modes.add(g.mode);
            for (RuleList.Row r : g.rows) {
               ChunkFilter.Condition c = r.condition(group);
               if (c != null) {
                  list.add(c);
               }
            }
         }
      }

      return new ChunkFilter(list, this.matchAll, 0, buffer, modes);
   }

   String note() {
      for (RuleList.Row r : this.rows()) {
         if (this.named(r.field) && !r.id.isEmpty() && !this.known(r.field, r.id)) {
            return Ui.t("chunkatlas.rules.unknown", r.idText.trim());
         }
      }

      return null;
   }

   void build(Consumer<EditBox> add) {
      this.dirty = false;
      this.suggesting = null;
      this.shown = List.of();
      for (RuleList.Row row : this.rows()) {
         row.numberBox = null;
         row.nameBox = null;
         if (RuleList.hasValue(row.field, row.op)) {
            boolean tag = row.field == ChunkFilter.Field.NBT;
            EditBox box = new TextBox(this.font, 0, 0, 40, H, Component.translatable("chunkatlas.filter.number.narration"));
            box.setMaxLength(tag ? 100 : 9);
            box.setValue(row.text);
            box.setHint(Component.translatable("chunkatlas.filter.value_hint"));
            if (tag) {
               box.setTextColor(row.valueOk() ? Ui.WHITE : Ui.YELLOW);
            }

            box.setResponder(text -> {
               if (tag) {
                  row.text = text;
                  box.setTextColor(row.valueOk() ? Ui.WHITE : Ui.YELLOW);
                  this.onChange.run();
                  return;
               }

               String digits = (row.field.signed() && text.startsWith("-") ? "-" : "") + text.replaceAll("[^0-9]", "");
               if (!digits.equals(text)) {
                  box.setValue(digits);
                  return;
               }

               if (!digits.equals(row.text)) {
                  row.text = digits;
                  this.onChange.run();
               }
            });
            row.numberBox = box;
            add.accept(box);
         }

         if (this.named(row.field)) {
            EditBox name = new TextBox(this.font, 0, 0, 60, H, Component.translatable(row.field.langKey()));
            name.setMaxLength(100);
            name.setValue(row.idText);
            name.setHint(Component.translatable("chunkatlas.rules.hint." + row.field.key()));
            name.setResponder(text -> {
               row.idText = text;
               String was = row.id;
               row.id = this.resolve(row.field, text);
               this.suggesting = row;
               this.suggest();
               if (!was.equals(row.id)) {
                  this.onChange.run();
               }
            });
            row.nameBox = name;
            add.accept(name);
         }
      }
   }

   int layout(int x, int y, int w, int top, int bottom) {
      this.left = x;
      this.width = w;
      this.top = top;
      this.bottom = bottom;
      int cy = y;
      this.matchY = cy;
      cy += ROW;
      for (Object it : this.items) {
         if (it instanceof RuleList.Row r) {
            this.place(r, x, cy, w);
            cy += this.rowHeight(r);
         } else if (it instanceof RuleList.Group g) {
            g.x = x;
            g.y = cy;
            g.w = w;
            cy += CARD_PAD + H + 2;
            for (RuleList.Row r : g.rows) {
               this.place(r, x + CARD_EDGE, cy, w - CARD_EDGE - CARD_PAD);
               cy += this.rowHeight(r);
            }

            g.addY = cy;
            cy += H + CARD_PAD;
            g.h = cy - g.y;
            cy += GAP + 1;
         }
      }

      this.addY = cy;
      cy += ROW;
      return cy - y;
   }

   private void place(RuleList.Row r, int x, int y, int w) {
      r.x = x;
      r.y = y;
      r.w = w;
      r.shown = y >= this.top && y + this.rowHeight(r) - ROW + H <= this.bottom;
      int[] geo = this.geometry(r);
      if (r.numberBox != null) {
         r.numberBox.setX(geo[4]);
         r.numberBox.setY(y + geo[10]);
         r.numberBox.setWidth(geo[5]);
         r.numberBox.visible = r.shown;
      }

      if (r.nameBox != null) {
         r.nameBox.setX(geo[6]);
         r.nameBox.setY(y + geo[9]);
         r.nameBox.setWidth(geo[7]);
         r.nameBox.visible = r.shown;
      }
   }

   private int rowHeight(RuleList.Row r) {
      return r.field == ChunkFilter.Field.NBT && this.geometry(r)[11] > 1 ? 2 * ROW : ROW;
   }

   private int[] geometry(RuleList.Row r) {
      int fieldW = Math.max(56, Math.min(84, r.w * 36 / 100));
      int opW = 22;
      if (r.field == ChunkFilter.Field.NBT) {
         opW = Math.max(opW, this.font.width(Ui.t(ChunkFilter.opKey(r.field, r.op))) + 12);
      } else {
         for (ChunkFilter.Op op : r.field.ops()) {
            opW = Math.max(opW, this.font.width(Ui.t(ChunkFilter.opKey(r.field, op))) + 12);
         }
      }

      opW = Math.min(opW, 64);
      int fx = r.x;
      int ox = fx + fieldW + GAP;
      int vx = ox + opW + GAP;
      int removeX = r.x + r.w - H;
      int vw = Math.max(24, removeX - GAP - vx);
      int numX = 0;
      int numW = 0;
      int nameX = 0;
      int nameW = 0;
      int nameDy = 0;
      int numDy = 0;
      int lines = 1;
      if (r.field == ChunkFilter.Field.NBT) {
         int[] p = RuleList.tagRow(r.w, fieldW, opW, RuleList.hasValue(r.field, r.op));
         nameX = r.x + p[0];
         nameW = p[1];
         nameDy = p[2] * ROW;
         numX = r.x + p[3];
         numW = p[4];
         numDy = p[5] * ROW;
         lines = p[6];
      } else if (this.named(r.field) || this.oldTyped(r)) {
         if (r.field.takesNumber(r.op)) {
            numX = vx;
            numW = Math.min(30, vw / 3);
            nameX = vx + numW + GAP;
            nameW = Math.max(20, vw - numW - GAP);
         } else {
            nameX = vx;
            nameW = vw;
         }
      } else if (!r.field.flag()) {
         numX = vx;
         numW = vw;
      }

      return new int[]{fx, fieldW, ox, opW, numX, numW, nameX, nameW, removeX, nameDy, numDy, lines};
   }

   static final int TAG_PATH_MIN = 60;
   static final int TAG_VALUE_MIN = 24;

   static int[] tagRow(int w, int fieldW, int opW, boolean hasValue) {
      int vx = fieldW + GAP + opW + GAP;
      int avail = w - H - GAP - vx;
      if (hasValue && avail >= TAG_PATH_MIN + GAP + 40) {
         int valueW = Math.min(Math.max(40, avail * 2 / 5), avail - GAP - TAG_PATH_MIN);
         int pathW = avail - GAP - valueW;
         return new int[]{vx, pathW, 0, vx + pathW + GAP, valueW, 0, 1};
      }

      if (avail >= TAG_PATH_MIN) {
         return hasValue ? new int[]{vx, avail, 0, vx, avail, 1, 2} : new int[]{vx, avail, 0, 0, 0, 0, 1};
      }

      if (!hasValue) {
         return new int[]{0, w, 1, 0, 0, 0, 2};
      }

      int valueW = Math.max(TAG_VALUE_MIN, Math.min(w * 2 / 5, w - GAP - TAG_PATH_MIN));
      int pathW = w - GAP - valueW;
      return new int[]{0, pathW, 1, pathW + GAP, valueW, 1, 2};
   }

   void draw(Gfx g, List<Ui.Hit> hits, int mouseX, int mouseY) {
      int mx = this.overlayOpen() ? -1000 : mouseX;
      int my = this.overlayOpen() ? -1000 : mouseY;
      List<Ui.Hit> none = new ArrayList<>();
      boolean matchShown = this.matchY >= this.top && this.matchY + H <= this.bottom;
      List<Ui.Hit> mh = matchShown ? hits : none;
      String lead = Ui.t("chunkatlas.filter.match.lead");
      g.text(this.font, lead, this.left, this.matchY + (H - 8) / 2, Ui.WHITE);
      String all = Ui.t("chunkatlas.filter.match.all");
      String any = Ui.t("chunkatlas.filter.match.any");
      int dw = Math.max(this.font.width(all), this.font.width(any)) + 20;
      int dx = this.left + this.font.width(lead) + 5;
      RulePanel.dropdown(g, this.font, mh, dx, this.matchY, dw, this.matchAll ? all : any, mx, my, () -> {
         this.closeOverlays();
         this.menuMatch = true;
         this.menuAt = new int[]{dx, this.matchY};
      });
      g.text(this.font, Ui.t("chunkatlas.filter.match.of_them"), dx + dw + 5, this.matchY + (H - 8) / 2, Ui.WHITE);

      for (Object it : this.items) {
         if (it instanceof RuleList.Row r) {
            this.drawRow(g, r.shown ? hits : none, r, mx, my, this.size() > 1);
         } else if (it instanceof RuleList.Group grp) {
            UiPieces.ROW.draw(g, grp.x, grp.y, grp.w, grp.h);
            g.fill(grp.x, grp.y, grp.x + 2, grp.y + grp.h, Glass.ACCENT);
            int hy = grp.y + CARD_PAD;
            boolean headShown = hy >= this.top && hy + H <= this.bottom;
            int mw = this.font.width(Ui.t("chunkatlas.filter.group.none")) + 20;
            int gx = grp.x + CARD_EDGE;
            RulePanel.dropdown(g, this.font, headShown ? hits : none, gx, hy, mw, groupLabel(grp.mode), mx, my, () -> {
               this.closeOverlays();
               this.menuGroup = grp;
               this.menuAt = new int[]{gx, hy};
            });
            if (headShown && Glass.over(mx, my, gx, hy, mw, H) && !this.overlayOpen()) {
               g.tooltip(this.font, List.of(Component.translatable("chunkatlas.filter.group.tooltip")), mx, my);
            }

            Glass.button(g, this.font, headShown ? hits : none, grp.x + grp.w - CARD_PAD - 12, hy + 2, Glass.TINY_BUTTON, Glass.TINY_BUTTON, "✕", ButtonKind.NORMAL, mx, my, () -> this.removeGroup(grp));
            for (RuleList.Row r : grp.rows) {
               this.drawRow(g, r.shown ? hits : none, r, mx, my, true);
            }

            boolean addShown = grp.addY >= this.top && grp.addY + H <= this.bottom;
            String add = Ui.t("chunkatlas.filter.add");
            RulePanel.dashed(g, this.font, addShown ? hits : none, grp.x + CARD_EDGE, grp.addY, this.font.width(add) + 16, H, add, mx, my, this.canAdd() ? () -> this.addRule(grp) : null);
         }
      }

      boolean addShown = this.addY >= this.top && this.addY + H <= this.bottom;
      List<Ui.Hit> ah = addShown ? hits : none;
      String add = Ui.t("chunkatlas.filter.add");
      String group = Ui.t("chunkatlas.filter.add_group");
      int aw = this.font.width(add) + 16;
      int gw = this.font.width(group) + 16;
      RulePanel.dashed(g, this.font, ah, this.left, this.addY, aw, H, add, mx, my, this.canAdd() ? () -> this.addRule(null) : null);
      if (this.left + aw + 6 + gw <= this.left + this.width) {
         RulePanel.dashed(g, this.font, ah, this.left + aw + 6, this.addY, gw, H, group, mx, my, this.canAdd() ? this::addGroup : null);
      }
   }

   private void drawRow(Gfx g, List<Ui.Hit> hits, RuleList.Row r, int mx, int my, boolean removable) {
      int[] geo = this.geometry(r);
      RulePanel.dropdown(g, this.font, hits, geo[0], r.y, geo[1], Ui.t(r.field.langKey()), mx, my, () -> {
         this.closeOverlays();
         this.menuRow = r;
         this.menuOp = false;
         this.menuAt = new int[]{geo[0], r.y};
      });
      RulePanel.dropdown(g, this.font, hits, geo[2], r.y, geo[3], Ui.t(ChunkFilter.opKey(r.field, r.op)), mx, my, () -> {
         this.closeOverlays();
         this.menuRow = r;
         this.menuOp = true;
         this.menuAt = new int[]{geo[2], r.y};
      });
      if (r.numberBox != null && !r.field.deep() && !r.field.unit().isEmpty() && r.shown) {
         String unit = Ui.t("chunkatlas.filter.unit." + r.field.unit() + (r.text.equals("1") ? ".one" : ".many"));
         int uw = this.font.width(unit);
         if (geo[5] - uw - 8 >= 36) {
            g.text(this.font, unit, geo[4] + geo[5] - uw - 4, r.y + (H - 8) / 2, Glass.NOTE, false);
         }
      }

      if (this.oldTyped(r) && geo[7] > 20) {
         int clearW = 12;
         int textW = geo[7] - clearW - GAP;
         g.text(this.font, this.font.plainSubstrByWidth(r.id, textW), geo[6] + 2, r.y + (H - 8) / 2, Glass.NOTE, false);
         Glass.button(g, this.font, hits, geo[6] + geo[7] - clearW, r.y + (H - clearW) / 2, clearW, clearW, "✕", ButtonKind.NORMAL, mx, my, () -> {
            r.id = "";
            r.idText = "";
            this.dirty = true;
            this.onChange.run();
         });
      }

      if (r.shown && RuleList.invalid(r)) {
         if (r.nameBox != null && r.field.deep() && r.id.isEmpty()) {
            frame(g, geo[6], r.y + geo[9], geo[7], H);
         }

         if (r.numberBox != null && RuleList.hasValue(r.field, r.op) && !r.numberFilled()) {
            frame(g, geo[4], r.y + geo[10], geo[5], H);
         }
      }

      Glass.button(g, this.font, hits, geo[8], r.y, H, H, "✕", ButtonKind.NORMAL, mx, my, removable ? () -> this.remove(r) : null);
      if (r.shown && Glass.over(mx, my, geo[0], r.y, geo[1], H) && !this.overlayOpen()) {
         g.tooltip(this.font, List.of(Component.translatable(r.field.langKey() + ".tooltip")), mx, my);
      }
   }

   private static void frame(Gfx g, int x, int y, int w, int h) {
      g.fill(x, y, x + w, y + 1, Glass.WARNING);
      g.fill(x, y + h - 1, x + w, y + h, Glass.WARNING);
      g.fill(x, y, x + 1, y + h, Glass.WARNING);
      g.fill(x + w - 1, y, x + w, y + h, Glass.WARNING);
   }

   private static boolean invalid(RuleList.Row r) {
      return r.condition(0) == null && !(r.blank() && r.text.isEmpty());
   }

   boolean usable() {
      for (RuleList.Row r : this.rows()) {
         if (RuleList.invalid(r)) {
            return false;
         }
      }

      return true;
   }

   private static String groupLabel(ChunkFilter.GroupMode mode) {
      return Ui.t(mode == ChunkFilter.GroupMode.ANY ? "chunkatlas.filter.group" : "chunkatlas.filter.group." + mode.key());
   }

   private static boolean hasValue(ChunkFilter.Field field, ChunkFilter.Op op) {
      return field == ChunkFilter.Field.NBT ? op != ChunkFilter.Op.HAS && op != ChunkFilter.Op.LACKS : field.takesNumber(op);
   }

   boolean overlayOpen() {
      return this.menuRow != null || this.menuMatch || this.menuGroup != null || this.suggestionBox() != null;
   }

   void closeOverlays() {
      this.menuRow = null;
      this.menuGroup = null;
      this.menuMatch = false;
      this.shown = List.of();
   }

   void drawOverlays(Gfx g, List<Ui.Hit> overlayHits, int mouseX, int mouseY, int screenW, int screenH) {
      if (this.menuRow != null || this.menuMatch || this.menuGroup != null) {
         List<Ui.Item> items = new ArrayList<>();
         if (this.menuGroup != null) {
            RuleList.Group grp = this.menuGroup;
            for (ChunkFilter.GroupMode mode : ChunkFilter.GroupMode.values()) {
               items.add(Ui.Item.radio(groupLabel(mode), mode == grp.mode, () -> this.setGroupMode(grp, mode)));
            }
         } else if (this.menuMatch) {
            items.add(Ui.Item.radio(Ui.t("chunkatlas.filter.match.all"), this.matchAll, () -> this.setMatchAll(true)));
            items.add(Ui.Item.radio(Ui.t("chunkatlas.filter.match.any"), !this.matchAll, () -> this.setMatchAll(false)));
         } else if (this.menuOp) {
            RuleList.Row r = this.menuRow;
            for (ChunkFilter.Op op : r.field.ops()) {
               String sign = Ui.t(ChunkFilter.opKey(r.field, op));
               String words = Ui.t(ChunkFilter.opLongKey(r.field, op));
               items.add(Ui.Item.radio(sign.equals(words) ? sign : sign + "  " + words, op == r.op, () -> this.changeOp(r, op)));
            }
         } else {
            RuleList.Row r = this.menuRow;
            for (ChunkFilter.Field f : this.fields) {
               items.add(Ui.Item.radio(Ui.t(f.langKey()), f == r.field, () -> this.changeField(r, f)));
            }
         }

         int mw = Glass.menuWidth(this.font, items);
         int mh = Glass.menuHeight(items);
         int mx = Math.max(2, Math.min(this.menuAt[0], screenW - mw - 2));
         int my = this.menuAt[1] + H + 1;
         if (my + mh > screenH - 2) {
            my = Math.max(2, this.menuAt[1] - mh - 1);
         }

         g.layer();
         Glass.menu(g, this.font, overlayHits, items, mx, my, mouseX, mouseY);
         return;
      }

      this.drawSuggestions(g, mouseX, mouseY, screenW, screenH);
   }

   boolean mouseClicked(double x, double y, List<Ui.Hit> overlayHits) {
      if (this.menuRow != null || this.menuMatch || this.menuGroup != null) {
         for (Ui.Hit h : List.copyOf(overlayHits)) {
            if (h.has(x, y)) {
               h.action().run();
               this.closeMenus();
               return true;
            }
         }

         this.closeMenus();
         return true;
      }

      int[] b = this.suggestionBox();
      if (b != null && x >= b[0] && x < b[0] + b[2] && y >= b[1] && y < b[1] + b[3]) {
         int n = (int)((y - b[1] - 2) / SUGGEST_ROW);
         if (n >= 0 && n < this.shown.size()) {
            this.accept(this.shown.get(n));
         }

         return true;
      }

      return false;
   }

   boolean keyPressed(int key, int scan, int mods) {
      if ((this.menuRow != null || this.menuMatch || this.menuGroup != null) && key == InputConstants.KEY_ESCAPE) {
         this.closeMenus();
         return true;
      }

      if (this.suggestionBox() != null) {
         if (key == InputConstants.KEY_DOWN || key == InputConstants.KEY_UP) {
            int n = this.shown.size();
            this.highlighted = (this.highlighted + (key == InputConstants.KEY_DOWN ? 1 : n - 1)) % n;
            return true;
         }

         if (key == InputConstants.KEY_TAB || key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            this.accept(this.shown.get(Math.min(this.highlighted, this.shown.size() - 1)));
            return true;
         }

         if (key == InputConstants.KEY_ESCAPE) {
            this.shown = List.of();
            return true;
         }
      }

      return false;
   }

   private void closeMenus() {
      this.menuRow = null;
      this.menuMatch = false;
      this.menuGroup = null;
   }

   private void setGroupMode(RuleList.Group group, ChunkFilter.GroupMode mode) {
      if (group.mode != mode) {
         group.mode = mode;
         this.onChange.run();
      }
   }

   private void setMatchAll(boolean all) {
      if (this.matchAll != all) {
         this.matchAll = all;
         this.onChange.run();
      }
   }

   private void changeOp(RuleList.Row row, ChunkFilter.Op op) {
      if (row.op == op) {
         return;
      }

      boolean before = RuleList.hasValue(row.field, row.op);
      row.op = op;
      if (before != RuleList.hasValue(row.field, op)) {
         this.dirty = true;
      }

      this.onChange.run();
   }

   private void changeField(RuleList.Row old, ChunkFilter.Field field) {
      if (old.field == field) {
         return;
      }

      ChunkFilter.Op op = field.ops().contains(old.op) ? old.op : field.defaultOp();
      RuleList.Row now = new RuleList.Row(field, op, field.takesNumber(op) && !old.field.deep() && !field.deep() ? old.text : "");
      if (field == ChunkFilter.Field.MOBS && now.text.isEmpty()) {
         now.text = "1";
      }

      this.replace(old, now);
      this.dirty = true;
      this.onChange.run();
   }

   private void replace(RuleList.Row old, RuleList.Row now) {
      int at = this.items.indexOf(old);
      if (at >= 0) {
         this.items.set(at, now);
         return;
      }

      for (Object it : this.items) {
         if (it instanceof RuleList.Group g) {
            int n = g.rows.indexOf(old);
            if (n >= 0) {
               g.rows.set(n, now);
               return;
            }
         }
      }
   }

   private ChunkFilter.Field nextField() {
      List<RuleList.Row> rows = this.rows();
      for (ChunkFilter.Field f : this.fields) {
         if (rows.stream().noneMatch(r -> r.field == f)) {
            return f;
         }
      }

      return this.fields.get(0);
   }

   void addRule(RuleList.Group group) {
      if (!this.canAdd()) {
         return;
      }

      RuleList.Row row = RuleList.Row.blank(this.nextField());
      if (group == null) {
         this.items.add(row);
      } else {
         group.rows.add(row);
      }

      this.dirty = true;
   }

   void addGroup() {
      if (this.canAdd()) {
         RuleList.Group g = new RuleList.Group();
         g.rows.add(RuleList.Row.blank(this.nextField()));
         this.items.add(g);
         this.dirty = true;
      }
   }

   private void remove(RuleList.Row row) {
      if (this.items.remove(row)) {
         this.afterRemove();
         return;
      }

      for (Object it : this.items) {
         if (it instanceof RuleList.Group g && g.rows.remove(row)) {
            if (g.rows.isEmpty()) {
               this.items.remove(g);
            }

            this.afterRemove();
            return;
         }
      }
   }

   private void removeGroup(RuleList.Group g) {
      if (this.items.remove(g)) {
         this.afterRemove();
      }
   }

   private void afterRemove() {
      if (this.items.isEmpty()) {
         this.items.add(RuleList.Row.blank(ChunkFilter.Field.TIME_PLAYED));
      }

      this.dirty = true;
      this.onChange.run();
   }

   List<RuleList.Quick> quickPicks() {
      List<RuleList.Quick> out = new ArrayList<>();
      out.add(new RuleList.Quick("chunkatlas.filter.quick.barely_visited", new ChunkFilter.Condition(ChunkFilter.Field.TIME_PLAYED, ChunkFilter.Op.LESS, 2L)));
      out.add(new RuleList.Quick("chunkatlas.filter.quick.untouched", new ChunkFilter.Condition(ChunkFilter.Field.LAST_SAVED, ChunkFilter.Op.AT_LEAST, 30L)));
      if (this.hasSpawn) {
         out.add(new RuleList.Quick("chunkatlas.filter.quick.far", new ChunkFilter.Condition(ChunkFilter.Field.DISTANCE_SPAWN, ChunkFilter.Op.AT_LEAST, 2000L)));
      }

      out.add(new RuleList.Quick("chunkatlas.filter.quick.mobs", new ChunkFilter.Condition(ChunkFilter.Field.MOBS, ChunkFilter.Op.AT_LEAST, 50L)));
      if (this.canLookInside) {
         out.add(new RuleList.Quick("chunkatlas.rules.quick.village", new ChunkFilter.Condition(ChunkFilter.Field.STRUCTURE, ChunkFilter.Op.HAS, 0L, "#village")));
         out.add(new RuleList.Quick("chunkatlas.rules.quick.ancient_city", new ChunkFilter.Condition(ChunkFilter.Field.STRUCTURE, ChunkFilter.Op.HAS, 0L, "minecraft:ancient_city")));
         out.add(new RuleList.Quick("chunkatlas.rules.quick.diamond_ore", new ChunkFilter.Condition(ChunkFilter.Field.BLOCK, ChunkFilter.Op.HAS, 0L, "#diamond_ore")));
      }

      return out;
   }

   void quick(ChunkFilter.Condition c) {
      RuleList.Row made = this.row(c);
      RuleList.Row at = null;
      for (Object it : this.items) {
         if (it instanceof RuleList.Row r && ChunkFilter.replacedByQuick(c, r.field, r.id)) {
            at = r;
            break;
         }
      }

      if (at == null) {
         for (Object it : this.items) {
            if (it instanceof RuleList.Row r && r.blank()) {
               at = r;
               break;
            }
         }
      }

      if (at != null) {
         this.replace(at, made);
      } else if (this.canAdd()) {
         this.items.add(made);
      } else {
         return;
      }

      this.dirty = true;
      this.onChange.run();
   }

   private List<RuleList.Suggestion> blockNames() {
      List<String> ids = new ArrayList<>();
      Map<String, String> labels = new HashMap<>();
      for (String s : Reg.blockIds()) {
         if (!s.equals("minecraft:air")) {
            ids.add(s);
            labels.put(s, Reg.blockName(s));
         }
      }

      return this.suggestions(ids, true, labels);
   }

   private List<RuleList.Suggestion> entityNames() {
      List<String> ids = Reg.entityIds();
      Map<String, String> labels = new HashMap<>();
      for (String id : ids) {
         labels.put(id, capital(RuleIds.plain(id)));
      }

      return this.suggestions(ids, false, labels);
   }

   private <T> List<RuleList.Suggestion> worldNames(ResourceKey<? extends Registry<? extends T>> key, List<String> vanilla, boolean structure) {
      Set<String> ids = new LinkedHashSet<>(vanilla);
      try {
         if (this.mc.level != null) {
            ids.addAll(Reg.ids(this.mc.level.registryAccess(), key));
         }
      } catch (RuntimeException ignored) {
      }

      Map<String, String> labels = new HashMap<>();
      for (String id : ids) {
         String lang = "biome." + id.replace(':', '.');
         labels.put(id, !structure && Language.getInstance().has(lang) ? Ui.t(lang) : capital(RuleIds.plain(id)));
      }

      return this.suggestions(new ArrayList<>(ids), false, labels);
   }

   private List<RuleList.Suggestion> suggestions(List<String> ids, boolean block, Map<String, String> labels) {
      List<RuleList.Suggestion> out = new ArrayList<>();
      for (String g : RuleIds.groups(ids, block)) {
         out.add(new RuleList.Suggestion(g, Ui.t("chunkatlas.rules.group", RuleIds.plain(g))));
      }

      List<RuleList.Suggestion> rest = new ArrayList<>();
      for (String id : ids) {
         rest.add(new RuleList.Suggestion(id, labels.getOrDefault(id, capital(RuleIds.plain(id)))));
      }

      rest.sort(Comparator.comparing(RuleList.Suggestion::label, String.CASE_INSENSITIVE_ORDER));
      out.addAll(rest);
      return List.copyOf(out);
   }

   private static String capital(String s) {
      return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
   }

   private String resolve(ChunkFilter.Field field, String text) {
      if (field == ChunkFilter.Field.NBT) {
         return ChunkTags.join(ChunkTags.split(text));
      }

      String t = text.trim();
      for (RuleList.Suggestion s : this.names.getOrDefault(field, List.of())) {
         if (s.label().equalsIgnoreCase(t)) {
            return s.id();
         }
      }

      return RuleIds.normalize(t);
   }

   private boolean known(ChunkFilter.Field field, String id) {
      List<RuleList.Suggestion> list = this.names.get(field);
      return list == null || id.isEmpty() || list.stream().anyMatch(s -> s.id().equals(id));
   }

   private void suggest() {
      RuleList.Row row = this.suggesting;
      this.shown = List.of();
      this.highlighted = 0;
      if (row == null || row.nameBox == null) {
         return;
      }

      String q = row.idText.trim().toLowerCase(Locale.ROOT);
      if (q.isEmpty()) {
         return;
      }

      String qid = RuleIds.normalize(q);
      String qpath = qid.startsWith("#") ? qid.substring(1) : qid.substring(qid.indexOf(':') + 1);
      List<RuleList.Suggestion> starts = new ArrayList<>();
      List<RuleList.Suggestion> holds = new ArrayList<>();
      for (RuleList.Suggestion s : this.names.getOrDefault(row.field, List.of())) {
         String label = s.label().toLowerCase(Locale.ROOT);
         String path = s.id().substring(s.id().indexOf(':') + 1).replace("#", "");
         if (label.startsWith(q) || path.startsWith(qpath) || s.id().equals(qid)) {
            starts.add(s);
         } else if (label.contains(q) || path.contains(qpath)) {
            holds.add(s);
         }
      }

      starts.addAll(holds);
      if (starts.size() == 1 && starts.get(0).id().equals(row.id)) {
         return;
      }

      this.shown = starts.subList(0, Math.min(SUGGEST_MAX, starts.size()));
   }

   private int[] suggestionBox() {
      RuleList.Row row = this.suggesting;
      if (row == null || row.nameBox == null || this.shown.isEmpty() || !row.nameBox.isFocused() || !row.nameBox.visible) {
         return null;
      }

      EditBox box = row.nameBox;
      int h = this.shown.size() * SUGGEST_ROW + 4;
      int y = box.getY() + box.getHeight();
      int screenH = this.mc.getWindow().getGuiScaledHeight();
      if (y + h > screenH - 2) {
         y = box.getY() - h;
      }

      int w = box.getWidth();
      for (RuleList.Suggestion s : this.shown) {
         w = Math.max(w, this.font.width(s.id()) + this.font.width(s.label()) + 16);
      }

      w = Math.min(w, this.mc.getWindow().getGuiScaledWidth() - box.getX() - 2);
      return new int[]{box.getX(), y, w, h};
   }

   private void drawSuggestions(Gfx g, int mouseX, int mouseY, int screenW, int screenH) {
      int[] b = this.suggestionBox();
      if (b == null) {
         return;
      }

      g.layer();
      UiPieces.MENU.draw(g, b[0], b[1], b[2], b[3]);
      for (int n = 0; n < this.shown.size(); n++) {
         int y = b[1] + 2 + n * SUGGEST_ROW;
         boolean over = mouseX >= b[0] && mouseX < b[0] + b[2] && mouseY >= y && mouseY < y + SUGGEST_ROW;
         if (over || n == this.highlighted) {
            g.fill(b[0] + 1, y, b[0] + b[2] - 1, y + SUGGEST_ROW, Glass.HOT);
         }

         RuleList.Suggestion s = this.shown.get(n);
         String id = this.font.plainSubstrByWidth(s.id(), b[2] - 8);
         g.text(this.font, id, b[0] + 4, y + 2, RuleIds.isGroup(s.id()) ? Glass.ACCENT : Ui.WHITE);
         int lx = b[0] + 4 + this.font.width(id) + 8;
         if (lx < b[0] + b[2] - 12) {
            g.text(this.font, this.font.plainSubstrByWidth(s.label(), b[0] + b[2] - 4 - lx), lx, y + 2, Glass.LABEL);
         }
      }
   }

   private void accept(RuleList.Suggestion s) {
      RuleList.Row row = this.suggesting;
      if (row == null || row.nameBox == null) {
         return;
      }

      row.nameBox.setValue(s.id());
      row.idText = s.id();
      row.id = s.id();
      this.shown = List.of();
      this.onChange.run();
   }

   static final class Row {
      final ChunkFilter.Field field;
      ChunkFilter.Op op;
      String text;
      String id = "";
      String idText = "";
      EditBox numberBox;
      EditBox nameBox;
      int x;
      int y;
      int w;
      boolean shown;

      Row(ChunkFilter.Field field, ChunkFilter.Op op, String text) {
         this.field = field;
         this.op = op;
         this.text = text;
      }

      boolean blank() {
         return this.field.deep() ? this.id.isEmpty() : !this.field.flag() && this.text.isEmpty() && this.id.isEmpty();
      }

      ChunkFilter.Condition condition(int group) {
         long value = 0L;
         if (this.field.takesNumber(this.op)) {
            try {
               value = Long.parseLong(this.text);
            } catch (NumberFormatException e) {
               return null;
            }
         }

         if (this.field.deep() && this.id.isEmpty() || this.field == ChunkFilter.Field.NBT && ChunkTags.split(this.id).isEmpty() || !this.valueOk() || RuleList.hasValue(this.field, this.op) && this.field == ChunkFilter.Field.NBT && this.text.isEmpty()) {
            return null;
         }

         return new ChunkFilter.Condition(this.field, this.op, value, this.id, group, this.field == ChunkFilter.Field.NBT ? this.text : "");
      }

      boolean numberFilled() {
         if (this.field == ChunkFilter.Field.NBT) {
            return !this.text.isEmpty() && this.valueOk();
         }

         try {
            Long.parseLong(this.text);
            return true;
         } catch (NumberFormatException e) {
            return false;
         }
      }

      boolean valueOk() {
         if (this.field != ChunkFilter.Field.NBT || this.op != ChunkFilter.Op.LESS && this.op != ChunkFilter.Op.MORE) {
            return true;
         }

         try {
            Double.parseDouble(this.text.trim());
            return true;
         } catch (NumberFormatException e) {
            return false;
         }
      }

      static RuleList.Row blank(ChunkFilter.Field field) {
         return new RuleList.Row(field, field.defaultOp(), field == ChunkFilter.Field.MOBS ? "1" : "");
      }
   }

   static final class Group {
      final List<RuleList.Row> rows = new ArrayList<>();
      ChunkFilter.GroupMode mode = ChunkFilter.GroupMode.ANY;
      int x;
      int y;
      int w;
      int h;
      int addY;
   }

   record Quick(String key, ChunkFilter.Condition condition) {
   }

   private record Suggestion(String id, String label) {
   }
}
