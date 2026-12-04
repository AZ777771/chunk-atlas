package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public record ChunkFilter(List<ChunkFilter.Condition> conditions, boolean matchAll, int inhabitedBelow, int buffer, List<ChunkFilter.GroupMode> groupModes) {
   public static final int MAX_CONDITIONS = 12;
   private static final String FORMAT = "f1";
   private static final long MAX_VALUE = 1_000_000_000L;
   private static final long TICKS_PER_MINUTE = 1200L;
   private static final long SECONDS_PER_DAY = 86400L;

   public ChunkFilter {
      List<ChunkFilter.Condition> list = conditions == null ? List.of() : conditions;
      conditions = List.copyOf(list.size() > MAX_CONDITIONS ? list.subList(0, MAX_CONDITIONS) : list);
      inhabitedBelow = Math.max(0, inhabitedBelow);
      buffer = Math.max(0, Math.min(64, buffer));
      groupModes = groupModes == null ? List.of() : List.copyOf(groupModes);
   }

   public ChunkFilter(List<ChunkFilter.Condition> conditions, boolean matchAll, int inhabitedBelow, int buffer) {
      this(conditions, matchAll, inhabitedBelow, buffer, List.of());
   }

   public ChunkFilter(List<ChunkFilter.Condition> conditions, boolean matchAll) {
      this(conditions, matchAll, 0, 0);
   }

   public static ChunkFilter empty() {
      return new ChunkFilter(List.of(), true);
   }

   public boolean isEmpty() {
      return this.conditions.isEmpty() && this.inhabitedBelow == 0;
   }

   public ChunkFilter withConditions(List<ChunkFilter.Condition> list) {
      return new ChunkFilter(list, this.matchAll, this.inhabitedBelow, this.buffer, this.groupModes);
   }

   public ChunkFilter withMatchAll(boolean all) {
      return new ChunkFilter(this.conditions, all, this.inhabitedBelow, this.buffer, this.groupModes);
   }

   public ChunkFilter withBuffer(int chunks) {
      return new ChunkFilter(this.conditions, this.matchAll, this.inhabitedBelow, chunks, this.groupModes);
   }

   public ChunkFilter withGroupModes(List<ChunkFilter.GroupMode> modes) {
      return new ChunkFilter(this.conditions, this.matchAll, this.inhabitedBelow, this.buffer, modes);
   }

   public ChunkFilter.GroupMode groupMode(int group) {
      return group >= 1 && group <= this.groupModes.size() ? this.groupModes.get(group - 1) : ChunkFilter.GroupMode.ANY;
   }

   public ChunkRule gate() {
      return this.inhabitedBelow == 0 ? null : ChunkRule.inhabitedAtMost(this.inhabitedBelow * TICKS_PER_MINUTE - 1L);
   }

   public List<Integer> groups() {
      List<Integer> out = new ArrayList<>();
      for (ChunkFilter.Condition c : this.conditions) {
         if (c.group() > 0 && !out.contains(c.group())) {
            out.add(c.group());
         }
      }

      return out;
   }

   public boolean deep() {
      return this.conditions.stream().anyMatch(ChunkFilter.Condition::deep);
   }

   public ChunkRule toRule(ChunkFilter.Context ctx) {
      ChunkRule gate = this.gate();
      if (this.conditions.isEmpty()) {
         return gate == null ? ChunkRule.none() : gate;
      }

      ChunkRule rule = this.tree(ctx).rule(ChunkFilter.Mode.SURE);
      return gate == null ? rule : ChunkRule.all(List.of(rule, gate));
   }

   public ChunkFilter.Search toSearch(ChunkFilter.Context ctx) {
      boolean blocks = this.conditions.stream().anyMatch(c -> c.field() == ChunkFilter.Field.BLOCK);
      boolean biomes = this.conditions.stream().anyMatch(c -> c.field() == ChunkFilter.Field.BIOME);
      boolean structures = this.conditions.stream().anyMatch(c -> c.field() == ChunkFilter.Field.STRUCTURE);
      boolean entities = this.conditions.stream().anyMatch(c -> c.field() == ChunkFilter.Field.MOBS && c.deep());
      Set<String> tags = new HashSet<>();
      for (ChunkFilter.Condition c : this.conditions) {
         if (c.field() == ChunkFilter.Field.NBT) {
            tags.addAll(ChunkTags.split(c.id()));
         }
      }

      return new ChunkFilter.Search(this.tree(ctx), new ChunkContents.Need(blocks, biomes, structures, entities, tags));
   }

   private ChunkFilter.Node tree(ChunkFilter.Context ctx) {
      Map<Integer, ChunkFilter.Node> groups = new LinkedHashMap<>();
      List<ChunkFilter.Node> top = new ArrayList<>();
      for (ChunkFilter.Condition c : this.conditions) {
         ChunkFilter.Node leaf = ChunkFilter.Node.leaf(c, c.deep() ? null : c.toRule(ctx));
         if (c.group() == 0) {
            top.add(leaf);
         } else {
            groups.computeIfAbsent(c.group(), k -> {
               ChunkFilter.Node group = ChunkFilter.Node.branch(this.groupMode(c.group()));
               top.add(group);
               return group;
            }).kids.add(leaf);
         }
      }

      ChunkFilter.Node root = ChunkFilter.Node.branch(this.matchAll ? ChunkFilter.GroupMode.ALL : ChunkFilter.GroupMode.ANY);
      root.kids.addAll(top);
      return root;
   }

   private enum Mode {
      MAYBE,
      SURE,
      FULL;
   }

   private static final int YES = 1;
   private static final int NO = 2;
   private static final int UNKNOWN = 4;

   private static final class Node {
      final ChunkFilter.Condition cond;
      final ChunkRule quick;
      final ChunkFilter.GroupMode kind;
      final List<ChunkFilter.Node> kids = new ArrayList<>();

      private Node(ChunkFilter.Condition cond, ChunkRule quick, ChunkFilter.GroupMode kind) {
         this.cond = cond;
         this.quick = quick;
         this.kind = kind;
      }

      static ChunkFilter.Node leaf(ChunkFilter.Condition c, ChunkRule quick) {
         return new ChunkFilter.Node(c, quick, ChunkFilter.GroupMode.ALL);
      }

      static ChunkFilter.Node branch(ChunkFilter.GroupMode kind) {
         return new ChunkFilter.Node(null, null, kind);
      }

      int eval(ChunkFilter.Mode mode, ChunkContents c, int x, int z, RegionFacts f, int i) {
         if (this.cond != null) {
            if (this.quick != null) {
               return !this.quick.known(x, z, f, i) ? UNKNOWN : this.quick.matches(x, z, f, i) ? YES : NO;
            }

            if (mode != ChunkFilter.Mode.FULL) {
               return YES | NO | UNKNOWN;
            }

            return c == null || c.tooOld() ? UNKNOWN : this.cond.answer(c);
         }

         boolean all = this.kind == ChunkFilter.GroupMode.ALL;
         boolean yes = all;
         boolean no = !all;
         boolean noOrUnknown = true;
         boolean yesOrUnknown = true;
         boolean unknown = false;
         for (ChunkFilter.Node k : this.kids) {
            int m = k.eval(mode, c, x, z, f, i);
            if (all) {
               no |= (m & NO) != 0;
               yes &= (m & YES) != 0;
               yesOrUnknown &= (m & (YES | UNKNOWN)) != 0;
               unknown |= (m & UNKNOWN) != 0;
            } else {
               yes |= (m & YES) != 0;
               no &= (m & NO) != 0;
               noOrUnknown &= (m & (NO | UNKNOWN)) != 0;
               unknown |= (m & UNKNOWN) != 0;
            }
         }

         int out = (yes ? YES : 0) | (no ? NO : 0) | (unknown && (all ? yesOrUnknown : noOrUnknown) ? UNKNOWN : 0);
         if (this.kind == ChunkFilter.GroupMode.NONE) {
            return ((out & YES) != 0 ? NO : 0) | ((out & NO) != 0 ? YES : 0) | (out & UNKNOWN);
         }

         return out;
      }

      boolean needsFacts() {
         if (this.cond != null) {
            return this.quick != null && this.quick.needsFacts();
         }

         return this.kids.stream().anyMatch(ChunkFilter.Node::needsFacts);
      }

      boolean deep() {
         return this.cond != null ? this.quick == null : this.kids.stream().anyMatch(ChunkFilter.Node::deep);
      }

      ChunkRule rule(ChunkFilter.Mode mode) {
         boolean facts = this.needsFacts();
         return new ChunkRule() {
            @Override
            public boolean matches(int x, int z, RegionFacts f, int i) {
               int answers = ChunkFilter.Node.this.eval(mode, null, x, z, f, i);
               return mode == ChunkFilter.Mode.MAYBE ? (answers & YES) != 0 : answers == YES;
            }

            @Override
            public boolean needsFacts() {
               return facts;
            }
         };
      }
   }

   public static final class Search {
      private final ChunkFilter.Node root;
      private final ChunkContents.Need need;

      private Search(ChunkFilter.Node root, ChunkContents.Need need) {
         this.root = root;
         this.need = need;
      }

      public ChunkRule maybe() {
         return this.root.rule(ChunkFilter.Mode.MAYBE);
      }

      public ChunkRule sure() {
         return this.root.rule(ChunkFilter.Mode.SURE);
      }

      public boolean needsFacts() {
         return this.root.needsFacts();
      }

      public boolean deep() {
         return this.root.deep();
      }

      public ChunkContents.Need need() {
         return this.need;
      }

      public boolean matches(ChunkContents c, int x, int z, RegionFacts facts, int i) {
         return this.root.eval(ChunkFilter.Mode.FULL, c, x, z, facts, i) == YES;
      }
   }

   public static boolean replacedByQuick(ChunkFilter.Condition pick, ChunkFilter.Field field, String id) {
      return field == pick.field() && id.equals(pick.id());
   }

   public static String opKey(ChunkFilter.Field field, ChunkFilter.Op op) {
      return field.deep() ? "chunkatlas.rules.op." + field.key() + "." + op.key() : "chunkatlas.filter.op." + op.key();
   }

   public static String opLongKey(ChunkFilter.Field field, ChunkFilter.Op op) {
      return field.deep() ? "chunkatlas.rules.op." + field.key() + "." + op.key() : "chunkatlas.filter.op." + op.key() + ".long";
   }

   public String encode() {
      StringBuilder sb = new StringBuilder(FORMAT).append(';').append(this.matchAll ? "all" : "any");
      if (this.inhabitedBelow > 0) {
         sb.append(";below=").append(this.inhabitedBelow);
      }

      if (this.buffer > 0) {
         sb.append(";buffer=").append(this.buffer);
      }

      int group = 0;
      for (ChunkFilter.Condition c : this.conditions) {
         if (c.group() != group) {
            group = c.group();
            sb.append(";group=").append(group);
         }

         sb.append(';');
         if (!c.raw().isEmpty()) {
            sb.append(c.raw());
            continue;
         }

         ChunkFilter.GroupMode mode = this.groupMode(group);
         if (group > 0 && mode != ChunkFilter.GroupMode.ANY) {
            sb.append(mode.name()).append('~');
         }

         sb.append(c.field().name()).append(':').append(c.op().name()).append(':').append(c.value());
         if (c.field() == ChunkFilter.Field.NBT) {
            sb.append(':').append(escape(c.id())).append('=').append(escape(c.text()));
         } else if (c.deep()) {
            sb.append(':').append(c.id());
         }
      }

      return sb.toString();
   }

   private static String escape(String s) {
      return s.replace("%", "%25").replace(";", "%3B").replace("=", "%3D");
   }

   private static String unescape(String s) {
      return s.replace("%3B", ";").replace("%3D", "=").replace("%25", "%");
   }

   public static ChunkFilter decode(String text) {
      if (text == null || text.isBlank()) {
         return empty();
      }

      String[] parts = text.trim().split(";");
      if (parts.length < 2 || !parts[0].equals(FORMAT)) {
         return empty();
      }

      boolean all = !parts[1].equals("any");
      List<ChunkFilter.Condition> list = new ArrayList<>();
      int below = 0;
      int buffer = 0;
      int group = 0;
      Map<Integer, ChunkFilter.GroupMode> modes = new LinkedHashMap<>();

      for (int n = 2; n < parts.length && list.size() < MAX_CONDITIONS; n++) {
         try {
            if (parts[n].startsWith("below=")) {
               below = Integer.parseInt(parts[n].substring(6));
               continue;
            } else if (parts[n].startsWith("buffer=")) {
               buffer = Integer.parseInt(parts[n].substring(7));
               continue;
            } else if (parts[n].startsWith("group=")) {
               group = Math.max(0, Integer.parseInt(parts[n].substring(6)));
               continue;
            }
         } catch (NumberFormatException e) {
            continue;
         }

         String part = parts[n];
         ChunkFilter.GroupMode mode = ChunkFilter.GroupMode.ANY;
         for (ChunkFilter.GroupMode m : ChunkFilter.GroupMode.values()) {
            if (m != ChunkFilter.GroupMode.ANY && part.startsWith(m.name() + "~")) {
               mode = m;
               part = part.substring(m.name().length() + 1);
            }
         }

         if (parts[n].isBlank()) {
            continue;
         }

         String[] f = part.split(":", 4);
         boolean read = false;
         if (f.length == 3 || f.length == 4) {
            try {
               if (f[0].equals("ENTITY") && f.length == 4) {
                  long n2 = Long.parseLong(f[2]);
                  ChunkFilter.Op old = ChunkFilter.Op.valueOf(f[1]);
                  boolean lacks = old == ChunkFilter.Op.LACKS;
                  list.add(new ChunkFilter.Condition(
                     ChunkFilter.Field.MOBS, lacks ? ChunkFilter.Op.AT_MOST : ChunkFilter.Op.AT_LEAST, lacks ? 0L : old == ChunkFilter.Op.AT_LEAST ? n2 : 1L, f[3], group
                  ));
                  read = true;
                  if (group > 0 && mode != ChunkFilter.GroupMode.ANY) {
                     modes.put(group, mode);
                  }

                  continue;
               }

               ChunkFilter.Field field = ChunkFilter.Field.valueOf(f[0]);
               if (field == ChunkFilter.Field.NBT && f.length == 4) {
                  int eq = f[3].indexOf('=');
                  if (eq >= 0) {
                     list.add(new ChunkFilter.Condition(field, ChunkFilter.Op.valueOf(f[1]), 0L, unescape(f[3].substring(0, eq)), group, unescape(f[3].substring(eq + 1))));
                  } else {
                     list.add(new ChunkFilter.Condition(field, ChunkFilter.Op.valueOf(f[1]), 0L, "", group));
                  }
               } else if (field == ChunkFilter.Field.NBT) {
                  list.add(new ChunkFilter.Condition(field, ChunkFilter.Op.valueOf(f[1]), 0L, "", group));
               } else if (field.deep() == (f.length == 4) || field == ChunkFilter.Field.MOBS) {
                  list.add(new ChunkFilter.Condition(field, ChunkFilter.Op.valueOf(f[1]), Long.parseLong(f[2]), f.length == 4 ? f[3] : "", group));
               } else {
                  throw new IllegalArgumentException();
               }

               read = true;
               if (group > 0 && mode != ChunkFilter.GroupMode.ANY) {
                  modes.put(group, mode);
               }
            } catch (IllegalArgumentException ignored) {
            }
         }

         if (!read) {
            list.add(ChunkFilter.Condition.unreadable(parts[n], group));
            if (group > 0 && mode != ChunkFilter.GroupMode.ANY) {
               modes.put(group, mode);
            }
         }
      }

      int top = modes.keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
      List<ChunkFilter.GroupMode> byGroup = new ArrayList<>();
      for (int g = 1; g <= top; g++) {
         byGroup.add(modes.getOrDefault(g, ChunkFilter.GroupMode.ANY));
      }

      return new ChunkFilter(list, all, below, buffer, byGroup);
   }

   private static String number(long n) {
      return String.format(Locale.ROOT, "%,d", n);
   }

   private static double distance(int chunkX, int chunkZ, double blockX, double blockZ) {
      double dx = Math.max(Math.max(chunkX * 16.0 - blockX, blockX - (chunkX * 16.0 + 16.0)), 0.0);
      double dz = Math.max(Math.max(chunkZ * 16.0 - blockZ, blockZ - (chunkZ * 16.0 + 16.0)), 0.0);
      return Math.sqrt(dx * dx + dz * dz);
   }

   private static boolean compare(ChunkFilter.Op op, long a, long v) {
      return switch (op) {
         case EQUALS -> a == v;
         case NOT_EQUALS -> a != v;
         case LESS -> a < v;
         case AT_MOST -> a <= v;
         case MORE -> a > v;
         case AT_LEAST -> a >= v;
         default -> false;
      };
   }

   private static boolean compareScaled(ChunkFilter.Op op, long fine, long v, long perUnit) {
      return op == ChunkFilter.Op.EQUALS || op == ChunkFilter.Op.NOT_EQUALS ? compare(op, fine / perUnit, v) : compare(op, fine, v * perUnit);
   }

   private static boolean compare(ChunkFilter.Op op, double a, long v) {
      return switch (op) {
         case EQUALS -> (long)Math.floor(a) == v;
         case NOT_EQUALS -> (long)Math.floor(a) != v;
         case LESS -> a < v;
         case AT_MOST -> a <= v;
         case MORE -> a > v;
         case AT_LEAST -> a >= v;
         default -> false;
      };
   }

   public enum GroupMode {
      ANY,
      ALL,
      NONE;

      public String key() {
         return this.name().toLowerCase(Locale.ROOT);
      }
   }

   public enum Field {
      TIME_PLAYED("time_played", "minutes"),
      LAST_SAVED("last_saved", "days"),
      CHESTS("chests", ""),
      MOBS("mobs", ""),
      DISTANCE_SPAWN("distance_spawn", "blocks"),
      DISTANCE_PLAYER("distance_player", "blocks"),
      CHUNK_X("chunk_x", ""),
      CHUNK_Z("chunk_z", ""),
      NOT_FINISHED("not_finished", null),
      OLDER_VERSION("older_version", null),
      BLOCK("block", ""),
      BIOME("biome", ""),
      STRUCTURE("structure", ""),
      NBT("nbt", "");

      private static final List<ChunkFilter.Op> NUMBER_OPS = List.of(
         ChunkFilter.Op.EQUALS, ChunkFilter.Op.NOT_EQUALS, ChunkFilter.Op.LESS, ChunkFilter.Op.AT_MOST, ChunkFilter.Op.MORE, ChunkFilter.Op.AT_LEAST
      );
      private final String key;
      private final String unit;

      Field(String key, String unit) {
         this.key = key;
         this.unit = unit;
      }

      public String key() {
         return this.key;
      }

      public String langKey() {
         return (this.deep() ? "chunkatlas.rules.field." : "chunkatlas.filter.field.") + this.key;
      }

      public boolean deep() {
         return this == BLOCK || this == BIOME || this == STRUCTURE || this == NBT;
      }

      public boolean named() {
         return this == BLOCK || this == BIOME || this == STRUCTURE || this == MOBS;
      }

      public boolean signed() {
         return this == CHUNK_X || this == CHUNK_Z;
      }

      public boolean takesNumber(ChunkFilter.Op op) {
         return this == NBT ? false : this.deep() ? op == ChunkFilter.Op.AT_LEAST : !this.flag();
      }

      public boolean flag() {
         return this.unit == null;
      }

      public String unit() {
         return this.unit;
      }

      public List<ChunkFilter.Op> ops() {
         if (this == BLOCK) {
            return List.of(ChunkFilter.Op.HAS, ChunkFilter.Op.LACKS, ChunkFilter.Op.AT_LEAST);
         }

         if (this == NBT) {
            return List.of(ChunkFilter.Op.HAS, ChunkFilter.Op.LACKS, ChunkFilter.Op.EQUALS, ChunkFilter.Op.NOT_EQUALS, ChunkFilter.Op.LESS, ChunkFilter.Op.MORE);
         }

         if (this.deep()) {
            return List.of(ChunkFilter.Op.HAS, ChunkFilter.Op.LACKS);
         }

         return this.flag() ? List.of(ChunkFilter.Op.IS, ChunkFilter.Op.IS_NOT) : NUMBER_OPS;
      }

      public ChunkFilter.Op defaultOp() {
         return this == TIME_PLAYED ? ChunkFilter.Op.AT_MOST : this.flag() || this.deep() ? this.ops().get(0) : ChunkFilter.Op.AT_LEAST;
      }
   }

   public enum Op {
      AT_LEAST,
      AT_MOST,
      IS,
      IS_NOT,
      HAS,
      LACKS,
      EQUALS,
      NOT_EQUALS,
      LESS,
      MORE;

      public String key() {
         return this.name().toLowerCase(Locale.ROOT);
      }
   }

   public record Condition(ChunkFilter.Field field, ChunkFilter.Op op, long value, String id, int group, String text, String raw) {
      public Condition {
         if (field == null) {
            field = ChunkFilter.Field.TIME_PLAYED;
         }

         if (op == null || !field.ops().contains(op)) {
            op = field.ops().get(0);
         }

         value = !field.takesNumber(op) ? 0L : Math.max(field.signed() ? -MAX_VALUE : field.deep() ? 1L : 0L, Math.min(MAX_VALUE, value));
         id = field == ChunkFilter.Field.NBT ? ChunkTags.join(ChunkTags.split(id)) : field.named() ? RuleIds.normalize(id) : "";
         group = Math.max(0, group);
         text = field == ChunkFilter.Field.NBT && op != ChunkFilter.Op.HAS && op != ChunkFilter.Op.LACKS && text != null ? text : "";
         raw = raw == null || field != ChunkFilter.Field.NBT || !ChunkTags.split(id).isEmpty() ? "" : raw;
      }

      public Condition(ChunkFilter.Field field, ChunkFilter.Op op, long value, String id, int group, String text) {
         this(field, op, value, id, group, text, "");
      }

      public static ChunkFilter.Condition unreadable(String raw, int group) {
         return new ChunkFilter.Condition(ChunkFilter.Field.NBT, ChunkFilter.Op.HAS, 0L, "", group, "", raw);
      }

      public Condition(ChunkFilter.Field field, ChunkFilter.Op op, long value, String id, int group) {
         this(field, op, value, id, group, "");
      }

      public boolean deep() {
         return this.field.deep() || this.field == ChunkFilter.Field.MOBS && !this.id.isEmpty();
      }

      public Condition(ChunkFilter.Field field, ChunkFilter.Op op, long value, String id) {
         this(field, op, value, id, 0);
      }

      public Condition(ChunkFilter.Field field, ChunkFilter.Op op, long value) {
         this(field, op, value, "", 0);
      }

      public ChunkFilter.Condition withGroup(int g) {
         return new ChunkFilter.Condition(this.field, this.op, this.value, this.id, g, this.text, this.raw);
      }

      public Message describe() {
         if (this.field == ChunkFilter.Field.NBT) {
            String key = "chunkatlas.rules.say.nbt." + this.op.key();
            return this.op == ChunkFilter.Op.HAS || this.op == ChunkFilter.Op.LACKS ? Message.of(key, this.id) : Message.of(key, this.id, this.text);
         }

         if (this.field == ChunkFilter.Field.MOBS) {
            Message type = this.id.isEmpty() ? null : RuleIds.describe(this.id);
            boolean has = this.op == ChunkFilter.Op.AT_LEAST && this.value == 1L;
            boolean lacks = this.op == ChunkFilter.Op.AT_MOST && this.value == 0L && type != null;
            if (type == null) {
               return has ? Message.of("chunkatlas.filter.say.mobs.has") : Message.of("chunkatlas.filter.say.mobs." + this.op.key(), number(this.value));
            }

            return has || lacks ? Message.of("chunkatlas.rules.say.mobs." + (has ? "has" : "lacks"), type) : Message.of("chunkatlas.rules.say.mobs." + this.op.key(), number(this.value), type);
         }

         if (this.field.deep()) {
            String key = "chunkatlas.rules.say." + this.field.key() + "." + this.op.key();
            Message name = RuleIds.describe(this.id);
            return this.op == ChunkFilter.Op.AT_LEAST ? Message.of(key, number(this.value), name) : Message.of(key, name);
         }

         String key = "chunkatlas.filter.say." + this.field.key() + "." + this.op.key();
         return this.field.flag() ? Message.of(key) : Message.of(key, number(this.value));
      }

      public boolean test(ChunkContents c) {
         if (!this.deep()) {
            return false;
         }

         String wanted = this.id;
         return switch (this.field) {
            case BLOCK -> {
               Predicate<String> name = b -> RuleIds.matches(wanted, b, true);
               yield switch (this.op) {
                  case LACKS -> !c.hasBlock(name);
                  case AT_LEAST -> c.hasBlock(name) && c.countBlocks(name, this.value) >= this.value;
                  default -> c.hasBlock(name);
               };
            }
            case BIOME -> c.hasBiome(b -> RuleIds.matches(wanted, b, false)) != (this.op == ChunkFilter.Op.LACKS);
            case STRUCTURE -> c.hasStructure(s -> RuleIds.matches(wanted, s, false)) != (this.op == ChunkFilter.Op.LACKS);
            case NBT -> this.tagMeets(c.tag(ChunkTags.split(wanted)));
            case MOBS -> !c.entitiesUnreadable() && compare(this.op, c.countEntities(e -> RuleIds.matches(wanted, e, false), Long.MAX_VALUE), this.value);
            default -> false;
         };
      }

      int answer(ChunkContents c) {
         if (this.field == ChunkFilter.Field.MOBS && c.entitiesUnreadable()) {
            return UNKNOWN;
         }

         if (this.field == ChunkFilter.Field.NBT && ChunkTags.split(this.id).isEmpty()) {
            return UNKNOWN;
         }

         return this.test(c) ? YES : NO;
      }

      private boolean tagMeets(Object v) {
         if (this.op == ChunkFilter.Op.HAS || this.op == ChunkFilter.Op.LACKS) {
            return (v != null) == (this.op == ChunkFilter.Op.HAS);
         }

         if (v == null) {
            return false;
         }

         boolean not = this.op == ChunkFilter.Op.NOT_EQUALS;
         if (v instanceof Number n) {
            double a;
            double wanted;
            try {
               if (n instanceof Float fl) {
                  a = fl;
                  wanted = Float.parseFloat(this.text.trim());
               } else {
                  a = n.doubleValue();
                  wanted = Double.parseDouble(this.text.trim());
               }
            } catch (NumberFormatException e) {
               return false;
            }

            return switch (this.op) {
               case EQUALS -> a == wanted;
               case NOT_EQUALS -> a != wanted;
               case LESS -> a < wanted;
               case MORE -> a > wanted;
               default -> false;
            };
         }

         if (v instanceof String s) {
            return this.op == ChunkFilter.Op.EQUALS ? s.equals(this.text) : not && !s.equals(this.text);
         }

         return false;
      }

      ChunkRule toRule(ChunkFilter.Context ctx) {
         boolean yes = this.op == ChunkFilter.Op.IS;
         ChunkFilter.Op op = this.op;
         long v = this.value;
         return switch (this.field) {
            case TIME_PLAYED -> ChunkRule.unlessUnknown(unreadable(), (x, z, f, i) -> ChunkRule.readable(f, i) && compareScaled(op, f.inhabited[i], v, TICKS_PER_MINUTE));
            case LAST_SAVED -> {
               long now = ctx.nowEpochSeconds();
               yield ChunkRule.unlessUnknown((x, z, f, i) -> !ChunkRule.readable(f, i) || (f.savedAt[i] & 4294967295L) <= 0L || now <= 0L, (x, z, f, i) -> {
                  long saved = f == null ? 0L : f.savedAt[i] & 4294967295L;
                  if (!ChunkRule.readable(f, i) || saved <= 0L || now <= 0L) {
                     return false;
                  }

                  return compareScaled(op, Math.max(0L, now - saved), v, SECONDS_PER_DAY);
               });
            }
            case CHESTS -> ChunkRule.unlessUnknown(unreadable(), (x, z, f, i) -> ChunkRule.readable(f, i) && compare(op, f.blockEntities[i], v));
            case MOBS -> ChunkRule.unlessUnknown((x, z, f, i) -> !ChunkRule.readable(f, i) || f.entities[i] < 0, (x, z, f, i) -> ChunkRule.readable(f, i) && f.entities[i] >= 0 && compare(op, f.entities[i], v));
            case DISTANCE_SPAWN -> distanceRule(ctx.spawnX(), ctx.spawnZ(), op, v);
            case DISTANCE_PLAYER -> distanceRule(ctx.playerX(), ctx.playerZ(), op, v);
            case CHUNK_X -> coordinateRule(true, op, v);
            case CHUNK_Z -> coordinateRule(false, op, v);
            case NOT_FINISHED -> ChunkRule.unlessUnknown(unreadable(), (x, z, f, i) -> ChunkRule.readable(f, i) && (f.state[i] == RegionFacts.PARTIAL) == yes);
            case BLOCK, BIOME, STRUCTURE, NBT -> ChunkRule.none();
            case OLDER_VERSION -> {
               int world = ctx.worldDataVersion();
               if (world <= 0) {
                  yield ChunkRule.unknown();
               }

               yield ChunkRule.unlessUnknown(unreadable(), (x, z, f, i) -> ChunkRule.readable(f, i) && (f.dataVersion[i] < world) == yes);
            }
         };
      }

      private static ChunkRule unreadable() {
         return (x, z, f, i) -> !ChunkRule.readable(f, i);
      }

      private static ChunkRule coordinateRule(boolean x, ChunkFilter.Op op, long v) {
         return new ChunkRule() {
            @Override
            public boolean matches(int cx, int cz, RegionFacts facts, int i) {
               return compare(op, (long)(x ? cx : cz), v);
            }

            @Override
            public boolean needsFacts() {
               return false;
            }
         };
      }

      private static ChunkRule distanceRule(Double px, Double pz, ChunkFilter.Op op, long blocks) {
         if (px == null || pz == null) {
            return ChunkRule.unknown();
         }

         final double bx = px;
         final double bz = pz;
         return new ChunkRule() {
            @Override
            public boolean matches(int x, int z, RegionFacts facts, int i) {
               return compare(op, ChunkFilter.distance(x, z, bx, bz), blocks);
            }

            @Override
            public boolean needsFacts() {
               return false;
            }
         };
      }
   }

   public record Context(Double spawnX, Double spawnZ, Double playerX, Double playerZ, int worldDataVersion, long nowEpochSeconds) {
   }
}
