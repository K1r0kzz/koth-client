package dev.koth.engine.utils.visualfx;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.engine.categories.visuals.PollenDriftModule;
import dev.koth.engine.core.ModuleRegistry;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.OptionalInt;
import java.util.Random;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.EndMain;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.MappableRingBuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.slf4j.LoggerFactory;

public final class PollenDrift {
   private static final List<PollenDrift.Puff> PARTICLES = new ArrayList<>();
   private static final Random RANDOM = new Random();
   private static final ByteBuffer VERTICES = ByteBuffer.allocateDirect(18432).order(ByteOrder.nativeOrder());
   private static MappableRingBuffer vertices;
   private static Object world;
   private static int ticks;
   private static double blend;
   private static double clock;
   private static double credit;
   private static boolean failed;
   private static final Matrix4f OPTIONS = new Matrix4f();
   private static final Vector4f WHITE = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
   private static final Vector3f ZERO = new Vector3f();
   private static final RenderPipeline PIPELINE = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("kothvisuals", "pipeline/pollendrift"))
      .withVertexShader(Identifier.of("kothvisuals", "core/lavafall_mist"))
      .withFragmentShader(Identifier.of("kothvisuals", "core/lavafall_mist"))
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("Fog", UniformType.UNIFORM_BUFFER)
      .withSampler("SceneDepth")
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.TRIANGLES)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .withCull(false)
      .build();

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(PollenDrift::tick);
      WorldRenderEvents.END_MAIN.register((EndMain)c -> render(c.matrices()));
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)c -> clear());
   }

   private static boolean enabled() {
      return ModuleRegistry.getModule(PollenDriftModule.class) != null && ModuleRegistry.getModule(PollenDriftModule.class).isEnabled();
   }

   private static void clear() {
      PARTICLES.clear();
      blend = 0.0;
      clock = 0.0;
      credit = 0.0;
      failed = false;
      if (vertices != null) {
         vertices.close();
         vertices = null;
      }
   }

   private static boolean meadow(MinecraftClient c, BlockPos p) {
      return PollenDriftMath.supported(c.world.getBiome(p).getKey().map(k -> k.getValue().toString()).orElse(""));
   }

   private static boolean shaderPack() {
      return ShaderPackSupport.active();
   }

   private static void tick(MinecraftClient c) {
      if (world != c.world || !enabled()) {
         world = c.world;
         clear();
      }

      if (enabled() && c.world != null && c.player != null && !c.isPaused()) {
         if (shaderPack()) {
            clear();
         } else {
            ticks++;
            clock += 0.05;
            Vec3d camera = c.gameRenderer.getCamera().getCameraPos();
            boolean active = meadow(c, c.player.getBlockPos());
            blend = JungleMistMath.approach(blend, active);
            PollenDriftModule s = (PollenDriftModule)ModuleRegistry.getModule(PollenDriftModule.class);
            double radius = s.number("distance");
            AtmosphericWind.Flow wind = AtmosphericWind.sample(clock);
            Iterator<PollenDrift.Puff> it = PARTICLES.iterator();

            while (it.hasNext()) {
               PollenDrift.Puff p = it.next();
               p.previous = p.pos;
               p.age++;
               if (!(p.age >= p.life) && !(p.pos.squaredDistanceTo(camera) > radius * radius)) {
                  double speed = s.number("speed");
                  double influence = s.number("wind");
                  double phase = p.phase + clock * 0.5;
                  Vec3d next = p.pos
                     .add(
                        (wind.x() * influence * 0.35 + Math.sin(phase) * 0.05) * 0.05 * speed,
                        Math.sin(phase * 0.8) * 0.002 * speed,
                        (wind.z() * influence * 0.35 + Math.cos(phase * 0.7) * 0.05) * 0.05 * speed
                     );
                  BlockPos at = BlockPos.ofFloored(next);
                  if (!c.world.isChunkLoaded(at.getX() >> 4, at.getZ() >> 4)) {
                     it.remove();
                  } else {
                     BlockHitResult hit = c.world.raycast(new RaycastContext(p.pos, next, ShapeType.COLLIDER, FluidHandling.ANY, c.player));
                     if (hit.getType() == Type.MISS) {
                        p.pos = next;
                     } else {
                        p.life = Math.min(p.life, (double)(p.age + 15));
                     }

                     double light = s.flag("sun")
                        ? PollenDriftMath.sunlight(c.world.getLightLevel(LightType.SKY, at), c.world.getTimeOfDay(), c.world.getRainGradient(1.0F))
                        : 1.0;
                     p.visibility = p.visibility + (light - p.visibility) * 0.06;
                  }
               } else {
                  it.remove();
               }
            }

            if (!active) {
               credit = 0.0;
            } else {
               credit = Math.min(2.0, credit + s.number("density") * 0.05);

               while (credit >= 1.0) {
                  credit--;
                  if (PARTICLES.size() < 128) {
                     spawn(c, radius);
                  }
               }
            }
         }
      }
   }

   private static boolean vegetation(BlockState state) {
      return state.isIn(BlockTags.FLOWERS)
         || state.isOf(Blocks.SHORT_GRASS)
         || state.isOf(Blocks.TALL_GRASS)
         || state.isOf(Blocks.FERN)
         || state.isOf(Blocks.LARGE_FERN);
   }

   private static void spawn(MinecraftClient c, double radius) {
      Vec3d camera = c.gameRenderer.getCamera().getCameraPos();

      for (int attempt = 0; attempt < 4; attempt++) {
         double angle = RANDOM.nextDouble() * Math.PI * 2.0;
         double dist = Math.sqrt(RANDOM.nextDouble()) * (attempt < 2 ? Math.min(8.0, radius - 2.0) : radius - 2.0);
         BlockPos start = BlockPos.ofFloored(camera.x + Math.cos(angle) * dist, camera.y + 5.0, camera.z + Math.sin(angle) * dist);
         if (c.world.isChunkLoaded(start.getX() >> 4, start.getZ() >> 4) && meadow(c, start)) {
            for (int y = 0; y < 18; y++) {
               BlockPos plant = start.down(y);
               if (vegetation(c.world.getBlockState(plant))) {
                  Vec3d pos = Vec3d.ofCenter(plant).add(0.0, 0.6 + RANDOM.nextDouble() * 0.5, 0.0);
                  BlockPos at = BlockPos.ofFloored(pos);
                  if (c.world.getBlockState(at).getCollisionShape(c.world, at).isEmpty() && c.world.getFluidState(at).isEmpty()) {
                     PollenDrift.Puff p = new PollenDrift.Puff();
                     p.pos = p.previous = pos;
                     p.phase = RANDOM.nextDouble() * 6.283;
                     p.size = 0.65 + RANDOM.nextDouble() * 0.7;
                     p.life = 180 + RANDOM.nextInt(120);
                     p.white = RANDOM.nextDouble() < 0.3 ? 0.85 : RANDOM.nextDouble() * 0.2;
                     PollenDriftModule s = (PollenDriftModule)ModuleRegistry.getModule(PollenDriftModule.class);
                     p.visibility = s.flag("sun")
                        ? PollenDriftMath.sunlight(c.world.getLightLevel(LightType.SKY, at), c.world.getTimeOfDay(), c.world.getRainGradient(1.0F))
                        : 1.0;
                     PARTICLES.add(p);
                     return;
                  }
               }
            }
         }
      }
   }

   private static void vertex(Vec3d p, float u, float v, int rgb, double alpha) {
      VERTICES.putFloat((float)p.x)
         .putFloat((float)p.y)
         .putFloat((float)p.z)
         .putFloat(u)
         .putFloat(v)
         .put((byte)(rgb >> 16))
         .put((byte)(rgb >> 8))
         .put((byte)rgb)
         .put((byte)(Math.clamp(alpha, 0.0, 1.0) * 255.0));
   }

   private static void render(MatrixStack matrices) {
      MinecraftClient c = MinecraftClient.getInstance();
      if (enabled()
         && !shaderPack()
         && world == c.world
         && c.world != null
         && !failed
         && !PARTICLES.isEmpty()
         && CameraEnvironment.surface()
         && c.getFramebuffer().getDepthAttachmentView() != null) {
         PollenDriftModule s = (PollenDriftModule)ModuleRegistry.getModule(PollenDriftModule.class);
         Vec3d camera = c.gameRenderer.getCamera().getCameraPos();
         float delta = c.getRenderTickCounter().getTickProgress(false);
         Quaternionf q = c.gameRenderer.getCamera().getRotation();
         Vector3f rr = new Vector3f(1.0F, 0.0F, 0.0F).rotate(q);
         Vector3f uu = new Vector3f(0.0F, 1.0F, 0.0F).rotate(q);
         Vec3d right = new Vec3d(rr.x, rr.y, rr.z);
         Vec3d up = new Vec3d(uu.x, uu.y, uu.z);
         PARTICLES.sort(Comparator.comparingDouble(p -> -p.pos.squaredDistanceTo(camera)));
         VERTICES.clear();
         int tint = s.color("color");

         for (PollenDrift.Puff p : PARTICLES) {
            double age = p.age + delta;
            double t = age / p.life;
            double alpha = LavafallMistMath.fade(age, p.life) * JungleMistMath.fade(p.pos.distanceTo(camera), s.number("distance")) * blend * p.visibility;
            if (!(alpha < 0.002)) {
               Vec3d pos = p.previous.lerp(p.pos, delta).subtract(camera);
               double size = p.size * s.number("size") * (s.flag("glow") ? 2.5 : 1.0);
               int color = PollenDriftMath.tint(tint, p.white);
               alpha *= 0.5;
               double angle = p.phase + Math.sin(p.phase + age * 0.03) * 0.5;
               double cos = Math.cos(angle);
               double sin = Math.sin(angle);
               Vec3d r = right.multiply(cos).add(up.multiply(sin)).multiply(size);
               Vec3d u = up.multiply(cos).subtract(right.multiply(sin)).multiply(size);
               int seed = (int)(p.phase * 8.0);
               float base = seed * 8 + 4;
               Vec3d a = pos.subtract(r).subtract(u);
               Vec3d b = pos.add(r).subtract(u);
               Vec3d d = pos.subtract(r).add(u);
               Vec3d e = pos.add(r).add(u);
               vertex(a, base, 1.0F, color, alpha);
               vertex(b, base + 1.0F, 1.0F, color, alpha);
               vertex(e, base + 1.0F, 0.0F, color, alpha);
               vertex(a, base, 1.0F, color, alpha);
               vertex(e, base + 1.0F, 0.0F, color, alpha);
               vertex(d, base, 0.0F, color, alpha);
            }
         }

         int count = VERTICES.position() / 24;
         if (count != 0) {
            VERTICES.flip();

            try {
               if (vertices == null) {
                  vertices = new MappableRingBuffer(() -> "PollenDrift mist", 42, VERTICES.capacity());
               }

               GpuBuffer buffer = vertices.getBlocking();
               CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
               encoder.writeToBuffer(buffer.slice(0L, VERTICES.remaining()), VERTICES);
               OPTIONS.identity().m00((float)(clock + delta * 0.05)).m01(s.flag("glow") ? 1.0F : 0.0F);
               GpuBufferSlice transform = RenderSystem.getDynamicUniforms()
                  .write(new Matrix4f(RenderSystem.getModelViewMatrix()).mul(matrices.peek().getPositionMatrix()), WHITE, ZERO, OPTIONS);
               RenderPass pass = encoder.createRenderPass(() -> "PollenDrift pollen", c.getFramebuffer().getColorAttachmentView(), OptionalInt.empty());

               try {
                  pass.setPipeline(PIPELINE);
                  RenderSystem.bindDefaultUniforms(pass);
                  pass.setUniform("DynamicTransforms", transform);
                  pass.bindTexture("SceneDepth", c.getFramebuffer().getDepthAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
                  pass.setVertexBuffer(0, buffer);
                  pass.draw(0, count);
               } catch (Throwable var38) {
                  if (pass != null) {
                     try {
                        pass.close();
                     } catch (Throwable var37) {
                        var38.addSuppressed(var37);
                     }
                  }

                  throw var38;
               }

               if (pass != null) {
                  pass.close();
               }

               vertices.rotate();
            } catch (RuntimeException var39) {
               failed = true;
               LoggerFactory.getLogger("VisualFx").warn("PollenDrift rendering unavailable", var39);
            }
         }
      }
   }

   private PollenDrift() {
   }

   private static class Puff {
      Vec3d pos;
      Vec3d previous;
      double size;
      double life;
      double phase;
      double visibility = 1.0;
      double white;
      int age;
   }
}
