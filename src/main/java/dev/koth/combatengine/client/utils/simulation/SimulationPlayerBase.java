package dev.koth.combatengine.client.utils.simulation;

import com.mojang.authlib.GameProfile;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.Entity.MoveEffect;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.event.GameEvent;

public abstract class SimulationPlayerBase extends ClientPlayerCopy {
   protected SimulationPlayerBase(ClientWorld world, GameProfile profile) {
      super(world, profile);
   }

   public boolean canMoveVoluntarily() {
      return true;
   }

   public boolean canActVoluntarily() {
      return true;
   }

   protected boolean isControlledByMainPlayer() {
      return true;
   }

   public boolean isSpectator() {
      return false;
   }

   protected MoveEffect getMoveEffect() {
      return MoveEffect.NONE;
   }

   protected void fall(double heightDifference, boolean onGround, BlockState state, BlockPos landedPosition) {
   }

   public void playSound(SoundEvent sound, float volume, float pitch) {
   }

   public void emitGameEvent(RegistryEntry<GameEvent> event, Entity entity) {
   }

   public boolean clientDamage(DamageSource source) {
      return false;
   }

   public void pushAwayFrom(Entity entity) {
   }

   protected void onSwimmingStart() {
   }
}
