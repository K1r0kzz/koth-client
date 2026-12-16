package dev.koth.combatengine.client.gfx.surface;

import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.window.GlfwWindowSystem;
import dev.koth.combatengine.client.gfx.window.WindowSystem;

public final class SurfaceInfo {
   public final long windowHandle;
   public final WindowSystem windowSystem;
   public final TextureInfo.TextureFormat format;
   public final SurfaceInfo.PresentMode presentMode;

   private static WindowSystem defaultWindowSystem() {
      return new GlfwWindowSystem();
   }

   private static TextureInfo.TextureFormat defaultFormat() {
      return TextureInfo.TextureFormat.BGRA8Unorm;
   }

   private static SurfaceInfo.PresentMode defaultPresentMode() {
      return SurfaceInfo.PresentMode.FIFO;
   }

   SurfaceInfo(long windowHandle, WindowSystem windowSystem, TextureInfo.TextureFormat format, SurfaceInfo.PresentMode presentMode) {
      this.windowHandle = windowHandle;
      this.windowSystem = windowSystem;
      this.format = format;
      this.presentMode = presentMode;
   }

   public static SurfaceInfo.Builder builder() {
      return new SurfaceInfo.Builder();
   }

   public static class Builder {
      private long windowHandle;
      private boolean windowSystemSet;
      private WindowSystem windowSystem;
      private boolean formatSet;
      private TextureInfo.TextureFormat format;
      private boolean presentModeSet;
      private SurfaceInfo.PresentMode presentMode;

      Builder() {
      }

      public SurfaceInfo.Builder windowHandle(long windowHandle) {
         this.windowHandle = windowHandle;
         return this;
      }

      public SurfaceInfo.Builder windowSystem(WindowSystem windowSystem) {
         this.windowSystem = windowSystem;
         this.windowSystemSet = true;
         return this;
      }

      public SurfaceInfo.Builder format(TextureInfo.TextureFormat format) {
         this.format = format;
         this.formatSet = true;
         return this;
      }

      public SurfaceInfo.Builder presentMode(SurfaceInfo.PresentMode presentMode) {
         this.presentMode = presentMode;
         this.presentModeSet = true;
         return this;
      }

      public SurfaceInfo build() {
         WindowSystem selectedWindowSystem = this.windowSystem;
         if (!this.windowSystemSet) {
            selectedWindowSystem = SurfaceInfo.defaultWindowSystem();
         }

         TextureInfo.TextureFormat selectedFormat = this.format;
         if (!this.formatSet) {
            selectedFormat = SurfaceInfo.defaultFormat();
         }

         SurfaceInfo.PresentMode selectedPresentMode = this.presentMode;
         if (!this.presentModeSet) {
            selectedPresentMode = SurfaceInfo.defaultPresentMode();
         }

         return new SurfaceInfo(this.windowHandle, selectedWindowSystem, selectedFormat, selectedPresentMode);
      }

      @Override
      public String toString() {
         String modeText = String.valueOf(this.presentMode);
         String formatText = String.valueOf(this.format);
         String windowText = String.valueOf(this.windowSystem);
         return "SfSurfaceInfo.SfSurfaceInfoBuilder(windowHandle="
            + this.windowHandle
            + ", window$value="
            + windowText
            + ", format$value="
            + formatText
            + ", presentMode$value="
            + modeText
            + ")";
      }
   }

   public static enum PresentMode {
      IMMEDIATE,
      MAILBOX,
      FIFO,
      FIFO_RELAXED;
   }
}
