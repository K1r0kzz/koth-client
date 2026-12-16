package dev.koth.engine.utils.visualfx;

import dev.koth.engine.categories.visuals.AngelWingsModule;
import dev.koth.engine.core.ModuleRegistry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

public final class AngelWings {
   private static final Identifier TEXTURE = Identifier.of("kothvisuals", "textures/crafted/angel_vane.png");
   private static final List<AngelWingGeometry.Feather> FEATHERS = AngelWingGeometry.FEATHERS;
   private static final Map<Integer, AngelWings.Fold> FOLDS = new HashMap<>();
   private static Object world;
   private static NativeImageBackedTexture texture;

   private static AngelWingsModule settings() {
      return (AngelWingsModule)ModuleRegistry.getModule(AngelWingsModule.class);
   }

   private static boolean enabled() {
      return settings() != null && settings().isEnabled();
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)c -> tick());
   }

   public static void tick() {
      MinecraftClient c = MinecraftClient.getInstance();
      if (world != c.world || !enabled()) {
         FOLDS.clear();
         world = null;
      }
   }

   public static void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state) {
      MinecraftClient c = MinecraftClient.getInstance();
      if (world != c.world) {
         FOLDS.clear();
         world = c.world;
      }

      if (enabled() && !state.invisible && !state.spectator && c.player != null && (state.id == c.player.getId() || settings().flag("others"))) {
         AngelWingsModule m = settings();
         double now = c.world == null ? 0.0 : ((float)c.world.getTime() + c.getRenderTickCounter().getTickProgress(false)) / 20.0;
         double target = m.flag("fold") && state.isInSneakingPose ? 1.0 : 0.0;
         AngelWings.Fold f = FOLDS.computeIfAbsent(state.id, id -> new AngelWings.Fold(target, now));
         f.value = AngelWingPose.advance(f.value, target, now - f.time, m.number("foldSpeed"));
         f.glide = AngelWingPose.advance(f.glide, state.isGliding ? 1.0 : 0.0, now - f.time, 0.55);
         f.time = now;
         if (FOLDS.size() > 128) {
            FOLDS.entrySet().removeIf(e -> now - e.getValue().time > 2.0);
         }

         double closed = f.value;
         double motion = m.number("motion");
         double length = m.number("length") * 0.78;
         double spread = m.number("spread");
         double shade = m.number("shade");
         int base = m.flag("customColors") ? m.color("color") : -724761;
         int highlight = m.flag("customColors") ? m.color("highlight") : -1;
         int shadow = m.flag("customColors") ? m.color("shadow") : -5326388;
         ensureTexture();
         RenderLayer layer = RenderLayers.entityCutoutNoCull(TEXTURE);
         matrices.push();
         if (state.isInSneakingPose) {
            matrices.translate(0.0, 0.2, 0.0);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(28.0F));
         }

         matrices.translate(0.0, 0.16, 0.19);

         for (int side = -1; side <= 1; side += 2) {
            matrices.push();
            matrices.translate(side * (0.12 + closed * 0.08), 0.0, closed * 0.06);
            double flutter = Math.sin(now * 1.8) * (0.025 + f.glide * 0.018) * motion * (1.0 - closed);
            matrices.multiply(
               RotationAxis.POSITIVE_Y.rotation((float)(-side * (closed * 1.43 + (1.0 - spread) * 0.55 + f.glide * 0.18 * (1.0 - closed) + flutter)))
            );
            matrices.multiply(RotationAxis.POSITIVE_Z.rotation((float)(side * (closed * 0.48 - f.glide * 0.08 * (1.0 - closed)))));
            matrices.scale((float)(side * length), (float)length, (float)length);
            queue.submitCustom(matrices, layer, (entry, out) -> {
               for (AngelWingGeometry.Feather feather : FEATHERS) {
                  draw(out, entry, feather, now, closed, motion, base, highlight, shadow, shade, light);
               }
            });
            matrices.pop();
         }

         matrices.pop();
      } else {
         FOLDS.remove(state.id);
      }
   }

   private static void draw(
      VertexConsumer out,
      Entry entry,
      AngelWingGeometry.Feather f,
      double time,
      double closed,
      double motion,
      int base,
      int highlight,
      int shadow,
      double shade,
      int light
   ) {
      double angle = f.angle() + Math.sin(time * 1.65 + f.x() * 1.2) * 0.009 * motion * (1.0 - closed);
      float sin = (float)Math.sin(angle);
      float cos = (float)Math.cos(angle);

      for (int segment = 0; segment < 8; segment++) {
         float a = segment / 8.0F;
         float b = (segment + 1) / 8.0F;

         for (int strip = 0; strip < 4; strip++) {
            float left = -1.0F + strip * 0.5F;
            float right = left + 0.5F;
            point(out, entry, f, a, left, sin, cos, base, highlight, shadow, shade, light);
            point(out, entry, f, a, right, sin, cos, base, highlight, shadow, shade, light);
            point(out, entry, f, b, right, sin, cos, base, highlight, shadow, shade, light);
            point(out, entry, f, b, left, sin, cos, base, highlight, shadow, shade, light);
         }
      }
   }

   private static void point(
      VertexConsumer out,
      Entry entry,
      AngelWingGeometry.Feather f,
      float t,
      float edge,
      float sin,
      float cos,
      int base,
      int highlight,
      int shadow,
      double shade,
      int light
   ) {
      float width = AngelWingGeometry.width(f, t);
      float across = edge * width * (edge < 0.0F ? 0.78F : 1.0F);
      float along = t * f.length();
      float x = f.x() + across * cos - along * sin;
      float y = f.y() + across * sin + along * cos;
      float z = f.z() + 0.065F * t * t + 0.027F * (1.0F - edge * edge) * (1.0F - t);
      double darkness = (edge < 0.0F ? 0.2 : 0.07) * (1.0 - t * 0.55) + f.row() * 0.025;
      int vane = Colors.mix(base, highlight, Math.pow(t, 3.0) * 0.32 * shade);
      int color = Colors.mix(Colors.mix(vane, shadow, darkness * shade), highlight, (1.0F - Math.abs(edge)) * 0.32 * shade);
      out.vertex(entry.getPositionMatrix(), x, y, z)
         .color(color)
         .texture((edge + 1.0F) * 0.5F, t)
         .overlay(OverlayTexture.DEFAULT_UV)
         .light(light)
         .normal(entry, -cos * edge * 0.18F, -sin * edge * 0.18F, 0.98F);
   }

   private static void ensureTexture() {
   }

   private AngelWings() {
   }

   private static final class Fold {
      double value;
      double glide;
      double time;

      Fold(double value, double time) {
         this.value = value;
         this.time = time;
      }
   }
}
