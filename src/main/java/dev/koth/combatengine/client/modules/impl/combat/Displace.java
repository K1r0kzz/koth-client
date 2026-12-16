package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.interaction.AttackAttemptEvent;
import dev.koth.combatengine.client.event.interaction.BlockBreakingEvent;
import dev.koth.combatengine.client.event.interaction.EntityAttackEvent;
import dev.koth.combatengine.client.event.interaction.ItemUseEvent;
import dev.koth.combatengine.client.event.movement.MovementPacketEvent;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationScope;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.utils.Rotation;
import dev.koth.combatengine.client.utils.items.ActiveHand;
import dev.koth.combatengine.client.utils.items.ItemProperties;
import dev.koth.combatengine.client.utils.strings.Concat;
import dev.koth.combatengine.client.utils.targeting.AttackRange;
import dev.koth.combatengine.client.utils.targeting.AttackRangeProperties;
import dev.koth.combatengine.client.utils.targeting.EntityPredicates;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap.Type;

public class Displace extends Module {
   private static final CharSequence LEFT = CatalogText.literal("Left");
   private static final CharSequence RIGHT = CatalogText.literal("Right");
   private static final CharSequence BACK = CatalogText.literal("Back");
   private static final CharSequence SEPARATOR = CatalogText.literal(" ");
   private static final int ATTACK_DELAY = 1;
   private static final int HAZARD_HORIZONTAL_RANGE = 4;
   private static final int HAZARD_VERTICAL_RANGE = 2;
   private static final int MINIMUM_DROP = 5;
   private static BooleanSetting knockbackEnchant;
   private static BooleanSetting dynamic;
   private static ChoiceSetting direction;
   private static FloatSetting yawOffset;
   private boolean waitingForMovementPacket;
   private boolean attackQueued;
   private boolean resetAfterMovementPacket;
   private boolean performingQueuedAttack;
   private int queuedTargetId;
   private int remainingInputTicks;
   private int lastAttackAge;
   private float queuedYaw;
   private float queuedPitch;
   private RotationScope rotationScope;

   public Displace() {
      super(
         new ModuleInfo(CatalogText.literal("Displace"), CatalogText.literal("Delays knockback hits by one tick to redirect knockback"), ModuleCategory.COMBAT)
      );
   }

   @Override
   public void postInitialize() {
      this.queuedTargetId = -1;
      this.lastAttackAge = -1;
      yawOffset.setVisibilityPredicate(value -> !direction.isSelected(BACK));
      dynamic.description(
         CatalogText.literal("Knock the target toward nearby fire, lava, or a drop of over 5 blocks when one is within 4 blocks, otherwise use Direction")
      );
   }

   @Override
   public CharSequence getSuffix() {
      if (direction.isSelected(BACK)) {
         return BACK;
      } else {
         Concat degrees = Concat.integer(Math.round(yawOffset.getValue()));
         return Concat.sequences(direction.isSelected(RIGHT) ? RIGHT : LEFT, SEPARATOR, degrees);
      }
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.closeRotationScopeAndReset();
   }

   @Subscribe(
      priority = EventPriority.HIGHEST
   )
   private void onAttackAttempt(AttackAttemptEvent event) {
      if (this.attackedThisTick() && event.getTarget() == null) {
         event.cancel();
      } else if (this.shouldQueueAttack(event)) {
         this.queuedYaw = this.queuedYaw((LivingEntity)event.getTarget());
         this.queuedPitch = client.player.getPitch();
         this.queuedTargetId = event.getTarget().getId();
         this.remainingInputTicks = 1;
         this.rotationScope = this.rotations().override(this, RotationPriority.CRITICAL, new Rotation(this.queuedYaw, this.queuedPitch)).orElse(null);
         if (this.rotationScope != null) {
            this.waitingForMovementPacket = true;
            this.attackQueued = false;
            this.performingQueuedAttack = false;
            event.cancel();
         }
      }
   }

   @Subscribe(
      priority = EventPriority.LOWEST
   )
   private void afterMovementPacket(MovementPacketEvent.Post event) {
      if (this.waitingForMovementPacket) {
         this.waitingForMovementPacket = false;
         this.attackQueued = true;
      } else if (this.resetAfterMovementPacket) {
         this.resetAttackState();
      }
   }

   @Subscribe(
      priority = EventPriority.HIGHEST
   )
   private void beforeHandleInput(HandleInputEvent.Pre event) {
      if (this.attackQueued) {
         this.remainingInputTicks--;
         if (this.remainingInputTicks < 0) {
            this.closeRotationScopeAndReset();
         } else {
            Entity target = client.world == null ? null : client.world.getEntityById(this.queuedTargetId);
            if (this.canAttack(target) && this.intersectsCrosshair(target)) {
               this.attackQueued = false;
               this.performingQueuedAttack = true;
               this.lastAttackAge = client.player.age;
               client.interactionManager.attackEntity(client.player, target);
               if (!client.player.isSpectator()) {
                  ActiveHand.swingHand(client.player, Hand.MAIN_HAND);
               }
            } else {
               this.closeRotationScopeAndReset();
            }
         }
      }
   }

   @Subscribe(
      priority = EventPriority.HIGHEST
   )
   private void beforeBlockBreaking(BlockBreakingEvent.Pre event) {
      if (this.attackedThisTick()) {
         event.cancel();
      }
   }

   @Subscribe(
      priority = EventPriority.HIGHEST
   )
   private void beforeItemUse(ItemUseEvent.Pre event) {
      if (this.attackedThisTick() && event.isBlockHit()) {
         event.cancel();
      }
   }

   private boolean attackedThisTick() {
      return client.player != null && client.player.age == this.lastAttackAge;
   }

   @Subscribe(
      priority = EventPriority.HIGHEST
   )
   private void afterEntityAttack(EntityAttackEvent.Post event) {
      if (this.performingQueuedAttack) {
         if (client.player != null && event.getPlayer() == client.player) {
            if (event.getTarget() != null && event.getTarget().getId() == this.queuedTargetId) {
               if (this.rotationScope != null) {
                  this.rotationScope.close();
               }

               this.rotationScope = null;
               this.resetAfterMovementPacket = true;
            }
         }
      }
   }

   private boolean shouldQueueAttack(AttackAttemptEvent event) {
      if (!this.isOutsideWorld()
         && !event.cancelled
         && !this.waitingForMovementPacket
         && !this.attackQueued
         && !this.resetAfterMovementPacket
         && !this.performingQueuedAttack) {
         if (!(event.getPlayer() == client.player && event.getTarget() instanceof LivingEntity target)) {
            return false;
         } else if (!TargetSelection.isValidTarget(target)) {
            return false;
         } else if (!(client.player.getAttackCooldownProgress(0.5F) > 0.9F)) {
            return false;
         } else if (target.getAttributeValue(EntityAttributes.KNOCKBACK_RESISTANCE) >= 1.0) {
            return false;
         } else if (target instanceof PlayerEntity player && EntityPredicates.isBlocking(player)) {
            return false;
         } else {
            return !this.hasKnockback() ? false : this.canAttack(target);
         }
      } else {
         return false;
      }
   }

   private boolean canAttack(Entity entity) {
      if (entity instanceof LivingEntity target) {
         if (client.player == null || client.interactionManager == null) {
            return false;
         } else if (!TargetSelection.isValidTarget(target)) {
            return false;
         } else {
            ItemStack stack = client.player.getStackInHand(Hand.MAIN_HAND);
            if (!stack.isItemEnabled(client.world.getEnabledFeatures())) {
               return false;
            } else if (client.player.isRiding()) {
               return false;
            } else {
               return client.player.isBelowMinimumAttackCharge(stack, 0) ? false : AttackRange.canAttack(client.player, target);
            }
         }
      } else {
         return false;
      }
   }

   private float queuedYaw(LivingEntity target) {
      if (dynamic.getValue()) {
         BlockPos origin = target.getBlockPos();
         BlockPos hazard = (BlockPos)BlockPos.findClosest(origin, 4, 2, pos -> this.isHazard(pos, origin.getY())).orElse(null);
         if (hazard != null) {
            Vec3d destination = Vec3d.ofCenter(hazard);
            double x = destination.x - target.getX();
            double z = destination.z - target.getZ();
            if (x * x + z * z > 0.01) {
               return Rotation.lookingAt(target.getEntityPos(), destination).yaw();
            }
         }
      }

      float yaw = client.player.getYaw();
      if (direction.isSelected(LEFT)) {
         return MathHelper.wrapDegrees(yaw - yawOffset.getValue());
      } else {
         return direction.isSelected(RIGHT) ? MathHelper.wrapDegrees(yaw + yawOffset.getValue()) : MathHelper.wrapDegrees(yaw + 180.0F);
      }
   }

   private boolean hasKnockback() {
      if (client.player.isSprinting()) {
         return true;
      } else {
         return !knockbackEnchant.getValue() ? false : ItemProperties.hasEnchantment(client.player.getStackInHand(Hand.MAIN_HAND), Enchantments.KNOCKBACK);
      }
   }

   private void resetAttackState() {
      this.rotationScope = null;
      this.waitingForMovementPacket = false;
      this.attackQueued = false;
      this.resetAfterMovementPacket = false;
      this.performingQueuedAttack = false;
      this.queuedTargetId = -1;
      this.remainingInputTicks = 0;
   }

   private void closeRotationScopeAndReset() {
      if (this.rotationScope != null) {
         this.rotationScope.close();
      }

      this.resetAttackState();
   }

   private boolean intersectsCrosshair(Entity target) {
      Vec3d eyes = client.player.getCameraPosVec(1.0F);
      Vec3d look = client.player.getRotationVector(client.player.getPitch(), client.player.getYaw());
      Vec3d end = eyes.add(look.multiply(AttackRangeProperties.getEffectiveMaxRange(client.player)));
      Box box = target.getBoundingBox().expand(target.getTargetingMargin());
      return box.contains(eyes) || box.raycast(eyes, end).isPresent();
   }

   private boolean isHazard(BlockPos position, int targetY) {
      if (client.world.getBlockState(position).isIn(BlockTags.FIRE)) {
         return true;
      } else {
         return client.world.getFluidState(position).isIn(FluidTags.LAVA)
            ? true
            : targetY - client.world.getTopY(Type.MOTION_BLOCKING, position.getX(), position.getZ()) > 5;
      }
   }

   public static CharSequence bootstrapDirectionOption() {
      return BACK;
   }

   public static CharSequence bootstrapDirectionOption3() {
      return LEFT;
   }

   public static CharSequence bootstrapDirectionOption2() {
      return RIGHT;
   }

   public static void appendBootstrapSettings(Displace Module) {
      CatalogSettings.append(Module, knockbackEnchant);
      CatalogSettings.append(Module, dynamic);
      CatalogSettings.append(Module, direction);
      CatalogSettings.append(Module, yawOffset);
   }

   public static void assignBootstrapSettings(
      Displace Module, FloatSetting preparedYawOffset, ChoiceSetting preparedDirection, BooleanSetting preparedDynamic, BooleanSetting preparedKnockbackEnchant
   ) {
      yawOffset = preparedYawOffset;
      direction = preparedDirection;
      dynamic = preparedDynamic;
      knockbackEnchant = preparedKnockbackEnchant;
   }
}
