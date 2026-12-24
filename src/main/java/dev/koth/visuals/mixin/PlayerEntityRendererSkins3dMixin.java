package dev.koth.visuals.mixin;

import dev.koth.visuals.module.impl.cosmetics.skins3d.PlayerModelAccess;
import dev.koth.visuals.module.impl.cosmetics.skins3d.SkinMotion;
import dev.koth.visuals.module.impl.cosmetics.skins3d.Skins3DRenderer;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory.Context;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({PlayerEntityRenderer.class})
public abstract class PlayerEntityRendererSkins3dMixin {
   @Inject(
      method = {"<init>"},
      at = {@At("TAIL")}
   )
   private void kothv$body(Context context, boolean slim, CallbackInfo info) {
      EntityModel model = ((PlayerEntityRenderer)(Object)this).getModel();
      ((PlayerModelAccess)model).kothv$body(slim);
      Skins3DRenderer.equipment(context.getEquipmentModelLoader());
   }

   @Inject(
      method = {"updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V"},
      at = {@At("TAIL")}
   )
   private void kothv$height(PlayerLikeEntity playerLikeEntity, PlayerEntityRenderState playerEntityRenderState, float tickDelta, CallbackInfo info) {
      Skins3DRenderer.size(playerLikeEntity, playerEntityRenderState);
      Skins3DRenderer.hideArmor(playerLikeEntity, playerEntityRenderState);
      SkinMotion.extract(playerLikeEntity, playerEntityRenderState);
   }

   @Inject(
      method = {"renderArm(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;Lnet/minecraft/client/model/ModelPart;Z)V"},
      at = {@At("HEAD")}
   )
   private void kothv$hand(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light, Identifier id, ModelPart modelPart, boolean sleeveVisible, CallbackInfo info) {
      Skins3DRenderer.hand((PlayerEntityModel)((PlayerEntityRenderer)(Object)this).getModel(), id, modelPart);
   }

   @Inject(
      method = {"renderArm(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;Lnet/minecraft/client/model/ModelPart;Z)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/model/ModelPart;resetTransform()V",
         shift = Shift.AFTER
      )}
   )
   private void kothv$pawPose(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light, Identifier id, ModelPart modelPart, boolean sleeveVisible, CallbackInfo info) {
      Skins3DRenderer.handPose(modelPart);
   }
}
