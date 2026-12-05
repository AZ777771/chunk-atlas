package dev.chunkatlas.port;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.chunkatlas.engine.BorderWall;
import dev.chunkatlas.gui.WorldWall;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.WorldBorderRenderer;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.util.Util;
import net.minecraft.world.level.border.BorderStatus;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class BorderDraw {
   private static final RenderSystem.AutoStorageIndexBuffer INDICES = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
   private static GpuBuffer vertices;
   private static BorderWall made;
   private static int looks;
   private static float high;
   private static int pieces;
   private static float alpha;
   private static boolean first;

   private BorderDraw() {
   }

   public static void prepare(Vec3 eye, double view, float far) {
      alpha = 0.0F;
      BorderWall wall = WorldWall.from(eye.x, eye.z, view);
      if (wall == null) {
         return;
      }

      if (wall != made || wall.looks() != looks || far != high) {
         upload(wall.pieces(wall.atX(), wall.atZ(), view), far);
         made = wall;
         looks = wall.looks();
         high = far;
      }

      if (pieces > 0) {
         alpha = (float)wall.fade(eye.x, eye.z, view);
         first = WorldWall.first(wall, eye.x, eye.z);
         INDICES.requestIndexCount(6 * pieces);
      }
   }

   private static void upload(float[] p, float far) {
      pieces = p.length / 6;
      if (pieces == 0) {
         return;
      }

      int bytes = 4 * pieces * DefaultVertexFormat.POSITION_TEX.getVertexSize();
      try (ByteBufferBuilder room = ByteBufferBuilder.exactlySized(bytes)) {
         BufferBuilder b = new BufferBuilder(room, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX);
         for (int i = 0; i < p.length; i += 6) {
            b.addVertex(p[i], -far, p[i + 1]).setUv(p[i + 2], far);
            b.addVertex(p[i + 3], -far, p[i + 4]).setUv(p[i + 5], far);
            b.addVertex(p[i + 3], far, p[i + 4]).setUv(p[i + 5], 0.0F);
            b.addVertex(p[i], far, p[i + 1]).setUv(p[i + 2], 0.0F);
         }

         try (MeshData mesh = b.buildOrThrow()) {
            if (vertices == null || vertices.size() < bytes) {
               if (vertices != null) {
                  vertices.close();
               }

               vertices = RenderSystem.getDevice().createBuffer(() -> "Chunk Atlas border", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, bytes);
            }

            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(vertices.slice(0L, bytes), mesh.vertexBuffer());
         }
      }
   }

   public static void draw(RenderPass pass, Vec3 eye, boolean before) {
      if (alpha > 0.0F && first == before) {
         draw(pass, eye, RenderPipelines.WORLD_BORDER);
      }
   }

   public static void drawOit(RenderPass pass, Vec3 eye, OitStage stage) {
      if (alpha > 0.0F) {
         draw(pass, eye, RenderPipelines.OIT_WORLD_BORDER.getPipeline(stage));
      }
   }

   private static void draw(RenderPass pass, Vec3 eye, RenderPipeline pipeline) {
      int colour = BorderStatus.STATIONARY.getColor();
      float moved = (Util.getMillis() % 3000L) / 3000.0F;
      AbstractTexture picture = Minecraft.getInstance().getTextureManager().getTexture(WorldBorderRenderer.FORCEFIELD_LOCATION);
      var transforms = RenderSystem.getDynamicUniforms()
         .writeTransform(
            RenderSystem.getModelViewMatrixCopy(), new Vector4f((colour >> 16 & 0xFF) / 255.0F, (colour >> 8 & 0xFF) / 255.0F, (colour & 0xFF) / 255.0F, alpha),
            new Vector3f((float)(made.atX() - eye.x), (float)-eye.y, (float)(made.atZ() - eye.z)), new Matrix4f().translation(moved, moved, 0.0F)
         );
      pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
      RenderSystem.bindDefaultUniforms(pass);
      pass.setUniform("DynamicTransforms", transforms);
      pass.setIndexBuffer(INDICES.getBuffer(), INDICES.type());
      pass.setUniform("Sampler0", picture.getTextureView(), picture.getSampler());
      pass.setVertexBuffer(0, vertices.slice());
      pass.drawIndexed(6 * pieces, 1, 0, 0, 0);
   }
}
