package dev.chunkatlas.port;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

public abstract class AtlasBox extends EditBox {
   private boolean grounded;

   protected AtlasBox(Font font, int x, int y, int w, int h, Component message) {
      super(font, x, y, w, h, message);
   }

   @Override
   public final void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
      this.grounded = this.isVisible() && super.isBordered() && this.drawGround(Gfx.of(g));
      this.setTextShadow(this.shadow());
      super.extractWidgetRenderState(g, mouseX, mouseY, partial);
      this.grounded = false;
   }

   @Override
   public boolean isBordered() {
      if (this.grounded) {
         this.grounded = false;
         return false;
      }

      return super.isBordered();
   }

   protected abstract boolean drawGround(Gfx g);

   protected abstract boolean shadow();
}
