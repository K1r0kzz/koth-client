package dev.koth.visuals.render.freelook;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.render.Renderer;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;

import dev.koth.visuals.module.impl.render.Freelook;
public final class FreelookDev {
   private static final int SMALL = 480;
   private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, "KOTH freelook dev");
      thread.setDaemon(true);
      return thread;
   });
   private static double perFrame;
   private static double swing;
   private static double period;
   private static int left;
   private static int at;
   private static OutputStream pixels;
   private static StringBuilder trace;
   private static Path out;

   private FreelookDev() {
   }

   public static void run(MinecraftClient client, String command) {
      String[] split = command.split(";");
      Freelook freelook = ModuleManager.FREELOOK;
      String verb = split[0];
      switch (verb) {
         case "press":
            freelook.devHold = true;
            freelook.onKey(freelook.key(), 1);
            break;
         case "release":
            freelook.onKey(freelook.key(), 0);
            freelook.devHold = false;
            break;
         case "turn":
            freelook.turn(Double.parseDouble(split[1]) / 0.15, Double.parseDouble(split[2]) / 0.15);
            break;
         case "scroll":
            KothBase.LOGGER.info("Freelook scroll {}: used {}", split[1], freelook.onScroll(0.0, Double.parseDouble(split[1])));
            break;
         case "sweep":
            record(Double.parseDouble(split[1]), 0.0, 0.0, Integer.parseInt(split[2]), split[3]);
            break;
         case "swing":
            record(0.0, Double.parseDouble(split[1]), Double.parseDouble(split[2]), Integer.parseInt(split[3]), split[4]);
            break;
         case "plain":
            FreelookCut.plain = Boolean.parseBoolean(split[1]);
            break;
         case "bench":
            bench(client);
            break;
         case "freeze":
            freelook.freeze(Float.parseFloat(split[1]));
            break;
         default:
            KothBase.LOGGER.info("Freelook: {}", freelook.describe(client));
      }
   }

   private static void bench(MinecraftClient client) {
      if (client.world != null && client.player != null) {
         double x = client.player.getX();
         double y = client.player.getY();
         double z = client.player.getZ();
         StringBuilder builder = new StringBuilder();

         for (int i = 0; i < 5; i++) {
            FreelookSpace.forget();
            long now = System.nanoTime();
            FreelookSpace.update(client.world, x, y, z, 1.8, 0.016);
            builder.append(String.format(Locale.ROOT, " %.2f", (System.nanoTime() - now) / 1000000.0));
         }

         long time = System.nanoTime();

         for (int j = 0; j < 160; j++) {
            FreelookSpace.update(client.world, x, y, z, 1.8, 0.016);
         }

         KothBase.LOGGER.info("Freelook bench: the whole cube{} ms, a frame {} ms", builder, (System.nanoTime() - time) / 1000000.0 / 160.0);
      }
   }

   private static void record(double x, double y, double z, int recordLeft, String text) {
      try {
         Path parent = Path.of(System.getProperty("kothgfx.autoshot", "run/shots/shot")).toAbsolutePath().getParent();
         Files.createDirectories(parent);
         out = parent.resolve(text);
         pixels = new BufferedOutputStream(Files.newOutputStream(parent.resolve(text + ".rgb")), 1048576);
      } catch (IOException exception) {
         KothBase.LOGGER.error("Freelook dev: no recording", exception);
         return;
      }

      perFrame = x;
      swing = y;
      period = z;
      trace = new StringBuilder("frame,ms,yaw,").append("shown,open,behind").append('\n');
      at = 0;
      left = recordLeft;
   }

   public static void frame(Freelook freelook) {
      if (left > 0) {
         if (at > 0) {
            trace.append(at - 1).append(',').append(System.nanoTime() / 1000L / 1000.0).append(',').append(freelook.trace()).append('\n');
         }

         if (--left == 0) {
            String traceText = trace.toString();
            Path path = out;
            OutputStream outputStream = pixels;
            int frameAt = at;
            WRITER.execute(() -> {
               try {
                  outputStream.close();
                  Files.writeString(path.resolveSibling(path.getFileName() + ".csv"), traceText);
                  KothBase.LOGGER.info("Freelook dev: recorded {} ({} frames)", path, frameAt);
               } catch (IOException exception) {
                  KothBase.LOGGER.error("Freelook dev: could not write {}", path, exception);
               }
            });
         } else {
            double framePerFrame = perFrame;
            if (swing != 0.0) {
               double angle = (Math.PI * 2) / period;
               framePerFrame = swing * (Math.sin(angle * (at + 1)) - Math.sin(angle * at));
            }

            freelook.turn(framePerFrame / 0.15, 0.0);
            at++;
            OutputStream framePixels = pixels;
            Renderer.get().requestScreenshot(nativeImage -> WRITER.execute(() -> write(nativeImage, framePixels)));
         }
      }
   }

   private static void write(NativeImage nativeImage, OutputStream pixels) {
      try {
         NativeImage writeNativeImage = nativeImage;

         try {
            int sh = 480;
            int height = 480 * nativeImage.getHeight() / nativeImage.getWidth();
            byte[] bytes = new byte[sh * 3];

            for (int i = 0; i < height; i++) {
               for (int j = 0; j < sh; j++) {
                  int colorArgb = nativeImage.getColorArgb(j * nativeImage.getWidth() / sh, i * nativeImage.getHeight() / height);
                  bytes[j * 3] = (byte)(colorArgb >> 16);
                  bytes[j * 3 + 1] = (byte)(colorArgb >> 8);
                  bytes[j * 3 + 2] = (byte)colorArgb;
               }

               pixels.write(bytes);
            }
         } catch (Throwable error) {
            if (nativeImage != null) {
               try {
                  writeNativeImage.close();
               } catch (Throwable writeError) {
                  error.addSuppressed(writeError);
               }
            }

            throw error;
         }

         if (nativeImage != null) {
            nativeImage.close();
         }
      } catch (IOException exception) {
         KothBase.LOGGER.error("Freelook dev: a frame was lost", exception);
      }
   }
}
