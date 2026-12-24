package dev.koth.visuals.packages.client.cute;

import dev.koth.visuals.module.ModuleManager;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

public final class CuteWorld {
   private static volatile CuteWorld.PaletteSettings scenery = new CuteWorld.PaletteSettings(
      false, "Sakura"
   );
   private static CuteWorld.PaletteSettings wanted = scenery;
   private static int settleTicks;
   private static int ticks;

   private CuteWorld() {
   }

   public static void tick(MinecraftClient client) {
      CuteSkinCache.tick(client);
      dev.koth.visuals.module.impl.render.CuteWorld cuteWorld = ModuleManager.CUTE_WORLD;
      CuteWorld.PaletteSettings paletteSettings = new CuteWorld.PaletteSettings(cuteWorld.enabled() && cuteWorld.scenery.get(), cuteWorld.palette.get());
      if (!paletteSettings.equals(wanted)) {
         wanted = paletteSettings;
         settleTicks = 4;
      }

      if (settleTicks > 0 && --settleTicks == 0 && !scenery.equals(wanted)) {
         scenery = wanted;
         if (client.world != null) {
            client.worldRenderer.reload();
         }
      }

      if (cuteWorld.enabled() && cuteWorld.hearts.get() && client.world != null && client.player != null && !client.isPaused()) {
         ticks++;
         int interval = Math.max(5, (int)(18.0 - 12.0 * cuteWorld.amount.get()));
         if (ticks % interval == 0) {
            Random random = client.world.random;
            List entitiesByClass = client.world
               .getEntitiesByClass(
                  LivingEntity.class,
                  client.player.getBoundingBox().expand(12.0),
                  living -> living.isAlive()
                     && !living.isInvisible()
                     && !living.isSpectator()
                     && !(living instanceof ArmorStandEntity)
                     && (living instanceof PlayerLikeEntity ? cuteWorld.players.get() : cuteWorld.mobs.get())
                     && (living != client.player || !client.options.getPerspective().isFirstPerson())
               );
            if (!entitiesByClass.isEmpty()) {
               LivingEntity entity = (LivingEntity)entitiesByClass.get(random.nextInt(entitiesByClass.size()));
               if (client.player.canSee(entity)) {
                  client.world
                     .addParticleClient(
                        ParticleTypes.HEART,
                        entity.getX() + (random.nextDouble() - 0.5) * entity.getWidth(),
                        entity.getY() + entity.getHeight() + 0.2,
                        entity.getZ() + (random.nextDouble() - 0.5) * entity.getWidth(),
                        0.0,
                        0.015,
                        0.0
                     );
               }
            }

            for (int i = 0; i < 2; i++) {
               double nextDouble = client.player.getX() + (random.nextDouble() - 0.5) * 16.0;
               double y = client.player.getY() + random.nextDouble() * 4.0;
               double z = client.player.getZ() + (random.nextDouble() - 0.5) * 16.0;
               BlockPos ofFloored = BlockPos.ofFloored(nextDouble, y, z);
               if (client.world.isAir(ofFloored)) {
                  client.world.addParticleClient(i == 0 ? ParticleTypes.CHERRY_LEAVES : ParticleTypes.END_ROD, nextDouble, y, z, 0.0, 0.0, 0.0);
               }
            }
         }
      }
   }

   public static int nature(int color, String text) {
      CuteWorld.PaletteSettings paletteSettings = scenery;
      if (!paletteSettings.enabled) {
         return color;
      } else {
         int kind = -1;
         switch (text.hashCode()) {
            case -1106736996:
               if (text.equals("leaves")) {
                  kind = 2;
               }
               break;
            case 98615734:
               if (text.equals("grass")) {
                  kind = 0;
               }
               break;
            case 112903447:
               if (text.equals("water")) {
                  kind = 1;
               }
         }

         int mixValue = switch (kind) {
            case 0 -> {
               String palette = paletteSettings.palette;
               switch (palette) {
                  case "Peach":
                     yield -2890341;
                  case "Lavender":
                     yield -4601379;
                  default:
                     yield -4923458;
               }
            }
            case 1 -> {
               String natureText = paletteSettings.palette;
               switch (natureText) {
                  case "Peach":
                     yield -7217955;
                  case "Lavender":
                     yield -5001749;
                  default:
                     yield -6631444;
               }
            }
            case 2 -> {
               String natureText = paletteSettings.palette;
               switch (natureText) {
                  case "Peach":
                     yield -16234;
                  case "Lavender":
                     yield -3104262;
                  default:
                     yield -24108;
               }
            }
            default -> {
               String natureText = paletteSettings.palette;
               switch (natureText) {
                  case "Peach":
                     yield -666429;
                  case "Lavender":
                     yield -2964241;
                  default:
                     yield -864545;
               }
            }
         };

         int mix = mixValue;
         if (!text.equals("sky") && !text.equals("fog") && !text.equals("cloud")) {
            return CuteFacePainter.mix(color, mix, text.equals("leaves") ? 0.95 : 0.65);
         } else {
            double softness = Math.max(color >> 16 & 0xFF, Math.max(color >> 8 & 0xFF, color & 0xFF)) / 255.0;
            mix = CuteFacePainter.mix(-16777216, mix, softness);
            return CuteFacePainter.mix(color, mix, text.equals("cloud") ? 0.4 : 0.32);
         }
      }
   }

   private record PaletteSettings(boolean enabled, String palette) {
   }
}
