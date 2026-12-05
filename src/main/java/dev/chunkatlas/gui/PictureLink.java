package dev.chunkatlas.gui;

import dev.chunkatlas.port.Texts;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

final class PictureLink {
   private PictureLink() {
   }

   static Path folder(Path gameDirectory) {
      return gameDirectory.resolve("screenshots").resolve("chunk-atlas");
   }

   static Style style(Path file) {
      return Texts.openFile(Style.EMPTY.applyFormat(ChatFormatting.UNDERLINE), file);
   }

   static boolean allowed(Path gameDirectory, Path file) {
      Path dir = folder(gameDirectory).toAbsolutePath().normalize();
      Path path = file.toAbsolutePath().normalize();
      Path name = path.getFileName();
      return name != null && dir.equals(path.getParent()) && file.normalize().equals(file) && name.toString().toLowerCase(Locale.ROOT).endsWith(".png");
   }

   static Component line(String text, String name, Path file) {
      int at = text.indexOf(name);
      if (at < 0) {
         return Component.literal(text);
      }

      return Component.literal(text.substring(0, at)).append(Component.literal(name).withStyle(style(file))).append(text.substring(at + name.length()));
   }
}
