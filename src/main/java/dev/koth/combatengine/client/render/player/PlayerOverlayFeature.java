package dev.koth.combatengine.client.render.player;

import dev.koth.combatengine.client.gfx.MatrixStackTransforms;
import dev.koth.combatengine.client.modules.impl.render.ChinaHat;
import dev.koth.combatengine.client.modules.impl.render.Freecam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

public class PlayerOverlayFeature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
   private static final float MAX_MODEL_SCALE_SQUARED = 16.0F;
   private static final float HEAD_ROTATION_DEGREES = 180.0F;
   private static final float HEAD_OFFSET = 0.42F;

   public PlayerOverlayFeature(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
      super(context);
   }

   public void render(MatrixStack matrices, OrderedRenderCommandQueue commands, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
      boolean bypass = Freecam.isPerspectiveRefreshBypassed();
      ChinaHat chinaHat = ChinaHat.instance;
      if (bypass || chinaHat != null) {
         if (chinaHat.isEnabled()) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null && state.id == client.player.getId()) {
               Matrix4f matrix = matrices.peek().getPositionMatrix();
               float scaleSquared = matrix.m00() * matrix.m00() + matrix.m01() * matrix.m01() + matrix.m02() * matrix.m02();
               if (!bypass) {
                  if (scaleSquared > 16.0F) {
                     return;
                  }

                  matrices.push();
               }

               PlayerEntityModel model = (PlayerEntityModel)this.getContextModel();
               model.getRootPart().applyTransform(matrices);
               model.head.applyTransform(matrices);
               MatrixStackTransforms.rotate(matrices, RotationAxis.POSITIVE_Z.rotationDegrees(180.0F));
               matrices.translate(0.0F, 0.42F, 0.0F);
               chinaHat.render(matrices.peek().getPositionMatrix());
               matrices.pop();
            }
         }
      }
   }
}
