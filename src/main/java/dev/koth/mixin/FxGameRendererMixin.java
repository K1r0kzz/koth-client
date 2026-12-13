package dev.koth.mixin;

import dev.koth.FxVisuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** KothVisuals GameRendererMixin: the KothVisuals HUD pass at the end of the frame, in GUI coordinates. */
@Mixin(GameRenderer.class)
public class FxGameRendererMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void kothFx$hudPass(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        var window = MinecraftClient.getInstance().getWindow();
        var gui = ((FxGameRendererAccessor)this).kothFx$guiRenderer();
        if (gui == null) return;
        var projection = ((FxGuiRendererAccessor)gui).kothFx$projection();
        if (projection == null) return;
        FxVisuals.renderHud(((FxProjectionInvoker)projection).kothFx$matrix((float)window.getFramebufferWidth() / window.getScaleFactor(),
            (float)window.getFramebufferHeight() / window.getScaleFactor()));
    }
}
