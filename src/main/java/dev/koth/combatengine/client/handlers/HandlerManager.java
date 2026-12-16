package dev.koth.combatengine.client.handlers;

import dev.koth.combatengine.client.event.EventBus;
import dev.koth.combatengine.client.handlers.rotation.RotationManager;
import java.util.ArrayList;

public final class HandlerManager {
   private final ArrayList<ClientHandler> handlers = new ArrayList<>();
   private final RotationManager rotationManager = new RotationManager();

   public RotationManager getRotationManager() {
      return this.rotationManager;
   }

   public void initialize() {
      if (this.handlers.isEmpty()) {
         this.handlers.add(this.rotationManager);
         this.handlers.add(new FeatureBindHandler());
         this.handlers.add(new AttackCooldownTracker());
         this.handlers.add(new SprintOverrideHandler());
         this.handlers.add(new DeferredActionQueue());
         this.handlers.add(new BlockingTicksTracker());
         this.handlers.add(new ServerFallDistanceTracker());
         this.handlers.add(new EntityPositionTracker());
         this.handlers.add(new LatencyTracker());

         for (ClientHandler handler : this.handlers) {
            EventBus.register(handler);
         }
      }
   }

   public void shutdown() {
      for (ClientHandler handler : this.handlers) {
         EventBus.unregister(handler);
      }

      DeferredActionQueue.clear();
      this.rotationManager.reset();
      this.handlers.clear();
   }
}
