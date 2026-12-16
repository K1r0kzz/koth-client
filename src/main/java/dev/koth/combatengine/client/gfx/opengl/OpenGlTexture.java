package dev.koth.combatengine.client.gfx.opengl;

import dev.koth.combatengine.client.gfx.texture.Texture;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL42C;

public class OpenGlTexture extends Texture {
   public final int textureId;
   public final int internalFormat;
   public final int pixelFormat;
   public final int pixelType;
   public final boolean imported;
   public final boolean immutableStorage;
   public final int target;

   public OpenGlTexture(int width, int height, int depth, TextureInfo.TextureFormat format, int usage, int mipCount) {
      super(width, height, depth, format, usage, mipCount);
      this.target = depth > 1 ? '聯' : 3553;
      this.internalFormat = OpenGlTextureFormats.internalFormat(format);
      this.pixelFormat = OpenGlTextureFormats.pixelFormat(format);
      this.pixelType = OpenGlTextureFormats.pixelType(format);
      this.imported = false;
      this.textureId = GL30C.glGenTextures();
      this.immutableStorage = (usage & 2) != 0;
      int previousTexture = GL30C.glGetInteger(bindingQuery(this.target));
      GL30C.glBindTexture(this.target, this.textureId);
      if (this.immutableStorage) {
         if (this.target == 32879) {
            GL42C.glTexStorage3D(this.target, mipCount, this.internalFormat, width, height, depth);
         } else {
            GL42C.glTexStorage2D(this.target, mipCount, this.internalFormat, width, height);
         }
      }

      this.views = new TextureView[mipCount];

      for (int mip = 0; mip < mipCount; mip++) {
         this.views[mip] = new OpenGlTextureView(this, mip, 1, !this.immutableStorage);
      }

      GL30C.glTexParameteri(this.target, 33084, 0);
      GL30C.glTexParameteri(this.target, 33085, mipCount - 1);
      GL30C.glBindTexture(this.target, previousTexture);
   }

   public static int bindingQuery(int target) {
      return target == 32879 ? 32874 : 32873;
   }

   public static OpenGlTexture importTexture(int width, int height, TextureInfo.TextureFormat format, int textureId, int internalFormat) {
      return new OpenGlTexture(width, height, format, textureId, internalFormat, true);
   }

   private OpenGlTexture(int width, int height, TextureInfo.TextureFormat format, int textureId, int internalFormat, boolean imported) {
      super(width, height, format, 1, 1);
      this.internalFormat = internalFormat;
      this.pixelFormat = OpenGlTextureFormats.pixelFormat(format);
      this.pixelType = OpenGlTextureFormats.pixelType(format);
      this.textureId = textureId;
      this.imported = imported;
      this.immutableStorage = false;
      this.target = 3553;
      this.views = new OpenGlTextureView[]{new OpenGlTextureView(this, 0, 1, false)};
   }

   @Override
   public void destroy() {
      for (TextureView view : this.views) {
         if (view instanceof OpenGlTextureView glView) {
            glView.destroy();
         }
      }

      GL30C.glDeleteTextures(this.textureId);
   }
}
