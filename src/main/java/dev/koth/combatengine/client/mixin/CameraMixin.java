package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.modules.impl.render.Freecam;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Camera.class})
public abstract class CameraMixin {
   @Shadow
   protected abstract void setPos(Vec3d var1);

   @Shadow
   protected abstract void setRotation(float var1, float var2);

   @Inject(
      method = {"update"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void onUpdateReturn(World world, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickProgress, CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled
         && world != null
         && focusedEntity != null
         && MinecraftAccess.CLIENT.player != null
         && KothCombatClient.ModuleManager != null) {
         Freecam freecam = (Freecam)KothCombatClient.ModuleManager.findFeature(Freecam.class);
         if (freecam != null && freecam.isEnabled()) {
            Vec3d position = freecam.getCameraPosition();
            if (position == null) {
               return;
            }

            this.setRotation(freecam.getCameraYaw(), freecam.getCameraPitch());
            this.setPos(position);
         }
      }
   }
}
