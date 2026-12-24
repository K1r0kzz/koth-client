package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({EntityRenderManager.class})
public abstract class EntityRenderDispatcherNameTagMixin {
   @Inject(
      method = {"getAndUpdateRenderState(Lnet/minecraft/entity/Entity;F)Lnet/minecraft/client/render/entity/state/EntityRenderState;"},
      at = {@At("RETURN")}
   )
   private void kothv$nameTag(Entity entity, float partialTick, CallbackInfoReturnable<EntityRenderState> cir) {
      ClientBridge.rolesPrefixDecorate(entity, cir.getReturnValue());
      ClientBridge.nameTagsExtract(entity, cir.getReturnValue());
   }
}
