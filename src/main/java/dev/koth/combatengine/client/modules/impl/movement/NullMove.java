package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import net.minecraft.util.PlayerInput;

public class NullMove extends Module {
   private boolean previousLeft;
   private boolean previousRight;
   private boolean previousForward;
   private boolean previousBackward;
   private boolean preferRight;
   private boolean preferForward;

   public NullMove() {
      super(new ModuleInfo(CatalogText.literal("Null Move"), CatalogText.literal("Instant direction changes"), ModuleCategory.MOVEMENT, false));
   }

   @Override
   public void postInitialize() {
      this.previousLeft = false;
      this.previousRight = false;
      this.previousForward = false;
      this.previousBackward = false;
      this.preferRight = false;
      this.preferForward = false;
      super.postInitialize();
   }

   @Subscribe
   public void onMovementInput(PlayerInputEvent event) {
      if (!this.isOutsideWorld() && client.currentScreen == null) {
         boolean pressedLeft = event.left && !this.previousLeft;
         boolean pressedRight = event.right && !this.previousRight;
         if (pressedLeft && !pressedRight) {
            this.preferRight = false;
         } else if (pressedRight && !pressedLeft) {
            this.preferRight = true;
         }

         if (event.left && event.right) {
            if (this.preferRight) {
               event.left = false;
            } else {
               event.right = false;
            }
         }

         boolean pressedForward = event.forward && !this.previousForward;
         boolean pressedBackward = event.backward && !this.previousBackward;
         if (pressedForward && !pressedBackward) {
            this.preferForward = true;
         } else if (pressedBackward && !pressedForward) {
            this.preferForward = false;
         }

         if (event.forward && event.backward) {
            if (this.preferForward) {
               event.backward = false;
            } else {
               event.forward = false;
            }
         }

         PlayerInput physicalInput = event.originalInput;
         this.previousLeft = physicalInput.left();
         this.previousRight = physicalInput.right();
         this.previousForward = physicalInput.forward();
         this.previousBackward = physicalInput.backward();
      }
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.previousLeft = false;
      this.previousRight = false;
      this.previousForward = false;
      this.previousBackward = false;
   }
}
