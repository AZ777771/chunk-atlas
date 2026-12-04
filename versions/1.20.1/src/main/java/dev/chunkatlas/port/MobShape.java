package dev.chunkatlas.port;

import com.google.common.base.Suppliers;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.chunkatlas.gui.MobPicture;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.SkullModelBase;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SkullBlock;

public final class MobShape {
   private MobShape() {
   }

   public record Shape(String textures, Collection<MobPicture.Part> parts, List<MobPicture.Quad> drawn) {
   }

   public static String texture(LivingEntity e) {
      ResourceLocation id = renderer(e).getTextureLocation(e);
      return id == null ? "" : id.toString();
   }

   public static Entity sample(EntityType<?> type, Level level) {
      return type.create(level);
   }

   private static EntityRenderer<? super LivingEntity> renderer(LivingEntity e) {
      return Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e);
   }

   public static Shape read(LivingEntity e) {
      Map<ResourceLocation, Supplier<MobPicture.Image>> images = new HashMap<>();
      StringBuilder textures = new StringBuilder();
      List<MobPicture.Quad> drawn = new ArrayList<>();
      EntityRenderer<? super LivingEntity> renderer = renderer(e);
      ResourceLocation own = renderer.getTextureLocation(e);
      MultiBufferSource to = type -> recorder(type, own, textures, drawn, images);
      if (e instanceof EnderDragon) {
         return new Shape("", skull(to), drawn);
      }

      boolean wet = e.wasTouchingWater;
      e.wasTouchingWater |= MobPicture.side(MobLook.id(e));
      try {
         renderer.render(e, e.getYRot(), 1.0F, new PoseStack(), to, LightTexture.FULL_BRIGHT);
      } finally {
         e.wasTouchingWater = wet;
      }

      Collection<MobPicture.Part> parts = renderer instanceof RenderLayerParent<?, ?> p ? parts(p.getModel()) : List.of();
      if (!parts.isEmpty() && !MobPicture.headed(parts)) {
         try {
            Collection<MobPicture.Part> named = layer(new ModelLayerLocation(EntityType.getKey(e.getType()), "main"));
            parts = MobPicture.headed(named) ? named : parts;
         } catch (IllegalArgumentException x) {
         }
      }

      return new Shape(textures.toString(), parts, drawn);
   }

   static VertexConsumer recorder(
      RenderType type, ResourceLocation own, StringBuilder textures, List<MobPicture.Quad> drawn, Map<ResourceLocation, Supplier<MobPicture.Image>> images
   ) {
      ResourceLocation id = own;
      boolean glow = false;
      if (type instanceof RenderType.CompositeRenderType c) {
         id = c.state.textureState.cutoutTexture().orElse(null);
         glow = c.state.transparencyState == RenderStateShard.ADDITIVE_TRANSPARENCY || c.state.transparencyState == RenderStateShard.LIGHTNING_TRANSPARENCY;
      }

      int corners = type.mode() == VertexFormat.Mode.QUADS ? 4 : type.mode() == VertexFormat.Mode.TRIANGLES ? 3 : 0;
      if (glint(type)) {
         return new Recorder(null, corners, false, -16.0F, drawn);
      }

      textures.append(id).append(' ');
      return new Recorder(corners == 0 ? null : image(id, images), corners, glow, -16.0F, drawn);
   }

   static boolean glint(RenderType type) {
      return type instanceof RenderType.CompositeRenderType c && c.state.transparencyState == RenderStateShard.GLINT_TRANSPARENCY;
   }

   private static Collection<MobPicture.Part> skull(MultiBufferSource to) {
      SkullModelBase head = SkullBlockRenderer.createSkullRenderers(Minecraft.getInstance().getEntityModels()).get(SkullBlock.Types.DRAGON);
      SkullBlockRenderer.renderSkull(
         null, 0.0F, 0.0F, new PoseStack(), to, LightTexture.FULL_BRIGHT, head, SkullBlockRenderer.getRenderType(SkullBlock.Types.DRAGON, null)
      );
      return layer(ModelLayers.DRAGON_SKULL);
   }

   private static Collection<MobPicture.Part> layer(ModelLayerLocation layer) {
      return List.of(part(Minecraft.getInstance().getEntityModels().bakeLayer(layer), new IdentityHashMap<>(), new ArrayList<>()));
   }

   private static Collection<MobPicture.Part> parts(Object model) {
      Map<ModelPart, MobPicture.Part> all = new IdentityHashMap<>();
      List<MobPicture.Part> order = new ArrayList<>();
      if (model instanceof HierarchicalModel<?> h) {
         part(h.root(), all, order);
      }

      if (model instanceof HeadedModel h && h.getHead() != null) {
         part(h.getHead(), all, order).head = true;
      }

      if (model instanceof AgeableListModel<?> a) {
         for (ModelPart p : a.headParts()) {
            part(p, all, order).head = true;
         }
      }

      for (Class<?> c = model.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
         for (Field f : c.getDeclaredFields()) {
            if (f.getType() == ModelPart.class && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
               try {
                  f.setAccessible(true);
                  ModelPart p = (ModelPart)f.get(model);
                  if (p != null) {
                     MobPicture.Part made = part(p, all, order);
                     if (!c.getName().startsWith("net.minecraft.")) {
                        made.names.add(f.getName());
                     }
                  }
               } catch (ReflectiveOperationException | RuntimeException x) {
               }
            }
         }
      }

      order.removeIf(p -> !p.top());
      return order;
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
            cube.compile(still, new Recorder(MobShape.NONE, 4, false, 16.0F, faces), 0, 0, 1.0F, 1.0F, 1.0F, 1.0F);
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

   private static Supplier<MobPicture.Image> image(ResourceLocation id, Map<ResourceLocation, Supplier<MobPicture.Image>> images) {
      return id == null ? null : images.computeIfAbsent(id, k -> Suppliers.memoize(() -> image(k)));
   }

   private static MobPicture.Image image(ResourceLocation id) {
      Minecraft mc = Minecraft.getInstance();
      Optional<Resource> file = mc.getResourceManager().getResource(id);
      if (file.isPresent()) {
         try (InputStream in = file.get().open(); NativeImage image = NativeImage.read(in)) {
            return pixels(image);
         } catch (IOException x) {
            return null;
         }
      }

      return mc.getTextureManager().getTexture(id, null) instanceof DynamicTexture d && d.getPixels() != null ? pixels(d.getPixels()) : null;
   }

   private static MobPicture.Image pixels(NativeImage image) {
      int w = image.getWidth();
      int[] p = new int[w * image.getHeight()];
      for (int i = 0; i < p.length; i++) {
         int abgr = image.getPixelRGBA(i % w, i / w);
         p[i] = abgr & 0xFF00FF00 | (abgr & 0xFF) << 16 | abgr >> 16 & 0xFF;
      }

      return new MobPicture.Image(w, image.getHeight(), p);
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
      private int fixed = -1;

      Recorder(Supplier<MobPicture.Image> texture, int corners, boolean glow, float scale, List<MobPicture.Quad> out) {
         this.texture = texture;
         this.corners = corners;
         this.glow = glow;
         this.scale = scale;
         this.out = out;
      }

      @Override
      public VertexConsumer vertex(double x, double y, double z) {
         this.now[this.n * 5] = (float)x * this.scale;
         this.now[this.n * 5 + 1] = (float)y * this.scale;
         this.now[this.n * 5 + 2] = (float)z * 16.0F;
         this.colour = this.fixed;
         return this;
      }

      @Override
      public VertexConsumer color(int r, int g, int b, int a) {
         this.colour = a << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF;
         return this;
      }

      @Override
      public VertexConsumer uv(float u, float v) {
         this.now[this.n * 5 + 3] = u;
         this.now[this.n * 5 + 4] = v;
         return this;
      }

      @Override
      public VertexConsumer overlayCoords(int u, int v) {
         return this;
      }

      @Override
      public VertexConsumer uv2(int u, int v) {
         return this;
      }

      @Override
      public VertexConsumer normal(float x, float y, float z) {
         return this;
      }

      @Override
      public void endVertex() {
         if (this.texture == null || ++this.n < this.corners) {
            return;
         }

         if (this.corners == 3) {
            System.arraycopy(this.now, 10, this.now, 15, 5);
         }

         this.out.add(new MobPicture.Quad(this.texture, this.now, this.colour, this.glow));
         this.now = new float[20];
         this.n = 0;
      }

      @Override
      public void defaultColor(int r, int g, int b, int a) {
         this.fixed = a << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF;
      }

      @Override
      public void unsetDefaultColor() {
         this.fixed = -1;
      }
   }
}
