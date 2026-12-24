package dev.koth.visuals.mixin;

import dev.koth.visuals.pose.LimbBender;
import dev.koth.visuals.module.impl.cosmetics.skins3d.ModelPartAccess;
import dev.koth.visuals.module.impl.cosmetics.skins3d.Skins3DRenderer;
import dev.koth.visuals.module.impl.cosmetics.skins3d.VoxelModel;
import java.util.List;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack.Entry;
import dev.koth.visuals.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ModelPart.class})
public abstract class ModelPartMixin implements ModelPartAccess {
   @Shadow
   @Final
   private List<Cuboid> cuboids;
   @Unique
   @Nullable
   private VoxelModel.PartQuads kothv$voxels;

   @Nullable
   @Override
   public VoxelModel.PartQuads kothv$voxels() {
      return this.kothv$voxels;
   }

   @Override
   public void kothv$voxels(@Nullable VoxelModel.PartQuads kothv$voxels) {
      this.kothv$voxels = kothv$voxels;
   }

   @Inject(
      method = {"renderCuboids(Lnet/minecraft/client/util/math/MatrixStack$Entry;Lnet/minecraft/client/render/VertexConsumer;III)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$compile(Entry entry, VertexConsumer vertexConsumer, int light, int overlay, int color, CallbackInfo info) {
      VoxelModel.PartQuads kothv$voxels = this.kothv$voxels;
      if (kothv$voxels != null) {
         if (!Float.isNaN(kothv$voxels.joint)) {
            LimbBender.retarget(kothv$voxels.joint);
         }

         Skins3DRenderer.paint(kothv$voxels, entry, vertexConsumer, light, overlay, color);
         info.cancel();
      } else if (LimbBender.active()) {
         LimbBender.compile(this.cuboids, entry, vertexConsumer, light, overlay, color);
         info.cancel();
      }
   }
}
