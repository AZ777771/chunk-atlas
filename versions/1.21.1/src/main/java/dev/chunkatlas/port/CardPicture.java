package dev.chunkatlas.port;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL32;

public final class CardPicture implements AutoCloseable {
   private final RenderTarget target;
   private final int side;
   private static boolean noMemory;
   private boolean closed;

   private CardPicture(int side) {
      this.side = side;
      this.target = new TextureTarget(side, side, false, Minecraft.ON_OSX);
   }

   public static CardPicture create(int side) {
      while (GL11.glGetError() != GL11.GL_NO_ERROR) {
      }

      noMemory = false;
      boolean cut = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
      GlStateManager._disableScissorTest();
      int[] bound = bound();
      try {
         CardPicture p = new CardPicture(side);
         if (GL11.glGetError() == GL11.GL_OUT_OF_MEMORY) {
            noMemory = true;
            p.close();
            return null;
         }

         return p;
      } catch (RuntimeException e) {
         return null;
      } finally {
         bind(bound);
         if (cut) {
            GlStateManager._enableScissorTest();
         }
      }
   }

   public static boolean noMemory() {
      return noMemory;
   }

   private static int[] bound() {
      int[] v = new int[4];
      GL11.glGetIntegerv(GL11.GL_VIEWPORT, v);
      return new int[]{GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING), v[0], v[1], v[2], v[3]};
   }

   private static void bind(int[] was) {
      GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, was[0]);
      GlStateManager._viewport(was[1], was[2], was[3], was[4]);
   }

   public int side() {
      return this.side;
   }

   public void fill(float r, float g, float b, float a) {
      this.draw(() -> {
         RenderSystem.clearColor(r, g, b, a);
         RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
      });
   }

   void draw(Runnable what) {
      boolean cut = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
      GlStateManager._disableScissorTest();
      RenderSystem.disableBlend();
      RenderSystem.disableDepthTest();
      RenderSystem.disableCull();
      int[] bound = bound();
      this.target.bindWrite(true);
      try {
         what.run();
      } finally {
         bind(bound);
         RenderSystem.enableCull();
         RenderSystem.enableDepthTest();
         if (cut) {
            GlStateManager._enableScissorTest();
         }
      }
   }

   public Reading read() {
      int was = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
      GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, this.target.frameBufferId);
      int buffer = GL15.glGenBuffers();
      GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, buffer);
      GL15.glBufferData(GL21.GL_PIXEL_PACK_BUFFER, this.side * this.side * 4L, GL15.GL_STREAM_READ);
      GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
      GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
      GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, 0);
      GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, 0);
      GL11.glReadPixels(0, 0, this.side, this.side, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);
      GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
      GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, was);
      return new Reading(buffer, GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0), this.side * this.side);
   }

   public static final class Reading implements AutoCloseable {
      private final int buffer;
      private final long fence;
      private final int many;
      private boolean closed;

      private Reading(int buffer, long fence, int many) {
         this.buffer = buffer;
         this.fence = fence;
         this.many = many;
      }

      public int[] pixels() {
         int now = GL32.glClientWaitSync(this.fence, GL32.GL_SYNC_FLUSH_COMMANDS_BIT, 0L);
         if (now != GL32.GL_ALREADY_SIGNALED && now != GL32.GL_CONDITION_SATISFIED) {
            return null;
         }

         int[] out = new int[this.many];
         GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, this.buffer);
         GL15.glGetBufferSubData(GL21.GL_PIXEL_PACK_BUFFER, 0L, out);
         GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
         return out;
      }

      @Override
      public void close() {
         if (!this.closed) {
            this.closed = true;
            GL32.glDeleteSync(this.fence);
            GL15.glDeleteBuffers(this.buffer);
         }
      }
   }

   int id() {
      return this.target.getColorTextureId();
   }

   @Override
   public void close() {
      if (!this.closed) {
         this.closed = true;
         int[] bound = bound();
         this.target.destroyBuffers();
         bind(bound);
      }
   }
}
