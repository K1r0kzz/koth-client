package dev.koth.visuals.render;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

public final class FontManager {
   public static final String PRELOAD = " !\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_`abcdefghijklmnopqrstuvwxyz{|}~áàâäãåçéèêëíìîïñóòôöõúùûüýÿÁÀÂÄÃÅÇÉÈÊËÍÌÎÏÑÓÒÔÖÕÚÙÛÜÝ€£¥©®°±×÷·•–—…‘’“”«»→←↑↓";
   public static final GlyphAtlas ATLAS = new GlyphAtlas();
   private static final ExecutorService WORKERS = Executors.newFixedThreadPool(2, new FontManager.DaemonThreadFactory());
   public static Font REGULAR;
   public static Font MEDIUM;
   public static Font SEMIBOLD;
   public static Font BOLD;
   public static Font ICONS;
   private static boolean loaded;

   private FontManager() {
   }

   public static void load() {
      if (!loaded) {
         loaded = true;

         try {
            REGULAR = font("Inter Regular", "inter-regular.ttf");
            MEDIUM = font("Inter Medium", "inter-medium.ttf");
            SEMIBOLD = font("Inter SemiBold", "inter-semibold.ttf");
            BOLD = font("Inter Bold", "inter-bold.ttf");
            ICONS = font("Lucide", "lucide.ttf");
         } catch (IOException exception) {
            throw new IllegalStateException("KOTH: failed to load fonts", exception);
         }

         for (Font font : new Font[]{MEDIUM, SEMIBOLD, REGULAR, BOLD}) {
            font.preload(
               " !\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_`abcdefghijklmnopqrstuvwxyz{|}~áàâäãåçéèêëíìîïñóòôöõúùûüýÿÁÀÂÄÃÅÇÉÈÊËÍÌÎÏÑÓÒÔÖÕÚÙÛÜÝ€£¥©®°±×÷·•–—…‘’“”«»→←↑↓"
            );
         }

         IconCodepoints.load();
      }
   }

   private static Font font(String name, String text) throws IOException {
      return new Font(name, "assets/kothgfx/fonts/" + text, ATLAS, WORKERS);
   }

   private static final class DaemonThreadFactory implements ThreadFactory {
      private final AtomicInteger counter = new AtomicInteger();

      @Override
      public Thread newThread(Runnable runnable) {
         Thread thread = new Thread(runnable, "KOTH Glyph Worker #" + this.counter.incrementAndGet());
         thread.setDaemon(true);
         thread.setPriority(4);
         return thread;
      }
   }
}
