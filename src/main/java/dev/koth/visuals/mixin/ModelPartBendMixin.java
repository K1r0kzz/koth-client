package dev.koth.visuals.mixin;

import dev.koth.visuals.pose.BendableModelPart;
import dev.koth.visuals.pose.LimbBender;
import java.util.List;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ModelPart.class})
public abstract class ModelPartBendMixin implements BendableModelPart {
   @Shadow
   @Final
   private List<Cuboid> cuboids;
   @Unique
   private float kothv$bend;
   @Unique
   private float kothv$bendDirection;

   @Override
   public float kothv$bend() {
      return this.kothv$bend;
   }

   @Override
   public float kothv$bendDirection() {
      return this.kothv$bendDirection;
   }

   @Override
   public void kothv$bend(float kothv$bend, float kothv$bendDirection) {
      this.kothv$bend = kothv$bend;
      this.kothv$bendDirection = kothv$bendDirection;
   }

   @Inject(
      method = {"resetTransform()V"},
      at = {@At("TAIL")}
   )
   private void kothv$straighten(CallbackInfo info) {
      this.kothv$bend = 0.0F;
   }

   @Inject(
      method = {"render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;III)V"},
      at = {@At("HEAD")}
   )
   private void kothv$bendBegin(MatrixStack matrices, VertexConsumer vertexConsumer, int light, int overlay, int color, CallbackInfo info) {
      if (this.kothv$bend != 0.0F) {
         LimbBender.begin(this, this.cuboids, this.kothv$bend, this.kothv$bendDirection);
      }
   }

   @Inject(
      method = {"render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;III)V"},
      at = {@At("RETURN")}
   )
   private void kothv$bendEnd(MatrixStack matrices, VertexConsumer vertexConsumer, int light, int overlay, int color, CallbackInfo info) {
      if (this.kothv$bend != 0.0F) {
         LimbBender.end(this);
      }
   }
}
