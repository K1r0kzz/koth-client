package dev.koth.engine.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.koth.engine.categories.misc.CustomCrosshair;
import dev.koth.engine.categories.movement.Freecam;
import dev.koth.engine.categories.visuals.ShowHUD;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.gui.ScreenSoundsUtils;
import dev.koth.engine.gui.TickProgress;
import dev.koth.engine.render.ClampMatrixUtils;
import dev.koth.engine.render.KothRoundedUtils;
import dev.koth.engine.utils.HotbarHud;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({InGameHud.class})
public class MixinInGameHud {
   @Unique
   private boolean kothTextLifted;

   @Inject(
      at = {@At("HEAD")},
      method = {"method_1753(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"},
      cancellable = true
   )
   private void onRender(DrawContext context, RenderTickCounter renderTickCounter, CallbackInfo callbackInfo) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      ShowHUD.updateTotemsHotbar();
      if (ScreenSoundsUtils.isScreenGuiApiOpen()) {
         ClampMatrixUtils.renderFlag(context, renderTickCounter.getTickProgress(false));
         callbackInfo.cancel();
      } else if (ScreenSoundsUtils.isNoScreenOpen()) {
         TickProgress event = new TickProgress(context, renderTickCounter.getTickProgress(false));
         KothRoundedUtils.update();

         try {
            ModuleRegistry.dispatchRender2D(event);
         } finally {
            KothRoundedUtils.updateBufferCloseCount();
         }
      }
   }

   @Inject(
      at = {@At("HEAD")},
      method = {"method_55802(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"},
      cancellable = true
   )
   private void onRenderChat(DrawContext drawContext, RenderTickCounter renderTickCounter, CallbackInfo callbackInfo) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      if (ScreenSoundsUtils.isGuiClickApiOpen()) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      at = {@At("HEAD")},
      cancellable = true,
      method = {"method_55803(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V", "method_70837(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V", "method_55800(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V", "method_55801(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V", "method_55804(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"}
   )
   private void onRenderServerHudLayer(DrawContext drawContext, RenderTickCounter renderTickCounter, CallbackInfo callbackInfo) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      if (ScreenSoundsUtils.isGuiClickApiOpen()) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      at = {@At("HEAD")},
      method = {"method_1736(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"},
      cancellable = true
   )
   private void onRenderCrosshair(DrawContext drawContext, RenderTickCounter renderTickCounter, CallbackInfo callbackInfo) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      if (MinecraftClient.getInstance().currentScreen != null || CustomCrosshair.isFlag()) {
         callbackInfo.cancel();
      }
   }

   @ModifyExpressionValue(
      method = {"method_1736(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_5498;method_31034()Z"
      )}
   )
   private boolean kothFreecamCrosshair(boolean kothFreecamFlag) {
      if (dev.koth.hud.KothCapture.publicPass()) return kothFreecamFlag;
      return kothFreecamFlag || Freecam.isBaseInstance();
   }

   @Inject(
      at = {@At("HEAD")},
      method = {"method_1765(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"},
      cancellable = true
   )
   private void onRenderStatusEffectOverlay(DrawContext drawContext, RenderTickCounter renderTickCounter, CallbackInfo callbackInfo) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      Module m = ModuleRegistry.getModule(ShowHUD.class);
      if (m != null && m.isEnabled()) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      at = {@At("HEAD")},
      method = {"method_1735(Lnet/minecraft/class_332;Lnet/minecraft/class_1297;)V"},
      cancellable = true
   )
   private void onRenderVignetteOverlay(DrawContext drawContext, Entity entity, CallbackInfo callbackInfo) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      Module m = ModuleRegistry.getModule(ShowHUD.class);
      if (m != null && m.isEnabled()) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      at = {@At("HEAD")},
      cancellable = true,
      require = 0,
      method = {"method_1759(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"}
   )
   private void kothCustomHotbar(DrawContext context, RenderTickCounter renderTickCounter, CallbackInfo callbackInfo) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      if (ShowHUD.isSpectatorHidden() && HotbarHud.canInstanceFlag(context, renderTickCounter)) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      at = {@At("HEAD")},
      method = {"method_1760(Lnet/minecraft/class_332;)V"},
      cancellable = true,
      require = 0
   )
   private void kothHideStatusBars(DrawContext drawContext, CallbackInfo callbackInfo) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      if (ShowHUD.isKeybindsLevel()) {
         callbackInfo.cancel();
      }
   }

   @ModifyExpressionValue(
      method = {"method_55805(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V", "method_70842()Lnet/minecraft/class_329$class_11220;"},
      require = 0,
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_636;method_2913()Z"
      )}
   )
   private boolean kothHideExperienceBar(boolean kothHideFlag) {
      if (dev.koth.hud.KothCapture.publicPass()) return kothHideFlag;
      return kothHideFlag && !ShowHUD.isKeybindsLevel();
   }

   @Inject(
      at = {@At("HEAD")},
      method = {"method_1749(Lnet/minecraft/class_332;)V"},
      require = 0
   )
   private void kothLiftHeldItemTooltip(DrawContext drawContext, CallbackInfo callbackInfo) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      this.kothLiftText(drawContext);
   }

   @Inject(
      at = {@At("RETURN")},
      method = {"method_1749(Lnet/minecraft/class_332;)V"},
      require = 0
   )
   private void kothDropHeldItemTooltip(DrawContext drawContext, CallbackInfo callbackInfo) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      this.kothDropText(drawContext);
   }

   @Inject(
      at = {@At("HEAD")},
      require = 0,
      method = {"method_55800(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"}
   )
   private void kothLiftOverlayMessage(DrawContext drawContext, RenderTickCounter renderTickCounter, CallbackInfo callbackInfo) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      if (!ScreenSoundsUtils.isGuiClickApiOpen()) {
         this.kothLiftText(drawContext);
      }
   }

   @Inject(
      at = {@At("RETURN")},
      require = 0,
      method = {"method_55800(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"}
   )
   private void kothDropOverlayMessage(DrawContext drawContext, RenderTickCounter renderTickCounter, CallbackInfo callbackInfo) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      this.kothDropText(drawContext);
   }

   @Unique
   private void kothLiftText(DrawContext drawContext) {
      MinecraftClient mc = MinecraftClient.getInstance();
      float lift = ShowHUD.getMax(mc.interactionManager != null && mc.interactionManager.hasStatusBars());
      if (!(lift <= 0.0F)) {
         drawContext.getMatrices().pushMatrix();
         drawContext.getMatrices().translate(0.0F, -lift);
         this.kothTextLifted = true;
      }
   }

   @Unique
   private void kothDropText(DrawContext drawContext) {
      if (this.kothTextLifted) {
         this.kothTextLifted = false;
         drawContext.getMatrices().popMatrix();
      }
   }
}
