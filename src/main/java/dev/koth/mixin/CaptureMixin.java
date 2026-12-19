package dev.koth.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.koth.hud.KothCapture;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.gui.render.BannerResultGuiElementRenderer;
import net.minecraft.client.gui.render.BookModelGuiElementRenderer;
import net.minecraft.client.gui.render.EntityGuiElementRenderer;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.PlayerSkinGuiElementRenderer;
import net.minecraft.client.gui.render.ProfilerChartGuiElementRenderer;
import net.minecraft.client.gui.render.SignGuiElementRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.screen.DebugOptionsScreen;
import net.minecraft.client.render.BufferBuilderStorage;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import net.minecraft.client.render.command.RenderDispatcher;
import net.minecraft.client.render.fog.FogRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Streamproof's two frames. The public one gets the vanilla hand, screen effects, HUD and screens (KOTH hooks stand
 * aside while {@link KothCapture#publicPass()} is true); the private one is Minecraft's frame as usual.
 */
@Mixin(value = GameRenderer.class)
abstract class CaptureMixin {
    @Shadow @Final private MinecraftClient client;
    @Shadow @Final private FogRenderer fogRenderer;
    @Shadow @Final private BufferBuilderStorage buffers;
    @Shadow @Final private OrderedRenderCommandQueueImpl orderedRenderCommandQueue;
    @Shadow @Final private RenderDispatcher entityRenderDispatcher;
    @Shadow @Final GuiRenderState guiState;

    @Unique private GuiRenderState koth$publicState;

    @Inject(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At("HEAD"))
    private void koth$startCaptureFrame(RenderTickCounter tickCounter, boolean tick, CallbackInfo callback) {
        KothCapture.startFrame();
    }

    @WrapOperation(method = "renderWorld", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/GameRenderer;renderHand(FZLorg/joml/Matrix4f;)V"))
    private void koth$handOnBothFrames(GameRenderer renderer, float tickDelta, boolean sleeping, org.joml.Matrix4f matrix,
                                       Operation<Void> renderHand) {
        KothCapture.renderHand(() -> renderHand.call(renderer, tickDelta, sleeping, matrix), this::koth$flushQueued);
    }

    @WrapOperation(method = "renderWorld", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/hud/InGameOverlayRenderer;renderOverlays(ZFLnet/minecraft/client/render/command/OrderedRenderCommandQueue;)V"))
    private void koth$screenEffectsOnBothFrames(InGameOverlayRenderer overlays, boolean sleeping, float tickDelta,
                                               OrderedRenderCommandQueue queue, Operation<Void> renderOverlays) {
        KothCapture.renderScreenEffects(() -> renderOverlays.call(overlays, sleeping, tickDelta, queue), this::koth$flushQueued);
    }

    /** Draws what the hand and the screen effects queued, onto whatever the main framebuffer points at now. */
    @Unique
    private void koth$flushQueued() {
        entityRenderDispatcher.render();
        buffers.getEntityVertexConsumers().draw();
    }

    /** Right before Minecraft extracts its own GUI: the public GUI first, with its own renderer. */
    @Inject(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/render/state/GuiRenderState;clear()V", ordinal = 0))
    private void koth$publicGui(RenderTickCounter tickCounter, boolean tick, CallbackInfo callback) {
        if (!KothCapture.beginPublicGui()) return;
        try {
            GuiRenderer renderer = koth$publicRenderer();
            koth$publicState.clear();
            boolean loaded = client.isFinishedLoading();
            boolean inWorld = loaded && tick && client.world != null;
            int mouseX = (int) client.mouse.getScaledX(client.getWindow());
            int mouseY = (int) client.mouse.getScaledY(client.getWindow());
            float delta = tickCounter.getDynamicDeltaTicks();
            DrawContext context = new DrawContext(client, koth$publicState, mouseX, mouseY);
            if (inWorld) client.inGameHud.render(context, tickCounter);
            if (client.getOverlay() == null && loaded && client.currentScreen != null
                && !KothCapture.isPrivate(client.currentScreen)) {
                client.currentScreen.renderWithTooltip(context, mouseX, mouseY, delta);
            }
            if (inWorld) client.inGameHud.renderAutosaveIndicator(context, tickCounter);
            if (loaded) client.getToastManager().draw(context);
            if (!(client.currentScreen instanceof DebugOptionsScreen)) client.inGameHud.renderDebugHud(context);
            client.inGameHud.renderDeferredSubtitles();
            renderer.render(fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
            renderer.incrementFrame();
        } finally {
            KothCapture.endPublicGui();
        }
    }

    /** With a KOTH screen open the cursor is drawn here, on the private frame only. */
    @Inject(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"))
    private void koth$privateCursor(RenderTickCounter tickCounter, boolean tick, CallbackInfo callback,
                                    @Local DrawContext context) {
        if (!KothCapture.active()) return;
        guiState.createNewRootLayer();
        KothCapture.drawPrivateCursor(context);
    }

    /** A second GUI renderer, set up like Minecraft's, so the two passes never share buffers within a frame. */
    @Unique
    private GuiRenderer koth$publicRenderer() {
        if (KothCapture.publicGuiRenderer() instanceof GuiRenderer existing && koth$publicState != null) return existing;
        koth$publicState = new GuiRenderState();
        var immediate = buffers.getEntityVertexConsumers();
        var atlases = client.getAtlasManager();
        GuiRenderer renderer = new GuiRenderer(koth$publicState, immediate, orderedRenderCommandQueue, entityRenderDispatcher,
            List.of(
                new EntityGuiElementRenderer(immediate, client.getEntityRenderDispatcher()),
                new PlayerSkinGuiElementRenderer(immediate),
                new BookModelGuiElementRenderer(immediate),
                new BannerResultGuiElementRenderer(immediate, atlases),
                new SignGuiElementRenderer(immediate, atlases),
                new ProfilerChartGuiElementRenderer(immediate)));
        KothCapture.setPublicGuiRenderer(renderer);
        return renderer;
    }
}
