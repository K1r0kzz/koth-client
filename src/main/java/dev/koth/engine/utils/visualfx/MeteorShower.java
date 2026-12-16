package dev.koth.engine.utils.visualfx;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.engine.categories.visuals.MeteorShowerModule;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.mixins.AccessorVisualRenderLayer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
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
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4f;

public final class MeteorShower {
   private static final MeteorField FIELD = new MeteorField();
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(262144);
   private static final Immediate BUFFERS = VertexConsumerProvider.immediate(ALLOCATOR);
   private static MeteorShowerSchedule schedule = new MeteorShowerSchedule(0L);
   private static double visibility;
   private static Object world;
   private static long lastFrame;
   private static boolean wasEnabled;
   public static int renderedQuads;
   public static long lastDrawNanos;
   private static final RenderLayer[][] LAYERS = new RenderLayer[2][4];
   private static final int[] DRAW_ORDER = new int[]{2, 3, 0, 1};

   private static RenderPipeline pipeline(boolean glow) {
      return RenderPipeline.builder(new Snippet[0])
         .withLocation(Identifier.of("kothvisuals", "pipeline/meteor_shower" + (glow ? "_glow" : "")))
         .withVertexShader(Identifier.of("kothvisuals", "core/shooting_star"))
         .withFragmentShader(Identifier.of("kothvisuals", "core/shooting_star"))
         .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
         .withUniform("Projection", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0")
         .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
         .withBlend(glow ? new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE) : BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build();
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(MeteorShower::tick);
      WorldRenderEvents.END_MAIN.register((EndMain)c -> render(c.matrices()));
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)c -> ALLOCATOR.close());
   }

   public static void tick(MinecraftClient client) {
      boolean enabled = enabled();
      if (world != client.world || wasEnabled != enabled) {
         long seed = System.nanoTime();
         FIELD.reset(seed);
         schedule = new MeteorShowerSchedule(seed ^ 304924L);
         visibility = 0.0;
         lastFrame = 0L;
         world = client.world;
         wasEnabled = enabled;
      }
   }

   public static boolean enabled() {
      Module module = ModuleRegistry.getModule(MeteorShowerModule.class);
      return module != null && module.isEnabled();
   }

   public static double nightVisibility(long ticks) {
      double t = Math.floorMod(ticks, 24000L);
      return smooth((t - 12500.0) / 1800.0) * (1.0 - smooth((t - 22200.0) / 1300.0));
   }

   private static double smooth(double t) {
      t = Math.clamp(t, 0.0, 1.0);
      return t * t * (3.0 - 2.0 * t);
   }

   private static void render(MatrixStack matrices) {
      long started = System.nanoTime();
      renderedQuads = 0;
      lastDrawNanos = 0L;
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.world != null && client.world.getRegistryKey() == World.OVERWORLD && enabled()) {
         long now = System.nanoTime();
         double dt = lastFrame != 0L && !client.isPaused() ? Math.min(0.1, (now - lastFrame) / 1.0E9) : 0.0;
         lastFrame = now;
         MeteorShowerModule s = (MeteorShowerModule)ModuleRegistry.getModule(MeteorShowerModule.class);
         double target = s.flag("night") ? nightVisibility(client.world.getTimeOfDay()) : 1.0;
         double rain = client.world.getRainGradient(1.0F);
         target *= 1.0 - Math.clamp(rain, 0.0, 1.0) * 0.98;
         visibility = visibility + (target - visibility) * (1.0 - Math.exp(-dt * 4.0));
         int fps = client.getCurrentFps();
         int capFps = (Integer)client.options.getMaxFps().getValue();
         double targetFps = capFps > 0 && capFps < 260 ? Math.min(60, capFps) : 60.0;
         double quality = fps <= 0 ? 1.0 : Math.max(0.25, Math.min(1.0, fps / targetFps));
         int cap = MeteorShowerSchedule.cap(s.text("quality"));
         FIELD.update(dt, 0.0, cap, s.number("speed"));
         int spawn = schedule.update(dt, target > 0.1, s.number("frequency"), s.number("chance"), s.integer("count"), s.flag("shooting"));
         FIELD.emit(spawn, cap, s.number("speed"));
         if (!(visibility < 0.005) && CameraEnvironment.surface()) {
            int headColor = s.color("color");
            int tailColor = Colors.mix(headColor, 11056075, 0.35);
            double opacity = 0.8 * visibility;
            double size = 0.38;
            double trail = s.number("trail");
            double glow = s.flag("glow") ? 0.65 * quality : 0.0;
            int segments = "Low".equals(s.text("quality")) ? 8 : ("High".equals(s.text("quality")) ? 24 : 16);
            Matrix4f matrix = matrices.peek().getPositionMatrix();

            for (int pass = 0; pass < 2; pass++) {
               if (pass != 1 || !(glow <= 0.01)) {
                  for (int type : DRAW_ORDER) {
                     if (pass != 1 || type != 3) {
                        VertexConsumer out = BUFFERS.getBuffer(LAYERS[pass][type]);

                        for (MeteorField.Meteor meteor : FIELD.meteors()) {
                           double alpha = meteor.alpha() * opacity * (0.7 + Math.floorMod(meteor.seed(), 31) / 100.0);
                           if (!(alpha < 0.005)) {
                              boolean fireball = s.flag("large") && meteor.fireball();
                              double variedSize = size * (0.85 + Math.floorMod(meteor.seed(), 101) / 250.0) * (fireball ? 1.8 : 1.0);
                              double tailSeconds = Math.min(trail * (fireball ? 1.3 : 1.0), meteor.age());
                              int frame = MeteorArtwork.frame(meteor.age(), meteor.seed());
                              Vec3d head = point(meteor.direction());
                              if (type == 2) {
                                 for (int i = 0; i < segments; i++) {
                                    double u = (double)i / segments;
                                    double v = (i + 1.0) / segments;
                                    Vec3d a = point(meteor.direction(u * tailSeconds));
                                    Vec3d b = point(meteor.direction(v * tailSeconds));
                                    Vec3d side = a.crossProduct(b.subtract(a)).normalize();
                                    if (!(side.lengthSquared() < 0.01)) {
                                       a = a.add(side.multiply(meteor.wakeOffset(u, 0.18)));
                                       b = b.add(side.multiply(meteor.wakeOffset(v, 0.18)));
                                       double width = variedSize * (pass == 1 ? 2.8 : 1.6);
                                       double strength = alpha * (pass == 1 ? glow * 0.32 : 1.0);
                                       ribbon(
                                          out,
                                          matrix,
                                          a,
                                          b,
                                          side,
                                          width,
                                          width,
                                          u,
                                          v,
                                          Colors.alpha(Colors.mix(headColor, tailColor, u), strength * (1.0 - u) * (1.0 - u)),
                                          Colors.alpha(Colors.mix(headColor, tailColor, v), strength * (1.0 - v) * (1.0 - v)),
                                          frame
                                       );
                                    }
                                 }
                              } else if (type == 3 && fireball) {
                                 int count = quality < 0.4 ? 3 : (fireball ? 9 : 5);

                                 for (int ix = 1; ix <= count; ix++) {
                                    double u = (meteor.age() * 0.38 + (double)ix / count) % 1.0;
                                    Vec3d p = point(meteor.direction(tailSeconds * u));
                                    Vec3d side = head.crossProduct(p).normalize();
                                    double spread = Math.sin(ix * 13.7 + (meteor.seed() & 255L)) * u * variedSize * 1.4;
                                    p = p.add(side.multiply(spread)).add(0.0, -u * u * variedSize * 0.7, 0.0);
                                    sprite(
                                       out,
                                       matrix,
                                       p,
                                       variedSize * 0.35 * (1.0 - u * 0.5),
                                       Colors.alpha(tailColor, alpha * Math.sin(u * Math.PI) * (1.0 - u) * 0.9),
                                       MeteorArtwork.frame(meteor.age() * 1.3, meteor.seed() + ix),
                                       meteor.age() * 2.0 + ix
                                    );
                                 }
                              } else if (type == (fireball ? 1 : 0)) {
                                 double pulse = fireball ? Math.pow(Math.max(0.0, Math.sin(meteor.age() / meteor.duration() * Math.PI)), 6.0) : 0.0;
                                 double radius = variedSize * (pass == 1 ? 1.7 + pulse * 1.4 : 0.85);
                                 sprite(
                                    out,
                                    matrix,
                                    head,
                                    radius,
                                    Colors.alpha(headColor, alpha * (pass == 1 ? glow * 0.32 : 1.0)),
                                    frame,
                                    meteor.age() * (fireball ? 0.45 : 0.2)
                                 );
                              }
                           }
                        }

                        BUFFERS.draw();
                     }
                  }
               }
            }

            lastDrawNanos = System.nanoTime() - started;
         }
      } else {
         lastFrame = 0L;
      }
   }

   private static Vec3d point(MeteorField.Direction d) {
      return new Vec3d(d.x() * 128.0, d.y() * 128.0, d.z() * 128.0);
   }

   private static void sprite(VertexConsumer out, Matrix4f m, Vec3d center, double radius, int color, int frame, double angle) {
      Vec3d n = center.normalize();
      Vec3d right = n.crossProduct(new Vec3d(0.0, 1.0, 0.0)).normalize();
      if (right.lengthSquared() < 0.1) {
         right = new Vec3d(1.0, 0.0, 0.0);
      }

      Vec3d up = right.crossProduct(n).normalize();
      Vec3d r = right.multiply(Math.cos(angle) * radius).add(up.multiply(Math.sin(angle) * radius));
      Vec3d t = up.multiply(Math.cos(angle) * radius).subtract(right.multiply(Math.sin(angle) * radius));
      vertex(out, m, center.subtract(r).subtract(t), MeteorArtwork.u(frame, 0.0), MeteorArtwork.v(frame, 1.0), color);
      vertex(out, m, center.subtract(r).add(t), MeteorArtwork.u(frame, 0.0), MeteorArtwork.v(frame, 0.0), color);
      vertex(out, m, center.add(r).add(t), MeteorArtwork.u(frame, 1.0), MeteorArtwork.v(frame, 0.0), color);
      vertex(out, m, center.add(r).subtract(t), MeteorArtwork.u(frame, 1.0), MeteorArtwork.v(frame, 1.0), color);
      renderedQuads++;
   }

   private static void ribbon(VertexConsumer out, Matrix4f m, Vec3d a, Vec3d b, Vec3d side, double wa, double wb, double u, double v, int ca, int cb, int frame) {
      vertex(out, m, a.subtract(side.multiply(wa)), MeteorArtwork.u(frame, 0.094 + u * 0.812), MeteorArtwork.v(frame, 0.0), ca);
      vertex(out, m, a.add(side.multiply(wa)), MeteorArtwork.u(frame, 0.094 + u * 0.812), MeteorArtwork.v(frame, 1.0), ca);
      vertex(out, m, b.add(side.multiply(wb)), MeteorArtwork.u(frame, 0.094 + v * 0.812), MeteorArtwork.v(frame, 1.0), cb);
      vertex(out, m, b.subtract(side.multiply(wb)), MeteorArtwork.u(frame, 0.094 + v * 0.812), MeteorArtwork.v(frame, 0.0), cb);
      renderedQuads++;
   }

   private static void vertex(VertexConsumer out, Matrix4f m, Vec3d p, float u, float v, int color) {
      out.vertex(m, (float)p.x, (float)p.y, (float)p.z).color(color).texture(u, v);
   }

   public static int count() {
      return FIELD.meteors().size();
   }

   public static void resetForPreview(long seed) {
      FIELD.reset(seed);
   }

   private MeteorShower() {
   }

   static {
      for (int pass = 0; pass < 2; pass++) {
         RenderPipeline pipeline = pipeline(pass == 1);

         for (int type = 0; type < 4; type++) {
            LAYERS[pass][type] = AccessorVisualRenderLayer.create(
               "koth_meteor_shower_" + pass + "_" + type,
               RenderSetup.builder(pipeline).texture("Sampler0", MeteorArtwork.texture(type)).translucent().expectedBufferSize(262144).build()
            );
         }
      }
   }
}
