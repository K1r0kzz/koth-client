package dev.koth.visuals.packages.client.weather;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance.AttenuationType;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap.Type;

public final class WeatherSounds {
   private static final SoundEvent RAIN = event("rain");
   private static final SoundEvent SNOW = event("snow");
   private static final SoundEvent FIRE = event("fire");
   private static final SoundEvent WIND = event("wind");
   private static final SoundEvent THUNDER = event("thunder");
   private static final List<WeatherSounds.WeatherSoundInstance> retiring = new ArrayList<>();
   private static final List<WeatherSounds.WeatherSoundInstance> oneShots = new ArrayList<>();
   private static final List<WeatherSounds.Thunder> pending = new ArrayList<>();
   private static ClientWorld level;
   private static WeatherSounds.WeatherSoundInstance bed;
   private static WeatherSounds.WeatherSoundInstance wind;
   private static String playingMode = "";
   private static long ticks;
   private static int generation;
   private static float exposure = 1.0F;
   private static boolean active;

   private WeatherSounds() {
   }

   private static SoundEvent event(String text) {
      return SoundEvent.of(KothBase.id("weather." + text));
   }

   public static void tick(MinecraftClient client) {
      if (!allowed(client)) {
         stop();
      } else {
         if (level != client.world) {
            stop();
            level = client.world;
            exposure = exposure(client);
         }

         active = true;
         ticks++;
         String text = ModuleManager.WEATHER.mode.get();
         if (!text.equals(playingMode)) {
            if (bed != null) {
               retire(bed);
            }

            bed = null;
            playingMode = text;
            cancelThunder(client);
         }

         if (ticks % 5L == 1L) {
            exposure = exposure + (exposure(client) - exposure) * 0.3F;
         }

         float floatValue = ModuleManager.WEATHER.volume.floatValue() * exposure;
         float tickFloatValue = Math.clamp(ModuleManager.WEATHER.intensity.floatValue(), 0.1F, 2.0F);
         float otherFloatValue = Math.clamp(ModuleManager.WEATHER.wind.floatValue(), 0.0F, 2.0F);
         boolean isRain = text.equals("Rain") && ModuleManager.WEATHER.storm.enabled();

         SoundEvent soundEvent = switch (text) {
            case "Snow" -> SNOW;
            case "Fire" -> FIRE;
            default -> RAIN;
         };
         bed = ensure(client, bed, soundEvent);
         float volume = text.equals("Snow") ? 0.4F : (text.equals("Fire") ? 0.72F : 0.85F);
         bed.target(floatValue * volume * (0.35F + 0.4F * tickFloatValue), 1.0F);
         float nextFloatValue = floatValue * (0.045F + otherFloatValue * 0.1F + (isRain ? 0.17F : 0.0F));
         wind = ensure(client, wind, WIND);
         wind.target(nextFloatValue, 0.9F + otherFloatValue * 0.05F);
         clean(client, retiring);
         clean(client, oneShots);
         if (!isRain) {
            cancelThunder(client);
         } else {
            for (int i = pending.size() - 1; i >= 0; i--) {
               WeatherSounds.Thunder thunder = pending.get(i);
               if (ticks >= thunder.due) {
                  pending.remove(i);
                  if (oneShots.size() < 4) {
                     float distance = (float)(1.0 / (1.0 + thunder.distance / 180.0));
                     WeatherSounds.WeatherSoundInstance weatherSoundInstance = new WeatherSounds.WeatherSoundInstance(
                        THUNDER, false, ModuleManager.WEATHER.volume.floatValue() * distance * (0.4F + 0.6F * exposure), 0.9F + (float)Math.random() * 0.13F
                     );
                     oneShots.add(weatherSoundInstance);
                     client.getSoundManager().play(weatherSoundInstance);
                  }
               }
            }
         }
      }
   }

   public static void thunder(double max) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (active
         && level == client.world
         && allowed(client)
         && ModuleManager.WEATHER.storm.enabled()
         && ModuleManager.WEATHER.mode.is("Rain")
         && Double.isFinite(max)
         && pending.size() < 6) {
         max = Math.max(0.0, max);
         long time = Math.clamp((long)Math.ceil(max / 343.0 * 20.0), 1, 80);
         pending.add(new WeatherSounds.Thunder(ticks + time, max));
      }
   }

   public static void stop() {
      if (active || level != null || bed != null || wind != null || !retiring.isEmpty() || !oneShots.isEmpty() || !pending.isEmpty()) {
         MinecraftClient client = MinecraftClient.getInstance();
         active = false;
         generation++;
         if (bed != null) {
            bed.finish(client);
         }

         if (wind != null) {
            wind.finish(client);
         }

         for (WeatherSounds.WeatherSoundInstance weatherSoundInstance : retiring) {
            weatherSoundInstance.finish(client);
         }

         for (WeatherSounds.WeatherSoundInstance oneShot : oneShots) {
            oneShot.finish(client);
         }

         retiring.clear();
         oneShots.clear();
         pending.clear();
         wind = null;
         bed = null;
         level = null;
         playingMode = "";
         ticks = 0L;
         exposure = 1.0F;
      }
   }

   public static int ownedVoices() {
      return (bed != null && !bed.isDone() ? 1 : 0)
         + (wind != null && !wind.isDone() ? 1 : 0)
         + (int)retiring.stream().filter(weatherSoundInstance -> !weatherSoundInstance.isDone()).count()
         + (int)oneShots.stream().filter(weatherSoundInstance -> !weatherSoundInstance.isDone()).count();
   }

   public static int pendingThunder() {
      return pending.size();
   }

   private static boolean allowed(MinecraftClient client) {
      return ModuleManager.WEATHER.enabled()
         && ModuleManager.WEATHER.sound.enabled()
         && ModuleManager.WEATHER.volume.get() > 0.0
         && client.world != null
         && client.player != null
         && client.player.isAlive()
         && !client.isPaused()
         && client.options.getSoundVolume(SoundCategory.WEATHER) > 0.0F;
   }

   private static float exposure(MinecraftClient client) {
      if (client.player.isSubmergedInWater()) {
         return 0.035F;
      } else {
         int blockX = client.player.getBlockX();
         int blockZ = client.player.getBlockZ();
         int topY = client.world.getTopY(Type.MOTION_BLOCKING, blockX, blockZ);
         double deltaTopY = topY - client.player.getEyeY();
         return deltaTopY <= 0.0 ? 1.0F : (float)(0.28 * Math.clamp(1.0 - deltaTopY / 20.0, 0.0, 1.0));
      }
   }

   private static void cancelThunder(MinecraftClient client) {
      pending.clear();

      for (WeatherSounds.WeatherSoundInstance oneShot : oneShots) {
         oneShot.finish(client);
      }

      oneShots.clear();
   }

   private static WeatherSounds.WeatherSoundInstance ensure(MinecraftClient client, WeatherSounds.WeatherSoundInstance bed, SoundEvent soundEvent) {
      if (bed == null || bed.isDone() || ticks - bed.createdAt >= 40L && !client.getSoundManager().isPlaying(bed)) {
         if (bed != null) {
            bed.finish(client);
         }

         WeatherSounds.WeatherSoundInstance weatherSoundInstance = new WeatherSounds.WeatherSoundInstance(soundEvent, true, 0.0F, 1.0F);
         client.getSoundManager().play(weatherSoundInstance);
         return weatherSoundInstance;
      } else {
         return bed;
      }
   }

   private static void retire(WeatherSounds.WeatherSoundInstance bed) {
      bed.retiring = true;
      bed.target(0.0F, 1.0F);
      retiring.add(bed);
   }

   private static void clean(MinecraftClient client, List<WeatherSounds.WeatherSoundInstance> retiring) {
      retiring.removeIf(sound -> {
         if (sound.isDone() || ticks - sound.createdAt >= 40L && !client.getSoundManager().isPlaying(sound)) {
            sound.finish(client);
            return true;
         } else {
            return false;
         }
      });
   }

   private record Thunder(long due, double distance) {
   }

   private static final class WeatherSoundInstance extends MovingSoundInstance {
      private final ClientWorld owner = WeatherSounds.level;
      private final int ownerGeneration = WeatherSounds.generation;
      private final long createdAt = WeatherSounds.ticks;
      private final boolean continuous;
      private final float oneShotGain;
      private float targetVolume;
      private float targetPitch;
      private boolean retiring;
      private int age;

      WeatherSoundInstance(SoundEvent soundEvent, boolean repeat, float targetVolume, float targetPitch) {
         super(soundEvent, SoundCategory.WEATHER, Random.create());
         this.continuous = this.repeat = repeat;
         this.oneShotGain = targetVolume / Math.max(0.001F, ModuleManager.WEATHER.volume.floatValue());
         this.repeatDelay = 0;
         this.relative = true;
         this.attenuationType = AttenuationType.NONE;
         this.x = this.y = this.z = 0.0;
         this.volume = this.targetVolume = targetVolume;
         this.pitch = this.targetPitch = targetPitch;
      }

      void target(float floatValue, float targetFloatValue) {
         this.targetVolume = Math.clamp(floatValue, 0.0F, 1.0F);
         this.targetPitch = Math.clamp(targetFloatValue, 0.5F, 2.0F);
      }

      public boolean shouldAlwaysPlay() {
         return this.continuous;
      }

      public boolean canPlay() {
         MinecraftClient client = MinecraftClient.getInstance();
         return !this.isDone()
            && WeatherSounds.active
            && this.ownerGeneration == WeatherSounds.generation
            && this.owner == client.world
            && WeatherSounds.allowed(client)
            && (this.continuous || ModuleManager.WEATHER.storm.enabled() && ModuleManager.WEATHER.mode.is("Rain"));
      }

      public void tick() {
         MinecraftClient client = MinecraftClient.getInstance();
         this.age++;
         if (this.canPlay() && (this.continuous || this.age <= 320)) {
            if (!this.continuous) {
               this.targetVolume = this.oneShotGain * ModuleManager.WEATHER.volume.floatValue();
            }

            this.volume = this.volume + (this.targetVolume - this.volume) * 0.13F;
            this.pitch = this.pitch + (this.targetPitch - this.pitch) * 0.1F;
            if (this.retiring && this.volume < 0.001F) {
               this.finish(client);
            }
         } else {
            this.finish(client);
         }
      }

      void finish(MinecraftClient client) {
         this.setDone();
         client.getSoundManager().stop(this);
      }
   }
}
