package dev.koth.mixin;

import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(InGameOverlayRenderer.class)
public interface FxFloatingItemInvoker {
    @Invoker("tickFloatingItemTimer") void kothFx$tickFloatingItem();
}
