package dev.koth.visuals.render;

import dev.koth.visuals.hud.HudManager;
import dev.koth.visuals.module.ModuleManager;
import net.minecraft.client.gui.render.state.GuiRenderState;

public final class HudBlur {
   private static final int NONE = Integer.MAX_VALUE;
   private static boolean marked;
   private static boolean blurWanted;

   private HudBlur() {
   }

   static void reset() {
      marked = false;
      blurWanted = false;
   }

   public static void mark(GuiRenderState kothv$guiRenderState) {
      if (needed()) {
         HudBlur.BlurPass blurPass = (HudBlur.BlurPass)kothv$guiRenderState;
         if (blurPass.kothv$blurStratum() == Integer.MAX_VALUE) {
            blurPass.kothv$setBlurStratum(blurPass.kothv$stratumCount() - 1);
            marked = true;
         }
      }
   }

   public static boolean blur(GuiRenderState guiRenderState) {
      if (!marked) {
         return false;
      } else {
         HudBlur.BlurPass blurPass = (HudBlur.BlurPass)guiRenderState;
         blurPass.kothv$setBlurStratum(blurPass.kothv$stratumCount() - 1);
         blurWanted = true;
         return true;
      }
   }

   public static void split(Runnable runnable) {
      Renderer renderer = Renderer.get();
      renderer.flushHudFront();
      if (!marked || blurWanted) {
         runnable.run();
      }

      renderer.flushScreen();
   }

   public static boolean marked() {
      return marked;
   }

   private static boolean needed() {
      return HudManager.frontWanted();
   }

   public interface BlurPass {
      int kothv$blurStratum();

      void kothv$setBlurStratum(int kothv$stratumCount);

      int kothv$stratumCount();
   }
}
