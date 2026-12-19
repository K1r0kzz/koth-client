package dev.koth.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.koth.ui.world.GuiShot;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Setup wizard previews: while one is drawn, the GUI renderer draws into its texture instead of the screen. */
@Mixin(GuiRenderer.class)
abstract class GuiShotTargetMixin {
    @WrapOperation(method = "renderPreparedDraws", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/MinecraftClient;getFramebuffer()Lnet/minecraft/client/gl/Framebuffer;"))
    private Framebuffer koth$shotTarget(MinecraftClient client, Operation<Framebuffer> getFramebuffer) {
        Framebuffer shot = GuiShot.drawingTarget();
        return shot != null ? shot : getFramebuffer.call(client);
    }
}
