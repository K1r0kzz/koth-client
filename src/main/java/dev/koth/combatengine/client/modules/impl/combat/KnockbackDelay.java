package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.interaction.EntityAttackEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.utils.network.VelocityPackets;
import dev.koth.combatengine.client.utils.strings.Concat;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedDeque;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ChatMessageC2SPacket;
import net.minecraft.network.packet.c2s.play.CommandExecutionC2SPacket;
import net.minecraft.network.packet.s2c.common.DisconnectS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.HealthUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;

public class KnockbackDelay extends Module {
   private static final CharSequence rangeSeparator = CatalogText.literal("-");
   private static final CharSequence groundDelayOption = CatalogText.literal("ms");
   private static final CharSequence holdingSuffix = CatalogText.literal("Holding");
   private static final CharSequence chanceOption = CatalogText.literal("%");
   private static IntSetting chance;
   private static FloatRangeSetting airDelay;
   private static FloatRangeSetting groundDelay;
   private Queue<DelayedKnockbackPacket> delayedPackets;
   private boolean delayActive;
   private float delayMillis;
   private int trackedEntityId;
   private static String airDelayTooltip;
   private static String groundDelayTooltip;

   public KnockbackDelay() {
      super(new ModuleInfo(CatalogText.literal("Knockback Delay"), CatalogText.literal("Delays incoming knockback packets"), ModuleCategory.COMBAT));
   }

   @Override
   public void postInitialize() {
      this.delayedPackets = new ConcurrentLinkedDeque<>();
      this.trackedEntityId = -1;
      if (airDelayTooltip == null) {
         airDelayTooltip = "Timing";
      }

      airDelay.tooltip(airDelayTooltip);
      if (groundDelayTooltip == null) {
         groundDelayTooltip = "Timing";
      }

      groundDelay.tooltip(groundDelayTooltip);
   }

   @Override
   public CharSequence getSuffix() {
      if (this.delayActive) {
         return holdingSuffix;
      } else {
         boolean airborne = client.player != null && !client.player.isOnGround();
         FloatRangeSetting range = airborne ? airDelay : groundDelay;
         return Concat.sequences(Concat.integer((int)range.getLower()), rangeSeparator, Concat.integer((int)range.getUpper()), groundDelayOption);
      }
   }

   @Override
   public void onEnable() {
      this.delayedPackets.clear();
      this.delayActive = false;
      this.delayMillis = 0.0F;
      this.trackedEntityId = -1;
      super.onEnable();
   }

   @Override
   public void onDisable() {
      this.flushKnockbackPackets();
      this.resetDelayState();
      super.onDisable();
   }

   private void resetDelayState() {
      this.delayedPackets.clear();
      this.delayActive = false;
      this.delayMillis = 0.0F;
      this.trackedEntityId = -1;
   }

   @Subscribe
   private void onAttack(EntityAttackEvent.Pre event) {
      if (!this.isOutsideWorld() && event.getTarget() != null) {
         this.trackedEntityId = event.getTarget().getId();
      }
   }

   @Subscribe
   private void onClientTick(ClientTickEvent event) {
      if (this.delayActive) {
         if (this.isTrackedTargetInvalid()) {
            this.flushKnockbackPackets();
            this.trackedEntityId = -1;
         } else {
            DelayedKnockbackPacket first = this.delayedPackets.peek();
            if (first == null) {
               this.delayActive = false;
               this.delayMillis = 0.0F;
            } else {
               if ((float)(System.currentTimeMillis() - first.queuedAtMillis) >= this.delayMillis) {
                  this.flushKnockbackPackets();
               }
            }
         }
      }
   }

   private boolean isTrackedTargetInvalid() {
      if (this.trackedEntityId == -1) {
         return false;
      } else if (client.world == null) {
         return true;
      } else {
         Entity target = client.world.getEntityById(this.trackedEntityId);
         if (target == null || !target.isAlive() || target.isRemoved()) {
            return true;
         } else if (target instanceof LivingEntity living) {
            return living.getHealth() <= 0.0F ? true : !TargetSelection.isValidTarget(living);
         } else {
            return false;
         }
      }
   }

   @Subscribe
   private void onPacketReceive(PacketReceiveEvent event) {
      if (!this.isOutsideWorld() && !MinecraftRenderState.isConnectedToLocalServer(client)) {
         Packet<?> packet = event.getPacket();
         if (packet != null) {
            if (!(packet instanceof ChatMessageC2SPacket) && !(packet instanceof GameMessageS2CPacket) && !(packet instanceof CommandExecutionC2SPacket)) {
               if (!(packet instanceof PlayerPositionLookS2CPacket) && !(packet instanceof DisconnectS2CPacket)) {
                  if (packet instanceof HealthUpdateS2CPacket health && health.getHealth() <= 0.0F) {
                     this.flushKnockbackPackets();
                  } else {
                     boolean targetRemoved = false;
                     if (packet instanceof EntitiesDestroyS2CPacket removed
                        && this.trackedEntityId != -1
                        && removed.getEntityIds().contains(this.trackedEntityId)) {
                        this.trackedEntityId = -1;
                        targetRemoved = true;
                     }

                     if (!this.delayActive && this.isPlayerKnockback(packet) && this.passesChance()) {
                        this.delayActive = true;
                        this.delayMillis = this.sampleDelayMillis();
                     }

                     if (this.delayActive) {
                        this.delayedPackets.add(new DelayedKnockbackPacket(packet, System.currentTimeMillis()));
                        event.cancel();
                        if (targetRemoved) {
                           this.flushKnockbackPackets();
                        } else {
                           DelayedKnockbackPacket first = this.delayedPackets.peek();
                           if (first != null && (float)(System.currentTimeMillis() - first.queuedAtMillis) >= this.delayMillis) {
                              this.flushKnockbackPackets();
                           }
                        }
                     }
                  }
               } else {
                  this.flushKnockbackPackets();
               }
            }
         }
      }
   }

   private boolean passesChance() {
      int percent = chance.getValue();
      if (percent >= 100) {
         return true;
      } else {
         return percent <= 0 ? false : Math.random() * 100.0 < percent;
      }
   }

   private float sampleDelayMillis() {
      boolean airborne = client.player != null && !client.player.isOnGround();
      return (airborne ? airDelay : groundDelay).sampleGaussian();
   }

   private boolean isPlayerKnockback(Packet<?> packet) {
      if (client.player == null) {
         return false;
      } else {
         return packet instanceof EntityVelocityUpdateS2CPacket velocity
            ? VelocityPackets.entityId(velocity) == client.player.getId()
            : packet instanceof ExplosionS2CPacket explosion && explosion.playerKnockback().isPresent();
      }
   }

   private void flushKnockbackPackets() {
      ClientPlayNetworkHandler handler = client.getNetworkHandler();
      if (handler == null) {
         this.delayedPackets.clear();
         this.delayActive = false;
         this.delayMillis = 0.0F;
      } else {
         DelayedKnockbackPacket delayed;
         while ((delayed = this.delayedPackets.poll()) != null) {
            try {
               ((net.minecraft.network.packet.Packet) delayed.packet).apply(handler);
            } catch (Throwable var4) {
            }
         }

         this.delayActive = false;
         this.delayMillis = 0.0F;
      }
   }

   public static void appendBootstrapSettings(KnockbackDelay Module) {
      CatalogSettings.append(Module, chance);
      CatalogSettings.append(Module, airDelay);
      CatalogSettings.append(Module, groundDelay);
   }

   public static CharSequence bootstrapGroundDelayOption() {
      return groundDelayOption;
   }

   public static CharSequence bootstrapChanceOption() {
      return chanceOption;
   }

   public static void assignBootstrapSettings(
      KnockbackDelay Module, FloatRangeSetting preparedGroundDelay, FloatRangeSetting preparedAirDelay, IntSetting preparedChance
   ) {
      groundDelay = preparedGroundDelay;
      airDelay = preparedAirDelay;
      chance = preparedChance;
   }
}
