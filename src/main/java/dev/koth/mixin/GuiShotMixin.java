package dev.koth.mixin;

import dev.koth.ui.world.GuiShot;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.render.BannerResultGuiElementRenderer;
import net.minecraft.client.gui.render.BookModelGuiElementRenderer;
import net.minecraft.client.gui.render.EntityGuiElementRenderer;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.PlayerSkinGuiElementRenderer;
import net.minecraft.client.gui.render.ProfilerChartGuiElementRenderer;
import net.minecraft.client.gui.render.SignGuiElementRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.render.BufferBuilderStorage;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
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

/** Setup wizard previews: a KOTH GUI is drawn into its own texture right before Minecraft draws its GUI. */
@Mixin(GameRenderer.class)
abstract class GuiShotMixin {
    @Shadow @Final private MinecraftClient client;
    @Shadow @Final private FogRenderer fogRenderer;
    @Shadow @Final private BufferBuilderStorage buffers;
    @Shadow @Final private OrderedRenderCommandQueueImpl orderedRenderCommandQueue;
    @Shadow @Final private RenderDispatcher entityRenderDispatcher;

    @Unique private GuiRenderState koth$shotState;
    /** Its own renderer, set up like Minecraft's, so the two never share buffers within a frame. */
    @Unique private GuiRenderer koth$shotRenderer;

    @Inject(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/render/state/GuiRenderState;clear()V", ordinal = 0))
    private void koth$drawShots(RenderTickCounter tickCounter, boolean tick, CallbackInfo callback) {
        if (!client.isFinishedLoading() || client.getOverlay() != null) return;
        GuiShot shot = GuiShot.next();
        if (shot == null) return;
        if (koth$shotRenderer == null) {
            koth$shotState = new GuiRenderState();
            var immediate = buffers.getEntityVertexConsumers();
            var atlases = client.getAtlasManager();
            koth$shotRenderer = new GuiRenderer(koth$shotState, immediate, orderedRenderCommandQueue, entityRenderDispatcher,
                List.of(
                    new EntityGuiElementRenderer(immediate, client.getEntityRenderDispatcher()),
                    new PlayerSkinGuiElementRenderer(immediate),
                    new BookModelGuiElementRenderer(immediate),
                    new BannerResultGuiElementRenderer(immediate, atlases),
                    new SignGuiElementRenderer(immediate, atlases),
                    new ProfilerChartGuiElementRenderer(immediate)));
        }
        shot.render(client, koth$shotRenderer, koth$shotState, fogRenderer.getFogBuffer(FogRenderer.FogType.NONE),
            tickCounter.getDynamicDeltaTicks());
        koth$shotRenderer.incrementFrame();
    }
}
