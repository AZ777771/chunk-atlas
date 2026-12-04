package dev.chunkatlas.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.chunkatlas.engine.ChunkFields;
import dev.chunkatlas.engine.NbtEdit;
import dev.chunkatlas.port.AtlasScreen;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Input;
import dev.chunkatlas.port.Keys;
import dev.chunkatlas.port.Texts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class NbtScreen extends AtlasScreen {
   private static final String K = "chunkatlas.nbt.";
   private static final int ROW = 11;
   private static final int BOX_H = 16;
   private final Minecraft mc = Minecraft.getInstance();
   private final MapScreen map;
   private final String where;
   private final Map<String, Object> root;
   private final BiConsumer<Map<String, Object>, Consumer<String>> save;
   private final List<Ui.Hit> hits = new ArrayList<>();
   private final Suggest suggest;
   private final Map<String, Object> pristine;
   private final NbtScreen.Node top;
   private EditBox search;
   private EditBox name;
   private EditBox value;
   private String searchText = "";
   private NbtScreen.Node selected;
   private NbtScreen.Node adding;
   private NbtEdit.Type addType = NbtEdit.Type.INT;
   private boolean typeMenu;
   private int menuX;
   private int menuY;
   private int menuW;
   private int menuH;
   private boolean loading;
   private String problem;
   private String nameProblem;
   private boolean differs;
   private boolean differsStale = true;
   private String addProblem;
   private String addNameProblem;
   private String flash;
   private boolean saving;
   private String saveFailed;
   private long flashUntil;
   private List<NbtScreen.Row> rows = List.of();
   private int scroll;
   private int px;
   private int py;
   private int pw;
   private int ph;
   private int treeX;
   private int treeY;
   private int treeW;
   private int treeH;
   private int rightX;
   private int rightW;
   private int nameY;
   private int valueLabelY;
   private int valueY;
   private int footerY;

   private static final class Node {
      final NbtScreen.Node parent;
      Object key;
      Object value;
      final int depth;
      boolean open;
      List<NbtScreen.Node> kids;

      Node(NbtScreen.Node parent, Object key, Object value, int depth) {
         this.parent = parent;
         this.key = key;
         this.value = value;
         this.depth = depth;
      }

      boolean container() {
         return this.value instanceof Map || this.value instanceof List;
      }

      @SuppressWarnings("unchecked")
      List<NbtScreen.Node> kids() {
         if (this.kids == null) {
            this.kids = new ArrayList<>();
            if (this.value instanceof Map) {
               List<String> keys = new ArrayList<>(((Map<String, Object>)this.value).keySet());
               keys.sort(String.CASE_INSENSITIVE_ORDER);
               for (String k : keys) {
                  this.kids.add(new NbtScreen.Node(this, k, ((Map<String, Object>)this.value).get(k), this.depth + 1));
               }
            } else if (this.value instanceof List) {
               List<Object> list = (List<Object>)this.value;
               for (int i = 0; i < list.size(); i++) {
                  this.kids.add(new NbtScreen.Node(this, i, list.get(i), this.depth + 1));
               }
            }
         }

         return this.kids;
      }

      String name() {
         return String.valueOf(this.key);
      }

      String path() {
         if (this.parent == null) {
            return "";
         }

         String up = this.parent.path();
         return up.isEmpty() ? this.name() : up + "." + this.name();
      }

      boolean holds(NbtScreen.Node other) {
         for (NbtScreen.Node n = other; n != null; n = n.parent) {
            if (n == this) {
               return true;
            }
         }

         return false;
      }

      @SuppressWarnings("unchecked")
      void store() {
         if (this.parent == null) {
            return;
         }

         if (this.parent.value instanceof Map) {
            ((Map<String, Object>)this.parent.value).put((String)this.key, this.value);
         } else if (this.parent.value instanceof List) {
            ((List<Object>)this.parent.value).set((Integer)this.key, this.value);
         }
      }

      @SuppressWarnings("unchecked")
      void remove() {
         if (this.parent == null) {
            return;
         }

         if (this.parent.value instanceof Map) {
            ((Map<String, Object>)this.parent.value).remove(this.key);
         } else if (this.parent.value instanceof List) {
            ((List<Object>)this.parent.value).remove((int)(Integer)this.key);
         }

         this.parent.kids = null;
      }

      void rename(String to) {
         this.key = to;
         if (this.parent != null && this.parent.kids != null) {
            this.parent.kids.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.name(), b.name()));
         }
      }

      void refresh() {
         List<NbtScreen.Node> old = this.kids;
         this.kids = null;
         if (old == null) {
            return;
         }

         Map<Object, NbtScreen.Node> byKey = new HashMap<>();
         for (NbtScreen.Node o : old) {
            byKey.put(o.key, o);
         }

         List<NbtScreen.Node> fresh = this.kids();
         for (int i = 0; i < fresh.size(); i++) {
            NbtScreen.Node o = byKey.get(fresh.get(i).key);
            if (o != null && o.value == fresh.get(i).value) {
               fresh.set(i, o);
            }
         }
      }
   }

   private record Row(NbtScreen.Node node, String path) {
   }

   NbtScreen(MapScreen map, String where, Map<String, Object> root, BiConsumer<Map<String, Object>, Consumer<String>> save) {
      super(Component.translatable(K + "title"));
      this.map = map;
      this.where = where;
      this.root = root;
      this.pristine = NbtEdit.copy(root);
      this.save = save;
      this.suggest = new Suggest(this.font);
      this.top = new NbtScreen.Node(null, Ui.t(K + "chunk"), root, 0);
      this.top.open = true;
   }

   @Override
   protected void init() {
      this.layout();
      this.search = new TextBox(this.font, this.treeX, this.py + 22, this.treeW, BOX_H, Component.translatable(K + "search"));
      this.search.setHint(Texts.searchHint(Component.translatable(K + "search")));
      this.search.setMaxLength(100);
      this.search.setValue(this.searchText);
      this.search.setResponder(s -> {
         this.searchText = s;
         this.scroll = 0;
         this.refill();
      });
      this.addRenderableWidget(this.search);
      this.name = new TextBox(this.font, this.rightX, this.nameY, this.rightW, BOX_H, Component.translatable(K + "name"));
      this.name.setMaxLength(65535);
      this.name.setResponder(s -> this.nameEdited());
      this.addRenderableWidget(this.name);
      this.value = new TextBox(this.font, this.rightX, this.valueY, this.rightW, BOX_H, Component.translatable(K + "value"));
      this.value.setMaxLength(32767);
      this.value.setResponder(s -> this.edited());
      this.addRenderableWidget(this.value);
      this.refill();
      this.load();
      this.differsStale = true;
   }

   private void layout() {
      this.pw = Math.max(250, Math.min(430, this.width - 8 - 140));
      this.px = Glass.MARGIN;
      this.py = Glass.MARGIN;
      this.ph = this.height - 2 * Glass.MARGIN;
      this.footerY = this.py + this.ph - 6 - BOX_H;
      this.treeX = this.px + 6;
      this.treeY = this.py + 22 + BOX_H + 4;
      this.treeW = (this.pw - 20) * 11 / 20;
      this.treeH = this.footerY - 8 - this.treeY;
      this.rightX = this.treeX + this.treeW + 8;
      this.rightW = this.px + this.pw - 6 - this.rightX;
      this.nameY = this.py + 22 + 12 + 14 + 10;
      this.valueLabelY = this.py + 22 + 12 + 14;
      this.valueY = this.nameY;
   }

   private static boolean renamable(NbtScreen.Node n) {
      return n != null && n.parent != null && n.parent.value instanceof Map;
   }

   private void placeFields() {
      boolean named = this.adding != null ? this.adding.value instanceof Map : renamable(this.selected);
      boolean valued = this.adding == null || this.addType.hasValue();
      int top = this.py + 22 + 12 + 14;
      this.name.visible = named;
      this.name.setY(this.nameY);
      this.valueLabelY = named ? this.nameY + BOX_H + 4 : top;
      this.valueY = this.valueLabelY + 10;
      this.value.visible = valued;
      this.value.setY(this.valueY);
   }

   private void refill() {
      List<NbtScreen.Row> out = new ArrayList<>();
      String find = this.searchText.trim().toLowerCase(Locale.ROOT);
      if (find.isEmpty()) {
         this.walk(this.top, out);
      } else {
         this.find(this.top, find, out, 0);
      }

      this.rows = out;
      this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll()));
   }

   private void walk(NbtScreen.Node n, List<NbtScreen.Row> out) {
      out.add(new NbtScreen.Row(n, null));
      if (n.container() && n.open) {
         for (NbtScreen.Node k : n.kids()) {
            this.walk(k, out);
         }
      }
   }

   private void find(NbtScreen.Node n, String find, List<NbtScreen.Row> out, int depth) {
      if (out.size() > 400 || depth > 24) {
         return;
      }

      if (n != this.top && n.name().toLowerCase(Locale.ROOT).contains(find)) {
         String up = n.parent == null || n.parent == this.top ? "" : n.parent.path().replace(".", " › ") + " › ";
         out.add(new NbtScreen.Row(n, up));
      }

      if (n.container()) {
         for (NbtScreen.Node k : n.kids()) {
            this.find(k, find, out, depth + 1);
         }
      }
   }

   private int maxScroll() {
      return Math.max(0, this.rows.size() * ROW - this.treeH);
   }

   private void select(NbtScreen.Node n) {
      this.commitName();
      this.adding = null;
      this.typeMenu = false;
      this.selected = n;
      this.suggest.detach();
      this.load();
   }

   private void reveal() {
      for (int i = 0; i < this.rows.size(); i++) {
         if (this.rows.get(i).node() == this.selected) {
            int y = i * ROW;
            if (y < this.scroll) {
               this.scroll = y;
            } else if (y + ROW > this.scroll + this.treeH) {
               this.scroll = y + ROW - this.treeH;
            }
         }
      }
   }

   private static boolean editable(NbtScreen.Node n) {
      return n != null && !n.container() && !(n.value instanceof byte[] || n.value instanceof int[] || n.value instanceof long[]);
   }

   private void load() {
      this.loading = true;
      NbtScreen.Node n = this.selected;
      boolean editable = editable(n);
      this.value.setValue(editable ? String.valueOf(n.value) : "");
      this.value.setEditable(editable);
      this.value.setTextColor(Ui.WHITE);
      this.value.setSuggestion(null);
      Input.cursorToStart(this.value);
      boolean named = renamable(n);
      this.name.setValue(named ? n.name() : "");
      this.name.setEditable(named);
      this.name.setTextColor(Ui.WHITE);
      Input.cursorToStart(this.name);
      this.problem = null;
      this.nameProblem = null;
      this.loading = false;
      this.placeFields();
   }

   private String nameText() {
      return this.name.getValue();
   }

   private static String nameWhy(NbtEdit.Problem p) {
      return p == NbtEdit.Problem.NO_NAME ? Ui.t(K + "bad.name_empty") : Ui.t(K + "bad.name_used");
   }

   private void nameEdited() {
      if (this.loading) {
         return;
      }

      if (this.adding != null) {
         this.checkAdd();
         return;
      }

      NbtScreen.Node n = this.selected;
      this.nameProblem = null;
      if (renamable(n) && NbtEdit.renamed(n.name(), this.nameText())) {
         NbtEdit.Problem p = NbtEdit.checkName(this.parentMap(n), this.nameText());
         this.nameProblem = p == null ? null : nameWhy(p);
         if (p == null && NbtEdit.tooLong(this.nameText())) {
            this.nameProblem = Ui.t(K + "bad.name_long");
         }
      }

      this.differsStale = true;
      this.name.setTextColor(this.nameProblem == null ? Ui.WHITE : Ui.YELLOW);
   }

   @SuppressWarnings("unchecked")
   private Map<String, Object> parentMap(NbtScreen.Node n) {
      return (Map<String, Object>)n.parent.value;
   }

   private boolean renamePending() {
      NbtScreen.Node n = this.selected;
      return this.adding == null && renamable(n) && this.nameProblem == null && NbtEdit.renamed(n.name(), this.nameText());
   }

   private void commitName() {
      if (!this.renamePending()) {
         return;
      }

      NbtScreen.Node n = this.selected;
      if (NbtEdit.rename(this.parentMap(n), n.name(), this.nameText()) != null) {
         return;
      }

      n.rename(this.nameText());
      this.differsStale = true;
      this.refill();
      this.reveal();
   }

   private void startAdd() {
      NbtScreen.Node n = this.selected;
      if (n == null || !n.container()) {
         return;
      }

      this.commitName();
      this.adding = n;
      this.typeMenu = false;
      this.problem = null;
      this.nameProblem = null;
      this.suggest.detach();
      this.addType = n.value instanceof List<?> l && NbtEdit.elementType(l) != null ? NbtEdit.elementType(l) : NbtEdit.Type.INT;
      this.loading = true;
      this.name.setValue("");
      this.loading = false;
      this.chooseType(this.addType);
      this.name.setEditable(true);
      this.setFocused(n.value instanceof Map ? this.name : this.value);
   }

   private void chooseType(NbtEdit.Type t) {
      this.addType = t;
      this.typeMenu = false;
      this.loading = true;
      this.name.setTextColor(Ui.WHITE);
      this.value.setTextColor(Ui.WHITE);
      this.value.setValue(t.hasValue() && t != NbtEdit.Type.STRING ? "0" : "");
      this.value.setEditable(t.hasValue());
      this.value.setSuggestion(null);
      this.loading = false;
      this.placeFields();
      this.checkAdd();
   }

   private void cancelAdd() {
      this.adding = null;
      this.typeMenu = false;
      this.load();
   }

   private Object parseNew() {
      String s = this.value.getValue().trim();
      return switch (this.addType) {
         case BYTE -> (byte)whole(s, Byte.MIN_VALUE, Byte.MAX_VALUE, "Byte");
         case SHORT -> (short)whole(s, Short.MIN_VALUE, Short.MAX_VALUE, "Short");
         case INT -> (int)whole(s, Integer.MIN_VALUE, Integer.MAX_VALUE, "Int");
         case LONG -> whole(s, Long.MIN_VALUE, Long.MAX_VALUE, "Long");
         case FLOAT -> (float)decimal(s);
         case DOUBLE -> decimal(s);
         case STRING -> {
            if (NbtEdit.tooLong(this.value.getValue())) {
               throw new NbtScreen.Bad(Ui.t(K + "bad.value_long"));
            }

            yield this.value.getValue();
         }
         default -> this.addType.blank();
      };
   }

   private boolean checkAdd() {
      this.addProblem = null;
      this.addNameProblem = null;
      boolean ok = true;
      try {
         this.parseNew();
      } catch (NbtScreen.Bad bad) {
         this.addProblem = bad.getMessage();
         ok = false;
      }

      if (this.adding.value instanceof Map) {
         NbtEdit.Problem p = NbtEdit.checkName(this.mapOf(this.adding), this.nameText());
         if (p != null) {
            ok = false;
            this.addNameProblem = p == NbtEdit.Problem.NO_NAME ? null : nameWhy(p);
         } else if (NbtEdit.tooLong(this.nameText())) {
            ok = false;
            this.addNameProblem = Ui.t(K + "bad.name_long");
         }
      }

      this.value.setTextColor(this.addProblem == null ? Ui.WHITE : Ui.YELLOW);
      this.name.setTextColor(this.addNameProblem == null ? Ui.WHITE : Ui.YELLOW);
      return ok;
   }

   @SuppressWarnings("unchecked")
   private Map<String, Object> mapOf(NbtScreen.Node n) {
      return (Map<String, Object>)n.value;
   }

   @SuppressWarnings("unchecked")
   private void confirmAdd() {
      NbtScreen.Node to = this.adding;
      if (to == null || !this.checkAdd()) {
         return;
      }

      Object v = this.parseNew();
      NbtEdit.Problem p = to.value instanceof Map ? NbtEdit.add(this.mapOf(to), this.nameText(), v) : NbtEdit.add((List<Object>)to.value, v);
      if (p != null) {
         this.addNameProblem = p == NbtEdit.Problem.WRONG_TYPE ? Ui.t(K + "bad.type", this.typeName(NbtEdit.elementType((List<?>)to.value))) : nameWhy(p);
         return;
      }

      this.differsStale = true;
      String added = this.nameText();
      to.open = true;
      to.refresh();
      List<NbtScreen.Node> kids = to.kids();
      NbtScreen.Node fresh = to.value instanceof Map ? null : kids.get(kids.size() - 1);
      for (NbtScreen.Node k : kids) {
         if (to.value instanceof Map && k.key.equals(added)) {
            fresh = k;
         }
      }

      this.select(fresh);
      this.refill();
      this.reveal();
   }

   private String typeName(NbtEdit.Type t) {
      return Ui.t(K + "type." + t.name().toLowerCase(Locale.ROOT));
   }

   private static List<Suggest.Option> optionsFor(NbtScreen.Node n) {
      if (n == null || n.parent == null) {
         return List.of();
      }

      if (n.parent.parent == null && "Status".equals(n.key) && n.value instanceof String) {
         return Suggest.statuses();
      }

      if (n.value instanceof String) {
         NbtScreen.Node list = "Name".equals(n.key) && n.parent.key instanceof Integer ? n.parent.parent : (n.key instanceof Integer ? n.parent : null);
         if (list != null && "palette".equals(list.key) && list.parent != null) {
            if ("block_states".equals(list.parent.key) && "Name".equals(n.key)) {
               return Suggest.blocks();
            }

            if ("biomes".equals(list.parent.key) && n.key instanceof Integer) {
               return Suggest.biomes();
            }
         }

         return List.of();
      }

      return n.value instanceof Byte ? Suggest.booleans() : List.of();
   }

   private void edited() {
      NbtScreen.Node n = this.selected;
      if (this.adding != null && !this.loading) {
         this.checkAdd();
         return;
      }

      if (this.loading || n == null || !editable(n)) {
         return;
      }

      String s = this.value.getValue().trim();
      String why = null;
      Object v = null;
      try {
         Object cur = n.value;
         if (cur instanceof Byte) {
            v = (byte)whole(s, Byte.MIN_VALUE, Byte.MAX_VALUE, "Byte");
         } else if (cur instanceof Short) {
            v = (short)whole(s, Short.MIN_VALUE, Short.MAX_VALUE, "Short");
         } else if (cur instanceof Integer) {
            v = (int)whole(s, Integer.MIN_VALUE, Integer.MAX_VALUE, "Int");
         } else if (cur instanceof Long) {
            v = whole(s, Long.MIN_VALUE, Long.MAX_VALUE, "Long");
         } else if (cur instanceof Float) {
            v = (float)decimal(s);
         } else if (cur instanceof Double) {
            v = decimal(s);
         } else if (cur instanceof String) {
            v = this.value.getValue();
            if (NbtEdit.tooLong((String)v)) {
               throw new NbtScreen.Bad(Ui.t(K + "bad.value_long"));
            }

            if (n.parent.parent == null && "Status".equals(n.key) && !knownStatus((String)v)) {
               why = Ui.t(K + "bad.status");
            }
         }
      } catch (NbtScreen.Bad bad) {
         why = bad.getMessage();
      }

      this.problem = why;
      this.value.setTextColor(why == null ? Ui.WHITE : Ui.YELLOW);
      if (why == null && v != null) {
         n.value = v;
         n.store();
         this.differsStale = true;
      }

      this.suggest.edit(this.value, optionsFor(n));
   }

   private static final class Bad extends RuntimeException {
      Bad(String why) {
         super(why, null, false, false);
      }
   }

   private static long whole(String s, long min, long max, String type) {
      long v;
      try {
         v = Long.parseLong(s);
      } catch (NumberFormatException e) {
         throw new NbtScreen.Bad(Ui.t(K + "bad.whole"));
      }

      if (v < min || v > max) {
         throw new NbtScreen.Bad(Ui.t(K + "bad.range", type, Ui.count(min), Ui.count(max)));
      }

      return v;
   }

   private static double decimal(String s) {
      try {
         double d = Double.parseDouble(s);
         if (Double.isNaN(d) || Double.isInfinite(d)) {
            throw new NbtScreen.Bad(Ui.t(K + "bad.number"));
         }

         return d;
      } catch (NumberFormatException e) {
         throw new NbtScreen.Bad(Ui.t(K + "bad.number"));
      }
   }

   private static boolean knownStatus(String s) {
      String t = s.trim();
      String plain = t.substring(t.indexOf(':') + 1);
      for (String known : ChunkFields.STATUSES) {
         if (known.equals(t) || known.substring(known.indexOf(':') + 1).equals(plain)) {
            return true;
         }
      }

      return false;
   }

   private boolean differs() {
      if (this.differsStale) {
         this.differsStale = false;
         NbtScreen.Node n = this.selected;
         if (this.renamePending()) {
            String from = n.name();
            String to = this.nameText();
            NbtEdit.rename(this.parentMap(n), from, to);
            this.differs = NbtEdit.differs(this.pristine, this.root);
            NbtEdit.rename(this.parentMap(n), to, from);
         } else {
            this.differs = NbtEdit.differs(this.pristine, this.root);
         }
      }

      return this.differs;
   }

   private boolean canSave() {
      return this.adding == null && this.problem == null && this.nameProblem == null && this.differs();
   }

   private void deleteSelected() {
      NbtScreen.Node n = this.selected;
      if (n != null && n.parent != null) {
         this.nameProblem = null;
         this.loading = true;
         this.name.setValue(n.name());
         this.loading = false;
         n.remove();
         this.differsStale = true;
         this.select(n.parent);
         this.refill();
      }
   }

   private void copyPath() {
      NbtScreen.Node n = this.selected;
      if (n != null && n.parent != null) {
         this.mc.keyboardHandler.setClipboard(n.path());
         this.flash = Ui.t(K + "copied");
         this.flashUntil = System.currentTimeMillis() + 2000L;
      }
   }

   void tourSet(String key, String text) {
      for (NbtScreen.Node k : this.top.kids()) {
         if (k.name().equals(key)) {
            this.select(k);
            this.value.setValue(text);
            this.refill();
            this.reveal();
         }
      }
   }

   void tourSave() {
      this.saveNow();
   }

   private void saveNow() {
      this.commitName();
      if (this.saving || !this.canSave()) {
         return;
      }

      this.saving = true;
      this.saveFailed = null;
      this.save.accept(NbtEdit.copy(this.root), this::failed);
   }

   boolean failed(String why) {
      this.saving = false;
      if (Game.screen(this.mc) != this) {
         return false;
      }

      this.saveFailed = why;
      return true;
   }

   @Override
   public void onClose() {
      Game.open(this.mc, this.map);
   }

   @Override
   public void removed() {
      this.map.clearOutline();
   }

   @Override
   public boolean isPauseScreen() {
      return Ui.pausesWithMap();
   }

   static String type(Object v) {
      return dev.chunkatlas.engine.ChunkTags.kind(v);
   }

   private static String badge(Object v) {
      if (v instanceof Byte) return "B";
      if (v instanceof Short) return "Sh";
      if (v instanceof Integer) return "I";
      if (v instanceof Long) return "L";
      if (v instanceof Float) return "F";
      if (v instanceof Double) return "D";
      if (v instanceof String) return "S";
      if (v instanceof byte[]) return "[B]";
      if (v instanceof int[]) return "[I]";
      if (v instanceof long[]) return "[L]";
      if (v instanceof List) return "[ ]";
      if (v instanceof Map) return "{ }";
      return "?";
   }

   private static String preview(Object v) {
      if (v instanceof Map<?, ?> m) return Ui.plural(K + "tags", m.size());
      if (v instanceof List<?> l) return Ui.plural(K + "entries", l.size());
      if (v instanceof byte[] a) return Ui.plural(K + "bytes", a.length);
      if (v instanceof int[] a) return Ui.plural(K + "ints", a.length);
      if (v instanceof long[] a) return Ui.plural(K + "longs", a.length);
      if (v instanceof String s) return s.length() > 60 ? s.substring(0, 60) + "…" : s;
      return String.valueOf(v);
   }

   private static String hint(NbtScreen.Node n) {
      if (n == null || n.parent == null) {
         return "";
      }

      boolean atRoot = n.parent.parent == null;
      if (atRoot && "InhabitedTime".equals(n.key) && n.value instanceof Long t) {
         return Ui.t(K + "hint.inhabited", time(t));
      }

      if (atRoot && "LastUpdate".equals(n.key) && n.value instanceof Long t) {
         return Ui.t(K + "hint.last_update", time(t));
      }

      if (atRoot && "DataVersion".equals(n.key) && n.value instanceof Integer v) {
         return Ui.version(v);
      }

      if ("Y".equals(n.key) && n.value instanceof Byte y && n.parent.key instanceof Integer) {
         return Ui.t(K + "hint.section_y", y * 16, y * 16 + 15);
      }

      if (atRoot && ("xPos".equals(n.key) || "zPos".equals(n.key)) && n.value instanceof Integer v) {
         return Ui.t(K + "hint.pos", v * 16, v * 16 + 15);
      }

      return "";
   }

   private static String time(long ticks) {
      long sec = ticks / 20L;
      return sec >= 3600L ? sec / 3600L + " h " + sec % 3600L / 60L + " min" : sec / 60L + " min " + sec % 60L + " s";
   }

   @Override
   protected void draw(Gfx g, int mouseX, int mouseY, float partial) {
      this.map.drawUnder(g, partial);
      this.hits.clear();
      g.layer();
      Glass.card(g, this.px, this.py, this.pw, this.ph);
      String head = this.font.plainSubstrByWidth(Ui.t(K + "heading", this.where), this.pw - 12);
      Glass.parts(g, this.px, this.py, this.pw, this.ph, this.py + 19, this.footerY - 5);
      Glass.title(g, this.font, head, this.px, this.pw, this.px + 6, this.px + this.pw - 6, this.py + 7);
      this.drawTree(g, mouseX, mouseY);
      this.drawPicked(g, mouseX, mouseY);
      this.drawFooter(g, mouseX, mouseY);
      super.draw(g, mouseX, mouseY, partial);
      if ((this.adding != null ? this.addProblem : this.problem) != null && (editable(this.selected) || this.adding != null)) {
         g.outline(this.value.getX(), this.value.getY(), this.value.getWidth(), this.value.getHeight(), Ui.YELLOW);
      }

      if ((this.adding != null ? this.addNameProblem : this.nameProblem) != null && this.name.visible) {
         g.outline(this.name.getX(), this.name.getY(), this.name.getWidth(), this.name.getHeight(), Ui.YELLOW);
      }

      if (this.typeMenu && this.adding != null) {
         this.drawTypeMenu(g, mouseX, mouseY);
      }

      this.suggest.draw(g, this.width, this.height, mouseX, mouseY);
   }

   private void drawTree(Gfx g, int mouseX, int mouseY) {
      int x0 = this.treeX;
      int y0 = this.treeY;
      boolean inTree = Glass.over(mouseX, mouseY, x0, y0, this.treeW, this.treeH);
      g.scissor(x0, y0, x0 + this.treeW, y0 + this.treeH);
      boolean searching = !this.searchText.trim().isEmpty();
      for (int i = 0; i < this.rows.size(); i++) {
         int y = y0 + i * ROW - this.scroll;
         if (y + ROW < y0 || y > y0 + this.treeH) {
            continue;
         }

         NbtScreen.Row row = this.rows.get(i);
         NbtScreen.Node n = row.node();
         if (n == this.selected) {
            g.fill(x0, y, x0 + this.treeW, y + ROW, Glass.HOT);
            g.fill(x0, y, x0 + 1, y + ROW, Glass.ACCENT);
         } else if (inTree && mouseY >= y && mouseY < y + ROW) {
            g.fill(x0, y, x0 + this.treeW, y + ROW, Glass.TINT);
         }

         int x = x0 + 3 + (searching ? 0 : n.depth * 8);
         if (!searching && n.container()) {
            arrow(g, x, y + 3, n.open);
         }

         x += 7;
         String b = badge(n.value);
         int bw = this.font.width(b) + 4;
         g.fill(x, y + 1, x + bw, y + 10, NbtInk.of(n.value));
         g.text(this.font, b, x + 2, y + 2, Glass.FIELD, false);
         x += bw + 4;
         int right = x0 + this.treeW - 4;
         if (row.path() != null && !row.path().isEmpty()) {
            String p = this.font.plainSubstrByWidth(row.path(), Math.max(0, right - x - this.font.width(n.name())));
            g.text(this.font, p, x, y + 2, Glass.NOTE);
            x += this.font.width(p);
         }

         if (searching) {
            this.highlighted(g, n.name(), this.searchText.trim(), x, y + 2);
         } else {
            g.text(this.font, n.name(), x, y + 2, Ui.WHITE);
         }

         x += this.font.width(n.name()) + 6;
         if (right - x > 12) {
            g.text(this.font, this.font.plainSubstrByWidth(preview(n.value), right - x), x, y + 2, Glass.NOTE);
         }
      }

      if (this.rows.isEmpty()) {
         g.text(this.font, Ui.t(K + "none"), x0 + 4, y0 + 4, Glass.NOTE);
      }

      g.unscissor();
      int max = this.maxScroll();
      if (max > 0) {
         int track = this.treeH;
         int knob = Math.max(10, track * track / Math.max(1, this.rows.size() * ROW));
         int at = y0 + (track - knob) * this.scroll / max;
         int sx = x0 + this.treeW - 2;
         Glass.scrollbar(g, sx, y0, track, at, knob, false);
      }
   }

   private void highlighted(Gfx g, String name, String find, int x, int y) {
      int at = name.toLowerCase(Locale.ROOT).indexOf(find.toLowerCase(Locale.ROOT));
      if (at < 0) {
         g.text(this.font, name, x, y, Ui.WHITE);
         return;
      }

      String before = name.substring(0, at);
      String match = name.substring(at, at + find.length());
      String after = name.substring(at + find.length());
      g.text(this.font, before, x, y, Ui.WHITE);
      x += this.font.width(before);
      g.text(this.font, match, x, y, Glass.ACCENT);
      x += this.font.width(match);
      g.text(this.font, after, x, y, Ui.WHITE);
   }

   private static void arrow(Gfx g, int x, int y, boolean open) {
      int c = Glass.SOFT;
      if (open) {
         g.fill(x, y + 1, x + 5, y + 2, c);
         g.fill(x + 1, y + 2, x + 4, y + 3, c);
         g.fill(x + 2, y + 3, x + 3, y + 4, c);
      } else {
         g.fill(x + 1, y, x + 2, y + 5, c);
         g.fill(x + 2, y + 1, x + 3, y + 4, c);
         g.fill(x + 3, y + 2, x + 4, y + 3, c);
      }
   }

   private void drawPicked(Gfx g, int mouseX, int mouseY) {
      NbtScreen.Node n = this.selected;
      int x = this.rightX;
      int y = this.py + 22;
      int w = this.rightW;
      if (n == null) {
         for (FormattedCharSequence line : this.font.split(Component.literal(Ui.t(K + "pick")), w)) {
            g.text(this.font, line, x, y, Glass.NOTE);
            y += 10;
         }

         return;
      }

      if (this.adding != null) {
         this.drawAdd(g, mouseX, mouseY);
         return;
      }

      String name = n.name();
      String up = n.parent == null ? "" : (n.parent.parent == null ? this.top.name() : this.top.name() + " › " + n.parent.path().replace(".", " › ")) + " › ";
      int nameW = this.font.width(name);
      int room = w - nameW;
      if (this.font.width(up) > room) {
         while (!up.isEmpty() && this.font.width("…" + up) > room) {
            up = up.substring(1);
         }

         up = "…" + up;
      }

      g.text(this.font, up, x, y, Glass.NOTE);
      g.text(this.font, name, x + this.font.width(up), y, Ui.WHITE);
      y += 12;
      String b = badge(n.value);
      int bw = this.font.width(b) + 4;
      g.fill(x, y, x + bw, y + 9, NbtInk.of(n.value));
      g.text(this.font, b, x + 2, y + 1, Glass.FIELD, false);
      g.text(this.font, type(n.value), x + bw + 4, y + 1, Glass.LABEL);
      y += 14;
      if (this.name.visible) {
         g.text(this.font, Ui.t(K + "name"), x, y, Glass.LABEL);
      }

      g.text(this.font, Ui.t(K + "value"), x, this.valueLabelY, Glass.LABEL);
      y = this.valueY + BOX_H + 3;
      String bad = this.nameProblem != null ? this.nameProblem : this.problem;
      String note = bad != null ? bad : editable(n) ? hint(n) : preview(n.value);
      y = this.note(g, note, bad != null, x, y, w);
      y = Math.max(y + 4, this.valueY + BOX_H + 26);
      boolean real = n.parent != null;
      int bw2 = (w - 4) / 2;
      Glass.button(g, this.font, this.hits, x, y, bw2, BOX_H, Ui.t(K + "add"), ButtonKind.GO, mouseX, mouseY, n.container() && !this.saving ? this::startAdd : null);
      Glass.button(g, this.font, this.hits, x + bw2 + 4, y, w - bw2 - 4, BOX_H, Ui.t(K + "copy_path"), ButtonKind.NORMAL, mouseX, mouseY, real ? this::copyPath : null);
      Glass.button(g, this.font, this.hits, x, y + BOX_H + 4, w, BOX_H, Ui.t(K + "delete"), ButtonKind.DANGER, mouseX, mouseY, real && !this.saving ? this::deleteSelected : null);
   }

   private int note(Gfx g, String text, boolean bad, int x, int y, int w) {
      for (FormattedCharSequence line : this.font.split(Component.literal(text), w)) {
         g.text(this.font, line, x, y, bad ? Ui.YELLOW : Glass.NOTE);
         y += 10;
      }

      return y;
   }

   private void drawAdd(Gfx g, int mouseX, int mouseY) {
      int x = this.rightX;
      int w = this.rightW;
      int y = this.py + 22;
      boolean ready = this.checkAdd();
      String where = this.adding.parent == null ? this.top.name() : this.adding.name();
      g.text(this.font, this.font.plainSubstrByWidth(Ui.t(K + "add.to", where), w), x, y, Ui.WHITE);
      boolean fixed = this.adding.value instanceof List<?> l && NbtEdit.elementType(l) != null;
      int typeY = this.py + 32;
      Glass.button(g, this.font, this.hits, x, typeY, w, Glass.SMALL_BUTTON_H, Ui.t(K + "type") + ": " + this.typeName(this.addType) + (fixed ? "" : " ▾"), ButtonKind.NORMAL, mouseX, mouseY, fixed ? null : () -> this.typeMenu = !this.typeMenu);
      if (this.name.visible) {
         g.text(this.font, Ui.t(K + "name"), x, this.py + 48, Glass.LABEL);
      }

      if (this.value.visible) {
         g.text(this.font, Ui.t(K + "value"), x, this.valueLabelY, Glass.LABEL);
      }

      y = (this.value.visible ? this.valueY : this.name.visible ? this.nameY : this.py + 48) + BOX_H + 3;
      String bad = this.addNameProblem != null ? this.addNameProblem : this.addProblem;
      y = this.note(g, bad == null ? "" : bad, true, x, y, w);
      y = Math.max(y + 4, this.nameY + 2 * BOX_H + 30);
      int bw = (w - 4) / 2;
      Glass.button(g, this.font, this.hits, x, y, bw, BOX_H, Ui.t(K + "add.confirm"), ButtonKind.GO, mouseX, mouseY, ready ? this::confirmAdd : null);
      Glass.button(g, this.font, this.hits, x + bw + 4, y, w - bw - 4, BOX_H, Ui.t("chunkatlas.map.cancel"), ButtonKind.NORMAL, mouseX, mouseY, this::cancelAdd);
   }

   private void drawTypeMenu(Gfx g, int mouseX, int mouseY) {
      List<Ui.Item> items = new ArrayList<>();
      for (NbtEdit.Type t : NbtEdit.Type.values()) {
         items.add(Ui.Item.radio(this.typeName(t), t == this.addType, () -> {
            this.chooseType(t);
         }));
      }

      this.menuW = Glass.menuWidth(this.font, items);
      this.menuH = Glass.menuHeight(items);
      this.menuX = Math.min(this.rightX, this.width - this.menuW - 4);
      this.menuY = Math.max(4, Math.min(this.py + 32 + 14, this.height - this.menuH - 4));
      g.layer();
      Glass.menu(g, this.font, this.hits, items, this.menuX, this.menuY, mouseX, mouseY);
   }

   private void drawFooter(Gfx g, int mouseX, int mouseY) {
      int y = this.footerY;
      String save = Ui.t(K + "save");
      String cancel = Ui.t("chunkatlas.map.cancel");
      int sw = Math.max(64, this.font.width(save) + 20);
      int cw = Math.max(56, this.font.width(cancel) + 20);
      int right = this.px + this.pw - 6;
      Glass.button(g, this.font, this.hits, right - sw, y, sw, BOX_H, save, ButtonKind.MAIN, mouseX, mouseY, this.canSave() && !this.saving ? this::saveNow : null);
      Glass.button(g, this.font, this.hits, right - sw - 4 - cw, y, cw, BOX_H, cancel, ButtonKind.NORMAL, mouseX, mouseY, this::onClose);
      String text;
      int colour = Glass.NOTE;
      if (this.suggest.open()) {
         text = Suggest.keysHint();
      } else if (this.saveFailed != null) {
         text = this.saveFailed;
         colour = Ui.YELLOW;
      } else if (this.flash != null && System.currentTimeMillis() < this.flashUntil) {
         text = this.flash;
      } else if (this.adding != null) {
         text = Ui.t(K + "finish_add");
         colour = Ui.YELLOW;
      } else if (this.problem != null || this.nameProblem != null) {
         text = Ui.t(K + "fix_first");
         colour = Ui.YELLOW;
      } else {
         text = this.differs() ? Ui.t(K + "unsaved") : "";
      }

      int room = right - sw - 4 - cw - 6 - (this.px + 6);
      g.text(this.font, this.font.plainSubstrByWidth(text, Math.max(0, room)), this.px + 6, y + 4, colour);
   }

   @Override
   protected boolean onClick(double mouseX, double mouseY, int mouseButton, boolean doubleClick) {
      if (MapScreen.tourDeaf) {
         return true;
      }

      if (this.saving) {
         return true;
      }

      double x = mouseX;
      double y = mouseY;
      if (this.suggest.mouseClicked(x, y, this.width, this.height)) {
         return true;
      }

      if (this.typeMenu && !Glass.over((int)x, (int)y, this.menuX, this.menuY, this.menuW, this.menuH)) {
         this.typeMenu = false;
         return true;
      }

      if (mouseButton == InputConstants.MOUSE_BUTTON_LEFT) {
         for (int n = this.hits.size() - 1; n >= 0; n--) {
            if (this.hits.get(n).has(x, y)) {
               this.hits.get(n).action().run();
               return true;
            }
         }

         if (Glass.over((int)x, (int)y, this.treeX, this.treeY, this.treeW, this.treeH)) {
            int i = (int)((y - this.treeY + this.scroll) / ROW);
            if (i >= 0 && i < this.rows.size()) {
               NbtScreen.Node n = this.rows.get(i).node();
               this.commitName();
               boolean searching = !this.searchText.trim().isEmpty();
               if (n != this.selected) {
                  this.select(n);
               }

               if (n.container() && (doubleClick || !searching && x < this.treeX + 3 + n.depth * 8 + 8)) {
                  n.open = !n.open;
                  this.refill();
               }
            }

            this.setFocused(null);
            return true;
         }
      }

      boolean taken = super.onClick(mouseX, mouseY, mouseButton, doubleClick);
      if (this.value.isFocused() && editable(this.selected)) {
         this.suggest.edit(this.value, optionsFor(this.selected));
      } else {
         this.suggest.close();
      }

      return taken;
   }

   @Override
   protected boolean onChar(int codepoint, int mods) {
      return this.saving || super.onChar(codepoint, mods);
   }

   @Override
   protected boolean onScroll(double x, double y, double scrollX, double scrollY) {
      if (Glass.over((int)x, (int)y, this.treeX, this.treeY, this.treeW, this.treeH) && this.maxScroll() > 0) {
         this.scroll = Math.max(0, Math.min(this.maxScroll(), this.scroll - (int)Math.round(scrollY * ROW * 2)));
         return true;
      }

      return super.onScroll(x, y, scrollX, scrollY);
   }

   @Override
   protected boolean onKey(int keyCode, int scanCode, int modifiers) {
      if (MapScreen.tourDeaf) {
         return true;
      }

      if (this.saving) {
         if (Keys.escape(keyCode)) {
            this.onClose();
         }

         return true;
      }

      if (this.suggest.keyPressed(keyCode, scanCode, modifiers)) {
         return true;
      }

      if (Keys.escape(keyCode)) {
         if (this.typeMenu) {
            this.typeMenu = false;
         } else if (this.adding != null) {
            this.cancelAdd();
         } else {
            this.onClose();
         }

         return true;
      }

      boolean typing = this.search.isFocused() || this.name.isFocused() || this.value.isFocused();
      if (this.adding == null && !typing && keyCode == InputConstants.KEY_INSERT && this.selected != null && this.selected.container()) {
         this.startAdd();
         return true;
      }

      if (this.adding == null && keyCode == InputConstants.KEY_DELETE && !typing) {
         this.deleteSelected();
         return true;
      }

      if (Keys.confirm(keyCode) && this.adding != null && (this.name.isFocused() || this.value.isFocused())) {
         this.confirmAdd();
         return true;
      }

      if (Keys.confirm(keyCode) && this.name.isFocused()) {
         this.commitName();
         return true;
      }

      if (Keys.confirm(keyCode) && this.value.isFocused()) {
         if (this.canSave()) {
            this.saveNow();
         }

         return true;
      }

      return super.onKey(keyCode, scanCode, modifiers);
   }
}
