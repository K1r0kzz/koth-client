package dev.koth.mixin;

import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Pvp MethodAccessor "syncSelectedSlot": sends the held slot to the server right away. */
@Mixin(ClientPlayerInteractionManager.class)
public interface InteractionManagerAccessor {
    @Invoker("syncSelectedSlot") void kothPort$syncSelectedSlot();
    @Invoker("sendSequencedPacket") void kothPort$sendSequencedPacket(net.minecraft.client.world.ClientWorld world, net.minecraft.client.network.SequencedPacketCreator creator);
}
