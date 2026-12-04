package dev.chunkatlas.engine;

import java.util.List;
import java.util.Map;

final class LabRoof {
   private static final int FROM = 79;
   private static final int LEAST = 6;

   private LabRoof() {
   }

   static void takeOff(Map<String, Object> root) {
      int version = (int)Nbt.number(root, "DataVersion", 0L);
      Map<String, Object> level = Nbt.map(root, "Level") == null ? root : Nbt.map(root, "Level");
      List<Object> sections = Nbt.list(level, "sections") == null ? Nbt.list(level, "Sections") : Nbt.list(level, "sections");
      int[][] blocks = new int[16][];
      for (Object o : sections == null ? List.of() : sections) {
         int y = (int)Nbt.number(o, "Y", 0L);
         List<Object> palette = palette(o);
         if (y >= 0 && y < 16 && palette != null && !palette.isEmpty()) {
            blocks[y] = blocks(o, palette, version);
         }
      }

      for (int i = 0; i < 256; i++) {
         int y = FROM;
         while (y >= 0 && blocks[y >> 4] != null && blocks[y >> 4][(y & 15) << 8 | i] >= 0) {
            y--;
         }

         for (int up = 255; up > (y >= LEAST ? y : FROM); up--) {
            if (blocks[up >> 4] != null) {
               blocks[up >> 4][(up & 15) << 8 | i] = -1;
            }
         }
      }

      for (Object o : sections == null ? List.of() : sections) {
         int y = (int)Nbt.number(o, "Y", 0L);
         if (y >= 0 && y < 16 && blocks[y] != null) {
            write(o, blocks[y]);
         }
      }
   }

   private static List<Object> palette(Object section) {
      Map<String, Object> states = Nbt.map(section, "block_states");
      return states == null ? Nbt.list(section, "Palette") : Nbt.list(states, "palette");
   }

   private static int[] blocks(Object section, List<Object> palette, int version) {
      Map<String, Object> states = Nbt.map(section, "block_states");
      Object data = states == null ? ((Map<?, ?>)section).get("BlockStates") : states.get("data");
      long[] words = data instanceof long[] w && w.length > 0 ? w : null;
      int[] packing = words == null ? null : ChunkDecoder.packing(palette.size(), words.length, version);
      int[] out = new int[4096];
      for (int i = 0; i < 4096; i++) {
         int p = packing == null ? 0 : ChunkDecoder.unpack(words, packing[0], packing[1] != 0, i);
         String name = ChunkDecoder.blockName(palette.get(Math.min(p, palette.size() - 1)));
         out[i] = name == null || name.endsWith(":air") || name.endsWith("_air") ? -1 : p;
      }

      return out;
   }

   @SuppressWarnings("unchecked")
   private static void write(Object section, int[] blocks) {
      List<Object> palette = palette(section);
      int air = palette.size();
      palette.add(Map.of("Name", "minecraft:air"));
      int bits = Math.max(4, 32 - Integer.numberOfLeadingZeros(air));
      int each = 64 / bits;
      long[] words = new long[(4096 + each - 1) / each];
      for (int i = 0; i < 4096; i++) {
         words[i / each] |= (long)(blocks[i] < 0 ? air : blocks[i]) << i % each * bits;
      }

      Map<String, Object> states = Nbt.map(section, "block_states");
      if (states == null) {
         ((Map<String, Object>)section).put("BlockStates", words);
      } else {
         states.put("data", words);
      }
   }
}
