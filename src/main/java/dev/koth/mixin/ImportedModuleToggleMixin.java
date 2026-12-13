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

import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.koth.combatengine.client.modules.Module", remap = false)
abstract class ImportedModuleToggleMixin {
    @Inject(method = "setEnabled(Z)V", at = @At("HEAD"), cancellable = true)
    private void koth$limitBundledModules(boolean enabled, CallbackInfo callback) {
        if (!enabled || !FabricLoader.getInstance().isModLoaded("kothengine")) return;
        String name = getClass().getName();
        // The combat engine's modules run only when KOTH switches them (dev.koth.module.mace.EngineModule: Auto Mace, Mace Swap,
        // Shield Breaker, Auto Crystal, Auto Anchor, Displace, Pearl Catch, Speed, Timer, No Slow, Fast Stairs, Chest Stealer).
        if (dev.koth.module.mace.EngineModule.switching()) return;
        if (!name.equals("dev.koth.combatengine.client.modules.impl.render.TargetESP")) {
            callback.cancel();
        }
    }
}
