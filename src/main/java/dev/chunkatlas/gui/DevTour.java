package dev.chunkatlas.gui;

import com.mojang.blaze3d.platform.InputConstants;

import dev.chunkatlas.UiThemes;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Ids;
import dev.chunkatlas.port.Loader;
import dev.chunkatlas.port.Seeds;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import dev.chunkatlas.InGame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

public final class DevTour {
   private static final Map<String, Path> ASKED = new HashMap<>();
   private static Path log;
   private static int step;
   private static UiSheets sheets;
   private static int titleTicks;
   private static long at;
   private static boolean done;
   private static boolean far;
   private static boolean inGameDone;
   private static boolean featuresShown;
   private static boolean pauseShown;
   private static Screen listScreen;
   private static Screen pauseScreen;
   private static Screen title;
   private static MapScreen map;
   private static SeedTour seedTour;
   private static LiveMiniTour liveMini;
   private static boolean movedForMinimap;
   private static int hudShots;
   private static boolean seedCompared;

   private DevTour() {
   }

   public static boolean active() {
      return log != null;
   }

   public static boolean wanted(Path gameFolder) {
      if (!Boolean.getBoolean("chunkatlas.tour")) {
         return false;
      }

      Path file = gameFolder.resolve(".chunkatlas").resolve("tour.txt");

      try {
         if (!Files.isRegularFile(file)) {
            return false;
         }

         for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            int eq = line.indexOf('=');
            if (eq > 0 && !line.substring(eq + 1).isBlank()) {
               ASKED.put(line.substring(0, eq).trim(), Path.of(line.substring(eq + 1).trim()));
            }
         }

         Files.delete(file);
         log = file.resolveSibling("tour.log");
         Files.deleteIfExists(log);
      } catch (IOException | RuntimeException e) {
         return false;
      }

      Path home = ASKED.get("home");
      if (home != null) {
         System.setProperty("chunkatlas.home", home.toString());
      }

      MapScreen.tourDeaf = true;
      if (ASKED.containsKey("paintwith")) {
         String style = dev.chunkatlas.Settings.mapStyle();
         boolean leans = dev.chunkatlas.Settings.mapLeans();
         UNDO.add(() -> {
            dev.chunkatlas.Settings.mapStyle(style);
            dev.chunkatlas.Settings.mapLeans(leans);
         });
         paintLook(ASKED.get("paintwith").toString().split(","));
      }

      if (ASKED.containsKey("seedtour")) {
         seedTour = new SeedTour(ASKED, DevTour::say);
      }

      if (ASKED.containsKey("livemini")) {
         liveMini = new LiveMiniTour(ASKED, UNDO, DevTour::say, name -> shot(Minecraft.getInstance(), name));
      }

      say("asked for: " + ASKED.keySet());
      return true;
   }

   public static void tick(Minecraft mc) {
      if (!done) {
         mc.options.pauseOnLostFocus = false;
         mc.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
         try {
            if (liveMini != null) {
               if (liveMini.tick(mc)) {
                  finish(mc);
               }
            } else if (ASKED.containsKey("uisheets")) {
               if (sheets == null) {
                  sheets = new UiSheets(mc, ASKED.get("uisheets").toString(), DevTour::say);
               }

               if (sheets.tick()) {
                  finish(mc);
               }
            } else if (ASKED.containsKey("seedcleantour")) {
               cleanTour(mc, "seed");
            } else if (ASKED.containsKey("cavecleantour")) {
               cleanTour(mc, "cave");
            } else if (ASKED.containsKey("slicecleantour")) {
               cleanTour(mc, "slice");
            } else if (ASKED.containsKey("biometour")) {
               cleanTour(mc, "biome");
            } else if (ASKED.containsKey("cleantour")) {
               cleanTour(mc, "clean");
            } else if (ASKED.containsKey("looktour3")) {
               lookTour3(mc);
            } else if (ASKED.containsKey("painttour")) {
               paintTour(mc);
            } else if (ASKED.containsKey("paintfiles")) {
               paintFiles(mc);
            } else if (ASKED.containsKey("paintchecks")) {
               paintChecks(mc);
            } else if (ASKED.containsKey("painttimes")) {
               paintTimes(mc);
            } else if (ASKED.containsKey("watertour")) {
               waterTour(mc);
            } else if (ASKED.containsKey("watertimes")) {
               waterTimes(mc);
            } else if (ASKED.containsKey("lighttour")) {
               lightTour(mc);
            } else if (ASKED.containsKey("tracetour")) {
               traceTour(mc);
            } else if (ASKED.containsKey("lighttimes")) {
               lightTimes(mc);
            } else if (ASKED.containsKey("edgetour")) {
               edgeTour(mc);
            } else if (ASKED.containsKey("edgetimes")) {
               edgeTimes(mc);
            } else if (ASKED.containsKey("weathertour")) {
               weatherTour(mc);
            } else if (ASKED.containsKey("weathertimes")) {
               weatherTimes(mc);
            } else if (ASKED.containsKey("lightexport")) {
               lightExport(mc);
            } else if (ASKED.containsKey("lightsettings")) {
               lightSettings(mc);
            } else if (ASKED.containsKey("looktour")) {
               lookTour(mc);
            } else if (ASKED.containsKey("pendingtour")) {
               pendingTour(mc);
            } else if (ASKED.containsKey("onelooktour")) {
               oneLookTour(mc);
            } else if (ASKED.containsKey("airtour")) {
               airTour(mc);
            } else if (ASKED.containsKey("previewtour")) {
               previewTour(mc);
            } else if (ASKED.containsKey("previewfeaturestour")) {
               previewFeaturesTour(mc);
            } else if (ASKED.containsKey("nbttour")) {
               nbtTour(mc);
            } else if (ASKED.containsKey("fieldstour")) {
               fieldsTour(mc);
            } else if (ASKED.containsKey("toolstour")) {
               toolsTour(mc);
            } else if (ASKED.containsKey("cavetour")) {
               caveTour(mc);
            } else if (ASKED.containsKey("caveruletour")) {
               caveRuleTour(mc);
            } else if (ASKED.containsKey("speedtour")) {
               speedTour(mc);
            } else if (ASKED.containsKey("blendtour")) {
               blendTour(mc);
            } else if (ASKED.containsKey("scaletour")) {
               scaleTour(mc);
            } else if (ASKED.containsKey("ktour")) {
               kTour(mc);
            } else if (ASKED.containsKey("comparetour")) {
               compareTour(mc);
            } else if (ASKED.containsKey("towertour")) {
               towerTour(mc);
            } else if (ASKED.containsKey("costtour")) {
               costTour(mc);
            } else if (ASKED.containsKey("frametour")) {
               frameTour(mc);
            } else if (ASKED.containsKey("transfertour")) {
               transferTour(mc);
            } else if (ASKED.containsKey("heighttour")) {
               heightTour(mc);
            } else if (ASKED.containsKey("endtour")) {
               endTour(mc);
            } else if (ASKED.containsKey("xaerotour")) {
               xaeroTour(mc);
            } else if (ASKED.containsKey("minifixtour")) {
               miniFixTour(mc);
            } else if (ASKED.containsKey("infotexttour")) {
               infoTextTour(mc);
            } else if (ASKED.containsKey("waypointsettingstour")) {
               waypointSettingsTour(mc);
            } else if (ASKED.containsKey("waypointjumptour")) {
               waypointJumpTour(mc);
            } else if (ASKED.containsKey("colourpickertour")) {
               colourPickerTour(mc);
            } else if (ASKED.containsKey("minimapoptionstour")) {
               minimapOptionsTour(mc);
            } else if (ASKED.containsKey("minimaptour")) {
               minimapTour(mc);
            } else if (ASKED.containsKey("minimapseedtour")) {
               minimapSeedTour(mc);
            } else if (ASKED.containsKey("pastetour")) {
               pasteTour(mc);
            } else if (ASKED.containsKey("seedlooktour")) {
               seedLookTour(mc);
            } else if (ASKED.containsKey("edittour")) {
               editTour(mc);
            } else if (ASKED.containsKey("servertour")) {
               serverTour(mc);
            } else if (ASKED.containsKey("livetour")) {
               liveTour(mc);
            } else if (ASKED.containsKey("remembertour")) {
               rememberTour(mc);
            } else if (ASKED.containsKey("exploredtour")) {
               exploredTour(mc);
            } else if (ASKED.containsKey("profilestour")) {
               profilesTour(mc);
            } else if (ASKED.containsKey("exporttour")) {
               exportTour(mc);
            } else if (ASKED.containsKey("picturetour")) {
               pictureTour(mc);
            } else if (ASKED.containsKey("settings2tour")) {
               settings2Tour(mc);
            } else if (ASKED.containsKey("settingstour")) {
               settingsTour(mc);
            } else if (ASKED.containsKey("seedbenchtour")) {
               seedBenchTour(mc);
            } else if (ASKED.containsKey("seedfasttour")) {
               seedFastTour(mc);
            } else if (ASKED.containsKey("seedfastfeaturestour")) {
               seedFastFeaturesTour(mc);
            } else if (ASKED.containsKey("portaltour")) {
               portalTour(mc);
            } else if (ASKED.containsKey("minimapmatchtour")) {
               minimapMatchTour(mc);
            } else if (ASKED.containsKey("seedlandtour") || ASKED.containsKey("seedcavetour")) {
               seedLandTour(mc);
            } else if (ASKED.containsKey("loadedtour")) {
               loadedTour(mc);
            } else if (ASKED.containsKey("mobtour")) {
               mobTour(mc);
            } else if (ASKED.containsKey("radartour")) {
               radarTour(mc);
            } else if (ASKED.containsKey("playerstour")) {
               playersTour(mc);
            } else if (ASKED.containsKey("dimtptour")) {
               dimTeleportTour(mc);
            } else if (ASKED.containsKey("findselecttour")) {
               findSelectTour(mc);
            } else if (ASKED.containsKey("findrulestour")) {
               findRulesTour(mc);
            } else if (ASKED.containsKey("newworldtour")) {
               newWorldTour(mc);
            } else if (ASKED.containsKey("clipblendtour")) {
               clipBlendTour(mc, "clipblendtour");
            } else if (ASKED.containsKey("smartblendtour")) {
               clipBlendTour(mc, "smartblendtour");
            } else if (ASKED.containsKey("seedfartour")) {
               seedFarTour(mc);
            } else if (ASKED.containsKey("biomereadtour")) {
               biomeReadTour(mc);
            } else if (ASKED.containsKey("selecttour")) {
               selectTour(mc);
            } else if (ASKED.containsKey("generatetour")) {
               generateTour(mc);
            } else if (ASKED.containsKey("taskstour")) {
               tasksTour(mc);
            } else if (ASKED.containsKey("tasklandtour")) {
               taskLandTour(mc);
            } else if (ASKED.containsKey("offlinegentour")) {
               offlineGenTour(mc);
            } else if (ASKED.containsKey("taskspaneltour")) {
               tasksPanelTour(mc);
            } else if (ASKED.containsKey("taskoptionstour")) {
               taskOptionsTour(mc);
            } else if (ASKED.containsKey("generatepaneltour") && !generateOver) {
               generatePanelTour(mc);
            } else if (ASKED.containsKey("walltour")) {
               wallTour(mc);
            } else if (ASKED.containsKey("bordertour")) {
               borderTour(mc);
            } else if (ASKED.containsKey("livechunkstour")) {
               liveChunksTour(mc);
            } else if (ASKED.containsKey("liveholestour")) {
               liveHolesTour(mc);
            } else if (ASKED.containsKey("seedpartialtour")) {
               seedPartialTour(mc);
            } else if (ASKED.containsKey("seedkepttour")) {
               seedKeptTour(mc);
            } else if (ASKED.containsKey("seedoptionstour")) {
               seedOptionsTour(mc);
            } else if (ASKED.containsKey("seedmatchtour")) {
               seedMatchTour(mc);
            } else if (ASKED.containsKey("crowdtour")) {
               crowdTour(mc);
            } else if (ASKED.containsKey("pastefittour")) {
               pasteFitTour(mc);
            } else if (ASKED.containsKey("zoomflickertour")) {
               zoomFlickerTour(mc);
            } else if (ASKED.containsKey("handtour")) {
               handTour(mc);
            } else if (ASKED.containsKey("forceblendtour")) {
               forceBlendTour(mc);
            } else if (ASKED.containsKey("structurepastetour")) {
               structurePasteTour(mc);
            } else if (ASKED.containsKey("overlaptour")) {
               overlapTour(mc);
            } else if (ASKED.containsKey("toasttour")) {
               toastTour(mc);
            } else if (ASKED.containsKey("mapbartour")) {
               mapBarTour(mc);
            } else if (ASKED.containsKey("mapoptionstour")) {
               mapOptionsTour(mc);
            } else if (ASKED.containsKey("previewtest")) {
               previewTest(mc);
            } else if (ASKED.containsKey("seedmaptest")) {
               seedMapTest(mc);
            } else if (ASKED.containsKey("looks")) {
               looksTour(mc);
            } else if (ASKED.containsKey("mobfacestour")) {
               mobFacesTour(mc);
            } else if (ASKED.containsKey("opentour")) {
               openTour(mc);
            } else if (seedTour == null) {
               run(mc);
            } else if (seedTour.tick(mc)) {
               finish(mc);
            }
         } catch (RuntimeException e) {
            say("failed at step " + step + ": " + e);
            finish(mc);
         }
      }
   }

   private static void run(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0:
            if (!Game.busy(mc) && screen instanceof TitleScreen && ++titleTicks >= 60) {
               title = screen;
               if (!open(mc, "view")) {
                  step = 5;
               } else {
                  next(now);
               }
            }
            break;
         case 1:
            if (ready(since, 1500L, 40000L)) {
               shot(mc, "1-map");
               map.tourZoom(2.0);
               next(now);
            }
            break;
         case 2:
            if (ready(since, 1200L, 40000L)) {
               shot(mc, "2-closer");
               map.tourEdit(true);
               map.tourSelect(5, 3);
               next(now);
            }
            break;
         case 3:
            if (since > 500L) {
               shot(mc, "3-selected");
               map.tourMenu(true);
               next(now);
            }
            break;
         case 4:
            if (since > 500L) {
               shot(mc, "4-pick-menu");
               map.tourMenu(false);
               map.tourEdit(false);
               map.tourLayers();
               next(now);
            }
            break;
         case 5:
            if (since > 500L) {
               if (map != null && !far) {
                  shot(mc, "4b-layers-menu");
                  map.tourCloseMenu();
               }

               if (open(mc, "big")) {
                  next(now);
               } else {
                  step = 7;
                  at = now;
               }
            }
            break;
         case 6:
            if (ready(since, 2500L, 90000L)) {
               if (!far) {
                  shot(mc, "5-big-world");
                  map.tourZoom(0.015625);
                  far = true;
                  at = now;
               } else {
                  shot(mc, "5b-big-world-far");
                  next(now);
               }
            }
            break;
         case 7:
            if (since > 300L) {
               if (open(mc, "edit")) {
                  next(now);
               } else {
                  step = 13;
                  at = now;
               }
            }
            break;
         case 8:
            if (ready(since, 1500L, 40000L)) {
               say("edit world before: " + map.tourState());
               map.tourZoom(2.0);
               map.tourSelect(5, 5);
               dev.chunkatlas.Settings.backups(true);
               map.tourDelete();
               next(now);
            }
            break;
         case 9:
            if (screen instanceof ConfirmEditScreen confirm) {
               if (since > 1200L) {
                  shot(mc, "6-confirm-delete");
                  confirm.go();
                  next(now);
               }
            } else if (since > 20000L) {
               say("no question about the delete came up: " + map.tourState());
               step = 13;
               at = now;
            }
            break;
         case 10:
            if (screen == map && ready(since, 1500L, 40000L)) {
               say("edit world after delete: " + map.tourState());
               shot(mc, "7-after-delete");
               map.tourUndo();
               next(now);
            } else if (since > 60000L) {
               say("the delete did not come back to the map");
               step = 13;
               at = now;
            }
            break;
         case 11:
            if (screen instanceof ConfirmEditScreen confirm) {
               if (since > 1200L) {
                  shot(mc, "8-confirm-undo");
                  confirm.go();
                  next(now);
               }
            } else if (since > 20000L) {
               say("no question about the undo came up: " + map.tourState());
               step = 13;
               at = now;
            }
            break;
         case 12:
            if (screen == map && ready(since, 1500L, 40000L)) {
               say("edit world after undo: " + map.tourState());
               shot(mc, "9-after-undo");
               next(now);
            } else if (since > 60000L) {
               say("the undo did not come back to the map");
               next(now);
            }
            break;
         case 20:
            Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the in-game world would not open"));
            next(now);
            break;
         case 21:
         case 25:
            if (playing(mc) && since > 4000L) {
               if (step == 25) {
                  shot(mc, "12-back-in-world");
               } else if (!pauseShown) {
                  pauseShown = true;
                  mc.pauseGame(false);
                  step = 93;
                  at = now;
                  break;
               }
               InGame.open(mc, null);
               if (Game.screen(mc) instanceof MapScreen opened) {
                  map = opened;
                  say("opened the map in game");
                  next(now);
               } else {
                  say("the map did not open in game");
                  step = 99;
               }
            } else if (since > 180000L) {
               say("never got into the world (step " + step + ")");
               step = 99;
            }
            break;
         case 22:
            if (!featuresShown && ready(since, 2000L, 60000L)) {
               featuresShown = true;
               step = 40;
               at = now;
            } else if (featuresShown && since > 500L) {
               say("in game before delete: " + map.tourState());
               shot(mc, "10-ingame-map");
               map.tourZoom(2.0);
               map.tourPan(160.0, 0.0);
               map.tourSelect(3, 3);
               dev.chunkatlas.Settings.backups(true);
               map.tourDelete();
               next(now);
            }
            break;
         case 23:
         case 27:
            if (screen instanceof ConfirmEditScreen confirm) {
               if (since > 1200L) {
                  shot(mc, step == 23 ? "11-ingame-confirm" : "14-ingame-confirm-undo");
                  next(now);
                  confirm.go();
               }
            } else if (since > 20000L) {
               say("no question came up in game: " + map.tourState());
               step = 99;
            }
            break;
         case 24:
         case 28:
            if (step == 24 && screen == map && map.live() != null) {
               if (since > 1500L) {
                  shot(mc, "12-ingame-waiting");
                  map.onClose();
                  step = 25;
                  at = now;
               }
               break;
            }

            step = step == 24 ? 25 : 29;
            at = now;
            break;
         case 26:
            if (ready(since, 2000L, 60000L)) {
               say("in game after delete: " + map.tourState());
               shot(mc, "13-ingame-after-delete");
               map.tourUndo();
               next(now);
            }
            break;
         case 29:
            if (playing(mc) && since > 4000L) {
               shot(mc, "15-back-after-undo");
               say("in game undo finished");
               step = 99;
               at = now;
            } else if (since > 180000L) {
               say("never got back after the undo (showing " + (Game.screen(mc) == null ? "the world" : Game.screen(mc).getClass().getSimpleName()) + ")");
               step = 99;
            }
            break;
         case 100:
            mc.options.guiScale().set(3);
            Game.resizeGui(mc);
            next(now);
            break;
         case 101:
            if (since > 1500L) {
               shot(mc, "40-scale-3");
               mc.options.guiScale().set(4);
               Game.resizeGui(mc);
               next(now);
            }
            break;
         case 102:
            if (since > 1500L) {
               shot(mc, "41-scale-4");
               map.tourOpenFilter();
               next(now);
            }
            break;
         case 103:
            if (since > 1000L) {
               shot(mc, "42-filter-scale-4");
               Game.open(mc, map);
               mc.options.guiScale().set(0);
               Game.resizeGui(mc);
               map.tourOpenFilter();
               next(now);
            }
            break;
         case 104:
            if (since > 1000L) {
               map.tourOpenPresets();
               next(now);
            }
            break;
         case 105:
            if (since > 600L) {
               shot(mc, "43-filter-presets");
               Game.open(mc, map);
               map.tourContext();
               step = 106;
               at = now;
            }
            break;
         case 106:
            if (since > 800L) {
               shot(mc, "44-context-menu");
               map.tourCloseMenu();
               step = 22;
               at = now;
            }
            break;
         case 90:
            Game.open(mc, new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(title));
            next(now);
            break;
         case 91:
            if (since > 1500L) {
               for (var child : screen.children()) {
                  if (child instanceof net.minecraft.client.gui.screens.worldselection.WorldSelectionList list && !list.children().isEmpty()) {
                     list.setSelected(list.children().get(0));
                  }
               }

               next(now);
            }
            break;
         case 93:
            if (since > 1200L) {
               shot(mc, "00b-pause");
               pauseScreen = screen;
               for (var child : screen.children()) {
                  if (child instanceof LogoButton icon) {
                     dev.chunkatlas.port.Input.press(icon);
                  }
               }

               step = 96;
               at = now;
            }
            break;
         case 94:
            if (since > 2500L) {
               say("opened from world list: " + (screen == null ? "none" : screen.getClass().getSimpleName()));
               if (screen instanceof MapScreen m) {
                  m.onClose();
               }

               next(now);
            }
            break;
         case 95:
            if (since > 1500L) {
               shot(mc, "00c-world-list-after-map");
               Game.open(mc, title);
               step = 20;
               at = now;
            }
            break;
         case 96:
            if (since > 2500L) {
               say("opened from pause: " + (screen == null ? "none" : screen.getClass().getSimpleName()));
               if (screen instanceof MapScreen m) {
                  m.onClose();
               }

               next(now);
            }
            break;
         case 97:
            if (since > 1500L) {
               shot(mc, "00d-pause-after-map");
               Game.open(mc, null);
               step = 21;
               at = now;
            }
            break;
         case 92:
            if (since > 800L) {
               shot(mc, "00-world-list");
               listScreen = screen;
               for (var child : screen.children()) {
                  if (child instanceof LogoButton icon) {
                     dev.chunkatlas.port.Input.press(icon);
                  }
               }

               step = 94;
               at = now;
            }
            break;
         case 40:
         case 41:
         case 42:
         case 43:
            map.tourView(step - 39);
            if (since > 1500L) {
               shot(mc, "20-view-" + (step - 39));
               next(now);
            }
            break;
         case 44:
            map.tourReset();
            map.tourBrush();
            next(now);
            break;
         case 45:
            if (since > 600L) {
               shot(mc, "21-brush");
               say("after brush: " + map.tourState());
               map.tourReset();
               map.tourRegion();
               next(now);
            }
            break;
         case 46:
            if (since > 600L) {
               shot(mc, "22-region");
               say("after region: " + map.tourState());
               map.tourOpenSelections();
               next(now);
            }
            break;
         case 47:
            if (since > 800L) {
               shot(mc, "23-saved-selections");
               say("selections screen: " + (screen == null ? "none" : screen.getClass().getSimpleName()));
               Game.open(mc, map);
               next(now);
            }
            break;
         case 48:
            if (since > 400L) {
               map.tourReset();
               map.tourOpenFilter();
               next(now);
            }
            break;
         case 49:
            if (since > 800L) {
               shot(mc, "24-filter");
               say("filter screen: " + (screen == null ? "none" : screen.getClass().getSimpleName()));
               Game.open(mc, map);
               next(now);
            }
            break;
         case 50:
            if (since > 400L) {
               map.tourReset();
               map.tourSelect(2, 2);
               map.tourProtect(true);
               say("protected: " + map.tourProtected() + " (" + map.tourBanner() + ")");
               next(now);
            }
            break;
         case 51:
            if (since > 600L) {
               shot(mc, "25-protected");
               map.tourSelect(4, 4);
               map.tourDelete();
               next(now);
            }
            break;
         case 52:
            if (screen instanceof ConfirmEditScreen) {
               if (since > 1200L) {
                  shot(mc, "26-confirm-with-protected");
                  Game.open(mc, map);
                  map.tourReset();
                  next(now);
               }
            } else if (since > 20000L) {
               say("no question came up for the protected delete: " + map.tourState() + " / " + map.tourBanner());
               Game.open(mc, map);
               map.tourReset();
               next(now);
            }
            break;
         case 53:
            if (screen == map && ready(since, 1500L, 40000L) && map.tourIdle()) {
               map.tourPicture();
               say("picture asked for, busy: " + !map.tourIdle());
               step = 56;
               at = now;
            }
            break;
         case 56:
            if (since > 500L && map.tourIdle()) {
               say("picture: " + map.tourBanner());
               map.tourOpenShrink();
               step = 54;
               at = now;
            } else if (since > 120000L) {
               say("the picture never finished");
               map.tourOpenShrink();
               step = 54;
               at = now;
            }
            break;
         case 54:
            if (screen instanceof ShrinkScreen shrink && shrink.tourReady() && since > 800L) {
               shot(mc, "27-shrink");
               say("shrink: " + shrink.tourResult());
               shrink.tourFinish(false);
               next(now);
            } else if (since > 180000L) {
               say("the shrink screen never got ready: " + (screen == null ? "none" : screen.getClass().getSimpleName()));
               Game.open(mc, map);
               next(now);
            }
            break;
         case 55:
            if (since > 800L) {
               shot(mc, "28-shrink-selected");
               say("after shrink: " + map.tourState());
               map.tourReset();
               map.tourSelect(2, 2);
               map.tourProtect(false);
               say("protected after removing: " + map.tourProtected());
               map.tourReset();
               map.tourView(3);
               step = 57;
               at = now;
            }
            break;
         case 57:
            if (since > 1500L) {
               shot(mc, "29-view-block-entities");
               map.tourReset();
               map.tourFind("f1;all;BLOCK:AT_LEAST:8:#diamond_ore;STRUCTURE:HAS:0:minecraft:mineshaft");
               next(now);
            }
            break;
         case 58:
            if (since > 1000L && map.tourIdle()) {
               say("find block+structure: " + map.tourState());
               shot(mc, "30-find-result");
               map.tourOpenFilter();
               next(now);
            } else if (since > 120000L) {
               say("the block search never finished");
               map.tourOpenFilter();
               next(now);
            }
            break;
         case 59:
            if (since > 1000L) {
               shot(mc, "31-filter-with-rules");
               Game.open(mc, map);
               map.tourReset();
               step = 60;
               at = now;
            }
            break;
         case 80:
            if (since > 800L) {
               map.tourSelectStroke();
               say("select stroke close: " + map.tourState());
               shot(mc, "32-select-chunks");
               map.tourReset();
               map.tourZoom(0.0625);
               next(now);
            }
            break;
         case 81:
            if (ready(since, 1500L, 40000L)) {
               map.tourSelectStroke();
               say("select stroke far: " + map.tourState());
               shot(mc, "33-select-regions");
               map.tourReset();
               map.tourZoom(16.0);
               step = 100;
               at = now;
            }
            break;
         case 60:
            if (since > 400L) {
               map.tourReset();
               if (!map.seedLayer().shown()) {
                  map.seedLayer().toggle();
               }

               next(now);
            }
            break;
         case 61:
            if (screen instanceof ChoiceCard warning) {
               if (since > 1000L) {
                  shot(mc, "30-seed-warning");
                  warning.accept();
                  next(now);
               }
            } else if (screen == map && map.seedLayer().shown() && since > 1000L) {
               say("seed map already allowed for this world");
               next(now);
            } else if (since > 10000L) {
               say("no seed map warning came up: " + (screen == null ? "none" : screen.getClass().getSimpleName()));
               step = 80;
               at = now;
            }
            break;
         case 62:
            if (screen == map && seedReady(since, 2500L, 60000L)) {
               shot(mc, "31-seed-map");
               map.tourZoom(0.125);
               next(now);
            }
            break;
         case 63:
            if (seedReady(since, 2500L, 60000L)) {
               shot(mc, "32-seed-far");
               map.seedCentre(-1889.0, -739.0);
               map.tourZoom(2.0);
               next(now);
            }
            break;
         case 64:
            if (seedReady(since, 2500L, 60000L)) {
               shot(mc, "33-seed-close");
               map.tourSeedPanel(true);
               next(now);
            }
            break;
         case 65:
            if (since > 600L) {
               shot(mc, "34-seed-menu");
               map.seedPanel().tourFeatures(true);
               next(now);
            }
            break;
         case 66:
            if (since > 800L) {
               shot(mc, "35-seed-types");
               map.seedPanel().tourFeatures(false);
               map.tourSeedPanel(false);
               map.seedLayer().findNearest("minecraft:village");
               next(now);
            }
            break;
         case 67:
            if (since > 1500L && seedReady(since, 1500L, 60000L)) {
               shot(mc, "36-seed-nearest");
               map.seedLayer().tourSlime();
               next(now);
            }
            break;
         case 68:
            if (seedReady(since, 2500L, 60000L)) {
               shot(mc, "37-seed-slime");
               map.seedLayer().tourCheck().whenComplete((text, error) -> say(error != null ? "seed check failed: " + error : text));
               next(now);
            }
            break;
         case 69:
            if (since > 9000L) {
               map.seedLayer().findNearest("minecraft:desert_well");
               next(now);
            }
            break;
         case 70:
            if (seedReady(since, 3000L, 60000L)) {
               shot(mc, "38-seed-desert-well");
               map.seedLayer().openTypes();
               next(now);
            }
            break;
         case 71:
            if (since > 800L) {
               shot(mc, "39-seed-types-grouped");
               map.tourSeedPanel(false);
               next(now);
            }
            break;
         case 72:
            if (since > 500L) {
               if (mc.player != null) {
                  map.seedCentre(mc.player.getX(), mc.player.getZ());
               }

               step = 80;
               at = now;
            }
            break;
         default:
            if (since > 1000L) {
               if (!inGameDone && ASKED.containsKey("ingame")) {
                  inGameDone = true;
                  step = 90;
                  at = now;
               } else {
                  finish(mc);
               }
            }
      }
   }

   private static boolean playing(Minecraft mc) {
      if (mc.player != null && Game.screen(mc) instanceof net.minecraft.client.gui.screens.PauseScreen && Game.screen(mc) != pauseScreen) {
         Game.open(mc, null);
      }

      return mc.player != null && mc.level != null && Game.screen(mc) == null && !Game.busy(mc);
   }

   private static boolean seedReady(long since, long least, long most) {
      if (since < least) {
         return false;
      } else if (map.seedLayer().settled() && map.settled()) {
         say("seed map ready after " + since + " ms: " + map.seedLayer().tourState());
         return true;
      } else if (since > most) {
         say("step " + step + " went on before the seed map was ready: " + map.seedLayer().tourState());
         return true;
      } else {
         return false;
      }
   }

   private static boolean ready(long since, long least, long most) {
      if (since < least) {
         return false;
      } else if (map.settled()) {
         return true;
      } else if (since > most) {
         say("step " + step + " went on without everything drawn: " + map.tourState() + "; " + map.tourWaiting());
         return true;
      } else {
         return false;
      }
   }

   private static boolean open(Minecraft mc, String key) {
      Path world = ASKED.get(key);
      if (world != null && !world.isAbsolute()) {
         world = Loader.gameDir().resolve("saves").resolve(world.toString());
      }

      if (world != null && Files.isDirectory(world)) {
         map = new MapScreen(title, world);
         Game.open(mc, map);
         say("opened " + key + " at " + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
         return true;
      } else {
         say("no world for " + key);
         return false;
      }
   }

   private static void next(long now) {
      step++;
      at = now;
   }

   private static SettingsScreen settings;

   private static PictureScreen card;
   private static final List<String> linkClicks = new ArrayList<>();
   private static int pictureRound;

   private static void pictureTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen && ++titleTicks >= 60) {
               int area = dev.chunkatlas.Settings.pictureArea();
               int scale = dev.chunkatlas.Settings.pictureScale();
               UNDO.add(() -> {
                  dev.chunkatlas.Settings.pictureArea(area);
                  dev.chunkatlas.Settings.pictureScale(scale);
                  MapScreen.tourLink = null;
               });
               dev.chunkatlas.Settings.pictureArea(1);
               dev.chunkatlas.Settings.pictureScale(2);
               MapScreen.tourLink = style -> linkClicks.add(dev.chunkatlas.port.Texts.openedFile(style));
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 3000L) {
               dev.chunkatlas.InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (map != null && ready(since, 3000L, 60000L)) {
               shot(mc, "map-2d");
               next(now);
            }
         }
         case 3 -> {
            if (since > 1000L) {
               map.tourOpenPicture();
               next(now);
            }
         }
         case 4 -> {
            if (screen instanceof PictureScreen c && since > 1500L) {
               card = c;
               say("card starts as " + c.tourView());
               if (pictureRound == 1) {
                  c.tourPick(1);
               }

               next(now);
            } else if (since > 20000L) {
               say("the card never opened");
               finish(mc);
            }
         }
         case 5 -> {
            if (since > 800L) {
               shot(mc, pictureRound == 0 ? "card-2d" : "card-3d");
               say("card: " + card.tourView() + ", size " + card.tourSize());
               next(now);
            }
         }
         case 6 -> {
            if (since > 800L) {
               card.tourGo();
               next(now);
            }
         }
         case 7 -> {
            if (screen == map && since > 1000L && map.tourIdle() && map.tourBanner() != null && map.tourBanner().startsWith("Saved") || since > 120000L) {
               say("banner: " + map.tourBanner());
               next(now);
            }
         }
         case 8 -> {
            if (since > 600L) {
               shot(mc, pictureRound == 0 ? "line-2d" : "line-3d");
               linkClicks.clear();
               say("click on the name: " + map.tourClickLink());
               say("the game was asked to open: " + linkClicks);
               pictureRound++;
               next(now);
            }
         }
         case 9 -> {
            if (since > 800L) {
               if (pictureRound == 1) {
                  step = 3;
                  at = now;
               } else {
                  dev.chunkatlas.Settings.mapLeans(true);
                  next(now);
               }
            }
         }
         case 10 -> {
            if (ready(since, 3000L, 60000L)) {
               shot(mc, "map-3d");
               next(now);
            }
         }
         case 11 -> {
            if (since > 800L) {
               map.onClose();
               next(now);
            }
         }
         case 12 -> {
            if (since > 1500L) {
               shot(mc, "chat");
               next(now);
            }
         }
         default -> finish(mc);
      }
   }

   private static void exportTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen && ++titleTicks >= 60) {
               title = screen;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               map.tourEdit(true);
               map.tourSelect(5, 3);
               next(now);
            }
         }
         case 2 -> {
            if (since > 600L) {
               map.tourExport("Tour clip", false);
               next(now);
            }
         }
         case 3, 4 -> {
            if (since > 500L && map.tourIdle()) {
               say("export " + (step == 3 ? "clip" : "world") + ": " + map.tourBanner());
               if (step == 3) {
                  map.tourExport("Tour world", true);
               } else {
                  listTree(ASKED.get("home").resolve("clips"));
                  listTree(ASKED.get("view").getParent().resolve("Tour world"));
                  shot(mc, "export-done");
                  map.tourCopyFrom();
               }

               next(now);
            } else if (since > 60000L) {
               say("export never finished: " + map.tourBanner());
               finish(mc);
            }
         }
         case 5 -> {
            if (since > 1500L) {
               shot(mc, "export-sources");
               boolean opened = screen instanceof CopyChunks.SourceScreen s && s.tourOpenFirstClip();
               say("clip in sources: " + opened);
               if (opened) {
                  map = (MapScreen)Game.screen(mc);
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 6 -> {
            if (ready(since, 1500L, 30000L)) {
               shot(mc, "export-clip-map");
               say("clip map: " + map.tourState());
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static SeedPreviewScreen preview;

   private static void pendingTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               dev.chunkatlas.Settings.editWithoutCheats(true);
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 3000L) {
               dev.chunkatlas.InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (map != null && ready(since, 2000L, 40000L)) {
               map.tourEdit(true);
               map.tourSelect(3, 2);
               map.tourDelete();
               next(now);
            }
         }
         case 3 -> {
            if (screen instanceof ConfirmEditScreen confirm && since > 1200L) {
               confirm.go();
               next(now);
            } else if (since > 30000L) {
               say("no confirm");
               finish(mc);
            }
         }
         case 4 -> {
            if (since > 1500L) {
               say("back on the map: " + (Game.screen(mc) == map) + ", waiting " + map.tourPending() + ", banner " + map.tourBanner());
               shot(mc, "pending-on-map");
               map.onClose();
               next(now);
            }
         }
         case 5 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 3000L) {
               say("back in the world after making the change");
               finish(mc);
            } else if (since > 120000L) {
               say("never came back: " + (Game.screen(mc) == null ? "no screen" : Game.screen(mc).getClass().getSimpleName()));
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static int lookAt;
   private static final Object[][] LOOK_SHOTS = {{"2x", 2.0, false}, {"8x", 8.0, false}, {"far", 0.25, false}, {"cave", 2.0, true}};

   private static void oneLookTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      List<String[]> looks = paintLooks();
      String[] edge = ASKED.get("edge").toString().split(",");
      dev.chunkatlas.minimap.Config c = dev.chunkatlas.minimap.Config.get();
      if (Game.screen(mc) instanceof ChoiceCard w) {
         w.accept();
      }

      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               String style = dev.chunkatlas.Settings.mapStyle();
               boolean leans = dev.chunkatlas.Settings.mapLeans();
               boolean under = dev.chunkatlas.Settings.undergroundCaves();
               int distance = mc.options.renderDistance().get();
               boolean seed = c.seedMap;
               boolean agreed = c.seedMapAgreed;
               boolean on = c.enabled;
               dev.chunkatlas.minimap.Config.Cave cave = c.cave;
               UNDO.add(() -> {
                  dev.chunkatlas.Settings.mapStyle(style);
                  dev.chunkatlas.Settings.mapLeans(leans);
                  dev.chunkatlas.Settings.undergroundCaves(under);
                  mc.options.renderDistance().set(distance);
                  c.seedMap = seed;
                  c.seedMapAgreed = agreed;
                  c.enabled = on;
                  c.cave = cave;
               });
               Game.createWorld(mc, t);
               next(now);
            }
         }
         case 1 -> {
            if (since > 3000L && Game.screen(mc) instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen s) {
               paintLook(looks.get(0));
               preview = new SeedPreviewScreen(s);
               Game.open(mc, preview);
               next(now);
            } else if (since > 30000L) {
               say("no Create New World screen");
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 3000L && preview.tourIdle() || since > 60000L) {
               shot(mc, "one-preview-" + looks.get(lookAt)[0]);
               lookAt += 2;
               if (lookAt < looks.size()) {
                  paintLook(looks.get(lookAt));
                  preview.mouseScrolled(preview.width / 2.0, preview.height / 2.0, 0, 1);
                  at = now;
               } else {
                  lookAt = 0;
                  Game.open(mc, title);
                  next(now);
               }
            }
         }
         case 3 -> {
            if (since > 2000L) {
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 4 -> {
            if (playing(mc) && since > 6000L) {
               mc.options.renderDistance().set(6);
               c.enabled = true;
               c.seedMap = true;
               c.seedMapAgreed = true;
               mc.player.connection.sendCommand("time set noon");
               mc.player.connection.sendCommand("gamemode spectator");
               mc.player.connection.sendCommand("tp @s " + edge[0] + " 130 " + edge[1]);
               paintLook(looks.get(0));
               next(now);
            } else if (since > 180000L) {
               finish(mc);
            }
         }
         case 5 -> {
            if (since > 15000L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            }
         }
         case 6 -> {
            if (since > 2000L && Game.screen(mc) instanceof MapScreen m) {
               map = m;
               if (!m.seedLayer().shown()) {
                  m.seedLayer().toggle();
               }

               next(now);
            } else if (since > 20000L) {
               say("the map did not open in game");
               finish(mc);
            }
         }
         case 7 -> {
            if (since > 1000L && Game.screen(mc) == map) {
               Object[] shot = LOOK_SHOTS[lookAt % LOOK_SHOTS.length];
               paintLook(looks.get(lookAt / LOOK_SHOTS.length));
               map.tourCave((boolean)shot[2] ? 30 : Integer.MIN_VALUE);
               map.centreOn(null, Double.parseDouble(edge[2]), Double.parseDouble(edge[3]), -1, -1);
               map.tourZoomTo((double)shot[1]);
               next(now);
            }
         }
         case 8 -> {
            if (since > 3000L && map.settled() && map.seedLayer().tourIdle() || since > 30000L) {
               shot(mc, "one-map-" + paintName(looks.get(lookAt / LOOK_SHOTS.length)) + "-" + LOOK_SHOTS[lookAt % LOOK_SHOTS.length][0]);
               if (++lookAt < looks.size() * LOOK_SHOTS.length) {
                  step = 7;
               } else {
                  lookAt = 0;
                  map.tourCave(Integer.MIN_VALUE);
                  map.onClose();
                  map = null;
                  next(now);
               }

               at = now;
            }
         }
         case 9 -> {
            if (since > 500L) {
               paintLook(looks.get(lookAt / 2 * 2));
               boolean cave = (lookAt & 1) == 1;
               dev.chunkatlas.Settings.undergroundCaves(cave);
               c.cave = cave ? dev.chunkatlas.minimap.Config.Cave.ALWAYS : dev.chunkatlas.minimap.Config.Cave.OFF;
               if (lookAt == 0 || cave != ((lookAt - 1 & 1) == 1)) {
                  mc.player.connection.sendCommand("tp @s " + edge[2] + (cave ? " 30 " : " 130 ") + edge[3]);
               }

               next(now);
            }
         }
         case 10 -> {
            if (since > 5000L && (dev.chunkatlas.minimap.Minimap.CACHE.seed().idle() || since > 40000L)) {
               shot(mc, "one-minimap-" + looks.get(lookAt / 2 * 2)[0] + ((lookAt & 1) == 1 ? "-cave" : ""));
               if (++lookAt < looks.size()) {
                  step = 9;
                  at = now;
               } else {
                  finish(mc);
               }
            }
         }
         default -> finish(mc);
      }
   }

   private static int airAt;
   private static volatile int[] airSpot;

   private static void airIds(String where, Iterable<String> dimensions) {
      StringBuilder b = new StringBuilder("air " + where + ":");
      for (String d : dimensions) {
         dev.chunkatlas.engine.LookColours c = dev.chunkatlas.GameColours.get().air(d);
         b.append(' ').append(d).append(' ').append(c == null ? "none" : Long.toHexString(c.id()));
      }

      say(b.toString());
   }

   private static void airTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      List<String[]> looks = paintLooks();
      String[] spots = ASKED.get("airtour").toString().split(";");
      String[] spot = spots[Math.min(airAt, spots.length - 1)].split(",");
      if (Game.screen(mc) instanceof ChoiceCard w) {
         w.accept();
      }

      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               String style = dev.chunkatlas.Settings.mapStyle();
               boolean leans = dev.chunkatlas.Settings.mapLeans();
               int distance = mc.options.renderDistance().get();
               UNDO.add(() -> {
                  dev.chunkatlas.Settings.mapStyle(style);
                  dev.chunkatlas.Settings.mapLeans(leans);
                  mc.options.renderDistance().set(distance);
               });
               airIds("at the title", List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"));
               dev.chunkatlas.MapStyles.reload();
               paintLook(looks.get(0));
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (playing(mc) && since > 6000L) {
               mc.options.renderDistance().set(12);
               List<String> all = new ArrayList<>();
               mc.getSingleplayerServer().getAllLevels().forEach(l -> all.add(Ids.of(l.dimension())));
               airIds("in game", all);
               next(now);
            } else if (since > 180000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            airSpot = null;
            lookAt = 0;
            net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
            server.execute(() -> {
               int x = Integer.parseInt(spot[3]);
               int z = Integer.parseInt(spot[4]);
               if (!spot[2].equals("-")) {
                  var found = server.getLevel(Ids.dimension(spot[1])).findClosestBiome3d(h -> h.unwrapKey().map(k -> Ids.of(k).equals(spot[2])).orElse(false),
                     new net.minecraft.core.BlockPos(x, 64, z), 6400, 32, 64);
                  say(spot[0] + ": " + (found == null ? "no " + spot[2] : spot[2] + " at " + found.getFirst()));
                  x = found == null ? x : found.getFirst().getX();
                  z = found == null ? z : found.getFirst().getZ();
               }

               for (String c : new String[]{"gamemode spectator @a", "execute in " + spot[1] + " as @a run tp @s " + x + " 120 " + z}) {
                  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c);
               }

               airSpot = new int[]{x, z};
            });
            if (ASKED.containsKey("aircommand")) {
               frameCommand(mc, ASKED.get("aircommand").toString());
            }

            next(now);
         }
         case 3 -> {
            if (since > 30000L && airSpot != null && playing(mc)) {
               airIds("in " + spot[1], List.of(Ids.of(mc.level.dimension())));
               next(now);
            } else if (since > 180000L) {
               say("never got to " + spot[0]);
               finish(mc);
            }
         }
         case 4 -> {
            if (lookAt >= looks.size()) {
               lookAt = 0;
               press(mc, "key.chunkatlas.open");
               next(now);
            } else if (since > 200L) {
               paintLook(looks.get(lookAt));
               step = 5;
               at = now;
            }
         }
         case 5 -> {
            if (Game.screen(mc) instanceof MapScreen m) {
               map = m;
               step = 6;
               at = now;
            } else if (lookAt == 0 && since > 20000L && Game.screen(mc) != null) {
               say("the map did not open in game");
               finish(mc);
            } else if (since > 5000L && Game.screen(mc) == null) {
               shot(mc, "air-" + spot[0] + "-minimap-" + looks.get(lookAt)[0].replace("my:", "my-"));
               lookAt += 2;
               step = 4;
               at = now;
            }
         }
         case 6 -> {
            if (since > 1000L && Game.screen(mc) == map) {
               paintLook(looks.get(lookAt));
               map.tourCave(spot[6].equals("-") ? Integer.MIN_VALUE : Integer.parseInt(spot[6]));
               map.centreOn(null, airSpot[0], airSpot[1], -1, -1);
               map.tourZoomTo(Double.parseDouble(spot[5]));
               next(now);
            }
         }
         case 7 -> {
            if (ready(since, 2500L, 60000L)) {
               shot(mc, "air-" + spot[0] + "-" + paintName(looks.get(lookAt)));
               if (++lookAt < looks.size()) {
                  step = 6;
                  at = now - 1000L;
               } else {
                  map.tourCave(Integer.MIN_VALUE);
                  map.onClose();
                  map = null;
                  next(now);
               }
            }
         }
         case 8 -> {
            if (since > 1000L) {
               if (++airAt < spots.length) {
                  step = 2;
                  at = now;
               } else {
                  finish(mc);
               }
            }
         }
         default -> finish(mc);
      }
   }

   private static void previewTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.createWorld(mc, t);
               next(now);
            }
         }
         case 1 -> {
            if (since > 3000L && screen instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen c) {
               shot(mc, "preview-create");
               preview = new SeedPreviewScreen(c);
               Game.open(mc, preview);
               next(now);
            } else if (since > 30000L) {
               say("no Create New World screen");
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 3000L && preview.tourIdle() || since > 60000L) {
               shot(mc, "preview-far");
               preview.mouseScrolled(preview.width / 2.0, preview.height / 2.0, 0, 1);
               preview.mouseScrolled(preview.width / 2.0, preview.height / 2.0, 0, 1);
               next(now);
            }
         }
         case 3 -> {
            if (since > 3000L && preview.tourIdle() || since > 60000L) {
               shot(mc, "preview-near");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static Boolean previewFeaturesSaved;
   private static dev.chunkatlas.seed.SeedCache previewCache;
   private static int previewMade;

   private static void previewFeaturesTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               previewFeaturesSaved = dev.chunkatlas.Settings.seedFeatures();
               dev.chunkatlas.Settings.seedFeatures(true);
               Game.createWorld(mc, t);
               next(now);
            }
         }
         case 1 -> {
            if (since > 3000L && screen instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen c) {
               c.getUiState().setSeed("4242");
               preview = new SeedPreviewScreen(c);
               Game.open(mc, preview);
               next(now);
            } else if (since > 30000L) {
               say("no Create New World screen");
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 3000L && preview.tourIdle() || since > 60000L) {
               preview.tourZoom(8.0);
               next(now);
            }
         }
         case 3 -> {
            if (since > 20000L) {
               shot(mc, "preview-features");
               previewMade = preview.tourCloseUps();
               dev.chunkatlas.Settings.seedFeatures(false);
               previewCache = preview.tourCache();
               next(now);
            }
         }
         case 4 -> {
            if (since > 4000L) {
               shot(mc, "preview-features-off");
               say("preview-features-off: jobs " + (previewCache == null ? 0 : previewCache.detailJobs()));
               next(now);
            }
         }
         case 5 -> {
            if (since > 3000L) {
               preview.onClose();
               next(now);
            }
         }
         case 6 -> {
            if (since > 3000L) {
               say("preview-features: close-ups made " + previewMade + ", jobs after close " + (previewCache == null ? 0 : previewCache.detailJobs()));
               dev.chunkatlas.Settings.seedFeatures(previewFeaturesSaved == null || previewFeaturesSaved);

               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void nbtTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               map.tourEdit(true);
               map.tourNbtHere();
               next(now);
            }
         }
         case 2 -> {
            if (since > 800L && screen instanceof NbtScreen n) {
               n.tourSet("InhabitedTime", "12000");
               next(now);
            } else if (since > 5000L) {
               say("no NBT editor: " + map.tourBanner());
               finish(mc);
            }
         }
         case 3 -> {
            if (since > 800L && screen instanceof NbtScreen n) {
               shot(mc, "nbt-editor");
               n.tourSave();
               next(now);
            }
         }
         case 4 -> {
            if (screen instanceof ConfirmEditScreen confirm) {
               if (since > 1000L) {
                  shot(mc, "nbt-confirm");
                  confirm.go();
                  next(now);
               }
            } else if (since > 30000L) {
               say("no confirm: " + map.tourBanner());
               finish(mc);
            }
         }
         case 5 -> {
            if (screen == map && ready(since, 1500L, 40000L)) {
               say("after: " + map.tourBanner());
               finish(mc);
            } else if (since > 60000L) {
               say("never came back");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void fieldsTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               map.tourZoom(2.0);
               map.tourEdit(true);
               map.tourSelect(4, 3);
               map.tourOpenFields();
               next(now);
            }
         }
         case 2 -> {
            if (since > 600L && screen instanceof FieldsScreen f0) {
               f0.tourTick("inhabited", "10");
               f0.tourTick("biome", "minecraft:mushroom_fields");
               f0.tourTick("structures", null);
               step = 22;
               at = now;
            }
         }
         case 22 -> {
            if (since > 800L) {
               shot(mc, "fields-screen");
               if (screen instanceof FieldsScreen f) {
                  f.onClose();
               }

               map.tourFields(new dev.chunkatlas.engine.ChunkFields.Changes(
                  null, 10L * 60L * 20L, null, null, "minecraft:mushroom_fields", null, null, null, true, false, false
               ));
               step = 3;
               at = now;
            }
         }
         case 3 -> {
            if (screen instanceof ConfirmEditScreen confirm) {
               if (since > 1200L) {
                  shot(mc, "fields-confirm");
                  confirm.go();
                  next(now);
               }
            } else if (since > 30000L) {
               say("no confirm: " + map.tourBanner());
               finish(mc);
            }
         }
         case 4 -> {
            if (screen == map && ready(since, 2000L, 40000L)) {
               say("after: " + map.tourState() + " banner " + map.tourBanner());
               map.tourEdit(false);
               map.tourStyle(dev.chunkatlas.engine.TileRenderer.BIOMES);
               next(now);
            } else if (since > 60000L) {
               say("never came back to the map");
               finish(mc);
            }
         }
         case 5 -> {
            if (ready(since, 2500L, 40000L)) {
               shot(mc, "fields-after-biomes");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static int walked;

   private static void toolsTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 3000L) {
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 150L) {
               var server = mc.getSingleplayerServer();
               var sp = server.getPlayerList().getPlayers().get(0);
               double a = walked * 0.12;
               double x = sp.getX() + Math.cos(a) * 6;
               double z = sp.getZ() + Math.sin(a) * 6;
               server.execute(() -> sp.teleportTo(x, sp.getY(), z));
               at = now;
               if (++walked >= 40) {
                  next(now);
               }
            }
         }
         case 3 -> {
            if (since > 2000L) {
               dev.chunkatlas.InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            }
         }
         case 4 -> {
            if (map != null && ready(since, 2000L, 40000L)) {
               map.tourZoom(1.0);
               map.tourMeasure(mc.player.getX() - 80, mc.player.getZ() - 60);
               next(now);
            }
         }
         case 5 -> {
            if (since > 1500L) {
               shot(mc, "tools-footsteps-measure");
               map.tourMeasure(Double.NaN, Double.NaN);
               map.tourUnreadable();
               next(now);
            }
         }
         case 6 -> {
            if (since > 1000L && map.tourIdle()) {
               say("unreadable: " + map.tourState() + " banner " + map.tourBanner());
               Game.open(mc, new SearchScreen(map, "minecraft:overworld", (x, z) -> {}));
               next(now);
            }
         }
         case 7 -> {
            if (since > 800L) {
               if (Game.screen(mc) instanceof SearchScreen s) {
                  s.tourType("-480 -350");
               }

               next(now);
            }
         }
         case 8 -> {
            if (since > 800L) {
               shot(mc, "tools-search");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void caveTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               map.tourZoom(2.0);
               next(now);
            }
         }
         case 2 -> {
            if (ready(since, 1500L, 40000L)) {
               shot(mc, "cave-surface");
               map.tourCave(40);
               next(now);
            }
         }
         case 3 -> {
            if (ready(since, 2000L, 60000L)) {
               shot(mc, "cave-y40");
               say("cave: " + map.tourState());
               map.tourStyle(dev.chunkatlas.engine.TileRenderer.SLICE);
               step = 30;
               at = now;
            }
         }
         case 30 -> {
            if (ready(since, 2000L, 60000L)) {
               shot(mc, "cave-slice");
               map.tourCave(Integer.MIN_VALUE);
               map.tourStyle(dev.chunkatlas.engine.TileRenderer.DRY);
               step = 4;
               at = now;
            }
         }
         case 4 -> {
            if (ready(since, 2500L, 60000L)) {
               shot(mc, "ocean-floor");
               map.tourStyle(dev.chunkatlas.engine.TileRenderer.DRY | dev.chunkatlas.engine.TileRenderer.CONTOURS);
               next(now);
            }
         }
         case 5 -> {
            if (ready(since, 2500L, 60000L)) {
               shot(mc, "contours");
               map.tourStyle(dev.chunkatlas.engine.TileRenderer.BIOMES);
               map.tourZoom(0.25);
               next(now);
            }
         }
         case 6 -> {
            if (ready(since, 2500L, 60000L)) {
               shot(mc, "biomes-border");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void caveRuleTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen && ++titleTicks >= 60) {
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 3000L) {
               mc.player.connection.sendCommand("spreadplayers -584 -146 0 6 false @s");
               next(now);
            } else if (since > 90000L) {
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 3000L) {
               dev.chunkatlas.InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            }
         }
         case 3 -> {
            if (map == null) {
               finish(mc);
            } else if (ready(since, 2000L, 30000L)) {
               if (!map.seedLayer().shown()) {
                  map.seedLayer().toggle();
               }

               map.tourZoom(0.25);
               map.tourZoom(0.5);
               map.tourPan(1284.0, 0.0);
               map.tourCave(200);
               next(now);
            }
         }
         case 4, 6 -> {
            if (since > 3000L && (map.seedLayer().tourIdle() || since > 60000L) && ready(since, 3000L, 60000L)) {
               int[] saved = map.tourSurface(300, -146);
               int[] seed = map.tourSurface(1280, -146);
               say("cave-rule: y " + (step == 4 ? 200 : 40) + " saved surface " + saved[0] + " of 20, seed surface " + seed[1] + " of 20"
                  + "; seed colours " + Integer.toHexString(map.seedLayer().tourPixel(1280, -146)) + " " + Integer.toHexString(map.seedLayer().tourPixel(1216, -178))
                  + " " + Integer.toHexString(map.seedLayer().tourPixel(1344, -114)));
               int drawn = 0;
               for (int i = 0; i < 400; i++) {
                  drawn += map.seedLayer().tourPixel(1030 + i % 20 * 25, -500 + i / 20 * 25) >>> 24 != 0 ? 1 : 0;
               }

               say("cave-rule: y " + (step == 4 ? 200 : 40) + " seed picture draws " + drawn + " of 400 points in r.2.-1");
               shot(mc, step == 4 ? "cave-rule-above" : "cave-rule-inside");
               if (step == 4) {
                  map.tourCave(40);
                  step = 6;
                  at = now;
               } else {
                  finish(mc);
               }
            }
         }
         default -> finish(mc);
      }
   }

   private static void cleanTour(Minecraft mc, String kind) {
      long now = System.currentTimeMillis();
      long since = now - at;
      if (Game.screen(mc) instanceof ChoiceCard w) {
         w.accept();
         return;
      }
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               dev.chunkatlas.Settings.gridMode(0);
               dev.chunkatlas.Settings.players(false);
               dev.chunkatlas.Settings.footsteps(false);
               dev.chunkatlas.Settings.portals(false);
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               map.tourHideControls(true);
               if (kind.equals("biome")) {
                  map.tourStyle(dev.chunkatlas.engine.TileRenderer.BIOMES);
               } else if (kind.equals("seed")) {
                  map.tourPan(12000, 0);
                  if (!map.seedLayer().shown()) {
                     map.seedLayer().toggle();
                  }
               } else if (kind.equals("cave") || kind.equals("slice")) {
                  map.tourCave(40);
                  if (kind.equals("slice")) {
                     map.tourStyle(dev.chunkatlas.engine.TileRenderer.SLICE);
                  }
               }

               map.tourZoom(2.0);
               next(now);
            }
         }
         case 2 -> {
            if (ready(since, 3000L, 60000L)) {
               shot(mc, kind + "-2");
               map.tourZoom(2.0);
               next(now);
            }
         }
         case 3 -> {
            if (ready(since, 3000L, 60000L)) {
               shot(mc, kind + "-4");
               map.tourZoom(0.25);
               next(now);
            }
         }
         case 4 -> {
            if (ready(since, 3500L, 60000L)) {
               shot(mc, kind + "-1");
               dev.chunkatlas.Settings.gridMode(3);
               dev.chunkatlas.Settings.players(true);
               dev.chunkatlas.Settings.footsteps(true);
               dev.chunkatlas.Settings.portals(true);
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void lookTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               dev.chunkatlas.Settings.mapStyle("classic");
               dev.chunkatlas.Settings.night(false);
               dev.chunkatlas.Settings.clearWater(true);
               dev.chunkatlas.GameColours g = dev.chunkatlas.GameColours.get();
               for (String b : new String[]{"minecraft:red_wool", "minecraft:grass_block", "minecraft:oak_leaves", "minecraft:birch_leaves", "minecraft:water",
                  "minecraft:short_grass", "minecraft:ice", "minecraft:sand", "minecraft:lava", "minecraft:glass", "minecraft:torch", "minecraft:snow"}) {
                  long l = g.look(b);
                  say("look " + b + " rgb " + Integer.toHexString(dev.chunkatlas.engine.Look.rgb(l)) + " fill " + dev.chunkatlas.engine.Look.fill(l) + " tint "
                     + dev.chunkatlas.engine.Look.tint(l) + " kinds " + Long.toHexString(l >>> 35 & 31));
               }

               say("tint plains grass " + Integer.toHexString(g.tint("minecraft:plains", 1)) + " swamp water " + Integer.toHexString(g.tint("minecraft:swamp", 3)));
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               map.tourZoom(2.0);
               next(now);
            }
         }
         case 2 -> {
            if (ready(since, 2500L, 60000L)) {
               shot(mc, "look-detailed");
               map.tourZoom(4.0);
               next(now);
            }
         }
         case 3 -> {
            if (ready(since, 2500L, 60000L)) {
               shot(mc, "look-close");
               map.tourZoom(0.125);
               next(now);
            }
         }
         case 4 -> {
            if (ready(since, 3500L, 60000L)) {
               shot(mc, "look-far");
               map.tourZoom(2.0);
               dev.chunkatlas.Settings.night(true);
               next(now);
            }
         }
         case 5 -> {
            if (ready(since, 3000L, 60000L)) {
               shot(mc, "look-night");
               dev.chunkatlas.Settings.night(false);
               dev.chunkatlas.Settings.clearWater(false);
               next(now);
            }
         }
         case 6 -> {
            if (ready(since, 3000L, 60000L)) {
               shot(mc, "look-solid");
               dev.chunkatlas.Settings.clearWater(true);
               dev.chunkatlas.Settings.mapStyle("vanilla");
               next(now);
            }
         }
         case 7 -> {
            if (ready(since, 3000L, 60000L)) {
               shot(mc, "look-vanilla");
               dev.chunkatlas.Settings.mapStyle("classic");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static final String[] LOOK_BIOMES = {"meadow", "flower_forest", "windswept_hills", "plains", "forest", "birch_forest", "taiga"};
   private static int lookIdx;
   private static int lookX;
   private static int lookZ;
   private static volatile String lookReply;

   private static void lookTour3(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      if (step >= 4 && step <= 5) {
         frameHold(mc);
      }

      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 3000L) {
               dev.chunkatlas.minimap.Config mini = dev.chunkatlas.minimap.Config.get();
               boolean enabled = mini.enabled;
               int shading = dev.chunkatlas.Settings.shading();
               boolean plants = dev.chunkatlas.Settings.plants();
               String style = dev.chunkatlas.Settings.mapStyle();
               int grid = dev.chunkatlas.Settings.gridMode();
               boolean players = dev.chunkatlas.Settings.players();
               boolean loaded = dev.chunkatlas.Settings.loadedChunks();
               boolean guarded = dev.chunkatlas.Settings.protectedShown();
               boolean portals = dev.chunkatlas.Settings.portals();
               boolean steps = dev.chunkatlas.Settings.footsteps();
               boolean mobs = dev.chunkatlas.Settings.mobs();
               boolean spawnable = dev.chunkatlas.Settings.spawnable();
               UNDO.add(() -> {
                  mini.enabled = enabled;
                  dev.chunkatlas.Settings.shading(shading);
                  dev.chunkatlas.Settings.plants(plants);
                  dev.chunkatlas.Settings.mapStyle(style);
                  dev.chunkatlas.Settings.gridMode(grid);
                  dev.chunkatlas.Settings.players(players);
                  dev.chunkatlas.Settings.loadedChunks(loaded);
                  dev.chunkatlas.Settings.protectedShown(guarded);
                  dev.chunkatlas.Settings.portals(portals);
                  dev.chunkatlas.Settings.footsteps(steps);
                  dev.chunkatlas.Settings.mobs(mobs);
                  dev.chunkatlas.Settings.spawnable(spawnable);
               });
               mini.enabled = false;
               dev.chunkatlas.Settings.mapStyle("classic");
               dev.chunkatlas.Settings.shading(1);
               dev.chunkatlas.Settings.plants(false);
               dev.chunkatlas.Settings.gridMode(0);
               dev.chunkatlas.Settings.players(false);
               dev.chunkatlas.Settings.loadedChunks(false);
               dev.chunkatlas.Settings.protectedShown(false);
               dev.chunkatlas.Settings.portals(false);
               dev.chunkatlas.Settings.footsteps(false);
               dev.chunkatlas.Settings.mobs(false);
               dev.chunkatlas.Settings.spawnable(false);
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (lookIdx >= LOOK_BIOMES.length) {
               say("look3: no area with plants and relief found");
               finish(mc);
            } else {
               lookReply = null;
               net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
               net.minecraft.commands.CommandSource sink = new net.minecraft.commands.CommandSource() {
                  @Override
                  public void sendSystemMessage(net.minecraft.network.chat.Component message) {
                     lookReply = message.getString();
                  }

                  @Override
                  public boolean acceptsSuccess() {
                     return true;
                  }

                  @Override
                  public boolean acceptsFailure() {
                     return true;
                  }

                  @Override
                  public boolean shouldInformAdmins() {
                     return false;
                  }
               };
               server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSource(sink), "locate biome minecraft:" + LOOK_BIOMES[lookIdx]));
               next(now);
            }
         }
         case 3 -> {
            String reply = lookReply;
            if (reply != null || since > 60000L) {
               java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\[(-?\\d+), (?:~|-?\\d+), (-?\\d+)\\]").matcher(reply == null ? "" : reply);
               if (m.find()) {
                  lookX = Integer.parseInt(m.group(1));
                  lookZ = Integer.parseInt(m.group(2));
                  say("look3: " + LOOK_BIOMES[lookIdx] + " at " + lookX + ", " + lookZ);
                  moveTo(mc, lookX, lookZ, true);
                  next(now);
               } else {
                  say("look3: no " + LOOK_BIOMES[lookIdx] + " found: " + reply);
                  lookIdx++;
                  step = 2;
                  at = now;
               }
            }
         }
         case 4 -> {
            if (since > 2500L && Math.abs(mc.player.getX() - lookX) < 8.0 && Math.abs(mc.player.getZ() - lookZ) < 8.0) {
               int pcx = mc.player.getBlockX() >> 4;
               int pcz = mc.player.getBlockZ() >> 4;
               boolean all = true;
               for (int cz = pcz - 4; cz <= pcz + 4 && all; cz++) {
                  for (int cx = pcx - 4; cx <= pcx + 4 && all; cx++) {
                     all = mc.level.getChunkSource().getChunkNow(cx, cz) != null;
                  }
               }

               if (all || since > 40000L) {
                  int[] counted = plantColumns(mc);
                  boolean good = all && counted[0] * 100 >= counted[1] * 3 && counted[3] - counted[2] >= 20;
                  say("look3: " + LOOK_BIOMES[lookIdx] + (good ? " used" : " too flat or too bare") + ": plants drawn " + counted[0] + " of " + counted[1] + " columns");
                  say("look3: height range " + counted[2] + " to " + counted[3]);
                  if (good) {
                     next(now);
                  } else {
                     lookIdx++;
                     step = 2;
                     at = now;
                  }
               }
            } else if (since > 40000L) {
               say("look3: the player did not arrive at " + lookX + ", " + lookZ);
               lookIdx++;
               step = 2;
               at = now;
            }
         }
         case 5 -> {
            if (since > 1000L) {
               dev.chunkatlas.InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               if (map != null) {
                  map.tourHideControls(true);
                  map.tourZoomTo(4.0);
               }

               next(now);
            }
         }
         case 6 -> {
            if (map != null && ready(since, 6000L, 60000L)) {
               shot(mc, "look-1-old");
               dev.chunkatlas.Settings.shading(3);
               dev.chunkatlas.Settings.plants(true);
               next(now);
            } else if (map == null) {
               finish(mc);
            }
         }
         case 7 -> {
            if (ready(since, 5000L, 60000L)) {
               shot(mc, "look-2-new-default");
               dev.chunkatlas.Settings.shading(2);
               next(now);
            }
         }
         case 8 -> {
            if (ready(since, 5000L, 60000L)) {
               shot(mc, "look-3-strong");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static final double[] PAINT_ZOOMS = {0.5, 1.0, 2.0, 4.0};
   private static int paintAt;
   private static long paintLand;
   private static long paintStart;

   private static List<String[]> paintLooks() {
      List<String[]> out = new ArrayList<>();
      for (String id : (ASKED.containsKey("paintstyles") ? ASKED.get("paintstyles").toString() : String.join(",", dev.chunkatlas.engine.Style.SHIPPED)).split(",")) {
         out.add(new String[]{id, "2"});
         out.add(new String[]{id, "3"});
      }

      return out;
   }

   private static List<String[]> lightLooks() {
      if (!ASKED.containsKey("paintstyles")) {
         ASKED.put("paintstyles", Path.of("golden"));
      }

      return paintLooks();
   }

   private static void paintLook(String[] look) {
      dev.chunkatlas.Settings.mapStyle(look[0]);
      dev.chunkatlas.Settings.mapLeans(look[1].equals("3"));
   }

   private static String paintName(String[] look) {
      return look[0].replace("my:", "my-") + "-" + look[1] + "d";
   }

   private static boolean paintOpen(Minecraft mc, long now, long since) {
      if (step == 0) {
         if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
            title = t;
            String style = dev.chunkatlas.Settings.mapStyle();
            boolean leans = dev.chunkatlas.Settings.mapLeans();
            boolean motion = dev.chunkatlas.Settings.motion();
            int live = dev.chunkatlas.Settings.liveLight();
            boolean clouds = dev.chunkatlas.Settings.clouds();
            UNDO.add(() -> {
               dev.chunkatlas.Settings.liveLight(live);
               switches(true);
               dev.chunkatlas.Settings.clouds(clouds);
               dev.chunkatlas.Settings.reset("look.time");
               LiveLight.tourSecond = -1.0;
               LiveLight.tourNoSky = false;
               dev.chunkatlas.Settings.mapStyle(style);
               dev.chunkatlas.Settings.mapLeans(leans);
               dev.chunkatlas.Settings.motion(motion);
               WaterMotion.tourStep = -1;
            });
            dev.chunkatlas.Settings.motion(!ASKED.containsKey("paintstill"));
            if (ASKED.containsKey("lightmuch")) {
               dev.chunkatlas.Settings.liveLight(Integer.parseInt(ASKED.get("lightmuch").toString()));
            }

            dev.chunkatlas.Settings.clouds(!ASKED.containsKey("lightnoclouds"));
            LiveLight.tourNoSky = ASKED.containsKey("lightnosky");
            paintLook(paintLooks().get(0));
            if (open(mc, "view")) {
               next(now);
            } else {
               finish(mc);
            }
         }
      } else if (step == 1 && ready(since, 1500L, 60000L)) {
         String dim = ASKED.containsKey("paintdim") ? ASKED.get("paintdim").toString() : null;
         String[] spot = ASKED.containsKey("paintat") ? ASKED.get("paintat").toString().split(",") : null;
         if (dim != null && !dim.equals(map.seedDimension())) {
            map.tourShow(dim);
            at = now;
         } else {
            if (spot != null) {
               map.centreOn(null, Double.parseDouble(spot[0]), Double.parseDouble(spot[1]), -1, -1);
            }

            next(now);
         }
      }

      return step >= 2;
   }

   private static void paintTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      List<String[]> looks = paintLooks();
      if (!paintOpen(mc, now, since)) {
         return;
      }

      if (step == 2) {
         if (paintAt >= looks.size() * PAINT_ZOOMS.length) {
            finish(mc);
            return;
         }

         paintLook(looks.get(paintAt / PAINT_ZOOMS.length));
         map.tourZoomTo(PAINT_ZOOMS[paintAt % PAINT_ZOOMS.length]);
         next(now);
      } else if (ready(since, 700L, 90000L)) {
         String name = (ASKED.containsKey("paintname") ? ASKED.get("paintname") + "-" : "") + paintName(looks.get(paintAt / PAINT_ZOOMS.length));
         shot(mc, "paint-" + name + "-" + new String[]{"1to2", "1x", "2x", "4x"}[paintAt % PAINT_ZOOMS.length]);
         paintAt++;
         step = 2;
         at = now;
      }
   }

   private static final int[] WATER_STEPS = {0, 5, 10, 255};

   private static void waterTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      List<String[]> looks = paintLooks();
      if (!paintOpen(mc, now, since)) {
         return;
      }

      String[] spots = ASKED.get("watertour").toString().split(";");
      int moment = step - 4;
      if (step == 2) {
         if (paintAt >= looks.size() * spots.length) {
            finish(mc);
            return;
         }

         waterGo(looks.get(paintAt / spots.length), spots[paintAt % spots.length]);
         WaterMotion.tourStep = WATER_STEPS[0];
         next(now);
      } else if (step == 3) {
         if (ready(since, 2500L, 90000L)) {
            next(now);
         }
      } else if (since > 600L) {
         boolean still = moment == WATER_STEPS.length;
         shot(mc, "water-" + spots[paintAt % spots.length].split(",")[0] + "-" + paintName(looks.get(paintAt / spots.length)) + "-" + (still ? "still" : moment + 1));
         if (still) {
            dev.chunkatlas.Settings.motion(true);
            paintAt++;
            step = 2;
            at = now;
         } else {
            if (moment + 1 == WATER_STEPS.length) {
               dev.chunkatlas.Settings.motion(false);
            } else {
               WaterMotion.tourStep = WATER_STEPS[moment + 1];
            }

            next(now);
         }
      }
   }

   private static void waterGo(String[] look, String spot) {
      String[] s = spot.split(",");
      paintLook(look);
      map.centreOn(null, Double.parseDouble(s[1]), Double.parseDouble(s[2]), -1, -1);
      map.tourZoomTo(Double.parseDouble(s[3]));
   }

   private static void waterTimes(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      List<String[]> looks = paintLooks();
      if (!paintOpen(mc, now, since)) {
         return;
      }

      unthrottle(mc);
      String[] spots = ASKED.get("watertimes").toString().split(";");
      int round = (step - 4) / 2;
      boolean on = (round & 1) == 1;
      if (step == 2) {
         if (paintAt >= looks.size() * spots.length) {
            finish(mc);
            return;
         }

         waterGo(looks.get(paintAt / spots.length), spots[paintAt % spots.length]);
         WaterMotion.tourStep = 7;
         dev.chunkatlas.Settings.motion(true);
         next(now);
      } else if (step == 3) {
         if (ready(since, 2500L, 90000L)) {
            dev.chunkatlas.Settings.motion(false);
            next(now);
         }
      } else if ((step & 1) == 0) {
         if (ready(since, 1500L, 90000L)) {
            WaterMotion.tourSpent = 0L;
            framesStart();
            next(now);
         }
      } else if (since > 4000L) {
         String frames = framesStop();
         say(String.format(java.util.Locale.ROOT, "water: %s %s motion %s: %s, drawing it %.4f ms a frame, %d regions", spots[paintAt % spots.length],
            paintName(looks.get(paintAt / spots.length)), on ? "on" : "off", frames, WaterMotion.tourSpent / 1.0E6 / Math.max(1, frameCount), map.tourTiles()[0]));
         if (round == 5) {
            paintAt++;
            step = 2;
            at = now;
         } else {
            dev.chunkatlas.Settings.motion(!on);
            next(now);
         }
      }
   }

   private static void lightTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      List<String[]> looks = lightLooks();
      if (step == 0 && ASKED.containsKey("weatheroff") && dev.chunkatlas.GameWeather.tourHour < 0.0) {
         weatherUndo();
      }

      if (!paintOpen(mc, now, since)) {
         return;
      }

      String[] spots = ASKED.get("lighttour").toString().split(";");
      String[] hours = (ASKED.containsKey("lighthours") ? ASKED.get("lighthours").toString() : "18,0,6.7,12.5").split(",");
      int one = hours.length + 1;
      String then = ASKED.containsKey("lightthen") ? ASKED.get("lightthen").toString() : null;
      if (step == 2) {
         if (paintAt >= looks.size() * spots.length) {
            finish(mc);
            return;
         }

         map.tourCave(ASKED.containsKey("lightcave") ? Integer.parseInt(ASKED.get("lightcave").toString()) : Integer.MIN_VALUE);
         waterGo(looks.get(paintAt / spots.length), spots[paintAt % spots.length]);
         next(now);
      } else if (step == 3) {
         if (ready(since, 2500L, 120000L)) {
            liveHour(hours[0], 20.0);
            if (then != null) {
               dev.chunkatlas.Settings.liveLight(Integer.parseInt(ASKED.get("lightmuch").toString()));
            }

            next(now);
         }
      } else if (since > 800L) {
         int moment = step - 4;
         String look = looks.size() == 1 ? "" : paintName(looks.get(paintAt / spots.length)) + "-";
         shot(mc, "live-" + look + spots[paintAt % spots.length].split(",")[0] + "-" + (moment < hours.length ? hours[moment] : hours[0] + "-later"));
         if (moment + 1 < one) {
            liveHour(moment + 1 < hours.length ? hours[moment + 1] : hours[0], moment + 1 < hours.length || then != null ? 20.0
               : 20.0 + (ASKED.containsKey("lightlater") ? Double.parseDouble(ASKED.get("lightlater").toString()) : 3.0));
            if (moment + 1 >= hours.length && then != null) {
               dev.chunkatlas.Settings.liveLight(Integer.parseInt(then));
            }

            next(now);
         } else {
            paintAt++;
            step = 2;
            at = now;
         }
      }
   }

   private static List<String> edges() {
      return ASKED.containsKey("edgekinds") ? List.of(ASKED.get("edgekinds").toString().split(",")) : UiThemes.edges().stream().map(dev.chunkatlas.theme.ThemeFiles.Named::id).toList();
   }

   private static void edgeSet(String id) {
      dev.chunkatlas.Settings.mapEdge(id.equals("look") ? "" : id);
   }

   private static void edgeUndo() {
      if (ASKED.containsKey("edgecolour")) {
         dev.chunkatlas.Settings.edgeColour(Integer.parseInt(ASKED.get("edgecolour").toString(), 16));
      }

      UNDO.add(() -> {
         dev.chunkatlas.Settings.reset("map.edge", "map.edge_colour", "map.edge_in_edit");
         MapEdge.tourTimes = 1;
         MapEdge.tourRain = -1.0;
      });
   }

   private static void edgeTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      if (step >= 900) {
         edgeSettings(mc, now, since);
         return;
      }

      List<String[]> looks = new ArrayList<>(lightLooks());
      if (ASKED.containsKey("edgeviews")) {
         looks.removeIf(l -> !ASKED.get("edgeviews").toString().contains(l[1]));
      }

      if (step == 0) {
         edgeUndo();
      }

      if (!paintOpen(mc, now, since)) {
         return;
      }

      String[] spots = ASKED.get("edgetour").toString().split(";");
      List<String> edges = edges();
      if (step == 2) {
         if (paintAt >= looks.size() * spots.length) {
            if (ASKED.containsKey("edgesettings")) {
               settings = new SettingsScreen(map);
               map.tourOver(settings);
               settings.tourSearch("edge");
               step = 900;
               at = now;
            } else {
               finish(mc);
            }

            return;
         }

         waterGo(looks.get(paintAt / spots.length), spots[paintAt % spots.length]);
         liveHour(ASKED.containsKey("lighthours") ? ASKED.get("lighthours").toString() : "12.5", 20.0);
         MapEdge.tourRain = ASKED.containsKey("edgerain") ? Double.parseDouble(ASKED.get("edgerain").toString()) : -1.0;
         if (ASKED.containsKey("edgeedit")) {
            dev.chunkatlas.Settings.edgeInEdit(ASKED.get("edgeedit").toString().equals("same"));
            map.tourEdit(true);
         }

         edgeSet(edges.get(0));
         next(now);
      } else if (step == 3 ? ready(since, 2500L, 120000L) : since > 500L && (map.tourEdge() || since > 10000L)) {
         if (step == 3) {
            next(now);
            return;
         }

         int e = step - 4;
         shot(mc, "edge-" + spots[paintAt % spots.length].split(",")[0] + "-" + paintName(looks.get(paintAt / spots.length)) + "-" + edges.get(e));
         if (e + 1 < edges.size()) {
            edgeSet(edges.get(e + 1));
            next(now);
         } else {
            paintAt++;
            step = 2;
            at = now;
         }
      }
   }

   private static void edgeSettings(Minecraft mc, long now, long since) {
      if (step == 900 && since > 1500L) {
         shot(mc, "edge-settings");
         settings.tourOpenChoice();
         next(now);
      } else if (step == 901 && since > 1000L) {
         shot(mc, "edge-settings-list");
         next(now);
      } else if (step == 902 && since > 500L) {
         finish(mc);
      }
   }

   private static void edgeTimes(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      List<String[]> looks = new ArrayList<>(lightLooks());
      looks.removeIf(l -> !l[1].equals("3"));
      if (step == 0) {
         edgeUndo();
      }

      if (!paintOpen(mc, now, since)) {
         return;
      }

      unthrottle(mc);
      String[] spots = ASKED.get("edgetimes").toString().split(";");
      List<String> edges = edges();
      int round = (step - 4) / 2;
      if (step == 2) {
         if (paintAt >= looks.size() * spots.length) {
            finish(mc);
            return;
         }

         waterGo(looks.get(paintAt / spots.length), spots[paintAt % spots.length]);
         liveHour("12.5", 20.0);
         edgeSet(edges.get(0));
         next(now);
      } else if (step == 3) {
         if (ready(since, 2500L, 120000L)) {
            next(now);
         }
      } else if ((step & 1) == 0) {
         edgeSet(edges.get(round / 3));
         MapEdge.tourTimes = new int[]{1, 30, 60}[round % 3];
         if (since > 1500L && (map.tourEdge() || since > 10000L)) {
            MapEdge.tourSpent = 0L;
            framesStart();
            next(now);
         }
      } else if (since > 3000L) {
         double mean = 0.0;
         for (int i = 0; i < frameCount; i++) {
            mean += FRAMES[i] / frameCount;
         }

         String frames = framesStop();
         say(String.format(java.util.Locale.ROOT, "edge: %s %s %s %dx: mean %.3f ms, %s, render thread %.4f ms a frame, %d regions", paintName(looks.get(paintAt / spots.length)),
            spots[paintAt % spots.length].split(",")[0], edges.get(round / 3), MapEdge.tourTimes, mean, frames, MapEdge.tourSpent / 1.0E6 / Math.max(1, frameCount), map.tourTiles()[0]));
         if (round + 1 == edges.size() * 3) {
            MapEdge.tourTimes = 1;
            paintAt++;
            step = 2;
            at = now;
         } else {
            next(now);
         }
      }
   }

   private static final String[] MOVES = {"rain", "thunder", "flashes", "fog", "lava", "particles", "fireflies"};

   private static void weather(double hour, double rain, double thunder, long time) {
      dev.chunkatlas.GameWeather.tour = new dev.chunkatlas.engine.Weather.Now(rain, thunder, time, rain);
      dev.chunkatlas.GameWeather.tourHour = hour;
   }

   private static void weatherUndo() {
      dev.chunkatlas.GameWeather.tourHour = 12.0;
      UNDO.add(() -> {
         dev.chunkatlas.GameWeather.tour = null;
         dev.chunkatlas.GameWeather.tourHour = -1.0;
         LiveLight.tourTimes = 1;
         for (String m : MOVES) {
            dev.chunkatlas.Settings.moves(m, true);
         }
      });
      for (String m : MOVES) {
         dev.chunkatlas.Settings.moves(m, !ASKED.containsKey("weatheroff"));
      }
   }

   private static void weatherTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      List<String[]> looks = lightLooks();
      if (step == 0 && dev.chunkatlas.GameWeather.tourHour < 0.0) {
         weatherUndo();
      }

      if (!paintOpen(mc, now, since)) {
         return;
      }

      String[] spots = ASKED.get("weathertour").toString().split(";");
      if (step == 2) {
         if (paintAt >= looks.size() * spots.length) {
            finish(mc);
            return;
         }

         String spot = spots[paintAt % spots.length];
         String[] s = spot.split(",");
         waterGo(looks.get(paintAt / spots.length), spot);
         liveHour(s[4], Double.parseDouble(s[8]));
         weather(Double.parseDouble(s[4]), Double.parseDouble(s[5]), Double.parseDouble(s[6]), Long.parseLong(s[7]));
         next(now);
      } else if (ready(since, 3000L, 120000L)) {
         shot(mc, "weather-" + paintName(looks.get(paintAt / spots.length)) + "-" + spots[paintAt % spots.length].split(",")[0]);
         paintAt++;
         step = 2;
         at = now;
      }
   }

   private static void weatherTimes(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      List<String[]> looks = lightLooks();
      if (step == 0 && dev.chunkatlas.GameWeather.tourHour < 0.0) {
         weatherUndo();
      }

      if (!paintOpen(mc, now, since)) {
         return;
      }

      unthrottle(mc);
      String[] spots = ASKED.get("weathertimes").toString().split(";");
      int round = (step - 3) / 2;
      if (step == 2) {
         if (paintAt >= looks.size() * spots.length) {
            finish(mc);
            return;
         }

         waterGo(looks.get(paintAt / spots.length), spots[paintAt % spots.length]);
         liveHour("12.5", -1.0);
         next(now);
      } else if ((step & 1) == 1) {
         int kind = round % 3;
         weather(12.5, kind == 0 ? 0.0 : 1.0, kind == 2 ? 1.0 : 0.0, Long.parseLong(ASKED.get("weatherbolt").toString()));
         LiveLight.tourTimes = new int[]{1, 30, 60}[round / 3 % 3];
         if (ready(since, 2500L, 120000L)) {
            LiveLight.tourSpent = 0L;
            MapWeather.tourSpent = 0L;
            framesStart();
            next(now);
         }
      } else if (since > 4000L) {
         double mean = 0.0;
         for (int i = 0; i < frameCount; i++) {
            mean += FRAMES[i] / frameCount;
         }

         int count = Math.max(1, frameCount);
         String frames = framesStop();
         say(String.format(java.util.Locale.ROOT, "weather: %s %s %s %dx: mean %.2f ms, %s, render thread %.4f ms a frame, %d regions", paintName(looks.get(paintAt / spots.length)),
            spots[paintAt % spots.length].split(",")[0], new String[]{"fair", "rain", "lightning"}[round % 3], LiveLight.tourTimes, mean, frames, MapWeather.tourSpent / 1.0E6 / count, map.tourTiles()[0]));
         if (round == 17) {
            paintAt++;
            step = 2;
            at = now;
         } else {
            next(now);
         }
      }
   }

   private static void lightExport(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      if (step == 0) {
         ASKED.put("paintstyles", Path.of("golden"));
      }

      if (!paintOpen(mc, now, since)) {
         return;
      }

      String spot = ASKED.get("lightexport").toString();
      if (step == 2) {
         waterGo(new String[]{"golden", "3"}, spot);
         next(now);
      } else if (step == 3) {
         if (ready(since, 2500L, 120000L)) {
            liveHour(ASKED.containsKey("lighthours") ? ASKED.get("lighthours").toString() : "18", 20.0);
            map.tourEdit(true);
            map.tourSelect(5, 3);
            next(now);
         }
      } else if (step == 4) {
         if (since > 1500L) {
            map.tourOpenExport();
            next(now);
         }
      } else if (since > 2500L) {
         shot(mc, "live-export-" + spot.split(",")[0]);
         finish(mc);
      }
   }

   private static void lightSettings(Minecraft mc) {
      long now = System.currentTimeMillis();
      if (step == 0) {
         if (Game.screen(mc) instanceof TitleScreen t && ++titleTicks > 40) {
            settings = new SettingsScreen(t);
            Game.open(mc, settings);
            settings.tourTab(SettingsScreen.MAP);
            next(now);
         }
      } else if (now - at > 1500L) {
         shot(mc, "live-settings-" + step);
         if (step >= 5) {
            finish(mc);
         } else {
            settings.tourScroll(step * 100);
            next(now);
         }
      }
   }

   private static boolean traced() {
      return dev.chunkatlas.Settings.quality() == 0 || LightTrace.tourTries >= dev.chunkatlas.engine.LightTries.MOST;
   }

   private static void traceTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      if (!ASKED.containsKey("paintstyles")) {
         ASKED.put("paintstyles", Path.of(ASKED.get("tracetour").toString().split(",")[0]));
         int quality = dev.chunkatlas.Settings.quality();
         UNDO.add(() -> dev.chunkatlas.Settings.quality(quality));
      }

      if (!paintOpen(mc, now, since)) {
         return;
      }

      String[] all = ASKED.get("tracetour").toString().split(";");
      double zoom = Double.parseDouble(ASKED.containsKey("tracezoom") ? ASKED.get("tracezoom").toString() : "2");
      String[] spot = ASKED.get("paintat").toString().split(",");
      int one = paintAt < all.length ? paintAt : 0;
      String[] what = all[one].split(",");
      if (step == 2) {
         paintLook(what);
         dev.chunkatlas.Settings.quality(Integer.parseInt(what[2]));
         liveHour(what[3], 20.0);
         map.tourZoomTo(what.length > 4 ? Double.parseDouble(what[4]) : zoom);
         LightTrace.tourPixels = 0L;
         next(now);
      } else if (step == 3) {
         if (ready(since, 1500L, 120000L) && (traced() || since > 100000L)) {
            say("trace: " + all[one] + " done after " + since + " ms, " + LightTrace.tourPixels + " pixels tried, " + LightTrace.tourTries + " tries");
            shot(mc, "trace-" + all[one].replace("my:", "my-").replace(',', '-'));
            paintAt++;
            if (paintAt < all.length) {
               step = 2;
               at = now;
            } else {
               next(now);
            }
         }
      } else if (step == 4) {
         if (since > 1000L) {
            paintLook(what);
            dev.chunkatlas.Settings.quality(Integer.parseInt(what[2]));
            liveHour(what[3], 20.0);
            Game.open(mc, title);
            open(mc, "view");
            next(now);
         }
      } else if (step == 5) {
         map.centreOn(null, Double.parseDouble(spot[0]), Double.parseDouble(spot[1]), -1, -1);
         map.tourZoomTo(zoom);
         if (since > 500L) {
            shot(mc, "trace-after-half-a-second");
            say("trace: " + since + " ms after the map was opened, " + LightTrace.tourTries + " tries, " + map.tourState());
            next(now);
         }
      } else if (step == 6) {
         if (ready(since, 0L, 120000L)) {
            say("trace: land all there after " + (since + 500L) + " ms, " + LightTrace.tourTries + " tries");
            next(now);
         }
      } else if (step == 7) {
         if (since > 500L) {
            say("trace: half a second later " + LightTrace.tourTries + " tries");
            shot(mc, "trace-half-a-second-after-the-land");
            unthrottle(mc);
            next(now);
         }
      } else {
         int round = (step - 8) / 4;
         int part = (step - 8) % 4;
         if (step >= 32) {
            LiveLight.tourTimes = 1;
            finish(mc);
         } else if (round >= 3) {
            int more = step - 20;
            if (more < 12 && (more & 1) == 0) {
               dev.chunkatlas.Settings.quality(more / 4);
               LiveLight.tourTimes = since > 200L && traced() ? 30 + (more >> 1 & 1) * 30 : 1;
               if (LiveLight.tourTimes > 1 && since > 1500L) {
                  framesStart();
                  next(now);
               }
            } else if (more < 12 && since > 4000L) {
               double mean = 0.0;
               for (int i = 0; i < frameCount; i++) {
                  mean += FRAMES[i] / frameCount;
               }

               say(String.format(java.util.Locale.ROOT, "trace: quality %d drawn %d times: mean %.2f ms, %s", more / 4, LiveLight.tourTimes, mean, framesStop()));
               next(now);
            }
         } else if (part == 0) {
            if (since < 100L) {
               dev.chunkatlas.Settings.quality(0);
               LiveLight.tourMoving = true;
               map.tourZoomTo(1.0);
            } else if (ready(since, 2500L, 120000L)) {
               dev.chunkatlas.Settings.quality(round);
               LightTrace.tourTries = 0;
               LightTrace.tourPixels = 0L;
               LightTrace.tourCard = 0L;
               framesStart();
               next(now);
            }
         } else if (part == 1 || part == 3) {
            if (part == 1 ? since > 2000L && (traced() || since > 100000L) : since > 4000L) {
               double mean = 0.0;
               for (int i = 0; i < frameCount; i++) {
                  mean += FRAMES[i] / frameCount;
               }

               say(String.format(java.util.Locale.ROOT, "trace: %s quality %d %s in %d ms: mean %.2f ms, %s, %d pixels tried, card %.0f ms where timed, %d tries, %d regions, %s", what[0], round,
                  part == 1 ? "building" : "after", since, mean, framesStop(), LightTrace.tourPixels, LightTrace.tourCard / 1.0E6, LightTrace.tourTries, map.tourTiles()[0], map.tourHeld()));
               next(now);
            }
         } else if (since > 1000L) {
            framesStart();
            next(now);
         }
      }
   }

   private static void liveHour(String hour, double second) {
      dev.chunkatlas.Settings.liveTime((int)Math.round(Double.parseDouble(hour) * 10.0));
      LiveLight.tourSecond = second;
   }

   private static void lightTimes(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      List<String[]> looks = lightLooks();
      if (!paintOpen(mc, now, since)) {
         return;
      }

      unthrottle(mc);
      String[] spots = ASKED.get("lighttimes").toString().split(";");
      int round = (step - 4) / 2;
      if (step == 2) {
         if (paintAt >= looks.size() * spots.length) {
            finish(mc);
            return;
         }

         waterGo(looks.get(paintAt / spots.length), spots[paintAt % spots.length]);
         next(now);
      } else if (step == 3) {
         if (ready(since, 2500L, 120000L)) {
            timed(0);
            next(now);
         }
      } else if ((step & 1) == 0) {
         if (ready(since, 2000L, 120000L)) {
            LiveLight.tourSpent = 0L;
            LiveLight.tourSuns = 0;
            framesStart();
            next(now);
         }
      } else if (since > 4000L) {
         double mean = 0.0;
         for (int i = 0; i < frameCount; i++) {
            mean += FRAMES[i] / frameCount;
         }

         String frames = framesStop();
         say(String.format(java.util.Locale.ROOT, "live: %s %s %s %dx: mean %.2f ms, %s, render thread %.4f ms a frame, sun worked out %d times, %d regions, %s", paintName(looks.get(paintAt / spots.length)), spots[paintAt % spots.length].split(",")[0],
            ASKED.containsKey("lightswitches") ? round % 2 == 0 ? "switches off" : "switches on" : new String[]{"bare", "off", "low", "high"}[LIVE_MUCH[round % 10]], LiveLight.tourTimes, mean, frames, LiveLight.tourSpent / 1.0E6 / Math.max(1, frameCount), LiveLight.tourSuns, map.tourTiles()[0], map.tourHeld()));
         if (round == (ASKED.containsKey("lightswitches") ? 7 : 19)) {
            timed(0);
            LiveLight.tourTimes = 1;
            paintAt++;
            step = 2;
            at = now;
         } else {
            timed((round + 1) % 10);
            next(now);
         }
      }
   }

   private static final int[] LIVE_MUCH = {0, 1, 2, 3, 1, 1, 2, 2, 3, 3};

   private static void timed(int round) {
      if (!ASKED.containsKey("lightswitches")) {
         liveMuch(round);
         return;
      }

      LiveLight.tourTimes = (round & 2) == 0 ? 30 : 60;
      switches(round % 2 == 1);
   }

   private static void switches(boolean on) {
      dev.chunkatlas.Settings.clouds(on);
      dev.chunkatlas.Settings.cloudShadows(on);
      dev.chunkatlas.Settings.waves(on);
      dev.chunkatlas.Settings.shoreLines(on);
      dev.chunkatlas.Settings.shimmer(on);
   }

   private static void liveMuch(int round) {
      LiveLight.tourBare = round == 0;
      LiveLight.tourMoving = true;
      LiveLight.tourTimes = round < 4 ? 1 : 30 + (round & 1) * 30;
      dev.chunkatlas.Settings.liveLight(round == 0 ? 1 : LIVE_MUCH[round] - 1);
   }

   private static void paintFile(String name, String text) {
      try {
         Path folder = dev.chunkatlas.ChunkAtlas.settingsDir().resolve("styles");
         Files.createDirectories(folder);
         if (text == null) {
            Files.deleteIfExists(folder.resolve(name));
         } else {
            Files.writeString(folder.resolve(name), text);
         }
      } catch (IOException e) {
         say("can't write " + name + ": " + e);
      }
   }

   private static void paintFiles(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               String style = dev.chunkatlas.Settings.mapStyle();
               UNDO.add(() -> {
                  dev.chunkatlas.Settings.mapStyle(style);
                  paintFile("tour.json", null);
                  paintFile("broken.json", null);
               });
               paintFile("tour.json", "{\"lean\": 0.5, \"map-tops\": 1, \"shadows\": 1}");
               paintFile("broken.json", "{\"lean\": ");
               dev.chunkatlas.Settings.mapStyle("my:tour");
               dev.chunkatlas.Settings.mapLeans(true);
               open(mc, "view");
               next(now);
            }
         }
         case 1, 3 -> {
            if (ready(since, 2000L, 60000L)) {
               say("files: " + dev.chunkatlas.MapStyles.ids() + " " + map.tourPainted());
               shot(mc, step == 1 ? "file-before" : "file-after");
               next(now);
            }
         }
         case 2 -> {
            if (since > 1000L) {
               Game.open(mc, title);
               paintFile("tour.json", "{\"lean\": 0.25, \"map-tops\": 1, \"shadows\": 0}");
               open(mc, "view");
               next(now);
            }
         }
         default -> finish(mc);
      }
   }

   private static int[] checkBlock;
   private static double[] checkSpot;
   private static final String[] CHECK_VIEWS = {"night", "cave", "slice", "ocean-floor", "biomes", "height", "depth", "time-played", "surface"};

   private static void paintChecks(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      int view = step >= 20 && step < 60 ? (step - 20) / 2 : -1;
      if (view >= 0 && view < CHECK_VIEWS.length) {
         if ((step & 1) == 0) {
            map.tourStyle(0);
            switch (view) {
               case 0 -> dev.chunkatlas.Settings.night(true);
               case 1 -> {
                  dev.chunkatlas.Settings.night(false);
                  map.tourCave(40);
               }
               case 2 -> map.tourStyle(dev.chunkatlas.engine.TileRenderer.SLICE);
               case 3 -> {
                  map.tourCave(Integer.MIN_VALUE);
                  map.tourStyle(dev.chunkatlas.engine.TileRenderer.DRY);
               }
               case 4 -> map.tourColourBy(dev.chunkatlas.engine.TileRenderer.BIOMES);
               case 5 -> map.tourColourBy(dev.chunkatlas.engine.TileRenderer.HEIGHTMAP);
               case 6 -> map.tourColourBy(dev.chunkatlas.engine.TileRenderer.DEPTHMAP);
               case 7 -> {
                  map.tourColourBy(0);
                  map.tourView(1);
               }
               default -> map.tourView(0);
            }

            next(now);
         } else if (ready(since, 1500L, 60000L)) {
            say("check: view " + CHECK_VIEWS[view] + ": " + map.tourPainted());
            shot(mc, "check-view-" + CHECK_VIEWS[view]);
            next(now);
         }

         return;
      }

      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               boolean night = dev.chunkatlas.Settings.night();
               UNDO.add(() -> dev.chunkatlas.Settings.night(night));
               dev.chunkatlas.Settings.night(false);
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 6000L) {
               for (int[] d : new int[][]{{24, 0, -16}, {-30, 30, 10}}) {
                  dev.chunkatlas.minimap.waypoint.Waypoint w = new dev.chunkatlas.minimap.waypoint.Waypoint(d[1] == 0 ? "Ground" : "High", mc.player.getBlockX() + d[0],
                     mc.player.getBlockY() + d[1], mc.player.getBlockZ() + d[2], Ids.of(mc.level.dimension()));
                  w.colour = d[1] == 0 ? "red" : "blue";
                  dev.chunkatlas.minimap.waypoint.Waypoints.add(w);
               }

               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               server.execute(() -> {
                  for (String c : new String[]{"cow ~8 ~ ~6", "sheep ~-8 ~ ~6", "pig ~ ~ ~-9"}) {
                     server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "execute at @p run summon minecraft:" + c + " {NoAI:1b,PersistenceRequired:1b}");
                  }
               });
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 2000L) {
               InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            }
         }
         case 3 -> {
            if (map == null) {
               finish(mc);
            } else if (ready(since, 2000L, 60000L)) {
               map.tourGoToPlayer();
               map.tourZoomTo(2.0);
               next(now);
            }
         }
         case 4 -> {
            if (ready(since, 2500L, 60000L)) {
               int asked = 0;
               int wrong = 0;
               for (int y = 40; y < map.height - 20; y += 7) {
                  for (int x = 20; x < map.width - 20; x += 7) {
                     int[] b = map.tourBlockAt(x, y);
                     int[] back = map.tourBlockAt(map.tourScreenX(b[0] + 0.5), map.tourGroundY(b[0], b[1]));
                     asked++;
                     wrong += back[0] != b[0] || back[1] != b[1] ? 1 : 0;
                  }
               }

               say("check: " + map.tourPainted() + "; there and back " + wrong + " wrong of " + asked + " spots; under the mouse: " + map.tourHover(map.width / 2, map.height / 3));
               shot(mc, "check-marks");
               checkSpot = new double[]{map.width * 0.3, map.height * 0.35};
               checkBlock = map.tourBlockAt(checkSpot[0], checkSpot[1]);
               map.tourScroll(checkSpot[0], checkSpot[1], 2.0);
               next(now);
            }
         }
         case 5 -> {
            if (ready(since, 2000L, 60000L)) {
               int[] b = map.tourBlockAt(checkSpot[0], checkSpot[1]);
               say("check: zoom to the mouse kept block " + checkBlock[0] + "," + checkBlock[1] + " at " + b[0] + "," + b[1]);
               map.tourScroll(checkSpot[0], checkSpot[1], -2.0);
               map.tourMeasure(mc.player.getX() - 60, mc.player.getZ() - 20);
               map.tourContext();
               next(now);
            }
         }
         case 6 -> {
            if (ready(since, 1500L, 60000L)) {
               shot(mc, "check-menu");
               map.tourCloseMenu();
               map.tourMeasure(Double.NaN, 0);
               map.tourTryEdit();
               map.tourPickBox(-1, -1, 1, 1);
               next(now);
            }
         }
         case 7 -> {
            if (ready(since, 1500L, 60000L)) {
               int[] mid = map.tourMiddleChunk();
               int[] b = map.tourBlockAt(map.width / 2.0, map.height / 2.0);
               say("check: Edit mode " + map.tourPainted() + ", " + map.tourState() + "; middle chunk " + mid[0] + "," + mid[1] + " block " + b[0] + "," + b[1]);
               shot(mc, "check-edit");
               map.tourReset();
               map.tourEdit(false);
               next(now);
            }
         }
         case 8 -> {
            if (ready(since, 1500L, 60000L)) {
               say("check: back from Edit mode " + map.tourPainted());
               shot(mc, "check-after-edit");
               step = 20;
               at = now;
            }
         }
         case 38 -> {
            map.tourShow("minecraft:the_nether");
            next(now);
         }
         case 39 -> {
            if (ready(since, 3000L, 60000L)) {
               say("check: nether " + map.tourPainted());
               shot(mc, "check-nether");
               map.tourShow("minecraft:overworld");
               next(now);
            }
         }
         case 40 -> {
            if (ready(since, 3000L, 60000L)) {
               say("check: overworld again " + map.tourPainted());
               map.tourPicture();
               next(now);
            }
         }
         case 41 -> {
            if (since > 2000L && map.tourIdle() || since > 60000L) {
               say("check: picture " + map.tourState());
               checkBlock = map.tourBlockAt(map.width * 0.6, map.height * 0.4);
               map.tourTeleport(checkBlock[0], checkBlock[1]);
               next(now);
            }
         }
         case 42 -> {
            if (since > 5000L) {
               say("check: teleport to " + checkBlock[0] + "," + checkBlock[1] + " went to " + mc.player.blockPosition().toShortString());
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void paintTimes(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      List<String[]> looks = paintLooks();
      if (!paintOpen(mc, now, since)) {
         return;
      }

      unthrottle(mc);
      int cases = looks.size() * 2;
      int one = paintAt % cases;
      String name = paintName(looks.get(one / 2)) + " " + (one % 2 + 1) + "x";
      switch (step) {
         case 2 -> {
            if (paintAt >= cases * 2) {
               finish(mc);
               return;
            }

            paintLook(looks.get(one / 2));
            map.tourZoomTo(one % 2 + 1.0);
            next(now);
         }
         case 3 -> {
            if (ready(since, 600L, 90000L)) {
               next(now);
            }
         }
         case 4, 7 -> {
            map.tourCold(step == 4);
            paintLand = 0L;
            paintStart = System.nanoTime();
            framesStart();
            next(now);
         }
         case 5, 8 -> {
            paintLand = Math.max(paintLand, map.tourLandBytes());
            int[] s = map.tourTiles();
            if (s[0] > 0 && s[2] == s[0] || since > 90000L) {
               long ms = (System.nanoTime() - paintStart) / 1_000_000L;
               String frames = framesStop();
               if (paintAt >= cases) {
                  say("times: " + name + (step == 5 ? " cold " : " disk ") + ms + " ms, " + s[0] + " regions, land " + (paintLand >> 20) + " MB; filling: " + frames);
               }

               next(now);
            }
         }
         case 6 -> {
            if (ready(since, 500L, 90000L)) {
               next(now);
            }
         }
         case 9 -> {
            if (ready(since, 500L, 90000L)) {
               framesStart();
               next(now);
            }
         }
         case 10 -> {
            if (since > 3000L) {
               String frames = framesStop();
               if (paintAt >= cases) {
                  say("times: " + name + " at rest: " + frames);
               }

               paintAt++;
               step = 2;
               at = now;
            }
         }
         default -> finish(mc);
      }
   }

   private static int[] plantColumns(Minecraft mc) {
      dev.chunkatlas.LiveColumns columns = new dev.chunkatlas.LiveColumns();
      int[] top = new int[256];
      int[] cover = new int[256];
      short[] height = new short[256];
      byte[] depth = new byte[256];
      short[] biome = new short[256];
      byte[] light = new byte[256];
      int minY = dev.chunkatlas.port.Heights.min(mc.level);
      int pcx = mc.player.getBlockX() >> 4;
      int pcz = mc.player.getBlockZ() >> 4;
      int[] n = {0, 0, Integer.MAX_VALUE, Integer.MIN_VALUE};
      for (int cz = pcz - 2; cz <= pcz + 2; cz++) {
         for (int cx = pcx - 4; cx <= pcx + 4; cx++) {
            net.minecraft.world.level.chunk.LevelChunk chunk = mc.level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) {
               continue;
            }

            for (int i = 0; i < 256; i++) {
               int top0 = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, i & 15, i >> 4);
               if (columns.scan(mc.level, chunk, i & 15, i >> 4, top0, minY, i, top, cover, height, depth, biome, light)) {
                  n[1]++;
                  n[2] = Math.min(n[2], height[i]);
                  n[3] = Math.max(n[3], height[i]);
                  if ((top[i] & dev.chunkatlas.engine.Surface.PLANT) != 0) {
                     n[0]++;
                  }
               }
            }
         }
      }

      return n;
   }

   private static long speedStart;
   private static boolean speedAny;
   private static boolean speedIndex;

   private static void speedTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 20) {
               title = t;
               map = new MapScreen(t, Path.of(ASKED.get("view").toString()));
               Game.open(mc, map);
               speedStart = now;
               next(now);
            }
         }
         case 1, 3 -> {
            int[] s = map.tourTiles();
            if (s[0] > 0 && !speedIndex) {
               speedIndex = true;
               say("index ready in " + (now - speedStart) + " ms");
            }

            if (s[0] > 0 && !speedAny && s[1] == s[0]) {
               speedAny = true;
               say("screen filled in " + (now - speedStart) + " ms (" + s[0] + " regions)");
            }

            if (s[0] > 0 && s[2] == s[0]) {
               say("all sharp in " + (now - speedStart) + " ms (" + s[0] + " regions)");
               shot(mc, step == 1 ? "speed-far" : "speed-near");
               if (step == 1) {
                  map.tourZoom(4.0);
                  speedStart = now;
                  speedAny = false;
                  next(now);
               } else {
                  finish(mc);
               }
            } else if (now - at > 120000L) {
               say("not sharp after 2 min: " + java.util.Arrays.toString(s));
               finish(mc);
            }
         }
         case 2 -> next(now);
         default -> {
         }
      }
   }

   private static dev.chunkatlas.LooksTour looks;

   private static void looksTour(Minecraft mc) {
      if (looks == null) {
         if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen && ++titleTicks >= 20) {
            looks = new dev.chunkatlas.LooksTour(ASKED.get("looks"), DevTour::say);
         }
      } else if (looks.done()) {
         finish(mc);
      }
   }

   private static long kStart;
   private static boolean kShown;

   private static void kTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1, 4 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 8000L) {
               press(mc, "key.chunkatlas.open");
               kStart = now;
               kShown = false;
               next(now);
            } else if (Game.screen(mc) != null && since > 2000L && !(Game.screen(mc) instanceof MapScreen)) {
               Game.open(mc, null);
            }
         }
         case 2, 5 -> {
            if (Game.screen(mc) instanceof MapScreen m) {
               int[] s = m.tourTiles();
               if (!kShown && s[0] > 0 && s[1] == s[0]) {
                  kShown = true;
                  say((step == 2 ? "first" : "second") + " K: map showing in " + (now - kStart) + " ms");
               }

               if (s[0] > 0 && s[2] == s[0]) {
                  say((step == 2 ? "first" : "second") + " K: sharp in " + (now - kStart) + " ms");
                  next(now);
               }
            }

            if (now - kStart > 30000L) {
               say("K: not ready after 30 s");
               next(now);
            }
         }
         case 3 -> {
            Game.open(mc, null);
            next(now);
         }
         default -> finish(mc);
      }
   }

   private static final String[] FRAME_RUNS = {"off", "on", "detailed"};
   private static final int FRAME_LAP = 1200;
   private static int frameTick;
   private static double frameX;
   private static double frameY;
   private static double frameZ;
   private static boolean frameEntered;
   private static boolean frameWasEnabled;
   private static String frameWasStyle;

   private static void frameTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      dev.chunkatlas.minimap.Config cfg = dev.chunkatlas.minimap.Config.get();
      if (step >= 10 && step < 10 + FRAME_RUNS.length * 3) {
         int run = (step - 10) / 3;
         String name = FRAME_RUNS[run];
         switch ((step - 10) % 3) {
            case 0 -> {
               if (!frameEntered) {
                  frameEntered = true;
                  cfg.enabled = run > 0;
                  dev.chunkatlas.Settings.mapStyle(run == 2 ? "classic" : "vanilla");
                  frameTick = 0;
                  frameCommand(mc, String.format(java.util.Locale.ROOT, "tp @p %.1f %.1f %.1f -90 25", frameX, frameY, frameZ));
                  say("frametour run=" + name + " minimap=" + cfg.enabled + " style=" + dev.chunkatlas.Settings.mapStyle());
               } else if (since > 5000L) {
                  frameEntered = false;
                  dev.chunkatlas.Perf.start();
                  next(now);
               }

               frameHold(mc);
            }
            case 1 -> {
               frameHold(mc);
               if (since > 10000L) {
                  dev.chunkatlas.Perf.stop();
                  for (String line : dev.chunkatlas.Perf.report("still-" + name)) {
                     say(line);
                  }

                  dev.chunkatlas.Perf.start();
                  next(now);
               }
            }
            default -> {
               if (frameFly(mc)) {
                  dev.chunkatlas.Perf.stop();
                  for (String line : dev.chunkatlas.Perf.report("fly-" + name)) {
                     say(line);
                  }

                  say("frametour state run=" + name + " scanner: " + dev.chunkatlas.ChunkScanner.stats() + "; minimap: "
                     + dev.chunkatlas.minimap.Minimap.CACHE.size() + " tiles; " + dev.chunkatlas.minimap.Minimap.CACHE.far().stats());
                  step = run + 1 < FRAME_RUNS.length ? step + 1 : 30;
                  at = now;
               }
            }
         }

         return;
      }

      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && mc.getSingleplayerServer() != null && Game.screen(mc) == null && since > 8000L) {
               frameCommand(mc, "gamemode creative @a");
               frameCommand(mc, "time set noon");
               frameCommand(mc, "weather clear");
               Game.unthrottled(mc);
               frameWasEnabled = cfg.enabled;
               frameWasStyle = dev.chunkatlas.Settings.mapStyle();
               String[] spot = ASKED.containsKey("frameat") ? ASKED.get("frameat").toString().split(",") : null;
               frameX = spot == null ? mc.player.getX() : Double.parseDouble(spot[0]);
               frameZ = spot == null ? mc.player.getZ() : Double.parseDouble(spot[1]);
               frameY = Math.max(mc.player.getY() + 40.0, 140.0);
               cfg.enabled = true;
               dev.chunkatlas.Settings.mapStyle("vanilla");
               frameTick = 0;
               say(String.format(java.util.Locale.ROOT, "frametour setup render_distance=%d gui_scale=%d window=%dx%d minimap_size=%s zoom=%.2f shape=%s north_lock=%b start=%.0f,%.0f,%.0f",
                  mc.options.getEffectiveRenderDistance(), Math.round(mc.getWindow().getGuiScale()), mc.getWindow().getWidth(), mc.getWindow().getHeight(), cfg.size,
                  dev.chunkatlas.minimap.Config.ZOOMS[cfg.zoom], cfg.shape, cfg.northLock, frameX, frameY, frameZ));
               next(now);
            } else if (Game.screen(mc) != null && since > 2000L && !(Game.screen(mc) instanceof MapScreen)) {
               Game.open(mc, null);
            }
         }
         case 2 -> {
            if (frameFly(mc)) {
               say("frametour warm-up lap done");
               frameEntered = false;
               step = 10;
               at = now;
            }
         }
         case 30, 33 -> {
            frameHold(mc);
            if (Game.screen(mc) == null && since > 3000L) {
               press(mc, "key.chunkatlas.open");
               kStart = now;
               kShown = false;
               next(now);
            }
         }
         case 31, 34 -> {
            String which = step == 31 ? "first" : "second";
            if (Game.screen(mc) instanceof MapScreen m) {
               int[] s = m.tourTiles();
               if (!kShown && s[0] > 0 && s[1] == s[0]) {
                  kShown = true;
                  say("frametour K run=" + which + " showing_ms=" + (now - kStart));
               }

               if (s[0] > 0 && s[2] == s[0]) {
                  say("frametour K run=" + which + " sharp_ms=" + (now - kStart));
                  next(now);
               }
            }

            if (now - kStart > 30000L) {
               say("frametour K run=" + which + " not ready after 30 s");
               next(now);
            }
         }
         case 32 -> {
            Game.open(mc, null);
            next(now);
         }
         default -> {
            cfg.enabled = frameWasEnabled;
            dev.chunkatlas.Settings.mapStyle(frameWasStyle);
            finish(mc);
         }
      }
   }

   private static final long COMPARE_SEED = 4242L;

   private static void compareTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      String name = ASKED.get("comparetour").toString();
      dev.chunkatlas.minimap.Config cfg = dev.chunkatlas.minimap.Config.get();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.createFreshLevel(mc, "compare-world", COMPARE_SEED, t);
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && mc.getSingleplayerServer() != null && Game.screen(mc) == null && since > 25000L) {
               frameCommand(mc, "gamemode creative @a");
               frameCommand(mc, "time set noon");
               frameCommand(mc, "gamerule doDaylightCycle false");
               frameCommand(mc, "gamerule doWeatherCycle false");
               frameCommand(mc, "weather clear");
               Game.unthrottled(mc);
               boolean ours = name.equals("ours");
               cfg.enabled = ours;
               cfg.radar = ours;
               cfg.waypointsInWorld = ours;
               dev.chunkatlas.Settings.footsteps(ours);
               frameX = mc.player.getX();
               frameZ = mc.player.getZ();
               frameY = Math.max(mc.player.getY() + 40.0, 140.0);
               frameTick = 0;
               say(String.format(java.util.Locale.ROOT, "compare setup run=%s seed=%d render_distance=%d gui_scale=%d window=%dx%d fps_cap_off=%b vsync=%b time=noon weather=clear"
                  + " minimap=%b radar=%b footsteps=%b waypoints_in_world=%b xaero_minimap=%b xaero_worldmap=%b start=%.0f,%.0f,%.0f",
                  name, COMPARE_SEED, mc.options.getEffectiveRenderDistance(), Math.round(mc.getWindow().getGuiScale()), mc.getWindow().getWidth(), mc.getWindow().getHeight(),
                  mc.options.framerateLimit().get() >= net.minecraft.client.Options.UNLIMITED_FRAMERATE_CUTOFF, mc.options.enableVsync().get(),
                  cfg.enabled, cfg.radar, dev.chunkatlas.Settings.footsteps(), cfg.waypointsInWorld,
                  Loader.loaded("xaerominimap"), Loader.loaded("xaeroworldmap"), frameX, frameY, frameZ));
               next(now);
            } else if (Game.screen(mc) != null && since > 4000L && mc.level != null) {
               Game.open(mc, null);
            }
         }
         case 2 -> {
            if (frameFly(mc)) {
               say("compare warm-up lap done");
               frameCommand(mc, String.format(java.util.Locale.ROOT, "tp @p %.1f %.1f %.1f -90 25", frameX, frameY, frameZ));
               next(now);
            }
         }
         case 3 -> {
            frameHold(mc);
            if (since > 5000L) {
               dev.chunkatlas.Perf.start();
               next(now);
            }
         }
         case 4 -> {
            frameHold(mc);
            if (since > 15000L) {
               dev.chunkatlas.Perf.stop();
               say(dev.chunkatlas.Perf.compareFrames(name, "still"));
               frameTick = 0;
               dev.chunkatlas.Perf.start();
               next(now);
            }
         }
         case 5 -> {
            if (frameFly(mc)) {
               dev.chunkatlas.Perf.stop();
               say(dev.chunkatlas.Perf.compareFrames(name, "fly"));
               Runtime rt = Runtime.getRuntime();
               long used = (rt.totalMemory() - rt.freeMemory()) >> 20;
               System.gc();
               long after = (rt.totalMemory() - rt.freeMemory()) >> 20;
               say("compare memory run=" + name + " used_mb=" + used + " after_gc_mb=" + after);
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static final class Cost {
      private static final com.sun.management.ThreadMXBean BEAN = (com.sun.management.ThreadMXBean)java.lang.management.ManagementFactory.getThreadMXBean();
      private final Map<Long, long[]> threads = new HashMap<>();
      private final Map<Long, String> names = new HashMap<>();
      private final long from = System.nanoTime();
      private final int[] looks = new int[3];
      private volatile boolean over;

      Cost(Minecraft mc) {
         this.read();
         Thread client = Thread.currentThread();
         Thread server = mc.getSingleplayerServer() == null ? null : mc.getSingleplayerServer().getRunningThread();
         Thread t = new Thread(() -> {
            for (int n = 0; !this.over; n++) {
               this.looks[0]++;
               this.looks[1] += ours(client) ? 1 : 0;
               this.looks[2] += server != null && ours(server) ? 1 : 0;
               if (n % 40 == 39) {
                  this.read();
               }

               try {
                  Thread.sleep(5L);
               } catch (InterruptedException e) {
                  return;
               }
            }
         }, "tour cost");
         t.setDaemon(true);
         t.start();
      }

      private static boolean ours(Thread t) {
         boolean ours = false;
         for (StackTraceElement e : t.getStackTrace()) {
            if (e.getClassName().contains("DevTour")) {
               return false;
            }

            ours |= e.getClassName().startsWith("dev.chunkatlas.");
         }

         return ours;
      }

      private synchronized void read() {
         long[] ids = BEAN.getAllThreadIds();
         long[] cpu = BEAN.getThreadCpuTime(ids);
         for (int i = 0; i < ids.length; i++) {
            String name = this.names.get(ids[i]);
            if (name == null) {
               java.lang.management.ThreadInfo f = BEAN.getThreadInfo(ids[i]);
               name = f == null ? "" : f.getThreadName().startsWith("World map") ? "map" : f.getThreadName().startsWith("Chunk Atlas minimap") ? "minimap"
                  : f.getThreadName().startsWith("Chunk Atlas") ? "other" : "";
               this.names.put(ids[i], name);
               this.threads.put(ids[i], new long[]{this.looks[0] == 0 ? cpu[i] : 0L, cpu[i]});
            }

            if (cpu[i] >= 0L) {
               this.threads.get(ids[i])[1] = cpu[i];
            }
         }
      }

      String stop() {
         this.over = true;
         this.read();
         double s = (System.nanoTime() - this.from) / 1.0E9;
         StringBuilder b = new StringBuilder(String.format(java.util.Locale.ROOT, "%.1f s;", s));
         for (String group : new String[]{"map", "minimap", "other"}) {
            long ns = 0L;
            for (Map.Entry<Long, long[]> e : this.threads.entrySet()) {
               ns += this.names.get(e.getKey()).equals(group) ? e.getValue()[1] - e.getValue()[0] : 0L;
            }

            b.append(String.format(java.util.Locale.ROOT, " %s %.0f ms (%.1f a second),", group, ns / 1.0E6, ns / 1.0E6 / s));
         }

         return b.append(String.format(java.util.Locale.ROOT, " of the client's thread %.1f ms a second, of the server's %.1f", 1000.0 * this.looks[1] / Math.max(1, this.looks[0]),
            1000.0 * this.looks[2] / Math.max(1, this.looks[0]))).toString();
      }
   }

   private static final int COST_LEG = 3000;
   private static Cost cost;
   private static int costTick;
   private static long costSharp;
   private static long costShown;
   private static int costVisit;
   private static long[] costRead;

   private static void costFly(Minecraft mc) {
      String[] land = ASKED.get("costland").toString().split(",");
      int way = costTick++ * 3 / 2;
      int leg = way / COST_LEG;
      int on = way % COST_LEG;
      frameHold(mc);
      mc.player.setPos(Double.parseDouble(land[0]) + leg * 400, 200.0, Double.parseDouble(land[1]) + (leg % 2 == 0 ? on : COST_LEG - on));
      mc.player.setYRot(leg % 2 == 0 ? 0.0F : 180.0F);
      mc.player.setXRot(25.0F);
   }

   private static boolean costLook(Minecraft mc, long now, String name) {
      if (!(Game.screen(mc) instanceof MapScreen m)) {
         return false;
      }

      String[] view = ASKED.get("costview").toString().split(",");
      if (cost == null) {
         map = m;
         if (m.tourTiles()[0] == 0 && now - at < 60000L) {
            return false;
         }

         cost = new Cost(mc);
         costShown = 0L;
         costSharp = 0L;
         costTick = 0;
         at = now;
      }

      if (now - at < 1000L) {
         m.centreOn(null, Double.parseDouble(view[0]), Double.parseDouble(view[1]), -1, -1);
         m.tourZoomTo(Double.parseDouble(view[2]));
         return false;
      }

      int[] s = m.tourTiles();
      costShown = costShown == 0L && s[1] == s[0] ? now - at : costShown;
      costSharp = costSharp == 0L && s[2] == s[0] ? now - at : costSharp;
      costTick = m.settled() ? costTick + 1 : 0;
      if (now - at < 3000L || costTick < 40 && now - at < 300000L) {
         return false;
      }

      say("cost: " + name + ": " + s[0] + " regions, all shown " + costShown + " ms, all sharp " + costSharp + " ms" + (costTick < 40 ? ", not at rest" : "") + ", counts "
         + java.util.Arrays.toString(m.tourCounts()) + "; " + cost.stop());
      cost = null;
      return true;
   }

   private static void towerTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      String[] looks = ASKED.get("towertour").toString().split(",");
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               String style = dev.chunkatlas.Settings.mapStyle();
               boolean leans = dev.chunkatlas.Settings.mapLeans();
               UNDO.add(() -> {
                  dev.chunkatlas.Settings.mapStyle(style);
                  dev.chunkatlas.Settings.mapLeans(leans);
                  dev.chunkatlas.Settings.reset("look.time");
                  LiveLight.tourSecond = -1.0;
                  LiveLight.tourNoSky = false;
               });
               LiveLight.tourNoSky = true;
               MapScreen.tourKeepRunning = true;
               UNDO.add(() -> MapScreen.tourKeepRunning = false);
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (playing(mc) && since > 15000L) {
               frameCommand(mc, "gamemode creative @a");
               frameCommand(mc, "execute as @a at @s positioned over motion_blocking run tp @s ~ ~ ~");
               paintAt = 0;
               next(now);
            } else if (since > 300000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (since < 4000L) {
               return;
            }

            paintLook(new String[]{looks[paintAt], "3"});
            liveHour("18", 20.0);
            if (paintAt == 0) {
               dev.chunkatlas.InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
            }

            next(now);
         }
         case 3 -> {
            if (map == null) {
               say("the map didn't open");
               finish(mc);
            } else if (ready(since, 12000L, 90000L)) {
               map.centreOn(null, mc.player.getX(), mc.player.getZ(), -1, -1);
               map.tourZoomTo(4.0);
               next(now);
            }
         }
         case 4 -> {
            if (ready(since, 4000L, 60000L)) {
               shot(mc, "tower-" + looks[paintAt] + "-1-before");
               towerBlocks(mc, "minecraft:red_concrete");
               next(now);
            }
         }
         case 5, 6 -> {
            towerShown(now);
            if (since > 3000L) {
               shot(mc, "tower-" + looks[paintAt] + (step == 5 ? "-2-put-up" : "-3-taken-away"));
               say((step == 5 ? "put up" : "taken away") + ": " + towerShown + ", painted " + java.util.Arrays.toString(map.paints().counts()));
               if (step == 5) {
                  towerBlocks(mc, "minecraft:air replace minecraft:red_concrete");
               }

               next(now);
            }
         }
         case 7 -> {
            if (since < 1000L) {
               return;
            }

            if (++paintAt < looks.length) {
               step = 2;
               at = now;
            } else if (ASKED.containsKey("pistons")) {
               int x = (int)Math.floor(mc.player.getX()) - 40;
               int y = (int)Math.floor(mc.player.getY()) + 12;
               int z = (int)Math.floor(mc.player.getZ()) + 8;
               for (int i = 0; i < 20; i++) {
                  int px = x + i * 4;
                  frameCommand(mc, "setblock " + px + " " + y + " " + z + " minecraft:piston[facing=up]");
                  frameCommand(mc, "setblock " + (px + 1) + " " + y + " " + z + " minecraft:observer[facing=east]");
                  frameCommand(mc, "setblock " + (px + 2) + " " + y + " " + z + " minecraft:observer[facing=west]");
               }

               next(now);
            } else {
               finish(mc);
            }
         }
         case 8 -> {
            if (since > 5000L) {
               towerFrom = towerCounts();
               next(now);
            }
         }
         case 9 -> {
            if (since % 10000L < 60L) {
               say("pistons run");
            }

            if (since >= 60000L) {
               towerSay("map open", since);
               shot(mc, "tower-pistons");
               next(now);
            }
         }
         case 10 -> {
            if (since > 1000L) {
               map.onClose();
               next(now);
            }
         }
         case 11 -> {
            if (since > 3000L) {
               towerFrom = towerCounts();
               next(now);
            }
         }
         default -> {
            if (since >= 20000L) {
               towerSay("map closed" + (Game.screen(mc) == null ? "" : " (a screen is open)"), since);
               finish(mc);
            }
         }
      }
   }

   private static long[] towerFrom;
   private static long towerAt;
   private static long[] towerPainted;
   private static String towerShown;

   private static void towerBlocks(Minecraft mc, String block) {
      int x = (int)Math.floor(mc.player.getX()) + 10 - 30 * paintAt;
      int y = (int)Math.floor(mc.player.getY());
      int z = (int)Math.floor(mc.player.getZ()) + 6;
      towerAt = System.currentTimeMillis();
      towerPainted = map.paints().counts();
      towerShown = "never shown";
      say("tower at " + x + " " + y + " " + z + ": " + block);
      frameCommand(mc, "fill " + x + " " + (y - 2) + " " + z + " " + (x + 4) + " " + (y + 58) + " " + (z + 4) + " " + block);
   }

   private static void towerShown(long now) {
      long[] c = map.paints().counts();
      if (towerShown.equals("never shown") && c[2] + c[3] != towerPainted[2] + towerPainted[3] && map.paints().busy() == 0) {
         towerShown = "painted after " + (now - towerAt) + " ms";
      }
   }

   private static long[] towerCounts() {
      long[] read = dev.chunkatlas.LiveChunks.tourRead();
      long[] painted = map == null || map.paints() == null ? new long[5] : map.paints().counts();
      return new long[]{read[0], read[1], painted[2], painted[3]};
   }

   private static void towerSay(String what, long ms) {
      long[] c = towerCounts();
      double s = ms / 1000.0;
      say(String.format(java.util.Locale.ROOT, "%s, %.0f s: %d chunks read (%.1f a second), %.2f ms of reading a second (%.2f %% of the server's time), %d regions painted whole, %.1f chunks' worth of others a second",
         what, s, c[0] - towerFrom[0], (c[0] - towerFrom[0]) / s, (c[1] - towerFrom[1]) / 1.0E6 / s, (c[1] - towerFrom[1]) / 1.0E7 / s, Math.max(0L, c[2] - towerFrom[2]),
         Math.max(0L, c[3] - towerFrom[3]) / 256.0 / s));
   }

   private static void costTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      String what = ASKED.get("costtour").toString();
      if (Game.screen(mc) instanceof ChoiceCard w) {
         w.accept();
      }

      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               String style = dev.chunkatlas.Settings.mapStyle();
               boolean leans = dev.chunkatlas.Settings.mapLeans();
               int unexplored = dev.chunkatlas.Settings.unexplored();
               dev.chunkatlas.Settings.unexplored(dev.chunkatlas.engine.Unexplored.SHOWN);
               UNDO.add(() -> {
                  dev.chunkatlas.Settings.unexplored(unexplored);
                  dev.chunkatlas.Settings.mapStyle(style);
                  dev.chunkatlas.Settings.mapLeans(leans);
               });
               dev.chunkatlas.MapStyles.reload();
               paintLook(ASKED.get("costlook").toString().split(","));
               costVisit = 0;
               step = what.equals("again") ? 1 : 3;
               at = now;
            }
         }
         case 1 -> {
            if (since > 1000L) {
               open(mc, "ingame");
               next(now);
            }
         }
         case 2 -> {
            if (costLook(mc, now, "title " + (costVisit + 1))) {
               Game.open(mc, title);
               step = ++costVisit < 2 ? 1 : 3;
               at = now;
            }
         }
         case 3 -> {
            Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
            costTick = 0;
            next(now);
         }
         case 4 -> {
            if (playing(mc) && costTick == 0 && since > 5000L) {
               costTick = 1;
               at = now;
               frameCommand(mc, "gamemode creative @a");
               frameCommand(mc, "execute in minecraft:overworld as @a run tp @s 0 200 0");
            } else if (playing(mc) && costTick > 0 && since > 30000L) {
               frameCommand(mc, "time set noon");
               frameCommand(mc, "weather clear");
               dev.chunkatlas.minimap.Config.get().enabled = true;
               costVisit = 0;
               next(now);
            } else if (since > 300000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 5 -> {
            press(mc, "key.chunkatlas.open");
            next(now);
         }
         case 6 -> {
            if (costLook(mc, now, what + " " + (costVisit + 1))) {
               costVisit++;
               Game.open(mc, null);
               step = !what.equals("cold") ? 20 : costVisit < 2 ? 7 : 8;
               at = now;
            } else if (cost == null && since > 10000L && playing(mc)) {
               say("the map didn't open: again");
               step = 5;
               at = now;
            }
         }
         case 7 -> {
            if (since > 5000L) {
               step = 5;
               at = now;
            }
         }
         case 8 -> {
            if (since > 5000L) {
               costTick = 0;
               dev.chunkatlas.Perf.start();
               cost = new Cost(mc);
               costRead = new long[]{dev.chunkatlas.Perf.totalRead, dev.chunkatlas.Perf.totalChecked};
               next(now);
            }
         }
         case 9 -> {
            costFly(mc);
            if (!playing(mc)) {
               say("another screen was open");
            }

            if (since > Integer.parseInt(ASKED.get("costtime").toString()) * 1000L) {
               say("cost: fly: " + cost.stop() + "; " + dev.chunkatlas.Perf.compareFrames("", "fly") + "; chunks read " + (dev.chunkatlas.Perf.totalRead - costRead[0]) + ", looked at "
                  + (dev.chunkatlas.Perf.totalChecked - costRead[1]) + "; at " + mc.player.blockPosition());
               MapScreen.tourKeepRunning = true;
               press(mc, "key.chunkatlas.open");
               next(now);
            }
         }
         case 10 -> {
            costFly(mc);
            if (Game.screen(mc) instanceof MapScreen m && since > 8000L) {
               m.centreOn(null, mc.player.getX(), mc.player.getZ(), -1, -1);
               m.tourZoomTo(0.5);
               map = m;
               next(now);
            } else if (since > 10000L && playing(mc)) {
               say("the map didn't open: again");
               press(mc, "key.chunkatlas.open");
               at = now;
            }
         }
         case 11 -> {
            costFly(mc);
            if (since > 3000L) {
               cost = new Cost(mc);
               costRead = map.tourCounts();
               framesStart();
               next(now);
            }
         }
         case 12 -> {
            costFly(mc);
            if (since > 60000L) {
               long[] c = map.tourCounts();
               for (int i = 0; i < c.length; i++) {
                  c[i] -= costRead[i];
               }

               MapScreen.tourKeepRunning = false;
               say("cost: map open: " + map.tourTiles()[0] + " regions, counts " + java.util.Arrays.toString(c) + "; " + cost.stop() + "; " + framesStop()
                  + "; land " + (map.tourLandBytes() >> 20) + " MB, " + memory());
               Game.open(mc, null);
               next(now);
            }
         }
         default -> {
            if (since > 5000L) {
               finish(mc);
            }
         }
      }
   }

   private static void frameCommand(Minecraft mc, String command) {
      net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
      if (server != null) {
         server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
      }
   }

   private static void frameHold(Minecraft mc) {
      if (mc.player != null) {
         mc.player.getAbilities().flying = true;
         mc.player.setDeltaMovement(0.0, 0.0, 0.0);
      }
   }

   private static boolean frameFly(Minecraft mc) {
      if (frameTick > FRAME_LAP || mc.player == null) {
         return true;
      }

      int t = frameTick++;
      int leg = FRAME_LAP / 3;
      double dx;
      double dz;
      if (t < leg) {
         dx = t;
         dz = 0.0;
      } else if (t < 2 * leg) {
         dx = leg;
         dz = -(t - leg);
      } else {
         dx = leg - (t - 2 * leg);
         dz = -leg;
      }

      float[] yaws = {-90.0F, -180.0F, -270.0F};
      int i = Math.min(2, t / leg);
      float yaw = yaws[i];
      int intoLeg = t - i * leg;
      if (i > 0 && intoLeg < 10) {
         yaw = net.minecraft.util.Mth.lerp(0.5F + intoLeg / 20.0F, yaws[i - 1], yaws[i]);
      } else if (i < 2 && leg - intoLeg <= 10) {
         yaw = net.minecraft.util.Mth.lerp(0.5F - (leg - intoLeg) / 20.0F, yaws[i], yaws[i + 1]);
      }

      frameHold(mc);
      mc.player.setPos(frameX + dx, frameY, frameZ + dz);
      mc.player.setYRot(yaw);
      mc.player.setYHeadRot(yaw);
      mc.player.setXRot(25.0F);
      return false;
   }

   private static void seedBenchTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && mc.getSingleplayerServer() != null && now - at > 6000L) {
               dev.chunkatlas.seed.SeedSampler w = Seeds.open(mc.getSingleplayerServer(), "minecraft:overworld", dev.chunkatlas.GameColours.get());
               say("cold: " + w.bench());
               say("warm: " + w.bench());
               for (int n : new int[]{8, 32, 64}) {
                  long t0 = System.nanoTime();
                  w.terrain(40, 40, n, dev.chunkatlas.seed.SeedSampler.NO_CAVE, true, () -> false);
                  long t1 = System.nanoTime();
                  say("quick region at " + n + ": " + (t1 - t0) / 1000000L + " ms");
               }

               long t0 = System.nanoTime();
               w.terrain(41, 40, 16, () -> false);
               say("height region at 16: " + (System.nanoTime() - t0) / 1000000L + " ms");
               next(now);
            }
         }
         default -> finish(mc);
      }
   }

   private static final String[][] FAST_BIOMES = {
      {"plains", "meadow"}, {"jagged_peaks", "stony_peaks", "frozen_peaks"}, {"deep_ocean", "deep_cold_ocean", "deep_lukewarm_ocean"},
      {"frozen_ocean", "deep_frozen_ocean"}, {"badlands", "eroded_badlands", "wooded_badlands"}, {"swamp", "mangrove_swamp"}
   };
   private static final List<Object[]> fastSpots = new ArrayList<>();
   private static dev.chunkatlas.seed.SeedSampler fastWorld;

   private static void seedFastTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && mc.getSingleplayerServer() != null && now - at > 6000L) {
               dev.chunkatlas.seed.SeedSampler w = Seeds.open(mc.getSingleplayerServer(), "minecraft:overworld", dev.chunkatlas.GameColours.get());
               int bx = mc.player.getBlockX() - 11000;
               int bz = mc.player.getBlockZ() + 9000;
               for (String[] kind : FAST_BIOMES) {
                  for (String path : kind) {
                     int[] found = null;
                     for (int b : w.possibleBiomes()) {
                        if (("minecraft:" + path).equals(w.biomeId(b))) {
                           found = w.nearestBiome(b, bx, bz, 6000);
                        }
                     }

                     if (found != null) {
                        fastSpots.add(new Object[]{path, found[0] >> 4, found[1] >> 4});
                        break;
                     }
                  }
               }

               say("seedfast: " + fastSpots.size() + " areas");
               fastWorld = w;
               next(now);
            }
         }
         case 2 -> {
            if (fastSpots.isEmpty()) {
               fastWorld = null;
               finish(mc);
            } else if (now - at > 500L) {
               Object[] spot = fastSpots.remove(0);
               try {
                  say(fastWorld.tourFast((String)spot[0], (Integer)spot[1], (Integer)spot[2]));
               } catch (RuntimeException e) {
                  say("seedfast " + spot[0] + ": failed: " + e);
               }

               at = now;
            }
         }
         default -> finish(mc);
      }
   }

   private static volatile boolean fastFeaturesDone;

   private static void seedFastFeaturesTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && mc.getSingleplayerServer() != null && now - at > 6000L) {
               dev.chunkatlas.seed.SeedSampler w = Seeds.open(mc.getSingleplayerServer(), "minecraft:overworld", dev.chunkatlas.GameColours.get());
               int bx = mc.player.getBlockX() - 11000;
               int bz = mc.player.getBlockZ() + 9000;
               String asked = ASKED.get("seedfastfeaturestour").toString();
               String[][] kinds = asked.equals("x") ? MATCH_BIOMES : java.util.Arrays.stream(asked.split(",")).map(id -> new String[]{id}).toArray(String[][]::new);
               StringBuilder modded = new StringBuilder();
               for (int b : w.possibleBiomes()) {
                  String id = w.biomeId(b);
                  if (id != null && !id.startsWith("minecraft:")) {
                     modded.append(modded.isEmpty() ? "" : " ").append(id);
                  }
               }

               say("seedfastfeat: biomes not from the game itself: " + (modded.isEmpty() ? "none" : modded));
               for (String[] kind : kinds) {
                  for (String path : kind) {
                     String id = path.contains(":") ? path : "minecraft:" + path;
                     int[] found = null;
                     for (int b : w.possibleBiomes()) {
                        if (id.equals(w.biomeId(b))) {
                           found = w.nearestBiome(b, bx, bz, 5000);
                        }
                     }

                     if (found != null) {
                        fastSpots.add(new Object[]{path, found[0] >> 4, found[1] >> 4});
                        break;
                     }
                  }
               }

               say("seedfastfeat: " + fastSpots.size() + " areas");
               fastWorld = w;
               fastFeaturesDone = true;
               next(now);
            }
         }
         case 2 -> {
            if (!fastFeaturesDone) {
               if (now - at > 200000L) {
                  say("seedfastfeat: the check never finished");
                  finish(mc);
               }
            } else if (fastSpots.isEmpty()) {
               fastWorld = null;
               finish(mc);
            } else if (now - at > 500L) {
               Object[] spot = fastSpots.remove(0);
               dev.chunkatlas.seed.SeedSampler w = fastWorld;
               fastFeaturesDone = false;
               mc.getSingleplayerServer().submit(() -> w.tourFastFeatures((String)spot[0], (Integer)spot[1], (Integer)spot[2])).whenComplete((text, error) -> {
                  say(error != null ? "seedfastfeat " + spot[0] + ": failed " + error : text);
                  fastFeaturesDone = true;
               });
               at = now;
            }
         }
         default -> finish(mc);
      }
   }

   private static void portalTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 6000L) {
               dev.chunkatlas.Settings.portals(true);
               mc.player.connection.sendCommand("gamemode creative");
               mc.player.connection.sendCommand("fill ~3 ~ ~ ~6 ~4 ~ minecraft:obsidian");
               mc.player.connection.sendCommand("fill ~4 ~1 ~ ~5 ~3 ~ minecraft:air");
               next(now);
            }
         }
         case 2 -> {
            if (since > 1500L) {
               mc.player.connection.sendCommand("setblock ~4 ~1 ~ minecraft:fire");
               next(now);
            }
         }
         case 3 -> {
            if (since > 2500L) {
               say("portal block there: " + mc.level.getBlockState(mc.player.blockPosition().offset(4, 1, 0)));
               press(mc, "key.chunkatlas.open");
               next(now);
            }
         }
         case 4 -> {
            if (Game.screen(mc) instanceof MapScreen m && since > 5000L) {
               m.tourZoom(4.0);
               next(now);
            }
         }
         case 5 -> {
            if (since > 3000L) {
               shot(mc, "portal-map");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void moveTo(Minecraft mc, int x, int z, boolean creative) {
      net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
      if (server != null && mc.player != null) {
         java.util.UUID id = mc.player.getUUID();
         server.execute(() -> {
            net.minecraft.server.level.ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) {
               if (creative) {
                  p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
               }

               p.teleportTo(x + 0.5, 120.0, z + 0.5);
            }
         });
      }
   }

   private static int[] rememberHome = new int[3];

   private static void minimapMatchTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 6000L) {
               dev.chunkatlas.Settings.minimapMatch(true);
               press(mc, "key.chunkatlas.open");
               next(now);
            }
         }
         case 2 -> {
            if (Game.screen(mc) instanceof MapScreen m && since > 4000L) {
               m.tourViewSaved(2);
               next(now);
            }
         }
         case 3 -> {
            if (since > 1500L && Game.screen(mc) instanceof MapScreen m) {
               m.onClose();
               next(now);
            }
         }
         case 4 -> {
            if (since > 8000L) {
               shot(mc, "minimapmatch-on");
               say("minimapmatch: " + dev.chunkatlas.minimap.Minimap.HUD.matchStats());
               dev.chunkatlas.Settings.minimapMatch(false);
               next(now);
            }
         }
         case 5 -> {
            if (since > 2000L) {
               shot(mc, "minimapmatch-off");
               say("minimapmatch: " + dev.chunkatlas.minimap.Minimap.HUD.matchStats());
               dev.chunkatlas.Settings.mapView("TERRAIN");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void rememberTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               boolean was = dev.chunkatlas.Settings.rememberExplored();
               boolean backups = dev.chunkatlas.Settings.backups();
               UNDO.add(() -> {
                  dev.chunkatlas.Settings.rememberExplored(was);
                  dev.chunkatlas.Settings.backups(backups);
               });
               dev.chunkatlas.Settings.rememberExplored(true);
               dev.chunkatlas.Settings.backups(false);
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 6000L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            }
         }
         case 2 -> {
            if (Game.screen(mc) instanceof MapScreen m && since > 5000L) {
               rememberHome = new int[]{(int)Math.floor(mc.player.getX()), (int)Math.floor(mc.player.getZ()), m.tourSide()};
               m.onClose();
               if (rememberHome[2] == 0) {
                  say("remember: no saved 3 by 3 of chunks far enough from the player");
                  finish(mc);
               } else {
                  moveTo(mc, rememberHome[0] + rememberHome[2], rememberHome[1], true);
                  next(now);
               }
            }
         }
         case 3 -> {
            if (since > 9000L) {
               moveTo(mc, rememberHome[0], rememberHome[1], false);
               next(now);
            }
         }
         case 4 -> {
            if (since > 9000L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            }
         }
         case 5 -> {
            if (Game.screen(mc) instanceof MapScreen m && since > 5000L) {
               m.tourZoom(2.0);
               m.tourPan(rememberHome[2], 0.0);
               m.tourSelect(1, 1);
               m.tourDelete();
               next(now);
            }
         }
         case 6 -> {
            if (Game.screen(mc) instanceof ConfirmEditScreen confirm) {
               if (since > 1200L) {
                  next(now);
                  confirm.go();
               }
            } else if (since > 20000L) {
               say("remember: no question came up");
               finish(mc);
            }
         }
         case 7 -> {
            if (Game.screen(mc) instanceof MapScreen m && since > 1500L) {
               m.onClose();
               next(now);
            }
         }
         case 8 -> {
            if (playing(mc) && since > 4000L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            } else if (since > 180000L) {
               say("remember: never got back into the world");
               finish(mc);
            }
         }
         case 9, 13 -> {
            if (Game.screen(mc) instanceof MapScreen m && since > 2000L) {
               map = m;
               m.tourZoom(2.0);
               m.tourPan(rememberHome[2], 0.0);
               next(now);
            } else if (since > 40000L) {
               say("remember: the map did not open at step " + step + ", screen " + Game.screen(mc));
               finish(mc);
            }
         }
         case 10 -> {
            if (since > 12000L) {
               int[] r = map.tourRemembered();
               say(r == null ? "remember: no map" : "remember: kept " + r[0] + ", drawn " + r[1] + ", in save " + r[2] + (r[0] == 9 && r[1] == 9 && r[2] == 0 ? " (match)" : " (MISMATCH)"));
               shot(mc, "remember-deleted");
               int[] first = map.tourRememberedFirst();
               map.onClose();
               if (first == null) {
                  say("remember-regenerate: skipped (nothing kept)");
                  finish(mc);
               } else {
                  moveTo(mc, first[0] * 16 + 8, first[1] * 16 + 8, false);
                  next(now);
               }
            }
         }
         case 11 -> {
            if (since > 9000L) {
               moveTo(mc, rememberHome[0], rememberHome[1], false);
               next(now);
            }
         }
         case 12 -> {
            if (since > 9000L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            }
         }
         case 14 -> {
            if (since > 12000L) {
               int[] r = map.tourRemembered();
               say(r == null ? "remember-regenerate: no map" : "remember-regenerate: kept " + r[0] + ", drawn " + r[1] + ", in save " + r[2] + (r[0] == 0 && r[1] == 0 && r[2] == 0 ? " (match)" : " (MISMATCH)"));
               shot(mc, "remember-regenerated");
               map.onClose();
               next(now);
            }
         }
         default -> finish(mc);
      }
   }

   private static void exploredTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               int was = dev.chunkatlas.Settings.unexplored();
               UNDO.add(() -> dev.chunkatlas.Settings.unexplored(was));
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 6000L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            }
         }
         case 2 -> {
            if (Game.screen(mc) instanceof MapScreen m && since > 5000L) {
               m.forgetExplored();
               dev.chunkatlas.Settings.unexplored(2);
               next(now);
            }
         }
         case 3 -> {
            if (Game.screen(mc) instanceof MapScreen m && since > 3000L) {
               say(exploredLine(m));
               shot(mc, "explored-hidden-start");
               m.onClose();
               next(now);
            }
         }
         case 4 -> {
            if (Game.screen(mc) == null && since > 1000L) {
               mc.player.connection.sendCommand("tp ~96 ~ ~");
               next(now);
            }
         }
         case 5 -> {
            if (since > 6000L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            }
         }
         case 6 -> {
            if (Game.screen(mc) instanceof MapScreen m && since > 5000L) {
               say(exploredLine(m));
               int[] live = m.tourExploredLive();
               say(live == null ? "explored-live: no record" : "explored-live: live chunks " + live[0] + ", drawn " + live[1] + ", explored of those " + live[2] + (live[1] == live[2] ? " (match)" : " (MISMATCH)"));
               shot(mc, "explored-hidden-walked");
               if (!m.seedLayer().shown()) {
                  m.seedLayer().toggle();
               }

               next(now);
            }
         }
         case 7 -> {
            if (Game.screen(mc) instanceof MapScreen m && since > 6000L) {
               int[] h = m.tourHidden();
               say(h == null ? "explored-seed: no record" : "explored-seed: hidden saved chunks " + h[0] + ", drawn by tiles " + h[1] + (h[1] == 0 ? " (match)" : " (MISMATCH)"));
               shot(mc, "explored-hidden-seed");
               dev.chunkatlas.Settings.unexplored(1);
               next(now);
            }
         }
         case 8 -> {
            if (since > 2500L) {
               shot(mc, "explored-greyed");
               dev.chunkatlas.Settings.unexplored(0);
               next(now);
            }
         }
         case 9 -> {
            if (since > 2500L) {
               shot(mc, "explored-shown");
               dev.chunkatlas.Settings.unexplored(2);
               if (Game.screen(mc) instanceof MapScreen m) {
                  m.onClose();
               }

               next(now);
            }
         }
         case 10 -> {
            if (Game.screen(mc) == null && since > 3000L) {
               shot(mc, "explored-minimap-hidden");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void profilesTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               java.util.Map<String, String> was = dev.chunkatlas.ProfileStore.now();
               UNDO.add(() -> {
                  dev.chunkatlas.ProfileStore.delete("Tour");
                  dev.chunkatlas.ProfileStore.apply(null, was);
               });
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 6000L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            }
         }
         case 2 -> {
            if (Game.screen(mc) instanceof MapScreen m && since > 5000L) {
               m.tourSettingsTab(SettingsScreen.GENERAL);
               next(now);
            }
         }
         case 3 -> {
            if (Game.screen(mc) instanceof SettingsScreen s && since > 1500L) {
               s.tourProfile("Vanilla");
               say("profile: Vanilla matches=" + SettingsScreen.tourProfileText() + ", unexplored=" + new String[]{"shown", "greyed", "hidden"}[dev.chunkatlas.Settings.unexplored()]
                  + ", edit=" + (dev.chunkatlas.Settings.editMode() ? "shown" : "hidden") + ", seedmap=" + (dev.chunkatlas.minimap.Config.get().seedMap ? "on" : "off"));
               next(now);
            }
         }
         case 4 -> {
            if (since > 1500L) {
               shot(mc, "profiles-row-vanilla");
               if (Game.screen(mc) instanceof SettingsScreen s) {
                  s.onClose();
               }

               next(now);
            }
         }
         case 5 -> {
            if (Game.screen(mc) instanceof MapScreen && since > 1500L) {
               shot(mc, "profiles-map-vanilla");
               dev.chunkatlas.Settings.exploreRange(4);
               ((MapScreen)Game.screen(mc)).tourSettingsTab(SettingsScreen.GENERAL);
               next(now);
            }
         }
         case 6 -> {
            if (Game.screen(mc) instanceof SettingsScreen s && since > 1500L) {
               say("profile: after one change the row reads " + SettingsScreen.tourProfileText());
               shot(mc, "profiles-row-custom");
               s.tourSaveProfile("Tour");
               s.tourProfile("Full");
               say("profile: Full row reads " + SettingsScreen.tourProfileText());
               s.tourProfile("Tour");
               say("profile: Tour row reads " + SettingsScreen.tourProfileText());
               shot(mc, "profiles-row-tour");
               s.tourDeleteProfile("Tour");
               say("profile: Tour deleted, row reads " + SettingsScreen.tourProfileText());
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static String exploredLine(MapScreen m) {
      int[] n = m.tourExplored();
      return n == null ? "explored: no record" : "explored: record " + n[0] + ", drawn " + n[1] + ", saved " + n[2];
   }

   private static final double[] LAND_ZOOMS = {1.0E-6, 4.0, 2.0, 2.0, 2.0, 2.0};
   private static final String[] LAND_SHOTS = {"1-64", "1-16", "1-8", "1-4", "1-2", "1-1"};

   private static void seedLandTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      if (step == 0) {
         if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
            title = t;
            Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
            next(now);
         }
      } else if (step == 1) {
         if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 6000L) {
            press(mc, "key.chunkatlas.open");
            next(now);
         }
      } else if (step == 2) {
         if (Game.screen(mc) instanceof ChoiceCard w) {
            w.accept();
         } else if (Game.screen(mc) instanceof MapScreen m && since > 3000L) {
            map = m;
            if (!m.seedLayer().shown()) {
               m.seedLayer().toggle();
            }

            if (m.seedLayer().world() != null) {
               int[] land = m.seedLayer().world().tourLand(mc.player.getBlockX(), mc.player.getBlockZ());
               double[] c = m.tourCentre();
               m.tourPan(land[0] - c[0], land[1] - c[1]);
               say("land at " + land[0] + ", " + land[1] + " (" + land[2] + "% land around it); " + m.seedLayer().world().groundCheck(land[0], land[1]));
               if (ASKED.containsKey("seedcavetour")) {
                  m.tourCave(20);
               }

               m.tourZoom(LAND_ZOOMS[0]);
               next(now);
            }
         }
      } else if (step - 3 < LAND_SHOTS.length) {
         if (Game.screen(mc) instanceof ChoiceCard w) {
            w.accept();
         }

         int i = step - 3;
         if (since > 3000L && since < 3100L) {
            shot(mc, (ASKED.containsKey("seedcavetour") ? "seedcave-" : "seedland-") + LAND_SHOTS[i] + "-3s");
         }

         if (since > 14000L || since > 5000L && map.seedLayer().tourIdle()) {
            shot(mc, (ASKED.containsKey("seedcavetour") ? "seedcave-" : "seedland-") + LAND_SHOTS[i]);
            say(LAND_SHOTS[i] + " after " + since + " ms: " + map.seedLayer().tourState());
            if (i + 1 < LAND_ZOOMS.length) {
               map.tourZoom(LAND_ZOOMS[i + 1]);
            }

            next(now);
         }
      } else {
         finish(mc);
      }
   }

   private static long farStart;

   private static void seedFarTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 6000L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            }
         }
         case 2 -> {
            if (Game.screen(mc) instanceof ChoiceCard w) {
               w.accept();
            } else if (Game.screen(mc) instanceof MapScreen m && since > 3000L) {
               map = m;
               if (!m.seedLayer().shown()) {
                  m.seedLayer().toggle();
               }

               if (m.seedLayer().world() != null) {
                  say("quick heights: " + m.seedLayer().world().groundCheck(mc.player.getBlockX(), mc.player.getBlockZ()));
               }

               m.tourZoom(1.0E-6);
               farStart = now;
               next(now);
            }
         }
         case 3 -> {
            if (Game.screen(mc) instanceof ChoiceCard w) {
               w.accept();
            }

            long t = now - farStart;
            if (t > 500L && t < 600L || t > 1000L && t < 1100L || t > 2000L && t < 2100L || t > 6000L && t < 6100L || t > 15000L && t < 15100L) {
               say("far " + t + " ms: " + map.seedLayer().tourState());
            }

            if (t > 1500L && t < 1600L) {
               shot(mc, "seedfar-1s");
            }

            if (t > 6000L && t < 6100L) {
               shot(mc, "seedfar-6s");
            }

            if (t > 20000L || t > 3000L && map.seedLayer().tourIdle()) {
               say("far settled after " + t + " ms: " + map.seedLayer().tourState());
               shot(mc, "seedfar-settled");
               map.tourColourBy(dev.chunkatlas.engine.TileRenderer.BIOMES);
               next(now);
            }
         }
         case 4 -> {
            if (since > 2000L && since < 2100L) {
               shot(mc, "seedfar-biomes-2s");
            }

            if (since > 12000L) {
               shot(mc, "seedfar-biomes");
               map.tourZoom(16.0);
               next(now);
            }
         }
         case 5 -> {
            if (since > 10000L) {
               shot(mc, "seedfar-biomes-near");
               say("highlighting " + map.seedLayer().tourHighlightAt(mc.player.getBlockX(), mc.player.getBlockZ()));
               next(now);
            }
         }
         case 6 -> {
            if (since > 8000L) {
               shot(mc, "seedfar-highlight");
               say("highlight: " + map.seedLayer().tourState());
               map.tourZoom(1.0E-6);
               next(now);
            }
         }
         case 7 -> {
            if (since > 8000L) {
               shot(mc, "seedfar-highlight-far");
               say("highlight far: " + map.seedLayer().tourState());
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static boolean biomePrimed;

   private static void biomeReadTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 8000L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            } else if (Game.screen(mc) != null && since > 2000L && !(Game.screen(mc) instanceof MapScreen)) {
               Game.open(mc, null);
            }
         }
         case 2, 3, 4 -> {
            if (Game.screen(mc) instanceof MapScreen m && since > 4000L) {
               if (step == 3) {
                  m.tourZoom(0.25);
               }

               if (!biomePrimed) {
                  biomePrimed = true;
                  m.tourBiomeCheck();
               } else if (since > 7000L) {
                  biomePrimed = false;
                  say(m.tourBiomeCheck());
                  shot(mc, "biome-read-" + step);
                  next(now);
               }
            }
         }
         default -> finish(mc);
      }
   }

   private static void selectTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 5000L) {
               InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            } else if (Game.screen(mc) != null && since > 2000L && !(Game.screen(mc) instanceof MapScreen)) {
               Game.open(mc, null);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (map == null) {
               finish(mc);
            } else if (ready(since, 2000L, 30000L)) {
               if (map.seedLayer().shown()) {
                  map.seedLayer().toggle();
               }

               map.tourEdit(true);
               map.tourReset();
               dev.chunkatlas.engine.WorldMap.Index i = map.indexNow();
               map.centreOn(map.shownDimension(), (i.maxRx() + 3) * 512.0 + 256.0, ((i.minRz() + i.maxRz()) / 2) * 512.0 + 256.0, -1, -1);
               next(now);
            }
         }
         case 3 -> {
            if (since > 2000L) {
               map.tourPickBox(-1, -1, 1, 1);
               int fill = MapScreen.tourSelectedFill();
               say("select-blank: selected " + map.selectionIn(map.shownDimension()).size() + ", fill " + String.format("%06X", fill) + " vs background "
                  + String.format("%06X", MapScreen.NOT_MADE & 0xFFFFFF));
               shot(mc, "select-blank");
               map.tourClear();
               map.tourGoToPlayer();
               next(now);
            }
         }
         case 4 -> {
            if (since > 2000L) {
               map.tourPickBox(0, 0, 1, 1);
               map.tourDelete();
               next(now);
            }
         }
         case 5 -> {
            if (Game.screen(mc) instanceof ConfirmEditScreen confirm) {
               if (since > 1200L) {
                  confirm.go();
                  next(now);
               }
            } else if (since > 20000L) {
               say("no question came up: " + map.tourState());
               finish(mc);
            }
         }
         case 6 -> {
            if (since > 3000L) {
               if (Game.screen(mc) != map) {
                  InGame.open(mc, null);
                  map = Game.screen(mc) instanceof MapScreen m ? m : null;
               }

               if (map == null) {
                  finish(mc);
               } else {
                  say("select-after-delete: selected " + map.selectionIn(map.shownDimension()).size());
                  map.tourInvert();
                  say("select-invert: selected " + map.selectionIn(map.shownDimension()).size() + " of generated " + map.indexNow().chunks());
                  map.tourPan(3000.0, 0.0);
                  next(now);
               }
            }
         }
         case 7 -> {
            if (since > 1500L) {
               map.tourGoToPlayer();
               int[] off = map.tourFromPlayer();
               say("goto-player: centre " + off[0] + "," + off[1]);
               next(now);
            }
         }
         default -> finish(mc);
      }
   }

   private static dev.chunkatlas.engine.ChunkSelection generateBox;
   private static long generateStart;
   private static boolean generateMid;

   private static void generateTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 5000L) {
               InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            } else if (Game.screen(mc) != null && since > 2000L && !(Game.screen(mc) instanceof MapScreen)) {
               Game.open(mc, null);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (map == null) {
               finish(mc);
            } else if (ready(since, 2000L, 30000L)) {
               if (!map.seedLayer().shown()) {
                  map.seedLayer().toggle();
               }

               next(now);
            }
         }
         case 3 -> {
            if (Game.screen(mc) instanceof ChoiceCard w) {
               w.accept();
            } else if (since > 1500L && map.indexNow() != null) {
               dev.chunkatlas.engine.WorldMap.Index i = map.indexNow();
               double x = (i.maxRx() + 3) * 512.0 + 256.0;
               double z = ((i.minRz() + i.maxRz()) / 2) * 512.0 + 256.0;
               map.seedCentre(x, z);
               map.tourEdit(true);
               say("seed map on: " + map.seedLayer().shown() + "; looking at " + (int)x + ", " + (int)z);
               next(now);
            }
         }
         case 4 -> {
            if (since > 2000L) {
               map.tourZoom(1.0 / map.seedZoom());
               next(now);
            }
         }
         case 5 -> {
            if (since > 6000L) {
               GenerateView view = map.generateView();
               view.tourSelect(12, 12);
               dev.chunkatlas.engine.ChunkSelection sel = map.selectionIn(map.shownDimension());
               int[] mid = map.tourMiddleChunk();
               say("picked " + sel.size() + " chunks round chunk " + mid[0] + ", " + mid[1] + "; the map would generate " + view.count(sel, true)[0]);
               next(now);
            }
         }
         case 6 -> {
            if (since > 1000L) {
               shot(mc, "generate-picked");
               map.tasksPanel().open(true);
               next(now);
            }
         }
         case 7 -> {
            if (since > 1200L) {
               shot(mc, "generate-panel");
               generateBox = map.selectionIn(map.shownDimension()).copy();
               generateStart = now;
               dev.chunkatlas.Settings.generateSpeed(dev.chunkatlas.engine.ChunkGeneration.Speed.BALANCED.ordinal());
               map.tasksPanel().tourGo();
               say("started at Balanced; game paused: " + mc.isPaused());
               next(now);
            }
         }
         case 8 -> {
            dev.chunkatlas.engine.ChunkGeneration.Progress p = dev.chunkatlas.Generating.progress();
            if (p == null) {
               say("no run after starting");
               finish(mc);
            } else if (since >= 1000L) {
               at = now;
               say("generate +" + (now - generateStart) + " ms: " + p.state() + " " + p.done() + " / " + p.total() + ", left alone " + p.leftAlone()
                  + ", about " + p.secondsLeft() + " s left; still picked " + map.selectionIn(map.shownDimension()).size() + "; game paused: " + mc.isPaused()
                  + "; live: " + map.tourLive().tourSummary());
               if (!generateMid && !p.state().ended() && (p.done() * 2 >= p.total() || now - generateStart > 30000L)) {
                  generateMid = true;
                  shot(mc, "generate-running");
               }

               if (p.state().ended()) {
                  double s = (now - generateStart) / 1000.0;
                  say("generate ended " + p.state() + " after " + s + " s: " + Math.round(p.done() / Math.max(0.001, s)) + " chunks a second");
                  shot(mc, "generate-done");
                  next(now);
               } else if (now - generateStart > 600000L) {
                  say("generate still going after ten minutes; stopping it");
                  dev.chunkatlas.Generating.stop();
               }
            }
         }
         case 9 -> {
            if (since > 5000L) {
               int[] full = GenerateView.tourFull(map.tourRegionFolder(), generateBox);
               say("region files: " + full[0] + " of " + full[1] + " picked chunks saved with status full");
               shot(mc, "generate-after");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static dev.chunkatlas.engine.Area generateArea;
   private static boolean generateOver;

   private static void click(int[] p) {
      MapScreen.tourDeaf = false;
      map.onClick(p[0], p[1], com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, false);
      map.onRelease(p[0], p[1], com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
      MapScreen.tourDeaf = true;
   }

   private static void generatePanelTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      GeneratePanel panel = map == null ? null : map.tasksPanel();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               dev.chunkatlas.Settings.generateBorder(false);
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (since % 5000L < 60L) {
               frameCommand(mc, "save-all flush");
            }

            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 20000L) {
               frameCommand(mc, "gamemode creative @a");
               InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            } else if (since > 120000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (map == null) {
               finish(mc);
            } else if (ready(since, 2000L, 30000L)) {
               map.tourZoomTo(0.25);
               next(now);
            }
         }
         case 3 -> {
            if (ready(since, 1500L, 20000L)) {
               int[] b = map.tourButton("chunks");
               click(new int[]{b[0] + b[2] / 2, b[1] + b[3] / 2});
               next(now);
            }
         }
         case 4 -> {
            if (since > 800L) {
               say("generatepanel: opens with " + panel.preview());
               shot(mc, "empty-scale2");
               mc.options.guiScale().set(4);
               Game.resizeGui(mc);
               next(now);
            }
         }
         case 5 -> {
            if (since > 1200L) {
               shot(mc, "empty-scale4");
               mc.options.guiScale().set(2);
               Game.resizeGui(mc);
               next(now);
            }
         }
         case 6 -> {
            if (since > 1200L) {
               click(panel.tourAt("star"));
               click(panel.tourAt("size"));
               next(now);
            }
         }
         case 7 -> {
            if (since > 300L) {
               MapScreen.tourDeaf = false;
               "1000".chars().forEach(c -> map.onChar(c, 0));
               MapScreen.tourDeaf = true;
               click(panel.tourAt("border"));
               next(now);
            }
         }
         case 8 -> {
            if (since > 800L) {
               generateArea = panel.preview();
               double[] b = generateArea.bounds();
               say("generatepanel: typed " + generateArea + ", " + (b[2] - b[0]) + " x " + (b[3] - b[1]) + " blocks, " + generateArea.chunkCount() + " chunks");
               shot(mc, "typed");
               click(panel.tourAt("button"));
               generateStart = now;
               next(now);
            }
         }
         case 9 -> {
            if (since > 3000L) {
               var set = dev.chunkatlas.TaskClient.border(Ids.of(mc.level.dimension()));
               say("generatepanel: border " + (set == null ? "none" : set.area() + "") + "; game paused: " + mc.isPaused() + "; tasks:" + tasksLine());
               shot(mc, "running-scale2");
               mc.options.guiScale().set(4);
               Game.resizeGui(mc);
               next(now);
            }
         }
         case 10 -> {
            if (since > 1200L) {
               shot(mc, "running-scale4");
               mc.options.guiScale().set(2);
               Game.resizeGui(mc);
               next(now);
            }
         }
         case 11 -> {
            boolean over = dev.chunkatlas.TaskClient.tasks().stream().noneMatch(t -> t.state().active());
            if (over || since > 600000L) {
               say("generatepanel: task over: " + over + " after " + (now - generateStart) + " ms");
               frameCommand(mc, "save-all flush");
               next(now);
            }
         }
         case 12 -> {
            if (since > 6000L) {
               int[] full = GenerateView.tourFull(map.tourRegionFolder(), generateArea.chunks());
               say("generatepanel: " + full[0] + " of " + full[1] + " chunks of the star are in the region files with status full");
               shot(mc, "done");
               MapScreen.tourKeepRunning = true;
               double[] b = generateArea.bounds();
               frameCommand(mc, String.format(java.util.Locale.ROOT, "tp @p %.1f 120 %.1f", b[0] - 2000.0, b[3] + 2000.0));
               next(now);
            }
         }
         case 13 -> {
            if (since > 3000L) {
               say("generatepanel: sent outside the star, the player is at " + (int)mc.player.getX() + ", " + (int)mc.player.getY() + ", " + (int)mc.player.getZ()
                  + ", alive: " + mc.player.isAlive() + ", inside it: "
                  + generateArea.contains(mc.player.getX(), mc.player.getZ()));
               click(panel.tourAt("more"));
               next(now);
            }
         }
         case 14 -> {
            if (since > 1000L) {
               shot(mc, "more-scale2");
               mc.options.guiScale().set(4);
               Game.resizeGui(mc);
               next(now);
            }
         }
         case 15 -> {
            if (since > 1200L) {
               shot(mc, "more-scale4");
               mc.options.guiScale().set(2);
               Game.resizeGui(mc);
               next(now);
            }
         }
         case 16 -> {
            if (since > 1200L) {
               click(panel.tourAt("more"));
               double[] mid = map.tourScreen(generateArea.cx(), generateArea.cz());
               map.tourDrag(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, false, mid[0], mid[1], mid[0] + 50.0, mid[1] - 30.0);
               say("generatepanel: dragged 50, -30 pixels: " + panel.preview());
               double[] b = panel.preview().bounds();
               double[] corner = map.tourScreen(b[2], b[3]);
               map.tourDrag(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, false, corner[0], corner[1], corner[0] - 60.0, corner[1] - 20.0);
               say("generatepanel: its corner dragged -60, -20 pixels: " + panel.preview());
               next(now);
            }
         }
         case 17 -> {
            if (since > 800L) {
               shot(mc, "dragged");
               double[] c = {generateArea.cx(), generateArea.cz()};
               frameCommand(mc, "worldborder center " + c[0] + " " + c[1]);
               frameCommand(mc, "worldborder set 300");
               next(now);
            }
         }
         case 18 -> {
            if (since > 1500L) {
               say("generatepanel: the game's border is " + (long)mc.level.getWorldBorder().getSize() + " wide");
               panel.tourSet(dev.chunkatlas.engine.Area.Shape.CIRCLE, (int)generateArea.cx(), (int)generateArea.cz(), 800);
               panel.tourTick(false, true, false, false, false, false);
               next(now);
            }
         }
         case 19 -> {
            if (since > 800L) {
               shot(mc, "border-only");
               click(panel.tourAt("button"));
               next(now);
            }
         }
         case 20 -> {
            if (since > 2500L) {
               var set = dev.chunkatlas.TaskClient.border(Ids.of(mc.level.dimension()));
               say("generatepanel: after Set border the game's is " + (long)mc.level.getWorldBorder().getSize() + " wide, ours " + (set == null ? "none" : set.area() + ""));
               panel.close();
               map.tourEdit(true);
               next(now);
            }
         }
         case 21 -> {
            if (since > 1500L) {
               map.generateView().tourSelect(40, 24);
               next(now);
            }
         }
         case 22 -> {
            if (since > 1500L) {
               int[] b = map.tourButton("generate");
               say("generatepanel: Generate in the bottom bar: " + (b != null));
               panel.open(true);
               next(now);
            }
         }
         case 23 -> {
            if (since > 1000L) {
               shot(mc, "selection-scale2");
               mc.options.guiScale().set(4);
               Game.resizeGui(mc);
               next(now);
            }
         }
         case 24 -> {
            if (since > 1200L) {
               shot(mc, "selection-scale4");
               mc.options.guiScale().set(2);
               Game.resizeGui(mc);
               next(now);
            }
         }
         case 25 -> {
            if (since > 1000L) {
               click(panel.tourAt("button"));
               next(now);
            }
         }
         case 26 -> {
            boolean over = dev.chunkatlas.TaskClient.tasks().stream().noneMatch(t -> t.state().active());
            if (since > 3000L && (over || since > 120000L)) {
               say("generatepanel: the selection: " + dev.chunkatlas.Generating.progress());
               shot(mc, "selection-done");
               Game.open(mc, null);
               frameCommand(mc, String.format(java.util.Locale.ROOT, "tp @p %.1f 110 %.1f -60 10", generateArea.cx() + 385.0, generateArea.cz()));
               next(now);
            }
         }
         case 27 -> {
            frameHold(mc);
            if (since > 8000L) {
               shot(mc, "wall");
               if (ASKED.containsKey("walltour")) {
                  generateOver = true;
                  dev.chunkatlas.TaskClient.border(Ids.of(mc.level.dimension()), null);
                  frameCommand(mc, "spreadplayers " + generateArea.cx() + " " + generateArea.cz() + " 0 1 false @a");
                  step = 1;
                  at = now;
               } else {
                  finish(mc);
               }
            }
         }
         default -> finish(mc);
      }
   }

   private static final int[] taskTourIds = new int[2];
   private static int taskTourDone;
   private static double[] tourSpot;
   private static int tourSteps;

   private static MapScreen offlineMap;

   private static int[] taskLog() {
      int[] out = {0, 0};
      try {
         Path file = Loader.gameDir().resolve("logs").resolve("latest.log");
         java.util.regex.Pattern made = java.util.regex.Pattern.compile("chunk task \\d+ done: (\\d+) chunks generated");
         for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            java.util.regex.Matcher m = made.matcher(line);
            if (line.contains("chunk task") && line.contains(" added: ")) {
               out[0]++;
            } else if (m.find()) {
               out[1] += Integer.parseInt(m.group(1));
            }
         }
      } catch (IOException | RuntimeException e) {
         out[0] = -1;
      }

      return out;
   }

   private static void offlineGenTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               if (open(mc, "view")) {
                  offlineMap = map;
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               map.tasksPanel().open(false);
               next(now);
            }
         }
         case 2 -> {
            if (since > 1000L) {
               GeneratePanel panel = map.tasksPanel();
               panel.tourSet(dev.chunkatlas.engine.Area.Shape.CIRCLE, 3000, 3000, 192);
               panel.tourGo();
               say("asked for a circle r 96 at 3000, 3000 from the world list");
               next(now);
            }
         }
         case 3 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) instanceof MapScreen m && m.live() != null) {
               map = m;
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 4 -> {
            if (since > 3000L) {
               say("in game:" + tasksLine());
               shot(mc, "offlinegen-ingame");
               next(now);
            }
         }
         case 5 -> {
            Screen screen = Game.screen(mc);
            if (mc.level == null && screen instanceof MapScreen m && m != offlineMap && m.live() == null) {
               map = m;
               next(now);
            } else if (since > 300000L) {
               say("never came back to the world list");
               finish(mc);
            }
         }
         case 6 -> {
            if (ready(since, 2000L, 40000L)) {
               shot(mc, "offlinegen-back");
               int[] have = taskLog();
               boolean list = Game.screen(mc) instanceof MapScreen m && m.live() == null;
               say("offlinegen: tasks added " + have[0] + ", chunks done " + have[1]
                  + ", level loaded " + (mc.level != null) + ", world-list map " + list);
               next(now);
            }
         }
         case 7 -> {
            if (ready(since, 1500L, 40000L)) {
               map.tasksPanel().open(false);
               next(now);
            }
         }
         case 8 -> {
            if (since > 1000L) {
               GeneratePanel panel = map.tasksPanel();
               panel.tourSet(dev.chunkatlas.engine.Area.Shape.CIRCLE, -3000, 3000, 192);
               panel.tourGo();
               say("asked for a second circle, to be left before the map opens");
               next(now);
            }
         }
         case 9 -> {
            boolean running = false;
            if (mc.getSingleplayerServer() != null) {
               for (dev.chunkatlas.engine.ChunkTasks.View v : dev.chunkatlas.TaskClient.tasks()) {
                  running |= v.state().active();
               }
            }

            if (running) {
               if (mc.level != null) {
                  leftWorld(mc);
               } else {
                  Game.disconnect(mc, new TitleScreen());
               }

               next(now);
            } else if (since > 90000L) {
               say("never got into the second world");
               finish(mc);
            }
         }
         case 10 -> {
            if (since > 70000L) {
               say("offlinegen-stuck: session on: " + dev.chunkatlas.GenerateFromList.on());
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void tasksPanelTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               int[][] sizes = {{427, 240}, {640, 360}, {854, 480}};
               GeneratePanel panel = map.tasksPanel();
               for (int[] size : sizes) {
                  panel.tourTick(true, true, true, false, false, false);
                  int[] fit = panel.tourFit(size[1]);
                  say("taskspanel " + size[0] + "x" + size[1] + ": " + fit[0] + " of " + fit[1] + " high, " + fit[2] + " scrolled, overflow " + Math.max(0, fit[0] - fit[1]));
               }

               next(now);
            }
         }
         default -> finish(mc);
      }
   }

   private static int taskOptionsDone;
   private static int taskOptionsTotal;

   private static void taskOptionsTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 5000L) {
               MapScreen.tourKeepRunning = true;
               InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (map == null) {
               finish(mc);
            } else if (ready(since, 2000L, 30000L)) {
               map.tasksPanel().tourTick(true, false, true, true, true, false);
               mc.options.guiScale().set(2);
               Game.resizeGui(mc);
               next(now);
            }
         }
         case 3 -> {
            if (since > 1500L) {
               say("taskoptions form at " + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
               shot(mc, "taskoptions-427x240");
               mc.options.guiScale().set(1);
               Game.resizeGui(mc);
               next(now);
            }
         }
         case 4 -> {
            if (since > 1500L) {
               say("taskoptions form at " + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
               shot(mc, "taskoptions-854x480");
               mc.options.guiScale().set(0);
               Game.resizeGui(mc);
               next(now);
            }
         }
         case 5 -> {
            if (since > 1500L) {
               int px = (int)Math.floor(mc.player.getX());
               int pz = (int)Math.floor(mc.player.getZ());
               GeneratePanel panel = map.tasksPanel();
               panel.tourTick(true, false, false, false, true, false);
               panel.tourSet(dev.chunkatlas.engine.Area.Shape.SQUARE, px, pz, 128);
               panel.tourGo();
               taskOptionsDone = 0;
               taskOptionsTotal = 0;
               next(now);
            }
         }
         case 6 -> {
            for (dev.chunkatlas.engine.ChunkTasks.View t : dev.chunkatlas.TaskClient.tasks()) {
               taskOptionsDone = Math.max(taskOptionsDone, t.done());
               taskOptionsTotal = Math.max(taskOptionsTotal, t.total());
            }

            if (since > 2000L && dev.chunkatlas.TaskClient.tasks().isEmpty() || since > 60000L) {
               say("taskoptions: loaded " + taskOptionsDone + " of " + taskOptionsTotal);
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static String tasksLine() {
      StringBuilder sb = new StringBuilder();
      for (dev.chunkatlas.engine.ChunkTasks.View t : dev.chunkatlas.TaskClient.tasks()) {
         sb.append(" [").append(t.id()).append(' ').append(t.state()).append(' ').append(t.done()).append('/').append(t.total()).append(' ')
            .append(Math.round(t.rate())).append("/s ").append(t.secondsLeft()).append("s left, ").append(t.flying().length).append(" in flight]");
      }

      return sb.length() == 0 ? " none" : sb.toString();
   }

   private static int tasksDone() {
      int n = 0;
      for (dev.chunkatlas.engine.ChunkTasks.View t : dev.chunkatlas.TaskClient.tasks()) {
         n += t.done();
      }

      return n;
   }

   private static boolean leftWorld(Minecraft mc) {
      if (mc.level != null) {
         map = null;
         Game.leaveLevel(mc.level);
         Game.disconnect(mc, new TitleScreen());
         return false;
      }

      return Game.screen(mc) instanceof TitleScreen;
   }

   private static void tasksTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 5000L) {
               dev.chunkatlas.Settings.tasksRejoin(0);
               dev.chunkatlas.Settings.tasksHud(true);
               dev.chunkatlas.Settings.tasksHudCorner(0);
               MapScreen.tourKeepRunning = true;
               InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (map == null) {
               finish(mc);
            } else if (ready(since, 2000L, 30000L)) {
               map.tasksPanel().open(false);
               dev.chunkatlas.TaskClient.atOnce(2);
               next(now);
            }
         }
         case 3 -> {
            if (since > 1000L) {
               int px = (int)Math.floor(mc.player.getX());
               int pz = (int)Math.floor(mc.player.getZ());
               GeneratePanel panel = map.tasksPanel();
               panel.tourSet(dev.chunkatlas.engine.Area.Shape.CIRCLE, px, pz, 800);
               panel.tourGo();
               panel.tourSet(dev.chunkatlas.engine.Area.Shape.SQUARE, px + 700, pz, 400);
               panel.tourGo();
               say("asked for a circle r 400 and a square r 200 round " + px + ", " + pz + "; at once: " + dev.chunkatlas.TaskClient.atOnce());
               next(now);
            }
         }
         case 4 -> {
            if (since > 5000L) {
               List<dev.chunkatlas.engine.ChunkTasks.View> tasks = dev.chunkatlas.TaskClient.tasks();
               say("tasks after 5 s:" + tasksLine());
               if (tasks.size() < 2) {
                  say("expected two tasks");
                  finish(mc);
                  return;
               }

               taskTourIds[0] = tasks.get(0).id();
               taskTourIds[1] = tasks.get(1).id();
               shot(mc, "tasks-two-running");
               map.tasksPanel().close();
               map.tourZoom(0.25);
               next(now);
            }
         }
         case 5 -> {
            if (since > 3000L) {
               shot(mc, "tasks-map-visuals");
               map.tourZoom(4.0);
               next(now);
            }
         }
         case 6 -> {
            if (since > 2000L) {
               shot(mc, "tasks-map-close");
               dev.chunkatlas.TaskClient.pause(taskTourIds[0], true);
               map.tasksPanel().open(false);
               next(now);
            }
         }
         case 7 -> {
            if (since > 2000L) {
               say("after pausing the first:" + tasksLine());
               shot(mc, "tasks-paused");
               dev.chunkatlas.TaskClient.pause(taskTourIds[0], false);
               next(now);
            }
         }
         case 8 -> {
            if (since > 2000L) {
               say("after resuming it:" + tasksLine());
               Game.open(mc, null);
               map = null;
               next(now);
            }
         }
         case 9 -> {
            if (since > 3000L && Game.screen(mc) == null) {
               shot(mc, "tasks-hud");
               taskTourDone = tasksDone();
               say("leaving with " + taskTourDone + " chunks done:" + tasksLine());
               next(now);
            }
         }
         case 10 -> {
            if (since > 1000L && leftWorld(mc)) {
               Path saved = ASKED.get("ingame") == null ? null : mc.gameDirectory.toPath().resolve("saves").resolve(ASKED.get("ingame").toString()).resolve("chunkatlas").resolve("tasks.dat");
               say("left the world; tasks saved: " + (saved != null && Files.isRegularFile(saved)));
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open again"));
               next(now);
            }
         }
         case 11 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 5000L) {
               int back = tasksDone();
               say("back with " + back + " chunks done (left with " + taskTourDone + "):" + tasksLine());
               shot(mc, "tasks-hud-rejoined");
               next(now);
            } else if (since > 90000L) {
               say("never got back into the world");
               finish(mc);
            }
         }
         case 12 -> {
            if (since > 5000L) {
               say("five seconds later, " + tasksDone() + " chunks done:" + tasksLine());
               InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               if (map != null) {
                  map.tasksPanel().open(false);
               }

               next(now);
            }
         }
         case 13 -> {
            if (map == null) {
               finish(mc);
            } else if (ready(since, 2000L, 30000L)) {
               shot(mc, "tasks-panel-rejoined");
               for (dev.chunkatlas.engine.ChunkTasks.View t : dev.chunkatlas.TaskClient.tasks()) {
                  dev.chunkatlas.TaskClient.cancel(t.id());
               }

               next(now);
            }
         }
         case 14 -> {
            if (since > 2000L) {
               say("after cancelling:" + tasksLine());
               shot(mc, "tasks-cancelled");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static final Object[][] LAND_TASKS = {{dev.chunkatlas.engine.Area.Shape.CIRCLE, 400, 0}, {dev.chunkatlas.engine.Area.Shape.STAR, 700, 3000}};
   private static int landTask;
   private static dev.chunkatlas.engine.Area landArea;
   private static int landX;
   private static int landZ;
   private static long landDoneAt;
   private static int landDone;
   private static long landSampledAt;
   private static boolean landReading;
   private static List<Object> landView = List.of();
   private static long landViewAt;
   private static int landLooks;
   private static int landBad;
   private static int landBlank;
   private static int landBlankDone;
   private static int landLate;
   private static int landLateNow;
   private static long landLatest;
   private static final Map<Long, Long> landDealt = new HashMap<>();

   private static void landLook(Minecraft mc, long now) {
      List<Object> view = List.of(map, map.indexNow() != null, map.seedZoom(), map.seedCx(), map.seedCz());
      if (!view.equals(landView)) {
         landView = view;
         landViewAt = now;
      }

      if (map.indexNow() == null || landReading || now - landViewAt < 100L || now - landSampledAt < 250L) {
         return;
      }

      dev.chunkatlas.engine.ChunkTasks.View task = null;
      for (dev.chunkatlas.engine.ChunkTasks.View t : dev.chunkatlas.TaskClient.tasks()) {
         task = t.state().ended() ? task : t;
      }

      landArea = task == null ? landArea : task.area();
      if (landArea == null) {
         return;
      }

      landSampledAt = now;
      dev.chunkatlas.engine.ChunkSelection dealt = task == null ? null : dev.chunkatlas.TaskClient.dealt(task.id());
      List<int[]> points = new ArrayList<>();
      List<Long> chunks = new ArrayList<>();
      double scale = mc.getWindow().getGuiScale();
      landArea.chunks().forEach((cx, cz) -> {
         double x0 = map.seedScreenX(cx * 16.0);
         double y0 = map.seedScreenY(cz * 16.0);
         double x1 = map.seedScreenX(cx * 16.0 + 16.0);
         double y1 = map.seedScreenY(cz * 16.0 + 16.0);
         if (x0 < 0.0 || y0 < map.seedTop() || x1 > map.width || y1 > map.seedBottom()) {
            return;
         }

         long k = (long)cx << 32 | cz & 0xFFFFFFFFL;
         chunks.add(k);
         if (dealt == null || dealt.contains(cx, cz)) {
            landDealt.putIfAbsent(k, now);
         }

         for (int i = 0; i < 9; i++) {
            points.add(new int[]{(int)((x0 + (x1 - x0) * (0.2 + 0.3 * (i % 3))) * scale), (int)((y0 + (y1 - y0) * (0.2 + 0.3 * (i / 3))) * scale)});
         }
      });
      landReading = true;
      Game.sample(mc, points.toArray(new int[0][]), colours -> {
         landReading = false;
         int blank = 0;
         int blankDone = 0;
         int late = 0;
         StringBuilder where = new StringBuilder();
         for (int c = 0; c < chunks.size(); c++) {
            int bare = 0;
            int striped = 0;
            for (int i = 0; i < 9; i++) {
               int colour = colours[c * 9 + i];
               bare += colour == (MapScreen.NOT_MADE & 0xFFFFFF) ? 1 : 0;
               striped += landStripe(colour, 0x0F) || landStripe(colour, 0x66) ? 1 : 0;
            }

            Long at = landDealt.get(chunks.get(c));
            if (bare >= 5) {
               blank++;
               blankDone += at != null ? 1 : 0;
               if (at != null && blankDone <= 6) {
                  where.append(' ').append((int)(chunks.get(c) >> 32)).append(',').append((int)(long)chunks.get(c));
               }
            }

            if (at != null && (bare >= 5 || striped >= 7)) {
               late++;
               landLatest = Math.max(landLatest, now - at);
            }
         }

         landLooks++;
         landBad += blank > 0 ? 1 : 0;
         landBlank = Math.max(landBlank, blank);
         if (blankDone > landBlankDone) {
            landBlankDone = blankDone;
            say("  " + blankDone + " dealt with and blank, the first at" + where);
         }

         landLate = Math.max(landLate, late);
         landLateNow = late;
      });
   }

   private static boolean landStripe(int colour, int alpha) {
      for (int shift = 0; shift <= 16; shift += 8) {
         int under = MapScreen.NOT_MADE >> shift & 0xFF;
         int want = under + ((0x8FB8FF >> shift & 0xFF) - under) * alpha / 255;
         if (Math.abs((colour >> shift & 0xFF) - want) > 2) {
            return false;
         }
      }

      return true;
   }

   private static void landSay(String when) {
      say("land " + LAND_TASKS[landTask][0] + " " + when + ": " + landLooks + " looks, " + landBad + " with blank chunks, at most " + landBlank + " blank (" + landBlankDone
         + " of them dealt with); dealt with but not shown as land: at most " + landLate + ", " + landLateNow + " at the last look, longest " + landLatest + " ms;" + tasksLine()
         + (map == null ? "" : "; " + map.tourLive().tourSummary()));
      landLooks = landBad = landBlank = landBlankDone = landLate = 0;
      landLatest = 0L;
   }

   private static void landOpen(Minecraft mc) {
      InGame.open(mc, null);
      map = Game.screen(mc) instanceof MapScreen m ? m : null;
      landDealt.clear();
      landReading = false;
   }

   private static void taskLandTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      String name = "taskland-" + LAND_TASKS[Math.min(landTask, 1)][0].toString().toLowerCase(java.util.Locale.ROOT);
      if (map != null && step >= 3 && Game.screen(mc) == map) {
         map.seedCentre(landX, landZ);
         map.tourZoomTo(0.5);
         landLook(mc, now);
      }

      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 5000L) {
               int rejoin = dev.chunkatlas.Settings.tasksRejoin();
               UNDO.add(() -> dev.chunkatlas.Settings.tasksRejoin(rejoin));
               dev.chunkatlas.Settings.tasksRejoin(0);
               MapScreen.tourKeepRunning = true;
               landX = mc.player.getBlockX();
               landZ = mc.player.getBlockZ();
               landOpen(mc);
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (map == null) {
               finish(mc);
            } else if (ready(since, 2000L, 30000L)) {
               landX += (Integer)LAND_TASKS[landTask][2];
               GeneratePanel panel = map.tasksPanel();
               panel.tourSet((dev.chunkatlas.engine.Area.Shape)LAND_TASKS[landTask][0], landX, landZ, 2 * (Integer)LAND_TASKS[landTask][1]);
               panel.tourGo();
               panel.close();
               next(now);
            }
         }
         case 3 -> {
            int done = tasksDone();
            if (since > 3000L && done > 600 || since > 120000L) {
               shot(mc, name + "-running");
               landSay("before leaving");
               next(now);
            }
         }
         case 4 -> {
            if (since > 500L && leftWorld(mc)) {
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open again"));
               landDone = -1;
               next(now);
            }
         }
         case 5 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null) {
               landDone = landDone < 0 ? tasksDone() : landDone;
               if (tasksDone() > landDone + 60 && since > 5000L || since > 60000L) {
                  say("opening the map " + (tasksDone() - landDone) + " chunks after coming back");
                  landOpen(mc);
                  next(now);
               }
            } else if (since > 90000L) {
               say("never got back into the world");
               finish(mc);
            }
         }
         case 6 -> {
            if (map == null) {
               finish(mc);
            } else if (since > 6000L) {
               shot(mc, name + "-rejoined");
               landSay("6 s after coming back");
               next(now);
            }
         }
         case 7 -> {
            if (since > 14000L) {
               shot(mc, name + "-later");
               landSay("20 s after coming back");
               map.tourOver(new SettingsScreen(map));
               next(now);
            }
         }
         case 8 -> {
            if (since > 5000L) {
               Game.open(mc, map);
               landDealt.clear();
               next(now);
            }
         }
         case 9 -> {
            if (since > 6000L) {
               landSay("6 s after Settings was open over the map for 5 s");
               for (dev.chunkatlas.engine.ChunkTasks.View t : dev.chunkatlas.TaskClient.tasks()) {
                  dev.chunkatlas.TaskClient.pause(t.id(), true);
               }

               next(now);
            }
         }
         case 10 -> {
            if (since > 5000L) {
               shot(mc, name + "-paused");
               landSay("paused");
               Game.open(mc, null);
               map = null;
               for (dev.chunkatlas.engine.ChunkTasks.View t : dev.chunkatlas.TaskClient.tasks()) {
                  dev.chunkatlas.TaskClient.pause(t.id(), false);
               }

               next(now);
            }
         }
         case 11 -> {
            if (since > 4000L) {
               landOpen(mc);
               landDoneAt = 0L;
               next(now);
            }
         }
         case 12 -> {
            boolean over = dev.chunkatlas.TaskClient.tasks().stream().noneMatch(t -> t.state().active());
            if (over && landDoneAt == 0L) {
               landDoneAt = now;
               landSay("to the end");
            }

            if (landDoneAt != 0L && now - landDoneAt > 15000L || since > 400000L) {
               shot(mc, name + "-done");
               landSay("15 s after it ended");
               landArea = null;
               landTask++;
               if (landTask == LAND_TASKS.length) {
                  MapScreen.tourKeepRunning = false;
                  finish(mc);
               } else {
                  step = 2;
                  at = now;
               }
            }
         }
         default -> finish(mc);
      }
   }

   private static void borderTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      var server = mc.getSingleplayerServer();
      var sp = server == null || server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().get(0);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 5000L) {
               dev.chunkatlas.Settings.borderInWorld(true);
               MapScreen.tourKeepRunning = true;
               InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (map == null || sp == null) {
               finish(mc);
            } else if (ready(since, 2000L, 30000L)) {
               tourSpot = new double[]{Math.floor(sp.getX()) + 0.5, Math.floor(sp.getZ()) + 0.5};
               map.tasksPanel().tourTick(false, true, false, false, false, false);
               map.tasksPanel().tourSet(dev.chunkatlas.engine.Area.Shape.CIRCLE, (int)Math.floor(tourSpot[0]), (int)Math.floor(tourSpot[1]), 96);
               map.tasksPanel().tourGo();
               next(now);
            }
         }
         case 3 -> {
            if (since > 2000L) {
               var b = dev.chunkatlas.TaskClient.border(Ids.of(mc.level.dimension()));
               say("border: " + (b == null ? "none" : b.area().write() + (b.wrap() ? " wrap" : "")));
               shot(mc, "border-panel");
               Game.open(mc, null);
               map = null;
               tourSteps = 0;
               next(now);
            }
         }
         case 4 -> {
            if (since > 150L && sp != null) {
               double x = sp.getX() + 2.0;
               double z = sp.getZ();
               server.execute(() -> {
                  sp.setYRot(-90.0F);
                  sp.teleportTo(x, sp.getY(), z);
               });
               at = now;
               if (++tourSteps >= 40) {
                  say("walked east 40 times; " + Math.round(sp.getX() - tourSpot[0]) + " blocks from the centre (radius 48)");
                  next(now);
               }
            }
         }
         case 5 -> {
            if (since > 1000L) {
               shot(mc, "border-walked");
               double x = tourSpot[0] + 200.0;
               server.execute(() -> sp.teleportTo(x, sp.getY() + 2.0, tourSpot[1]));
               next(now);
            }
         }
         case 6 -> {
            if (since > 1500L) {
               say("teleported 200 blocks out; now " + Math.round(Math.hypot(sp.getX() - tourSpot[0], sp.getZ() - tourSpot[1])) + " blocks from the centre");
               shot(mc, "border-teleport-redirected");
               var b = dev.chunkatlas.TaskClient.border(Ids.of(mc.level.dimension()));
               if (b != null) {
                  dev.chunkatlas.TaskClient.border(Ids.of(mc.level.dimension()), new dev.chunkatlas.engine.BorderBook.Border(b.area(), true));
               }

               tourSteps = 0;
               next(now);
            }
         }
         case 7 -> {
            if (since > 150L) {
               double x = sp.getX() + 2.0;
               double z = sp.getZ();
               server.execute(() -> sp.teleportTo(x, sp.getY(), z));
               at = now;
               if (sp.getX() < tourSpot[0] - 20.0 || ++tourSteps >= 40) {
                  say("wrap: after " + tourSteps + " steps the player is " + Math.round(sp.getX() - tourSpot[0]) + " blocks east of the centre");
                  next(now);
               }
            }
         }
         case 8 -> {
            if (since > 1500L) {
               shot(mc, "border-wrapped");
               dev.chunkatlas.TaskClient.border(Ids.of(mc.level.dimension()), null);
               next(now);
            }
         }
         case 9 -> {
            if (since > 1000L) {
               say("border after removing: " + dev.chunkatlas.TaskClient.border(Ids.of(mc.level.dimension())));
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static final String[] WALLS = {
      "square-game,64,-,0,22,3,0,-90,-5", "square-ours,0,SQUARE,32,22,3,0,-90,-5", "corner-game,64,-,0,18,3,18,-45,-5", "corner-ours,0,SQUARE,32,18,3,18,-45,-5",
      "diamond-across,0,DIAMOND,46,14,3,14,-45,-5", "diamond-along,0,DIAMOND,46,21,3,21,45,-5", "diamond-outside,0,DIAMOND,46,40,12,40,135,15",
      "circle,0,CIRCLE,40,30,3,0,-60,-5", "star-corner,0,STAR,60,0,3,-40,180,-5", "star-above,0,STAR,60,0,60,30,180,50", "both,100,DIAMOND,46,14,3,14,-45,-5"
   };
   private static int wallAt;
   private static double wallY;

   private static void wallTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      var server = mc.getSingleplayerServer();
      String dim = mc.level == null ? null : Ids.of(mc.level.dimension());
      dev.chunkatlas.minimap.Config cfg = dev.chunkatlas.minimap.Config.get();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 8000L) {
               for (String c : new String[]{"gamemode creative @a", "gamerule doDaylightCycle false", "gamerule advance_time false", "time set 6000", "weather clear"}) {
                  frameCommand(mc, c);
               }

               tourSpot = new double[]{2.0 * Math.floor(mc.player.getX() / 2.0), 2.0 * Math.floor(mc.player.getZ() / 2.0)};
               wallY = mc.player.getY();
               dev.chunkatlas.Settings.borderOpsCross(true);
               Game.unthrottled(mc);
               step = ASKED.containsKey("walltimes") ? 10 : 2;
               at = now;
            } else if (since > 120000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (wallAt == WALLS.length) {
               step = 10;
               at = now;
            } else {
               wallSet(mc, dim, WALLS[wallAt].split(","));
               next(now);
            }
         }
         case 3 -> {
            frameHold(mc);
            long moment = Game.millis() % 3000L;
            if (since > 4000L && moment >= 1000L && moment < 1060L) {
               shot(mc, "wall-" + WALLS[wallAt].split(",")[0]);
               say("at " + moment + " ms of its 3000, " + mc.player.getX() + " " + mc.player.getY() + " " + mc.player.getZ());
               wallAt++;
               step = 2;
               at = now;
            }
         }
         case 10, 12, 14, 16 -> {
            wallSet(mc, dim, (step % 4 == 2 ? "none,0,-,0,14,3,14,-45,-5" : "wall,0,DIAMOND,46,14,3,14,-45,-5").split(","));
            next(now);
         }
         case 11, 13, 15, 17 -> {
            frameHold(mc);
            if (since > 5000L && since < 5200L) {
               dev.chunkatlas.Perf.start();
            } else if (since > 15000L) {
               dev.chunkatlas.Perf.stop();
               for (String line : dev.chunkatlas.Perf.report(step % 4 == 3 ? "no-border" : "wall")) {
                  say(line);
               }

               if (step == 17 && ASKED.containsKey("walltimes")) {
                  finish(mc);
               } else {
                  next(now);
               }
            }
         }
         case 18 -> {
            cfg.enabled = true;
            mapZooms = new double[]{0.5, 2.0};
            wallAt = 0;
            frameCommand(mc, "worldborder center " + tourSpot[0] + " " + tourSpot[1]);
            frameCommand(mc, "worldborder set 160");
            next(now);
         }
         case 19 -> {
            boolean square = wallAt % 4 < 2;
            dev.chunkatlas.TaskClient.border(dim, new dev.chunkatlas.engine.BorderBook.Border(
               dev.chunkatlas.engine.Area.of(square ? dev.chunkatlas.engine.Area.Shape.SQUARE : dev.chunkatlas.engine.Area.Shape.DIAMOND, tourSpot[0], tourSpot[1], square ? 60 : 72), false));
            cfg.zoom = wallAt % 2 == 0 ? 1 : 3;
            frameCommand(mc, String.format(java.util.Locale.ROOT, "tp @p %.1f %.1f %.1f %d 20", tourSpot[0] + 40.0, wallY + 3.0, tourSpot[1] + 10.0, wallAt % 2 == 0 ? 180 : 150));
            next(now);
         }
         case 20 -> {
            frameHold(mc);
            if (since > 4000L) {
               shot(mc, "minimap-" + (wallAt % 4 < 2 ? "square-" : "diamond-") + (wallAt % 2 == 0 ? "1-2" : "2-1"));
               MapScreen.tourKeepRunning = true;
               InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            }
         }
         case 21 -> {
            if (map == null) {
               finish(mc);
            } else if (since > 1000L) {
               map.tourGoToPlayer();
               map.tourZoomTo(mapZooms[wallAt % 2]);
               next(now);
            }
         }
         case 22 -> {
            if (ready(since, 2500L, 30000L)) {
               shot(mc, "map-" + (wallAt % 4 < 2 ? "square-" : "diamond-") + (wallAt % 2 == 0 ? "1-2" : "2-1"));
               Game.open(mc, null);
               map = null;
               step = ++wallAt < 4 ? 19 : 23;
               at = now;
            }
         }
         case 23 -> {
            settings = new SettingsScreen(null);
            Game.open(mc, settings);
            settings.tourSearch(Ui.t("chunkatlas.settings.group.borders"));
            next(now);
         }
         case 24 -> {
            if (since > 1500L) {
               shot(mc, "settings");
               frameCommand(mc, "worldborder set 59999968");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static double[] mapZooms;

   private static void wallSet(Minecraft mc, String dim, String[] w) {
      int games = Integer.parseInt(w[1]);
      frameCommand(mc, "worldborder center " + tourSpot[0] + " " + tourSpot[1]);
      frameCommand(mc, "worldborder set " + (games == 0 ? 59999968 : games));
      dev.chunkatlas.TaskClient.border(dim, w[2].equals("-") ? null : new dev.chunkatlas.engine.BorderBook.Border(
         dev.chunkatlas.engine.Area.of(dev.chunkatlas.engine.Area.Shape.valueOf(w[2]), tourSpot[0], tourSpot[1], Integer.parseInt(w[3])), false));
      mc.getSingleplayerServer().execute(() -> frameCommand(mc, String.format(
         java.util.Locale.ROOT, "tp @p %.1f %.1f %.1f %s %s", tourSpot[0] + Integer.parseInt(w[4]), wallY + Integer.parseInt(w[5]), tourSpot[1] + Integer.parseInt(w[6]), w[7], w[8])));
   }

   private static void liveChunksTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 5000L) {
               var server = mc.getSingleplayerServer();
               int x = mc.player.getBlockX() + 8192;
               int z = mc.player.getBlockZ();
               server.execute(() -> {
                  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "gamemode creative @a");
                  for (var sp : server.getPlayerList().getPlayers()) {
                     sp.getAbilities().mayfly = true;
                     sp.getAbilities().flying = true;
                     sp.onUpdateAbilities();
                     sp.teleportTo(x, 200.0, z);
                  }
               });
               say("creative and flying before walking, moved to new land at " + x + ", " + z);
               dev.chunkatlas.Settings.footstepsFade(15);
               MapScreen.tourKeepRunning = true;
               InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (map == null) {
               finish(mc);
            } else if (ready(since, 10000L, 30000L)) {
               map.seedCentre(mc.player.getX(), mc.player.getZ());
               map.tourZoom(0.5);
               say("map open, game paused: " + mc.isPaused() + ", player at " + mc.player.getBlockX() + ", " + mc.player.getBlockZ() + "; before walking: "
                  + map.tourLive().tourSummary());
               walked = 0;
               next(now);
            }
         }
         case 3 -> {
            if (since > 150L) {
               var server = mc.getSingleplayerServer();
               var sp = server.getPlayerList().getPlayers().get(0);
               double x = sp.getX() + 6;
               double z = sp.getZ();
               server.execute(() -> {
                  sp.getAbilities().flying = true;
                  sp.onUpdateAbilities();
                  sp.teleportTo(x, Math.max(sp.getY(), 200.0), z);
               });
               map.seedCentre(x, z);
               at = now;
               if (++walked == 60) {
                  shot(mc, "livechunks-walking");
                  say("halfway: " + map.tourLive().tourSummary());
               }

               if (walked >= 120) {
                  next(now);
               }
            }
         }
         case 4 -> {
            int cx = mc.player.getBlockX() >> 4;
            int cz = mc.player.getBlockZ() >> 4;
            if (since > 3000L && (map.tourLive().tourHas(cx, cz) || inFiles(cx, cz) || since > 20000L)) {
               say("after walking to " + mc.player.getBlockX() + ", " + mc.player.getBlockZ() + " (" + since + " ms later): " + map.tourLive().tourSummary() + "; chunk under the player drawn live: " + map.tourLive().tourHas(cx, cz)
                  + ", two chunks ahead: " + map.tourLive().tourHas(cx + 2, cz) + "; under the player drawn from the files: " + inFiles(cx, cz));
               shot(mc, "livechunks-after");
               map.tourZoom(8.0);
               next(now);
            }
         }
         case 5 -> {
            if (since > 2000L) {
               shot(mc, "livechunks-footsteps");
               MapScreen.tourKeepRunning = false;
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static int holesWalked;
   private static int holesX;
   private static int holesZ;
   private static dev.chunkatlas.engine.Area holesArea;

   private static void holesStep(Minecraft mc, int blocks) {
      var server = mc.getSingleplayerServer();
      if (server.getPlayerList().getPlayers().isEmpty()) {
         return;
      }

      var sp = server.getPlayerList().getPlayers().get(0);
      double x = sp.getX() + blocks;
      double z = sp.getZ();
      server.execute(() -> {
         sp.getAbilities().flying = true;
         sp.onUpdateAbilities();
         sp.teleportTo(x, Math.max(sp.getY(), 200.0), z);
      });
   }

   private static int[] liveHoles(Minecraft mc) {
      return liveHoles(mc, false);
   }

   private static int[] liveHoles(Minecraft mc, boolean painted) {
      int d = mc.options.renderDistance().get();
      int pcx = mc.player.getBlockX() >> 4;
      int pcz = mc.player.getBlockZ() >> 4;
      int blank = 0;
      int total = 0;
      for (int z = pcz - d; z <= pcz + d; z++) {
         for (int x = pcx - d; x <= pcx + d; x++) {
            if (mc.level.getChunkSource().hasChunk(x, z)) {
               total++;
               if (!(painted ? map.tourLive().tourPainted(x, z) : map.tourLive().tourHas(x, z)) && !inFiles(x, z)) {
                  blank++;
               }
            }
         }
      }

      return new int[]{blank, total};
   }

   private static String holesTaskCounts() {
      var index = map.indexNow();
      java.nio.file.Path dir = index.dimension().region();
      Map<Long, dev.chunkatlas.engine.RegionFile.Header> headers = new HashMap<>();
      java.util.Set<Long> unreadable = new java.util.HashSet<>();
      int[] n = new int[4];
      holesArea.chunks().forEach((cx, cz) -> {
         long k = dev.chunkatlas.engine.WorldLayout.key(cx >> 5, cz >> 5);
         int i = (cz & 31) * 32 + (cx & 31);
         n[3]++;
         if (!headers.containsKey(k) && !unreadable.contains(k)) {
            try {
               java.nio.file.Path f = dir.resolve(dev.chunkatlas.engine.RegionFile.name(cx >> 5, cz >> 5));
               if (Files.isRegularFile(f)) {
                  headers.put(k, dev.chunkatlas.engine.RegionFile.header(f));
               } else {
                  unreadable.add(k);
               }
            } catch (IOException | RuntimeException e) {
               unreadable.add(k);
            }
         }

         dev.chunkatlas.engine.RegionFile.Header h = headers.get(k);
         long[] drawn = map.seedDrawn().get(k);
         long[] in = index.present().get(k);
         n[0] += h != null && h.present(i) ? 1 : 0;
         n[1] += drawn != null && (drawn[i >> 6] & 1L << (i & 63)) != 0L || map.tourLive().tourHas(cx, cz) ? 1 : 0;
         n[2] += in != null && (in[i >> 6] & 1L << (i & 63)) != 0L ? 1 : 0;
      });
      return "on disk " + n[0] + ", drawn " + n[1] + ", in index " + n[2] + ", of " + n[3] + " (" + headers.size() + " region files, " + unreadable.size() + " missing)";
   }

   private static void liveHolesTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 5000L) {
               var server = mc.getSingleplayerServer();
               int x = mc.player.getBlockX() + 8192;
               int z = mc.player.getBlockZ();
               server.execute(() -> {
                  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "gamemode creative @a");
                  for (var sp : server.getPlayerList().getPlayers()) {
                     sp.getAbilities().mayfly = true;
                     sp.getAbilities().flying = true;
                     sp.onUpdateAbilities();
                     sp.teleportTo(x, 200.0, z);
                  }
               });
               say("creative and flying, moved to new land at " + x + ", " + z + "; map closed");
               MapScreen.tourKeepRunning = true;
               holesWalked = 0;
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 150L * (holesWalked + 1)) {
               holesStep(mc, 6);
               holesWalked++;
            }

            if (since > 8000L) {
               InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            }
         }
         case 3 -> {
            if (map == null) {
               finish(mc);
            } else if (since > 3000L) {
               map.seedCentre(mc.player.getX(), mc.player.getZ());
               next(now);
            }
         }
         case 4 -> {
            if (since > 1500L) {
               int[] h = liveHoles(mc);
               say("liveholes-open: blank " + h[0] + " of " + h[1] + "; " + map.tourLive().tourSummary());
               shot(mc, "liveholes-open");
               Game.open(mc, null);
               map = null;
               next(now);
            }
         }
         case 5 -> {
            if (since > 300L) {
               holesStep(mc, 80);
               next(now);
            }
         }
         case 6 -> {
            if (since > 300L) {
               InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            }
         }
         case 7 -> {
            if (map == null) {
               finish(mc);
            } else if (since > 1500L) {
               map.seedCentre(mc.player.getX(), mc.player.getZ());
               next(now);
            }
         }
         case 8 -> {
            if (since > 3000L) {
               int[] h = liveHoles(mc);
               say("liveholes-reopen: blank " + h[0] + " of " + h[1] + "; " + map.tourLive().tourSummary());
               shot(mc, "liveholes-reopen");
               var server = mc.getSingleplayerServer();
               holesX = mc.player.getBlockX() + 20000;
               holesZ = mc.player.getBlockZ();
               server.execute(() -> {
                  for (var sp : server.getPlayerList().getPlayers()) {
                     sp.teleportTo(holesX, 200.0, holesZ);
                  }
               });
               next(now);
            }
         }
         case 9 -> {
            if (since > 4000L) {
               dev.chunkatlas.Settings.tasksRejoin(0);
               map.seedCentre(holesX, holesZ);
               map.tourZoom(0.2);
               GeneratePanel panel = map.tasksPanel();
               panel.tourSet(dev.chunkatlas.engine.Area.Shape.STAR, holesX, holesZ, 2400);
               panel.tourGo();
               panel.close();
               say("star r 1200 asked for round " + holesX + ", " + holesZ);
               next(now);
            }
         }
         case 10 -> {
            List<dev.chunkatlas.engine.ChunkTasks.View> tasks = dev.chunkatlas.TaskClient.tasks();
            if (since > 3000L && !tasks.isEmpty() && holesArea == null) {
               holesArea = tasks.get(0).area();
            }

            if (since % 20000L < 60L) {
               say("star task:" + tasksLine());
            }

            boolean over = since > 3000L && holesArea != null && tasks.stream().noneMatch(t -> t.state().active());
            if (over || since > 330000L) {
               say("star task over after " + since + " ms:" + tasksLine());
               next(now);
            }
         }
         case 11 -> {
            if (since > 15000L) {
               shot(mc, "liveholes-task");
               if (holesArea == null) {
                  say("no task area");
               } else {
                  say("liveholes-task: " + holesTaskCounts() + "; " + map.tourLive().tourSummary());
               }

               panelEvict(mc);
               next(now);
            }
         }
         case 12 -> {
            List<dev.chunkatlas.engine.ChunkTasks.View> tasks = dev.chunkatlas.TaskClient.tasks();
            if (since % 20000L < 60L) {
               say("evict task:" + tasksLine());
            }

            boolean over = since > 3000L && tasks.stream().noneMatch(t -> t.state().active());
            if (over || since > 300000L) {
               say("evict task over after " + since + " ms:" + tasksLine());
               next(now);
            }
         }
         case 13 -> {
            if (since > 15000L) {
               int[] h = liveHoles(mc, true);
               say("liveholes-evict: blank " + h[0] + " of " + h[1] + ", held " + map.tourLive().tourHeld() + ", evicted " + map.tourLive().tourEvicted() + ", refreshing " + map.tourLive().tourRefreshing());
               shot(mc, "liveholes-evict");
               MapScreen.tourKeepRunning = false;
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void panelEvict(Minecraft mc) {
      GeneratePanel panel = map.tasksPanel();
      panel.tourSet(dev.chunkatlas.engine.Area.Shape.STAR, holesX + 3000, holesZ, 4000);
      panel.tourGo();
      panel.close();
      map.seedCentre(mc.player.getX(), mc.player.getZ());
      map.tourZoom(1.0);
      say("star r 2000 asked for round " + (holesX + 3000) + ", " + holesZ + ", player at " + mc.player.getBlockX() + ", " + mc.player.getBlockZ());
   }

   private static boolean inFiles(int cx, int cz) {
      long[] drawn = map.seedDrawn().get(dev.chunkatlas.engine.WorldLayout.key(cx >> 5, cz >> 5));
      int i = (cz & 31) * 32 + (cx & 31);
      return drawn != null && (drawn[i >> 6] & 1L << (i & 63)) != 0L;
   }

   private static int[] partialHop;
   private static final java.util.Set<Long> partialLeft = new java.util.HashSet<>();
   private static volatile int partialLeftCount = -1;
   private static final int PARTIAL_SIDE = 16;

   private static void seedPartialTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 5000L) {
               int cx = (mc.player.getBlockX() + 3000) >> 4;
               int cz = (mc.player.getBlockZ() >> 4) - PARTIAL_SIDE / 2;
               partialHop = new int[]{cx, cz, PARTIAL_SIDE};
               var server = mc.getSingleplayerServer();
               server.execute(() -> {
                  partialLeft.clear();
                  for (int z = cz; z < cz + PARTIAL_SIDE; z++) {
                     for (int x = cx; x < cx + PARTIAL_SIDE; x++) {
                        partialLeft.add((long)x << 32 | z & 0xFFFFFFFFL);
                     }
                  }

                  partialLeftCount = partialLeft.size();
               });
               say("making chunks " + cx + ", " + cz + " to " + (cx + PARTIAL_SIDE - 1) + ", " + (cz + PARTIAL_SIDE - 1) + " up to their surface");
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            var server = mc.getSingleplayerServer();
            if (partialLeftCount == 0) {
               say("all " + PARTIAL_SIDE * PARTIAL_SIDE + " made up to their surface after " + since + " ms; letting go of them");
               next(now);
            } else if (since > 120000L) {
               say("still " + partialLeftCount + " not made after two minutes; going on");
               next(now);
            } else {
               server.execute(() -> {
                  var level = server.overworld();
                  var it = partialLeft.iterator();
                  while (it.hasNext()) {
                     long k = it.next();
                     if (Game.surfaceDone(level, (int)(k >> 32), (int)k)) {
                        it.remove();
                     }
                  }

                  partialLeftCount = partialLeft.size();
               });
            }
         }
         case 3 -> {
            if (since > 15000L) {
               var server = mc.getSingleplayerServer();
               server.execute(() -> {
                  var level = server.overworld();
                  int still = 0;
                  for (int z = partialHop[1]; z < partialHop[1] + PARTIAL_SIDE; z++) {
                     for (int x = partialHop[0]; x < partialHop[0] + PARTIAL_SIDE; x++) {
                        still += dev.chunkatlas.port.Tickets.busy(level, x, z) ? 1 : 0;
                     }
                  }

                  say(still + " of them still in memory; saving");
                  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "save-all flush");
               });
               next(now);
            }
         }
         case 4 -> {
            if (since > 5000L) {
               press(mc, "key.chunkatlas.open");
               step = 40;
               at = now;
            }
         }
         case 40 -> {
            if (Game.screen(mc) instanceof ChoiceCard w) {
               w.accept();
            } else if (Game.screen(mc) instanceof MapScreen m && since > 3000L) {
               map = m;
               if (!m.seedLayer().shown()) {
                  m.seedLayer().toggle();
               }

               map.seedCentre(partialHop[0] * 16.0, (partialHop[1] + PARTIAL_SIDE / 2) * 16.0);
               step = 5;
               at = now;
            }
         }
         case 5 -> {
            if (Game.screen(mc) instanceof ChoiceCard w) {
               w.accept();
            } else if (ready(since, 8000L, 40000L)) {
               int rx = Math.floorDiv((int)map.seedCx(), 512);
               int rz = Math.floorDiv((int)map.seedCz(), 512);
               StringBuilder b = new StringBuilder("regions round the block {saved, read, explored, half made}:");
               for (int dz = -1; dz <= 1; dz++) {
                  for (int dx = -1; dx <= 1; dx++) {
                     b.append(' ').append(rx + dx).append(',').append(rz + dz).append(' ').append(java.util.Arrays.toString(map.seedLayer().tourCover(rx + dx, rz + dz)));
                  }
               }

               say(b.toString());
               shot(mc, "seedpartial-edge");
               map.tourZoom(4.0);
               next(now);
            }
         }
         case 6 -> {
            if (ready(since, 6000L, 30000L)) {
               shot(mc, "seedpartial-close");
               map.seedLayer().toggle();
               next(now);
            }
         }
         case 7 -> {
            if (ready(since, 4000L, 20000L)) {
               shot(mc, "seedpartial-off");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void seedKeptTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 5000L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (Game.screen(mc) instanceof ChoiceCard w) {
               w.accept();
            } else if (Game.screen(mc) instanceof MapScreen m && since > 3000L) {
               map = m;
               if (!m.seedLayer().shown()) {
                  m.seedLayer().toggle();
               }

               next(now);
            }
         }
         case 3 -> {
            if (Game.screen(mc) instanceof ChoiceCard w) {
               w.accept();
            } else if (since > 1500L && map.indexNow() != null) {
               dev.chunkatlas.engine.WorldMap.Index i = map.indexNow();
               map.seedCentre((i.maxRx() + 3) * 512.0 + 256.0, ((i.minRz() + i.maxRz()) / 2) * 512.0 + 256.0);
               map.tourZoom(4.0 / map.seedZoom());
               next(now);
            }
         }
         case 4 -> {
            if (since > 20000L) {
               shot(mc, "seedkept-close");
               say("close up: " + map.seedLayer().tourKept() + " close-ups kept");
               map.tourZoom(1.0 / 32.0);
               next(now);
            }
         }
         case 5 -> {
            if (since > 4000L) {
               shot(mc, "seedkept-far");
               say("zoomed out: " + map.seedLayer().tourKept() + " close-ups kept");
               map.tourZoom(8.0);
               next(now);
            }
         }
         case 6 -> {
            if (since > 4000L) {
               shot(mc, "seedkept-middle");
               map.tourZoom(4.0);
               dev.chunkatlas.Settings.mapStyle("vanilla");
               next(now);
            }
         }
         case 7 -> {
            if (since > 12000L) {
               shot(mc, "seedkept-vanilla");
               dev.chunkatlas.Settings.mapStyle("classic");
               dev.chunkatlas.Settings.night(true);
               next(now);
            }
         }
         case 8 -> {
            if (since > 12000L) {
               shot(mc, "seedkept-night");
               dev.chunkatlas.Settings.night(false);
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static int seedJobs;
   private static Object[] seedOptionsSaved;

   private static void seedOptionsTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 5000L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (Game.screen(mc) instanceof ChoiceCard w) {
               w.accept();
            } else if (Game.screen(mc) instanceof MapScreen m && since > 3000L) {
               map = m;
               if (!m.seedLayer().shown()) {
                  m.seedLayer().toggle();
               }

               next(now);
            }
         }
         case 3 -> {
            if (Game.screen(mc) instanceof ChoiceCard w) {
               w.accept();
            } else if (since > 1500L && map.indexNow() != null) {
               dev.chunkatlas.engine.WorldMap.Index i = map.indexNow();
               seedOptionsSaved = new Object[]{dev.chunkatlas.Settings.seedFeatures(), dev.chunkatlas.Settings.seedIcons(), dev.chunkatlas.Settings.scaleBar()};
               dev.chunkatlas.Settings.seedFeatures(true);
               map.seedLayer().structuresOn(true);
               seedJobs = 0;
               map.seedCentre((i.maxRx() + 3) * 512.0 + 256.0, ((i.minRz() + i.maxRz()) / 2) * 512.0 + 256.0);
               map.tourZoom(4.0 / map.seedZoom());
               next(now);
            }
         }
         case 4 -> {
            seedJobs = Math.max(seedJobs, map.seedLayer().tourDetailJobs());
            if (since > 20000L) {
               shot(mc, "seedoptions-features-on");
               dev.chunkatlas.Settings.seedFeatures(false);
               next(now);
            }
         }
         case 5 -> {
            if (since > 6000L) {
               shot(mc, "seedoptions-features-off");
               say("seedoptions: features on jobs " + seedJobs + ", off jobs " + map.seedLayer().tourDetailJobs());
               dev.chunkatlas.Settings.seedFeatures(true);
               dev.chunkatlas.Settings.seedIcons(0);
               map.tourZoom(0.25 / map.seedZoom());
               next(now);
            }
         }
         case 6 -> {
            if (since > 8000L) {
               shot(mc, "seedoptions-icons-small");
               dev.chunkatlas.Settings.seedIcons(2);
               next(now);
            }
         }
         case 7 -> {
            if (since > 3000L) {
               shot(mc, "seedoptions-icons-large");
               dev.chunkatlas.Settings.seedIcons(1);
               map.tourZoom(1.0 / 32.0 / map.seedZoom());
               next(now);
            }
         }
         case 8, 9, 10 -> {
            if (since > 4000L) {
               long[] bar = map.seedLayer().tourScale();
               shot(mc, "seedoptions-scale-" + (step - 7));
               say("scalebar: zoom " + map.seedZoom() + ", " + bar[0] + " blocks, " + bar[1] + " px");
               map.tourZoom((step == 8 ? 1.0 / 4.0 : step == 9 ? 2.0 : 1.0) / map.seedZoom());
               next(now);
            }
         }
         default -> {
            seedOptionsRestore();
            finish(mc);
         }
      }
   }

   private static final String[][] MATCH_BIOMES = {
      {"forest", "birch_forest"}, {"bamboo_jungle", "jungle", "sparse_jungle"}, {"snowy_taiga", "taiga", "snowy_plains"},
      {"swamp", "mangrove_swamp"}, {"desert", "badlands"}, {"beach", "warm_ocean", "lukewarm_ocean"}
   };
   private static final List<Object[]> matchSpots = new ArrayList<>();
   private static int matchAt;
   private static volatile boolean matchDone;
   private static dev.chunkatlas.seed.SeedSampler matchWorld;

   private static void seedMatchTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      if (screen instanceof ChoiceCard w) {
         w.accept();
         return;
      }

      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && screen == null && since > 6000L) {
               boolean was = dev.chunkatlas.Settings.seedFeatures();
               UNDO.add(() -> dev.chunkatlas.Settings.seedFeatures(was));
               dev.chunkatlas.Settings.seedFeatures(true);
               press(mc, "key.chunkatlas.open");
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (screen instanceof MapScreen m && since > 3000L) {
               map = m;
               if (!m.seedLayer().shown()) {
                  m.seedLayer().toggle();
               }

               dev.chunkatlas.seed.SeedSampler w = m.seedLayer().world();
               if (w == null) {
                  if (since > 30000L) {
                     say("seedmatch: no seed map");
                     finish(mc);
                  }

                  return;
               }

               int bx = mc.player.getBlockX() - 11000;
               int bz = mc.player.getBlockZ() + 9000;
               for (String[] kind : MATCH_BIOMES) {
                  for (String path : kind) {
                     int[] found = null;
                     for (int b : w.possibleBiomes()) {
                        if (("minecraft:" + path).equals(w.biomeId(b))) {
                           found = w.nearestBiome(b, bx, bz, 5000);
                        }
                     }

                     if (found != null) {
                        matchSpots.add(new Object[]{path, found[0], found[1]});
                        break;
                     }
                  }
               }

               say("seedmatch: " + matchSpots.size() + " places to check");
               matchWorld = w;
               matchAt = 0;
               next(now);
            }
         }
         case 3 -> {
            if (matchAt >= matchSpots.size()) {
               finish(mc);
            } else if (screen instanceof MapScreen m && since > 1000L) {
               map = m;
               Object[] spot = matchSpots.get(matchAt);
               m.seedCentre((Integer)spot[1] + 0.5, (Integer)spot[2] + 0.5);
               m.tourZoomTo(4.0);
               next(now);
            }
         }
         case 4 -> {
            if (since > 25000L || since > 6000L && map.seedLayer().tourIdle()) {
               shot(mc, "seedmatch-" + matchSpots.get(matchAt)[0] + "-seed");
               map.onClose();
               next(now);
            }
         }
         case 5 -> {
            if (screen == null && since > 1500L) {
               next(now);
            }
         }
         case 6 -> {
            if (since > 500L) {
               Object[] spot = matchSpots.get(matchAt);
               dev.chunkatlas.seed.SeedSampler w = matchWorld;
               matchDone = false;
               mc.getSingleplayerServer().submit(() -> w.tourMatch((String)spot[0], (Integer)spot[1] >> 4, (Integer)spot[2] >> 4)).whenComplete((text, error) -> {
                  say(error != null ? "seedmatch " + spot[0] + ": failed " + error : text);
                  matchDone = true;
               });
               next(now);
            }
         }
         case 7 -> {
            if (matchDone && since > 1000L) {
               next(now);
            } else if (since > 120000L) {
               say("seedmatch: the check never finished");
               finish(mc);
            }
         }
         case 8 -> {
            if (since > 500L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            }
         }
         case 9 -> {
            if (screen instanceof MapScreen m && since > 2500L) {
               map = m;
               Object[] spot = matchSpots.get(matchAt);
               m.seedCentre((Integer)spot[1] + 0.5, (Integer)spot[2] + 0.5);
               m.tourZoomTo(4.0);
               next(now);
            } else if (since > 20000L) {
               say("seedmatch: the map did not open again");
               finish(mc);
            }
         }
         case 10 -> {
            if (since > 5000L) {
               shot(mc, "seedmatch-" + matchSpots.get(matchAt)[0] + "-saved");
               matchAt++;
               step = 3;
               at = now;
            }
         }
         default -> finish(mc);
      }
   }

   private static void seedOptionsRestore() {
      if (seedOptionsSaved != null) {
         dev.chunkatlas.Settings.seedFeatures((Boolean)seedOptionsSaved[0]);
         dev.chunkatlas.Settings.seedIcons((Integer)seedOptionsSaved[1]);
         dev.chunkatlas.Settings.scaleBar((Boolean)seedOptionsSaved[2]);
         seedOptionsSaved = null;
      }
   }

   private static void heightTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 20) {
               title = t;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (since > 3000L) {
               map.tourZoom(0.25);
               map.tourColourBy(dev.chunkatlas.engine.TileRenderer.HEIGHTMAP);
               next(now);
            }
         }
         case 2 -> {
            if (since > 6000L) {
               shot(mc, "height");
               map.tourColourBy(dev.chunkatlas.engine.TileRenderer.DEPTHMAP);
               next(now);
            }
         }
         case 3 -> {
            if (since > 6000L) {
               shot(mc, "depth");
               map.tourColourBy(0);
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void endTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 3000L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            } else if (Game.screen(mc) != null && since > 2000L && !(Game.screen(mc) instanceof MapScreen)) {
               Game.open(mc, null);
            }
         }
         case 2 -> {
            if (since > 3000L) {
               Game.open(mc, null);
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               server.execute(() -> {
                  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "gamemode creative @a");
                  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "execute in minecraft:the_end run tp @a 0 100 0");
               });
               next(now);
            }
         }
         case 3 -> {
            if (since > 6000L && mc.level != null && Game.screen(mc) == null) {
               say("now in " + Ids.of(mc.level.dimension()));
               press(mc, "key.chunkatlas.open");
               next(now);
            } else if (Game.screen(mc) != null && since > 2000L && !(Game.screen(mc) instanceof MapScreen)) {
               Game.open(mc, null);
            }
         }
         case 4 -> {
            if (since > 8000L) {
               if (Game.screen(mc) instanceof MapScreen m) {
                  say("map shows " + m.shownDimension() + ": " + m.tourState());
               } else {
                  say("no map open");
               }

               shot(mc, "end-map");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void press(Minecraft mc, String name) {
      for (net.minecraft.client.KeyMapping k : mc.options.keyMappings) {
         if (k.getName().equals(name)) {
            net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey(k.saveString()));
         }
      }
   }

   private static void xaeroTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null) {
               dev.chunkatlas.minimap.Config.get().enabled = false;
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               server.execute(() -> {
                  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
                  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "gamerule doDaylightCycle false");
                  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "spreadplayers -584 -146 0 6 false @a");
               });
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (Game.screen(mc) != null) {
               Game.open(mc, null);
            }

            if (since > 25000L && Game.screen(mc) == null) {
               shot(mc, "xaero-hud");
               press(mc, "gui.xaero_open_map");
               next(now);
            }
         }
         case 3 -> {
            if (since > 5000L) {
               say("xaero screen: " + (Game.screen(mc) == null ? "none" : Game.screen(mc).getClass().getName()));
               shot(mc, "xaero-map");
               Game.open(mc, null);
               next(now);
            }
         }
         case 4 -> {
            if (since > 1500L && Game.screen(mc) == null) {
               press(mc, "key.chunkatlas.open");
               next(now);
            }
         }
         case 5 -> {
            if (since > 5000L) {
               shot(mc, "atlas-map");
               finish(mc);
            }
         }
         default -> {
         }
      }
   }

   private static java.util.List<dev.chunkatlas.engine.InfoLines.Entry> infoTextWas;
   private static int infoTextScale;

   private static void infoTextTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      dev.chunkatlas.minimap.Config c = dev.chunkatlas.minimap.Config.get();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 3000L) {
               infoTextWas = c.infoLines;
               c.enabled = true;
               c.infoLines = new java.util.ArrayList<>();
               for (String id : dev.chunkatlas.engine.InfoLines.IDS) {
                  c.infoLines.add(new dev.chunkatlas.engine.InfoLines.Entry(id, true));
               }

               infoTextScale = 2;
               mc.options.guiScale().set(infoTextScale);
               Game.resizeGui(mc);
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 2500L && Game.screen(mc) == null) {
               int w = mc.getWindow().getGuiScaledWidth();
               int h = mc.getWindow().getGuiScaledHeight();
               dev.chunkatlas.minimap.hud.MinimapHud.Layout l = dev.chunkatlas.minimap.Minimap.HUD.layout(w, h, c);
               int lines = 0;
               for (dev.chunkatlas.engine.InfoLines.Entry e : c.infoLines) {
                  lines += e.on() ? 1 : 0;
               }

               say("infotext: lines " + lines + ", box " + l.box() + "x" + (l.box() + l.infoHeight()) + ", screen " + w + "x" + h);
               shot(mc, "infotext-hud-" + w + "x" + h);
               settings = new SettingsScreen(null);
               Game.open(mc, settings);
               settings.tourTab(SettingsScreen.MINIMAP);
               settings.tourScroll(250);
               next(now);
            }
         }
         case 3 -> {
            if (since > 1500L) {
               shot(mc, "infotext-settings-" + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
               settings.tourScroll(430);
               next(now);
            }
         }
         case 4 -> {
            if (since > 1000L) {
               shot(mc, "infotext-settings-more-" + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
               Game.open(mc, null);
               if (infoTextScale == 2) {
                  infoTextScale = 1;
                  mc.options.guiScale().set(infoTextScale);
                  Game.resizeGui(mc);
                  step = 2;
                  at = now;
               } else {
                  next(now);
               }
            }
         }
         case 5 -> {
            mc.options.guiScale().set(0);
            Game.resizeGui(mc);
            c.infoLines = infoTextWas;
            c.save();
            finish(mc);
         }
         default -> finish(mc);
      }
   }

   private static dev.chunkatlas.minimap.Config miniOptsWas;
   private static int miniOptsVariant;
   private static int miniOptsScroll;

   private static void miniOptsDefaults(dev.chunkatlas.minimap.Config c) {
      dev.chunkatlas.minimap.Config d = new dev.chunkatlas.minimap.Config();
      c.enabled = true;
      c.frame = true;
      c.frameColour = d.frameColour;
      c.lightOverlay = d.lightOverlay;
      c.lightColour = d.lightColour;
      c.lightLevel = d.lightLevel;
      c.chunkGrid = d.chunkGrid;
      c.gridColour = d.gridColour;
      c.gridWidth = d.gridWidth;
      c.markerSize = d.markerSize;
      c.markerColour = d.markerColour;
      c.centreLines = d.centreLines;
      c.smoothScaling = d.smoothScaling;
      c.moveForEffects = d.moveForEffects;
   }

   private static final String[] MINI_OPTS_LOOKS = {"frame-colour", "light-colour", "grid-2px", "marker-large", "centre-lines"};

   private static void miniOptsLook(dev.chunkatlas.minimap.Config c, int look) {
      switch (look) {
         case 0 -> c.frameColour = 0xC04040;
         case 1 -> {
            c.lightOverlay = true;
            c.lightColour = 0x40A0FF;
            c.lightLevel = dev.chunkatlas.minimap.Config.LightLevel.SEVEN;
         }
         case 2 -> {
            c.chunkGrid = true;
            c.gridWidth = 2;
            c.gridColour = 0xFFFFFF;
         }
         case 3 -> {
            c.markerSize = dev.chunkatlas.minimap.Config.MarkerSize.LARGE;
            c.markerColour = 0xFF8000;
         }
         default -> c.centreLines = true;
      }
   }

   private static void minimapOptionsTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      dev.chunkatlas.minimap.Config c = dev.chunkatlas.minimap.Config.get();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 3000L) {
               miniOptsWas = new com.google.gson.Gson().fromJson(new com.google.gson.Gson().toJson(c), dev.chunkatlas.minimap.Config.class);
               miniOptsDefaults(c);
               miniOptsVariant = 0;
               miniOptsLook(c, 0);
               mc.options.guiScale().set(2);
               Game.resizeGui(mc);
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (since > (miniOptsVariant == 1 ? 5000L : 2500L)) {
               int w = mc.getWindow().getGuiScaledWidth();
               int h = mc.getWindow().getGuiScaledHeight();
               shot(mc, "minimapoptions-" + MINI_OPTS_LOOKS[miniOptsVariant] + "-" + w + "x" + h);
               miniOptsVariant++;
               miniOptsDefaults(c);
               if (miniOptsVariant < MINI_OPTS_LOOKS.length) {
                  miniOptsLook(c, miniOptsVariant);
                  at = now;
               } else {
                  next(now);
               }
            }
         }
         case 3 -> {
            if (since > 1500L) {
               mc.player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WATER_BREATHING, 6000));
               mc.player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.HUNGER, 6000));
               next(now);
            }
         }
         case 4 -> {
            if (since > 2000L) {
               int h = mc.getWindow().getGuiScaledHeight();
               say("minimapoptions: shifted by " + dev.chunkatlas.minimap.Minimap.HUD.shifted() + " px, bottom " + dev.chunkatlas.minimap.Minimap.HUD.bottom() + " of screen " + h);
               shot(mc, "minimapoptions-effects-" + mc.getWindow().getGuiScaledWidth() + "x" + h);
               mc.player.removeAllEffects();
               settings = new SettingsScreen(null);
               Game.open(mc, settings);
               settings.tourTab(SettingsScreen.MINIMAP);
               miniOptsScroll = 0;
               next(now);
            }
         }
         case 5 -> {
            if (since > 1200L) {
               settings.tourScroll(miniOptsScroll);
               shot(mc, "minimapoptions-settings-" + miniOptsScroll + "-" + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
               miniOptsScroll += 200;
               at = now;
               if (miniOptsScroll > 1800) {
                  next(now);
               }
            }
         }
         case 6 -> {
            if (since > 800L) {
               settings.tourScrollToEnd();
               next(now);
            }
         }
         case 7 -> {
            if (since > 800L) {
               shot(mc, "minimapoptions-settings-end-" + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
               Game.open(mc, null);
               next(now);
            }
         }
         case 8 -> {
            mc.options.guiScale().set(0);
            Game.resizeGui(mc);
            miniOptsDefaults(c);
            c.frame = miniOptsWas.frame;
            c.enabled = miniOptsWas.enabled;
            c.frameColour = miniOptsWas.frameColour;
            c.lightOverlay = miniOptsWas.lightOverlay;
            c.lightColour = miniOptsWas.lightColour;
            c.lightLevel = miniOptsWas.lightLevel;
            c.chunkGrid = miniOptsWas.chunkGrid;
            c.gridColour = miniOptsWas.gridColour;
            c.gridWidth = miniOptsWas.gridWidth;
            c.markerSize = miniOptsWas.markerSize;
            c.markerColour = miniOptsWas.markerColour;
            c.centreLines = miniOptsWas.centreLines;
            c.smoothScaling = miniOptsWas.smoothScaling;
            c.moveForEffects = miniOptsWas.moveForEffects;
            c.save();
            finish(mc);
         }
         default -> finish(mc);
      }
   }

   private static dev.chunkatlas.minimap.Config.Size miniFixSize;
   private static int miniFixCustom;
   private static boolean miniFixEnabled;
   private static boolean miniFixCoords;
   private static boolean miniFixBiome;
   private static boolean miniFixBottom;
   private static int miniFixOffsetY;
   private static boolean miniFixRight;
   private static int miniFixOffsetX;
   private static dev.chunkatlas.minimap.gui.PositionScreen miniFixPosition;

   private static void miniFixTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      dev.chunkatlas.minimap.Config c = dev.chunkatlas.minimap.Config.get();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               settings = new SettingsScreen(t);
               Game.open(mc, settings);
               settings.tourTab(SettingsScreen.MINIMAP);
               next(now);
            }
         }
         case 1 -> {
            if (since > 1500L) {
               shot(mc, "minifix-settings-minimap-noworld");
               settings.tourTab(SettingsScreen.WAYPOINTS);
               next(now);
            }
         }
         case 2 -> {
            if (since > 1000L) {
               shot(mc, "minifix-settings-waypoints-noworld");
               Game.open(mc, title);
               next(now);
            }
         }
         case 3 -> {
            if (since > 1000L && Game.screen(mc) instanceof TitleScreen) {
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 4 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 3000L) {
               miniFixEnabled = c.enabled;
               miniFixSize = c.size;
               miniFixCustom = c.customSize;
               miniFixCoords = c.lineOn("coords");
               miniFixBiome = c.lineOn("biome");
               miniFixBottom = c.anchorBottom;
               miniFixOffsetY = c.offsetY;
               miniFixRight = c.anchorRight;
               miniFixOffsetX = c.offsetX;
               c.enabled = true;
               c.size = dev.chunkatlas.minimap.Config.Size.SMALL;
               c.lineOn("coords", true);
               c.lineOn("biome", true);
               c.anchorBottom = true;
               c.offsetY = 6;
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 5 -> {
            if (since > 2500L && Game.screen(mc) == null) {
               shot(mc, "minifix-small-bottom");
               c.size = dev.chunkatlas.minimap.Config.Size.CUSTOM;
               c.customSize = 200;
               next(now);
            }
         }
         case 6 -> {
            if (since > 1500L && Game.screen(mc) == null) {
               shot(mc, "minifix-custom-bottom");
               miniFixPosition = new dev.chunkatlas.minimap.gui.PositionScreen(null);
               Game.open(mc, miniFixPosition);
               next(now);
            }
         }
         case 7 -> {
            if (since > 1500L) {
               shot(mc, "minifix-position");
               miniFixPosition.tourReset();
               next(now);
            }
         }
         case 8 -> {
            if (since > 1000L) {
               shot(mc, "minifix-position-reset");
               c.enabled = miniFixEnabled;
               c.size = miniFixSize;
               c.customSize = miniFixCustom;
               c.lineOn("coords", miniFixCoords);
               c.lineOn("biome", miniFixBiome);
               c.anchorBottom = miniFixBottom;
               c.offsetY = miniFixOffsetY;
               c.anchorRight = miniFixRight;
               c.offsetX = miniFixOffsetX;
               c.save();
               Game.open(mc, null);
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void minimapTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null) {
               dev.chunkatlas.minimap.waypoint.Waypoint w = new dev.chunkatlas.minimap.waypoint.Waypoint(
                  "Home", mc.player.getBlockX() + 24, mc.player.getBlockY(), mc.player.getBlockZ() - 16, Ids.of(mc.level.dimension())
               );
               w.colour = "red";
               dev.chunkatlas.minimap.waypoint.Waypoints.add(w);
               say("in the world; waypoints: " + dev.chunkatlas.minimap.waypoint.Waypoints.all().size());
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 1500L && mc.getSingleplayerServer() != null && !movedForMinimap) {
               movedForMinimap = true;
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               server.execute(() -> {
                  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
                  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "spreadplayers -584 -146 0 6 false @a");
               });
            }

            if (Game.screen(mc) != null && since > 2000L) {
               Game.open(mc, null);
            }

            if (since > 3000L && !seedCompared && mc.getSingleplayerServer() != null) {
               seedCompared = true;
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               try {
                  dev.chunkatlas.seed.SeedSampler real = Seeds.open(server, "minecraft:overworld", dev.chunkatlas.GameColours.get());
                  dev.chunkatlas.seed.SeedSampler typed = null;
                  for (int tries = 0; typed == null && tries < 300; tries++) {
                     typed = Seeds.forSeed(real.seed(), "minecraft:overworld", dev.chunkatlas.GameColours.get());
                     if (typed == null) {
                        Thread.sleep(100L);
                     }
                  }
                  int same = 0;
                  int all = 0;
                  for (int x = -4000; x <= 4000; x += 400) {
                     for (int z = -4000; z <= 4000; z += 400) {
                        all++;
                        if (java.util.Objects.equals(real.biomeId(real.biomeAt(x, z)), typed.biomeId(typed.biomeAt(x, z)))) {
                           same++;
                        }
                     }
                  }

                  say("seed-only biomes match " + same + "/" + all + "; kinds " + real.kinds().equals(typed.kinds()) + " " + typed.kinds().size());
                  typed.keepHeightsIn(dev.chunkatlas.ChunkAtlas.home());
                  StringBuilder times = new StringBuilder("seed map timings:");
                  int prx = mc.player.getBlockX() >> 9;
                  int prz = mc.player.getBlockZ() >> 9;
                  for (int n : new int[]{16, 32, 64, 128, 256, 512}) {
                     long t0 = System.nanoTime();
                     typed.terrain(prx + 3, prz + 1, n, () -> false);
                     times.append(" ").append(n).append("px ").append((System.nanoTime() - t0) / 1000000L).append("ms");
                  }

                  long t1 = System.nanoTime();
                  typed.structures(prx + 3, prz + 2, false, () -> false);
                  times.append(" | quick starts ").append((System.nanoTime() - t1) / 1000000L).append("ms");
                  long t2 = System.nanoTime();
                  typed.structures(prx + 3, prz + 2, true, () -> false);
                  times.append(" | checked starts ").append((System.nanoTime() - t2) / 1000000L).append("ms");
                  long t3 = System.nanoTime();
                  typed.features(prx + 3, prz + 3, () -> false);
                  times.append(" | features ").append((System.nanoTime() - t3) / 1000000L).append("ms");
                  say(times.toString() + " | cores " + Runtime.getRuntime().availableProcessors());
               } catch (RuntimeException | InterruptedException e) {
                  say("seed-only compare failed: " + e);
               }
            }

            if (since > 6000L && hudShots == 0) {
               dev.chunkatlas.minimap.Config.get().enabled = false;
               hudShots = 1;
            } else if (since > 7500L && hudShots == 1 && Game.screen(mc) == null) {
               shot(mc, "hud-clean");
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set midnight"));
               hudShots = 2;
            } else if (since > 10000L && hudShots == 2 && Game.screen(mc) == null) {
               shot(mc, "hud-night");
               dev.chunkatlas.minimap.Config.get().enabled = true;
               dev.chunkatlas.Settings.night(true);
               hudShots = 3;
            } else if (since > 12500L && hudShots == 3 && Game.screen(mc) == null) {
               shot(mc, "minimap-night");
               dev.chunkatlas.Settings.night(false);
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon"));
               hudShots = 4;
            }

            if (since > 15500L && hudShots == 4 && Game.screen(mc) == null) {
               shot(mc, "minimap-hud");
               dev.chunkatlas.InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               say("map open: " + (map != null));
               next(now);
            }
         }
         case 3 -> {
            if (map == null) {
               finish(mc);
            } else if (ready(since, 2000L, 40000L)) {
               map.tourZoom(4.0);
               next(now);
            }
         }
         case 4 -> {
            if (ready(since, 1500L, 30000L)) {
               shot(mc, "minimap-worldmap");
               List<dev.chunkatlas.minimap.waypoint.Waypoint> all = dev.chunkatlas.minimap.waypoint.Waypoints.all();
               Game.open(mc, new dev.chunkatlas.minimap.gui.WaypointsScreen(map, all.isEmpty() ? null : all.get(0)));
               next(now);
            }
         }
         case 5 -> {
            if (since > 1200L) {
               shot(mc, "waypoints-panel");
               settings = new SettingsScreen(map);
               Game.open(mc, settings);
               next(now);
            }
         }
         case 6 -> {
            if (since > 1000L) {
               settings.tourTab(SettingsScreen.MINIMAP);
               next(now);
            }
         }
         case 7 -> {
            if (since > 1000L) {
               shot(mc, "minimap-settings");
               say("imported from Xaero's: " + dev.chunkatlas.minimap.waypoint.Waypoints.importXaero(dev.chunkatlas.minimap.waypoint.Waypoints.scanXaero(mc.gameDirectory.toPath()))
                  + ", again: " + dev.chunkatlas.minimap.waypoint.Waypoints.importXaero(dev.chunkatlas.minimap.waypoint.Waypoints.scanXaero(mc.gameDirectory.toPath())));
               List<dev.chunkatlas.minimap.waypoint.Waypoint> all = dev.chunkatlas.minimap.waypoint.Waypoints.all();
               Game.open(mc, new dev.chunkatlas.minimap.gui.WaypointsScreen(null, all.isEmpty() ? null : all.get(0)));
               next(now);
            }
         }
         case 8 -> {
            if (since > 1200L) {
               shot(mc, "waypoints-screen");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static dev.chunkatlas.minimap.waypoint.Waypoint jumpWaypoint;
   private static double jumpMax;
   private static double jumpBob;
   private static int jumpFrames;
   private static long jumpLast;

   private static void waypointJumpTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      dev.chunkatlas.minimap.Config c = dev.chunkatlas.minimap.Config.get();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && mc.player.onGround() && since > 3000L) {
               boolean wasEnabled = c.enabled;
               boolean wasInWorld = c.waypointsInWorld;
               c.enabled = true;
               c.waypointsInWorld = true;
               double yaw = Math.toRadians(mc.player.getYRot());
               int x = (int)Math.floor(mc.player.getX() - Math.sin(yaw) * 50.0);
               int z = (int)Math.floor(mc.player.getZ() + Math.cos(yaw) * 50.0);
               int y = (int)Math.floor(mc.player.getEyeY()) - 1;
               jumpWaypoint = new dev.chunkatlas.minimap.waypoint.Waypoint("Jump", x, y, z, dev.chunkatlas.port.Ids.of(mc.level.dimension()));
               dev.chunkatlas.minimap.waypoint.Waypoints.add(jumpWaypoint);
               UNDO.add(() -> {
                  dev.chunkatlas.minimap.waypoint.Waypoints.remove(jumpWaypoint);
                  dev.chunkatlas.minimap.hud.WorldMarkers.tourProbe = null;
                  c.enabled = wasEnabled;
                  c.waypointsInWorld = wasInWorld;
               });
               jumpMax = 0.0;
               jumpBob = 0.0;
               jumpFrames = 0;
               dev.chunkatlas.minimap.hud.WorldMarkers.tourProbe = m -> {
                  if ((step == 2 || step == 3) && m[2] >= 0.0) {
                     jumpMax = Math.max(jumpMax, Math.abs(m[1] - m[2]));
                     jumpBob = Math.max(jumpBob, Math.abs(m[3]));
                     jumpFrames++;
                  }
               };
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2, 3 -> {
            if (mc.player.onGround() && now - jumpLast > 300L) {
               mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, 0.42, mc.player.getDeltaMovement().z);
               jumpLast = now;
            }

            if (step == 3) {
               double yaw = Math.toRadians(mc.player.getYRot());
               mc.player.setDeltaMovement(-Math.sin(yaw) * 0.2, mc.player.getDeltaMovement().y, Math.cos(yaw) * 0.2);
            }

            if (since > 2000L && (step == 3 || mc.player.onGround())) {
               say(jumpFrames == 0 ? "waypoint-jump: no frames measured (no marker in view)"
                  : String.format(java.util.Locale.ROOT, step == 2 ? "waypoint-jump still: max old-new difference %.2f px"
                     : "waypoint-jump walking: max old-new difference %.2f px, max bob %.3f", jumpMax, jumpBob));
               if (step == 2) {
                  jumpMax = 0.0;
                  jumpBob = 0.0;
                  jumpFrames = 0;
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         default -> finish(mc);
      }
   }

   private static void waypointSettingsTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      dev.chunkatlas.minimap.Config c = dev.chunkatlas.minimap.Config.get();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               settings = new SettingsScreen(t);
               Game.open(mc, settings);
               settings.tourTab(SettingsScreen.WAYPOINTS);
               next(now);
            }
         }
         case 1, 2, 3 -> {
            if (since > 1200L) {
               shot(mc, "waypointsettings-tab-" + step);
               settings.tourScroll(step == 1 ? 240 : 480);
               if (step == 3) {
                  settings.tourScrollToEnd();
               }

               next(now);
            }
         }
         case 4 -> {
            if (since > 1200L) {
               shot(mc, "waypointsettings-tab-end");
               List<dev.chunkatlas.minimap.waypoint.Waypoint> all = dev.chunkatlas.minimap.waypoint.Waypoints.all();
               all.clear();
               String[][] made = {{"Home", "Base"}, {"Farm", "Base"}, {"Diamonds", "Mines"}, {"Lava lake", "Mines"}};
               for (int i = 0; i < made.length; i++) {
                  dev.chunkatlas.minimap.waypoint.Waypoint w = new dev.chunkatlas.minimap.waypoint.Waypoint(made[i][0], i * 120 - 100, 64, i * 70, "minecraft:overworld");
                  w.set = made[i][1];
                  dev.chunkatlas.minimap.waypoint.Waypoints.add(w);
               }

               dev.chunkatlas.minimap.waypoint.Waypoints.showSet("Base");
               Game.open(mc, new dev.chunkatlas.minimap.gui.WaypointsScreen(title, all.get(0)));
               next(now);
            }
         }
         case 5 -> {
            if (since > 1200L) {
               shot(mc, "waypointsettings-list-base");
               dev.chunkatlas.minimap.waypoint.Waypoints.showSet("Mines");
               Game.open(mc, new dev.chunkatlas.minimap.gui.WaypointsScreen(title, null));
               next(now);
            }
         }
         case 6 -> {
            if (since > 1200L) {
               shot(mc, "waypointsettings-list-mines");
               dev.chunkatlas.minimap.waypoint.Waypoints.all().clear();
               dev.chunkatlas.minimap.waypoint.Waypoints.showSet(null);
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void colourPickerTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      dev.chunkatlas.minimap.gui.WaypointsScreen editor = Game.screen(mc) instanceof dev.chunkatlas.minimap.gui.WaypointsScreen e ? e : null;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               dev.chunkatlas.minimap.waypoint.Waypoints.all().clear();
               dev.chunkatlas.minimap.waypoint.Waypoint w = new dev.chunkatlas.minimap.waypoint.Waypoint("Home", 0, 64, 0, "minecraft:overworld");
               dev.chunkatlas.minimap.waypoint.Waypoints.add(w);
               mc.options.guiScale().set(2);
               Game.resizeGui(mc);
               Game.open(mc, new dev.chunkatlas.minimap.gui.WaypointsScreen(title, w));
               next(now);
            }
         }
         case 1 -> {
            if (since > 1200L && editor != null) {
               say("colour picker at " + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
               editor.tourPicker();
               next(now);
            }
         }
         case 2, 3, 4, 5 -> {
            if (since > 800L && editor != null) {
               ColourPicker picker = editor.tourPickerWidget();
               int[] spot = switch (step) {
                  case 2 -> picker.tourRingAt(0.33);
                  case 3 -> picker.tourSquareAt(0.7, 0.6);
                  default -> picker.tourRingAt(0.85);
               };
               if (step == 5) {
                  editor.tourHex("#FF8800");
               } else {
                  editor.tourClick(spot[0], spot[1]);
               }

               say("colourpicker: " + editor.tourColour());
               next(now);
            }
         }
         case 6 -> {
            if (since > 800L) {
               shot(mc, "colourpicker-427x240");
               mc.options.guiScale().set(1);
               Game.resizeGui(mc);
               next(now);
            }
         }
         case 7 -> {
            if (since > 1200L && editor != null) {
               say("colour picker at " + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
               editor.tourPicker();
               next(now);
            }
         }
         case 8 -> {
            if (since > 1200L) {
               shot(mc, "colourpicker-854x480");
               mc.options.guiScale().set(0);
               Game.resizeGui(mc);
               dev.chunkatlas.minimap.waypoint.Waypoints.all().clear();
               next(now);
            }
         }
         default -> finish(mc);
      }
   }

   private static String seedWasStyle;
   private static boolean seedWasUnderground;
   private static dev.chunkatlas.minimap.Config.Cave seedWasCave;
   private static dev.chunkatlas.minimap.Config.Shape seedWasShape;
   private static int seedWasZoom;
   private static boolean seedWasEnabled;
   private static boolean seedWasAgreed;
   private static int seedWasDistance;

   private static void minimapSeedTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      dev.chunkatlas.minimap.Config c = dev.chunkatlas.minimap.Config.get();
      dev.chunkatlas.minimap.map.SeedTiles seed = dev.chunkatlas.minimap.Minimap.CACHE.seed();
      boolean settled = Game.screen(mc) == null && (seed.idle() || since > 60000L);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && mc.getSingleplayerServer() != null && since > 3000L) {
               seedWasEnabled = c.enabled;
               seedWasShape = c.shape;
               seedWasZoom = c.zoom;
               c.enabled = true;
               seedWasAgreed = c.seedMapAgreed;
               c.seedMap = true;
               c.seedMapAgreed = true;
               c.shape = dev.chunkatlas.minimap.Config.Shape.SQUARE;
               c.zoom = 0;
               seedWasStyle = dev.chunkatlas.Settings.mapStyle();
               seedWasUnderground = dev.chunkatlas.Settings.undergroundCaves();
               seedWasCave = c.cave;
               seedWasDistance = mc.options.renderDistance().get();
               mc.options.renderDistance().set(6);
               java.nio.file.Path root = mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
               java.nio.file.Path newer = root.resolve("dimensions/minecraft/overworld/region");
               java.nio.file.Path regions = Files.isDirectory(newer) ? newer : root.resolve("region");
               int rz = mc.player.getBlockZ() >> 9;
               int east = Integer.MIN_VALUE;
               try (java.util.stream.Stream<Path> files = Files.list(regions)) {
                  for (Path f : (Iterable<Path>)files::iterator) {
                     String[] p = f.getFileName().toString().split("\\.");
                     if (p.length == 4 && p[0].equals("r") && p[3].equals("mca") && Integer.parseInt(p[2]) == rz) {
                        east = Math.max(east, Integer.parseInt(p[1]));
                     }
                  }
               } catch (IOException | RuntimeException e) {
                  say("could not list the regions: " + e);
               }

               int x = east == Integer.MIN_VALUE ? mc.player.getBlockX() : (east + 1) * 512 - 48;
               int z = mc.player.getBlockZ();
               say("seed on the minimap: going to " + x + "," + z + " (east edge of region row " + rz + ")");
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               server.execute(() -> {
                  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
                  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "spreadplayers " + x + " " + z + " 0 24 false @a");
               });
               next(now);
            } else if (Game.screen(mc) != null && since > 2000L) {
               Game.open(mc, null);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 8000L && settled) {
               say("square after " + since + " ms at " + mc.player.getBlockX() + "," + mc.player.getBlockZ() + ", render distance "
                  + mc.options.getEffectiveRenderDistance() + ": " + seed.stats());
               shot(mc, "minimap-seed");
               c.shape = dev.chunkatlas.minimap.Config.Shape.CIRCLE;
               next(now);
            }
         }
         case 3 -> {
            if (since > 3000L && settled) {
               say("round: " + seed.stats());
               shot(mc, "minimap-seed-circle");
               dev.chunkatlas.Settings.mapStyle("classic");
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set midnight"));
               next(now);
            }
         }
         case 4 -> {
            if (since > 6000L && settled) {
               say("night: " + seed.stats());
               shot(mc, "minimap-seed-night");
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon"));
               dev.chunkatlas.Settings.undergroundCaves(true);
               c.cave = dev.chunkatlas.minimap.Config.Cave.ALWAYS;
               next(now);
            }
         }
         case 5 -> {
            if (since > 6000L && settled) {
               say("cave: " + seed.stats());
               shot(mc, "minimap-seed-cave");
               dev.chunkatlas.Settings.mapStyle(seedWasStyle);
               dev.chunkatlas.Settings.undergroundCaves(seedWasUnderground);
               c.cave = seedWasCave;
               c.shape = seedWasShape;
               c.zoom = seedWasZoom;
               c.enabled = seedWasEnabled;
               c.seedMap = false;
               c.seedMapAgreed = seedWasAgreed;
               mc.options.renderDistance().set(seedWasDistance);
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void pasteTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen && ++titleTicks >= 60) {
               title = screen;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               map.tourEdit(true);
               map.tourSelect(3, 2);
               say("before: " + map.tourState());
               map.tourCopy();
               next(now);
            }
         }
         case 2 -> {
            if (since > 500L && map.tourIdle()) {
               say("copy: " + map.tourBanner());
               map.tourPaste();
               say("pasting: " + map.tourPasting());
               next(now);
            }
         }
         case 3 -> {
            if (since > 800L) {
               shot(mc, "paste-preview");
               map.tourPlace(40, 0);
               next(now);
            }
         }
         case 4 -> {
            if (screen instanceof ConfirmEditScreen confirm) {
               if (since > 1200L) {
                  shot(mc, "paste-confirm");
                  confirm.go();
                  next(now);
               }
            } else if (since > 20000L) {
               say("no confirm came up: " + map.tourBanner());
               finish(mc);
            }
         }
         case 5 -> {
            if (screen == map && ready(since, 1500L, 40000L)) {
               map.tourPan(40 * 16, 0);
               next(now);
            } else if (since > 60000L) {
               say("the paste did not come back to the map");
               finish(mc);
            }
         }
         case 6 -> {
            if (ready(since, 1500L, 30000L)) {
               shot(mc, "paste-after");
               say("after: " + map.tourState() + " banner " + map.tourBanner());
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static double blendX;
   private static double blendZ;
   private static Path blendRegions;

   private static String chunkNote(Path regionFolder, int cx, int cz) {
      Path file = regionFolder.resolve("r." + (cx >> 5) + "." + (cz >> 5) + ".mca");
      int index = (cz & 31) << 5 | cx & 31;
      try (dev.chunkatlas.engine.RegionFile region = dev.chunkatlas.engine.RegionFile.open(file)) {
         if (!region.header().present(index)) {
            return "absent";
         }

         java.util.Map<String, Object> root = dev.chunkatlas.engine.Nbt.read(region.chunk(index).data());
         return "present, blending " + root.get("blending_data") + ", status " + root.get("Status");
      } catch (java.io.IOException | RuntimeException e) {
         return "unreadable " + e;
      }
   }

   private static void newWorldTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               String name = String.valueOf(ASKED.get("newworldtour"));
               Game.createFreshLevel(mc, name, null, t);
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 25000L) {
               net.minecraft.core.BlockPos spawn = mc.player.blockPosition();
               say("new world seed " + mc.getSingleplayerServer().overworld().getSeed() + ", player at " + spawn.getX() + " " + spawn.getY() + " " + spawn.getZ()
                  + ", chunk " + (spawn.getX() >> 4) + "," + (spawn.getZ() >> 4));
               finish(mc);
            } else if (Game.screen(mc) != null && since > 4000L && mc.level != null) {
               Game.open(mc, null);
            }
         }
         default -> finish(mc);
      }
   }

   private static int[] forcedAt;

   private static void loadedTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (playing(mc) && since > 8000L) {
               forcedAt = new int[]{Math.floorDiv(mc.player.getBlockX(), 16) + 48, Math.floorDiv(mc.player.getBlockZ(), 16)};
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               String dim = Ids.of(mc.player.level().dimension());
               String here = forcedAt[0] * 16 + " " + forcedAt[1] * 16;
               String east = (forcedAt[0] + 1) * 16 + " " + forcedAt[1] * 16;
               server.execute(() -> {
                  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "execute in " + dim + " run forceload add " + here);
                  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "execute in " + dim + " run forceload add " + east);
               });
               say("force-loading chunks " + forcedAt[0] + "," + forcedAt[1] + " and " + (forcedAt[0] + 1) + "," + forcedAt[1] + " in " + dim
                  + "; player in chunk " + Math.floorDiv(mc.player.getBlockX(), 16) + "," + Math.floorDiv(mc.player.getBlockZ(), 16));
               next(now);
            }
         }
         case 2, 12 -> {
            if (playing(mc) && since > 6000L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            } else if (screen != null && since > 2000L && !(screen instanceof MapScreen)) {
               Game.open(mc, null);
            }
         }
         case 3, 13 -> {
            if (screen instanceof MapScreen m && since > 3000L) {
               map = m;
               dev.chunkatlas.Settings.loadedChunks(true);
               dev.chunkatlas.Settings.loadedTab(0);
               say("layer " + (m.loadedLayer().unavailable() == null ? "available" : m.loadedLayer().unavailable()));
               next(now);
            } else if (since > 30000L) {
               say("no map after the key");
               finish(mc);
            }
         }
         case 4, 14 -> {
            if (since > 3000L) {
               say("snapshot: " + map.loadedLayer().tourSummary());
               say(map.loadedLayer().tourAt(forcedAt[0], forcedAt[1]));
               say(map.loadedLayer().tourAt(forcedAt[0] + 1, forcedAt[1]));
               say(map.loadedLayer().tourAt(Math.floorDiv(mc.player.getBlockX(), 16), Math.floorDiv(mc.player.getBlockZ(), 16)));
               sayForced(mc);
               shot(mc, step == 14 ? "loaded-after" : "loaded-level");
               dev.chunkatlas.Settings.loadedTab(1);
               step = step == 14 ? 15 : 5;
               at = now;
            }
         }
         case 5 -> {
            if (since > 1500L) {
               shot(mc, "loaded-by");
               dev.chunkatlas.Settings.loadedTab(2);
               next(now);
            }
         }
         case 6 -> {
            if (since > 1500L) {
               shot(mc, "loaded-generation");
               dev.chunkatlas.Settings.loadedTab(0);
               say(map.loadedLayer().tourStep(1));
               next(now);
            }
         }
         case 7 -> {
            if (since > 2000L) {
               shot(mc, "loaded-step");
               int bx = forcedAt[0] * 16 + 8;
               int bz = forcedAt[1] * 16 + 8;
               map.centreOn(map.seedDimension(), bx, bz, -1, -1);
               map.tourContext(bx, bz);
               next(now);
            }
         }
         case 8 -> {
            if (since > 1500L) {
               shot(mc, "loaded-context");
               map.tourCloseMenu();
               map.tourEdit(true);
               map.tourSelect(0, 0);
               say("selected for Change fields: " + map.tourState());
               map.tourOpenFields();
               next(now);
            }
         }
         case 9 -> {
            if (screen instanceof FieldsScreen f && since > 800L) {
               f.tourTick("force_load", "off");
               next(now);
            } else if (since > 5000L) {
               say("Change fields didn't open (the force-loaded chunk isn't saved yet?)");
               step = 11;
               at = now;
            }
         }
         case 10 -> {
            if (screen instanceof FieldsScreen f && since > 800L) {
               shot(mc, "loaded-fields");
               f.tourGo();
               next(now);
            }
         }
         case 11 -> {
            if (since > 2000L) {
               say("after Change fields: " + map.tourBanner());
               sayForced(mc);
               map.tourEdit(false);
               Game.open(mc, null);
               next(now);
            }
         }
         case 15 -> {
            if (since > 1500L) {
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void sayForced(Minecraft mc) {
      net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
      String dim = Ids.of(mc.player.level().dimension());
      server.execute(() -> {
         net.minecraft.server.level.ServerLevel level = dev.chunkatlas.net.ServerLoads.level(server, dim);
         List<String> out = new java.util.ArrayList<>();
         for (long p : level == null ? new long[0] : dev.chunkatlas.port.Tickets.forced(level)) {
            out.add(net.minecraft.world.level.ChunkPos.getX(p) + "," + net.minecraft.world.level.ChunkPos.getZ(p));
         }

         say("the game's force-loaded chunks in " + dim + ": " + out);
      });
   }

   private static int mobZoom;

   private static void mobTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      dev.chunkatlas.minimap.Config cfg = dev.chunkatlas.minimap.Config.get();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && mc.getSingleplayerServer() != null && Game.screen(mc) == null && since > 6000L) {
               String[] kinds = {"zombie", "skeleton", "creeper", "spider", "enderman", "witch", "cow", "pig", "sheep", "chicken", "villager", "wolf", "fox", "iron_golem", "slime", "goat"};
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               server.execute(() -> {
                  List<String> commands = new java.util.ArrayList<>(List.of("difficulty normal", "time set noon"));
                  for (int i = 0; i < kinds.length; i++) {
                     double a = Math.PI * 2.0 * i / kinds.length;
                     double r = 6.0 + i % 3 * 3.0;
                     commands.add(String.format(java.util.Locale.ROOT, "execute at @p run summon minecraft:%s ~%.1f ~ ~%.1f {NoAI:1b,PersistenceRequired:1b,Rotation:[%df,0f]}",
                        kinds[i], Math.cos(a) * r, Math.sin(a) * r, i * 45));
                  }

                  commands.add("execute at @p run summon minecraft:bat ~3 ~14 ~3 {NoAI:1b,PersistenceRequired:1b}");
                  commands.add("effect give @e[type=!player] fire_resistance infinite 0 true");
                  for (String c : commands) {
                     server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c);
                  }
               });
               next(now);
            } else if (Game.screen(mc) != null && since > 2000L && !(Game.screen(mc) instanceof MapScreen)) {
               Game.open(mc, null);
            }
         }
         case 2 -> {
            if (since > 3000L) {
               mobZoom = cfg.zoom;
               cfg.enabled = true;
               cfg.radar = true;
               cfg.radarGroups = dev.chunkatlas.engine.RadarRules.defaults();
               cfg.zoom = 5;
               StringBuilder seen = new StringBuilder();
               List<net.minecraft.world.entity.Entity> near = new MobMarks.Near().collect(mc, mc.player, cfg);
               for (net.minecraft.world.entity.Entity e : near) {
                  dev.chunkatlas.engine.RadarRules.Kind kind = MobMarks.kind(e);
                  seen.append(' ').append(net.minecraft.world.entity.EntityType.getKey(e.getType()).getPath())
                     .append(MobMarks.hasFace(e) ? " face" : " dot")
                     .append('/').append(kind.id);
               }

               say("mobs near you: " + near.size() + seen);
               next(now);
            }
         }
         case 3, 4, 5 -> {
            if (since > 1500L && Game.screen(mc) == null) {
               shot(mc, "mobs-minimap-" + mobMark(cfg).name().toLowerCase(java.util.Locale.ROOT));
               mobMark(cfg, dev.chunkatlas.engine.RadarRules.Mark.values()[(mobMark(cfg).ordinal() + 1) % 3]);
               if (step == 5) {
                  cfg.zoom = mobZoom;
                  dev.chunkatlas.Settings.mobs(true);
                  dev.chunkatlas.InGame.open(mc, null);
                  map = Game.screen(mc) instanceof MapScreen m ? m : null;
                  say("map open: " + (map != null));
               }

               next(now);
            }
         }
         case 6 -> {
            if (map == null) {
               finish(mc);
            } else if (since > 4000L) {
               map.tourZoom(2.0);
               next(now);
            }
         }
         case 7, 8, 9 -> {
            if (since > 2500L) {
               shot(mc, "mobs-map-" + mobMark(cfg).name().toLowerCase(java.util.Locale.ROOT));
               mobMark(cfg, dev.chunkatlas.engine.RadarRules.Mark.values()[(mobMark(cfg).ordinal() + 1) % 3]);
               next(now);
            }
         }
         default -> {
            dev.chunkatlas.Settings.mobs(false);
            finish(mc);
         }
      }
   }

   private static dev.chunkatlas.engine.RadarRules.Mark mobMark(dev.chunkatlas.minimap.Config cfg) {
      return cfg.radar(dev.chunkatlas.engine.RadarRules.Kind.HOSTILE).mark();
   }

   private static void mobMark(dev.chunkatlas.minimap.Config cfg, dev.chunkatlas.engine.RadarRules.Mark mark) {
      for (dev.chunkatlas.engine.RadarRules.Kind k : dev.chunkatlas.engine.RadarRules.Kind.values()) {
         if (k != dev.chunkatlas.engine.RadarRules.Kind.ITEMS && k != dev.chunkatlas.engine.RadarRules.Kind.OTHER) {
            dev.chunkatlas.engine.RadarRules.Group g = cfg.radar(k);
            cfg.radar(k, new dev.chunkatlas.engine.RadarRules.Group(g.id(), g.on(), g.colour(), g.names(), mark));
         }
      }
   }

   private static java.util.List<dev.chunkatlas.engine.RadarRules.Group> radarWas;
   private static int radarZoom;
   private static int radarScale;

   private static int playersView;
   private static java.util.List<dev.chunkatlas.engine.RadarRules.Group> playersWas;
   private static dev.chunkatlas.minimap.Config.Shape playersShape;
   private static int playersZoom;

   private static void fakePlayer(Minecraft mc, int i, String name, double x, double y, double z, boolean npc) {
      long high = 0x1234_0000_0000_0000L + ((long)i << 32);
      java.util.UUID id = new java.util.UUID((high & ~0xF000L) | (npc ? 0x2000L : 0x4000L), 0x8000_0000_0000_0000L + i);
      net.minecraft.client.player.RemotePlayer p = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(id, name));
      p.setPos(x, y, z);
      p.setOldPosAndRot();
      try {
         for (java.lang.reflect.Method m : net.minecraft.client.multiplayer.ClientLevel.class.getMethods()) {
            Class<?>[] t = m.getParameterTypes();
            if (m.getName().equals("addEntity") && t.length == 1 && t[0].isAssignableFrom(p.getClass())) {
               m.invoke(mc.level, p);
               return;
            }

            if (m.getName().equals("addPlayer") && t.length == 2 && t[0] == int.class) {
               m.invoke(mc.level, -1000 - i, p);
               return;
            }
         }

         for (java.lang.reflect.Method m : net.minecraft.client.multiplayer.ClientLevel.class.getMethods()) {
            Class<?>[] t = m.getParameterTypes();
            if (m.getName().equals("addEntity") && t.length == 2 && t[0] == int.class) {
               m.invoke(mc.level, -1000 - i, p);
               return;
            }
         }
      } catch (ReflectiveOperationException e) {
         say("could not add a player: " + e);
      }
   }

   private static void playersTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      dev.chunkatlas.minimap.Config cfg = dev.chunkatlas.minimap.Config.get();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               if (ASKED.containsKey("join")) {
                  Game.connect(mc, t, "Chunk Atlas test", "localhost:25599");
               } else {
                  Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               }

               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > (ASKED.containsKey("join") ? 25000L : 6000L)) {
               String[] words = {"Alder", "Birch", "Cedar", "Dune", "Ember", "Fjord", "Gale", "Heath", "Iris", "Juniper", "Kelp", "Lark", "Moss", "Nettle", "Oak",
                  "Pebble", "Quill", "Reed", "Sage", "Thistle", "Umber", "Vale", "Willow", "Yarrow", "Zinnia", "Basalt", "Coral", "Drift", "Flint", "Glen"};
               for (int i = 0; i < (ASKED.containsKey("join") ? 0 : 30); i++) {
                  double a = Math.PI * 2.0 * i / 30.0 * 3.0;
                  double r = 4.0 + 16.0 * (i % 10) / 9.0;
                  double x = mc.player.getX() + Math.cos(a) * r + (i % 5 == 4 ? 1.0 : 0.0);
                  double z = mc.player.getZ() + Math.sin(a) * r;
                  fakePlayer(mc, i, words[i] + (i % 7 == 0 ? "_Long_Name_" + i : ""), x, mc.player.getY(), z, i % 4 == 3);
               }

               playersWas = cfg.radarGroups;
               playersShape = cfg.shape;
               playersZoom = cfg.zoom;
               UNDO.add(() -> {
                  cfg.radarGroups = playersWas;
                  cfg.shape = playersShape;
                  cfg.zoom = playersZoom;
               });
               cfg.enabled = true;
               cfg.radar = true;
               cfg.zoom = 5;
               playersView = 0;
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 3500L) {
               say("players: " + dev.chunkatlas.minimap.Minimap.HUD.radarCounts() + ", level holds " + mc.level.players().size());
               next(now);
            }
         }
         case 3 -> {
            if (since > 2000L && Game.screen(mc) == null) {
               boolean names = playersView % 2 == 0;
               boolean round = playersView >= 2;
               cfg.shape = round ? dev.chunkatlas.minimap.Config.Shape.CIRCLE : dev.chunkatlas.minimap.Config.Shape.SQUARE;
               cfg.radarGroups = dev.chunkatlas.engine.RadarRules.withNames(dev.chunkatlas.engine.RadarRules.defaults(), names);
               if (since > 3000L) {
                  shot(mc, "players-minimap-" + (round ? "round" : "square") + (names ? "-names" : "-heads"));
                  playersView++;
                  if (playersView == 4) {
                     cfg.shape = playersShape;
                     dev.chunkatlas.InGame.open(mc, null);
                     map = Game.screen(mc) instanceof MapScreen m ? m : null;
                     say("map open: " + (map != null));
                     playersView = 0;
                     step = 4;
                  }

                  at = now;
               }
            }
         }
         case 4 -> {
            if (map == null) {
               finish(mc);
            } else if (since > 3500L) {
               boolean names = playersView == 0;
               cfg.radarGroups = dev.chunkatlas.engine.RadarRules.withNames(dev.chunkatlas.engine.RadarRules.defaults(), names);
               if (since > 5000L || playersView > 0 && since > 1500L) {
                  shot(mc, "players-map-" + (names ? "names" : "heads"));
                  playersView++;
                  at = now;
                  if (playersView == 2) {
                     finish(mc);
                  }
               }
            }
         }
         default -> finish(mc);
      }
   }

   private static void radarTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      dev.chunkatlas.minimap.Config c = dev.chunkatlas.minimap.Config.get();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && mc.getSingleplayerServer() != null && Game.screen(mc) == null && since > 6000L) {
               String[] kinds = {"zombie", "cow", "wolf", "villager"};
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               server.execute(() -> {
                  List<String> commands = new java.util.ArrayList<>(List.of("difficulty normal", "time set noon"));
                  for (int i = 0; i < kinds.length; i++) {
                     commands.add(String.format(java.util.Locale.ROOT, "execute at @p run summon minecraft:%s ~%d ~ ~%d {NoAI:1b,PersistenceRequired:1b}", kinds[i], 4 + i * 2, i % 2 == 0 ? 5 : -5));
                  }

                  commands.add("execute at @p run summon minecraft:cat ~-5 ~ ~4 {NoAI:1b,PersistenceRequired:1b,Owner:[I;1,2,3,4]}");
                  commands.add("execute at @p run summon minecraft:tnt ~-4 ~ ~-4 {fuse:32767}");
                  commands.add("execute at @p run summon minecraft:minecart ~1 ~ ~7");
                  commands.add("execute at @p run summon minecraft:item ~-2 ~ ~-7 {Item:{id:\"minecraft:diamond\",count:1},Age:-32768,PickupDelay:32767}");
                  commands.add("effect give @e[type=!player] fire_resistance infinite 0 true");
                  for (String command : commands) {
                     server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
                  }
               });
               radarWas = c.radarGroups;
               radarZoom = c.zoom;
               c.enabled = true;
               c.radar = true;
               c.zoom = 5;
               c.radarGroups = dev.chunkatlas.engine.RadarRules.withNames(dev.chunkatlas.engine.RadarRules.defaults(), true);
               for (dev.chunkatlas.engine.RadarRules.Kind k : List.of(dev.chunkatlas.engine.RadarRules.Kind.ITEMS, dev.chunkatlas.engine.RadarRules.Kind.OTHER)) {
                  dev.chunkatlas.engine.RadarRules.Group g = c.radar(k);
                  c.radar(k, new dev.chunkatlas.engine.RadarRules.Group(g.id(), true, g.colour(), g.names(), g.mark()));
               }

               radarScale = 2;
               mc.options.guiScale().set(radarScale);
               Game.resizeGui(mc);
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 3500L && Game.screen(mc) == null) {
               int w = mc.getWindow().getGuiScaledWidth();
               int h = mc.getWindow().getGuiScaledHeight();
               say("radar: " + dev.chunkatlas.minimap.Minimap.HUD.radarCounts() + ", screen " + w + "x" + h);
               say("radar-kinds: items " + dev.chunkatlas.minimap.Minimap.HUD.radarCount(dev.chunkatlas.engine.RadarRules.Kind.ITEMS)
                  + ", other " + dev.chunkatlas.minimap.Minimap.HUD.radarCount(dev.chunkatlas.engine.RadarRules.Kind.OTHER));
               shot(mc, "radar-hud-" + w + "x" + h);
               settings = new SettingsScreen(null);
               Game.open(mc, settings);
               settings.tourTab(SettingsScreen.MINIMAP);
               settings.tourScroll(520);
               next(now);
            }
         }
         case 3 -> {
            if (since > 1500L) {
               shot(mc, "radar-settings-" + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
               settings.tourScroll(680);
               next(now);
            }
         }
         case 4 -> {
            if (since > 1000L) {
               shot(mc, "radar-settings-more-" + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
               Game.open(mc, null);
               if (radarScale == 2) {
                  radarScale = 1;
                  mc.options.guiScale().set(radarScale);
                  Game.resizeGui(mc);
                  step = 2;
                  at = now;
               } else {
                  next(now);
               }
            }
         }
         case 5 -> {
            radarAll = radarMarked();
            radarFilterWas = c.radarFilter;
            c.radarFilterList = new java.util.ArrayList<>();
            c.addRadarFilterEntry("minecraft:cow");
            c.radarFilter(dev.chunkatlas.engine.RadarRules.Filter.SHOW_ONLY);
            next(now);
         }
         case 6 -> {
            if (since > 2500L) {
               say("radar-filter: only cow, shown " + radarMarked() + " of " + radarAll);
               c.radarFilterList = new java.util.ArrayList<>();
               c.addRadarFilterEntry("minecraft:*");
               c.radarFilter(dev.chunkatlas.engine.RadarRules.Filter.HIDE);
               next(now);
            }
         }
         case 7 -> {
            if (since > 2500L) {
               say("radar-filter: hide minecraft, shown " + radarMarked() + " of " + radarAll);
               settings = new SettingsScreen(null);
               Game.open(mc, settings);
               settings.tourTab(SettingsScreen.MINIMAP);
               settings.tourScroll(700);
               next(now);
            }
         }
         case 8 -> {
            if (since > 1500L) {
               shot(mc, "radar-filter-settings-" + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
               Game.open(mc, null);
               next(now);
            }
         }
         case 9 -> {
            mc.options.guiScale().set(0);
            Game.resizeGui(mc);
            c.radarGroups = radarWas;
            c.radarFilterList = new java.util.ArrayList<>();
            c.radarFilter(radarFilterWas);
            c.zoom = radarZoom;
            c.save();
            finish(mc);
         }
         default -> finish(mc);
      }
   }

   private static dev.chunkatlas.engine.RadarRules.Filter radarFilterWas;
   private static int radarAll;

   private static int radarMarked() {
      int n = 0;
      for (dev.chunkatlas.engine.RadarRules.Kind k : dev.chunkatlas.engine.RadarRules.Kind.values()) {
         n += k == dev.chunkatlas.engine.RadarRules.Kind.PLAYERS ? 0 : dev.chunkatlas.minimap.Minimap.HUD.radarCount(k);
      }

      return n;
   }

   private static void toastTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      dev.chunkatlas.minimap.Config c = dev.chunkatlas.minimap.Config.get();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 6000L) {
               c.enabled = true;
               c.anchorRight = true;
               c.anchorBottom = false;
               Game.toast(mc, "Chunk Atlas", "Toast over the minimap");
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 1200L) {
               say("toast: shown with minimap");
               shot(mc, "toast-minimap");
               InGame.open(mc, null);
               next(now);
            }
         }
         case 3 -> {
            if (since > 3000L && Game.screen(mc) instanceof MapScreen) {
               Game.toast(mc, "Chunk Atlas", "Toast over the map");
               next(now);
            } else if (since > 15000L) {
               say("the map did not open");
               finish(mc);
            }
         }
         case 4 -> {
            if (since > 1200L) {
               say("toast: shown with map");
               shot(mc, "toast-map");
               Game.open(mc, null);
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void dimTeleportTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 6000L) {
               say("before: " + Ids.of(mc.player.level().dimension()) + " " + mc.player.blockPosition());
               press(mc, "key.chunkatlas.open");
               next(now);
            }
         }
         case 2 -> {
            if (Game.screen(mc) instanceof MapScreen m && since > 3000L) {
               m.tourShow("minecraft:the_nether");
               next(now);
            }
         }
         case 3 -> {
            if (Game.screen(mc) instanceof MapScreen m && since > 3000L) {
               m.tourTeleport(40, 40);
               next(now);
            }
         }
         case 4 -> {
            if (since > 8000L) {
               say("after: " + Ids.of(mc.player.level().dimension()) + " " + mc.player.blockPosition());
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void findSelectTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               dev.chunkatlas.Settings.editWithoutCheats(true);
               map.tourEdit(true);
               map.tourFind("f1;all;DISTANCE_SPAWN:AT_MOST:300");
               next(now);
            }
         }
         case 2 -> {
            if (since > 2000L && map.tourIdle()) {
               say("after Find: " + map.tourBanner() + " | " + map.tourState());
               shot(mc, "find-selected");
               finish(mc);
            } else if (since > 60000L) {
               say("Find never finished");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void findRulesTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (playing(mc) && since > 8000L) {
               press(mc, "key.chunkatlas.open");
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (screen instanceof MapScreen m && since > 3000L) {
               map = m;
               boolean wasCheats = dev.chunkatlas.Settings.editWithoutCheats();
               UNDO.add(() -> dev.chunkatlas.Settings.editWithoutCheats(wasCheats));
               dev.chunkatlas.Settings.editWithoutCheats(true);
               m.tourEdit(true);
               dev.chunkatlas.engine.ChunkFilter.Field x = dev.chunkatlas.engine.ChunkFilter.Field.CHUNK_X;
               dev.chunkatlas.engine.ChunkFilter.Op atLeast = dev.chunkatlas.engine.ChunkFilter.Op.AT_LEAST;
               dev.chunkatlas.engine.ChunkFilter filter = new dev.chunkatlas.engine.ChunkFilter(java.util.List.of(
                  new dev.chunkatlas.engine.ChunkFilter.Condition(x, atLeast, -100L),
                  new dev.chunkatlas.engine.ChunkFilter.Condition(x, dev.chunkatlas.engine.ChunkFilter.Op.AT_MOST, 100L),
                  new dev.chunkatlas.engine.ChunkFilter.Condition(dev.chunkatlas.engine.ChunkFilter.Field.NBT, dev.chunkatlas.engine.ChunkFilter.Op.EQUALS, 0L, "Status", 0, "minecraft:full"),
                  new dev.chunkatlas.engine.ChunkFilter.Condition(dev.chunkatlas.engine.ChunkFilter.Field.DISTANCE_SPAWN, dev.chunkatlas.engine.ChunkFilter.Op.LESS, 8L, "", 1)
               ), true).withGroupModes(java.util.List.of(dev.chunkatlas.engine.ChunkFilter.GroupMode.NONE));
               say("findrules: filter " + filter.encode());
               m.tourFind(filter.encode());
               next(now);
            } else if (since > 30000L) {
               say("no map after the key");
               finish(mc);
            }
         }
         case 3 -> {
            if (since > 2000L && map.tourIdle()) {
               String state = map.tourState();
               java.util.regex.Matcher selected = java.util.regex.Pattern.compile("(\\d+) selected").matcher(state);
               java.util.regex.Matcher total = java.util.regex.Pattern.compile("(\\d+) chunks in").matcher(state);
               say("findrules: matched " + (selected.find() ? selected.group(1) : "?") + " of " + (total.find() ? total.group(1) : "?"));
               map.tourOpenFilter();
               mc.options.guiScale().set(4);
               Game.resizeGui(mc);
               next(now);
            } else if (since > 120000L) {
               say("findrules: the search never finished");
               finish(mc);
            }
         }
         case 4 -> {
            if (since > 1500L) {
               shot(mc, "findrules-" + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
               mc.options.guiScale().set(2);
               Game.resizeGui(mc);
               next(now);
            }
         }
         case 5 -> {
            if (since > 1500L) {
               shot(mc, "findrules-" + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
               mc.options.guiScale().set(0);
               Game.resizeGui(mc);
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static int[] clipBox;
   private static boolean pasteHeld;

   private static void clipBlendTour(Minecraft mc, String tour) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      String[] arg = String.valueOf(ASKED.get(tour)).split("@");
      int blend = arg.length > 1 ? Integer.parseInt(arg[1]) : 4;
      boolean smart = tour.equals("smartblendtour");
      String shots = smart ? "smartblend-" : "clipblend-";
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen && ++titleTicks >= 60) {
               title = screen;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               dev.chunkatlas.engine.ChunkClips.Clip clip = null;
               for (dev.chunkatlas.engine.ChunkClips.Clip c : dev.chunkatlas.engine.ChunkClips.list(dev.chunkatlas.ChunkAtlas.home())) {
                  if (c.name().equalsIgnoreCase(arg[0])) {
                     clip = c;
                  }
               }

               if (clip == null) {
                  say("no export named " + arg[0]);
                  finish(mc);
                  return;
               }

               dev.chunkatlas.engine.ChunkSelection chunks = dev.chunkatlas.engine.ChunkClips.chunks(clip.folder());
               int[] box = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
               chunks.forEach((x, z) -> {
                  box[0] = Math.min(box[0], x);
                  box[1] = Math.min(box[1], z);
                  box[2] = Math.max(box[2], x);
                  box[3] = Math.max(box[3], z);
               });
               clipBox = box;
               say("export " + clip.name() + ": " + chunks.size() + " chunks, x " + box[0] + ".." + box[2] + ", z " + box[1] + ".." + box[3] + ", blend " + blend);
               int wasBlend = dev.chunkatlas.Settings.pasteBlend();
               boolean wasSmart = dev.chunkatlas.Settings.pasteSmart();
               boolean wasCheats = dev.chunkatlas.Settings.editWithoutCheats();
               UNDO.add(() -> {
                  dev.chunkatlas.Settings.pasteBlend(wasBlend);
                  dev.chunkatlas.Settings.pasteSmart(wasSmart);
                  dev.chunkatlas.Settings.editWithoutCheats(wasCheats);
               });
               dev.chunkatlas.Settings.pasteBlend(blend);
               dev.chunkatlas.Settings.pasteSmart(smart);
               pasteHeld = false;
               dev.chunkatlas.Settings.editWithoutCheats(true);
               map.startPaste(clip, chunks, null);
               next(now);
            }
         }
         case 2 -> {
            int dx = 0;
            int dz = 0;
            if (arg.length > 2) {
               String[] at2 = arg[2].split(",");
               dx = Integer.parseInt(at2[0]) - ((clipBox[0] + clipBox[2]) >> 1);
               dz = Integer.parseInt(at2[1]) - ((clipBox[1] + clipBox[3]) >> 1);
            }

            if (smart && !pasteHeld && since > 1500L) {
               map.tourHoldPaste(dx, dz);
               map.centreOn(map.seedDimension(), ((clipBox[0] + clipBox[2]) / 2.0 + dx) * 16.0 + 8.0, ((clipBox[1] + clipBox[3]) / 2.0 + dz) * 16.0 + 8.0, -1, -1);
               pasteHeld = true;
               at = now;
            } else if (smart && pasteHeld && (map.tourPasteSettled() || since > 30000L)) {
               say("smart blend: " + map.tourPasteState());
               shot(mc, shots + "paste-" + arg[0]);
               clipBox = new int[]{clipBox[0] + dx, clipBox[1] + dz, clipBox[2] + dx, clipBox[3] + dz};
               map.tourPlace(dx, dz);
               next(now);
            } else if (!smart && since > 1500L) {
               shot(mc, shots + "paste-" + arg[0]);
               clipBox = new int[]{clipBox[0] + dx, clipBox[1] + dz, clipBox[2] + dx, clipBox[3] + dz};
               map.tourPlace(dx, dz);
               next(now);
            }
         }
         case 3 -> {
            if (screen instanceof ConfirmEditScreen confirm) {
               if (since > 1200L) {
                  shot(mc, shots + "confirm-" + arg[0]);
                  confirm.go();
                  next(now);
               }
            } else if (since > 20000L) {
               say("no confirm came up: " + map.tourBanner());
               finish(mc);
            }
         }
         case 4 -> {
            if (screen == map && ready(since, 1500L, 60000L)) {
               Path regions = map.tourRegionFolder();
               blendRegions = regions;
               int cx = (clipBox[0] + clipBox[2]) >> 1;
               int cz = (clipBox[1] + clipBox[3]) >> 1;
               say("pasted centre " + chunkNote(regions, cx, cz));
               say("pasted east edge " + chunkNote(regions, clipBox[2], cz));
               for (int d = 1; d <= blend + 2; d++) {
                  say("east +" + d + ": " + chunkNote(regions, clipBox[2] + d, cz));
               }

               next(now);
            } else if (since > 90000L) {
               say("the paste did not come back to the map");
               finish(mc);
            }
         }
         case 5 -> {
            if (since > 1500L) {
               if (smart) {
                  say("smart blend placed with: " + map.tourPasteState());
               }

               shot(mc, shots + "map-before-" + arg[0]);
               Game.open(mc, title);
               next(now);
            }
         }
         case 6 -> {
            if (since > 1500L && Game.screen(mc) instanceof TitleScreen) {
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 7 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null) {
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               int x = clipBox[2] * 16 + 8 + blend * 16 / 2;
               int z = (clipBox[1] + clipBox[3]) * 8;
               server.execute(() -> {
                  var src = server.createCommandSourceStack();
                  server.getCommands().performPrefixedCommand(src, "time set noon");
                  server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
                  server.getCommands().performPrefixedCommand(src, "tp @a " + x + " 220 " + z + " 0 90");
               });
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 8 -> {
            if (Game.screen(mc) != null && since > 2000L) {
               Game.open(mc, null);
            }

            if (since > 35000L && Game.screen(mc) == null) {
               shot(mc, shots + "above-" + arg[0]);
               int x = clipBox[2] * 16 + 8 + blend * 16 + 40;
               int z = (clipBox[1] + clipBox[3]) * 8;
               mc.getSingleplayerServer().execute(() -> mc.getSingleplayerServer().getCommands().performPrefixedCommand(
                  mc.getSingleplayerServer().createCommandSourceStack(), "tp @a " + x + " 140 " + z + " 90 25"
               ));
               next(now);
            }
         }
         case 9 -> {
            if (since > 8000L) {
               shot(mc, shots + "side-" + arg[0]);
               int cz = (clipBox[1] + clipBox[3]) >> 1;
               for (int d = 1; d <= blend + 2; d++) {
                  say("after playing, east +" + d + ": " + chunkNote(blendRegions, clipBox[2] + d, cz));
               }

               say("after playing, pasted east edge " + chunkNote(blendRegions, clipBox[2], cz));
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void scaleTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      int scale = 1 + (step - 1) / 5;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         default -> {
            if (scale > 4) {
               mc.options.guiScale().set(0);
               Game.resizeGui(mc);
               finish(mc);
               return;
            }

            int sub = (step - 1) % 5;
            if (sub == 0 && since > 1500L && step > 1 && Game.screen(mc) instanceof SettingsScreen) {
               shot(mc, "scale" + (scale - 1) + "-keys");
            }

            if (sub == 0 && since > 1600L) {
               mc.options.guiScale().set(scale);
               Game.resizeGui(mc);
               Game.open(mc, map);
               map.tourEdit(false);
               next(now);
            } else if (sub == 1 && since > 2500L) {
               shot(mc, "scale" + scale + "-map");
               map.tourEdit(true);
               map.tourSelect(3, 2);
               next(now);
            } else if (sub == 2 && since > 1500L) {
               shot(mc, "scale" + scale + "-edit");
               map.tourPanel(true);
               next(now);
            } else if (sub == 3 && since > 1500L) {
               shot(mc, "scale" + scale + "-find");
               map.tourPanel(false);
               next(now);
            } else if (sub == 4 && since > 1500L) {
               shot(mc, "scale" + scale + "-settings");
               map.tourSettingsTab(SettingsScreen.KEYS);
               next(now);
            }
         }
      }
   }

   private static void blendTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen && ++titleTicks >= 60) {
               title = screen;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               map.tourEdit(true);
               map.tourSelect(3, 3);
               blendX = map.tourCentre()[0] + 40 * 16;
               blendZ = map.tourCentre()[1];
               map.tourCopy();
               next(now);
            }
         }
         case 2 -> {
            if (since > 500L && map.tourIdle()) {
               int wasBlend = dev.chunkatlas.Settings.pasteBlend();
               UNDO.add(() -> dev.chunkatlas.Settings.pasteBlend(wasBlend));
               dev.chunkatlas.Settings.pasteBlend(4);
               map.tourPaste();
               next(now);
            }
         }
         case 3 -> {
            if (since > 800L) {
               shot(mc, "blend-paste-bar");
               map.tourPlace(40, 0);
               next(now);
            }
         }
         case 4 -> {
            if (screen instanceof ConfirmEditScreen confirm) {
               if (since > 1200L) {
                  shot(mc, "blend-confirm");
                  confirm.go();
                  next(now);
               }
            } else if (since > 20000L) {
               say("no confirm came up: " + map.tourBanner());
               finish(mc);
            }
         }
         case 5 -> {
            if (screen == map && ready(since, 1500L, 40000L)) {
               Path regions = map.tourRegionFolder();
               blendRegions = regions;
               int cx = (int)Math.floor(blendX) >> 4;
               int cz = (int)Math.floor(blendZ) >> 4;
               say("pasted centre " + chunkNote(regions, cx, cz));
               say("pasted edge " + chunkNote(regions, cx + 3, cz));
               say("ring 2 out " + chunkNote(regions, cx + 5, cz));
               say("ring 4 out " + chunkNote(regions, cx + 7, cz));
               say("past the ring " + chunkNote(regions, cx + 9, cz));
               map.tourPan(40 * 16, 0);
               next(now);
            } else if (since > 60000L) {
               say("the paste did not come back to the map");
               finish(mc);
            }
         }
         case 6 -> {
            if (ready(since, 1500L, 30000L)) {
               shot(mc, "blend-map-before");
               Game.open(mc, title);
               next(now);
            }
         }
         case 7 -> {
            if (since > 1500L && Game.screen(mc) instanceof TitleScreen) {
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 8 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null) {
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               String x = String.valueOf((int)blendX);
               String z = String.valueOf((int)blendZ);
               server.execute(() -> {
                  var src = server.createCommandSourceStack();
                  server.getCommands().performPrefixedCommand(src, "time set noon");
                  server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
                  server.getCommands().performPrefixedCommand(src, "tp @a " + x + " 200 " + z + " 0 90");
               });
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 9 -> {
            if (Game.screen(mc) != null && since > 2000L) {
               Game.open(mc, null);
            }

            if (since > 30000L && Game.screen(mc) == null) {
               shot(mc, "blend-world-above");
               Path regions = blendRegions;
               if (regions != null) {
                  int cx = (int)Math.floor(blendX) >> 4;
                  int cz = (int)Math.floor(blendZ) >> 4;
                  say("after playing, ring 2 out " + chunkNote(regions, cx + 5, cz));
               }

               press(mc, "key.chunkatlas.open");
               next(now);
            }
         }
         case 10 -> {
            if (since > 6000L) {
               shot(mc, "blend-map-after");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void seedLookTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen && ++titleTicks >= 60) {
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 3000L) {
               mc.player.connection.sendCommand("spreadplayers -584 -146 0 6 false @s");
               next(now);
            } else if (since > 90000L) {
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 3000L) {
               dev.chunkatlas.InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            }
         }
         case 3 -> {
            if (map == null) {
               finish(mc);
            } else if (ready(since, 2000L, 30000L)) {
               map.tourZoom(0.125);
               next(now);
            }
         }
         case 4 -> {
            if (since > 4000L && !seedToggled) {
               shot(mc, "seedlook-off-far");
               seedToggled = true;
               if (!map.seedLayer().shown()) {
                  map.seedLayer().toggle();
               }
            }

            if (Game.screen(mc) instanceof ChoiceCard w) {
               w.accept();
            }

            if (since > 5500L) {
               StringBuilder cmp = new StringBuilder("seed vs saved:");
               for (int[] p : new int[][]{{-584, -146}, {-560, -131}, {-101, -407}, {563, 381}, {0, 0}, {200, -200}, {-300, 600}}) {
                  java.nio.file.Path region = map.tourRegionFolder().resolve("r." + (p[0] >> 9) + "." + (p[1] >> 9) + ".mca");
                  short[] saved = dev.chunkatlas.engine.ChunkBiomes.read(region, p[0] >> 4, p[1] >> 4, dev.chunkatlas.GameColours.get());
                  String s = saved == null ? "-" : dev.chunkatlas.engine.BiomeIndex.name(saved[(p[1] & 15) * 16 + (p[0] & 15)]);
                  cmp.append(" ").append(p[0]).append(",").append(p[1]).append(" seed=").append(map.seedLayer().biomeHere(p[0], p[1])).append(" saved=").append(s);
               }

               say(cmp.toString());
               say("seed map on: " + map.seedLayer().shown() + " available " + map.seedLayer().available() + " seed " + map.seedLayer().seedFor() + " screen " + (Game.screen(mc) == null ? "none" : Game.screen(mc).getClass().getSimpleName()));
               next(now);
            }
         }
         case 5 -> {
            if (since > 2000L && (map.seedLayer().tourIdle() || since > 60000L)) {
               say("far done after " + since + " ms; " + map.seedLayer().tourState());
               say("coverage far:" + map.tourCoverage());
               shot(mc, "seedlook-far");
               map.tourZoom(0.5);
               next(now);
            }
         }
         case 6 -> {
            if (since > 2000L && (map.seedLayer().tourIdle() || since > 60000L)) {
               say("mid done after " + since + " ms; " + map.seedLayer().tourState());
               shot(mc, "seedlook-mid");
               map.tourZoom(16.0);
               next(now);
            }
         }
         case 7 -> {
            if (since > 2000L && (map.seedLayer().tourIdle() || since > 60000L)) {
               say("near done after " + since + " ms; " + map.seedLayer().tourState());
               shot(mc, "seedlook-near");
               map.tourZoom(1.0 / 16.0);
               map.tourCave(30);
               next(now);
            }
         }
         case 8 -> {
            if (since > 2000L && (map.seedLayer().tourIdle() || since > 60000L)) {
               say("cave done after " + since + " ms; " + map.seedLayer().tourState());
               int bx = (int)Math.floor(map.seedCx());
               int bz = (int)Math.floor(map.seedCz());
               dev.chunkatlas.seed.SeedSampler w = map.seedLayer().world();
               String top = w == null ? null : w.biomeId(w.biomeAt(bx, bz));
               say("cave read-out at " + bx + "," + bz + " y " + dev.chunkatlas.engine.CaveRule.viewY(map.seedCaveY()) + ": " + map.seedLayer().biomeName(bx, bz)
                  + " (surface " + (top == null ? "?" : SeedMapLayer.biomeName(top)) + ")");
               shot(mc, "seedlook-cave");
               map.tourCave(Integer.MIN_VALUE);
               map.tourZoom(32.0);
               map.tourPan(166, 3487);
               next(now);
            }
         }
         case 9, 10 -> {
            if (since > 3000L && (map.seedLayer().tourIdle() || since > 45000L)) {
               say((step == 9 ? "detail" : "detail cave") + " done after " + since + " ms; " + map.seedLayer().tourState());
               shot(mc, step == 9 ? "seedlook-detail" : "seedlook-detail-cave");
               if (step == 9) {
                  map.tourCave(30);
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         default -> finish(mc);
      }
   }

   private static void editTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen && ++titleTicks >= 60) {
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 3000L) {
               mc.player.connection.sendCommand("spreadplayers -584 -146 0 6 false @s");
               next(now);
            } else if (since > 90000L) {
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 4000L) {
               dev.chunkatlas.InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            }
         }
         case 3 -> {
            if (map == null) {
               finish(mc);
            } else if (ready(since, 2000L, 40000L)) {
               map.tourZoom(2.0);
               map.tourEdit(true);
               map.tourSelect(3, 2);
               next(now);
            }
         }
         case 4 -> {
            if (since > 2500L) {
               shot(mc, "edit-selected");
               map.tourSelectionMenu(true);
               next(now);
            }
         }
         case 5 -> {
            if (since > 800L) {
               shot(mc, "edit-menu");
               map.tourSelectionMenu(false);
               map.tourClear();
               next(now);
            }
         }
         case 6 -> {
            if (since > 800L) {
               shot(mc, "edit-none");
               map.tourContext(mc.player.getBlockX() + 40, mc.player.getBlockZ() + 30);
               next(now);
            }
         }
         case 7 -> {
            if (since > 800L) {
               shot(mc, "edit-context");
               map.tourEdit(false);
               map.tourContext(mc.player.getBlockX() + 40, mc.player.getBlockZ() + 30);
               next(now);
            }
         }
         case 8 -> {
            if (since > 800L) {
               shot(mc, "map-context");
               map.tourSelectionMenu(false);
               map.tourLayers();
               next(now);
            }
         }
         case 9 -> {
            if (since > 800L) {
               shot(mc, "layers");
               map.tourSelectionMenu(false);
               map.tourView(1);
               next(now);
            }
         }
         case 10 -> {
            if (since > 2500L) {
               shot(mc, "legend");
               say("edit tour: " + map.tourState());
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static boolean serverAnswered;
   private static boolean seedToggled;

   private static String clipNote() {
      dev.chunkatlas.engine.ChunkClips.Clip c = dev.chunkatlas.engine.ChunkClips.clipboardInfo(dev.chunkatlas.ChunkAtlas.home());
      return c == null ? "no clipboard" : c.chunks() + " chunks from " + c.sourceWorld() + " (" + c.dimension() + ", data " + c.dataVersion() + ")";
   }

   private static void transferTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      if (step <= 2) {
         serverTour(mc);
         return;
      }

      switch (step) {
         case 3 -> {
            if (map == null) {
               finish(mc);
               return;
            }

            if (ready(since, 2000L, 60000L)) {
               say("live " + dev.chunkatlas.ServerLink.live() + ", may edit " + dev.chunkatlas.ServerLink.canEdit());
               map.tourEdit(true);
               map.tourSelect(2, 2);
               map.tourCopy();
               next(now);
            }
         }
         case 4 -> {
            if (since > 1000L && map.tourIdle()) {
               say("copied: " + map.tourBanner() + " | clipboard " + clipNote());
               map.tourPaste();
               next(now);
            } else if (since > 60000L) {
               say("copy never finished; progress " + dev.chunkatlas.ServerLink.copyProgress() + ", banner " + map.tourBanner());
               finish(mc);
            }
         }
         case 5 -> {
            if (since > 1000L) {
               shot(mc, "transfer-paste-bar");
               map.tourPlace(30, 0);
               next(now);
            }
         }
         case 6 -> {
            if (since > 1500L && map.tourIdle()) {
               say("paste for a restart: " + map.tourBanner() + " | waiting " + dev.chunkatlas.ServerLink.waiting());
               mc.player.connection.sendCommand("chunkatlas live on");
               next(now);
            } else if (since > 60000L) {
               say("paste never answered");
               finish(mc);
            }
         }
         case 7 -> {
            if (since > 2500L) {
               say("live now " + dev.chunkatlas.ServerLink.live());
               map.tourPaste();
               next(now);
            }
         }
         case 8 -> {
            if (since > 1000L) {
               map.tourPlace(60, 0);
               next(now);
            }
         }
         case 9 -> {
            if (since > 1500L && map.tourIdle()) {
               say("live paste: " + map.tourBanner());
               shot(mc, "transfer-live");
               double[] c = map.tourCentre();
               int cx = (int)Math.floor(c[0]) >> 4;
               int cz = (int)Math.floor(c[1]) >> 4;
               dev.chunkatlas.engine.ChunkSelection sel = new dev.chunkatlas.engine.ChunkSelection();
               for (int x = cx + 59; x <= cx + 61; x++) {
                  for (int z = cz - 1; z <= cz + 1; z++) {
                     sel.add(x, z);
                  }
               }

               boolean sent = dev.chunkatlas.ServerLink.edit("DELETE", "minecraft:overworld", sel, reply -> say("live delete: ok " + reply.ok() + ", " + reply.key() + ", now " + reply.chunks() + ", later " + reply.later()));
               say("asked for a live delete: " + sent + " (" + sel.size() + " chunks)");
               next(now);
            } else if (since > 60000L) {
               say("live paste never answered");
               finish(mc);
            }
         }
         case 10 -> {
            if (since > 3000L) {
               mc.player.connection.sendCommand("chunkatlas live off");
               next(now);
            }
         }
         case 11 -> {
            if (since > 2000L) {
               say("live after switching off " + dev.chunkatlas.ServerLink.live() + "; waiting " + dev.chunkatlas.ServerLink.waiting());
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void serverTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               String address = "localhost:25599";
               Game.connect(mc, t, "Chunk Atlas test", address);
               say("connecting as " + mc.getUser().getName());
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && since > 4000L) {
               say("on the server; mod there " + dev.chunkatlas.ServerLink.hasMod() + ", may edit " + dev.chunkatlas.ServerLink.canEdit()
                  + ", waiting " + dev.chunkatlas.ServerLink.waiting());
               mc.player.connection.sendCommand("gamemode creative");
               mc.player.connection.sendCommand("spreadplayers -584 -146 0 6 false @s");
               mc.player.connection.sendCommand("time set noon");
               if (Game.screen(mc) != null) {
                  Game.open(mc, null);
               }

               next(now);
            } else if (since > 90000L) {
               say("never got onto the server");
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 15000L) {
               dev.chunkatlas.LiveMap.flushNow();
               dev.chunkatlas.InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               say("map open: " + (map != null));
               next(now);
            }
         }
         case 3 -> {
            if (map == null) {
               finish(mc);
            } else if (ready(since, 3000L, 40000L)) {
               map.tourEdit(true);
               map.tourSelect(1, 1);
               say("edit mode: " + map.tourState());
               next(now);
            }
         }
         case 4 -> {
            if (since > 1500L) {
               shot(mc, "server-edit");
               int cx = mc.player.getBlockX() >> 4;
               int cz = mc.player.getBlockZ() >> 4;
               dev.chunkatlas.engine.ChunkSelection far = new dev.chunkatlas.engine.ChunkSelection();
               for (int dx = 20; dx < 23; dx++) {
                  for (int dz = 20; dz < 23; dz++) {
                     far.add(cx + dx, cz + dz);
                  }
               }

               boolean sent = dev.chunkatlas.ServerLink.edit("DELETE", Ids.of(mc.level.dimension()), far, reply -> {
                  serverAnswered = true;
                  say("server answered: ok " + reply.ok() + ", " + reply.key() + ", chunks " + reply.chunks() + ", waiting " + reply.waiting());
               });
               say("asked the server: " + sent);
               next(now);
            }
         }
         case 5 -> {
            if (serverAnswered || since > 20000L) {
               shot(mc, "server-edit-queued");
               say("waiting now " + dev.chunkatlas.ServerLink.waiting());
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void liveTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen && ++titleTicks >= 60) {
               dev.chunkatlas.LiveMap.testInSingleplayer = true;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null) {
               say("in the world, recording");
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (since > 15000L) {
               dev.chunkatlas.LiveMap.flushNow();
               Path folder = dev.chunkatlas.LiveMap.folder();
               say("live folder: " + (folder == null ? "none" : folder.getFileName()));
               if (folder == null) {
                  finish(mc);
                  return;
               }

               listTree(folder);
               map = new MapScreen(null, folder, new dev.chunkatlas.InGame.Session(folder.getFileName().toString(), java.util.concurrent.CompletableFuture.completedFuture(null)));
               Game.open(mc, map);
               next(now);
            }
         }
         case 3 -> {
            if (ready(since, 2000L, 30000L)) {
               shot(mc, "live-map");
               say("live map: " + map.tourState());
               map.tourTryEdit();
               next(now);
            }
         }
         case 4 -> {
            if (since > 800L) {
               shot(mc, "live-map-edit-blocked");
               say("after asking for Edit: " + map.tourState() + " banner " + map.tourBanner());
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void listTree(Path dir) {
      try (var walk = Files.walk(dir)) {
         for (Path p : walk.filter(Files::isRegularFile).toList()) {
            say("  " + dir.relativize(p) + " " + Files.size(p));
         }
      } catch (IOException | RuntimeException e) {
         say("  can't list " + dir + ": " + e);
      }
   }

   private static void crowdTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      dev.chunkatlas.minimap.Config cfg = dev.chunkatlas.minimap.Config.get();
      int[] zooms = {0, 2, 5};
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && mc.getSingleplayerServer() != null && Game.screen(mc) == null && since > 6000L) {
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               server.execute(() -> {
                  List<String> commands = new java.util.ArrayList<>(List.of("difficulty normal", "time set noon"));
                  String still = "{NoAI:1b,PersistenceRequired:1b}";
                  for (int i = 0; i < 25; i++) {
                     commands.add(String.format(java.util.Locale.ROOT, "execute at @p run summon minecraft:cow ~%.1f ~ ~%.1f %s", 8.0 + i % 5 * 0.8, 6.0 + i / 5 * 0.8, still));
                  }

                  for (int i = 0; i < 12; i++) {
                     commands.add(String.format(java.util.Locale.ROOT, "execute at @p run summon minecraft:zombie ~%.1f ~ ~%.1f %s", -9.0 + i % 4 * 0.6, 4.0 + i / 4 * 0.6, still));
                  }

                  String[] ring = {"skeleton", "creeper", "spider", "pig", "sheep", "chicken", "villager", "wolf", "fox", "witch", "enderman", "slime"};
                  for (int i = 0; i < ring.length; i++) {
                     double a = Math.PI * 2.0 * i / ring.length;
                     commands.add(String.format(java.util.Locale.ROOT, "execute at @p run summon minecraft:%s ~%.1f ~ ~%.1f %s", ring[i], Math.cos(a) * 14.0, Math.sin(a) * 14.0, still));
                  }

                  commands.add("effect give @e[type=!player] fire_resistance infinite 0 true");
                  for (String c : commands) {
                     server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c);
                  }
               });
               next(now);
            } else if (Game.screen(mc) != null && since > 2000L && !(Game.screen(mc) instanceof MapScreen)) {
               Game.open(mc, null);
            }
         }
         case 2 -> {
            if (since > 3000L) {
               mobZoom = cfg.zoom;
               cfg.enabled = true;
               cfg.radar = true;
               cfg.radarGroups = dev.chunkatlas.engine.RadarRules.defaults();
               cfg.zoom = zooms[0];
               say("mobs near you: " + new MobMarks.Near().collect(mc, mc.player, cfg).size());
               next(now);
            }
         }
         case 3, 4, 5, 6, 7, 8, 9, 10, 11 -> {
            if (since > 1500L && Game.screen(mc) == null) {
               shot(mc, "crowd-minimap-" + SettingsScreen.zoomName(cfg.zoom).replace("/", "-") + "-" + mobMark(cfg).name().toLowerCase(java.util.Locale.ROOT));
               int k = step - 2;
               if (k < 9) {
                  cfg.zoom = zooms[k / 3];
                  mobMark(cfg, dev.chunkatlas.engine.RadarRules.Mark.values()[k % 3]);
               } else {
                  cfg.zoom = 3;
                  mobMark(cfg, dev.chunkatlas.engine.RadarRules.Mark.FACES);
                  cfg.lightOverlay = true;
                  cfg.lineOn("biome", true);
                  cfg.lineOn("light", true);
                  net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
                  server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set midnight"));
               }

               next(now);
            }
         }
         case 12 -> {
            if (since > 4000L) {
               shot(mc, "crowd-minimap-spawnable");
               Game.open(mc, new dev.chunkatlas.minimap.gui.PositionScreen(null));
               next(now);
            }
         }
         case 13 -> {
            if (since > 1500L && Game.screen(mc) instanceof dev.chunkatlas.minimap.gui.PositionScreen p) {
               shot(mc, "position-card");
               p.tourResize(170);
               next(now);
            }
         }
         case 14 -> {
            if (since > 1200L) {
               shot(mc, "position-custom");
               Game.open(mc, null);
               next(now);
            }
         }
         case 15 -> {
            if (since > 1500L) {
               say("minimap size " + cfg.size + " " + cfg.customSize);
               shot(mc, "crowd-minimap-custom");
               dev.chunkatlas.Settings.mobs(true);
               dev.chunkatlas.Settings.spawnable(true);
               InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               say("map open: " + (map != null));
               next(now);
            }
         }
         case 16 -> {
            if (map == null) {
               finish(mc);
            } else if (since > 4000L) {
               map.tourZoom(4.0);
               next(now);
            }
         }
         case 17 -> {
            if (since > 3000L) {
               shot(mc, "crowd-map-close");
               map.tourZoom(0.125);
               next(now);
            }
         }
         case 18 -> {
            if (since > 2500L) {
               shot(mc, "crowd-map-merged");
               map.tourOver(new ChoiceCard(
                  map, Ui.t("chunkatlas.seed.warning.title"), Ui.t("chunkatlas.seed.warning.text"), Ui.t("chunkatlas.seed.warning.cancel"), null,
                  Ui.t("chunkatlas.seed.warning.show"), () -> {}
               ).under(map::drawUnder));
               next(now);
            }
         }
         case 19 -> {
            if (since > 1500L) {
               shot(mc, "seed-warning-card");
               Game.open(mc, map);
               mc.options.guiScale().set(3);
               Game.resizeGui(mc);
               map.tourSettingsTab(SettingsScreen.MAP);
               next(now);
            }
         }
         case 20 -> {
            if (since > 1500L && Game.screen(mc) instanceof SettingsScreen s) {
               shot(mc, "settings-map-scale3");
               s.tourScrollToEnd();
               next(now);
            }
         }
         case 21 -> {
            if (since > 1000L) {
               shot(mc, "settings-map-scale3-end");
               next(now);
            }
         }
         default -> {
            mc.options.guiScale().set(0);
            Game.resizeGui(mc);
            cfg.zoom = mobZoom;
            cfg.lightOverlay = false;
            cfg.lineOn("biome", false);
            cfg.lineOn("light", false);
            cfg.size = dev.chunkatlas.minimap.Config.Size.MEDIUM;
            dev.chunkatlas.Settings.mobs(false);
            dev.chunkatlas.Settings.spawnable(false);
            finish(mc);
         }
      }
   }

   private static void pasteFitTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen && ++titleTicks >= 60) {
               title = screen;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               map.tourEdit(true);
               map.tourSelect(3, 2);
               map.tourCopy();
               next(now);
            }
         }
         case 2 -> {
            if (since > 500L && map.tourIdle()) {
               map.tourPaste();
               map.tourHoldPaste(6, 0);
               say("pasting: " + map.tourPasting() + " at " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight());
               next(now);
            }
         }
         default -> {
            int k = step - 3;
            int scale = 2 + k / 3;
            int sub = k % 3;
            if (scale > 4) {
               map.tourPasteCard(false);
               mc.options.guiScale().set(0);
               Game.resizeGui(mc);
               finish(mc);
            } else if (sub == 0 && since > 800L) {
               map.tourPasteCard(false);
               mc.options.guiScale().set(scale);
               Game.resizeGui(mc);
               next(now);
            } else if (sub == 1 && since > 1500L) {
               shot(mc, "pastefit-scale" + scale);
               map.tourPasteCard(true);
               next(now);
            } else if (sub == 2 && since > 1000L) {
               shot(mc, "pastefit-scale" + scale + "-card");
               next(now);
            }
         }
      }
   }

   private static final java.util.concurrent.atomic.AtomicInteger flickerFrames = new java.util.concurrent.atomic.AtomicInteger();
   private static final java.util.concurrent.atomic.AtomicInteger flickerDark = new java.util.concurrent.atomic.AtomicInteger();
   private static int flickerCycle;
   private static int flickerShots;

   private static void zoomFlickerTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen && ++titleTicks >= 60) {
               title = screen;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               if (!map.tourCentreOnLand()) {
                  say("no saved land to zoom over");
                  finish(mc);
                  return;
               }

               next(now);
            }
         }
         case 2 -> {
            if (ready(since, 1500L, 40000L)) {
               int[][] points = map.tourLandPoints();
               say("settled over land: " + points.length + " points to sample; " + map.tourHeld());
               if (points.length == 0) {
                  finish(mc);
                  return;
               }

               sampleLand(mc, "settled");
               shot(mc, "zoomflicker-settled");
               flickerCycle = 0;
               flickerFrames.set(0);
               flickerDark.set(0);
               next(now);
            }
         }
         case 3 -> {
            sampleLand(mc, "cycle " + flickerCycle);
            if (since >= 600L) {
               map.tourZoom(flickerCycle % 2 == 0 ? 8.0 : 1.0 / 8.0);
               flickerCycle++;
               at = now;
               if (flickerCycle >= 24) {
                  next(now);
               }
            }
         }
         case 4 -> {
            sampleLand(mc, "after");
            if (since > 3000L) {
               say("zoom flicker: " + flickerDark.get() + " of " + flickerFrames.get() + " sampled frames had saved land drawn as the bare background; " + map.tourHeld());
               shot(mc, "zoomflicker-after");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void sampleLand(Minecraft mc, String when) {
      int[][] gui = map.tourLandPoints();
      if (gui.length == 0) {
         return;
      }

      double scale = mc.getWindow().getGuiScale();
      int[][] px = new int[gui.length][];
      for (int i = 0; i < gui.length; i++) {
         px[i] = new int[]{(int)Math.round(gui[i][0] * scale), (int)Math.round(gui[i][1] * scale)};
      }

      String held = map.tourHeld();
      Game.sample(mc, px, colours -> {
         int dark = 0;
         for (int c : colours) {
            if (bareBackground(c)) {
               dark++;
            }
         }

         flickerFrames.incrementAndGet();
         if (dark > 0) {
            flickerDark.incrementAndGet();
            int n = dark;
            mc.execute(() -> {
               say(when + ": " + n + " of " + colours.length + " points over saved land were the bare background (" + held + ")");
               if (flickerShots < 3) {
                  flickerShots++;
                  shot(mc, "zoomflicker-dark-" + flickerShots);
               }
            });
         }
      });
   }

   private static boolean bareBackground(int rgb) {
      int bg = MapScreen.NOT_MADE & 0xFFFFFF;
      for (int shift = 0; shift <= 16; shift += 8) {
         if (Math.abs((rgb >> shift & 0xFF) - (bg >> shift & 0xFF)) > 3) {
            return false;
         }
      }

      return true;
   }

   private static void handTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      int mx = map == null ? 0 : map.width / 2;
      int my = map == null ? 0 : (map.seedTop() + map.seedBottom()) / 2;
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen && ++titleTicks >= 60) {
               title = screen;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               map.tourCentreOnLand();
               map.tourEdit(true);
               map.tourSelect(2, 2);
               map.tourTool("hand");
               next(now);
            }
         }
         case 2 -> {
            if (since > 1000L) {
               shot(mc, "hand-tool");
               say("Hand, left drag: " + map.tourDrag(InputConstants.MOUSE_BUTTON_LEFT, false, mx - 60, my, mx + 60, my + 30));
               say("Hand, click: " + map.tourDrag(InputConstants.MOUSE_BUTTON_LEFT, false, mx, my, mx, my));
               next(now);
            }
         }
         case 3 -> {
            if (since > 800L) {
               map.tourTool("chunks");
               say("Select with Space, left drag: " + map.tourDrag(InputConstants.MOUSE_BUTTON_LEFT, true, mx + 60, my + 30, mx - 60, my));
               map.tourTool("brush");
               say("Brush, middle drag: " + map.tourDrag(InputConstants.MOUSE_BUTTON_MIDDLE, false, mx - 40, my, mx + 40, my));
               map.tourTool("chunks");
               say("Select, left drag (picks): " + map.tourDrag(InputConstants.MOUSE_BUTTON_LEFT, false, mx - 40, my + 10, mx + 40, my + 10));
               map.tourTool("hand");
               next(now);
            }
         }
         case 4 -> {
            if (since > 800L) {
               shot(mc, "hand-after");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static int blendWas;
   private static boolean smartWas;

   private static void forceBlendTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen && ++titleTicks >= 60) {
               title = screen;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               blendWas = dev.chunkatlas.Settings.pasteBlend();
               smartWas = dev.chunkatlas.Settings.pasteSmart();
               dev.chunkatlas.Settings.pasteBlend(4);
               dev.chunkatlas.Settings.pasteSmart(true);
               map.tourCentreOnLand();
               map.tourEdit(true);
               map.tourSelect(3, 3);
               map.tourOpenFields();
               next(now);
            }
         }
         case 2 -> {
            if (since > 600L && screen instanceof FieldsScreen f) {
               f.tourTick("force_blending", null);
               next(now);
            }
         }
         case 3 -> {
            if (screen instanceof FieldsScreen f && (f.tourLift() != null && since > 1500L || since > 20000L)) {
               say("Force blending, Blend 4 with Smart: move " + f.tourLift());
               shot(mc, "forceblend-4-smart");
               dev.chunkatlas.Settings.pasteSmart(false);
               dev.chunkatlas.Settings.pasteBlend(8);
               next(now);
            }
         }
         case 4 -> {
            if (since > 2500L) {
               shot(mc, "forceblend-8");
               dev.chunkatlas.Settings.pasteBlend(0);
               next(now);
            }
         }
         case 5 -> {
            if (since > 1500L && screen instanceof FieldsScreen f) {
               shot(mc, "forceblend-off");
               dev.chunkatlas.Settings.pasteBlend(4);
               dev.chunkatlas.Settings.pasteSmart(true);
               f.tourGo();
               next(now);
            }
         }
         case 6 -> {
            if (screen instanceof ConfirmEditScreen) {
               if (since > 1500L) {
                  shot(mc, "forceblend-confirm");
                  Game.open(mc, map);
                  next(now);
               }
            } else if (since > 60000L) {
               say("no confirm came up: " + map.tourBanner());
               next(now);
            }
         }
         default -> {
            dev.chunkatlas.Settings.pasteBlend(blendWas);
            dev.chunkatlas.Settings.pasteSmart(smartWas);
            finish(mc);
         }
      }
   }

   private static final int FORTRESS_DX = 40;
   private static volatile int[] fortress;

   private static void structurePasteTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && screen == null && since > 5000L) {
               fortress = null;
               server.execute(() -> {
                  command(server, "gamemode creative @a", null);
                  command(server, "difficulty normal", null);
                  command(server, "gamerule spawn_mobs true", text -> say("game rules: " + text));
                  command(server, "execute in minecraft:the_nether positioned 0 64 0 run locate structure minecraft:fortress", text -> {
                     int[] at2 = located(text);
                     say("locate from 0, 0: " + text);
                     if (at2 != null) {
                        fortress = at2;
                     }
                  });
               });
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            int[] f = fortress;
            if (f != null && since > 1000L) {
               server.execute(() -> command(server, "execute in minecraft:the_nether run tp @a " + f[0] + " 90 " + f[1], null));
               say("visiting the fortress at " + f[0] + ", " + f[1]);
               next(now);
            } else if (since > 20000L) {
               say("no fortress found");
               finish(mc);
            }
         }
         case 3 -> {
            if (since > 20000L) {
               int[] f = fortress;
               server.execute(() -> {
                  say("before the paste, at the fortress: " + fortressPiece(server, f[0], f[1]) + "; after 20 s there: " + mobsAround(server, f[0], f[1]));
                  command(server, "difficulty", text -> say("game rules: " + text));
                  command(server, "gamerule spawn_monsters", text -> say("game rules: " + text));
                  command(server, "save-all flush", null);
               });
               next(now);
            }
         }
         case 4 -> {
            if (since > 5000L) {
               map = null;
               Game.leaveLevel(mc.level);
               Game.disconnect(mc, new TitleScreen());
               next(now);
            }
         }
         case 5 -> {
            if (since > 2000L && screen instanceof TitleScreen t && !Game.busy(mc)) {
               title = t;
               if (open(mc, "ingame")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 6 -> {
            if (ready(since, 1500L, 40000L)) {
               map.tourShow("minecraft:the_nether");
               next(now);
            }
         }
         case 7 -> {
            if (ready(since, 1500L, 60000L)) {
               int[] f = fortress;
               dev.chunkatlas.Settings.pasteBlend(0);
               dev.chunkatlas.Settings.keepStructures(true);
               dev.chunkatlas.Settings.editWithoutCheats(true);
               map.seedCentre(f[0] + 8.0, f[1] + 8.0);
               map.tourSelect(6, 6);
               say("picked round the fortress: " + map.tourState());
               map.tourCopy();
               next(now);
            }
         }
         case 8 -> {
            if (since > 800L && map.tourIdle()) {
               map.tourPaste();
               next(now);
            }
         }
         case 9 -> {
            if (since > 1500L) {
               map.tourPlace(FORTRESS_DX, 0);
               next(now);
            }
         }
         case 10 -> {
            if (screen instanceof ConfirmEditScreen confirm) {
               if (since > 1200L) {
                  shot(mc, "structurepaste-confirm");
                  confirm.go();
                  next(now);
               }
            } else if (since > 30000L) {
               say("no confirm came up: " + map.tourBanner());
               finish(mc);
            }
         }
         case 11 -> {
            if (screen == map && ready(since, 1500L, 90000L)) {
               shot(mc, "structurepaste-map");
               Game.open(mc, title);
               next(now);
            }
         }
         case 12 -> {
            if (since > 1500L && screen instanceof TitleScreen) {
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 13 -> {
            if (mc.level != null && mc.player != null && screen == null && since > 5000L) {
               int[] f = fortress;
               int x = f[0] + FORTRESS_DX * 16;
               int z = f[1];
               server.execute(() -> {
                  command(server, "execute in minecraft:the_nether run tp @a " + x + " 90 " + z, null);
                  say("at the new spot " + x + ", " + z + ": " + fortressPiece(server, x, z) + "; at the old one: " + fortressPiece(server, f[0], f[1]));
                  command(server, "execute in minecraft:the_nether positioned " + x + " 64 " + z + " run locate structure minecraft:fortress", text -> {
                     int[] found = located(text);
                     say("locate from the new spot: " + text + (found == null ? "" : " (" + Math.round(Math.hypot(found[0] - x, found[1] - z)) + " blocks from it)"));
                  });
               });
               next(now);
            } else if (since > 90000L) {
               say("never got back into the world");
               finish(mc);
            }
         }
         case 14 -> {
            if (since > 60000L) {
               int[] f = fortress;
               int x = f[0] + FORTRESS_DX * 16;
               int z = f[1];
               server.execute(() -> {
                  say("round the moved fortress after a minute: " + mobsAround(server, x, z));
                  command(server, "difficulty", text -> say("game rules: " + text));
               });
               shot(mc, "structurepaste-ingame");
               next(now);
            }
         }
         case 15 -> {
            if (since > 1000L) {
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void command(net.minecraft.server.MinecraftServer server, String cmd, java.util.function.Consumer<String> out) {
      net.minecraft.commands.CommandSource sink = new net.minecraft.commands.CommandSource() {
         @Override
         public void sendSystemMessage(net.minecraft.network.chat.Component c) {
            if (out != null) {
               out.accept(c.getString());
            }
         }

         @Override
         public boolean acceptsSuccess() {
            return true;
         }

         @Override
         public boolean acceptsFailure() {
            return true;
         }

         @Override
         public boolean shouldInformAdmins() {
            return false;
         }
      };
      server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSource(sink), cmd);
   }

   private static int[] located(String text) {
      java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\[(-?\\d+), [^,\\]]+, (-?\\d+)\\]").matcher(text);
      return m.find() ? new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))} : null;
   }

   private static String mobsAround(net.minecraft.server.MinecraftServer server, int x, int z) {
      var nether = server.getLevel(net.minecraft.world.level.Level.NETHER);
      var box = new net.minecraft.world.phys.AABB(x - 96, 0, z - 96, x + 96, 128, z + 96);
      int blazes = nether.getEntitiesOfClass(net.minecraft.world.entity.monster.Blaze.class, box).size();
      var monsters = nether.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, box);
      long wither = monsters.stream().filter(m -> m.getType().getDescriptionId().endsWith("wither_skeleton")).count();
      return blazes + " blazes, " + wither + " wither skeletons, " + monsters.size() + " monsters in all";
   }

   private static String fortressPiece(net.minecraft.server.MinecraftServer server, int x, int z) {
      var nether = server.getLevel(net.minecraft.world.level.Level.NETHER);
      for (int y = 32; y <= 112; y += 4) {
         var start = Game.fortressAt(nether, new net.minecraft.core.BlockPos(x, y, z));
         if (start.isValid()) {
            return "a fortress piece at y " + y + " (start chunk " + dev.chunkatlas.port.Pos.cx(start.getChunkPos()) + ", " + dev.chunkatlas.port.Pos.cz(start.getChunkPos()) + ")";
         }
      }

      return "no fortress piece";
   }

   private static void overlapTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen && ++titleTicks >= 60) {
               title = screen;
               if (open(mc, "view")) {
                  next(now);
               } else {
                  finish(mc);
               }
            }
         }
         case 1 -> {
            if (ready(since, 1500L, 40000L)) {
               map.tourCave(30);
               next(now);
            }
         }
         case 2, 4 -> {
            if (since > 800L) {
               mc.options.guiScale().set(step == 2 ? 3 : 4);
               Game.resizeGui(mc);
               map.tourZoom(1.0 / 16.0);
               next(now);
            }
         }
         case 3, 5 -> {
            if (since > 1200L) {
               shot(mc, "overlap-cave-scale" + (step == 3 ? 3 : 4));
               map.tourZoom(16.0);
               next(now);
            }
         }
         case 6 -> {
            if (ready(since, 1500L, 40000L)) {
               map.tourCave(Integer.MIN_VALUE);
               map.tourCentreOnLand();
               map.tourEdit(true);
               map.tourSelect(3, 2);
               map.tourCopy();
               next(now);
            }
         }
         case 7 -> {
            if (since > 800L && map.tourIdle()) {
               map.tourPaste();
               next(now);
            }
         }
         case 8, 10 -> {
            if (since > 1000L) {
               mc.options.guiScale().set(step == 8 ? 3 : 4);
               Game.resizeGui(mc);
               double halfBlocks = (map.seedBottom() - map.seedTop()) / 2.0 / map.seedZoom();
               map.tourHoldPaste(0, -(int)(halfBlocks / 16.0) + 3);
               next(now);
            }
         }
         case 9, 11 -> {
            if (since > 1500L) {
               shot(mc, "overlap-paste-scale" + (step == 9 ? 3 : 4));
               next(now);
            }
         }
         default -> {
            mc.options.guiScale().set(0);
            Game.resizeGui(mc);
            finish(mc);
         }
      }
   }

   private static int barRun;

   private static void mapOptionsTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      String[] grids = {"off", "chunks", "regions", "both"};
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               dev.chunkatlas.Settings.closestZoom(2);
               dev.chunkatlas.Settings.zoomButtons(true);
               dev.chunkatlas.Settings.scaleBar(true);
               dev.chunkatlas.Settings.panSpeed(1);
               dev.chunkatlas.Settings.gridMode(0);
               UNDO.add(() -> dev.chunkatlas.Settings.reset("map.closest_zoom", "map.zoom_buttons", "map.scale_bar", "map.pan_speed", "map.grid"));
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 3000L) {
               dev.chunkatlas.InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (map != null && ready(since, 2000L, 40000L)) {
               say("mapoptions: zoom " + map.tourZoomTo(64.0));
               double[] at0 = map.tourView();
               mapOptionsFrom = at0;
               map.tourPan(1, -1, 60, 1.0F / 60.0F);
               next(now);
            }
         }
         case 3 -> {
            if (since > 1000L) {
               double[] to = map.tourView();
               say("mapoptions: panned " + Math.round(to[0] - mapOptionsFrom[0]) + "," + Math.round(to[1] - mapOptionsFrom[1]));
               map.tourZoomTo(2.0);
               mc.options.guiScale().set(Math.max(1, Math.round(mc.getWindow().getWidth() / 427.0F)));
               Game.resizeGui(mc);
               barRun = 0;
               next(now);
            }
         }
         case 4 -> {
            if (since > 1200L) {
               say("mapoptions: gui " + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight() + " grid " + grids[barRun]);
               shot(mc, "mapoptions-grid-" + grids[barRun] + "-427");
               if (++barRun < 4) {
                  dev.chunkatlas.Settings.gridMode(barRun);
                  map.settingsChanged();
                  at = now;
               } else {
                  dev.chunkatlas.Settings.gridMode(0);
                  map.settingsChanged();
                  next(now);
               }
            }
         }
         case 5 -> {
            if (since > 1200L) {
               shot(mc, "mapoptions-scalebar-427");
               dev.chunkatlas.Settings.zoomButtons(false);
               dev.chunkatlas.Settings.scaleBar(false);
               map.settingsChanged();
               next(now);
            }
         }
         case 6 -> {
            if (since > 1200L) {
               shot(mc, "mapoptions-plain-427");
               mc.options.guiScale().set(0);
               Game.resizeGui(mc);
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static double[] mapOptionsFrom;

   private static void mapBarTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      int[][] sizes = {{427, 240}, {640, 360}, {854, 480}};
      String[] modes = {"map", "map", "map", "cave", "cave", "cave", "edit", "edit", "edit"};
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               dev.chunkatlas.Settings.editWithoutCheats(true);
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && Game.screen(mc) == null && since > 3000L) {
               dev.chunkatlas.InGame.open(mc, null);
               map = Game.screen(mc) instanceof MapScreen m ? m : null;
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (map != null && ready(since, 2000L, 40000L)) {
               barRun = 0;
               map.tourMouse(true);
               next(now);
            }
         }
         case 3 -> {
            if (ready(since, 1000L, 40000L)) {
               int[] size = sizes[barRun % 3];
               mc.options.guiScale().set(Math.max(1, Math.round(mc.getWindow().getWidth() / (float)size[0])));
               Game.resizeGui(mc);
               next(now);
            }
         }
         case 4 -> {
            if (since > 1200L) {
               int[] size = sizes[barRun % 3];
               String mode = modes[barRun];
               say("mapbar " + size[0] + "x" + size[1] + " " + mode + ": overlaps " + map.tourBarOverlaps() + " (gui " + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight() + ")");
               shot(mc, "mapbar-" + mode + "-" + size[0]);
               barRun++;
               if (barRun == 3) {
                  map.tourCave(30);
               } else if (barRun == 6) {
                  map.tourCave(Integer.MIN_VALUE);
                  map.tourCentreOnLand();
                  map.tourEdit(true);
                  map.tourPickBox(-3, -3, -2, -2);
                  map.tourDelete();
                  step = 9;
                  at = now;
                  break;
               } else if (barRun >= 9) {
                  step = 20;
                  at = now;
                  break;
               }

               step = 3;
               at = now;
            }
         }
         case 9 -> {
            if (screen instanceof ConfirmEditScreen confirm && since > 1200L) {
               confirm.go();
               next(now);
            } else if (since > 30000L) {
               say("no confirm");
               finish(mc);
            }
         }
         case 10 -> {
            if (screen == map && since > 1500L) {
               say("waiting " + map.tourPending());
               step = 3;
               at = now;
            } else if (since > 30000L) {
               say("did not come back to the map");
               finish(mc);
            }
         }
         case 20 -> {
            mc.options.guiScale().set(0);
            Game.resizeGui(mc);
            map.tourClear();
            map.tourPickBox(0, 0, 1, 1);
            map.tourCopy();
            next(now);
         }
         case 21 -> {
            if (since > 800L && map.tourIdle()) {
               map.tourPaste();
               next(now);
            }
         }
         case 22 -> {
            if (since > 800L && map.tourPasteSettled()) {
               map.tourPlace(6, 0);
               next(now);
            } else if (since > 30000L) {
               say("the paste never settled: " + map.tourPasteState());
               finish(mc);
            }
         }
         case 23 -> {
            if (screen instanceof ConfirmEditScreen && since > 1500L) {
               shot(mc, "mapbar-paste-card");
               next(now);
            } else if (since > 30000L) {
               say("no paste card came up");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static void settingsTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      if (step == 0) {
         if (Game.screen(mc) instanceof TitleScreen t && ++titleTicks > 40) {
            settings = new SettingsScreen(t);
            Game.open(mc, settings);
            step = 1;
            at = now;
         }
      } else if (step <= 4) {
         if (now - at > 1500) {
            settings.tourTab(step - 1);
            step += 10;
            at = now;
         }
      } else if (step >= 11 && step <= 14) {
         if (now - at > 1000) {
            shot(mc, "settings-" + (step - 10));
            step = step - 10 + 1;
            at = now;
         }
      } else if (step == 5) {
         if (now - at > 800) {
            settings.tourTab(SettingsScreen.KEYS);
            settings.tourListen(MapKey.SELECT_ALL);
            step = 6;
            at = now;
         }
      } else if (step == 6) {
         if (now - at > 1000) {
            shot(mc, "settings-listening");
            finish(mc);
         }
      }
   }

   private static final String[][] SAMPLE_BACKUPS = {
      {"-", "29990101-000001-ab01", "DELETE", "56", "0"},
      {"-", "29990101-000002-ab02", "COPY", "12", "1"},
      {"-", "29990101-000003-ab03", "KEEP_ONLY", "3480", "3"},
      {"0123456789abcdef0123", "29990101-000004-ab04", "DELETE_MOBS", "8", "40"},
      {"0123456789abcdef0123", "29990101-000005-ab05", "DELETE", "1204", "120"}
   };

   private static void sampleBackups(Path world) throws IOException {
      Path home = dev.chunkatlas.ChunkAtlas.home();
      Path own = dev.chunkatlas.engine.ChunkEdits.backups(home, world.toRealPath());
      String ownName = world.toRealPath().toString();
      for (String[] s : SAMPLE_BACKUPS) {
         boolean other = !s[0].equals("-");
         Path dir = (other ? home.resolve("backups").resolve(s[0]) : own).resolve(s[1]);
         Files.createDirectories(dir.resolve("files"));
         Files.write(dir.resolve("files").resolve("r.0.0.mca"), new byte[(Integer.parseInt(s[3]) % 900 + 100) * 1024]);
         long created = System.currentTimeMillis() - Long.parseLong(s[4]) * 86400000L - 3600000L;
         String text = "edit 1\nid=" + s[1] + "\nworld=" + java.net.URLEncoder.encode(other ? "/saves/Survival 2" : ownName, StandardCharsets.UTF_8)
            + "\ndimension=minecraft:overworld\nlabel=\nkind=" + s[2] + "\nchunks=" + s[3] + "\ncreated=" + created + "\nstamp=" + created
            + "\nstate=undone\nnote=\nend\n";
         Files.writeString(dir.resolve("edit.txt"), text, StandardCharsets.UTF_8);
      }
   }

   private static void removeSampleBackups(Path world) {
      Path home = dev.chunkatlas.ChunkAtlas.home();
      try {
         String own = dev.chunkatlas.engine.ChunkEdits.backups(home, world.toRealPath()).getFileName().toString();
         for (String[] s : SAMPLE_BACKUPS) {
            dev.chunkatlas.engine.ChunkEdits.deleteBackup(home, s[0].equals("-") ? own : s[0], s[1]);
         }
      } catch (IOException ignored) {
      }
   }

   private static void settings2Tour(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      if (step == 0) {
         if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen t && ++titleTicks >= 60) {
            title = t;
            if (!open(mc, "view")) {
               finish(mc);
               return;
            }

            try {
               sampleBackups(ASKED.get("view"));
            } catch (IOException e) {
               say("no sample backups: " + e);
            }

            next(now);
         }

         return;
      }

      int tabs = SettingsScreen.TAB_COUNT;
      int d = 2 * (tabs - 7);
      int per = 28 + d;
      int scale = 2 + (step - 1) / per;
      if (scale > 3) {
         removeSampleBackups(ASKED.get("view"));
         mc.options.guiScale().set(0);
         Game.resizeGui(mc);
         finish(mc);
         return;
      }

      int sub = (step - 1) % per;
      String name = "settings2-s" + scale + "-";
      if (sub == 0 && since > 1500L) {
         mc.options.guiScale().set(scale);
         Game.resizeGui(mc);
         Game.open(mc, map);
         next(now);
      } else if (sub == 1 && since > 2500L) {
         settings = new SettingsScreen(map);
         Game.open(mc, settings);
         next(now);
      } else if (sub >= 2 && sub < 2 + 2 * tabs && since > 1200L) {
         int tab = (sub - 2) / 2;
         if (sub % 2 == 0) {
            settings.tourTab(tab);
         } else {
            shot(mc, name + SettingsScreen.tabName(tab));
         }

         next(now);
      } else if (sub == 16 + d && since > 800L) {
         settings.tourSearch("show");
         next(now);
      } else if (sub == 17 + d && since > 1200L) {
         shot(mc, name + "search");
         settings.tourSearch("");
         next(now);
      } else if (sub == 18 + d && since > 1500L) {
         settings.tourConfirm(false);
         next(now);
      } else if (sub == 19 + d && since > 1200L) {
         shot(mc, name + "delete-confirm");
         settings.tourTab(SettingsScreen.BACKUPS);
         next(now);
      } else if (sub == 20 + d && since > 800L) {
         settings.tourConfirm(true);
         next(now);
      } else if (sub == 21 + d && since > 1200L) {
         shot(mc, name + "older-confirm");
         settings.tourTab(SettingsScreen.BACKUPS);
         next(now);
      } else if (sub == 22 + d && since > 800L) {
         if (scale == 2) {
            java.util.Map<String, String> before = dev.chunkatlas.ProfileStore.now();
            UNDO.add(() -> {
               dev.chunkatlas.Settings.apply(before);
               dev.chunkatlas.minimap.Config.adopt(before);
            });
         }

         dev.chunkatlas.Settings.pauseButton(!dev.chunkatlas.Settings.pauseButton());
         dev.chunkatlas.Settings.footsteps(!dev.chunkatlas.Settings.footsteps());
         dev.chunkatlas.minimap.Config.get().smartZoom = !dev.chunkatlas.minimap.Config.get().smartZoom;
         dev.chunkatlas.minimap.Config.get().save();
         settings.tourTab(SettingsScreen.GENERAL);
         next(now);
      } else if (sub == 23 + d && since > 800L) {
         settings.tourResetAll(false);
         next(now);
      } else if (sub == 24 + d && since > 1200L) {
         shot(mc, name + "resetall-confirm");
         settings.tourResetAll(true);
         next(now);
      } else if (sub == 25 + d && since > 1200L) {
         shot(mc, name + "resetall-after");
         say("resetall: differing from defaults " + SettingsScreen.tourDiffering());
         next(now);
      } else if (sub >= 26 + d && since > 500L) {
         next(now);
      }
   }

   private static final float[] FRAMES = new float[1 << 17];
   private static int frameCount;
   private static long frameLast;
   private static boolean framing;

   static void frame() {
      if (framing) {
         long n = System.nanoTime();
         if (frameLast != 0L && frameCount < FRAMES.length) {
            FRAMES[frameCount++] = (n - frameLast) / 1.0E6F;
         }

         frameLast = n;
      }
   }

   static void open(Minecraft mc) {
      press(mc, "key.chunkatlas.open");
   }

   static void countFrames() {
      framesStart();
   }

   static String countedFrames() {
      double mean = 0.0;
      for (int i = 0; i < frameCount; i++) {
         mean += FRAMES[i] / frameCount;
      }

      return String.format(java.util.Locale.ROOT, "mean %.3f ms, %s", mean, framesStop());
   }

   private static void framesStart() {
      frameCount = 0;
      frameLast = 0L;
      framing = true;
   }

   private static String framesStop() {
      framing = false;
      float[] f = java.util.Arrays.copyOf(FRAMES, frameCount);
      java.util.Arrays.sort(f);
      if (f.length == 0) {
         return "frames 0";
      }

      return String.format(java.util.Locale.ROOT, "frames %d median %.2f ms p99 %.2f ms max %.2f ms", f.length, f[f.length / 2],
         f[Math.min(f.length - 1, (int)Math.floor(0.99 * (f.length - 1)))], f[f.length - 1]);
   }

   private static String memory() {
      Runtime rt = Runtime.getRuntime();
      System.gc();
      return "memory after GC " + ((rt.totalMemory() - rt.freeMemory()) >> 20) + " MB";
   }

   private static String seedThreads() {
      List<String> names = new ArrayList<>();
      for (Thread t : Thread.getAllStackTraces().keySet()) {
         if (t.isAlive() && t.getName().startsWith("Chunk Atlas")) {
            names.add(t.getName());
         }
      }

      java.util.Collections.sort(names);
      return names.size() + " " + names;
   }

   private static void unthrottle(Minecraft mc) {
      boolean vsync = mc.options.enableVsync().get();
      int fps = mc.options.framerateLimit().get();
      UNDO.add(() -> {
         mc.options.enableVsync().set(vsync);
         mc.options.framerateLimit().set(fps);
      });
      Game.unthrottled(mc);
   }

   private static void featuresOn(boolean on) {
      boolean was = dev.chunkatlas.Settings.seedFeatures();
      UNDO.add(() -> dev.chunkatlas.Settings.seedFeatures(was));
      dev.chunkatlas.Settings.seedFeatures(on);
   }

   private static double[] previewZooms() {
      double[] z = new double[17];
      for (int i = 0; i < z.length; i++) {
         z[i] = 4.0 * Math.pow(2.0, -i / 2.0);
      }

      return z;
   }

   private static String zoomName(double z) {
      return z >= 1.0 ? String.format(java.util.Locale.ROOT, "%.2fx", z) : String.format(java.util.Locale.ROOT, "1:%.1f", 1.0 / z);
   }

   private static boolean pressPreview(Screen screen) {
      for (var child : screen.children()) {
         if (child instanceof LogoButton icon) {
            dev.chunkatlas.port.Input.press(icon);
            return true;
         }
      }

      return false;
   }

   private static long ptStart;
   private static long ptOpen;
   private static long ptLevelAt;
   private static long ptFirst;
   private static long ptMark;
   private static int ptSub;
   private static int ptIndex;
   private static int ptMaxWaiting;
   private static int ptDoneAtStart;
   private static boolean ptShot2s;
   private static String ptName;
   private static int[] ptSeq;
   private static double[] ptCentre;
   private static dev.chunkatlas.seed.SeedCache ptCache;

   private static int jobsDone(dev.chunkatlas.seed.SeedCache c) {
      String s = c == null ? "0 " : c.stats();
      return Integer.parseInt(s.substring(0, s.indexOf(' ')));
   }

   private static boolean previewFilled(SeedPreviewScreen p) {
      return p.tourIdle() && p.tourCover()[0] > 0;
   }

   private static void previewTest(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      String[] arg = ASKED.get("previewtest").toString().split(":");
      boolean extras = arg[0].equals("x");
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               ptStart = now;
               featuresOn(extras || arg[1].equals("on"));
               unthrottle(mc);
               Game.createWorld(mc, t);
               ptName = extras ? "x" : arg[0] + "-" + arg[1];
               int[] seq = new int[33];
               for (int i = 0; i < 33; i++) {
                  seq[i] = i <= 16 ? i : 32 - i;
               }

               ptSeq = seq;
               ptIndex = extras ? 0 : Integer.parseInt(arg[2]);
               if (arg.length > 3 && arg[3].equals("big")) {
                  Game.tourWindow(mc, 1512, 861);
               }

               say("previewtest " + ptName + " from step " + ptIndex + ", gui scale " + mc.getWindow().getGuiScale() + ", window " + mc.getWindow().getWidth() + "x"
                  + mc.getWindow().getHeight() + ", cores " + Runtime.getRuntime().availableProcessors());
               next(now);
            }
         }
         case 1 -> {
            if (since > 3000L && screen instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen c) {
               String seed = extras || arg[0].equals("n") ? "4242" : arg[0].equals("t") ? "chunk atlas" : null;
               if (seed != null) {
                  c.getUiState().setSeed(seed);
               }

               if (!pressPreview(c)) {
                  say("previewtest: no preview button");
                  finish(mc);
                  return;
               }

               ptOpen = now;
               ptFirst = -1L;
               ptShot2s = false;
               next(now);
            } else if (since > 30000L) {
               say("previewtest: no Create New World screen");
               finish(mc);
            }
         }
         case 2 -> {
            if (screen instanceof SeedPreviewScreen p) {
               preview = p;
               int[] cover = p.tourCover();
               if (ptFirst < 0L && cover[0] > 0 && cover[1] == cover[0]) {
                  ptFirst = now - ptOpen;
                  say("previewtest " + ptName + " opened: first picture " + ptFirst + " ms, " + p.tourHeld() + ", zoom " + zoomName(p.tourZoomNow()));
               }

               if (!ptShot2s && now - ptOpen >= 2000L) {
                  ptShot2s = true;
                  shot(mc, "pt-" + ptName + "-open-2s");
                  say("previewtest " + ptName + " 2 s after opening: cover " + java.util.Arrays.toString(cover) + ", " + p.tourHeld());
               }

               if (ptShot2s && (ptFirst >= 0L || now - ptOpen > 30000L)) {
                  ptSub = 0;
                  step = extras ? 20 : 10;
                  at = now;
               }
            } else if (since > 20000L) {
               say("previewtest: the preview did not open");
               finish(mc);
            }
         }
         case 10 -> previewLevel(mc, now);
         default -> {
            if (step >= 20 && step < 60) {
               previewExtras(mc, now, since, screen);
            } else {
               finish(mc);
            }
         }
      }
   }

   private static void previewLevel(Minecraft mc, long now) {
      if (preview == null || Game.screen(mc) != preview) {
         say("previewtest: the preview went away");
         finish(mc);
         return;
      }

      double z = previewZooms()[ptSeq[Math.min(ptIndex, ptSeq.length - 1)]];
      String name = "pt-" + ptName + "-" + String.format(java.util.Locale.ROOT, "%02d", ptIndex) + "-" + zoomName(z).replace(':', '_');
      dev.chunkatlas.seed.SeedCache c = preview.tourCache();
      switch (ptSub) {
         case 0 -> {
            if (ptIndex >= ptSeq.length) {
               say("previewtest " + ptName + ": all steps done");
               finish(mc);
            } else if (now - ptStart > 330000L) {
               say("previewtest " + ptName + ": stopped for time, go on from step " + ptIndex);
               finish(mc);
            } else {
               String[] arg = ASKED.get("previewtest").toString().split(":");
               if (arg.length > 3 && arg[3].equals("fail") && c != null && ptIndex == Integer.parseInt(arg[2])) {
                  c.tourFail(dev.chunkatlas.seed.SeedCache.Type.SHEET, 16);
                  say("previewtest " + ptName + ": the next finest sheet picture will fail");
               }

               if (arg.length > 3 && arg[3].equals("fastfail") && c != null && ptIndex == Integer.parseInt(arg[2])) {
                  c.tourFailFast();
                  say("previewtest " + ptName + ": the next fast block of chunks will fail");
               }

               if (c != null && ptIndex == Integer.parseInt(arg[2])) {
                  tourSides(ASKED.get("previewtest").toString(), c);
               }

               preview.tourZoom(z);
               ptLevelAt = now;
               ptFirst = -1L;
               ptMaxWaiting = 0;
               ptDoneAtStart = jobsDone(c);
               ptSub = 1;
            }
         }
         case 1 -> {
            int[] cover = preview.tourCover();
            boolean there = preview.tourZoomNow() == z;
            if (c != null) {
               ptMaxWaiting = Math.max(ptMaxWaiting, c.waiting());
            }

            if (ptFirst < 0L && there && cover[0] > 0 && cover[1] == cover[0]) {
               ptFirst = now - ptLevelAt;
            }

            boolean filled = there && previewFilled(preview);
            if (filled || now - ptLevelAt > 60000L) {
               say(String.format(java.util.Locale.ROOT, "previewtest %s step %d zoom %s: first picture %s, %s, cover %s, most waiting %d, jobs done %d, chunks %s, %s",
                  ptName, ptIndex, zoomName(z), ptFirst < 0L ? "none" : ptFirst + " ms",
                  filled ? "filled " + (now - ptLevelAt) + " ms" : "NOT filled after 60 s (waiting " + (c == null ? -1 : c.waiting()) + ", close-up jobs " + (c == null ? -1 : c.detailJobs()) + ")",
                  java.util.Arrays.toString(cover), ptMaxWaiting, jobsDone(c) - ptDoneAtStart, c == null ? "-" : c.tourPaths() + "; " + c.world().tourSplit(), preview.tourHeld()));
               shot(mc, name + "-filled");
               ptMark = now;
               ptSub = 2;
            }
         }
         case 2 -> {
            if (now - ptMark >= 3000L) {
               shot(mc, name + "-filled3s");
               framesStart();
               ptMark = now;
               ptSub = 3;
            }
         }
         case 3 -> {
            if (now - ptMark >= 5000L) {
               say("previewtest " + ptName + " step " + ptIndex + " idle 5 s: " + framesStop() + ", " + preview.tourHeld());
               framesStart();
               preview.tourPan(preview.width * 0.25);
               ptCentre = preview.tourCentre();
               ptMaxWaiting = 0;
               ptMark = now;
               ptSub = 4;
            }
         }
         case 4 -> {
            if (c != null) {
               ptMaxWaiting = Math.max(ptMaxWaiting, c.waiting());
            }

            if (now - ptMark >= 5000L) {
               preview.tourPan(-preview.width * 0.25);
            }

            if (now - ptMark >= 10000L) {
               preview.tourPan(0.0);
               preview.tourCentre(ptCentre[0], ptCentre[1]);
               String f = framesStop();
               say("previewtest " + ptName + " step " + ptIndex + " pan 10 s: " + f + ", most waiting " + ptMaxWaiting + ", " + memory());
               ptIndex++;
               ptSub = 0;
            }
         }
         default -> finish(mc);
      }
   }

   private static void previewExtras(Minecraft mc, long now, long since, Screen screen) {
      SeedPreviewScreen p = preview;
      dev.chunkatlas.seed.SeedCache c = p == null ? null : p.tourCache();
      if (step < 31 && screen != p) {
         say("previewtest x: the preview went away at step " + step);
         finish(mc);
         return;
      }

      switch (step) {
         case 20 -> {
            p.tourZoom(0.5);
            p.tourDrag(-4.0 * p.width, 0.0);
            next(now);
         }
         case 21 -> {
            if (since > 1200L) {
               shot(mc, "pt-x-before-change");
               say("previewtest x before the change: " + p.tourHeld() + ", waiting " + (c == null ? -1 : c.waiting()) + ", close-up jobs " + (c == null ? -1 : c.detailJobs()) + ", threads " + seedThreads());
               ptCache = c;
               p.tourSeed("chunk atlas");
               say("previewtest x right after the change: " + p.tourHeld());
               ptFirst = -1L;
               ptShot2s = false;
               next(now);
            }
         }
         case 22 -> {
            int[] cover = p.tourCover();
            if (!ptShot2s && since >= 100L) {
               ptShot2s = true;
               shot(mc, "pt-x-change-100ms");
               say("previewtest x " + since + " ms after the change: " + p.tourHeld() + ", old cache waiting " + (ptCache == null ? -1 : ptCache.waiting()) + ", threads " + seedThreads());
            }

            if (ptFirst < 0L && cover[0] > 0 && cover[1] == cover[0]) {
               ptFirst = since;
               say("previewtest x after the change: first picture " + since + " ms, " + p.tourHeld());
               shot(mc, "pt-x-change-first");
            }

            boolean filled = previewFilled(p);
            if (filled || since > 60000L) {
               say("previewtest x after the change: " + (filled ? "filled " + since + " ms" : "NOT filled after 60 s") + ", " + p.tourHeld() + ", old cache waiting "
                  + (ptCache == null ? -1 : ptCache.waiting()) + ", threads " + seedThreads());
               shot(mc, "pt-x-change-filled");
               framesStart();
               ptSub = 0;
               next(now);
            }
         }
         case 23 -> {
            if (ptSub < 20) {
               p.tourDrag(-p.width, 0.0);
               ptSub++;
            } else {
               say("previewtest x fast drag of 20 screens: " + framesStop() + ", waiting " + (c == null ? -1 : c.waiting()));
               shot(mc, "pt-x-drag-end");
               next(now);
            }
         }
         case 24 -> {
            boolean filled = previewFilled(p);
            if (filled || since > 60000L) {
               say("previewtest x after the drag: " + (filled ? "filled " + since + " ms" : "NOT filled after 60 s") + ", " + p.tourHeld() + ", " + memory());
               shot(mc, "pt-x-drag-filled");
               p.tourZoom(0.5);
               next(now);
            }
         }
         case 25 -> {
            if (since > 3000L && p.tourIdle() || since > 30000L) {
               framesStart();
               ptSub = 0;
               next(now);
            }
         }
         case 26 -> {
            if (ptSub < 40) {
               p.tourScroll(ptSub < 20 ? 1.0 : -1.0);
               ptSub++;
            } else if (since > 4000L) {
               say("previewtest x 20 notches in and 20 out: " + framesStop() + ", zoom now " + zoomName(p.tourZoomNow()) + ", " + p.tourHeld());
               next(now);
            }
         }
         case 27 -> {
            boolean filled = previewFilled(p);
            if (filled || since > 60000L) {
               say("previewtest x after scrolling: " + (filled ? "filled " + since + " ms" : "NOT filled after 60 s") + ", cover " + java.util.Arrays.toString(p.tourCover()) + ", " + p.tourHeld());
               shot(mc, "pt-x-scroll-filled");
               ptMark = mc.getWindow().getWidth() * 100000L + mc.getWindow().getHeight();
               Game.tourWindow(mc, mc.getWindow().getWidth() * 2 / 3, mc.getWindow().getHeight() * 2 / 3);
               next(now);
            }
         }
         case 28, 29 -> {
            boolean filled = previewFilled(p);
            if (since > 1500L && (filled || since > 30000L)) {
               String which = step == 28 ? "smaller" : "larger";
               say("previewtest x window " + which + " " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight() + ", screen " + p.width + "x" + p.height + ": "
                  + (filled ? "filled " + since + " ms" : "NOT filled after 30 s") + ", cover " + java.util.Arrays.toString(p.tourCover()));
               shot(mc, "pt-x-window-" + which);
               if (step == 28) {
                  Game.tourWindow(mc, (int)(ptMark / 100000L), (int)(ptMark % 100000L));
               } else {
                  p.tourZoom(0.5);
                  p.tourDrag(-6.0 * p.width, 0.0);
               }

               next(now);
            }
         }
         case 30 -> {
            if (since > 1200L) {
               ptCache = c;
               say("previewtest x before closing: waiting " + (c == null ? -1 : c.waiting()) + ", close-up jobs " + (c == null ? -1 : c.detailJobs()) + ", threads " + seedThreads());
               p.onClose();
               next(now);
            }
         }
         case 31 -> {
            if (since > 5000L) {
               say("previewtest x 5 s after closing: waiting " + (ptCache == null ? -1 : ptCache.waiting()) + ", close-up jobs " + (ptCache == null ? -1 : ptCache.detailJobs())
                  + ", threads " + seedThreads() + ", screen " + (screen == null ? "none" : screen.getClass().getSimpleName()) + ", " + memory());
               if (screen == null || !pressPreview(screen)) {
                  say("previewtest x: could not reopen");
                  finish(mc);
                  return;
               }

               ptFirst = -1L;
               next(now);
            }
         }
         case 32 -> {
            if (screen instanceof SeedPreviewScreen q) {
               preview = q;
               int[] cover = q.tourCover();
               if (ptFirst < 0L && cover[0] > 0 && cover[1] == cover[0]) {
                  ptFirst = since;
                  say("previewtest x reopened: first picture " + since + " ms, " + q.tourHeld() + ", zoom " + zoomName(q.tourZoomNow()) + ", threads " + seedThreads());
                  shot(mc, "pt-x-reopen-first");
               }

               dev.chunkatlas.seed.SeedCache qc = q.tourCache();
               if (ptFirst >= 0L && qc != null && q.tourIdle() || since > 60000L) {
                  say("previewtest x reopened: " + (ptFirst >= 0L && q.tourIdle() ? "filled " + since + " ms" : "NOT filled after 60 s") + ", jobs " + (qc == null ? "none" : qc.stats())
                     + ", threads " + seedThreads());
                  shot(mc, "pt-x-reopen-filled");
                  finish(mc);
               }
            } else if (since > 20000L) {
               say("previewtest x: the preview did not reopen");
               finish(mc);
            }
         }
         default -> finish(mc);
      }
   }

   private static int[] smSpot;
   private static String smBiome;
   private static volatile boolean smFound;
   private static final double[] SEED_MAP_ZOOMS = {4.0, 2.0, 1.0, 0.5, 0.25};

   private static void seedMapTest(Minecraft mc) {
      long now = System.currentTimeMillis();
      long since = now - at;
      Screen screen = Game.screen(mc);
      if (screen instanceof ChoiceCard w) {
         w.accept();
         return;
      }

      String[] smArg = ASKED.get("seedmaptest").toString().split(":");
      int place = Integer.parseInt(smArg[0]);
      String[][] biomes = {{"jungle", "bamboo_jungle", "sparse_jungle", "forest", "birch_forest"}, {"desert", "badlands", "wooded_badlands"}, {"beach", "snowy_beach", "stony_shore"}};
      switch (step) {
         case 0 -> {
            if (!Game.busy(mc) && screen instanceof TitleScreen t && ++titleTicks >= 60) {
               title = t;
               Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
               next(now);
            }
         }
         case 1 -> {
            if (mc.level != null && mc.player != null && screen == null && since > 6000L) {
               featuresOn(true);
               unthrottle(mc);
               int maxRx = Integer.MIN_VALUE;
               int minRz = Integer.MAX_VALUE;
               int maxRz = Integer.MIN_VALUE;
               Path regions = ASKED.get("view").resolve("dimensions/minecraft/overworld/region");
               try (var files = Files.list(Files.isDirectory(regions) ? regions : ASKED.get("view").resolve("region"))) {
                  for (Path f : (Iterable<Path>)files::iterator) {
                     String[] part = f.getFileName().toString().split("\\.");
                     if (part.length == 4 && part[3].equals("mca")) {
                        maxRx = Math.max(maxRx, Integer.parseInt(part[1]));
                        minRz = Math.min(minRz, Integer.parseInt(part[2]));
                        maxRz = Math.max(maxRz, Integer.parseInt(part[2]));
                     }
                  }
               } catch (IOException | RuntimeException e) {
                  say("seedmaptest: no region files: " + e);
               }

               int ox = (maxRx + 1) * 512 + 26000;
               int oz = (minRz + maxRz + 1) * 256;
               say("seedmaptest place " + place + ": saved land to region x " + maxRx + ", looking from " + ox + ", " + oz + ", gui scale " + mc.getWindow().getGuiScale()
                  + ", window " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight());
               net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
               smFound = false;
               long t0 = System.currentTimeMillis();
               server.execute(() -> {
                  try {
                     var level = server.overworld();
                     for (String b : biomes[place]) {
                        var found = level.findClosestBiome3d(h -> Game.isBiome(h, "minecraft:" + b), new net.minecraft.core.BlockPos(ox, 64, oz), 6000, 32, 64);
                        if (found != null) {
                           smSpot = new int[]{found.getFirst().getX(), found.getFirst().getZ()};
                           smBiome = b;
                           break;
                        }
                     }
                  } catch (RuntimeException e) {
                     say("seedmaptest: locate failed: " + e);
                  }

                  say("seedmaptest locate " + (smBiome == null ? "found nothing" : smBiome + " at " + smSpot[0] + ", " + smSpot[1]) + " in " + (System.currentTimeMillis() - t0) + " ms");
                  smFound = true;
               });
               next(now);
            } else if (since > 90000L) {
               say("never got into the world");
               finish(mc);
            }
         }
         case 2 -> {
            if (smFound) {
               if (smSpot == null) {
                  finish(mc);
               } else {
                  press(mc, "key.chunkatlas.open");
                  next(now);
               }
            } else if (since > 120000L) {
               say("seedmaptest: locate never finished");
               finish(mc);
            }
         }
         case 3 -> {
            if (screen instanceof MapScreen m && since > 2000L) {
               map = m;
               if (!m.seedLayer().shown()) {
                  m.seedLayer().toggle();
               }

               m.seedCentre(smSpot[0] + 0.5, smSpot[1] + 0.5);
               ptIndex = 0;
               ptSub = 0;
               step = 10;
               at = now;
            } else if (since > 20000L) {
               say("seedmaptest: the map did not open");
               finish(mc);
            }
         }
         case 10 -> seedMapLevel(mc, now);
         default -> finish(mc);
      }
   }

   private static void seedMapLevel(Minecraft mc, long now) {
      if (Game.screen(mc) != map) {
         say("seedmaptest: the map went away");
         finish(mc);
         return;
      }

      SeedMapLayer layer = map.seedLayer();
      dev.chunkatlas.seed.SeedCache c = layer.cache();
      String name = "sm-" + smBiome + "-" + (ptIndex < SEED_MAP_ZOOMS.length ? zoomName(SEED_MAP_ZOOMS[ptIndex]).replace(':', '_') : "end");
      switch (ptSub) {
         case 0 -> {
            if (ptIndex >= SEED_MAP_ZOOMS.length) {
               say("seedmaptest " + smBiome + ": all zooms done");
               finish(mc);
            } else {
               if (ptIndex == 0 && c != null && ASKED.get("seedmaptest").toString().contains(":fastfail")) {
                  c.tourFailFast();
                  say("seedmaptest: the next fast block of chunks will fail");
               }

               if (ptIndex == 0 && c != null) {
                  tourSides(ASKED.get("seedmaptest").toString(), c);
               }

               map.seedCentre(smSpot[0] + 0.5, smSpot[1] + 0.5);
               map.tourZoomTo(SEED_MAP_ZOOMS[ptIndex]);
               ptLevelAt = now;
               ptFirst = -1L;
               ptMaxWaiting = 0;
               ptDoneAtStart = jobsDone(c);
               ptSub = 1;
            }
         }
         case 1 -> {
            if (c != null) {
               ptMaxWaiting = Math.max(ptMaxWaiting, c.waiting());
            }

            if (ptFirst < 0L && c != null && layer.tourPixel(smSpot[0], smSpot[1]) != 0) {
               ptFirst = now - ptLevelAt;
            }

            boolean filled = c != null && layer.tourIdle() && layer.tourDetailJobs() == 0 && layer.settled() && now - ptLevelAt > 500L;
            if (filled || now - ptLevelAt > 60000L) {
               say(String.format(java.util.Locale.ROOT, "seedmaptest %s zoom %s (%.2f): first picture %s, %s, most waiting %d, jobs done %d; %s",
                  smBiome, zoomName(SEED_MAP_ZOOMS[ptIndex]), map.seedZoom(), ptFirst < 0L ? "none" : ptFirst + " ms",
                  filled ? "filled " + (now - ptLevelAt) + " ms" : "NOT filled after 60 s (close-up jobs " + layer.tourDetailJobs() + ")", ptMaxWaiting, jobsDone(c) - ptDoneAtStart,
                  layer.tourState() + ", failures " + (c == null ? "-" : c.tourFailures()) + ", chunks " + (c == null ? "-" : c.tourPaths() + "; " + c.world().tourSplit())));
               shot(mc, name + "-filled");
               ptMark = now;
               ptSub = 2;
            }
         }
         case 2 -> {
            if (now - ptMark >= 3000L) {
               shot(mc, name + "-filled3s");
               framesStart();
               ptMark = now;
               ptSub = 3;
            }
         }
         case 3 -> {
            if (now - ptMark >= 5000L) {
               say("seedmaptest " + smBiome + " zoom " + zoomName(SEED_MAP_ZOOMS[ptIndex]) + " idle 5 s: " + framesStop());
               framesStart();
               ptMaxWaiting = 0;
               ptMark = now;
               ptSub = 4;
            }
         }
         case 4 -> {
            if (c != null) {
               ptMaxWaiting = Math.max(ptMaxWaiting, c.waiting());
            }

            map.tourPan(now - ptMark < 5000L ? 1 : -1, 0, 1, 0.05F);
            if (now - ptMark >= 10000L) {
               say("seedmaptest " + smBiome + " zoom " + zoomName(SEED_MAP_ZOOMS[ptIndex]) + " pan 10 s: " + framesStop() + ", most waiting " + ptMaxWaiting + ", " + memory());
               ptIndex++;
               ptSub = 0;
            }
         }
         default -> finish(mc);
      }
   }

   private static void tourSides(String value, dev.chunkatlas.seed.SeedCache c) {
      for (String part : value.split(":")) {
         if (part.startsWith("sides=")) {
            String[] n = part.substring(6).split("\\.");
            c.tourSides(Integer.parseInt(n[0]), Integer.parseInt(n[1]), Integer.parseInt(n[2]));
            say("close-up block sides " + part.substring(6));
         }
      }
   }

   private static MobFacesTour mobFaces;

   private static void mobFacesTour(Minecraft mc) {
      long now = System.currentTimeMillis();
      if (step == 0) {
         if (!Game.busy(mc) && Game.screen(mc) instanceof TitleScreen && ++titleTicks >= 60) {
            Game.openWorld(mc, ASKED.get("ingame").toString(), () -> say("the world would not open"));
            next(now);
         }
      } else if (mobFaces != null) {
         if (mobFaces.done(name -> shot(mc, name))) {
            finish(mc);
         }
      } else if (mc.level != null && mc.player != null && now - at > 6000L) {
         mobFaces = new MobFacesTour(mc, DevTour::say);
         Game.open(mc, mobFaces);
      } else if (now - at > 120000L) {
         say("mobfaces: no world");
         finish(mc);
      }
   }

   private static OpenTour openTour;

   private static void openTour(Minecraft mc) {
      if (openTour == null) {
         dev.chunkatlas.theme.Choice was = dev.chunkatlas.UiThemes.choice();
         UNDO.add(() -> dev.chunkatlas.UiThemes.choose(was));
         openTour = new OpenTour(mc, ASKED, DevTour::say, name -> shot(mc, name));
      }

      if (openTour.tick()) {
         finish(mc);
      }
   }

   private static void shot(Minecraft mc, String name) {
      say("picture " + name + (map == null ? "" : ": " + map.tourState()));
      Game.screenshot(mc, "chunkatlas-" + name + ".png", message -> {});
   }

   private static final List<Runnable> UNDO = new ArrayList<>();

   private static void finish(Minecraft mc) {
      for (int i = UNDO.size() - 1; i >= 0; i--) {
         UNDO.get(i).run();
      }

      UNDO.clear();
      done = true;
      MapScreen.tourDeaf = false;
      say("done");
      mc.stop();
   }

   static void slowFrame(String text) {
      if (log != null) {
         say(text);
      }
   }

   private static void say(String text) {
      if (log != null) {
         try {
            Files.writeString(log, System.currentTimeMillis() + " " + text + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
         } catch (IOException ignored) {
         }
      }
   }
}
