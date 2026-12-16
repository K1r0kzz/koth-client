package dev.koth.combatengine.client.utils.simulation;

import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.Vec3d;

public class SimulatedPlayer extends SimulationPlayerBase {
   private static final GameProfile SIMULATION_PROFILE = new GameProfile(
      UUID.nameUUIDFromBytes("kothcombat:simulated-player".getBytes(StandardCharsets.UTF_8)), "kothcombat_sim"
   );
   private PlayerEntity sourcePlayer;
   private int jumpCooldown;

   public SimulatedPlayer(ClientWorld world) {
      super(world, SIMULATION_PROFILE);
      this.noClip = false;
      this.firstUpdate = false;
      this.setInvisible(true);
      this.setSilent(true);
   }

   public void copyFrom(PlayerEntity player, Vec3d velocity, float yaw, float pitch, float forwardInput, float sidewaysInput, boolean jumpPressed) {
      this.sourcePlayer = player;
      this.getAbilities().unpack(player.getAbilities().pack());
      this.setSprinting(player.isSprinting());
      this.getAttributes().setFrom(player.getAttributes());
      this.setMovementSpeed(player.getMovementSpeed());
      this.setPose(player.getPose());
      this.calculateDimensions();
      this.setPosition(player.getX(), player.getY(), player.getZ());
      this.resetPosition();
      this.setVelocity(velocity);
      this.setOnGround(player.isOnGround());
      this.horizontalCollision = player.horizontalCollision;
      this.verticalCollision = player.verticalCollision;
      this.groundCollision = player.groundCollision;
      this.collidedSoftly = player.collidedSoftly;
      this.fallDistance = player.fallDistance;
      this.movementMultiplier = Vec3d.ZERO;
      this.setYaw(yaw);
      this.setPitch(pitch);
      this.setHeadYaw(yaw);
      this.setBodyYaw(yaw);
      this.setSneaking(player.isSneaking());
      this.setSwimming(player.isSwimming());
      this.setFlag(7, player.isGliding());
      this.sidewaysSpeed = sidewaysInput;
      this.upwardSpeed = 0.0F;
      this.forwardSpeed = forwardInput;
      this.jumping = jumpPressed;
      this.jumpCooldown = 0;
   }

   public void tickPrediction() {
      this.resetPosition();
      this.submergedInWater = this.isSubmergedIn(FluidTags.WATER);
      this.refreshWaterState();
      this.updateSwimming();
      if (this.jumpCooldown > 0) {
         this.jumpCooldown--;
      }

      Vec3d velocity = this.getVelocity();
      double velocityX = velocity.x;
      double velocityY = velocity.y;
      double velocityZ = velocity.z;
      if (velocity.horizontalLengthSquared() < 9.0E-6) {
         velocityX = 0.0;
         velocityZ = 0.0;
      }

      if (Math.abs(velocity.y) < 0.003) {
         velocityY = 0.0;
      }

      this.setVelocity(velocityX, velocityY, velocityZ);
      this.updateJumping();
      this.travel(new Vec3d(this.sidewaysSpeed, this.upwardSpeed, this.forwardSpeed));
      this.tickBlockCollision();
   }

   private void updateJumping() {
      if (this.jumping && this.shouldSwimInFluids()) {
         double fluidHeight = this.isInLava() ? this.getFluidHeight(FluidTags.LAVA) : this.getFluidHeight(FluidTags.WATER);
         boolean touchingWater = this.isTouchingWater() && fluidHeight > 0.0;
         double swimHeight = this.getSwimHeight();
         if (!touchingWater || this.isOnGround() && !(fluidHeight > swimHeight)) {
            if (!this.isInLava() || this.isOnGround() && !(fluidHeight > swimHeight)) {
               if ((this.isOnGround() || touchingWater && fluidHeight <= swimHeight) && this.jumpCooldown == 0) {
                  this.jump();
                  this.jumpCooldown = 10;
               }
            } else {
               this.swimUpward(FluidTags.LAVA);
            }
         } else {
            this.swimUpward(FluidTags.WATER);
         }
      } else {
         this.jumpCooldown = 0;
      }
   }

   public boolean isCreative() {
      return this.sourcePlayer != null && this.sourcePlayer.isCreative();
   }

   public boolean hasStatusEffect(RegistryEntry<StatusEffect> effect) {
      return this.sourcePlayer != null && this.sourcePlayer.hasStatusEffect(effect);
   }

   public StatusEffectInstance getStatusEffect(RegistryEntry<StatusEffect> effect) {
      return this.sourcePlayer == null ? null : this.sourcePlayer.getStatusEffect(effect);
   }

   public Collection<StatusEffectInstance> getStatusEffects() {
      return (Collection<StatusEffectInstance>)(this.sourcePlayer == null ? List.of() : this.sourcePlayer.getStatusEffects());
   }
}
