package dev.koth.combatengine.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.render.RenderCompat;
import dev.koth.combatengine.client.event.render.WorldRenderEvent;
import dev.koth.combatengine.client.gfx.FullscreenEffects;
import dev.koth.combatengine.client.platform.Platform;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.render.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.render.fog.FogRenderer.FogType;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GameRenderer.class})
public abstract class GameRendererMixin implements Platform.RenderLoop {
   @Shadow
   @Final
   private FogRenderer fogRenderer;
   @Shadow
   @Final
   private GuiRenderer guiRenderer;

   @Shadow
   protected abstract void bobView(MatrixStack var1, float var2);

   @Shadow
   protected abstract void tiltViewWhenHurt(MatrixStack var1, float var2);

   @Inject(
      method = {"renderWorld"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/util/profiler/Profiler;swap(Ljava/lang/String;)V",
         ordinal = 0
      )}
   )
   private void captureProjection(RenderTickCounter ticks, CallbackInfo callback, @Local(ordinal = 0) Matrix4f projection) {
      FullscreenEffects.captureProjection(projection);
   }

   @Inject(
      method = {"renderWorld"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/util/profiler/Profiler;swap(Ljava/lang/String;)V",
         ordinal = 2
      )}
   )
   private void renderWorldOverlays(
      RenderTickCounter ticks,
      CallbackInfo callback,
      @Local(ordinal = 0) float tickProgress,
      @Local(ordinal = 0) Matrix4f projection,
      @Local(ordinal = 1) Matrix4f view,
      @Local MatrixStack matrices
   ) {
      if (!KothCombatClient.eventsDisabled && KothCombatClient.worldRenderer != null && KothCombatClient.commandEncoder != null) {
         MinecraftClient client = MinecraftClient.getInstance();
         Camera camera = MinecraftRenderState.getCamera(MinecraftClient.getInstance());
         RenderSystem.getModelViewStack().pushMatrix().mul(view);
         MatrixStack viewEffects = new MatrixStack();
         this.kothc$applyViewEffects(viewEffects, tickProgress);
         RenderSystem.getModelViewStack().mul(viewEffects.peek().getPositionMatrix().invert());
         WorldRenderContext context = KothCombatClient.worldRenderer;
         try {
            context.setMatrices(view, projection);
            context.beginFrame();
            new WorldRenderEvent(matrices, tickProgress, ticks.getDynamicDeltaTicks(), camera, (GameRenderer)(Object)this, projection, view, client.worldRenderer, context)
               .post();
            context.flush();
         } catch (RuntimeException | LinkageError error) {
            KothCombatClient.rendererFailed(error);
         } finally {
            RenderSystem.getModelViewStack().popMatrix();
         }
      }
   }

   @Inject(
      method = {"render"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/WorldRenderer;drawEntityOutlinesFramebuffer()V"
      )}
   )
   private void prepareEntityOutlines(CallbackInfo callback) {
      ((Platform.SceneBuffer)MinecraftClient.getInstance().worldRenderer).updateOutlineFramebufferCancellation();
   }

   @Inject(
      method = {"render"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"
      )}
   )
   private void beginMainGuiPass(CallbackInfo callback) {
      ((Platform.GuiLoop)(Object)this.guiRenderer).setMainGuiPass(true);
   }

   @Inject(
      method = {"render"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V",
         shift = Shift.AFTER
      )}
   )
   private void endMainGuiPass(CallbackInfo callback) {
      ((Platform.GuiLoop)(Object)this.guiRenderer).setMainGuiPass(false);
   }

   @Inject(
      method = {"onResized"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void deferResizeWhileOverlayPresent(int width, int height, CallbackInfo callback) {
      // On macOS (Retina, fullscreen at launch) and phones the resize during loading is the only one: never skip it there.
      if (MinecraftClient.getInstance() != null && MinecraftRenderState.getOverlay() != null && !RenderCompat.limited()) {
         callback.cancel();
      }
   }

   @Override
   public void renderGuiWithoutFog() {
      this.guiRenderer.render(this.fogRenderer.getFogBuffer(FogType.NONE));
   }

   @Unique
   private void kothc$applyViewEffects(MatrixStack matrices, float tickProgress) {
      this.tiltViewWhenHurt(matrices, tickProgress);
      if ((Boolean)MinecraftClient.getInstance().options.getBobView().getValue()) {
         this.bobView(matrices, tickProgress);
      }
   }
}
