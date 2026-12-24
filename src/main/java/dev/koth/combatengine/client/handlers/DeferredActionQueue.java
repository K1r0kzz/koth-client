package dev.koth.combatengine.client.handlers;

import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.interaction.EntityAttackEvent;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.event.network.PacketSendEvent;
import dev.koth.combatengine.client.modules.Module;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;

public final class DeferredActionQueue extends ClientHandler {
   private static final Deque<DeferredFeatureAction> actions = new ArrayDeque<>();
   private static boolean switchingBlocked;

   public static boolean select(Module owner, int slot) {
      return select(owner, slot, 0, true, null);
   }

   public static boolean select(Module owner, int slot, int delayTicks) {
      return select(owner, slot, delayTicks, true, null);
   }

   public static boolean select(Module owner, int slot, int delayTicks, boolean restoreAll) {
      return select(owner, slot, delayTicks, restoreAll, null);
   }

   public static boolean select(Module owner, int slot, int delayTicks, Runnable callback) {
      return select(owner, slot, delayTicks, true, callback);
   }

   public static boolean select(Module owner, int slot, int delayTicks, boolean restoreAll, Runnable callback) {
      if (owner == null || CLIENT.player == null || slot < 0 || slot > 8) {
         return false;
      } else if (switchingBlocked && slot != selectedSlot()) {
         return false;
      } else {
         DeferredFeatureAction top = actions.peek();
         if (top != null && top.owner == owner) {
            top.selectedSlot = slot;
            top.restoreAll = restoreAll;
            top.expiresAtTick = delayTicks < 0 ? Long.MAX_VALUE : CLIENT.player.age + delayTicks;
            top.phase = delayTicks <= 0 ? ActionPhase.POST : ActionPhase.EARLY;
            top.callback = callback;
            setHotbarSlot(slot);
            return true;
         } else if (contains(owner)) {
            return false;
         } else {
            int current = selectedSlot();
            if (current == slot) {
               return false;
            } else {
               DeferredFeatureAction oldest = actions.peekLast();
               int baseline = oldest == null ? current : oldest.baselineSlot;
               long deadline = delayTicks < 0 ? Long.MAX_VALUE : CLIENT.player.age + delayTicks;
               ActionPhase phase = delayTicks <= 0 ? ActionPhase.POST : ActionPhase.EARLY;
               actions.push(new DeferredFeatureAction(owner, baseline, slot, restoreAll, deadline, phase, callback));
               setHotbarSlot(slot);
               return true;
            }
         }
      }
   }

   public static boolean ensureSelected(Module owner, int slot) {
      return ensureSelected(owner, slot, 0, true, null);
   }

   public static boolean ensureSelected(Module owner, int slot, int delayTicks) {
      return ensureSelected(owner, slot, delayTicks, true, null);
   }

   public static boolean ensureSelected(Module owner, int slot, int delayTicks, boolean restoreAll) {
      return ensureSelected(owner, slot, delayTicks, restoreAll, null);
   }

   public static boolean ensureSelected(Module owner, int slot, int delayTicks, Runnable callback) {
      return ensureSelected(owner, slot, delayTicks, true, callback);
   }

   public static boolean ensureSelected(Module owner, int slot, int delayTicks, boolean restoreAll, Runnable callback) {
      if (owner != null && CLIENT.player != null && slot >= 0 && slot <= 8) {
         return selectedSlot() == slot && !contains(owner) ? true : select(owner, slot, delayTicks, restoreAll, callback);
      } else {
         return false;
      }
   }

   public static boolean contains(Module owner) {
      if (owner == null) {
         return false;
      } else {
         for (DeferredFeatureAction action : actions) {
            if (action.owner == owner) {
               return true;
            }
         }

         return false;
      }
   }

   public static boolean contains(Class<?> featureType) {
      if (featureType == null) {
         return false;
      } else {
         for (DeferredFeatureAction action : actions) {
            if (featureType.isInstance(action.owner)) {
               return true;
            }
         }

         return false;
      }
   }

   public static boolean hasPendingActions() {
      return !actions.isEmpty();
   }

   public static boolean updateSelectedSlot(Module owner, int slot) {
      if (owner == null) {
         return false;
      } else {
         DeferredFeatureAction top = actions.peek();
         if (top != null && top.owner == owner) {
            top.selectedSlot = slot;
            return true;
         } else {
            return false;
         }
      }
   }

   public static int selectedSlot(Module owner) {
      if (owner == null) {
         return -1;
      } else {
         DeferredFeatureAction top = actions.peek();
         return top != null && top.owner == owner ? top.selectedSlot : -1;
      }
   }

   public static int selectedSlot() {
      if (CLIENT.player == null) {
         return -1;
      } else {
         DeferredFeatureAction top = actions.peek();
         return top == null ? CLIENT.player.getInventory().getSelectedSlot() : top.selectedSlot;
      }
   }

   public static void finish(Module owner) {
      finish(owner, true);
   }

   public static void finish(Module owner, boolean restoreAll) {
      if (owner != null && !actions.isEmpty() && contains(owner)) {
         if (restoreAll) {
            restoreAndDrain(actions.peekLast());
         } else {
            while (!actions.isEmpty()) {
               DeferredFeatureAction action = actions.pop();
               finishAction(action, false, true);
               if (action.owner == owner) {
                  break;
               }
            }
         }
      }
   }

   public static void drop(Module owner) {
      if (owner != null) {
         actions.removeIf(action -> action.owner == owner);
      }
   }

   public static void clear() {
      actions.clear();
   }

   @Subscribe(
      priority = EventPriority.LOWEST
   )
   private void beforeInput(HandleInputEvent.Pre event) {
      executePhase(ActionPhase.EARLY);
   }

   @Subscribe(
      priority = EventPriority.LOWEST
   )
   private void afterInput(HandleInputEvent.Post event) {
      executePhase(ActionPhase.POST);
   }

   @Subscribe
   private void afterAttack(EntityAttackEvent.Post event) {
      switchingBlocked = true;
   }

   @Subscribe
   private void onPacketSent(PacketSendEvent event) {
      if (event.getPacket() instanceof PlayerActionC2SPacket action && action.getAction() == Action.STAB) {
         switchingBlocked = true;
      } else if (event.getPacket() instanceof PlayerMoveC2SPacket || event.getPacket() instanceof ClientTickEndC2SPacket) {
         switchingBlocked = false;
      }
   }

   @Subscribe
   private void onPacketReceived(PacketReceiveEvent event) {
      if (event.getPacket() instanceof PlayerRespawnS2CPacket) {
         clear();
      } else if (event.getPacket() instanceof PlayerPositionLookS2CPacket) {
         CLIENT.execute(() -> {
            if (!hasFiniteDeadline()) {
               clear();
            }
         });
      }
   }

   private static boolean hasFiniteDeadline() {
      for (DeferredFeatureAction action : actions) {
         if (action.expiresAtTick != Long.MAX_VALUE) {
            return true;
         }
      }

      return false;
   }

   private static void executePhase(ActionPhase phase) {
      if (CLIENT.player == null) {
         clear();
      } else if (!dev.koth.engine.categories.combat.AutoInventoryTotem.isHandSwapSlotActive()) {
         // Auto Inventory Totem has its totem selected for one tick and then puts the slot of before back: not in between.
         while (!actions.isEmpty()) {
            DeferredFeatureAction action = actions.peek();
            if (!action.isDue(CLIENT.player.age, phase)) {
               break;
            }

            actions.pop();
            if (action.restoreAll) {
               restoreAndDrain(action);
               runCallback(action);
               return;
            }

            finishAction(action, false, false);
         }
      }
   }

   private static void restoreAndDrain(DeferredFeatureAction fallback) {
      DeferredFeatureAction baseline = actions.peekLast();
      if (baseline == null) {
         baseline = fallback;
      }

      if (baseline != null && CLIENT.player != null) {
         setHotbarSlot(baseline.baselineSlot);
      }

      while (!actions.isEmpty()) {
         runCallback(actions.pop());
      }
   }

   private static void finishAction(DeferredFeatureAction action, boolean restoreSlot, boolean forceRestore) {
      if (action != null) {
         if (restoreSlot && CLIENT.player != null && (forceRestore || action.restoreAll)) {
            setHotbarSlot(action.baselineSlot);
         }

         runCallback(action);
      }
   }

   private static void runCallback(DeferredFeatureAction action) {
      if (action.callback != null) {
         try {
            action.callback.run();
         } catch (Throwable var2) {
            var2.printStackTrace();
         }
      }
   }

   private static void setHotbarSlot(int slot) {
      if (slot >= 0 && slot <= 8) {
         if (CLIENT.player.getInventory().getSelectedSlot() != slot) {
            CLIENT.player.getInventory().setSelectedSlot(slot);
         }
      }
   }
}
