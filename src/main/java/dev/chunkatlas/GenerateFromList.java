package dev.chunkatlas;

import dev.chunkatlas.engine.Area;
import dev.chunkatlas.engine.BorderBook;
import dev.chunkatlas.engine.Borders;
import dev.chunkatlas.engine.ChunkSelection;
import dev.chunkatlas.engine.ChunkTasks;
import dev.chunkatlas.engine.TaskBook;
import dev.chunkatlas.gui.MapScreen;
import dev.chunkatlas.port.Events;
import dev.chunkatlas.port.Game;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

public final class GenerateFromList {
   private record Request(String dimension, Area area, BorderBook.Border border, ChunkSelection picked, int speed, boolean finish, boolean load) {
   }

   private static final int GIVE_UP_TICKS = 100;
   private static final int JOIN_TICKS = 1200;
   private static final List<Request> REQUESTS = new ArrayList<>();
   private static volatile Path folder;
   private static volatile String levelId;
   private static volatile boolean returning;
   private static volatile boolean added;
   private static volatile Screen map;
   private static volatile int idle;

   private GenerateFromList() {
   }

   static void register() {
      Events.clientTick(GenerateFromList::tick);
      Events.left(mc -> mc.execute(GenerateFromList::end));
   }

   public static boolean possible(Path world) {
      return world != null && Minecraft.getInstance().level == null && Files.isRegularFile(world.resolve("level.dat"));
   }

   public static boolean on() {
      return folder != null;
   }

   public static void area(Path world, List<String> dimensions, Area area, BorderBook.Border border, boolean land, boolean load) {
      List<Request> requests = new ArrayList<>();
      for (String dimension : dimensions) {
         requests.add(new Request(dimension, land ? area : null, border, null, Settings.generateSpeed(), Settings.generateFinish(), load));
      }

      begin(world, requests);
   }

   public static void picked(Path world, String dimension, ChunkSelection chunks, int speed, boolean finish) {
      begin(world, List.of(new Request(dimension, null, null, chunks.copy(), speed, finish, false)));
   }

   private static synchronized void begin(Path world, List<Request> requests) {
      Minecraft mc = Minecraft.getInstance();
      folder = world;
      levelId = world.getFileName().toString();
      REQUESTS.clear();
      REQUESTS.addAll(requests);
      returning = true;
      added = false;
      map = null;
      idle = 0;
      Game.openWorld(mc, levelId, GenerateFromList::cancelled);
   }

   private static void cancelled() {
      Path world = folder;
      end();
      if (world != null && Minecraft.getInstance().level == null) {
         ChunkAtlas.open(new SelectWorldScreen(new TitleScreen()), world);
      }
   }

   private static synchronized boolean mine(Minecraft mc) {
      MinecraftServer server = mc.getSingleplayerServer();
      return folder != null && mc.level != null && server != null && levelId.equals(server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString());
   }

   private static synchronized void end() {
      folder = null;
      levelId = null;
      REQUESTS.clear();
      returning = false;
      added = false;
      map = null;
      idle = 0;
   }

   static synchronized boolean wants(MinecraftServer server) {
      if (folder == null) {
         return false;
      }

      if (!levelId.equals(server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString())) {
         end();
         return false;
      }

      return !added;
   }

   static synchronized void started(ChunkTasks tasks, Borders borders) {
      for (Request r : REQUESTS) {
         if (r.border() != null) {
            borders.set(r.dimension(), r.border());
         }

         if (r.area() == null && r.picked() == null) {
            continue;
         }

         String why = r.picked() != null ? tasks.refusal(r.dimension(), r.picked().size())
            : tasks.refusal(r.dimension(), (int)Math.min(Integer.MAX_VALUE, r.area().chunkCount()));
         TaskBook.Task t = why != null ? null : r.picked() != null ? tasks.addPicked(r.dimension(), r.picked(), r.speed(), r.finish(), "")
            : tasks.add(r.dimension(), r.area(), r.speed(), r.finish(), r.load(), "");
         if (t == null) {
            String key = why == null ? "chunkatlas.tasks.failed" : why;
            Minecraft.getInstance().execute(() -> TaskClient.fail(key));
            returning = false;
            break;
         }
      }

      REQUESTS.clear();
      added = true;
   }

   private static boolean loading(Screen screen) {
      return Game.loadingScreen(screen);
   }

   private static void tick(Minecraft mc) {
      if (folder == null) {
         return;
      }

      Screen screen = Game.screen(mc);
      if (added && mc.level == null) {
         if (++idle >= JOIN_TICKS) {
            end();
         }

         return;
      }

      if (added && !mine(mc)) {
         end();
         return;
      }

      if (!added) {
         boolean back = mc.level == null && (screen instanceof TitleScreen || screen instanceof SelectWorldScreen);
         idle = back ? idle + 1 : 0;
         if (idle >= GIVE_UP_TICKS) {
            cancelled();
         }

         return;
      }

      if (map == null) {
         idle = 0;
         if (mc.player == null || screen != null || Game.busy(mc)) {
            return;
         }

         InGame.open(mc, null);
         Screen shown = Game.screen(mc);
         if (shown instanceof MapScreen m) {
            m.showTasks();
            map = m;
         }

         if (map == null || !returning) {
            end();
         }

         return;
      }

      if (screen == null) {
         end();
         return;
      }

      if (screen != map) {
         return;
      }

      for (ChunkTasks.View v : TaskClient.tasks()) {
         if (v.state().active()) {
            return;
         }
      }

      Path world = folder;
      end();
      if (mc.level != null) {
         Game.leaveLevel(mc.level);
      }

      Game.disconnect(mc, new TitleScreen());
      ChunkAtlas.open(new SelectWorldScreen(new TitleScreen()), world);
   }
}
