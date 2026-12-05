package dev.chunkatlas.port;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.chunkatlas.engine.GuiDepth;
import dev.chunkatlas.gui.DevTour;
import dev.chunkatlas.theme.Canvas;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

public final class Gfx implements Canvas {
   public static int SHADOW = 1;

   private static final float LAYER = GuiDepth.LAYER;
   private static final float TEXT = GuiDepth.TEXT;
   private static final Map<String, ResourceLocation> IDS = new HashMap<>();
   private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Chunk Atlas");
   private static Gfx last;
   private static boolean reported;
   final GuiGraphics g;
   private float z;
   private final List<Object[]> tooltips = new ArrayList<>();
   private final Matrix4f baseMatrix = new Matrix4f();
   private final Matrix3f baseNormal = new Matrix3f();
   private boolean based;

   private Gfx(GuiGraphics g) {
      this.g = g;
   }

   public static Gfx of(GuiGraphics g) {
      Gfx have = last;
      if (have == null || have.g != g) {
         have = new Gfx(g);
         last = have;
      }

      return have;
   }

   static ResourceLocation id(String id) {
      ResourceLocation have = IDS.get(id);
      if (have == null) {
         have = new ResourceLocation(id);
         IDS.put(id, have);
      }

      return have;
   }

   public int width() {
      return this.g.guiWidth();
   }

   public int height() {
      return this.g.guiHeight();
   }

   void base() {
      PoseStack.Pose pose = this.g.pose().last();
      pose.normal().identity();
      this.baseMatrix.set(pose.pose());
      this.baseNormal.set(pose.normal());
      this.based = true;
   }

   void unbase() {
      this.based = false;
   }

   private void lift(float dz, String what) {
      PoseStack pose = this.g.pose();
      pose.pushPose();
      pose.translate(0.0F, 0.0F, dz);
      if (pose.last().pose().m32() >= GuiDepth.TOAST) {
         reach(pose.last().pose().m32(), what);
      }
   }

   private void reachBy(float extra, String what) {
      org.joml.Matrix4f m = this.g.pose().last().pose();
      float depth = m.m32() + extra * m.m22();
      if (depth >= GuiDepth.TOAST) {
         reach(depth, what);
      }
   }

   private static void reach(float depth, String what) {
      if (!reported && DevTour.active()) {
         reported = true;
         LOG.error("depth: reached {} at {}", depth, what);
      }
   }

   private void drop() {
      this.g.pose().popPose();
   }

   @Override
   public void fill(int x0, int y0, int x1, int y1, int argb) {
      if (this.z == 0.0F) {
         this.g.fill(x0, y0, x1, y1, argb);
      } else {
         this.lift(this.z, "fill");
         this.g.fill(x0, y0, x1, y1, argb);
         this.drop();
      }
   }

   public void gradient(int x0, int y0, int x1, int y1, int top, int bottom) {
      this.lift(this.z, "gradient");
      this.g.fillGradient(x0, y0, x1, y1, top, bottom);
      this.drop();
   }

   @Override
   public void outline(int x, int y, int w, int h, int argb) {
      this.lift(this.z, "outline");
      this.g.renderOutline(x, y, w, h, argb);
      this.drop();
   }

   private static boolean seen(int argb) {
      return (argb & 0xFC000000) != 0;
   }

   public void text(Font font, String s, int x, int y, int argb) {
      this.text(font, s, x, y, argb, SHADOW != 0);
   }

   public void text(Font font, String s, int x, int y, int argb, boolean shadow) {
      if (seen(argb)) {
         this.lift(this.z + TEXT, "text");
         this.g.drawString(font, s, x, y, argb, shadow);
         this.drop();
      }
   }

   public void text(Font font, Component s, int x, int y, int argb) {
      this.text(font, s, x, y, argb, SHADOW != 0);
   }

   public void text(Font font, Component s, int x, int y, int argb, boolean shadow) {
      if (seen(argb)) {
         this.lift(this.z + TEXT, "text");
         this.g.drawString(font, s, x, y, argb, shadow);
         this.drop();
      }
   }

   public void text(Font font, FormattedCharSequence s, int x, int y, int argb) {
      this.text(font, s, x, y, argb, SHADOW != 0);
   }

   public void text(Font font, FormattedCharSequence s, int x, int y, int argb, boolean shadow) {
      if (seen(argb)) {
         this.lift(this.z + TEXT, "text");
         this.g.drawString(font, s, x, y, argb, shadow);
         this.drop();
      }
   }

   public void centered(Font font, String s, int x, int y, int argb) {
      this.text(font, s, x - font.width(s) / 2, y, argb, SHADOW != 0);
   }

   public void centered(Font font, Component s, int x, int y, int argb) {
      this.text(font, s.getVisualOrderText(), x - font.width(s) / 2, y, argb, SHADOW != 0);
   }

   public void centered(Font font, FormattedCharSequence s, int x, int y, int argb) {
      this.text(font, s, x - font.width(s) / 2, y, argb, SHADOW != 0);
   }

   private void tinted(int argb, Runnable draw) {
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      if (argb != -1) {
         this.g.setColor((argb >> 16 & 0xFF) / 255.0F, (argb >> 8 & 0xFF) / 255.0F, (argb & 0xFF) / 255.0F, (argb >>> 24) / 255.0F);
      }

      this.lift(this.z, "picture");
      draw.run();
      this.drop();
      if (argb != -1) {
         this.g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
      }

      RenderSystem.disableBlend();
   }

   public void quads(Tex t, float[] xyuv, int quads, int argb, boolean smooth) {
      if (quads <= 0) {
         return;
      }

      this.g.flush();
      t.smooth(smooth);
      RenderSystem.setShaderTexture(0, t.id());
      this.quads(net.minecraft.client.renderer.GameRenderer::getPositionTexColorShader, xyuv, quads, argb);
   }

   private static ShaderInstance sunlight;
   private static ShaderInstance live;
   private static boolean noLight;

   public static boolean lights() {
      if (live == null && !noLight) {
         try {
            sunlight = shader("chunkatlas_sunlight");
            live = shader("chunkatlas_live");
         } catch (IOException | RuntimeException e) {
            noLight = true;
            LOG.warn("The shader for the light on the map can't be made here: the land shows without light ({})", String.valueOf(e.getMessage()).lines().findFirst().orElse(""));
         }
      }

      return live != null;
   }

   private static ShaderInstance shader(String name) throws IOException {
      return new ShaderInstance(at -> Minecraft.getInstance().getResourceManager().getResource(id("chunkatlas:" + at.getPath())), name, DefaultVertexFormat.POSITION_TEX_COLOR);
   }

   public static void sunlight(CardPicture to, Tex land, Tex heights, Tex numbers, int from) {
      RenderSystem.setShaderTexture(1, heights.id());
      whole(to, sunlight, land, numbers, from / 16 + 128);
   }

   public static void lit(CardPicture to, Tex land, CardPicture sun, Tex numbers, int place) {
      RenderSystem.setShaderTexture(1, sun.id());
      whole(to, live, land, numbers, place & 255);
   }

   private static void whole(CardPicture to, ShaderInstance shader, Tex land, Tex numbers, int red) {
      whole(to, new int[]{0, 0, to.side(), to.side()}, shader, land, numbers, 0.0F, 0.0F, red, 0, 255);
   }

   private static void whole(CardPicture to, int[] box, ShaderInstance shader, Tex land, Tex numbers, float first, float second, int red, int blue, int alpha) {
      RenderSystem.setShaderTexture(0, land.id());
      RenderSystem.setShaderTexture(2, numbers.id());
      to.draw(box, () -> {
         RenderSystem.setShader(() -> shader);
         com.mojang.blaze3d.vertex.BufferBuilder b = com.mojang.blaze3d.vertex.Tesselator.getInstance().getBuilder();
         b.begin(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
         for (int k = 0; k < 4; k++) {
            int u = k == 0 || k == 3 ? 0 : 1;
            int v = k < 2 ? 0 : 1;
            b.vertex(u * 2 - 1, v * 2 - 1, 0.0).uv(first, second).color(red, 255, blue, alpha).endVertex();
         }

         com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(b.end());
      });
   }

   private static ShaderInstance trace;
   private static boolean noTrace;

   public static boolean traces() {
      if (trace == null && !noTrace) {
         try {
            trace = shader("chunkatlas_trace");
         } catch (IOException | RuntimeException e) {
            noTrace = true;
            LOG.warn("The shader for path traced light can't be made here ({})", String.valueOf(e.getMessage()).lines().findFirst().orElse(""));
         }
      }

      return trace != null;
   }

   public static void trace(CardPicture to, CardPicture work, CardPicture had, Tex land, Tex heights, Tex numbers, int[] box, int rows, int even, int how, int tall) {
      RenderSystem.setShaderTexture(1, heights.id());
      RenderSystem.setShaderTexture(3, had.id());
      whole(work, box, trace, land, numbers, how, tall, rows / 16 + 128, even >> 8 & 255, even & 255);
      to.keep(work, box);
   }

   public void live(Tex land, CardPicture sun, Tex numbers, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int side, int place) {
      this.g.flush();
      RenderSystem.setShaderTexture(0, land.id());
      RenderSystem.setShaderTexture(1, sun.id());
      RenderSystem.setShaderTexture(2, numbers.id());
      this.quads(() -> live, corners(x, y, u, v, w, h, regionW, regionH, side), 1, 0xFF000000 | (place & 255) << 16 | place >> 8);
   }

   public static void sunlightParts(CardPicture to, Tex land, Tex heights, Tex numbers, float[] xyuv, int quads) {
      RenderSystem.setShaderTexture(1, heights.id());
      parts(to, sunlight, land, numbers, xyuv, quads, 128, 0, false);
   }

   public static void litParts(CardPicture to, Tex land, CardPicture sun, Tex numbers, float[] xyuv, int quads, int place) {
      RenderSystem.setShaderTexture(1, sun.id());
      parts(to, live, land, numbers, xyuv, quads, place, place >> 8, false);
   }

   public static void weatherParts(CardPicture to, Tex land, Tex sky, Tex numbers, float[] xyuv, int quads, int place) {
      RenderSystem.setShaderTexture(1, sky.id());
      parts(to, weather, land, numbers, xyuv, quads, place, 0, true);
   }

   public static void flashParts(CardPicture to, Tex land, CardPicture sun, Tex numbers, float[] xyuv, int quads, int place) {
      RenderSystem.setShaderTexture(1, sun.id());
      parts(to, weather, land, numbers, xyuv, quads, place, 1, true);
   }

   private static void parts(CardPicture to, ShaderInstance shader, Tex land, Tex numbers, float[] xyuv, int quads, int place, int blue, boolean over) {
      RenderSystem.setShaderTexture(0, land.id());
      RenderSystem.setShaderTexture(2, numbers.id());
      to.draw(() -> {
         if (over) {
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
         }

         RenderSystem.setShader(() -> shader);
         RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
         com.mojang.blaze3d.vertex.BufferBuilder b = com.mojang.blaze3d.vertex.Tesselator.getInstance().getBuilder();
         b.begin(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
         for (int i = 0; i < quads * 16; i += 4) {
            b.vertex(xyuv[i], xyuv[i + 1], 0.0).uv(xyuv[i + 2], xyuv[i + 3]).color(place & 255, 255, blue, 255).endVertex();
         }

         com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(b.end());
         if (over) {
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
         }
      });
   }

   public void quads(CardPicture t, float[] xyuv, int quads, int argb, boolean smooth) {
      if (quads > 0) {
         this.g.flush();
         RenderSystem.setShaderTexture(0, t.repeating(smooth));
         this.quads(net.minecraft.client.renderer.GameRenderer::getPositionTexColorShader, xyuv, quads, argb);
      }
   }

   public void blit(CardPicture t, int x, int y, float u, float v, int w, int h, int regionW, int regionH) {
      this.g.flush();
      RenderSystem.setShaderTexture(0, t.id());
      this.quads(net.minecraft.client.renderer.GameRenderer::getPositionTexColorShader, corners(x, y, u, v, w, h, regionW, regionH, t.side()), 1, -1);
   }

   private static float[] corners(int x, int y, float u, float v, int w, int h, int regionW, int regionH, int side) {
      float u0 = u / side;
      float v0 = v / side;
      float u1 = (u + regionW) / side;
      float v1 = (v + regionH) / side;
      return new float[]{x, y, u0, v0, x, y + h, u0, v1, x + w, y + h, u1, v1, x + w, y, u1, v0};
   }

   private static ShaderInstance weather;
   private static boolean noWeather;

   public static boolean weathers() {
      if (weather == null && !noWeather) {
         try {
            weather = shader("chunkatlas_weather");
         } catch (IOException | RuntimeException e) {
            noWeather = true;
            LOG.warn("The shader for the weather on the map can't be made here: the map has none ({})", String.valueOf(e.getMessage()).lines().findFirst().orElse(""));
         }
      }

      return weather != null;
   }

   public void weather(Tex land, Tex sky, Tex numbers, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int side, int place) {
      this.g.flush();
      RenderSystem.setShaderTexture(1, sky.id());
      this.weather(land, numbers, corners(x, y, u, v, w, h, regionW, regionH, side), 1, 0xFF000000 | (place & 255) << 16);
   }

   public void flash(Tex land, CardPicture sun, Tex numbers, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int side) {
      this.g.flush();
      RenderSystem.setShaderTexture(1, sun.id());
      this.weather(land, numbers, corners(x, y, u, v, w, h, regionW, regionH, side), 1, 0xFF000001);
   }

   private void weather(Tex first, Tex numbers, float[] xyuv, int quads, int argb) {
      RenderSystem.setShaderTexture(0, first.id());
      RenderSystem.setShaderTexture(2, numbers.id());
      RenderSystem.enableBlend();
      RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
      this.shapes(() -> weather, xyuv, quads, argb);
      RenderSystem.defaultBlendFunc();
      RenderSystem.disableBlend();
   }

   private static ShaderInstance water;
   private static boolean noWater;

   public static boolean movesWater() {
      if (water == null && !noWater) {
         try {
            water = shader("chunkatlas_water");
         } catch (IOException | RuntimeException e) {
            noWater = true;
            LOG.warn("The shader for moving water can't be made here: water on the map stands still");
         }
      }

      return water != null;
   }

   public void water(Tex picture, Tex mask, Tex patterns, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int side, int how) {
      this.g.flush();
      RenderSystem.setShaderTexture(0, picture.id());
      RenderSystem.setShaderTexture(1, mask.id());
      RenderSystem.setShaderTexture(2, patterns.id());
      this.quads(() -> water, corners(x, y, u, v, w, h, regionW, regionH, side), 1, 0xFF000000 | how);
   }

   private static ShaderInstance edge;
   private static boolean noEdge;

   public static boolean edges() {
      if (edge == null && !noEdge) {
         try {
            edge = shader("chunkatlas_edge");
         } catch (IOException | RuntimeException e) {
            noEdge = true;
            LOG.warn("The shader for the edge of explored land can't be made here: it stays plain ({})", String.valueOf(e.getMessage()).lines().findFirst().orElse(""));
         }
      }

      return edge != null;
   }

   public void edge(Tex land, CardPicture sun, Tex field, float[] xyuv, int quads, int how) {
      this.g.flush();
      RenderSystem.setShaderTexture(0, (land == null ? field : land).id());
      if (sun != null) {
         RenderSystem.setShaderTexture(1, sun.id());
      } else {
         RenderSystem.setShaderTexture(1, field.id());
      }

      RenderSystem.setShaderTexture(2, field.id());
      this.quads(() -> edge, xyuv, quads, 0xFF000000 | how);
   }

   private void quads(java.util.function.Supplier<ShaderInstance> shader, float[] xyuv, int quads, int argb) {
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      this.shapes(shader, xyuv, quads, argb);
      RenderSystem.disableBlend();
   }

   private void shapes(java.util.function.Supplier<ShaderInstance> shader, float[] xyuv, int quads, int argb) {
      RenderSystem.setShader(shader);
      org.joml.Matrix4f pose = this.g.pose().last().pose();
      if (pose.m32() + this.z * pose.m22() >= GuiDepth.TOAST) {
         reach(pose.m32() + this.z * pose.m22(), "quads");
      }

      com.mojang.blaze3d.vertex.BufferBuilder b = com.mojang.blaze3d.vertex.Tesselator.getInstance()
         .getBuilder();
      b.begin(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX_COLOR);
      for (int i = 0; i < quads * 16; i += 4) {
         b.vertex(pose, xyuv[i], xyuv[i + 1], this.z).uv(xyuv[i + 2], xyuv[i + 3]).color(argb).endVertex();
      }

      com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(b.end());
   }

   private void blitId(ResourceLocation id, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int texW, int texH, int argb) {
      this.tinted(argb, () -> this.g.blit(id, x, y, w, h, u, v, regionW, regionH, texW, texH));
   }

   public void blit(Tex t, int x, int y, float u, float v, int w, int h, int texW, int texH) {
      this.blitId(t.id(), x, y, u, v, w, h, w, h, texW, texH, -1);
   }

   public void blit(Tex t, int x, int y, float u, float v, int w, int h, int texW, int texH, int argb) {
      this.blitId(t.id(), x, y, u, v, w, h, w, h, texW, texH, argb);
   }

   public void blit(Tex t, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int texW, int texH) {
      this.blitId(t.id(), x, y, u, v, w, h, regionW, regionH, texW, texH, -1);
   }

   public void blit(Tex t, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int texW, int texH, int argb) {
      this.blitId(t.id(), x, y, u, v, w, h, regionW, regionH, texW, texH, argb);
   }

   public void blit(String texture, int x, int y, float u, float v, int w, int h, int texW, int texH) {
      this.blitId(id(texture), x, y, u, v, w, h, w, h, texW, texH, -1);
   }

   public void blit(String texture, int x, int y, float u, float v, int w, int h, int texW, int texH, int argb) {
      this.blitId(id(texture), x, y, u, v, w, h, w, h, texW, texH, argb);
   }

   public void blit(String texture, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int texW, int texH) {
      this.blitId(id(texture), x, y, u, v, w, h, regionW, regionH, texW, texH, -1);
   }

   @Override
   public void picture(Picture t, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int texW, int texH, int argb) {
      this.blit((Tex)t, x, y, u, v, w, h, regionW, regionH, texW, texH, argb);
   }

   @Override
   public void blit(String texture, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int texW, int texH, int argb) {
      this.blitId(id(texture), x, y, u, v, w, h, regionW, regionH, texW, texH, argb);
   }

   private static final Map<ResourceLocation, PackSprite> PACK_SPRITES = new HashMap<>();
   private static Object packSpritesOf;

   private static PackSprite packSprite(ResourceLocation file) {
      Object now = BlockLooks.models(Minecraft.getInstance());
      if (now != packSpritesOf) {
         PACK_SPRITES.clear();
         packSpritesOf = now;
      }

      return PACK_SPRITES.computeIfAbsent(file, PackSprite::read);
   }

   public void sprite(String sprite, int x, int y, int w, int h) {
      this.sprite(sprite, x, y, w, h, -1);
   }

   @Override
   public void sprite(String sprite, int x, int y, int w, int h, int argb) {
      ResourceLocation id = id(sprite);
      GameSprites.Region r = GameSprites.region(sprite);
      if (r != null) {
         if (r.cutX() == 0) {
            this.tinted(argb, () -> this.g.blit(r.file(), x, y, w, h, r.u(), r.v(), r.w(), r.h(), r.texW(), r.texH()));
         } else {
            this.tinted(argb, () -> this.g.blitNineSliced(r.file(), x, y, w, h, r.cutX(), r.cutY(), r.w(), r.h(), r.u(), r.v()));
         }

         return;
      }

      ResourceLocation file = new ResourceLocation(id.getNamespace(), "textures/gui/sprites/" + id.getPath() + ".png");
      PackSprite s = packSprite(file);
      this.tinted(argb, () -> s.draw(this.g, file, x, y, w, h));
   }

   @Override
   public void spritePart(String sprite, int x, int y, int u, int v, int w, int h, int texW, int texH, int argb) {
      GameSprites.Region r = GameSprites.region(sprite);
      if (r != null) {
         this.tinted(argb, () -> this.g.blit(r.file(), x, y, w, h, r.u() + u, r.v() + v, w, h, r.texW(), r.texH()));
      } else {
         ResourceLocation id = id(sprite);
         this.blitId(new ResourceLocation(id.getNamespace(), "textures/gui/sprites/" + id.getPath() + ".png"), x, y, u, v, w, h, w, h, texW, texH, argb);
      }
   }

   public void blockSprite(String name, int x, int y, int w, int h) {
      TextureAtlasSprite s = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(new ResourceLocation("block/" + name));
      this.tinted(-1, () -> this.g.blit(x, y, 0, w, h, s));
   }

   public void item(ItemStack stack, int x, int y) {
      this.lift(this.z, "item");
      this.reachBy(GuiDepth.ITEM, "item");
      this.g.renderItem(stack, x, y);
      this.drop();
   }

   public void face(Skin skin, int x, int y, int size) {
      this.tinted(-1, () -> PlayerFaceRenderer.draw(this.g, skin.skin, x, y, size));
   }

   public void face(Skin skin, int x, int y, int size, int argb) {
      this.tinted(argb, () -> PlayerFaceRenderer.draw(this.g, skin.skin, x, y, size));
   }

   public void widget(Renderable widget, int mouseX, int mouseY, float partial) {
      this.lift(this.z, "widget");
      float was = this.z;
      this.z = 0.0F;
      widget.render(this.g, mouseX, mouseY, partial);
      this.z = was;
      this.drop();
   }

   public void scissor(int x0, int y0, int x1, int y1) {
      this.g.enableScissor(x0, y0, x1, y1);
   }

   public void unscissor() {
      this.g.disableScissor();
   }

   public void push() {
      this.g.pose().pushPose();
   }

   public void pop() {
      this.g.pose().popPose();
   }

   public void translate(float x, float y) {
      this.g.pose().translate(x, y, 0.0F);
   }

   public void scale(float x, float y) {
      this.g.pose().scale(x, y, 1.0F);
   }

   public void rotate(float radians) {
      this.g.pose().mulPose(Axis.ZP.rotation(radians));
   }

   public void identity() {
      PoseStack.Pose pose = this.g.pose().last();
      if (this.based) {
         pose.pose().set(this.baseMatrix);
         pose.normal().set(this.baseNormal);
      } else {
         this.g.pose().setIdentity();
      }
   }

   public void layer() {
      this.g.flush();
      this.z += LAYER;
   }

   float z() {
      return this.z;
   }

   public void tooltip(Font font, Component line, int mouseX, int mouseY) {
      this.tooltips.add(new Object[]{font, List.of(line), mouseX, mouseY});
   }

   public void tooltip(Font font, List<Component> lines, int mouseX, int mouseY) {
      this.tooltips.add(new Object[]{font, List.copyOf(lines), mouseX, mouseY});
   }

   @SuppressWarnings("unchecked")
   public void finish() {
      if (!this.tooltips.isEmpty()) {
         this.g.flush();
         this.lift(this.z + LAYER, "tooltip");
         this.reachBy(GuiDepth.TOOLTIP, "tooltip");
         for (Object[] t : this.tooltips) {
            this.g.renderComponentTooltip((Font)t[0], (List<Component>)t[1], (Integer)t[2], (Integer)t[3]);
         }

         this.drop();
         this.tooltips.clear();
      }

      this.z = 0.0F;
   }
}
