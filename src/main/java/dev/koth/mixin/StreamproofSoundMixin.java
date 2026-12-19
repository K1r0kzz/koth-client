package dev.koth.mixin;

import dev.koth.hud.KothCapture;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.sound.SoundSystem;
import net.minecraft.client.sound.TickableSoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Streamproof › mute client sounds: a stream records the game's audio, so KOTH's own sounds never start. */
@Mixin(SoundManager.class)
abstract class StreamproofSoundMixin {
    @Inject(method = "play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;",
        at = @At("HEAD"), cancellable = true)
    private void kothStreamproof$mute(SoundInstance sound, CallbackInfoReturnable<SoundSystem.PlayResult> callback) {
        if (KothCapture.muteClientSounds() && KothCapture.isClientSound(sound)) {
            callback.setReturnValue(SoundSystem.PlayResult.NOT_STARTED);
        }
    }

    @Inject(method = "play(Lnet/minecraft/client/sound/SoundInstance;I)V", at = @At("HEAD"), cancellable = true)
    private void kothStreamproof$muteDelayed(SoundInstance sound, int delay, CallbackInfo callback) {
        if (KothCapture.muteClientSounds() && KothCapture.isClientSound(sound)) callback.cancel();
    }

    @Inject(method = "playNextTick", at = @At("HEAD"), cancellable = true)
    private void kothStreamproof$muteNextTick(TickableSoundInstance sound, CallbackInfo callback) {
        if (KothCapture.muteClientSounds() && KothCapture.isClientSound(sound)) callback.cancel();
    }
}
