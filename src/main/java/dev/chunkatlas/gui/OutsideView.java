package dev.chunkatlas.gui;

import dev.chunkatlas.ChunkAtlas;
import dev.chunkatlas.engine.Background;
import dev.chunkatlas.engine.BottomLayout;
import dev.chunkatlas.engine.DroppedFiles;
import dev.chunkatlas.engine.OutsideFiles;
import dev.chunkatlas.engine.ReadOut;
import dev.chunkatlas.engine.RecentFiles;
import dev.chunkatlas.engine.Refused;
import dev.chunkatlas.engine.TopLayout;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class OutsideView {
   static final int LEFT = 8;
   private static final int LINE = 12;

   private OutsideView() {
   }

   record Found(OutsideFiles files, boolean own) {
      private Path inSaves() {
         return Game.levelFolder(Minecraft.getInstance(), this.files.folder().getFileName().toString());
      }

      boolean is(Path world) {
         try {
            return this.files.files() == null && Files.isSameFile(this.files.folder(), world);
         } catch (IOException e) {
            return false;
         }
      }

      MapScreen map(Screen parent) {
         if (this.own && Minecraft.getInstance().level == null) {
            return new MapScreen(parent, this.inSaves());
         }

         if (!this.own) {
            Background.start(() -> RecentFiles.remember(ChunkAtlas.home(), this.files));
         }

         return new MapScreen(parent, this.files);
      }
   }

   static Path saves() {
      return Game.levelFolder(Minecraft.getInstance(), "world").getParent();
   }

   static void read(List<Path> paths, IntConsumer percent, BooleanSupplier cancelled, Consumer<Found> done, Consumer<String> failed) {
      Minecraft mc = Minecraft.getInstance();
      Path home = ChunkAtlas.home();
      Path saves = saves();
      List<Path> given = List.copyOf(paths);
      Thread t = new Thread(() -> {
         Found found = null;
         String why = null;
         try {
            DroppedFiles d = DroppedFiles.look(given);
            OutsideFiles files = OutsideFiles.read(d, home, percent, cancelled);
            found = files == null ? null : new Found(files, d.isIn(saves));
         } catch (Refused e) {
            why = Ui.t(e.why());
         } catch (IOException | RuntimeException e) {
            why = Ui.t("chunkatlas.open.unreadable");
         }

         Found f = found;
         String problem = why;
         mc.execute(() -> {
            if (cancelled.getAsBoolean()) {
               if (f != null) {
                  close(f.files(), home, null);
               }
            } else if (f != null) {
               done.accept(f);
            } else if (problem != null) {
               failed.accept(problem);
            }
         });
      }, "Chunk Atlas opening files");
      t.setDaemon(true);
      t.start();
   }

   static void close(OutsideFiles files, Path home, ExecutorService last) {
      if (files.unpacked() == null) {
         return;
      }

      Background.start(() -> {
         try {
            if (last != null) {
               last.awaitTermination(1L, TimeUnit.HOURS);
            }

            for (int n = 0; n < 20 && !files.close(home); n++) {
               Thread.sleep(500L);
            }
         } catch (InterruptedException e) {
         }
      });
   }

   static String name(OutsideFiles f) {
      int n = f.regionFiles();
      return f.world() || n == 1 ? f.name() : Ui.plural("chunkatlas.open.regions", n);
   }

   static String why() {
      return Ui.t("chunkatlas.open.view_only.why");
   }

   static List<Component> tip(String key) {
      return Glass.tip2(Ui.t(key), why());
   }

   static void drawTitle(Gfx g, Font font, OutsideFiles f, int centre, int lo, int hi) {
      String name = Ui.fit(font, name(f), Math.max(0, hi - lo));
      String under = Ui.fit(font, Ui.t("chunkatlas.open.view_only") + " – " + Ui.version(f.version()), Math.max(0, hi - lo));
      Glass.plain(g, font, name, ReadOut.left(centre, font.width(name), lo, hi), Glass.MARGIN + 4, Ui.WHITE);
      Glass.plain(g, font, under, ReadOut.left(centre, font.width(under), lo, hi), Glass.MARGIN + 4 + LINE, Glass.QUIET);
   }

   static int titleBottom() {
      return Glass.MARGIN + 4 + 2 * LINE + 3;
   }

   static int[] readout(BottomLayout.Plan bottom, int height, int w) {
      int y = height - Glass.MARGIN - 9;
      for (TopLayout.Box b : new TopLayout.Box[]{bottom.scale(), bottom.legend(), bottom.key()}) {
         if (b != null && b.x() < LEFT + w + 4) {
            y = Math.min(y, b.y() - 4 - 9);
         }
      }

      return new int[]{LEFT, y, w, 9};
   }

   static void drawFile(Gfx g, Font font, double x0, double y0, double x1, double y1, String name) {
      int one = ScreenPixels.begin(g);
      ScreenPixels.outline(g, ScreenPixels.at(x0), ScreenPixels.at(y0), ScreenPixels.at(x1), ScreenPixels.at(y1), one, MapInk.FILE);
      g.pop();
      if (font.width(name) + 10 <= x1 - x0) {
         int x = (int)Math.floor(x0);
         int y = (int)Math.floor(y0);
         Glass.plain(g, font, name, Math.max(x, 0) + 5, Math.max(y, 0) + 6, Ui.WHITE);
      }
   }
}
