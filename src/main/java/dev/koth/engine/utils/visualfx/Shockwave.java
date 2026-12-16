package dev.koth.engine.utils.visualfx;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.engine.categories.visuals.ShockwaveModule;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.mixins.AccessorVisualRenderLayer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.EndMain;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.Vector2f;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Vector3fc;

public final class Shockwave {
   private static final Map<UUID, Shockwave.Track> TRACKS = new HashMap<>();
   private static final List<Shockwave.Wave> WAVES = new ArrayList<>();
   private static Object world;
   private static double time;
   private static long last;
   private static int budget;
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(262144);
   private static final BufferAllocator TERRAIN_ALLOCATOR = new BufferAllocator(262144);
   private static final Immediate TERRAIN_BUFFERS = VertexConsumerProvider.immediate(TERRAIN_ALLOCATOR);
   private static final Immediate BUFFERS = VertexConsumerProvider.immediate(ALLOCATOR);
   private static final RenderPipeline PIPE = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("kothvisuals", "pipeline/shockwave"))
      .withVertexShader(Identifier.of("kothvisuals", "core/player_sprite"))
      .withFragmentShader(Identifier.of("kothvisuals", "core/player_sprite"))
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withDepthWrite(true)
      .withCull(false)
      .build();
   private static final RenderLayer LAYER = AccessorVisualRenderLayer.create(
      "shockwave_tiles",
      RenderSetup.builder(PIPE)
         .texture("Sampler0", Identifier.of("kothvisuals", "textures/armorfx/white.png"))
         .translucent()
         .expectedBufferSize(262144)
         .build()
   );
   private static final RenderLayer TERRAIN = AccessorVisualRenderLayer.create(
      "shockwave_terrain",
      RenderSetup.builder(PIPE).texture("Sampler0", SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE).translucent().expectedBufferSize(262144).build()
   );
   public static int renderedQuads;

   public static int count() {
      return WAVES.size();
   }

   private static ShockwaveModule settings() {
      return (ShockwaveModule)ModuleRegistry.getModule(ShockwaveModule.class);
   }

   private static boolean enabled() {
      return settings() != null && settings().isEnabled();
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(Shockwave::tick);
      WorldRenderEvents.END_MAIN.register((EndMain)c -> render(c.matrices()));
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)c -> {
         ALLOCATOR.close();
         TERRAIN_ALLOCATOR.close();
      });
   }

   private static double clock() {
      MinecraftClient c = MinecraftClient.getInstance();
      long n = System.nanoTime();
      if (last != 0L && !c.isPaused()) {
         time = time + Math.min(0.1, (n - last) / 1.0E9);
      }

      last = n;
      return time;
   }

   public static void tick(MinecraftClient c) {
      double now = clock();
      ShockwaveModule s = settings();
      if (world != c.world || !s.isEnabled()) {
         TRACKS.clear();
         WAVES.clear();
         world = c.world;
      }

      if (c.world != null && c.player != null && s.isEnabled()) {
         WAVES.removeIf(w -> now - w.born > w.duration || (w.local ? !s.flag("local") : !s.flag("others")));
         budget = 2;
         Set<UUID> seen = new HashSet<>();

         for (AbstractClientPlayerEntity p : c.world.getPlayers()) {
            boolean local = p == c.player;
            if ((local ? s.flag("local") : s.flag("others")) && !(p.squaredDistanceTo(c.player) > 1600.0)) {
               seen.add(p.getUuid());
               Vec3d pos = p.getEntityPos();
               boolean ground = p.isOnGround();
               boolean excluded = p.isSpectator()
                  || !p.isAlive()
                  || p.hasVehicle()
                  || p.isTouchingWater()
                  || p.isInLava()
                  || p.isClimbing()
                  || p.isGliding()
                  || p.getAbilities().flying;
               Shockwave.Track old = TRACKS.get(p.getUuid());
               boolean continuous = old != null && !old.excluded && !excluded && old.pos.squaredDistanceTo(pos) < 16.0;
               double peak = continuous && !old.ground ? Math.max(old.peak, pos.y) : pos.y;
               int air = ground ? 0 : (continuous ? old.air + 1 : 1);
               if (continuous && ground && !old.ground && old.air >= 3 && peak - pos.y >= s.number("minimum") && budget-- > 0) {
                  spawn(c, p, pos, now, Math.clamp((peak - pos.y) / 2.0, 0.45, 1.5), local);
               }

               TRACKS.put(p.getUuid(), new Shockwave.Track(pos, ground, excluded, peak, air));
            }
         }

         TRACKS.keySet().retainAll(seen);
      }
   }

   private static void spawn(MinecraftClient c, AbstractClientPlayerEntity p, Vec3d pos, double now, double power, boolean local) {
      ShockwaveModule s = settings();
      double radius = s.number("radius");
      List<Shockwave.Tile> tiles = new ArrayList<>();
      int bx = MathHelper.floor(pos.x);
      int bz = MathHelper.floor(pos.z);
      int r = (int)Math.ceil(radius);

      for (int z = -r; z <= r; z++) {
         for (int x = -r; x <= r; x++) {
            double wx = bx + x + 0.5;
            double wz = bz + z + 0.5;
            double d = Math.hypot(wx - pos.x, wz - pos.z);
            if (!(d > radius)) {
               BlockHitResult hit = c.world
                  .raycast(new RaycastContext(new Vec3d(wx, pos.y + 0.4, wz), new Vec3d(wx, pos.y - 1.1, wz), ShapeType.COLLIDER, FluidHandling.NONE, p));
               if (hit.getType() == Type.BLOCK && !(Math.abs(hit.getPos().y - pos.y) > 0.55)) {
                  BlockPos support = BlockPos.ofFloored(hit.getPos().add(0.0, -0.01, 0.0));
                  BlockState state = c.world.getBlockState(support);
                  VoxelShape shape = state.getCollisionShape(c.world, support);
                  if (!shape.isEmpty()
                     && state.getFluidState().isEmpty()
                     && c.world.getBlockState(support.up()).getCollisionShape(c.world, support.up()).isEmpty()) {
                     Box bounds = shape.getBoundingBox();
                     if (!(bounds.minX > 0.001) && !(bounds.minZ > 0.001) && !(bounds.maxX < 0.999) && !(bounds.maxZ < 0.999)) {
                        double y = hit.getPos().y;
                        boolean flat = true;

                        for (double dx : new double[]{-0.46, 0.46}) {
                           for (double dz : new double[]{-0.46, 0.46}) {
                              BlockHitResult corner = c.world
                                 .raycast(
                                    new RaycastContext(
                                       new Vec3d(wx + dx, y + 0.3, wz + dz), new Vec3d(wx + dx, y - 0.15, wz + dz), ShapeType.COLLIDER, FluidHandling.NONE, p
                                    )
                                 );
                              if (corner.getType() != Type.BLOCK || Math.abs(corner.getPos().y - y) > 0.025) {
                                 flat = false;
                              }
                           }
                        }

                        if (flat) {
                           BlockStateModel model = c.getBlockRenderManager().getModel(state);
                           List<Shockwave.Face> faces = new ArrayList<>();

                           for (BlockModelPart part : model.getParts(Random.create(state.getRenderingSeed(support)))) {
                              for (Direction direction : Direction.values()) {
                                 for (BakedQuad q : part.getQuads(direction)) {
                                    faces.add(face(c, state, support, q));
                                 }
                              }

                              for (BakedQuad q : part.getQuads(null)) {
                                 faces.add(face(c, state, support, q));
                              }
                           }

                           if (!faces.isEmpty()) {
                              tiles.add(new Shockwave.Tile(wx, y, wz, d, state.getMapColor(c.world, support).color, support, state, model, faces));
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      if (!tiles.isEmpty()) {
         while (WAVES.size() >= 4) {
            WAVES.removeFirst();
         }

         WAVES.add(new Shockwave.Wave(pos, now, radius, s.number("duration"), power, tiles, local));
      }
   }

   public static double pulse(double age, double distance, double radius, double duration) {
      double u = (age - distance / Math.max(1.0, radius) * duration * 0.55) / (duration * 0.45);
      return !(u <= 0.0) && !(u >= 1.0) ? Math.pow(Math.sin(Math.PI * u), 2.0) : 0.0;
   }

   public static double shake() {
      MinecraftClient c = MinecraftClient.getInstance();
      if (c.player != null && enabled()) {
         double now = clock();
         double sum = 0.0;

         for (Shockwave.Wave w : WAVES) {
            double age = now - w.born;
            if (age < 0.55) {
               sum += Math.sin(age * 42.0) * Math.exp(-age * 9.0) * w.power * Math.max(0.0, 1.0 - c.player.getEntityPos().distanceTo(w.center) / 12.0);
            }
         }

         return Math.clamp(sum, -1.0, 1.0) * settings().number("shake") * 1.5;
      } else {
         return 0.0;
      }
   }

   private static void render(MatrixStack m) {
      renderedQuads = 0;
      MinecraftClient c = MinecraftClient.getInstance();
      double now = clock();
      if (c.world != null && enabled()) {
         ShockwaveModule s = settings();
         Vec3d camera = c.gameRenderer.getCamera().getCameraPos();
         VertexConsumer out = BUFFERS.getBuffer(LAYER);

         for (Shockwave.Wave w : WAVES) {
            if (!(w.center.squaredDistanceTo(camera) > 1600.0)) {
               for (Shockwave.Tile tile : w.tiles) {
                  double p = pulse(now - w.born, tile.distance, w.radius, w.duration);
                  if (!(p < 0.005) && c.world.getBlockState(tile.support).equals(tile.state)) {
                     double lift = p * s.number("height") * w.power * (1.0 - 0.3 * tile.distance / w.radius);
                     m.push();
                     m.translate(tile.x - camera.x, tile.y - camera.y + 0.008, tile.z - camera.z);
                     if (c.getBlockRenderManager().getModel(tile.state) != tile.model) {
                        m.pop();
                     } else {
                        VertexConsumer terrain = TERRAIN_BUFFERS.getBuffer(TERRAIN);
                        Matrix4f matrix = m.peek().getPositionMatrix();
                        double top = tile.y - tile.support.getY();

                        for (Shockwave.Face f : tile.faces) {
                           BakedQuad q = f.quad;

                           for (int i = 0; i < 4; i++) {
                              Vector3fc v = q.getPosition(i);
                              long uv = q.getTexcoords(i);
                              terrain.vertex(matrix, (float)(v.x() - 0.5), (float)(v.y() - top + lift), (float)(v.z() - 0.5))
                                 .texture(Vector2f.getX(uv), Vector2f.getY(uv))
                                 .color(f.color);
                           }

                           renderedQuads++;
                        }

                        if (s.flag("outlines")) {
                           int edge = Colors.alpha(s.color("color"), Math.min(1.0, p * 1.3));
                           double y = lift + 0.003;
                           double seam = 0.008;
                           quad(out, m, edge, -0.5, y, -0.5, 0.5, y, -0.5, 0.5, y, -0.5 + seam, -0.5, y, -0.5 + seam);
                           quad(out, m, edge, -0.5, y, 0.5 - seam, 0.5, y, 0.5 - seam, 0.5, y, 0.5, -0.5, y, 0.5);
                           quad(out, m, edge, -0.5, y, -0.5, -0.5 + seam, y, -0.5, -0.5 + seam, y, 0.5, -0.5, y, 0.5);
                           quad(out, m, edge, 0.5 - seam, y, -0.5, 0.5, y, -0.5, 0.5, y, 0.5, 0.5 - seam, y, 0.5);
                        }

                        m.pop();
                     }
                  }
               }
            }
         }

         TERRAIN_BUFFERS.draw();
         BUFFERS.draw();
      }
   }

   private static Shockwave.Face face(MinecraftClient c, BlockState state, BlockPos pos, BakedQuad q) {
      int tint = q.hasTint() ? c.getBlockColors().getColor(state, c.world, pos, q.tintIndex()) : 16777215;
      double brightness = q.shade() ? c.world.getBrightness(q.face(), true) : 1.0;
      brightness *= 0.35 + 0.65 * c.world.getLightLevel(pos.up()) / 15.0;
      return new Shockwave.Face(q, shade(tint, brightness));
   }

   private static int shade(int c, double f) {
      return 0xFF000000 | (int)((c >> 16 & 0xFF) * f) << 16 | (int)((c >> 8 & 0xFF) * f) << 8 | (int)((c & 0xFF) * f);
   }

   private static void box(VertexConsumer v, MatrixStack m, double x, double y, double z, double a, double b, double d, int col) {
      quad(v, m, col, x, b, z, a, b, z, a, b, d, x, b, d);
      quad(v, m, shade(col, 0.7), x, y, z, a, y, z, a, b, z, x, b, z);
      quad(v, m, shade(col, 0.8), a, y, z, a, y, d, a, b, d, a, b, z);
      quad(v, m, shade(col, 0.7), a, y, d, x, y, d, x, b, d, a, b, d);
      quad(v, m, shade(col, 0.8), x, y, d, x, y, z, x, b, z, x, b, d);
   }

   private static void quad(VertexConsumer v, MatrixStack m, int color, double... xyz) {
      Matrix4f matrix = m.peek().getPositionMatrix();

      for (int i = 0; i < 4; i++) {
         v.vertex(matrix, (float)xyz[i * 3], (float)xyz[i * 3 + 1], (float)xyz[i * 3 + 2]).texture(0.5F, 0.5F).color(color);
      }

      renderedQuads++;
   }

   private Shockwave() {
   }

   private record Face(BakedQuad quad, int color) {
   }

   private record Tile(
      double x, double y, double z, double distance, int color, BlockPos support, BlockState state, BlockStateModel model, List<Shockwave.Face> faces
   ) {
   }

   private record Track(Vec3d pos, boolean ground, boolean excluded, double peak, int air) {
   }

   private record Wave(Vec3d center, double born, double radius, double duration, double power, List<Shockwave.Tile> tiles, boolean local) {
   }
}
