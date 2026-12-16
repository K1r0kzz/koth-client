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
import dev.koth.engine.categories.visuals.DynamicMistModule;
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
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.MappableRingBuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.math.Direction.Type;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.world.biome.Biome;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.slf4j.LoggerFactory;

public final class DynamicMist {
   private static final List<DynamicMist.Puff> PARTICLES = new ArrayList<>();
   private static final Random RANDOM = new Random();
   private static final ByteBuffer VERTICES = ByteBuffer.allocateDirect(20736).order(ByteOrder.nativeOrder());
   private static MappableRingBuffer vertices;
   private static Object world;
   private static int ticks;
   private static double blend;
   private static double clock;
   private static double weather = 1.0;
   private static boolean failed;
   private static final Matrix4f OPTIONS = new Matrix4f();
   private static final Vector4f WHITE = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
   private static final Vector3f ZERO = new Vector3f();
   private static final RenderPipeline PIPELINE = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("kothvisuals", "pipeline/dynamic_mist"))
      .withVertexShader(Identifier.of("kothvisuals", "core/lavafall_mist"))
      .withFragmentShader(Identifier.of("kothvisuals", "core/dynamic_mist"))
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
      ClientTickEvents.END_CLIENT_TICK.register(DynamicMist::tick);
      WorldRenderEvents.END_MAIN.register((EndMain)c -> render(c.matrices()));
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)c -> clear());
   }

   private static boolean enabled() {
      return ModuleRegistry.getModule(DynamicMistModule.class) != null && ModuleRegistry.getModule(DynamicMistModule.class).isEnabled();
   }

   private static void clear() {
      PARTICLES.clear();
      blend = 0.0;
      clock = 0.0;
      weather = 1.0;
      failed = false;
      if (vertices != null) {
         vertices.close();
         vertices = null;
      }
   }

   private static boolean forest(MinecraftClient c, BlockPos p) {
      RegistryEntry<Biome> biome = c.world.getBiome(p);
      return biome.isIn(BiomeTags.IS_FOREST) || biome.isIn(BiomeTags.IS_JUNGLE) || biome.isIn(BiomeTags.IS_TAIGA);
   }

   private static double ground(MinecraftClient c, int x, int z, int top, int depth) {
      if (!c.world.isChunkLoaded(x >> 4, z >> 4)) {
         return Double.NaN;
      } else {
         for (int i = 0; i < depth; i++) {
            BlockPos p = new BlockPos(x, top - i, z);
            BlockState state = c.world.getBlockState(p);
            if (!state.isIn(BlockTags.LEAVES) && !state.isIn(BlockTags.LOGS)) {
               if (!c.world.getFluidState(p).isEmpty()) {
                  return Double.NaN;
               }

               VoxelShape shape = state.getCollisionShape(c.world, p);
               if (!shape.isEmpty()) {
                  return p.getY() + shape.getMax(Axis.Y);
               }
            }
         }

         return Double.NaN;
      }
   }

   private static double depression(MinecraftClient c, int x, int z, double base) {
      double sum = 0.0;
      int count = 0;

      for (Direction d : Type.HORIZONTAL) {
         double y = ground(c, x + d.getOffsetX() * 5, z + d.getOffsetZ() * 5, (int)base + 6, 13);
         if (Double.isFinite(y)) {
            sum += y;
            count++;
         }
      }

      return count >= 3 ? Math.max(0.0, sum / count - base) : 0.0;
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
            DynamicMistModule s = (DynamicMistModule)ModuleRegistry.getModule(DynamicMistModule.class);
            Vec3d camera = c.gameRenderer.getCamera().getCameraPos();
            boolean active = s.flag("ground") || s.flag("valley") || s.flag("forest");
            blend = DynamicMistMath.approach(blend, active ? 1.0 : 0.0);
            double rain = c.world.getRainGradient(1.0F);
            weather = DynamicMistMath.approach(weather, DynamicMistMath.weather(s.flag("weather"), rain, false));
            clock = clock + 0.05 * s.number("speed");
            int cap = DynamicMistMath.cap(s.text("quality"));
            double radius = s.number("distance");
            double height = s.number("height");
            AtmosphericWind.Flow wind = AtmosphericWind.sample(ticks * 0.05);
            Iterator<DynamicMist.Puff> it = PARTICLES.iterator();

            while (it.hasNext()) {
               DynamicMist.Puff p = it.next();
               p.previous = p.pos;
               p.age++;
               if (!(p.age >= p.life) && !(p.pos.squaredDistanceTo(camera) > radius * radius)) {
                  p.strength = DynamicMistMath.approach(
                     p.strength, DynamicMistMath.placement(s.flag("ground"), s.flag("valley"), s.flag("forest"), p.forest, p.depression)
                  );
                  if (p.age % 10 == 0) {
                     BlockPos at = BlockPos.ofFloored(p.pos);
                     p.light = p.light + (0.16 + 0.84 * c.world.getBaseLightLevel(at, c.world.getAmbientDarkness()) / 15.0 - p.light) * 0.35;
                     double floor = ground(c, at.getX(), at.getZ(), (int)Math.floor(p.pos.y), 12);
                     if (Double.isFinite(floor)) {
                        p.base = floor;
                     } else {
                        p.life = Math.min(p.life, (double)(p.age + 30));
                     }
                  }

                  double target = p.base + 0.12 + p.offset * height * (1.0 + (weather - 1.0) * 0.15);
                  Vec3d move = new Vec3d(
                     (wind.x() * 0.3 + Math.sin(p.phase + clock * 0.4) * 0.09) * 0.05 * s.number("speed"),
                     Math.clamp((target - p.pos.y) * 0.025, -0.025, 0.025),
                     (wind.z() * 0.3 + Math.cos(p.phase + clock * 0.31) * 0.09) * 0.05 * s.number("speed")
                  );
                  Vec3d next = p.pos.add(move);
                  BlockPos block = BlockPos.ofFloored(next);
                  if (!c.world.isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
                     it.remove();
                  } else {
                     BlockHitResult hit = c.world.raycast(new RaycastContext(p.pos, next, ShapeType.COLLIDER, FluidHandling.ANY, c.player));
                     if (hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS) {
                        p.pos = next;
                     } else {
                        Vec3d n = Vec3d.of(hit.getSide().getVector());
                        Vec3d tangent = move.subtract(n.multiply(move.dotProduct(n)));
                        Vec3d slide = p.pos.add(tangent);
                        if (c.world.raycast(new RaycastContext(p.pos, slide, ShapeType.COLLIDER, FluidHandling.ANY, c.player)).getType()
                           == net.minecraft.util.hit.HitResult.Type.MISS) {
                           p.pos = slide;
                        }

                        p.life = Math.min(p.life, (double)(p.age + 35));
                     }
                  }
               } else {
                  it.remove();
               }
            }

            while (PARTICLES.size() > cap) {
               PARTICLES.removeFirst();
            }

            if (active && !(s.number("density") <= 0.0) && PARTICLES.size() < cap) {
               for (int attempt = 0; attempt < 2 && PARTICLES.size() < cap; attempt++) {
                  if (!(RANDOM.nextDouble() > Math.min(1.0, s.number("density") * weather))) {
                     double angle = RANDOM.nextDouble() * Math.PI * 2.0;
                     double dist = Math.sqrt(RANDOM.nextDouble()) * (radius - 3.0);
                     int x = (int)Math.floor(camera.x + Math.cos(angle) * dist);
                     int z = (int)Math.floor(camera.z + Math.sin(angle) * dist);
                     double base = ground(c, x, z, (int)Math.floor(camera.y), 32);
                     if (Double.isFinite(base)) {
                        BlockPos at = new BlockPos(x, (int)base, z);
                        boolean woodland = forest(c, at);
                        double valley = s.flag("valley") ? depression(c, x, z, base) : 0.0;
                        double strength = DynamicMistMath.placement(s.flag("ground"), s.flag("valley"), s.flag("forest"), woodland, valley);
                        if (!(strength <= 0.0)) {
                           double offset = 0.08 + RANDOM.nextDouble() * 0.4;
                           Vec3d pos = new Vec3d(x + 0.5, base + 0.12 + offset * height, z + 0.5);
                           BlockPos pblock = BlockPos.ofFloored(pos);
                           if (c.world.getBlockState(pblock).getCollisionShape(c.world, pblock).isEmpty()
                              && c.world.getFluidState(pblock).isEmpty()
                              && c.world
                                    .raycast(new RaycastContext(new Vec3d(pos.x, base + 0.02, pos.z), pos, ShapeType.COLLIDER, FluidHandling.ANY, c.player))
                                    .getType()
                                 == net.minecraft.util.hit.HitResult.Type.MISS) {
                              DynamicMist.Puff p = new DynamicMist.Puff();
                              p.pos = p.previous = pos;
                              p.base = base;
                              p.offset = offset;
                              p.forest = woodland;
                              p.depression = valley;
                              p.strength = strength;
                              p.light = 0.16 + 0.84 * c.world.getBaseLightLevel(pblock, c.world.getAmbientDarkness()) / 15.0;
                              p.size = 2.0 + RANDOM.nextDouble() * 2.0;
                              p.life = 180 + RANDOM.nextInt(120);
                              p.phase = RANDOM.nextDouble() * 6.283;
                              PARTICLES.add(p);
                           }
                        }
                     }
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
         DynamicMistModule s = (DynamicMistModule)ModuleRegistry.getModule(DynamicMistModule.class);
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

         for (DynamicMist.Puff p : PARTICLES) {
            double age = p.age + delta;
            double t = age / p.life;
            double alpha = LavafallMistMath.fade(age, p.life)
               * JungleMistMath.fade(p.pos.distanceTo(camera), s.number("distance"))
               * blend
               * s.number("density")
               * p.strength
               * weather
               * DynamicMistMath.altitude(p.pos.y - p.base, s.number("height"));
            if (!(alpha < 0.002)) {
               Vec3d pos = p.previous.lerp(p.pos, delta).subtract(camera);
               double size = p.size * (1.0 + t * 0.25);
               int color = 0;

               for (int shift = 0; shift <= 16; shift += 8) {
                  color |= (int)((tint >>> shift & 0xFF) * p.light) << shift;
               }

               alpha *= 0.34;
               double angle = Math.sin(p.phase + 0.0015 * age) * 0.08;
               double cos = Math.cos(angle);
               double sin = Math.sin(angle);
               Vec3d r = right.multiply(cos).add(up.multiply(sin)).multiply(size);
               Vec3d u = up.multiply(cos).subtract(right.multiply(sin)).multiply(Math.min(s.number("height") * 0.55, size * 0.45));
               int seed = (int)(p.phase * 8.0);
               float base = seed * 8;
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
                  vertices = new MappableRingBuffer(() -> "Dynamic mist", 42, VERTICES.capacity());
               }

               GpuBuffer buffer = vertices.getBlocking();
               CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
               encoder.writeToBuffer(buffer.slice(0L, VERTICES.remaining()), VERTICES);
               OPTIONS.identity().m00((float)(clock + delta * 0.05 * s.number("speed"))).m01(0.0F);
               GpuBufferSlice transform = RenderSystem.getDynamicUniforms()
                  .write(new Matrix4f(RenderSystem.getModelViewMatrix()).mul(matrices.peek().getPositionMatrix()), WHITE, ZERO, OPTIONS);
               RenderPass pass = encoder.createRenderPass(() -> "Dynamic ground mist", c.getFramebuffer().getColorAttachmentView(), OptionalInt.empty());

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
               LoggerFactory.getLogger("VisualFx").warn("Dynamic Mist rendering unavailable", var39);
            }
         }
      }
   }

   private DynamicMist() {
   }

   private static class Puff {
      Vec3d pos;
      Vec3d previous;
      double size;
      double life;
      double phase;
      double base;
      double offset;
      double depression;
      double strength;
      double light;
      int age;
      boolean forest;
   }
}
