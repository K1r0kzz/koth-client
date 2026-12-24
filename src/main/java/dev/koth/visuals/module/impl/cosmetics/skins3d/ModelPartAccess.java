package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.annotations.Nullable;

public interface ModelPartAccess {
   @Nullable
   VoxelModel.PartQuads kothv$voxels();

   void kothv$voxels(@Nullable VoxelModel.PartQuads partQuads);
}
