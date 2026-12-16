package dev.koth.combatengine.client.event.world;

import dev.koth.combatengine.client.event.Event;
import java.lang.invoke.MethodHandles;
import net.minecraft.util.math.ChunkPos;

public class ChunkUnloadEvent extends Event {
   private final ChunkPos chunkPos;

   public ChunkUnloadEvent(ChunkPos chunkPos) {
      this.chunkPos = chunkPos;
   }

   public ChunkPos getChunkPos() {
      initializePayloadClass();
      return this.chunkPos;
   }

   private static void initializePayloadClass() {
      try {
         MethodHandles.lookup().ensureInitialized(ChunkPos.class);
      } catch (IllegalAccessException var1) {
         throw new IllegalStateException("Minecraft ChunkPos class is not accessible", var1);
      }
   }
}
