package dev.koth.combatengine.client.modules.impl.utility;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.input.SelectedSlotEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationScope;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.mixin.accessor.KeyBindingAccessor;
import dev.koth.combatengine.client.mixin.accessor.MinecraftClientAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.utils.CooldownTimer;
import dev.koth.combatengine.client.utils.Rotation;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.targeting.CrosshairHits;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil.Key;
import net.minecraft.item.EnderPearlItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public class KeyPearl extends Module {
   private static BooleanSetting swapBack;
   private static FloatRangeSetting swapDelay;
   private static FloatRangeSetting throwDelay;
   private static KeybindSetting activateKey;
   private static BooleanSetting syncToClient;
   int pearlSlot;
   int slotBeforeThrow;
   int lastPreviousSlot;
   private CooldownTimer phaseTimer;
   private boolean throwInProgress;
   private boolean pearlThrown;
   private boolean activateWasPressed;
   private int sampledThrowDelay;
   private int sampledSwapDelay;

   public KeyPearl() {
      super(new ModuleInfo(CatalogText.literal("Key Pearl"), CatalogText.literal("Quick pearl throw"), ModuleCategory.UTILITY));
   }

   @Override
   public void postInitialize() {
      this.pearlSlot = -1;
      this.slotBeforeThrow = -1;
      this.lastPreviousSlot = -1;
      this.phaseTimer = new CooldownTimer();
      this.throwInProgress = false;
      this.pearlThrown = false;
      this.activateWasPressed = false;
      this.sampledThrowDelay = 0;
      this.sampledSwapDelay = 0;
      swapDelay.setVisibilityPredicate(ignored -> swapBack.getValue());
      swapDelay.tooltip("Timing");
      throwDelay.tooltip("Timing");
   }

   @Subscribe
   public void onSelectedSlot(SelectedSlotEvent event) {
      if (!this.isOutsideWorld()) {
         if (!this.throwInProgress) {
            this.lastPreviousSlot = event.getPreviousSlot();
         }
      }
   }

   @Subscribe
   public void beforeInput(HandleInputEvent.Pre event) {
      if (!this.isOutsideWorld()) {
         try {
            Class.forName(Screen.class.getName(), true, Screen.class.getClassLoader());
         } catch (ClassNotFoundException var7) {
            throw new IllegalStateException("Resolved class initialization failed", var7);
         }

         if (MinecraftClient.getInstance().currentScreen == null) {
            boolean pressed = activateKey.getKey().isPressed();
            if (pressed && !this.activateWasPressed) {
               this.slotBeforeThrow = client.player.getInventory().getSelectedSlot();
               this.pearlSlot = InventoryItems.findStackInHotbar(stack -> stack.getItem() instanceof EnderPearlItem);
               this.throwInProgress = false;
               this.pearlThrown = false;
               this.sampledThrowDelay = sampleDelay(throwDelay);
               this.phaseTimer.reset();
               if (this.pearlSlot != -1) {
                  InputKey key = activateKey.getKey();
                  if (!key.isMouse() && client.options != null) {
                     for (int slot = 0; slot < 9; slot++) {
                        KeyBindingAccessor binding = (KeyBindingAccessor)client.options.hotbarKeys[slot];
                        Key boundKey = binding.getBoundKey();
                        if (boundKey != null && key.matches(boundKey.getCode())) {
                           binding.setTimesPressed(0);
                           break;
                        }
                     }
                  }

                  if (!client.player.getItemCooldownManager().isCoolingDown(this.createPearlIcon())) {
                     this.throwInProgress = true;
                     if (swapBack.getValue()) {
                        if (!DeferredActionQueue.ensureSelected(this, this.pearlSlot, -1, true, null)) {
                           this.throwInProgress = false;
                           return;
                        }
                     } else {
                        InventoryItems.selectHotbarSlot(this.pearlSlot);
                     }
                  }
               }
            }

            if (this.throwInProgress && !this.pearlThrown && this.phaseTimer.hasElapsedTicks(this.sampledThrowDelay)) {
               Runnable throwAction = KeyPearl::throwSelectedPearl;
               if (syncToClient.getValue()) {
                  Rotation rotation = this.rotations().snapshot().playerRotation();
                  this.rotations().override(this, RotationPriority.CRITICAL, rotation).ifPresentOrElse(scope -> {
                     RotationScope var2x = scope;

                     try {
                        throwAction.run();
                     } catch (Throwable var6x) {
                        if (scope != null) {
                           try {
                              var2x.close();
                           } catch (Throwable var5x) {
                              var6x.addSuppressed(var5x);
                           }
                        }

                        throw var6x;
                     }

                     if (scope != null) {
                        scope.close();
                     }
                  }, throwAction::run);
               } else {
                  throwAction.run();
               }

               this.pearlThrown = true;
               this.sampledSwapDelay = sampleDelay(swapDelay);
               this.phaseTimer.reset();
            }

            if (this.pearlThrown && swapBack.getValue() && this.phaseTimer.hasElapsedTicks(this.sampledSwapDelay)) {
               DeferredActionQueue.finish(this);
               this.throwInProgress = false;
               this.pearlThrown = false;
            }

            this.activateWasPressed = pressed;
         }
      }
   }

   private static int sampleDelay(FloatRangeSetting setting) {
      return Math.max(0, Math.round(setting.sampleGaussian()));
   }

   private ItemStack createPearlIcon() {
      return new ItemStack(Items.ENDER_PEARL);
   }

   private static void throwSelectedPearl() {
      CrosshairHits.withItemUseHit(KeyPearl::useSelectedItem);
   }

   private static void useSelectedItem() {
      try {
         Class.forName(MinecraftClient.class.getName(), true, MinecraftClient.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }

      ((MinecraftClientAccessor)client).invokeDoItemUse();
   }

   @Override
   public void onDisable() {
      DeferredActionQueue.finish(this);
      super.onDisable();
   }

   public static void appendBootstrapSettings(KeyPearl Module) {
      CatalogSettings.append(Module, swapBack);
      CatalogSettings.append(Module, swapDelay);
      CatalogSettings.append(Module, throwDelay);
      CatalogSettings.append(Module, activateKey);
      CatalogSettings.append(Module, syncToClient);
   }

   public static void assignBootstrapSettings(
      KeyPearl Module,
      BooleanSetting preparedSyncToClient,
      FloatRangeSetting preparedThrowDelay,
      KeybindSetting preparedActivateKey,
      BooleanSetting preparedSwapBack,
      FloatRangeSetting preparedSwapDelay
   ) {
      syncToClient = preparedSyncToClient;
      throwDelay = preparedThrowDelay;
      activateKey = preparedActivateKey;
      swapBack = preparedSwapBack;
      swapDelay = preparedSwapDelay;
   }
}
