package dev.koth.mixin;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import dev.koth.module.combat.KothPvpCrystalEvents;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.koth.engine.core.ModuleRegistry", remap = false)
public abstract class PvpCrystalRenderMixin {
    @Inject(method = "dispatchRender3D", at = @At(value = "INVOKE",
        target = "Ldev/koth/engine/render/VertexBuilderUtils;updateDrawImmediate()V"))
    private static void koth$pvpDraw(CallbackInfo ci) { KothPvpCrystalEvents.render(); }
}
