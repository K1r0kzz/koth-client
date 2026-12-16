package dev.koth.combatengine.client.utils.inventory;

import dev.koth.combatengine.client.MinecraftAccess;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.util.Window;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;

public final class InventoryScreenSlots implements MinecraftAccess {
   public static InventoryScreenSlots.ScreenLayout layoutOf(Object screen) {
      if (screen instanceof InventoryScreen inventory) {
         return new InventoryScreenSlots.ScreenLayout(inventory.getScreenHandler(), 176, 166);
      } else {
         return screen instanceof CreativeInventoryScreen creative ? new InventoryScreenSlots.ScreenLayout(creative.getScreenHandler(), 195, 136) : null;
      }
   }

   public static boolean isPlayerInventoryScreen(Object screen) {
      return screen instanceof InventoryScreen || screen instanceof CreativeInventoryScreen;
   }

   public static double[] centerInWindow(Slot slot, int left, int top, Window window) {
      return InventorySlotGeometry.centerInWindow(slot, left, top, window);
   }

   public static int[] screenOrigin(InventoryScreenSlots.ScreenLayout layout, Window window) {
      int left = (window.getScaledWidth() - layout.backgroundWidth()) / 2;
      int top = (window.getScaledHeight() - layout.backgroundHeight()) / 2;
      return new int[]{left, top};
   }

   public static double farthestDistance(List<Slot> slots, boolean playerInventoryOnly, int left, int top, Window window, double cursorX, double cursorY) {
      return farthestDistance(slots, playerInventoryOnly, left, top, window, cursorX, cursorY, null);
   }

   public static double farthestDistance(
      List<Slot> slots, boolean playerInventoryOnly, int left, int top, Window window, double cursorX, double cursorY, Predicate<Slot> allowedSlot
   ) {
      double farthest = 0.0;

      for (Slot slot : slots) {
         if (isEligibleSlot(slot, playerInventoryOnly) && (allowedSlot == null || allowedSlot.test(slot))) {
            double[] center = centerInWindow(slot, left, top, window);
            double distance = Math.hypot(center[0] - cursorX, center[1] - cursorY);
            if (distance > farthest) {
               farthest = distance;
            }
         }
      }

      return farthest;
   }

   public static InventoryScreenSlots.CursorTarget nearestItem(
      List<Slot> slots, Item item, boolean playerInventoryOnly, int left, int top, Window window, double cursorX, double cursorY
   ) {
      return nearestItem(slots, item, playerInventoryOnly, left, top, window, cursorX, cursorY, null);
   }

   public static InventoryScreenSlots.CursorTarget nearestItem(
      List<Slot> slots, Item item, boolean playerInventoryOnly, int left, int top, Window window, double cursorX, double cursorY, Predicate<Slot> allowedSlot
   ) {
      double nearestDistance = Double.MAX_VALUE;
      InventoryScreenSlots.CursorTarget nearest = null;

      for (int slotIndex = 0; slotIndex < slots.size(); slotIndex++) {
         Slot slot = slots.get(slotIndex);
         if (isEligibleSlot(slot, playerInventoryOnly) && (allowedSlot == null || allowedSlot.test(slot)) && slot.getStack().isOf(item)) {
            double[] center = centerInWindow(slot, left, top, window);
            double distance = Math.hypot(center[0] - cursorX, center[1] - cursorY);
            if (distance < nearestDistance) {
               nearestDistance = distance;
               nearest = new InventoryScreenSlots.CursorTarget(slotIndex, center[0], center[1], distance);
            }
         }
      }

      return nearest;
   }

   public static long cursorTravelDuration(double distance, double maximumDistance, float minimumDuration, float maximumDuration) {
      if (maximumDistance <= 0.0) {
         return Math.max(1L, (long)Math.round(minimumDuration));
      } else {
         double fraction = Math.max(0.0, Math.min(1.0, distance / maximumDistance));
         double duration = minimumDuration + fraction * (maximumDuration - minimumDuration);
         return Math.max(1L, Math.round(duration));
      }
   }

   private static boolean isEligibleSlot(Slot slot, boolean playerInventoryOnly) {
      return playerInventoryOnly && !(slot.inventory instanceof PlayerInventory)
         ? false
         : !(slot.inventory instanceof PlayerInventory) || slot.getIndex() != 40;
   }

   public record CursorTarget(int slotIndex, double windowX, double windowY, double distance) {
   }

   public record ScreenLayout(ScreenHandler handler, int backgroundWidth, int backgroundHeight) {
   }
}
