package dev.koth.combatengine.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.vertex.VertexFormat.IndexType;
import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.render.HudRenderEvent;
import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gui.ClientScreen;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.platform.Platform;
import dev.koth.combatengine.client.render.FramebufferBlur;
import dev.koth.combatengine.client.render.bridge.DrawContextAdapter;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.render.player.PlayerPreviewRenderer;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import java.util.OptionalInt;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GuiRenderer.class})
public abstract class GuiRendererMixin implements Platform.GuiLoop {
   @Shadow
   @Final
   private GuiRenderState state;
   @Unique
   private boolean kothc$mainGuiPass;
   @Unique
   private boolean kothc$pendingHud;
   @Unique
   private boolean kothc$drawHudBeforeBlur;
   @Unique
   private boolean kothc$mirrorDraws;

   @Unique
   private static boolean kothc$shouldDeferHud() {
      try {
         Class.forName(RotationPriority.class.getName(), true, RotationPriority.class.getClassLoader());
         Class.forName(Screen.class.getName(), true, Screen.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }

      Screen screen = MinecraftRenderState.getScreen();
      return screen instanceof ClientScreen ? true : screen == null && !MinecraftRenderState.hasOverlay();
   }

   @Inject(
      method = {"render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/render/GuiRenderer;prepare()V"
      )}
   )
   private void prepareHudPass(CallbackInfo callback) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      this.kothc$pendingHud = false;
      this.kothc$drawHudBeforeBlur = false;
      this.kothc$mirrorDraws = false;
      if (this.kothc$mainGuiPass
         && !KothCombatClient.eventsDisabled
         && KothCombatClient.uiRenderer != null
         && KothCombatClient.commandEncoder != null
         && MinecraftClient.getInstance().world != null) {
         try {
            if (!KothCombatClient.externalRendererActive && MinecraftRenderState.getScreen() instanceof ClientScreen) {
               KothCombatClient.uiRenderer.updateBackdrop();
            }

            KothCombatClient.uiRenderer.renderPendingItems();
            PlayerPreviewRenderer.beginFrame();
         } catch (RuntimeException | LinkageError error) {
            KothCombatClient.rendererFailed(error);
            return;
         }

         if (kothc$shouldDeferHud() || !MinecraftRenderState.hasOverlay()) {
            this.kothc$pendingHud = true;
            if (!kothc$shouldDeferHud()) {
               this.kothc$drawHudBeforeBlur = ((Platform.GuiState)(Object)this.state).prepareScreenBlurLayer();
            }
         } else if (!KothCombatClient.externalRendererActive) {
            this.kothc$renderHud(false);
         }
      }
   }

   @WrapOperation(
      method = {"renderPreparedDraws"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/GameRenderer;renderBlur()V"
      )}
   )
   private void renderHudAtBlur(GameRenderer renderer, Operation<Void> original) {
      if (dev.koth.hud.KothCapture.publicPass()) { original.call(renderer); return; }
      if (this.kothc$drawHudBeforeBlur) {
         this.kothc$drawHudBeforeBlur = false;
         this.kothc$pendingHud = false;
         if (KothCombatClient.externalRendererActive) {
            this.kothc$mirrorDraws = true;
            this.kothc$renderHudToOverlay();
         } else {
            this.kothc$renderHud(false);
         }
      }

      if (!((Platform.GuiState)(Object)this.state).isScreenBlurLayerInstalled()) {
         original.call(new Object[]{renderer});
         if (this.kothc$mirrorDraws) {
            KothCombatClient.externalRenderer.framebufferBlur().applyBlur();
         }
      }
   }

   @WrapOperation(
      method = {"renderPreparedDraws"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Ljava/util/function/Supplier;Lnet/minecraft/client/gl/Framebuffer;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/vertex/VertexFormat$IndexType;II)V",
         ordinal = 1
      )}
   )
   private void mirrorGuiDraw(
      GuiRenderer renderer,
      Supplier<String> label,
      Framebuffer target,
      GpuBufferSlice dynamicTransforms,
      GpuBufferSlice fog,
      GpuBuffer indices,
      IndexType indexType,
      int start,
      int end,
      Operation<Void> original
   ) {
      if (dev.koth.hud.KothCapture.publicPass()) { original.call(renderer, label, target, dynamicTransforms, fog, indices, indexType, start, end); return; }
      original.call(new Object[]{renderer, label, target, dynamicTransforms, fog, indices, indexType, start, end});
      if (this.kothc$mirrorDraws) {
         Framebuffer overlay = KothCombatClient.externalRenderer.framebufferBlur().framebuffer();
         original.call(new Object[]{renderer, label, overlay, dynamicTransforms, fog, indices, indexType, start, end});
      }
   }

   @Inject(
      method = {"render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/render/GuiRenderer;renderPreparedDraws(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V",
         shift = Shift.AFTER
      )}
   )
   private void finishPendingHud(CallbackInfo callback) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      if (this.kothc$pendingHud) {
         this.kothc$pendingHud = false;
         this.kothc$drawHudBeforeBlur = false;
         this.kothc$renderHud(false);
      }
   }

   @Unique
   private void kothc$renderHud(boolean updateBackdrop) {
      UiRenderer renderer = KothCombatClient.uiRenderer;
      if (renderer == null) {
         return;
      }

      try {
         if (updateBackdrop) {
            renderer.updateBackdrop();
         }

         renderer.beginFrame();
         this.kothc$postHudEvent();
         renderer.endFrame();
      } catch (RuntimeException | LinkageError error) {
         KothCombatClient.rendererFailed(error);
      }
   }

   @Unique
   private void kothc$renderHudToOverlay() {
      FramebufferBlur overlay = KothCombatClient.externalRenderer.framebufferBlur();
      overlay.captureMainFramebuffer();
      CommandEncoder encoder = KothCombatClient.commandEncoder;
      KothCombatClient.worldRenderer.beginTarget(encoder, overlay.colorTexture(), OptionalInt.empty());
      KothCombatClient.uiRenderer.beginFrame(encoder, overlay.colorTexture(), overlay.depthTexture(), OptionalInt.empty());
      this.kothc$postHudEvent();
      KothCombatClient.uiRenderer.endFrame();
   }

   @Unique
   private void kothc$postHudEvent() {
      MinecraftClient client = MinecraftClient.getInstance();
      int mouseX = (int)client.mouse.getScaledX(client.getWindow());
      int mouseY = (int)client.mouse.getScaledY(client.getWindow());
      DrawContext drawContext = new DrawContext(client, this.state, mouseX, mouseY);
      UiRenderer renderer = KothCombatClient.uiRenderer;
      new HudRenderEvent(
            new MatrixStack(), client.getRenderTickCounter().getTickProgress(true), DrawContextAdapter.wrap(drawContext), renderer, renderer.backdropTexture
         )
         .post();
   }

   @Override
   public void setMainGuiPass(boolean mainGuiPass) {
      this.kothc$mainGuiPass = mainGuiPass;
   }
}
