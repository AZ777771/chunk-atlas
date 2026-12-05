package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ChunkDecoder {
   static final Set<String> SKIP = Set.of(
      "BlockLight",
      "SkyLight",
      "structures",
      "Structures",
      "biomes",
      "Biomes",
      "block_ticks",
      "fluid_ticks",
      "TileTicks",
      "LiquidTicks",
      "PostProcessing",
      "Lights",
      "ToBeTicked",
      "LiquidsToBeTicked",
      "CarvingMasks",
      "UpgradeData",
      "HeightMap"
   );
   static final Set<String> COUNT = Set.of("block_entities", "TileEntities", "Entities", "entities");
   static final Set<String> SKIP_BLOCKS;
   static final Set<String> SKIP_BUT_BIOMES;
   static final Set<String> SKIP_BUT_BIOMES_AND_LIGHT;
   static final int ALIGNED_SINCE = 2529;
   private final BlockColours colours;
   public final int[] height = new int[256];
   public final int[] water = new int[256];
   public int caveY = Integer.MIN_VALUE;
   public int caveRoof = CaveRule.ROOF;
   public boolean night;
   public final int[] top = new int[256];
   public final int[] cover = new int[256];
   public final short[] biome = new short[256];
   public final byte[] light = new byte[256];
   public boolean withSides;
   public short[] openSouth;
   public final short[] openNorth = new short[16];
   boolean corner;
   short[] openEast;
   short[] openWest;
   private static final short NOT_KNOWN = Short.MIN_VALUE;
   private static final short NOTHING = Short.MIN_VALUE + 1;
   private static final short ROCK = Short.MAX_VALUE;
   private short[] rock;
   private int[] clearY;
   private final Map<String, Boolean> solids = new HashMap<>();
   private final Map<String, Long> looks = new HashMap<>();
   private long[] legacyLooks;

   public ChunkDecoder(BlockColours colours) {
      this.colours = colours;
   }

   public static ChunkDecoder.Facts facts(Map<String, Object> root) {
      Map<String, Object> level = Nbt.map(root, "Level");
      boolean wrapped = level != null;
      if (!wrapped) {
         level = root;
      }

      int version = (int)Nbt.number(root, "DataVersion", Nbt.number(level, "DataVersion", 0L));
      String status = Nbt.string(level, "Status");
      boolean full;
      if (status == null) {
         full = !Nbt.has(level, "TerrainPopulated") || Nbt.number(level, "TerrainPopulated", 1L) != 0L;
         status = full ? "full" : "not populated";
      } else {
         if (status.startsWith("minecraft:")) {
            status = status.substring(10);
         }

         full = finished(status);
         String before = full ? null : Nbt.string(Nbt.map(level, "below_zero_retrogen"), "target_status");
         if (before != null) {
            before = before.startsWith("minecraft:") ? before.substring(10) : before;
            full = finished(before) || before.equals("spawn") || before.equals("heightmaps");
         } else if (!full) {
            full = status.equals("spawn") && Nbt.has(level, "blending_data");
         }
      }

      int sections = Math.max(Nbt.count(level, "sections"), Nbt.count(level, "Sections"));
      int blockEntities = Math.max(Nbt.count(level, "block_entities"), Nbt.count(level, "TileEntities"));
      int entities = Math.max(Nbt.count(level, "Entities"), Nbt.count(level, "entities"));
      return new ChunkDecoder.Facts(
         (int)Nbt.number(level, "xPos", 0L),
         (int)Nbt.number(level, "zPos", 0L),
         version,
         status,
         full,
         Nbt.number(level, "InhabitedTime", 0L),
         Math.max(sections, 0),
         Math.max(blockEntities, 0),
         entities
      );
   }

   private static boolean finished(String status) {
      return status.equals("full") || status.equals("fullchunk") || status.equals("postprocessed");
   }

   public boolean decode(Map<String, Object> root, ChunkDecoder.Facts facts) {
      Arrays.fill(this.height, 0);
      Arrays.fill(this.water, 0);
      Arrays.fill(this.top, 0);
      Arrays.fill(this.cover, 0);
      Arrays.fill(this.biome, (short)-1);
      Arrays.fill(this.light, (byte)0);
      if (this.withSides) {
         if (this.clearY == null) {
            this.clearY = new int[256];
         }

         Arrays.fill(this.clearY, Integer.MIN_VALUE);
         this.runCount = 0;
         this.rock = this.caveY == Integer.MIN_VALUE ? null : new short[16];
      }

      Map<String, Object> level = Nbt.map(root, "Level");
      if (level == null) {
         level = root;
      }

      List<Object> raw = Nbt.list(level, "sections");
      if (raw == null) {
         raw = Nbt.list(level, "Sections");
      }

      if (raw != null && !raw.isEmpty()) {
         List<ChunkDecoder.Section> sections = new ArrayList<>(raw.size());

         for (Object o : raw) {
            ChunkDecoder.Section s = this.section(o, facts.dataVersion());
            if (s != null) {
               sections.add(s);
            }
         }

         if (sections.isEmpty()) {
            return this.nothing();
         }

         sections.sort((a, b) -> Integer.compare(b.y, a.y));
         this.index(sections);
         this.readOldBiomes(level);
         if (this.caveY != Integer.MIN_VALUE) {
            for (int z = 0; z < 16; z++) {
               for (int x = 0; x < 16; x++) {
                  int start = this.caveStart(sections, x, z);
                  if (start != Integer.MIN_VALUE) {
                     this.column(sections, x, z, start);
                  } else if (this.rock != null) {
                     this.rock[z] |= (short)(1 << x);
                  }
               }
            }
         } else {
            int[] top = facts.fullyGenerated() ? surface(level, sections) : null;
            for (int z = 0; z < 16; z++) {
               for (int x = 0; x < 16; x++) {
                  this.column(sections, x, z, top == null ? Integer.MAX_VALUE : top[z * 16 + x]);
               }
            }
         }

         if (this.withSides) {
            this.readSides(this.lowestY * 16, (sections.get(0).y - this.lowestY + 1) * 16);
         }

         return true;
      } else {
         return this.nothing();
      }
   }

   private boolean nothing() {
      if (this.withSides) {
         Arrays.fill(this.runsOf, (byte)0);
         Arrays.fill(this.openNorth, NOTHING);
         if (this.corner) {
            this.openWest = new short[16];
            Arrays.fill(this.openWest, NOTHING);
         }
      }

      return false;
   }

   private void column(List<ChunkDecoder.Section> sections, int x, int z, int startY) {
      int at = z * 16 + x;
      int waterTop = Integer.MIN_VALUE;
      int level = 0;
      long coverLook = 0L;
      boolean coverDry = false;
      int coverY = Integer.MIN_VALUE;

      for (ChunkDecoder.Section s : sections) {
         int base = s.y * 16;
         if (base > startY) {
            continue;
         }

         for (int ly = Math.min(15, startY - base); ly >= 0; ly--) {
            long look = this.lookAt(s, ly << 8 | z << 4 | x);
            if (look == 0L) {
               continue;
            }

            int y = base + ly;
            if (Look.is(look, Look.COVER) || Look.is(look, Look.CLEAR)) {
               if (coverLook == 0L) {
                  coverLook = look;
                  coverDry = waterTop == Integer.MIN_VALUE;
                  coverY = y;
               }

               if (this.withSides && this.clearY[at] == Integer.MIN_VALUE && Look.is(look, Look.CLEAR)) {
                  this.clearY[at] = y;
               }

               if (Look.is(look, Look.WATER) && waterTop == Integer.MIN_VALUE) {
                  waterTop = y;
               }

               continue;
            }

            if (Look.is(look, Look.WATER)) {
               if (waterTop == Integer.MIN_VALUE) {
                  waterTop = y;
                  level = this.night ? levelAt(s, ly << 8 | z << 4 | x) : 0;
               }

               continue;
            }

            int topY = waterTop != Integer.MIN_VALUE ? waterTop : y;
            this.height[at] = topY;
            this.top[at] = Surface.top(look) | Surface.plantMark(coverLook, waterTop != Integer.MIN_VALUE);
            this.water[at] = waterTop != Integer.MIN_VALUE ? Math.min(254, waterTop - y) : 0;
            this.finish(sections, at, x, z, topY, coverLook, coverDry && waterTop != Integer.MIN_VALUE, Surface.level(coverLook, waterTop != Integer.MIN_VALUE, level));
            return;
         }
      }

      if (waterTop != Integer.MIN_VALUE) {
         this.height[at] = waterTop;
         this.water[at] = 255;
         this.finish(sections, at, x, z, waterTop, coverLook, coverDry, level);
      } else if (coverLook != 0L) {
         this.height[at] = coverY;
         this.finish(sections, at, x, z, coverY, coverLook, false, Surface.level(coverLook, false, 0));
      }
   }

   private static final int BLIND = 40;
   private static final int BLIND_GAP = 8;
   private static final int FALL = 4;
   private final byte[] runsOf = new byte[256];
   private short[] runs = new short[2048];
   private int runCount;
   private int[] runColours;
   private int colourCount;
   private long[] colourLooks;
   private int lastColour = 1;
   private ChunkDecoder.Section[] byY = new ChunkDecoder.Section[32];
   private int lowestY;
   private boolean biomesKept;

   public Sides.Chunk sides() {
      return new Sides.Chunk(this.runsOf, this.runs, this.runCount, this.runColours, this.colourCount, this.rock);
   }

   public interface Blocks {
      long look(int column, int y);
   }

   private ChunkDecoder.Blocks blocks;

   public Sides.Chunk sides(Surface surface, int[] clearY, ChunkDecoder.Blocks blocks, int floor, int tall) {
      for (int i = 0; i < 256; i++) {
         this.top[i] = surface.top[i];
         this.cover[i] = surface.cover[i];
         this.height[i] = surface.height[i];
         this.water[i] = surface.depth[i] & 255;
      }

      this.clearY = clearY;
      this.rock = null;
      this.blocks = blocks;
      try {
         this.readSides(floor, tall);
      } finally {
         this.blocks = null;
      }

      return this.sides();
   }

   private void index(List<ChunkDecoder.Section> sections) {
      int lowest = sections.get(sections.size() - 1).y;
      int many = sections.get(0).y - lowest + 1;
      if (this.byY.length < many) {
         this.byY = new ChunkDecoder.Section[many];
      }

      Arrays.fill(this.byY, null);
      this.lowestY = lowest;
      this.biomesKept = false;
      for (ChunkDecoder.Section s : sections) {
         this.byY[s.y - lowest] = s;
         this.biomesKept |= s.biomeIds != null;
      }
   }

   private ChunkDecoder.Section at(int sy) {
      int i = sy - this.lowestY;
      return i < 0 || i >= this.byY.length ? null : this.byY[i];
   }

   private void readSides(int floor, int tall) {
      if (this.runColours == null) {
         this.runColours = new int[Sides.MOST + 1];
         this.colourLooks = new long[Sides.MOST + 1];
      }

      this.runCount = 0;
      this.colourCount = 1;
      short[] open = this.openNorth;
      if (this.openSouth == null) {
         Arrays.fill(open, NOT_KNOWN);
      } else if (this.openSouth != open) {
         System.arraycopy(this.openSouth, 0, open, 0, 16);
      }

      if (this.corner) {
         this.readCorner(open, floor, tall);
         return;
      }

      for (int z = 15; z >= 0; z--) {
         for (int x = 0; x < 16; x++) {
            int from = this.runCount;
            open[x] = this.sideColumn(x, z, open[x], Short.MAX_VALUE, floor, tall);
            this.runsOf[z * 16 + x] = (byte)(this.runCount - from);
         }
      }
   }

   private void readCorner(short[] open, int floor, int tall) {
      this.openWest = new short[16];
      short[] row = new short[256];
      for (int z = 15; z >= 0; z--) {
         int first = this.runCount;
         short east = this.openEast == null ? NOT_KNOWN : this.openEast[z];
         for (int x = 15; x >= 0; x--) {
            int from = this.runCount;
            short south = open[x];
            boolean both = south != NOT_KNOWN && east != NOT_KNOWN;
            short half = south != NOT_KNOWN ? south : east != NOT_KNOWN ? east : Short.MAX_VALUE;
            east = this.sideColumn(x, z, both ? (short)Math.min(south, east) : NOT_KNOWN, half, floor, tall);
            open[x] = east;
            this.runsOf[z * 16 + x] = (byte)(this.runCount - from);
         }

         this.openWest[z] = east;
         int many = this.runCount - first;
         if (row.length < many) {
            row = new short[many];
         }

         System.arraycopy(this.runs, first, row, 0, many);
         int to = this.runCount;
         int from = 0;
         for (int x = 15; x >= 0; x--) {
            int n = this.runsOf[z * 16 + x] & 255;
            to -= n;
            System.arraycopy(row, from, this.runs, to, n);
            from += n;
         }
      }
   }

   private short sideColumn(int x, int z, short south, short half, int floor, int tall) {
      int at = z * 16 + x;
      int deep = this.water[at];
      if (this.top[at] == 0) {
         return this.rock != null && (this.rock[z] >> x & 1) != 0 ? ROCK : NOTHING;
      }

      int topY = this.height[at] - deep;
      boolean known = south != NOT_KNOWN;
      int bottom = known ? floor : this.lowest(at, floor, topY, tall);
      int limit = known ? south : Math.min(half, bottom > floor ? NOTHING : topY - BLIND);
      int y = topY - 1;
      boolean open = false;
      int last = -1;
      if (deep > 0 && this.cover[at] > 0) {
         int weed = 0;
         while (weed < deep - 1 && (this.lookDown(at, topY + 1 + weed, floor, tall) & (Look.WATER | Look.COVER)) == (Look.WATER | Look.COVER)) {
            weed++;
         }

         if (weed > 0) {
            this.run(Sides.WEED, Math.min(255, weed));
         }
      }

      if (this.clearY[at] > this.height[at] + (deep > 0 ? 1 : 0)) {
         int rise = Math.min(255, this.clearY[at] - topY);
         this.run(Sides.RISE, rise);
         y = topY + rise;
         open = true;
      } else if (y < limit) {
         return (short)(topY + 1);
      }

      int lowestOpen = topY + 1;
      int from = this.runCount;
      int opaque = -1;
      for (; y >= bottom; y--) {
         if (y == topY) {
            last = -1;
            open = false;
            continue;
         }

         if (y < topY && y < limit && !open) {
            break;
         }

         int e = this.colourNumber(this.lookDown(at, y, floor, tall));
         boolean through = e == Sides.GAP || (this.runColours[e] & Sides.CLEAR) != 0;
         if (through && !known && !open && y < topY - BLIND_GAP && y < half) {
            if (opaque < 0) {
               break;
            }

            e = opaque;
            through = false;
         }

         if (through) {
            if (known && y < limit - FALL && y < topY) {
               break;
            }

            lowestOpen = Math.min(lowestOpen, y);
         } else {
            opaque = e;
         }

         open = through;
         if (e == last && (this.runs[this.runCount - 1] >> 8 & 255) != 255) {
            this.runs[this.runCount - 1] += 256;
         } else if (this.runCount - from < 200) {
            this.run(e, 1);
         } else {
            break;
         }

         last = e;
      }

      if ((known || open || bottom > floor) && y < bottom) {
         this.run(Sides.GAP, 0);
         return NOTHING;
      }

      return (short)lowestOpen;
   }

   private int lowest(int column, int floor, int top, int tall) {
      int y = floor;
      while (y < top && this.lookDown(column, y, floor, tall) == 0L) {
         y++;
      }

      return y;
   }

   private void run(int number, int length) {
      if (this.runCount == this.runs.length) {
         this.runs = Arrays.copyOf(this.runs, this.runCount * 2);
      }

      this.runs[this.runCount++] = (short)(number | length << 8);
   }

   private long lookDown(int column, int y, int floor, int tall) {
      if (this.blocks != null) {
         return this.blocks.look(column, y);
      }

      int up = y - floor;
      ChunkDecoder.Section s = up < 0 || up >= tall ? null : this.byY[up >> 4];
      return s == null ? 0L : this.lookAt(s, (up & 15) << 8 | column);
   }

   private int colourNumber(long look) {
      if (look == 0L || (look & (Look.COVER | Look.WATER)) == Look.COVER) {
         return Sides.GAP;
      }

      if (Look.is(look, Look.WATER)) {
         look = Look.WATER;
      }

      if (this.lastColour < this.colourCount && this.colourLooks[this.lastColour] == look) {
         return this.lastColour;
      }

      for (int i = 1; i < this.colourCount; i++) {
         if (this.colourLooks[i] == look) {
            this.lastColour = i;
            return i;
         }
      }

      int colour = look == Look.WATER ? Sides.WATER
         : Surface.top(look) | (Look.is(look, Look.CLEAR) && Look.emission(look) < 10 ? Sides.CLEAR : 0);
      if (this.colourCount > Sides.MOST) {
         return Sides.MOST;
      }

      this.colourLooks[this.colourCount] = look;
      this.runColours[this.colourCount] = colour;
      return this.colourCount++;
   }

   private void finish(List<ChunkDecoder.Section> sections, int at, int x, int z, int topY, long coverLook, boolean above, int level) {
      if (coverLook != 0L) {
         this.cover[at] = Surface.cover(coverLook, above);
      }

      this.biome[at] = this.biomeIdAt(sections, x, topY, z);
      if (this.night) {
         this.light[at] = Surface.light(this.blockLightAt(x, topY + 1, z), level);
      }
   }

   private int[] oldBiomes;

   private void readOldBiomes(Map<String, Object> level) {
      this.oldBiomes = null;
      Object b = level.get("Biomes");
      if (b instanceof int[] ints) {
         this.oldBiomes = ints;
      } else if (b instanceof byte[] bytes) {
         int[] numbers = new int[bytes.length];
         for (int i = 0; i < bytes.length; i++) {
            numbers[i] = bytes[i] & 255;
         }

         this.oldBiomes = numbers;
      }
   }

   private short oldBiome(int x, int y, int z) {
      int[] numbers = this.oldBiomes;
      if (numbers == null) {
         return -1;
      }

      int n;
      if (numbers.length == 256) {
         n = numbers[z * 16 + x];
      } else if (numbers.length == 1024) {
         n = numbers[(Math.max(0, Math.min(255, y)) >> 2) * 16 + (z >> 2) * 4 + (x >> 2)];
      } else {
         return -1;
      }

      String name = RuleIds.legacyBiome(n);
      return name == null ? -1 : BiomeIndex.of(name);
   }

   private short biomeIdAt(List<ChunkDecoder.Section> sections, int x, int y, int z) {
      if (!this.biomesKept) {
         return this.oldBiome(x, y, z);
      }

      int sy = Math.floorDiv(y, 16);
      ChunkDecoder.Section best = this.at(sy);
      if (best == null || best.biomeIds == null) {
         best = null;
         for (ChunkDecoder.Section s : sections) {
            if (s.biomeIds != null && (best == null || Math.abs(s.y - sy) < Math.abs(best.y - sy))) {
               best = s;
            }
         }
      }

      int ly = best.y == sy ? y & 15 : best.y < sy ? 15 : 0;
      int cell = (ly >> 2) << 4 | (z >> 2) << 2 | x >> 2;
      int p = 0;
      if (best.biomeData != null && best.biomeBits > 0) {
         int per = 64 / best.biomeBits;
         long word = best.biomeData[Math.min(best.biomeData.length - 1, cell / per)];
         p = (int)(word >>> cell % per * best.biomeBits & (1L << best.biomeBits) - 1L);
      }

      return p < best.biomeIds.length ? best.biomeIds[p] : -1;
   }

   private int blockLightAt(int x, int y, int z) {
      ChunkDecoder.Section s = this.at(Math.floorDiv(y, 16));
      return s == null || s.blockLight == null ? 0 : nibble(s.blockLight, (y & 15) << 8 | z << 4 | x);
   }

   private static int levelAt(ChunkDecoder.Section s, int index) {
      int level;
      if (s.blocks != null) {
         level = s.meta == null ? 0 : nibble(s.meta, index);
      } else {
         int p = s.levels == null ? 0 : get(s, index);
         level = s.levels == null || p >= s.levels.length ? 0 : s.levels[p];
      }

      return level > 7 ? 0 : level;
   }

   private long lookAt(ChunkDecoder.Section s, int index) {
      if (s.blocks != null) {
         int id = s.blocks[index] & 255;
         if (s.add != null) {
            id |= nibble(s.add, index) << 8;
         }

         if (id == 0) {
            return 0L;
         }

         return this.legacyLook(id, s.meta == null ? 0 : nibble(s.meta, index));
      }

      int p = get(s, index);
      return s.looks == null || p >= s.looks.length ? 0L : s.looks[p];
   }

   private long legacyLook(int id, int data) {
      if (this.legacyLooks == null) {
         this.legacyLooks = new long[65536];
         Arrays.fill(this.legacyLooks, -1L);
      }

      int key = (id & 4095) << 4 | data & 15;
      long v = this.legacyLooks[key];
      if (v == -1L) {
         String name = BlockColours.legacyName(id, data);
         v = name == null ? Look.fromColour("legacy:" + id, BlockColours.neutral("legacy:" + id)) : this.lookOf(name);
         this.legacyLooks[key] = v;
      }

      return v;
   }

   private long lookOf(String name) {
      Long v = this.looks.get(name);
      if (v == null) {
         v = this.colours.look(name);
         this.looks.put(name, v);
      }

      return v;
   }

   private int caveStart(List<ChunkDecoder.Section> sections, int x, int z) {
      if (this.caveRoof < 0) {
         return this.caveY;
      }

      int y = this.caveY;
      int roof = this.caveY - this.caveRoof;
      while (y > roof && this.solid(sections, x, y, z)) {
         y--;
      }

      return this.solid(sections, x, y, z) ? Integer.MIN_VALUE : y;
   }

   private boolean solid(List<ChunkDecoder.Section> sections, int x, int y, int z) {
      int sy = Math.floorDiv(y, 16);
      for (ChunkDecoder.Section s : sections) {
         if (s.y != sy) {
            continue;
         }

         int index = (y & 15) << 8 | z << 4 | x;
         if (s.blocks != null) {
            int id = s.blocks[index] & 255;
            if (s.add != null) {
               id |= nibble(s.add, index) << 8;
            }

            if (id == 0) {
               return false;
            }

            String name = BlockColours.legacyName(id, s.meta == null ? 0 : nibble(s.meta, index));
            return name == null || this.solid(name);
         }

         int p = get(s, index);
         return p < s.solid.length && s.solid[p];
      }

      return false;
   }

   private static int nibble(byte[] a, int index) {
      int b = a[index >> 1] & 255;
      return (index & 1) == 0 ? b & 15 : b >> 4;
   }

   private static int get(ChunkDecoder.Section s, int index) {
      if (s.data == null) {
         return 0;
      }

      long mask = (1L << s.bits) - 1L;
      if (s.aligned) {
         return (int)(s.data[index / s.perWord] >>> index % s.perWord * s.bits & mask);
      }

      int bit = index * s.bits;
      int word = bit >>> 6;
      int off = bit & 63;
      long v = s.data[word] >>> off;
      if (off + s.bits > 64) {
         v |= s.data[word + 1] << 64 - off;
      }

      return (int)(v & mask);
   }

   private boolean solid(String name) {
      Boolean v = this.solids.get(name);
      if (v == null) {
         boolean wet = name.equals("minecraft:water")
            || name.equals("minecraft:flowing_water")
            || name.equals("minecraft:bubble_column")
            || name.endsWith("seagrass")
            || name.equals("minecraft:kelp")
            || name.equals("minecraft:kelp_plant");
         v = !wet && this.colours.colour(name) != 0;
         this.solids.put(name, v);
      }

      return v;
   }

   static String blockName(Object entry) {
      if (entry instanceof String s) {
         return s;
      } else if (entry instanceof Map<?, ?> m) {
         Object v = m.get("Name");
         if (!(v instanceof String)) {
            v = m.get("id");
         }

         if (!(v instanceof String)) {
            v = m.get("");
         }

         return v instanceof String s ? s : null;
      } else {
         return null;
      }
   }

   private static String level(Object entry) {
      Map<String, Object> m = Nbt.map(entry, "Properties");
      return Nbt.string(m == null ? Nbt.map(entry, "properties") : m, "level");
   }

   private ChunkDecoder.Section section(Object o, int dataVersion) {
      if (!(o instanceof Map)) {
         return null;
      }

      ChunkDecoder.Section s = new ChunkDecoder.Section();
      s.y = (int)Nbt.number(o, "Y", 0L);
      if (this.night && ((Map)o).get("BlockLight") instanceof byte[] light && light.length >= 2048) {
         s.blockLight = light;
      }

      Map<String, Object> b = Nbt.map(o, "biomes");
      List<Object> names = b == null ? null : Nbt.list(b, "palette");
      if (names != null && !names.isEmpty()) {
         s.biomeIds = new short[names.size()];
         for (int i = 0; i < names.size(); i++) {
            s.biomeIds[i] = names.get(i) instanceof String id ? BiomeIndex.of(id) : -1;
         }

         if (b.get("data") instanceof long[] words && words.length > 0) {
            s.biomeData = words;
            s.biomeBits = Math.max(1, 32 - Integer.numberOfLeadingZeros(names.size() - 1));
         }
      }

      if (((Map)o).get("Blocks") instanceof byte[] blocks) {
         if (blocks.length < 4096) {
            return null;
         }

         s.blocks = blocks;
         s.add = ((Map)o).get("Add") instanceof byte[] a && a.length >= 2048 ? a : null;
         s.meta = ((Map)o).get("Data") instanceof byte[] d && d.length >= 2048 ? d : null;
         return s;
      } else {
         Map<String, Object> states = Nbt.map(o, "block_states");
         List<Object> palette;
         Object data;
         if (states != null) {
            palette = Nbt.list(states, "palette");
            data = states.get("data");
         } else {
            palette = Nbt.list(o, "Palette");
            data = ((Map)o).get("BlockStates");
         }

         if (palette != null && !palette.isEmpty()) {
            int n = palette.size();
            boolean caves = this.caveY != Integer.MIN_VALUE;
            s.solid = new boolean[n];
            s.looks = new long[n];

            boolean any = false;

            for (int i = 0; i < n; i++) {
               String name = blockName(palette.get(i));
               if (name != null) {
                  s.solid[i] = caves && this.solid(name);
                  s.looks[i] = this.lookOf(name);
                  String level = this.night && Look.is(s.looks[i], Look.WATER) ? level(palette.get(i)) : null;
                  if (level != null && level.length() == 1 && level.charAt(0) > '0' && level.charAt(0) < '8') {
                     s.levels = s.levels == null ? new byte[n] : s.levels;
                     s.levels[i] = (byte)(level.charAt(0) - '0');
                  }

                  any |= s.solid[i] || s.looks[i] != 0L;
               }
            }

            if (!any) {
               return null;
            }

            if (data instanceof long[] words && words.length != 0) {
               int[] packing = packing(n, words.length, dataVersion);
               if (packing == null) {
                  return null;
               }

               s.bits = packing[0];
               s.aligned = packing[1] != 0;
               s.perWord = 64 / s.bits;
               s.data = words;
               return s;
            } else {
               return n == 1 ? s : null;
            }
         } else {
            return null;
         }
      }
   }

   static int[] packing(int paletteSize, int words, int dataVersion) {
      int need = Math.max(4, 32 - Integer.numberOfLeadingZeros(paletteSize - 1));
      int alignedLength = (4096 + 64 / need - 1) / (64 / need);
      int runOnLength = 64 * need;
      if (words == alignedLength && !(alignedLength == runOnLength && dataVersion < 2529 && 64 % need != 0)) {
         return new int[]{need, 1};
      }

      if (words == runOnLength) {
         return new int[]{need, 0};
      }

      if (dataVersion > 0 && dataVersion < 2529 && words % 64 == 0 && words / 64 >= need && words / 64 <= 32) {
         return new int[]{words / 64, 0};
      }

      for (int b = need; b <= 32; b++) {
         if ((4096 + 64 / b - 1) / (64 / b) == words) {
            return new int[]{b, 1};
         }
      }

      return null;
   }

   static int unpack(long[] data, int bits, boolean aligned, int index) {
      long mask = (1L << bits) - 1L;
      if (aligned) {
         int perWord = 64 / bits;
         return (int)(data[index / perWord] >>> index % perWord * bits & mask);
      }

      int bit = index * bits;
      int word = bit >>> 6;
      int off = bit & 63;
      long v = data[word] >>> off;
      if (off + bits > 64) {
         v |= data[word + 1] << 64 - off;
      }

      return (int)(v & mask);
   }

   private static int[] surface(Map<String, Object> level, List<ChunkDecoder.Section> sections) {
      Map<String, Object> maps = Nbt.map(level, "Heightmaps");
      if (!((maps == null ? null : maps.get("WORLD_SURFACE")) instanceof long[] words)) {
         return null;
      } else {
         int lowest = sections.get(sections.size() - 1).y * 16;
         int minY = Nbt.has(level, "yPos") ? (int)Nbt.number(level, "yPos", 0L) * 16 : Math.min(0, lowest);
         int ceiling = sections.get(0).y * 16 + 15;
         boolean aligned;
         if (words.length == 37) {
            aligned = true;
         } else {
            if (words.length != 36) {
               return null;
            }

            aligned = false;
         }

         int[] out = new int[256];

         for (int i = 0; i < 256; i++) {
            int value;
            if (aligned) {
               value = (int)(words[i / 7] >>> i % 7 * 9 & 511L);
            } else {
               int bit = i * 9;
               int off = bit & 63;
               long w = words[bit >>> 6] >>> off;
               if (off + 9 > 64) {
                  w |= words[(bit >>> 6) + 1] << 64 - off;
               }

               value = (int)(w & 511L);
            }

            int y = value - 1 + minY;
            out[i] = value > 0 && y <= ceiling ? y : Integer.MAX_VALUE;
         }

         return out;
      }
   }

   static {
      HashSet<String> s = new HashSet<>(SKIP);
      s.addAll(Set.of("block_states", "BlockStates", "Palette", "Blocks", "Add", "Data", "Heightmaps"));
      SKIP_BLOCKS = Set.copyOf(s);
      HashSet<String> b = new HashSet<>(SKIP);
      b.remove("biomes");
      b.remove("Biomes");
      SKIP_BUT_BIOMES = Set.copyOf(b);
      b.remove("BlockLight");
      SKIP_BUT_BIOMES_AND_LIGHT = Set.copyOf(b);
   }

   public record Facts(
      int chunkX, int chunkZ, int dataVersion, String status, boolean fullyGenerated, long inhabitedTicks, int sections, int blockEntities, int entities
   ) {
   }

   private static final class Section {
      int y;
      boolean[] solid;
      long[] data;
      int bits;
      int perWord;
      boolean aligned;
      byte[] blocks;
      byte[] add;
      byte[] meta;
      short[] biomeIds;
      long[] looks;
      byte[] levels;
      byte[] blockLight;
      long[] biomeData;
      int biomeBits;
   }
}
