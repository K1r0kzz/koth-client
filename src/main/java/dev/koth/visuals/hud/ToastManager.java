package dev.koth.visuals.hud;

import dev.koth.visuals.render.Renderer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ToastManager {
   public static final int MAX = 4;
   static final List<ToastManager.ToastEntry> TOASTS = new ArrayList<>();

   private ToastManager() {
   }

   public static void push(String title, String text, String icon, boolean positive) {
      push(title, text, icon, positive, 0.0F);
   }

   public static void push(String title, String text, String icon, boolean positive, float life) {
      float createdAt = Renderer.get().time();
      TOASTS.removeIf(entry -> entry.title().equals(title));
      TOASTS.addFirst(new ToastManager.ToastEntry(title, text, icon, positive, createdAt, life));

      while (TOASTS.size() > 4) {
         TOASTS.removeLast();
      }
   }

   public static List<ToastManager.ToastEntry> toasts() {
      return Collections.unmodifiableList(TOASTS);
   }

   public static void prune(float now, float duration) {
      TOASTS.removeIf(toast -> now - toast.createdAt() > toast.lifetime(duration) + 0.6F);
   }

   public record ToastEntry(String title, String message, String icon, boolean positive, float createdAt, float life) {
      public ToastEntry(String title, String message, String icon, boolean positive, float createdAt) {
         this(title, message, icon, positive, createdAt, 0.0F);
      }

      public float lifetime(float minimum) {
         return Math.max(minimum, this.life);
      }
   }
}
