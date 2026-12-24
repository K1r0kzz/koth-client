package dev.koth.visuals.mixin;

import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({LivingEntity.class})
public interface LivingEntityInvokerMixin {
   @Invoker("getHandSwingDuration")
   int kothv$swingDuration();
}
