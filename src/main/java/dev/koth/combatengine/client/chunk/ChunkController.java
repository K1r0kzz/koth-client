package dev.koth.combatengine.client.chunk;

public final class ChunkController {
   private SectionUpdateListener listener;

   public void setListener(SectionUpdateListener listener) {
      this.listener = listener;
   }

   public SectionUpdateListener getListener() {
      return this.listener;
   }

   public void shutdown() {
   }
}
