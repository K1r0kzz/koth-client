package dev.koth.combatengine.client.mixin.accessor;

import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({PlayerEntity.class})
public interface PlayerEntityAccessor {
   @Invoker("isSpaceAroundPlayerEmpty")
   boolean invokeIsSpaceAroundPlayerEmpty(double var1, double var3, double var5);
}
