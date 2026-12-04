package dev.chunkatlas.port;

import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.LevelSummary;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class Game {
   private Game() {
   }

   public static Screen screen(Minecraft mc) {
      return mc.gui.screen();
   }

   public static void open(Minecraft mc, Screen screen) {
      mc.gui.setScreen(screen);
   }

   public static boolean debugOpen(Minecraft mc) {
      return mc.getDebugOverlay().showDebugScreen();
   }

   public static int bossBars(Minecraft mc) {
      return mc.gui.hud.bossOverlay.events.size();
   }

   public static void toast(Minecraft mc, String title, String text) {
      net.minecraft.client.gui.components.toasts.SystemToast.add(
         mc.gui.toastManager(), net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId.PERIODIC_NOTIFICATION, Component.literal(title), Component.literal(text)
      );
   }

   public static boolean busy(Minecraft mc) {
      return mc.gui.overlay() != null;
   }

   public static boolean mac() {
      return Util.getPlatform() == Util.OS.OSX;
   }

   public static Executor background() {
      return Util.backgroundExecutor();
   }

   public static BlockPos spawn(ClientLevel level) {
      LevelData.RespawnData spawn = level.getRespawnData();
      return spawn == null || spawn.dimension() != level.dimension() ? null : spawn.pos();
   }

   public static long dayTime(ClientLevel level) {
      return level.getOverworldClockTime();
   }

   public static boolean night(Level level) {
      return level.isDarkOutside();
   }

   public static Vec3 eye(Minecraft mc, Matrix4f viewProjection) {
      Camera camera = mc.gameRenderer.mainCamera();
      if (!camera.isInitialized()) {
         return null;
      }

      camera.getViewRotationProjectionMatrix(viewProjection);
      return camera.position();
   }

   public static Vec3 worldToClip(Minecraft mc, float partial, Matrix4f clip) {
      Camera camera = mc.gameRenderer.mainCamera();
      CameraRenderState state = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
      if (!camera.isInitialized() || state == null || state.pos == null) {
         return null;
      }

      PoseStack pose = new PoseStack();
      mc.gameRenderer.bobHurt(state, pose);
      if (mc.gameRenderer.gameRenderState().optionsRenderState.bobView) {
         mc.gameRenderer.bobView(state, pose);
      }

      clip.set(state.projectionMatrix).mul(pose.last().pose()).mul(state.viewRotationMatrix);
      return state.pos;
   }

   public static float bob(Minecraft mc, float partial) {
      CameraRenderState state = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
      return state == null ? 0.0F : state.entityRenderState.bob;
   }

   public static double[] view(Minecraft mc, float partial) {
      Camera camera = mc.gameRenderer.mainCamera();
      if (!camera.isInitialized()) {
         return null;
      }

      Vec3 at = camera.position();
      org.joml.Quaternionf q = camera.rotation();
      return new double[]{at.x, at.y, at.z, q.x, q.y, q.z, q.w, camera.getFov()};
   }

   public static Optional<LevelSummary> selectedWorld(WorldSelectionList list) {
      return list.getSelectedOpt().map(WorldSelectionList.WorldListEntry::getLevelSummary);
   }

   public static void leaveLevel(ClientLevel level) {
      level.disconnect(ClientLevel.DEFAULT_QUIT_MESSAGE);
   }

   public static void resizeGui(Minecraft mc) {
      mc.resizeGui();
   }

   public static void unthrottled(Minecraft mc) {
      mc.options.enableVsync().set(false);
      mc.options.framerateLimit().set(net.minecraft.client.Options.UNLIMITED_FRAMERATE_CUTOFF);
      mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
   }

   public static void tourWindow(Minecraft mc, int width, int height) {
      org.lwjgl.sdl.SDLVideo.SDL_RestoreWindow(mc.getWindow().handle());
      mc.getWindow().setWindowed(width, height);
   }

   public static void screenshot(Minecraft mc, String file, Consumer<Component> done) {
      Screenshot.grab(mc.gameDirectory, file, mc.gameRenderer.mainRenderTarget(), 1, done);
   }

   public static void sample(Minecraft mc, int[][] points, Consumer<int[]> done) {
      Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> {
         try (image) {
            int[] out = new int[points.length];
            for (int i = 0; i < points.length; i++) {
               int x = Math.max(0, Math.min(image.getWidth() - 1, points[i][0]));
               int y = Math.max(0, Math.min(image.getHeight() - 1, points[i][1]));
               out[i] = image.getPixel(x, y) & 0xFFFFFF;
            }

            done.accept(out);
         }
      });
   }

   public static void createWorld(Minecraft mc, Screen back) {
      CreateWorldScreen.openFresh(mc, () -> open(mc, back));
   }

   public static LevelSettings creative(String name) {
      return new LevelSettings(name, GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
   }

   public static void openWorld(Minecraft mc, String levelId, Runnable onCancel) {
      mc.createWorldOpenFlows().openWorld(levelId, onCancel);
   }

   public static void disconnect(Minecraft mc, Screen next) {
      mc.disconnect(next, false);
   }

   public static java.nio.file.Path levelFolder(Minecraft mc, String levelId) {
      return mc.getLevelSource().getLevelPath(levelId);
   }

   public static int dyeRgb(net.minecraft.world.item.DyeColor dye) {
      return dye.getTextureDiffuseColor();
   }

   public static boolean hasItem(Minecraft mc, java.util.function.Predicate<net.minecraft.world.item.ItemStack> matches) {
      return mc.player.getInventory().contains(matches);
   }

   public static boolean beneficial(net.minecraft.world.effect.MobEffectInstance effect) {
      return effect.getEffect().value().isBeneficial();
   }

   public static boolean hasData(net.minecraft.world.item.ItemStack stack) {
      return !stack.getComponentsPatch().isEmpty();
   }

   public static boolean pauseMenu(net.minecraft.client.gui.screens.PauseScreen screen) {
      return screen.showsPauseMenu();
   }

   public static boolean surfaceDone(net.minecraft.server.level.ServerLevel level, int cx, int cz) {
      net.minecraft.world.level.chunk.status.ChunkStatus status = null;
      for (var s : net.minecraft.world.level.chunk.status.ChunkStatus.getStatusList()) {
         String name = s.toString();
         if (name.endsWith("terrain") || name.endsWith("surface")) {
            status = s;
            break;
         }
      }

      if (status == null) {
         throw new IllegalStateException("no terrain step");
      }

      var future = level.getChunkSource().getChunkFuture(cx, cz, status, true);
      return future.isDone() && future.join().isSuccess();
   }

   public static void createFreshLevel(Minecraft mc, String name, Long seed, Screen back) {
      mc.createWorldOpenFlows().createFreshLevel(
         name,
         creative(name),
         seed == null ? net.minecraft.world.level.levelgen.WorldOptions.defaultWithRandomSeed() : new net.minecraft.world.level.levelgen.WorldOptions(seed, true, false),
         net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions,
         back
      );
   }

   public static void connect(Minecraft mc, Screen back, String name, String address) {
      net.minecraft.client.gui.screens.ConnectScreen.startConnecting(
         back, mc, net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(address),
         new net.minecraft.client.multiplayer.ServerData(name, address, net.minecraft.client.multiplayer.ServerData.Type.OTHER), false, null
      );
   }

   public static net.minecraft.world.level.levelgen.structure.StructureStart fortressAt(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos) {
      return level.structureManager().getStructureWithPieceAt(pos, h -> h.is(net.minecraft.world.level.levelgen.structure.BuiltinStructures.FORTRESS));
   }

   public static boolean isBiome(net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome, String id) {
      return biome.getRegisteredName().equals(id);
   }

   public static boolean loadingScreen(Screen screen) {
      return screen instanceof net.minecraft.client.gui.screens.LevelLoadingScreen || screen instanceof net.minecraft.client.gui.screens.ProgressScreen || screen instanceof net.minecraft.client.gui.screens.GenericMessageScreen;
   }

   public static boolean isRealm(net.minecraft.client.multiplayer.ServerData server) {
      return server.isRealm();
   }

   public static void allowCommands(net.minecraft.client.gui.screens.worldselection.WorldCreationUiState ui) {
      ui.setAllowCommands(true);
   }
}
