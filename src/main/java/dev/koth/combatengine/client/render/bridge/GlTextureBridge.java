package dev.koth.combatengine.client.render.bridge;

import com.mojang.blaze3d.opengl.GlConst;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.opengl.OpenGlDevice;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import net.minecraft.client.texture.GlTexture;

public final class GlTextureBridge {
   private static final int COLOR_ATTACHMENT_STAGE = 2;
   private static final int DEPTH_ATTACHMENT_STAGE = 8;

   private GlTextureBridge() {
   }

   public static boolean isYFlipped() {
      return true;
   }

   public static TextureView importColor(RenderDevice device, GpuTextureView source) {
      return importView(device, source, TextureInfo.TextureFormat.BGRA8Unorm);
   }

   public static TextureView importView(RenderDevice device, GpuTextureView source, TextureInfo.TextureFormat format) {
      TextureView view = importStorage(device, source, format);
      view.access = format.depth ? TextureInfo.TextureAccess.DEPTH_ATTACHMENT : TextureInfo.TextureAccess.COLOR_ATTACHMENT;
      view.layout = TextureInfo.TextureLayout.GENERAL;
      view.stages = format.depth ? 8 : 2;
      view.yFlipped = isYFlipped();
      return view;
   }

   private static TextureView importStorage(RenderDevice device, GpuTextureView source, TextureInfo.TextureFormat format) {
      int width = source.getWidth(0);
      int height = source.getHeight(0);
      if (device instanceof OpenGlDevice openGl) {
         GlTexture texture = (GlTexture)source.texture();
         return openGl.importTextureView(texture.getGlId(), width, height, format, GlConst.toGlInternalId(texture.getFormat()));
      } else {
         throw new IllegalStateException("Vulkan is only supported on 26.2+");
      }
   }
}
