package dev.chunkatlas.gui;

import dev.chunkatlas.port.AtlasButton;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.theme.Drawn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

final class TextButton extends AtlasButton {
   TextButton(Component message, int x, int y, int w, int h, Button.OnPress onPress) {
      super(x, y, w, h, message, onPress);
   }

   @Override
   protected void drawContents(Gfx g, int mouseX, int mouseY, float partial) {
      Drawn look = !this.active ? UiPieces.WIDGET_OFF : this.isHovered() && Glass.held ? UiPieces.WIDGET_PRESSED : this.isHoveredOrFocused() ? UiPieces.WIDGET_HOVER : UiPieces.WIDGET;
      look.draw(g, this.getX(), this.getY(), this.getWidth(), this.getHeight());
      var font = Minecraft.getInstance().font;
      String text = this.getMessage().getString();
      g.text(font, text, this.getX() + (this.getWidth() - font.width(text)) / 2, this.getY() + (this.getHeight() - 8) / 2, look.text, look.shadow);
   }
}
