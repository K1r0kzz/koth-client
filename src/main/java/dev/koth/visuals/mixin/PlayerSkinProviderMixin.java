package dev.koth.visuals.mixin;

import com.mojang.authlib.GameProfile;
import dev.koth.visuals.client.nickhider.NickHiderManager;
import java.util.function.Supplier;
import net.minecraft.client.texture.PlayerSkinProvider;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({PlayerSkinProvider.class})
public abstract class PlayerSkinProviderMixin {
   @Inject(
      method = {"supplySkinTextures(Lcom/mojang/authlib/GameProfile;Z)Ljava/util/function/Supplier;"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void kothv$hideSkin(GameProfile profile, boolean requireSecure, CallbackInfoReturnable<Supplier<SkinTextures>> cir) {
      Supplier returnValue = cir.getReturnValue();
      cir.setReturnValue((Supplier<SkinTextures>)() -> NickHiderManager.hideSkin(profile) ? DefaultSkinHelper.getSkinTextures(profile) : (SkinTextures)returnValue.get());
   }
}
