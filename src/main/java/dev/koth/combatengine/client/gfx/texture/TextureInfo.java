package dev.koth.combatengine.client.gfx.texture;

public final class TextureInfo {
   public final int width;
   public final int height;
   public final int depth;
   public final TextureInfo.TextureFormat format;
   public final int usage;
   public final int mipCount;

   TextureInfo(int width, int height, int depth, TextureInfo.TextureFormat format, int usage, int mipCount) {
      this.width = width;
      this.height = height;
      this.depth = depth;
      this.format = format;
      this.usage = usage;
      this.mipCount = mipCount;
   }

   private static int defaultDepth() {
      return 1;
   }

   private static int defaultMipCount() {
      return 1;
   }

   public static TextureInfo.Builder builder() {
      return new TextureInfo.Builder();
   }

   public static final class Builder {
      private int width;
      private int height;
      private int depth;
      private boolean depthSet;
      private TextureInfo.TextureFormat format;
      private int usage;
      private int mipCount;
      private boolean mipCountSet;

      public TextureInfo.Builder width(int width) {
         this.width = width;
         return this;
      }

      public TextureInfo.Builder height(int height) {
         this.height = height;
         return this;
      }

      public TextureInfo.Builder depth(int depth) {
         this.depth = depth;
         this.depthSet = true;
         return this;
      }

      public TextureInfo.Builder format(TextureInfo.TextureFormat format) {
         this.format = format;
         return this;
      }

      public TextureInfo.Builder usage(int usage) {
         this.usage = usage;
         return this;
      }

      public TextureInfo.Builder mipCount(int mipCount) {
         this.mipCount = mipCount;
         this.mipCountSet = true;
         return this;
      }

      public TextureInfo build() {
         return new TextureInfo(
            this.width,
            this.height,
            this.depthSet ? this.depth : TextureInfo.defaultDepth(),
            this.format,
            this.usage,
            this.mipCountSet ? this.mipCount : TextureInfo.defaultMipCount()
         );
      }

      @Override
      public String toString() {
         return "SfTextureInfo.SfTextureInfoBuilder(width="
            + this.width
            + ", height="
            + this.height
            + ", depth$value="
            + this.depth
            + ", format="
            + this.format
            + ", usage="
            + this.usage
            + ", mipCount$value="
            + this.mipCount
            + ")";
      }
   }

   public static enum TextureAccess {
      UNDEFINED,
      SAMPLED,
      STORAGE_READ,
      STORAGE_WRITE,
      COLOR_ATTACHMENT,
      DEPTH_ATTACHMENT,
      TRANSFER_READ,
      TRANSFER_WRITE,
      PRESENT;
   }

   public static enum TextureFormat {
      Depth32Float(4, true, false),
      Depth32FloatStencil8(5, true, true),
      Depth24UnormStencil8(4, true, true),
      Depth24UnormX8(4, true, false),
      BGRA8Unorm(4, false, false),
      RGBA8Unorm(4, false, false),
      RGBA32Float(16, false, false),
      RGBA16Uint(8, false, false);

      public final int bytesPerPixel;
      public final boolean depth;
      public final boolean stencil;

      private TextureFormat(int bytesPerPixel, boolean depth, boolean stencil) {
         this.bytesPerPixel = bytesPerPixel;
         this.depth = depth;
         this.stencil = stencil;
      }
   }

   public static enum TextureLayout {
      UNDEFINED,
      GENERAL,
      SHADER_READ_ONLY,
      COLOR_ATTACHMENT,
      DEPTH_ATTACHMENT,
      TRANSFER_SRC,
      TRANSFER_DST,
      PRESENT;
   }
}
