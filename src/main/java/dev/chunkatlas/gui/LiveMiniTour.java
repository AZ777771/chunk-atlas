package dev.chunkatlas.gui;

import dev.chunkatlas.Settings;
import dev.chunkatlas.minimap.Config;
import dev.chunkatlas.minimap.Minimap;
import dev.chunkatlas.minimap.hud.MinimapHud;
import dev.chunkatlas.port.Game;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;

public final class LiveMiniTour {
   private static final int POINTS = 40;
   private static final String[][] OTHERS = {{"time set 18000", "tp @s 80 130 -130", "night"}, {"time set 3000", "weather thunder", "thunder"}, {"weather clear", "layers", "layers-shown"},
      {"layers", "live", "live-off"}, {"live", "caves", "tp @s 80 20 -130", "cave"}, {"execute in minecraft:the_nether run tp @s 0 60 0", "nether"},
      {"caves", "execute in minecraft:the_end run tp @s 0 90 0", "end"}, {"execute in minecraft:overworld run tp @s -37 130 7", "overworld"}};
   private static LiveMiniTour now;

   private final Consumer<String> say;
   private final Consumer<String> shot;
   private final String[] looks;
   private final String world;
   private final boolean only;
   private final List<Runnable> undo;
   private int step;
   private int look;
   private int other;
   private long at = System.currentTimeMillis();
   private int[][] points;
   private int[] mini;
   private double[][] blocks;
   private boolean waiting;
   private boolean reading;
   private boolean held;
   private double last;
   private int frames;
   private int bare;
   private double mostBare;
   private double mostJump;
   private int jumps;
   private boolean timing;
   private long drawn;
   private int timed;
   private double x;
   private double z;
   private float yaw;

   LiveMiniTour(Map<String, java.nio.file.Path> asked, List<Runnable> undo, Consumer<String> say, Consumer<String> shot) {
      this.say = say;
      this.shot = shot;
      this.undo = undo;
      this.looks = asked.get("livemini").toString().split(",");
      this.only = asked.containsKey("liveminiothers");
      this.world = asked.get("ingame").toString();
      now = this;
   }

   public static void frame() {
      if (now != null) {
         DevTour.frame();
      }
   }

   public static void drawn(long ns) {
      LiveMiniTour t = now;
      if (t == null) {
         return;
      }

      if (t.timing) {
         t.drawn += ns;
         t.timed++;
      }

      if (t.reading && !t.waiting) {
         Minecraft mc = Minecraft.getInstance();
         t.waiting = true;
         java.util.concurrent.CompletableFuture.runAsync(() -> mc.execute(() -> Game.sample(mc, t.points, c -> t.read(c))));
      }
   }

   private void read(int[] colours) {
      this.waiting = false;
      if (!this.reading) {
         return;
      }

      int none = 0;
      double sum = 0.0;
      for (int c : colours) {
         none += blank(c) ? 1 : 0;
         sum += (c >> 16 & 255) + (c >> 8 & 255) + (c & 255);
      }

      double mean = sum / 3.0 / colours.length;
      double part = (double)none / colours.length;
      this.mostBare = Math.max(this.mostBare, part);
      this.bare += part > 0.02 ? 1 : 0;
      if (this.frames > 0) {
         double jump = Math.abs(mean - this.last);
         if (jump > 4.0) {
            this.jumps++;
            this.say.accept(String.format(Locale.ROOT, "livemini: frame %d jumps from %.1f to %.1f, %.0f%% of it bare", this.frames, this.last, mean, part * 100.0));
         }

         this.mostJump = Math.max(this.mostJump, jump);
      }

      this.last = mean;
      this.frames++;
   }

   private static boolean blank(int c) {
      int paper = MinimapHud.PAPER & 0xFFFFFF;
      return c == 0 || Math.abs((c >> 16 & 255) - (paper >> 16 & 255)) + Math.abs((c >> 8 & 255) - (paper >> 8 & 255)) + Math.abs((c & 255) - (paper & 255)) < 4;
   }

   private void start() {
      this.frames = this.bare = this.jumps = 0;
      this.mostBare = this.mostJump = 0.0;
      this.reading = true;
   }

   private void stop(String what) {
      this.reading = false;
      this.say.accept(String.format(Locale.ROOT, "livemini: %s: %d frames read, %d with more than 2%% bare (most %.1f%%), %d jumps over 4 (most %.2f of 255)", what, this.frames, this.bare,
         this.mostBare * 100.0, this.jumps, this.mostJump));
   }

   private void next() {
      this.step++;
      this.at = System.currentTimeMillis();
   }

   private static void command(Minecraft mc, String c) {
      mc.player.connection.sendCommand(c);
   }

   private void place(Minecraft mc, Config c) {
      MinimapHud.Layout l = Minimap.HUD.drawnAt();
      double gui = mc.getWindow().getGuiScale();
      double scale = Minimap.HUD.scale(c);
      double half = l.box() / 2.0 - 12.0;
      this.points = new int[POINTS * POINTS][];
      this.blocks = new double[POINTS * POINTS][];
      for (int i = 0; i < this.points.length; i++) {
         double dx = ((i % POINTS + 0.5) / POINTS * 2.0 - 1.0) * half;
         double dy = ((i / POINTS + 0.5) / POINTS * 2.0 - 1.0) * half;
         this.points[i] = new int[]{(int)((l.x() + l.box() / 2.0 + dx) * gui), (int)((l.y() + l.box() / 2.0 + dy) * gui)};
         this.blocks[i] = new double[]{mc.player.getX() + dx / scale, mc.player.getZ() + dy / scale, Math.hypot(dx, dy)};
      }
   }

   boolean tick(Minecraft mc) {
      long since = System.currentTimeMillis() - this.at;
      Config c = Config.get();
      if (this.step > 1 && Game.screen(mc) != null && !(Game.screen(mc) instanceof MapScreen)) {
         this.say.accept("livemini: closes " + Game.screen(mc).getClass().getSimpleName());
         Game.open(mc, null);
      }

      switch (this.step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen && since > 4000L) {
               Game.openWorld(mc, this.world, () -> this.say.accept("the world would not open"));
               this.next();
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 6000L) {
               boolean clouds = Settings.clouds();
               boolean shadows = Settings.cloudShadows();
               String style = Settings.mapStyle();
               boolean leans = Settings.mapLeans();
               int time = Settings.liveTime();
               this.undo.add(() -> {
                  Settings.clouds(clouds);
                  Settings.cloudShadows(shadows);
                  Settings.mapStyle(style);
                  Settings.mapLeans(leans);
                  Settings.liveTime(time);
               });
               c.enabled = true;
               c.northLock = true;
               c.smartZoom = false;
               c.opacity = 1.0F;
               c.shape = Config.Shape.SQUARE;
               c.size = Config.Size.LARGE;
               c.zoom = 2;
               c.radar = false;
               LiveLight.tourMoving = true;
               Settings.mapLeans(false);
               Settings.mapStyle(this.looks[0]);
               for (String s : new String[]{"gamemode spectator", "time set 3000", "gamerule doDaylightCycle false", "gamerule advance_time false", "weather clear", "tp @s ~ 130 ~"}) {
                  command(mc, s);
               }

               this.next();
               if (this.only) {
                  this.step = 17;
                  this.other = 4;
                  c.live = false;
               }
            }
         }
         case 2 -> {
            Settings.mapStyle(this.looks[this.look]);
            Settings.clouds(false);
            Settings.cloudShadows(false);
            c.liveClouds = false;
            LiveLight.tourSecond = 40.0;
            if (since > 100L) {
               this.next();
            }
         }
         case 3 -> {
            if (since > 9000L && !this.held && Minimap.HUD.drawnAt() != null) {
               this.held = true;
               this.place(mc, c);
               this.shot.accept("livemini-" + this.looks[this.look] + "-minimap");
               Game.sample(mc, this.points, s -> this.mini = s);
            } else if (this.held && this.mini != null && since > 10000L) {
               this.held = false;
               DevTour.open(mc);
               this.next();
            }
         }
         case 4 -> {
            if (Game.screen(mc) instanceof MapScreen m && since > 1500L) {
               if (!this.held) {
                  this.held = true;
                  m.tourZoomTo(2.0);
                  m.tourHideControls(true);
               } else if (since > 6000L && (m.settled() || since > 60000L)) {
                  this.held = false;
                  this.shot.accept("livemini-" + this.looks[this.look] + "-world");
                  this.compare(mc, m);
                  this.next();
               }
            }
         }
         case 5 -> {
            if (this.mini == null && Game.screen(mc) instanceof MapScreen m) {
               m.tourHideControls(false);
               m.onClose();
               Settings.clouds(true);
               Settings.cloudShadows(true);
               c.liveClouds = true;
               LiveLight.tourSecond = -1.0;
               this.next();
            }
         }
         case 6 -> {
            if (since > 5000L) {
               this.shot.accept("livemini-" + this.looks[this.look] + "-clouds");
               if (++this.look < this.looks.length) {
                  this.step = 1;
               }

               this.next();
            }
         }
         case 7 -> {
            if (since > 3000L) {
               this.x = mc.player.getX();
               this.z = mc.player.getZ();
               this.start();
               this.next();
            }
         }
         case 8 -> {
            if (since > 4000L) {
               this.stop("standing");
               mc.player.setYRot(90.0F);
               mc.options.keyUp.setDown(true);
               this.start();
               this.next();
            }
         }
         case 9 -> {
            if (since > 12000L) {
               mc.options.keyUp.setDown(false);
               this.stop(String.format(Locale.ROOT, "flying %.0f blocks", Math.hypot(mc.player.getX() - this.x, mc.player.getZ() - this.z)));
               c.northLock = false;
               this.yaw = mc.player.getYRot();
               this.next();
            }
         }
         case 10 -> {
            if (since > 2000L) {
               if (!this.held) {
                  this.held = true;
                  this.start();
               }

               mc.player.setYRot(this.yaw += 3.0F);
               if (since > 9000L) {
                  this.held = false;
                  this.shot.accept("livemini-turned");
                  this.stop("turning");
                  c.northLock = true;
                  c.zoom = 0;
                  this.next();
               }
            }
         }
         case 11 -> {
            if (since > 4000L) {
               this.start();
               this.next();
            }
         }
         case 12 -> {
            if (since > 2500L) {
               this.shot.accept("livemini-zoom-" + c.zoom);
               this.stop("zoom " + Config.ZOOMS[c.zoom]);
               if (c.zoom < Config.ZOOMS.length - 1) {
                  c.zoom++;
                  this.start();
                  this.at = System.currentTimeMillis();
               } else {
                  c.zoom = 2;
                  this.next();
               }
            }
         }
         case 13 -> {
            if (since > 2500L) {
               this.start();
               this.x = mc.player.getX();
               this.z = mc.player.getZ();
               command(mc, "tp @s ~48 ~ ~");
               this.next();
            }
         }
         case 14 -> {
            if (since > 4000L) {
               this.stop("48 blocks away");
               this.start();
               command(mc, "tp @s 270 130 -100");
               this.next();
            }
         }
         case 15 -> {
            if (since > 15000L) {
               this.stop("in far saved land");
               this.shot.accept("livemini-far");
               this.start();
               command(mc, "tp @s -37 130 7");
               this.next();
            }
         }
         case 16 -> {
            if (since > 12000L) {
               this.stop("back again");
               this.next();
            }
         }
         case 17 -> {
            if (!this.held && this.points == null && since > 2000L) {
               this.place(mc, c);
            } else if (!this.held && this.points != null) {
               this.held = true;
               for (String o : OTHERS[this.other]) {
                  switch (o) {
                     case "layers" -> {
                        Minimap.flipChunkGrid();
                        Minimap.flipSlimeChunks();
                        Minimap.flipSpawnableBlocks();
                     }
                     case "caves" -> c.cave = c.cave == Config.Cave.ALWAYS ? Config.Cave.AUTO : Config.Cave.ALWAYS;
                     case "live" -> c.live = !c.live;
                     default -> {
                        if (o.contains(" ")) {
                           command(mc, o);
                        }
                     }
                  }
               }
            } else if (since > 8000L && !this.reading) {
               this.start();
            } else if (since > 11000L) {
               this.held = false;
               String name = OTHERS[this.other][OTHERS[this.other].length - 1];
               this.shot.accept("livemini-" + name);
               this.stop(name);
               this.say.accept("livemini: in caves " + Minimap.CACHE.caves() + ", asked for " + Settings.undergroundCaves() + " " + c.cave + ", at " + mc.player.blockPosition().toShortString() + ", land over it up to "
                  + mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, mc.player.getBlockX(), mc.player.getBlockZ()));
               this.at = System.currentTimeMillis();
               if (++this.other == OTHERS.length) {
                  Game.unthrottled(mc);
                  this.next();
               }
            }
         }
         default -> {
            return this.cost(c, since);
         }
      }

      return false;
   }

   private boolean cost(Config c, long since) {
      int part = this.step - 18;
      if (part >= 9 || this.only) {
         c.enabled = true;
         c.live = true;
         now = null;
         return true;
      }

      c.enabled = part % 3 != 2;
      c.live = part % 3 == 0;
      if (since > 2000L && !this.timing) {
         this.drawn = 0L;
         this.timed = 0;
         this.timing = true;
         DevTour.countFrames();
      } else if (since > 8000L) {
         this.timing = false;
         this.say.accept(String.format(Locale.ROOT, "livemini: %s: land %.3f ms a frame over %d frames, %s", new String[]{"Live map on", "Live map off", "no minimap"}[part % 3],
            this.timed == 0 ? 0.0 : this.drawn / 1.0E6 / this.timed, this.timed, DevTour.countedFrames()));
         this.next();
      }

      return false;
   }

   private void compare(Minecraft mc, MapScreen m) {
      double gui = mc.getWindow().getGuiScale();
      double[] mid = m.tourView();
      double zoom = m.tourZoomTo(2.0);
      List<int[]> there = new ArrayList<>();
      List<Integer> which = new ArrayList<>();
      for (int i = 0; i < this.blocks.length; i++) {
         double[] b = this.blocks[i];
         if (b[2] > 14.0) {
            double bx = Math.floor(b[0]) + 0.5;
            double bz = Math.floor(b[1]) + 0.5;
            double[] on = m.screenOf("minecraft:overworld", bx, bz);
            there.add(new int[]{(int)(on[0] * gui), (int)(on[1] * gui)});
            which.add(i);
         }
      }

      this.say.accept(String.format(Locale.ROOT, "livemini: middle %.1f %.1f, zoom %.2f", mid[0], mid[1], zoom));
      Game.sample(mc, there.toArray(new int[0][]), s -> {
         double[] a = new double[3];
         double[] b = new double[3];
         double[] off = new double[3];
         for (int i = 0; i < s.length; i++) {
            int here = this.mini[which.get(i)];
            for (int k = 0; k < 3; k++) {
               int shift = 16 - k * 8;
               a[k] += (double)(here >> shift & 255) / s.length;
               b[k] += (double)(s[i] >> shift & 255) / s.length;
               off[k] += (double)Math.abs((here >> shift & 255) - (s[i] >> shift & 255)) / s.length;
            }
         }

         this.say.accept(String.format(Locale.ROOT, "livemini: %s: %d blocks, minimap %.1f %.1f %.1f, world map %.1f %.1f %.1f, block by block %.1f %.1f %.1f apart", this.looks[this.look], s.length, a[0],
            a[1], a[2], b[0], b[1], b[2], off[0], off[1], off[2]));
         this.mini = null;
      });
   }
}
