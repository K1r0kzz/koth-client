package dev.koth.visuals.mixin;

import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({ClientPlayerEntity.class})
public interface ClientPlayerEntityHistoryMixin {
   @Accessor("lastXClient")
   double kothv$xLast();

   @Accessor("lastYClient")
   double kothv$yLast();

   @Accessor("lastZClient")
   double kothv$zLast();

   @Accessor("lastYawClient")
   float kothv$yRotLast();

   @Accessor("lastYawClient")
   void kothv$setYRotLast(float yRotLast);

   @Accessor("lastPitchClient")
   float kothv$xRotLast();

   @Accessor("lastPitchClient")
   void kothv$setXRotLast(float xRotLast);
}
