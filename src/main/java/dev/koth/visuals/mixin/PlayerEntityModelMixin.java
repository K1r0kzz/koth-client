package dev.koth.visuals.mixin;

import dev.koth.visuals.module.impl.cosmetics.skins3d.PlayerModelAccess;
import dev.koth.visuals.module.impl.cosmetics.skins3d.Skins3DRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({PlayerEntityModel.class})
public abstract class PlayerEntityModelMixin implements PlayerModelAccess {
   @Unique
   private boolean kothv$body;
   @Unique
   private boolean kothv$slim;

   @Override
   public boolean kothv$body() {
      return this.kothv$body;
   }

   @Override
   public boolean kothv$slim() {
      return this.kothv$slim;
   }

   @Override
   public void kothv$body(boolean kothv$slim) {
      this.kothv$body = true;
      this.kothv$slim = kothv$slim;
   }

   @Inject(
      method = {"setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V"},
      at = {@At("TAIL")}
   )
   private void kothv$voxels(PlayerEntityRenderState state, CallbackInfo info) {
      PlayerEntityModel model = (PlayerEntityModel)(Object)this;
      Skins3DRenderer.shape(model, state);
      Skins3DRenderer.pose(model, state);
   }
}
