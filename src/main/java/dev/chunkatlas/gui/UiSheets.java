package dev.chunkatlas.gui;

import dev.chunkatlas.InGame;
import dev.chunkatlas.MapStyles;
import dev.chunkatlas.Settings;
import dev.chunkatlas.TaskClient;
import dev.chunkatlas.Perf;
import dev.chunkatlas.UiThemes;
import dev.chunkatlas.engine.Area;
import dev.chunkatlas.engine.ChunkTasks;
import dev.chunkatlas.engine.StyleRows;
import dev.chunkatlas.minimap.Config;
import dev.chunkatlas.minimap.gui.PositionScreen;
import dev.chunkatlas.minimap.gui.WaypointsScreen;
import dev.chunkatlas.minimap.waypoint.Waypoint;
import dev.chunkatlas.minimap.waypoint.Waypoints;
import dev.chunkatlas.port.AtlasScreen;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Loader;
import dev.chunkatlas.theme.Choice;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;

final class UiSheets {
   static final String WORLD = "CA-Sheets";
   private static final long SEED = 8086L;
   private static final Map<String, int[]> SIZES = Map.of(
      "s2", new int[]{2, 1792, 1008}, "s3", new int[]{3, 1792, 1008}, "s4", new int[]{4, 1792, 1008}, "small", new int[]{2, 854, 480},
      "hd", new int[]{2, 1920, 1080}, "hd3", new int[]{3, 1280, 720}
   );

   private record Shot(String name, Runnable open, BooleanSupplier ready, Supplier<int[]> mouse) {
   }

   private final Minecraft mc;
   private final Consumer<String> say;
   private final List<String> themes = new ArrayList<>();
   private final List<String> sizes = new ArrayList<>();
   private final List<String> only = new ArrayList<>();
   private final List<Shot> shots = new ArrayList<>();
   private int phase;
   private int shot = -1;
   private int before;
   private int theme;
   private int size;
   private long at = System.currentTimeMillis();
   private int ticks;
   private boolean opened;
   private boolean waited;
   private int asked;
   private Screen title;
   private MapScreen map;
   private SeedPreviewScreen preview;
   private boolean done;

   UiSheets(Minecraft mc, String asked, Consumer<String> say) {
      this.mc = mc;
      this.say = say;
      String[] part = asked.split(";", -1);
      add(this.themes, part[0], "vanilla");
      add(this.sizes, part.length > 1 ? part[1] : "", "s2,s3,s4,small");
      add(this.only, part.length > 2 ? part[2] : "", "");
      MapScreen.tourKeepRunning = true;
   }

   private static void add(List<String> to, String text, String otherwise) {
      for (String s : (text.isBlank() ? otherwise : text).split(",")) {
         if (!s.isBlank()) {
            to.add(s.strip());
         }
      }
   }

   private void phase(int n) {
      this.phase = n;
      this.at = System.currentTimeMillis();
   }

   boolean tick() {
      long since = System.currentTimeMillis() - this.at;
      Screen screen = Game.screen(this.mc);
      switch (this.phase) {
         case 0 -> {
            if (!Game.busy(this.mc) && screen instanceof TitleScreen && ++this.ticks >= 60) {
               this.title = screen;
               if (!Files.isDirectory(Loader.gameDir().resolve("saves").resolve(WORLD))) {
                  this.say.accept("making the world " + WORLD);
                  Game.createFreshLevel(this.mc, WORLD, SEED, screen);
                  this.phase(20);
               } else if (dev.chunkatlas.port.Seeds.available() && this.wanted("preview")) {
                  Game.createWorld(this.mc, screen);
                  this.phase(1);
               } else {
                  this.phase(2);
               }
            }
         }
         case 1 -> {
            if (since > 2500L && screen instanceof CreateWorldScreen c) {
               this.preview = new SeedPreviewScreen(c);
               this.shot("preview", () -> {
                  Game.open(this.mc, this.preview);
                  this.preview.tourSeed(Long.toString(SEED));
               }, () -> this.preview.tourIdle(), null);
               this.run(2);
            }
         }
         case 2 -> {
            Game.openWorld(this.mc, WORLD, () -> this.say.accept("the world would not open"));
            this.phase(3);
         }
         case 3 -> {
            if (this.mc.level != null && this.mc.player != null && since > 4000L) {
               if (screen != null) {
                  Game.open(this.mc, null);
               }

               this.settle();
               this.phase(4);
            } else if (since > 120000L) {
               this.say.accept("never got into the world");
               return true;
            }
         }
         case 4 -> {
            if (since > 6000L && screen == null) {
               this.hud();
               this.run(5);
            } else if (screen != null && since > 2000L) {
               Game.open(this.mc, null);
            }
         }
         case 5 -> {
            InGame.open(this.mc, null);
            this.map = Game.screen(this.mc) instanceof MapScreen m ? m : null;
            if (this.map == null) {
               this.say.accept("the map would not open");
               return true;
            }

            this.screens();
            this.run(6);
         }
         case 6 -> {
            this.done = true;
         }
         case 10 -> this.take();
         case 20 -> {
            if (this.mc.level != null && this.mc.player != null && since > 45000L) {
               this.say.accept("made the world " + WORLD);
               return true;
            }
         }
         default -> this.done = true;
      }

      return this.done;
   }

   private int after;

   private void run(int next) {
      this.after = next;
      this.theme = 0;
      this.size = 0;
      this.shot = -1;
      this.phase(10);
   }

   private boolean wanted(String name) {
      return this.only.isEmpty() || this.only.stream().anyMatch(name::startsWith);
   }

   private void shot(String name, Runnable open, BooleanSupplier ready, Supplier<int[]> mouse) {
      this.shots.add(new Shot(name, open, ready, mouse));
   }

   private void take() {
      long since = System.currentTimeMillis() - this.at;
      if (this.shot < 0) {
         int[] want = SIZES.get(this.sizes.get(this.size));
         boolean fit = this.theme == 0 || this.mc.getWindow().getWidth() != want[1] || this.mc.getWindow().getHeight() != want[2];
         if (fit && !this.opened) {
            Config.get().enabled = false;
            Game.open(this.mc, this.mc.level == null ? this.title : null);
            this.asked = 0;
            this.at = System.currentTimeMillis();
            this.opened = true;
            return;
         }

         if (this.opened && !this.waited) {
            int[] s = want;
            if (since < 700L) {
               return;
            }

            int have = this.mc.getWindow().getWidth();
            if (have == s[1] && this.mc.getWindow().getHeight() == s[2]) {
               this.mc.options.guiScale().set(s[0]);
               this.waited = true;
            } else if (++this.asked > 20) {
               this.say.accept("the window would not become " + s[1] + "x" + s[2]);
               this.mc.options.guiScale().set(s[0]);
               this.waited = true;
            } else {
               int part = this.asked % 2 == 0 ? 2 : 1;
               Game.tourWindow(this.mc, s[1] / part, s[2] / part);
            }

            this.at = System.currentTimeMillis();
            return;
         }

         if (this.opened && since < 700L) {
            return;
         }

         Game.resizeGui(this.mc);
         Config.get().enabled = true;
         this.restore();
         UiThemes.use(new Choice(this.themes.get(this.theme), Map.of()));
         this.say.accept(this.themes.get(this.theme) + " " + this.sizes.get(this.size) + ": window " + this.mc.getWindow().getWidth() + "x" + this.mc.getWindow().getHeight() + ", gui "
            + this.mc.getWindow().getGuiScaledWidth() + "x" + this.mc.getWindow().getGuiScaledHeight() + ", in use " + UiThemes.look().id());
         this.next();
         return;
      }

      Shot s = this.shots.get(this.shot);
      if (!this.opened) {
         AtlasScreen.tourMouse = new int[]{-1000, -1000};
         try {
            s.open.run();
         } catch (RuntimeException e) {
            this.say.accept("picture " + s.name + " could not be opened: " + e);
         }

         this.opened = true;
         this.at = System.currentTimeMillis();
         return;
      }

      boolean ready = s.ready == null || s.ready.getAsBoolean();
      if (!this.waited) {
         if (since > 350L && ready || since > 20000L) {
            if (!ready) {
               this.say.accept("picture " + s.name + " was never ready");
            }

            int[] m = s.mouse == null ? null : s.mouse.get();
            if (m != null) {
               AtlasScreen.tourMouse = m;
            }

            this.waited = true;
            this.at = System.currentTimeMillis();
         }
      } else if (since > 250L) {
         Game.screenshot(this.mc, String.format("ui-%s-%s-%02d-%s.png", this.themes.get(this.theme), this.sizes.get(this.size), this.before + this.shot + 1, s.name), message -> {
         });
         this.next();
      }
   }

   private void next() {
      this.opened = false;
      this.waited = false;
      this.at = System.currentTimeMillis();
      do {
         this.shot++;
      } while (this.shot < this.shots.size() && !this.wanted(this.shots.get(this.shot).name));

      if (this.shot < this.shots.size()) {
         return;
      }

      this.shot = -1;
      if (++this.theme >= this.themes.size()) {
         this.theme = 0;
         if (++this.size >= this.sizes.size()) {
            this.size = 0;
            this.before += this.shots.size();
            this.shots.clear();
            AtlasScreen.tourMouse = null;
            this.phase(this.after);
         }
      }
   }

   private void settle() {
      var server = this.mc.getSingleplayerServer();
      server.execute(() -> {
         for (String c : new String[]{
            "gamemode creative @a", "time set noon", "weather clear 1000000", "gamerule doDaylightCycle false", "gamerule doMobSpawning false", "gamerule doWeatherCycle false",
            "gamerule advance_time false", "gamerule spawn_mobs false", "gamerule advance_weather false", "gamerule sendCommandFeedback false", "gamerule send_command_feedback false",
            "kill @e[type=!player]", "effect clear @a", "execute as @a at @s run spreadplayers 0 0 0 8 false @s", "execute as @a at @s run tp @s ~ ~ ~ 200 20"
         }) {
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), c);
         }
      });
      Settings.editWithoutCheats(true);
      Settings.gridMode(0);
      Config.get().seedMapAgreed = true;
      Waypoints.all().clear();
      String[][] points = {{"Home", "red", "40", "-30"}, {"Mine", "blue", "-70", "20"}, {"Village", "yellow", "60", "70"}};
      for (String[] p : points) {
         Waypoint w = new Waypoint(p[0], Integer.parseInt(p[2]), 70, Integer.parseInt(p[3]), "minecraft:overworld");
         w.colour = p[1];
         w.created = 1L;
         Waypoints.add(w);
      }
   }

   private long timed;

   private void frame(Runnable clear, String name, String frame, int compass) {
      for (Config.Shape shape : Config.Shape.values()) {
         this.shot(name + "-" + shape.name().toLowerCase(java.util.Locale.ROOT), () -> {
            clear.run();
            Config.get().shape = shape;
            Config.get().compass = compass;
            UiThemes.use(new Choice(this.themes.get(this.theme), Map.of()).withFrame(frame));
            Perf.start();
            this.timed = System.currentTimeMillis();
         }, () -> {
            if (this.timed != 0L && System.currentTimeMillis() - this.timed < 2000L) {
               return false;
            }

            if (this.timed == 0L) {
               return true;
            }

            this.timed = 0L;
            Perf.stop();
            this.say.accept(Perf.report(name + "-" + shape.name().toLowerCase(java.util.Locale.ROOT))[1]);
            return true;
         }, null);
      }
   }

   private void hud() {
      Runnable clear = () -> {
         Config cfg = Config.get();
         cfg.enabled = true;
         cfg.northLock = true;
         cfg.shape = Config.Shape.SQUARE;
         Game.open(this.mc, null);
      };
      this.shot("hud-square", clear, null, null);
      this.shot("hud-round", () -> {
         clear.run();
         Config.get().shape = Config.Shape.CIRCLE;
      }, null, null);
      this.shot("hud-turning", () -> {
         clear.run();
         Config.get().shape = Config.Shape.CIRCLE;
         Config.get().northLock = false;
      }, null, null);
      if (this.only.contains("frames")) {
         for (String frame : List.of("none", "line", "soft", "block", "paper", "vanilla")) {
            this.frame(clear, "frames-" + frame, frame, 2);
         }

         this.frame(clear, "frames-bar", null, Config.COMPASS_BAR);
      }

      this.shot("hud-tasks", () -> {
         clear.run();
         if (TaskClient.tasks().isEmpty()) {
            Area area = Area.of(Area.Shape.SQUARE, 4000.0, 4000.0, 400.0);
            TaskClient.add("minecraft:overworld", area, false);
         }
      }, () -> {
         for (ChunkTasks.View t : TaskClient.tasks()) {
            if (t.state() != dev.chunkatlas.engine.TaskBook.State.PAUSED) {
               TaskClient.pause(t.id(), true);
               return false;
            }
         }

         return !TaskClient.tasks().isEmpty();
      }, null);
   }

   private void plain(boolean edit, boolean picked) {
      if (Game.screen(this.mc) != this.map) {
         Screen over = Game.screen(this.mc);
         if (over != null) {
            over.onClose();
         }

         Game.open(this.mc, this.map);
      }

      this.map.tourStopPaste();
      this.map.tourCloseMenu();
      this.map.tourSeedPanel(false);
      this.map.tasksPanel().close();
      this.map.tourCave(Integer.MIN_VALUE);
      this.map.tourReset();
      this.map.tourTool("select");
      this.map.tourEdit(edit);
      this.map.tourZoomTo(1.0);
      double[] v = this.map.tourView();
      this.map.tourPan(-v[0], -v[1]);
      if (picked) {
         this.map.tourPickBox(-3, -3, 2, 2);
      }
   }

   private void restore() {
      if (this.map == null) {
         return;
      }

      this.map.tourStopPaste();
      this.map.tourReset();
      this.map.tourZoomTo(1.0);
      double[] v = this.map.tourView();
      this.map.tourPan(-v[0], -v[1]);
   }

   private void map(String name, boolean edit, boolean picked, Runnable then, Supplier<int[]> mouse) {
      this.shot(name, () -> {
         this.plain(edit, picked);
         if (then != null) {
            then.run();
         }
      }, () -> this.map.settled() || Game.screen(this.mc) != this.map, mouse);
   }

   private void over(String name, Runnable open, Class<?> kind, Runnable then, Supplier<int[]> mouse) {
      int[] stage = new int[1];
      this.shot(name, () -> {
         stage[0] = 0;
         this.plain(true, true);
      }, () -> {
         if (stage[0] == 0) {
            if (Game.screen(this.mc) == this.map && this.map.settled()) {
               open.run();
               stage[0] = 1;
            }
         } else if (stage[0] == 1) {
            if (kind.isInstance(Game.screen(this.mc))) {
               if (then != null) {
                  then.run();
               }

               stage[0] = 2;
               this.at = System.currentTimeMillis();
            }
         } else {
            return true;
         }

         return false;
      }, mouse);
   }

   private void seedOn() {
      this.map.tourSeedPanel(true);
      if (Game.screen(this.mc) instanceof ChoiceCard warning) {
         warning.accept();
         this.map.tourSeedPanel(true);
      }
   }

   private int[] button(String id) {
      int[] b = this.map.tourButton(id);
      return b == null ? null : new int[]{b[0] + b[2] / 2, b[1] + b[3] / 2};
   }

   private void screens() {
      if (this.only.stream().anyMatch(n -> n.startsWith("look"))) {
         this.looks();
         return;
      }

      this.map("map", false, false, null, null);
      this.map("map-hover", false, false, null, () -> this.button("layers"));
      this.map("map-layers", false, false, () -> this.map.tourOpenMenu("VIEW", "layers"), () -> this.map.tourMenuRow(2));
      this.map("map-dimension", false, false, () -> this.map.tourOpenMenu("DIMENSION", "dimension"), () -> this.map.tourMenuRow(0));
      this.map("map-context", false, false, () -> this.map.tourContext(0, 0), () -> this.map.tourMenuRow(3));
      this.map("map-cave", false, false, () -> this.map.tourCave(30), null);
      this.map("map-heat", false, false, () -> this.map.tourView(1), null);
      this.map("seed-structures", false, false, () -> {
         this.seedOn();
         this.map.seedPanel().tourTab(SeedPanel.Tab.STRUCTURES);
      }, null);
      this.map("seed-biomes", false, false, () -> {
         this.seedOn();
         this.map.seedPanel().tourTab(SeedPanel.Tab.BIOMES);
      }, null);
      this.map("tasks", false, false, () -> this.map.tasksPanel().open(false), null);
      this.map("tasks-more", false, false, () -> this.map.tasksPanel().tourTick(true, true, true, true, true, true), null);
      this.map("edit-empty", true, false, null, null);
      this.map("edit", true, true, null, null);
      this.map("edit-hover", true, true, null, () -> this.button("delete"));
      this.map("edit-find", true, true, () -> this.map.tourOpenMenu("PICK", "find"), () -> this.map.tourMenuRow(1));
      this.map("edit-more", true, true, () -> this.map.tourOpenMenu("MORE", "more"), () -> this.map.tourMenuRow(1));
      this.map("edit-selection", true, true, () -> this.map.tourSelectionMenu(true), () -> this.map.tourMenuRow(1));
      this.map("edit-protected", true, true, () -> this.map.tourProtect(true), null);
      this.map("edit-paste", true, true, () -> {
         this.map.tourProtect(false);
         this.map.tourCopy();
      }, null);
      this.shot("edit-paste-bar", () -> this.map.tourPaste(), () -> this.map.tourPasting(), null);
      this.shot("edit-paste-card", () -> this.map.tourPasteCard(true), null, null);
      this.shot("paste-confirm", () -> {
         this.map.tourPasteCard(false);
         this.map.tourPlace(9, 0);
      }, () -> Game.screen(this.mc) instanceof ConfirmEditScreen, null);
      this.over("delete-confirm", () -> {
         this.map.tourStopPaste();
         this.map.tourDelete();
      }, ConfirmEditScreen.class, null, null);
      this.over("find", this.map::tourOpenFilter, FilterScreen.class, null, null);
      this.over("find-presets", this.map::tourOpenFilter, FilterScreen.class, () -> this.map.tourOpenPresets(), null);
      this.over("shrink", this.map::tourOpenShrink, ShrinkScreen.class, null, null);
      this.over("selections", this.map::tourOpenSelections, SelectionsScreen.class, null, null);
      this.over("export", this.map::tourOpenExport, ExportScreen.class, null, null);
      this.over("sources", this.map::tourCopyFrom, CopyChunks.SourceScreen.class, null, null);
      this.over("picture", this.map::tourOpenPicture, PictureScreen.class, null, null);
      this.over("fields", this.map::tourOpenFields, FieldsScreen.class, () -> {
         if (Game.screen(this.mc) instanceof FieldsScreen f) {
            f.tourTick("inhabited", "10");
            f.tourTick("structures", null);
         }
      }, null);
      this.over("nbt", this.map::tourNbtHere, NbtScreen.class, null, null);
      this.over("custom-nbt", this.map::tourCustomNbt, CustomNbtScreen.class, null, null);
      this.over("ask", () -> {
         this.map.tourCave(30);
         this.map.tourAskCave();
      }, AskScreen.class, null, null);
      this.over("go-to", this.map::tourGoTo, GoToScreen.class, null, null);
      this.over("search", () -> this.map.tourOver(new SearchScreen(this.map, "minecraft:overworld", (x, z) -> {
      })), SearchScreen.class, () -> {
         if (Game.screen(this.mc) instanceof SearchScreen s) {
            s.tourType("village");
         }
      }, null);
      this.map("generate", true, true, () -> this.map.tasksPanel().open(true), null);
      this.over("choice", () -> this.map.tourOver(new ChoiceCard(
         this.map, Ui.t("chunkatlas.settings.reset_all.confirm"), Ui.t("chunkatlas.settings.reset_all.detail"), Ui.t("gui.cancel"), null, Ui.t("chunkatlas.settings.reset_all.yes"), () -> {
         })), ChoiceCard.class, null, null);
      this.over("waypoints", () -> this.map.tourOver(new WaypointsScreen(this.map, Waypoints.all().get(0))), WaypointsScreen.class, null, null);
      this.over("waypoints-colour", () -> this.map.tourOver(new WaypointsScreen(this.map, Waypoints.all().get(0))), WaypointsScreen.class, () -> {
         if (Game.screen(this.mc) instanceof WaypointsScreen w) {
            w.tourPicker();
         }
      }, null);
      this.over("position", () -> this.map.tourOver(new PositionScreen(this.map)), PositionScreen.class, null, null);
      for (int i = 0; i < SettingsScreen.TAB_COUNT; i++) {
         int tab = i;
         for (int down : i == SettingsScreen.MINIMAP ? new int[]{0, 160, 320, 480, 100000} : new int[]{0, 100000}) {
            this.settings("settings-" + SettingsScreen.tabName(i) + (down == 0 ? "" : down > 10000 ? "-end" : "-" + down), tab, s -> s.tourScroll(down), false);
         }
      }

      this.settings("settings-hover", SettingsScreen.MINIMAP, s -> {
      }, true);
      this.settings("settings-search", SettingsScreen.GENERAL, s -> s.tourSearch("show"), false);
      this.settings("settings-none", SettingsScreen.GENERAL, s -> s.tourSearch("zzz"), false);
      this.settings("settings-reset", SettingsScreen.GENERAL, s -> s.tourResetAll(false), false);
      this.settings("settings-menu", SettingsScreen.MINIMAP, SettingsScreen::tourOpenChoice, false);
      this.settings("settings-colour", SettingsScreen.MINIMAP, SettingsScreen::tourOpenColour, false);
      this.settings("settings-listen", SettingsScreen.KEYS, s -> s.tourListen(MapKey.COPY), false);
      if (this.only.contains("live")) {
         this.live();
      }
   }

   private void live() {
      Object[] before = new Object[1];
      long[] saved = new long[1];
      this.settings("live-before", SettingsScreen.MINIMAP, s -> UiThemes.save(new Choice(this.themes.get(this.theme), Map.of())), false);
      this.shot("live-after", () -> {
         before[0] = UiThemes.look();
         Path file = dev.chunkatlas.ChunkAtlas.settingsDir().resolve("themes").resolve(this.themes.get(this.theme)).resolve("theme.json");
         try {
            Files.writeString(file, Files.readString(file).replaceFirst("\"panel\": *\"#[0-9A-Fa-f]+\"", "\"panel\": \"#FF6A1B9A\""));
            saved[0] = System.nanoTime();
         } catch (java.io.IOException e) {
            this.say.accept("the theme file could not be saved: " + e.getClass().getSimpleName());
         }
      }, () -> {
         if (UiThemes.look() != before[0] && saved[0] != 0L) {
            this.say.accept("the new colour was in use " + (System.nanoTime() - saved[0]) / 1000000L + " ms after it was saved");
            saved[0] = 0L;
         }

         return saved[0] == 0L;
      }, null);
   }

   private void settings(String name, int tab, Consumer<SettingsScreen> then, boolean hover) {
      this.over(name, () -> this.map.tourSettingsTab(tab), SettingsScreen.class, () -> {
         if (Game.screen(this.mc) instanceof SettingsScreen s) {
            then.accept(s);
         }
      }, hover ? () -> Game.screen(this.mc) instanceof SettingsScreen s ? s.tourFirstControl() : null : null);
   }

   private void looks() {
      this.look("look-tab", "golden", false, s -> {
      });
      for (String style : new String[]{"storybook", "golden", "vanilla-game"}) {
         for (int i = 0; i < 14; i++) {
            int page = i;
            this.look("look-all-" + style + "-" + (char)('a' + i), style, true, s -> s.tourPage(page));
         }
      }

      this.look("look-list", "golden", false, s -> s.tourLook().tourList());
      this.look("look-new", "golden", false, s -> s.tourLook().tourName(true));
      this.look("look-own", "golden", false, s -> {
         s.tourLook().tourName(true);
         s.tourLook().tourMake();
      });
      this.look("look-rename", null, false, s -> s.tourLook().tourName(false));
      this.look("look-delete", null, false, s -> s.tourLook().tourAsk(false));
      this.look("look-pasted", null, false, s -> s.tourLook().tourTwice());
      this.look("look-before", "storybook", false, s -> s.tourScroll(250));
      this.then("look-held", s -> s.tourSlide("shadows", 0.05, false));
      this.then("look-after", s -> s.tourLetGo());
      this.then("look-undo-all", s -> s.tourLook().tourAsk(true));
      this.look("look-live-before", "golden", false, s -> s.tourScroll(250));
      this.then("look-live-held", s -> s.tourSlide(StyleRows.HOUR, 0.35, false));
      this.then("look-live-after", s -> s.tourLetGo());
      this.then("look-type", s -> s.tourSlide(StyleRows.HOUR, 0.6, true));
      this.look("look-colour", "storybook", false, s -> s.tourScroll(250));
      this.then("look-colour-open", s -> s.tourChip("shade-colour"));
      this.look("look-search", "golden", false, s -> s.tourSearch("colour"));
      this.look("look-hours", "vanilla-game", false, s -> s.tourLook().tourHours());
   }

   private void look(String name, String style, boolean all, Consumer<SettingsScreen> then) {
      int[] stage = new int[1];
      this.shot(name, () -> {
         stage[0] = 0;
         this.plain(false, false);
         Settings.mapLeans(true);
         if (style != null) {
            Settings.mapStyle(style);
            MapStyles.show(MapStyles.base());
            MapStyles.save();
         }

         for (StyleRows.Row r : StyleRows.all()) {
            Settings.openLookGroup(r.group(), all || List.of("movement", "sun", "day").contains(r.group()));
         }

         this.map.settingsChanged();
      }, () -> {
         if (stage[0] == 0 && Game.screen(this.mc) == this.map && this.map.settled()) {
            this.map.tourSettingsTab(SettingsScreen.LOOK);
            stage[0] = 1;
         } else if (stage[0] == 1 && Game.screen(this.mc) instanceof SettingsScreen s && s.tourDrawn()) {
            then.accept(s);
            stage[0] = 2;
            this.at = System.currentTimeMillis();
         }

         return stage[0] == 2 && this.map.settled();
      }, null);
   }

   private void then(String name, Consumer<SettingsScreen> then) {
      this.shot(name, () -> {
         if (Game.screen(this.mc) instanceof SettingsScreen s) {
            then.accept(s);
         }
      }, this.map::settled, null);
   }

   static Path folder() {
      return Loader.gameDir().resolve("screenshots");
   }
}
