package dev.chunkatlas.gui;

import dev.chunkatlas.GenerateFromList;
import dev.chunkatlas.Generating;
import dev.chunkatlas.Settings;
import dev.chunkatlas.TaskClient;
import dev.chunkatlas.engine.Area;
import dev.chunkatlas.engine.AreaForm;
import dev.chunkatlas.engine.Background;
import dev.chunkatlas.engine.BorderBook;
import dev.chunkatlas.engine.ChunkGeneration;
import dev.chunkatlas.engine.ChunkSelection;
import dev.chunkatlas.engine.ChunkTasks;
import dev.chunkatlas.engine.TaskBook;
import dev.chunkatlas.engine.TaskPause;
import dev.chunkatlas.engine.WorldLayout;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Ids;
import dev.chunkatlas.port.Input;
import dev.chunkatlas.port.Keys;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

final class GeneratePanel {
   static final int W = 232;
   private static final int PAD = 8;
   private static final int ROW = 18;
   private static final int SEG_ROW = 24;
   private static final int BOX_H = 14;
   private static final int BOX_W = 48;
   private static final int HEAD_H = 20;
   private static final int FOOT_H = 26;
   private static final int TASK_H = 36;
   private static final int BORDER_H = 18;
   private static final int ICON_BOX = 14;
   private static final int SHAPE_BOX = 17;
   private static final int GRAB = 6;
   private static final double FILL = 0.75;
   private static final long SETTLED = 300L;

   private enum What {
      SHAPE,
      SELECTION,
      BORDER
   }

   private final Minecraft mc = Minecraft.getInstance();
   private final MapScreen map;
   private final Font font;
   private final AreaForm form = new AreaForm(Area.Shape.CIRCLE, 0.0, 0.0, 100.0);
   private boolean sized;
   private final EditBox width;
   private final EditBox length;
   private final EditBox cx;
   private final EditBox cz;
   private boolean filling;
   private What what = What.SHAPE;
   private boolean open;
   private boolean land = true;
   private boolean more;
   private boolean wrap;
   private boolean load;
   private boolean allDims;
   private int scroll;
   private int formScroll;
   private int formMax;
   private int formTop;
   private int formView;
   private int lastMy;
   private Area counted;
   private long countedChunks;
   private long countedAt;
   private volatile Listed listed;
   private int contentH;
   private int listH;
   private int x;
   private int y;
   private int h;
   private double grabX;
   private double grabZ;
   private double[] fixed;
   private double ratio;

   private record Listed(Area area, ChunkSelection chunks) {
   }

   GeneratePanel(MapScreen map, Font font) {
      this.map = map;
      this.font = font;
      this.width = this.box(false, v -> {
         this.form.width(v);
         this.sized = true;
      });
      this.length = this.box(false, v -> {
         this.form.length(v);
         this.sized = true;
      });
      this.cx = this.box(true, this.form::centreX);
      this.cz = this.box(true, this.form::centreZ);
   }

   private EditBox box(boolean signed, DoubleConsumer typed) {
      EditBox b = new TextBox(this.font, 0, 0, BOX_W, BOX_H, Component.literal(""));
      b.setMaxLength(9);
      b.setResponder(text -> {
         String clean = text.replaceAll(signed ? "(?!^-)[^0-9]" : "[^0-9]", "");
         if (!clean.equals(text)) {
            b.setValue(clean);
         } else if (!this.filling) {
            this.what = What.SHAPE;
            typed.accept(number(clean));
         }
      });
      b.setBordered(true);
      return b;
   }

   private static double number(String text) {
      try {
         return Integer.parseInt(text);
      } catch (NumberFormatException e) {
         return Double.NaN;
      }
   }

   private void fill() {
      this.filling = true;
      show(this.width, Math.rint(this.form.width()));
      show(this.length, Math.rint(this.form.length()));
      show(this.cx, Math.floor(this.form.cx()));
      show(this.cz, Math.floor(this.form.cz()));
      this.filling = false;
   }

   private static void show(EditBox box, double v) {
      String text = Double.isNaN(v) ? "" : Long.toString((long)v);
      if (!box.isFocused() && !box.getValue().equals(text)) {
         box.setValue(text);
      }
   }

   boolean isOpen() {
      return this.open;
   }

   void toggle() {
      if (this.open) {
         this.close();
      } else {
         this.open(false);
      }
   }

   void close() {
      this.open = false;
      this.unfocus();
   }

   void open(boolean selection) {
      if (!this.open) {
         double[] free = this.map.freeView(W);
         if (!this.sized) {
            this.form.take(Area.of(this.form.shape(), free[0], free[1], AreaForm.fits(Math.min(free[2], free[3]) * FILL) / 2.0));
         }

         this.form.move(free[0], free[1]);
         this.what = What.SHAPE;
      }

      this.open = true;
      if (selection && this.selection() != null) {
         this.what = What.SELECTION;
      }
   }

   private ChunkSelection selection() {
      String dim = this.map.shownDimension();
      ChunkSelection sel = dim == null ? null : this.map.selectionIn(dim);
      return sel == null || sel.isEmpty() ? null : sel;
   }

   private Area setBorder() {
      String dim = this.map.shownDimension();
      BorderBook.Border b = TaskClient.border(dim);
      return b != null ? b.area() : dim == null ? null : this.map.gamesBorder();
   }

   private boolean here() {
      String dim = this.map.shownDimension();
      return this.mc.level != null && this.mc.player != null && dim != null && dim.equals(Ids.of(this.mc.level.dimension()));
   }

   private Area area() {
      return this.what == What.SELECTION || !this.form.complete() ? null : this.form.area();
   }

   private boolean sets() {
      return this.what == What.SHAPE && Settings.generateBorder();
   }

   private boolean makes() {
      return this.land || this.what == What.SELECTION;
   }

   private List<String> dimensions(String shown) {
      List<String> out = new ArrayList<>();
      if (this.mc.getConnection() != null && this.mc.level != null) {
         for (var key : this.mc.getConnection().levels()) {
            out.add(Ids.of(key));
         }
      } else if (this.map.seedWorldFolder() != null) {
         for (WorldLayout.Dimension d : WorldLayout.read(this.map.seedWorldFolder()).dimensions()) {
            out.add(d.id());
         }
      }

      if (out.isEmpty() && shown != null) {
         out.add(shown);
      }

      return out;
   }

   private long chunksOf(Area a) {
      if (!a.equals(this.counted)) {
         this.countedChunks = a.chunkCount();
         this.counted = a;
         this.countedAt = System.currentTimeMillis();
      }

      return this.countedChunks;
   }

   private long toMake(Area a, long chunks) {
      if (this.load) {
         return -1L;
      }

      Listed l = this.listed;
      if (l != null && l.area.equals(a)) {
         return this.map.generateView().count(l.chunks, Settings.generateFinish())[0];
      }

      if (chunks <= TaskBook.MAX_CHUNKS && this.countedAt != 0L && System.currentTimeMillis() - this.countedAt > SETTLED) {
         this.countedAt = 0L;
         Background.start(() -> this.listed = new Listed(a, a.chunks()));
      }

      return -1L;
   }

   Area preview() {
      return this.open ? this.area() : null;
   }

   private void go() {
      String dim = this.map.shownDimension();
      if (dim == null || this.refused() != null) {
         return;
      }

      this.unfocus();
      boolean offline = this.map.tasksOffline();
      if (this.what == What.SELECTION) {
         ChunkGeneration.Speed speed = ChunkGeneration.Speed.of(Settings.generateSpeed());
         if (!this.map.generateView().start(this.selection().copy(), speed, Settings.generateFinish())) {
            this.map.seedTell(Ui.t("chunkatlas.generate.failed"), Ui.YELLOW);
         }

         return;
      }

      Area a = this.area();
      BorderBook.Border border = this.sets() ? new BorderBook.Border(a, this.wrap) : null;
      List<String> dims = this.allDims ? this.dimensions(dim) : List.of(dim);
      if (offline) {
         GenerateFromList.area(this.map.seedWorldFolder(), dims, a, border, this.makes(), this.load);
         return;
      }

      if (border != null) {
         for (String d : dims) {
            TaskClient.border(d, border);
         }
      }

      if (!this.makes()) {
         this.map.seedTell(dims.size() > 1 ? Ui.t("chunkatlas.border.set_all") : Ui.t("chunkatlas.border.set", Ui.dimension(dim)), Ui.GREY);
      } else if (dims.size() > 1) {
         TaskClient.addAll(dims, a, this.load);
      } else {
         TaskClient.add(dim, a, this.load);
         this.map.seedTell(Ui.t("chunkatlas.tasks.started"), Ui.GREY);
      }
   }

   private String refused() {
      if (!this.map.tasksOffline() && !TaskClient.usable()) {
         String why = TaskClient.blocked();
         return why == null ? "" : why;
      }

      if (this.what == What.SELECTION) {
         String why = this.map.generateView().blocked();
         return why != null ? why : this.map.generateView().count(this.selection(), Settings.generateFinish())[0] == 0 ? Ui.t("chunkatlas.generate.nothing") : null;
      }

      Area a = this.area();
      if (a == null || !this.makes() && !this.sets()) {
         return "";
      }

      return this.makes() && (this.chunksOf(a) == 0L || this.chunksOf(a) > TaskBook.MAX_CHUNKS) ? "" : null;
   }

   private void edit(BorderBook.Border b) {
      this.form.take(b.area());
      this.sized = true;
      this.what = What.SHAPE;
      this.wrap = b.wrap();
      this.land = false;
      Settings.generateBorder(true);
      this.unfocus();
   }

   int cornerAt(TaskLayer.View v, double mx, double my) {
      if (this.preview() != null) {
         for (int i = 0; i < 4; i++) {
            double[] c = this.form.corner(i);
            if (Math.abs(v.sx(c[0]) - mx) <= GRAB && Math.abs(v.sy(c[1]) - my) <= GRAB) {
               return i;
            }
         }
      }

      return -1;
   }

   boolean grab(TaskLayer.View v, double mx, double my) {
      double bx = (mx - v.ox()) / v.zoom();
      double bz = (my - v.oy()) / v.zoom();
      Area a = this.preview();
      int corner = this.cornerAt(v, mx, my);
      if (corner >= 0) {
         double[] at = this.form.corner(corner);
         this.fixed = this.form.corner((corner + 2) % 4);
         this.ratio = this.form.length() / this.form.width();
         this.grabX = at[0] - bx;
         this.grabZ = at[1] - bz;
      } else if (a != null && a.contains(bx, bz) && !this.fills(a, v)) {
         this.fixed = null;
         this.grabX = a.cx() - bx;
         this.grabZ = a.cz() - bz;
      } else {
         return false;
      }

      this.unfocus();
      return true;
   }

   private boolean fills(Area a, TaskLayer.View v) {
      double[] b = a.bounds();
      return v.sx(b[0]) <= v.left() && v.sx(b[2]) >= v.right() && v.sy(b[1]) <= v.top() && v.sy(b[3]) >= v.bottom();
   }

   void drag(TaskLayer.View v, double mx, double my) {
      double bx = (mx - v.ox()) / v.zoom() + this.grabX;
      double bz = (my - v.oy()) / v.zoom() + this.grabZ;
      this.what = What.SHAPE;
      if (this.fixed == null) {
         this.form.move(bx, bz);
      } else {
         if (Keys.shift()) {
            this.form.stretch(this.fixed[0], this.fixed[1], bx, bz, this.ratio);
         } else {
            this.form.stretch(this.fixed[0], this.fixed[1], bx, bz);
         }

         this.sized = true;
      }
   }

   boolean contains(double mx, double my) {
      return this.open && mx >= this.x && mx < this.x + W && my >= this.y && my < this.y + this.h;
   }

   private EditBox focused() {
      for (EditBox b : this.boxes()) {
         if (b.isFocused()) {
            return b;
         }
      }

      return null;
   }

   boolean typing() {
      return this.open && this.focused() != null;
   }

   private List<EditBox> boxes() {
      return this.what == What.SELECTION ? List.of() : List.of(this.width, this.length, this.cx, this.cz);
   }

   private void unfocus() {
      for (EditBox b : List.of(this.width, this.length, this.cx, this.cz)) {
         b.setFocused(false);
      }
   }

   boolean focusAt(double mouseX, double mouseY, int button, int mods) {
      if (!this.open) {
         return false;
      }

      boolean took = false;
      for (EditBox b : this.boxes()) {
         boolean shown = this.formMax <= 0 || b.getY() >= this.formTop && b.getY() + b.getHeight() <= this.formTop + this.formView;
         if (shown && b.visible && Glass.over((int)mouseX, (int)mouseY, b.getX(), b.getY(), b.getWidth(), b.getHeight())) {
            boolean had = b.isFocused();
            this.unfocus();
            b.setFocused(true);
            Input.click(b, mouseX, mouseY, button, mods, false);
            if (!had) {
               b.setCursorPosition(b.getValue().length());
               b.setHighlightPos(0);
            }

            took = true;
         }
      }

      if (!took) {
         this.unfocus();
      }

      return took;
   }

   boolean keyPressed(int key, int scan, int mods) {
      EditBox box = this.focused();
      if (box == null) {
         return false;
      }

      if (Keys.escape(key)) {
         box.setFocused(false);
      } else if (Keys.confirm(key)) {
         this.go();
      } else if (key == com.mojang.blaze3d.platform.InputConstants.KEY_TAB) {
         List<EditBox> boxes = this.boxes();
         box.setFocused(false);
         boxes.get(Math.floorMod(boxes.indexOf(box) + (Keys.shift(mods) ? -1 : 1), boxes.size())).setFocused(true);
      } else {
         Input.key(box, key, scan, mods);
      }

      return true;
   }

   boolean charTyped(int codepoint, int mods) {
      EditBox box = this.focused();
      return box != null && Input.chars(box, codepoint, mods);
   }

   void scroll(double dy) {
      if (this.formMax > 0 && this.lastMy >= this.formTop && this.lastMy < this.formTop + this.formView) {
         this.formScroll = Math.max(0, Math.min(this.formMax, this.formScroll - (int)Math.round(dy * ROW)));
         return;
      }

      int room = Math.max(0, this.contentH - this.listH);
      this.scroll = Math.max(0, Math.min(room, this.scroll - (int)Math.round(dy * TASK_H / 2.0)));
   }

   List<Component> draw(Gfx g, List<Ui.Hit> hits, int left, int top, int bottom, int mouseX, int mouseY, boolean covered, float partial) {
      int mx = covered ? -1000 : mouseX;
      int my = covered ? -1000 : mouseY;
      boolean usable = TaskClient.usable();
      if (this.what == What.SELECTION && this.selection() == null || this.what == What.BORDER && this.setBorder() == null) {
         this.what = What.SHAPE;
      }

      this.fill();
      this.lastMy = my;
      List<ChunkTasks.View> tasks = TaskClient.tasks();
      BorderBook.Border border = TaskClient.border(this.map.shownDimension());
      int[] lay = this.measure(bottom - top, tasks.size(), border != null);
      this.contentH = tasks.size() * TASK_H;
      this.listH = lay[0];
      this.scroll = Math.max(0, Math.min(Math.max(0, this.contentH - this.listH), this.scroll));
      this.formView = lay[1];
      this.formMax = Math.max(0, lay[2] - lay[1]);
      this.formScroll = Math.max(0, Math.min(this.formMax, this.formScroll));
      this.x = left;
      this.y = top;
      this.h = Math.min(bottom - top, lay[3]);
      Glass.panel(g, this.x, this.y, W, this.h);
      hits.add(new Ui.Hit(this.x, this.y, this.x + W, this.y + this.h, () -> {
      }));
      List<Component> tip = null;
      g.text(this.font, Ui.t("chunkatlas.generate.button"), this.x + PAD, this.y + 6, Ui.WHITE);
      int at = this.y + HEAD_H;
      if (!tasks.isEmpty()) {
         g.scissor(this.x, at, this.x + W, at + this.listH);
         int ty = at - this.scroll;
         for (ChunkTasks.View t : tasks) {
            if (ty + TASK_H > at && ty < at + this.listH) {
               tip = pick(tip, this.drawTask(g, hits, t, ty, at, at + this.listH, mx, my, usable));
            }

            ty += TASK_H;
         }

         g.unscissor();
         at += this.listH;
      }

      if (border != null) {
         tip = pick(tip, this.drawBorder(g, hits, border, at, mx, my, usable));
         at += BORDER_H;
      }

      if (border != null || !tasks.isEmpty()) {
         g.fill(this.x + 1, at + 2, this.x + W - 1, at + 3, Glass.RULE);
         at += 5;
      }

      this.formTop = at;
      boolean scrolls = this.formMax > 0;
      if (scrolls) {
         g.scissor(this.x, at, this.x + W, at + this.formView);
      }

      int first = hits.size();
      int fmy = !scrolls || my >= at && my < at + this.formView ? my : -1000;
      tip = pick(tip, this.drawForm(g, hits, at - this.formScroll, mx, fmy, partial));
      if (scrolls) {
         g.unscissor();
         for (int i = hits.size() - 1; i >= first; i--) {
            Ui.Hit k = hits.get(i);
            if (k.y1() <= at || k.y0() >= at + this.formView) {
               hits.remove(i);
            } else if (k.y0() < at || k.y1() > at + this.formView) {
               hits.set(i, new Ui.Hit(k.x0(), Math.max(k.y0(), at), k.x1(), Math.min(k.y1(), at + this.formView), k.action()));
            }
         }
      }

      return pick(tip, this.drawFooter(g, hits, at + this.formView, mx, my));
   }

   private int[] measure(int room, int tasks, boolean border) {
      int above = (border ? BORDER_H : 0) + (border || tasks > 0 ? 5 : 0);
      int rows = this.formHeight();
      int content = tasks * TASK_H;
      int left = Math.max(0, room - HEAD_H - FOOT_H - rows - above);
      int list = Math.min(content, Math.max(TASK_H, left - left % TASK_H));
      int view = rows;
      int h = HEAD_H + above + list + rows + FOOT_H;
      if (h > room) {
         view = Math.max(2 * ROW + 14, rows - (h - room));
         h = HEAD_H + above + list + view + FOOT_H;
      }

      return new int[]{list, view, rows, h};
   }

   private static List<Component> pick(List<Component> had, List<Component> more) {
      return more != null ? more : had;
   }

   private List<Component> drawBorder(Gfx g, List<Ui.Hit> hits, BorderBook.Border b, int at, int mx, int my, boolean usable) {
      String dim = this.map.shownDimension();
      String text = Ui.t("chunkatlas.generate.border") + " · " + shape(b.area()) + (b.wrap() ? " · " + Ui.t("chunkatlas.border.wraps") : "");
      List<Component> tip = null;
      int ix = this.x + W - PAD - ICON_BOX + 3;
      for (int kind = 2; kind <= 3; kind++) {
         boolean over = Glass.over(mx, my, ix, at, ICON_BOX, ICON_BOX);
         glyph(g, ix + 3, at + 3, kind, kind == 2 ? (over ? Glass.DANGER_HOT : Glass.DANGER) : over ? Ui.WHITE : Glass.signColour());
         if (usable) {
            hits.add(new Ui.Hit(ix, at, ix + ICON_BOX, at + ICON_BOX, kind == 2 ? () -> TaskClient.border(dim, null) : () -> this.edit(b)));
         }

         if (over) {
            tip = Glass.tip(Ui.t(kind == 2 ? "chunkatlas.border.remove" : "chunkatlas.border.edit"), null);
         }

         ix -= ICON_BOX;
      }

      g.text(this.font, Ui.fit(this.font, text, ix + ICON_BOX - this.x - PAD - 4), this.x + PAD, at + 4, Ui.WHITE);
      return tip;
   }

   private List<Component> drawTask(Gfx g, List<Ui.Hit> hits, ChunkTasks.View t, int ty, int clipTop, int clipBottom, int mx, int my, boolean usable) {
      List<Component> tip = null;
      boolean paused = t.state() == TaskBook.State.PAUSED;
      boolean ended = t.state().ended();
      int ix = this.x + W - PAD - ICON_BOX + 3;
      int iy = ty + 3;
      boolean inside = my >= clipTop && my < clipBottom;
      int[] icons = ended ? new int[0] : new int[]{2, paused ? 1 : 0};
      int nameRight = ix;
      for (int kind : icons) {
         boolean over = inside && Glass.over(mx, my, ix, iy, ICON_BOX, ICON_BOX);
         int colour = kind == 2 ? (over ? Glass.DANGER_HOT : Glass.DANGER) : over ? Ui.WHITE : Glass.signColour();
         glyph(g, ix + 3, iy + 3, kind, colour);
         if (usable && inside) {
            Runnable action = switch (kind) {
               case 0 -> () -> TaskClient.pause(t.id(), true);
               case 1 -> () -> TaskClient.pause(t.id(), false);
               default -> () -> TaskClient.cancel(t.id());
            };
            hits.add(new Ui.Hit(ix, Math.max(iy, clipTop), ix + ICON_BOX, Math.min(iy + ICON_BOX, clipBottom), action));
         }

         if (over) {
            tip = Glass.tip(Ui.t(switch (kind) {
               case 0 -> "chunkatlas.tasks.pause";
               case 1 -> "chunkatlas.tasks.resume";
               default -> "chunkatlas.tasks.cancel";
            }), null);
         }

         nameRight = ix;
         ix -= ICON_BOX;
      }

      String name = Ui.dimension(t.dimension()) + " · " + (t.area() == null ? Ui.t("chunkatlas.tasks.picked") : describe(t.area()));
      g.text(this.font, Ui.fit(this.font, name, nameRight - this.x - PAD - 4), this.x + PAD, ty + 6, Ui.WHITE);
      int by = ty + 19;
      int bw = W - 2 * PAD;
      g.fill(this.x + PAD, by, this.x + PAD + bw, by + 4, Glass.FAINT);
      int filled = t.total() <= 0 ? bw : (int)((long)bw * Math.min(t.done(), t.total()) / t.total());
      g.fill(this.x + PAD, by, this.x + PAD + filled, by + 4, (t.state() == TaskBook.State.RUNNING && t.hold() == 0) || t.state() == TaskBook.State.DONE ? Glass.ACCENT : Glass.NOTE);
      g.text(this.font, Ui.fit(this.font, stats(t), bw), this.x + PAD, by + 7, Glass.LABEL, false);
      return tip;
   }

   static String stats(ChunkTasks.View t) {
      String counts = Ui.t("chunkatlas.generate.of", Ui.count(t.done()), Ui.count(t.total())) + " · " + t.percent() + "%";
      if (t.hold() > 0 && t.state().active()) {
         return counts + " · " + holdText(t);
      }

      return switch (t.state()) {
         case PAUSED -> counts + " · " + Ui.t("chunkatlas.tasks.paused");
         case WAITING -> counts + " · " + Ui.t("chunkatlas.tasks.waiting");
         case DONE -> Ui.t("chunkatlas.tasks.done") + " · " + Ui.count(t.total());
         case CANCELLED -> Ui.t("chunkatlas.tasks.cancelled");
         default -> {
            String s = counts;
            if (t.rate() > 0.0) {
               s += " · " + Ui.t("chunkatlas.tasks.rate", Ui.count(Math.round(t.rate())));
            }

            if (t.secondsLeft() >= 0) {
               s += " · " + left(t.secondsLeft());
            }

            yield s;
         }
      };
   }

   static String holdText(ChunkTasks.View t) {
      return Ui.t("chunkatlas.tasks.paused_for." + TaskPause.Reason.of(t.hold()).name().toLowerCase(java.util.Locale.ROOT));
   }

   static String left(long seconds) {
      long s = Math.max(1L, seconds);
      if (s < 90L) {
         return Ui.t("chunkatlas.tasks.left.seconds", s);
      }

      return s < 5400L ? Ui.t("chunkatlas.tasks.left.minutes", Math.round(s / 60.0)) : Ui.t("chunkatlas.tasks.left.hours", Math.round(s / 3600.0));
   }

   private static String shape(Area a) {
      return Ui.t("chunkatlas.tasks.shape." + a.shape().id()) + " " + Ui.t("chunkatlas.generate.size_of", Math.round(a.rx() * 2.0), Math.round(a.rz() * 2.0));
   }

   static String describe(Area a) {
      return shape(a) + " · " + Math.round(Math.floor(a.cx())) + ", " + Math.round(Math.floor(a.cz()));
   }

   private int formHeight() {
      return ROW + (this.what == What.SELECTION ? 0 : 2 * ROW) + 2 * ROW + ROW + ROW + (this.more ? SEG_ROW + 4 * ROW : 0) + 2;
   }

   private List<Component> drawForm(Gfx g, List<Ui.Hit> hits, int at, int mx, int my, float partial) {
      int left = this.x + PAD;
      int right = this.x + W - PAD;
      List<Component> tip = this.drawShapes(g, hits, right, at, mx, my);
      label(g, "chunkatlas.tasks.shape", left, at);
      at += ROW;
      boolean picked = this.what == What.SELECTION;
      if (!picked) {
         label(g, "chunkatlas.generate.size", left, at);
         int bx = left + this.labelWidth();
         this.field(g, this.width, bx, at, mx, my, partial);
         int times = this.font.width("×") + 6;
         g.text(this.font, "×", bx + BOX_W + 3, at + 5, Glass.LABEL, false);
         this.field(g, this.length, bx + BOX_W + times, at, mx, my, partial);
         g.text(this.font, Ui.t("chunkatlas.tasks.blocks"), bx + 2 * BOX_W + times + 5, at + 5, Glass.LABEL, false);
         at += ROW;

         label(g, "chunkatlas.tasks.centre", left, at);
         this.field(g, this.cx, bx, at, mx, my, partial);
         this.field(g, this.cz, bx + BOX_W + times, at, mx, my, partial);
         tip = pick(tip, this.drawCentres(g, hits, bx + 2 * BOX_W + times + 4, right, at, mx, my));
         at += ROW;
      }

      tip = pick(tip, this.tick(g, hits, left, at, "chunkatlas.generate.land", this.makes(), picked ? null : () -> this.land = !this.land, mx, my));
      at += ROW;
      tip = pick(tip, this.tick(
         g, hits, left, at, "chunkatlas.generate.border", this.sets(), this.what != What.SHAPE ? null : () -> Settings.generateBorder(!Settings.generateBorder()), mx, my
      ));
      at += ROW;
      this.drawAmount(g, left, right, at);
      at += ROW;

      String word = Ui.t("chunkatlas.generate.more");
      boolean over = Glass.over(mx, my, left, at + 2, 12 + this.font.width(word), 12);
      int c = over ? Ui.WHITE : Glass.LABEL;
      for (int i = 0; i < 4; i++) {
         if (this.more) {
            g.fill(left + i, at + 7 + i, left + 7 - i, at + 8 + i, c);
         } else {
            g.fill(left + 1 + i, at + 5 + i, left + 2 + i, at + 12 - i, c);
         }
      }

      g.text(this.font, word, left + 12, at + 5, c);
      hits.add(new Ui.Hit(left, at + 2, left + 12 + this.font.width(word), at + 14, () -> this.more = !this.more));
      at += ROW;
      if (!this.more) {
         return tip;
      }

      label(g, "chunkatlas.generate.speed", left, at + 2);
      String[] speeds = {Ui.t("chunkatlas.generate.speed.light"), Ui.t("chunkatlas.generate.speed.balanced"), Ui.t("chunkatlas.generate.speed.fast")};
      int speed = Glass.segments(
         g, this.font, hits, right - Glass.segmentsWidth(this.font, speeds), at, speeds, Settings.generateSpeed(), new boolean[]{true, true, true}, Settings::generateSpeed, mx, my, false
      );
      if (speed == 2) {
         tip = Glass.tip(Ui.t("chunkatlas.generate.speed.fast.tip"), null);
      }

      at += SEG_ROW;
      tip = pick(tip, this.tick(g, hits, left, at, "chunkatlas.generate.finish", Settings.generateFinish(), () -> Settings.generateFinish(!Settings.generateFinish()), mx, my));
      at += ROW;
      tip = pick(tip, this.tick(g, hits, left, at, "chunkatlas.tasks.all_dimensions", this.allDims && !picked, picked ? null : () -> this.allDims = !this.allDims, mx, my));
      at += ROW;
      tip = pick(tip, this.tick(g, hits, left, at, "chunkatlas.border.wrap", this.wrap && this.sets(), !this.sets() ? null : () -> this.wrap = !this.wrap, mx, my));
      at += ROW;
      return pick(tip, this.tick(g, hits, left, at, "chunkatlas.generate.load", this.load && !picked, picked || !this.land ? null : () -> this.load = !this.load, mx, my));
   }

   private List<Component> drawShapes(Gfx g, List<Ui.Hit> hits, int right, int at, int mx, int my) {
      List<Component> tip = null;
      boolean selected = this.selection() != null;
      Area set = this.setBorder();
      int shapes = Area.Shape.values().length;
      int sx = right - (shapes + (selected ? 1 : 0) + (set != null ? 1 : 0)) * SHAPE_BOX;
      for (int i = 0; i < shapes + 2; i++) {
         What kind = i < shapes ? What.SHAPE : i == shapes ? What.SELECTION : What.BORDER;
         if (kind == What.SELECTION && !selected || kind == What.BORDER && set == null) {
            continue;
         }

         Area.Shape s = kind == What.SHAPE ? Area.Shape.of(i) : null;
         boolean on = this.what == kind && (s == null || this.form.shape() == s);
         boolean over = Glass.over(mx, my, sx, at, SHAPE_BOX, SHAPE_BOX);
         if (on) {
            g.fill(sx, at, sx + SHAPE_BOX, at + SHAPE_BOX, Glass.HOT);
            g.fill(sx + 2, at + SHAPE_BOX, sx + SHAPE_BOX - 2, at + SHAPE_BOX + 1, Glass.ACCENT);
         } else if (over) {
            g.fill(sx, at, sx + SHAPE_BOX, at + SHAPE_BOX, Glass.TINT);
         }

         int ix = sx + (SHAPE_BOX - TaskLayer.ICON) / 2;
         int iy = at + (SHAPE_BOX - TaskLayer.ICON) / 2;
         TaskLayer.icon(g, i, ix + 1, iy + 1, Glass.SHADOW);
         TaskLayer.icon(g, i, ix, iy, Ui.WHITE);
         hits.add(new Ui.Hit(sx, at, sx + SHAPE_BOX, at + SHAPE_BOX, () -> {
            this.unfocus();
            this.what = kind;
            if (kind == What.SHAPE) {
               this.form.shape(s);
            } else if (kind == What.BORDER) {
               this.form.take(set);
               this.sized = true;
               this.land = true;
            }
         }));
         if (over) {
            tip = Glass.tip(Ui.t(s != null ? "chunkatlas.tasks.shape." + s.id() : kind == What.SELECTION ? "chunkatlas.tasks.picked" : "chunkatlas.generate.border"), null);
         }

         sx += SHAPE_BOX;
      }

      return tip;
   }

   private List<Component> drawCentres(Gfx g, List<Ui.Hit> hits, int from, int right, int at, int mx, int my) {
      boolean here = this.here();
      String[] words = {Ui.t("chunkatlas.tasks.centre.you"), Ui.t("chunkatlas.tasks.centre.spawn")};
      int room = right - from - 2;
      int first = this.font.width(words[0]) + (room - this.font.width(words[0]) - this.font.width(words[1])) / 2;
      List<Component> tip = null;
      for (int i = 0; i < 2; i++) {
         int bx = i == 0 ? from : from + first + 2;
         int bw = i == 0 ? first : room - first;
         boolean spawn = i == 1;
         Glass.button(g, this.font, hits, bx, at + 1, bw, Glass.STEP_BUTTON, words[i], ButtonKind.NORMAL, mx, my, !here ? null : () -> {
            BlockPos p = spawn ? Game.spawn(this.mc.level) : this.mc.player.blockPosition();
            this.unfocus();
            this.what = What.SHAPE;
            this.form.move(p.getX(), p.getZ());
         });
         if (!here && Glass.over(mx, my, bx, at, bw, ROW)) {
            tip = Glass.tip(Ui.t(this.mc.level == null ? "chunkatlas.generate.offline_centre" : "chunkatlas.tasks.centre.elsewhere"), null);
         }
      }

      return tip;
   }

   private void drawAmount(Gfx g, int left, int right, int at) {
      Area a = this.area();
      ChunkSelection sel = this.what == What.SELECTION ? this.selection() : null;
      if (a == null && sel == null) {
         return;
      }

      long n = sel != null ? sel.size() : this.chunksOf(a);
      if (n > TaskBook.MAX_CHUNKS) {
         g.text(this.font, Ui.t("chunkatlas.tasks.too_big"), left, at + 5, this.makes() ? Glass.DANGER : Glass.LABEL);
         return;
      }

      int dims = this.allDims && sel == null ? this.dimensions(this.map.shownDimension()).size() : 1;
      String text = Ui.plural("chunkatlas.tasks.count", n * dims);
      long make = !this.makes() ? 0L : sel != null ? this.map.generateView().count(sel, Settings.generateFinish())[0] : this.toMake(a, n);
      if (make > 0L) {
         text += " · " + GenerateView.about(make * dims / Generating.rate(ChunkGeneration.Speed.of(Settings.generateSpeed())));
      }

      g.text(this.font, Ui.fit(this.font, text, right - left), left, at + 5, Glass.ACCENT);
   }

   private void label(Gfx g, String key, int left, int at) {
      g.text(this.font, Ui.t(key), left, at + 5, Ui.WHITE);
   }

   private int labelWidth() {
      return Math.max(this.font.width(Ui.t("chunkatlas.generate.size")), this.font.width(Ui.t("chunkatlas.tasks.centre"))) + 5;
   }

   private List<Component> tick(Gfx g, List<Ui.Hit> hits, int left, int at, String key, boolean on, Runnable action, int mx, int my) {
      Glass.check(g, this.font, hits, left, at + 5, Ui.t(key), on, action);
      return Glass.over(mx, my, left, at, W - 2 * PAD, ROW) ? Glass.tip(Ui.t(key + ".tip"), null) : null;
   }

   private void field(Gfx g, EditBox box, int bx, int at, int mx, int my, float partial) {
      box.setX(bx);
      box.setY(at + 2);
      box.setWidth(BOX_W);
      box.visible = true;
      g.widget(box, mx, my, partial);
   }

   private List<Component> drawFooter(Gfx g, List<Ui.Hit> hits, int at, int mx, int my) {
      Glass.parts(g, this.x, this.y, W, this.h, -1, at);
      String word = Ui.t(!this.sets() ? "chunkatlas.generate.button" : this.makes() ? "chunkatlas.generate.both" : "chunkatlas.border.set_button");
      int bw = this.font.width(word) + 16;
      int bx = this.x + W - PAD - bw;
      int by = at + 5;
      String why = this.refused();
      Glass.button(g, this.font, hits, bx, by, bw, Glass.ROW_BUTTON_H, word, ButtonKind.MAIN, mx, my, why == null ? this::go : null);
      if (!Glass.over(mx, my, bx, by, bw, Glass.ROW_BUTTON_H)) {
         return null;
      }

      if (why == null && this.map.tasksOffline()) {
         return Glass.tip(Ui.t("chunkatlas.tasks.start.offline"), null);
      }

      return why == null || why.isEmpty() ? null : Glass.tip(why, null);
   }

   static void glyph(Gfx g, int x, int y, int kind, int colour) {
      int shadow = Glass.SHADOW;
      for (int pass = 0; pass < 2; pass++) {
         int c = pass == 0 ? shadow : colour;
         int o = pass == 0 ? 1 : 0;
         int gx = x + o;
         int gy = y + o;
         switch (kind) {
            case 0 -> {
               g.fill(gx + 1, gy + 1, gx + 3, gy + 7, c);
               g.fill(gx + 5, gy + 1, gx + 7, gy + 7, c);
            }
            case 1 -> {
               g.fill(gx + 2, gy + 1, gx + 3, gy + 7, c);
               g.fill(gx + 3, gy + 2, gx + 5, gy + 6, c);
               g.fill(gx + 5, gy + 3, gx + 6, gy + 5, c);
            }
            case 2 -> g.fill(gx + 1, gy + 1, gx + 7, gy + 7, c);
            default -> {
               g.fill(gx, gy + 6, gx + 2, gy + 8, c);
               for (int i = 0; i < 5; i++) {
                  g.fill(gx + 1 + i, gy + 5 - i, gx + 3 + i, gy + 7 - i, c);
               }
            }
         }
      }
   }

   void tourSet(Area.Shape shape, int cx, int cz, int size) {
      this.open(false);
      this.what = What.SHAPE;
      this.form.shape(shape);
      this.form.take(Area.of(shape, cx, cz, size / 2.0));
      this.sized = true;
   }

   void tourTick(boolean land, boolean border, boolean more, boolean allDimensions, boolean loadExisting, boolean wraps) {
      this.open(false);
      this.land = land;
      Settings.generateBorder(border);
      this.more = more;
      this.allDims = allDimensions;
      this.load = loadExisting;
      this.wrap = wraps;
   }

   int[] tourFit(int guiHeight) {
      int room = guiHeight - Glass.MARGIN - Glass.MARGIN - Glass.tabsHeight() - 6;
      int[] lay = this.measure(room, TaskClient.tasks().size(), TaskClient.border(this.map.shownDimension()) != null);
      return new int[]{lay[3], room, lay[2] - lay[1]};
   }

   int[] tourAt(String part) {
      int top = this.formTop - this.formScroll;
      Area.Shape shape = Area.Shape.of(part);
      if (shape != null) {
         int icons = Area.Shape.values().length + (this.selection() != null ? 1 : 0) + (this.setBorder() != null ? 1 : 0);
         return new int[]{this.x + W - PAD - icons * SHAPE_BOX + shape.ordinal() * SHAPE_BOX + SHAPE_BOX / 2, top + SHAPE_BOX / 2};
      }

      return switch (part) {
         case "size" -> new int[]{this.width.getX() + BOX_W / 2, this.width.getY() + BOX_H / 2};
         case "border" -> new int[]{this.x + PAD + 4, top + 4 * ROW + 9};
         case "more" -> new int[]{this.x + PAD + 4, top + 6 * ROW + 9};
         default -> new int[]{this.x + W - PAD - 10, this.y + this.h - FOOT_H / 2};
      };
   }

   void tourGo() {
      this.go();
   }
}
