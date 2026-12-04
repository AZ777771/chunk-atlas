package dev.chunkatlas.port;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

record PackSprite(Kind kind, int w, int h, int left, int top, int right, int bottom, boolean stretchInner) {
   enum Kind {
      STRETCH,
      TILE,
      NINE
   }

   private static final PackSprite PLAIN = new PackSprite(Kind.STRETCH, 16, 16, 0, 0, 0, 0, false);
   private static final int LEAST_TILE = 4;

   static PackSprite read(ResourceLocation file) {
      ResourceManager packs = Minecraft.getInstance().getResourceManager();
      PackSprite whole = PLAIN;
      Optional<Resource> picture = packs.getResource(file);
      if (picture.isPresent()) {
         try (InputStream in = picture.get().open(); NativeImage image = NativeImage.read(in)) {
            whole = new PackSprite(Kind.STRETCH, image.getWidth(), image.getHeight(), 0, 0, 0, 0, false);
         } catch (IOException e) {
            return PLAIN;
         }
      }

      Optional<Resource> meta = packs.getResource(new ResourceLocation(file.getNamespace(), file.getPath() + ".mcmeta"));
      if (meta.isEmpty()) {
         return whole;
      }

      try (InputStream in = meta.get().open()) {
         return of(new String(in.readNBytes(1 << 16), StandardCharsets.UTF_8), whole);
      } catch (IOException | RuntimeException e) {
         return whole;
      }
   }

   static PackSprite of(String json, PackSprite whole) {
      JsonObject root = JsonParser.parseString(json).getAsJsonObject();
      JsonObject gui = root.getAsJsonObject("gui");
      JsonObject scaling = gui == null ? null : gui.getAsJsonObject("scaling");
      String type = scaling == null || !scaling.has("type") ? "stretch" : scaling.get("type").getAsString().replace("minecraft:", "");
      if (type.equals("stretch")) {
         return whole;
      }

      int w = scaling.get("width").getAsInt();
      int h = scaling.get("height").getAsInt();
      if (w <= 0 || h <= 0) {
         return whole;
      }

      if (type.equals("tile")) {
         return new PackSprite(Kind.TILE, w, h, 0, 0, 0, 0, false);
      } else if (!type.equals("nine_slice")) {
         return whole;
      }

      JsonElement border = scaling.get("border");
      boolean each = border.isJsonObject();
      int left = each ? border.getAsJsonObject().get("left").getAsInt() : border.getAsInt();
      int top = each ? border.getAsJsonObject().get("top").getAsInt() : left;
      int right = each ? border.getAsJsonObject().get("right").getAsInt() : left;
      int bottom = each ? border.getAsJsonObject().get("bottom").getAsInt() : left;
      boolean stretch = scaling.has("stretch_inner") && scaling.get("stretch_inner").getAsBoolean();
      return Math.min(Math.min(left, right), Math.min(top, bottom)) < 0 || left + right >= w || top + bottom >= h
         ? whole
         : new PackSprite(Kind.NINE, w, h, left, top, right, bottom, stretch);
   }

   void draw(GuiGraphics g, ResourceLocation file, int x, int y, int width, int height) {
      if (width <= 0 || height <= 0) {
         return;
      }

      if (this.kind != Kind.NINE) {
         this.part(g, file, x, y, width, height, 0, 0, this.w, this.h, this.kind == Kind.TILE);
         return;
      }

      int l = Math.min(this.left, width / 2);
      int r = Math.min(this.right, width / 2);
      int t = Math.min(this.top, height / 2);
      int b = Math.min(this.bottom, height / 2);
      int[] dx = {x, x + l, x + width - r, x + width};
      int[] dy = {y, y + t, y + height - b, y + height};
      int[] u = {0, l, this.w - r, this.w};
      int[] v = {0, t, this.h - b, this.h};
      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 3; col++) {
            this.part(g, file, dx[col], dy[row], dx[col + 1] - dx[col], dy[row + 1] - dy[row], u[col], v[row], u[col + 1] - u[col], v[row + 1] - v[row], !this.stretchInner);
         }
      }
   }

   private void part(GuiGraphics g, ResourceLocation file, int x, int y, int width, int height, int u, int v, int uw, int vh, boolean repeat) {
      if (width <= 0 || height <= 0 || uw <= 0 || vh <= 0) {
         return;
      }

      int stepX = repeat && uw >= LEAST_TILE ? uw : width;
      int stepY = repeat && vh >= LEAST_TILE ? vh : height;
      for (int j = 0; j < height; j += stepY) {
         int dh = Math.min(stepY, height - j);
         for (int i = 0; i < width; i += stepX) {
            int dw = Math.min(stepX, width - i);
            g.blit(file, x + i, y + j, dw, dh, u, v, stepX == uw ? dw : uw, stepY == vh ? dh : vh, this.w, this.h);
         }
      }
   }
}
