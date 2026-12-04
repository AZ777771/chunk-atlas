package dev.chunkatlas.port;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;

final class GameSprites {
   record Region(ResourceLocation file, int u, int v, int w, int h, int cutX, int cutY, int texW, int texH) {
   }

   private static final ResourceLocation WIDGETS = new ResourceLocation("textures/gui/widgets.png");
   private static final ResourceLocation SLIDER = new ResourceLocation("textures/gui/slider.png");
   private static final ResourceLocation CHECKBOX = new ResourceLocation("textures/gui/checkbox.png");
   private static final Map<String, Region> ALL = Map.ofEntries(
      Map.entry("minecraft:widget/button", new Region(WIDGETS, 0, 66, 200, 20, 20, 4, 256, 256)),
      Map.entry("minecraft:widget/button_highlighted", new Region(WIDGETS, 0, 86, 200, 20, 20, 4, 256, 256)),
      Map.entry("minecraft:widget/button_disabled", new Region(WIDGETS, 0, 46, 200, 20, 20, 4, 256, 256)),
      Map.entry("minecraft:hud/hotbar", new Region(WIDGETS, 0, 0, 182, 22, 0, 0, 256, 256)),
      Map.entry("minecraft:hud/hotbar_selection", new Region(WIDGETS, 0, 22, 24, 23, 0, 0, 256, 256)),
      Map.entry("minecraft:widget/slider", new Region(SLIDER, 0, 0, 200, 20, 20, 4, 256, 256)),
      Map.entry("minecraft:widget/slider_highlighted", new Region(SLIDER, 0, 20, 200, 20, 20, 4, 256, 256)),
      Map.entry("minecraft:widget/slider_handle", new Region(SLIDER, 0, 40, 200, 20, 4, 4, 256, 256)),
      Map.entry("minecraft:widget/slider_handle_highlighted", new Region(SLIDER, 0, 60, 200, 20, 4, 4, 256, 256)),
      Map.entry("minecraft:widget/checkbox", new Region(CHECKBOX, 0, 0, 20, 20, 0, 0, 64, 64)),
      Map.entry("minecraft:widget/checkbox_highlighted", new Region(CHECKBOX, 20, 0, 20, 20, 0, 0, 64, 64)),
      Map.entry("minecraft:widget/checkbox_selected", new Region(CHECKBOX, 0, 20, 20, 20, 0, 0, 64, 64)),
      Map.entry("minecraft:widget/checkbox_selected_highlighted", new Region(CHECKBOX, 20, 20, 20, 20, 0, 0, 64, 64))
   );

   private GameSprites() {
   }

   static Region region(String sprite) {
      return ALL.get(sprite);
   }
}
