package dev.chunkatlas.gui;

import dev.chunkatlas.ChunkAtlas;
import dev.chunkatlas.UiThemes;
import dev.chunkatlas.port.AtlasScreen;
import dev.chunkatlas.port.Game;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;

final class OpenTour {
   private record Step(String name, BooleanSupplier done) {
   }

   private final Minecraft mc;
   private final Map<String, Path> asked;
   private final Consumer<String> say;
   private final Consumer<String> shot;
   private final List<OpenTour.Step> steps = new ArrayList<>();
   private int at;
   private int ticks;
   private MapScreen own;

   OpenTour(Minecraft mc, Map<String, Path> asked, Consumer<String> say, Consumer<String> shot) {
      this.mc = mc;
      this.asked = asked;
      this.say = say;
      this.shot = shot;
      this.step("title", () -> !Game.busy(mc) && Game.screen(mc) instanceof TitleScreen && this.ticks >= 60);
      this.worldList();
      String[] looks = asked.get("opentour").toString().split(",");
      for (String look : looks) {
         this.look(look);
      }

      this.use();
      this.step("last", () -> {
         AtlasScreen.tourMouse = null;
         return true;
      });
   }

   private void step(String name, BooleanSupplier done) {
      this.steps.add(new Step(name, done));
   }

   private void now(String name, Runnable what) {
      this.step(name, () -> {
         what.run();
         return true;
      });
   }

   private void picture(String name) {
      this.step("before " + name, () -> this.ticks >= 12);
      this.now(name, () -> this.shot.accept(name));
      this.step("after " + name, () -> this.ticks >= 6);
   }

   private Screen screen() {
      return Game.screen(this.mc);
   }

   private static void drop(Screen on, Path... files) {
      on.onFilesDrop(List.of(files));
   }

   private Path path(String key) {
      return this.asked.get(key);
   }

   private static void mouse(int x, int y) {
      AtlasScreen.tourMouse = new int[]{x, y};
   }

   private boolean settled() {
      return this.screen() instanceof MapScreen m && m.settled() && this.ticks >= 20;
   }

   boolean tick() {
      if (this.at >= this.steps.size()) {
         return true;
      }

      this.ticks++;
      Step s = this.steps.get(this.at);
      boolean late = this.ticks > 2400;
      if (late || s.done().getAsBoolean()) {
         this.say.accept("open: " + s.name() + (late ? " NOT REACHED in " + this.ticks + " ticks" : "") + ", on " + (this.screen() == null ? "nothing" : this.screen().getClass().getSimpleName()));
         this.at++;
         this.ticks = 0;
      }

      return false;
   }

   private void worldList() {
      this.now("world list", () -> Game.open(this.mc, new SelectWorldScreen(new TitleScreen())));
      this.step("its button", () -> this.ticks > 60 && this.screen() instanceof SelectWorldScreen && this.logo() != null);
      this.picture("open-0-world-list");
      this.now("pressed with no world picked", () -> {
         LogoButton b = this.logo();
         this.say.accept("open: the button is " + (b.active ? "usable" : "GREY") + ", says " + b.getMessage().getString());
         dev.chunkatlas.port.Input.press(b);
      });
      this.step("blank map", () -> this.screen() instanceof BlankMap);
      this.picture("open-0-first");
   }

   private LogoButton logo() {
      return this.screen().children().stream().filter(LogoButton.class::isInstance).map(LogoButton.class::cast).findFirst().orElse(null);
   }

   private Path[] regions() {
      try (Stream<Path> files = Files.list(this.path("outregions"))) {
         return files.filter(f -> f.toString().endsWith(".mca")).sorted().toArray(Path[]::new);
      } catch (java.io.IOException e) {
         return new Path[0];
      }
   }

   private void look(String look) {
      String theme = look.substring(0, look.indexOf('.'));
      int scale = Integer.parseInt(look.substring(look.indexOf('.') + 1));
      String tag = "-" + theme + "-" + scale;
      BlankMap[] blank = new BlankMap[1];
      this.now("look" + tag, () -> {
         AtlasScreen.tourMouse = null;
         UiThemes.choose(UiThemes.choice().withTheme(theme));
         this.mc.options.guiScale().set(scale);
         Game.resizeGui(this.mc);
         blank[0] = new BlankMap(new TitleScreen());
         Game.open(this.mc, blank[0]);
      });
      this.step("theme", () -> this.ticks >= 30 && !Game.busy(this.mc));
      this.now("drop the world", () -> drop(this.screen(), this.path("outworld")));
      this.step("its map", () -> this.screen() instanceof MapScreen);
      this.step("drawn", this::settled);
      this.now("edit", () -> {
         MapScreen m = (MapScreen)this.screen();
         m.tourCentreOnLand();
         m.tourEdit(true);
         m.tourSelect(4, 3);
      });
      this.step("drawn again", this::settled);
      this.now("over copy", () -> {
         int[] b = ((MapScreen)this.screen()).tourButton("copy");
         mouse(b[0] + b[2] / 2, b[1] + b[3] / 2);
      });
      this.picture("open-2-world" + tag);
      this.now("over delete", () -> {
         int[] b = ((MapScreen)this.screen()).tourButton("delete");
         mouse(b[0] + b[2] / 2, b[1] + b[3] / 2);
      });
      this.picture("open-2b-delete" + tag);
      this.now("drop region files on it", () -> drop(this.screen(), this.regions()));
      this.step("their map", () -> this.screen() instanceof MapScreen m && m.viewOnly != null && !m.viewOnly.world());
      this.step("drawn", this::settled);
      this.now("over a file", () -> mouse(this.screen().width / 2 + 20, this.screen().height / 2 + 10));
      this.picture("open-3-regions" + tag);
      this.now("blank", () -> Game.open(this.mc, new BlankMap(new TitleScreen())));
      this.now("over the first row", () -> mouse(this.screen().width / 2 - 60, Math.max(30, this.screen().height / 2 - 98) + 126));
      this.picture("open-1-blank" + tag);
      this.now("drop something else", () -> drop(this.screen(), this.path("bad")));
      this.picture("open-1b-what" + tag);
      this.now("one's own map", () -> {
         mouse(-100, -100);
         this.own = new MapScreen(new TitleScreen(), Game.levelFolder(this.mc, this.path("own").toString()));
         Game.open(this.mc, this.own);
      });
      this.step("drawn", this::settled);
      this.now("drop the world on it", () -> drop(this.own, this.path("outworld")));
      this.step("asked", () -> this.screen() instanceof OutsideCard c && c.tourCounted());
      this.picture("open-4-question" + tag);
   }

   private void use() {
      this.now("import", () -> {
         AtlasScreen.tourMouse = null;
         ((OutsideCard)this.screen()).tourImport();
      });
      this.step("pick map", () -> this.screen() instanceof MapScreen m && m.pick != null && m.viewOnly != null);
      this.step("drawn", this::settled);
      this.now("pick", () -> {
         MapScreen m = (MapScreen)this.screen();
         m.tourCentreOnLand();
         m.tourSelect(4, 3);
      });
      this.picture("open-5-pick");
      this.now("next", () -> ((MapScreen)this.screen()).tourCopyNext());
      this.step("pasting on one's own map", () -> this.screen() == this.own && this.own.tourPasting());
      this.now("held", () -> {
         int[] c = this.own.tourMiddleChunk();
         this.say.accept("open: middle chunk " + c[0] + ", " + c[1]);
      });
      this.picture("open-5-place");
      this.now("the world itself dropped", () -> drop(this.own, Game.levelFolder(this.mc, this.path("own").toString())));
      this.step("already open", () -> this.own.tourIdle() && this.ticks > 5);
      this.now("said", () -> this.say.accept("open: said " + this.own.tourBanner()));
      this.now("the zip dropped", () -> drop(this.own, this.path("outzip")));
      this.step("asked", () -> this.screen() instanceof OutsideCard c && c.tourCounted());
      this.now("over import", () -> mouse(this.screen().width / 2 + 90, this.screen().height / 2 + 38));
      this.picture("open-6-zip");
      this.now("unpacked", () -> this.say.accept("open: unpacked folders " + this.unpacked()));
      this.now("cancelled", () -> this.screen().onClose());
      this.step("cleared", () -> this.unpacked() == 0);
      this.now("blank", () -> {
         AtlasScreen.tourMouse = null;
         Game.open(this.mc, new BlankMap(new TitleScreen()));
      });
      this.now("the zip dropped there", () -> drop(this.screen(), this.path("outzip")));
      this.step("its map", () -> this.screen() instanceof MapScreen);
      this.step("drawn", this::settled);
      this.picture("open-6-zip-map");
      this.now("closed", () -> {
         this.say.accept("open: unpacked folders " + this.unpacked());
         this.screen().onClose();
      });
      this.step("cleared", () -> this.unpacked() == 0);
      this.now("the world again", () -> drop(this.screen(), this.path("outworld")));
      this.step("its map", () -> this.screen() instanceof MapScreen);
      this.step("drawn", this::settled);
      this.now("every change tried", () -> {
         MapScreen m = (MapScreen)this.screen();
         m.tourEdit(true);
         m.tourSelect(2, 2);
         m.tourDelete();
         m.tourProtect(true);
         m.tourPaste();
         m.tourUndo();
         this.say.accept("open: said " + m.tourBanner() + ", pasting " + m.tourPasting() + ", protected " + m.tourProtected());
      });
      this.step("idle", () -> ((MapScreen)this.screen()).tourIdle());
      this.now("copy", () -> ((MapScreen)this.screen()).tourCopy());
      this.step("copied", () -> ((MapScreen)this.screen()).tourIdle() && this.ticks > 5);
      this.now("said", () -> this.say.accept("open: said " + ((MapScreen)this.screen()).tourBanner()));
      this.now("export as a clip", () -> ((MapScreen)this.screen()).tourExport("Open tour", false));
      this.step("exported", () -> ((MapScreen)this.screen()).tourIdle() && this.ticks > 5);
      this.now("said", () -> this.say.accept("open: said " + ((MapScreen)this.screen()).tourBanner()));
      this.now("export as a world", () -> ((MapScreen)this.screen()).tourExport("Open tour world", true));
      this.step("exported", () -> ((MapScreen)this.screen()).tourIdle() && this.ticks > 5);
      this.now("said", () -> this.say.accept("open: said " + ((MapScreen)this.screen()).tourBanner() + ", in saves "
         + Files.isDirectory(Game.levelFolder(this.mc, "Open tour world"))));
      this.now("a right click", () -> ((MapScreen)this.screen()).tourContext());
      this.picture("open-7-menu");
      this.now("find", () -> {
         ((MapScreen)this.screen()).tourCloseMenu();
         ((MapScreen)this.screen()).tourOpenFilter();
      });
      this.picture("open-7-find");
   }

   private int unpacked() {
      try (Stream<Path> files = Files.list(ChunkAtlas.home().resolve("opened"))) {
         return (int)files.count();
      } catch (java.io.IOException e) {
         return 0;
      }
   }
}
