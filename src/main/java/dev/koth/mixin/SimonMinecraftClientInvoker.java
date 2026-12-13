package dev.koth.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** chat-v4 Minecraft.S(): rightClickMouse (Yarn doItemUse). */
@Mixin(MinecraftClient.class)
public interface SimonMinecraftClientInvoker {
    @Invoker("doItemUse")
    void simon$doItemUse();
}
