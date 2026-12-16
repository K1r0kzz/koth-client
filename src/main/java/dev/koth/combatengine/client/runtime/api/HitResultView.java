package dev.koth.combatengine.client.runtime.api;

import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

public class HitResultView {
   private final HitResult hit;

   public HitResultView(HitResult hit) {
      this.hit = hit;
   }

   public String getType() {
      return this.hit.getType().name();
   }

   public Vector3View getPosition() {
      return new Vector3View(this.hit.getPos());
   }

   public Vector3iView getBlockPosition() {
      return this.hit instanceof BlockHitResult block ? new Vector3iView(block.getBlockPos()) : null;
   }

   public EntityView getEntity() {
      return this.hit instanceof EntityHitResult entity ? new EntityView(entity.getEntity()) : null;
   }
}
