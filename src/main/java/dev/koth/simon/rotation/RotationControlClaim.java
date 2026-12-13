package dev.koth.simon.rotation;

import dev.koth.simon.control.ModuleControlClaim;

/** chat-v4 gg.simon.rotation.RotationControlClaim. */
public class RotationControlClaim extends ModuleControlClaim {
   @Override
   public boolean isClaimed() {
      return super.isClaimed();
   }

   public boolean isBlockedFor(Object mod) {
      boolean blocked = false;
      if (this.isClaimed() && !this.isCurrentOwner(mod) && !this.hasHigherPriorityThanCurrent(mod)) {
         blocked = true;
      }

      if (this.hasPendingOwner() && !this.isPendingOwner(mod) && this.hasHigherPriorityThanCurrent(this.pendingOwner)) {
         blocked = true;
      }

      return blocked;
   }

   public RotationControlClaim() {
      super(true);
   }

   @Override
   public boolean release(Object mod) {
      return super.release(mod);
   }

   public boolean isOwnedBy(Object mod) {
      return this.isClaimed() && this.isCurrentOwner(mod) && !this.hasPendingOwner();
   }

   public boolean acquire(Object mod) {
      return this.acquire(mod, false);
   }

   public boolean acquire(Object mod, boolean allowPreemption) {
      if (allowPreemption && this.isClaimed() && !this.isCurrentOwner(mod) && RotationManager.INSTANCE.hasAdaptiveController()) {
         AdaptiveRotationController controller = (AdaptiveRotationController)RotationManager.INSTANCE.getActiveController();
         if (this.hasHigherPriorityThanCurrent(mod) || controller.isRelativeMode()) {
            Object previousOwner = this.owner;
            this.clearPendingOwner();
            this.release(previousOwner);
         }
      }

      return this.tryAcquire(mod);
   }
}
