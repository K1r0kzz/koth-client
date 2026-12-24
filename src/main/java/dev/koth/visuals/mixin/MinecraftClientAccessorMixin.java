package dev.koth.visuals.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({MinecraftClient.class})
public interface MinecraftClientAccessorMixin {
   @Invoker("doAttack")
   boolean kothv$startAttack();

   @Accessor("attackCooldown")
   int kothv$missTime();
}
