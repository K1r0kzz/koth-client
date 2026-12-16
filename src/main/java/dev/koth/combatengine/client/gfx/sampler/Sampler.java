package dev.koth.combatengine.client.gfx.sampler;

import dev.koth.combatengine.client.gfx.resource.GpuResource;

public abstract class Sampler extends GpuResource {
   public final SamplerInfo.Filter filter;
   public final SamplerInfo.MipmapMode mipMode;
   public final SamplerInfo.WrapMode wrap;

   public Sampler(SamplerInfo.Filter filter, SamplerInfo.MipmapMode mipMode, SamplerInfo.WrapMode wrap) {
      this.filter = filter;
      this.mipMode = mipMode;
      this.wrap = wrap;
   }
}
