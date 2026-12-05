package dev.chunkatlas.port.mixin;

import dev.chunkatlas.port.BorderDraw;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class WorldBorderMixin {
   @Inject(method = "renderWorldBorder(Lnet/minecraft/client/Camera;)V", at = @At("HEAD"))
   private void chunkatlas$wallBefore(Camera camera, CallbackInfo ci) {
      BorderDraw.draw(camera, true);
   }

   @Inject(method = "renderWorldBorder(Lnet/minecraft/client/Camera;)V", at = @At("RETURN"))
   private void chunkatlas$wallAfter(Camera camera, CallbackInfo ci) {
      BorderDraw.draw(camera, false);
   }
}
