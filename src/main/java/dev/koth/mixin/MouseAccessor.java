package dev.koth.mixin;

import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Pvp RenderHelper36: presses a mouse button through Mouse.onMouseButton, like a real click. */
@Mixin(Mouse.class)
public interface MouseAccessor {
    @Invoker("onMouseButton") void kothPort$onMouseButton(long window, MouseInput input, int action);
}
