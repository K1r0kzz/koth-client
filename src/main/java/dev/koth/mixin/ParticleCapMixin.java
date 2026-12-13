package dev.koth.mixin;

import java.util.Map;
import java.util.Queue;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.ParticleRenderer;
import net.minecraft.client.particle.ParticleTextureSheet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Performance › Particle Cap: a new particle is dropped while that many are already alive. */
@Mixin(ParticleManager.class)
abstract class ParticleCapMixin {
    @Shadow @Final private Map<ParticleTextureSheet, ParticleRenderer<?>> particles;
    @Shadow @Final private Queue<Particle> newParticles;

    @Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
    private void koth$capParticles(Particle particle, CallbackInfo ci) {
        int cap = dev.koth.module.KothPerformance.particleCap();
        if (cap < 0) return;
        int alive = newParticles.size();
        for (var renderer : particles.values()) {
            alive += renderer.size();
            if (alive >= cap) { ci.cancel(); return; }
        }
        if (alive >= cap) ci.cancel();
    }
}
