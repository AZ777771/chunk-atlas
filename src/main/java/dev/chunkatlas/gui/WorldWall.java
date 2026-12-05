package dev.chunkatlas.gui;

import dev.chunkatlas.Settings;
import dev.chunkatlas.TaskClient;
import dev.chunkatlas.engine.BorderBook;
import dev.chunkatlas.engine.BorderWall;
import dev.chunkatlas.port.Ids;
import net.minecraft.client.Minecraft;

public final class WorldWall {
   private static BorderWall wall;

   private WorldWall() {
   }

   public static BorderWall from(double x, double z, double view) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || TaskClient.borders().isEmpty() || !Settings.borderInWorld()) {
         return null;
      }

      BorderBook.Border b = TaskClient.border(Ids.of(mc.level.dimension()));
      if (b == null) {
         return null;
      }

      if (wall == null || !wall.area().equals(b.area())) {
         wall = new BorderWall(b.area());
      }

      return wall.look(x, z, view) ? wall : null;
   }

   public static boolean first(BorderWall ours, double x, double z) {
      return ours.distance(x, z) > Math.abs(Minecraft.getInstance().level.getWorldBorder().getDistanceToBorder(x, z));
   }
}
