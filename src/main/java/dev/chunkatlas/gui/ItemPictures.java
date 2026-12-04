package dev.chunkatlas.gui;

import dev.chunkatlas.engine.IdText;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Reg;
import dev.chunkatlas.port.Tex;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class ItemPictures {
   private static final Map<Item, ItemStack> STACKS = new java.util.HashMap<>();
   private static final Map<String, Boolean> HAS_TEXTURE = new java.util.HashMap<>();

   private ItemPictures() {
   }

   static void draw(Gfx g, Item item, int x, int y) {
      if (drawable(item)) {
         g.item(STACKS.computeIfAbsent(item, ItemStack::new), x, y);
         return;
      }

      String key = Reg.itemId(item);
      String namespace = IdText.namespace(key);
      String path = IdText.path(key);
      String texture = namespace + ":textures/item/" + path + ".png";
      if (!has(texture)) {
         texture = namespace + ":textures/block/" + path + "_side.png";
      }

      if (has(texture)) {
         g.blit(texture, x, y, 0.0F, 0.0F, 16, 16, 16, 16);
      }
   }

   static boolean drawable(Item item) {
      return Reg.itemReady(item);
   }

   private static boolean has(String texture) {
      return HAS_TEXTURE.computeIfAbsent(texture, Tex::exists);

   }
}
