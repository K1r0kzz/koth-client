package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.koth.visuals.player.hand.HandStudio;
import dev.koth.visuals.player.hand.HandTrailRenderer;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({HeldItemRenderer.class})
public abstract class HeldItemRendererHandMovementMixin {
   private static final String RENDER_ARM_WITH_ITEM = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderArmWithItem(Lnet/minecraft/client/player/AbstractClientPlayer;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V";
   private static final String SWING_ARM = "Lnet/minecraft/client/renderer/ItemInHandRenderer;swingArm(FLcom/mojang/blaze3d/vertex/PoseStack;ILnet/minecraft/world/entity/HumanoidArm;)V";
   private static final String RENDER_PLAYER_ARM = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderPlayerArm(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IFFLnet/minecraft/world/entity/HumanoidArm;)V";
   private static final String ROTATION_DEGREES = "Lcom/mojang/math/Axis;rotationDegrees(F)Lorg/joml/Quaternionf;";
   private static final String ITEM_SWAP_SCALE = "Lnet/minecraft/client/player/LocalPlayer;getItemSwapScale(F)F";
   private static final String INSTANT_REPLACE = "Lnet/minecraft/client/renderer/ItemInHandRenderer;shouldInstantlyReplaceVisibleItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z";
   @Shadow
   @Final
   private EntityRenderManager entityRenderDispatcher;

   @Inject(
      method = {"renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V"},
      at = {@At("HEAD")}
   )
   private void kothv$handsBegin(float tickDelta, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, ClientPlayerEntity player, int light, CallbackInfo info) {
      ClientBridge.handMovementBeginHands(matrices, tickDelta, player);
      HandTrailRenderer.beginHands(light, HandStudio.measuring());
   }

   @ModifyArg(
      method = {"renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/util/math/RotationAxis;rotationDegrees(F)Lorg/joml/Quaternionf;",
         ordinal = 0
      )
   )
   private float kothv$swayPitch(float pitchDegrees) {
      return ClientBridge.handMovementSwayPitch(pitchDegrees);
   }

   @ModifyArg(
      method = {"renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/util/math/RotationAxis;rotationDegrees(F)Lorg/joml/Quaternionf;",
         ordinal = 1
      )
   )
   private float kothv$swayYaw(float yawDegrees) {
      return ClientBridge.handMovementSwayYaw(yawDegrees);
   }

   @WrapOperation(
      method = {"renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"
      )}
   )
   private void kothv$hand(
      HeldItemRenderer heldItemRenderer,
      AbstractClientPlayerEntity player,
      float tickDelta,
      float pitch,
      Hand hand,
      float swingProgress,
      ItemStack stack,
      float equipProgress,
      MatrixStack matrices,
      OrderedRenderCommandQueue root,
      int light,
      Operation<Void> operation
   ) {
      ItemStack heldStack = stack;
      float heldEquipProgress = equipProgress;
      ItemStack overrideStack = ClientBridge.handMovementPreview(hand);
      if (overrideStack != null) {
         heldStack = overrideStack;
         heldEquipProgress = 0.0F;
      }

      if (hand == Hand.MAIN_HAND && HandStudio.measuring()) {
         heldEquipProgress = ClientBridge.handMovementStudioLowered(heldStack);
      }

      if (hand == Hand.MAIN_HAND) {
         ClientBridge.handMovementTraceLowered(heldEquipProgress);
      }

      if (!heldStack.isEmpty() || ClientBridge.handMovementEmptyHandShown()) {
         heldEquipProgress = ClientBridge.handMovementEquip(hand, heldEquipProgress);
         Arm mainArm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
         int armSide = mainArm == Arm.RIGHT ? 1 : -1;
         matrices.push();
         ClientBridge.handMovementPlace(matrices, hand, armSide);
         OrderedRenderCommandQueue handQueue = HandTrailRenderer.collector(hand, root);

         try {
            if (!ClientBridge.firstPersonSwordRender(player, hand, heldStack, swingProgress, heldEquipProgress, tickDelta, matrices, handQueue, light, this.entityRenderDispatcher)) {
               operation.call(new Object[]{heldItemRenderer, player, tickDelta, pitch, hand, swingProgress, heldStack, heldEquipProgress, matrices, handQueue, light});
            }
         } finally {
            HandTrailRenderer.endHand();
            matrices.pop();
         }
      }
   }

   @WrapOperation(
      method = {"renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/item/HeldItemRenderer;swingArm(FLnet/minecraft/client/util/math/MatrixStack;ILnet/minecraft/util/Arm;)V"
      )}
   )
   private void kothv$swing(HeldItemRenderer heldItemRenderer, float swingProgress, MatrixStack matrices, int armSide, Arm arm, Operation<Void> operation, @Local(argsOnly = true) Hand hand) {
      if (!ClientBridge.handMovementSwingItem(matrices, hand, armSide)) {
         operation.call(new Object[]{heldItemRenderer, swingProgress, matrices, armSide, arm});
      }
   }

   @WrapOperation(
      method = {"renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderArmHoldingItem(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;IFFLnet/minecraft/util/Arm;)V"
      )}
   )
   private void kothv$arm(
      HeldItemRenderer heldItemRenderer,
      MatrixStack matrices,
      OrderedRenderCommandQueue queue,
      int light,
      float equipProgress,
      float swingProgress,
      Arm arm,
      Operation<Void> operation,
      @Local(argsOnly = true) Hand hand
   ) {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      if (ClientBridge.handMovementSwingsOwned() && player != null) {
         boolean rightArm = arm == Arm.RIGHT;
         ClientBridge.handMovementArmPose(matrices, hand, rightArm ? 1 : -1, equipProgress);
         PlayerEntityRenderer playerRenderer = this.entityRenderDispatcher.getPlayerRenderer(player);
         Identifier id = player.getSkin().body().texturePath();
         if (rightArm) {
            playerRenderer.renderRightArm(matrices, queue, light, id, player.isModelPartVisible(PlayerModelPart.RIGHT_SLEEVE));
         } else {
            playerRenderer.renderLeftArm(matrices, queue, light, id, player.isModelPartVisible(PlayerModelPart.LEFT_SLEEVE));
         }
      } else {
         operation.call(new Object[]{heldItemRenderer, matrices, queue, light, equipProgress, swingProgress, arm});
      }
   }

   @WrapOperation(
      method = {"updateHeldItems()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/network/ClientPlayerEntity;getHandEquippingProgress(F)F"
      )}
   )
   private float kothv$cooldownDip(ClientPlayerEntity player, float tickDelta, Operation<Float> operation) {
      return ClientBridge.handMovementCooldownDip() ? operation.call(new Object[]{player, tickDelta}) : 1.0F;
   }

   @WrapOperation(
      method = {"updateHeldItems()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/item/HeldItemRenderer;shouldSkipHandAnimationOnSwap(Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;)Z"
      )}
   )
   private boolean kothv$instantSwitch(HeldItemRenderer heldItemRenderer, ItemStack previousStack, ItemStack currentStack, Operation<Boolean> operation) {
      return ClientBridge.handMovementInstantSwitch() || operation.call(new Object[]{heldItemRenderer, previousStack, currentStack});
   }
}
