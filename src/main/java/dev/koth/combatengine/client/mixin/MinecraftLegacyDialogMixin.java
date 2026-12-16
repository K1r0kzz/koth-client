package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.platform.Platform;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin({MinecraftClient.class})
public abstract class MinecraftLegacyDialogMixin {
   @Redirect(
      method = {"<init>"},
      at = @At(
         value = "INVOKE",
         target = "Lorg/lwjgl/util/tinyfd/TinyFileDialogs;tinyfd_messageBox(Ljava/lang/CharSequence;Ljava/lang/CharSequence;Ljava/lang/CharSequence;Ljava/lang/CharSequence;Z)Z",
         remap = false
      ),
      require = 2,
      expect = 2,
      allow = 2
   )
   private static boolean kothc$legacyMessageBox(
      CharSequence title, CharSequence message, CharSequence dialogType, CharSequence iconType, boolean defaultButton
   ) {
      return Platform.DialogBridge.messageBox(title, message, dialogType, iconType, defaultButton);
   }
}
