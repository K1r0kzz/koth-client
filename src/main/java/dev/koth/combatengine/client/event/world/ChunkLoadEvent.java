package dev.koth.combatengine.client.event.world;

import dev.koth.combatengine.client.event.Event;
import java.lang.invoke.MethodHandles;
import net.minecraft.world.chunk.WorldChunk;

public class ChunkLoadEvent extends Event {
   private final WorldChunk chunk;

   public ChunkLoadEvent(WorldChunk chunk) {
      this.chunk = chunk;
   }

   public WorldChunk getChunk() {
      try {
         MethodHandles.lookup().ensureInitialized(WorldChunk.class);
      } catch (IllegalAccessException var2) {
         throw new IllegalAccessError(var2.getMessage());
      }

      return this.chunk;
   }
}
