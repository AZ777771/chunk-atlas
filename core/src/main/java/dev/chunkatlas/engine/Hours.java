package dev.chunkatlas.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;

public final class Hours {
   public record Part(String name, int at, int many, double normal, double least, double most) {
   }

   private static final List<Part> ALL = new ArrayList<>();
   public static final Part SUN = part("sun", 3, 0.5, -1.0, 1.0);
   public static final Part SUN_LIGHT = part("sun-light", 3, 1.0, 0.0, 8.0);
   public static final Part SHADE_LIGHT = part("shade-light", 3, 0.5, 0.0, 8.0);
   public static final Part RIM_LIGHT = part("rim-light", 3, 0.0, 0.0, 8.0);
   public static final Part DEEP_WATER = part("deep-water", 3, 0.1, 0.0, 4.0);
   public static final Part MIDDLE_WATER = part("middle-water", 3, 0.3, 0.0, 4.0);
   public static final Part SHALLOW_WATER = part("shallow-water", 3, 0.6, 0.0, 4.0);
   public static final Part MIST_COLOUR = part("mist-colour", 3, 0.8, 0.0, 4.0);
   public static final Part LAMP_LIGHT = part("lamp-light", 3, 1.0, 0.0, 8.0);
   public static final Part SKY_COLOUR = part("sky-colour", 3, 0.5, 0.0, 4.0);
   public static final Part SATURATION = part("saturation", 1, 1.0, 0.0, 2.0);
   public static final Part CONTRAST = part("contrast", 1, 0.0, 0.0, 1.0);
   public static final Part BRIGHTNESS = part("brightness", 1, 1.0, 0.0, 2.0);
   public static final Part LAMPS = part("lamps", 1, 0.0, 0.0, 2.0);
   public static final Part MIST = part("mist", 1, 0.0, 0.0, 1.0);
   public static final Part FOAM = part("foam", 1, 0.0, 0.0, 1.0);
   public static final Part GLINTS = part("glints", 1, 0.0, 0.0, 2.0);
   public static final Part ROUND = part("round", 1, 0.0, 0.0, 2.0);
   public static final Part BED = part("bed", 1, 0.5, 0.0, 1.0);
   public static final Part CLOUD_SHADOWS = part("cloud-shadows", 1, 0.0, 0.0, 1.0);
   public static final Part PALE = part("pale", 1, 0.0, 0.0, 1.0);
   public static final Part SKY = part("sky", 1, 0.0, 0.0, 1.0);
   public static final Part CLOUDS = part("clouds", 1, 0.0, 0.0, 1.0);
   public static final Part SKY_LIGHT = part("sky-light", 3, 1.0, 0.0, 1.0);
   public static final Part CLOUD_COLOUR = part("cloud-colour", 3, 1.0, 0.0, 1.0);
   public static final Part DUSK = part("dusk", 1, 0.0, 0.0, 1.0);
   public static final int MANY = ALL.get(ALL.size() - 1).at + ALL.get(ALL.size() - 1).many;
   static final Hours NONE = new Hours(List.of());

   private final double[] hours;
   private final double[][] values;

   record Hour(double hour, double[] values) {
   }

   Hours(List<Hour> all) {
      List<Hour> sorted = new ArrayList<>(all);
      sorted.sort((a, b) -> Double.compare(a.hour(), b.hour()));
      this.hours = sorted.stream().mapToDouble(Hour::hour).toArray();
      this.values = sorted.stream().map(Hour::values).toArray(double[][]::new);
   }

   private static Part part(String name, int many, double normal, double least, double most) {
      int at = ALL.isEmpty() ? 0 : ALL.get(ALL.size() - 1).at + ALL.get(ALL.size() - 1).many;
      Part p = new Part(name, at, many, normal, least, most);
      ALL.add(p);
      return p;
   }

   public static List<Part> parts() {
      return List.copyOf(ALL);
   }

   static double[] normal() {
      double[] v = new double[MANY];
      for (Part p : ALL) {
         Arrays.fill(v, p.at, p.at + p.many, p.normal);
      }

      return v;
   }

   public double[] at(double hour) {
      int first = 0;
      while (first < this.hours.length && this.hours[first] < 0.0) {
         first++;
      }

      if (hour < 0.0 && first > 0) {
         return this.values[0].clone();
      } else if (first == this.hours.length) {
         return first == 0 ? normal() : this.values[0].clone();
      }

      double t = Math.max(0.0, hour) % 24.0;
      int last = this.hours.length - 1;
      int a = last;
      for (int i = first; i <= last && this.hours[i] <= t; i++) {
         a = i;
      }

      int b = a == last ? first : a + 1;
      double from = this.hours[a];
      double way = (this.hours[b] > from ? this.hours[b] : this.hours[b] + 24.0) - from;
      double f = ((t < from ? t + 24.0 : t) - from) / way;
      double[] out = new double[MANY];
      for (int i = 0; i < MANY; i++) {
         out[i] = this.values[a][i] + (this.values[b][i] - this.values[a][i]) * f;
      }

      return out;
   }

   public double[] times() {
      return this.hours.clone();
   }

   int place(double hour) {
      for (int i = 0; i < this.hours.length; i++) {
         if (this.hours[i] == hour) {
            return i;
         }
      }

      return -1;
   }

   Hours with(List<Hour> more) {
      TreeMap<Double, Hour> all = new TreeMap<>();
      for (int i = 0; i < this.hours.length; i++) {
         all.put(this.hours[i], new Hour(this.hours[i], this.values[i]));
      }

      for (Hour h : more) {
         all.put(h.hour(), h);
      }

      return new Hours(new ArrayList<>(all.values()));
   }

   public Hours with(double hour) {
      return this.place(hour) >= 0 ? this : this.with(List.of(new Hour(hour, this.at(hour))));
   }

   public Hours with(double hour, Part part, double... numbers) {
      double[] v = this.at(hour);
      for (int k = 0; k < part.many; k++) {
         v[part.at + k] = Math.max(part.least, Math.min(part.most, numbers[k]));
      }

      return this.with(List.of(new Hour(hour, v)));
   }

   public Hours without(double hour) {
      List<Hour> all = new ArrayList<>();
      for (int i = 0; i < this.hours.length; i++) {
         if (this.hours[i] != hour) {
            all.add(new Hour(this.hours[i], this.values[i]));
         }
      }

      return new Hours(all);
   }

   @Override
   public boolean equals(Object o) {
      return o instanceof Hours h && Arrays.equals(this.hours, h.hours) && Arrays.deepEquals(this.values, h.values);
   }

   @Override
   public int hashCode() {
      return Arrays.hashCode(this.hours) * 31 + Arrays.deepHashCode(this.values);
   }

   String write() {
      return this.write(null);
   }

   String write(Hours on) {
      StringBuilder s = new StringBuilder();
      for (int i = 0; i < this.hours.length; i++) {
         int was = on == null ? -1 : on.place(this.hours[i]);
         StringBuilder one = new StringBuilder();
         for (Part p : ALL) {
            if (was >= 0 && Arrays.equals(this.values[i], p.at, p.at + p.many, on.values[was], p.at, p.at + p.many)) {
               continue;
            }

            one.append(", \"").append(p.name).append("\": ").append(p.many > 1 ? "[" : "");
            for (int k = 0; k < p.many; k++) {
               one.append(k == 0 ? "" : ", ").append(number(this.values[i][p.at + k]));
            }

            one.append(p.many > 1 ? "]" : "");
         }

         if (was < 0 || one.length() > 0) {
            s.append(s.length() == 0 ? "[\n" : ",\n").append("    {\"hour\": ").append(number(this.hours[i])).append(one).append("}");
         }
      }

      return s.length() == 0 ? "" : s.append("\n  ]").toString();
   }

   static String number(double v) {
      return v == Math.rint(v) ? String.format(Locale.ROOT, "%d", (long)v) : Double.toString(v);
   }
}
