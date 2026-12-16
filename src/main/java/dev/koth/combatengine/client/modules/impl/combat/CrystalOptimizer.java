package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.interaction.AttackAttemptEvent;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import net.minecraft.entity.Entity.RemovalReason;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;

public class CrystalOptimizer extends Module {
   private EndCrystalEntity trackedCrystal;

   public CrystalOptimizer() {
      super(new ModuleInfo(CatalogText.literal("Crystal Optimizer"), CatalogText.literal("Optimizes crystal speeds"), ModuleCategory.COMBAT));
   }

   @Subscribe
   public void onAttackAttempt(AttackAttemptEvent event) {
      if (!this.isOutsideWorld() && client.crosshairTarget != null && client.crosshairTarget.getType() == Type.ENTITY) {
         if (client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof EndCrystalEntity crystal) {
            StatusEffectInstance var8 = client.player.getStatusEffect(StatusEffects.WEAKNESS);
            StatusEffectInstance strength = client.player.getStatusEffect(StatusEffects.STRENGTH);
            boolean canBreakCrystal = var8 == null
               || strength != null && strength.getAmplifier() > var8.getAmplifier()
               || InventoryItems.holdsPickaxe()
               || InventoryItems.holdsSword();
            if (canBreakCrystal) {
               this.trackedCrystal = crystal;
            }
         }
      }
   }

   @Subscribe
   private void onInputHandled(HandleInputEvent.Post event) {
      if (this.trackedCrystal != null) {
         if (!this.trackedCrystal.isRemoved()) {
            this.trackedCrystal.setRemoved(RemovalReason.KILLED);
            this.trackedCrystal.onRemoved();
         }

         this.trackedCrystal = null;
      }
   }

   @Override
   public void onDisable() {
      this.trackedCrystal = null;
      super.onDisable();
   }
}
