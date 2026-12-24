package dev.koth.visuals.packages.client.theme;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.packages.client.resources.ResourceAccess;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.texture.NativeImage;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.glfw.GLFWImage.Buffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

public final class WindowIcon {
   private static final int[] SIZES = new int[]{16, 32, 48, 128, 256};
   private static long window;
   @Nullable
   private static int[][] made;
   private static final int[] WIDTHS = new int[SIZES.length];
   private static final int[] HEIGHTS = new int[SIZES.length];
   private static int shownFor;
   private static boolean tinted;
   @Nullable
   private static CompletableFuture<int[][]> recolouring;

   private WindowIcon() {
   }

   public static boolean apply(long windowHandle) {
      int glfwGetPlatform = GLFW.glfwGetPlatform();
      if (glfwGetPlatform != 393217 && glfwGetPlatform != 393220) {
         return false;
      } else {
         int[][] frameValuesList = new int[SIZES.length][];

         try {
            for (int i = 0; i < SIZES.length; i++) {
               try (InputStream open = ResourceAccess.open("assets/kothgfx/textures/brand/icon_" + SIZES[i] + ".png")) {
                  NativeImage nativeImage = NativeImage.read(open);

                  try {
                     frameValuesList[i] = nativeImage.copyPixelsAbgr();
                     WIDTHS[i] = nativeImage.getWidth();
                     HEIGHTS[i] = nativeImage.getHeight();
                  } catch (Throwable otherError) {
                     if (nativeImage != null) {
                        try {
                           nativeImage.close();
                        } catch (Throwable error) {
                           otherError.addSuppressed(error);
                        }
                     }

                     throw otherError;
                  }

                  if (nativeImage != null) {
                     nativeImage.close();
                  }
               }
            }

            window = windowHandle;
            made = frameValuesList;
            show(frameValuesList);
            tinted = false;
            shownFor = Theme.logoGeneration();
            return true;
         } catch (RuntimeException | IOException exception) {
            KothBase.LOGGER.warn("Could not set the KOTH window icon; Minecraft's stays", exception);
            return false;
         }
      }
   }

   static void frame() {
      int[][] entries = made;
      if (entries != null) {
         if (recolouring != null) {
            if (!recolouring.isDone()) {
               return;
            }

            int[][] frameValuesList = recolouring.join();
            recolouring = null;
            if (shownFor == Theme.logoGeneration()) {
               show(frameValuesList);
               tinted = true;
               return;
            }
         }

         int logoGeneration = Theme.logoGeneration();
         if (logoGeneration != shownFor && !Theme.logoMoving()) {
            shownFor = logoGeneration;
            Theme.ThemeShift logoTurn = Theme.logoTurn();
            if (logoTurn.identity) {
               if (tinted) {
                  show(entries);
                  tinted = false;
               }
            } else {
               recolouring = CompletableFuture.supplyAsync(() -> recolour(entries, logoTurn));
            }
         }
      }
   }

   private static int[][] recolour(int[][] entries, Theme.ThemeShift logoTurn) {
      HashMap<Integer, Integer> map = new HashMap<>();
      int[][] recolourValuesList = new int[entries.length][];

      for (int i = 0; i < entries.length; i++) {
         int[] source = entries[i];
         int[] recoloured = new int[source.length];

         for (int j = 0; j < source.length; j++) {
            int argb = source[j];
            if (argb >>> 24 == 0) {
               recoloured[j] = argb;
            } else {
               int key = (argb & 0xFF) << 16 | argb & 0xFF00 | argb >> 16 & 0xFF;
               int ifAbsent = map.computeIfAbsent(key, logoTurn::carry);
               recoloured[j] = argb & 0xFF000000 | (ifAbsent & 0xFF) << 16 | ifAbsent & 0xFF00 | ifAbsent >> 16 & 0xFF;
            }
         }

         recolourValuesList[i] = recoloured;
      }

      return recolourValuesList;
   }

   private static void show(int[][] frameValuesList) {
      ArrayList<ByteBuffer> byteBuffers = new ArrayList<>();

      try {
         MemoryStack stackPush = MemoryStack.stackPush();

         try {
            Buffer malloc = GLFWImage.malloc(SIZES.length, stackPush);

            for (int i = 0; i < SIZES.length; i++) {
               ByteBuffer memAlloc = MemoryUtil.memAlloc(WIDTHS[i] * HEIGHTS[i] * 4);
               byteBuffers.add(memAlloc);
               memAlloc.asIntBuffer().put(frameValuesList[i]);
               (malloc.position(i)).width(WIDTHS[i]).height(HEIGHTS[i]).pixels(memAlloc);
            }

            GLFW.glfwSetWindowIcon(window, malloc.position(0));
         } catch (Throwable showError) {
            if (stackPush != null) {
               try {
                  stackPush.close();
               } catch (Throwable error) {
                  showError.addSuppressed(error);
               }
            }

            throw showError;
         }

         if (stackPush != null) {
            stackPush.close();
         }
      } finally {
         byteBuffers.forEach(MemoryUtil::memFree);
      }
   }
}
