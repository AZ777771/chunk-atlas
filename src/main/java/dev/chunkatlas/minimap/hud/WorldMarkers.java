package dev.chunkatlas.minimap.hud;

import dev.chunkatlas.engine.Clamp;
import dev.chunkatlas.engine.TopLayout.Box;
import dev.chunkatlas.engine.WaypointRules;
import dev.chunkatlas.engine.WorldPinBox;
import dev.chunkatlas.engine.WorldProjection;
import dev.chunkatlas.gui.Glass;
import dev.chunkatlas.gui.MapMarkers;
import dev.chunkatlas.minimap.Config;
import dev.chunkatlas.minimap.waypoint.Waypoint;
import dev.chunkatlas.minimap.waypoint.Waypoints;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Ids;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class WorldMarkers {
   private static final double BEAM = 256.0;
   private static final double LOOK_LIMIT = 10.0;
   public static java.util.function.Consumer<double[]> tourProbe;
   private final MinimapHud hud;
   private double[] camera;
   private final Matrix4f matrix = new Matrix4f();
   private final float[] cells = new float[16];
   private final double[] clip = new double[16];

   public WorldMarkers(MinimapHud hud) {
      this.hud = hud;
   }

   public void extract(Gfx g, float partial) {
      Minecraft mc = Minecraft.getInstance();
      Config cfg = Config.get();
      if (!cfg.enabled || !cfg.waypointsInWorld || mc.player == null || mc.level == null || Waypoints.all().isEmpty()) {
         return;
      }

      Vec3 eye = Game.worldToClip(mc, partial, this.matrix);
      if (eye == null) {
         return;
      }

      this.camera = new double[]{eye.x, eye.y, eye.z};
      this.matrix.get(this.cells);
      for (int i = 0; i < 16; i++) {
         this.clip[i] = this.cells[i];
      }

      String here = Ids.of(mc.level.dimension());
      int w = g.width();
      int h = g.height();

      float scale = cfg.waypointSize.scale;
      Vec3 look = mc.player.getLookAngle();
      List<Spot> spots = new ArrayList<>();
      for (Waypoint wp : Waypoints.all()) {
         if (!wp.inWorld || wp.death && !cfg.deathpoints || !wp.inShownSet()) {
            continue;
         }

         double[] p = wp.placeIn(here);
         if (p == null) {
            continue;
         }

         double dx = p[0] - eye.x;
         double dy = p[1] + 1.0 - eye.y;
         double dz = p[2] - eye.z;
         double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
         if (distance < 2.0 || !WaypointRules.inRange(distance, cfg.hideNearer, cfg.hideFarther)) {
            continue;
         }

         double pull = distance > 64.0 ? 64.0 / distance : 1.0;
         float[] at = this.project(dx * pull, dy * pull, dz * pull, w, h);
         if (at == null || at[0] < -20 || at[1] < -20 || at[0] > w + 20 || at[1] > h + 20) {
            continue;
         }

         if (tourProbe != null && spots.isEmpty()) {
            double[] view = Game.view(mc, partial);
            float[] old = view == null ? null : WorldProjection.project(new double[]{eye.x + dx * pull, eye.y + dy * pull, eye.z + dz * pull},
               new double[]{view[0], view[1], view[2]}, new double[]{view[3], view[4], view[5], view[6]}, view[7], w, h);
            tourProbe.accept(new double[]{at[0], at[1], old == null ? -1.0 : old[1], Game.bob(mc, partial), h});
         }

         int alpha = Math.round((distance > 256.0 ? 0xB0 : 0xFF) * cfg.waypointOpacity);
         if (cfg.waypointBeam) {
            float[] top = this.project(dx * pull, (dy + BEAM) * pull, dz * pull, w, h);
            this.beam(g, at, top, wp.death ? MapMarkers.DEATH : 0xFF000000 | wp.rgb(), alpha);
         }

         spots.add(new Spot(wp, onScreen(at[0]), onScreen(at[1]), distance, WaypointRules.angle(look.x, look.y, look.z, dx, dy, dz), alpha));
      }

      double[] angles = new double[spots.size()];
      for (int i = 0; i < angles.length; i++) {
         angles[i] = spots.get(i).angle();
      }

      MinimapHud.Layout map = this.hud.drawnAt();
      Box covered = map == null ? null : new Box(map.x(), map.top(), map.box(), map.height());
      int looked = cfg.waypointLabels == Config.WaypointLabels.LOOKED_AT ? WaypointRules.lookedAt(angles, LOOK_LIMIT) : -2;
      for (int i = 0; i < spots.size(); i++) {
         Spot s = spots.get(i);
         String line = looked == -2 || looked == i ? line(cfg, s) : "";
         if (!WorldPinBox.shown(WorldPinBox.of(Math.round(s.x()), Math.round(s.y()), scale, line.isEmpty() ? 0 : mc.font.width(line)), covered)) {
            continue;
         }

         g.push();
         g.translate(s.x(), s.y());
         g.scale(scale, scale);
         MapMarkers.pin(g, mc.font, 0, 0, s.wp(), s.alpha());
         if (!line.isEmpty()) {
            int lw = mc.font.width(line);
            if (cfg.waypointBackground) {
               g.fill(-lw / 2 - 2, 3, -lw / 2 + lw + 3, 14, Glass.TAG_WORLD);
            }

            g.text(mc.font, line, -lw / 2 + 1, 5, s.alpha() << 24 | 0xFFFFFF, !cfg.waypointBackground);
         }

         g.pop();
      }
   }

   private record Spot(Waypoint wp, float x, float y, double distance, double angle, int alpha) {
   }

   private static float onScreen(float gui) {
      double scale = Minecraft.getInstance().getWindow().getGuiScale();
      return (float)(Math.round(gui * scale) / scale);
   }

   private static String line(Config cfg, Spot s) {
      String name = cfg.waypointNames ? s.wp().name : "";
      String far = cfg.waypointDistance ? Waypoints.distance(s.distance()) : "";
      return name.isBlank() ? far : far.isEmpty() ? name : name + "  " + far;
   }

   private float[] project(double dx, double dy, double dz, int w, int h) {
      double[] world = {this.camera[0] + dx, this.camera[1] + dy, this.camera[2] + dz};
      return WorldProjection.project(world, this.camera, this.clip, w, h);
   }

   private void beam(Gfx g, float[] base, float[] top, int colour, int alpha) {
      float tx = top == null ? base[0] : top[0];
      float ty = top == null ? 0.0F : top[1];
      int y0 = Math.max(0, (int)Math.min(base[1], ty));
      int y1 = Math.min(g.height(), (int)Math.max(base[1], ty));
      float span = Math.max(1.0F, Math.abs(base[1] - ty));
      int left = Math.round(base[0]);
      g.push();
      g.translate(onScreen(base[0]) - left, 0.0F);
      for (int yy = y0; yy < y1; yy += 2) {
         float t = Clamp.clamp((base[1] - yy) / span, 0.0F, 1.0F);
         float x = left + (tx - base[0]) * t;
         int a = Math.round(alpha * 0.6F * (1.0F - t * 0.8F));
         g.fill(Math.round(x) - 1, yy, Math.round(x) + 1, yy + 2, a << 24 | colour & 0xFFFFFF);
      }

      g.pop();
   }
}
