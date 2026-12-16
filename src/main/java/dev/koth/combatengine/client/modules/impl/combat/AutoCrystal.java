package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.AttackKeyEvent;
import dev.koth.combatengine.client.event.input.UseKeyEvent;
import dev.koth.combatengine.client.event.interaction.BlockBreakingEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.ItemListSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.utils.CooldownTimer;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

public class AutoCrystal extends Module {
   private static final double NEARBY_DEATH_RADIUS = 6.0;
   private static final CharSequence returnToOption3 = CatalogText.literal("Original");
   private static final CharSequence returnToOption = CatalogText.literal("Slot");
   private static final CharSequence returnToOption2 = CatalogText.literal("Item");
   private static FloatRangeSetting placeDelay;
   private static FloatRangeSetting breakDelay;
   private static IntSetting failChance;
   private static BooleanSetting stopOnKill;
   private static BooleanSetting fakePunch;
   private static BooleanSetting placeObsidian;
   private static FloatRangeSetting switchDelay;
   private static FloatRangeSetting placeObsidianDelay;
   private static BooleanSetting switchBack;
   private static ChoiceSetting returnTo;
   private static HotbarSlotsSetting returnSlots;
   private static ItemListSetting returnItems;
   private static ItemListSetting itemWhitelist;
   private static HotbarSlotsSetting hotbarWhitelist;
   private static KeybindSetting activateKey;
   private CooldownTimer placeTimer;
   private CooldownTimer breakTimer;
   private CrystalPlacementStage stage;
   private long stageReadyAtTick;
   private BlockPos pendingObsidianPosition;
   private boolean obsidianPlacementPending;
   private boolean lastActionWasPlacement;
   private boolean actionSentThisTick;
   private static String placeDelayTooltip;
   private static String breakDelayTooltip;
   private static String placeObsidianTooltip;
   private static String obsidianOptionsTooltip;

   public AutoCrystal() {
      super(new ModuleInfo(CatalogText.literal("Auto Crystal"), CatalogText.literal("Automatically places and detonates crystals"), ModuleCategory.COMBAT));
   }

   @Override
   public void postInitialize() {
      this.placeTimer = new CooldownTimer();
      this.breakTimer = new CooldownTimer();
      this.stage = CrystalPlacementStage.NONE;
      this.lastActionWasPlacement = true;
      itemWhitelist.setEntrySelected(Items.END_CRYSTAL, true);
      placeObsidian.description(CatalogText.literal("Hit Crystal, places obsidian and switches to crystal when you press the activate key"));
      fakePunch.description(CatalogText.literal("Spam attack and use clicks while holding a crystal, without checking for crystals"));
      itemWhitelist.description(CatalogText.literal("Items you can hold to start the Hit Crystal sequence"));
      switchDelay.setVisibilityPredicate(ignored -> placeObsidian.getValue());
      placeObsidianDelay.setVisibilityPredicate(ignored -> placeObsidian.getValue());
      switchBack.setVisibilityPredicate(ignored -> placeObsidian.getValue());
      returnTo.setVisibilityPredicate(ignored -> placeObsidian.getValue() && switchBack.getValue());
      returnSlots.setVisibilityPredicate(ignored -> placeObsidian.getValue() && switchBack.getValue() && returnTo.isSelected(returnToOption));
      returnItems.setVisibilityPredicate(ignored -> placeObsidian.getValue() && switchBack.getValue() && returnTo.isSelected(returnToOption2));
      itemWhitelist.setVisibilityPredicate(ignored -> placeObsidian.getValue());
      hotbarWhitelist.setVisibilityPredicate(ignored -> placeObsidian.getValue());
      if (placeDelayTooltip == null) {
         placeDelayTooltip = "Timing";
      }

      placeDelay.tooltip(placeDelayTooltip);
      if (breakDelayTooltip == null) {
         breakDelayTooltip = "Timing";
      }

      breakDelay.tooltip(breakDelayTooltip);
      if (placeObsidianTooltip == null) {
         placeObsidianTooltip = "Hit Crystal";
      }

      placeObsidian.tooltip(placeObsidianTooltip);
      if (obsidianOptionsTooltip == null) {
         obsidianOptionsTooltip = "Hit Crystal";
      }

      switchDelay.tooltip(obsidianOptionsTooltip);
      placeObsidianDelay.tooltip(obsidianOptionsTooltip);
      switchBack.tooltip(obsidianOptionsTooltip);
      returnTo.tooltip(obsidianOptionsTooltip);
      returnSlots.tooltip(obsidianOptionsTooltip);
      returnItems.tooltip(obsidianOptionsTooltip);
      itemWhitelist.tooltip(obsidianOptionsTooltip);
      hotbarWhitelist.tooltip(obsidianOptionsTooltip);
   }

   @Override
   public void onEnable() {
      super.onEnable();
      this.placeTimer.reset();
      this.breakTimer.reset();
      this.lastActionWasPlacement = true;
      this.actionSentThisTick = false;
      this.resetSequence(false);
   }

   @Override
   public void onDisable() {
      this.resetSequence(false);
      this.lastActionWasPlacement = true;
      this.actionSentThisTick = false;
      super.onDisable();
   }

   @Subscribe
   private void onAttackKey(AttackKeyEvent event) {
      this.actionSentThisTick = false;
      if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null && !activateKey.isListeningForKey()) {
         if (!activateKey.getKey().isPressed()) {
            if (this.stage != CrystalPlacementStage.NONE) {
               this.resetSequence(switchBack.getValue());
            }

            this.lastActionWasPlacement = true;
         } else if (stopOnKill.getValue() && hasNearbyDeadPlayer(6.0)) {
            if (this.stage != CrystalPlacementStage.NONE) {
               this.resetSequence(switchBack.getValue());
            }
         } else {
            this.updateSequence();
            if (this.shouldFakePunch()) {
               if (this.breakTimer.hasElapsedTicks(sampleDelayTicks(breakDelay))) {
                  if (this.lastActionWasPlacement || !this.placeTimer.hasElapsedTicks(sampleDelayTicks(placeDelay))) {
                     if (!this.rollFailure()) {
                        event.addClick();
                     }

                     this.breakTimer.reset();
                     this.lastActionWasPlacement = false;
                     this.actionSentThisTick = true;
                  }
               }
            } else {
               if (event.hasClicks() && this.shouldSuppressMining()) {
                  event.setClickCount(0);
               }

               if (this.stage == CrystalPlacementStage.NONE || this.stage == CrystalPlacementStage.CRYSTAL) {
                  if (InventoryItems.holdsInEitherHand(Items.END_CRYSTAL)) {
                     if (client.crosshairTarget instanceof EntityHitResult hit
                        && hit.getEntity() instanceof EndCrystalEntity crystal
                        && !crystal.isRemoved()
                        && crystal.isAlive()) {
                        if (this.breakTimer.hasElapsedTicks(sampleDelayTicks(breakDelay))) {
                           if (!event.hasClicks() && !this.rollFailure()) {
                              event.addClick();
                           }

                           this.breakTimer.reset();
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Subscribe
   private void onUseKey(UseKeyEvent event) {
      if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null && !activateKey.isListeningForKey()) {
         if (activateKey.getKey().isPressed()) {
            if (!stopOnKill.getValue() || !hasNearbyDeadPlayer(6.0)) {
               switch (this.stage) {
                  case SWITCH_OBSIDIAN:
                  case SWITCH_CRYSTAL:
                     event.setClickCount(0);
                     break;
                  case PLACE_OBSIDIAN:
                     this.handleObsidianUse(event);
                     break;
                  case NONE:
                  case CRYSTAL:
                     this.handleCrystalUse(event);
               }
            }
         }
      }
   }

   @Subscribe
   private void onBlockBreaking(BlockBreakingEvent.Pre event) {
      if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null && !activateKey.isListeningForKey()) {
         if (activateKey.getKey().isPressed() && this.shouldSuppressMining()) {
            if (client.interactionManager.isBreakingBlock()) {
               client.interactionManager.cancelBlockBreaking();
            }

            event.cancel();
         }
      }
   }

   private void updateSequence() {
      BlockState pointedState = this.getCrosshairBlockState();
      if (pointedState != null && pointedState.isOf(Blocks.RESPAWN_ANCHOR)) {
         if (this.stage != CrystalPlacementStage.NONE) {
            this.resetSequence(switchBack.getValue());
         }
      } else {
         if (this.stage == CrystalPlacementStage.NONE) {
            this.tryStartSequence();
            if (this.stage == CrystalPlacementStage.NONE) {
               return;
            }
         }

         CrystalPlacementStage previousStage = null;

         while (this.stage != previousStage) {
            previousStage = this.stage;
            switch (this.stage) {
               case SWITCH_OBSIDIAN:
                  if (client.player.age < this.stageReadyAtTick) {
                     return;
                  }

                  int slot = this.findObsidianSlot();
                  if (slot != -1 && DeferredActionQueue.ensureSelected(this, slot, -1, false)) {
                     this.enterStage(CrystalPlacementStage.PLACE_OBSIDIAN, sampleDelayTicks(placeObsidianDelay));
                     break;
                  }

                  this.resetSequence(false);
                  return;
               case SWITCH_CRYSTAL:
                  if (client.player.age < this.stageReadyAtTick) {
                     return;
                  }

                  int slot2 = InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.END_CRYSTAL);
                  if (slot2 == -1 || !DeferredActionQueue.ensureSelected(this, slot2, -1, false)) {
                     this.resetSequence(false);
                     return;
                  }

                  this.stage = CrystalPlacementStage.CRYSTAL;
                  this.placeTimer.reset();
            }
         }
      }
   }

   private void tryStartSequence() {
      if (placeObsidian.getValue()) {
         if (itemWhitelist.getSelectedCount() == 0 || itemWhitelist.isEntrySelected(client.player.getMainHandStack().getItem())) {
            if (hotbarWhitelist.permitsCurrentSlot()) {
               if (client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK) {
                  BlockPos position = hit.getBlockPos();
                  BlockState state = client.world.getBlockState(position);
                  boolean hasCrystal = InventoryItems.containsItemInHotbar(item -> item == Items.END_CRYSTAL);
                  if (isCrystalBase(state)) {
                     if (hasCrystal) {
                        this.enterStage(CrystalPlacementStage.SWITCH_CRYSTAL, sampleDelayTicks(switchDelay));
                     }
                  } else if (!state.isAir() && hasCrystal && this.findObsidianSlot() != -1) {
                     BlockPos placement = state.isReplaceable() ? position : position.offset(hit.getSide());
                     BlockState placementState = client.world.getBlockState(placement);
                     if (placementState.isAir() || placementState.isReplaceable()) {
                        this.enterStage(CrystalPlacementStage.SWITCH_OBSIDIAN, sampleDelayTicks(switchDelay));
                     }
                  }
               }
            }
         }
      }
   }

   private void handleObsidianUse(UseKeyEvent event) {
      if (event.getClickCount() > 1) {
         event.setClickCount(1);
      }

      if (client.player.age < this.stageReadyAtTick) {
         event.setClickCount(0);
      } else if (!(client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK)) {
         event.setClickCount(0);
      } else if (isCrystalBase(client.world.getBlockState(hit.getBlockPos()))) {
         this.enterStage(CrystalPlacementStage.SWITCH_CRYSTAL, sampleDelayTicks(switchDelay));
         event.setClickCount(0);
      } else if (!this.obsidianPlacementPending) {
         Item held = client.player.getMainHandStack().getItem();
         if (held != Items.OBSIDIAN && held != Items.BEDROCK) {
            event.setClickCount(0);
         } else {
            BlockPos position = new ItemPlacementContext(client.player, Hand.MAIN_HAND, client.player.getMainHandStack(), hit).getBlockPos();
            if (isCrystalBase(client.world.getBlockState(position))) {
               this.enterStage(CrystalPlacementStage.SWITCH_CRYSTAL, sampleDelayTicks(switchDelay));
               event.setClickCount(0);
            } else {
               this.pendingObsidianPosition = position;
               this.obsidianPlacementPending = true;
               if (!event.hasClicks()) {
                  event.addClick();
               }
            }
         }
      } else if (this.pendingObsidianPosition != null && isCrystalBase(client.world.getBlockState(this.pendingObsidianPosition))) {
         this.enterStage(CrystalPlacementStage.SWITCH_CRYSTAL, sampleDelayTicks(switchDelay));
         event.setClickCount(0);
      } else {
         this.obsidianPlacementPending = false;
         this.stageReadyAtTick = client.player.age + Math.max(1, sampleDelayTicks(placeObsidianDelay));
         event.setClickCount(0);
      }
   }

   private void handleCrystalUse(UseKeyEvent event) {
      if (this.shouldFakePunch()) {
         if (!this.actionSentThisTick) {
            if (this.placeTimer.hasElapsedTicks(sampleDelayTicks(placeDelay))) {
               if (!this.rollFailure()) {
                  event.addClick();
               }

               this.placeTimer.reset();
               this.lastActionWasPlacement = true;
               this.actionSentThisTick = true;
            }
         }
      } else if (InventoryItems.holdsInEitherHand(Items.END_CRYSTAL)) {
         if (client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK) {
            BlockPos position = hit.getBlockPos();
            if (isCrystalBase(client.world.getBlockState(position)) && !hasCrystalEntityCollision(position)) {
               if (this.placeTimer.hasElapsedTicks(sampleDelayTicks(placeDelay))) {
                  if (!event.hasClicks() && !this.rollFailure()) {
                     event.addClick();
                  }

                  this.placeTimer.reset();
               }
            }
         }
      }
   }

   private void enterStage(CrystalPlacementStage next, int ticks) {
      this.stage = next;
      this.stageReadyAtTick = client.player.age + ticks;
      this.pendingObsidianPosition = null;
      this.obsidianPlacementPending = false;
   }

   private void resetSequence(boolean restore) {
      int slot = restore ? this.resolveReturnSlot() : -1;
      if (slot == -1) {
         DeferredActionQueue.finish(this, restore);
      } else {
         DeferredActionQueue.finish(this, false);
         InventoryItems.selectHotbarSlot(slot);
      }

      this.stage = CrystalPlacementStage.NONE;
      this.stageReadyAtTick = 0L;
      this.pendingObsidianPosition = null;
      this.obsidianPlacementPending = false;
   }

   private int resolveReturnSlot() {
      if (returnTo.isSelected(returnToOption)) {
         return returnSlots.chooseSelectedSlot();
      } else {
         return returnTo.isSelected(returnToOption2) ? InventoryItems.findStackInHotbar(stack -> returnItems.isEntrySelected(stack.getItem())) : -1;
      }
   }

   private boolean shouldFakePunch() {
      return fakePunch.getValue()
         && InventoryItems.holdsInEitherHand(Items.END_CRYSTAL)
         && (this.stage == CrystalPlacementStage.NONE || this.stage == CrystalPlacementStage.CRYSTAL);
   }

   private boolean rollFailure() {
      return failChance.getValue() <= 0 ? false : Math.random() * 100.0 < failChance.getValue();
   }

   private static int sampleDelayTicks(FloatRangeSetting setting) {
      return Math.max(0, Math.round(setting.sampleGaussian()));
   }

   private BlockState getCrosshairBlockState() {
      return client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK ? client.world.getBlockState(hit.getBlockPos()) : null;
   }

   private boolean shouldSuppressMining() {
      BlockState state = this.getCrosshairBlockState();
      return state != null && (this.stage != CrystalPlacementStage.NONE || isCrystalBase(state));
   }

   private int findObsidianSlot() {
      int obsidian = InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.OBSIDIAN);
      return obsidian != -1 ? obsidian : InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.BEDROCK);
   }

   private static boolean isCrystalBase(BlockState state) {
      return state != null && (state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK));
   }

   private static boolean hasCrystalEntityCollision(BlockPos base) {
      if (client.world == null) {
         return false;
      } else {
         BlockPos above = base.up();
         if (!client.world.isAir(above)) {
            return false;
         } else {
            double x = above.getX();
            double y = above.getY();
            double z = above.getZ();
            return !client.world.getOtherEntities(null, new Box(x, y, z, x + 1.0, y + 2.0, z + 1.0)).isEmpty();
         }
      }
   }

   private static boolean hasNearbyDeadPlayer(double range) {
      if (client.player != null && client.world != null) {
         double squaredRange = range * range;

         for (PlayerEntity player : client.world.getPlayers()) {
            if (player != client.player && player.isDead() && client.player.squaredDistanceTo(player) < squaredRange) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static void appendBootstrapSettings(AutoCrystal Module) {
      CatalogSettings.append(Module, placeDelay);
      CatalogSettings.append(Module, breakDelay);
      CatalogSettings.append(Module, failChance);
      CatalogSettings.append(Module, stopOnKill);
      CatalogSettings.append(Module, fakePunch);
      CatalogSettings.append(Module, placeObsidian);
      CatalogSettings.append(Module, switchDelay);
      CatalogSettings.append(Module, placeObsidianDelay);
      CatalogSettings.append(Module, switchBack);
      CatalogSettings.append(Module, returnTo);
      CatalogSettings.append(Module, returnSlots);
      CatalogSettings.append(Module, returnItems);
      CatalogSettings.append(Module, itemWhitelist);
      CatalogSettings.append(Module, hotbarWhitelist);
      CatalogSettings.append(Module, activateKey);
   }

   public static CharSequence bootstrapReturnToOption3() {
      return returnToOption3;
   }

   public static CharSequence bootstrapReturnToOption() {
      return returnToOption;
   }

   public static CharSequence bootstrapReturnToOption2() {
      return returnToOption2;
   }

   public static void assignBootstrapSettings(
      AutoCrystal Module,
      FloatRangeSetting preparedPlaceDelay,
      FloatRangeSetting preparedPlaceObsidianDelay,
      BooleanSetting preparedSwitchBack,
      BooleanSetting preparedFakePunch,
      FloatRangeSetting preparedBreakDelay,
      FloatRangeSetting preparedSwitchDelay,
      BooleanSetting preparedPlaceObsidian,
      HotbarSlotsSetting preparedHotbarWhitelist,
      ItemListSetting preparedItemWhitelist,
      HotbarSlotsSetting preparedReturnSlots,
      IntSetting preparedFailChance,
      ChoiceSetting preparedReturnTo,
      KeybindSetting preparedActivateKey,
      ItemListSetting preparedReturnItems,
      BooleanSetting preparedStopOnKill
   ) {
      placeDelay = preparedPlaceDelay;
      placeObsidianDelay = preparedPlaceObsidianDelay;
      switchBack = preparedSwitchBack;
      fakePunch = preparedFakePunch;
      breakDelay = preparedBreakDelay;
      switchDelay = preparedSwitchDelay;
      placeObsidian = preparedPlaceObsidian;
      hotbarWhitelist = preparedHotbarWhitelist;
      itemWhitelist = preparedItemWhitelist;
      returnSlots = preparedReturnSlots;
      failChance = preparedFailChance;
      returnTo = preparedReturnTo;
      activateKey = preparedActivateKey;
      returnItems = preparedReturnItems;
      stopOnKill = preparedStopOnKill;
   }
}
