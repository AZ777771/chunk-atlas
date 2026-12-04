package dev.chunkatlas.port;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.Supplier;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.chunkatlas.gui.MobPicture;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MobShapeTest {
   @BeforeAll
   static void game() {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static ResourceLocation id(String namespace, String path) {
      return new ResourceLocation(namespace, path);
   }

   private static int kept(RenderType type, StringBuilder textures) {
      List<MobPicture.Quad> drawn = new ArrayList<>();
      VertexConsumer v = MobShape.recorder(type, id("minecraft", "textures/entity/zombie/zombie.png"), textures, drawn, new HashMap<ResourceLocation, Supplier<MobPicture.Image>>());
      for (int i = 0; i < 4; i++) {
         v.vertex(0.0, 0.0, 0.0).color(255, 255, 255, 255).uv(0.0F, 0.0F).overlayCoords(0, 0).uv2(0, 0).normal(0.0F, 0.0F, 1.0F).endVertex();
      }

      return drawn.size();
   }

   @Test
   void theGamesGlintLayersAreNotPartOfTheMob() {
      RenderType[] glints = {
         RenderType.glint(), RenderType.glintTranslucent(), RenderType.armorEntityGlint(), RenderType.entityGlint(), RenderType.entityGlintDirect()
      };
      for (RenderType type : glints) {
         assertEquals(0, kept(type, new StringBuilder()), type.toString());
      }
   }

   @Test
   void aModsTexturesAreKeptWhateverTheyAreCalled() {
      for (String path : new String[]{"textures/entity/beast.png", "textures/entity/glintfish.png"}) {
         StringBuilder textures = new StringBuilder();
         assertEquals(1, kept(RenderType.entityCutoutNoCull(id("glintmod", path)), textures), path);
         assertEquals("glintmod:" + path + " ", textures.toString());
      }

      assertEquals(1, kept(RenderType.entityCutoutNoCull(id("minecraft", "textures/models/armor/iron_layer_1.png")), new StringBuilder()));
   }
}
