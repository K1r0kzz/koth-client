package dev.koth.engine.utils.visualfx;

import com.mojang.blaze3d.systems.RenderPass;
import dev.koth.engine.categories.visuals.WindFXModule;
import dev.koth.engine.core.ModuleRegistry;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.minecraft.client.MinecraftClient;

public final class WindFX {
   private static double x;
   private static double z;
   private static double previousX;
   private static double previousZ;
   private static double time;
   private static double previousTime;
   private static double sway;
   private static double previousSway;
   private static Object world;
   private static int ticks;

   private static WindFXModule settings() {
      return (WindFXModule)ModuleRegistry.getModule(WindFXModule.class);
   }

   public static boolean nativeTerrain() {
      return WindTerrainSupport.nativeTerrain();
   }

   public static boolean enabled() {
      return settings() != null && settings().isEnabled();
   }

   public static boolean weather() {
      return enabled() && settings().flag("weather");
   }

   public static boolean leaves() {
      return enabled() && settings().flag("leaves");
   }

   public static void init() {
      WindStreaks.init();
      AtmosphericWind.setSource(seconds -> enabled() ? new AtmosphericWind.Flow(x, z) : AtmosphericWind.fallback(seconds));
      ClientTickEvents.END_CLIENT_TICK.register(WindFX::tick);
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)c -> WindTerrainSupport.close());
   }

   private static void tick(MinecraftClient c) {
      if (world != c.world) {
         world = c.world;
         previousSway = 0.0;
         sway = 0.0;
         previousTime = 0.0;
         time = 0.0;
         previousZ = 0.0;
         previousX = 0.0;
         z = 0.0;
         x = 0.0;
      }

      if (c.world == null || c.player == null) {
         WindStreaks.clear();
      } else if (!c.isPaused()) {
         previousX = x;
         previousZ = z;
         previousTime = time;
         previousSway = sway;
         ticks++;
         WindFXModule s = settings();
         boolean on = enabled();
         time = time + 0.05 * (on ? s.number("speed") : 1.0);
         double rain = s.flag("weather") ? c.world.getRainGradient(1.0F) : 0.0;
         boolean thunder = s.flag("weather") && c.world.isThundering();
         double force = on ? WindMath.strength(s.number("strength"), rain, thunder) * 0.45 : 0.0;
         if (on && s.flag("gusts")) {
            force *= WindMath.gust(time, s.number("frequency"));
         }

         force = Math.min(3.0, force);
         double angle = Math.toRadians(s.number("direction"));
         x = x + (Math.cos(angle) * force - x) * 0.08;
         z = z + (Math.sin(angle) * force - z) * 0.08;
         sway = sway + ((on && s.flag("sway") ? 1 : 0) - sway) * 0.12;
         WindStreaks.tick(c, on && s.flag("airborne"), x, z, s.number("speed"));
      }
   }

   public static void beginFrame() {
      if (nativeTerrain()) {
         MinecraftClient c = MinecraftClient.getInstance();
         float a = c.getRenderTickCounter().getTickProgress(false);
         double amount = c.world == null ? 0.0 : previousSway + (sway - previousSway) * a;
         WindTerrainSupport.update(
            (float)((previousX + (x - previousX) * a) * amount),
            (float)((previousZ + (z - previousZ) * a) * amount),
            (float)(previousTime + (time - previousTime) * a)
         );
      }
   }

   public static void bind(RenderPass pass) {
      WindTerrainSupport.bind(pass);
   }

   private WindFX() {
   }
}
