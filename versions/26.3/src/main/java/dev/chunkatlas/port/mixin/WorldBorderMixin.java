package dev.chunkatlas.port.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import dev.chunkatlas.port.BorderDraw;
import net.minecraft.client.renderer.WorldBorderRenderer;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.state.level.WorldBorderRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldBorderRenderer.class)
public abstract class WorldBorderMixin {
   @Inject(method = "prepare", at = @At("HEAD"))
   private void chunkatlas$prepareWall(WorldBorderRenderState state, Vec3 eye, double view, double far, CallbackInfo ci) {
      BorderDraw.prepare(eye, view, (float)far);
   }

   @Inject(method = "render", at = @At("HEAD"))
   private void chunkatlas$wallBefore(WorldBorderRenderState state, RenderPass pass, Vec3 eye, double view, CallbackInfo ci) {
      BorderDraw.draw(pass, eye, true);
   }

   @Inject(method = "render", at = @At("RETURN"))
   private void chunkatlas$wallAfter(WorldBorderRenderState state, RenderPass pass, Vec3 eye, double view, CallbackInfo ci) {
      BorderDraw.draw(pass, eye, false);
   }

   @Inject(method = "renderOit", at = @At("HEAD"))
   private void chunkatlas$wallOit(WorldBorderRenderState state, Vec3 eye, double view, OitStage stage, RenderPass pass, CallbackInfo ci) {
      BorderDraw.drawOit(pass, eye, stage);
   }
}
