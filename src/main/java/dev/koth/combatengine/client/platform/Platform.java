package dev.koth.combatengine.client.platform;

import java.lang.reflect.Method;

public final class Platform {
   private Platform() {
   }

   public static final class DialogBridge {
      private static final Method MSG_BOX;

      private DialogBridge() {
      }

      public static boolean messageBox(CharSequence title, CharSequence message, CharSequence dialogType, CharSequence iconType, boolean defaultButton) {
         if (MSG_BOX != null) {
            try {
               Object result = MSG_BOX.invoke(null, title.toString(), message.toString(), dialogType.toString(), iconType.toString(), defaultButton);
               return Boolean.TRUE.equals(result);
            } catch (Exception var6) {
            }
         }

         return defaultButton;
      }

      static {
         Method m = null;

         try {
            Class<?> cls = Class.forName("org.lwjgl.util.tinyfd.TinyFileDialogs");

            for (Method candidate : cls.getMethods()) {
               if (candidate.getName().equals("tinyfd_messageBox") && candidate.getParameterCount() == 5) {
                  m = candidate;
                  break;
               }
            }
         } catch (Exception var6) {
         }

         MSG_BOX = m;
      }
   }

   public interface DisplayControl {
      void invalidateFullscreenState();
   }

   public interface GuiLoop {
      void setMainGuiPass(boolean var1);
   }

   public interface GuiState {
      void markScreenLayerStart();

      boolean prepareScreenBlurLayer();

      boolean isScreenBlurLayerInstalled();
   }

   public interface RenderLoop {
      void renderGuiWithoutFog();
   }

   public interface SceneBuffer {
      void updateOutlineFramebufferCancellation();
   }

   public interface TickControl {
      void setTickSpeedMultiplier(float var1);

      float getTickSpeedMultiplier();
   }
}
