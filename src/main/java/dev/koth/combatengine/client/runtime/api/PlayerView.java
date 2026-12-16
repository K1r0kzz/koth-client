package dev.koth.combatengine.client.runtime.api;

import dev.koth.combatengine.client.utils.items.PlayerInventoryView;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

public class PlayerView extends EntityView {
   private final PlayerEntity player;

   public PlayerView(PlayerEntity player) {
      super(player);
      this.player = player;
   }

   public Vector3View getVelocity() {
      return new Vector3View(this.player.getVelocity());
   }

   public boolean isOnGround() {
      return this.player.isOnGround();
   }

   public float getHealth() {
      return this.player.getHealth();
   }

   public boolean isSprinting() {
      return this.player.isSprinting();
   }

   public boolean isUsingItem() {
      return this.player.isUsingItem();
   }

   public boolean isTouchingWater() {
      return this.player.isTouchingWater();
   }

   public boolean isDead() {
      return this.player.isDead();
   }

   public boolean isGliding() {
      return this.player.isGliding();
   }

   public boolean isCreative() {
      return this.player.isCreative();
   }

   public boolean isSneaking() {
      return this.player.isSneaking();
   }

   public float getAttackCooldownProgress() {
      return this.player.getAttackCooldownProgress(0.5F);
   }

   public double getBlockInteractionRange() {
      return this.player.getBlockInteractionRange();
   }

   public PlayerInventoryView getInventory() {
      return new PlayerInventoryView(this.player.getInventory());
   }

   public void swingHand(String hand) {
      this.player.swingHand(this.parseHand(hand));
   }

   public void setRotation(float yaw, float pitch) {
      this.player.setYaw(yaw);
      this.player.setPitch(pitch);
   }

   public void setSprinting(boolean sprinting) {
      this.player.setSprinting(sprinting);
   }

   public void setSelectedSlot(int slot) {
      this.player.getInventory().setSelectedSlot(slot);
   }

   public void setVelocity(double x, double y, double z) {
      this.player.setVelocity(new Vec3d(x, y, z));
   }

   public void clearActiveItem() {
      this.player.clearActiveItem();
   }

   public void interactMainHand() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.interactionManager != null) {
         client.interactionManager.interactItem(this.player, Hand.MAIN_HAND);
      }
   }

   public void attack(EntityView target) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.interactionManager != null) {
         client.interactionManager.attackEntity(this.player, target.entity);
      }
   }

   private Hand parseHand(String hand) {
      return "off".equalsIgnoreCase(hand) ? Hand.OFF_HAND : Hand.MAIN_HAND;
   }
}
