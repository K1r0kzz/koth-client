package dev.koth.combatengine.client.render.ui;

import dev.koth.combatengine.client.gfx.device.RenderDevice;
import org.joml.Matrix4f;

public final class GuiProjection {
   private GuiProjection() {
   }

   public static Matrix4f create(RenderDevice device) {
      return new Matrix4f().ortho(0.0F, GuiDimensions.width(), GuiDimensions.height(), 0.0F, -1000.0F, 1000.0F, device.isVulkan());
   }
}
