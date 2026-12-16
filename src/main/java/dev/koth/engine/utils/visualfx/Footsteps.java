package dev.koth.engine.utils.visualfx;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.engine.categories.visuals.FootstepsModule;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.mixins.AccessorVisualRenderLayer;
import java.util.ArrayList;
import java.util.Comparator;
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
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;

public final class Footsteps {
   private static final Map<UUID, FootstepTracker> TRACKS = new HashMap<>();
   private static final List<Footsteps.Print> PRINTS = new ArrayList<>(128);
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(65536);
   private static final Immediate BUFFERS = VertexConsumerProvider.immediate(ALLOCATOR);
   private static final Map<String, RenderLayer> LAYERS = new HashMap<>();
   private static final RenderPipeline PIPE = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("kothvisuals", "pipeline/footstep_art"))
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
      .build();
   private static Object world;
   private static double time;
   private static long lastClock;
   private static int budget;
   public static int renderedQuads;
   public static long lastDrawNanos;

   public static int count() {
      return PRINTS.size();
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(Footsteps::tick);
      WorldRenderEvents.END_MAIN.register((EndMain)c -> render(c.matrices()));
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)c -> ALLOCATOR.close());
   }

   private static double clock(MinecraftClient c) {
      long now = System.nanoTime();
      if (lastClock != 0L && !c.isPaused()) {
         time = time + Math.min(0.1, (now - lastClock) / 1.0E9);
      }

      lastClock = now;
      return time;
   }

   public static int tint(FootstepsModule s, double alpha) {
      return Colors.alpha(s.flag("designColors") ? -1 : s.color("color"), alpha * s.number("opacity"));
   }

   public static void tick(MinecraftClient c) {
      double now = clock(c);
      FootstepsModule s = (FootstepsModule)ModuleRegistry.getModule(FootstepsModule.class);
      if (world != c.world || !s.isEnabled()) {
         TRACKS.clear();
         PRINTS.clear();
         world = c.world;
      }

      if (c.world != null && c.player != null && s.isEnabled()) {
         PRINTS.removeIf(p -> now - p.born >= p.duration || (p.local ? !s.flag("local") : !s.flag("others")) || !supported(c, p));
         int limit = Math.max(8, (int)(s.integer("limit") * Math.min(1.0, VisualQuality.factor())));

         while (PRINTS.size() > limit) {
            PRINTS.removeFirst();
         }

         budget = 8;
         Set<UUID> seen = new HashSet<>();
         track(c, c.player, now, s, seen);
         if (s.flag("others")) {
            for (AbstractClientPlayerEntity player : c.world.getPlayers()) {
               if (player != c.player) {
                  track(c, player, now, s, seen);
               }
            }
         }

         TRACKS.keySet().retainAll(seen);
      }
   }

   private static void track(MinecraftClient c, AbstractClientPlayerEntity p, double now, FootstepsModule s, Set<UUID> seen) {
      boolean local = p == c.player;
      if ((local ? s.flag("local") : s.flag("others")) && !(p.squaredDistanceTo(c.player) > 1024.0)) {
         seen.add(p.getUuid());
         FootstepTracker tracker = TRACKS.computeIfAbsent(p.getUuid(), id -> new FootstepTracker());
         Vec3d pos = p.getEntityPos();
         boolean excluded = p.isSpectator()
            || !p.isAlive()
            || p.hasVehicle()
            || p.isTouchingWater()
            || p.isInLava()
            || p.isClimbing()
            || p.isGliding()
            || p.getAbilities().flying;
         boolean grounded = p.isOnGround();
         if (!grounded && !excluded && Math.abs(p.getVelocity().y) < 0.08) {
            double floor = surface(c, p, pos.x, pos.y, pos.z);
            grounded = Double.isFinite(floor) && Math.abs(floor - pos.y) <= 0.14;
         }

         if (tracker.update(pos.x, pos.y, pos.z, grounded, excluded, s.number("spacing"), p.bodyYaw)) {
            spawn(c, p, pos, tracker.dx, tracker.dz, tracker.left(), local, now, s);
         }
      }
   }

   private static boolean supported(MinecraftClient c, Footsteps.Print p) {
      for (int i = 0; i < p.supports.length; i++) {
         if (!c.world.getBlockState(p.supports[i]).equals(p.states[i])) {
            return false;
         }
      }

      return true;
   }

   private static double surface(MinecraftClient c, AbstractClientPlayerEntity p, double x, double y, double z) {
      BlockHitResult hit = c.world.raycast(new RaycastContext(new Vec3d(x, y + 0.6, z), new Vec3d(x, y - 0.65, z), ShapeType.COLLIDER, FluidHandling.NONE, p));
      if (hit.getType() != Type.BLOCK) {
         return Double.NaN;
      } else {
         Vec3d point = hit.getPos();
         BlockPos at = BlockPos.ofFloored(point.add(0.0, 0.001, 0.0));
         BlockState state = c.world.getBlockState(at);
         if (!c.world.getFluidState(at).isEmpty()) {
            return Double.NaN;
         } else {
            return state.isOf(Blocks.SNOW) ? at.getY() + ((Integer)state.get(SnowBlock.LAYERS)).intValue() / 8.0 : point.y;
         }
      }
   }

   private static void spawn(
      MinecraftClient c, AbstractClientPlayerEntity p, Vec3d pos, double dx, double dz, boolean left, boolean local, double now, FootstepsModule s
   ) {
      if (budget-- > 0) {
         double lateral = left ? -0.14 : 0.14;
         double rx = -dz;
         double rz = dx;
         double cx = pos.x + rx * lateral;
         double cz = pos.z + dx * lateral;
         double half = s.number("size") * 0.5 * (FootstepDesigns.isImported(s.text("style")) ? FootstepDesigns.imported(s.text("style")).size() : 1.0F);
         double centerY = surface(c, p, cx, pos.y, cz);
         if (Double.isFinite(centerY) && !(Math.abs(centerY - pos.y) > 0.3)) {
            Vec3d[] corners = new Vec3d[4];
            boolean fits = false;

            for (int attempt = 0; attempt < 4 && !fits; half *= 0.65) {
               fits = true;
               int k = 0;

               while (true) {
                  if (k < 4) {
                     double side = k < 2 ? -1.0 : 1.0;
                     double forward = k != 1 && k != 2 ? -1.0 : 1.0;
                     double x = cx + rx * half * side + dx * half * forward;
                     double z = cz + rz * half * side + dz * half * forward;
                     double y = surface(c, p, x, pos.y, z);
                     if (Double.isFinite(y) && !(Math.abs(y - centerY) > 0.06)) {
                        corners[k] = new Vec3d(x, y + 0.018, z);
                        k++;
                        continue;
                     }

                     fits = false;
                  }

                  attempt++;
                  break;
               }
            }

            if (fits) {
               BlockPos[] supports = new BlockPos[5];
               BlockState[] states = new BlockState[5];
               supports[0] = BlockPos.ofFloored(cx, centerY - 0.01, cz);

               for (int k = 0; k < 4; k++) {
                  supports[k + 1] = BlockPos.ofFloored(corners[k].add(0.0, -0.028, 0.0));
               }

               for (int k = 0; k < 5; k++) {
                  states[k] = c.world.getBlockState(supports[k]);
               }

               int limit = Math.max(8, (int)(s.integer("limit") * Math.min(1.0, VisualQuality.factor())));

               while (PRINTS.size() >= limit) {
                  PRINTS.removeFirst();
               }

               PRINTS.add(new Footsteps.Print(corners, new Vec3d(cx, centerY, cz), supports, states, s.text("style"), now, s.number("duration"), left, local));
            }
         }
      }
   }

   private static void render(MatrixStack matrices) {
      renderedQuads = 0;
      lastDrawNanos = 0L;
      MinecraftClient c = MinecraftClient.getInstance();
      double now = clock(c);
      FootstepsModule s = (FootstepsModule)ModuleRegistry.getModule(FootstepsModule.class);
      if (c.world != null && s.isEnabled() && !PRINTS.isEmpty()) {
         long started = System.nanoTime();
         Vec3d eye = c.gameRenderer.getCamera().getCameraPos();
         Matrix4f matrix = matrices.peek().getPositionMatrix();
         PRINTS.sort(Comparator.comparingDouble(px -> -px.center.squaredDistanceTo(eye)));

         for (Footsteps.Print p : PRINTS) {
            double age = now - p.born;
            double alpha = FootstepDesigns.opacity(age / p.duration);
            if (!(alpha < 0.005) && !(p.center.squaredDistanceTo(eye) > 1600.0)) {
               boolean imported = FootstepDesigns.isImported(p.style);
               RenderLayer layer = LAYERS.computeIfAbsent(
                  p.style + (imported ? (p.left ? "_left" : "_right") : ""),
                  key -> AccessorVisualRenderLayer.create(
                     "koth_footsteps_" + FootstepDesigns.index(p.style),
                     RenderSetup.builder(PIPE).texture("Sampler0", FootstepDesigns.texture(p.style, p.left)).translucent().expectedBufferSize(65536).build()
                  )
               );
               VertexConsumer out = BUFFERS.getBuffer(layer);
               int frame = FootstepDesigns.frame(age, s.number("speed"));
               int color = tint(s, alpha);

               for (int k = 0; k < 4; k++) {
                  double u = k < 2 ? 0.0 : 1.0;
                  if (p.left && !imported) {
                     u = 1.0 - u;
                  }

                  double v = k != 1 && k != 2 ? 1.0 : 0.0;
                  Vec3d point = p.corners[k].subtract(eye);
                  out.vertex(matrix, (float)point.x, (float)point.y, (float)point.z)
                     .texture((float)(imported ? u : (frame % 6 + u) / 6.0), (float)(imported ? v : (frame / 6 + v) / 4.0))
                     .color(color);
               }

               renderedQuads++;
            }
         }

         BUFFERS.draw();
         lastDrawNanos = System.nanoTime() - started;
      }
   }

   private Footsteps() {
   }

   private record Print(
      Vec3d[] corners, Vec3d center, BlockPos[] supports, BlockState[] states, String style, double born, double duration, boolean left, boolean local
   ) {
   }
}
