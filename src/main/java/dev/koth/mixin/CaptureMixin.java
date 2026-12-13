package dev.koth.mixin;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogRenderer;
import dev.koth.client.KothClient;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.koth.hud.KothCapture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GameRenderer.class)
abstract class CaptureMixin {
    @Shadow @Final private GuiRenderer guiRenderer;
    @Shadow @Final private FogRenderer fogRenderer;
    @Shadow @Final net.minecraft.client.gui.render.state.GuiRenderState guiState;

    /** Streamproof › hide visuals: the hand goes on the clean world too. */
    @WrapOperation(method = "renderWorld", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/GameRenderer;renderHand(FZLorg/joml/Matrix4f;)V"))
    private void koth$handOnBothFrames(GameRenderer renderer, float tickDelta, boolean sleeping, org.joml.Matrix4f matrix,
                                       Operation<Void> renderHand) {
        KothCapture.renderHand(() -> renderHand.call(renderer, tickDelta, sleeping, matrix));
    }

    @Inject(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At("HEAD"))
    private void koth$startCaptureFrame(RenderTickCounter tickCounter, boolean tick, CallbackInfo callback) {
        KothCapture.startFrame();
    }

    @WrapOperation(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/hud/InGameHud;render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"))
    private void koth$separateHud(InGameHud hud, DrawContext graphics, RenderTickCounter tickCounter,
                                  Operation<Void> renderHud) {
        KothCapture.beginHud();
        try {
            renderHud.call(hud, graphics, tickCounter);
        } finally {
            KothCapture.endHud();
        }
    }

    @WrapOperation(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/screen/Screen;renderWithTooltip(Lnet/minecraft/client/gui/DrawContext;IIF)V"))
    private void koth$separateDashboard(Screen screen, DrawContext graphics, int mouseX, int mouseY,
                                        float tickDelta, Operation<Void> renderScreen) {
        if (KothCapture.isPrivateScreen(screen)) {
            koth$savePublicGui();
            KothCapture.submitLocalHud();
        }
        renderScreen.call(screen, graphics, mouseX, mouseY, tickDelta);
    }

    @Inject(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"))
    private void koth$separateRemainingHud(RenderTickCounter tickCounter, boolean tick, CallbackInfo callback) {
        if (!KothCapture.hasPendingHud() && !KothCapture.hasCleanWorld()) return;
        if (!KothCapture.hasPublicFrame()) koth$savePublicGui();
        KothCapture.submitLocalHud();
    }

    @Inject(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At("RETURN"))
    private void koth$presentCaptureFrame(RenderTickCounter tickCounter, boolean tick, CallbackInfo callback) {
        KothCapture.present();
    }

    @Unique
    private void koth$savePublicGui() {
        var fog = fogRenderer.getFogBuffer(FogRenderer.FogType.NONE);
        if (!KothCapture.hasCleanWorld()) {
            guiRenderer.render(fog);
            KothCapture.savePublicFrame();
            return;
        }
        // The vanilla HUD (and any open vanilla screen) is drawn on both frames: first on the one with visuals,
        // then on the clean world, which becomes the captured frame. Then the visuals frame comes back for the
        // KOTH HUD, and the emptied GUI state finishes the GUI renderer's frame without drawing anything twice.
        var gui = (dev.koth.mixin.StreamproofGuiAccessor) guiRenderer;
        try {
            gui.koth$prepare();
            gui.koth$renderPreparedDraws(fog);
            KothCapture.swapToClean();
            gui.koth$renderPreparedDraws(fog);
            KothCapture.savePublicFrame();
            KothCapture.restoreVisuals();
        } finally {
            // The meshes above are already closed. Left in these lists, the renderer's own pass below would read
            // them again, which crashes once the window is resized (F11) and their memory is gone.
            gui.koth$preparations().clear();
            gui.koth$draws().clear();
            guiState.clear();
        }
        guiRenderer.render(fog);
    }
}
