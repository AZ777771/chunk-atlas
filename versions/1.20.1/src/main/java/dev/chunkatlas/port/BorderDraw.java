package dev.chunkatlas.port;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.chunkatlas.engine.BorderWall;
import dev.chunkatlas.gui.WorldWall;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.border.BorderStatus;
import net.minecraft.world.phys.Vec3;

public final class BorderDraw {
   private static final ResourceLocation FORCEFIELD = new ResourceLocation("textures/misc/forcefield.png");

   private BorderDraw() {
   }

   public static void draw(Camera camera, boolean before) {
      Minecraft mc = Minecraft.getInstance();
      double view = mc.options.getEffectiveRenderDistance() * 16;
      Vec3 eye = camera.getPosition();
      BorderWall wall = WorldWall.from(eye.x, eye.z, view);
      if (wall == null || WorldWall.first(wall, eye.x, eye.z) != before) {
         return;
      }

      float alpha = (float)wall.fade(eye.x, eye.z, view);
      float[] p = wall.pieces(eye.x, eye.z, view);
      if (p.length == 0 || alpha <= 0.0F) {
         return;
      }

      RenderSystem.enableBlend();
      RenderSystem.enableDepthTest();
      RenderSystem.blendFuncSeparate(
         GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO
      );
      RenderSystem.setShaderTexture(0, FORCEFIELD);
      RenderSystem.depthMask(Minecraft.useShaderTransparency());
      int colour = BorderStatus.STATIONARY.getColor();
      RenderSystem.setShaderColor((colour >> 16 & 0xFF) / 255.0F, (colour >> 8 & 0xFF) / 255.0F, (colour & 0xFF) / 255.0F, alpha);
      RenderSystem.setShader(GameRenderer::getPositionTexShader);
      RenderSystem.polygonOffset(-3.0F, -3.0F);
      RenderSystem.enablePolygonOffset();
      RenderSystem.disableCull();
      float high = mc.gameRenderer.getDepthFar();
      float moved = (Util.getMillis() % 3000L) / 3000.0F;
      float top = moved + (float)-Mth.frac(eye.y * 0.5);
      float bottom = top + high;
      BufferBuilder b = Tesselator.getInstance().getBuilder();
      b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
      for (int i = 0; i < p.length; i += 6) {
         float u0 = moved + p[i + 2];
         float u1 = moved + p[i + 5];
         b.vertex(p[i], -high, p[i + 1]).uv(u0, bottom).endVertex();
         b.vertex(p[i + 3], -high, p[i + 4]).uv(u1, bottom).endVertex();
         b.vertex(p[i + 3], high, p[i + 4]).uv(u1, top).endVertex();
         b.vertex(p[i], high, p[i + 1]).uv(u0, top).endVertex();
      }

      BufferUploader.drawWithShader(b.end());
      RenderSystem.enableCull();
      RenderSystem.polygonOffset(0.0F, 0.0F);
      RenderSystem.disablePolygonOffset();
      RenderSystem.disableBlend();
      RenderSystem.defaultBlendFunc();
      RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
      RenderSystem.depthMask(!before || Minecraft.useShaderTransparency());
   }
}
