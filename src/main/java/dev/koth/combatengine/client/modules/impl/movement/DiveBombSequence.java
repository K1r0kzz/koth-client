package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.Event;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.DoubleSupplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

public final class DiveBombSequence {
   private final MinecraftClient client;
   private final int originalSlot;
   private final int windChargeSlot;
   private final boolean movedWindChargeToOffhand;
   private final Runnable swapHands;
   private final Runnable useItem;
   private final DoubleSupplier effectivePitch;
   private final Deque<DiveBombAction> preparation;
   private final Deque<DiveBombAction> restoration;
   private DiveBombPhase phase;
   private DiveBombAction pendingAction;
   private int waitingTicks;

   public DiveBombSequence(
      MinecraftClient client,
      int originalSlot,
      int windChargeSlot,
      int pearlSlot,
      boolean moveWindChargeToOffhand,
      Runnable swapHands,
      Runnable useItem,
      DoubleSupplier effectivePitch
   ) {
      this.client = client;
      int controlState = DiveBomb.readSharedControlState();
      this.preparation = new ArrayDeque<>();
      this.restoration = new ArrayDeque<>();
      this.phase = DiveBombPhase.PREP;
      this.pendingAction = null;
      this.waitingTicks = 0;
      this.originalSlot = originalSlot;
      this.windChargeSlot = windChargeSlot;
      this.movedWindChargeToOffhand = moveWindChargeToOffhand;
      this.swapHands = swapHands;
      this.useItem = useItem;
      this.effectivePitch = effectivePitch;
      if (controlState == 0) {
         if (moveWindChargeToOffhand) {
            this.preparation.add(this.selectSlot(windChargeSlot));
            this.preparation.add(this.swapOffhand(true));
         }

         if (!client.player.getMainHandStack().isOf(Items.ENDER_PEARL)) {
            this.preparation.add(this.selectSlot(pearlSlot));
         }
      }

      if (Event.getEventCounter() != 0) {
         DiveBomb.writeSharedControlState(controlState + 1);
      }
   }

   public boolean tick() {
      return switch (this.phase) {
         case PREP -> this.processQueue(this.preparation, DiveBombPhase.AIM);
         case AIM -> this.waitForAim();
         case THROW -> this.throwItems();
         case RESTORE -> this.processQueue(this.restoration, null);
      };
   }

   private DiveBombAction selectSlot(int slot) {
      return new DiveBombAction(() -> {
         if (slot >= 0 && slot <= 8 && this.client.player.getInventory().getSelectedSlot() != slot) {
            this.client.player.getInventory().setSelectedSlot(slot);
         }
      }, () -> this.client.player.getInventory().getSelectedSlot() == slot);
   }

   private DiveBombAction swapOffhand(boolean expectWindCharge) {
      return new DiveBombAction(this.swapHands, () -> this.client.player.getOffHandStack().isOf(Items.WIND_CHARGE) == expectWindCharge);
   }

   private boolean hasThrowItemsInHands() {
      return this.client.player.getMainHandStack().isOf(Items.ENDER_PEARL) && this.client.player.getOffHandStack().isOf(Items.WIND_CHARGE);
   }

   private boolean hasItemCooldown() {
      return this.client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.ENDER_PEARL))
         || this.client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.WIND_CHARGE));
   }

   private boolean waitForAim() {
      if (this.hasThrowItemsInHands() && !this.hasItemCooldown()) {
         if (this.effectivePitch.getAsDouble() >= -89.5) {
            return false;
         } else {
            this.phase = DiveBombPhase.THROW;
            return this.throwItems();
         }
      } else {
         return this.abort();
      }
   }

   private boolean throwItems() {
      if (this.hasThrowItemsInHands() && !this.hasItemCooldown()) {
         this.useItem.run();
         this.useItem.run();
         if (this.client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.ENDER_PEARL))
            && !this.client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.WIND_CHARGE))
            && this.client.player.getOffHandStack().isOf(Items.WIND_CHARGE)) {
            this.client.interactionManager.interactItem(this.client.player, Hand.OFF_HAND);
         }
      }

      return this.beginRestoration();
   }

   private boolean beginRestoration() {
      this.restoration.clear();
      if (this.movedWindChargeToOffhand && this.client.player.getOffHandStack().isOf(Items.WIND_CHARGE)) {
         this.restoration.add(this.selectSlot(this.windChargeSlot));
         this.restoration.add(this.swapOffhand(false));
      }

      if (this.client.player.getInventory().getSelectedSlot() != this.originalSlot || !this.restoration.isEmpty()) {
         this.restoration.add(this.selectSlot(this.originalSlot));
      }

      if (this.restoration.isEmpty()) {
         return true;
      } else {
         this.phase = DiveBombPhase.RESTORE;
         this.pendingAction = null;
         return false;
      }
   }

   private boolean processQueue(Deque<DiveBombAction> queue, DiveBombPhase nextPhase) {
      if (this.pendingAction == null) {
         if (queue.isEmpty()) {
            if (nextPhase == null) {
               return true;
            }

            this.phase = nextPhase;
            return this.tick();
         }

         this.pendingAction = queue.poll();
         this.pendingAction.action().run();
         this.waitingTicks = 0;
      }

      if (this.pendingAction.ready().getAsBoolean()) {
         this.pendingAction = null;
         return false;
      } else {
         return ++this.waitingTicks > 10 ? this.abort() : false;
      }
   }

   private boolean abort() {
      return this.phase == DiveBombPhase.RESTORE || this.beginRestoration();
   }
}
