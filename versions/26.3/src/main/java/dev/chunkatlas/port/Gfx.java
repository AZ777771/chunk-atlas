package dev.chunkatlas.port;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.chunkatlas.theme.Canvas;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

public final class Gfx implements Canvas {
   public static int SHADOW = 1;

   private static final Map<String, Identifier> IDS = new HashMap<>();
   private static final Map<String, SpriteId> BLOCK_SPRITES = new HashMap<>();
   private static Gfx last;
   final GuiGraphicsExtractor g;

   private Gfx(GuiGraphicsExtractor g) {
      this.g = g;
   }

   public static Gfx of(GuiGraphicsExtractor g) {
      Gfx have = last;
      if (have == null || have.g != g) {
         have = new Gfx(g);
         last = have;
      }

      return have;
   }

   static Identifier id(String id) {
      Identifier have = IDS.get(id);
      if (have == null) {
         have = Identifier.parse(id);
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

   @Override
   public void fill(int x0, int y0, int x1, int y1, int argb) {
      this.g.fill(x0, y0, x1, y1, argb);
   }

   public void gradient(int x0, int y0, int x1, int y1, int top, int bottom) {
      this.g.fillGradient(x0, y0, x1, y1, top, bottom);
   }

   @Override
   public void outline(int x, int y, int w, int h, int argb) {
      this.g.outline(x, y, w, h, argb);
   }

   public void text(Font font, String s, int x, int y, int argb) {
      this.g.text(font, s, x, y, argb, SHADOW != 0);
   }

   public void text(Font font, String s, int x, int y, int argb, boolean shadow) {
      this.g.text(font, s, x, y, argb, shadow);
   }

   public void text(Font font, Component s, int x, int y, int argb) {
      this.g.text(font, s, x, y, argb, SHADOW != 0);
   }

   public void text(Font font, Component s, int x, int y, int argb, boolean shadow) {
      this.g.text(font, s, x, y, argb, shadow);
   }

   public void text(Font font, FormattedCharSequence s, int x, int y, int argb) {
      this.g.text(font, s, x, y, argb, SHADOW != 0);
   }

   public void text(Font font, FormattedCharSequence s, int x, int y, int argb, boolean shadow) {
      this.g.text(font, s, x, y, argb, shadow);
   }

   public void centered(Font font, String s, int x, int y, int argb) {
      this.g.text(font, s, x - font.width(s) / 2, y, argb, SHADOW != 0);
   }

   public void centered(Font font, Component s, int x, int y, int argb) {
      this.g.text(font, s.getVisualOrderText(), x - font.width(s) / 2, y, argb, SHADOW != 0);
   }

   public void centered(Font font, FormattedCharSequence s, int x, int y, int argb) {
      this.g.text(font, s, x - font.width(s) / 2, y, argb, SHADOW != 0);
   }

   public void blit(Tex t, int x, int y, float u, float v, int w, int h, int texW, int texH) {
      this.g.blit(RenderPipelines.GUI_TEXTURED, t.id(), x, y, u, v, w, h, texW, texH);
   }

   public void blit(Tex t, int x, int y, float u, float v, int w, int h, int texW, int texH, int argb) {
      this.g.blit(RenderPipelines.GUI_TEXTURED, t.id(), x, y, u, v, w, h, texW, texH, argb);
   }

   public void blit(Tex t, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int texW, int texH) {
      this.g.blit(RenderPipelines.GUI_TEXTURED, t.id(), x, y, u, v, w, h, regionW, regionH, texW, texH);
   }

   public void blit(Tex t, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int texW, int texH, int argb) {
      this.g.blit(RenderPipelines.GUI_TEXTURED, t.id(), x, y, u, v, w, h, regionW, regionH, texW, texH, argb);
   }

   public void blit(String texture, int x, int y, float u, float v, int w, int h, int texW, int texH) {
      this.g.blit(RenderPipelines.GUI_TEXTURED, id(texture), x, y, u, v, w, h, texW, texH);
   }

   public void blit(String texture, int x, int y, float u, float v, int w, int h, int texW, int texH, int argb) {
      this.g.blit(RenderPipelines.GUI_TEXTURED, id(texture), x, y, u, v, w, h, texW, texH, argb);
   }

   public void blit(String texture, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int texW, int texH) {
      this.g.blit(RenderPipelines.GUI_TEXTURED, id(texture), x, y, u, v, w, h, regionW, regionH, texW, texH);
   }

   @Override
   public void picture(Picture t, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int texW, int texH, int argb) {
      this.blit((Tex)t, x, y, u, v, w, h, regionW, regionH, texW, texH, argb);
   }

   @Override
   public void blit(String texture, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int texW, int texH, int argb) {
      this.g.blit(RenderPipelines.GUI_TEXTURED, id(texture), x, y, u, v, w, h, regionW, regionH, texW, texH, argb);
   }

   public void quads(Tex t, float[] xyuv, int quads, int argb, boolean smooth) {
      this.quads(
         RenderPipelines.GUI_TEXTURED, TextureSetup.singleTexture(t.view(), RenderSystem.getSamplerCache().getRepeat(smooth ? FilterMode.LINEAR : FilterMode.NEAREST)),
         xyuv, quads, argb
      );
   }

   private static RenderPipeline.Builder light(String name, String fragment) {
      return RenderPipeline.builder()
         .withLocation(Identifier.fromNamespaceAndPath("chunkatlas", "pipeline/" + name))
         .withVertexShader(Identifier.fromNamespaceAndPath("chunkatlas", "core/chunkatlas_live"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("chunkatlas", "core/chunkatlas_" + fragment))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR);
   }

   private static final RenderPipeline LIVE = light("live", "live")
      .withBindGroupLayout(BindGroupLayouts.PROJECTION)
      .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
      .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2)
      .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
      .withPrimitiveTopology(PrimitiveTopology.QUADS)
      .build();
   private static final RenderPipeline LIT = light("lit", "live")
      .withShaderDefine("WHOLE")
      .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2)
      .withColorTargetState(ColorTargetState.DEFAULT)
      .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
      .withCull(false)
      .build();
   private static final RenderPipeline SUNLIGHT = light("sunlight", "sunlight")
      .withShaderDefine("WHOLE")
      .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2)
      .withColorTargetState(ColorTargetState.DEFAULT)
      .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
      .withCull(false)
      .build();
   private static final RenderPipeline SUNLIGHT_FINE = fine("sunlight_fine", "sunlight", BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2);
   private static final RenderPipeline TRACE = fine("trace", "trace", BindGroupLayout.builder()
      .withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)
      .withUniform("Sampler1", UniformType.COMBINED_IMAGE_SAMPLER)
      .withUniform("Sampler2", UniformType.COMBINED_IMAGE_SAMPLER)
      .withUniform("Sampler3", UniformType.COMBINED_IMAGE_SAMPLER)
      .build());

   private static RenderPipeline fine(String name, String fragment, BindGroupLayout pictures) {
      return light(name, fragment)
         .withShaderDefine("WHOLE")
         .withBindGroupLayout(pictures)
         .withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA16_FLOAT, ColorTargetState.WRITE_ALL))
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .withCull(false)
         .build();
   }

   private static boolean noLight;

   public static boolean lights() {
      if (!noLight) {
         String why = "";
         try {
            for (RenderPipeline p : new RenderPipeline[]{SUNLIGHT, LIT, LIVE}) {
               noLight |= RenderSystem.getCompiledPipelineNullable(p) == null;
            }
         } catch (RuntimeException e) {
            noLight = true;
            why = String.valueOf(e.getMessage()).lines().findFirst().orElse("");
         }

         if (noLight) {
            org.slf4j.LoggerFactory.getLogger("Chunk Atlas").warn("The shader for the light on the map can't be made here: the land shows without light ({})", why);
         }
      }

      return !noLight;
   }

   public static void sunlight(CardPicture to, Tex land, Tex heights, Tex numbers, int from) {
      whole(to, to.keeps() ? SUNLIGHT_FINE : SUNLIGHT, land, heights.view(), numbers, from / 16 + 128);
   }

   public static void lit(CardPicture to, Tex land, CardPicture sun, Tex numbers, int place) {
      whole(to, LIT, land, sun.view(), numbers, place & 255);
   }

   private static boolean noTrace;

   public static boolean traces() {
      if (!noTrace) {
         try {
            noTrace = RenderSystem.getCompiledPipelineNullable(TRACE) == null || RenderSystem.getCompiledPipelineNullable(SUNLIGHT_FINE) == null;
         } catch (RuntimeException e) {
            noTrace = true;
         }

         if (noTrace) {
            org.slf4j.LoggerFactory.getLogger("Chunk Atlas").warn("The shader for path traced light can't be made here");
         }
      }

      return !noTrace;
   }

   private static GpuBuffer traceCorners;

   public static void trace(CardPicture to, CardPicture work, CardPicture had, Tex land, Tex heights, Tex numbers, int[] box, int rows, int even, int how, int tall) {
      int size = 3 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize();
      if (traceCorners == null) {
         traceCorners = RenderSystem.getDevice().createBuffer(() -> "Chunk Atlas map light", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, size);
      }

      ByteBuffer b = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder());
      for (int k = 0; k < 3; k++) {
         b.putFloat(k == 1 ? 3.0F : -1.0F).putFloat(k == 2 ? 3.0F : -1.0F).putFloat(0.0F).putFloat(how).putFloat(tall);
         b.put((byte)(rows / 16 + 128)).put((byte)-1).put((byte)(even >> 8)).put((byte)even);
      }

      RenderSystem.getDevice().createCommandEncoder().writeToBuffer(traceCorners.slice(), b.flip());
      GpuSampler sharp = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
      GpuTextureView[] pictures = {land.view(), heights.view(), numbers.view(), had.view()};
      try (RenderPass pass = work.pass()) {
         pass.setPipeline(RenderSystem.getCompiledPipeline(TRACE));
         for (int i = 0; i < pictures.length; i++) {
            pass.setUniform("Sampler" + i, pictures[i], sharp);
         }

         pass.enableScissor(box[0], box[1], box[2], box[3]);
         pass.setVertexBuffer(0, traceCorners.slice());
         pass.draw(3, 1, 0, 0);
      }

      to.keep(work, box);
   }

   private static final GpuBuffer[] WHOLE = new GpuBuffer[256];

   private static GpuBuffer whole(int red) {
      if (WHOLE[red] == null) {
         ByteBuffer b = ByteBuffer.allocateDirect(3 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize()).order(ByteOrder.nativeOrder());
         for (int k = 0; k < 3; k++) {
            int u = k == 1 ? 2 : 0;
            int v = k == 2 ? 2 : 0;
            b.putFloat(u * 2 - 1).putFloat(v * 2 - 1).putFloat(0.0F).putFloat(u).putFloat(v);
            b.put((byte)red).put((byte)-1).put((byte)0).put((byte)-1);
         }

         WHOLE[red] = RenderSystem.getDevice().createBuffer(() -> "Chunk Atlas map light", GpuBuffer.USAGE_VERTEX, b.flip());
      }

      return WHOLE[red];
   }

   private static void whole(CardPicture to, RenderPipeline pipeline, Tex land, GpuTextureView second, Tex numbers, int red) {
      GpuSampler sharp = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
      GpuTextureView first = land.view();
      GpuTextureView third = numbers.view();
      GpuBuffer corners = whole(red);
      try (RenderPass pass = to.pass()) {
         pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
         pass.setUniform("Sampler0", first, sharp);
         pass.setUniform("Sampler1", second, sharp);
         pass.setUniform("Sampler2", third, sharp);
         if (to.keeps()) {
            pass.enableScissor(0, 0, to.side(), to.side());
         }

         pass.setVertexBuffer(0, corners.slice());
         pass.draw(3, 1, 0, 0);
      }
   }

   public void live(Tex land, CardPicture sun, Tex numbers, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int side, int place) {
      GpuSampler sharp = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
      this.quads(LIVE, new TextureSetup(land.view(), sun.view(), numbers.view(), sharp, sharp, sharp), corners(x, y, u, v, w, h, regionW, regionH, side), 1, 0xFF000000 | (place & 255) << 16 | place >> 8);
   }

   public static void sunlightParts(CardPicture to, Tex land, Tex heights, Tex numbers, float[] xyuv, int quads) {
      parts(to, SUNLIGHT, land, heights.view(), numbers, xyuv, quads, 128, 0);
   }

   public static void litParts(CardPicture to, Tex land, CardPicture sun, Tex numbers, float[] xyuv, int quads, int place) {
      parts(to, LIT, land, sun.view(), numbers, xyuv, quads, place, place >> 8);
   }

   public static void weatherParts(CardPicture to, Tex land, Tex sky, Tex numbers, float[] xyuv, int quads, int place) {
      parts(to, WEATHER_PARTS, land, sky.view(), numbers, xyuv, quads, place, 0);
   }

   public static void flashParts(CardPicture to, Tex land, CardPicture sun, Tex numbers, float[] xyuv, int quads, int place) {
      parts(to, WEATHER_PARTS, land, sun.view(), numbers, xyuv, quads, place, 1);
   }

   private static GpuBuffer partCorners;

   private static void parts(CardPicture to, RenderPipeline pipeline, Tex land, GpuTextureView second, Tex numbers, float[] xyuv, int quads, int place, int blue) {
      long size = quads * 6L * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize();
      if (partCorners == null || partCorners.size() < size) {
         if (partCorners != null) {
            partCorners.close();
         }

         partCorners = RenderSystem.getDevice().createBuffer(() -> "Chunk Atlas map parts", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, Math.max(4096L, size * 2L));
      }

      ByteBuffer b = ByteBuffer.allocateDirect((int)size).order(ByteOrder.nativeOrder());
      for (int q = 0; q < quads; q++) {
         for (int k = 0; k < 6; k++) {
            int i = (q * 4 + (k < 3 ? k : k == 3 ? 0 : k - 2)) * 4;
            b.putFloat(xyuv[i]).putFloat(xyuv[i + 1]).putFloat(0.0F).putFloat(xyuv[i + 2]).putFloat(xyuv[i + 3]);
            b.put((byte)place).put((byte)-1).put((byte)blue).put((byte)-1);
         }
      }

      RenderSystem.getDevice().createCommandEncoder().writeToBuffer(partCorners.slice(), b.flip());
      GpuSampler sharp = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
      GpuTextureView first = land.view();
      GpuTextureView third = numbers.view();
      try (RenderPass pass = to.pass()) {
         pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
         pass.setUniform("Sampler0", first, sharp);
         pass.setUniform("Sampler1", second, sharp);
         pass.setUniform("Sampler2", third, sharp);
         pass.setVertexBuffer(0, partCorners.slice());
         pass.draw(quads * 6, 1, 0, 0);
      }
   }

   public void quads(CardPicture t, float[] xyuv, int quads, int argb, boolean smooth) {
      this.quads(
         RenderPipelines.GUI_TEXTURED, TextureSetup.singleTexture(t.view(), RenderSystem.getSamplerCache().getRepeat(smooth ? FilterMode.LINEAR : FilterMode.NEAREST)),
         xyuv, quads, argb
      );
   }

   public void blit(CardPicture t, int x, int y, float u, float v, int w, int h, int regionW, int regionH) {
      TextureSetup setup = TextureSetup.singleTexture(t.view(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
      this.quads(RenderPipelines.GUI_TEXTURED, setup, corners(x, y, u, v, w, h, regionW, regionH, t.side()), 1, -1);
   }

   private static float[] corners(int x, int y, float u, float v, int w, int h, int regionW, int regionH, int side) {
      float u0 = u / side;
      float v0 = v / side;
      float u1 = (u + regionW) / side;
      float v1 = (v + regionH) / side;
      return new float[]{x, y, u0, v0, x, y + h, u0, v1, x + w, y + h, u1, v1, x + w, y, u1, v0};
   }

   private static final RenderPipeline WEATHER = light("weather", "weather")
      .withBindGroupLayout(BindGroupLayouts.PROJECTION)
      .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
      .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2)
      .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
      .withPrimitiveTopology(PrimitiveTopology.QUADS)
      .build();
   private static final RenderPipeline WEATHER_PARTS = light("weather_parts", "weather")
      .withShaderDefine("WHOLE")
      .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2)
      .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
      .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
      .withCull(false)
      .build();
   private static boolean noWeather;

   public static boolean weathers() {
      if (!noWeather) {
         try {
            noWeather = RenderSystem.getCompiledPipelineNullable(WEATHER) == null || RenderSystem.getCompiledPipelineNullable(WEATHER_PARTS) == null;
         } catch (RuntimeException e) {
            noWeather = true;
         }

         if (noWeather) {
            org.slf4j.LoggerFactory.getLogger("Chunk Atlas").warn("The shader for the weather on the map can't be made here: the map has none");
         }
      }

      return !noWeather;
   }

   public void weather(Tex land, Tex sky, Tex numbers, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int side, int place) {
      this.weather(land, sky.view(), numbers, corners(x, y, u, v, w, h, regionW, regionH, side), 1, 0xFF000000 | (place & 255) << 16);
   }

   public void flash(Tex land, CardPicture sun, Tex numbers, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int side) {
      this.weather(land, sun.view(), numbers, corners(x, y, u, v, w, h, regionW, regionH, side), 1, 0xFF000001);
   }

   private void weather(Tex first, GpuTextureView second, Tex numbers, float[] xyuv, int quads, int argb) {
      GpuSampler sharp = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
      this.quads(WEATHER, new TextureSetup(first.view(), second, numbers.view(), sharp, sharp, sharp), xyuv, quads, argb);
   }

   private static final RenderPipeline WATER = RenderPipeline.builder()
      .withLocation(Identifier.fromNamespaceAndPath("chunkatlas", "pipeline/water"))
      .withBindGroupLayout(BindGroupLayouts.PROJECTION)
      .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
      .withVertexShader(Identifier.fromNamespaceAndPath("chunkatlas", "core/chunkatlas_water"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("chunkatlas", "core/chunkatlas_water"))
      .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2)
      .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
      .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
      .withPrimitiveTopology(PrimitiveTopology.QUADS)
      .build();
   private static boolean noWater;

   public static boolean movesWater() {
      if (!noWater) {
         try {
            noWater = RenderSystem.getCompiledPipelineNullable(WATER) == null;
         } catch (RuntimeException e) {
            noWater = true;
         }

         if (noWater) {
            org.slf4j.LoggerFactory.getLogger("Chunk Atlas").warn("The shader for moving water can't be made here: water on the map stands still");
         }
      }

      return !noWater;
   }

   public void water(Tex picture, Tex mask, Tex patterns, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int side, int how) {
      GpuSampler sharp = RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST);
      this.quads(
         WATER, new TextureSetup(picture.view(), mask.view(), patterns.view(), sharp, sharp, sharp),
         corners(x, y, u, v, w, h, regionW, regionH, side), 1, 0xFF000000 | how
      );
   }

   private static final RenderPipeline EDGE = RenderPipeline.builder()
      .withLocation(Identifier.fromNamespaceAndPath("chunkatlas", "pipeline/edge"))
      .withBindGroupLayout(BindGroupLayouts.PROJECTION)
      .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
      .withVertexShader(Identifier.fromNamespaceAndPath("chunkatlas", "core/chunkatlas_edge"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("chunkatlas", "core/chunkatlas_edge"))
      .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2)
      .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
      .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
      .withPrimitiveTopology(PrimitiveTopology.QUADS)
      .build();
   private static boolean noEdge;

   public static boolean edges() {
      if (!noEdge) {
         String why = "";
         try {
            noEdge = RenderSystem.getCompiledPipelineNullable(EDGE) == null;
         } catch (RuntimeException e) {
            noEdge = true;
            why = String.valueOf(e.getMessage()).lines().findFirst().orElse("");
         }

         if (noEdge) {
            org.slf4j.LoggerFactory.getLogger("Chunk Atlas").warn("The shader for the edge of explored land can't be made here: it stays plain ({})", why);
         }
      }

      return !noEdge;
   }

   public void edge(Tex land, CardPicture sun, Tex field, float[] xyuv, int quads, int how) {
      GpuSampler sharp = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
      GpuTextureView first = (land == null ? field : land).view();
      GpuTextureView second = sun != null ? sun.view() : field.view();
      this.quads(EDGE, new TextureSetup(first, second, field.view(), sharp, sharp, sharp), xyuv, quads, 0xFF000000 | how);
   }

   private void quads(RenderPipeline pipeline, TextureSetup setup, float[] xyuv, int quads, int argb) {
      if (quads <= 0) {
         return;
      }

      float minX = Float.MAX_VALUE;
      float minY = Float.MAX_VALUE;
      float maxX = -Float.MAX_VALUE;
      float maxY = -Float.MAX_VALUE;
      for (int i = 0; i < quads * 16; i += 4) {
         minX = Math.min(minX, xyuv[i]);
         maxX = Math.max(maxX, xyuv[i]);
         minY = Math.min(minY, xyuv[i + 1]);
         maxY = Math.max(maxY, xyuv[i + 1]);
      }

      Matrix3x2f pose = new Matrix3x2f(this.g.pose());
      ScreenRectangle scissor = this.g.scissorStack.peek();
      int x0 = (int)Math.floor(minX);
      int y0 = (int)Math.floor(minY);
      ScreenRectangle bounds = new ScreenRectangle(x0, y0, (int)Math.ceil(maxX) - x0, (int)Math.ceil(maxY) - y0).transformMaxBounds(pose);
      if (scissor != null) {
         bounds = scissor.intersection(bounds);
         if (bounds == null) {
            return;
         }
      }

      this.g.guiRenderState.addGuiElement(new Quads(pipeline, setup, pose, java.util.Arrays.copyOf(xyuv, quads * 16), quads, argb, scissor, bounds));
   }

   private record Quads(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2f pose, float[] xyuv, int quads, int argb, ScreenRectangle scissorArea,
      ScreenRectangle bounds) implements GuiElementRenderState {
      @Override
      public void buildVertices(VertexConsumer out) {
         float[] v = this.xyuv;
         for (int i = 0; i < this.quads * 16; i += 4) {
            out.addVertexWith2DPose(this.pose, v[i], v[i + 1]).setUv(v[i + 2], v[i + 3]).setColor(this.argb);
         }
      }
   }

   public void sprite(String sprite, int x, int y, int w, int h) {
      this.g.blitSprite(RenderPipelines.GUI_TEXTURED, id(sprite), x, y, w, h);
   }

   @Override
   public void sprite(String sprite, int x, int y, int w, int h, int argb) {
      this.g.blitSprite(RenderPipelines.GUI_TEXTURED, id(sprite), x, y, w, h, argb);
   }

   @Override
   public void spritePart(String sprite, int x, int y, int u, int v, int w, int h, int texW, int texH, int argb) {
      this.g.blitSprite(RenderPipelines.GUI_TEXTURED, id(sprite), texW, texH, u, v, x, y, w, h, argb);
   }

   public void blockSprite(String name, int x, int y, int w, int h) {
      SpriteId sprite = BLOCK_SPRITES.computeIfAbsent(name, Sheets.BLOCKS_MAPPER::defaultNamespaceApply);
      this.g.blitSprite(RenderPipelines.GUI_TEXTURED, this.g.getSprite(sprite), x, y, w, h);
   }

   public void item(ItemStack stack, int x, int y) {
      this.g.item(stack, x, y);
   }

   public void face(Skin skin, int x, int y, int size) {
      PlayerFaceExtractor.extractRenderState(this.g, skin.skin, x, y, size);
   }

   public void face(Skin skin, int x, int y, int size, int argb) {
      PlayerFaceExtractor.extractRenderState(this.g, skin.skin, x, y, size, argb);
   }

   public void widget(Renderable widget, int mouseX, int mouseY, float partial) {
      widget.extractRenderState(this.g, mouseX, mouseY, partial);
   }

   public void scissor(int x0, int y0, int x1, int y1) {
      this.g.enableScissor(x0, y0, x1, y1);
   }

   public void unscissor() {
      this.g.disableScissor();
   }

   public void push() {
      this.g.pose().pushMatrix();
   }

   public void pop() {
      this.g.pose().popMatrix();
   }

   public void translate(float x, float y) {
      this.g.pose().translate(x, y);
   }

   public void scale(float x, float y) {
      this.g.pose().scale(x, y);
   }

   public void rotate(float radians) {
      this.g.pose().rotate(radians);
   }

   public void identity() {
      this.g.pose().identity();
   }

   public void layer() {
      this.g.nextStratum();
   }

   public void tooltip(Font font, Component line, int mouseX, int mouseY) {
      this.g.setTooltipForNextFrame(font, line, mouseX, mouseY);
   }

   public void tooltip(Font font, List<Component> lines, int mouseX, int mouseY) {
      this.g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
   }

   public void finish() {
   }
}
