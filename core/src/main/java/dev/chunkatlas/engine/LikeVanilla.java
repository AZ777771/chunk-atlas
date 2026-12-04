package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.List;

public final class LikeVanilla {
   private LikeVanilla() {
   }

   public static List<String> of(String name) {
      String path = name.substring(name.indexOf(':') + 1);
      String[] words = path.split("[_/]");
      List<String> out = new ArrayList<>();
      for (int i = words.length - 1; i >= 0 && out.isEmpty(); i--) {
         switch (words[i]) {
            case "leaves", "leaf" -> out.add("minecraft:oak_leaves");
            case "log", "logs", "stem", "trunk" -> out.add("minecraft:oak_log");
            case "wood", "hyphae" -> out.add("minecraft:oak_wood");
            case "planks", "plank" -> out.add("minecraft:oak_planks");
            case "bricks", "brick" -> out.add(path.contains("stone") ? "minecraft:stone_bricks" : "minecraft:bricks");
            case "cobblestone", "cobble" -> out.add("minecraft:cobblestone");
            case "stone", "rock" -> out.add("minecraft:stone");
            case "ore" -> out.add("minecraft:iron_ore");
            case "dirt", "soil" -> out.add("minecraft:dirt");
            case "sand" -> out.add("minecraft:sand");
            case "sandstone" -> out.add("minecraft:sandstone");
            case "gravel" -> out.add("minecraft:gravel");
            case "clay" -> out.add("minecraft:clay");
            case "mud" -> out.add("minecraft:mud");
            case "snow" -> out.add("minecraft:snow_block");
            case "ice" -> out.add("minecraft:ice");
            case "glass" -> out.add("minecraft:glass");
            case "wool" -> out.add("minecraft:white_wool");
            case "concrete" -> out.add("minecraft:white_concrete");
            case "terracotta" -> out.add("minecraft:terracotta");
            case "deepslate", "slate" -> out.add("minecraft:deepslate");
            case "netherrack" -> out.add("minecraft:netherrack");
            case "granite", "diorite", "andesite", "basalt", "blackstone", "tuff", "calcite" -> out.add("minecraft:" + words[i]);
            case "sapling" -> out.add("minecraft:oak_sapling");
            case "grass" -> {
               boolean plant = false;
               for (String w : words) {
                  plant |= w.equals("tall") || w.equals("short") || w.equals("plant") || w.equals("fern") || w.equals("blades");
               }

               if (plant) {
                  out.add("minecraft:short_grass");
                  out.add("minecraft:grass");
               } else {
                  out.add("minecraft:grass_block");
               }
            }
            default -> {
            }
         }
      }

      return out;
   }
}
