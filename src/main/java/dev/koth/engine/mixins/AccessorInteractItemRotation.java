package dev.koth.engine.mixins;

import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({PlayerInteractItemC2SPacket.class})
public interface AccessorInteractItemRotation {
   @Mutable
   @Accessor("yaw")
   void koth$setYaw(float var1);

   @Mutable
   @Accessor("pitch")
   void koth$setPitch(float var1);
}
