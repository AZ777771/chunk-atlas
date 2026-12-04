package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class RefreshMarks {
   private static final long[] AFTER_MS = {5_000L, 10_000L, 30_000L};
   private final Map<Long, long[]> marks = new HashMap<>();

   public void drop(long region, long now) {
      this.marks.put(region, new long[]{now, 0L});
   }

   public void keepOnly(Set<Long> inView) {
      this.marks.keySet().retainAll(inView);
   }

   public int size() {
      return this.marks.size();
   }

   public List<Long> due(long now, Set<Long> inView, double vx, double vz, int max) {
      this.keepOnly(inView);
      List<Long> out = new ArrayList<>();
      for (Map.Entry<Long, long[]> e : this.marks.entrySet()) {
         long[] m = e.getValue();
         if (now >= m[0] + AFTER_MS[(int)m[1]]) {
            out.add(e.getKey());
         }
      }

      out.sort(java.util.Comparator.comparingDouble(k -> {
         double dx = (int)(k >> 32) + 0.5 - vx;
         double dz = (int)(long)k + 0.5 - vz;
         return dx * dx + dz * dz;
      }));
      return out.size() > max ? new ArrayList<>(out.subList(0, max)) : out;
   }

   public void done(Collection<Long> regions, long now) {
      for (Iterator<Long> it = regions.iterator(); it.hasNext(); ) {
         long k = it.next();
         long[] m = this.marks.get(k);
         if (m != null) {
            m[0] = now;
            if (++m[1] >= AFTER_MS.length) {
               this.marks.remove(k);
            }
         }
      }
   }

   public void clear() {
      this.marks.clear();
   }
}
