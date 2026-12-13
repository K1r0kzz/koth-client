package dev.koth.mixin;

import dev.koth.render.KothQuadBatch;
import net.minecraft.client.gui.ScreenRect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** The scissor DrawContext is using now, for KothQuadBatch (its own elements need the same clip). */
@Mixin(targets = "net.minecraft.client.gui.DrawContext$ScissorStack")
abstract class ScissorStackPeekMixin implements KothQuadBatch.ScissorPeek {
    @Shadow
    public abstract ScreenRect peekLast();

    @Override
    public ScreenRect koth$peek() {
        return peekLast();
    }
}
