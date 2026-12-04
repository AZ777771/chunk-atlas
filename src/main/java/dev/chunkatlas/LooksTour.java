package dev.chunkatlas;

import dev.chunkatlas.engine.BlockColours;
import dev.chunkatlas.port.Reg;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

public final class LooksTour {
   private static final int SHEET = 200;
   private static final int STATES = 64;
   private volatile boolean done;

   public LooksTour(Path out, Consumer<String> say) {
      Thread worker = new Thread(() -> {
         try {
            run(out, say);
         } catch (Throwable e) {
            say.accept("looks failed: " + e);
         } finally {
            this.done = true;
         }
      }, "looks-tour");
      worker.setDaemon(true);
      worker.start();
   }

   public boolean done() {
      return this.done;
   }

   private static long used() {
      Runtime rt = Runtime.getRuntime();
      return rt.totalMemory() - rt.freeMemory();
   }

   private static int shown(int[] v) {
      return v[2] > 0 ? mul(v[0], BlockColours.defaultTint(v[2])) : v[0];
   }

   private static int mul(int c, int by) {
      return (c >> 16 & 255) * (by >> 16 & 255) / 255 << 16 | (c >> 8 & 255) * (by >> 8 & 255) / 255 << 8 | (c & 255) * (by & 255) / 255;
   }

   private static int distance(int a, int b) {
      return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255));
   }

   private static int widest(int a, int b) {
      return Math.max(Math.abs((a >> 16 & 255) - (b >> 16 & 255)), Math.max(Math.abs((a >> 8 & 255) - (b >> 8 & 255)), Math.abs((a & 255) - (b & 255))));
   }

   private record Row(String id, int[] old, int[] now, int distance) {
   }

   private static void run(Path out, Consumer<String> say) throws IOException {
      System.setProperty("java.awt.headless", "true");
      Files.createDirectories(out);
      GameColours g = new GameColours();
      List<String> ids = new ArrayList<>(Reg.blockIds());
      Collections.sort(ids);
      int n = ids.size();
      System.gc();
      long before = used();
      long[] nanos = new long[n];
      long start = System.nanoTime();
      for (int i = 0; i < n; i++) {
         long t = System.nanoTime();
         g.look(ids.get(i));
         nanos[i] = System.nanoTime() - t;
      }

      long total = System.nanoTime() - start;
      List<String> all = new ArrayList<>();
      for (String id : ids) {
         all.add("L " + id + " " + g.look(id));
      }

      Files.write(out.resolve("colours.txt"), all, StandardCharsets.UTF_8);
      Arrays.sort(nanos);
      System.gc();
      long[] use = g.textureUse();
      say.accept("blocks " + n + ": looks worked out in " + total / 1000000 + " ms, per block median " + nanos[n / 2] / 1000 + " us, p99 " + nanos[n * 99 / 100] / 1000
         + " us, max " + nanos[n - 1] / 1000 + " us");
      say.accept("failures " + g.failures() + ", blocks with a model and no answer " + g.unanswered() + "; textures kept " + use[0] + " (" + use[1] / 1024 + " KiB); heap held after "
         + (used() - before) / (1024 * 1024) + " MiB (a rough number, a collection ran)");
      for (String p : g.problems()) {
         say.accept("problem " + p);
      }

      List<Row> changed = new ArrayList<>();
      int cubes = 0;
      int cubesDifferent = 0;
      int visible = 0;
      List<String> cubeList = new ArrayList<>();
      for (String id : ids) {
         Block block = Reg.block(id);
         BlockState state = block.defaultBlockState();
         if (state.getRenderShape() == RenderShape.INVISIBLE || state.isAir()) {
            continue;
         }

         int[] now = g.view(state, null);
         int[] old = g.oldView(state);
         if (now == null || old == null) {
            continue;
         }

         visible++;
         boolean same = now[0] == old[0] && now[1] == old[1] && now[2] == old[2];
         if (Block.isShapeFullBlock(state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO))) {
            cubes++;
            if (!same) {
               cubesDifferent++;
               cubeList.add(id);
            }
         }

         if (!same) {
            changed.add(new Row(id, old, now, distance(shown(old), shown(now)) + Math.abs(old[1] - now[1]) / 4));
         }
      }

      say.accept("blocks with a model compared " + visible + ", changed " + changed.size() + "; full cubes compared " + cubes + ", different " + cubesDifferent
         + (cubeList.isEmpty() ? "" : " e.g. " + cubeList.subList(0, Math.min(12, cubeList.size()))));
      List<String> lines = new ArrayList<>();
      lines.add("block old(rgb fill tint) new(rgb fill tint)");
      for (Row r : changed) {
         lines.add(String.format("%s %06X %d %d  %06X %d %d", r.id(), r.old()[0], r.old()[1], r.old()[2], r.now()[0], r.now()[1], r.now()[2]));
      }

      Files.write(out.resolve("looks-changed.txt"), lines, StandardCharsets.UTF_8);
      changed.sort((a, b) -> Integer.compare(b.distance(), a.distance()));
      sheet(g, out.resolve("looks-sheet.png"), changed.subList(0, Math.min(SHEET, changed.size())), say);
      say.accept("sheet " + out.resolve("looks-sheet.png") + " (" + Math.min(SHEET, changed.size()) + " blocks), list " + out.resolve("looks-changed.txt"));

      long statesStart = System.nanoTime();
      int varying = 0;
      int checked = 0;
      long statesRead = 0L;
      for (String id : ids) {
         if (System.nanoTime() - statesStart > 240_000_000_000L) {
            break;
         }

         Block block = Reg.block(id);
         BlockState base = block.defaultBlockState();
         if (base.getRenderShape() == RenderShape.INVISIBLE || base.isAir()) {
            continue;
         }

         try {
            int[] ref = g.view(base, null);
            if (ref == null) {
               continue;
            }

            checked++;
            int k = 0;
            for (BlockState s : block.getStateDefinition().getPossibleStates()) {
               if (s == base || k++ >= STATES || s.getRenderShape() == RenderShape.INVISIBLE) {
                  continue;
               }

               statesRead++;
               int[] v = g.view(s, null);
               if (v != null && widest(shown(v), shown(ref)) > 24) {
                  varying++;
                  break;
               }
            }
         } catch (RuntimeException e) {
            say.accept("state check failed for " + id + ": " + e);
         }
      }

      say.accept("blocks with a state that differs from the default state by more than 24 in a channel: " + varying + " (up to " + STATES + " states each, " + statesRead
         + " states read in " + (System.nanoTime() - statesStart) / 1000000 + " ms, " + checked + " of " + ids.size() + " blocks checked)");
   }

   private static void sheet(GameColours g, Path file, List<Row> rows, Consumer<String> say) throws IOException {
      int columns = 5;
      int per = (rows.size() + columns - 1) / columns;
      int cw = 360;
      int ch = 72;
      BufferedImage image = new BufferedImage(columns * cw, Math.max(1, per) * ch, BufferedImage.TYPE_INT_RGB);
      Graphics2D gfx = image.createGraphics();
      gfx.setColor(new Color(0x202020));
      gfx.fillRect(0, 0, image.getWidth(), image.getHeight());
      gfx.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
      int[] grid = new int[256];
      for (int i = 0; i < rows.size(); i++) {
         Row r = rows.get(i);
         int x = i / per * cw;
         int y = i % per * ch;
         gfx.setColor(new Color(shown(r.old())));
         gfx.fillRect(x + 4, y + 4, 32, 64);
         gfx.setColor(new Color(shown(r.now())));
         gfx.fillRect(x + 36, y + 4, 32, 64);
         g.view(Reg.block(r.id()).defaultBlockState(), grid);
         for (int p = 0; p < 256; p++) {
            int c = grid[p];
            int a = c >>> 24;
            int back = (p % 16 + p / 16) % 2 == 0 ? 0x404040 : 0x505050;
            int rgb = c & 0xFFFFFF;
            int mixed = 0;
            for (int s = 16; s >= 0; s -= 8) {
               mixed |= ((rgb >> s & 255) * a + (back >> s & 255) * (255 - a)) / 255 << s;
            }

            gfx.setColor(new Color(mixed));
            gfx.fillRect(x + 72 + p % 16 * 4, y + 4 + p / 16 * 4, 4, 4);
         }

         gfx.setColor(Color.WHITE);
         String name = r.id().startsWith("minecraft:") ? r.id().substring(10) : r.id();
         gfx.drawString(name.length() > 36 ? name.substring(0, 36) : name, x + 142, y + 24);
         gfx.setColor(Color.LIGHT_GRAY);
         gfx.drawString(String.format("%06X > %06X", shown(r.old()), shown(r.now())), x + 142, y + 40);
         gfx.drawString("fill " + r.old()[1] + " > " + r.now()[1], x + 142, y + 54);
      }

      gfx.dispose();
      javax.imageio.ImageIO.write(image, "png", file.toFile());
   }
}
