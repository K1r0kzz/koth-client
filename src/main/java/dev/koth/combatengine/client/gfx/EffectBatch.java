package dev.koth.combatengine.client.gfx;

import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.render.batch.RenderBatch;

public interface EffectBatch extends RenderBatch {
   void draw(
      TextureView var1,
      float var2,
      float var3,
      float var4,
      float var5,
      float var6,
      float var7,
      int var8,
      boolean var9,
      float var10,
      float var11,
      float var12,
      float var13,
      float var14
   );

   default void draw(TextureView texture, float x, float y, float width, float height, float radius, float opacity, int tint, boolean mask, float depth) {
      this.draw(texture, x, y, width, height, radius, opacity, tint, mask, 0.0F, 0.0F, 1.0F, 1.0F, depth);
   }

   default void draw(TextureView texture, float x, float y, float width, float height, float radius, float opacity, float depth) {
      this.draw(texture, x, y, width, height, radius, opacity, -1, false, depth);
   }

   default boolean isFull() {
      return false;
   }
}
