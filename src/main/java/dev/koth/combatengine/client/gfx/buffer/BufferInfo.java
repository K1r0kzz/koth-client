package dev.koth.combatengine.client.gfx.buffer;

public final class BufferInfo {
   public final int usage;
   public final long size;
   public final boolean dynamic;
   public final boolean mapped;
   public final boolean explicitFlush;

   BufferInfo(int usage, long size, boolean dynamic, boolean mapped, boolean explicitFlush) {
      this.usage = usage;
      this.size = size;
      this.dynamic = dynamic;
      this.mapped = mapped;
      this.explicitFlush = explicitFlush;
   }

   private static boolean defaultDynamic() {
      return false;
   }

   private static boolean defaultMapped() {
      return false;
   }

   private static boolean defaultExplicitFlush() {
      return false;
   }

   public static BufferInfo.Builder builder() {
      return new BufferInfo.Builder();
   }

   public static class Builder {
      private int usage;
      private long size;
      private boolean dynamicSet;
      private boolean dynamic;
      private boolean mappedSet;
      private boolean mapped;
      private boolean explicitFlushSet;
      private boolean explicitFlush;

      Builder() {
      }

      public BufferInfo.Builder usage(int usage) {
         this.usage = usage;
         return this;
      }

      public BufferInfo.Builder size(long size) {
         this.size = size;
         return this;
      }

      public BufferInfo.Builder dynamic(boolean dynamic) {
         this.dynamic = dynamic;
         this.dynamicSet = true;
         return this;
      }

      public BufferInfo.Builder mapped(boolean mapped) {
         this.mapped = mapped;
         this.mappedSet = true;
         return this;
      }

      public BufferInfo.Builder explicitFlush(boolean explicitFlush) {
         this.explicitFlush = explicitFlush;
         this.explicitFlushSet = true;
         return this;
      }

      public BufferInfo build() {
         boolean dynamic = this.dynamicSet ? this.dynamic : BufferInfo.defaultDynamic();
         boolean mapped = this.mappedSet ? this.mapped : BufferInfo.defaultMapped();
         boolean explicitFlush = this.explicitFlushSet ? this.explicitFlush : BufferInfo.defaultExplicitFlush();
         return new BufferInfo(this.usage, this.size, dynamic, mapped, explicitFlush);
      }

      @Override
      public String toString() {
         boolean explicitFlushValue = this.explicitFlush;
         boolean mappedValue = this.mapped;
         boolean dynamicValue = this.dynamic;
         long sizeValue = this.size;
         int usageValue = this.usage;
         return "SfBufferInfo.SfBufferInfoBuilder(usage="
            + usageValue
            + ", size="
            + sizeValue
            + ", dynamic$value="
            + dynamicValue
            + ", map$value="
            + mappedValue
            + ", explicitFlush$value="
            + explicitFlushValue
            + ")";
      }
   }
}
