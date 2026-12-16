package dev.koth.engine.utils.visualfx;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.engine.categories.visuals.FallingLeavesModule;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.mixins.AccessorVisualRenderLayer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.EndMain;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;

public final class FallingLeaves {
   private static final List<FallingLeaves.Leaf> LEAVES = new ArrayList<>();
   private static final List<BlockPos> SOURCES = new ArrayList<>();
   private static final Random RANDOM = new Random();
   private static Object world;
   private static int ticks;
   private static double emissions;
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(262144);
   private static final Immediate BUFFERS = VertexConsumerProvider.immediate(ALLOCATOR);
   private static final RenderLayer LAYER = AccessorVisualRenderLayer.create(
      "koth_falling_leaves",
      RenderSetup.builder(
            RenderPipeline.builder(new Snippet[0])
               .withLocation(Identifier.of("kothvisuals", "pipeline/falling_leaves"))
               .withVertexShader(Identifier.of("kothvisuals", "core/player_sprite"))
               .withFragmentShader(Identifier.of("kothvisuals", "core/player_sprite"))
               .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
               .withUniform("Projection", UniformType.UNIFORM_BUFFER)
               .withSampler("Sampler0")
               .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
               .withBlend(BlendFunction.TRANSLUCENT)
               .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
               .withDepthWrite(false)
               .withCull(false)
               .build()
         )
         .texture("Sampler0", SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE)
         .translucent()
         .expectedBufferSize(262144)
         .build()
   );

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(FallingLeaves::tick);
      WorldRenderEvents.END_MAIN.register((EndMain)c -> render(c.matrices()));
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)c -> ALLOCATOR.close());
   }

   private static FallingLeavesModule settings() {
      return (FallingLeavesModule)ModuleRegistry.getModule(FallingLeavesModule.class);
   }

   private static boolean own() {
      return settings() != null && settings().isEnabled();
   }

   private static boolean enabled() {
      return own() || WindFX.leaves();
   }

   private static double number(FallingLeavesModule s, String key) {
      if (!own()) {
         if (key.equals("density")) {
            return 8.0;
         }

         if (key.equals("distance")) {
            return 16.0;
         }

         if (key.equals("wind")) {
            return 1.0;
         }
      }

      return s.number(key);
   }

   private static boolean flag(FallingLeavesModule s, String key) {
      if (!own()) {
         if (key.equals("ground")) {
            return false;
         }

         if (key.equals("colors")) {
            return true;
         }
      }

      return s.flag(key);
   }

   private static String quality(FallingLeavesModule s) {
      return own() ? s.text("quality") : "Low";
   }

   private static void tick(MinecraftClient c) {
      if (world != c.world || !enabled()) {
         world = c.world;
         LEAVES.clear();
         SOURCES.clear();
         emissions = 0.0;
      }

      if (enabled() && c.world != null && c.player != null && !c.isPaused()) {
         ticks++;
         FallingLeavesModule s = settings();
         Vec3d center = c.player.getEntityPos();
         double distance = number(s, "distance");
         int cap = LeafMath.cap(quality(s));
         SOURCES.removeIf(
            px -> px.getSquaredDistance(c.player.getBlockPos()) > distance * distance
               || !c.world.isChunkLoaded(px.getX() >> 4, px.getZ() >> 4)
               || !c.world.getBlockState(px).isIn(BlockTags.LEAVES)
         );
         int scans = cap / 2;

         for (int i = 0; i < scans && SOURCES.size() < 256; i++) {
            BlockPos p = BlockPos.ofFloored(
               center.x + (RANDOM.nextDouble() * 2.0 - 1.0) * distance,
               center.y - 4.0 + RANDOM.nextDouble() * Math.min(24.0, distance),
               center.z + (RANDOM.nextDouble() * 2.0 - 1.0) * distance
            );
            if (p.getSquaredDistance(c.player.getBlockPos()) <= distance * distance
               && c.world.isChunkLoaded(p.getX() >> 4, p.getZ() >> 4)
               && c.world.getBlockState(p).isIn(BlockTags.LEAVES)
               && !SOURCES.contains(p)) {
               SOURCES.add(p);
            }
         }

         double rain = c.world.getRainGradient(1.0F);
         double weather = LeafMath.weather(rain, false);
         if (!own() && !WindFX.weather()) {
            weather = 1.0;
         }

         double time = ticks * 0.05;
         int settled = 0;
         Iterator<FallingLeaves.Leaf> it = LEAVES.iterator();

         while (it.hasNext()) {
            FallingLeaves.Leaf leaf = it.next();
            leaf.previous = leaf.pos;
            leaf.age++;
            BlockPos at = BlockPos.ofFloored(leaf.pos);
            if (!(leaf.age * 0.05 >= leaf.life)
               && !(leaf.pos.squaredDistanceTo(center) > distance * distance)
               && c.world.isChunkLoaded(at.getX() >> 4, at.getZ() >> 4)) {
               leaf.light = 0.18 + 0.82 * Math.clamp(c.world.getBaseLightLevel(at, c.world.getAmbientDarkness()) / 15.0, 0.0, 1.0);
               if (leaf.ground) {
                  leaf.groundAge++;
                  settled++;
                  if (flag(s, "ground") && !(leaf.groundAge > Math.min(120.0, leaf.life * 10.0)) && settled <= cap / 3) {
                     BlockHitResult support = c.world
                        .raycast(
                           new RaycastContext(leaf.pos.add(0.0, 0.05, 0.0), leaf.pos.add(0.0, -0.12, 0.0), ShapeType.COLLIDER, FluidHandling.NONE, c.player)
                        );
                     if (support.getType() == Type.MISS) {
                        leaf.ground = false;
                        leaf.groundAge = 0;
                     }
                  } else {
                     it.remove();
                  }
               } else {
                  double flutter = LeafMath.flutter(time, leaf.phase);
                  AtmosphericWind.Flow flow = AtmosphericWind.sample(time);
                  Vec3d velocity = new Vec3d(
                     (flow.x() * number(s, "wind") + flutter * 0.18) * 0.05,
                     -number(s, "fall") * (0.35 + 0.13 * Math.sin(time * 2.0 + leaf.phase)) * 0.05,
                     (flow.z() * number(s, "wind") + Math.cos(time * 1.3 + leaf.phase) * 0.13) * 0.05
                  );
                  Vec3d next = leaf.pos.add(velocity);
                  BlockPos nextBlock = BlockPos.ofFloored(next);
                  if (!c.world.isChunkLoaded(nextBlock.getX() >> 4, nextBlock.getZ() >> 4)) {
                     it.remove();
                  } else {
                     BlockHitResult hit = c.world.raycast(new RaycastContext(leaf.pos, next, ShapeType.COLLIDER, FluidHandling.ANY, c.player));
                     if (hit.getType() != Type.MISS) {
                        if (flag(s, "ground")
                           && hit.getSide() == Direction.UP
                           && c.world.getFluidState(hit.getBlockPos()).isEmpty()
                           && !c.world.getBlockState(hit.getBlockPos()).isIn(BlockTags.LEAVES)) {
                           leaf.pos = hit.getPos().add(0.0, 0.016, 0.0);
                           leaf.ground = true;
                           leaf.groundAge = 0;
                           leaf.settledRotation = leaf.phase + leaf.age * 0.05 * number(s, "rotation") * (0.5 + leaf.shape);
                        } else {
                           it.remove();
                        }
                     } else {
                        leaf.pos = next;
                     }
                  }
               }
            } else {
               it.remove();
            }
         }

         emissions = Math.min(4.0, emissions + number(s, "density") * weather * 0.05 * Math.min(1.0, VisualQuality.factor()));

         while (emissions >= 1.0) {
            emissions--;
            if (LEAVES.size() >= cap || SOURCES.isEmpty()) {
               break;
            }

            BlockPos p = SOURCES.get(RANDOM.nextInt(SOURCES.size()));
            BlockState state = c.world.getBlockState(p);
            if (state.isIn(BlockTags.LEAVES)) {
               Vec3d pos = new Vec3d(p.getX() + 0.1 + RANDOM.nextDouble() * 0.8, p.getY() - 0.035, p.getZ() + 0.1 + RANDOM.nextDouble() * 0.8);
               BlockPos below = BlockPos.ofFloored(pos);
               if (c.world.getBlockState(below).getCollisionShape(c.world, below).isEmpty() && c.world.getFluidState(below).isEmpty()) {
                  int tint = flag(s, "colors") ? c.getBlockColors().getColor(state, c.world, p, 0) : 12371340;
                  if (tint == -1) {
                     tint = 16777215;
                  }

                  LEAVES.add(
                     new FallingLeaves.Leaf(
                        pos, state, tint, number(s, "size") * (0.7 + RANDOM.nextDouble() * 0.6), number(s, "lifetime") * (0.85 + RANDOM.nextDouble() * 0.15)
                     )
                  );
               }
            }
         }

         while (LEAVES.size() > cap) {
            LEAVES.removeFirst();
         }
      }
   }

   private static void render(MatrixStack matrices) {
      MinecraftClient c = MinecraftClient.getInstance();
      if (enabled() && c.world != null && world == c.world && !LEAVES.isEmpty()) {
         FallingLeavesModule s = settings();
         Vec3d camera = c.gameRenderer.getCamera().getCameraPos();
         float delta = c.getRenderTickCounter().getTickProgress(false);
         LEAVES.sort(Comparator.comparingDouble(lx -> -lx.pos.squaredDistanceTo(camera)));
         matrices.push();
         matrices.translate(-camera.x, -camera.y, -camera.z);
         Matrix4f m = matrices.peek().getPositionMatrix();
         VertexConsumer out = BUFFERS.getBuffer(LAYER);

         for (FallingLeaves.Leaf l : LEAVES) {
            double age = (l.age + delta) * 0.05;
            double alpha = LeafMath.fade(age, l.life) * number(s, "opacity") * Math.clamp((number(s, "distance") - l.pos.distanceTo(camera)) / 4.0, 0.0, 1.0);
            if (l.ground) {
               alpha *= Math.clamp((Math.min(120.0, l.life * 10.0) - l.groundAge - delta) / 25.0, 0.0, 1.0);
            }

            if (!(alpha < 0.004)) {
               Vec3d pos = l.previous.lerp(l.pos, delta);
               double rot = l.phase + age * number(s, "rotation") * (0.5 + l.shape);
               double tilt = LeafMath.flutter(age, l.phase) * 0.8;
               double settle = l.ground ? Math.clamp((l.groundAge + delta) / 5.0, 0.0, 1.0) : 0.0;
               tilt *= 1.0 - settle;
               if (l.ground) {
                  rot = l.settledRotation;
               }

               Vec3d right = new Vec3d(Math.cos(rot), 0.0, Math.sin(rot)).multiply(l.size * l.shape);
               Vec3d up = new Vec3d(-Math.sin(rot) * Math.cos(tilt), Math.sin(tilt), Math.cos(rot) * Math.cos(tilt)).multiply(l.size);
               Sprite sprite = c.getBlockRenderManager().getModels().getModelParticleSprite(l.state);
               int rgb = 0;

               for (int shift = 0; shift <= 16; shift += 8) {
                  rgb |= (int)((l.color >>> shift & 0xFF) * l.light) << shift;
               }

               int color = (int)(alpha * 255.0) << 24 | rgb;
               double[] xx = new double[]{0.0, 0.7, 1.0, 0.0, -1.0, -0.7};
               double[] yy = new double[]{-1.0, -0.45, 0.25, 1.0, 0.25, -0.45};

               for (int j = 1; j < 5; j++) {
                  for (int k = 0; k < 4; k++) {
                     int index = k == 0 ? 0 : (k == 1 ? j : j + 1);
                     double x = xx[index];
                     double y = yy[index];
                     Vec3d v = pos.add(right.multiply(x)).add(up.multiply(y));
                     float u = (float)(sprite.getMinU() + (sprite.getMaxU() - sprite.getMinU()) * (x * 0.5 + 0.5));
                     float vv = (float)(sprite.getMinV() + (sprite.getMaxV() - sprite.getMinV()) * (y * 0.5 + 0.5));
                     out.vertex(m, (float)v.x, (float)v.y, (float)v.z).texture(u, vv).color(color);
                  }
               }
            }
         }

         BUFFERS.draw();
         matrices.pop();
      }
   }

   private FallingLeaves() {
   }

   private static class Leaf {
      Vec3d pos;
      Vec3d previous;
      final BlockState state;
      final int color;
      final double phase;
      final double size;
      final double life;
      final double shape;
      int age;
      int groundAge;
      double light = 0.7;
      double settledRotation;
      boolean ground;

      Leaf(Vec3d p, BlockState state, int color, double size, double life) {
         this.pos = this.previous = p;
         this.state = state;
         this.color = color;
         this.size = size;
         this.life = life;
         this.phase = FallingLeaves.RANDOM.nextDouble() * 6.28;
         this.shape = 0.55 + FallingLeaves.RANDOM.nextDouble() * 0.3;
      }
   }
}
