package dev.koth.combatengine.client.gfx.pipeline;

import dev.koth.combatengine.client.gfx.resource.GpuResource;

public abstract class GraphicsPipeline extends GpuResource {
   public final GraphicsPipelineInfo info;

   public GraphicsPipeline(GraphicsPipelineInfo info) {
      this.info = info;
   }

   @Override
   public abstract void destroy();
}
