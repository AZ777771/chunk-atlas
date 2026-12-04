package dev.chunkatlas.port;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

public final class Packs {
   public static final String BUTTON_FILE = "minecraft:textures/gui/widgets.png";
   public static final int BUTTON_ROW = 66;
   public static final int BUTTON_FILE_WIDTH = 256;
   private static final long MOST_BYTES = 1L << 20;

   private Packs() {
   }

   public static List<String> list(String folder, String ending) {
      List<String> out = new ArrayList<>();
      for (ResourceLocation id : Minecraft.getInstance().getResourceManager().listResources(folder, found -> found.getPath().endsWith(ending)).keySet()) {
         out.add(id.toString());
      }

      return out;
   }

   public static boolean sprite(String id) {
      int colon = id.indexOf(':');
      return GameSprites.region(id) != null || Tex.exists(id.substring(0, colon) + ":textures/gui/sprites/" + id.substring(colon + 1) + ".png");
   }

   public static byte[] bytes(String file) {
      ResourceLocation id = ResourceLocation.tryParse(file);
      if (id == null) {
         return null;
      }

      Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(id);
      if (resource.isEmpty()) {
         return null;
      }

      try (InputStream in = resource.get().open()) {
         byte[] all = in.readNBytes((int)MOST_BYTES + 1);
         return all.length > MOST_BYTES ? null : all;
      } catch (IOException e) {
         return null;
      }
   }

   public static String text(String file) {
      byte[] all = bytes(file);
      return all == null ? null : new String(all, StandardCharsets.UTF_8);
   }
}
