package dev.chunkatlas.minimap.hud;

import dev.chunkatlas.Footsteps;
import dev.chunkatlas.Settings;
import dev.chunkatlas.engine.ChunkHeat;
import dev.chunkatlas.engine.Clamp;
import dev.chunkatlas.engine.InfoLines;
import dev.chunkatlas.engine.InfoText;
import dev.chunkatlas.engine.MinimapMatch;
import dev.chunkatlas.engine.MinimapRules;
import dev.chunkatlas.engine.RadarRules;
import dev.chunkatlas.engine.SmartZoom;
import dev.chunkatlas.theme.BlockSide;
import dev.chunkatlas.theme.Drawn;
import dev.chunkatlas.gui.BorderLine;
import dev.chunkatlas.gui.Glass;
import dev.chunkatlas.gui.MapInk;
import dev.chunkatlas.gui.MapMarkers;
import dev.chunkatlas.gui.MobMarks;
import dev.chunkatlas.gui.PlayerMarks;
import dev.chunkatlas.gui.Ui;
import dev.chunkatlas.gui.UiPieces;
import dev.chunkatlas.minimap.Config;
import dev.chunkatlas.minimap.map.MapCache;
import dev.chunkatlas.minimap.map.SeedTiles;
import dev.chunkatlas.minimap.waypoint.Waypoint;
import dev.chunkatlas.minimap.waypoint.Waypoints;
import dev.chunkatlas.port.BlockLooks;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Ids;
import dev.chunkatlas.port.Skin;
import dev.chunkatlas.port.Tex;
import dev.chunkatlas.theme.Keys;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;

public final class MinimapHud {
   public static int FRAME = Keys.MINIMAP_FRAME.normal;
   public static int PAPER = Keys.MINIMAP_BLANK.normal;
   public static int CAVE_BLANK = Keys.MINIMAP_CAVE_BLANK.normal;
   public static int CENTRE_LINE = Keys.MINIMAP_CENTRE.normal;
   public static int COMPASS_NORTH = Keys.COMPASS_NORTH.normal;
   public static int COMPASS = Keys.COMPASS.normal;
   public static int BAR = Keys.COMPASS_BAR.normal;
   public static int BAR_MARK = Keys.COMPASS_MARK.normal;
   public static int BAR_BETWEEN = Keys.COMPASS_BETWEEN.normal;
   public static int FADE_SQUARE = Keys.MINIMAP_FADE_SQUARE.normal;
   public static int FADE_SQUARE_STEPS = Keys.MINIMAP_FADE_SQUARE_STEPS.normal;
   public static int FADE_ROUND = Keys.MINIMAP_FADE_ROUND.normal;
   public static int FADE_ROUND_STEPS = Keys.MINIMAP_FADE_ROUND_STEPS.normal;
   public static int BLOCK_DARK = Keys.MINIMAP_BLOCK_DARK.normal;
   private static final int BAR_H = 10;
   private static final int BAR_GAP = 2;
   private static final float BAR_DEGREES = 120.0F;
   private static final String[] DIRECTIONS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
   private static final int FADED = 0x90;
   private static final int PINNED = 14;
   private static final int FOOTSTEPS_SHOWN = 600;
   private static final int MAX_TEXELS = 512;
   private static final int LINE = 10;
   private static final int INFO_PAD = 2;
   private static final int INFO_GAP = 2;
   private static final int BOSS_HALF = 91;
   public static final int CUSTOM_MIN = 48;
   public static final int CUSTOM_MAX = 320;

   private final MapCache cache;
   private final Slimes slimes = new Slimes();
   private final MobMarks.Near near = new MobMarks.Near();
   private final MobMarks.Batch marked = new MobMarks.Batch();
   private final int[] radarCounts = new int[RadarRules.Kind.values().length];
   private final float[] spot = new float[2];
   private final Terrain terrain = new Terrain();
   private final Terrain.Look look = new Terrain.Look();
   private float[] strips = new float[0];
   private Tex ring;
   private int ringKey;
   private boolean enlarged;
   private boolean hiddenForScreen;
   private boolean hasItem = true;
   private int effectRows;
   private int bossBars;
   private int shifted;
   private int bottom;

   public void tick(Minecraft mc, Config cfg) {
      if (mc.player == null) {
         this.hasItem = true;
         this.effectRows = 0;
         this.bossBars = 0;
         return;
      }

      this.hasItem = switch (cfg.needsItem) {
         case OFF -> true;
         case COMPASS -> Game.hasItem(mc, (ItemStack stack) -> stack.is(Items.COMPASS));
         case MAP -> Game.hasItem(mc, (ItemStack stack) -> stack.is(Items.MAP) || stack.is(Items.FILLED_MAP));
      };
      int rows = 0;
      if (cfg.moveForEffects) {
         for (net.minecraft.world.effect.MobEffectInstance e : mc.player.getActiveEffects()) {
            if (e.showIcon()) {
               rows = Math.max(rows, Game.beneficial(e) ? 1 : 2);
            }
         }
      }

      this.effectRows = rows;
      this.bossBars = cfg.moveForEffects ? MinimapRules.bossBarsDrawn(Game.bossBars(mc), mc.getWindow().getGuiScaledHeight()) : 0;
   }

   public Layout drawnAt() {
      return this.drawnAt;
   }

   private Layout drawnAt;

   public int shifted() {
      return this.shifted;
   }

   public int bottom() {
      return this.bottom;
   }

   private boolean shows(Minecraft mc, Config cfg) {
      net.minecraft.client.gui.screens.Screen screen = Game.screen(mc);
      MinimapRules.Screen kind = screen == null ? MinimapRules.Screen.NONE : screen instanceof ChatScreen ? MinimapRules.Screen.CHAT : MinimapRules.Screen.OTHER;
      return MinimapRules.shown(cfg.hideScreen, cfg.hideDebug, cfg.hideChat, kind, cfg.hideDebug && Game.debugOpen(mc), cfg.needsItem != Config.NeedsItem.OFF, this.hasItem);
   }
   public MinimapHud(MapCache cache) {
      this.cache = cache;
   }

   public static String decoration(String name) {
      return "minecraft:textures/map/decorations/" + name + ".png";
   }

   public void enlarged(boolean on) {
      this.enlarged = on;
   }

   public boolean enlarged() {
      return this.enlarged;
   }

   public void hideForScreen(boolean hide) {
      this.hiddenForScreen = hide;
   }

   public Slimes slimes() {
      return this.slimes;
   }

   public Layout layout(int screenW, int screenH, Config cfg) {
      return this.layout(screenW, screenH, cfg, 0);
   }

   private Layout layout(int screenW, int screenH, Config cfg, int shift) {
      if (shift > 0) {
         Layout same = this.layout(screenW, screenH, cfg, 0);
         if (same.top() + same.height() + shift <= screenH) {
            return new Layout(same.x(), same.y() + shift, same.box(), same.infoHeight(), same.above(), same.bar());
         }
      }

      int bar = barHeight(cfg);
      screenH -= shift + bar;
      this.screenH = screenH;
      int estimate = infoHeight(this.lines(cfg));
      int box = boxSize(cfg, screenW, screenH, estimate);
      int infoH = this.infoHeightFor(cfg, box);
      if (infoH != estimate && cfg.size == Config.Size.CUSTOM) {
         box = boxSize(cfg, screenW, screenH, infoH);
         infoH = this.infoHeightFor(cfg, box);
      }

      box = this.fitted(cfg, box, screenH);
      infoH = this.infoHeightFor(cfg, box);

      if (this.enlarged) {
         if (cfg.enlargeView == Config.EnlargeView.CENTRED) {
            int big = Math.max(box, Math.min(screenW - 40, screenH - 40 - infoH));
            big = this.fitted(cfg, big, screenH);
            infoH = this.infoHeightFor(cfg, big);
            return new Layout((screenW - big) / 2, Math.max(0, (screenH - big - infoH) / 2) + bar, big, infoH, false, bar);
         }

         box = Math.min(box * 2, Math.min(screenW - 8, screenH - 8 - infoH));
         box = this.fitted(cfg, box, screenH);
         infoH = this.infoHeightFor(cfg, box);
      }

      int h = box + infoH;
      int x = cfg.anchorRight ? screenW - cfg.offsetX - box : cfg.offsetX;
      int top = cfg.anchorBottom ? screenH - cfg.offsetY - h : cfg.offsetY;
      x = Mth.clamp(x, 0, Math.max(0, screenW - box));
      top = Mth.clamp(top, 0, Math.max(0, screenH - h)) + shift;
      boolean above = cfg.anchorBottom && infoH > 0;
      return new Layout(x, (above ? top + infoH : top) + bar, box, infoH, above, bar);
   }

   public static int barHeight(Config cfg) {
      return cfg.compass == Config.COMPASS_BAR ? BAR_H + BAR_GAP : 0;
   }

   private int screenH = Integer.MAX_VALUE;

   private int fitted(Config cfg, int box, int screenH) {
      for (int i = 0; i < 4; i++) {
         int infoH = this.infoHeightFor(cfg, box, screenH);
         if (box + infoH <= screenH) {
            break;
         }

         box = InfoText.fitBox(box, screenH, infoH);
      }

      return box;
   }

   public static int infoHeight(int lines) {
      return lines == 0 ? 0 : INFO_GAP + lines * LINE + 2 * INFO_PAD - 1;
   }

   public static int boxSize(Config cfg, int screenW, int screenH) {
      return boxSize(cfg, screenW, screenH, 0);
   }

   public static int boxSize(Config cfg, int screenW, int screenH, int infoH) {
      if (cfg.size == Config.Size.AUTO) {
         return Mth.clamp(Math.min(screenW, screenH) * 2 / 7, 64, 200);
      }

      if (cfg.size == Config.Size.CUSTOM) {
         return customSize(cfg.customSize, screenW, screenH, infoH);
      }

      return cfg.size.px;
   }

   public static int customSize(int wanted, int screenW, int screenH, int infoH) {
      int fit = Math.min(screenW, screenH - infoH) - 8;
      return Math.max(Math.min(CUSTOM_MIN, Math.max(16, fit)), Math.min(Clamp.clamp(wanted, CUSTOM_MIN, CUSTOM_MAX), fit));
   }

   private int lines(Config cfg) {
      int n = 0;
      for (InfoLines.Entry e : cfg.infoLines) {
         if (e.on()) n++;
      }

      return n;
   }

   public double scale(Config cfg) {
      double scale = cfg.scale() * (cfg.smartZoom ? this.smart : 1.0);
      return this.enlarged ? MinimapRules.enlargedScale(scale, cfg.enlargeZoom.factor, Config.ZOOMS[0]) : scale;
   }

   private final SmartZoom smartZoom = new SmartZoom();
   private double smart = 1.0;

   private void smartZoom(Entity viewer) {
      double v = Math.hypot(viewer.getX() - viewer.xo, viewer.getZ() - viewer.zo);
      boolean gliding = viewer instanceof net.minecraft.world.entity.LivingEntity living && living.isFallFlying();
      this.smart = this.smartZoom.update(this.cache.caves(), gliding, viewer.isPassenger(), v, System.currentTimeMillis());
   }

   public void extract(Gfx g, float partial) {
      dev.chunkatlas.Perf.frame();
      dev.chunkatlas.gui.LiveMiniTour.frame();
      Minecraft mc = Minecraft.getInstance();
      Config cfg = Config.get();
      if (!cfg.enabled || this.hiddenForScreen || mc.player == null || mc.level == null || !this.shows(mc, cfg)) {
         this.drawnAt = null;
         return;
      }

      Layout at = this.layout(g.width(), g.height(), cfg, 0);
      int shift = this.shift(g.width(), cfg, at);
      if (shift > 0) {
         at = this.layout(g.width(), g.height(), cfg, shift);
      }

      this.shifted = shift;
      this.bottom = at.top() + at.height();
      this.drawnAt = at;
      this.draw(g, mc, cfg, at, partial);
   }

   private int shift(int screenW, Config cfg, Layout at) {
      if (!cfg.moveForEffects || this.enlarged && cfg.enlargeView == Config.EnlargeView.CENTRED) {
         return 0;
      }

      boolean underBars = at.x() < screenW / 2 + BOSS_HALF + 2 && at.x() + at.box() > screenW / 2 - BOSS_HALF - 2;
      return MinimapRules.shift(at.top(), this.effectRows, underBars ? this.bossBars : 0, MinimapRules.Corner.of(cfg.anchorRight, cfg.anchorBottom));
   }

   public void draw(Gfx g, Minecraft mc, Config cfg, Layout at, float partial) {
      Entity viewer = mc.getCameraEntity() == null ? mc.player : mc.getCameraEntity();
      if (cfg.smartZoom) {
         this.smartZoom(viewer);
      } else if (this.smart != 1.0 || this.smartZoom.scale() != 1.0) {
         this.smartZoom.reset();
         this.smart = 1.0;
      }

      double px = Mth.lerp(partial, viewer.xo, viewer.getX());
      double pz = Mth.lerp(partial, viewer.zo, viewer.getZ());
      float yaw = Mth.rotLerp(partial, viewer.yRotO, viewer.getYRot());
      double scale = this.scale(cfg);
      boolean circle = cfg.shape == Config.Shape.CIRCLE;
      boolean rotate = !cfg.northLock && !(this.enlarged && !cfg.enlargeKeepRotation);
      int box = at.box();
      int border = FRAME;
      int inner = box - border * 2;
      this.cache.want((int)Math.ceil(inner * 0.75 / scale / 16.0) + 1);
      int guiScale = Math.max(1, (int)Math.round(mc.getWindow().getGuiScale()));
      int n = Math.min(MAX_TEXELS, box * guiScale);
      int alpha = Math.round(cfg.opacity * 255.0F) << 24;
      if (border > 0 && !circle && squareSide == null) {
         squareFrame(g, cfg, at, box);
      }

      long t0 = System.nanoTime();
      this.terrain(g, mc, cfg, n, at, border, px, pz, rotate ? yaw : 180.0F, scale, circle, alpha | 0xFFFFFF);
      long took = System.nanoTime() - t0;
      dev.chunkatlas.Perf.hud(took);
      dev.chunkatlas.gui.LiveMiniTour.drawn(took);
      Marks marks = new Marks(at.x() + box / 2.0F, at.y() + box / 2.0F, inner / 2.0F, circle, px, pz, rotate ? yaw : 180.0F, scale);
      g.scissor(at.x() + border, at.y() + border, at.x() + box - border, at.y() + box - border);
      if (cfg.centreLines) {
         centreLines(g, marks);
      }

      if (Settings.footsteps()) {
         this.footsteps(g, marks);
      }

      if (mc.level != null) {
         dev.chunkatlas.engine.Area games = BorderLine.games(mc.level);
         if (games != null) {
            border(g, marks, games);
         }

         dev.chunkatlas.engine.BorderBook.Border edge = dev.chunkatlas.TaskClient.border(Ids.of(mc.level.dimension()));
         if (edge != null) {
            border(g, marks, edge.area());
         }
      }

      java.util.Arrays.fill(this.radarCounts, 0);
      if (cfg.radar) {
         this.radar(g, mc, cfg, marks, partial, viewer);
      }

      g.unscissor();
      if (UiPieces.MINIMAP_OVERLAY.picture()) {
         UiPieces.MINIMAP_OVERLAY.draw(g, at.x(), at.y(), box, box, alpha | 0xFFFFFF);
      }

      if (cfg.waypointsOnMap) {
         this.waypoints(g, mc, marks);
      }

      if (cfg.worldSpawn) {
         this.spawn(g, mc, marks);
      }

      if (cfg.radar(RadarRules.Kind.PLAYERS).on()) {
         this.players(g, mc, cfg, marks, partial, viewer);
      }

      this.you(g, mc, cfg, marks, viewer, rotate ? 180.0F : yaw);
      this.compass(g, mc.font, marks, cfg, rotate);
      this.bar(g, mc.font, cfg, at, yaw);

      this.drawInfo(g, mc.font, cfg, at, this.infoLines(mc, cfg, viewer));
   }

   private void footsteps(Gfx g, Marks marks) {
      long now = System.currentTimeMillis();
      int[] p = Footsteps.liveTail(FOOTSTEPS_SHOWN + 1);
      int n = p.length / 3;
      int fade = Settings.footstepsFade();
      long nowS = now / 1000L;
      int first = Math.max(0, n - FOOTSTEPS_SHOWN);
      int shown = n - first;
      if (n > 0) {
         int lx = p[3 * (n - 1)];
         int lz = p[3 * (n - 1) + 1];
         int alpha = trailAlpha(fade, nowS, p, n - 1, first, shown);
         if (alpha >= 8 && Math.abs(marks.px - lx - 0.5) + Math.abs(marks.pz - lz - 0.5) <= 64.0) {
            this.trailSegment(g, marks, lx + 0.5, lz + 0.5, marks.px, marks.pz, alpha);
         }
      }

      for (int i = first + 1; i < n; i++) {
         int ax = p[3 * (i - 1)];
         int az = p[3 * (i - 1) + 1];
         int bx = p[3 * i];
         int bz = p[3 * i + 1];
         if (Math.abs(bx - ax) + Math.abs(bz - az) > 64) {
            continue;
         }

         int alpha = trailAlpha(fade, nowS, p, i, first, shown);
         if (alpha < 8) {
            continue;
         }

         this.trailSegment(g, marks, ax + 0.5, az + 0.5, bx + 0.5, bz + 0.5, alpha);
      }
   }

   private static int trailAlpha(int fade, long nowS, int[] p, int i, int first, int shown) {
      if (fade == Settings.FADE_NEVER) {
         return (int)(0xD0L * (i - first) / Math.max(1, shown));
      }

      long age = p[3 * i + 2] == 0 ? Long.MAX_VALUE : nowS - p[3 * i + 2];
      return age >= fade ? 0 : (int)(0xD0L * (fade - age) / fade);
   }

   private void trailSegment(Gfx g, Marks marks, double ax, double az, double bx, double bz, int alpha) {
      float[] a = marks.at(ax, az);
      float[] b = marks.at(bx, bz);
      if (Math.min(Math.hypot(a[0] - marks.cx, a[1] - marks.cy), Math.hypot(b[0] - marks.cx, b[1] - marks.cy)) > marks.radius * 1.5) {
         return;
      }

      int colour = alpha << 24 | 0xFFFFFF;
      double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
      int steps = Math.max(1, (int)Math.ceil(len));
      for (int s = 0; s <= steps; s++) {
         int x = (int)Math.floor(a[0] + (b[0] - a[0]) * s / steps);
         int y = (int)Math.floor(a[1] + (b[1] - a[1]) * s / steps);
         double dx = x + 0.5 - marks.cx;
         double dy = y + 0.5 - marks.cy;
         boolean in = marks.circle ? dx * dx + dy * dy <= (marks.radius - 1.0) * (marks.radius - 1.0)
            : Math.abs(dx) <= marks.radius && Math.abs(dy) <= marks.radius;
         if (in) {
            g.fill(x, y, x + 1, y + 1, colour);
         }
      }
   }

   private static void border(Gfx g, Marks marks, dev.chunkatlas.engine.Area area) {
      double reach = marks.radius * 1.5 / marks.scale;
      double xx = marks.rx * marks.scale;
      double xz = marks.rz * marks.scale;
      double yx = -marks.fx * marks.scale;
      double yz = -marks.fz * marks.scale;
      double limit = (marks.radius - 1.0) * (marks.radius - 1.0);
      BorderLine.draw(
         g, area, new BorderLine.View(marks.cx - marks.px * xx - marks.pz * xz, marks.cy - marks.px * yx - marks.pz * yz, xx, xz, yx, yz), marks.px, marks.pz, reach, reach,
         !marks.circle ? null : (x, y) -> (x + 0.5 - marks.cx) * (x + 0.5 - marks.cx) + (y + 0.5 - marks.cy) * (y + 0.5 - marks.cy) <= limit
      );
   }

   private void terrain(Gfx g, Minecraft mc, Config cfg, int n, Layout at, int border, double px, double pz, float yaw, double scale, boolean circle, int argb) {
      int box = at.box();
      double t = (double)box / n;
      double half = box / 2.0;
      double mapRadius = half - border;
      double edge = half - 0.5 * t;
      double rad = Math.toRadians(yaw);
      double fx = -Math.sin(rad);
      double fz = Math.cos(rad);
      double rx = -Math.cos(rad);
      double rz = -Math.sin(rad);
      double reach = mapRadius * Math.sqrt(2.0) / scale + 1.0;
      int c0x = Mth.floor(px - reach) >> 4;
      int c0z = Mth.floor(pz - reach) >> 4;
      int c1x = Mth.floor(px + reach) >> 4;
      int c1z = Mth.floor(pz + reach) >> 4;
      SeedTiles seed = this.cache.seed();
      seed.frame();
      dev.chunkatlas.minimap.map.FarTiles far = this.cache.far();
      far.frame(mc);
      Terrain.Look look = this.look;
      look.cache = this.cache;
      look.seed = seed;
      look.far = far;
      int seedLook = Gfx.lights() && this.cache.look() >= 0 ? this.cache.look() & ~dev.chunkatlas.engine.TileRenderer.NIGHT : this.cache.look();
      look.seeded = seed.begin(c0x, c0z, c1x, c1z, this.cache.layer(), seedLook, t / scale);
      look.useFar = !this.cache.caves();
      look.slimes = this.slimes;
      look.slimesShown = cfg.slimeChunks && this.slimes.known(mc);
      look.light = cfg.lightOverlay;
      look.on = cfg.liveMap();
      boolean chunkLinesFit = 16.0 * scale >= 12.0;
      look.grid = cfg.chunkGrid || look.slimesShown && chunkLinesFit;
      look.lightTint = MapInk.MINI_LIGHT | cfg.lightColour;
      look.gridTint = MapInk.MINI_GRID | cfg.gridColour;
      look.gridWidth = cfg.gridWidth;
      look.blank = this.cache.caves() ? CAVE_BLANK : PAPER;
      look.explored = dev.chunkatlas.Explored.live();
      look.unexplored = dev.chunkatlas.Settings.unexplored();
      look.kept = this.cache.caves() ? null : dev.chunkatlas.Remembered.live();
      look.blocksPerTexel = t / scale;
      double density = scale / t;
      boolean match = Settings.minimapMatch() && !this.cache.caves();
      look.heat = null;
      look.heatRange = null;
      look.match = 0;
      this.matchBounds[0] = c0x;
      this.matchBounds[1] = c0z;
      this.matchBounds[2] = c1x;
      this.matchBounds[3] = c1z;
      if (match) {
         look.grid = MinimapMatch.chunkLines(Settings.gridMode());
         look.slimesShown = far.worldSlime() && this.slimes.known(mc);
         look.light = Settings.spawnable();
         look.grid |= look.slimesShown && chunkLinesFit;
         look.heat = ChunkHeat.Kind.of(MinimapMatch.allowedView(Settings.mapView(), far.onServer()));
         if (look.heat != null) {
            look.heatRange = look.heat == ChunkHeat.Kind.DATA_VERSION ? ChunkHeat.dataVersionRange(this.factsInView(far, c0x, c0z, c1x, c1z)) : ChunkHeat.defaultRange(look.heat);
            look.heatNow = System.currentTimeMillis() / 1000L;
         }

         look.match = MinimapMatch.key(true, look.heat, look.heatRange, look.grid, look.slimesShown, look.light);
      }

      far.keepFacts(look.heat != null);
      if (look.useFar && (look.heat != null || this.cache.lacks(c0x, c0z, c1x, c1z))) {
         far.want(c0x, c0z, c1x, c1z, this.terrain.level(density), px, pz, look.heat != null);
      }

      int options = (look.grid ? 1 : 0) | (look.slimesShown ? 2 : 0) | (look.light ? 4 : 0) | (look.useFar ? 8 : 0) | (look.seeded ? 16 : 0) | (this.cache.caves() ? 32 : 0);
      this.terrain.update(look, px, pz, reach, density, options);
      if (look.seeded) {
         seed.end(px, pz);
      }

      int fade = circle ? FADE_ROUND : FADE_SQUARE;
      if (fade > 0) {
         this.faded(g, at, border, circle, Math.min(fade, box / 4), circle ? FADE_ROUND_STEPS : FADE_SQUARE_STEPS, px, pz, rx, rz, fx, fz, scale, argb, cfg.smoothScaling);
         this.overEdge(g, cfg, n, at, border, circle, argb);
         return;
      }

      if (this.strips.length < n * 4) {
         this.strips = new float[n * 4];
      }

      float[] st = this.strips;
      int rows = 0;
      if (!circle) {
         int a = border > 0 ? (int)Math.ceil(border / t - 0.5) : 0;
         int b = border > 0 ? (int)Math.floor((box - border) / t - 0.5) : n - 1;
         if (a <= b) {
            st[0] = (float)(at.x() + a * t);
            st[1] = (float)(at.x() + (b + 1) * t);
            st[2] = (float)(at.y() + a * t);
            st[3] = (float)(at.y() + (b + 1) * t);
            rows = 1;
         }
      } else {
         double radius = border > 0 ? mapRadius : edge;
         int lastA = Integer.MIN_VALUE;
         int lastB = Integer.MIN_VALUE;
         int lastRow = Integer.MIN_VALUE;
         for (int ty = 0; ty < n; ty++) {
            double oy = (ty + 0.5) * t - half;
            double left = radius * radius - oy * oy;
            if (left < 0.0) {
               continue;
            }

            double w = Math.sqrt(left);
            int a = (int)Math.ceil((half - w) / t - 0.5);
            int b = (int)Math.floor((half + w) / t - 0.5);
            if (a > b) {
               continue;
            }

            if (a == lastA && b == lastB && ty == lastRow + 1) {
               st[(rows - 1) * 4 + 3] = (float)(at.y() + (ty + 1) * t);
            } else {
               st[rows * 4] = (float)(at.x() + a * t);
               st[rows * 4 + 1] = (float)(at.x() + (b + 1) * t);
               st[rows * 4 + 2] = (float)(at.y() + ty * t);
               st[rows * 4 + 3] = (float)(at.y() + (ty + 1) * t);
               rows++;
            }

            lastA = a;
            lastB = b;
            lastRow = ty;
         }
      }

      this.terrain.draw(g, st, rows, (float)(at.x() + half), (float)(at.y() + half), px, pz, rx, rz, fx, fz, scale, argb, cfg.smoothScaling);
      this.overEdge(g, cfg, n, at, border, circle, argb);
   }

   private void overEdge(Gfx g, Config cfg, int n, Layout at, int border, boolean circle, int argb) {
      int box = at.box();
      if (border > 0 && (circle || squareSide != null)) {
         g.blit(this.ring(n, box, border, 0xFF000000 | cfg.frameRgb(), circle), at.x(), at.y(), 0.0F, 0.0F, box, box, n, n, n, n, argb);
      }
   }

   private void faded(Gfx g, Layout at, int border, boolean circle, int over, int steps, double px, double pz, double rx, double rz, double fx, double fz, double scale,
      int argb, boolean smooth) {
      int size = at.box() - 2 * border;
      int x = at.x() + border;
      int y = at.y() + border;
      double half = size / 2.0;
      int most = Math.min(steps, over);
      for (int step = 1; step <= most; step++) {
         int rows = 0;
         if (circle) {
            double outer = half - (double)(step - 1) * over / most;
            double inner = step == most ? 0.0 : half - (double)step * over / most;
            int lastA = -1;
            int lastB = -1;
            for (int row = 0; row < size; row++) {
               double oy = row + 0.5 - half;
               if (oy * oy >= outer * outer) {
                  lastA = -1;
                  continue;
               }

               int a = (int)Math.ceil(half - Math.sqrt(outer * outer - oy * oy) - 0.5);
               int b = oy * oy >= inner * inner ? size / 2 : (int)Math.ceil(half - Math.sqrt(inner * inner - oy * oy) - 0.5);
               boolean whole = b >= size / 2;
               if (a == lastA && b == lastB) {
                  this.strips[(rows - 1) * 4 + 3]++;
                  if (!whole) {
                     this.strips[(rows - 2) * 4 + 3]++;
                  }
               } else if (whole) {
                  rows = this.strip(rows, x + a, x + size - a, y + row, y + row + 1);
               } else if (b > a) {
                  rows = this.strip(rows, x + a, x + b, y + row, y + row + 1);
                  rows = this.strip(rows, x + size - b, x + size - a, y + row, y + row + 1);
               }

               lastA = b > a || whole ? a : -1;
               lastB = b;
            }
         } else {
            int a = (step - 1) * over / most;
            int b = step * over / most;
            if (step == most) {
               rows = this.strip(rows, x + a, x + size - a, y + a, y + size - a);
            } else {
               rows = this.strip(rows, x + a, x + size - a, y + a, y + b);
               rows = this.strip(rows, x + a, x + size - a, y + size - b, y + size - a);
               rows = this.strip(rows, x + a, x + b, y + b, y + size - b);
               rows = this.strip(rows, x + size - b, x + size - a, y + b, y + size - b);
            }
         }

         int alpha = (argb >>> 24) * step / most;
         this.terrain.draw(g, this.strips, rows, (float)(at.x() + at.box() / 2.0), (float)(at.y() + at.box() / 2.0), px, pz, rx, rz, fx, fz, scale, alpha << 24 | argb & 0xFFFFFF, smooth);
      }
   }

   private int strip(int rows, int x0, int x1, int y0, int y1) {
      if (this.strips.length < (rows + 1) * 4) {
         this.strips = java.util.Arrays.copyOf(this.strips, Math.max(256, this.strips.length * 2));
      }

      this.strips[rows * 4] = x0;
      this.strips[rows * 4 + 1] = x1;
      this.strips[rows * 4 + 2] = y0;
      this.strips[rows * 4 + 3] = y1;
      return rows + 1;
   }

   private List<dev.chunkatlas.engine.RegionFacts> factsInView(dev.chunkatlas.minimap.map.FarTiles far, int c0x, int c0z, int c1x, int c1z) {
      List<dev.chunkatlas.engine.RegionFacts> out = new ArrayList<>();
      for (int rz = c0z >> 5; rz <= c1z >> 5; rz++) {
         for (int rx = c0x >> 5; rx <= c1x >> 5; rx++) {
            dev.chunkatlas.engine.RegionFacts f = far.facts(rx << 5, rz << 5);
            if (f != null) {
               out.add(f);
            }
         }
      }

      return out;
   }

   private final int[] matchBounds = new int[4];

   public String matchStats() {
      ChunkHeat.Kind kind = this.look.heat;
      int coloured = 0;
      int all = 0;
      for (int cz = this.matchBounds[1]; cz <= this.matchBounds[3]; cz++) {
         for (int cx = this.matchBounds[0]; cx <= this.matchBounds[2]; cx++) {
            all++;
            dev.chunkatlas.engine.RegionFacts f = kind == null ? null : this.cache.far().facts(cx, cz);
            if (f != null && ChunkHeat.heat(kind, f, (cz & 31) << 5 | cx & 31, this.look.heatNow, this.look.heatRange) != 0) {
               coloured++;
            }
         }
      }

      return "view " + (kind == null ? "normal" : kind.name().toLowerCase(Locale.ROOT)) + ", coloured chunks " + coloured + " of " + all;
   }

   private static int[][] strip;

   public static void roundFrame(int[][] rows) {
      strip = rows;
   }

   private static int[] squareSide;
   private static int[] roundSide;

   public static int[] side(BlockLooks.Picture picture) {
      return BlockSide.of(picture.width(), picture.height(), picture.argb(), BLOCK_DARK);
   }

   public static void blockFrame(int[] square, int[] round) {
      squareSide = square;
      roundSide = round;
   }

   public static boolean plainFrame(Config cfg) {
      return FRAME > 0 && (cfg.shape == Config.Shape.CIRCLE ? strip == null && roundSide == null : squareSide == null && !UiPieces.MINIMAP_FRAME_SQUARE.picture());
   }

   private static void squareFrame(Gfx g, Config cfg, Layout at, int box) {
      Drawn frame = UiPieces.MINIMAP_FRAME_SQUARE;
      if (frame.picture()) {
         frame.draw(g, at.x(), at.y(), box, box, Math.round(cfg.opacity * 255.0F) << 24 | 0xFFFFFF);
         return;
      }

      g.fill(at.x(), at.y(), at.x() + box, at.y() + box, Math.round(cfg.opacity * (frame.fill >>> 24)) << 24 | cfg.frameRgb());
      g.outline(at.x(), at.y(), box, box, Math.round(cfg.opacity * (frame.edge >>> 24)) << 24);
   }

   private Tex ring(int n, int box, int border, int paper, boolean circle) {
      int key = ((((n * 4099 + box) * 31 + border) * 31 + paper) * 31 + System.identityHashCode(UiPieces.MINIMAP_FRAME_ROUND)) * 2 + (circle ? 1 : 0);
      if (this.ring != null && this.ringKey == key) {
         return this.ring;
      }

      if (this.ring != null) {
         this.ring.close();
      }

      Tex image = Tex.create("Minimap ring", n, n);
      double t = (double)box / n;
      double half = box / 2.0;
      double mapRadius = half - border;
      double edge = half - 0.5 * t;
      int[] side = circle ? roundSide : squareSide;
      for (int ty = 0; ty < n; ty++) {
         double oy = (ty + 0.5) * t - half;
         for (int tx = 0; tx < n; tx++) {
            double ox = (tx + 0.5) * t - half;
            double r = Math.sqrt(ox * ox + oy * oy);
            if (side != null) {
               int gx = Math.min(box - 1, (int)((tx + 0.5) * t));
               int gy = Math.min(box - 1, (int)((ty + 0.5) * t));
               int in = circle ? r > edge ? -1 : (int)(half - r) : Math.min(Math.min(gx, gy), Math.min(box - 1 - gx, box - 1 - gy));
               int c = side[(gy & 15) << 4 | gx & 15];
               boolean lit = circle ? ox + oy < 0.0 : gx == 0 || gy == 0;
               image.set(tx, ty, in < 0 || in >= border ? 0 : in == 0 ? BlockSide.lit(c, lit) : in == border - 1 ? BlockSide.lit(c, false) : c);
               continue;
            }

            if (strip != null && r <= edge && r > mapRadius) {
               int[] row = strip[Math.min(strip.length - 1, (int)((edge - r) * strip.length / border))];
               int repeats = Math.max(1, (int)Math.round(2.0 * Math.PI * half / row.length));
               double turn = (Math.atan2(oy, ox) / (2.0 * Math.PI) + 1.0) * repeats;
               int c = row[(int)((turn - Math.floor(turn)) * row.length) % row.length];
               image.set(tx, ty, c);
               continue;
            }

            image.set(tx, ty, r > edge || r <= mapRadius ? 0 : r > edge - Math.max(t, 1.0) ? UiPieces.MINIMAP_FRAME_ROUND.edge : paper);
         }
      }

      image.upload();
      this.ring = image;
      this.ringKey = key;
      return image;
   }

   private void radar(Gfx g, Minecraft mc, Config cfg, Marks marks, float partial, Entity viewer) {
      List<Entity> mobs = this.near.collect(mc, viewer, cfg);
      this.marked.clear();
      for (Entity e : mobs) {
         if (RadarRules.inReach(e.getX() - viewer.getX(), e.getZ() - viewer.getZ(), cfg.radarRange, e.getY() - viewer.getY(), cfg.radarHeight)
            && marks.put(Mth.lerp(partial, e.xo, e.getX()), Mth.lerp(partial, e.zo, e.getZ()), this.spot)) {
            float yaw = MobMarks.facing(e) - marks.yaw + 180.0F;
            this.marked.add(e, this.spot[0], this.spot[1], yaw, MobMarks.alpha(e, viewer, cfg));
            this.radarCounts[MobMarks.kind(e).ordinal()]++;
         }
      }

      this.marked.draw(g, mc.font, cfg, MobMarks.size(marks.scale, cfg.radarSize), MobMarks.face(marks.scale, false, cfg.radarSize), -100, -100,
         marks.circle ? new int[]{Math.round(marks.cx), Math.round(marks.cy), Math.round(marks.radius)} : null);
   }

   public int radarCount(RadarRules.Kind kind) {
      return this.radarCounts[kind.ordinal()];
   }

   public String radarCounts() {
      StringBuilder out = new StringBuilder();
      for (RadarRules.Kind k : RadarRules.Kind.values()) {
         out.append(out.length() == 0 ? "" : " ").append(k.id).append(' ').append(this.radarCounts[k.ordinal()]);
      }

      return out.toString();
   }

   private void waypoints(Gfx g, Minecraft mc, Marks marks) {
      String here = Ids.of(mc.level.dimension());
      boolean deaths = Config.get().deathpoints;

      for (Waypoint w : Waypoints.all()) {
         if (!w.visible || w.death && !deaths || !w.inShownSet()) {
            continue;
         }

         double[] p = w.placeIn(here);
         if (p == null) {
            continue;
         }

         float[] at = marks.place(p[0], p[2], true, PINNED);
         int x = Math.round(at[0]);
         int y = Math.round(at[1]);
         if (at[2] != 0.0F) {
            MapMarkers.mapPin(g, mc.font, x, y + MapMarkers.PIN_H / 2, w, FADED);
            MapMarkers.edgeArrow(g, x, y, marks.outward(p[0], p[2]));
         } else {
            MapMarkers.mapPin(g, mc.font, x, y, w, 0xFF);
            if (this.enlarged && !w.name.isBlank()) {
               MapMarkers.mapName(g, mc.font, w.name, x, y + 6, Ui.WHITE);
            }
         }
      }
   }

   private void spawn(Gfx g, Minecraft mc, Marks marks) {
      BlockPos pos = Game.spawn(mc.level);
      if (pos == null) {
         return;
      }

      float[] at = marks.place(pos.getX() + 0.5, pos.getZ() + 0.5, true, PINNED);
      int x = Math.round(at[0]);
      int y = Math.round(at[1]);
      if (at[2] != 0.0F) {
         MapMarkers.star(g, x, y, FADED);
         MapMarkers.edgeArrow(g, x, y, marks.outward(pos.getX() + 0.5, pos.getZ() + 0.5));
      } else {
         MapMarkers.star(g, x, y);
      }
   }

   private final PlayerMarks.Batch heads = new PlayerMarks.Batch();

   private void players(Gfx g, Minecraft mc, Config cfg, Marks marks, float partial, Entity viewer) {
      RadarRules.Group group = cfg.radar(RadarRules.Kind.PLAYERS);
      this.heads.clear();
      for (AbstractClientPlayer p : mc.level.players()) {
         if (p == viewer || p == mc.player || !p.isAlive() || p.isInvisible() || p.isSpectator() || p.isCrouching() && !cfg.radarSneaking || PlayerMarks.npc(mc, p.getUUID())) {
            continue;
         }

         if (!RadarRules.playerInReach(p.getX() - viewer.getX(), p.getZ() - viewer.getZ(), cfg.radarRange)) {
            continue;
         }

         this.radarCounts[RadarRules.Kind.PLAYERS.ordinal()]++;
         double ex = Mth.lerp(partial, p.xo, p.getX());
         double ez = Mth.lerp(partial, p.zo, p.getZ());
         float[] at = marks.place(ex, ez, true, PINNED);
         this.heads.add(p.getScoreboardName(), Skin.of(p), at[0], at[1], p.getYHeadRot() - marks.yaw + 180.0F, at[2] != 0.0F ? marks.outward(ex, ez) : Double.NaN,
            RadarRules.alpha(p.getY() - viewer.getY(), cfg.radarFade), Math.hypot(p.getX() - viewer.getX(), p.getZ() - viewer.getZ()));
      }

      int face = this.youFace(cfg, marks) / 2 + 2;
      int cx = Math.round(marks.cx);
      int cy = Math.round(marks.cy);
      int r = Math.round(marks.radius);
      this.heads.draw(g, mc.font, group, MobMarks.size(marks.scale, cfg.radarSize), cfg.radarNamed(RadarRules.Kind.PLAYERS), PlayerMarks.NAMES_MINIMAP,
         marks.circle ? new int[]{cx, cy, r} : null, new int[]{cx - r, cy - r, cx + r, cy + r}, new int[]{cx - face, cy - face, 2 * face, 2 * face}, FADED, -100, -100);
   }

   private void bar(Gfx g, Font font, Config cfg, Layout at, float yaw) {
      if (at.bar() == 0) {
         return;
      }

      int x = at.x();
      int y = at.y() - at.bar();
      int w = at.box();
      int alpha = Math.round(cfg.opacity * 255.0F);
      g.fill(x, y, x + w, y + BAR_H, (BAR >>> 24) * alpha / 255 << 24 | BAR & 0xFFFFFF);
      g.scissor(x, y, x + w, y + BAR_H);
      float heading = Mth.positiveModulo(yaw + 180.0F, 360.0F);
      float perDegree = w / BAR_DEGREES;
      int first = Mth.ceil((heading - BAR_DEGREES / 2.0F - 12.0F) / 15.0F);
      int last = Mth.floor((heading + BAR_DEGREES / 2.0F + 12.0F) / 15.0F);
      for (int i = first; i <= last; i++) {
         int cx = x + Math.round(w / 2.0F + (i * 15 - heading) * perDegree);
         if (Math.floorMod(i, 3) != 0) {
            g.fill(cx, y + 4, cx + 1, y + 7, BAR_MARK);
         } else {
            int d = Math.floorMod(i / 3, 8);
            String word = DIRECTIONS[d];
            g.text(font, word, cx - font.width(word) / 2, y + 1, d == 0 ? COMPASS_NORTH : d % 2 == 0 ? COMPASS : BAR_BETWEEN, true);
         }
      }

      g.unscissor();
   }

   private int youFace(Config cfg, Marks marks) {
      int face = Math.min(cfg.markerSize.face, Math.max(4, Math.round(marks.radius / 5.0F)));
      if (marks.scale < 1.0) {
         face = Math.min(face, 6);
      }

      return face & ~1;
   }

   private void you(Gfx g, Minecraft mc, Config cfg, Marks marks, Entity viewer, float yaw) {
      Skin skin = viewer instanceof AbstractClientPlayer ? Skin.of(viewer) : Skin.you(mc);
      int face = this.youFace(cfg, marks);
      MapMarkers.you(g, Math.round(marks.cx), Math.round(marks.cy), yaw, skin, face, cfg.markerColour);
   }

   private static void centreLines(Gfx g, Marks marks) {
      int x = Math.round(marks.cx);
      int y = Math.round(marks.cy);
      int r = Math.round(marks.radius);
      g.fill(x - r, y, x + r, y + 1, CENTRE_LINE);
      g.fill(x, y - r, x + 1, y + r, CENTRE_LINE);
   }

   private void compass(Gfx g, Font font, Marks marks, Config cfg, boolean rotate) {
      if (cfg.compass <= 0 || cfg.compass == Config.COMPASS_BAR) {
         return;
      }

      String[] letters = {"N", "E", "S", "W"};
      double[][] dirs = {{0.0, -1.0}, {1.0, 0.0}, {0.0, 1.0}, {-1.0, 0.0}};
      int count = cfg.compass >= 2 ? 4 : 1;
      float distance = FRAME > 0 && !rotate ? marks.radius : marks.radius - 4.0F;
      for (int i = 0; i < count; i++) {
         float[] at = marks.direction(dirs[i][0], dirs[i][1], distance);
         int x = Math.round(at[0]);
         int y = Math.round(at[1]);
         int w = font.width(letters[i]) + 4;
         boolean scaled = cfg.compassSize != Config.CompassSize.NORMAL;
         if (scaled) {
            g.push();
            g.translate(x, y);
            g.scale(cfg.compassSize.scale, cfg.compassSize.scale);
            x = 0;
            y = 0;
         }

         g.fill(x - w / 2, y - 5, x - w / 2 + w, y + 5, UiPieces.CHIP.fill);
         g.text(font, letters[i], x - font.width(letters[i]) / 2, y - 4, i == 0 ? COMPASS_NORTH : COMPASS, true);
         if (scaled) {
            g.pop();
         }
      }
   }

   private double speed;
   private int speedTick = -1;

   private double speed(Entity viewer) {
      if (this.speedTick != viewer.tickCount) {
         this.speedTick = viewer.tickCount;
         double dx = viewer.getX() - viewer.xo;
         double dy = viewer.getY() - viewer.yo;
         double dz = viewer.getZ() - viewer.zo;
         this.speed = InfoLines.speed(this.speed, Math.sqrt(dx * dx + dy * dy + dz * dz));
      }

      return this.speed;
   }

   private List<String> infoLines(Minecraft mc, Config cfg, Entity viewer) {
      List<String> lines = new ArrayList<>();
      boolean sample = viewer == null || mc.level == null;
      BlockPos pos = sample ? new BlockPos(120, 64, -85) : viewer.blockPosition();
      boolean h24 = cfg.clock == Config.Clock.H24;
      for (InfoLines.Entry entry : cfg.infoLines) {
         if (entry.on()) {
            switch (entry.id()) {
               case "coords" -> lines.add(I18n.get("chunkatlas_minimap.info.coords", pos.getX(), pos.getY(), pos.getZ()));
               case "biome" -> {
                  if (sample) {
                     lines.add(I18n.get("biome.minecraft.plains"));
                  } else {
                     Holder<Biome> biome = mc.level.getBiome(pos);
                     lines.add(biome.unwrapKey().map(k -> {
                        String key = "biome." + Ids.namespace(k) + "." + Ids.path(k);
                        return net.minecraft.locale.Language.getInstance().has(key) ? I18n.get(key) : Ids.of(k);
                     }).orElse("?"));
                  }
               }
               case "light" -> lines.add(I18n.get("chunkatlas_minimap.info.light", sample ? 0 : mc.level.getBrightness(LightLayer.BLOCK, pos), sample ? 15 : mc.level.getBrightness(LightLayer.SKY, pos)));
               case "time" -> {
                  long ticks = sample ? 1000L : Game.dayTime(mc.level);
                  long dayTime = Math.floorMod(ticks + 6000L, 24000L);
                  lines.add(I18n.get("chunkatlas_minimap.info.time", ticks / 24000L + 1, InfoLines.clock((int)(dayTime / 1000L), (int)(dayTime % 1000L * 60L / 1000L), h24)));
               }
               case "angle" -> {
                  float yaw = sample ? 0.0F : Mth.wrapDegrees(viewer.getYRot());
                  lines.add(String.format(Locale.ROOT, "%s %.1f / %.1f", facing(yaw), yaw, sample ? 0.0F : viewer.getXRot()));
               }
               case "chunk" -> lines.add(I18n.get("chunkatlas_minimap.info.chunk", pos.getX() >> 4, pos.getZ() >> 4));
               case "dimension" -> lines.add(Ui.dimension(sample ? "minecraft:overworld" : Ids.of(mc.level.dimension())));
               case "weather" -> {
                  boolean thunder = !sample && mc.level.isThundering();
                  boolean rain = !sample && mc.level.isRaining();
                  lines.add(I18n.get(thunder ? "chunkatlas_minimap.info.weather.thunder" : rain ? "chunkatlas_minimap.info.weather.rain" : "chunkatlas_minimap.info.weather.clear"));
               }
               case "real_time" -> {
                  LocalTime now = LocalTime.now();
                  lines.add(InfoLines.clock(now.getHour(), now.getMinute(), h24));
               }
               case "speed" -> lines.add(I18n.get("chunkatlas_minimap.info.speed", String.format(Locale.ROOT, "%.1f", sample ? 4.3 : this.speed(viewer))));
               case "facing" -> {
                  float yaw = sample ? 0.0F : Mth.wrapDegrees(viewer.getYRot());
                  int way = Math.floorMod(Math.round(yaw / 90.0F), 4);
                  lines.add(I18n.get("chunkatlas_minimap.info.facing." + new String[]{"south", "west", "north", "east"}[way]));
               }
               default -> {
               }
            }
         }
      }

      return lines;
   }

   private record Info(float scale, List<String> lines, int lineHeight, int height) {
   }

   private Info info(Font font, Config cfg, int box, int screenH, List<String> raw) {
      if (raw.isEmpty()) {
         return new Info(1.0F, List.of(), LINE, 0);
      }

      float wanted = switch (cfg.infoText) {
         case SMALL -> 0.75F;
         case NORMAL -> 1.0F;
         case LARGE -> 1.5F;
         case AUTO -> {
            int longest = 0;
            for (String line : raw) {
               longest = Math.max(longest, font.width(line));
            }

            yield InfoText.autoScale(box, longest);
         }
      };
      float scale = InfoText.fitScale(wanted, box, screenH, at -> {
         Info i = this.wrapped(font, box, raw, at);
         return i.lines().isEmpty() ? 0 : INFO_GAP + i.height();
      });
      return this.wrapped(font, box, raw, scale);
   }

   private Info wrapped(Font font, int box, List<String> raw, float scale) {
      int room = box - 4;
      List<String> lines = new ArrayList<>();
      for (String line : raw) {
         lines.addAll(InfoText.wrap(line, room, text -> (int)Math.ceil(font.width(text) * scale)));
      }

      int lineHeight = InfoText.lineHeight(scale);
      return new Info(scale, lines, lineHeight, lines.size() * lineHeight + 2 * INFO_PAD - 1);
   }

   public int infoHeightFor(Config cfg, int box) {
      return this.infoHeightFor(cfg, box, this.screenH);
   }

   private int infoHeightFor(Config cfg, int box, int screenH) {
      Minecraft mc = Minecraft.getInstance();
      Entity viewer = mc.player == null ? null : mc.getCameraEntity() == null ? mc.player : mc.getCameraEntity();
      int height = this.info(mc.font, cfg, box, screenH, this.infoLines(mc, cfg, viewer)).height();
      return height == 0 ? 0 : INFO_GAP + height;
   }

   private void drawInfo(Gfx g, Font font, Config cfg, Layout at, List<String> raw) {
      Info info = this.info(font, cfg, at.box(), Math.min(g.height(), this.screenH), raw);
      if (info.lines().isEmpty()) {
         return;
      }

      int x = at.x();
      int w = at.box();
      int h = info.height();
      int y = at.above() ? at.y() - at.bar() - INFO_GAP - h : at.y() + at.box() + INFO_GAP;
      float solid = cfg.infoBackground / 60.0F;
      Drawn under = UiPieces.INFO_BOX;
      if (under.picture()) {
         under.draw(g, x, y, w, h, Math.min(255, Math.round(cfg.opacity * solid * 255.0F)) << 24 | 0xFFFFFF);
      } else {
         g.fill(x, y, x + w, y + h, Math.min(255, Math.round(cfg.opacity * solid * (under.fill >>> 24))) << 24 | under.fill & 0xFFFFFF);
         g.outline(x, y, w, h, Math.min(255, Math.round(cfg.opacity * solid * (under.edge >>> 24))) << 24 | under.edge & 0xFFFFFF);
      }

      int room = (int)Math.floor((w - 4) / info.scale());
      boolean bare = cfg.infoBackground == 0;
      int ink = bare || cfg.infoColoured() ? 0xFF000000 | cfg.infoColour : under.text;
      int ty = y + INFO_PAD;
      for (String line : info.lines()) {
         String shown = fit(font, line, room);
         float tw = font.width(shown) * info.scale();
         float tx = switch (cfg.infoAlign) {
            case LEFT -> x + 2;
            case RIGHT -> x + w - 2 - tw;
            case CENTRE -> x + w / 2.0F - tw / 2.0F;
         };
         g.push();
         g.translate(tx, ty);
         g.scale(info.scale(), info.scale());
         g.text(font, shown, 0, 0, ink, bare || under.shadow);
         g.pop();
         ty += info.lineHeight();
      }
   }

   public void drawSample(Gfx g, Minecraft mc, Config cfg, Layout at) {
      boolean circle = cfg.shape == Config.Shape.CIRCLE;
      int box = at.box();
      int border = FRAME;
      int inner = box - border * 2;
      int alpha = Math.round(cfg.opacity * 255.0F) << 24;
      float cx = at.x() + box / 2.0F;
      float cy = at.y() + box / 2.0F;
      if (border > 0) {
         if (circle) {
            disc(g, cx, cy, box / 2.0, alpha | (roundSide != null ? roundSide[0] & 0xFFFFFF : strip == null ? cfg.frameRgb() : strip[strip.length / 2][0] & 0xFFFFFF));
         } else {
            squareFrame(g, cfg, at, box);
         }
      }

      double r = inner / 2.0;
      int cell = Math.max(2, inner / 24);
      for (int y0 = 0; y0 < inner; y0 += cell) {
         for (int x0 = 0; x0 < inner; x0 += cell) {
            double mx = (x0 + cell / 2.0 - r) / r;
            double my = (y0 + cell / 2.0 - r) / r;
            if (circle && mx * mx + my * my > 1.0) {
               continue;
            }

            int x = at.x() + border + x0;
            int y = at.y() + border + y0;
            g.fill(x, y, Math.min(x + cell, at.x() + border + inner), Math.min(y + cell, at.y() + border + inner), alpha | sampleColour(mx, my, x0 / cell, y0 / cell));
         }
      }

      Marks marks = new Marks(cx, cy, inner / 2.0F, circle, 0.0, 0.0, 180.0F, 1.0);
      if (cfg.centreLines) {
         g.scissor(at.x() + border, at.y() + border, at.x() + box - border, at.y() + box - border);
         centreLines(g, marks);
         g.unscissor();
      }

      this.compass(g, mc.font, marks, cfg, !cfg.northLock);
      this.bar(g, mc.font, cfg, at, 180.0F);
      MapMarkers.you(g, Math.round(cx), Math.round(cy), 90.0F, Skin.you(mc), cfg.markerSize.face, cfg.markerColour);
      this.drawInfo(g, mc.font, cfg, at, this.infoLines(mc, cfg, null));
   }

   private static int sampleColour(double x, double y, int cellX, int cellY) {
      double river = Math.abs(y - 0.45 * Math.sin(x * 3.0 + 0.5) - 0.2);
      if (river < 0.12) {
         return MapInk.SAMPLE_WATER;
      }

      if (river < 0.18) {
         return MapInk.SAMPLE_SAND;
      }

      if (x > 0.35 && y < -0.1) {
         return ((cellX * 7 + cellY * 3) & 3) == 0 ? MapInk.SAMPLE_STONE_DARK : MapInk.SAMPLE_STONE;
      }

      return ((cellX * 73856093 ^ cellY * 19349663) & 3) == 0 ? MapInk.SAMPLE_GRASS_DARK : MapInk.SAMPLE_GRASS;
   }

   private static void disc(Gfx g, double cx, double cy, double r, int argb) {
      for (int y = (int)Math.floor(cy - r); y < Math.ceil(cy + r); y++) {
         double dy = y + 0.5 - cy;
         double left = r * r - dy * dy;
         if (left > 0.0) {
            double w = Math.sqrt(left);
            g.fill((int)Math.round(cx - w), y, (int)Math.round(cx + w), y + 1, argb);
         }
      }
   }

   static String fit(Font font, String line, int room) {
      if (font.width(line) <= room) {
         return line;
      }

      String tight = line.replace(" · ", "·").replace(", ", ",");
      if (font.width(tight) <= room) {
         return tight;
      }

      return font.plainSubstrByWidth(tight, Math.max(0, room - font.width("…"))) + "…";
   }

   private static String facing(float yaw) {
      String[] names = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
      return names[Math.floorMod(Math.round(yaw / 45.0F), 8)];
   }

   public record Layout(int x, int y, int box, int infoHeight, boolean above, int bar) {
      public Layout(int x, int y, int box, int infoHeight) {
         this(x, y, box, infoHeight, false, 0);
      }

      public int height() {
         return this.box + this.infoHeight + this.bar;
      }

      public int top() {
         return (this.above ? this.y - this.infoHeight : this.y) - this.bar;
      }
   }

   static final class Marks {
      final float cx;
      final float cy;
      final float radius;
      final boolean circle;
      final double px;
      final double pz;
      final double scale;
      final float yaw;
      final double fx;
      final double fz;
      final double rx;
      final double rz;

      Marks(float cx, float cy, float radius, boolean circle, double px, double pz, float yaw, double scale) {
         this.cx = cx;
         this.cy = cy;
         this.radius = radius;
         this.circle = circle;
         this.px = px;
         this.pz = pz;
         this.scale = scale;
         this.yaw = yaw;
         double rad = Math.toRadians(yaw);
         this.fx = -Math.sin(rad);
         this.fz = Math.cos(rad);
         this.rx = -Math.cos(rad);
         this.rz = -Math.sin(rad);
      }

      float[] at(double x, double z) {
         double dx = x - this.px;
         double dz = z - this.pz;
         return new float[]{(float)(this.cx + (dx * this.rx + dz * this.rz) * this.scale), (float)(this.cy - (dx * this.fx + dz * this.fz) * this.scale)};
      }

      double outward(double x, double z) {
         float[] at = this.at(x, z);
         return Math.atan2(at[1] - this.cy, at[0] - this.cx);
      }

      boolean put(double x, double z, float[] into) {
         double dx = x - this.px;
         double dz = z - this.pz;
         double sx = (dx * this.rx + dz * this.rz) * this.scale;
         double sy = -(dx * this.fx + dz * this.fz) * this.scale;
         double limit = Math.max(2.0, this.radius - 4);
         if (this.circle ? sx * sx + sy * sy > limit * limit : Math.max(Math.abs(sx), Math.abs(sy)) > limit) {
            return false;
         }

         into[0] = (float)(this.cx + sx);
         into[1] = (float)(this.cy + sy);
         return true;
      }

      float[] place(double x, double z, boolean clamp, int margin) {
         double dx = x - this.px;
         double dz = z - this.pz;
         double sx = (dx * this.rx + dz * this.rz) * this.scale;
         double sy = -(dx * this.fx + dz * this.fz) * this.scale;
         double limit = Math.max(2.0, this.radius - margin);
         boolean out;
         if (this.circle) {
            double r = Math.sqrt(sx * sx + sy * sy);
            out = r > limit;
            if (out && clamp) {
               sx = sx / r * limit;
               sy = sy / r * limit;
            }
         } else {
            double m = Math.max(Math.abs(sx), Math.abs(sy));
            out = m > limit;
            if (out && clamp) {
               sx = sx / m * limit;
               sy = sy / m * limit;
            }
         }

         if (out && !clamp) {
            return null;
         }

         return new float[]{(float)(this.cx + sx), (float)(this.cy + sy), out ? 1.0F : 0.0F};
      }

      float[] direction(double dx, double dz, float distance) {
         double sx = dx * this.rx + dz * this.rz;
         double sy = -(dx * this.fx + dz * this.fz);
         double len = Math.sqrt(sx * sx + sy * sy);
         if (!this.circle) {
            double m = Math.max(Math.abs(sx), Math.abs(sy));
            return new float[]{(float)(this.cx + sx / m * distance), (float)(this.cy + sy / m * distance)};
         }

         return new float[]{(float)(this.cx + sx / len * distance), (float)(this.cy + sy / len * distance)};
      }
   }
}
