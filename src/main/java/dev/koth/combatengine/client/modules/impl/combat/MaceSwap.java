package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.AttackKeyEvent;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.input.HotbarKeyEvent;
import dev.koth.combatengine.client.event.interaction.EntityAttackEvent;
import dev.koth.combatengine.client.event.interaction.ItemUsageTickEvent;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.keyboard.KeybindingCache;
import dev.koth.combatengine.client.mixin.accessor.KeyBindingAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.internals.Targets;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.settings.ItemListSetting;
import dev.koth.combatengine.client.settings.NamedRangeGroupSetting;
import dev.koth.combatengine.client.settings.range.NamedRange;
import dev.koth.combatengine.client.utils.interaction.EntityInteractions;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.items.ItemGroups;
import dev.koth.combatengine.client.utils.targeting.AttackEvaluation;
import dev.koth.combatengine.client.utils.targeting.EntityPredicates;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import net.minecraft.client.util.InputUtil.Key;
import net.minecraft.client.util.InputUtil.Type;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.MaceItem;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.hit.EntityHitResult;

public class MaceSwap extends Module {
   private static final CharSequence RETURN_SLOT = CatalogText.literal("Slot");
   private static final CharSequence RETURN_ITEM = CatalogText.literal("Item");
   private static final CharSequence RETURN_ORIGINAL = CatalogText.literal("Original");
   public static FloatRangeSetting delay;
   public static ItemListSetting itemWhitelist;
   public static HotbarSlotsSetting hotbarWhitelist;
   private static final float SMASH_THRESHOLD = 1.5F;
   private static final float BREACH_UPPER_BOUND = 7.0F;
   private static final float MAXIMUM_FALL_DISTANCE = 20.0F;
   private static final NamedRange breachRange = new NamedRange(CatalogText.literal("Breach"), 1.5F, 7.0F);
   private static final NamedRange windBurstRange = new NamedRange(CatalogText.literal("Wind Burst"), 1.5F, 20.0F);
   private static final NamedRange densityRange = new NamedRange(CatalogText.literal("Density"), 1.5F, 20.0F);
   private static final NamedRange fallbackRange = new NamedRange(CatalogText.literal("Fallback")).disabled();
   public static NamedRangeGroupSetting maceSwapRanges = new NamedRangeGroupSetting(
         CatalogText.literal("Priority Order"), breachRange, windBurstRange, densityRange, fallbackRange
      )
      .bounds(CatalogText.literal("Fall Distance"), 0.0F, 20.0F, 0.1F, CatalogText.literal(" Blocks"))
      .band(CatalogText.literal("Any"), 0.0F, 20.0F)
      .band(CatalogText.literal("Smash"), 1.5F, 20.0F)
      .band(CatalogText.literal("Ground"), 0.0F, 1.5F);
   public static BooleanSetting stunSlam;
   public static FloatRangeSetting stunSwitchDelay;
   public static BooleanSetting spearDTap;
   public static FloatSetting minimumDamage;
   public static ChoiceSetting returnTo;
   public static HotbarSlotsSetting returnSlots;
   public static ItemListSetting returnItems;
   private static boolean restoreUseKey = false;
   private static int scheduledMaceSlot = -1;
   private static int scheduledTargetId = -1;
   private static long scheduledSwapTick = -1L;
   private int pendingMaceSlot;
   private int pendingTargetId;
   private boolean requireSameTarget;
   private boolean attackPending;
   private long lastSwapTick;
   private static String delaySection;
   private static String itemConditionsSection;
   private static String hotbarConditionsSection;
   private static String prioritySection;
   private static String stunSection;
   private static String stunDelaySection;
   private static String spearSection;
   private static String damageSection;
   private static String returnChoiceSection;
   private static String returnSelectionSection;

   public MaceSwap() {
      this(new ModuleInfo(CatalogText.literal("Mace Swap"), CatalogText.literal("Swaps to mace for attacks"), ModuleCategory.COMBAT));
   }

   public MaceSwap(ModuleInfo info) {
      super(info);
   }

   @Override
   public void postInitialize() {
      this.resetPendingAttack();
      stunSwitchDelay.setVisibilityPredicate(ignored -> stunSlam.getValue());
      stunSwitchDelay.description(CatalogText.literal("Total ticks from the shield disable to attack with the mace"));
      minimumDamage.setVisibilityPredicate(ignored -> spearDTap.getValue());
      returnSlots.setVisibilityPredicate(ignored -> returnTo.isSelected(RETURN_SLOT));
      returnItems.setVisibilityPredicate(ignored -> returnTo.isSelected(RETURN_ITEM));
      if (delaySection == null) {
         delaySection = "Timing";
      }

      delay.tooltip(delaySection);
      if (itemConditionsSection == null) {
         itemConditionsSection = "Conditions";
      }

      itemWhitelist.tooltip(itemConditionsSection);
      if (hotbarConditionsSection == null) {
         hotbarConditionsSection = "Conditions";
      }

      hotbarWhitelist.tooltip(hotbarConditionsSection);
      if (prioritySection == null) {
         prioritySection = "Mace Priority";
      }

      maceSwapRanges.tooltip(prioritySection);
      maceSwapRanges.description(
         CatalogText.literal("Top to bottom, the first entry with a usable mace inside its fall distance wins. Disabled entries block maces carrying them")
      );
      if (stunSection == null) {
         stunSection = "Stun Slam";
      }

      stunSlam.tooltip(stunSection);
      if (stunDelaySection == null) {
         stunDelaySection = "Stun Slam";
      }

      stunSwitchDelay.tooltip(stunDelaySection);
      if (spearSection == null) {
         spearSection = "Spear D-tap";
      }

      spearDTap.tooltip(spearSection);
      if (damageSection == null) {
         damageSection = "Spear D-tap";
      }

      minimumDamage.tooltip(damageSection);
      if (returnChoiceSection == null) {
         returnChoiceSection = "Return";
      }

      returnTo.tooltip(returnChoiceSection);
      if (returnSelectionSection == null) {
         returnSelectionSection = "Return";
      }

      returnSlots.tooltip(returnSelectionSection);
      returnItems.tooltip(returnSelectionSection);
   }

   @Override
   public void onEnable() {
      DeferredActionQueue.finish(this, true);
      resetSharedState();
      this.resetPendingAttack();
      initializeLivingEntityClass();
      Targets.currentTarget = null;
      super.onEnable();
   }

   @Override
   public void onDisable() {
      DeferredActionQueue.finish(this, true);
      resetSharedState();
      this.resetPendingAttack();
      initializeLivingEntityClass();
      Targets.currentTarget = null;
      super.onDisable();
   }

   private static void initializeLivingEntityClass() {
      try {
         Class.forName(LivingEntity.class.getName(), true, LivingEntity.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   @Subscribe
   private void onHotbarKey(HotbarKeyEvent event) {
      if (this.pendingMaceSlot != -1 && event.slot == this.pendingMaceSlot) {
         if (client.player != null && client.player.age - this.lastSwapTick <= 2L) {
            this.pendingMaceSlot = -1;
            if (client.player.getInventory().getSelectedSlot() != event.slot) {
               int ticks = Math.max(0, (int)delay.sampleGaussian());
               if (!DeferredActionQueue.select(this, event.slot, ticks, returnTo.isSelected(RETURN_ORIGINAL), this::onSwapEnded)) {
                  this.resetPendingAttack();
                  return;
               }
            }

            event.addClick();
         } else {
            this.resetPendingAttack();
         }
      }
   }

   @Subscribe(
      priority = EventPriority.LOW
   )
   private void onAttackKey(AttackKeyEvent event) {
      if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null) {
         if (this.attackPending) {
            boolean recent = client.player.age - this.lastSwapTick <= 2L;
            int targetId = this.pendingTargetId;
            boolean checkTarget = this.requireSameTarget;
            this.resetPendingAttack();
            boolean holdingMace = InventoryItems.mainHandStack().getItem() == Items.MACE;
            boolean validTarget = !checkTarget || this.isCrosshairTargetValid(targetId);
            if (recent && holdingMace && validTarget && !event.hasClicks()) {
               event.addClick();
            }
         } else if (event.hasClicks()) {
            if (client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity target) {
               int slot = this.findEligibleMace(target);
               if (slot != -1) {
                  this.suspendItemUse();
                  DeferredActionQueue.select(this, slot, Math.max(0, (int)delay.sampleGaussian()), returnTo.isSelected(RETURN_ORIGINAL), this::onSwapEnded);
               }
            }
         }
      }
   }

   @Subscribe
   private void beforeInput(HandleInputEvent.Pre event) {
      if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null) {
         if (client.options.attackKey != null && ((KeyBindingAccessor)client.options.attackKey).getTimesPressed() > 0) {
            if (client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity target) {
               this.requestMaceSwap(target);
            }
         }
      }
   }

   public boolean requestMaceSwap(LivingEntity target) {
      int slot = this.findEligibleMace(target);
      if (slot == -1) {
         return false;
      } else {
         this.suspendItemUse();
         this.pendingMaceSlot = slot;
         this.pendingTargetId = target.getId();
         this.requireSameTarget = true;
         this.attackPending = true;
         this.lastSwapTick = client.player.age;
         return true;
      }
   }

   private int findEligibleMace(LivingEntity target) {
      if (this.isOutsideWorld() || this.attackPending || this.pendingMaceSlot != -1) {
         return -1;
      } else if (EntityInteractions.isUsingOffhand() || !itemWhitelist.acceptsHeldItem() || !hotbarWhitelist.permitsCurrentSlot()) {
         return -1;
      } else if (DeferredActionQueue.hasPendingActions() && !DeferredActionQueue.contains(this)) {
         return -1;
      } else if (!TargetSelection.isValidTarget(target)) {
         return -1;
      } else if (target instanceof PlayerEntity player && EntityPredicates.isBlocking(player) && !EntityPredicates.isOutsideBlockingArc(player)) {
         return -1;
      } else {
         int slot = this.findPriorityMace();
         return slot != -1 && !DeferredActionQueue.contains(this) && client.player.getInventory().getSelectedSlot() != slot ? slot : -1;
      }
   }

   @Subscribe(
      priority = EventPriority.HIGH
   )
   private void processStunSwap(HandleInputEvent.Pre event) {
      if (!this.isOutsideWorld()) {
         if (MinecraftRenderState.getScreen() == null && stunSlam.getValue()) {
            Targets.currentTarget = null;
            if (scheduledMaceSlot != -1 && client.player.age >= scheduledSwapTick) {
               if (DeferredActionQueue.hasPendingActions() && !DeferredActionQueue.contains(this) && !DeferredActionQueue.contains(ShieldBreaker.class)) {
                  clearScheduledSwap();
               } else {
                  int slot = scheduledMaceSlot;
                  int targetId = scheduledTargetId;
                  clearScheduledSwap();
                  this.prepareStunAttack(slot, targetId);
               }
            }
         } else {
            Targets.currentTarget = null;
            clearScheduledSwap();
         }
      }
   }

   @Subscribe(
      priority = EventPriority.HIGH
   )
   private void afterShieldAttack(EntityAttackEvent.Post event) {
      if (!this.isOutsideWorld() && stunSlam.getValue() && event.getPlayer() == client.player) {
         if (event.getTarget() instanceof LivingEntity target) {
            LivingEntity var6 = Targets.currentTarget;
            Targets.currentTarget = null;
            if (var6 != null && var6.getId() == target.getId()) {
               if (InventoryItems.holdsAxe() && TargetSelection.isValidTarget(target)) {
                  int slot = this.findPriorityMace();
                  if (slot != -1) {
                     int ticks = Math.max(1, Math.round(stunSwitchDelay.sampleGaussian()));
                     scheduledMaceSlot = slot;
                     scheduledTargetId = target.getId();
                     scheduledSwapTick = client.player.age + ticks;
                     Targets.shieldBreakActive = true;
                  }
               }
            }
         }
      }
   }

   private void prepareStunAttack(int slot, int targetId) {
      this.suspendItemUse();
      this.pendingMaceSlot = client.player.getInventory().getSelectedSlot() == slot ? -1 : slot;
      this.pendingTargetId = targetId;
      this.requireSameTarget = false;
      this.attackPending = true;
      this.lastSwapTick = client.player.age;
      Targets.shieldBreakActive = true;
   }

   private int findPriorityMace() {
      float fallDistance = (float)client.player.fallDistance;

      for (NamedRange range : maceSwapRanges.getRanges()) {
         if (range.isEnabled() && maceSwapRanges.contains(range, fallDistance)) {
            int slot = findBestMace(enchantmentFor(range));
            if (slot != -1) {
               return slot;
            }
         }
      }

      return -1;
   }

   private static int findBestMace(RegistryKey<Enchantment> enchantment) {
      int bestSlot = -1;
      int bestLevel = 0;

      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = client.player.getInventory().getStack(slot);
         if (stack.getItem() instanceof MaceItem && !hasDisabledEnchantment(stack)) {
            int level = enchantment == null ? (hasNoConfiguredEnchantment(stack) ? 1 : 0) : InventoryItems.getEnchantmentLevel(stack, enchantment);
            if (level > bestLevel) {
               bestSlot = slot;
               bestLevel = level;
            }
         }
      }

      return bestSlot;
   }

   private static boolean hasDisabledEnchantment(ItemStack stack) {
      for (NamedRange range : maceSwapRanges.getRanges()) {
         RegistryKey<Enchantment> enchantment = enchantmentFor(range);
         if (enchantment != null && !range.isEnabled() && InventoryItems.getEnchantmentLevel(stack, enchantment) > 0) {
            return true;
         }
      }

      return false;
   }

   private static boolean hasNoConfiguredEnchantment(ItemStack stack) {
      for (NamedRange range : maceSwapRanges.getRanges()) {
         RegistryKey<Enchantment> enchantment = enchantmentFor(range);
         if (enchantment != null && InventoryItems.getEnchantmentLevel(stack, enchantment) > 0) {
            return false;
         }
      }

      return true;
   }

   private static RegistryKey<Enchantment> enchantmentFor(NamedRange range) {
      if (range == densityRange) {
         return Enchantments.DENSITY;
      } else if (range == breachRange) {
         return Enchantments.BREACH;
      } else {
         return range == windBurstRange ? Enchantments.WIND_BURST : null;
      }
   }

   public int getStunDelayTicks(LivingEntity target) {
      if (this.isEnabled() && stunSlam.getValue() && target instanceof PlayerEntity player) {
         return EntityPredicates.isBlocking(player) && !EntityPredicates.isOutsideBlockingArc(player) ? Math.max(1, Math.round(stunSwitchDelay.getUpper())) : 0;
      } else {
         return 0;
      }
   }

   public static boolean allowsAxes() {
      if (itemWhitelist.getSelectedCount() == 0) {
         return true;
      } else {
         for (Item item : Registries.ITEM) {
            if (ItemGroups.axes().matches(item) && itemWhitelist.isEntrySelected(item)) {
               return true;
            }
         }

         return false;
      }
   }

   public static boolean hasPendingSwap() {
      return DeferredActionQueue.contains(MaceSwap.class);
   }

   @Subscribe
   private void onItemUsageTick(ItemUsageTickEvent event) {
      if (!this.isOutsideWorld()) {
         boolean selected = false;

         for (AttackEvaluation evaluation : event.getAttackEvaluations()) {
            if (evaluation.isAvailable()) {
               float damage = evaluation.damage() ? evaluation.damageAmount() : 0.0F;
               if (!selected && spearDTap.getValue() && !(damage < minimumDamage.getValue()) && evaluation.target() instanceof LivingEntity target) {
                  selected = this.requestMaceSwap(target);
               }
            }
         }
      }
   }

   @Subscribe
   private void onPacketReceived(PacketReceiveEvent event) {
      if (!this.isOutsideWorld()) {
         Packet<?> packet = event.getPacket();
         if (packet instanceof PlayerRespawnS2CPacket || packet instanceof PlayerPositionLookS2CPacket) {
            resetSharedState();
            this.resetPendingAttack();
            Targets.currentTarget = null;
         }
      }
   }

   private static void resetSharedState() {
      restoreUseKey = false;
      clearScheduledSwap();
   }

   private static void clearScheduledSwap() {
      scheduledMaceSlot = -1;
      scheduledTargetId = -1;
      scheduledSwapTick = -1L;
   }

   private void resetPendingAttack() {
      this.pendingMaceSlot = -1;
      this.pendingTargetId = -1;
      this.requireSameTarget = true;
      this.attackPending = false;
      this.lastSwapTick = -1L;
   }

   private boolean isCrosshairTargetValid(int targetId) {
      return targetId >= 0 && client.crosshairTarget instanceof EntityHitResult hit
         ? hit.getEntity().getId() == targetId
            && hit.getEntity() instanceof LivingEntity target
            && target.isAlive()
            && !target.isRemoved()
            && TargetSelection.isValidTarget(target)
         : false;
   }

   private void suspendItemUse() {
      if (client.player != null && (client.player.isUsingItem() || client.options.useKey.isPressed())) {
         client.options.useKey.setPressed(false);
         EntityInteractions.stopUsingItem();
      }

      if (!restoreUseKey && KeybindingCache.isPressed(client.options.useKey)) {
         restoreUseKey = true;
      }
   }

   private void onSwapEnded() {
      if (!returnTo.isSelected(RETURN_ORIGINAL)) {
         int slot = returnTo.isSelected(RETURN_SLOT)
            ? returnSlots.chooseSelectedSlot()
            : InventoryItems.findStackInHotbar(stack -> returnItems.isEntrySelected(stack.getItem()));
         if (slot != -1) {
            InventoryItems.selectHotbarSlot(slot);
         }
      }

      this.restoreItemUse();
   }

   private void restoreItemUse() {
      if (restoreUseKey) {
         restoreUseKey = false;
         if (client.options.useKey != null) {
            Key key = ((KeyBindingAccessor)client.options.useKey).getBoundKey();
            if (key != null) {
               InputKey input = key.getCategory() == Type.MOUSE ? InputKey.fromMouseCode(key.getCode()) : InputKey.fromCode(key.getCode());
               if (input.isPressed()) {
                  client.options.useKey.setPressed(true);
               }
            }
         }
      }
   }

   public static void appendBootstrapSettings(MaceSwap Module) {
      CatalogSettings.append(Module, delay);
      CatalogSettings.append(Module, itemWhitelist);
      CatalogSettings.append(Module, hotbarWhitelist);
      CatalogSettings.append(Module, maceSwapRanges);
      CatalogSettings.append(Module, stunSlam);
      CatalogSettings.append(Module, stunSwitchDelay);
      CatalogSettings.append(Module, spearDTap);
      CatalogSettings.append(Module, minimumDamage);
      CatalogSettings.append(Module, returnTo);
      CatalogSettings.append(Module, returnSlots);
      CatalogSettings.append(Module, returnItems);
   }

   public static void assignBootstrapSettings(
      MaceSwap Module,
      BooleanSetting preparedSpearDTap,
      HotbarSlotsSetting preparedHotbarWhitelist,
      FloatRangeSetting preparedStunSwitchDelay,
      ItemListSetting preparedReturnItems,
      FloatSetting preparedMinimumDamage,
      ChoiceSetting preparedReturnTo,
      HotbarSlotsSetting preparedReturnSlots,
      ItemListSetting preparedItemWhitelist,
      BooleanSetting preparedStunSlam,
      FloatRangeSetting preparedDelay
   ) {
      spearDTap = preparedSpearDTap;
      hotbarWhitelist = preparedHotbarWhitelist;
      stunSwitchDelay = preparedStunSwitchDelay;
      returnItems = preparedReturnItems;
      minimumDamage = preparedMinimumDamage;
      returnTo = preparedReturnTo;
      returnSlots = preparedReturnSlots;
      itemWhitelist = preparedItemWhitelist;
      stunSlam = preparedStunSlam;
      delay = preparedDelay;
   }
}
