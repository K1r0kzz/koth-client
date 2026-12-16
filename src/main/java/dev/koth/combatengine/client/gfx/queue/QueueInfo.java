package dev.koth.combatengine.client.gfx.queue;

import dev.koth.combatengine.client.gfx.surface.Surface;

public final class QueueInfo {
   public final int NativeCapabilities;
   public final Surface surface;

   QueueInfo(int NativeCapabilities, Surface surface) {
      this.NativeCapabilities = NativeCapabilities;
      this.surface = surface;
   }

   private static Surface defaultSurface() {
      return null;
   }

   public static QueueInfo.Builder builder() {
      return new QueueInfo.Builder();
   }

   public static final class Builder {
      private int NativeCapabilities;
      private boolean surfaceSet;
      private Surface surface;

      public QueueInfo.Builder NativeCapabilities(int NativeCapabilities) {
         this.NativeCapabilities = NativeCapabilities;
         return this;
      }

      public QueueInfo.Builder surface(Surface surface) {
         this.surface = surface;
         this.surfaceSet = true;
         return this;
      }

      public QueueInfo build() {
         return new QueueInfo(this.NativeCapabilities, this.surfaceSet ? this.surface : QueueInfo.defaultSurface());
      }

      @Override
      public String toString() {
         return "SfQueueInfo.SfQueueInfoBuilder(NativeCapabilities=" + this.NativeCapabilities + ", surface$value=" + this.surface + ")";
      }
   }
}
