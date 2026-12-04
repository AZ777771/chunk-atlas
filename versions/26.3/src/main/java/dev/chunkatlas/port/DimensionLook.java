package dev.chunkatlas.port;

import dev.chunkatlas.engine.LookColours;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.clock.ClockInstance;
import net.minecraft.world.clock.ClockManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.timeline.Timeline;
import org.joml.Vector3fc;

public final class DimensionLook {
   public static final int UNKNOWN_SEA = Integer.MIN_VALUE;
   private static final ClockInstance NOON = new ClockInstance() {
      @Override
      public long totalTicks() {
         return 6000L;
      }

      @Override
      public float partialTick() {
         return 0.0F;
      }

      @Override
      public float rate() {
         return 0.0F;
      }

      @Override
      public boolean isPaused() {
         return true;
      }
   };
   private static final ClockManager ALWAYS_NOON = clock -> NOON;

   private DimensionLook() {
   }

   public static int sea(ClientLevel level) {
      return level.getSeaLevel();
   }

   public static boolean ownSkybox(DimensionType type) {
      return type.skybox() != DimensionType.Skybox.NONE && type.skybox() != DimensionType.Skybox.OVERWORLD;
   }

   public static LookColours.Dimension dimension(DimensionType type, int sea) {
      EnvironmentAttributeMap own = type.attributes();
      Float fogEnd = value(type, own, EnvironmentAttributes.FOG_END_DISTANCE);
      return new LookColours.Dimension(colour(type, own, EnvironmentAttributes.FOG_COLOR), colour(type, own, EnvironmentAttributes.SKY_COLOR),
         colour(type, own, EnvironmentAttributes.WATER_FOG_COLOR), colour(type, own, EnvironmentAttributes.AMBIENT_LIGHT_COLOR),
         colour(type, own, EnvironmentAttributes.SKY_LIGHT_COLOR), fogEnd == null ? 0.0 : fogEnd, type.hasSkyLight(), ownSkybox(type), type.minY(), sea);
   }

   public static LookColours.Biome biome(DimensionType type, Biome biome) {
      EnvironmentAttributeMap own = biome.getAttributes();
      return new LookColours.Biome(colour(type, own, EnvironmentAttributes.FOG_COLOR), colour(type, own, EnvironmentAttributes.SKY_COLOR),
         colour(type, own, EnvironmentAttributes.WATER_FOG_COLOR));
   }

   private static int colour(DimensionType type, EnvironmentAttributeMap own, EnvironmentAttribute<Vector3fc> what) {
      Vector3fc c = value(type, own, what);
      return c == null ? LookColours.NONE : part(c.x()) << 16 | part(c.y()) << 8 | part(c.z());
   }

   private static int part(float c) {
      return Math.round(Math.max(0.0F, Math.min(1.0F, c)) * 255.0F);
   }

   private static <T> T value(DimensionType type, EnvironmentAttributeMap own, EnvironmentAttribute<T> what) {
      if (!own.contains(what)) {
         return null;
      }

      T value = type.attributes().applyModifier(what, what.defaultValue());
      value = own == type.attributes() ? value : own.applyModifier(what, value);
      for (Holder<Timeline> timeline : type.timelines().isBound() ? type.timelines() : HolderSet.<Timeline>empty()) {
         if (timeline.value().attributes().contains(what)) {
            value = timeline.value().createTrackSampler(what, ALWAYS_NOON).applyTimeBased(value, 0);
         }
      }

      return what.sanitizeValue(value);
   }
}
