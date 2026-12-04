package dev.chunkatlas.port;

import com.google.common.base.Suppliers;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.chunkatlas.gui.MobPicture;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;

public final class MobShape {
   private MobShape() {
   }

   public record Shape(String textures, Collection<MobPicture.Part> parts, List<MobPicture.Quad> drawn) {
   }

   @SuppressWarnings("unchecked")
   public static String texture(LivingEntity e) {
      if (renderer(e) instanceof LivingEntityRenderer<?, ?, ?> r) {
         LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?> own = (LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>)r;
         Identifier id = own.getTextureLocation(own.createRenderState(e, 1.0F));
         return id == null ? "" : id.toString();
      }

      return "";
   }

   public static Entity sample(EntityType<?> type, Level level) {
      return type.create(level, EntitySpawnReason.LOAD);
   }

   @SuppressWarnings("unchecked")
   private static EntityRenderer<LivingEntity, EntityRenderState> renderer(LivingEntity e) {
      return (EntityRenderer<LivingEntity, EntityRenderState>)Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e);
   }

   public static Shape read(LivingEntity e) {
      Drawing to = new Drawing();
      if (e instanceof EnderDragon) {
         skull(to);
      } else {
         EntityRenderer<LivingEntity, EntityRenderState> renderer = renderer(e);
         EntityRenderState state = renderer.createRenderState(e, 1.0F);
         if (state instanceof LivingEntityRenderState living && MobPicture.side(MobLook.id(e))) {
            living.isInWater = true;
         }

         renderer.submit(state, new PoseStack(), to, new CameraRenderState());
      }

      return new Shape(to.textures.toString(), to.parts, to.drawn);
   }

   private static void skull(Drawing to) {
      SkullModelBase head = SkullBlockRenderer.createModel(Minecraft.getInstance().getEntityModels(), SkullBlock.Types.DRAGON);
      SkullBlockRenderer.submitSkull(0.0F, new PoseStack(), to, 0, head, SkullBlockRenderer.getSkullRenderType(SkullBlock.Types.DRAGON, null), 0, null);
   }

   private static final class Drawing implements SubmitNodeCollector {
      private final Map<Identifier, Supplier<MobPicture.Image>> images = new HashMap<>();
      private final StringBuilder textures = new StringBuilder();
      private final List<MobPicture.Quad> drawn = new ArrayList<>();
      private Collection<MobPicture.Part> parts = List.of();

      private Recorder recorder(RenderType type) {
         RenderSetup.TextureBinding t = type.state.textures.get("Sampler0");
         boolean glow = false;
         for (ColorTargetState c : type.pipeline().getColorTargetStates()) {
            BlendFunction f = c == null ? null : c.blendFunction().orElse(null);
            glow |= BlendFunction.ADDITIVE.equals(f) || BlendFunction.LIGHTNING.equals(f);
         }

         int corners = type.primitiveTopology() == PrimitiveTopology.QUADS ? 4 : type.primitiveTopology() == PrimitiveTopology.TRIANGLES ? 3 : 0;
         if (corners == 0 || t == null || type.isOutline()) {
            return new Recorder(null, corners, glow, -16.0F, this.drawn);
         }

         this.textures.append(t.location()).append(' ');
         return new Recorder(image(t.location(), this.images), corners, glow, -16.0F, this.drawn);
      }

      @Override
      public OrderedSubmitNodeCollector order(int order) {
         return this;
      }

      @Override
      public <S> void submitModel(Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int tint, UvMapping sprite, int outline) {
         Recorder r = this.recorder(type);
         if (sprite == null && r.texture != null) {
            model.setupAnim(state);
            if (this.parts.isEmpty()) {
               this.parts = List.of(part(model.root(), new IdentityHashMap<>(), new ArrayList<>()));
            }

            model.renderToBuffer(pose, r, light, overlay, tint);
         }
      }

      @Override
      public void submitCustomGeometry(PoseStack pose, RenderType type, SubmitNodeCollector.CustomGeometryRenderer geometry) {
         geometry.render(pose.last(), this.recorder(type));
      }

      @Override
      public void submitShadow(PoseStack pose, float radius, List<EntityRenderState.ShadowPiece> pieces) {
      }

      @Override
      public void submitNameTag(PoseStack pose, Vec3 at, int offset, Component name, boolean seeThrough, int light, CameraRenderState camera) {
      }

      @Override
      public void submitText(
         PoseStack pose, float x, float y, FormattedCharSequence text, boolean shadow, Font.DisplayMode mode, int light, int colour, int background, int outline
      ) {
      }

      @Override
      public void submitTextBackground(PoseStack pose, float x0, float y0, float x1, float y1, int colour, Font.DisplayMode mode, int light) {
      }

      @Override
      public void submitFlame(PoseStack pose, EntityRenderState state, Quaternionf rotation) {
      }

      @Override
      public void submitLeash(PoseStack pose, EntityRenderState.LeashState leash) {
      }

      @Override
      public <S> void submitCrumblingOverlay(
         Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int tint, ModelFeatureRenderer.CrumblingOverlay crumbling
      ) {
      }

      @Override
      public void submitMovingBlock(PoseStack pose, MovingBlockRenderState block, int outline) {
      }

      @Override
      public void submitBlockModel(PoseStack pose, RenderType type, List<BlockStateModelPart> parts, int[] tints, int light, int overlay, int outline) {
      }

      @Override
      public void submitBreakingBlockModel(PoseStack pose, List<BlockStateModelPart> parts, int progress, boolean translucent) {
      }

      @Override
      public void submitShapeOutline(PoseStack pose, VoxelShape shape, RenderType type, int colour, float width, boolean afterTerrain) {
      }

      @Override
      public void submitItem(
         PoseStack pose, ItemDisplayContext context, int light, int overlay, int outline, int[] tints, ItemQuads quads, ItemStackRenderState.FoilType foil
      ) {
      }

      @Override
      public void submitQuadParticleGroup(QuadParticleRenderState particles) {
      }

      @Override
      public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean onTop) {
      }
   }

   private static MobPicture.Part part(ModelPart p, Map<ModelPart, MobPicture.Part> all, List<MobPicture.Part> order) {
      MobPicture.Part have = all.get(p);
      if (have != null) {
         return have;
      }

      PoseStack pose = new PoseStack();
      p.translateAndRotate(pose);
      org.joml.Matrix4f place = pose.last().pose();
      place.m30(place.m30() * 16.0F).m31(place.m31() * 16.0F).m32(place.m32() * 16.0F);
      MobPicture.Part made = new MobPicture.Part(place);
      all.put(p, made);
      order.add(made);
      made.shown = p.visible;
      if (!p.skipDraw) {
         PoseStack.Pose still = new PoseStack().last();
         for (ModelPart.Cube cube : p.cubes) {
            List<MobPicture.Quad> faces = new ArrayList<>();
            cube.compile(still, new Recorder(MobShape.NONE, 4, false, 16.0F, faces), 0, 0, -1);
            float[] box = new float[faces.size() * 20];
            for (int i = 0; i < faces.size(); i++) {
               System.arraycopy(faces.get(i).corners(), 0, box, i * 20, 20);
            }

            made.boxes.add(box);
         }
      }

      p.children.forEach((name, child) -> {
         MobPicture.Part c = part(child, all, order);
         c.names.add(name);
         if (c.top() && c != made) {
            made.add(c);
         }
      });
      return made;
   }

   private static final Supplier<MobPicture.Image> NONE = () -> null;

   private static Supplier<MobPicture.Image> image(Identifier id, Map<Identifier, Supplier<MobPicture.Image>> images) {
      return id == null ? null : images.computeIfAbsent(id, k -> Suppliers.memoize(() -> image(k)));
   }

   private static MobPicture.Image image(Identifier id) {
      Minecraft mc = Minecraft.getInstance();
      Optional<Resource> file = mc.getResourceManager().getResource(id);
      if (file.isPresent()) {
         try (InputStream in = file.get().open(); NativeImage image = NativeImage.read(in)) {
            return pixels(image);
         } catch (IOException x) {
            return null;
         }
      }

      return mc.getTextureManager().getTexture(id) instanceof DynamicTexture d && d.getPixels() != null ? pixels(d.getPixels()) : null;
   }

   private static MobPicture.Image pixels(NativeImage image) {
      return new MobPicture.Image(image.getWidth(), image.getHeight(), image.getPixels());
   }

   private static final class Recorder implements VertexConsumer {
      private final Supplier<MobPicture.Image> texture;
      private final int corners;
      private final boolean glow;
      private final float scale;
      private final List<MobPicture.Quad> out;
      private float[] now = new float[20];
      private int n;
      private int colour = -1;

      Recorder(Supplier<MobPicture.Image> texture, int corners, boolean glow, float scale, List<MobPicture.Quad> out) {
         this.texture = texture;
         this.corners = corners;
         this.glow = glow;
         this.scale = scale;
         this.out = out;
      }

      @Override
      public VertexConsumer addVertex(float x, float y, float z) {
         this.now[this.n * 5] = x * this.scale;
         this.now[this.n * 5 + 1] = y * this.scale;
         this.now[this.n * 5 + 2] = z * 16.0F;
         this.colour = -1;
         return this;
      }

      @Override
      public VertexConsumer setColor(int r, int g, int b, int a) {
         this.colour = a << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF;
         return this;
      }

      @Override
      public VertexConsumer setUv(float u, float v) {
         this.now[this.n * 5 + 3] = u;
         this.now[this.n * 5 + 4] = v;
         if (this.texture != null && ++this.n == this.corners) {
            if (this.corners == 3) {
               System.arraycopy(this.now, 10, this.now, 15, 5);
            }

            this.out.add(new MobPicture.Quad(this.texture, this.now, this.colour, this.glow));
            this.now = new float[20];
            this.n = 0;
         }

         return this;
      }

      @Override
      public VertexConsumer setColor(int argb) {
         this.colour = argb;
         return this;
      }

      @Override
      public VertexConsumer setUv3(float u, float v) {
         return this;
      }

      @Override
      public VertexConsumer setLineWidth(float width) {
         return this;
      }

      @Override
      public VertexConsumer setUv1(int u, int v) {
         return this;
      }

      @Override
      public VertexConsumer setUv2(int u, int v) {
         return this;
      }

      @Override
      public VertexConsumer setNormal(float x, float y, float z) {
         return this;
      }
   }
}
