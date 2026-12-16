package dev.koth.engine.utils;

final class SusSharedOwnActions {
   private final SusOwnActions actions = new SusOwnActions();
   private Object world;
   private Object connection;
   private Object barrier;
   private long lastPrune;

   synchronized void bind(Object world, Object connection, long now) {
      boolean connectionChanged = this.connection != connection;
      if (this.world != world || connectionChanged) {
         this.actions.clear();
         this.world = world;
         this.connection = connection;
         if (connectionChanged) {
            this.barrier = null;
         }
      }

      if (now - this.lastPrune > 5000L) {
         this.actions.prune(now);
         this.lastPrune = now;
      }
   }

   synchronized void record(Object connection, boolean mining, int x, int y, int z, long now) {
      if (this.barrier == null && this.world != null && connection != null && this.connection == connection) {
         this.actions.record(mining, x, y, z, now);
      }
   }

   synchronized boolean suppressNear(Object world, Object connection, int kind, String detail, int x, int y, int z) {
      return this.barrier == null
         && world != null
         && connection != null
         && this.world == world
         && this.connection == connection
         && this.actions.suppressNear(kind, detail, x, y, z);
   }

   synchronized void beginRespawn(Object connection, Object packet) {
      if (connection != null && connection == this.connection && packet != null) {
         this.actions.clear();
         this.barrier = packet;
      }
   }

   synchronized void finishRespawn(Object connection, Object packet, Object world) {
      if (connection != null && connection == this.connection && packet != null && packet == this.barrier) {
         this.actions.clear();
         this.world = world;
         this.barrier = null;
      }
   }
}
