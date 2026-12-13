package dev.koth.mixin;

import com.mojang.authlib.GameProfile;
import dev.koth.combat.Port;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pvp ClientPlayerEntityMixin: BoolEvent (swing) and FloatEvent2 (rotation sent with movement packets). */
/*
 * priority 900: the HEAD rotation must be in place before kothcombat's sendMovementPackets HEAD (priority 1000), which
 * captures yaw/pitch and redirects the packet's getYaw/getPitch to the captured values.
 */
@Mixin(value = ClientPlayerEntity.class, priority = 900)
public abstract class ClientPlayerEntityMixin extends AbstractClientPlayerEntity {
    @Unique private float kothPort$yaw, kothPort$pitch;
    @Unique private boolean kothPort$changed;

    public ClientPlayerEntityMixin(ClientWorld world, GameProfile profile) { super(world, profile); }

    @Inject(method = "swingHand", at = @At("HEAD"), cancellable = true)
    private void kothPort$swing(Hand hand, CallbackInfo ci) {
        if (Port.swing(true)) ci.cancel();
        else if (Port.swing(false)) ci.cancel();
    }

    @Inject(method = "sendMovementPackets", at = @At("HEAD"))
    private void kothPort$motionPre(CallbackInfo ci) {
        kothPort$yaw = getYaw();
        kothPort$pitch = getPitch();
        var motion = Port.motionPre(kothPort$yaw, kothPort$pitch);
        kothPort$changed = Port.motionChanged(motion);
        if (kothPort$changed) { setYaw(motion.yaw); setPitch(motion.pitch); }
    }

    @Inject(method = "sendMovementPackets", at = @At("RETURN"))
    private void kothPort$motionPost(CallbackInfo ci) {
        Port.motionPost(kothPort$yaw, kothPort$pitch);
        if (kothPort$changed) { setYaw(kothPort$yaw); setPitch(kothPort$pitch); kothPort$changed = false; }
    }
}
