package dev.koth.visuals.mixin;

import dev.koth.visuals.module.impl.render.Freelook;
import dev.koth.visuals.render.freelook.FreelookCut;
import dev.koth.visuals.module.ModuleManager;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;
import dev.koth.visuals.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Camera.class})
public abstract class CameraFreelookMixin {
   @Shadow
   private Vec3d pos;
   @Shadow
   private float pitch;
   @Shadow
   private float yaw;
   @Shadow
   private boolean thirdPerson;
   @Shadow
   @Final
   private Vector3f horizontalPlane;
   @Unique
   @Nullable
   private Vec3d kothv$pivot;

   @Shadow
   protected abstract void setRotation(float amount, float pitch);

   @Shadow
   protected abstract void setPos(double x, double y, double z);

   @Inject(
      method = {"update(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;ZZF)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/Camera;setPos(DDD)V",
         shift = Shift.AFTER
      ), @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/Camera;setPos(Lnet/minecraft/util/math/Vec3d;)V",
         shift = Shift.AFTER
      )}
   )
   private void kothv$freelookPivot(World world, Entity entity, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo info) {
      this.kothv$pivot = this.pos;
   }

   @Inject(
      method = {"update(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;ZZF)V"},
      at = {@At("TAIL")}
   )
   private void kothv$freelook(World world, Entity entity, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo info) {
      Freelook freelook = ModuleManager.FREELOOK;
      MinecraftClient client = MinecraftClient.getInstance();
      Vec3d pivot = this.kothv$pivot;
      this.kothv$pivot = null;
      if (freelook.active() && pivot != null && entity == client.player && (Camera)(Object)this == client.gameRenderer.getCamera()) {
         Freelook.View view = freelook.view(pivot, this.pos, this.yaw, this.pitch);
         this.setRotation(view.yaw(), view.pitch());
         boolean throughWalls = freelook.through() && FreelookCut.available();
         double distance;
         if (throughWalls) {
            distance = freelook.afterWalls(view.distance(), view.distance());
         } else {
            double clearance = freelook.through()
               ? Freelook.throughFirstWall(world, entity, pivot, this.horizontalPlane, view.distance())
               : Freelook.clearance(world, entity, pivot, this.horizontalPlane, view.distance());
            distance = freelook.afterWalls(view.distance(), clearance);
         }

         Vec3d offset = view.offset();
         this.setPos(
            pivot.x - this.horizontalPlane.x() * distance + offset.x, pivot.y - this.horizontalPlane.y() * distance + offset.y, pivot.z - this.horizontalPlane.z() * distance + offset.z
         );
         if (throughWalls) {
            freelook.walls(entity, pivot, this.pos, distance, Freelook.clearance(world, entity, pivot, this.horizontalPlane, distance));
         } else {
            freelook.noWalls();
         }

         if (freelook.hidesBody()) {
            this.thirdPerson = false;
         }
      }
   }

   @Inject(
      method = {"getSubmersionType()Lnet/minecraft/block/enums/CameraSubmersionType;"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$freelookFog(CallbackInfoReturnable<CameraSubmersionType> cir) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (ModuleManager.FREELOOK.passesWalls() && client.gameRenderer != null && (Camera)(Object)this == client.gameRenderer.getCamera()) {
         cir.setReturnValue(Freelook.eyeFog(client.getCameraEntity()));
      }
   }
}
