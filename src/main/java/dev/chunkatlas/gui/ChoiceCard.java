package dev.chunkatlas.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.chunkatlas.port.AtlasScreen;
import dev.chunkatlas.port.Game;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.Keys;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class ChoiceCard extends AtlasScreen {
   private static final int CARD_W = 280;
   private static final int BUTTON_W = 80;
   private final Minecraft mc = Minecraft.getInstance();
   private final Screen parent;
   private final String text;
   private final String no;
   private final String yes;
   private final Runnable onNo;
   private final Runnable onYes;
   private final List<Ui.Hit> hits = new ArrayList<>();
   private BiConsumer<Gfx, Float> under;

   public ChoiceCard(Screen parent, String title, String text, String no, Runnable onNo, String yes, Runnable onYes) {
      super(Component.literal(title));
      this.parent = parent;
      this.text = text;
      this.no = no;
      this.onNo = onNo;
      this.yes = yes;
      this.onYes = onYes;
   }

   public ChoiceCard under(BiConsumer<Gfx, Float> under) {
      this.under = under;
      return this;
   }

   public void accept() {
      Game.open(this.mc, this.parent);
      this.onYes.run();
   }

   @Override
   public void onClose() {
      Game.open(this.mc, this.parent);
      if (this.onNo != null) {
         this.onNo.run();
      }
   }

   @Override
   public boolean isPauseScreen() {
      return Ui.pausesWithMap();
   }

   @Override
   protected void drawBackground(Gfx g, int mouseX, int mouseY, float partial) {
      if (this.under == null) {
         super.drawBackground(g, mouseX, mouseY, partial);
      }
   }

   @Override
   protected void draw(Gfx g, int mouseX, int mouseY, float partial) {
      this.hits.clear();
      if (this.under != null) {
         this.under.accept(g, partial);
      }

      UiPieces.BACKDROP.draw(g, 0, 0, this.width, this.height);
      int cardW = Math.min(this.width - 20, CARD_W);
      List<FormattedCharSequence> lines = this.text == null ? List.of() : this.font.split(Component.literal(this.text), cardW - 32);
      List<FormattedCharSequence> title = this.font.split(Component.literal(this.title.getString()).withStyle(ChatFormatting.BOLD), cardW - 32);
      int h = 14 + title.size() * 11 + (lines.isEmpty() ? 0 : 11 + lines.size() * 11) + 14 + 20 + 14;
      int x = (this.width - cardW) / 2;
      int y = Math.max(10, (this.height - h) / 2);
      int cx = this.width / 2;
      Glass.card(g, x, y, cardW, h);
      y += 14;
      for (FormattedCharSequence line : title) {
         g.centered(this.font, line, cx, y, Ui.WHITE);
         y += 11;
      }

      if (!lines.isEmpty()) {
         y += 11;
         for (FormattedCharSequence line : lines) {
            g.centered(this.font, line, cx, y, Glass.LABEL);
            y += 11;
         }
      }

      y += 14;
      int yw = Math.max(BUTTON_W, this.font.width(this.yes) + 24);
      int nw = Math.max(BUTTON_W, this.font.width(this.no) + 24);
      int right = x + cardW - 16;
      Glass.button(g, this.font, this.hits, right - yw, y, yw, Glass.BUTTON_H, this.yes, ButtonKind.MAIN, mouseX, mouseY, this::accept);
      Glass.button(g, this.font, this.hits, right - yw - 8 - nw, y, nw, Glass.BUTTON_H, this.no, ButtonKind.NORMAL, mouseX, mouseY, this::onClose);
      super.draw(g, mouseX, mouseY, partial);
   }

   @Override
   protected boolean onClick(double mouseX, double mouseY, int mouseButton, boolean doubleClick) {
      if (MapScreen.tourDeaf) {
         return true;
      }

      if (mouseButton == InputConstants.MOUSE_BUTTON_LEFT) {
         for (int n = this.hits.size() - 1; n >= 0; n--) {
            if (this.hits.get(n).has(mouseX, mouseY)) {
               this.hits.get(n).action().run();
               return true;
            }
         }
      }

      return true;
   }

   @Override
   protected boolean onKey(int keyCode, int scanCode, int modifiers) {
      if (MapScreen.tourDeaf) {
         return true;
      }

      if (Keys.confirm(keyCode)) {
         this.accept();
         return true;
      }

      return super.onKey(keyCode, scanCode, modifiers);
   }
}
