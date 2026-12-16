package dev.koth.combatengine.client.init;

import java.io.InputStream;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

public final class MixinPlugin implements IMixinConfigPlugin {
   public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
      return targetClassName.startsWith("net.minecraft.") || targetClassName.startsWith("com.mojang.") || isTargetAvailable(targetClassName);
   }

   private static boolean isTargetAvailable(String className) {
      try {
         boolean var2;
         try (InputStream stream = MixinService.getService().getResourceAsStream(className.replace('.', '/') + ".class")) {
            var2 = stream != null;
         }

         return var2;
      } catch (Throwable var6) {
         return false;
      }
   }

   public String getRefMapperConfig() {
      return null;
   }

   public List<String> getMixins() {
      return null;
   }

   public void onLoad(String mixinPackage) {
   }

   public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
   }

   public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
   }

   public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
   }
}
