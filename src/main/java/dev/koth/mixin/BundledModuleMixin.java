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

import dev.koth.module.KothRuntimeModules;
import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.koth.engine.core.Module", remap = false)
abstract class BundledModuleMixin {
    @Unique private static final boolean koth$integratedRuntime = FabricLoader.getInstance().getModContainer("kothclient")
        .or(() -> FabricLoader.getInstance().getModContainer("kothengine"))
        .map(mod -> mod.getMetadata().containsCustomValue("kothclient:bundled_runtime")).orElse(false)
        // runClient loads engine as a separate mod, without the bundled_runtime marker of the release jar.
        || FabricLoader.getInstance().isDevelopmentEnvironment() && FabricLoader.getInstance().isModLoaded("kothengine");

    @Inject(method = "setEnabled(Z)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$excludeBundledModules(boolean enabled, CallbackInfo callback) {
        if (enabled && dev.koth.KothEdition.blocked(this)) { callback.cancel(); return; }
        if (!enabled || !koth$integratedRuntime) return;
        if (dev.koth.module.combat.KothPvpCrystalEvents.legacy(this) || dev.koth.module.combat.KothPvpCombat.legacy(this)) { callback.cancel(); return; }
        if (getClass().getName().equals("dev.koth.engine.categories.visuals.ShowHUD")
            || getClass().getPackageName().startsWith("dev.koth.engine.categories.bots") && !dev.koth.bots.BotSuite.allowed(this)) {
            callback.cancel();
            return;
        }
        try {
            Object page = getClass().getMethod("getPageType").invoke(this);
            if (page instanceof Enum<?> category && category.name().equals("BOTS") && !dev.koth.bots.BotSuite.allowed(this)) callback.cancel();
        } catch (ReflectiveOperationException error) {
            org.slf4j.LoggerFactory.getLogger("KOTH modules").debug("Could not read the module page", error);
        }
    }

    @Inject(method = "setEnabled(Z)V", at = @At("RETURN"), require = 0)
    private void koth$showModuleTransition(boolean enabled, CallbackInfo callback) {
        KothRuntimeModules.runtimeModuleReturned(this);
    }
}
