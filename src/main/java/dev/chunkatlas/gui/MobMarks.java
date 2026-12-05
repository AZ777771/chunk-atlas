package dev.chunkatlas.gui;

import dev.chunkatlas.engine.Clamp;
import dev.chunkatlas.engine.LabelPlacer;
import dev.chunkatlas.engine.RadarRules;
import dev.chunkatlas.minimap.Config;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.MobLook;
import dev.chunkatlas.port.Tex;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;

public final class MobMarks {
   public static final int MAX = 200;
   private static final int SHADE = 0x73;
   public static final int SMALL = 4;
   public static final int LARGE = 8;
   public static final int FACE_SMALL = 8;
   public static final int FACE_LARGE = 16;
   private static final float MERGE = 0.6F;
   private static final int[][] ARROWS = arrows();
   private static final int[][] NOSES = {{0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}};
   private static final int[][] DIGITS = {
      {7, 5, 5, 5, 7}, {2, 6, 2, 2, 7}, {7, 1, 7, 4, 7}, {7, 1, 7, 1, 7}, {5, 5, 7, 1, 1},
      {7, 4, 7, 1, 7}, {7, 4, 7, 5, 7}, {7, 1, 1, 1, 1}, {7, 5, 7, 5, 7}, {7, 5, 7, 1, 7}, {0, 2, 7, 2, 0}
   };

   private MobMarks() {
   }

   public static int size(double pxPerBlock) {
      int s = 2 * (int)Math.round(2.0 * Math.sqrt(Math.max(0.0, pxPerBlock)));
      return Clamp.clamp(s, SMALL, LARGE);
   }

   public static int size(double pxPerBlock, Config.RadarSize step) {
      return Clamp.clamp(size(pxPerBlock) + step.step, 2, LARGE + 2);
   }

   public static int face(double pxPerBlock, boolean world, Config.RadarSize step) {
      int s = Clamp.clamp(2 * (int)Math.round(4.0 * Math.sqrt(Math.max(0.0, pxPerBlock)) * (world ? 1.0 : 0.75)), world ? FACE_SMALL : FACE_SMALL * 3 / 4, world ? FACE_LARGE : FACE_LARGE * 3 / 4);
      return s + step.step * Math.max(1, s / 8);
   }

   public static void draw(Gfx g, Entity e, RadarRules.Mark mark, int x, int y, float yaw, int alpha, int size, int face, int colour) {
      if (mark == RadarRules.Mark.FACES) {
         if (!(e instanceof Mob m ? face(g, m, x, y, alpha, face) : icon(g, e, x, y, alpha, size, face))) {
            dot(g, x, y, colour, alpha, size);
         }
      } else {
         plain(g, mark, x, y, yaw, alpha, size, colour);
      }
   }

   public static void plain(Gfx g, RadarRules.Mark mark, int x, int y, float yaw, int alpha, int size, int colour) {
      if (mark != RadarRules.Mark.ARROWS || Float.isNaN(yaw)) {
         dot(g, x, y, colour, alpha, size);
      } else if (size >= 6) {
         arrow(g, x, y, yaw, colour, alpha);
      } else {
         smallArrow(g, x, y, yaw, colour, alpha);
      }
   }

   public static float facing(Entity e) {
      if (e instanceof Mob) {
         return e.getYHeadRot();
      }

      if (!(e instanceof Projectile) && RadarRules.facing(MobLook.id(e))) {
         return e.getYRot();
      }

      return RadarRules.motionYaw(e.getX() - e.xo, e.getZ() - e.zo);
   }

   public static int alpha(Entity e, Entity viewer, Config cfg) {
      return RadarRules.alpha(e.getY() - viewer.getY(), cfg.radarFade);
   }

   public static RadarRules.Kind kind(Entity e) {
      if (!(e instanceof Mob)) {
         return e instanceof ItemEntity ? RadarRules.Kind.ITEMS : RadarRules.Kind.OTHER;
      }

      return RadarRules.classifyMob(e instanceof Enemy, MobLook.neutral(e), MobLook.villager(e), MobLook.tamed(e), MobLook.provoked(e));
   }

   public static boolean hasFace(Entity e) {
      return e instanceof LivingEntity l && !(e instanceof Player) && MobFaces.has(l);
   }

   private static final Map<EntityType<?>, ItemStack> PICKS = new IdentityHashMap<>();

   private static ItemStack stack(Entity e) {
      if (e instanceof ItemEntity item) {
         return item.getItem();
      }

      if (e instanceof ItemFrame frame && !frame.getItem().isEmpty()) {
         return frame.getItem();
      }

      ItemStack stack = PICKS.get(e.getType());
      if (stack == null) {
         ItemStack pick = e.getPickResult();
         stack = pick == null || Game.hasData(pick) ? ItemStack.EMPTY : pick;
         PICKS.put(e.getType(), stack);
      }

      return stack;
   }

   private static int iconSide(int size) {
      return size >= 6 ? 12 : 8;
   }

   static int side(Entity e, RadarRules.Mark mark, int alpha, int size, int face) {
      if (mark != RadarRules.Mark.FACES) {
         return size;
      }

      if (!(e instanceof Mob)) {
         ItemStack stack = stack(e);
         if (!stack.isEmpty()) {
            return alpha == 0xFF ? iconSide(size) : size;
         }
      }

      MobFaces.Picture p = e instanceof LivingEntity l && !(e instanceof Player) ? MobFaces.shown(l) : null;
      return p == null ? size : Math.round(drawn(p, face)[2]);
   }

   private static float[] drawn(MobFaces.Picture p, int size) {
      int around = around(p, size);
      float gui = (float)Minecraft.getInstance().getWindow().getGuiScale();
      int[] fit = MobPicture.fit(p.longest(), Math.round(around * gui));
      float scale = fit[1] == 0 ? (float)around / p.longest()[fit[0]] : fit[1] / gui;
      return new float[]{fit[0], scale, scale * p.longest()[fit[0]]};
   }

   private static int around(MobFaces.Picture p, int size) {
      return p.from() == MobFaces.From.DRAWN ? size * 5 / 4 : size;
   }

   private static boolean icon(Gfx g, Entity e, int x, int y, int alpha, int size, int face) {
      ItemStack stack = stack(e);
      if (stack.isEmpty()) {
         return e instanceof LivingEntity l && !(e instanceof Player) && face(g, l, x, y, alpha, face);
      }

      if (alpha < 0xFF) {
         return false;
      }

      int px = iconSide(size);
      g.push();
      g.translate(x - px / 2, y - px / 2);
      g.scale(px / 16.0F, px / 16.0F);
      g.item(stack, 0, 0);
      g.pop();
      return true;
   }

   private static void dot(Gfx g, int x, int y, int colour, int alpha, int size) {
      int far = size >= 6 ? 2 : 1;
      g.fill(x, y, x + far + 1, y + far + 1, shade(alpha));
      g.fill(x - 1, y - 1, x + far, y + far, alpha << 24 | colour & 0xFFFFFF);
   }

   private static void smallArrow(Gfx g, int x, int y, float yaw, int colour, int alpha) {
      int[] nose = NOSES[Math.floorMod(Math.round((yaw + 180.0F) / 45.0F), 8)];
      int nx = x + nose[0] * 2;
      int ny = y + nose[1] * 2;
      int shadow = shade(alpha);
      int c = alpha << 24 | colour & 0xFFFFFF;
      g.fill(x, y, x + 3, y + 3, shadow);
      g.fill(nx + 1, ny + 1, nx + 2, ny + 2, shadow);
      g.fill(x - 1, y - 1, x + 2, y + 2, c);
      g.fill(nx, ny, nx + 1, ny + 1, c);
   }

   static void count(Gfx g, int x, int y, int n, int alpha, int size) {
      int[] glyphs = n > 9 ? new int[]{9, 10} : new int[]{n};
      int w = glyphs.length * 4 - 1;
      int left = x + size / 2 - 1;
      int top = y + Math.max(2, size / 2 - 3);
      g.fill(left - 1, top - 1, left + w + 1, top + 6, (0xB0 * alpha / 0xFF) << 24);
      int c = alpha << 24 | 0xFFFFFF;
      for (int k = 0; k < glyphs.length; k++) {
         int[] rows = DIGITS[glyphs[k]];
         int gx = left + k * 4;
         for (int r = 0; r < 5; r++) {
            for (int b = 0; b < 3; b++) {
               if ((rows[r] >> 2 - b & 1) != 0) {
                  g.fill(gx + b, top + r, gx + b + 1, top + r + 1, c);
               }
            }
         }
      }
   }

   private static void arrow(Gfx g, int x, int y, float yaw, int colour, int alpha) {
      int[] runs = ARROWS[Math.floorMod(Math.round((yaw + 180.0F) / 22.5F), 16)];
      int shadow = shade(alpha);
      for (int i = 0; i < runs.length; i += 3) {
         g.fill(x + runs[i] + 1, y + runs[i + 1] + 1, x + runs[i + 2] + 1, y + runs[i + 1] + 2, shadow);
      }

      int c = alpha << 24 | colour & 0xFFFFFF;
      for (int i = 0; i < runs.length; i += 3) {
         g.fill(x + runs[i], y + runs[i + 1], x + runs[i + 2], y + runs[i + 1] + 1, c);
      }
   }

   static boolean face(Gfx g, LivingEntity e, int x, int y, int alpha, int size) {
      MobFaces.Picture p = MobFaces.of(g, e);
      if (p == null) {
         return false;
      }

      float gui = (float)Minecraft.getInstance().getWindow().getGuiScale();
      float[] drawn = drawn(p, size);
      Tex tex = p.sizes()[(int)drawn[0]];
      float scale = drawn[1];
      g.push();
      g.translate(Math.round((x - tex.width() * scale / 2.0F) * gui) / gui, Math.round((y - tex.height() * scale / 2.0F) * gui) / gui);
      g.scale(scale, scale);
      g.blit(tex, 0, 0, 0, 0, tex.width(), tex.height(), tex.width(), tex.height(), alpha << 24 | 0xFFFFFF);
      g.pop();
      return true;
   }

   private static int shade(int alpha) {
      return (SHADE * alpha / 0xFF) << 24;
   }

   private static int[][] arrows() {
      String[][] drawn = {
         {"..XX..", ".XXXX.", "XXXXXX", "..XX..", "..XX..", "..XX.."},
         {"...XX.", ".XXXX.", "XXXXXX", "..XX..", ".XX...", ".XX..."},
         {"..XXXX", "...XXX", "..XXXX", ".XXX.X", "XXX...", ".X...."}
      };
      int[][] out = new int[16][];
      for (int d = 0; d < 16; d++) {
         boolean[] on = new boolean[64];
         for (int y = 0; y < 6; y++) {
            for (int x = 0; x < 6; x++) {
               if (drawn[d % 4 == 3 ? 1 : d % 4][y].charAt(x) != 'X') {
                  continue;
               }

               int cx = x - 3;
               int cy = y - 3;
               if (d % 4 == 3) {
                  int m = cx;
                  cx = -cy - 1;
                  cy = -m - 1;
               }

               for (int q = 0; q < d / 4; q++) {
                  int m = cx;
                  cx = -cy - 1;
                  cy = m;
               }

               on[(cy + 4) * 8 + cx + 4] = true;
            }
         }

         List<Integer> runs = new ArrayList<>();
         for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
               if (on[y * 8 + x] && (x == 0 || !on[y * 8 + x - 1])) {
                  int end = x;
                  while (end < 8 && on[y * 8 + end]) {
                     end++;
                  }

                  runs.add(x - 4);
                  runs.add(y - 4);
                  runs.add(end - 4);
               }
            }
         }

         out[d] = runs.stream().mapToInt(Integer::intValue).toArray();
      }

      return out;
   }

   public static final class Near implements Comparator<Entity> {
      private final List<Entity> list = new ArrayList<>();
      private double x;
      private double z;
      private final java.util.IdentityHashMap<EntityType<?>, Boolean> passing = new java.util.IdentityHashMap<>();
      private Config passingConfig;
      private int passingStamp;
      private Object passingLevel;

      public List<Entity> collect(Minecraft mc, Entity viewer, Config cfg) {
         this.list.clear();
         if (mc.level == null || mc.player == null) {
            return this.list;
         }

         this.x = viewer.getX();
         this.z = viewer.getZ();
         boolean items = cfg.radar(RadarRules.Kind.ITEMS).on();
         boolean other = cfg.radar(RadarRules.Kind.OTHER).on();
         Entity ridden = viewer.getVehicle();
         boolean filtering = cfg.radarFilter != RadarRules.Filter.OFF;
         if (filtering && (this.passingConfig != cfg || this.passingStamp != cfg.radarFilterStamp() || this.passingLevel != mc.level)) {
            this.passing.clear();
            this.passingConfig = cfg;
            this.passingStamp = cfg.radarFilterStamp();
            this.passingLevel = mc.level;
         }

         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof Mob) {
               if (e != viewer && e.isAlive() && !e.isInvisible() && cfg.radar(kind(e)).on() && (!filtering || this.passes(e, cfg))) {
                  this.list.add(e);
               }
            } else if ((items || other) && !(e instanceof Player) && e != viewer && e != ridden && e.isAlive() && !e.isInvisible()
               && (e instanceof ItemEntity ? items : other && !RadarRules.never(MobLook.id(e))) && (!filtering || this.passes(e, cfg))) {
               this.list.add(e);
            }
         }

         double y = viewer.getY();
         RadarRules.nearest(this.list, this, e -> e.getY() - y, cfg.radarHeight, MAX);
         return this.list;
      }

      private boolean passes(Entity e, Config cfg) {
         Boolean known = this.passing.get(e.getType());
         if (known == null) {
            known = RadarRules.passes(cfg.radarFilter, cfg.radarFilterList, MobLook.id(e));
            this.passing.put(e.getType(), known);
         }

         return known;
      }

      @Override
      public int compare(Entity a, Entity b) {
         return Double.compare(this.distance(a), this.distance(b));
      }

      private double distance(Entity e) {
         double dx = e.getX() - this.x;
         double dz = e.getZ() - this.z;
         return dx * dx + dz * dz;
      }
   }

   public static final class Batch {
      private final Entity[] mobs = new Entity[MAX];
      private final float[] xs = new float[MAX];
      private final float[] ys = new float[MAX];
      private final float[] yaws = new float[MAX];
      private final int[] alphas = new int[MAX];
      private final boolean[] notMob = new boolean[MAX];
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
         java.util.Arrays.fill(this.mobs, 0, this.n, null);
         this.n = 0;
         this.shown = 0;
      }

      public void add(Entity e, float x, float y, float yaw, int alpha) {
         if (this.n < MAX) {
            this.mobs[this.n] = e;
            this.xs[this.n] = x;
            this.ys[this.n] = y;
            this.yaws[this.n] = yaw;
            this.alphas[this.n] = alpha;
            this.notMob[this.n] = !(e instanceof Mob);
            this.n++;
         }
      }

      public int draw(Gfx g, Font font, Config cfg, int size, int face, int mouseX, int mouseY, int[] circle) {
         int largest = size;
         for (int i = 0; i < this.n; i++) {
            largest = Math.max(largest, this.side(i, cfg, size, face));
         }

         this.shown = this.groups.group(this.xs, this.ys, this.n, largest * MERGE, this.notMob);
         int hover = -1;
         boolean[] wanted = new boolean[this.shown];
         int[] lx = new int[this.shown];
         int[] ly = new int[this.shown];
         int[] lw = new int[this.shown];
         for (int c = 0; c < this.shown && cfg.radarNames; c++) {
            int i = this.groups.lead(c);
            int side = this.side(i, cfg, size, face);
            lx[c] = Math.round(this.xs[i]);
            ly[c] = Math.round(this.ys[i]) + side / 2 + 6;
            if (this.groups.count(c) == 1 && cfg.radar(kind(this.mobs[i])).names() && nameFits(font, this.mobs[i], lx[c], Math.round(this.ys[i]), side, circle)) {
               wanted[c] = true;
               lw[c] = font.width(this.mobs[i].getName().getString()) + 4;
            }
         }

         boolean[] label = LabelPlacer.place(wanted, lx, ly, lw, RadarRules.NAMES_MAX);
         for (int c = this.shown - 1; c >= 0; c--) {
            int i = this.groups.lead(c);
            int x = Math.round(this.xs[i]);
            int y = Math.round(this.ys[i]);
            RadarRules.Group group = cfg.radar(kind(this.mobs[i]));
            int side = this.side(i, cfg, size, face);
            int reach = side / 2 + 1;
            this.move(g, i, x, y);
            MobMarks.draw(g, this.mobs[i], group.mark(), x, y, this.yaws[i], this.alphas[i], size, face, group.colour());
            int count = this.groups.count(c);
            if (count > 1) {
               MobMarks.count(g, x, y, count, this.alphas[i], side);
            } else if (label[c]) {
               MapMarkers.tagCentred(g, font, this.mobs[i].getName().getString(), x, y + side / 2 + 6, 0xFF000000 | group.colour());
            }

            g.pop();

            if (Math.abs(mouseX - x) <= reach && Math.abs(mouseY - y) <= reach) {
               hover = c;
            }
         }

         return hover;
      }

      private int side(int i, Config cfg, int size, int face) {
         return MobMarks.side(this.mobs[i], cfg.radar(kind(this.mobs[i])).mark(), this.alphas[i], size, face);
      }

      private static boolean nameFits(Font font, Entity mob, int x, int y, int size, int[] circle) {
         if (circle == null) {
            return true;
         }

         int w = font.width(mob.getName().getString()) + 4;
         int ty = y + size / 2 + 6;
         return RadarRules.boxInCircle(circle[0], circle[1], circle[2], x - w / 2, ty - 5, x - w / 2 + w, ty + 5);
      }

      public Entity mob(int group) {
         return this.mobs[this.groups.lead(group)];
      }

      public boolean anyNotMob(int group) {
         return this.groups.flagged(group);
      }

      public int count(int group) {
         return this.groups.count(group);
      }

      public int shown() {
         return this.shown;
      }

      public int size() {
         return this.n;
      }
   }
}
