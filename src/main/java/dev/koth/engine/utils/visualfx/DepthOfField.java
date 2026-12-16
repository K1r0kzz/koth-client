package dev.koth.engine.utils.visualfx;

import dev.koth.engine.categories.visuals.DepthOfFieldModule;
import dev.koth.engine.core.ModuleRegistry;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.util.ObjectAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.slf4j.LoggerFactory;

public final class DepthOfField {
   private static final Identifier ID = Identifier.of("kothvisuals", "depth_of_field");
   private static final ByteBuffer DATA = ByteBuffer.allocateDirect(128).order(ByteOrder.nativeOrder());
   private static final Matrix4f MATRIX = new Matrix4f();
   private static Object world;
   private static int ticks;
   private static boolean initialized;
   private static boolean shaders;
   private static boolean failed;
   private static double focus = 12.0;
   private static double previous = 12.0;
   private static double target = 12.0;
   private static String mode = "";

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(DepthOfField::tick);
   }

   private static boolean enabled() {
      return ModuleRegistry.getModule(DepthOfFieldModule.class) != null && ModuleRegistry.getModule(DepthOfFieldModule.class).isEnabled();
   }

   private static Vec3d forward(MinecraftClient c) {
      Vector3f v = new Vector3f(0.0F, 0.0F, -1.0F).rotate(c.gameRenderer.getCamera().getRotation());
      return new Vec3d(v.x, v.y, v.z);
   }

   private static void tick(MinecraftClient c) {
      if (world != c.world || !enabled()) {
         world = c.world;
         initialized = false;
         failed = false;
         mode = "";
         shaders = FabricLoader.getInstance().isModLoaded("iris");
      }

      if (enabled() && c.world != null && c.player != null && !c.isPaused() && c.currentScreen == null) {
         if (ticks++ % 20 == 0) {
            shaders = false;
            if (FabricLoader.getInstance().isModLoaded("iris")) {
               try {
                  Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                  shaders = (Boolean)api.getMethod("isShaderPackInUse").invoke(api.getMethod("getInstance").invoke(null));
               } catch (LinkageError | ReflectiveOperationException var13) {
                  shaders = true;
               }
            }
         }

         if (!shaders) {
            DepthOfFieldModule s = (DepthOfFieldModule)ModuleRegistry.getModule(DepthOfFieldModule.class);
            String next = s.text("mode");
            if (!initialized || ticks % 4 == 0 || !next.equals(mode) || next.equals("Manual")) {
               Vec3d camera = c.gameRenderer.getCamera().getCameraPos();
               Vec3d direction = forward(c);
               target = s.number("distance");
               if (next.equals("Crosshair")) {
                  if (c.crosshairTarget != null && c.crosshairTarget.getType() != Type.MISS) {
                     target = Math.max(0.1, c.crosshairTarget.getPos().subtract(camera).dotProduct(direction));
                  }
               } else if (next.equals("Automatic")) {
                  double maximum = Math.min(128.0, ((Integer)c.options.getViewDistance().getValue()).intValue() * 16.0);
                  Vec3d end = camera.add(direction.multiply(maximum));
                  BlockHitResult hit = c.world.raycast(new RaycastContext(camera, end, ShapeType.OUTLINE, FluidHandling.ANY, c.player));
                  target = hit.getType() == Type.MISS ? maximum : camera.distanceTo(hit.getPos());
                  Box search = new Box(camera, end).expand(1.0);

                  for (Entity e : c.world.getOtherEntities(c.getCameraEntity(), search, ex -> !ex.isSpectator() && ex.canHit())) {
                     Optional<Vec3d> intersection = e.getBoundingBox().expand(e.getTargetingMargin()).raycast(camera, end);
                     if (intersection.isPresent()) {
                        target = Math.min(target, camera.distanceTo(intersection.get()));
                     }
                  }
               }

               mode = next;
            }

            if (!initialized) {
               focus = target;
               initialized = true;
            }

            previous = focus;
            focus = FocusMath.approach(focus, target, s.number("speed"), 0.05, s.flag("smooth"));
         }
      }
   }

   private static void vec(double a, double b, double c, double d) {
      DATA.putFloat((float)a).putFloat((float)b).putFloat((float)c).putFloat((float)d);
   }

   public static void render(ObjectAllocator pool) {
      MinecraftClient c = MinecraftClient.getInstance();
      if (enabled()
         && world == c.world
         && c.world != null
         && c.player != null
         && initialized
         && c.currentScreen == null
         && !ShaderPackSupport.active()
         && !failed
         && c.getFramebuffer().getDepthAttachment() != null
         && VisualProjection.copyWorldMatrix(MATRIX)) {
         DepthOfFieldModule s = (DepthOfFieldModule)ModuleRegistry.getModule(DepthOfFieldModule.class);
         if (!(s.number("blur") <= 0.0) && (s.flag("foreground") || s.flag("background"))) {
            double f = previous + (focus - previous) * c.getRenderTickCounter().getTickProgress(false);
            Vec3d direction = forward(c);
            DATA.clear();
            float[] matrix = new float[16];
            MATRIX.invert().get(matrix);

            for (float value : matrix) {
               DATA.putFloat(value);
            }

            vec(f, s.number("range"), s.number("blur"), FocusMath.samples(s.text("quality")));
            vec(s.flag("foreground") ? 1.0 : 0.0, s.flag("background") ? 1.0 : 0.0, s.flag("bokeh") ? s.number("bokehIntensity") : 0.0, 0.0);
            vec(direction.x, direction.y, direction.z, 0.0);
            vec(0.0, 0.0, 0.0, 0.0);
            DATA.flip();

            try {
               PostEffectProcessor effect = c.getShaderLoader().loadPostEffect(ID, DefaultFramebufferSet.MAIN_ONLY);
               if (effect == null) {
                  return;
               }

               PostEffectUniforms.upload(effect, "FocusConfig", DATA);
               effect.render(c.getFramebuffer(), pool);
            } catch (RuntimeException var11) {
               failed = true;
               LoggerFactory.getLogger("VisualFx").warn("Depth of Field disabled for incompatible post-processing", var11);
            }
         }
      }
   }

   private DepthOfField() {
   }
}
