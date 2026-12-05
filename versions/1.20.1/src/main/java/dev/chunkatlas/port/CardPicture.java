package dev.chunkatlas.port;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

public final class CardPicture implements AutoCloseable {
   private final RenderTarget target;
   private final int side;
   private final int high;
   private static boolean noMemory;
   private boolean closed;

   private CardPicture(int side, int high) {
      this.side = side;
      this.high = high;
      this.target = new TextureTarget(side, side * Math.max(1, high), false, Minecraft.ON_OSX);
   }

   public static CardPicture create(int side) {
      return create(side, 0);
   }

   public static CardPicture fine(int side, int high) {
      return create(side, high);
   }

   private static CardPicture create(int side, int high) {
      while (GL11.glGetError() != GL11.GL_NO_ERROR) {
      }

      noMemory = false;
      boolean cut = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
      GlStateManager._disableScissorTest();
      int[] bound = bound();
      try {
         CardPicture p = new CardPicture(side, high);
         if (high > 0 && !p.refine()) {
            p.close();
            return null;
         }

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

   private boolean refine() {
      int was = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
      GlStateManager._bindTexture(this.id());
      GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F, this.side, this.side * this.high, 0, GL11.GL_RGBA, GL11.GL_FLOAT, (java.nio.ByteBuffer)null);
      GlStateManager._bindTexture(was);
      this.target.bindWrite(false);
      return GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) == GL30.GL_FRAMEBUFFER_COMPLETE;
   }

   public boolean keeps() {
      return this.high == 2;
   }

   void keep(CardPicture work, int[] box) {
      int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
      int was = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
      GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, work.target.frameBufferId);
      GlStateManager._bindTexture(this.id());
      GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, box[0], this.side + box[1], box[0], box[1], box[2], box[3]);
      GlStateManager._bindTexture(was);
      GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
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
      this.draw(new int[]{0, 0, this.side, this.side}, what);
   }

   void draw(int[] box, Runnable what) {
      boolean cut = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
      int[] had = new int[4];
      GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, had);
      boolean part = box[2] < this.target.width || box[3] < this.target.height;
      if (part) {
         GlStateManager._enableScissorTest();
         GlStateManager._scissorBox(box[0], box[1], box[2], box[3]);
      } else {
         GlStateManager._disableScissorTest();
      }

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
         if (part) {
            GlStateManager._scissorBox(had[0], had[1], had[2], had[3]);
            GlStateManager._disableScissorTest();
         }

         if (cut) {
            GlStateManager._enableScissorTest();
         }
      }
   }

   int repeating(boolean smooth) {
      if (this.repeats == null || this.repeats != smooth) {
         this.repeats = smooth;
         int was = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
         GlStateManager._bindTexture(this.id());
         GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
         GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);
         GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, smooth ? GL11.GL_LINEAR : GL11.GL_NEAREST);
         GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, smooth ? GL11.GL_LINEAR : GL11.GL_NEAREST);
         GlStateManager._bindTexture(was);
      }

      return this.id();
   }

   private Boolean repeats;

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
