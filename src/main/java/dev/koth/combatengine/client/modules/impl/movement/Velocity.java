package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import dev.koth.combatengine.client.utils.interaction.EntityInteractions;
import dev.koth.combatengine.client.utils.network.VelocityPackets;
import java.util.Optional;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.util.math.Vec3d;

public class Velocity extends Module {
   private static final CharSequence CANCEL_MODE = CatalogText.literal("Cancel");
   private static final CharSequence EXPLOSION_SOURCE = CatalogText.literal("Explosions");
   private static final CharSequence HIT_SOURCE = CatalogText.literal("Hits");
   private static final CharSequence MINEMEN_CLUB_MODE = CatalogText.literal("MinemenClub");
   private static ChoiceSetting mode;
   private static FloatSetting amount;
   private static MultiChoiceSetting sources;
   private boolean explosionKnockbackPending;

   public Velocity() {
      super(new ModuleInfo(CatalogText.literal("Velocity"), CatalogText.literal("Modifies knockback received"), ModuleCategory.MOVEMENT, false));
   }

   public static void appendBootstrapSettings(Velocity Module) {
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, amount);
      CatalogSettings.append(Module, sources);
   }

   public static void assignBootstrapSettings(Velocity Module, FloatSetting preparedAmount, ChoiceSetting preparedMode, MultiChoiceSetting preparedSources) {
      amount = preparedAmount;
      mode = preparedMode;
      sources = preparedSources;
   }

   @Override
   public void postInitialize() {
      this.explosionKnockbackPending = false;
      amount.setVisibilityPredicate(ignored -> mode.isSelected(CANCEL_MODE));
   }

   @Subscribe
   public void onVelocityPacket(PacketReceiveEvent event) {
      if (!this.isOutsideWorld()) {
         if (event.getPacket() instanceof EntityVelocityUpdateS2CPacket velocity) {
            if (client.player != null && VelocityPackets.entityId(velocity) == client.player.getId()) {
               boolean followsExplosion = this.explosionKnockbackPending && sources.isSelected(EXPLOSION_SOURCE);
               this.explosionKnockbackPending = false;
               if (followsExplosion && !sources.isSelected(HIT_SOURCE)) {
                  if (mode.isSelected(CANCEL_MODE)) {
                     event.cancel();
                  }
               } else if (sources.isSelected(HIT_SOURCE)) {
                  if (mode.isSelected(CANCEL_MODE)) {
                     if (amount.getValue() == 1.0F) {
                        return;
                     }

                     float scale = amount.getValue();
                     if (scale == 0.0F) {
                        event.cancel();
                     } else {
                        Vec3d motion = VelocityPackets.velocity(velocity);
                        event.cancel();
                        client.player.setVelocity(motion.x * scale, motion.y * scale, motion.z * scale);
                     }
                  } else if (mode.isSelected(MINEMEN_CLUB_MODE) && client.player.hurtTime == 7) {
                     EntityInteractions.setVelocityX(client.player.getVelocity().getX() * 0.25);
                     EntityInteractions.setVelocityY(-0.0535F);
                     EntityInteractions.setVelocityZ(client.player.getVelocity().getZ() * 0.25);
                  }
               }
            }
         }
      }
   }

   @Subscribe
   public void onExplosionPacket(PacketReceiveEvent event) {
      if (!this.isOutsideWorld()) {
         if (event.getPacket() instanceof ExplosionS2CPacket explosion) {
            if (client.player != null) {
               if (sources.isSelected(EXPLOSION_SOURCE)) {
                  if (mode.isSelected(CANCEL_MODE)) {
                     if (amount.getValue() != 1.0F) {
                        Optional<Vec3d> knockback = explosion.playerKnockback();
                        if (!knockback.isEmpty()) {
                           float scale = amount.getValue();
                           event.cancel();
                           if (scale == 0.0F) {
                              this.explosionKnockbackPending = true;
                           } else {
                              Vec3d motion = knockback.get();
                              Vec3d scaledMotion = new Vec3d(motion.x * scale, motion.y * scale, motion.z * scale);
                              client.player.addVelocityInternal(scaledMotion);
                              this.explosionKnockbackPending = true;
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Override
   public void onEnable() {
      super.onEnable();
      this.explosionKnockbackPending = false;
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.explosionKnockbackPending = false;
   }
}
