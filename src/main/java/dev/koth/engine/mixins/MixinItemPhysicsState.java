package dev.koth.engine.mixins;

import dev.koth.engine.utils.visualfx.ItemPhysics;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin({ItemEntityRenderState.class})
public class MixinItemPhysicsState implements ItemPhysics.State {
   @Unique
   private ItemPhysics.Pose visuals$pose;

   @Override
   public ItemPhysics.Pose visuals$getPose() {
      return this.visuals$pose;
   }

   @Override
   public void visuals$setPose(ItemPhysics.Pose pose) {
      this.visuals$pose = pose;
   }
}
