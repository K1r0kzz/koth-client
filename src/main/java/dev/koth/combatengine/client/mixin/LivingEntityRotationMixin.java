package dev.koth.combatengine.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.movement.RotationContext;
import dev.koth.combatengine.client.event.movement.RotationEvent;
import dev.koth.combatengine.client.modules.impl.render.SwingSpeed;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({LivingEntity.class})
public abstract class LivingEntityRotationMixin extends Entity {
   @Unique
   private boolean kothc$rotationOverridden;
   @Unique
   private float kothc$savedYaw;
   @Unique
   private float kothc$savedPitch;

   public LivingEntityRotationMixin(EntityType<?> type, World world) {
      super(type, world);
   }

   @Inject(
      method = {"tickMovement"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/LivingEntity;tickMovementInput()V",
         shift = Shift.AFTER
      )}
   )
   private void applyMovementRotation(CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled && (Object)this == MinecraftClient.getInstance().player) {
         RotationEvent rotation = RotationEvent.dispatch(RotationContext.MOVEMENT, this.getYaw(), this.getPitch());
         this.kothc$rotationOverridden = rotation.getYaw() != this.getYaw() || rotation.getPitch() != this.getPitch();
         if (this.kothc$rotationOverridden) {
            this.kothc$savedYaw = this.getYaw();
            this.kothc$savedPitch = this.getPitch();
            this.setYaw(rotation.getYaw());
            this.setPitch(rotation.getPitch());
         }
      }
   }

   @Inject(
      method = {"tickMovement"},
      at = {@At("RETURN")}
   )
   private void restoreMovementRotation(CallbackInfo callback) {
      if (this.kothc$rotationOverridden) {
         this.kothc$rotationOverridden = false;
         this.setYaw(this.kothc$savedYaw);
         this.setPitch(this.kothc$savedPitch);
      }
   }

   @ModifyExpressionValue(
      method = {"tick"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/LivingEntity;getYaw()F",
         ordinal = 0
      )}
   )
   private float modifyFirstTickYaw(float original) {
      return this.kothc$resolveBodyYaw(original);
   }

   @ModifyExpressionValue(
      method = {"tick"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/LivingEntity;getYaw()F",
         ordinal = 1
      )}
   )
   private float modifySecondTickYaw(float original) {
      return this.kothc$resolveBodyYaw(original);
   }

   @ModifyExpressionValue(
      method = {"turnHead"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/LivingEntity;getYaw()F"
      )}
   )
   private float modifyHeadTurnYaw(float original) {
      return this.kothc$resolveBodyYaw(original);
   }

   @Unique
   private float kothc$resolveBodyYaw(float original) {
      return (Object)this != MinecraftClient.getInstance().player
         ? original
         : RotationEvent.dispatch(RotationContext.BODY, original, MinecraftClient.getInstance().player.getPitch()).getYaw();
   }

   @Inject(
      method = {"getHandSwingDuration"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void modifyHandSwingDuration(CallbackInfoReturnable<Integer> callback) {
      if (!KothCombatClient.eventsDisabled && KothCombatClient.ModuleManager != null && (Object)this == MinecraftClient.getInstance().player) {
         SwingSpeed swing = (SwingSpeed)KothCombatClient.ModuleManager.findFeature(SwingSpeed.class);
         if (swing != null && swing.isEnabled()) {
            callback.setReturnValue(SwingSpeed.swingSpeed.getValue());
         }
      }
   }
}
