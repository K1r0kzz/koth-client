package dev.koth.mixin;

import net.minecraft.client.util.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Window.class)
public interface StreamproofWindowAccessor {
    /** Re-applies fullscreen, so it switches between exclusive and borderless when streamproof turns on or off. */
    @Invoker("updateWindowRegion")
    void koth$updateWindowRegion();
}
