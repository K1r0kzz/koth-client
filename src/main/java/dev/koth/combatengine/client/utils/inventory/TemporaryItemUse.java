package dev.koth.combatengine.client.utils.inventory;

import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.input.HotbarKeyEvent;
import dev.koth.combatengine.client.event.input.SwapHandsKeyEvent;
import dev.koth.combatengine.client.event.interaction.AttackAttemptEvent;
import dev.koth.combatengine.client.event.interaction.HandInteractEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.network.PacketSendEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.util.Hand;

public final class TemporaryItemUse {
   private static final int SWAP_DELAY_TICKS = 2;
   private static final int TIMEOUT_TICKS = 20;
   private final Module owner;
   private final Predicate<Item> itemPredicate;
   private final Consumer<Item> transferCallback;
   private TemporaryItemUseState state = TemporaryItemUseState.IDLE;
   private long nextActionTick = -1L;
   private int targetSlot = -1;
   private int previousSlot = -1;
   private Item requestedItem;
   private boolean swapKeyActive;

   public TemporaryItemUse(Module owner, Predicate<Item> itemPredicate, Consumer<Item> transferCallback) {
      this.owner = owner;
      this.itemPredicate = itemPredicate;
      this.transferCallback = transferCallback;
   }

   public boolean isBusy() {
      return this.state != TemporaryItemUseState.IDLE;
   }

   public boolean isSwapKeyActive() {
      return this.swapKeyActive;
   }

   public void beginSwap(int slot, Item item) {
      this.requestedItem = item;
      this.targetSlot = slot;
      this.previousSlot = this.selectedSlot();
      this.enterState(slot == this.previousSlot ? TemporaryItemUseState.SWAP : TemporaryItemUseState.SELECT, 0);
   }

   public void cancelAndRestore() {
      if (this.isBusy() && MinecraftAccess.CLIENT.player != null && this.targetSlot != this.previousSlot && this.selectedSlot() == this.targetSlot) {
         if (this.ownsTopSelection()) {
            DeferredActionQueue.select(this.owner, this.previousSlot, -1, false);
         } else if (!DeferredActionQueue.contains(this.owner)) {
            InventoryItems.selectHotbarSlot(this.previousSlot);
         }
      }

      this.resetState();
   }

   public void reset() {
      this.resetState();
   }

   @Subscribe
   private void onClientTick(ClientTickEvent event) {
      if (this.isBusy() && MinecraftAccess.CLIENT.player != null) {
         boolean timedOut = MinecraftAccess.CLIENT.player.age - this.nextActionTick > 20L;
         boolean changedSlot = this.state != TemporaryItemUseState.SELECT && this.selectedSlot() != this.targetSlot;
         if (timedOut || changedSlot) {
            this.cancelAndRestore();
         }
      }
   }

   @Subscribe
   private void onHotbarKey(HotbarKeyEvent event) {
      if (this.canHandleInput()) {
         if (this.state == TemporaryItemUseState.SELECT && event.slot == this.targetSlot) {
            this.selectTarget(event);
         } else if (this.state == TemporaryItemUseState.RESELECT && event.slot == this.previousSlot) {
            this.restoreSelection(event);
         }
      }
   }

   @Subscribe
   private void onSwapHandsKey(SwapHandsKeyEvent event) {
      if (this.state == TemporaryItemUseState.SWAP && this.canHandleInput()) {
         if (!this.canSwapItem()) {
            this.scheduleReselect();
         } else {
            this.swapKeyActive = true;
            event.setClickCount(1);
         }
      }
   }

   @Subscribe
   private void onPacketSend(PacketSendEvent event) {
      if (this.swapKeyActive && !event.cancelled) {
         if (event.getPacket() instanceof PlayerActionC2SPacket packet && packet.getAction() == Action.SWAP_ITEM_WITH_OFFHAND) {
            this.swapKeyActive = false;
            this.swapLocalHands();
            this.transferCallback.accept(this.requestedItem);
            this.scheduleReselect();
         }
      }
   }

   @Subscribe
   private void onInputComplete(HandleInputEvent.Post event) {
      if (this.swapKeyActive) {
         this.swapKeyActive = false;
         this.scheduleReselect();
      }
   }

   @Subscribe(
      priority = EventPriority.HIGH
   )
   private void onAttackAttempt(AttackAttemptEvent event) {
      if (this.isBusy()) {
         event.cancel();
      }
   }

   @Subscribe(
      priority = EventPriority.HIGH
   )
   private void onHandInteract(HandInteractEvent.Pre event) {
      if (this.isBusy()) {
         event.cancel();
      }
   }

   private void selectTarget(HotbarKeyEvent event) {
      if (DeferredActionQueue.select(this.owner, this.targetSlot, -1, false)) {
         event.addClick();
         this.enterState(TemporaryItemUseState.SWAP, 2);
      }
   }

   private void restoreSelection(HotbarKeyEvent event) {
      boolean buriedOwner = DeferredActionQueue.contains(this.owner) && !this.ownsTopSelection();
      if (this.selectedSlot() == this.targetSlot && !buriedOwner) {
         if (this.ownsTopSelection() && !DeferredActionQueue.select(this.owner, this.previousSlot, -1, false)) {
            return;
         }

         event.addClick();
      }

      this.selectedSlot();
   }

   private boolean canSwapItem() {
      return MinecraftRenderState.getScreen() == null
         && this.selectedSlot() == this.targetSlot
         && MinecraftAccess.CLIENT.player.getMainHandStack().isOf(this.requestedItem)
         && this.itemPredicate.test(this.requestedItem);
   }

   private void scheduleReselect() {
      if (this.targetSlot != this.previousSlot && this.selectedSlot() == this.targetSlot) {
         this.enterState(TemporaryItemUseState.RESELECT, 1);
      } else {
         this.resetState();
      }
   }

   private void swapLocalHands() {
      ItemStack offhand = MinecraftAccess.CLIENT.player.getStackInHand(Hand.OFF_HAND);
      MinecraftAccess.CLIENT.player.setStackInHand(Hand.OFF_HAND, MinecraftAccess.CLIENT.player.getStackInHand(Hand.MAIN_HAND));
      MinecraftAccess.CLIENT.player.setStackInHand(Hand.MAIN_HAND, offhand);
   }

   private boolean canHandleInput() {
      return this.isBusy() && MinecraftAccess.CLIENT.player != null && MinecraftAccess.CLIENT.player.age - this.nextActionTick >= 0L;
   }

   private boolean ownsTopSelection() {
      return DeferredActionQueue.selectedSlot(this.owner) != -1;
   }

   private int selectedSlot() {
      return MinecraftAccess.CLIENT.player.getInventory().getSelectedSlot();
   }

   private void enterState(TemporaryItemUseState next, int delayTicks) {
      this.state = next;
      this.nextActionTick = MinecraftAccess.CLIENT.player.age + delayTicks;
   }

   private void resetState() {
      DeferredActionQueue.drop(this.owner);
      this.state = TemporaryItemUseState.IDLE;
      this.nextActionTick = -1L;
      this.targetSlot = -1;
      this.previousSlot = -1;
      this.requestedItem = null;
      this.swapKeyActive = false;
   }
}
