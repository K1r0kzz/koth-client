package dev.koth.combatengine.client.gfx.command;

import dev.koth.combatengine.client.gfx.buffer.BufferSlice;
import dev.koth.combatengine.client.gfx.pipeline.ComputePipeline;
import dev.koth.combatengine.client.gfx.sampler.Sampler;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.gfx.util.RenderChecks;

public abstract class ComputePass {
   public abstract void setPipeline(ComputePipeline var1);

   public void setBuffer(int binding, BufferSlice slice) {
      RenderChecks.require((slice.buffer().usage & 4) == 0, "buffer must not be a staging buffer");
   }

   public void setTexture(int binding, TextureView view) {
      RenderChecks.require(
         view.access == TextureInfo.TextureAccess.SAMPLED
            || view.access == TextureInfo.TextureAccess.STORAGE_READ
            || view.access == TextureInfo.TextureAccess.STORAGE_WRITE,
         "texture bound at {} must be in a SAMPLED or STORAGE state",
         binding
      );
   }

   public abstract void setSampler(int var1, Sampler var2);

   public abstract void setPushConstants(long var1, int var3);

   public abstract void dispatch(int var1, int var2, int var3);

   public abstract void end();
}
