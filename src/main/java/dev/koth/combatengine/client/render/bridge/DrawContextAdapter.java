package dev.koth.combatengine.client.render.bridge;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class DrawContextAdapter {
   private final DrawContext context;

   private DrawContextAdapter(DrawContext context) {
      this.context = context;
   }

   public static DrawContextAdapter wrap(DrawContext context) {
      return context == null ? null : new DrawContextAdapter(context);
   }

   public int width() {
      return this.context.getScaledWindowWidth();
   }

   public int height() {
      return this.context.getScaledWindowHeight();
   }

   public void pushMatrix() {
      this.context.getMatrices().pushMatrix();
   }

   public void popMatrix() {
      this.context.getMatrices().popMatrix();
   }

   public void translate(float x, float y) {
      this.context.getMatrices().translate(x, y);
   }

   public void drawItem(ItemStack stack, int x, int y) {
      this.context.drawItem(stack, x, y);
   }

   public void drawStackOverlay(TextRenderer textRenderer, ItemStack stack, int x, int y) {
      this.context.drawStackOverlay(textRenderer, stack, x, y);
   }

   public void drawText(TextRenderer textRenderer, Text text, int x, int y, int color, boolean shadow) {
      this.context.drawText(textRenderer, text, x, y, color, shadow);
   }

   public void addEntity(
      EntityRenderState state, float scale, Vector3f translation, Quaternionf rotation, Quaternionf overrideCameraAngle, int x1, int y1, int x2, int y2
   ) {
      this.context.addEntity(state, scale, translation, rotation, overrideCameraAngle, x1, y1, x2, y2);
   }
}
