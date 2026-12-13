package dev.koth.mixin;

import dev.koth.client.KothVisuals;
import dev.koth.event.FullBrightEvent;
import dev.koth.event.HealthIndicatorEvent;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** KothVisuals EntityRendererMixin: HealthIndicatorEvent on name tags and the entity sky-light FullBrightEvent. */
@Mixin(EntityRenderer.class)
public class FxEntityRendererMixin<T extends Entity, S extends EntityRenderState> {
    @Inject(method = "getSkyLight", at = @At("RETURN"), cancellable = true)
    private void kothFx$skyLight(T entity, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (KothVisuals.eventBus.hasListeners(FullBrightEvent.class) && new FullBrightEvent().post()) cir.setReturnValue(15);
    }

    @Inject(method = "updateRenderState", at = @At("RETURN"))
    private void kothFx$healthTag(T entity, S state, float tickDelta, CallbackInfo ci) {
        if (state.displayName == null || !KothVisuals.eventBus.hasListeners(HealthIndicatorEvent.class)) return;
        if (!(entity instanceof PlayerEntity player) || !entity.isAlive()) return;
        HealthIndicatorEvent event = new HealthIndicatorEvent(player, "");
        if (event.post()) state.displayName = Text.of(state.displayName.getString() + event.getSuffix());
    }
}
