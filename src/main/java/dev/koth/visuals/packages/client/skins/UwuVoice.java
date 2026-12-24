package dev.koth.visuals.packages.client.skins;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.cosmetics.skins3d.SkinPreset;
import dev.koth.visuals.module.impl.cosmetics.Skins3DModule;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundInstance.AttenuationType;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import dev.koth.visuals.annotations.Nullable;

public final class UwuVoice {
   private static final SoundEvent UWU = SoundEvent.of(
      KothBase.id("skins3d.uwu")
   );
   private static final UwuTiming TIMING = new UwuTiming(ThreadLocalRandom.current());
   @Nullable
   private static ClientPlayerEntity player;
   @Nullable
   private static ClientWorld level;
   @Nullable
   private static SoundInstance playing;
   private static int emitted;
   private static long lastPlayedAt;

   private UwuVoice() {
   }

   public static void tick(MinecraftClient client) {
      Skins3DModule skins3DModule = ModuleManager.SKINS_3D;
      if (skins3DModule.enabled()
         && skins3DModule.preset() == SkinPreset.UWU_GIRL
         && skins3DModule.uwuVoice.enabled()
         && !(skins3DModule.uwuVolume.floatValue() <= 0.001F)
         && client.player != null
         && client.world != null
         && client.player.isAlive()
         && !client.player.isSpectator()
         && SkinPreset.UWU_GIRL.texture().equals(client.player.getSkin().body().texturePath())) {
         if (player != client.player || level != client.world) {
            stop(client);
            player = client.player;
            level = client.world;
         }

         if (!client.isPaused() && client.currentScreen == null) {
            int foodLevel = player.getAbilities().creativeMode ? 20 : player.getHungerManager().getFoodLevel();
            long now = System.nanoTime();
            if (TIMING.tick(foodLevel) && (lastPlayedAt == 0L || now - lastPlayedAt >= 20000000000L)) {
               playing = new PositionedSoundInstance(
                  UWU.id(),
                  SoundCategory.PLAYERS,
                  skins3DModule.uwuVolume.floatValue(),
                  1.0F,
                  SoundInstance.createRandom(),
                  false,
                  0,
                  AttenuationType.NONE,
                  0.0,
                  0.0,
                  0.0,
                  true
               );
               client.getSoundManager().play(playing);
               lastPlayedAt = now;
               emitted++;
               if (Boolean.getBoolean("kothgfx.dev")) {
                  KothBase.LOGGER.info("UwU voice: played #{} (food={}, hungry={})", new Object[]{emitted, foodLevel, foodLevel <= 6});
               }
            }
         }
      } else {
         stop(client);
      }
   }

   public static float sincePlayed() {
      return lastPlayedAt != 0L && player != null ? (float)(System.nanoTime() - lastPlayedAt) / 1.0E9F : -1.0F;
   }

   public static void stop(MinecraftClient client) {
      if (playing != null) {
         client.getSoundManager().stop(playing);
         playing = null;
      }

      TIMING.reset();
      player = null;
      level = null;
   }

   public static void dev(String text) {
      if (Boolean.getBoolean("kothgfx.dev")) {
         MinecraftClient client = MinecraftClient.getInstance();
         String[] split = text.split(";");
         if (split[0].equals("food") && split.length == 2 && client.player != null && client.getServer() != null) {
            int foodLevel = Math.clamp((long)Integer.parseInt(split[1]), 0, 20);
            UUID uuid = client.player.getUuid();
            IntegratedServer server = client.getServer();
            server.execute(() -> {
               ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);
               if (player != null) {
                  player.getHungerManager().setFoodLevel(foodLevel);
                  player.getHungerManager().setSaturationLevel(0.0F);
                  KothBase.LOGGER.info("UwU verification: server food={}", foodLevel);
               }
            });
         } else if (split[0].equals("log")) {
            KothBase.LOGGER
               .info(
                  "UwU verification: preset={}, enabled={}, voice={}, emitted={}, food={}",
                  new Object[]{
                     ModuleManager.SKINS_3D.preset().key,
                     ModuleManager.SKINS_3D.enabled(),
                     ModuleManager.SKINS_3D.uwuVoice.enabled(),
                     emitted,
                     client.player == null ? -1 : client.player.getHungerManager().getFoodLevel()
                  }
               );
         }
      }
   }
}
