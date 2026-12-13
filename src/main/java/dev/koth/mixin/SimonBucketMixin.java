package dev.koth.mixin;

import dev.koth.simon.rotation.RotationManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BucketItem;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * chat-v4 EventThreadBoundPreTick / EventThreadBoundPostTick: around the bucket's block ray trace (ItemBucket use ->
 * Item ray trace), on the client tick thread only. Here: around BucketItem.use, whose only rotation read is that ray.
 */
@Mixin(BucketItem.class)
public class SimonBucketMixin {
    @Inject(method = "use", at = @At("HEAD"))
    private void simon$threadBoundPreTick(World world, PlayerEntity user, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        if (world.isClient()) RotationManager.INSTANCE.onThreadBoundPreTick();
    }

    @Inject(method = "use", at = @At("RETURN"))
    private void simon$threadBoundPostTick(World world, PlayerEntity user, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        if (world.isClient()) RotationManager.INSTANCE.onThreadBoundPostTick();
    }
}
