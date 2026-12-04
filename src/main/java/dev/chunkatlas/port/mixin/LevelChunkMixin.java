package dev.chunkatlas.port.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.chunkatlas.LiveChunks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
   @ModifyReturnValue(method = "setBlockState", at = @At("RETURN"))
   private BlockState chunkatlas$blockChanged(BlockState before) {
      if (before != null) {
         LiveChunks.blockChanged((LevelChunk)(Object)this);
      }

      return before;
   }
}
