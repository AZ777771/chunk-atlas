package dev.chunkatlas.theme;

public interface Source {
   String name();

   default String file(String theme) {
      return this.name() + ", " + theme;
   }

   String text(String theme);

   boolean has(String theme, String file);

   String resource(String theme, String file);

   byte[] bytes(String theme, String file);
}
