package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.AttackKeyEvent;
import dev.koth.combatengine.client.event.input.HotbarKeyEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Items;
import net.minecraft.util.hit.EntityHitResult;

public class TotemHit extends Module {
   public static BooleanSetting silentSwap;
   public static FloatRangeSetting delay;
   boolean hotbarActionActive;
   private int knockbackSwordSlot;
   private boolean swordSwapPending;
   private long lastSwordSwapTick;
   private static final String TIMING_SECTION = "Timing";

   public TotemHit() {
      this(new ModuleInfo(CatalogText.literal("Totem Hit"), CatalogText.literal("Swaps to knockback sword when attacking with totem"), ModuleCategory.COMBAT));
   }

   public TotemHit(ModuleInfo info) {
      super(info);
   }

   @Override
   public void postInitialize() {
      this.hotbarActionActive = false;
      this.knockbackSwordSlot = -1;
      this.swordSwapPending = false;
      this.lastSwordSwapTick = -1L;
      delay.setVisibilityPredicate(ignored -> !silentSwap.getValue());
      delay.tooltip("Timing");
   }

   private int findKnockbackSword() {
      return InventoryItems.findItemWithEnchantmentInHotbar(stack -> InventoryItems.isLegacySword(stack.getItem()), Enchantments.KNOCKBACK, false);
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.hotbarActionActive = false;
      this.knockbackSwordSlot = -1;
      this.swordSwapPending = false;
      this.lastSwordSwapTick = -1L;
      DeferredActionQueue.finish(this, true);
   }

   @Subscribe
   private void onHotbarKey(HotbarKeyEvent event) {
      if (this.knockbackSwordSlot != -1 && event.slot == this.knockbackSwordSlot) {
         if (client.player != null && client.player.age - this.lastSwordSwapTick <= 2L) {
            this.knockbackSwordSlot = -1;
            int delayTicks = silentSwap.getValue() ? 0 : (int)delay.sampleGaussian();
            boolean restoreAll = !silentSwap.getValue();
            if (!DeferredActionQueue.select(this, event.slot, delayTicks, restoreAll, () -> this.hotbarActionActive = false)) {
               this.resetSwordSwap();
            } else {
               event.addClick();
            }
         } else {
            this.resetSwordSwap();
         }
      }
   }

   @Subscribe(
      priority = EventPriority.LOW
   )
   private void onAttackKey(AttackKeyEvent event) {
      if (!this.isOutsideWorld() && !client.isPaused()) {
         if (this.swordSwapPending) {
            boolean recent = client.player.age - this.lastSwordSwapTick <= 2L;
            this.resetSwordSwap();
            if (recent && InventoryItems.isLegacySword(client.player.getMainHandStack().getItem())) {
               if (!event.hasClicks()) {
                  event.addClick();
               }

               this.hotbarActionActive = true;
            }
         } else if (event.hasClicks() && client.player.getMainHandStack().getItem() == Items.TOTEM_OF_UNDYING) {
            if (client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity target) {
               if (TargetSelection.isValidTarget(target)) {
                  int slot = this.findKnockbackSword();
                  if (slot != -1 && !DeferredActionQueue.contains(this)) {
                     event.setClickCount(0);
                     this.knockbackSwordSlot = slot;
                     this.swordSwapPending = true;
                     this.lastSwordSwapTick = client.player.age;
                  }
               }
            }
         }
      }
   }

   private void resetSwordSwap() {
      this.knockbackSwordSlot = -1;
      this.swordSwapPending = false;
      this.lastSwordSwapTick = -1L;
   }

   public static void appendBootstrapSettings(TotemHit Module) {
      CatalogSettings.append(Module, silentSwap);
      CatalogSettings.append(Module, delay);
   }

   public static void assignBootstrapSettings(TotemHit Module, FloatRangeSetting preparedDelay, BooleanSetting preparedSilentSwap) {
      delay = preparedDelay;
      silentSwap = preparedSilentSwap;
   }
}
