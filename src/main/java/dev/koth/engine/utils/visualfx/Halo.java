package dev.koth.engine.utils.visualfx;

import dev.koth.engine.categories.visuals.HaloModule;
import dev.koth.engine.categories.visuals.VisualQualityModule;
import dev.koth.engine.core.ModuleRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public final class Halo {
   private static final Identifier WHITE = Identifier.of("kothvisuals", "textures/crafted/metal.png");
   private static boolean texture;

   public static void render(MatrixStack matrices, OrderedRenderCommandQueue queue, PlayerEntityRenderState state, ModelPart head) {
      MinecraftClient c = MinecraftClient.getInstance();
      HaloModule s = (HaloModule)ModuleRegistry.getModule(HaloModule.class);
      if (s != null && s.isEnabled() && !state.invisible && !state.spectator && c.player != null && (state.id == c.player.getId() || s.flag("others"))) {
         VisualQualityModule q = (VisualQualityModule)ModuleRegistry.getModule(VisualQualityModule.class);
         double radius = s.number("radius");
         double thickness = s.number("thickness");
         double time = q != null && q.isEnabled() && q.animation().equals("Off")
            ? 0.0
            : (c.world == null ? 0.0 : ((float)c.world.getTime() + c.getRenderTickCounter().getTickProgress(false)) / 20.0) * s.number("speed");
         matrices.push();
         head.applyTransform(matrices);
         matrices.translate(0.0, -0.5 - s.number("offset"), 0.0);
         queue.submitCustom(
            matrices,
            RenderLayers.entityTranslucentEmissive(WHITE),
            (entry, out) -> HaloDesigns.draw(
               s.text("style"),
               radius,
               thickness,
               time,
               (a, b, pointC, d, phase, shade) -> {
                  int color = s.flag("rainbow")
                     ? Colors.rainbow(phase + time)
                     : Colors.mix(s.color("color"), s.color("secondary"), 0.5 + 0.5 * Math.sin(phase * Math.PI * 2.0 - time));
                  int tint = (int)(s.number("opacity") * 255.0) << 24;

                  for (int shift = 0; shift <= 16; shift += 8) {
                     tint |= (int)((color >> shift & 0xFF) * shade) << shift;
                  }

                  int corner = 0;

                  for (HaloDesigns.Point p : new HaloDesigns.Point[]{a, b, pointC, d}) {
                     out.vertex(entry.getPositionMatrix(), (float)p.x(), (float)p.y(), (float)p.z())
                        .color(tint)
                        .texture(corner != 1 && corner != 2 ? 0.0F : 1.0F, corner++ >= 2 ? 1.0F : 0.0F)
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(15728880)
                        .normal(entry, 0.0F, -1.0F, 0.0F);
                  }
               }
            )
         );
         matrices.pop();
      }
   }

   private Halo() {
   }
}
