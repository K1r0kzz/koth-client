package dev.koth.engine.mixins;

import dev.koth.engine.categories.combat.CrystalAura;
import dev.koth.engine.categories.movement.Freecam;
import dev.koth.engine.categories.visuals.Animations;
import dev.koth.engine.categories.visuals.SwordInspect;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.world.MathClampUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({LivingEntity.class})
public abstract class MixinLivingEntity {
   @Unique
   private boolean koth$travelRotated;
   @Unique
   private float koth$travelYaw;
   @Unique
   private float koth$travelPitch;

   @Inject(
      method = {"travel"},
      at = {@At("HEAD")}
   )
   private void koth$travelSilentPre(Vec3d movement, CallbackInfo ci) {
      this.koth$travelRotated = false;
      if ((Object)this == Module.mc.player
         && Module.mc.player != null
         && Module.mc.world != null
         && Module.mc.getCameraEntity() == Module.mc.player
         && !Module.mc.player.hasVehicle()
         && !Module.mc.player.isDead()
         && !Freecam.isInstanceFlag()) {
         Module aura = ModuleRegistry.getModule(CrystalAura.class);
         if (aura != null && aura.isEnabled() && MathClampUtils.isOwnedBy(aura)) {
            LivingEntity entity = (LivingEntity)(Object)this;
            this.koth$travelYaw = entity.getYaw();
            this.koth$travelPitch = entity.getPitch();
            entity.setYaw(MathClampUtils.getYaw());
            entity.setPitch(MathClampUtils.getClamp());
            this.koth$travelRotated = true;
         }
      }
   }

   @Inject(
      method = {"travel"},
      at = {@At("RETURN")}
   )
   private void koth$travelSilentPost(Vec3d movement, CallbackInfo ci) {
      if (this.koth$travelRotated) {
         LivingEntity entity = (LivingEntity)(Object)this;
         entity.setYaw(this.koth$travelYaw);
         entity.setPitch(this.koth$travelPitch);
         this.koth$travelRotated = false;
      }
   }

   @Inject(
      method = {"getHandSwingDuration"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void koth$slowSwing(CallbackInfoReturnable<Integer> ci) {
      if ((Object)this == MinecraftClient.getInstance().player
         && ModuleRegistry.getModule(Animations.class) instanceof Animations animations
         && animations.isEnabled()
         && animations.slowEnabled()) {
         ci.setReturnValue(12);
      }
   }

   @Inject(
      method = {"method_6043()V"},
      at = {@At("TAIL")}
   )
   private void kothJumpMoveFix(CallbackInfo callbackInfo) {
      if ((Object)this == Module.mc.player && MathClampUtils.isClampSettled()) {
         LivingEntity self = (LivingEntity)(Object)this;
         if (self.isSprinting()) {
            float real = self.getYaw() * (float) (Math.PI / 180.0);
            float srv = MathClampUtils.getYaw() * (float) (Math.PI / 180.0);
            Vec3d v = self.getVelocity();
            double nx = v.x + MathHelper.sin(real) * 0.2 - MathHelper.sin(srv) * 0.2;
            double nz = v.z - MathHelper.cos(real) * 0.2 + MathHelper.cos(srv) * 0.2;
            self.setVelocity(nx, v.y, nz);
         }
      }
   }

   @Inject(
      method = {"method_23667(Lnet/minecraft/class_1268;Z)V"},
      at = {@At("TAIL")}
   )
   private void kothe$knifeSwing(Hand hand, boolean kothknifeSwingFlag, CallbackInfo callbackInfo) {
      LivingEntity self = (LivingEntity)(Object)this;
      if (self.handSwinging && self.handSwingTicks == -1 && self.preferredHand == hand) {
         SwordInspect.handle(self, hand);
      }
   }
}
