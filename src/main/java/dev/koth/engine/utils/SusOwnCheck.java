package dev.koth.engine.utils;

import dev.koth.engine.categories.donutsmp.Bloodhound;
import dev.koth.engine.categories.donutsmp.SilentHome;
import dev.koth.engine.config.FriendNameStore;
import dev.koth.engine.core.ModuleRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LockableContainerBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.InventoryOwner;
import net.minecraft.entity.mob.AbstractPiglinEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ChatCommandSignedC2SPacket;
import net.minecraft.network.packet.c2s.play.CommandExecutionC2SPacket;
import net.minecraft.network.packet.s2c.play.BlockEventS2CPacket;
import net.minecraft.network.packet.s2c.play.OpenScreenS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class SusOwnCheck {
   private static final SusAutomaticOwnRegions AUTOMATIC = new SusAutomaticOwnRegions();
   private static final SusOwnRegionStorage STORAGE = new SusOwnRegionStorage();
   private static ItemStack pearlStack;
   private static Object fallbackConnection;
   private static long fallbackScope;

   private SusOwnCheck() {
   }

   public static boolean isMarked(Object world, int x, int y, int z) {
      if (world instanceof ClientWorld clientWorld) {
         if (AUTOMATIC.contains(world, x, y, z, System.currentTimeMillis())) {
            return true;
         } else {
            try {
               return ModuleRegistry.getModule(Bloodhound.class) instanceof Bloodhound bloodhound && bloodhound.isMarkedOwnBaseAt(clientWorld, x, y, z);
            } catch (RuntimeException var7) {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   public static long revision() {
      long automatic = AUTOMATIC.revision();

      try {
         return automatic + (ModuleRegistry.getModule(Bloodhound.class) instanceof Bloodhound bloodhound ? bloodhound.ownBaseRevision() : 0L);
      } catch (RuntimeException var4) {
         return automatic;
      }
   }

   public static void tickClient(MinecraftClient client) {
      ClientPlayNetworkHandler handler = client.getNetworkHandler();
      ClientPlayerEntity player = client.player;
      ClientWorld world = client.world;
      long now = System.currentTimeMillis();
      if (player != null && world != null && handler != null) {
         STORAGE.load(AUTOMATIC, now);
         ClientConnection connection = handler.getConnection();
         ServerInfo server = client.getCurrentServerEntry();
         IntegratedServer localServer = client.getServer();
         String serverKey;
         if (localServer != null) {
            serverKey = "local:" + localServer.getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize();
         } else if (server != null && !server.address.isBlank()) {
            serverKey = server.address;
         } else {
            if (fallbackConnection != connection) {
               fallbackConnection = connection;
               fallbackScope++;
            }

            serverKey = "local:connection:" + fallbackScope;
         }

         AUTOMATIC.bind(world, connection, serverKey + "|" + world.getRegistryKey().getValue(), now);
         BlockPos bed = player.isSleeping() ? (BlockPos)player.getSleepingPosition().orElse(null) : null;
         if (pearlStack == null) {
            pearlStack = new ItemStack(Items.ENDER_PEARL);
         }

         String silentHome = ModuleRegistry.getModule(SilentHome.class) instanceof SilentHome silent && silent.isEnabled() ? silent.ownCheckHomeName() : null;
         AUTOMATIC.tick(
            world,
            player.getX(),
            player.getY(),
            player.getZ(),
            bed == null ? null : new SusAutomaticOwnRegions.Bed(bed.getX(), bed.getY(), bed.getZ()),
            !player.isAlive(),
            player.getItemCooldownManager().isCoolingDown(pearlStack),
            silentHome,
            () -> localPearls(world, player),
            () -> friends(world, player),
            new SusOwnCheck.ContainerProbe(world),
            now
         );
         STORAGE.save(AUTOMATIC, now, false);
      } else {
         if (AUTOMATIC.bind(null, null, null, now)) {
            STORAGE.save(AUTOMATIC, now, true);
         }

         fallbackConnection = null;
      }
   }

   private static List<SusOwnRegionRelocations.Pearl> localPearls(ClientWorld world, ClientPlayerEntity player) {
      ArrayList<SusOwnRegionRelocations.Pearl> result = new ArrayList<>();

      for (EnderPearlEntity pearl : world.getEntitiesByClass(
         EnderPearlEntity.class, player.getBoundingBox().expand(96.0), entity -> !entity.isRemoved() && entity.getOwner() == player
      )) {
         Vec3d velocity = pearl.getVelocity();
         result.add(
            new SusOwnRegionRelocations.Pearl(
               pearl.getId(), pearl.getX(), pearl.getY(), pearl.getZ(), velocity.x, velocity.y, velocity.z, pearl.isTouchingWater()
            )
         );
      }

      return result;
   }

   private static List<SusAutomaticOwnRegions.Friend> friends(ClientWorld world, ClientPlayerEntity player) {
      ArrayList<SusAutomaticOwnRegions.Friend> result = new ArrayList<>();

      for (AbstractClientPlayerEntity other : world.getPlayers()) {
         if (other != player && !other.isSpectator() && FriendNameStore.canFlag(other)) {
            result.add(new SusAutomaticOwnRegions.Friend(other.getUuid(), other.getBlockX(), other.getBlockY(), other.getBlockZ()));
         }
      }

      return result;
   }

   public static void saveOnShutdown() {
      long now = System.currentTimeMillis();
      AUTOMATIC.bind(null, null, null, now);
      STORAGE.save(AUTOMATIC, now, true);
   }

   static void observeCommand(Object connection, Packet<?> packet, long now) {
      if (packet instanceof CommandExecutionC2SPacket command) {
         AUTOMATIC.enqueueCommand(connection, command.command(), now);
      } else if (packet instanceof ChatCommandSignedC2SPacket command) {
         AUTOMATIC.enqueueCommand(connection, command.command(), now);
      }
   }

   static void observeInteraction(Object connection, BlockPos pos, long now, boolean mining) {
      AUTOMATIC.enqueueInteraction(connection, pos.getX(), pos.getY(), pos.getZ(), now, mining);
   }

   public static void observePositionPacket(Object connection) {
      AUTOMATIC.enqueuePosition(connection, System.currentTimeMillis());
   }

   public static void observeContainerPacket(Object connection, Packet<?> packet) {
      if (packet instanceof BlockEventS2CPacket event && event.getBlock() instanceof ChestBlock) {
         BlockPos pos = event.getPos();
         AUTOMATIC.enqueueContainer(connection, pos.getX(), pos.getY(), pos.getZ(), System.currentTimeMillis(), false);
      } else if (packet instanceof PlaySoundS2CPacket sound && sound.getCategory() == SoundCategory.BLOCKS) {
         String path = ((SoundEvent)sound.getSound().value()).id().getPath();
         boolean anchor = "block.respawn_anchor.set_spawn".equals(path);
         if (anchor || SusLiveEventCodec.blockSoundKind(path) == 0 && (path.contains("chest") && !path.contains("ender_chest") || path.contains("barrel"))) {
            AUTOMATIC.enqueueContainer(
               connection, (int)Math.floor(sound.getX()), (int)Math.floor(sound.getY()), (int)Math.floor(sound.getZ()), System.currentTimeMillis(), anchor
            );
         }
      } else if (packet instanceof OpenScreenS2CPacket) {
         AUTOMATIC.enqueueScreen(connection, System.currentTimeMillis());
      }
   }

   static void beginRespawn(Object connection, Object packet) {
      AUTOMATIC.beginRespawn(connection, packet);
   }

   static void finishRespawn(Object connection, Object packet) {
      AUTOMATIC.finishRespawn(connection, packet);
   }

   public static int includeRevision(int settings, long revision) {
      return 31 * settings + Long.hashCode(revision);
   }

   static boolean suppress(SusOwnCheck.Probe probe, Object world, int x, int y, int z) {
      return world != null && probe != null && probe.isMarked(world, x, y, z);
   }

   private record ContainerProbe(ClientWorld world) implements SusOwnContainerEvidence.Probe {
      @Override
      public boolean nearContainerMob(int x, int y, int z) {
         Box area = new Box(x - 4.0, y - 4.0, z - 4.0, x + 5.0, y + 5.0, z + 5.0);
         return !this.world
            .getOtherEntities(
               null,
               area,
               entity -> !entity.isRemoved()
                  && (entity instanceof AbstractPiglinEntity || entity instanceof InventoryOwner && !(entity instanceof PlayerEntity))
            )
            .isEmpty();
      }

      @Override
      public boolean isContainer(int x, int y, int z) {
         BlockEntity blockEntity = this.world.getBlockEntity(new BlockPos(x, y, z));
         return blockEntity instanceof LockableContainerBlockEntity && !(blockEntity instanceof ShulkerBoxBlockEntity);
      }
   }

   @FunctionalInterface
   interface Probe {
      boolean isMarked(Object var1, int var2, int var3, int var4);
   }
}
