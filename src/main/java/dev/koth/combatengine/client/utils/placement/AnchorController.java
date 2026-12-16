package dev.koth.combatengine.client.utils.placement;

import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.event.interaction.ItemUseEvent;
import dev.koth.combatengine.client.keyboard.KeybindingCache;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.ItemListSetting;
import dev.koth.combatengine.client.settings.Setting;
import dev.koth.combatengine.client.utils.MathRng;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public class AnchorController implements MinecraftAccess {
   private static final int PLACEMENT_CONFIRMATION_TICKS = 20;
   private static final int MAX_ANCHOR_CHARGES = 4;
   private static final int EXPLOSION_EFFECT_WINDOW_TICKS = 20;
   private static final int DETONATION_RETRY_TICKS = 20;
   private static final List<Item> DEFAULT_WHITELIST = List.of(
      Items.RESPAWN_ANCHOR,
      Items.GLOWSTONE,
      Items.WOODEN_SWORD,
      Items.STONE_SWORD,
      Items.IRON_SWORD,
      Items.GOLDEN_SWORD,
      Items.DIAMOND_SWORD,
      Items.NETHERITE_SWORD
   );
   private final Predicate<Object> visibleWhen;
   public final BooleanSetting autoCharge = new BooleanSetting("Auto Charge", true);
   public final IntSetting chargeChance = new IntSetting("Charge Chance", 100, 0, 100, "%");
   public final FloatRangeSetting charges = new FloatRangeSetting("Charges", 1.0F, 1.0F, 1.0F, 4.0F, 1.0F, " charges");
   public final FloatRangeSetting glowstoneDelay = new FloatRangeSetting("Glowstone Delay", 0.0F, 1.0F, 0.0F, 20.0F, 1.0F, " ticks");
   public final IntSetting glowstoneChance = new IntSetting("Glowstone Chance", 100, 0, 100, "%");
   public final BooleanSetting autoExplode = new BooleanSetting("Auto Explode", true);
   public final IntSetting explodeSlot = new IntSetting("Explode Slot", 1, 1, 9);
   public final FloatRangeSetting explodeDelay = new FloatRangeSetting("Explode Delay", 0.0F, 1.0F, 0.0F, 20.0F, 1.0F, " ticks");
   public final IntSetting explodeChance = new IntSetting("Explode Chance", 100, 0, 100, "%");
   public final BooleanSetting safeAnchor = new BooleanSetting("Safe Anchor", false);
   public final FloatRangeSetting safeBlockDelay = new FloatRangeSetting("Safe Block Delay", 0.0F, 1.0F, 0.0F, 20.0F, 1.0F, " ticks");
   public final ItemListSetting itemWhitelist = new ItemListSetting("Item Whitelist");
   public final HotbarSlotsSetting hotbarWhitelist = new HotbarSlotsSetting("Hotbar Whitelist");
   public final FloatRangeSetting switchDelay = new FloatRangeSetting("Switch Delay", 0.0F, 1.0F, 0.0F, 20.0F, 1.0F, " ticks");
   public final IntSetting switchChance = new IntSetting("Switch Chance", 100, 0, 100, "%");
   private int switchTicks;
   private int glowstoneTicks;
   private int explodeTicks;
   private int safetyTicks;
   private boolean interacting;
   private boolean restoreUseKey;
   private int selectedAutomationSlot = -1;
   private BlockPos pendingSafetyAnchor;
   private BlockPos safetyAnchor;
   private boolean safetyBlockPlaced;
   private BlockPos recentExplodedAnchor;
   private int recentDetonationTick;
   private BlockPos chargeTarget;
   private int targetCharges;
   private volatile BlockPos pendingPlacement;
   private volatile BlockPos rejectedPlacement;
   private int placementTick;
   private Vec3d lastExplosionPosition;
   private int lastExplosionTick;

   public AnchorController(Predicate<Object> visibleWhen) {
      this.visibleWhen = visibleWhen;

      for (Item item : DEFAULT_WHITELIST) {
         this.itemWhitelist.setEntrySelected(item, true);
      }

      this.autoCharge.setVisibilityPredicate(this.visibleWhen);
      this.chargeChance.setVisibilityPredicate(this::showChargeChance);
      this.charges.setVisibilityPredicate(this::showCharges);
      this.glowstoneDelay.setVisibilityPredicate(this::showGlowstoneDelay);
      this.glowstoneChance.setVisibilityPredicate(this::showGlowstoneChance);
      this.autoExplode.setVisibilityPredicate(this.visibleWhen);
      this.explodeSlot.setVisibilityPredicate(this.visibleWhen);
      this.explodeDelay.setVisibilityPredicate(this::showExplodeDelay);
      this.explodeChance.setVisibilityPredicate(this::showExplodeChance);
      this.safeAnchor.setVisibilityPredicate(this.visibleWhen);
      this.safeBlockDelay.setVisibilityPredicate(this::showSafeBlockDelay);
      this.switchDelay.setVisibilityPredicate(this.visibleWhen);
      this.switchChance.setVisibilityPredicate(this.visibleWhen);
      this.itemWhitelist.setVisibilityPredicate(this.visibleWhen);
      this.hotbarWhitelist.setVisibilityPredicate(this.visibleWhen);
   }

   public List<Setting> getSettings() {
      return List.of(
         this.autoCharge,
         this.chargeChance,
         this.charges,
         this.glowstoneDelay,
         this.glowstoneChance,
         this.autoExplode,
         this.explodeSlot,
         this.explodeDelay,
         this.explodeChance,
         this.safeAnchor,
         this.safeBlockDelay,
         this.switchDelay,
         this.switchChance,
         this.itemWhitelist,
         this.hotbarWhitelist
      );
   }

   public void reset() {
      this.switchTicks = 0;
      this.glowstoneTicks = 0;
      this.explodeTicks = 0;
      this.safetyTicks = 0;
      this.interacting = false;
      this.selectedAutomationSlot = -1;
      this.chargeTarget = null;
      this.pendingPlacement = null;
      this.rejectedPlacement = null;
      this.lastExplosionPosition = null;
      this.resetSafety();
   }

   public boolean onItemUse(ItemUseEvent.Pre event) {
      if (event.getPlayer() != CLIENT.player || event.getHand() != Hand.MAIN_HAND) {
         return false;
      } else if (!this.interacting && this.isAllowedHeldItem()) {
         BlockHitResult hit = event.getBlockHit();
         if (hit != null && hit.getType() == Type.BLOCK) {
            if (this.safetyAnchor != null && !this.hasUnchargedSafetyAnchor()) {
               this.resetSafety();
            }

            if (this.hasUnchargedSafetyAnchor() && !PlacementWorldQueries.isBlock(hit.getBlockPos(), Blocks.RESPAWN_ANCHOR)) {
               event.cancel();
               return true;
            } else if (event.getStack().isOf(Items.RESPAWN_ANCHOR) && !PlacementWorldQueries.isBlock(hit.getBlockPos(), Blocks.RESPAWN_ANCHOR)) {
               this.resetDelays();
               this.pendingPlacement = placementPosition(hit).toImmutable();
               this.rejectedPlacement = null;
               this.placementTick = CLIENT.player.age;
               this.pendingSafetyAnchor = this.safeAnchor.getValue() ? placementPosition(hit) : null;
               this.safetyAnchor = null;
               this.safetyBlockPlaced = false;
               return false;
            } else if (!PlacementWorldQueries.isBlock(hit.getBlockPos(), Blocks.RESPAWN_ANCHOR)) {
               return false;
            } else {
               boolean needsCharge = this.needsMoreCharges(hit.getBlockPos());
               if (needsCharge && !this.autoCharge.getValue()) {
                  return false;
               } else if (!needsCharge && !this.autoExplode.getValue()) {
                  return false;
               } else {
                  event.cancel();
                  return true;
               }
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public void onItemUseComplete(ItemUseEvent.Post event) {
      if (event.getPlayer() == CLIENT.player && event.getHand() == Hand.MAIN_HAND && this.pendingSafetyAnchor != null) {
         this.safetyAnchor = this.pendingSafetyAnchor;
         if (!this.safeAnchor.getValue() || !PlacementWorldQueries.isUnchargedRespawnAnchor(this.safetyAnchor)) {
            this.safetyAnchor = null;
         }

         this.pendingSafetyAnchor = null;
      }
   }

   public void onBlockUpdate(BlockUpdateS2CPacket packet) {
      BlockPos position = packet.getPos();
      if (position.equals(this.pendingPlacement) || position.equals(this.rejectedPlacement)) {
         boolean anchorPresent = packet.getState().isOf(Blocks.RESPAWN_ANCHOR);
         CLIENT.execute(() -> this.applyBlockUpdate(position, anchorPresent));
      }
   }

   public void onExplosion(Vec3d position) {
      CLIENT.execute(() -> this.rememberExplosion(position));
   }

   private boolean shouldDelayCharging(BlockPos position) {
      if (CLIENT.player.age - this.placementTick > 20) {
         this.pendingPlacement = null;
         this.rejectedPlacement = null;
         return false;
      } else {
         return position.equals(this.rejectedPlacement)
            ? true
            : position.equals(this.pendingPlacement) && (this.isNearRecentExplosion(position) || wouldIntersectMovingEntity(position));
      }
   }

   private boolean isNearRecentExplosion(BlockPos position) {
      return this.lastExplosionPosition != null
         && CLIENT.player.age - this.lastExplosionTick <= 20
         && this.lastExplosionPosition.squaredDistanceTo(Vec3d.ofCenter(position)) <= 36.0;
   }

   static boolean wouldIntersectMovingEntity(BlockPos position) {
      Box placement = new Box(position);

      for (Entity entity : CLIENT.world.getOtherEntities(CLIENT.player, placement.expand(3.0))) {
         if (entity.isAlive() && !entity.isSpectator()) {
            Vec3d displacement = entity.getEntityPos().subtract(entity.lastX, entity.lastY, entity.lastZ);
            if (entity.getBoundingBox().expand(1.0 + displacement.length() * 5.0).intersects(placement)) {
               return true;
            }
         }
      }

      return false;
   }

   private void resetDelays() {
      this.switchTicks = 0;
      this.glowstoneTicks = 0;
      this.explodeTicks = 0;
      this.safetyTicks = 0;
   }

   public void onInputPre() {
      if (MinecraftRenderState.getScreen() == null && CLIENT.player != null && CLIENT.world != null) {
         if (this.recentExplodedAnchor != null && !PlacementWorldQueries.isBlock(this.recentExplodedAnchor, Blocks.RESPAWN_ANCHOR)) {
            this.recentExplodedAnchor = null;
         }

         if (!KeybindingCache.isPressed(CLIENT.options.useKey)) {
            this.selectedAutomationSlot = -1;
            this.resetSafety();
         } else if (this.safetyAnchor != null && !this.hasUnchargedSafetyAnchor()) {
            this.resetSafety();
         }

         if (this.hasUnchargedSafetyAnchor()
            && !this.safetyBlockPlaced
            && CLIENT.crosshairTarget instanceof BlockHitResult hit
            && hit.getType() == Type.BLOCK
            && !PlacementWorldQueries.isBlock(hit.getBlockPos(), Blocks.RESPAWN_ANCHOR)) {
            if (this.safetyTicks++ >= sampleDelay(this.safeBlockDelay)) {
               this.placeSafetyBlock(hit);
            }
         } else {
            this.switchTicks++;
            this.glowstoneTicks++;
            this.explodeTicks++;
            if (CLIENT.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK) {
               if (KeybindingCache.isPressed(CLIENT.options.useKey) && this.isAllowedHeldItem()) {
                  if (!PlacementWorldQueries.isBlock(hit.getBlockPos(), Blocks.RESPAWN_ANCHOR)) {
                     if (this.isHoldingSelectedGlowstone()) {
                        this.suppressUseKey();
                     }
                  } else if (hit.getBlockPos().equals(this.recentExplodedAnchor) && CLIENT.player.age - this.recentDetonationTick <= 20) {
                     this.suppressUseKey();
                  } else {
                     this.suppressUseKey();
                     if (this.needsMoreCharges(hit.getBlockPos())) {
                        this.chargeAnchor(hit);
                     } else {
                        this.explodeAnchor(hit);
                     }
                  }
               }
            }
         }
      }
   }

   private void chargeAnchor(BlockHitResult hit) {
      if (passesChance(this.chargeChance.getValue())) {
         if (this.switchTicks >= sampleDelay(this.switchDelay)) {
            if (!CLIENT.player.getMainHandStack().isOf(Items.GLOWSTONE)) {
               if (!passesChance(this.switchChance.getValue())) {
                  return;
               }

               this.switchTicks = 0;
               InventoryItems.selectItemFromHotbar(Items.GLOWSTONE);
               this.selectedAutomationSlot = CLIENT.player.getInventory().getSelectedSlot();
            }

            if (this.autoCharge.getValue() && CLIENT.player.getMainHandStack().isOf(Items.GLOWSTONE)) {
               if (this.glowstoneTicks >= sampleDelay(this.glowstoneDelay) && !this.shouldDelayCharging(hit.getBlockPos())) {
                  if (passesChance(this.glowstoneChance.getValue())) {
                     this.glowstoneTicks = 0;
                     this.explodeTicks = 0;
                     this.switchTicks = 0;
                     this.interact(hit);
                  }
               }
            }
         }
      }
   }

   private void explodeAnchor(BlockHitResult hit) {
      int slot = this.explodeSlot.getValue() - 1;
      if (CLIENT.player.getInventory().getSelectedSlot() != slot) {
         if (this.switchTicks < sampleDelay(this.switchDelay) || !passesChance(this.switchChance.getValue())) {
            return;
         }

         this.switchTicks = 0;
         InventoryItems.selectHotbarSlot(slot);
         this.selectedAutomationSlot = slot;
      }

      if (CLIENT.player.getInventory().getSelectedSlot() == slot && this.autoExplode.getValue()) {
         if (this.explodeTicks >= sampleDelay(this.explodeDelay) && passesChance(this.explodeChance.getValue())) {
            this.explodeTicks = 0;
            this.interact(hit);
            this.recentExplodedAnchor = hit.getBlockPos();
            this.recentDetonationTick = CLIENT.player.age;
         }
      }
   }

   public void onInputPost() {
      if (this.restoreUseKey) {
         this.restoreUseKey = false;
         if (MinecraftRenderState.getScreen() == null && KeybindingCache.isPressed(CLIENT.options.useKey)) {
            CLIENT.options.useKey.setPressed(true);
         }
      }
   }

   private void suppressUseKey() {
      this.restoreUseKey = true;
      CLIENT.options.useKey.setPressed(false);
   }

   private void interact(BlockHitResult hit) {
      this.interacting = true;
      this.suppressUseKey();
      PlacementWorldQueries.interactMainHand(hit, true);
      this.interacting = false;
   }

   private void placeSafetyBlock(BlockHitResult hit) {
      int slot = InventoryItems.findStackInHotbar(AnchorController::isSafetyBlock);
      if (slot != -1) {
         InventoryItems.selectHotbarSlot(slot);
         this.selectedAutomationSlot = slot;
         if (CLIENT.player.getMainHandStack().isOf(Items.GLOWSTONE)) {
            this.interacting = true;
            this.suppressUseKey();
            ActionResult result = PlacementWorldQueries.interactMainHand(hit, true);
            this.interacting = false;
            this.safetyBlockPlaced = result.isAccepted();
         }
      }
   }

   public boolean isInteracting() {
      return this.interacting;
   }

   private boolean hasUnchargedSafetyAnchor() {
      return this.safetyAnchor != null && PlacementWorldQueries.isUnchargedRespawnAnchor(this.safetyAnchor);
   }

   private void resetSafety() {
      this.pendingSafetyAnchor = null;
      this.safetyAnchor = null;
      this.safetyBlockPlaced = false;
      this.safetyTicks = 0;
   }

   static BlockPos placementPosition(BlockHitResult hit) {
      return new ItemPlacementContext(CLIENT.player, Hand.MAIN_HAND, CLIENT.player.getMainHandStack(), hit).getBlockPos();
   }

   private boolean needsMoreCharges(BlockPos position) {
      int currentCharges = (Integer)CLIENT.world.getBlockState(position).get(RespawnAnchorBlock.CHARGES);
      if (currentCharges == 0) {
         this.chargeTarget = null;
         return true;
      } else if (!this.autoCharge.getValue()) {
         return false;
      } else {
         if (!position.equals(this.chargeTarget)) {
            this.chargeTarget = position.toImmutable();
            int minimum = Math.round(this.charges.getLower());
            int maximum = Math.round(this.charges.getUpper());
            this.targetCharges = Math.clamp((long)MathRng.randomInt(minimum, maximum + 1), 1, 4);
         }

         return currentCharges < this.targetCharges;
      }
   }

   private boolean isHoldingSelectedGlowstone() {
      return this.selectedAutomationSlot != -1
         && CLIENT.player.getInventory().getSelectedSlot() == this.selectedAutomationSlot
         && CLIENT.player.getMainHandStack().isOf(Items.GLOWSTONE);
   }

   private boolean isAllowedHeldItem() {
      return this.selectedAutomationSlot != -1 && CLIENT.player.getInventory().getSelectedSlot() == this.selectedAutomationSlot
         ? true
         : this.itemWhitelist.acceptsHeldItem() && this.hotbarWhitelist.permitsCurrentSlot();
   }

   private static int sampleDelay(FloatRangeSetting setting) {
      return Math.max(0, Math.round(setting.sampleGaussian()));
   }

   private static boolean passesChance(int percent) {
      return percent >= 100 || MathRng.randomInt(1, 100) <= percent;
   }

   static boolean isSafetyBlock(ItemStack stack) {
      return stack.isOf(Items.GLOWSTONE);
   }

   private void rememberExplosion(Vec3d position) {
      if (CLIENT.player != null) {
         this.lastExplosionPosition = position;
         this.lastExplosionTick = CLIENT.player.age;
      }
   }

   private void applyBlockUpdate(BlockPos position, boolean anchorPresent) {
      if (position.equals(this.pendingPlacement) || position.equals(this.rejectedPlacement)) {
         this.pendingPlacement = null;
         this.rejectedPlacement = anchorPresent ? null : position;
      }
   }

   private boolean showSafeBlockDelay(Object context) {
      return this.visibleWhen.test(context) && this.safeAnchor.getValue();
   }

   private boolean showExplodeChance(Object context) {
      return this.visibleWhen.test(context) && this.autoExplode.getValue();
   }

   private boolean showExplodeDelay(Object context) {
      return this.visibleWhen.test(context) && this.autoExplode.getValue();
   }

   private boolean showGlowstoneChance(Object context) {
      return this.visibleWhen.test(context) && this.autoCharge.getValue();
   }

   private boolean showGlowstoneDelay(Object context) {
      return this.visibleWhen.test(context) && this.autoCharge.getValue();
   }

   private boolean showCharges(Object context) {
      return this.visibleWhen.test(context) && this.autoCharge.getValue();
   }

   private boolean showChargeChance(Object context) {
      return this.visibleWhen.test(context) && this.autoCharge.getValue();
   }
}
