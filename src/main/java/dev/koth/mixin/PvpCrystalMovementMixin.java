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

import dev.koth.module.combat.KothPvpCrystalEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientPlayerEntity.class, priority = 900)
public abstract class PvpCrystalMovementMixin implements dev.koth.module.combat.KothPvpCameraState {
    @Unique private float koth$pvpCameraPitch;
    @Unique private boolean koth$pvpChanged;
    @Inject(method = "sendMovementPackets", at = @At("HEAD"))
    private void koth$pvpPre(CallbackInfo ci) {
        koth$pvpChanged = false;
        var player = (ClientPlayerEntity)(Object)this;
        float pitch = KothPvpCrystalEvents.movementPre(player.getYaw(), player.getPitch());
        if (Float.isFinite(pitch)) {
            koth$pvpCameraPitch = player.getPitch();
            player.setPitch(pitch);
            koth$pvpChanged = true;
        }
    }
    @Override
    public void koth$restorePvpCamera() {
        if (koth$pvpChanged) {
            ((ClientPlayerEntity)(Object)this).setPitch(koth$pvpCameraPitch);
            koth$pvpChanged = false;
        }
    }
}
