package dev.chunkatlas.port;

import dev.chunkatlas.engine.LookColours;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.Vec3;

public final class DimensionLook {
   public static final int UNKNOWN_SEA = Integer.MIN_VALUE;
   private static final double THICK_FOG = 96.0;
   private static final int USUAL_FOG = 0xC0D8FF;

   private DimensionLook() {
   }

   public static int sea(ClientLevel level) {
      return UNKNOWN_SEA;
   }

   public static boolean ownSkybox(DimensionType type) {
      return DimensionSpecialEffects.forType(type).skyType() == DimensionSpecialEffects.SkyType.END;
   }

   public static LookColours.Dimension dimension(DimensionType type, int sea) {
      boolean thick = !type.hasSkyLight() && DimensionSpecialEffects.forType(type).isFoggyAt(0, 0);
      int fog = ownSkybox(type) ? fog(type, USUAL_FOG) : LookColours.NONE;
      return new LookColours.Dimension(fog, LookColours.NONE, LookColours.NONE, LookColours.NONE, LookColours.NONE, thick ? THICK_FOG : 0.0,
         type.hasSkyLight(), ownSkybox(type), type.minY(), sea, DimensionSpecialEffects.forType(type).getCloudHeight());
   }

   public static LookColours.Biome biome(DimensionType type, Biome biome) {
      return new LookColours.Biome(fog(type, biome.getFogColor()), biome.getSkyColor() & 0xFFFFFF, biome.getWaterFogColor() & 0xFFFFFF);
   }

   public static int snowSea(int sea) {
      return 63;
   }

   public static boolean cold(Biome biome, net.minecraft.core.BlockPos pos) {
      return biome.coldEnoughToSnow(pos);
   }

   public static Object[] floating(Biome biome) {
      return biome.getAmbientParticle().map(p -> new Object[]{
         net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(p.getOptions().getType()).toString(), (double)p.probability
      }).orElse(null);
   }

   private static int fog(DimensionType type, int c) {
      Vec3 fog = DimensionSpecialEffects.forType(type)
         .getBrightnessDependentFogColor(new Vec3((c >> 16 & 255) / 255.0, (c >> 8 & 255) / 255.0, (c & 255) / 255.0), 1.0F);
      return part(fog.x) << 16 | part(fog.y) << 8 | part(fog.z);
   }

   private static int part(double c) {
      return (int)Math.round(Math.max(0.0, Math.min(1.0, c)) * 255.0);
   }
}
