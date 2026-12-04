package dev.chunkatlas.gui;

import dev.chunkatlas.port.BlockLooks;
import dev.chunkatlas.port.Gfx;
import dev.chunkatlas.port.MobLook;
import dev.chunkatlas.port.MobShape;
import dev.chunkatlas.port.Tex;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MobFaces {
   private static final Logger LOG = LoggerFactory.getLogger("Chunk Atlas");
   private static final int KEPT = 256;
   private static final int ASKED = 4;
   private static final long GOOD = 2_000_000_000L;
   private static final long WORN = 20_000_000_000L;
   private static final Map<Entity, Asked> LOOKS = new WeakHashMap<>();
   private static final LinkedHashMap<String, Picture> PICTURES = new LinkedHashMap<>(64, 0.75F, true);
   private static final Map<EntityType<?>, String> LAST = new IdentityHashMap<>();
   private static final Set<EntityType<?>> FAILED = new HashSet<>();
   private static final Set<EntityType<?>> LOGGED = new HashSet<>();
   private static Object packs;
   private static Gfx frame;
   private static int asked;
   private static boolean made;

   private MobFaces() {
   }

   public enum From {
      HEAD, DRAWN, NONE
   }

   public record Picture(Tex[] sizes, int[] longest, From from) {
   }

   private record Asked(EntityType<?> type, String texture, String key, long at, long read) {
   }

   static Picture of(Gfx g, LivingEntity e) {
      if (g != frame) {
         frame = g;
         asked = 0;
         made = false;
         fresh();
      }

      EntityType<?> type = e.getType();
      if (FAILED.contains(type)) {
         return null;
      }

      Asked a = asked(e);
      long now = System.nanoTime();
      MobShape.Shape shape = null;
      if ((a == null || now - a.at > GOOD) && asked < ASKED) {
         asked++;
         try {
            String texture = MobShape.texture(e);
            if (a == null || now - a.read > WORN || !texture.equals(a.texture)) {
               shape = turned(e);
               a = new Asked(type, texture, MobLook.id(e) + '|' + shape.textures() + MobPicture.colours(shape.drawn()) + '|' + MobPicture.shape(shape.drawn()), now, now);
            } else {
               a = new Asked(type, texture, a.key, now, a.read);
            }
         } catch (RuntimeException | LinkageError | StackOverflowError x) {
            failed(e, x);
            return null;
         }

         LOOKS.put(e, a);
      }

      Picture p = a == null ? null : PICTURES.get(a.key);
      if (p == null && a != null && !made && e.deathTime == 0) {
         made = true;
         p = make(e, shape);
         if (p == null) {
            return null;
         }

         PICTURES.put(a.key, p);
         if (PICTURES.size() > KEPT) {
            var eldest = PICTURES.entrySet().iterator();
            Picture old = eldest.next().getValue();
            eldest.remove();
            close(old);
         }
      }

      if (p != null) {
         LAST.put(type, a.key);
      } else {
         String last = LAST.get(type);
         p = last == null ? null : PICTURES.get(last);
      }

      return p == null || p.sizes.length == 0 ? null : p;
   }

   private static Asked asked(LivingEntity e) {
      Asked a = LOOKS.get(e);
      return a == null || a.type != e.getType() ? null : a;
   }

   static From from(LivingEntity e) {
      if (FAILED.contains(e.getType())) {
         return From.NONE;
      }

      Asked a = asked(e);
      Picture p = a == null ? null : PICTURES.get(a.key);
      return p == null ? null : p.from;
   }

   static boolean has(LivingEntity e) {
      fresh();
      Asked a = asked(e);
      String key = a == null ? LAST.get(e.getType()) : a.key;
      Picture p = key == null ? null : PICTURES.get(key);
      return !FAILED.contains(e.getType()) && (p == null || p.sizes.length > 0);
   }

   static Picture shown(LivingEntity e) {
      Asked a = asked(e);
      String key = a == null ? LAST.get(e.getType()) : a.key;
      Picture p = key == null || FAILED.contains(e.getType()) ? null : PICTURES.get(key);
      return p == null || p.sizes.length == 0 ? null : p;
   }

   private static Picture make(LivingEntity e, MobShape.Shape read) {
      try {
         MobShape.Shape shape = read == null ? turned(e) : read;
         MobPicture.Picture made = MobPicture.picture(shape.parts(), shape.drawn(), MobPicture.side(MobLook.id(e)));
         if (made == null) {
            return new Picture(new Tex[0], new int[0], From.NONE);
         }

         int n = made.sizes().size();
         Picture p = new Picture(new Tex[n], new int[n], made.whole() ? From.DRAWN : From.HEAD);
         for (int k = 0; k < n; k++) {
            MobPicture.Image m = made.sizes().get(k);
            Tex tex = Tex.create("mob face", m.w(), m.h());
            for (int i = 0; i < m.argb().length; i++) {
               tex.set(i % m.w(), i / m.w(), m.argb()[i]);
            }

            tex.upload();
            p.sizes[k] = tex;
            p.longest[k] = Math.max(m.w(), m.h());
         }

         return p;
      } catch (RuntimeException | LinkageError | StackOverflowError x) {
         failed(e, x);
         return null;
      }
   }

   private static MobShape.Shape turned(LivingEntity e) {
      float[] was = {e.yBodyRot, e.yBodyRotO, e.yHeadRot, e.yHeadRotO, e.getYRot(), e.yRotO, e.getXRot(), e.xRotO};
      try {
         turn(e, 180.0F, 180.0F, 180.0F, 180.0F, 180.0F, 180.0F, 0.0F, 0.0F);
         return MobShape.read(e);
      } finally {
         turn(e, was);
      }
   }

   private static void turn(LivingEntity e, float... r) {
      e.yBodyRot = r[0];
      e.yBodyRotO = r[1];
      e.yHeadRot = r[2];
      e.yHeadRotO = r[3];
      e.setYRot(r[4]);
      e.yRotO = r[5];
      e.setXRot(r[6]);
      e.xRotO = r[7];
   }

   private static void failed(LivingEntity e, Throwable x) {
      FAILED.add(e.getType());
      if (LOGGED.add(e.getType())) {
         LOG.warn("No picture of {} for the map, it stays a dot: its renderer failed", MobLook.id(e), x);
      }
   }

   private static void fresh() {
      Object now = BlockLooks.models(Minecraft.getInstance());
      if (now != packs) {
         packs = now;
         PICTURES.values().forEach(MobFaces::close);
         PICTURES.clear();
         LOOKS.clear();
         LAST.clear();
         FAILED.clear();
      }
   }

   private static void close(Picture p) {
      for (Tex t : p.sizes) {
         t.close();
      }
   }
}
