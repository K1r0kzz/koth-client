package dev.koth.mixin;

import dev.koth.module.visual.SusChunkGlass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sus Chunk Finder draws its finds as glass plates with blue stars (SusChunkGlass) instead of the flat red overlay. */
@Pseudo
@Mixin(targets = "dev.koth.engine.categories.donutsmp.SusChunkFinder", remap = false)
abstract class SusChunkGlassMixin {
    @Inject(method = "onRender3D(Ldev/koth/engine/render/QueueCommand;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$glass(CallbackInfo callback) {
        if (SusChunkGlass.active() && SusChunkGlass.render(this)) callback.cancel();
    }
}
