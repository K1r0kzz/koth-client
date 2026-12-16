package dev.koth.engine.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.session.Session;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({MinecraftClient.class})
public interface AccessorMinecraftClient {
   @Mutable
   @Accessor("session")
   void koth$setSession(Session var1);

   @Invoker("doAttack")
   boolean kothDoAttack();

   @Accessor("attackCooldown")
   void kothSetAttackCooldown(int var1);

   @Accessor("attackCooldown")
   int kothGetAttackCooldown();
}
