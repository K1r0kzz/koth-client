package dev.koth.mixin;

import dev.koth.combat.Port;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pvp TickEvent24: once per frame, before the world is drawn. */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void kothPort$frame(RenderTickCounter counter, boolean tick, CallbackInfo ci) { Port.frame(); }
}
