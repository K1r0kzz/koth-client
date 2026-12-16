package dev.koth.combatengine.client.render.ui;

import dev.koth.combatengine.client.gfx.opengl.OpenGlTextureView;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.ByteBuffer;
import javax.imageio.ImageIO;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.system.MemoryUtil;

final class DebugTextureDump {
   private DebugTextureDump() {
   }

   static void dump(TextureView view, String name) {
      int width = view.width(0);
      int height = view.height(0);
      int id = ((OpenGlTextureView)view).textureId;
      int previousFramebuffer = GL11C.glGetInteger(36006);
      int previousTexture = GL11C.glGetInteger(32873);
      GL30C.glBindFramebuffer(36160, 0);
      GL11C.glBindTexture(3553, id);
      GL11C.glPixelStorei(3333, 1);
      ByteBuffer pixels = MemoryUtil.memAlloc(width * height * 4);

      try {
         GL11C.glGetTexImage(3553, 0, 6408, 5121, pixels);
         BufferedImage image = new BufferedImage(width, height, 2);
         long r = 0L;
         long g = 0L;
         long b = 0L;
         long a = 0L;

         for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
               int i = (y * width + x) * 4;
               int red = pixels.get(i) & 255;
               int green = pixels.get(i + 1) & 255;
               int blue = pixels.get(i + 2) & 255;
               int alpha = pixels.get(i + 3) & 255;
               r += red;
               g += green;
               b += blue;
               a += alpha;
               image.setRGB(x, y, alpha << 24 | red << 16 | green << 8 | blue);
            }
         }

         long count = (long)width * height;
         System.out
            .println(
               "[KOTHDEBUG] "
                  + name
                  + " "
                  + width
                  + "x"
                  + height
                  + " glId="
                  + id
                  + " avg=("
                  + r / count
                  + ","
                  + g / count
                  + ","
                  + b / count
                  + ","
                  + a / count
                  + ") corners="
                  + corner(pixels, width, height, 0, 0)
                  + " "
                  + corner(pixels, width, height, width - 1, 0)
                  + " "
                  + corner(pixels, width, height, 0, height - 1)
                  + " "
                  + corner(pixels, width, height, width - 1, height - 1)
            );
         ImageIO.write(image, "png", new File(System.getProperty("java.io.tmpdir"), "kothcombat-" + name + ".png"));
      } catch (Exception var27) {
         System.out.println("[KOTHDEBUG] dump failed " + name + ": " + var27);
      } finally {
         MemoryUtil.memFree(pixels);
         GL11C.glBindTexture(3553, previousTexture);
         GL30C.glBindFramebuffer(36160, previousFramebuffer);
      }
   }

   private static String corner(ByteBuffer pixels, int width, int height, int x, int y) {
      int i = (y * width + x) * 4;
      return "(" + (pixels.get(i) & 0xFF) + "," + (pixels.get(i + 1) & 0xFF) + "," + (pixels.get(i + 2) & 0xFF) + ")";
   }
}
