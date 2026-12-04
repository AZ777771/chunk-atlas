package dev.chunkatlas.port;

import java.util.Set;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.joml.Vector3f;

public final class Players {
   private Players() {
   }

   public static void teleport(ServerPlayer player, ServerLevel level, double x, double y, double z) {
      player.teleportTo(level, x, y, z, Set.of(), player.getYRot(), player.getXRot());
   }

   public static void teleportWithVehicle(ServerPlayer player, ServerLevel level, double x, double y, double z) {
      net.minecraft.world.entity.Entity v = player.getRootVehicle();
      v.teleportTo(level, x, y, z, Set.of(), v.getYRot(), v.getXRot());
   }

   public static void sound(ServerLevel level, ServerPlayer player, String id) {
      ResourceLocation key = id == null || id.isBlank() ? null : ResourceLocation.tryParse(id.strip());
      SoundEvent sound = key == null ? null : BuiltInRegistries.SOUND_EVENT.getOptional(key).orElse(null);
      if (sound != null) {
         level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 0.8F, 1.0F);
      }
   }

   public static boolean particles(ServerLevel level, ServerPlayer to, String id, double x, double y, double z, int count, double spread) {
      ResourceLocation key = id == null || id.isBlank() ? null : ResourceLocation.tryParse(id.strip());
      Object type = key == null ? null : BuiltInRegistries.PARTICLE_TYPE.getOptional(key).orElse(null);
      if (!(type instanceof ParticleOptions options)) {
         return false;
      }

      level.sendParticles(to, options, true, x, y, z, count, spread, spread, spread, 0.0);
      return true;
   }

   public static boolean isOp(ServerPlayer player) {
      return ((ServerLevel)player.level()).getServer().getPlayerList().isOp(player.getGameProfile());
   }

   public static boolean particles(ServerLevel level, ServerPlayer to, String id, int colour, double x, double y, double z, int count, double spread) {
      if (colour >= 0 && id != null && id.strip().equals("minecraft:dust")) {
         level.sendParticles(to, new DustParticleOptions(new Vector3f((colour >> 16 & 0xFF) / 255.0F, (colour >> 8 & 0xFF) / 255.0F, (colour & 0xFF) / 255.0F), 1.0F), true, x, y, z, count, spread, spread, spread, 0.0);
         return true;
      }

      return particles(level, to, id, x, y, z, count, spread);
   }
}
