package dev.koth.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.state.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets KothQuadBatch hand Minecraft one element made of many quads. */
@Mixin(DrawContext.class)
public interface DrawContextStateAccessor {
    @Accessor("state")
    GuiRenderState koth$state();
}
