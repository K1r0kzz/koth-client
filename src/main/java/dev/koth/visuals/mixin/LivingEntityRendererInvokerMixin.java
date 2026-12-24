package dev.koth.visuals.mixin;

import net.minecraft.client.render.entity.LivingEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({LivingEntityRenderer.class})
public interface LivingEntityRendererInvokerMixin {
   @Invoker("getLyingPositionRotationDegrees")
   float kothv$flipDegrees();
}
