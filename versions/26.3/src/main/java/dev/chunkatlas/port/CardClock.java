package dev.chunkatlas.port;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.GpuQueryPool;
import java.util.OptionalLong;

public final class CardClock {
   private GpuQueryPool pool;
   private boolean runs;
   private boolean waits;

   public boolean start() {
      if (this.waits) {
         return false;
      }

      if (this.pool == null) {
         this.pool = RenderSystem.getDevice().createTimestampQueryPool(2);
      }

      RenderSystem.getDevice().createCommandEncoder().writeTimestamp(this.pool, 0);
      this.runs = true;
      return true;
   }

   public void stop() {
      if (this.runs) {
         RenderSystem.getDevice().createCommandEncoder().writeTimestamp(this.pool, 1);
         this.runs = false;
         this.waits = true;
      }
   }

   public long took() {
      OptionalLong[] both = this.waits ? this.pool.getValues(0, 2) : null;
      if (both == null || both[0].isEmpty() || both[1].isEmpty()) {
         return 0L;
      }

      this.waits = false;
      return (long)((both[1].getAsLong() - both[0].getAsLong()) * (double)RenderSystem.getDevice().getDeviceInfo().timestampPeriod());
   }
}
