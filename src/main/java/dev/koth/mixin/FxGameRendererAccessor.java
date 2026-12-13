package dev.koth.mixin;

import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameRenderer.class)
public interface FxGameRendererAccessor {
    @Accessor("guiRenderer") GuiRenderer kothFx$guiRenderer();
}
