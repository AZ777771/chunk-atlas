package dev.chunkatlas;

import dev.chunkatlas.engine.Look;
import dev.chunkatlas.engine.TopView;
import dev.chunkatlas.port.BlockLooks;
import dev.chunkatlas.port.Reg;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class BlockSides {
   private static final int GRASS = 0x91BD59;
   private static final int FOLIAGE = 0x77AB2F;
   private static final int WATER = 0x3F76E4;

   static final List<String> CHOICES = List.of(
      "oak_planks", "spruce_planks", "birch_planks", "jungle_planks", "acacia_planks", "dark_oak_planks", "mangrove_planks", "cherry_planks",
      "stone_bricks", "cobblestone", "bricks", "deepslate_tiles", "polished_andesite", "sandstone", "quartz_bricks", "polished_blackstone_bricks",
      "iron_block", "gold_block", "copper_block", "diamond_block", "emerald_block", "obsidian", "prismarine_bricks", "purpur_block"
   );

   private BlockSides() {
   }

   public static List<String> choices() {
      List<String> out = new ArrayList<>();
      for (String name : CHOICES) {
         if (cube("minecraft:" + name)) {
            out.add("minecraft:" + name);
         }
      }

      return out;
   }

   public static List<String> cubes() {
      List<String> out = new ArrayList<>();
      for (String id : Reg.blockIds()) {
         if (cube(id)) {
            out.add(id);
         }
      }

      return out;
   }

   public static List<String> matching(String text, List<String> cubes) {
      String want = text.strip().toLowerCase(java.util.Locale.ROOT);
      List<String> first = choices();
      java.util.Map<String, String> found = new java.util.TreeMap<>();
      List<String> out = new ArrayList<>();
      for (String id : cubes) {
         String name = Reg.blockName(id);
         if (name.toLowerCase(java.util.Locale.ROOT).contains(want) || id.toLowerCase(java.util.Locale.ROOT).contains(want)) {
            if (first.contains(id)) {
               out.add(id);
            } else {
               found.put(name + "\0" + id, id);
            }
         }
      }

      out.sort((a, b) -> Integer.compare(first.indexOf(a), first.indexOf(b)));
      out.addAll(found.values());
      return out;
   }

   static boolean cube(String id) {
      Block block = Reg.block(id);
      return block != null && Reg.blockId(block).equals(id) && block.defaultBlockState().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
   }

   public static BlockLooks.Picture of(String id) {
      try {
         Minecraft mc = Minecraft.getInstance();
         if (!cube(id)) {
            return null;
         }

         Block block = Reg.block(id);
         BlockState state = block.defaultBlockState();
         BlockLooks.Model model = BlockLooks.model(mc, state);
         TopView.Quad side = null;
         for (TopView.Quad q : model.quads()) {
            if (side == null && (flat(q.pos(), 0) || flat(q.pos(), 2))) {
               side = q;
            }
         }

         BlockLooks.Picture picture = side == null ? model.particle() == null ? null : BlockLooks.picture(mc, model.particle()) : BlockLooks.picture(mc, side.texture());
         return picture == null || side == null || side.tintIndex() < 0 ? picture : tinted(picture, tint(BlockLooks.tint(mc, state, side.tintIndex(), () -> null)));
      } catch (RuntimeException e) {
         return null;
      }
   }

   private static boolean flat(float[] pos, int axis) {
      return pos[axis] == pos[3 + axis] && pos[axis] == pos[6 + axis] && pos[axis] == pos[9 + axis];
   }

   private static int tint(BlockLooks.Tint tint) {
      if (tint == null) {
         return 0xFFFFFF;
      }

      return tint.kind() == Look.TINT_NONE ? tint.constant() & 0xFFFFFF : tint.kind() == Look.TINT_GRASS ? GRASS : tint.kind() == Look.TINT_WATER ? WATER : FOLIAGE;
   }

   private static BlockLooks.Picture tinted(BlockLooks.Picture picture, int by) {
      int[] out = new int[picture.argb().length];
      for (int i = 0; i < out.length; i++) {
         int c = picture.argb()[i];
         out[i] = c & 0xFF000000 | (c >> 16 & 0xFF) * (by >> 16 & 0xFF) / 0xFF << 16 | (c >> 8 & 0xFF) * (by >> 8 & 0xFF) / 0xFF << 8 | (c & 0xFF) * (by & 0xFF) / 0xFF;
      }

      return new BlockLooks.Picture(picture.width(), picture.height(), out);
   }
}
