package dev.koth.engine.utils.visualfx;

import dev.koth.engine.categories.visuals.VolumetricLightModule;
import dev.koth.engine.core.ModuleRegistry;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.util.ObjectAllocator;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.slf4j.LoggerFactory;

public final class VolumetricLight {
   private static final ByteBuffer DATA = ByteBuffer.allocateDirect(192).order(ByteOrder.nativeOrder());
   private static final Matrix4f VP = new Matrix4f();
   private static final Matrix4f INV = new Matrix4f();
   private static final float[] MATRIX = new float[16];
   private static float sun;
   private static float moon;
   private static float rain;
   private static boolean captured;
   private static boolean failed;
   private static Object world;
   private static long last;
   private static double visibility;

   public static void beginFrame() {
      captured = false;
   }

   public static void capture(float sunAngle, float moonAngle, float weatherAlpha) {
      sun = sunAngle;
      moon = moonAngle;
      rain = 1.0F - weatherAlpha;
      captured = true;
   }

   private static boolean externalShaders() {
      if (!FabricLoader.getInstance().isModLoaded("iris")) {
         return false;
      } else {
         try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            return (Boolean)api.getMethod("isShaderPackInUse").invoke(api.getMethod("getInstance").invoke(null));
         } catch (LinkageError | ReflectiveOperationException var1) {
            return true;
         }
      }
   }

   private static void vec(double a, double b, double c, double d) {
      DATA.putFloat((float)a).putFloat((float)b).putFloat((float)c).putFloat((float)d);
   }

   public static void render(ObjectAllocator pool) {
      MinecraftClient c = MinecraftClient.getInstance();
      long now = System.nanoTime();
      double dt = last == 0L ? 0.0 : (now - last) * 1.0E-9;
      last = now;
      if (world != c.world) {
         world = c.world;
         visibility = 0.0;
         failed = false;
      }

      if (c.world == null
         || ModuleRegistry.getModule(VolumetricLightModule.class) == null
         || !ModuleRegistry.getModule(VolumetricLightModule.class).isEnabled()) {
         visibility = 0.0;
         failed = false;
      } else if (!failed
         && captured
         && CameraEnvironment.surface()
         && !externalShaders()
         && c.getFramebuffer().getDepthAttachment() != null
         && VisualProjection.copyWorldMatrix(VP)) {
         VolumetricLightModule s = (VolumetricLightModule)ModuleRegistry.getModule(VolumetricLightModule.class);
         double x = -Math.sin(sun);
         double y = Math.cos(sun);
         double power = 1.0;
         if (y <= 0.0 && !s.flag("sunOnly")) {
            x = Math.sin(moon);
            y = -Math.cos(moon);
            power = 0.16;
         }

         double target = VolumetricLightMath.visibility(y, rain) * power;
         visibility = VolumetricLightMath.approach(visibility, target, dt);
         if (!(visibility < 0.001) && !(s.number("intensity") <= 0.0) && !(s.number("density") <= 0.0)) {
            DATA.clear();
            INV.set(VP).invert().get(MATRIX);

            for (float f : MATRIX) {
               DATA.putFloat(f);
            }

            VP.get(MATRIX);

            for (float f : MATRIX) {
               DATA.putFloat(f);
            }

            vec(x, y, 0.0, visibility);
            vec(s.number("intensity"), s.number("density"), s.number("length"), s.number("distance"));
            int color = s.color("color");
            vec((color >> 16 & 0xFF) / 255.0, (color >> 8 & 0xFF) / 255.0, (color & 0xFF) / 255.0, s.flag("smooth") ? 1.0 : 0.0);
            vec(VolumetricLightMath.samples(s.text("quality")), 6.0, 0.0, 0.0);
            DATA.flip();

            try {
               String quality = s.text("quality").toLowerCase(Locale.ROOT);
               PostEffectProcessor effect = c.getShaderLoader()
                  .loadPostEffect(Identifier.of("kothvisuals", "volumetric_light_" + quality), DefaultFramebufferSet.MAIN_ONLY);
               if (effect == null) {
                  return;
               }

               PostEffectUniforms.upload(effect, "LightConfig", DATA);
               effect.render(c.getFramebuffer(), pool);
            } catch (RuntimeException var19) {
               failed = true;
               LoggerFactory.getLogger("VisualFx").warn("Volumetric Light unavailable for current pipeline", var19);
            }
         }
      } else {
         visibility = 0.0;
      }
   }

   private VolumetricLight() {
   }
}
