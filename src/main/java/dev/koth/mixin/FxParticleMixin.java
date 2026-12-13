package dev.koth.mixin;

import dev.koth.client.KothVisuals;
import dev.koth.event.AddParticleEvent;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** KothVisuals ParticleManagerMixin: AddParticleEvent (Render Optimizer). */
@Mixin(ParticleManager.class)
public class FxParticleMixin {
    @Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
    private void kothFx$particle(Particle particle, CallbackInfo ci) {
        if (KothVisuals.eventBus.hasListeners(AddParticleEvent.class) && new AddParticleEvent().post()) ci.cancel();
    }
}
