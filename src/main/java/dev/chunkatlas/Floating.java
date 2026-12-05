package dev.chunkatlas;

import java.util.Map;

final class Floating {
   private static final Map<String, Integer> COLOURS = Map.of(
      "minecraft:ash", 0x7D7672, "minecraft:white_ash", 0xD9CFC9, "minecraft:crimson_spore", 0xE2566B, "minecraft:warped_spore", 0x46C2AE
   );
   private static final int OTHER = 0xD8D8C8;

   private Floating() {
   }

   static int colour(String particle) {
      return COLOURS.getOrDefault(particle, OTHER);
   }

   static double much(double likely) {
      return likely <= 0.0 ? 0.0 : Math.max(0.12, Math.min(0.55, Math.sqrt(likely) * 1.6));
   }
}
