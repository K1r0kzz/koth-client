package dev.koth.visuals.mixin;

import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({ClientWorld.class})
public interface ClientWorldSkyFlashInvoker {
   @Invoker("getLightningTicksLeft")
   int kothv$skyFlashTime();
}
