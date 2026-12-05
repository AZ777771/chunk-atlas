package dev.chunkatlas;

import dev.chunkatlas.engine.Background;
import dev.chunkatlas.gui.BlankMap;
import dev.chunkatlas.gui.DevTour;
import dev.chunkatlas.gui.LogoButton;
import dev.chunkatlas.gui.MapScreen;
import dev.chunkatlas.port.Events;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Hooks;
import dev.chunkatlas.port.Loader;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelSummary;

public final class ChunkAtlas {
   public static final String ID = "chunkatlas";

   public static void start() {
      moveOldSettings();
      Settings.applyLimits();
      Background.start(() -> {
         dev.chunkatlas.engine.EditSnapshots.clearOld(home());
         dev.chunkatlas.engine.WorldZip.clearOld(home());
      });
      InGame.register();
      LiveMap.register();
      LiveChunks.register();
      Footsteps.register();
      Explored.register();
      Remembered.register();
      dev.chunkatlas.net.AtlasNet.register();
      ServerLink.register();
      Generating.register();
      TaskClient.register();
      dev.chunkatlas.gui.TasksHud.register();
      Hooks.levelChanged(() -> {
         net.minecraft.client.multiplayer.ClientLevel level = Minecraft.getInstance().level;
         if (level != null) {
            Background.start(() -> GameColours.get().air(dev.chunkatlas.port.Ids.of(level.dimension())));
         }
      });
      Events.left(mc -> dev.chunkatlas.gui.MapScreen.forgetKept());
      Events.joined(mc -> {
         net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
         if (server != null) {
            dev.chunkatlas.gui.MapScreen.prepare(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize());
         }
      });
      Events.screenOpened((mc, screen) -> {
         if (screen instanceof SelectWorldScreen list && Settings.worldListButton()) {
            addMapButton(mc, list);
         }

         if (screen instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen create && Settings.worldListButton() && dev.chunkatlas.port.Seeds.available()) {
            addPreviewButton(mc, create);
         }
      });
      Events.clientTick(mc -> dev.chunkatlas.engine.Background.playing = mc.level != null && !mc.isPaused());
      Events.clientTick(UiThemes::tick);
      if (DevTour.wanted(Loader.gameDir())) {
         Events.clientTick(DevTour::tick);
      }
   }

   public static void open(Screen parent, Path worldFolder) {
      Game.open(Minecraft.getInstance(), new MapScreen(parent, worldFolder));
   }

   public static Path home() {
      String set = System.getProperty("chunkatlas.home", "");
      return !set.isBlank() ? Path.of(set) : Loader.gameDir().resolve("chunkatlas");
   }

   public static Path settingsDir() {
      String set = System.getProperty("chunkatlas.home", "");
      return !set.isBlank() ? Path.of(set) : Loader.configDir().resolve(dev.chunkatlas.engine.SettingsFiles.FOLDER);
   }

   private static void moveOldSettings() {
      if (System.getProperty("chunkatlas.home", "").isBlank()) {
         org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger("Chunk Atlas");
         dev.chunkatlas.engine.SettingsFiles.moveClient(home(), Loader.configDir(), settingsDir(), log::warn);
      }
   }

   public static final String MAP_ICON = ID + ":icon/map";

   private static final java.util.Map<Screen, Button> ADDED = new java.util.WeakHashMap<>();

   @SuppressWarnings("unchecked")
   static <T extends Button> T ownButton(Screen screen, java.util.function.Supplier<T> make) {
      Button button = ADDED.get(screen);
      if (button == null || !screen.children().contains(button)) {
         if (button == null) {
            button = make.get();
            ADDED.put(screen, button);
         }

         Hooks.addWidget(screen, button);
      }

      return (T)button;
   }

   private static void addMapButton(Minecraft mc, SelectWorldScreen screen) {
      LogoButton button = ownButton(screen, () -> new LogoButton(
         Component.translatable("chunkatlas.select.tooltip"),
         b -> selected(screen).ifPresentOrElse(world -> open(screen, Game.levelFolder(mc, world.getLevelId())), () -> Game.open(mc, new BlankMap(screen)))
      ));
      Runnable place = () -> {
         int rowY = -1;
         int left = Integer.MAX_VALUE;
         int right = Integer.MIN_VALUE;
         for (GuiEventListener child : screen.children()) {
            if (child instanceof Button other && !Hooks.isIconButton(other) && !(other instanceof LogoButton) && other.getHeight() == 20) {
               if (other.getY() > rowY) {
                  rowY = other.getY();
                  left = Integer.MAX_VALUE;
                  right = Integer.MIN_VALUE;
               }

               if (other.getY() == rowY) {
                  left = Math.min(left, other.getX());
                  right = Math.max(right, other.getX() + other.getWidth());
               }
            }
         }

         if (rowY < 0) {
            button.setPosition(screen.width - 24, 4);
         } else if (left - 24 >= 4) {
            button.setPosition(left - 24, rowY);
         } else {
            button.setPosition(Math.min(screen.width - 24, right + 4), rowY);
         }

         Optional<LevelSummary> world = selected(screen);
         button.describe(
            world.isPresent()
               ? Component.translatable("chunkatlas.select.tooltip.world", world.get().getLevelName())
               : Component.translatable("chunkatlas.select.tooltip")
         );
      };
      place.run();
      Events.screenTicked(screen, place);
   }

   private static void addPreviewButton(Minecraft mc, net.minecraft.client.gui.screens.worldselection.CreateWorldScreen screen) {
      LogoButton button = ownButton(screen, () -> new LogoButton(
         Component.translatable("chunkatlas.preview.tooltip"), b -> Game.open(mc, new dev.chunkatlas.gui.SeedPreviewScreen(screen))
      ));
      int rowY = -1;
      int left = Integer.MAX_VALUE;
      for (GuiEventListener child : screen.children()) {
         if (child instanceof Button other && !Hooks.isIconButton(other) && !(other instanceof LogoButton) && other.getHeight() == 20 && other.getY() >= rowY) {
            if (other.getY() > rowY) {
               rowY = other.getY();
               left = Integer.MAX_VALUE;
            }

            left = Math.min(left, other.getX());
         }
      }

      button.setPosition(rowY < 0 ? screen.width - 24 : Math.max(4, left - 24), rowY < 0 ? 4 : rowY);
   }

   private static Optional<LevelSummary> selected(SelectWorldScreen screen) {
      for (GuiEventListener child : screen.children()) {
         if (child instanceof WorldSelectionList list) {
            return Game.selectedWorld(list);
         }
      }

      return Optional.empty();
   }
}
