package dev.koth.engine.categories.combat;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.FriendNameStore;
import dev.koth.engine.config.RangeSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.inventory.SelectedInventoryUtils;
import dev.koth.engine.mixins.AccessorClientPlayerInteractionManager;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.ScaffoldTrade;
import dev.koth.engine.world.MathClampUtils;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.PotionItem;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class AutoHitCrystalV2 extends Module {
   private final BooleanSetting stopInAir = new BooleanSetting("Stop In Air", "Pause while airborne.", false);
   private final BooleanSetting swordOnly = new BooleanSetting("Sword Only", "Start the sequence only while holding a sword.", false);
   private final BooleanSetting pauseOnKill = new BooleanSetting("Pause On Kill", "Pause when valuable items indicate a nearby death.", false);
   private final RangeSetting delay = new RangeSetting("Delay", "Random delay between actions in milliseconds.", 0.0, 0.0, 0.0, 200.0, 1.0);
   private final BooleanSetting perfectTiming = new BooleanSetting("Perfect Timing", "Wait for the nearest player to leave their hurt window.", false);
   private final EnumSetting crystal = new EnumSetting(
      "Crystal", "How often to place and break crystals. While Held: one on a tap, and on and on while you hold the key.", "While Held", "None", "While Held", "Single Tap", "Double Tap", "Infinite"
   );
   private final RangeSetting crystalDelay = new RangeSetting(
      "Crystal Delay", "Random delay between repeated crystal actions in milliseconds.", 0.0, 0.0, 0.0, 200.0, 1.0
   );
   private final BooleanSetting silentRotations = new BooleanSetting("Silent Rotations", "Aim at the crystal without moving your camera.", false);
   private ClientWorld sequenceWorld;
   private ClientPlayerEntity sequencePlayer;
   private int stage;
   private BlockPos placedBase;
   private EndCrystalEntity pendingSilentTarget;
   private long actionTime = System.currentTimeMillis();
   private long sequenceStart;
   private double rolledDelay = 0.0;
   private double rolledCrystalDelay = 0.0;
   private int lastActionAge = Integer.MIN_VALUE;
   private int completedActionAge = Integer.MIN_VALUE;
   private float movementPitch = Float.NaN;

   public AutoHitCrystalV2() {
      super("Auto Hit Crystal V2", IconsPngType.COMBAT);
      this.addSettings(new ConfigSetting[]{this.stopInAir, this.swordOnly, this.pauseOnKill, this.delay});
   }

   public boolean ownsCrystalSequence() {
      return this.isEnabled() && mc.player != null && mc.world != null ? this.stage > 0 || this.pendingSilentTarget != null : false;
   }

   @Override
   public Module.BindMode getBindMode() {
      return Module.BindMode.TOGGLE;
   }

   @Override
   protected void onEnable() {
      this.resetSequence();
      this.actionTime = System.currentTimeMillis();
      this.sequenceStart = this.actionTime;
      if (mc.player == null || mc.world == null || this.isConsumableHeld()) {
         this.setEnabled(false);
      }
   }

   @Override
   protected void onDisable() {
      this.resetSequence();
   }

   private void resetSequence() {
      this.stage = 0;
      this.placedBase = null;
      this.pendingSilentTarget = null;
      this.movementPitch = Float.NaN;
      this.lastActionAge = Integer.MIN_VALUE;
   }

   private boolean isConsumableHeld() {
      ItemStack stack = mc.player.getMainHandStack();
      Item item = stack.getItem();
      return stack.get(DataComponentTypes.FOOD) != null
         || item instanceof PotionItem
         || item == Items.SNOWBALL
         || item == Items.EGG
         || item == Items.ENDER_PEARL
         || item == Items.EXPERIENCE_BOTTLE
         || item == Items.SPLASH_POTION
         || item == Items.LINGERING_POTION;
   }

   public boolean suppressActivationUse() {
      return mc.player != null && (this.isEnabled() || this.completedActionAge == mc.player.age);
   }

   @Override
   protected void onPreItemUse(ScaffoldTrade event) {
      if (mc.player != null) {
         event.updateFlag();
      }
   }

   private static double roll(RangeSetting setting) {
      double lo = setting.getMin();
      double hi = setting.getMax();
      return hi > lo ? ThreadLocalRandom.current().nextDouble(lo, hi) : lo;
   }

   private void advance(int next) {
      this.stage = next;
      this.rolledDelay = roll(this.delay);
      this.rolledCrystalDelay = roll(this.crystalDelay);
      this.actionTime = System.currentTimeMillis();
   }

   private boolean ready(double millis) {
      return System.currentTimeMillis() - this.actionTime > millis;
   }

   private void interacted() {
      this.lastActionAge = mc.player.age;
   }

   private boolean hasDeathDrops(BlockPos pos) {
      if (!this.pauseOnKill.isEnabled()) {
         return false;
      } else {
         Set<Item> loot = Set.of(
            Items.DIAMOND_HELMET,
            Items.DIAMOND_CHESTPLATE,
            Items.DIAMOND_LEGGINGS,
            Items.DIAMOND_BOOTS,
            Items.NETHERITE_HELMET,
            Items.NETHERITE_CHESTPLATE,
            Items.NETHERITE_LEGGINGS,
            Items.NETHERITE_BOOTS,
            Items.DIAMOND_PICKAXE,
            Items.NETHERITE_PICKAXE,
            Items.DIAMOND_SWORD,
            Items.NETHERITE_SWORD,
            Items.DIAMOND_AXE,
            Items.NETHERITE_AXE,
            Items.TOTEM_OF_UNDYING,
            Items.GOLDEN_APPLE,
            Items.ENCHANTED_GOLDEN_APPLE,
            Items.ENDER_PEARL,
            Items.EXPERIENCE_BOTTLE,
            Items.END_CRYSTAL,
            Items.RESPAWN_ANCHOR,
            Items.GLOWSTONE
         );
         int count = 0;

         for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof ItemEntity drop
               && drop.getY() >= pos.getY()
               && loot.contains(drop.getStack().getItem())
               && drop.squaredDistanceTo(pos.toCenterPos()) <= 225.0) {
               if (++count > 3) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   private boolean usableHitBlock(BlockPos pos) {
      BlockState state = mc.world.getBlockState(pos);
      return !state.isReplaceable()
         || state.isOf(Blocks.FIRE)
         || state.isOf(Blocks.SHORT_GRASS)
         || state.isOf(Blocks.SNOW) && (Integer)state.get(Properties.LAYERS) == 1;
   }

   private boolean occupied(BlockPos pos) {
      return !mc.world.getOtherEntities(null, new Box(pos), entity -> !(entity instanceof ItemEntity)).isEmpty();
   }

   private boolean timingReady() {
      if (!this.perfectTiming.isEnabled()) {
         return true;
      } else {
         PlayerEntity nearest = null;
         double best = 100.0;

         for (PlayerEntity player : mc.world.getPlayers()) {
            double distance = player.squaredDistanceTo(mc.player);
            if (player != mc.player && player.isAlive() && !FriendNameStore.canFlag(player) && distance < best) {
               best = distance;
               nearest = player;
            }
         }

         return nearest == null || nearest.hurtTime == 0;
      }
   }

   private boolean useItem(Item item, BlockHitResult hit) {
      int slot = SelectedInventoryUtils.getValue(item);
      if (slot < 0) {
         return false;
      } else if (mc.player.getInventory().getSelectedSlot() != slot) {
         return false;
      } else {
         boolean accepted = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit).isAccepted();
         if (accepted) {
            mc.player.swingHand(Hand.MAIN_HAND);
         }

         this.interacted();
         return accepted;
      }
   }

   private void selectCrystal() {
      int slot = SelectedInventoryUtils.getValue(Items.END_CRYSTAL);
      if (slot >= 0) {
         mc.player.getInventory().setSelectedSlot(slot);
      }
   }

   private static double distanceToBox(EndCrystalEntity entity, Vec3d eye) {
      Box box = entity.getBoundingBox();
      double x = Math.max(box.minX - eye.x, Math.max(0.0, eye.x - box.maxX));
      double y = Math.max(box.minY - eye.y, Math.max(0.0, eye.y - box.maxY));
      double z = Math.max(box.minZ - eye.z, Math.max(0.0, eye.z - box.maxZ));
      return Math.sqrt(x * x + y * y + z * z);
   }

   private void attack(EndCrystalEntity target, boolean silentHit) {
      mc.interactionManager.attackEntity(mc.player, target);
      mc.player.swingHand(Hand.MAIN_HAND);
      this.interacted();
      dev.koth.module.combat.HitCrystalBind.hit(target);
      String mode = this.crystal.getCurrentOption();
      int next = HitCrystalFlow.afterAttack(this.stage, mode);
      if (next == -1) {
         this.setEnabled(false);
      } else if (this.stage == 0) {
         this.rolledDelay = roll(this.delay);
         this.actionTime = System.currentTimeMillis();
      } else if ("Infinite".equals(mode) && silentHit) {
         this.stage = next;
         this.rolledDelay = roll(this.delay);
         this.actionTime = System.currentTimeMillis();
      } else {
         this.advance(next);
      }
   }

   private boolean anotherActionThisTick() {
      CrystalAura crystalAura = (CrystalAura)ModuleRegistry.getModule(CrystalAura.class);
      return crystalAura != null && crystalAura.hasActionPacketThisTick();
   }

   @Override
   protected void onReset() {
      if (System.currentTimeMillis() - this.sequenceStart > 5000L) {
         this.setEnabled(false);
      } else {
         this.onMovementEvent(true);
      }
   }

   public float onMovementEvent(boolean beforeMovement) {
      this.movementPitch = Float.NaN;
      if (!beforeMovement && this.pendingSilentTarget != null) {
         EndCrystalEntity target = this.pendingSilentTarget;
         this.pendingSilentTarget = null;
         if (this.isEnabled()
            && mc.player != null
            && mc.world != null
            && mc.interactionManager != null
            && mc.currentScreen == null
            && mc.isWindowFocused()
            && !mc.player.isDead()
            && mc.getCameraEntity() == mc.player
            && !mc.player.hasVehicle()
            && !mc.player.isUsingItem()
            && this.sequenceWorld == mc.world
            && this.sequencePlayer == mc.player
            && target.isAlive()
            && mc.world.getEntityById(target.getId()) == target
            && distanceToBox(target, mc.player.getEyePos()) <= 2.7
            && !this.anotherActionThisTick()
            && this.timingReady()
            && !this.hasDeathDrops(target.getBlockPos())) {
            this.attack(target, true);
         }

         return Float.NaN;
      } else if (this.isEnabled()
         && mc.player != null
         && mc.world != null
         && mc.interactionManager != null
         && mc.currentScreen == null
         && mc.isWindowFocused()
         && !mc.player.isDead()) {
         if (this.sequenceWorld != mc.world || this.sequencePlayer != mc.player) {
            this.resetSequence();
            this.sequenceWorld = mc.world;
            this.sequencePlayer = mc.player;
         }

         if (mc.player.isUsingItem() || this.stopInAir.isEnabled() && !mc.player.isOnGround() || !this.ready(this.rolledDelay)) {
            return this.movementPitch;
         } else if (this.getBindKey() == 1001 && this.isConsumableHeld()) {
            return this.movementPitch;
         } else if (this.lastActionAge == mc.player.age || this.anotherActionThisTick()) {
            return this.movementPitch;
         } else if (this.stage == 0 && this.swordOnly.isEnabled() && !mc.player.getMainHandStack().isIn(ItemTags.SWORDS)) {
            this.setEnabled(false);
            return this.movementPitch;
         } else if (mc.player.getMainHandStack().isOf(Items.NETHERITE_SPEAR)) {
            return this.movementPitch;
         } else if (this.stage == 0) {
            if (mc.crosshairTarget instanceof EntityHitResult) {
               this.setEnabled(false);
               return this.movementPitch;
            } else if (!(mc.crosshairTarget instanceof BlockHitResult hit && this.usableHitBlock(hit.getBlockPos()))) {
               return this.movementPitch;
            } else if (mc.world.getBlockState(hit.getBlockPos()).isOf(Blocks.OBSIDIAN)) {
               this.placedBase = hit.getBlockPos().toImmutable();
               this.advance(2);
               return this.movementPitch;
            } else {
               int slot = SelectedInventoryUtils.getValue(Items.OBSIDIAN);
               if (slot < 0) {
                  this.setEnabled(false);
                  return this.movementPitch;
               } else {
                  mc.player.getInventory().setSelectedSlot(slot);
                  ((AccessorClientPlayerInteractionManager)mc.interactionManager).kothSyncSelectedSlot();
                  this.advance(1);
                  return this.movementPitch;
               }
            }
         } else if (this.stage == 1) {
            if (!(mc.crosshairTarget instanceof BlockHitResult hit && this.usableHitBlock(hit.getBlockPos()))) {
               return this.movementPitch;
            } else if (mc.world.getBlockState(hit.getBlockPos()).isOf(Blocks.OBSIDIAN)) {
               this.placedBase = hit.getBlockPos().toImmutable();
               this.advance(2);
               return this.movementPitch;
            } else {
               // Fire, short grass and thin snow are replaced: the obsidian goes into their own block.
               BlockPos placement = mc.world.getBlockState(hit.getBlockPos()).isReplaceable() ? hit.getBlockPos() : hit.getBlockPos().offset(hit.getSide());
               if (!this.occupied(placement) && !this.occupied(hit.getBlockPos())) {
                  if (this.useItem(Items.OBSIDIAN, hit)) {
                     this.placedBase = placement.toImmutable();
                     this.advance(2);
                  }

                  return this.movementPitch;
               } else {
                  return this.movementPitch;
               }
            }
         } else if (this.stage == 2) {
            if (this.lastActionAge != Integer.MIN_VALUE && mc.player.age - this.lastActionAge < 2) {
               return this.movementPitch;
            } else {
               int slot = SelectedInventoryUtils.getValue(Items.END_CRYSTAL);
               if (slot < 0) {
                  this.setEnabled(false);
                  return this.movementPitch;
               } else {
                  mc.player.getInventory().setSelectedSlot(slot);
                  ((AccessorClientPlayerInteractionManager)mc.interactionManager).kothSyncSelectedSlot();
                  this.setEnabled(false);
                  return this.movementPitch;
               }
            }
         } else if (this.stage == 3 || this.stage == 5) {
            if (HitCrystalFlow.waitsForCrystalDelay(this.stage) && !this.ready(this.rolledCrystalDelay)) {
               return this.movementPitch;
            } else if (mc.crosshairTarget instanceof BlockHitResult hit) {
               BlockPos var16 = hit.getBlockPos();
               if (this.placedBase != null && !this.placedBase.equals(var16)) {
                  return this.movementPitch;
               } else if (mc.world.getBlockState(var16).isOf(Blocks.OBSIDIAN) && !this.occupied(var16)) {
                  if (this.useItem(Items.END_CRYSTAL, hit)) {
                     this.completedActionAge = mc.player.age;
                     this.setEnabled(false);
                  }

                  return this.movementPitch;
               } else {
                  return this.movementPitch;
               }
            } else {
               return this.movementPitch;
            }
         } else {
            if (HitCrystalFlow.waitsForCrystalDelay(this.stage) && !this.ready(this.rolledCrystalDelay)) {
               return this.movementPitch;
            } else if (!this.timingReady()) {
               return this.movementPitch;
            } else {
               EndCrystalEntity target = null;
               boolean silentHit = false;
               if (mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof EndCrystalEntity found && found.isAlive()) {
                  target = found;
               } else if (this.silentRotations.isEnabled()
                  && beforeMovement
                  && mc.getCameraEntity() == mc.player
                  && !mc.player.hasVehicle()
                  && !MathClampUtils.isClampActive()) {
                  BlockPos aimedBase = this.placedBase;
                  if (aimedBase == null && mc.crosshairTarget instanceof BlockHitResult hit) {
                     aimedBase = hit.getBlockPos();
                  }

                  if (aimedBase == null || !mc.world.getBlockState(aimedBase).isOf(Blocks.OBSIDIAN)) {
                     this.setEnabled(false);
                     return this.movementPitch;
                  }

                  for (Entity entity : mc.world.getEntities()) {
                     if (entity instanceof EndCrystalEntity found
                        && found.isAlive()
                        && found.getEntityPos().distanceTo(aimedBase.up().toCenterPos()) < 1.0
                        && distanceToBox(found, mc.player.getEyePos()) <= 2.7
                        && !this.hasDeathDrops(found.getBlockPos())) {
                        float candidatePitch = MathClampUtils.getWrapDegrees(mc.player.getEyePos(), found.getEntityPos().add(0.0, 0.45, 0.0))[1];
                        target = found;
                        silentHit = true;
                        this.movementPitch = candidatePitch;
                        break;
                     }
                  }
               }

               if (target != null && !this.hasDeathDrops(target.getBlockPos())) {
                  float resultPitch = this.movementPitch;
                  if (silentHit && beforeMovement && Float.isFinite(resultPitch)) {
                     this.pendingSilentTarget = target;
                  } else {
                     this.attack(target, false);
                  }

                  return resultPitch;
               } else {
                  return this.movementPitch;
               }
            }
         }
      } else {
         return this.movementPitch;
      }
   }
}
