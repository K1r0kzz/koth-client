package dev.koth.mixin;

import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameRenderer.class)
public interface FxOverlayAccessor {
    @Accessor("overlayRenderer") InGameOverlayRenderer kothFx$overlay();
}
