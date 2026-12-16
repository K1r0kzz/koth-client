package dev.koth.engine.utils.visualfx;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.engine.categories.visuals.WindFXModule;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.mixins.AccessorVisualRenderLayer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.EndMain;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.LoggerFactory;

public final class WindStreaks {
   private static final int CAP = 48;
   private static final int HISTORY = 16;
   private static final List<WindStreaks.Trail> TRAILS = new ArrayList<>();
   private static final Random RANDOM = new Random();
   private static Object world;
   private static double credit;
   private static double clock;
   private static double force;
   private static boolean failed;
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(262144);
   private static final Immediate BUFFERS = VertexConsumerProvider.immediate(ALLOCATOR);
   private static final RenderLayer LAYER = AccessorVisualRenderLayer.create(
      "visual_wind_streaks",
      RenderSetup.builder(
            RenderPipeline.builder(new Snippet[0])
               .withLocation(Identifier.of("kothvisuals", "pipeline/wind_streaks"))
               .withVertexShader(Identifier.of("kothvisuals", "core/wind_streaks"))
               .withFragmentShader(Identifier.of("kothvisuals", "core/wind_streaks"))
               .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
               .withUniform("Projection", UniformType.UNIFORM_BUFFER)
               .withUniform("Fog", UniformType.UNIFORM_BUFFER)
               .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
               .withBlend(BlendFunction.TRANSLUCENT)
               .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
               .withDepthWrite(false)
               .withCull(false)
               .build()
         )
         .translucent()
         .expectedBufferSize(262144)
         .build()
   );

   public static void init() {
      WorldRenderEvents.END_MAIN.register((EndMain)c -> render(c.matrices()));
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)c -> {
         clear();
         ALLOCATOR.close();
      });
   }

   public static void clear() {
      TRAILS.clear();
      force = 0.0;
      clock = 0.0;
      credit = 0.0;
      failed = false;
   }

   public static void tick(MinecraftClient c, boolean enabled, double windX, double windZ, double speed) {
      if (world != c.world) {
         clear();
         world = c.world;
      }

      if (enabled && c.world != null && c.player != null) {
         if (!c.isPaused() && !failed) {
            clock += 0.05;
            force = Math.hypot(windX, windZ);
            Vec3d camera = c.gameRenderer.getCamera().getCameraPos();
            double length = Math.max(0.001, force);
            double dx = windX / length;
            double dz = windZ / length;
            double movement = WindMath.streakSpeed(force, speed) * 0.05;
            Iterator<WindStreaks.Trail> it = TRAILS.iterator();

            while (it.hasNext()) {
               WindStreaks.Trail trail = it.next();
               Vec3d pos = trail.path.getLast();
               trail.age++;
               if (trail.age < trail.life && !(pos.squaredDistanceTo(camera) > 576.0) && !(force < 0.01)) {
                  double curl = Math.sin(clock * 2.0 + trail.phase) * 0.28;
                  Vec3d next = pos.add((dx - dz * curl) * movement, Math.sin(clock * 1.7 + trail.phase) * movement * 0.15, (dz + dx * curl) * movement);
                  BlockPos block = BlockPos.ofFloored(next);
                  if (c.world.isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)
                     && c.world.getFluidState(block).isEmpty()
                     && c.world.raycast(new RaycastContext(pos, next, ShapeType.COLLIDER, FluidHandling.ANY, c.player)).getType() == Type.MISS) {
                     trail.light = 0.2 + 0.8 * Math.clamp(c.world.getBaseLightLevel(block, c.world.getAmbientDarkness()) / 15.0, 0.0, 1.0);
                     trail.path.add(next);
                     if (trail.path.size() > 16) {
                        trail.path.removeFirst();
                     }
                  } else {
                     it.remove();
                  }
               } else {
                  it.remove();
               }
            }

            credit = Math.min(2.0, credit + WindMath.streakRate(force) * 0.05);

            while (credit >= 1.0) {
               credit--;
               if (TRAILS.size() >= 48) {
                  break;
               }

               spawn(c, camera);
            }
         }
      } else {
         clear();
      }
   }

   private static void spawn(MinecraftClient c, Vec3d camera) {
      Quaternionf rotation = c.gameRenderer.getCamera().getRotation();
      Vector3f f = new Vector3f(0.0F, 0.0F, -1.0F).rotate(rotation);
      Vector3f r = new Vector3f(1.0F, 0.0F, 0.0F).rotate(rotation);
      Vec3d forward = new Vec3d(f.x, f.y, f.z);
      Vec3d right = new Vec3d(r.x, r.y, r.z);

      for (int attempt = 0; attempt < 3; attempt++) {
         Vec3d pos = camera.add(forward.multiply(4.0 + RANDOM.nextDouble() * 12.0))
            .add(right.multiply((RANDOM.nextDouble() - 0.5) * 18.0))
            .add(0.0, (RANDOM.nextDouble() - 0.5) * 6.0, 0.0);
         BlockPos at = BlockPos.ofFloored(pos);
         if (c.world.isChunkLoaded(at.getX() >> 4, at.getZ() >> 4)
            && c.world.getBlockState(at).isAir()
            && c.world.getFluidState(at).isEmpty()
            && (c.world.isSkyVisible(at) || c.world.isSkyVisible(at.up(3)))) {
            WindStreaks.Trail trail = new WindStreaks.Trail();
            trail.path.add(pos);
            TRAILS.add(trail);
            return;
         }
      }
   }

   private static void render(MatrixStack matrices) {
      MinecraftClient c = MinecraftClient.getInstance();
      if (c.world != null
         && c.player != null
         && world == c.world
         && !failed
         && !TRAILS.isEmpty()
         && WindFX.enabled()
         && ((WindFXModule)ModuleRegistry.getModule(WindFXModule.class)).flag("airborne")
         && CameraEnvironment.surface()) {
         Vec3d camera = c.gameRenderer.getCamera().getCameraPos();
         float delta = c.getRenderTickCounter().getTickProgress(false);
         Matrix4f matrix = matrices.peek().getPositionMatrix();
         Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F).rotate(c.gameRenderer.getCamera().getRotation());

         try {
            TRAILS.sort(Comparator.comparingDouble(t -> -t.path.getLast().squaredDistanceTo(camera)));
            VertexConsumer out = BUFFERS.getBuffer(LAYER);

            for (WindStreaks.Trail trail : TRAILS) {
               int count = trail.path.size() - 1;
               if (count >= 3) {
                  double alpha = WindMath.streakAlpha(trail.age + delta, trail.life, trail.path.getLast().distanceTo(camera), force);
                  if (!(alpha < 0.002)) {
                     Vec3d[] points = new Vec3d[count];
                     Vec3d[] sides = new Vec3d[count];

                     for (int i = 0; i < count; i++) {
                        points[i] = trail.path.get(i).lerp(trail.path.get(i + 1), delta);
                     }

                     for (int i = 0; i < count; i++) {
                        Vec3d tangent = points[Math.min(count - 1, i + 1)].subtract(points[Math.max(0, i - 1)]);
                        Vec3d side = tangent.crossProduct(camera.subtract(points[i]));
                        if (side.lengthSquared() < 1.0E-8) {
                           side = new Vec3d(up.x, up.y, up.z);
                        }

                        sides[i] = side.normalize().multiply(trail.width);
                     }

                     int red = (int)(218.0 * trail.light);
                     int green = (int)(231.0 * trail.light);
                     int blue = (int)(235.0 * trail.light);

                     for (int i = 0; i < count - 1; i++) {
                        float a = (float)i / (count - 1);
                        float b = (float)(i + 1) / (count - 1);
                        vertex(out, matrix, points[i].subtract(sides[i]).subtract(camera), a, 0.0F, red, green, blue, alpha);
                        vertex(out, matrix, points[i].add(sides[i]).subtract(camera), a, 1.0F, red, green, blue, alpha);
                        vertex(out, matrix, points[i + 1].add(sides[i + 1]).subtract(camera), b, 1.0F, red, green, blue, alpha);
                        vertex(out, matrix, points[i + 1].subtract(sides[i + 1]).subtract(camera), b, 0.0F, red, green, blue, alpha);
                     }
                  }
               }
            }

            BUFFERS.draw();
         } catch (RuntimeException var20) {
            failed = true;
            LoggerFactory.getLogger("VisualFx").warn("Wind streak renderer unavailable", var20);
         }
      }
   }

   private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3d p, float u, float v, int r, int g, int b, double alpha) {
      out.vertex(matrix, (float)p.x, (float)p.y, (float)p.z).texture(u, v).color(r, g, b, (int)(alpha * 255.0));
   }

   private WindStreaks() {
   }

   private static final class Trail {
      final List<Vec3d> path = new ArrayList<>(16);
      final double phase = WindStreaks.RANDOM.nextDouble() * Math.PI * 2.0;
      final double width = 0.035 + WindStreaks.RANDOM.nextDouble() * 0.035;
      final int life = 50 + WindStreaks.RANDOM.nextInt(35);
      int age;
      double light = 0.7;
   }
}
