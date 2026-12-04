package dev.chunkatlas.port;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

public abstract class AtlasButton extends Button {
   protected AtlasButton(int x, int y, int w, int h, Component message, Button.OnPress onPress) {
      super(x, y, w, h, message, onPress, DEFAULT_NARRATION);
   }

   @Override
   protected final void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
      this.drawContents(Gfx.of(g), mouseX, mouseY, partial);
   }

   protected abstract void drawContents(Gfx g, int mouseX, int mouseY, float partial);

   protected final void drawFrame(Gfx g) {
      g.g.setColor(1.0F, 1.0F, 1.0F, this.alpha);
      RenderSystem.enableBlend();
      RenderSystem.enableDepthTest();
      int v = 46 + (!this.active ? 0 : this.isHoveredOrFocused() ? 2 : 1) * 20;
      g.g.blitNineSliced(WIDGETS_LOCATION, this.getX(), this.getY(), this.getWidth(), this.getHeight(), 20, 4, 200, 20, 0, v);
      g.g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
   }
}
