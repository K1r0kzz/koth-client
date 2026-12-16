package dev.koth.combatengine.client.gfx.pipeline;

import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.shader.wgsl.WgslParser;
import dev.koth.combatnative.natives.NativeModule;

public final class ComputePipelineInfo {
   public final NativeModule Module;
   public int pushConstantBytes = 0;

   public ComputePipelineInfo(RenderDevice device, String path) {
      this.Module = WgslParser.parseSource(device.resourceLoader.loadText(path));
   }
}
