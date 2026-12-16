package dev.koth.combatengine.client.modules.impl.world;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.event.render.WorldRenderEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.world.WorldGeometry;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.Direction;

public class BlockBruteforcer extends Module {
   private static final CharSequence START = CatalogText.literal("Start");
   private static final CharSequence ABORT = CatalogText.literal("Abort");
   private static IntSetting radius;
   private static IntSetting up;
   private static IntSetting down;
   private static IntSetting delay;
   private static IntSetting blocksPerTick;
   private static BooleanSetting freezeMovement;
   private static ChoiceSetting mode;
   private List<BlockPos> pendingProbePositions;
   private Set<BlockPos> probedPositions;
   private Set<BlockPos> confirmedPositions;
   private int delayTicks;
   private boolean probing;
   private BlockPos scanOrigin;

   public BlockBruteforcer() {
      super(
         new ModuleInfo(
            CatalogText.literal("Block Bruteforcer"), CatalogText.literal("Reveals obfuscated blocks by bruteforcing each block"), ModuleCategory.WORLD
         )
      );
   }

   public static void appendBootstrapSettings(BlockBruteforcer Module) {
      CatalogSettings.append(Module, radius);
      CatalogSettings.append(Module, up);
      CatalogSettings.append(Module, down);
      CatalogSettings.append(Module, delay);
      CatalogSettings.append(Module, blocksPerTick);
      CatalogSettings.append(Module, freezeMovement);
      CatalogSettings.append(Module, mode);
   }

   public static void assignBootstrapSettings(
      BlockBruteforcer Module,
      IntSetting preparedRadius,
      IntSetting preparedUp,
      IntSetting preparedDelay,
      IntSetting preparedDown,
      IntSetting preparedBlocksPerTick,
      ChoiceSetting preparedMode,
      BooleanSetting preparedFreezeMovement
   ) {
      radius = preparedRadius;
      up = preparedUp;
      delay = preparedDelay;
      down = preparedDown;
      blocksPerTick = preparedBlocksPerTick;
      mode = preparedMode;
      freezeMovement = preparedFreezeMovement;
   }

   @Override
   public void postInitialize() {
      this.pendingProbePositions = new ArrayList<>();
      this.probedPositions = new HashSet<>();
      this.confirmedPositions = new HashSet<>();
      this.delayTicks = 0;
      this.probing = false;
      delay.tooltip("Timing");
      blocksPerTick.tooltip("Timing");
   }

   @Override
   public void onEnable() {
      super.onEnable();
      Objects.requireNonNull(this.pendingProbePositions, "object reference is null").clear();
      Objects.requireNonNull(this.probedPositions, "object reference is null").clear();
      Objects.requireNonNull(this.confirmedPositions, "object reference is null").clear();
      this.rebuildProbeQueue();
   }

   @Override
   public void onDisable() {
      super.onDisable();
      Objects.requireNonNull(this.pendingProbePositions, "object reference is null").clear();
      Objects.requireNonNull(this.probedPositions, "object reference is null").clear();
      Objects.requireNonNull(this.confirmedPositions, "object reference is null").clear();
      this.probing = false;
      this.scanOrigin = null;
   }

   @Subscribe
   private void onPacketReceive(PacketReceiveEvent event) {
      if (!this.isOutsideWorld()) {
         if (event.getPacket() instanceof PlayerPositionLookS2CPacket) {
            this.setEnabled(false);
         } else {
            if (event.getPacket() instanceof BlockUpdateS2CPacket update) {
               BlockPos position = update.getPos();
               if (this.probedPositions.contains(position)) {
                  this.confirmedPositions.add(position);
               }
            }
         }
      }
   }

   @Subscribe
   private void onTick(ClientTickEvent event) {
      if (this.isOutsideWorld()) {
         this.setEnabled(false);
      } else {
         if (this.probing) {
            this.probeNextBatch();
         }
      }
   }

   @Subscribe
   private void onPlayerInput(PlayerInputEvent event) {
      if (!this.isOutsideWorld()) {
         if (this.probing && freezeMovement.getValue()) {
            event.forward = false;
            event.backward = false;
            event.left = false;
            event.right = false;
         }
      }
   }

   private void rebuildProbeQueue() {
      this.probing = true;
      this.pendingProbePositions.clear();
      this.probedPositions.clear();
      BlockPos origin = client.player.getBlockPos();
      this.scanOrigin = origin;
      int horizontal = radius.getValue();
      int above = up.getValue();
      int below = down.getValue();

      for (int y = -below; y <= above; y++) {
         for (int x = -horizontal; x <= horizontal; x++) {
            for (int z = -horizontal; z <= horizontal; z++) {
               BlockPos position = new BlockPos(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
               if (!client.world.isAir(position) && !this.probedPositions.contains(position)) {
                  this.pendingProbePositions.add(position);
               }
            }
         }
      }
   }

   private void probeNextBatch() {
      if (this.pendingProbePositions.isEmpty()) {
         this.probing = false;
         this.setEnabled(false);
      } else if (client.getNetworkHandler() == null && client.interactionManager == null) {
         this.probing = false;
      } else {
         this.delayTicks++;
         if (this.delayTicks >= delay.getValue()) {
            this.delayTicks = 0;
            int count = Math.min(blocksPerTick.getValue(), this.pendingProbePositions.size());

            for (int index = 0; index < count; index++) {
               BlockPos position = this.pendingProbePositions.remove(0);
               this.probedPositions.add(position);
               if (mode.isSelected(START)) {
                  client.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(Action.START_DESTROY_BLOCK, position, Direction.UP));
               } else if (mode.isSelected(ABORT)) {
                  client.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(Action.ABORT_DESTROY_BLOCK, position, Direction.UP));
               }

               client.player.swingHand(Hand.MAIN_HAND);
            }
         }
      }
   }

   @Subscribe
   private void onWorldRender(WorldRenderEvent event) {
      if (!this.isOutsideWorld() && this.scanOrigin != null) {
         int horizontal = radius.getValue();
         int above = up.getValue();
         int below = down.getValue();
         WorldGeometry geometry = event.getRenderContext().getDepthTestedGeometry();
         double x0 = this.scanOrigin.getX() - horizontal;
         double y0 = this.scanOrigin.getY() - below;
         double z0 = this.scanOrigin.getZ() - horizontal;
         double x1 = this.scanOrigin.getX() + horizontal + 1;
         double y1 = this.scanOrigin.getY() + above + 1;
         double z1 = this.scanOrigin.getZ() + horizontal + 1;
         int color = ColorHelper.fromFloats(0.8F, 1.0F, 1.0F, 1.0F);
         geometry.drawLine(x0, y0, z0, x1, y0, z0, color);
         geometry.drawLine(x1, y0, z0, x1, y0, z1, color);
         geometry.drawLine(x1, y0, z1, x0, y0, z1, color);
         geometry.drawLine(x0, y0, z1, x0, y0, z0, color);
         geometry.drawLine(x0, y1, z0, x1, y1, z0, color);
         geometry.drawLine(x1, y1, z0, x1, y1, z1, color);
         geometry.drawLine(x1, y1, z1, x0, y1, z1, color);
         geometry.drawLine(x0, y1, z1, x0, y1, z0, color);
         geometry.drawLine(x0, y0, z0, x0, y1, z0, color);
         geometry.drawLine(x1, y0, z0, x1, y1, z0, color);
         geometry.drawLine(x1, y0, z1, x1, y1, z1, color);
         geometry.drawLine(x0, y0, z1, x0, y1, z1, color);
      }
   }

   public Set<BlockPos> getConfirmedPositions() {
      return this.confirmedPositions;
   }

   public boolean isProbing() {
      return this.probing;
   }

   public int getProgressPercent() {
      int total = this.pendingProbePositions.size() + this.probedPositions.size();
      return total == 0 ? 100 : this.probedPositions.size() * 100 / total;
   }
}
