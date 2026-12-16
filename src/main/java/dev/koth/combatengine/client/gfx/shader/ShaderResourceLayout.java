package dev.koth.combatengine.client.gfx.shader;

import dev.koth.combatengine.client.gfx.shader.wgsl.WgslToGlsl;
import dev.koth.combatnative.natives.NativeModule;

public record ShaderResourceLayout(ResourceBindingKind[] bindingKinds, int[] bindingCounts) {
   public static ShaderResourceLayout reflect(NativeModule NativeModule) {
      return WgslToGlsl.reflectLayout(NativeModule.wgslSource());
   }
}
