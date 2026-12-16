package dev.koth.engine.utils.visualfx;

import dev.koth.engine.categories.visuals.ChinaHatModule;
import dev.koth.engine.core.ModuleRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.util.Identifier;

public final class ChinaHat {
   public static final int SEGMENTS = 64;
   public static long submissions;

   public static Identifier texture(String theme) {
      return Identifier.of("kothvisuals", "textures/china_hat/" + switch (theme) {
         case "Sunset" -> "sunset";
         case "Rainbow" -> "rainbow";
         case "Custom" -> "custom";
         case "Black", "White", "Silver" -> "clean";
         default -> "aurora";
      } + ".png");
   }

   public static void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, ModelPart head) {
      MinecraftClient client = MinecraftClient.getInstance();
      ChinaHatModule module = (ChinaHatModule)ModuleRegistry.getModule(ChinaHatModule.class);
      if (module != null
         && module.isEnabled()
         && !state.invisible
         && !state.spectator
         && client.player != null
         && (state.id == client.player.getId() || module.flag("others"))) {
         draw(
            matrices,
            queue,
            state,
            head,
            module,
            module.text("theme"),
            client.world == null ? 0.0 : ((float)client.world.getTime() + client.getRenderTickCounter().getTickProgress(false)) / 20.0
         );
      }
   }

   public static void draw(
      MatrixStack matrices, OrderedRenderCommandQueue queue, PlayerEntityRenderState state, ModelPart head, ChinaHatModule m, String theme, double seconds
   ) {
      double radius = m.number("radius");
      double height = m.number("height");
      double rotation = m.flag("animated") ? seconds * m.number("speed") * 0.18 : 0.0;
      boolean rim = m.flag("rim");
      double uvRadius = rim ? 0.445 : 0.375;
      int primary = tint(theme, m, true);
      int secondary = tint(theme, m, false);
      float opacity = (float)m.number("opacity");
      matrices.push();
      head.applyTransform(matrices);
      matrices.translate(0.0, -0.57 - m.number("offset"), 0.0);
      queue.submitCustom(matrices, RenderLayers.entityTranslucentEmissive(texture(theme)), (entry, out) -> {
         for (int i = 0; i < 64; i++) {
            double a = i * Math.PI * 2.0 / 64.0;
            double b = (i + 1) * Math.PI * 2.0 / 64.0;
            int ca = Colors.mix(primary, secondary, (Math.cos(a) + 1.0) * 0.5);
            int cb = Colors.mix(primary, secondary, (Math.cos(b) + 1.0) * 0.5);
            face(out, entry, a, b, radius, height, rotation, uvRadius, ca, cb, opacity, false);
            face(out, entry, b, a, radius, height, rotation, uvRadius, cb, ca, opacity * 0.65F, true);
            if (rim) {
               vertex(out, entry, a, radius, 0.0, rotation, uvRadius, ca, opacity);
               vertex(out, entry, b, radius, 0.0, rotation, uvRadius, cb, opacity);
               vertex(out, entry, b, radius, 0.018, rotation, uvRadius, cb, opacity);
               vertex(out, entry, a, radius, 0.018, rotation, uvRadius, ca, opacity);
            }
         }
      });
      submissions++;
      matrices.pop();
   }

   public static int tint(String theme, ChinaHatModule m, boolean primary) {
      return switch (theme) {
         case "Black" -> -13618630;
         case "Silver" -> -6050372;
         case "White" -> -1;
         case "Custom" -> m.color(primary ? "color" : "secondary");
         default -> -1;
      };
   }

   private static void face(
      VertexConsumer out, Entry e, double a, double b, double r, double h, double rotation, double uv, int ca, int cb, float opacity, boolean under
   ) {
      double offset = under ? 0.012 : 0.0;
      vertex(out, e, a, 0.0, -h + offset, rotation, 0.0, ca, opacity);
      vertex(out, e, b, 0.0, -h + offset, rotation, 0.0, cb, opacity);
      vertex(out, e, b, r, offset, rotation, uv, cb, opacity);
      vertex(out, e, a, r, offset, rotation, uv, ca, opacity);
   }

   private static void vertex(VertexConsumer out, Entry e, double angle, double radius, double y, double rotation, double uvRadius, int color, float alpha) {
      out.vertex(e.getPositionMatrix(), (float)(Math.cos(angle) * radius), (float)y, (float)(Math.sin(angle) * radius))
         .color(Colors.alpha(color, alpha))
         .texture((float)(0.5 + Math.cos(angle + rotation) * uvRadius), (float)(0.5 + Math.sin(angle + rotation) * uvRadius))
         .overlay(OverlayTexture.DEFAULT_UV)
         .light(15728880)
         .normal(e, 0.0F, -1.0F, 0.0F);
   }

   private ChinaHat() {
   }
}
