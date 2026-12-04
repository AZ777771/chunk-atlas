package dev.chunkatlas.port;

import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.storage.LevelSummary;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

public final class Game {
   private Game() {
   }

   public static Screen screen(Minecraft mc) {
      return mc.screen;
   }

   public static void open(Minecraft mc, Screen screen) {
      mc.setScreen(screen);
   }

   public static boolean debugOpen(Minecraft mc) {
      return mc.options.renderDebug;
   }

   public static int bossBars(Minecraft mc) {
      return mc.gui.getBossOverlay().events.size();
   }

   public static void toast(Minecraft mc, String title, String text) {
      net.minecraft.client.gui.components.toasts.SystemToast.add(
         mc.getToasts(), net.minecraft.client.gui.components.toasts.SystemToast.SystemToastIds.PERIODIC_NOTIFICATION, Component.literal(title), Component.literal(text)
      );
   }

   public static boolean busy(Minecraft mc) {
      return mc.getOverlay() != null;
   }

   public static boolean mac() {
      return Util.getPlatform() == Util.OS.OSX;
   }

   public static Executor background() {
      return Util.backgroundExecutor();
   }

   public static BlockPos spawn(ClientLevel level) {
      return level.dimension() == Level.OVERWORLD ? level.getSharedSpawnPos() : null;
   }

   public static long dayTime(ClientLevel level) {
      return level.getDayTime();
   }

   public static boolean night(Level level) {
      return level.isNight();
   }

   static Quaternionf turn(Camera camera) {
      return camera.rotation().rotateY((float)Math.PI, new Quaternionf());
   }

   public static Vec3 eye(Minecraft mc, Matrix4f viewProjection) {
      Camera camera = mc.gameRenderer.getMainCamera();
      if (!camera.isInitialized()) {
         return null;
      }

      Matrix4f rotation = new Matrix4f().rotation(turn(camera).conjugate());
      viewProjection.set(mc.gameRenderer.getProjectionMatrix(mc.options.fov().get())).mul(rotation);
      return camera.getPosition();
   }

   public static Vec3 worldToClip(Minecraft mc, float partial, Matrix4f clip) {
      Camera camera = mc.gameRenderer.getMainCamera();
      if (!camera.isInitialized()) {
         return null;
      }

      PoseStack pose = new PoseStack();
      mc.gameRenderer.bobHurt(pose, partial);
      if (mc.options.bobView().get()) {
         mc.gameRenderer.bobView(pose, partial);
      }

      Matrix4f rotation = new Matrix4f().rotation(turn(camera).conjugate());
      clip.set(mc.gameRenderer.getProjectionMatrix(mc.gameRenderer.getFov(camera, partial, true))).mul(pose.last().pose()).mul(rotation);
      return camera.getPosition();
   }

   public static float bob(Minecraft mc, float partial) {
      if (!(mc.getCameraEntity() instanceof Player player)) {
         return 0.0F;
      }

      return Mth.lerp(partial, player.oBob, player.bob);
   }

   public static double[] view(Minecraft mc, float partial) {
      Camera camera = mc.gameRenderer.getMainCamera();
      if (!camera.isInitialized()) {
         return null;
      }

      Vec3 at = camera.getPosition();
      Quaternionf q = turn(camera);
      return new double[]{at.x, at.y, at.z, q.x, q.y, q.z, q.w, mc.gameRenderer.getFov(camera, partial, true)};
   }

   public static Optional<LevelSummary> selectedWorld(WorldSelectionList list) {
      return list.getSelectedOpt().map(e -> e.summary);
   }

   public static void leaveLevel(ClientLevel level) {
      level.disconnect();
   }

   public static void resizeGui(Minecraft mc) {
      mc.resizeDisplay();
   }

   public static void sample(Minecraft mc, int[][] points, Consumer<int[]> done) {
      try (com.mojang.blaze3d.platform.NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
         int[] out = new int[points.length];
         for (int i = 0; i < points.length; i++) {
            int x = Math.max(0, Math.min(image.getWidth() - 1, points[i][0]));
            int y = Math.max(0, Math.min(image.getHeight() - 1, points[i][1]));
            int c = image.getPixelRGBA(x, y);
            out[i] = (c & 0xFF) << 16 | c & 0xFF00 | c >> 16 & 0xFF;
         }

         done.accept(out);
      }
   }

   public static void unthrottled(Minecraft mc) {
      mc.options.enableVsync().set(false);
      mc.options.framerateLimit().set(net.minecraft.client.Options.UNLIMITED_FRAMERATE_CUTOFF);
   }

   public static void tourWindow(Minecraft mc, int width, int height) {
      mc.getWindow().setWindowed(width, height);
   }

   public static void screenshot(Minecraft mc, String file, Consumer<Component> done) {
      Screenshot.grab(mc.gameDirectory, file, mc.getMainRenderTarget(), done);
   }

   public static void createWorld(Minecraft mc, Screen back) {
      CreateWorldScreen.openFresh(mc, back);
   }

   public static LevelSettings creative(String name) {
      return new LevelSettings(name, GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
   }

   public static void openWorld(Minecraft mc, String levelId, Runnable onCancel) {
      mc.createWorldOpenFlows().loadLevel(mc.screen, levelId);
   }

   public static void disconnect(Minecraft mc, Screen next) {
      mc.clearLevel(next);
   }

   public static java.nio.file.Path levelFolder(Minecraft mc, String levelId) {
      return mc.getLevelSource().getBaseDir().resolve(levelId);
   }

   public static int dyeRgb(net.minecraft.world.item.DyeColor dye) {
      float[] c = dye.getTextureDiffuseColors();
      return (Math.round(c[0] * 255.0F) << 16) | (Math.round(c[1] * 255.0F) << 8) | Math.round(c[2] * 255.0F);
   }

   public static boolean hasItem(Minecraft mc, java.util.function.Predicate<net.minecraft.world.item.ItemStack> matches) {
      net.minecraft.world.entity.player.Inventory inventory = mc.player.getInventory();
      return inventory.items.stream().anyMatch(matches) || inventory.offhand.stream().anyMatch(matches);
   }

   public static boolean beneficial(net.minecraft.world.effect.MobEffectInstance effect) {
      return effect.getEffect().isBeneficial();
   }

   public static boolean hasData(net.minecraft.world.item.ItemStack stack) {
      return stack.hasTag();
   }

   public static boolean pauseMenu(net.minecraft.client.gui.screens.PauseScreen screen) {
      return screen.showPauseMenu;
   }

   public static boolean surfaceDone(net.minecraft.server.level.ServerLevel level, int cx, int cz) {
      String step = null;
      for (String name : Tickets.statusNames()) {
         if (name.endsWith("terrain") || name.endsWith("surface")) {
            step = name;
            break;
         }
      }

      if (step == null) {
         throw new IllegalStateException("no terrain step");
      }

      net.minecraft.world.level.chunk.ChunkStatus status = net.minecraft.world.level.chunk.ChunkStatus.byName(step);
      var future = level.getChunkSource().getChunkFuture(cx, cz, status, true);
      return future.isDone() && future.join().left().isPresent();
   }

   public static void createFreshLevel(Minecraft mc, String name, Long seed, Screen back) {
      mc.createWorldOpenFlows().createFreshLevel(
         name,
         creative(name),
         seed == null ? net.minecraft.world.level.levelgen.WorldOptions.defaultWithRandomSeed() : new net.minecraft.world.level.levelgen.WorldOptions(seed, true, false),
         net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions
      );
   }

   public static void connect(Minecraft mc, Screen back, String name, String address) {
      net.minecraft.client.gui.screens.ConnectScreen.startConnecting(
         back, mc, net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(address),
         new net.minecraft.client.multiplayer.ServerData(name, address, false), false
      );
   }

   public static net.minecraft.world.level.levelgen.structure.StructureStart fortressAt(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos) {
      return level.structureManager().getStructureWithPieceAt(pos, net.minecraft.world.level.levelgen.structure.BuiltinStructures.FORTRESS);
   }

   public static boolean isBiome(net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome, String id) {
      return biome.unwrapKey().map(k -> k.location().toString()).orElse("").equals(id);
   }

   public static boolean loadingScreen(Screen screen) {
      return screen instanceof net.minecraft.client.gui.screens.LevelLoadingScreen || screen instanceof net.minecraft.client.gui.screens.ProgressScreen || screen instanceof net.minecraft.client.gui.screens.GenericDirtMessageScreen;
   }

   public static boolean isRealm(net.minecraft.client.multiplayer.ServerData server) {
      return false;
   }

   public static void allowCommands(net.minecraft.client.gui.screens.worldselection.WorldCreationUiState ui) {
      ui.setAllowCheats(true);
   }
}
