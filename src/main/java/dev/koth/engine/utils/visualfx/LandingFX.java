package dev.koth.engine.utils.visualfx;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.engine.categories.visuals.LandingFXModule;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.mixins.AccessorVisualRenderLayer;
import java.util.ArrayList;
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
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;

public final class LandingFX {
   private static final LandingImpact TRACK = new LandingImpact();
   private static final List<LandingFX.Ring> RINGS = new ArrayList<>();
   private static final Random RANDOM = new Random();
   private static Object world;
   private static Object player;
   private static Vec3d previous;
   private static int ticks;
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(131072);
   private static final Immediate BUFFERS = VertexConsumerProvider.immediate(ALLOCATOR);
   private static final RenderLayer LAYER = AccessorVisualRenderLayer.create(
      "koth_landing_ring",
      RenderSetup.builder(
            RenderPipeline.builder(new Snippet[0])
               .withLocation(Identifier.of("kothvisuals", "pipeline/landing_ring"))
               .withVertexShader(Identifier.of("kothvisuals", "core/player_sprite"))
               .withFragmentShader(Identifier.of("kothvisuals", "core/landing_ring"))
               .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
               .withUniform("Projection", UniformType.UNIFORM_BUFFER)
               .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
               .withBlend(BlendFunction.TRANSLUCENT)
               .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
               .withDepthWrite(false)
               .withCull(false)
               .build()
         )
         .translucent()
         .expectedBufferSize(131072)
         .build()
   );

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(LandingFX::tick);
      WorldRenderEvents.END_MAIN.register((EndMain)c -> render(c.matrices()));
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)c -> ALLOCATOR.close());
   }

   private static boolean enabled() {
      return ModuleRegistry.getModule(LandingFXModule.class) != null && ModuleRegistry.getModule(LandingFXModule.class).isEnabled();
   }

   private static void tick(MinecraftClient c) {
      if (world != c.world || player != c.player || !enabled()) {
         world = c.world;
         player = c.player;
         TRACK.reset();
         RINGS.clear();
         previous = null;
      }

      if (enabled() && c.world != null && c.player != null && !c.isPaused()) {
         ticks++;
         RINGS.removeIf(r -> ticks - r.born >= 22);
         ClientPlayerEntity p = c.player;
         Vec3d pos = p.getEntityPos();
         boolean excluded = !p.isAlive()
            || p.isSpectator()
            || p.hasVehicle()
            || p.getAbilities().flying
            || p.isGliding()
            || p.isTouchingWater()
            || p.isInLava()
            || p.isClimbing();
         if (previous != null && (Math.abs(pos.x - previous.x) > 8.0 || Math.abs(pos.z - previous.z) > 8.0)) {
            TRACK.reset();
         }

         previous = pos;
         LandingFXModule s = (LandingFXModule)ModuleRegistry.getModule(LandingFXModule.class);
         double impact = TRACK.update(pos.y, p.isOnGround(), excluded, s.number("minimum")) * s.number("impact");
         if (!(impact <= 0.0)) {
            BlockHitResult hit = c.world
               .raycast(new RaycastContext(pos.add(0.0, 0.15, 0.0), pos.add(0.0, -0.6, 0.0), ShapeType.COLLIDER, FluidHandling.NONE, p));
            if (hit.getType() == Type.BLOCK && hit.getSide() == Direction.UP) {
               BlockState state = c.world.getBlockState(hit.getBlockPos());
               if (state.getFluidState().isEmpty()) {
                  double quality = Math.clamp(VisualQuality.factor(), 0.1, 1.0);
                  if (s.flag("dust") && !s.text("mode").equals("Shockwave")) {
                     int count = (int)Math.min(100.0, s.number("amount") * impact * quality);
                     ParticleEffect effect = (ParticleEffect)(s.flag("surface")
                        ? new BlockStateParticleEffect(ParticleTypes.BLOCK, state)
                        : new DustParticleEffect(s.color("color"), 0.7F));

                     for (int i = 0; i < count; i++) {
                        double angle = RANDOM.nextDouble() * Math.PI * 2.0;
                        double speed = (0.025 + RANDOM.nextDouble() * 0.08) * impact;
                        c.world
                           .addParticleClient(
                              effect,
                              pos.x + Math.cos(angle) * 0.22,
                              hit.getPos().y + 0.08,
                              pos.z + Math.sin(angle) * 0.22,
                              Math.cos(angle) * speed,
                              0.025 + RANDOM.nextDouble() * 0.07 * impact,
                              Math.sin(angle) * speed
                           );
                     }
                  }

                  if (s.flag("sounds")) {
                     BlockSoundGroup sound = state.getSoundGroup();
                     c.world
                        .playSoundClient(
                           pos.x,
                           pos.y,
                           pos.z,
                           sound.getFallSound(),
                           SoundCategory.PLAYERS,
                           (float)Math.min(0.7, 0.22 * impact),
                           0.9F + RANDOM.nextFloat() * 0.15F,
                           false
                        );
                  }

                  if (s.flag("rings") && !s.text("mode").equals("Dust")) {
                     double size = Math.min(4.0, s.number("size") * (0.65 + impact * 0.45));
                     List<LandingFX.Patch> patches = new ArrayList<>();

                     for (int x = (int)Math.floor(pos.x - size); x <= Math.floor(pos.x + size); x++) {
                        for (int z = (int)Math.floor(pos.z - size); z <= Math.floor(pos.z + size); z++) {
                           if (c.world.isChunkLoaded(x >> 4, z >> 4)) {
                              for (int y = (int)Math.floor(pos.y - 1.1); y <= Math.floor(pos.y + 0.3); y++) {
                                 BlockPos bp = new BlockPos(x, y, z);
                                 BlockState block = c.world.getBlockState(bp);
                                 if (block.getFluidState().isEmpty()) {
                                    for (Box box : block.getCollisionShape(c.world, bp).getBoundingBoxes()) {
                                       double top = y + box.maxY;
                                       if (!(top < pos.y - 1.0) && !(top > pos.y + 0.35)) {
                                          double mx = x + (box.minX + box.maxX) / 2.0;
                                          double mz = z + (box.minZ + box.maxZ) / 2.0;
                                          BlockHitResult surface = c.world
                                             .raycast(
                                                new RaycastContext(
                                                   new Vec3d(mx, pos.y + 0.4, mz), new Vec3d(mx, top - 0.02, mz), ShapeType.COLLIDER, FluidHandling.NONE, p
                                                )
                                             );
                                          if (surface.getType() == Type.BLOCK && !(Math.abs(surface.getPos().y - top) > 0.025) && patches.size() < 512) {
                                             patches.add(new LandingFX.Patch(x + box.minX, z + box.minZ, x + box.maxX, z + box.maxZ, top + 0.018));
                                          }
                                       }
                                    }
                                 }
                              }
                           }
                        }
                     }

                     while (RINGS.size() >= 4) {
                        RINGS.removeFirst();
                     }

                     RINGS.add(new LandingFX.Ring(pos, ticks, size, impact, s.color("color"), patches));
                  }
               }
            }
         }
      }
   }

   private static void render(MatrixStack matrices) {
      MinecraftClient c = MinecraftClient.getInstance();
      if (enabled() && world == c.world && c.world != null && !RINGS.isEmpty()) {
         LandingFXModule s = (LandingFXModule)ModuleRegistry.getModule(LandingFXModule.class);
         if (s.flag("rings") && !s.text("mode").equals("Dust")) {
            Vec3d camera = c.gameRenderer.getCamera().getCameraPos();
            matrices.push();
            matrices.translate(-camera.x, -camera.y, -camera.z);
            Matrix4f m = matrices.peek().getPositionMatrix();
            VertexConsumer out = BUFFERS.getBuffer(LAYER);

            for (LandingFX.Ring ring : RINGS) {
               double t = Math.clamp((ticks - ring.born + c.getRenderTickCounter().getTickProgress(false)) / 22.0, 0.0, 1.0);
               double radius = ring.size * (0.08 + 0.92 * (1.0 - Math.pow(1.0 - t, 3.0)));
               int color = (int)(Math.min(0.65, ring.strength * 0.4) * Math.pow(1.0 - t, 1.6) * 255.0) << 24 | ring.color & 16777215;

               for (LandingFX.Patch patch : ring.patches) {
                  double[] xs = new double[]{patch.x0, patch.x1, patch.x1, patch.x0};
                  double[] zs = new double[]{patch.z0, patch.z0, patch.z1, patch.z1};

                  for (int i = 0; i < 4; i++) {
                     out.vertex(m, (float)xs[i], (float)patch.y, (float)zs[i])
                        .texture((float)((xs[i] - ring.pos.x) / radius), (float)((zs[i] - ring.pos.z) / radius))
                        .color(color);
                  }
               }
            }

            BUFFERS.draw();
            matrices.pop();
         }
      }
   }

   private LandingFX() {
   }

   private record Patch(double x0, double z0, double x1, double z1, double y) {
   }

   private record Ring(Vec3d pos, int born, double size, double strength, int color, List<LandingFX.Patch> patches) {
   }
}
