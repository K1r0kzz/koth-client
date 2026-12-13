package dev.koth.module.combat.silentaura;

import dev.koth.module.combat.SilentAura;
import dev.koth.simon.rotation.AdaptiveRotationController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;

/** chat-v4 gg.simon.module.combat.silentaura.SilentAuraRotationController: log-normal aim speed. */
public class SilentAuraRotationController extends AdaptiveRotationController {
   private final SilentAura silentAura;

   @Override
   public float getSpeed() {
      double meanLog = 0.65;
      double stdDevLog = 0.25;
      double uniform1 = Math.random();
      double uniform2 = Math.random();
      if (uniform1 < 1.0E-4) {
         uniform1 = 1.0E-4;
      }

      double gaussian = Math.sqrt(-2.0 * Math.log(uniform1)) * Math.cos((Math.PI * 2) * uniform2);
      double multiplier = Math.exp(meanLog + stdDevLog * gaussian);
      multiplier = Math.max(1.4, Math.min(3.0, multiplier));
      double reach = this.silentAura.getAimSpeed() * multiplier;
      LivingEntity target = this.silentAura.getTarget();
      double distance;
      ClientPlayerEntity player;
      if (this.silentAura.getRotationClaim().isOwnedBy(this.silentAura)
         && (player = MinecraftClient.getInstance().player) != null
         && target != null
         && (distance = Math.sqrt(player.squaredDistanceTo(target.getX(), target.getY(), target.getZ()))) < 0.8) {
         double distanceFactor = distance / 0.8;
         reach *= distanceFactor;
      }

      return (float)reach;
   }

   public SilentAuraRotationController(SilentAura owner) {
      this.silentAura = owner;
   }
}
