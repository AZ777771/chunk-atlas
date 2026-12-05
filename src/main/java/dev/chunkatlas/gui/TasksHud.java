package dev.chunkatlas.gui;

import dev.chunkatlas.Settings;
import dev.chunkatlas.TaskClient;
import dev.chunkatlas.engine.ChunkTasks;
import dev.chunkatlas.engine.TaskBook;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Hooks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

public final class TasksHud {
   private static final int[] BAR_WIDTHS = {84, 120, 180};
   private static final int SHOWN = 4;

   private TasksHud() {
   }

   public static void register() {
      Hooks.hud("chunkatlas:tasks", Hooks.Under.CHAT, TasksHud::progress);
   }

   private static void progress(Gfx g, float partial) {
      Minecraft mc = Minecraft.getInstance();
      if (!Settings.tasksHud() || mc.level == null || Game.screen(mc) != null) {
         return;
      }

      List<ChunkTasks.View> shown = new ArrayList<>();
      for (ChunkTasks.View t : TaskClient.tasks()) {
         if (!t.state().ended() && shown.size() < SHOWN) {
            shown.add(t);
         }
      }

      if (shown.isEmpty()) {
         return;
      }

      List<String> lines = new ArrayList<>();
      int w = BAR_WIDTHS[Settings.tasksHudWidth()];
      for (ChunkTasks.View t : shown) {
         String line = Ui.dimension(t.dimension()) + " · " + t.percent() + "%";
         if (t.hold() > 0) {
            line += " · " + GeneratePanel.holdText(t);
         } else if (t.state() == TaskBook.State.PAUSED) {
            line += " · " + Ui.t("chunkatlas.tasks.paused");
         } else if (t.state() == TaskBook.State.WAITING) {
            line += " · " + Ui.t("chunkatlas.tasks.waiting");
         } else if (t.secondsLeft() >= 0) {
            line += " · " + GeneratePanel.left(t.secondsLeft());
         }

         lines.add(line);
         w = Math.max(w, mc.font.width(line));
      }

      int rowH = 16;
      int pw = w + 10;
      int ph = shown.size() * rowH + 4;
      int corner = Settings.tasksHudCorner();
      int x = (corner & 1) == 0 ? 4 : g.width() - 4 - pw;
      int y = (corner & 2) == 0 ? 4 : g.height() - 4 - ph - ((corner & 1) == 0 ? 40 : 0);
      Glass.panel(g, x, y, pw, ph);
      int ty = y + 3;
      for (int i = 0; i < shown.size(); i++) {
         ChunkTasks.View t = shown.get(i);
         boolean running = t.state() == TaskBook.State.RUNNING && t.hold() == 0;
         g.text(mc.font, lines.get(i), x + 5, ty, running ? Ui.WHITE : Glass.LABEL);
         int by = ty + 10;
         g.fill(x + 5, by, x + 5 + w, by + 2, Glass.FAINT);
         int filled = t.total() <= 0 ? w : (int)((long)w * Math.min(t.done(), t.total()) / t.total());
         g.fill(x + 5, by, x + 5 + filled, by + 2, running ? Glass.ACCENT : Glass.NOTE);
         ty += rowH;
      }
   }
}
