package dev.koth.visuals.mixin;

import net.minecraft.client.render.WorldRenderer;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({WorldRenderer.class})
public interface WorldRendererInvokerMixin {
   @Invoker("scheduleSectionRender")
   void kothv$setBlockDirty(BlockPos pos, boolean important);
}
