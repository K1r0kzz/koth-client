package dev.koth.combatengine.client.gfx.sampler;

public final class SamplerInfo {
   public final SamplerInfo.Filter filter;
   public final SamplerInfo.MipmapMode mipMode;
   public final SamplerInfo.WrapMode wrap;

   SamplerInfo(SamplerInfo.Filter filter, SamplerInfo.MipmapMode mipMode, SamplerInfo.WrapMode wrap) {
      this.filter = filter;
      this.mipMode = mipMode;
      this.wrap = wrap;
   }

   private static SamplerInfo.Filter defaultFilter() {
      return SamplerInfo.Filter.LINEAR;
   }

   private static SamplerInfo.MipmapMode defaultMipMode() {
      return SamplerInfo.MipmapMode.NONE;
   }

   private static SamplerInfo.WrapMode defaultWrap() {
      return SamplerInfo.WrapMode.CLAMP_TO_EDGE;
   }

   public static SamplerInfo.Builder builder() {
      return new SamplerInfo.Builder();
   }

   public static final class Builder {
      private boolean filterSet;
      private SamplerInfo.Filter filter;
      private boolean mipModeSet;
      private SamplerInfo.MipmapMode mipMode;
      private boolean wrapSet;
      private SamplerInfo.WrapMode wrap;

      Builder() {
      }

      public SamplerInfo.Builder filter(SamplerInfo.Filter value) {
         this.filter = value;
         this.filterSet = true;
         return this;
      }

      public SamplerInfo.Builder mipMode(SamplerInfo.MipmapMode value) {
         this.mipMode = value;
         this.mipModeSet = true;
         return this;
      }

      public SamplerInfo.Builder wrap(SamplerInfo.WrapMode value) {
         this.wrap = value;
         this.wrapSet = true;
         return this;
      }

      public SamplerInfo build() {
         return new SamplerInfo(
            this.filterSet ? this.filter : SamplerInfo.defaultFilter(),
            this.mipModeSet ? this.mipMode : SamplerInfo.defaultMipMode(),
            this.wrapSet ? this.wrap : SamplerInfo.defaultWrap()
         );
      }

      @Override
      public String toString() {
         return "SfSamplerInfo.SfSamplerInfoBuilder(filter$value=" + this.filter + ", mipMode$value=" + this.mipMode + ", wrap$value=" + this.wrap + ")";
      }
   }

   public static enum Filter {
      NEAREST,
      LINEAR;
   }

   public static enum MipmapMode {
      NONE,
      NEAREST,
      LINEAR;
   }

   public static enum WrapMode {
      REPEAT,
      CLAMP_TO_EDGE;
   }
}
