package dev.chunkatlas.gui;

import dev.chunkatlas.TaskClient;
import dev.chunkatlas.engine.Area;
import dev.chunkatlas.engine.BorderBook;
import dev.chunkatlas.engine.ChunkSelection;
import dev.chunkatlas.engine.ChunkTasks;
import dev.chunkatlas.engine.RectCorners;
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
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

final class TasksPanel {
   static final int W = 232;
   private static final int PAD = 8;
   private static final int ROW = 18;
   private static final int SEG_ROW = 24;
   private static final int BOX_H = 14;
   private static final int TASK_H = 36;
   private static final int ICON_BOX = 14;
   private static final int SHAPE_BOX = 17;
   private static final Area.Shape[] SHAPES = Area.Shape.values();
   private final Minecraft mc = Minecraft.getInstance();
   private final MapScreen map;
   private final Font font;
   private final TasksPanel.Form task;
   private final TasksPanel.Form border;
   private final EditBox borderSize;
   private boolean open;
   private int tab;
   private int worldBorder;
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
   private int contentH;
   private int listH;
   private int x;
   private int y;
   private int h;

   private final class Form {
      Area.Shape shape = Area.Shape.CIRCLE;
      int centre;
      final EditBox cx = TasksPanel.this.box(true, "0");
      final EditBox cz = TasksPanel.this.box(true, "0");
      final EditBox r1;
      final EditBox r2;
      boolean twoCorners;
      final EditBox c1x;
      final EditBox c1z;
      final EditBox c2x;
      final EditBox c2z;
      double[] selection;

      Form(String radius) {
         this.r1 = TasksPanel.this.box(false, radius);
         this.r2 = TasksPanel.this.box(false, radius);
         this.c1x = TasksPanel.this.box(true, "-" + radius);
         this.c1z = TasksPanel.this.box(true, "-" + radius);
         this.c2x = TasksPanel.this.box(true, radius);
         this.c2z = TasksPanel.this.box(true, radius);
      }

      boolean corners() {
         return this.shape == Area.Shape.RECTANGLE && this.twoCorners;
      }

      List<EditBox> boxes() {
         List<EditBox> out = new ArrayList<>();
         if (this.corners()) {
            out.add(this.c1x);
            out.add(this.c1z);
            out.add(this.c2x);
            out.add(this.c2z);
            return out;
         }

         if (this.centre == 3) {
            out.add(this.cx);
            out.add(this.cz);
         }

         out.add(this.r1);
         if (this.shape.twoRadii()) {
            out.add(this.r2);
         }

         return out;
      }
   }

   TasksPanel(MapScreen map, Font font) {
      this.map = map;
      this.font = font;
      this.task = new Form("2000");
      this.border = new Form("1000");
      this.borderSize = this.box(false, "5000");
   }

   private EditBox box(boolean signed, String value) {
      EditBox b = new TextBox(this.font, 0, 0, 40, BOX_H, Component.literal(""));
      b.setMaxLength(9);
      b.setResponder(text -> {
         String clean = text.replaceAll(signed ? "(?!^-)[^0-9]" : "[^0-9]", "");
         if (!clean.equals(text)) {
            b.setValue(clean);
         }
      });
      b.setValue(value);
      b.setBordered(true);
      return b;
   }

   boolean isOpen() {
      return this.open;
   }

   void toggle() {
      this.open = !this.open;
      if (!this.open) {
         this.unfocus();
      }
   }

   void close() {
      this.open = false;
      this.unfocus();
   }

   void open(int tab) {
      this.open = true;
      this.tab = Math.max(0, Math.min(1, tab));
   }

   private TasksPanel.Form form() {
      return this.tab == 0 ? this.task : this.border;
   }

   private static int number(EditBox box, int otherwise) {
      try {
         return Integer.parseInt(box.getValue().strip());
      } catch (NumberFormatException e) {
         return otherwise;
      }
   }

   private static Integer typed(EditBox box) {
      try {
         return Integer.parseInt(box.getValue().strip());
      } catch (NumberFormatException e) {
         return null;
      }
   }

   private double[] centre(TasksPanel.Form f) {
      String dim = this.map.shownDimension();
      boolean here = this.mc.level != null && dim != null && dim.equals(Ids.of(this.mc.level.dimension()));
      return switch (f.centre) {
         case 0 -> here && this.mc.player != null ? new double[]{this.mc.player.getX(), this.mc.player.getZ()} : null;
         case 1 -> {
            if (!here) {
               yield null;
            }

            BlockPos s = Game.spawn(this.mc.level);
            yield new double[]{s.getX() + 0.5, s.getZ() + 0.5};
         }
         case 2 -> f.selection;
         default -> new double[]{number(f.cx, 0), number(f.cz, 0)};
      };
   }

   private double[] selectionMiddle() {
      String dim = this.map.shownDimension();
      ChunkSelection sel = dim == null ? null : this.map.selectionIn(dim);
      if (sel == null || sel.isEmpty()) {
         return null;
      }

      int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
      sel.forEach((cx, cz) -> {
         b[0] = Math.min(b[0], cx);
         b[1] = Math.min(b[1], cz);
         b[2] = Math.max(b[2], cx);
         b[3] = Math.max(b[3], cz);
      });
      return new double[]{(b[0] + b[2] + 1) * 8.0, (b[1] + b[3] + 1) * 8.0};
   }

   private Area area(TasksPanel.Form f) {
      boolean corners = f.corners();
      double[] c = corners ? null : this.centre(f);
      int r1 = number(f.r1, 0);
      int r2 = f.shape.twoRadii() ? number(f.r2, 0) : r1;
      if (!corners && (c == null || r1 < 1 || r2 < 1)) {
         return null;
      }

      if (f == this.task && this.worldBorder == ChunkTasks.WorldBorderUse.FIT.ordinal()) {
         if (this.mc.level == null || !Ids.of(this.mc.level.dimension()).equals(this.map.shownDimension())) {
            return null;
         }

         var wb = this.mc.level.getWorldBorder();
         return Area.of(f.shape, wb.getCenterX(), wb.getCenterZ(), wb.getSize() / 2.0);
      }

      if (corners) {
         Integer x1 = typed(f.c1x);
         Integer z1 = typed(f.c1z);
         Integer x2 = typed(f.c2x);
         Integer z2 = typed(f.c2z);
         return x1 == null || z1 == null || x2 == null || z2 == null ? null : RectCorners.area(x1, z1, x2, z2);
      }

      return new Area(f.shape, c[0], c[1], r1, r2);
   }

   private void setCorners(TasksPanel.Form f, boolean on) {
      if (f.twoCorners == on) {
         return;
      }

      Area now = this.area(f);
      f.twoCorners = on;
      this.unfocus();
      if (now == null) {
         return;
      }

      if (on) {
         int[] c = RectCorners.corners(now);
         f.c1x.setValue(Integer.toString(c[0]));
         f.c1z.setValue(Integer.toString(c[1]));
         f.c2x.setValue(Integer.toString(c[2]));
         f.c2z.setValue(Integer.toString(c[3]));
      } else {
         f.centre = 3;
         f.cx.setValue(Long.toString(Math.round(now.cx())));
         f.cz.setValue(Long.toString(Math.round(now.cz())));
         f.r1.setValue(Long.toString(Math.round(now.rx())));
         f.r2.setValue(Long.toString(Math.round(now.rz())));
      }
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
      }

      return this.countedChunks;
   }

   Area preview() {
      return this.open ? this.area(this.form()) : null;
   }

   private void start() {
      String dim = this.map.shownDimension();
      Area a = this.area(this.task);
      boolean offline = this.map.tasksOffline();
      if (dim == null || a == null || !offline && !TaskClient.usable() || TaskBook.refused(a)) {
         return;
      }

      List<String> dims = this.allDims ? this.dimensions(dim) : List.of(dim);
      if (offline) {
         dev.chunkatlas.GenerateFromList.task(this.map.seedWorldFolder(), dims, a, ChunkTasks.WorldBorderUse.of(this.worldBorder), number(this.borderSize, 0), this.load);
      } else {
         if (dims.size() > 1) {
            TaskClient.addAll(dims, a, ChunkTasks.WorldBorderUse.of(this.worldBorder), number(this.borderSize, 0), this.load);
            this.unfocus();
            return;
         }

         for (String d : dims) {
            TaskClient.add(d, a, ChunkTasks.WorldBorderUse.of(this.worldBorder), number(this.borderSize, 0), this.load);
         }
      }

      this.unfocus();
      this.map.seedTell(Ui.t("chunkatlas.tasks.started"), Ui.GREY);
   }

   private void setBorder() {
      String dim = this.map.shownDimension();
      Area a = this.area(this.border);
      if (dim == null || a == null || !TaskClient.usable()) {
         return;
      }

      TaskClient.border(dim, new BorderBook.Border(a, this.wrap));
      this.unfocus();
   }

   private void useAsBorder(ChunkTasks.View t) {
      if (t.area() != null) {
         TaskClient.border(t.dimension(), new BorderBook.Border(t.area(), this.wrap));
         this.map.seedTell(Ui.t("chunkatlas.border.set", Ui.dimension(t.dimension())), Ui.GREY);
      }
   }

   boolean contains(double mx, double my) {
      return this.open && mx >= this.x && mx < this.x + W && my >= this.y && my < this.y + this.h;
   }

   private EditBox focused() {
      for (EditBox b : this.shownBoxes()) {
         if (b.isFocused()) {
            return b;
         }
      }

      return null;
   }

   boolean typing() {
      return this.open && this.focused() != null;
   }

   private List<EditBox> shownBoxes() {
      List<EditBox> out = this.form().boxes();
      if (this.tab == 0 && this.worldBorder == ChunkTasks.WorldBorderUse.SET.ordinal()) {
         out.add(this.borderSize);
      }

      return out;
   }

   private void unfocus() {
      for (TasksPanel.Form f : new TasksPanel.Form[]{this.task, this.border}) {
         f.cx.setFocused(false);
         f.cz.setFocused(false);
         f.r1.setFocused(false);
         f.r2.setFocused(false);
         f.c1x.setFocused(false);
         f.c1z.setFocused(false);
         f.c2x.setFocused(false);
         f.c2z.setFocused(false);
      }

      this.borderSize.setFocused(false);
   }

   boolean focusAt(double mouseX, double mouseY, int button, int mods) {
      if (!this.open) {
         return false;
      }

      boolean took = false;
      for (EditBox b : this.shownBoxes()) {
         boolean shown = this.formMax <= 0 || b.getY() >= this.formTop && b.getY() + b.getHeight() <= this.formTop + this.formView;
         if (shown && b.visible && Glass.over((int)mouseX, (int)mouseY, b.getX(), b.getY(), b.getWidth(), b.getHeight())) {
            this.unfocus();
            b.setFocused(true);
            Input.click(b, mouseX, mouseY, button, mods, false);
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
         if (this.tab == 0) {
            this.start();
         } else {
            this.setBorder();
         }
      } else if (key == com.mojang.blaze3d.platform.InputConstants.KEY_TAB) {
         List<EditBox> boxes = this.shownBoxes();
         int i = boxes.indexOf(box);
         box.setFocused(false);
         boxes.get(Math.floorMod(i + (Keys.shift(mods) ? -1 : 1), boxes.size())).setFocused(true);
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
      if (this.map.tasksOffline() && this.task.centre < 2) {
         this.task.centre = 3;
      }

      this.lastMy = my;
      List<ChunkTasks.View> tasks = this.tab == 0 ? TaskClient.tasks() : List.of();
      TasksPanel.Form f = this.form();
      int headH = 20;
      int borderLineH = this.tab == 1 ? 16 : 0;
      int[] lay = this.measure(bottom - top, tasks.size(), f);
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
      String[] tabs = {Ui.t("chunkatlas.tasks.title"), Ui.t("chunkatlas.border.title")};
      Glass.panelTabs(g, this.font, hits, this.x + PAD - 2, this.y + 5, tabs, this.tab, new boolean[]{true, true}, i -> {
         this.tab = i;
         this.unfocus();
         this.scroll = 0;
         this.formScroll = 0;
      }, mx, my, covered);
      int at = this.y + headH;
      if (this.tab == 1) {
         tip = pick(tip, this.drawCurrentBorder(g, hits, at, mx, my, usable));
         at += borderLineH;
      }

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
         g.fill(this.x + 1, at + 2, this.x + W - 1, at + 3, Glass.RULE);
         at += 5;
      }

      this.formTop = at;
      boolean scrolls = this.formMax > 0;
      int fy = at - this.formScroll;
      if (scrolls) {
         g.scissor(this.x, at, this.x + W, at + this.formView);
      }

      g.text(this.font, Ui.t(this.tab == 0 ? "chunkatlas.tasks.new" : "chunkatlas.border.new"), this.x + PAD, fy + 4, Glass.NOTE, false);
      int first = hits.size();
      int fmy = !scrolls || my >= at && my < at + this.formView ? my : -1000;
      tip = pick(tip, this.drawForm(g, hits, f, fy + 14, mx, fmy, partial, usable));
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

      at += this.formView;
      tip = pick(tip, this.drawFooter(g, hits, f, at, mx, my, usable));
      return tip;
   }

   private int[] measure(int room, int tasks, TasksPanel.Form f) {
      int headH = 20;
      int footerH = 26;
      int borderLineH = this.tab == 1 ? 16 : 0;
      int formFull = 14 + this.formHeight(f) + 4;
      int content = tasks * TASK_H;
      int left = Math.max(0, room - headH - footerH - formFull - borderLineH - (tasks == 0 ? 0 : 5));
      int list = Math.min(content, Math.max(TASK_H, left - left % TASK_H));
      int view = formFull;
      int h = headH + borderLineH + (tasks == 0 ? 0 : list + 5) + formFull + footerH;
      if (h > room) {
         view = Math.max(2 * ROW + 14, formFull - (h - room));
         h = headH + borderLineH + (tasks == 0 ? 0 : list + 5) + view + footerH;
      }

      return new int[]{list, view, formFull, h};
   }

   private boolean stackedBorder() {
      String[] uses = {Ui.t("chunkatlas.tasks.world_border.ignore"), Ui.t("chunkatlas.tasks.world_border.fit"), Ui.t("chunkatlas.tasks.world_border.set")};
      return this.font.width(Ui.t("chunkatlas.tasks.world_border")) + 8 + Glass.segmentsWidth(this.font, uses) > W - 2 * PAD;
   }

   private static List<Component> pick(List<Component> had, List<Component> more) {
      return more != null ? more : had;
   }

   private List<Component> drawCurrentBorder(Gfx g, List<Ui.Hit> hits, int at, int mx, int my, boolean usable) {
      String dim = this.map.shownDimension();
      BorderBook.Border b = TaskClient.border(dim);
      if (b == null) {
         g.text(this.font, Ui.t("chunkatlas.border.none"), this.x + PAD, at + 3, Glass.LABEL, false);
         return null;
      }

      String text = describe(b.area()) + (b.wrap() ? " · " + Ui.t("chunkatlas.border.wraps") : "");
      int ix = this.x + W - PAD - ICON_BOX + 3;
      g.text(this.font, Ui.fit(this.font, text, ix - this.x - PAD - 4), this.x + PAD, at + 3, Ui.WHITE);
      boolean over = Glass.over(mx, my, ix, at, ICON_BOX, ICON_BOX);
      glyph(g, ix + 3, at + 3, 2, over ? Glass.DANGER_HOT : Glass.DANGER);
      if (usable) {
         hits.add(new Ui.Hit(ix, at, ix + ICON_BOX, at + ICON_BOX, () -> TaskClient.border(dim, null)));
      }

      return over ? Glass.tip(Ui.t("chunkatlas.border.remove"), null) : null;
   }

   private List<Component> drawTask(Gfx g, List<Ui.Hit> hits, ChunkTasks.View t, int ty, int clipTop, int clipBottom, int mx, int my, boolean usable) {
      List<Component> tip = null;
      boolean paused = t.state() == TaskBook.State.PAUSED;
      boolean ended = t.state().ended();
      int ix = this.x + W - PAD - ICON_BOX + 3;
      int iy = ty + 3;
      boolean inside = my >= clipTop && my < clipBottom;
      int[][] icons = ended ? new int[0][] : t.area() != null ? new int[][]{{2}, {3}, {paused ? 1 : 0}} : new int[][]{{2}, {paused ? 1 : 0}};
      int nameRight = ix;
      for (int[] icon : icons) {
         int kind = icon[0];
         boolean over = inside && Glass.over(mx, my, ix, iy, ICON_BOX, ICON_BOX);
         int colour = kind == 2 ? (over ? Glass.DANGER_HOT : Glass.DANGER) : over ? Ui.WHITE : Glass.signColour();
         glyph(g, ix + 3, iy + 3, kind, colour);
         if (usable && inside) {
            Runnable action = switch (kind) {
               case 0 -> () -> TaskClient.pause(t.id(), true);
               case 1 -> () -> TaskClient.pause(t.id(), false);
               case 2 -> () -> TaskClient.cancel(t.id());
               default -> () -> this.useAsBorder(t);
            };
            hits.add(new Ui.Hit(ix, Math.max(iy, clipTop), ix + ICON_BOX, Math.min(iy + ICON_BOX, clipBottom), action));
         }

         if (over) {
            tip = Glass.tip(Ui.t(switch (kind) {
               case 0 -> "chunkatlas.tasks.pause";
               case 1 -> "chunkatlas.tasks.resume";
               case 2 -> "chunkatlas.tasks.cancel";
               default -> "chunkatlas.tasks.use_as_border";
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

   static String describe(Area a) {
      String r = a.shape().twoRadii() ? Ui.t("chunkatlas.tasks.radius2", Math.round(a.rx()), Math.round(a.rz())) : Ui.t("chunkatlas.tasks.radius1", Math.round(a.rx()));
      return Ui.t("chunkatlas.tasks.shape." + a.shape().id()) + " · " + Math.round(Math.floor(a.cx())) + ", " + Math.round(Math.floor(a.cz())) + " · " + r;
   }

   private int formHeight(TasksPanel.Form f) {
      int h = ROW + (f.shape == Area.Shape.RECTANGLE ? SEG_ROW + (this.stacked("chunkatlas.tasks.rect", this.rectModes()) ? ROW : 0) : 0);
      h += f.corners() ? 2 * ROW : SEG_ROW + (f.centre == 3 ? ROW : 0) + ROW;
      if (this.tab == 0) {
         h += (this.stackedBorder() ? ROW : 0) + SEG_ROW + (this.worldBorder == ChunkTasks.WorldBorderUse.SET.ordinal() ? ROW : 0) + ROW;
         h += (this.stacked("chunkatlas.tasks.existing", this.existingChoices()) ? ROW : 0) + SEG_ROW + ROW;
      } else {
         h += ROW;
      }

      return h;
   }

   private String[] rectModes() {
      return new String[]{Ui.t("chunkatlas.tasks.rect.size"), Ui.t("chunkatlas.tasks.rect.corners")};
   }

   private String[] existingChoices() {
      return new String[]{Ui.t("chunkatlas.tasks.existing.skip"), Ui.t("chunkatlas.tasks.existing.load")};
   }

   private boolean stacked(String labelKey, String[] choices) {
      return this.font.width(Ui.t(labelKey)) + 8 + Glass.segmentsWidth(this.font, choices) > W - 2 * PAD;
   }

   private int choiceRow(Gfx g, List<Ui.Hit> hits, String labelKey, String[] choices, int chosen, IntConsumer pick, int[] at, int mx, int my) {
      int right = this.x + W - PAD;
      if (this.stacked(labelKey, choices)) {
         label(g, labelKey, this.x + PAD, at[0] - 2);
         at[0] += ROW;
      } else {
         label(g, labelKey, this.x + PAD, at[0] + 2);
      }

      boolean[] can = new boolean[choices.length];
      java.util.Arrays.fill(can, true);
      int over = Glass.segments(g, this.font, hits, right - Glass.segmentsWidth(this.font, choices), at[0], choices, chosen, can, pick, mx, my, false);
      at[0] += SEG_ROW;
      return over;
   }

   private List<Component> drawForm(Gfx g, List<Ui.Hit> hits, TasksPanel.Form f, int at, int mx, int my, float partial, boolean usable) {
      List<Component> tip = null;
      int left = this.x + PAD;
      int right = this.x + W - PAD;
      label(g, "chunkatlas.tasks.shape", left, at);
      int sx = right - SHAPES.length * SHAPE_BOX;
      for (int i = 0; i < SHAPES.length; i++) {
         Area.Shape s = SHAPES[i];
         int bx = sx + i * SHAPE_BOX;
         int by = at;
         boolean on = f.shape == s;
         boolean over = Glass.over(mx, my, bx, by, SHAPE_BOX, SHAPE_BOX);
         if (on) {
            g.fill(bx, by, bx + SHAPE_BOX, by + SHAPE_BOX, Glass.HOT);
            g.fill(bx + 2, by + SHAPE_BOX, bx + SHAPE_BOX - 2, by + SHAPE_BOX + 1, Glass.ACCENT);
         } else if (over) {
            g.fill(bx, by, bx + SHAPE_BOX, by + SHAPE_BOX, Glass.TINT);
         }

         int ix = bx + (SHAPE_BOX - TaskLayer.ICON) / 2;
         int iy = by + (SHAPE_BOX - TaskLayer.ICON) / 2;
         TaskLayer.icon(g, s, ix + 1, iy + 1, Glass.SHADOW);
         TaskLayer.icon(g, s, ix, iy, Ui.WHITE);
         hits.add(new Ui.Hit(bx, by, bx + SHAPE_BOX, by + SHAPE_BOX, () -> f.shape = s));
         if (over) {
            tip = Glass.tip(Ui.t("chunkatlas.tasks.shape." + s.id()), null);
         }
      }

      at += ROW;
      if (f.shape == Area.Shape.RECTANGLE) {
         int[] pos = {at};
         int o = this.choiceRow(g, hits, "chunkatlas.tasks.rect", this.rectModes(), f.twoCorners ? 1 : 0, i -> this.setCorners(f, i == 1), pos, mx, my);
         if (o >= 0) {
            tip = Glass.tip(Ui.t(o == 1 ? "chunkatlas.tasks.rect.corners.tip" : "chunkatlas.tasks.rect.size.tip"), null);
         }

         at = pos[0];
      }

      if (f.corners()) {
         label(g, "chunkatlas.tasks.corner1", left, at);
         this.boxes(g, right, at, partial, mx, my, f.c1x, f.c1z, null);
         at += ROW;
         label(g, "chunkatlas.tasks.corner2", left, at);
         this.boxes(g, right, at, partial, mx, my, f.c2x, f.c2z, null);
         at += ROW;
      } else {
         label(g, "chunkatlas.tasks.centre", left, at + 2);
         String[] centres = {
            Ui.t("chunkatlas.tasks.centre.you"), Ui.t("chunkatlas.tasks.centre.spawn"), Ui.t("chunkatlas.tasks.centre.selection"), Ui.t("chunkatlas.tasks.centre.xz")
         };
         String dim = this.map.shownDimension();
         boolean here = this.mc.level != null && dim != null && dim.equals(Ids.of(this.mc.level.dimension()));
         double[] sel = this.selectionMiddle();
         boolean[] can = {here, here, sel != null, true};
         int over = Glass.segments(g, this.font, hits, right - Glass.segmentsWidth(this.font, centres), at, centres, f.centre, can, i -> {
            f.centre = i;
            if (i == 2) {
               f.selection = this.selectionMiddle();
            }
         }, mx, my, false);
         if (over >= 0 && !can[over]) {
            tip = Glass.tip(Ui.t(over == 2 ? "chunkatlas.tasks.centre.no_selection" : "chunkatlas.tasks.centre.elsewhere"), null);
         } else if (over == 2) {
            tip = Glass.tip(Ui.t("chunkatlas.tasks.centre.selection.tip"), null);
         }

         if (f.centre == 2 && f.selection == null) {
            f.selection = sel;
         }

         at += SEG_ROW;
         if (f.centre == 3) {
            label(g, "chunkatlas.tasks.xz", left, at);
            this.boxes(g, right, at, partial, mx, my, f.cx, f.cz, null);
            at += ROW;
         }

         label(g, "chunkatlas.tasks.radius", left, at);
         this.boxes(g, right, at, partial, mx, my, f.r1, f.shape.twoRadii() ? f.r2 : null, Ui.t("chunkatlas.tasks.blocks"));
         at += ROW;
      }

      if (this.tab == 0) {
         if (this.stackedBorder()) {
            label(g, "chunkatlas.tasks.world_border", left, at - 2);
            at += ROW;
         } else {
            label(g, "chunkatlas.tasks.world_border", left, at + 2);
         }

         String[] uses = {Ui.t("chunkatlas.tasks.world_border.ignore"), Ui.t("chunkatlas.tasks.world_border.fit"), Ui.t("chunkatlas.tasks.world_border.set")};
         int o = Glass.segments(g, this.font, hits, right - Glass.segmentsWidth(this.font, uses), at, uses, this.worldBorder, new boolean[]{true, true, true}, i -> {
            this.worldBorder = i;
            this.unfocus();
         }, mx, my, false);
         if (o >= 0) {
            tip = Glass.tip(Ui.t("chunkatlas.tasks.world_border." + new String[]{"ignore", "fit", "set"}[o] + ".tip"), null);
         }

         at += SEG_ROW;
         if (this.worldBorder == ChunkTasks.WorldBorderUse.SET.ordinal()) {
            label(g, "chunkatlas.tasks.new_border", left, at);
            this.boxes(g, right, at, partial, mx, my, this.borderSize, null, Ui.t("chunkatlas.tasks.square_blocks", Ui.count(number(this.borderSize, 0))));
            at += ROW;
         }

         label(g, "chunkatlas.tasks.at_once", left, at);
         int n = TaskClient.atOnce();
         int bx = right - 15;
         int sy = at + 1;
         Glass.button(g, this.font, hits, bx, sy, Glass.STEP_BUTTON, Glass.STEP_BUTTON, "+", ButtonKind.NORMAL, mx, my, usable && n < TaskBook.MAX_AT_ONCE ? () -> TaskClient.atOnce(n + 1) : null);
         int vx = bx - 4 - 22;
         UiPieces.COUNT_BOX.draw(g, vx, sy, 22, Glass.STEP_BUTTON);
         g.centered(this.font, Integer.toString(n), vx + 11, sy + 4, Ui.WHITE);
         Glass.button(g, this.font, hits, vx - 4 - 15, sy, Glass.STEP_BUTTON, Glass.STEP_BUTTON, "−", ButtonKind.NORMAL, mx, my, usable && n > 1 ? () -> TaskClient.atOnce(n - 1) : null);
         if (Glass.over(mx, my, this.x, at, W, ROW) && Glass.over(mx, my, this.x, at, vx - 4 - 15 - this.x, ROW)) {
            tip = Glass.tip(Ui.t("chunkatlas.tasks.at_once.tip"), null);
         }

         at += ROW;
         int[] pos = {at};
         int lo = this.choiceRow(g, hits, "chunkatlas.tasks.existing", this.existingChoices(), this.load ? 1 : 0, i -> this.load = i == 1, pos, mx, my);
         if (lo >= 0) {
            tip = Glass.tip(Ui.t(lo == 1 ? "chunkatlas.tasks.existing.load.tip" : "chunkatlas.tasks.existing.skip.tip"), null);
         }

         at = pos[0];
         Glass.check(g, this.font, hits, left, at + 4, Ui.t("chunkatlas.tasks.all_dimensions"), this.allDims, () -> this.allDims = !this.allDims);
         if (Glass.over(mx, my, left, at, W - 2 * PAD, ROW)) {
            tip = Glass.tip(Ui.t("chunkatlas.tasks.all_dimensions.tip"), null);
         }
      } else {
         Glass.check(g, this.font, hits, left, at + 4, Ui.t("chunkatlas.border.wrap"), this.wrap, () -> this.wrap = !this.wrap);
         if (Glass.over(mx, my, left, at, W - 2 * PAD, ROW)) {
            tip = Glass.tip(Ui.t("chunkatlas.border.wrap.tip"), null);
         }
      }

      return tip;
   }

   private void label(Gfx g, String key, int left, int at) {
      g.text(this.font, Ui.t(key), left, at + 5, Ui.WHITE);
   }

   private void boxes(Gfx g, int right, int at, float partial, int mx, int my, EditBox a, EditBox b, String after) {
      int bw = 40;
      int x = right;
      if (after != null) {
         x -= this.font.width(after);
         g.text(this.font, after, x, at + 5, Glass.LABEL, false);
         x -= 5;
      }

      EditBox[] order = b == null ? new EditBox[]{a} : new EditBox[]{b, a};
      for (int i = 0; i < order.length; i++) {
         x -= bw;
         EditBox box = order[i];
         box.setX(x);
         box.setY(at + 2);
         box.setWidth(bw);
         box.visible = true;
         g.widget(box, mx, my, partial);
         if (i == 0 && b != null) {
            x -= this.font.width("×") + 6;
            g.text(this.font, "×", x + 3, at + 5, Glass.LABEL, false);
         }
      }
   }

   private List<Component> drawFooter(Gfx g, List<Ui.Hit> hits, TasksPanel.Form f, int at, int mx, int my, boolean usable) {
      Glass.parts(g, this.x, this.y, W, this.h, -1, at);
      int by = at + 5;
      Area a = this.area(f);
      long n = a == null ? 0L : this.chunksOf(a);
      boolean tooBig = this.tab == 0 && n > TaskBook.MAX_CHUNKS;
      if (tooBig) {
         g.text(this.font, Ui.t("chunkatlas.tasks.too_big"), this.x + PAD, by + 5, Glass.DANGER);
      } else if (a != null) {
         long sum = this.tab == 0 && this.allDims ? n * this.dimensions(this.map.shownDimension()).size() : n;
         g.text(this.font, Ui.plural("chunkatlas.tasks.count", sum), this.x + PAD, by + 5, Glass.ACCENT);
      }

      String yes = Ui.t(this.tab == 0 ? "chunkatlas.tasks.start" : "chunkatlas.border.set_button");
      String no = Ui.t("chunkatlas.confirm.cancel");
      int yw = this.font.width(yes) + 16;
      int nw = this.font.width(no) + 16;
      int right = this.x + W - PAD;
      boolean offline = this.tab == 0 && this.map.tasksOffline();
      boolean ok = (usable || offline) && a != null && n > 0 && !tooBig;
      Glass.button(g, this.font, hits, right - yw, by, yw, Glass.ROW_BUTTON_H, yes, ButtonKind.MAIN, mx, my, ok ? (this.tab == 0 ? this::start : this::setBorder) : null);
      Glass.button(g, this.font, hits, right - yw - 5 - nw, by, nw, Glass.ROW_BUTTON_H, no, ButtonKind.NORMAL, mx, my, this::close);
      if (offline && Glass.over(mx, my, right - yw, by, yw, 18)) {
         return Glass.tip(Ui.t("chunkatlas.tasks.start.offline"), null);
      }

      if (!usable && Glass.over(mx, my, right - yw, by, yw, 18)) {
         String why = TaskClient.blocked();
         return why == null ? null : Glass.tip(why, null);
      }

      return null;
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
               g.fill(gx, gy, gx + 8, gy + 1, c);
               g.fill(gx, gy + 7, gx + 8, gy + 8, c);
               g.fill(gx, gy + 1, gx + 1, gy + 7, c);
               g.fill(gx + 7, gy + 1, gx + 8, gy + 7, c);
               g.fill(gx + 3, gy + 3, gx + 5, gy + 5, c);
            }
         }
      }
   }

   void tourSet(Area.Shape shape, int cx, int cz, int radius, int border, int borderSize) {
      this.open(0);
      this.task.shape = shape;
      this.task.centre = 3;
      this.task.cx.setValue(Integer.toString(cx));
      this.task.cz.setValue(Integer.toString(cz));
      this.task.r1.setValue(Integer.toString(radius));
      this.task.r2.setValue(Integer.toString(radius));
      this.worldBorder = border;
      this.borderSize.setValue(Integer.toString(borderSize));
   }

   int tourOverflow(int guiWidth, int guiHeight) {
      this.open(0);
      this.tab = 0;
      int top = Glass.MARGIN + Glass.tabsHeight() + 6;
      int room = guiHeight - Glass.MARGIN - top;
      int[] lay = this.measure(room, TaskClient.tasks().size(), this.task);
      String[] uses = {Ui.t("chunkatlas.tasks.world_border.ignore"), Ui.t("chunkatlas.tasks.world_border.fit"), Ui.t("chunkatlas.tasks.world_border.set")};
      int n = 0;
      int row = Glass.segmentsWidth(this.font, uses) + (this.stackedBorder() ? 0 : this.font.width(Ui.t("chunkatlas.tasks.world_border")) + 8);
      if (row > W - 2 * PAD || row + 2 * PAD > guiWidth) {
         n += uses.length;
      }

      if (lay[3] > room) {
         n += 1;
      }

      if (W > guiWidth) {
         n += 1;
      }

      return n;
   }

   void tourOptions(boolean corners, boolean allDimensions, boolean loadExisting) {
      this.open(0);
      this.tab = 0;
      this.task.shape = Area.Shape.RECTANGLE;
      this.setCorners(this.task, corners);
      this.allDims = allDimensions;
      this.load = loadExisting;
   }

   void tourStart() {
      this.start();
   }

   void tourBorder(Area.Shape shape, int cx, int cz, int radius, boolean wrap) {
      this.open(1);
      this.border.shape = shape;
      this.border.centre = 3;
      this.border.cx.setValue(Integer.toString(cx));
      this.border.cz.setValue(Integer.toString(cz));
      this.border.r1.setValue(Integer.toString(radius));
      this.wrap = wrap;
      this.setBorder();
   }
}
