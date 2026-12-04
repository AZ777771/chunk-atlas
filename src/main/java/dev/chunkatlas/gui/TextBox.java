package dev.chunkatlas.gui;

import dev.chunkatlas.port.AtlasBox;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.theme.Drawn;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

public final class TextBox extends AtlasBox {
   private boolean coloured;
   private final Font font;
   private Component ownHint;

   public TextBox(Font font, int x, int y, int w, int h, Component message) {
      super(font, x, y, w, h, message);
      this.font = font;
   }

   @Override
   protected boolean drawGround(Gfx g) {
      Drawn ground = this.isFocused() ? UiPieces.EDIT_BOX_FOCUS : UiPieces.EDIT_BOX;
      if (!this.coloured) {
         super.setTextColor(ground.text);
      }

      if (!ground.picture() && ground.fill == Glass.FIELD) {
         return false;
      }

      ground.draw(g, this.getX(), this.getY(), this.getWidth(), this.getHeight());
      if (this.ownHint != null && !this.isFocused() && this.getValue().isEmpty()) {
         g.scissor(this.getX(), this.getY(), this.getX() + this.getWidth() - 2, this.getY() + this.getHeight());
         g.text(this.font, this.ownHint, this.getX() + 4, this.getY() + (this.getHeight() - 8) / 2, Glass.NOTE, false);
         g.unscissor();
      }

      return true;
   }

   @Override
   protected boolean shadow() {
      return UiPieces.EDIT_BOX.shadow;
   }

   @Override
   public void setTextColor(int colour) {
      this.coloured = true;
      super.setTextColor(colour);
   }

   @Override
   public void setHint(Component hint) {
      this.ownHint = UiPieces.EDIT_BOX.shadow ? null : hint.copy().withStyle(s -> s.withColor(Glass.NOTE & 0xFFFFFF).withItalic(true));
      super.setHint(this.ownHint == null ? hint : Component.empty());
   }
}
