package dev.koth.engine.mixins;

import dev.koth.engine.categories.bots.AutoBuilder;
import dev.koth.engine.categories.bots.CrystalPvpBot;
import dev.koth.engine.categories.bots.SwordPvpBot;
import dev.koth.engine.categories.combat.HitBoxes;
import dev.koth.engine.categories.combat.SilentAim;
import dev.koth.engine.categories.movement.Freecam;
import dev.koth.engine.categories.visuals.Freelook;
import dev.koth.engine.categories.visuals.NoFlame;
import dev.koth.engine.categories.visuals.PlayerESP;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.render.ClampMatrixUtils;
import dev.koth.engine.world.MathClampUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Entity.class})
public class MixinEntity {
   @Shadow
   protected static Vec3d method_18795(Vec3d vec, float movementInputValue, float serverYaw) {
      throw new AssertionError("shadow");
   }

   @Inject(
      method = {"method_5862()Z"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onDoesRenderOnFire(CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      NoFlame noFlame = (NoFlame)ModuleRegistry.getModule(NoFlame.class);
      if (noFlame != null && noFlame.isEnabled()) {
         callbackInfoReturnable.setReturnValue(false);
      }
   }

   @Inject(
      method = {"method_5851()Z"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onIsGlowing(CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      Entity self = (Entity)(Object)this;
      PlayerESP playerESP = (PlayerESP)ModuleRegistry.getModule(PlayerESP.class);
      if (playerESP != null && playerESP.canGlowOutline(self)) {
         callbackInfoReturnable.setReturnValue(true);
      }
   }

   @Inject(
      method = {"method_22861()I"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onGetTeamColorValue(CallbackInfoReturnable<Integer> callbackInfoReturnable) {
      Entity self = (Entity)(Object)this;
      PlayerESP playerESP = (PlayerESP)ModuleRegistry.getModule(PlayerESP.class);
      if (playerESP != null && playerESP.canGlowOutline(self)) {
         callbackInfoReturnable.setReturnValue(playerESP.getReleaseRight());
      }
   }

   @Inject(
      method = {"method_5756(Lnet/minecraft/class_1657;)Z"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothFreecamSeeOwnBody(PlayerEntity player, CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null && (Object)this == mc.player && player == mc.player && (Freecam.isBaseInstance() || ClampMatrixUtils.isFrameCamera())) {
         callbackInfoReturnable.setReturnValue(false);
      }
   }

   @Inject(
      method = {"method_5871()F"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onGetTargetingMargin(CallbackInfoReturnable<Float> callbackInfoReturnable) {
      HitBoxes hitBoxes = (HitBoxes)ModuleRegistry.getModule(HitBoxes.class);
      if (hitBoxes != null && hitBoxes.isEnabled()) {
         Entity self = (Entity)(Object)this;
         if (self != MinecraftClient.getInstance().player && (hitBoxes.isPlayersOnly() ? self instanceof PlayerEntity : self instanceof LivingEntity)) {
            callbackInfoReturnable.setReturnValue(hitBoxes.getExpandAmount());
         }
      }
   }

   @Inject(
      method = {"method_5872(DD)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onChangeLookDirection(double changeLookValue, double changeLookValue2, CallbackInfo callbackInfo) {
      if ((Object)this == MinecraftClient.getInstance().player) {
         if (Freecam.isInstanceFlag()) {
            Freecam.getInstance().handleClampAmount(changeLookValue, changeLookValue2);
            callbackInfo.cancel();
         } else {
            SilentAim silentAim = (SilentAim)ModuleRegistry.getModule(SilentAim.class);
            if (silentAim != null && silentAim.isSilentTurnRunning()) {
               silentAim.applyRotationDelta(changeLookValue, changeLookValue2);
               callbackInfo.cancel();
            } else {
               Freelook freelook = (Freelook)ModuleRegistry.getModule(Freelook.class);
               if (freelook != null && freelook.isEnabled()) {
                  freelook.handleClampAmount(changeLookValue, changeLookValue2);
                  callbackInfo.cancel();
               } else {
                  if (AutoBuilder.isAggressiveBuilderActive()) {
                     AutoBuilder.addMouseDelta(changeLookValue, changeLookValue2);
                     callbackInfo.cancel();
                  }

                  if (!callbackInfo.isCancelled() && CrystalPvpBot.isWaitingPlayer()) {
                     CrystalPvpBot.ignoreValues(changeLookValue, changeLookValue2);
                     callbackInfo.cancel();
                  }

                  if (!callbackInfo.isCancelled() && SwordPvpBot.isSwordBotActive()) {
                     callbackInfo.cancel();
                  }
               }
            }
         }
      }
   }

   @Redirect(
      method = {"method_5724(FLnet/minecraft/class_243;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_1297;method_18795(Lnet/minecraft/class_243;FF)Lnet/minecraft/class_243;"
      )}
   )
   private Vec3d kothMoveFix(Vec3d vec, float kothMoveValue, float kothMoveValue2) {
      if (MathClampUtils.isClampSettled() && (Object)this == MinecraftClient.getInstance().player) {
         float serverYaw = MathClampUtils.getYaw();
         return method_18795(vec, kothMoveValue, serverYaw);
      } else {
         return method_18795(vec, kothMoveValue, kothMoveValue2);
      }
   }
}
