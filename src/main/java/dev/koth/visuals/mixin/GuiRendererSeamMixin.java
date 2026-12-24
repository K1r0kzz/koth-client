package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.koth.visuals.render.HudBlur;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({GuiRenderer.class})
public abstract class GuiRendererSeamMixin {
   @WrapOperation(
      method = {"renderPreparedDraws(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/GameRenderer;renderBlur()V"
      )}
   )
   private void kothv$seam(GameRenderer gameRenderer, Operation<Void> operation) {
      HudBlur.split(() -> operation.call(new Object[]{gameRenderer}));
   }
}
