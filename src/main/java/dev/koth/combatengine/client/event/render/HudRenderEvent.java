package dev.koth.combatengine.client.event.render;

import dev.koth.combatengine.client.event.Event;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.render.bridge.DrawContextAdapter;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

public class HudRenderEvent extends Event {
   private MatrixStack matrices;
   private float tickDelta;
   private DrawContextAdapter drawContext;
   private UiRenderer renderer;
   private TextureView texture;

   public HudRenderEvent(MatrixStack matrices, float tickDelta, DrawContextAdapter drawContext, UiRenderer renderer, TextureView texture) {
      this.matrices = matrices;
      this.tickDelta = tickDelta;
      this.drawContext = drawContext;
      this.renderer = renderer;
      this.texture = texture;
   }

   public int getWidth() {
      return (int)Math.ceil(MinecraftClient.getInstance().getWindow().getFramebufferWidth() / 2.0);
   }

   public Matrix4f createIdentityMatrix() {
      return new Matrix4f();
   }

   public int getHeight() {
      return (int)Math.ceil(MinecraftClient.getInstance().getWindow().getFramebufferHeight() / 2.0);
   }

   public MatrixStack getMatrices() {
      return this.matrices;
   }

   public float getTickDelta() {
      return this.tickDelta;
   }

   public DrawContextAdapter getDrawContext() {
      return this.drawContext;
   }

   public UiRenderer getRenderer() {
      return this.renderer;
   }

   public TextureView getTexture() {
      return this.texture;
   }
}
