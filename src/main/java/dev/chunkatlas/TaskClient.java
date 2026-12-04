package dev.chunkatlas;

import dev.chunkatlas.engine.AddBatch;
import dev.chunkatlas.engine.Area;
import dev.chunkatlas.engine.BorderBook;
import dev.chunkatlas.engine.Borders;
import dev.chunkatlas.engine.ChunkSelection;
import dev.chunkatlas.engine.ChunkTasks;
import dev.chunkatlas.engine.TaskBook;
import dev.chunkatlas.engine.TaskPause;
import dev.chunkatlas.gui.Ui;
import dev.chunkatlas.net.AtlasNet;
import dev.chunkatlas.port.ClientNet;
import dev.chunkatlas.port.Events;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;

public final class TaskClient {
   public static final String[] SOUNDS = {"", "minecraft:entity.enderman.teleport", "minecraft:block.note_block.bass", "minecraft:block.bell.use"};
   public static final String[] EFFECTS = {"", "minecraft:portal", "minecraft:smoke", "minecraft:witch"};
   private static List<ChunkTasks.View> remote = List.of();
   private static int remoteAtOnce = 1;
   private static boolean remoteAdmin;
   private static boolean heard;
   private static Map<String, BorderBook.Border> remoteBorders = Map.of();
   private static final Map<Integer, ChunkSelection> dealt = new HashMap<>();
   private static final int MAX_REMOTE_REGIONS = TaskBook.MAX_CHUNKS;
   private static int version;
   private static int seenLocal = -1;
   private static String problem;
   private static final long ANSWER_WAIT_NANOS = 5_000_000_000L;
   private static final Map<AddBatch, Long> batches = new LinkedHashMap<>();

   private TaskClient() {
   }

   static void register() {
      GenerateFromList.register();
      Events.serverStarted(server -> {
         if (server instanceof IntegratedServer) {
            Borders.options(localOptions());
            ChunkTasks.pauseRules(localPauseRules());
            boolean fromList = GenerateFromList.wants(server);
            ChunkTasks started = ChunkTasks.started(server, fromList || Settings.tasksRejoin() == 0);
            Borders.started(server);
            if (fromList) {
               GenerateFromList.started(started);
            }
         }
      });
      Events.serverStopping(server -> {
         if (server instanceof IntegratedServer) {
            ChunkTasks.stopping(server);
            Borders.stopping(server);
         }
      });
      Events.serverTick(server -> {
         if (server instanceof IntegratedServer) {
            ChunkTasks tasks = ChunkTasks.of(server);
            Borders borders = Borders.of(server);
            if (tasks != null) {
               tasks.tick();
            }

            if (borders != null) {
               borders.tick();
            }
         }
      });
      Events.clientTick(TaskClient::tick);
      ClientNet.receive(AtlasNet.TasksUpdate.TYPE, u -> heard(u));
      Events.left(mc -> {
         remote = List.of();
         remoteBorders = Map.of();
         remoteAdmin = false;
         heard = false;
         dealt.clear();
         seenLocal = -1;
         version++;
      });
   }

   static Borders.Options localOptions() {
      String message = Settings.borderMessage();
      return new Borders.Options(
         message == null ? Ui.t("chunkatlas.border.message.default") : message, SOUNDS[Math.min(SOUNDS.length - 1, Settings.borderSound())],
         EFFECTS[Math.min(EFFECTS.length - 1, Settings.borderEffect())], Settings.borderParticles(), "minecraft:end_rod", Settings.borderOpsCross(),
         Settings.borderMessageIn() == 1, 8 << Settings.borderEdgeRange(), -1, Settings.borderMobsOutside()
      );
   }

   static TaskPause.Rules localPauseRules() {
      return new TaskPause.Rules(Settings.tasksPausePlayers(), new int[]{0, 40, 50}[Settings.tasksPauseSlow()], new int[]{0, 10, 20}[Settings.tasksPauseMemory()]);
   }

   private static void tick(Minecraft mc) {
      long now = System.nanoTime();
      for (var it = batches.entrySet().iterator(); it.hasNext(); ) {
         var e = it.next();
         if (e.getKey().done()) {
            it.remove();
         } else if (now - e.getValue() >= 0) {
            it.remove();
            if (e.getKey().giveUp()) {
               report(e.getKey());
            }
         }
      }

      ChunkTasks tasks = local();
      if (tasks == null) {
         return;
      }

      if (mc.level != null && mc.level.getGameTime() % 20L == 0L) {
         Borders.options(localOptions());
         ChunkTasks.pauseRules(localPauseRules());
      }

      for (ChunkTasks.View v : tasks.views()) {
         ChunkSelection had = dealt.get(v.id());
         if (had == null) {
            had = tasks.dealt(v.id());
            tasks.takeFresh(v.id(), ChunkTasks.FOR_MAP);
            dealt.put(v.id(), had);
         } else {
            add(had, tasks.takeFresh(v.id(), ChunkTasks.FOR_MAP));
         }
      }

      if (tasks.version() != seenLocal) {
         seenLocal = tasks.version();
         dealt.keySet().removeIf(id -> tasks.views().stream().noneMatch(v -> v.id() == id));
         version++;
      }
   }

   private static void heard(AtlasNet.TasksUpdate u) {
      heard = true;
      remoteAdmin = u.admin();
      remoteAtOnce = u.atOnce();
      if (u.full()) {
         dealt.clear();
      } else {
         dealt.keySet().removeIf(id -> u.tasks().stream().noneMatch(t -> t.id() == id));
      }

      int regions = dealt.values().stream().mapToInt(s -> s.regions().size()).sum();
      List<ChunkTasks.View> views = new ArrayList<>();
      for (AtlasNet.TaskInfo t : u.tasks()) {
         Area area = t.area().isEmpty() ? null : Area.read(t.area());
         views.add(new ChunkTasks.View(
            t.id(), t.dimension(), area, area == null, TaskBook.State.of(t.state()), t.done(), t.total(), 0, t.rate(), t.secondsLeft(), t.flying(), t.hold()
         ));
         ChunkSelection had = dealt.get(t.id());
         if (had == null) {
            had = new ChunkSelection();
            dealt.put(t.id(), had);
         }

         for (long region : t.dealt().regions()) {
            boolean known = had.regions().contains(region);
            if (known || regions < MAX_REMOTE_REGIONS) {
               had.add((int)(region >> 32), (int)region, t.dealt().bits((int)(region >> 32), (int)region));
               if (!known && had.regions().contains(region)) {
                  regions++;
               }
            }
         }
      }

      remote = List.copyOf(views);
      Map<String, BorderBook.Border> borders = new LinkedHashMap<>();
      for (AtlasNet.BorderInfo b : u.borders()) {
         Area area = Area.read(b.area());
         if (area != null) {
            borders.put(b.dimension(), new BorderBook.Border(area, b.wrap()));
         }
      }

      remoteBorders = Map.copyOf(borders);
      version++;
   }

   private static void add(ChunkSelection into, ChunkSelection more) {
      for (long region : more.regions()) {
         into.add((int)(region >> 32), (int)region, more.bits((int)(region >> 32), (int)region));
      }
   }

   private static IntegratedServer server() {
      return Minecraft.getInstance().getSingleplayerServer();
   }

   static ChunkTasks local() {
      IntegratedServer s = server();
      return s == null ? null : ChunkTasks.of(s);
   }

   private static Borders localBorders() {
      IntegratedServer s = server();
      return s == null ? null : Borders.of(s);
   }

   public static int version() {
      ChunkTasks t = local();
      Borders b = localBorders();
      return version + (t == null ? 0 : t.version()) + (b == null ? 0 : b.version() * 7919);
   }

   public static boolean usable() {
      return local() != null || heard && remoteAdmin && ServerLink.canEdit() && ServerLink.canSend(AtlasNet.TaskCommand.TYPE);
   }

   public static String blocked() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return Ui.t("chunkatlas.generate.offline");
      }

      if (usable()) {
         return null;
      }

      boolean served = ServerLink.hasMod() && ServerLink.canSend(AtlasNet.TaskCommand.TYPE);
      return Ui.t(served ? "chunkatlas.tasks.admins" : "chunkatlas.generate.needs_server");
   }

   public static List<ChunkTasks.View> tasks() {
      ChunkTasks t = local();
      return t != null ? t.views() : remote;
   }

   public static int atOnce() {
      ChunkTasks t = local();
      return t != null ? t.atOnce() : remoteAtOnce;
   }

   public static ChunkSelection dealt(int id) {
      ChunkSelection d = dealt.get(id);
      return d == null ? new ChunkSelection() : d;
   }

   public static Map<String, BorderBook.Border> borders() {
      Borders b = localBorders();
      return b != null ? b.all() : remoteBorders;
   }

   public static BorderBook.Border border(String dimension) {
      return dimension == null ? null : borders().get(dimension);
   }

   static void fail(String key) {
      problem = Ui.t(key);
   }

   public static String takeProblem() {
      String p = problem;
      problem = null;
      return p;
   }

   private static void onServer(java.util.function.Consumer<ChunkTasks> run) {
      IntegratedServer s = server();
      if (s != null) {
         s.execute(() -> {
            ChunkTasks t = ChunkTasks.of(s);
            if (t != null) {
               run.accept(t);
            }
         });
      }
   }

   private static boolean send(AtlasNet.TaskCommand c) {
      if (ServerLink.canSend(AtlasNet.TaskCommand.TYPE)) {
         ClientNet.send(c);
         return true;
      }

      return false;
   }

   private static int ask() {
      return ask(null, null);
   }

   private static int ask(AddBatch batch, String dimension) {
      return ServerLink.ask(reply -> {
         if (batch != null) {
            answered(batch, dimension, reply.ok() ? null : reply.key());
         } else if (!reply.ok()) {
            problem = Ui.t(reply.key());
         }
      });
   }

   private static void answered(AddBatch batch, String dimension, String why) {
      if (batch.answer(dimension, why)) {
         report(batch);
      }
   }

   private static void report(AddBatch batch) {
      problem = batch.firstRefusedDimension() == null
         ? Ui.t("chunkatlas.tasks.started_of", batch.started(), batch.total())
         : Ui.t("chunkatlas.tasks.started_refused", batch.started(), batch.total(), batch.firstRefusedDimension(), Ui.t(batch.firstReason()));
   }

   public static void add(String dimension, Area area, ChunkTasks.WorldBorderUse border, double borderSize, boolean load) {
      add(dimension, area, border, borderSize, load, null);
   }

   public static void addAll(List<String> dimensions, Area area, ChunkTasks.WorldBorderUse border, double borderSize, boolean load) {
      AddBatch batch = new AddBatch(dimensions);
      if (local() == null) {
         batches.put(batch, System.nanoTime() + ANSWER_WAIT_NANOS);
      }

      for (String d : dimensions) {
         add(d, area, border, borderSize, load, batch);
      }
   }

   private static void add(String dimension, Area area, ChunkTasks.WorldBorderUse border, double borderSize, boolean load, AddBatch batch) {
      int speed = Settings.generateSpeed();
      boolean finish = Settings.generateFinish();
      String starter = Minecraft.getInstance().player == null ? "" : Minecraft.getInstance().player.getStringUUID();
      if (local() != null) {
         onServer(t -> {
            String why = t.refusal(dimension, border == ChunkTasks.WorldBorderUse.FIT ? 1 : (int)Math.min(Integer.MAX_VALUE, area.chunkCount()));
            if (why == null && t.add(dimension, area, border, borderSize, speed, finish, load, starter) == null) {
               why = "chunkatlas.tasks.failed";
            }

            String left = why;
            Minecraft.getInstance().execute(() -> {
               if (batch != null) {
                  answered(batch, dimension, left);
               } else if (left != null) {
                  problem = Ui.t(left);
               }
            });
         });
      } else {
         int id = ask(batch, dimension);
         if (!send(new AtlasNet.TaskCommand(AtlasNet.TaskCommand.ADD, id, dimension, area.write(), border.ordinal(), borderSize, speed, finish, 0, false, load))) {
            ServerLink.answer(id, new AtlasNet.Reply(id, false, "chunkatlas.tasks.failed", 0, 0, 0));
         }
      }
   }

   public static void pause(int id, boolean on) {
      if (local() != null) {
         onServer(t -> t.pause(id, on));
      } else {
         send(AtlasNet.TaskCommand.of(on ? AtlasNet.TaskCommand.PAUSE : AtlasNet.TaskCommand.RESUME, id));
      }
   }

   public static void cancel(int id) {
      if (local() != null) {
         onServer(t -> t.cancel(id));
      } else {
         send(AtlasNet.TaskCommand.of(AtlasNet.TaskCommand.CANCEL, id));
      }
   }

   public static void atOnce(int n) {
      if (local() != null) {
         onServer(t -> t.atOnce(n));
      } else {
         remoteAtOnce = Math.max(1, Math.min(TaskBook.MAX_AT_ONCE, n));
         send(new AtlasNet.TaskCommand(AtlasNet.TaskCommand.AT_ONCE, 0, "", "", 0, 0.0, 0, false, n, false));
      }
   }

   public static void border(String dimension, BorderBook.Border border) {
      IntegratedServer s = server();
      if (s != null) {
         s.execute(() -> {
            Borders b = Borders.of(s);
            if (b != null) {
               b.set(dimension, border);
            }
         });
      } else if (border == null) {
         send(new AtlasNet.TaskCommand(AtlasNet.TaskCommand.BORDER_CLEAR, 0, dimension, "", 0, 0.0, 0, false, 0, false));
      } else {
         send(new AtlasNet.TaskCommand(AtlasNet.TaskCommand.BORDER_SET, ask(), dimension, border.area().write(), 0, 0.0, 0, false, 0, border.wrap()));
      }
   }
}
