package dev.chunkatlas.port;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteOrder;
import java.util.Optional;
import org.joml.Vector4f;

public final class CardPicture implements AutoCloseable {
   private final GpuTexture texture;
   private final GpuTextureView view;
   private final int side;
   private static boolean noMemory;
   private boolean closed;

   private CardPicture(int side) {
      this.side = side;
      this.texture = RenderSystem.getDevice()
         .createTexture("Chunk Atlas map light", GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC, GpuFormat.RGBA8_UNORM, side, side, 1, 1);
      this.view = RenderSystem.getDevice().createTextureView(this.texture);
   }

   public static CardPicture create(int side) {
      noMemory = false;
      try {
         return new CardPicture(side);
      } catch (OutOfMemoryError e) {
         noMemory = true;
         return null;
      } catch (RuntimeException e) {
         return null;
      }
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

   public Reading read() {
      Reading r = new Reading(RenderSystem.getDevice().createBuffer(() -> "Chunk Atlas map light", GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_MAP_READ, this.side * this.side * 4L));
      RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(this.texture, r.buffer, 0L, () -> r.there = true, 0);
      return r;
   }

   public static final class Reading implements AutoCloseable {
      private final GpuBuffer buffer;
      private volatile boolean there;

      private Reading(GpuBuffer buffer) {
         this.buffer = buffer;
      }

      public int[] pixels() {
         if (!this.there) {
            return null;
         }

         int[] out = new int[(int)(this.buffer.size() / 4L)];
         try (GpuBufferSlice.MappedView view = this.buffer.map(true, false)) {
            view.data().order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(out);
         }

         return out;
      }

      @Override
      public void close() {
         if (!this.buffer.isClosed()) {
            this.buffer.close();
         }
      }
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
