package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.AttackKeyEvent;
import dev.koth.combatengine.client.event.input.HotbarKeyEvent;
import dev.koth.combatengine.client.event.input.UseKeyEvent;
import dev.koth.combatengine.client.handlers.AttackCooldownTracker;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.keyboard.KeybindingCache;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.internals.Targets;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.settings.ItemListSetting;
import dev.koth.combatengine.client.utils.CooldownTimer;
import dev.koth.combatengine.client.utils.interaction.EntityInteractions;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.targeting.EntityPredicates;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;

public class ShieldBreaker extends Module {
   private static final CharSequence modeOption = CatalogText.literal("Click");
   private static final CharSequence modeOption2 = CatalogText.literal("Normal");
   private static final CharSequence returnToOption = CatalogText.literal("Original");
   private static final CharSequence returnToOption2 = CatalogText.literal("Slot");
   private static final CharSequence returnToOption3 = CatalogText.literal("Item");
   public static ChoiceSetting mode;
   public static FloatRangeSetting reactionDelay;
   public static FloatRangeSetting attackDelay;
   public static BooleanSetting autoSwap;
   public static BooleanSetting swapBack;
   public static FloatRangeSetting swapBackDelay;
   public static ChoiceSetting returnTo;
   public static HotbarSlotsSetting returnSlots;
   public static ItemListSetting returnItems;
   public static BooleanSetting unblockOwnShield;
   public static BooleanSetting stun;
   public static ItemListSetting itemWhitelist;
   public static HotbarSlotsSetting hotbarWhitelist;
   private CooldownTimer attackTimer;
   private CooldownTimer switchTimer;
   private int selectedAxeSlot;
   private PlayerEntity shieldTarget;
   private PlayerEntity previousShieldTarget;
   private PlayerEntity timedAttackTarget;
   private boolean attackDelayActive;
   private boolean switchDelayActive;
   private boolean ownShieldReleased;
   private boolean restoreShieldRequested;
   private boolean unblockTickPending;
   private static String reactionSection;
   private static String attackSection;
   private static String returnChoiceSection;
   private static String returnSelectionSection;
   private static String itemConditionsSection;
   private static String hotbarConditionsSection;

   public ShieldBreaker() {
      this(new ModuleInfo(CatalogText.literal("Shield Breaker"), CatalogText.literal("Breaks enemy shields"), ModuleCategory.COMBAT));
   }

   public ShieldBreaker(ModuleInfo info) {
      super(info);
   }

   @Override
   public void postInitialize() {
      this.attackTimer = new CooldownTimer();
      this.switchTimer = new CooldownTimer();
      this.selectedAxeSlot = -1;
      reactionDelay.setVisibilityPredicate(ignored -> mode.isSelected(modeOption2));
      attackDelay.setVisibilityPredicate(ignored -> mode.isSelected(modeOption2));
      autoSwap.setVisibilityPredicate(ignored -> mode.isSelected(modeOption2));
      unblockOwnShield.setVisibilityPredicate(ignored -> mode.isSelected(modeOption2));
      swapBack.setVisibilityPredicate(ignored -> mode.isSelected(modeOption) || mode.isSelected(modeOption2) && autoSwap.getValue());
      swapBackDelay.setVisibilityPredicate(
         ignored -> swapBack.getValue() && (mode.isSelected(modeOption) || mode.isSelected(modeOption2) && autoSwap.getValue())
      );
      returnTo.setVisibilityPredicate(ignored -> usesReturnSelection());
      returnSlots.setVisibilityPredicate(ignored -> usesReturnSelection() && returnTo.isSelected(returnToOption2));
      returnItems.setVisibilityPredicate(ignored -> usesReturnSelection() && returnTo.isSelected(returnToOption3));
      if (reactionSection == null) {
         reactionSection = "Timing";
      }

      reactionDelay.tooltip(reactionSection);
      if (attackSection == null) {
         attackSection = "Timing";
      }

      attackDelay.tooltip(attackSection);
      swapBackDelay.tooltip(attackSection);
      if (returnChoiceSection == null) {
         returnChoiceSection = "Return";
      }

      returnTo.tooltip(returnChoiceSection);
      if (returnSelectionSection == null) {
         returnSelectionSection = "Return";
      }

      returnSlots.tooltip(returnSelectionSection);
      returnItems.tooltip(returnSelectionSection);
      if (itemConditionsSection == null) {
         itemConditionsSection = "Conditions";
      }

      itemWhitelist.tooltip(itemConditionsSection);
      if (hotbarConditionsSection == null) {
         hotbarConditionsSection = "Conditions";
      }

      hotbarWhitelist.tooltip(hotbarConditionsSection);
   }

   private static boolean usesReturnSelection() {
      return swapBack.getValue() && (mode.isSelected(modeOption) || mode.isSelected(modeOption2) && autoSwap.getValue());
   }

   @Override
   public void onEnable() {
      this.resetShieldBreakState();
      super.onEnable();
   }

   @Override
   public void onDisable() {
      DeferredActionQueue.finish(this, true);
      this.resetShieldBreakState();
      super.onDisable();
   }

   @Subscribe
   private void onHotbarKey(HotbarKeyEvent event) {
      if (event.slot == 0) {
         this.releaseOwnShield();
         this.prepareAxeSwap();
      }

      if (this.unblockTickPending) {
         event.setClickCount(0);
      } else if (event.slot == this.selectedAxeSlot) {
         this.selectedAxeSlot = -1;
         int ticks = Math.max(0, Math.round(swapBackDelay.sampleGaussian()));
         boolean restoreAll = swapBack.getValue() && returnTo.isSelected(returnToOption);
         if (!DeferredActionQueue.select(this, event.slot, ticks, restoreAll, this::onSwapEnded)) {
            this.shieldTarget = null;
         } else {
            event.addClick();
         }
      }
   }

   @Subscribe(
      priority = EventPriority.LOWEST
   )
   private void onAttackKey(AttackKeyEvent event) {
      if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null) {
         if (this.unblockTickPending) {
            this.unblockTickPending = false;
            Targets.shieldBreakActive = false;
            event.setClickCount(0);
         } else if (this.previousShieldTarget != null) {
            this.previousShieldTarget = null;
            if (!Targets.shieldBreakActive && !event.hasClicks()) {
               event.addClick();
            }

            Targets.shieldBreakActive = false;
         } else {
            Targets.shieldBreakActive = false;
            if (this.shieldTarget != null) {
               PlayerEntity target = this.shieldTarget;
               this.shieldTarget = null;
               if (InventoryItems.holdsAxe()) {
                  this.addShieldAttack(event, target);
               }
            } else {
               if (mode.isSelected(modeOption)) {
                  this.handleClickAttack(event);
               } else {
                  this.handleNormalAttack(event);
               }
            }
         }
      }
   }

   @Subscribe
   private void onUseKey(UseKeyEvent event) {
      if (this.ownShieldReleased) {
         if (this.restoreShieldRequested) {
            this.restoreShieldRequested = false;
            this.ownShieldReleased = false;
            if (KeybindingCache.isPressed(client.options.useKey) && EntityInteractions.holdsShield()) {
               client.options.useKey.setPressed(true);
               if (!event.hasClicks()) {
                  event.addClick();
               }
            }
         } else {
            if (KeybindingCache.isPressed(client.options.useKey)) {
               client.options.useKey.setPressed(false);
               event.setClickCount(0);
            } else {
               this.ownShieldReleased = false;
            }
         }
      }
   }

   private void handleClickAttack(AttackKeyEvent event) {
      if (event.hasClicks() && this.passesItemConditions()) {
         if (!DeferredActionQueue.hasPendingActions() || DeferredActionQueue.contains(this)) {
            if (!EntityInteractions.isUsingOffhand()) {
               PlayerEntity target = this.findShieldTarget();
               if (target != null && client.attackCooldown <= 0 && !AttackCooldownTracker.hasNonFireHurtWindow(target)) {
                  if (InventoryItems.holdsAxe()) {
                     this.addShieldAttack(event, target);
                  } else {
                     int slot = this.findAxeSlot();
                     if (slot != -1 && !DeferredActionQueue.contains(this)) {
                        int ticks = Math.max(0, Math.round(swapBackDelay.sampleGaussian()));
                        boolean restoreAll = swapBack.getValue() && returnTo.isSelected(returnToOption);
                        if (DeferredActionQueue.select(this, slot, ticks, restoreAll, this::onSwapEnded)) {
                           this.addShieldAttack(event, target);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void handleNormalAttack(AttackKeyEvent event) {
      if (this.passesItemConditions()) {
         if (!DeferredActionQueue.hasPendingActions() || DeferredActionQueue.contains(this)) {
            PlayerEntity target = this.findShieldTarget();
            if (target == null) {
               this.resetShieldAttackTiming();
            } else if (!EntityInteractions.isBlocking() && client.attackCooldown <= 0 && !AttackCooldownTracker.hasNonFireHurtWindow(target)) {
               if (InventoryItems.holdsAxe() && !this.attackDelayActive) {
                  if (this.switchTimer.hasElapsedMillis((double)attackDelay.sampleGaussian())) {
                     this.addShieldAttack(event, target);
                  }
               }
            }
         }
      }
   }

   private void prepareAxeSwap() {
      if (mode.isSelected(modeOption2) && !this.isOutsideWorld()) {
         if (MinecraftRenderState.getScreen() == null && this.passesItemConditions()) {
            if (!DeferredActionQueue.hasPendingActions() || DeferredActionQueue.contains(this)) {
               PlayerEntity target = this.findShieldTarget();
               if (target == null) {
                  this.resetShieldAttackTiming();
               } else {
                  if (target != this.timedAttackTarget) {
                     this.timedAttackTarget = target;
                     this.attackTimer.reset();
                     this.switchTimer.reset();
                  }

                  if (!this.unblockTickPending && !EntityInteractions.isBlocking() && !InventoryItems.holdsAxe()) {
                     if (client.attackCooldown <= 0 && !AttackCooldownTracker.hasNonFireHurtWindow(target)) {
                        if (autoSwap.getValue() && !this.switchDelayActive) {
                           if (this.attackTimer.hasElapsedMillis((double)reactionDelay.sampleGaussian())) {
                              int slot = this.findAxeSlot();
                              if (slot != -1 && !DeferredActionQueue.contains(this)) {
                                 this.selectedAxeSlot = slot;
                                 this.shieldTarget = target;
                                 this.switchDelayActive = true;
                                 this.switchTimer.reset();
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void addShieldAttack(AttackKeyEvent event, PlayerEntity target) {
      if (!event.hasClicks()) {
         event.addClick();
      }

      Targets.currentTarget = target;
      if (stun.getValue()) {
         this.previousShieldTarget = target;
      }

      this.attackDelayActive = true;
      this.switchTimer.reset();
   }

   private PlayerEntity findShieldTarget() {
      if (!(client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof PlayerEntity target)) {
         return null;
      } else if (!EntityPredicates.isBlocking(target) || EntityPredicates.isOutsideBlockingArc(target)) {
         return null;
      } else {
         return TargetSelection.isValidTarget(target) && TargetSelection.resolveTarget(target) == target ? target : null;
      }
   }

   private boolean passesItemConditions() {
      return this.ownShieldReleased || DeferredActionQueue.contains(this) || itemWhitelist.acceptsHeldItem() && hotbarWhitelist.permitsCurrentSlot();
   }

   private int findAxeSlot() {
      return InventoryItems.findStackInHotbar(InventoryItems::isAxe);
   }

   private void releaseOwnShield() {
      if (mode.isSelected(modeOption2) && unblockOwnShield.getValue() && !this.ownShieldReleased) {
         if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null && this.passesItemConditions()) {
            if (!DeferredActionQueue.hasPendingActions() || DeferredActionQueue.contains(this)) {
               PlayerEntity target = this.findShieldTarget();
               if (target != null && EntityInteractions.isBlocking() && !AttackCooldownTracker.hasNonFireHurtWindow(target)) {
                  client.options.useKey.setPressed(false);
                  EntityInteractions.stopUsingItem();
                  this.ownShieldReleased = true;
                  this.unblockTickPending = true;
               }
            }
         }
      }
   }

   private void onSwapEnded() {
      if (swapBack.getValue() && !returnTo.isSelected(returnToOption)) {
         int slot = returnTo.isSelected(returnToOption2)
            ? returnSlots.chooseSelectedSlot()
            : InventoryItems.findStackInHotbar(stack -> returnItems.isEntrySelected(stack.getItem()));
         if (slot != -1) {
            InventoryItems.selectHotbarSlot(slot);
         }
      }

      if (mode.isSelected(modeOption2) && this.ownShieldReleased) {
         if (swapBack.getValue()) {
            this.restoreShieldRequested = true;
         } else {
            this.ownShieldReleased = false;
         }
      }
   }

   private void resetShieldAttackTiming() {
      initializePlayerEntityClass();
      this.timedAttackTarget = null;
      this.attackDelayActive = false;
      this.switchDelayActive = false;
      initializeActionTimerClass();
      CooldownTimer firstTimer = this.attackTimer;
      initializeActionTimerClass();
      firstTimer.reset();
      initializeActionTimerClass();
      CooldownTimer secondTimer = this.switchTimer;
      initializeActionTimerClass();
      secondTimer.reset();
   }

   private void resetShieldBreakState() {
      this.selectedAxeSlot = -1;
      initializePlayerEntityClass();
      this.shieldTarget = null;
      initializePlayerEntityClass();
      this.previousShieldTarget = null;
      this.ownShieldReleased = false;
      this.restoreShieldRequested = false;
      this.unblockTickPending = false;
      Targets.shieldBreakActive = false;
      this.resetShieldAttackTiming();
   }

   private static void initializePlayerEntityClass() {
      try {
         Class.forName(PlayerEntity.class.getName(), true, PlayerEntity.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   private static void initializeActionTimerClass() {
      try {
         Class.forName(CooldownTimer.class.getName(), true, CooldownTimer.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   public static void appendBootstrapSettings(ShieldBreaker Module) {
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, reactionDelay);
      CatalogSettings.append(Module, attackDelay);
      CatalogSettings.append(Module, autoSwap);
      CatalogSettings.append(Module, swapBack);
      CatalogSettings.append(Module, swapBackDelay);
      CatalogSettings.append(Module, returnTo);
      CatalogSettings.append(Module, returnSlots);
      CatalogSettings.append(Module, returnItems);
      CatalogSettings.append(Module, unblockOwnShield);
      CatalogSettings.append(Module, stun);
      CatalogSettings.append(Module, itemWhitelist);
      CatalogSettings.append(Module, hotbarWhitelist);
   }

   public static CharSequence bootstrapReturnToOption3() {
      return returnToOption3;
   }

   public static CharSequence bootstrapReturnToOption2() {
      return returnToOption2;
   }

   public static CharSequence bootstrapReturnToOption() {
      return returnToOption;
   }

   public static CharSequence bootstrapModeOption2() {
      return modeOption2;
   }

   public static CharSequence bootstrapModeOption() {
      return modeOption;
   }

   public static void assignBootstrapSettings(
      ShieldBreaker Module,
      BooleanSetting preparedUnblockOwnShield,
      HotbarSlotsSetting preparedHotbarWhitelist,
      HotbarSlotsSetting preparedReturnSlots,
      BooleanSetting preparedSwapBack,
      ChoiceSetting preparedReturnTo,
      ChoiceSetting preparedMode,
      FloatRangeSetting preparedAttackDelay,
      BooleanSetting preparedAutoSwap,
      FloatRangeSetting preparedReactionDelay,
      ItemListSetting preparedReturnItems,
      BooleanSetting preparedStun,
      FloatRangeSetting preparedSwapBackDelay,
      ItemListSetting preparedItemWhitelist
   ) {
      unblockOwnShield = preparedUnblockOwnShield;
      hotbarWhitelist = preparedHotbarWhitelist;
      returnSlots = preparedReturnSlots;
      swapBack = preparedSwapBack;
      returnTo = preparedReturnTo;
      mode = preparedMode;
      attackDelay = preparedAttackDelay;
      autoSwap = preparedAutoSwap;
      reactionDelay = preparedReactionDelay;
      returnItems = preparedReturnItems;
      stun = preparedStun;
      swapBackDelay = preparedSwapBackDelay;
      itemWhitelist = preparedItemWhitelist;
   }
}
