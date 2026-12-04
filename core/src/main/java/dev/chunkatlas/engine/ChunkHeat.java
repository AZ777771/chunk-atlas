package dev.chunkatlas.engine;

import java.util.List;
import java.util.Locale;

public final class ChunkHeat {
   public enum Kind {
      TIME_PLAYED,
      LAST_CHANGED,
      CHESTS,
      MOBS,
      DATA_VERSION,
      STATUS,
      SIZE;

      public static Kind of(String name) {
         if (name == null) {
            return null;
         }

         for (Kind k : values()) {
            if (k.name().equals(name.toUpperCase(Locale.ROOT))) {
               return k;
            }
         }

         return null;
      }
   }

   public static final List<String> STATUS_ORDER = List.of(
      "empty", "structure_starts", "structure_references", "biomes", "noise", "surface", "carvers", "features", "initialize_light", "light", "spawn", "full"
   );

   private ChunkHeat() {
   }

   public static double[] defaultRange(Kind kind) {
      return switch (kind) {
         case TIME_PLAYED -> new double[]{0.0, 600.0};
         case LAST_CHANGED -> new double[]{365.0, 0.0};
         case CHESTS -> new double[]{1.0, 64.0};
         case MOBS -> new double[]{1.0, 100.0};
         case SIZE -> new double[]{4.0, 1024.0};
         default -> new double[]{0.0, 1.0};
      };
   }

   public static double[] dataVersionRange(Iterable<RegionFacts> facts) {
      int low = Integer.MAX_VALUE;
      int high = 0;
      for (RegionFacts f : facts) {
         for (int i = 0; i < 1024; i++) {
            if (f.state[i] == RegionFacts.FULL && f.dataVersion[i] > 0) {
               low = Math.min(low, f.dataVersion[i]);
               high = Math.max(high, f.dataVersion[i]);
            }
         }
      }

      return low > high ? new double[]{0.0, 1.0} : new double[]{low, Math.max(high, low + 1)};
   }

   public static double place(double value, double[] range, boolean log) {
      double lo = range[0];
      double hi = range[1];
      if (hi == lo) {
         return value >= hi ? 1.0 : 0.0;
      }

      double v = log ? Math.log1p(Math.max(0.0, value)) : value;
      double a = log ? Math.log1p(Math.max(0.0, lo)) : lo;
      double b = log ? Math.log1p(Math.max(0.0, hi)) : hi;
      return (v - a) / (b - a);
   }

   public static int heat(Kind view, RegionFacts f, int i, long nowSeconds, double[] range) {
      byte state = f.state[i];
      if (state != RegionFacts.FULL) {
         return 0;
      }

      double t;
      switch (view) {
         case TIME_PLAYED: {
            double minutes = f.inhabited[i] / 1200.0;
            if (minutes <= 0.0) {
               return 0x90101418;
            }

            t = place(minutes, range, true);
            break;
         }
         case LAST_CHANGED: {
            long saved = f.savedAt[i] & 0xFFFFFFFFL;
            if (saved == 0L) {
               return 0;
            }

            double days = Math.max(0.0, (nowSeconds - saved) / 86400.0);
            t = place(days, range, true);
            break;
         }
         case CHESTS: {
            int n = f.blockEntities[i];
            if (n <= 0) {
               return 0;
            }

            t = place(n, range, true);
            break;
         }
         case MOBS: {
            int n = f.entities[i];
            if (n <= 0) {
               return 0;
            }

            t = place(n, range, true);
            break;
         }
         case DATA_VERSION: {
            if (f.dataVersion[i] <= 0) {
               return 0;
            }

            t = place(f.dataVersion[i], range, false);
            break;
         }
         case STATUS: {
            String status = f.chunk(i).status();
            int at = STATUS_ORDER.indexOf(status.substring(status.indexOf(':') + 1));
            if (at < 0) {
               return 0xC0000000 | ramp(1.0);
            }

            t = at / (double)(STATUS_ORDER.size() - 1);
            break;
         }
         case SIZE: {
            int kb = f.kb[i];
            if (kb <= 0) {
               return 0;
            }

            t = place(kb, range, true);
            break;
         }
         default:
            return 0;
      }

      return 0xC0000000 | ramp(Math.max(0.0, Math.min(1.0, t)));
   }

   public static int ramp(double t) {
      int[] a = t < 0.5 ? new int[]{0x3B, 0x82, 0xF6} : new int[]{0xFA, 0xCC, 0x15};
      int[] b = t < 0.5 ? new int[]{0xFA, 0xCC, 0x15} : new int[]{0xEF, 0x44, 0x44};
      double k = t < 0.5 ? t * 2.0 : (t - 0.5) * 2.0;
      int r = (int)Math.round(a[0] + (b[0] - a[0]) * k);
      int gr = (int)Math.round(a[1] + (b[1] - a[1]) * k);
      int bl = (int)Math.round(a[2] + (b[2] - a[2]) * k);
      return r << 16 | gr << 8 | bl;
   }
}
