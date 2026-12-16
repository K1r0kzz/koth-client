package dev.koth.combatengine.client.utils.inventory;

import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.event.interaction.AttackAttemptEvent;
import dev.koth.combatengine.client.event.interaction.HandInteractEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.render.HudRenderEvent;
import dev.koth.combatengine.client.mixin.accessor.HandledScreenAccessor;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.Setting;
import dev.koth.combatengine.client.utils.CooldownTimer;
import dev.koth.combatengine.client.utils.MathRng;
import dev.koth.combatengine.client.utils.strings.Concat;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.IntPredicate;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

public final class InventoryActionScheduler {
   private static final CharSequence OPEN_INVENTORY = label("Open Inventory");
   private static final CharSequence SILENT_OPEN = label("Silent Open");
   private static final CharSequence DONT_OPEN = label("Dont Open");
   private static final CharSequence AUTOMATIC = label("Automatic");
   private static final CharSequence HOVER = label("Hover");
   private static final CharSequence CURSOR_SIMULATION = label("Cursor Simulation");
   private static final float MIN_CURSOR_DURATION = 50.0F;
   private static final float MAX_CURSOR_DURATION = 250.0F;
   private final ChoiceSetting openMode;
   private final ChoiceSetting selectionMode = new ChoiceSetting(label("Selection"), AUTOMATIC, AUTOMATIC, HOVER, CURSOR_SIMULATION);
   private final BooleanSetting autoClose = new BooleanSetting(label("Auto Close"), true);
   private final FloatRangeSetting closeDelay = new FloatRangeSetting(label("Close Delay"), 50.0F, 150.0F, 0.0F, 500.0F, 25.0F, label(" ms"));
   private final FloatRangeSetting silentMoveDelay = new FloatRangeSetting(label("Silent Move Delay"), 100.0F, 300.0F, 0.0F, 500.0F, 25.0F, label(" ms"));
   private final BooleanSetting randomSlot = new BooleanSetting(label("Random Slot"), false);
   private final FloatRangeSetting transferDelay = new FloatRangeSetting(label("Delay"), 50.0F, 150.0F, 0.0F, 500.0F, 25.0F, label(" ms"));
   private static boolean transferring;
   private final Supplier<Item> itemSupplier;
   private final IntSupplier targetSlotSupplier;
   private final BooleanSupplier enabledCondition;
   private final boolean allowHotbarSource;
   private IntPredicate sourceSlotPredicate = slot -> true;
   private BiConsumer<Integer, Item> transferCallback = (slot, itemx) -> {};
   private final CooldownTimer transferTimer = new CooldownTimer();
   private final CooldownTimer silentTimer = new CooldownTimer();
   private final CooldownTimer afterOpenTimer = new CooldownTimer();
   private final CooldownTimer closeTimer = new CooldownTimer();
   private final Random random = new Random();
   private long nextTransferDelay;
   private long stateDelay;
   private long nextCloseDelay;
   private boolean autoClosePending;
   private boolean openedForHoverTarget;
   private boolean initialDelayArmed;
   private int lastTarget = -1;
   private InventoryActionState state = InventoryActionState.IDLE;
   private int pendingSource = -1;
   private int pendingTarget = -1;
   private boolean cursorMoving;
   private boolean cursorClickPending;
   private long cursorStartedAt;
   private long cursorDuration;
   private double cursorStartX;
   private double cursorStartY;
   private double cursorEndX;
   private double cursorEndY;
   private int cursorSource = -1;
   private int cursorTarget = -1;

   public InventoryActionScheduler(CharSequence label, Item item, IntSupplier targetSlot, BooleanSupplier enabled, BooleanSupplier visible) {
      this(label, item, targetSlot, enabled, visible, false);
   }

   public InventoryActionScheduler(
      CharSequence label, Item item, IntSupplier targetSlot, BooleanSupplier enabled, BooleanSupplier visible, boolean allowHotbarSource
   ) {
      this(label, (Supplier<Item>)(() -> item), targetSlot, enabled, visible, allowHotbarSource);
   }

   public InventoryActionScheduler(
      CharSequence label, Supplier<Item> item, IntSupplier targetSlot, BooleanSupplier enabled, BooleanSupplier visible, boolean allowHotbarSource
   ) {
      this.itemSupplier = item;
      this.targetSlotSupplier = targetSlot;
      this.enabledCondition = enabled;
      this.allowHotbarSource = allowHotbarSource;
      this.openMode = new ChoiceSetting(label, OPEN_INVENTORY, OPEN_INVENTORY, SILENT_OPEN, DONT_OPEN);
      this.openMode.setVisibilityPredicate(ignored -> visible.getAsBoolean());
      this.selectionMode.setVisibilityPredicate(ignored -> visible.getAsBoolean() && this.usesVisibleSelection());
      this.autoClose.setVisibilityPredicate(ignored -> visible.getAsBoolean());
      this.closeDelay.setVisibilityPredicate(ignored -> visible.getAsBoolean() && this.autoClose.getValue());
      this.silentMoveDelay.setVisibilityPredicate(ignored -> visible.getAsBoolean() && this.openMode.isSelected(SILENT_OPEN));
      this.randomSlot.setVisibilityPredicate(ignored -> visible.getAsBoolean() && (this.openMode.isSelected(SILENT_OPEN) || this.isAutomaticSelection()));
      this.transferDelay.setVisibilityPredicate(ignored -> visible.getAsBoolean());
   }

   private static Concat label(String text) {
      return Concat.strings(text.codePoints().mapToObj(value -> new String(Character.toChars(value))).toArray(String[]::new));
   }

   public static boolean isTransferring() {
      return transferring;
   }

   public InventoryActionScheduler withSlotPredicate(IntPredicate predicate) {
      this.sourceSlotPredicate = predicate;
      return this;
   }

   public InventoryActionScheduler onTransfer(BiConsumer<Integer, Item> callback) {
      this.transferCallback = callback;
      return this;
   }

   public List<Setting> getSettings() {
      return List.of(this.openMode, this.selectionMode, this.autoClose, this.closeDelay, this.silentMoveDelay, this.randomSlot, this.transferDelay);
   }

   public boolean isActive() {
      return this.state != InventoryActionState.IDLE;
   }

   public void reset() {
      if (MinecraftAccess.CLIENT.player != null) {
         this.abortSilent();
      }

      this.autoClosePending = false;
      this.stateDelay = 0L;
      this.transferTimer.reset();
      this.silentTimer.reset();
      this.afterOpenTimer.reset();
      this.closeTimer.reset();
      this.nextTransferDelay = this.sampleTransferDelay();
      this.nextCloseDelay = this.sampleCloseDelay();
      this.openedForHoverTarget = false;
      this.initialDelayArmed = false;
      this.lastTarget = -1;
      this.resetSilentState();
      this.cancelCursor();
   }

   @Subscribe
   private void onClientTick(ClientTickEvent event) {
      if (!this.missingWorld() && MinecraftAccess.CLIENT.interactionManager != null) {
         if (!this.enabledCondition.getAsBoolean()) {
            this.abortSilent();
            if (this.cursorBusy()) {
               this.cancelCursor();
            }
         } else if (this.hasBlockingScreen()) {
            if (this.cursorBusy()) {
               this.cancelCursor();
            }
         } else if (this.hasCursorStack()) {
            this.abortSilent();
            if (this.cursorBusy()) {
               this.cancelCursor();
            }

            this.autoClosePending = false;
         } else {
            if (!this.openMode.isSelected(SILENT_OPEN)) {
               this.abortSilent();
            }

            if (!this.isCursorSelection() && this.cursorBusy()) {
               this.cancelCursor();
            }

            if (this.openMode.isSelected(SILENT_OPEN) && this.isActive()) {
               this.advanceSilent();
            } else if (this.cursorClickPending) {
               this.completeCursorTransfer();
            } else {
               this.updateAutoClose();
               this.updateInitialDelay();
               if (!this.cursorBusy()) {
                  int target = this.targetSlotSupplier.getAsInt();
                  if (target != this.lastTarget) {
                     this.openedForHoverTarget = false;
                     this.lastTarget = target;
                  }

                  if (target != -1) {
                     this.processTarget(target);
                  }
               }
            }
         }
      }
   }

   @Subscribe
   private void onHudRender(HudRenderEvent event) {
      if (this.cursorMoving) {
         this.updateCursor();
      }
   }

   @Subscribe(
      priority = EventPriority.HIGH
   )
   private void onPlayerInput(PlayerInputEvent event) {
      if (this.isActive()) {
         event.forward = false;
         event.backward = false;
         event.left = false;
         event.right = false;
         event.jump = false;
         event.sneak = false;
         event.sprint = false;
         event.allowMovementInFreecam = true;
      }
   }

   @Subscribe(
      priority = EventPriority.HIGH
   )
   private void onHandInteract(HandInteractEvent.Pre event) {
      if (this.isActive()) {
         event.cancel();
      }
   }

   @Subscribe(
      priority = EventPriority.HIGH
   )
   private void onAttackAttempt(AttackAttemptEvent event) {
      if (this.isActive()) {
         event.cancel();
      }
   }

   private void processTarget(int target) {
      if (this.openMode.isSelected(OPEN_INVENTORY) && !this.isInventoryScreen()) {
         if (this.firstSource(target) != -1 && this.armInitialDelay() && this.transferDelayElapsed()) {
            if (!this.isHoverSelection() || !this.openedForHoverTarget) {
               this.ensureScreenOpen();
               this.disarmInitialDelay();
               if (this.isHoverSelection()) {
                  this.openedForHoverTarget = true;
               }
            }
         }
      } else {
         int source = this.findSource(target);
         if (source != -1 && this.transferDelayElapsed()) {
            if (this.openMode.isSelected(SILENT_OPEN)) {
               this.queueSilent(source, target);
            } else if (this.ensureScreenOpen()) {
               if (this.isCursorSelection()) {
                  this.startCursor(source, target);
               } else {
                  this.transfer(source, target);
               }
            }
         }
      }
   }

   private boolean transferDelayElapsed() {
      return this.transferTimer.hasElapsedMillis((double)this.nextTransferDelay);
   }

   private boolean armInitialDelay() {
      if (this.initialDelayArmed) {
         return true;
      } else {
         this.initialDelayArmed = true;
         this.transferTimer.reset();
         this.nextTransferDelay = this.sampleTransferDelay();
         return false;
      }
   }

   private void updateInitialDelay() {
      if (this.initialDelayArmed && !this.shouldKeepInitialDelay()) {
         this.disarmInitialDelay();
      }
   }

   private boolean shouldKeepInitialDelay() {
      if (this.openMode.isSelected(OPEN_INVENTORY) && !this.isInventoryScreen()) {
         int target = this.targetSlotSupplier.getAsInt();
         return target != -1 && this.firstSource(target) != -1;
      } else {
         return false;
      }
   }

   private void disarmInitialDelay() {
      this.initialDelayArmed = false;
   }

   private boolean ensureScreenOpen() {
      if (this.openMode.isSelected(OPEN_INVENTORY)) {
         if (this.isInventoryScreen()) {
            return true;
         } else {
            MinecraftRenderState.setScreen(new InventoryScreen(MinecraftAccess.CLIENT.player));
            return false;
         }
      } else {
         return this.openMode.isSelected(DONT_OPEN) ? this.isInventoryScreen() : !this.openMode.isSelected(SILENT_OPEN);
      }
   }

   private int findSource(int target) {
      if (this.isHoverSelection()) {
         return this.hoveredSource(target);
      } else if (this.isCursorSelection()) {
         return this.nearestSourceIndex(target);
      } else {
         return this.randomSlot.getValue() ? this.randomSource(target) : this.firstSource(target);
      }
   }

   private int hoveredSource(int target) {
      if (!this.isInventoryScreen()) {
         return -1;
      } else if (MinecraftRenderState.getScreen() instanceof HandledScreenAccessor accessor) {
         Slot slot = accessor.getFocusedSlot();
         return slot != null && slot.getStack().isOf(this.itemSupplier.get()) && this.allowedScreenSlot(slot, target)
            ? MinecraftAccess.CLIENT.player.currentScreenHandler.slots.indexOf(slot)
            : -1;
      } else {
         return -1;
      }
   }

   private int nearestSourceIndex(int target) {
      InventoryScreenSlots.CursorTarget nearest = this.nearestSource(target);
      return nearest == null ? -1 : nearest.slotIndex();
   }

   private InventoryScreenSlots.CursorTarget nearestSource(int target) {
      if (!this.isInventoryScreen()) {
         return null;
      } else {
         InventoryScreenSlots.ScreenLayout layout = InventoryScreenSlots.layoutOf(MinecraftRenderState.getScreen());
         if (layout == null) {
            return null;
         } else {
            Window window = MinecraftAccess.CLIENT.getWindow();
            int[] origin = InventoryScreenSlots.screenOrigin(layout, window);
            double mouseX = MinecraftAccess.CLIENT.mouse.getX();
            double mouseY = MinecraftAccess.CLIENT.mouse.getY();
            boolean creative = MinecraftRenderState.getScreen() instanceof CreativeInventoryScreen;
            return InventoryScreenSlots.nearestItem(
               layout.handler().slots,
               this.itemSupplier.get(),
               creative,
               origin[0],
               origin[1],
               window,
               mouseX,
               mouseY,
               slot -> this.allowedScreenSlot(slot, target)
            );
         }
      }
   }

   private boolean allowedScreenSlot(Slot slot, int target) {
      return !(slot.inventory instanceof PlayerInventory) || this.allowedInventorySlot(slot.getIndex(), target);
   }

   private boolean allowedInventorySlot(int slot, int target) {
      return slot >= (this.allowHotbarSource ? 0 : 9) && slot < 36 && slot != target && this.sourceSlotPredicate.test(slot);
   }

   private int firstSource(int target) {
      for (int screenSlot = 9; screenSlot < (this.allowHotbarSource ? 45 : 36); screenSlot++) {
         int inventorySlot = screenSlot >= 36 ? screenSlot - 36 : screenSlot;
         if (this.allowedInventorySlot(inventorySlot, target)
            && MinecraftAccess.CLIENT.player.getInventory().getStack(inventorySlot).isOf(this.itemSupplier.get())) {
            return screenSlot;
         }
      }

      return -1;
   }

   private int randomSource(int target) {
      List<Integer> candidates = new ArrayList<>();

      for (int slot = 0; slot < 36; slot++) {
         if (this.allowedInventorySlot(slot, target) && MinecraftAccess.CLIENT.player.getInventory().getStack(slot).isOf(this.itemSupplier.get())) {
            candidates.add(this.screenSlot(slot));
         }
      }

      return candidates.isEmpty() ? -1 : candidates.get(this.random.nextInt(candidates.size()));
   }

   private boolean hasBlockingScreen() {
      return MinecraftRenderState.getScreen() != null && !this.isInventoryScreen();
   }

   private boolean hasCursorStack() {
      return !MinecraftAccess.CLIENT.player.currentScreenHandler.getCursorStack().isEmpty();
   }

   private boolean isInventoryScreen() {
      return MinecraftRenderState.getScreen() instanceof InventoryScreen || MinecraftRenderState.getScreen() instanceof CreativeInventoryScreen;
   }

   private boolean missingWorld() {
      return MinecraftAccess.CLIENT.player == null || MinecraftAccess.CLIENT.world == null;
   }

   private void transfer(int source, int target) {
      this.transfer(source, target, true);
   }

   private void transfer(int source, int target, boolean scheduleClose) {
      Item item = this.itemSupplier.get();
      transferring = true;

      try {
         int syncId = MinecraftAccess.CLIENT.player.currentScreenHandler.syncId;
         if (MinecraftAccess.CLIENT.player != null && MinecraftAccess.CLIENT.interactionManager != null) {
            MinecraftAccess.CLIENT.interactionManager.clickSlot(syncId, source, target, SlotActionType.SWAP, MinecraftAccess.CLIENT.player);
         }
      } finally {
         transferring = false;
      }

      this.transferCallback.accept(target, item);
      this.transferTimer.reset();
      this.nextTransferDelay = this.sampleTransferDelay();
      this.openedForHoverTarget = false;
      if (scheduleClose) {
         this.scheduleAutoClose();
      }
   }

   private void startCursor(int source, int target) {
      if (!this.cursorBusy() && this.isInventoryScreen()) {
         InventoryScreenSlots.ScreenLayout layout = InventoryScreenSlots.layoutOf(MinecraftRenderState.getScreen());
         if (layout != null && source >= 0 && source < layout.handler().slots.size()) {
            Window window = MinecraftAccess.CLIENT.getWindow();
            int[] origin = InventoryScreenSlots.screenOrigin(layout, window);
            double mouseX = MinecraftAccess.CLIENT.mouse.getX();
            double mouseY = MinecraftAccess.CLIENT.mouse.getY();
            boolean creative = MinecraftRenderState.getScreen() instanceof CreativeInventoryScreen;
            double maximum = InventoryScreenSlots.farthestDistance(
               layout.handler().slots, creative, origin[0], origin[1], window, mouseX, mouseY, slot -> this.allowedScreenSlot(slot, target)
            );
            double[] center = InventoryScreenSlots.centerInWindow((Slot)layout.handler().slots.get(source), origin[0], origin[1], window);
            double distance = Math.hypot(center[0] - mouseX, center[1] - mouseY);
            this.cursorStartX = mouseX;
            this.cursorStartY = mouseY;
            this.cursorEndX = center[0];
            this.cursorEndY = center[1];
            this.cursorDuration = InventoryScreenSlots.cursorTravelDuration(distance, maximum, 50.0F, 250.0F);
            this.cursorStartedAt = System.currentTimeMillis();
            this.cursorSource = source;
            this.cursorTarget = target;
            this.cursorMoving = true;
            this.cursorClickPending = false;
            MinecraftAccess.CLIENT.execute(() -> MinecraftAccess.CLIENT.mouse.unlockCursor());
         }
      }
   }

   private void updateCursor() {
      if (MinecraftAccess.CLIENT.player != null && !MinecraftAccess.CLIENT.player.isDead() && this.isCursorSelection() && this.isInventoryScreen()) {
         long elapsed = System.currentTimeMillis() - this.cursorStartedAt;
         double fraction = Math.max(0.0, Math.min(1.0, (double)elapsed / this.cursorDuration));
         double eased = MathRng.smoothStep(fraction, 0.0, 1.0);
         double x = this.cursorStartX + (this.cursorEndX - this.cursorStartX) * eased;
         double y = this.cursorStartY + (this.cursorEndY - this.cursorStartY) * eased;
         InputUtil.setCursorParameters(MinecraftAccess.CLIENT.getWindow(), 212993, x, y);
         if (!(fraction < 1.0)) {
            this.cursorMoving = false;
            this.cursorClickPending = true;
         }
      } else {
         this.cancelCursor();
      }
   }

   private void completeCursorTransfer() {
      InventoryScreenSlots.ScreenLayout layout = InventoryScreenSlots.layoutOf(MinecraftRenderState.getScreen());
      if (layout != null
         && MinecraftAccess.CLIENT.interactionManager != null
         && this.cursorSource >= 0
         && this.cursorSource < layout.handler().slots.size()
         && this.targetNeedsItem(this.cursorTarget)) {
         Slot source = (Slot)layout.handler().slots.get(this.cursorSource);
         if (!source.getStack().isOf(this.itemSupplier.get())) {
            this.cancelCursor();
         } else {
            this.transfer(this.cursorSource, this.cursorTarget);
            this.cancelCursor();
         }
      } else {
         this.cancelCursor();
      }
   }

   private boolean targetNeedsItem(int target) {
      return target == 40
         ? !MinecraftAccess.CLIENT.player.getOffHandStack().isOf(this.itemSupplier.get())
         : target >= 0 && target <= 8 && !MinecraftAccess.CLIENT.player.getInventory().getStack(target).isOf(this.itemSupplier.get());
   }

   private int screenSlot(int inventorySlot) {
      return inventorySlot < 9 ? inventorySlot + 36 : inventorySlot;
   }

   private long sampleTransferDelay() {
      return Math.max(0L, (long)this.transferDelay.sampleGaussian());
   }

   private long sampleSilentMoveDelay() {
      return Math.max(0L, (long)this.silentMoveDelay.sampleGaussian());
   }

   private long sampleCloseDelay() {
      return Math.max(0L, (long)this.closeDelay.sampleGaussian());
   }

   private void scheduleAutoClose() {
      if (this.autoClose.getValue()) {
         this.nextCloseDelay = this.sampleCloseDelay();
         if (this.nextCloseDelay <= 0L) {
            this.closeInventory();
         } else {
            this.closeTimer.reset();
            this.autoClosePending = true;
         }
      }
   }

   private void updateAutoClose() {
      if (this.autoClosePending) {
         if (!this.autoClose.getValue()) {
            this.autoClosePending = false;
         } else if (this.openMode.isSelected(OPEN_INVENTORY) && !this.isInventoryScreen()) {
            this.autoClosePending = false;
         } else {
            if (this.closeTimer.hasElapsedMillis((double)this.nextCloseDelay)) {
               this.closeInventory();
            }
         }
      }
   }

   private void closeInventory() {
      if (MinecraftAccess.CLIENT.player == null) {
         this.autoClosePending = false;
      } else {
         if (this.isInventoryScreen()) {
            MinecraftAccess.CLIENT.player.closeHandledScreen();
         } else {
            sendClosePacket(MinecraftAccess.CLIENT.player.currentScreenHandler.syncId);
         }

         this.autoClosePending = false;
      }
   }

   private static void sendClosePacket(int syncId) {
      if (MinecraftAccess.CLIENT.getNetworkHandler() != null) {
         MinecraftAccess.CLIENT.getNetworkHandler().sendPacket(new CloseHandledScreenC2SPacket(syncId));
      }
   }

   private void queueSilent(int source, int target) {
      if (!this.isActive()) {
         this.pendingSource = source;
         this.pendingTarget = target;
         this.state = InventoryActionState.WAIT_BEFORE_OPEN;
         this.stateDelay = this.sampleSilentMoveDelay();
         this.silentTimer.reset();
      }
   }

   private void advanceSilent() {
      if (this.state == InventoryActionState.WAIT_BEFORE_OPEN) {
         if (this.silentTimer.hasElapsedMillis((double)this.stateDelay)) {
            MinecraftAccess.CLIENT.player.openRidingInventory();
            this.state = InventoryActionState.WAIT_AFTER_OPEN;
            this.afterOpenTimer.reset();
         }
      } else if (this.state == InventoryActionState.WAIT_AFTER_OPEN) {
         if (this.afterOpenTimer.hasElapsedTicks(1)) {
            if (!this.pendingTransferValid()) {
               this.abortSilent();
            } else {
               this.transfer(this.pendingSource, this.pendingTarget, false);
               if (!this.autoClose.getValue()) {
                  this.resetSilentState();
               } else {
                  this.state = InventoryActionState.WAIT_BEFORE_CLOSE;
                  this.stateDelay = this.sampleSilentMoveDelay();
                  this.silentTimer.reset();
               }
            }
         }
      } else {
         if (this.state == InventoryActionState.WAIT_BEFORE_CLOSE) {
            if (!this.silentTimer.hasElapsedMillis((double)this.stateDelay)) {
               return;
            }

            sendClosePacket(MinecraftAccess.CLIENT.player.currentScreenHandler.syncId);
            this.resetSilentState();
         }
      }
   }

   private boolean pendingTransferValid() {
      return this.pendingTarget == this.targetSlotSupplier.getAsInt()
            && this.targetNeedsItem(this.pendingTarget)
            && this.pendingSource >= 0
            && this.pendingSource < MinecraftAccess.CLIENT.player.currentScreenHandler.slots.size()
         ? ((Slot)MinecraftAccess.CLIENT.player.currentScreenHandler.slots.get(this.pendingSource)).getStack().isOf(this.itemSupplier.get())
         : false;
   }

   private void abortSilent() {
      if (this.state == InventoryActionState.WAIT_AFTER_OPEN || this.state == InventoryActionState.WAIT_BEFORE_CLOSE) {
         sendClosePacket(MinecraftAccess.CLIENT.player.currentScreenHandler.syncId);
      }

      this.resetSilentState();
   }

   private boolean usesVisibleSelection() {
      return this.openMode.isSelected(OPEN_INVENTORY) || this.openMode.isSelected(DONT_OPEN);
   }

   private boolean isAutomaticSelection() {
      return this.usesVisibleSelection() && this.selectionMode.isSelected(AUTOMATIC);
   }

   private boolean isHoverSelection() {
      return this.usesVisibleSelection() && this.selectionMode.isSelected(HOVER);
   }

   private boolean isCursorSelection() {
      return this.usesVisibleSelection() && this.selectionMode.isSelected(CURSOR_SIMULATION);
   }

   private boolean cursorBusy() {
      return this.cursorMoving || this.cursorClickPending;
   }

   private void resetSilentState() {
      this.state = InventoryActionState.IDLE;
      this.pendingSource = -1;
      this.pendingTarget = -1;
      this.stateDelay = 0L;
   }

   private void cancelCursor() {
      this.cursorMoving = false;
      this.cursorClickPending = false;
      this.cursorStartedAt = 0L;
      this.cursorDuration = 0L;
      this.cursorSource = -1;
      this.cursorTarget = -1;
   }
}
