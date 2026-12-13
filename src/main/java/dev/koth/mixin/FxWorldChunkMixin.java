package dev.koth.mixin;

import dev.koth.client.KothVisuals;
import dev.koth.event.BlockStateUpdateEvent;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** KothVisuals WorldChunkMixin: BlockStateUpdateEvent on the client (Ore Simulation). */
@Mixin(WorldChunk.class)
public class FxWorldChunkMixin {
    @Shadow @Final World world;

    @Inject(method = "setBlockState", at = @At("TAIL"))
    private void kothFx$blockState(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir) {
        if (this.world.isClient() && KothVisuals.eventBus.hasListeners(BlockStateUpdateEvent.class)) new BlockStateUpdateEvent(pos, state).post();
    }
}
