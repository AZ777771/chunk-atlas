package dev.chunkatlas.port;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryUtil;

public final class FileDialogs {
   private static boolean open;

   private FileDialogs() {
   }

   public static void folder(Minecraft mc, String title, Consumer<List<Path>> picked) {
      if (!open) {
         open = true;
         SDLDialog.SDL_ShowOpenFolderDialog(answer(mc, picked, () -> {
         }), 0L, mc.getWindow().handle(), (CharSequence)null, false);
      }
   }

   public static void files(Minecraft mc, String title, String kind, List<String> endings, Consumer<List<Path>> picked) {
      if (!open) {
         open = true;
         ByteBuffer name = MemoryUtil.memUTF8(kind);
         ByteBuffer pattern = MemoryUtil.memUTF8(String.join(";", endings));
         SDL_DialogFileFilter.Buffer filters = SDL_DialogFileFilter.calloc(1);
         filters.get(0).set(name, pattern);
         SDLDialog.SDL_ShowOpenFileDialog(answer(mc, picked, () -> {
            filters.free();
            MemoryUtil.memFree(name);
            MemoryUtil.memFree(pattern);
         }), 0L, mc.getWindow().handle(), filters, (CharSequence)null, true);
      }
   }

   private static SDL_DialogFileCallback answer(Minecraft mc, Consumer<List<Path>> picked, Runnable free) {
      SDL_DialogFileCallback[] self = new SDL_DialogFileCallback[1];
      self[0] = SDL_DialogFileCallback.create((user, list, filter) -> {
         List<Path> paths = new ArrayList<>();
         try {
            for (long at = list; list != 0L && MemoryUtil.memGetAddress(at) != 0L; at += Long.BYTES) {
               paths.add(Path.of(MemoryUtil.memUTF8(MemoryUtil.memGetAddress(at))));
            }
         } catch (RuntimeException e) {
            paths.clear();
         }

         mc.execute(() -> {
            open = false;
            self[0].free();
            free.run();
            picked.accept(paths);
         });
      });
      return self[0];
   }
}
