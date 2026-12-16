package dev.koth.engine.mixins;

import dev.koth.engine.categories.bots.AutoBuilder;
import dev.koth.engine.categories.combat.AutoHitCrystalV2;
import dev.koth.engine.categories.combat.CrystalAura;
import dev.koth.engine.categories.misc.AutoPromo;
import dev.koth.engine.categories.movement.Flight;
import dev.koth.engine.categories.movement.SpeedHack;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.utils.ElytraAutoUtils;
import dev.koth.engine.utils.ExtUtils;
import dev.koth.engine.world.MathClampUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.entity.player.PlayerAbilities;
import net.minecraft.text.Text;
import net.minecraft.util.PlayerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPlayerEntity.class})
public class MixinClientPlayerEntity {
   @Shadow
   protected int field_3935;
   @Unique
   private float kothRealYaw;
   @Unique
   private float kothRealPitch;
   @Unique
   private boolean kothRotationSwapped;
   @Unique
   private final float kothPrevSentYaw = Float.NaN;

   @Inject(
      method = {"method_6007()V"},
      at = {@At("HEAD")}
   )
   private void kothGapJumpIsAWalkingHop(CallbackInfo callbackInfo) {
      if (AutoBuilder.kothGapActive) {
         AutoBuilder builder = (AutoBuilder)ModuleRegistry.getModule(AutoBuilder.class);
         if (builder != null && builder.isEnabled()) {
            ClientPlayerEntity self = (ClientPlayerEntity)(Object)this;
            this.field_3935 = 0;
            GameOptions options = MinecraftClient.getInstance().options;
            if (options != null) {
               ElytraAutoUtils.handleRawPressed(options.sprintKey, false);
            }

            if (self.isSprinting()) {
               self.setSprinting(false);
            }
         } else {
            AutoBuilder.kothGapActive = false;
         }
      }
   }

   @Inject(
      method = {"method_6007()V"},
      at = {@At("HEAD")}
   )
   private void kothWalkerNeedsGravity(CallbackInfo callbackInfo) {
      ClientPlayerEntity self = (ClientPlayerEntity)(Object)this;
      PlayerAbilities ab = self.getAbilities();
      AutoBuilder builder = (AutoBuilder)ModuleRegistry.getModule(AutoBuilder.class);
      if (builder != null && builder.isEnabled() && (ab.creativeMode || ab.allowFlying || ab.flying)) {
         if (ab.allowFlying) {
            AutoBuilder.switchedDisableFlag = true;
         }

         ab.allowFlying = false;
         if (ab.flying) {
            ab.flying = false;
            self.sendAbilitiesUpdate();
         }
      }
   }

   @Inject(
      method = {"method_6007()V"},
      at = {@At("TAIL")}
   )
   private void kothMovementHacks(CallbackInfo callbackInfo) {
      ClientPlayerEntity self = (ClientPlayerEntity)(Object)this;
      Flight flight = (Flight)ModuleRegistry.getModule(Flight.class);
      if (flight == null || !flight.isEnabled() || !flight.canPressedInput(self)) {
         SpeedHack speed = (SpeedHack)ModuleRegistry.getModule(SpeedHack.class);
         if (speed != null && speed.isEnabled()) {
            speed.handleVelocityInput(self);
         }
      }
   }

   @Inject(
      method = {"method_7353(Lnet/minecraft/class_2561;Z)V"},
      at = {@At("HEAD")}
   )
   private void onMessage(Text text, boolean messageFlag, CallbackInfo callbackInfo) {
      if (text != null && !messageFlag) {
         ClientPlayerEntity self = (ClientPlayerEntity)(Object)this;
         AutoPromo autoPromo = (AutoPromo)ModuleRegistry.getModule(AutoPromo.class);
         if (autoPromo != null && autoPromo.isEnabled()) {
            String raw = text.getString();
            String myName = self.getName().getString();
            String lower = raw.toLowerCase();
            String lowerMe = myName.toLowerCase();
            String victim = null;
            if (lower.contains(" by " + lowerMe)) {
               int wasIdx = lower.indexOf(" was ");
               if (wasIdx > 0) {
                  victim = raw.substring(0, wasIdx).trim();
               }
            } else if (lower.startsWith(lowerMe + " killed ")) {
               victim = raw.substring((myName + " killed ").length()).trim();
            }

            if (victim != null && !victim.equalsIgnoreCase(myName)) {
               autoPromo.handleBase(victim);
            }
         }
      }
   }

   @Redirect(
      method = {"method_39759(Lnet/minecraft/class_243;)Z"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_746;method_36454()F"
      )}
   )
   private float kothCollidedSoftlyYaw(ClientPlayerEntity player) {
      return MathClampUtils.isClampSettled() ? MathClampUtils.getYaw() : player.getYaw();
   }

   @Inject(
      method = {"method_3136()V"},
      at = {@At("HEAD")}
   )
   private void kothSilentAimHead(CallbackInfo callbackInfo) {
      this.kothRotationSwapped = false;
      ClientPlayerEntity self = (ClientPlayerEntity)(Object)this;
      AutoHitCrystalV2 autoHit = (AutoHitCrystalV2)ModuleRegistry.getModule(AutoHitCrystalV2.class);
      float macroPitch = Float.NaN;
      CrystalAura aura = (CrystalAura)ModuleRegistry.getModule(CrystalAura.class);
      if (!Float.isFinite(macroPitch) && aura != null) {
         macroPitch = aura.onManualSilentMovement(true);
      }

      boolean silent = MathClampUtils.isClampActive();
      if (silent || Float.isFinite(macroPitch)) {
         this.kothRealYaw = self.getYaw();
         this.kothRealPitch = self.getPitch();
         if (silent) {
            self.setYaw(MathClampUtils.getYaw());
            self.setPitch(MathClampUtils.getClamp());
         } else {
            self.setPitch(macroPitch);
         }

         this.kothRotationSwapped = true;
      }
   }

   @Inject(
      method = {"method_3136()V"},
      at = {@At("RETURN")}
   )
   private void kothSilentAimReturn(CallbackInfo callbackInfo) {
      if (this.kothRotationSwapped) {
         ClientPlayerEntity self = (ClientPlayerEntity)(Object)this;
         self.setYaw(this.kothRealYaw);
         self.setPitch(this.kothRealPitch);
         this.kothRotationSwapped = false;
      }

      AutoHitCrystalV2 autoHit = (AutoHitCrystalV2)ModuleRegistry.getModule(AutoHitCrystalV2.class);
      CrystalAura aura = (CrystalAura)ModuleRegistry.getModule(CrystalAura.class);
      if (aura != null) {
         aura.onManualSilentMovement(false);
      }
   }

   @Inject(
      method = {"method_3136()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_746;method_46742()V",
         shift = Shift.AFTER
      )}
   )
   private void kothFireSilentInventory(CallbackInfo callbackInfo) {
      ClientPlayerEntity self = (ClientPlayerEntity)(Object)this;
      PlayerInput p = self.input.playerInput;
      boolean quiet = !p.forward() && !p.backward() && !p.left() && !p.right() && !p.jump() && !p.sneak() && !self.isSprinting();
      double speed = Math.hypot(self.getVelocity().x, self.getVelocity().z);
      ExtUtils.handleActionFlag(quiet, speed, self.isOnGround());
   }
}
