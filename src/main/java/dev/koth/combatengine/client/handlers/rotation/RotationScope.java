package dev.koth.combatengine.client.handlers.rotation;

public final class RotationScope implements AutoCloseable {
   private final RotationManager manager;
   private boolean active = true;

   RotationScope(RotationManager manager) {
      this.manager = manager;
   }

   public void commit() {
      if (this.active) {
         this.manager.markScopeUsed(this);
      }
   }

   @Override
   public void close() {
      if (this.active) {
         this.active = false;
         this.manager.closeScope(this);
      }
   }

   boolean isActive() {
      return this.active;
   }

   void invalidate() {
      this.active = false;
   }
}
