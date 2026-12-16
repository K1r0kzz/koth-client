package dev.koth.combatengine.client.render.texture;

import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.render.bridge.GlTextureBridge;

final class BorrowedTextureViewCache {
   private GpuTextureView source;
   private TextureView view;

   TextureView get(RenderDevice device, GpuTextureView nextSource) {
      if (this.source != nextSource) {
         this.source = nextSource;
         this.view = GlTextureBridge.importColor(device, nextSource);
      }

      return this.view;
   }
}
