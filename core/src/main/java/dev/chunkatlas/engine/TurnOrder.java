package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class TurnOrder {
   private final Set<Long> served = new HashSet<>();

   public List<Long> pick(Collection<Long> waiting, double vx, double vz, int max) {
      this.served.retainAll(waiting);
      List<Long> fresh = new ArrayList<>();
      List<Long> again = new ArrayList<>();
      for (long k : waiting) {
         (this.served.contains(k) ? again : fresh).add(k);
      }

      java.util.Comparator<Long> nearest = java.util.Comparator.comparingDouble(k -> {
         double dx = (int)(k >> 32) + 0.5 - vx;
         double dz = (int)(long)k + 0.5 - vz;
         return dx * dx + dz * dz;
      });
      fresh.sort(nearest);
      if (fresh.size() >= max) {
         List<Long> out = new ArrayList<>(fresh.subList(0, max));
         this.served.addAll(out);
         return out;
      }

      again.sort(nearest);
      List<Long> out = new ArrayList<>(fresh);
      out.addAll(again.subList(0, Math.min(again.size(), max - fresh.size())));
      this.served.clear();
      this.served.addAll(out.subList(fresh.size(), out.size()));
      return out;
   }

   public void clear() {
      this.served.clear();
   }
}
