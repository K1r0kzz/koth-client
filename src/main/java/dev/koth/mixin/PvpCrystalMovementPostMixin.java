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
import net.minecraft.client.network.ClientPlayerEntity;
import dev.koth.client.KothClient;

import dev.koth.module.combat.KothPvpCameraState;
import dev.koth.module.combat.KothPvpCrystalEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Restore after the destination's priority-1000 shared rotation callback. */
@Mixin(value = ClientPlayerEntity.class, priority = 1100)
public abstract class PvpCrystalMovementPostMixin {
    @Inject(method = "sendMovementPackets", at = @At("RETURN"))
    private void koth$pvpPost(CallbackInfo ci) {
        KothPvpCrystalEvents.movementPost();
        ((KothPvpCameraState)this).koth$restorePvpCamera();
    }
}
