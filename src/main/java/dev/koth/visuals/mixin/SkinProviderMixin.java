package dev.koth.visuals.mixin;

import com.google.common.cache.LoadingCache;
import dev.koth.visuals.client.nickhider.NickHiderManager;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.client.texture.PlayerSkinCache;
import net.minecraft.client.texture.PlayerSkinCache.Entry;
import net.minecraft.component.type.ProfileComponent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({PlayerSkinCache.class})
public abstract class SkinProviderMixin {
   @Shadow
   @Final
   private LoadingCache<ProfileComponent, Entry> immediateCache;

   @Inject(
      method = {"getFuture(Lnet/minecraft/component/type/ProfileComponent;)Ljava/util/concurrent/CompletableFuture;"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$hideHead(ProfileComponent profileComponent, CallbackInfoReturnable<CompletableFuture<Optional<Entry>>> cir) {
      if (NickHiderManager.hideSkin(profileComponent)) {
         cir.setReturnValue(CompletableFuture.completedFuture(Optional.of(this.immediateCache.getUnchecked(profileComponent))));
      }
   }

   @Inject(
      method = {"getSupplier(Lnet/minecraft/component/type/ProfileComponent;)Ljava/util/function/Supplier;"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void kothv$hideGlyph(ProfileComponent profileComponent, CallbackInfoReturnable<Supplier<Entry>> cir) {
      Supplier returnValue = cir.getReturnValue();
      cir.setReturnValue((Supplier<Entry>)() -> NickHiderManager.hideSkin(profileComponent) ? this.immediateCache.getUnchecked(profileComponent) : (Entry)returnValue.get());
   }
}
