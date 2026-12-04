package dev.chunkatlas.port;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.npc.AbstractVillager;

public final class MobLook {
   private static final Map<EntityType<?>, String> IDS = new IdentityHashMap<>();

   private MobLook() {
   }

   public static String id(Entity e) {
      EntityType<?> type = e.getType();
      String id = IDS.get(type);
      if (id == null) {
         id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
         IDS.put(type, id);
      }

      return id;
   }

   public static EntityType<?> type(String id) {
      ResourceLocation key = ResourceLocation.tryParse(id);
      return key == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(key).orElse(null);
   }

   public static boolean neutral(Entity e) {
      return e instanceof NeutralMob;
   }

   public static boolean villager(Entity e) {
      return e instanceof AbstractVillager;
   }

   public static boolean tamed(Entity e) {
      return e instanceof OwnableEntity o && o.getOwnerUUID() != null || e instanceof AbstractHorse h && h.isTamed();
   }

   public static boolean provoked(Entity e) {
      return switch (id(e)) {
         case "minecraft:llama", "minecraft:trader_llama", "minecraft:panda", "minecraft:dolphin" -> true;
         default -> false;
      };
   }
}
