package dev.koth.mixin;

import dev.koth.ui.world.DashboardHologram;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** World GUI: while the dashboard is drawn for the panel, the GUI renderer draws into the panel texture. */
@Mixin(GuiRenderer.class)
public class GuiRendererHologramMixin {
    @Redirect(method = "renderPreparedDraws", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/MinecraftClient;getFramebuffer()Lnet/minecraft/client/gl/Framebuffer;"))
    private Framebuffer koth$hologramTarget(MinecraftClient client) {
        if (dev.koth.hud.KothCapture.publicPass()) return client.getFramebuffer();
        Framebuffer panel = DashboardHologram.drawingTarget();
        return panel != null ? panel : client.getFramebuffer();
    }
}
