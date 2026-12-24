package dev.koth.visuals.mixin;

import dev.koth.visuals.module.impl.cosmetics.skins3d.Skins3DRenderer;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.TextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({TextureManager.class})
public abstract class TextureManagerMixin {
   @Inject(
      method = {"reload(Lnet/minecraft/resource/ResourceReloader$Store;Ljava/util/concurrent/Executor;Lnet/minecraft/resource/ResourceReloader$Synchronizer;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"},
      at = {@At("RETURN")}
   )
   private void kothv$reload(CallbackInfoReturnable<CompletableFuture<Void>> cir) {
      ((CompletableFuture)cir.getReturnValue()).thenRun(() -> MinecraftClient.getInstance().execute(Skins3DRenderer::reloaded));
   }
}
