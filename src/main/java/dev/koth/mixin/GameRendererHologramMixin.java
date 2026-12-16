package dev.koth.mixin;

import dev.koth.ui.world.DashboardHologram;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** World GUI: the dashboard is drawn into the panel texture each frame, right before the world (which shows it). */
@Mixin(GameRenderer.class)
public class GameRendererHologramMixin {
    @Shadow @Final private GuiRenderer guiRenderer;
    @Shadow @Final GuiRenderState guiState;
    @Shadow @Final private FogRenderer fogRenderer;

    @Inject(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/GameRenderer;renderWorld(Lnet/minecraft/client/render/RenderTickCounter;)V"))
    private void koth$drawWorldGui(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        if (DashboardHologram.isOpen()) DashboardHologram.renderTexture(guiRenderer, guiState, fogRenderer, tickCounter.getDynamicDeltaTicks());
    }
}
