package dev.koth.mixin;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Real world FOV (with sprint/zoom multiplier) for projecting world points to the HUD. */
@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
    @Invoker("getFov") float koth$getFov(Camera camera, float tickDelta, boolean changingFov);
}
