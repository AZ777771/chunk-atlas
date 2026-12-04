package dev.chunkatlas.gui;

import dev.chunkatlas.port.AtlasScreen;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.MobLook;
import dev.chunkatlas.port.MobShape;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

final class MobFacesTour extends AtlasScreen {
   private static final int W = 84;
   private static final int H = 46;
   private final List<LivingEntity> mobs = new ArrayList<>();
   private final List<String> dots = new ArrayList<>();
   private final Consumer<String> say;
   private int types;
   private int model;
   private int drawn;
   private int page;
   private int settled;
   private long paged = System.currentTimeMillis();

   MobFacesTour(Minecraft mc, Consumer<String> say) {
      super(Component.literal("Mob faces"));
      this.say = say;
      for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
         try {
            Entity e = MobShape.sample(type, mc.level);
            if (e instanceof LivingEntity l && !(e instanceof Player)) {
               e.setId(-1000 - this.types);
               e.setPos(mc.player.getX(), mc.player.getY(), mc.player.getZ());
               this.mobs.add(l);
               this.types++;
            }
         } catch (RuntimeException | LinkageError x) {
            say.accept("mobfaces: " + EntityType.getKey(type) + " can't be made here: " + x);
         }
      }

      this.mobs.sort(Comparator.comparing(MobLook::id));
   }

   private int columns() {
      return Math.max(1, this.width / W);
   }

   private int perPage() {
      return Math.max(1, this.columns() * (this.height / H));
   }

   private List<LivingEntity> shown() {
      int from = Math.min(this.mobs.size(), this.page * this.perPage());
      return this.mobs.subList(from, Math.min(this.mobs.size(), from + this.perPage()));
   }

   boolean done(Consumer<String> shot) {
      if (this.width == 0) {
         return false;
      }

      boolean waiting = this.shown().stream().anyMatch(e -> MobFaces.from(e) == null);
      if (waiting && System.currentTimeMillis() - this.paged < 20000L || ++this.settled < 5) {
         return false;
      }

      if (this.settled == 5) {
         shot.accept("mobfaces-" + (this.page + 1));
         for (LivingEntity e : this.shown()) {
            MobFaces.From from = MobFaces.from(e);
            if (from == MobFaces.From.HEAD) {
               this.model++;
            } else if (from == MobFaces.From.DRAWN) {
               this.drawn++;
            } else {
               this.dots.add(MobLook.id(e));
            }
         }

         return false;
      }

      if (this.settled < 15) {
         return false;
      }

      this.settled = 0;
      this.paged = System.currentTimeMillis();
      this.page++;
      if (!this.shown().isEmpty()) {
         return false;
      }

      this.say.accept("mobfaces: types " + this.types + ", head " + this.model + ", body " + this.drawn + ", dot " + this.dots.size()
         + (this.dots.isEmpty() ? "" : " " + this.dots));
      return true;
   }

   @Override
   protected void drawBackground(Gfx g, int mouseX, int mouseY, float partial) {
      g.fill(0, 0, this.width, this.height, 0xFF6F9450);
   }

   @Override
   protected void draw(Gfx g, int mouseX, int mouseY, float partial) {
      g.fill(0, 0, this.width, this.height, 0xFF6F9450);
      List<LivingEntity> shown = this.shown();
      for (int i = 0; i < shown.size(); i++) {
         LivingEntity e = shown.get(i);
         int x = i % this.columns() * W + 2;
         int y = i / this.columns() * H + 2;
         g.push();
         g.translate(x, y);
         g.scale(0.5F, 0.5F);
         String id = MobLook.id(e);
         g.text(this.font, id.startsWith("minecraft:") ? id.substring(10) : id, 0, 0, -1, false);
         g.pop();
         int at = x + 17;
         for (int size : new int[]{32, 16, 12, 8}) {
            MobMarks.face(g, e, at, y + 24, 0xFF, size);

            at += size / 2 + 12;
         }
      }
   }
}
