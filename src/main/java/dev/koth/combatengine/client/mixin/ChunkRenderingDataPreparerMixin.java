package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.render.OcclusionGraphEvent;
import net.minecraft.client.render.ChunkRenderingDataPreparer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({ChunkRenderingDataPreparer.class})
public class ChunkRenderingDataPreparerMixin {
   @ModifyVariable(
      method = {"updateSectionOcclusionGraph"},
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private boolean modifyUpdateSectionOcclusionGraph(boolean cullChunks) {
      if (KothCombatClient.eventsDisabled) {
         return cullChunks;
      } else if (!cullChunks) {
         return false;
      } else {
         OcclusionGraphEvent event = new OcclusionGraphEvent();
         event.post();
         return event.cancelled ? false : cullChunks;
      }
   }
}
