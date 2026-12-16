package dev.koth.combatengine.client.render.bridge;

import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.combatengine.client.gfx.surface.RenderTargetLease;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public final class MinecraftRenderPass implements RenderTargetLease {
   private final RenderPass pass;
   private final int width;
   private final int height;

   public MinecraftRenderPass(GpuTextureView color, OptionalInt clearColor, GpuTextureView depth, OptionalDouble clearDepth) {
      this.width = color.getWidth(0);
      this.height = color.getHeight(0);
      this.pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KOTH", color, clearColor, depth, clearDepth);
   }

   @Override
   public int width() {
      return this.width;
   }

   @Override
   public int height() {
      return this.height;
   }

   @Override
   public boolean isYFlipped() {
      return true;
   }

   @Override
   public void close() {
      this.pass.close();
   }
}
