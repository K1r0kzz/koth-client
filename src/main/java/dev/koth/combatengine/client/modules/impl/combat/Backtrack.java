package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.interaction.EntityAttackEvent;
import dev.koth.combatengine.client.event.lifecycle.RenderTickEvent;
import dev.koth.combatengine.client.event.lifecycle.WorldTickContextEvent;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.event.render.WorldRenderEvent;
import dev.koth.combatengine.client.handlers.AttackCooldownTracker;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.render.world.OverlayWorldGeometry;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.ItemListSetting;
import dev.koth.combatengine.client.utils.CooldownTimer;
import dev.koth.combatengine.client.utils.MathRng;
import dev.koth.combatengine.client.utils.network.Packets;
import dev.koth.combatengine.client.utils.network.VelocityPackets;
import dev.koth.combatengine.client.utils.strings.Concat;
import java.util.ArrayDeque;
import java.util.List;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.common.DisconnectS2CPacket;
import net.minecraft.network.packet.s2c.play.BundleS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityPositionS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityPositionSyncS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.HealthUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public class Backtrack extends Module {
   private static final CharSequence rangeSeparator = CatalogText.literal("-");
   private static final CharSequence millisecondsSuffix = CatalogText.literal("ms");
   private static FloatRangeSetting holdTime;
   private static IntSetting maximumHurtTime;
   private static ItemListSetting itemWhitelist;
   private static HotbarSlotsSetting hotbarWhitelist;
   private static ColorSetting fillColor;
   private static ColorSetting outlineColor;
   private ArrayDeque<Backtrack.DelayedPacket> delayedPackets;
   private CooldownTimer trackingTimer;
   private LivingEntity trackedTarget;
   private long holdMillis;
   private Vec3d serverTargetPosition;
   private Vec3d previousRenderPosition;
   private Vec3d renderPosition;
   private static String timingTooltip;
   private static String itemTooltip;
   private static String hotbarTooltip;
   private static String fillTooltip;
   private static String outlineTooltip;

   public Backtrack() {
      super(new ModuleInfo(CatalogText.literal("Backtrack"), CatalogText.literal("Attacks targets at their previous positions"), ModuleCategory.COMBAT));
   }

   @Override
   public void postInitialize() {
      this.delayedPackets = new ArrayDeque<>();
      this.trackingTimer = new CooldownTimer();
      holdTime.setAllowOutOfRange(true);
      maximumHurtTime.setAllowOutOfRange(true);
      maximumHurtTime.description(CatalogText.literal("Activates when the target has at most this many hurt ticks remaining."));
      itemWhitelist.description(CatalogText.literal("Activates only with selected items. Empty allows every item."));
      if (timingTooltip == null) {
         timingTooltip = "Timing";
      }

      holdTime.tooltip(timingTooltip);
      if (itemTooltip == null) {
         itemTooltip = "Conditions";
      }

      itemWhitelist.tooltip(itemTooltip);
      if (hotbarTooltip == null) {
         hotbarTooltip = "Conditions";
      }

      hotbarWhitelist.tooltip(hotbarTooltip);
      if (fillTooltip == null) {
         fillTooltip = "Appearance";
      }

      fillColor.tooltip(fillTooltip);
      if (outlineTooltip == null) {
         outlineTooltip = "Appearance";
      }

      outlineColor.tooltip(outlineTooltip);
   }

   @Override
   public CharSequence getSuffix() {
      int lower = (int)holdTime.getLower();
      int upper = (int)holdTime.getUpper();
      return lower == upper
         ? Concat.sequences(Concat.integer(lower), millisecondsSuffix)
         : Concat.sequences(Concat.integer(lower), rangeSeparator, Concat.integer(upper), millisecondsSuffix);
   }

   @Override
   public synchronized void onEnable() {
      this.resetTracking(false);
      super.onEnable();
   }

   @Override
   public synchronized void onDisable() {
      this.resetTracking(true);
      super.onDisable();
   }

   @Subscribe
   private synchronized void onWorldContext(WorldTickContextEvent event) {
      this.resetTracking(false);
   }

   @Subscribe
   private synchronized void onAttack(EntityAttackEvent.Pre event) {
      if (!this.isOutsideWorld() && !MinecraftRenderState.isConnectedToLocalServer(client)) {
         if (event.getTarget() instanceof LivingEntity target && target.isAlive()) {
            if (this.trackedTarget != null) {
               if (this.trackedTarget == target) {
                  return;
               }

               this.clearTrackedTarget();
            }

            if (itemWhitelist.acceptsHeldItem() && hotbarWhitelist.permitsCurrentSlot()) {
               if (AttackCooldownTracker.remainingAttackCooldown(target) <= maximumHurtTime.getValue()) {
                  this.trackedTarget = target;
                  this.trackingTimer.reset();
                  this.holdMillis = Math.max(0L, Math.round(MathRng.randomDouble(holdTime.getLower(), holdTime.getUpper())));
                  Vec3d position = target.getTrackedPosition().getPos();
                  this.renderPosition = position;
                  this.previousRenderPosition = position;
                  this.serverTargetPosition = position;
               }
            }
         }
      }
   }

   @Subscribe(
      priority = EventPriority.HIGHEST
   )
   private synchronized void onPacketReceive(PacketReceiveEvent event) {
      if (!this.isOutsideWorld() && !MinecraftRenderState.isConnectedToLocalServer(client)) {
         Packet<?> packet = event.getPacket();
         if (packet != null) {
            for (Packet<?> child : unpackBundle(packet)) {
               if (this.endsTracking(child) || this.trackedTarget != null && (!this.isTrackedTargetValid() || this.removesTrackedTarget(child))) {
                  this.clearTrackedTarget();
                  return;
               }

               if (this.requiresImmediateReplay(child)) {
                  this.replayThrough(Long.MAX_VALUE);
                  return;
               }
            }

            if (this.trackedTarget != null) {
               for (Packet<?> child : unpackBundle(packet)) {
                  this.updateServerPosition(child);
               }

               if (this.isServerPositionFarther()) {
                  this.delayedPackets.add(new Backtrack.DelayedPacket(packet, this.trackingTimer.currentMillis()));
                  event.cancel();
               } else if (!this.delayedPackets.isEmpty()) {
                  this.clearTrackedTarget();
               }
            }
         }
      }
   }

   private static Iterable<? extends Packet<?>> unpackBundle(Packet<?> packet) {
      return (Iterable<? extends Packet<?>>)(packet instanceof BundleS2CPacket bundle ? bundle.getPackets() : List.of(packet));
   }

   private boolean removesTrackedTarget(Packet<?> packet) {
      return packet instanceof EntitiesDestroyS2CPacket removed && removed.getEntityIds().contains(this.trackedTarget.getId());
   }

   @Subscribe
   private synchronized void onRenderTick(RenderTickEvent event) {
      if (this.trackedTarget != null) {
         if (!this.isTrackedTargetValid()) {
            this.clearTrackedTarget();
         } else {
            this.updateRenderPosition();
            if (!this.delayedPackets.isEmpty()) {
               this.replayThrough(this.trackingTimer.currentMillis() - this.holdMillis);
            }
         }
      }
   }

   @Subscribe
   private synchronized void onWorldRender(WorldRenderEvent event) {
      boolean fill = fillColor.getAlpha() > 0;
      boolean outline = outlineColor.getAlpha() > 0;
      if (this.trackedTarget != null && !this.delayedPackets.isEmpty() && (fill || outline)) {
         Vec3d position = this.previousRenderPosition.lerp(this.renderPosition, event.getTickProgress());
         Box box = this.trackedTarget.getBoundingBox().offset(position.subtract(this.trackedTarget.getEntityPos()));
         OverlayWorldGeometry geometry = event.getRenderContext().getOverlayGeometry();
         if (fill) {
            geometry.drawBox(box.minX, box.minY, box.minZ, box.getLengthX(), box.getLengthY(), box.getLengthZ(), fillColor.getArgb());
         }

         if (outline) {
            drawTargetOutline(geometry, box, outlineColor.getArgb());
         }
      }
   }

   private boolean isTrackedTargetValid() {
      return this.trackedTarget != null
         && this.trackedTarget.isAlive()
         && !this.trackedTarget.isRemoved()
         && itemWhitelist.acceptsHeldItem()
         && hotbarWhitelist.permitsCurrentSlot();
   }

   private boolean endsTracking(Packet<?> packet) {
      return packet instanceof DisconnectS2CPacket
         || packet instanceof PlayerRespawnS2CPacket
         || packet instanceof HealthUpdateS2CPacket health && health.getHealth() <= 0.0F;
   }

   private boolean requiresImmediateReplay(Packet<?> packet) {
      if (packet instanceof PlayerPositionLookS2CPacket) {
         return true;
      } else if (client.player == null) {
         return false;
      } else {
         return packet instanceof EntityDamageS2CPacket damage && damage.entityId() == client.player.getId()
            ? true
            : packet instanceof EntityVelocityUpdateS2CPacket velocity && VelocityPackets.entityId(velocity) == client.player.getId();
      }
   }

   private void updateServerPosition(Packet<?> packet) {
      if (packet instanceof EntityS2CPacket relative && relative.isPositionChanged() && client.world != null) {
         Entity entity = relative.getEntity(client.world);
         if (entity != null && entity.getId() == this.trackedTarget.getId()) {
            this.serverTargetPosition = new Vec3d(
               Packets.applyRelativeDelta(this.serverTargetPosition.x, relative.getDeltaX()),
               Packets.applyRelativeDelta(this.serverTargetPosition.y, relative.getDeltaY()),
               Packets.applyRelativeDelta(this.serverTargetPosition.z, relative.getDeltaZ())
            );
         }
      } else if (packet instanceof EntityPositionSyncS2CPacket position && position.id() == this.trackedTarget.getId()) {
         this.serverTargetPosition = position.values().position();
      } else if (packet instanceof EntityPositionS2CPacket teleport && teleport.entityId() == this.trackedTarget.getId()) {
         Vec3d position = teleport.change().position();
         this.serverTargetPosition = new Vec3d(
            teleport.relatives().contains(PositionFlag.X) ? this.serverTargetPosition.x + position.x : position.x,
            teleport.relatives().contains(PositionFlag.Y) ? this.serverTargetPosition.y + position.y : position.y,
            teleport.relatives().contains(PositionFlag.Z) ? this.serverTargetPosition.z + position.z : position.z
         );
      }
   }

   private boolean isServerPositionFarther() {
      if (client.player == null) {
         return false;
      } else {
         Vec3d eye = client.player.getEyePos();
         Vec3d current = this.trackedTarget.getTrackedPosition().getPos();
         return this.squaredDistanceToTargetAt(eye, this.serverTargetPosition) > this.squaredDistanceToTargetAt(eye, current);
      }
   }

   private double squaredDistanceToTargetAt(Vec3d observer, Vec3d targetPosition) {
      return this.trackedTarget.getBoundingBox().offset(targetPosition.subtract(this.trackedTarget.getEntityPos())).squaredMagnitude(observer);
   }

   private void updateRenderPosition() {
      if (this.renderPosition.squaredDistanceTo(this.serverTargetPosition) > 4096.0) {
         this.renderPosition = this.serverTargetPosition;
      }

      this.previousRenderPosition = this.renderPosition;
      this.renderPosition = this.renderPosition.lerp(this.serverTargetPosition, 0.5);
   }

   private void replayThrough(long cutoffMillis) {
      ClientPlayNetworkHandler handler = client.getNetworkHandler();

      while (true) {
         Backtrack.DelayedPacket delayed = this.delayedPackets.peek();
         if (delayed == null || delayed.queuedAtMillis() > cutoffMillis) {
            return;
         }

         this.delayedPackets.poll();
         if (handler != null) {
            Packet<?> packet = delayed.packet();
            initializeResolvedClass(ClientPlayNetworkHandler.class);
            applyIgnoringFailure(handler, packet);
         }
      }
   }

   private static void applyIgnoringFailure(ClientPlayNetworkHandler handler, Packet<?> packet) {
      try {
         ((Packet) packet).apply(handler);
      } catch (Throwable var3) {
      }
   }

   private synchronized void clearTrackedTarget() {
      this.replayThrough(Long.MAX_VALUE);
      initializeResolvedClass(LivingEntity.class);
      this.trackedTarget = null;
      initializeResolvedClass(Vec3d.class);
      this.renderPosition = null;
      initializeResolvedClass(Vec3d.class);
      this.previousRenderPosition = null;
      initializeResolvedClass(Vec3d.class);
      this.serverTargetPosition = null;
   }

   private static void initializeResolvedClass(Class<?> type) {
      try {
         Class.forName(type.getName(), true, type.getClassLoader());
      } catch (ClassNotFoundException var2) {
         throw new IllegalStateException("Resolved class initialization failed", var2);
      }
   }

   private synchronized void resetTracking(boolean flushPending) {
      if (!flushPending) {
         this.delayedPackets.clear();
      }

      this.clearTrackedTarget();
   }

   private static void drawTargetOutline(OverlayWorldGeometry geometry, Box box, int color) {
      double x = box.minX;
      double y = box.minY;
      double z = box.minZ;
      double maxX = box.maxX;
      double maxY = box.maxY;
      double maxZ = box.maxZ;
      geometry.drawLine(x, y, z, maxX, y, z, color);
      geometry.drawLine(maxX, y, z, maxX, y, maxZ, color);
      geometry.drawLine(maxX, y, maxZ, x, y, maxZ, color);
      geometry.drawLine(x, y, maxZ, x, y, z, color);
      geometry.drawLine(x, maxY, z, maxX, maxY, z, color);
      geometry.drawLine(maxX, maxY, z, maxX, maxY, maxZ, color);
      geometry.drawLine(maxX, maxY, maxZ, x, maxY, maxZ, color);
      geometry.drawLine(x, maxY, maxZ, x, maxY, z, color);
      geometry.drawLine(x, y, z, x, maxY, z, color);
      geometry.drawLine(maxX, y, z, maxX, maxY, z, color);
      geometry.drawLine(maxX, y, maxZ, maxX, maxY, maxZ, color);
      geometry.drawLine(x, y, maxZ, x, maxY, maxZ, color);
   }

   public static void appendBootstrapSettings(Backtrack Module) {
      CatalogSettings.append(Module, holdTime);
      CatalogSettings.append(Module, maximumHurtTime);
      CatalogSettings.append(Module, itemWhitelist);
      CatalogSettings.append(Module, hotbarWhitelist);
      CatalogSettings.append(Module, fillColor);
      CatalogSettings.append(Module, outlineColor);
   }

   public static void assignBootstrapSettings(
      Backtrack Module,
      HotbarSlotsSetting preparedHotbarWhitelist,
      ColorSetting preparedOutlineColor,
      IntSetting preparedMaximumHurtTime,
      FloatRangeSetting preparedHoldTime,
      ItemListSetting preparedItemWhitelist,
      ColorSetting preparedFillColor
   ) {
      hotbarWhitelist = preparedHotbarWhitelist;
      outlineColor = preparedOutlineColor;
      maximumHurtTime = preparedMaximumHurtTime;
      holdTime = preparedHoldTime;
      itemWhitelist = preparedItemWhitelist;
      fillColor = preparedFillColor;
   }

   private record DelayedPacket(Packet<?> packet, long queuedAtMillis) {
   }
}
