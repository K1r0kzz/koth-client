package dev.koth.world;

import net.minecraft.block.BlockState;

public abstract class HitParticlePhysics {
    public void updateMotion(dev.koth.math.HitParticle particle, boolean physics) {
    }

    public boolean isPassable(BlockState state) {
        return state.isAir() || state.isReplaceable() || !state.getFluidState().isEmpty();
    }
}
