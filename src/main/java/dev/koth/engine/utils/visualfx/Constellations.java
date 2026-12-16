package dev.koth.engine.utils.visualfx;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.engine.categories.visuals.ConstellationsModule;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.mixins.AccessorVisualRenderLayer;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.joml.Matrix4f;

public final class Constellations {
   private static final MeteorField METEORS = new MeteorField();
   private static final List<Constellations.Star[]> PATTERNS = new ArrayList<>();
   private static Object world;
   private static int count;
   private static boolean custom;
   private static double time;
   private static double visibility;
   private static double previous;
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(131072);
   private static final Immediate BUFFERS = VertexConsumerProvider.immediate(ALLOCATOR);
   private static final RenderLayer LAYER = AccessorVisualRenderLayer.create(
      "koth_constellations",
      RenderSetup.builder(
            RenderPipeline.builder(new Snippet[0])
               .withLocation(Identifier.of("kothvisuals", "pipeline/constellations"))
               .withVertexShader(Identifier.of("kothvisuals", "core/shooting_star"))
               .withFragmentShader(Identifier.of("kothvisuals", "core/constellation"))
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
      ClientTickEvents.END_CLIENT_TICK.register(Constellations::tick);
      WorldRenderEvents.END_MAIN.register((EndMain)c -> render(c.matrices()));
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)c -> ALLOCATOR.close());
   }

   private static boolean enabled() {
      return ModuleRegistry.getModule(ConstellationsModule.class) != null && ModuleRegistry.getModule(ConstellationsModule.class).isEnabled();
   }

   private static void tick(MinecraftClient c) {
      if (world != c.world || !enabled()) {
         world = c.world;
         time = 0.0;
         previous = 0.0;
         visibility = 0.0;
         METEORS.reset(19341L);
      }

      if (enabled() && c.world != null && c.player != null && c.world.getRegistryKey().equals(World.OVERWORLD) && !c.isPaused()) {
         ConstellationsModule s = (ConstellationsModule)ModuleRegistry.getModule(ConstellationsModule.class);
         time = time + 0.05 * s.number("speed");
         double rain = c.world.getRainGradient(1.0F);
         previous = visibility;
         double target = (s.flag("night") ? ConstellationPatterns.night(c.world.getTimeOfDay()) : 1.0) * (1.0 - Math.clamp(rain, 0.0, 1.0) * 0.97);
         visibility = visibility + (target - visibility) * 0.08;
         int next = s.integer("density");
         boolean varied = s.flag("custom");
         if (next != count || varied != custom || PATTERNS.isEmpty()) {
            count = next;
            custom = varied;
            PATTERNS.clear();

            for (int i = 0; i < count; i++) {
               double y = 1.0 - 2.0 * (i + 0.5) / count;
               double angle = i * 2.399963;
               double r = Math.sqrt(1.0 - y * y);
               Vec3d normal = new Vec3d(Math.cos(angle) * r, y, Math.sin(angle) * r);
               Vec3d right = normal.crossProduct(new Vec3d(0.0, 1.0, 0.0)).normalize();
               Vec3d up = right.crossProduct(normal).normalize();
               ConstellationPatterns.Point[] shape = ConstellationPatterns.pattern(i, custom);
               Constellations.Star[] points = new Constellations.Star[shape.length];

               for (int j = 0; j < points.length; j++) {
                  points[j] = new Constellations.Star(
                     normal.add(right.multiply(shape[j].x() * 0.17)).add(up.multiply(shape[j].y() * 0.17)).normalize().multiply(128.0),
                     ConstellationPatterns.appearance(i, j)
                  );
               }

               PATTERNS.add(points);
            }
         }

         boolean owner = MeteorShower.enabled();
         METEORS.update(0.05, s.flag("shooting") && !owner && visibility > 0.1 ? 0.025 : 0.0, !owner && s.flag("shooting") ? 1 : 0, 0.75);
      }
   }

   private static Vec3d rotated(Vec3d p, double angle, double drift) {
      return p.rotateX((float)angle).rotateY((float)((-Math.PI / 2) + drift));
   }

   private static void render(MatrixStack matrices) {
      MinecraftClient c = MinecraftClient.getInstance();
      if (enabled()
         && world == c.world
         && c.world != null
         && c.world.getRegistryKey().equals(World.OVERWORLD)
         && c.player != null
         && !c.player.isSubmergedInWater()) {
         ConstellationsModule s = (ConstellationsModule)ModuleRegistry.getModule(ConstellationsModule.class);
         float delta = c.getRenderTickCounter().getTickProgress(false);
         double alpha = previous + (visibility - previous) * delta;
         if (!(alpha < 0.002)) {
            double angle = Math.toRadians(
               ((Float)c.gameRenderer.getCamera().getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.STAR_ANGLE_VISUAL, delta)).floatValue()
            );
            double clock = time + delta * 0.05 * s.number("speed");
            Matrix4f m = matrices.peek().getPositionMatrix();
            VertexConsumer out = BUFFERS.getBuffer(LAYER);
            int base = s.color("color");
            boolean twinkling = s.flag("twinkle");
            boolean lines = s.flag("lines");
            double light = s.number("brightness");
            double size = s.number("size");
            double lineOpacity = s.number("lineOpacity");

            for (Constellations.Star[] pattern : PATTERNS) {
               Vec3d last = null;

               for (Constellations.Star star : pattern) {
                  Vec3d p = rotated(star.point, angle, clock * 3.0E-4);
                  ConstellationPatterns.Appearance appearance = star.appearance;
                  double horizon = Math.clamp(p.y / 12.0, 0.0, 1.0);
                  double phase = appearance.phase();
                  double twinkle = twinkling ? 0.82 + 0.18 * Math.sin(clock * 0.7 + phase) : 1.0;
                  double brightness = alpha * horizon * light * twinkle * appearance.brightness();
                  int rgb = base & 16777215;
                  int red = rgb >> 16 & 0xFF;
                  int green = rgb >> 8 & 0xFF;
                  int blue = rgb & 0xFF;
                  double warmth = appearance.warmth();
                  rgb = (int)(red * warmth) << 16 | green << 8 | (int)(blue * (1.95 - warmth));
                  sprite(out, m, p, 0.55 * size * appearance.size(), color(rgb, brightness));
                  if (last != null && lines) {
                     double fade = Math.clamp(Math.min(last.y, p.y) / 12.0, 0.0, 1.0);
                     line(out, m, last, p, 0.045, color(base, alpha * fade * lineOpacity));
                  }

                  last = p;
               }
            }

            if (s.flag("shooting") && !MeteorShower.enabled()) {
               for (MeteorField.Meteor meteor : METEORS.meteors()) {
                  MeteorField.Direction d = meteor.direction();
                  Vec3d head = new Vec3d(d.x(), d.y(), d.z()).multiply(128.0);
                  double a = meteor.alpha() * alpha;
                  sprite(out, m, head, 0.4, color(base, a));
                  Vec3d last = head;

                  for (int i = 1; i <= 10; i++) {
                     MeteorField.Direction tail = meteor.direction(i * 0.065);
                     Vec3d p = new Vec3d(tail.x(), tail.y(), tail.z()).multiply(128.0);
                     line(out, m, last, p, 0.07 * (1.0 - i / 12.0), color(base, a * (1.0 - i / 11.0) * 0.5));
                     last = p;
                  }
               }
            }

            BUFFERS.draw();
         }
      }
   }

   private static int color(int rgb, double alpha) {
      return (int)(Math.clamp(alpha, 0.0, 1.0) * 255.0) << 24 | rgb & 16777215;
   }

   private static void sprite(VertexConsumer out, Matrix4f m, Vec3d center, double size, int color) {
      Vec3d right = center.normalize().crossProduct(new Vec3d(0.0, 1.0, 0.0)).normalize();
      if (right.lengthSquared() < 0.1) {
         right = new Vec3d(1.0, 0.0, 0.0);
      }

      Vec3d up = right.crossProduct(center.normalize()).normalize();
      right = right.multiply(size);
      up = up.multiply(size);
      vertex(out, m, center.subtract(right).subtract(up), 0.0F, 0.0F, color);
      vertex(out, m, center.add(right).subtract(up), 1.0F, 0.0F, color);
      vertex(out, m, center.add(right).add(up), 1.0F, 1.0F, color);
      vertex(out, m, center.subtract(right).add(up), 0.0F, 1.0F, color);
   }

   private static void line(VertexConsumer out, Matrix4f m, Vec3d a, Vec3d b, double width, int color) {
      Vec3d side = a.crossProduct(b.subtract(a)).normalize().multiply(width);
      vertex(out, m, a.subtract(side), -1.0F, 0.0F, color);
      vertex(out, m, a.add(side), -1.0F, 1.0F, color);
      vertex(out, m, b.add(side), -1.0F, 1.0F, color);
      vertex(out, m, b.subtract(side), -1.0F, 0.0F, color);
   }

   private static void vertex(VertexConsumer out, Matrix4f m, Vec3d p, float u, float v, int color) {
      out.vertex(m, (float)p.x, (float)p.y, (float)p.z).texture(u, v).color(color);
   }

   private Constellations() {
   }

   private record Star(Vec3d point, ConstellationPatterns.Appearance appearance) {
   }
}
