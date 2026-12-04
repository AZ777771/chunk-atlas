package dev.chunkatlas.port;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.chunk.LevelChunk;

public final class Events {
   private Events() {
   }

   public static void clientTick(Consumer<Minecraft> run) {
      ClientTickEvents.END_CLIENT_TICK.register(run::accept);
   }

   public static void clientStopping(Runnable run) {
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> run.run());
   }

   public static void joined(Consumer<Minecraft> run) {
      ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> run.accept(mc));
   }

   public static void left(Consumer<Minecraft> run) {
      ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> run.accept(mc));
   }

   public static void chunkLoaded(BiConsumer<ClientLevel, LevelChunk> run) {
      ClientChunkEvents.CHUNK_LOAD.register(run::accept);
   }

   public static void chunkUnloaded(BiConsumer<ClientLevel, LevelChunk> run) {
      ClientChunkEvents.CHUNK_UNLOAD.register(run::accept);
   }

   public static void screenOpened(BiConsumer<Minecraft, Screen> run) {
      ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> run.accept(mc, screen));
   }

   public static void screenTicked(Screen screen, Runnable run) {
      ScreenEvents.afterTick(screen).register(s -> run.run());
   }

   public static void serverStarted(Consumer<MinecraftServer> run) {
      ServerLifecycleEvents.SERVER_STARTED.register(run::accept);
   }

   public static void serverStopping(Consumer<MinecraftServer> run) {
      ServerLifecycleEvents.SERVER_STOPPING.register(run::accept);
   }

   public static void serverTick(Consumer<MinecraftServer> run) {
      ServerTickEvents.END_SERVER_TICK.register(run::accept);
   }
}
