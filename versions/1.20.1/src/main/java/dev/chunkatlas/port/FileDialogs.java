package dev.chunkatlas.port;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

public final class FileDialogs {
   private static boolean open;

   private FileDialogs() {
   }

   public static void folder(Minecraft mc, String title, Consumer<List<Path>> picked) {
      ask(mc, () -> TinyFileDialogs.tinyfd_selectFolderDialog(plain(title), ""), false, picked);
   }

   public static void files(Minecraft mc, String title, String kind, List<String> endings, Consumer<List<Path>> picked) {
      ask(mc, () -> {
         try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer patterns = stack.mallocPointer(endings.size());
            endings.forEach(e -> patterns.put(stack.UTF8("*." + e)));
            patterns.flip();
            return TinyFileDialogs.tinyfd_openFileDialog(plain(title), "", patterns, plain(kind), true);
         }
      }, true, picked);
   }

   private static void ask(Minecraft mc, Supplier<String> dialog, boolean many, Consumer<List<Path>> picked) {
      if (open) {
         return;
      }

      open = true;
      Thread t = new Thread(() -> {
         List<Path> paths = new ArrayList<>();
         try {
            String answer = dialog.get();
            for (String p : answer == null || answer.isEmpty() ? new String[0] : many ? answer.split("\\|") : new String[]{answer}) {
               paths.add(Path.of(p));
            }
         } catch (RuntimeException e) {
            paths.clear();
         } finally {
            mc.execute(() -> {
               open = false;
               picked.accept(paths);
            });
         }
      }, "Chunk Atlas file dialog");
      t.setDaemon(true);
      t.start();
   }

   private static String plain(String text) {
      return text.replaceAll("[\"'`]", "");
   }
}
