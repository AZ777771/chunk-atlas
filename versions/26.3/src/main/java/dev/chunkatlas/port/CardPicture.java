package dev.chunkatlas.port;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.Optional;
import org.joml.Vector4f;

public final class CardPicture implements AutoCloseable {
   private final GpuTexture texture;
   private final GpuTextureView view;
   private final int side;
   private final int high;
   private static boolean noMemory;
   private boolean closed;

   private CardPicture(int side, int high) {
      this.side = side;
      this.high = high;
      this.texture = RenderSystem.getDevice()
         .createTexture("Chunk Atlas map light", GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC, high > 0 ? GpuFormat.RGBA16_FLOAT : GpuFormat.RGBA8_UNORM, side, side * Math.max(1, high), 1, 1);
      this.view = RenderSystem.getDevice().createTextureView(this.texture);
   }

   public static CardPicture create(int side) {
      return create(side, 0);
   }

   public static CardPicture fine(int side, int high) {
      return create(side, high);
   }

   private static CardPicture create(int side, int high) {
      noMemory = false;
      try {
         return new CardPicture(side, high);
      } catch (OutOfMemoryError e) {
         noMemory = true;
         return null;
      } catch (RuntimeException e) {
         return null;
      }
   }

   public boolean keeps() {
      return this.high == 2;
   }

   void keep(CardPicture work, int[] box) {
      RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(work.texture, this.texture, 0, box[0], this.side + box[1], box[0], box[1], box[2], box[3]);
   }

   public static boolean noMemory() {
      return noMemory;
   }

   public int side() {
      return this.side;
   }

   public void fill(float r, float g, float b, float a) {
      RenderSystem.getDevice().createCommandEncoder().clearColorTexture(this.texture, new Vector4f(r, g, b, a));
   }

   RenderPass pass() {
      return RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Chunk Atlas map light", this.view, Optional.empty());
   }

   GpuTextureView view() {
      return this.view;
   }

   @Override
   public void close() {
      if (!this.closed) {
         this.closed = true;
         this.view.close();
         this.texture.close();
      }
   }
}
