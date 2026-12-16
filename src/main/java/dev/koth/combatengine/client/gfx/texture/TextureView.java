package dev.koth.combatengine.client.gfx.texture;

import dev.koth.combatengine.client.gfx.resource.GpuResource;

public abstract class TextureView extends GpuResource {
   public final Texture texture;
   public final int baseMipLevel;
   public final int mipCount;
   public final TextureInfo.TextureFormat format;
   public TextureInfo.TextureAccess access = TextureInfo.TextureAccess.UNDEFINED;
   public TextureInfo.TextureLayout layout = TextureInfo.TextureLayout.UNDEFINED;
   public int stages = 16;
   public boolean yFlipped;
   public boolean keepGeneralLayout;

   public TextureView(Texture texture, int baseMipLevel, int mipCount) {
      this.texture = texture;
      this.baseMipLevel = baseMipLevel;
      this.mipCount = mipCount;
      this.format = texture.format;
   }

   public int width(int relativeMipLevel) {
      return Math.max(1, this.texture.width >> this.baseMipLevel + relativeMipLevel);
   }

   public int height(int relativeMipLevel) {
      return Math.max(1, this.texture.height >> this.baseMipLevel + relativeMipLevel);
   }

   public int depth(int relativeMipLevel) {
      return Math.max(1, this.texture.depth >> this.baseMipLevel + relativeMipLevel);
   }

   @Override
   public abstract void destroy();
}
