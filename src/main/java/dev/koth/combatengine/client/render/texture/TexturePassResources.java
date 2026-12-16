package dev.koth.combatengine.client.render.texture;

import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.texture.Texture;

public record TexturePassResources(Texture outline, Texture horizontalBlur, Texture verticalBlur) {
   public void release(RenderDevice device) {
      device.release(this.outline);
      device.release(this.horizontalBlur);
      device.release(this.verticalBlur);
   }
}
