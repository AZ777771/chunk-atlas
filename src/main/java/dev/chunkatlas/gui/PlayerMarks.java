package dev.chunkatlas.gui;

import dev.chunkatlas.engine.LabelPlacer;
import dev.chunkatlas.engine.PlayerRules;
import dev.chunkatlas.engine.RadarRules;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Skin;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientPacketListener;

public final class PlayerMarks {
   public static final int NAMES_MINIMAP = 4;
   public static final int NAMES_WORLD = 12;
   public static final int LISTED = 5;
   private static final int HEAD = 8;
   private static final float MERGE = 6.0F;
   private static final int BELOW = 11;

   private PlayerMarks() {
   }

   public static boolean npc(Minecraft mc, UUID id) {
      ClientPacketListener net = mc.getConnection();
      return PlayerRules.npc(PlayerRules.version(id), net != null && net.getPlayerInfo(id) != null, net == null ? 0 : net.getOnlinePlayers().size());
   }

   public static final class Batch {
      private String[] names = new String[16];
      private Skin[] skins = new Skin[16];
      private float[] xs = new float[16];
      private float[] ys = new float[16];
      private float[] yaws = new float[16];
      private double[] edges = new double[16];
      private int[] alphas = new int[16];
      private double[] distances = new double[16];
      private int[] order = new int[16];
      private float[] sx = new float[16];
      private float[] sy = new float[16];
      private final MarkClusters groups = new MarkClusters();
      private int n;
      private int shown;
      private final boolean fine;

      public Batch() {
         this(false);
      }

      Batch(boolean fine) {
         this.fine = fine;
      }

      private void move(Gfx g, int i, int x, int y) {
         if (this.fine) {
            ScreenPixels.mark(g, this.xs[i], this.ys[i], x, y);
         } else {
            g.push();
         }
      }

      public void clear() {
         java.util.Arrays.fill(this.names, 0, this.n, null);
         java.util.Arrays.fill(this.skins, 0, this.n, null);
         this.n = 0;
         this.shown = 0;
      }

      public void add(String name, Skin skin, float x, float y, float yaw, double edge, int alpha, double distance) {
         if (this.n == this.names.length) {
            int size = this.n * 2;
            this.names = java.util.Arrays.copyOf(this.names, size);
            this.skins = java.util.Arrays.copyOf(this.skins, size);
            this.xs = java.util.Arrays.copyOf(this.xs, size);
            this.ys = java.util.Arrays.copyOf(this.ys, size);
            this.yaws = java.util.Arrays.copyOf(this.yaws, size);
            this.edges = java.util.Arrays.copyOf(this.edges, size);
            this.alphas = java.util.Arrays.copyOf(this.alphas, size);
            this.distances = java.util.Arrays.copyOf(this.distances, size);
            this.order = new int[size];
            this.sx = new float[size];
            this.sy = new float[size];
         }

         this.names[this.n] = name;
         this.skins[this.n] = skin;
         this.xs[this.n] = x;
         this.ys[this.n] = y;
         this.yaws[this.n] = yaw;
         this.edges[this.n] = edge;
         this.alphas[this.n] = alpha;
         this.distances[this.n] = distance;
         this.n++;
      }

      public int draw(Gfx g, Font font, RadarRules.Group group, int size, boolean named, int maxNames, int[] circle, int[] bounds, int[] keep, int faded, int mouseX, int mouseY) {
         this.sort();
         this.shown = this.groups.group(this.sx, this.sy, this.n, MERGE);
         int hover = -1;
         for (int c = this.shown - 1; c >= 0; c--) {
            int i = this.order[this.groups.lead(c)];
            int x = Math.round(this.xs[i]);
            int y = Math.round(this.ys[i]);
            int count = this.groups.count(c);
            this.move(g, i, x, y);
            if (!Double.isNaN(this.edges[i])) {
               MapMarkers.face(g, x, y, this.skins[i], faded);
               MapMarkers.edgeArrow(g, x, y, this.edges[i]);
            } else if (group.mark() == RadarRules.Mark.FACES) {
               MapMarkers.face(g, x, y, this.skins[i], this.alphas[i]);
            } else {
               MobMarks.plain(g, group.mark(), x, y, this.yaws[i], this.alphas[i], size, group.colour());
            }

            if (count > 1) {
               MobMarks.count(g, x, y, count, this.alphas[i], HEAD);
            }

            g.pop();

            if (Math.abs(mouseX - x) <= HEAD - 2 && Math.abs(mouseY - y) <= HEAD - 2) {
               hover = c;
            }
         }

         if (named) {
            this.names(g, font, group, maxNames, circle, bounds, keep);
         }

         return hover;
      }

      private void names(Gfx g, Font font, RadarRules.Group group, int max, int[] circle, int[] bounds, int[] keep) {
         boolean[] wanted = new boolean[this.shown];
         int[] lx = new int[this.shown];
         int[] ly = new int[this.shown];
         int[] lw = new int[this.shown];
         for (int c = 0; c < this.shown; c++) {
            int i = this.order[this.groups.lead(c)];
            if (this.groups.count(c) != 1 || !Double.isNaN(this.edges[i])) {
               continue;
            }

            lx[c] = Math.round(this.xs[i]);
            ly[c] = Math.round(this.ys[i]) + BELOW;
            lw[c] = font.width(this.names[i]) + 4;
            int left = lx[c] - lw[c] / 2;
            wanted[c] = circle != null
               ? RadarRules.boxInCircle(circle[0], circle[1], circle[2], left, ly[c] - LabelPlacer.HEIGHT / 2, left + lw[c], ly[c] + LabelPlacer.HEIGHT / 2)
               : left >= bounds[0] && left + lw[c] <= bounds[2] && ly[c] - LabelPlacer.HEIGHT / 2 >= bounds[1] && ly[c] + LabelPlacer.HEIGHT / 2 <= bounds[3];
         }

         boolean[] label = LabelPlacer.place(wanted, lx, ly, lw, max, keep == null ? new int[0][] : new int[][]{keep});
         for (int c = 0; c < this.shown; c++) {
            if (label[c]) {
               int i = this.order[this.groups.lead(c)];
               this.move(g, i, lx[c], ly[c] - BELOW);
               MapMarkers.tagCentred(g, font, this.names[i], lx[c], ly[c], 0xFF000000 | group.colour());
               g.pop();
            }
         }
      }

      private void sort() {
         for (int i = 0; i < this.n; i++) {
            int j = i;
            while (j > 0 && this.distances[this.order[j - 1]] > this.distances[i]) {
               this.order[j] = this.order[j - 1];
               j--;
            }

            this.order[j] = i;
         }

         for (int k = 0; k < this.n; k++) {
            this.sx[k] = this.xs[this.order[k]];
            this.sy[k] = this.ys[this.order[k]];
         }
      }

      public int lead(int group) {
         return this.order[this.groups.lead(group)];
      }

      public String name(int entry) {
         return this.names[entry];
      }

      public double distance(int entry) {
         return this.distances[entry];
      }

      public int count(int group) {
         return this.groups.count(group);
      }

      public String list(int group) {
         StringBuilder out = new StringBuilder();
         float r2 = MERGE * MERGE;
         int listed = 0;
         int total = this.groups.count(group);
         for (int k = 0; k < this.n && listed < LISTED; k++) {
            int first = -1;
            for (int c = 0; c < this.shown; c++) {
               float dx = this.sx[k] - this.sx[this.groups.lead(c)];
               float dy = this.sy[k] - this.sy[this.groups.lead(c)];
               if (dx * dx + dy * dy < r2) {
                  first = c;
                  break;
               }
            }

            if (first == group) {
               out.append(listed == 0 ? "" : ", ").append(this.names[this.order[k]]);
               listed++;
            }
         }

         return total > listed ? out.append(" +").append(total - listed).toString() : out.toString();
      }
   }
}
