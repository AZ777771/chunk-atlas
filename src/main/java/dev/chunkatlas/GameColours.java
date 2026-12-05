package dev.chunkatlas;

import dev.chunkatlas.engine.BiomeSky;
import dev.chunkatlas.engine.BlockColours;
import dev.chunkatlas.engine.LikeVanilla;
import dev.chunkatlas.engine.Look;
import dev.chunkatlas.engine.LookColours;
import dev.chunkatlas.engine.TopView;
import dev.chunkatlas.port.BlockLooks;
import dev.chunkatlas.port.Ids;
import dev.chunkatlas.port.Reg;
import dev.chunkatlas.port.Version;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

public final class GameColours implements BlockColours {
   private final BlockColours fallback = BlockColours.builtIn();
   private final ConcurrentHashMap<String, Integer> seen = new ConcurrentHashMap<>();
   private final ConcurrentHashMap<String, Long> looks = new ConcurrentHashMap<>();
   private final ConcurrentHashMap<String, Integer> tints = new ConcurrentHashMap<>();
   private final String id;
   private final AtomicInteger failed = new AtomicInteger();
   private final AtomicInteger unanswered = new AtomicInteger();
   private final java.util.concurrent.ConcurrentLinkedQueue<String> problems = new java.util.concurrent.ConcurrentLinkedQueue<>();
   private volatile Textures textures = new Textures();
   private volatile Object models;
   private volatile String lookId;
   private volatile int generation;
   private static volatile HolderLookup.Provider vanilla;
   private static volatile boolean vanillaFailed;
   private static GameColours shared;

   public static synchronized GameColours get() {
      if (shared == null) {
         shared = new GameColours();
      }

      return shared;
   }

   public GameColours() {
      String version = Version.id().replaceAll("[^A-Za-z0-9._-]", "_");
      this.id = "game-" + version + "-" + BuiltInRegistries.BLOCK.size() + "-vmap3";
      this.lookId = this.id + "-d2";
   }

   @Override
   public String id() {
      return this.id;
   }

   @Override
   public String lookId() {
      this.fresh();
      return this.lookId;
   }

   @Override
   public int colour(String blockName) {
      Integer known = this.seen.get(blockName);
      if (known != null) {
         return known;
      }

      int colour = this.work(blockName);
      this.seen.put(blockName, colour);
      return colour;
   }

   private int work(String name) {
      Block block = block(name);
      if (block == null) {
         return this.fallback.colour(name);
      }

      return BlockLooks.mapColour(block);
   }

   private static Block block(String name) {
      return Reg.block(name);
   }

   private void fresh() {
      Minecraft mc = Minecraft.getInstance();
      Object now = mc == null ? null : BlockLooks.models(mc);
      if (now != this.models) {
         synchronized (this) {
            if (now != this.models) {
               this.looks.clear();
               this.tints.clear();
               this.textures = new Textures();
               StringBuilder packs = new StringBuilder();
               if (mc != null) {
                  for (String p : mc.getResourcePackRepository().getSelectedIds()) {
                     packs.append(p).append('|');
                  }
               }

               this.lookId = this.id + "-d3-" + Integer.toHexString(packs.toString().hashCode());
               this.models = now;
               this.generation++;
            }
         }
      }
   }

   public int generation() {
      this.fresh();
      return this.generation;
   }

   @Override
   public long look(String blockName) {
      this.fresh();
      Long known = this.looks.get(blockName);
      if (known != null) {
         return known;
      }

      int generation = this.generation;
      long look;
      try {
         look = this.workLook(blockName);
      } catch (RuntimeException e) {
         this.failed.incrementAndGet();
         this.problem(blockName + ": " + e);
         look = Look.fromColour(blockName, this.colour(blockName));
      }

      if (generation == this.generation) {
         this.looks.put(blockName, look);
      }

      return look;
   }

   private void problem(String text) {
      if (this.problems.size() < 20) {
         this.problems.add(text);
      }
   }

   public int failures() {
      return this.failed.get();
   }

   public int unanswered() {
      return this.unanswered.get();
   }

   public java.util.List<String> problems() {
      return new java.util.ArrayList<>(this.problems);
   }

   public long[] textureUse() {
      Textures t = this.textures;
      return new long[]{t.byName.size(), t.bytes.get()};
   }

   public long look(Block block) {
      return this.look(Reg.blockId(block));
   }

   private long workLook(String name) {
      Block block = block(name);
      Minecraft mc = Minecraft.getInstance();
      if (block == null && mc != null && !name.startsWith("minecraft:")) {
         for (String like : LikeVanilla.of(name)) {
            if (block(like) != null) {
               return this.look(like);
            }
         }
      }

      if (block == null && mc != null && (name.equals("minecraft:short_grass") || name.equals("minecraft:grass"))) {
         String now = name.endsWith("short_grass") ? "minecraft:grass" : "minecraft:short_grass";
         if (block(now) != null) {
            return this.look(now);
         }
      }

      if (block == null || mc == null) {
         return Look.fromColour(name, this.colour(name));
      }

      Textures pack = this.textures;
      BlockState state = block.defaultBlockState();
      FluidState fluid = state.getFluidState();
      if (block == Blocks.WATER || block == Blocks.BUBBLE_COLUMN || fluid.is(Fluids.WATER) && state.getRenderShape() == RenderShape.INVISIBLE) {
         int[] avg = average(mc, pack, "minecraft:block/water_still");
         return Look.of(avg == null ? 0xB0B0B0 : avg[0], 255, Look.TINT_WATER, Look.WATER, 0);
      }

      if (block == Blocks.LAVA || fluid.is(Fluids.LAVA) && state.getRenderShape() == RenderShape.INVISIBLE) {
         int[] avg = average(mc, pack, "minecraft:block/lava_still");
         return Look.of(avg == null ? 0xD45A12 : avg[0], 255, Look.TINT_NONE, Look.LAVA, 15);
      }

      if (state.getRenderShape() == RenderShape.INVISIBLE || state.isAir()) {
         return 0L;
      }

      BlockLooks.Model model = BlockLooks.model(mc, state);
      int[] seen = this.view(mc, pack, state, model, null);
      if (block == Blocks.BAMBOO) {
         int[] leaves = average(mc, pack, "minecraft:block/bamboo_large_leaves");
         if (leaves != null) {
            seen = new int[]{leaves[0], leaves[1], Look.TINT_NONE};
         }
      }

      if (seen == null) {
         this.unanswered.incrementAndGet();
         this.problem(name + ": no picture");
         return Look.fromColour(name, this.colour(name));
      }

      int rgb = seen[0];
      int fill = seen[1];
      int tint = seen[2];
      long kinds = 0L;
      if (state.is(BlockTags.LEAVES) || block instanceof net.minecraft.world.level.block.LeavesBlock || name.endsWith("_leaves")) {
         kinds |= Look.LEAVES;
      }

      boolean noCollision = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
      if (fluid.is(Fluids.WATER) && noCollision) {
         kinds |= Look.COVER | Look.WATER;
      } else if (noCollision && block != Blocks.SNOW) {
         kinds |= Look.COVER;
         if (Look.plantName(name) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.CROPS)) {
            kinds |= Look.PLANT | Look.fireflies(name);
         }

      } else if ((kinds & Look.LEAVES) == 0L && this.seeThrough(mc, pack, model, fill)) {
         kinds |= Look.CLEAR;
      }

      return Look.of(rgb, fill, tint, kinds, state.getLightEmission());
   }

   private boolean seeThrough(Minecraft mc, Textures pack, BlockLooks.Model model, int fill) {
      int[] avg = model.particle() == null ? null : average(mc, pack, model.particle());
      return (avg == null ? fill : avg[1]) < (model.translucent() ? 230 : 128);
   }

   private int[] view(Minecraft mc, Textures pack, BlockState state, BlockLooks.Model model, int[] grid) {
      TopView.Result result = null;
      if (!model.quads().isEmpty()) {
         TopView.Tint[] asked = new TopView.Tint[8];
         boolean[] known = new boolean[8];
         result = TopView.view(model.quads(), n -> texture(mc, pack, n), index -> {
            if (index < 0 || index >= 8) {
               return null;
            }

            if (!known[index]) {
               BlockLooks.Tint t = BlockLooks.tint(mc, state, index, () -> biome("minecraft:plains"));
               asked[index] = t == null ? null : new TopView.Tint(t.kind(), t.constant());
               known[index] = true;
            }

            return asked[index];
         }, grid);
      }

      if (result != null) {
         return new int[]{result.rgb(), result.fill(), result.tint()};
      }

      int[] avg = model.particle() == null ? null : average(mc, pack, model.particle());
      return avg == null ? null : new int[]{avg[0], avg[1], Look.TINT_NONE};
   }

   public int[] view(BlockState state, int[] grid) {
      Minecraft mc = Minecraft.getInstance();
      return this.view(mc, this.textures, state, BlockLooks.model(mc, state), grid);
   }

   public int[] oldView(BlockState state) {
      Minecraft mc = Minecraft.getInstance();
      BlockLooks.Top top = BlockLooks.top(mc, state);
      int[] avg = top.texture() == null ? null : average(mc, this.textures, top.texture());
      if (avg == null) {
         return null;
      }

      int rgb = avg[0];
      int tint = Look.TINT_NONE;
      if (top.tintIndex() >= 0) {
         BlockLooks.Tint asked = BlockLooks.tint(mc, state, top.tintIndex(), () -> null);
         if (asked != null && asked.kind() != Look.TINT_NONE) {
            tint = asked.kind();
         } else if (asked != null && asked.constant() != -1) {
            int constant = asked.constant();
            rgb = (rgb >> 16 & 255) * (constant >> 16 & 255) / 255 << 16 | (rgb >> 8 & 255) * (constant >> 8 & 255) / 255 << 8
               | (rgb & 255) * (constant & 255) / 255;
         }
      }

      return new int[]{rgb, avg[1], tint};
   }

   private static final class Textures {
      static final TopView.Texture NONE = new TopView.Texture(0, 0, new int[0]);
      static final long BUDGET = 48L << 20;
      final ConcurrentHashMap<String, TopView.Texture> byName = new ConcurrentHashMap<>();
      final AtomicLong bytes = new AtomicLong();
   }

   private static TopView.Texture texture(Minecraft mc, Textures pack, String name) {
      TopView.Texture t = pack.byName.get(name);
      if (t == null) {
         BlockLooks.Picture image = BlockLooks.picture(mc, name);
         t = image == null ? Textures.NONE : TopView.Texture.frame(image.width(), image.height(), image.argb());
         if (pack.bytes.addAndGet(t.argb().length * 4L + 64L) > Textures.BUDGET) {
            pack.byName.clear();
            pack.bytes.set(0L);
         }

         pack.byName.put(name, t);
      }

      return t == Textures.NONE ? null : t;
   }

   private static int[] average(Minecraft mc, Textures pack, String name) {
      TopView.Texture t = texture(mc, pack, name);
      if (t == null) {
         return null;
      }

      int[] argb = t.argb();
      long r = 0, g = 0, b = 0, a = 0;
      for (int p : argb) {
         int alpha = p >>> 24;
         if (alpha == 0) {
            continue;
         }

         r += (long)(p >> 16 & 255) * alpha;
         g += (long)(p >> 8 & 255) * alpha;
         b += (long)(p & 255) * alpha;
         a += alpha;
      }

      if (a == 0) {
         return null;
      }

      int rgb = (int)(r / a) << 16 | (int)(g / a) << 8 | (int)(b / a);
      return new int[]{rgb, (int)(a / Math.max(1, argb.length))};
   }

   private final GameAir air = new GameAir();

   @Override
   public LookColours air(String dimension) {
      return this.air.of(dimension);
   }

   public BiomeSky sky(String dimension) {
      return this.air.sky(dimension);
   }

   @Override
   public boolean airKnown(String dimension) {
      return this.air.seen(dimension);
   }

   @Override
   public int tint(String biome, int kind) {
      this.fresh();
      if (biome == null) {
         return defaultBiomeTint(kind);
      }

      String key = biome + "#" + kind;
      Integer known = this.tints.get(key);
      if (known != null) {
         return known;
      }

      int c;
      try {
         Biome b = biome(biome);
         c = b == null ? defaultBiomeTint(kind) : BlockLooks.biomeColour(b, kind);
      } catch (RuntimeException e) {
         c = defaultBiomeTint(kind);
      }

      c &= 0xFFFFFF;
      this.tints.put(key, c);
      return c;
   }

   private static int defaultBiomeTint(int kind) {
      Biome plains = biome("minecraft:plains");
      if (plains != null && kind >= Look.TINT_GRASS && kind <= Look.TINT_DRY_FOLIAGE) {
         return BlockLooks.biomeColour(plains, kind) & 0xFFFFFF;
      }

      return BlockColours.defaultTint(kind);
   }

   private static Biome biome(String name) {
      ResourceKey<Biome> id = Ids.biome(name);
      if (id == null) {
         return null;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.level != null) {
         Optional<Biome> b = mc.level.registryAccess().lookupOrThrow(Registries.BIOME).get(id).map(h -> h.value());
         if (b.isPresent()) {
            return b.get();
         }
      }

      HolderLookup.Provider lookup = vanilla();
      if (lookup == null) {
         return null;
      }

      try {
         return lookup.lookupOrThrow(Registries.BIOME).get(id).map(h -> h.value()).orElse(null);
      } catch (RuntimeException e) {
         return null;
      }
   }

   static HolderLookup.Provider vanilla() {
      if (vanillaFailed) {
         return null;
      }

      HolderLookup.Provider lookup = vanilla;
      if (lookup == null) {
         synchronized (GameColours.class) {
            if (vanilla == null && !vanillaFailed) {
               try {
                  vanilla = BlockLooks.vanilla();
               } catch (RuntimeException | LinkageError e) {
                  vanillaFailed = true;
               }
            }

            lookup = vanilla;
         }
      }

      return lookup;
   }
}
