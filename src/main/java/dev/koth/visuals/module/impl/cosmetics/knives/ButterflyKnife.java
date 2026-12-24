package dev.koth.visuals.module.impl.cosmetics.knives;

import dev.koth.visuals.KothBase;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.Hand;
import org.joml.Matrix4f;

public final class ButterflyKnife extends AbstractKnife {
   private final float[] stage = new float[18];
   private static final float SLOT_SCALE = 1.08F;
   private static final float MIDDLE = -0.073F;
   private static final float HELD_SCALE = 0.92F;
   private static final float HELD_AT = 0.22F;
   private static final float HELD_GRIP = -0.3F;

   public ButterflyKnife() {
      super("butterfly");
   }

   @Override
   public String name() {
      return "Butterfly Knife";
   }

   @Override
   public String description() {
      return "A balisong that flips open in your hand";
   }

   @Override
   public String credit() {
      return "Model: \"butterfly knife\" by Kreeptonit (CC BY 4.0)";
   }

   @Override
   public List<String> camos() {
      ArrayList<String> names = new ArrayList<>();
      ButterflyRenderer.CAMOS.forEach(skin -> names.add(skin.name()));
      return names;
   }

   @Override
   public int[] swatch(String camo) {
      return ButterflyRenderer.camo(camo).swatch();
   }

   @Override
   public void warmUp() {
      ButterflyRenderer.model();
      super.warmUp();
   }

   @Override
   protected boolean ready() {
      return ButterflyRenderer.model() != null;
   }

   @Override
   protected void drawKnife(FirstPersonKnifeContext firstPersonKnifeContext, float[] pose) {
      ButterflyModel model = ButterflyRenderer.model();
      ButterflyRenderer.draw(
         model,
         1,
         rad(pose[15]),
         rad(pose[16]),
         ButterflyRenderer.camo(firstPersonKnifeContext.camo),
         firstPersonKnifeContext.poses,
         firstPersonKnifeContext.collector,
         firstPersonKnifeContext.light,
         OverlayTexture.DEFAULT_UV,
         firstPersonKnifeContext.foil,
         null,
         false,
         true
      );
   }

   private static float rad(float degrees) {
      return (float)Math.toRadians(degrees);
   }

   @Override
   public void drawItem(KnifeItemContext knifeItemContext) {
      ButterflyModel model = ButterflyRenderer.model();
      if (model != null) {
         MatrixStack poses = knifeItemContext.poses;
         ButterflyRenderer.Skin camo = ButterflyRenderer.camo(knifeItemContext.camo);
         float hingeAngle = 0.0F;
         float foldAngle = 0.0F;
         boolean sameContext = knifeItemContext.context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || knifeItemContext.context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
         if (sameContext) {
            poses.translate(0.22F, 0.22F, 0.5F);
            poses.multiplyPositionMatrix(new Matrix4f().rotateZ((float)Math.toRadians(-45.0)));
            poses.scale(0.92F, 0.92F, 0.92F);
            poses.translate(0.0F, 0.3F, 0.0F);
         } else {
            poses.translate(0.5F, 0.5F, 0.5F);
            poses.multiplyPositionMatrix(new Matrix4f().rotateZ((float)Math.toRadians(-45.0)));
            poses.scale(1.08F, 1.08F, 1.08F);
            poses.translate(0.0F, 0.073F, 0.0F);
            KnifeMoves moves = this.moves();
            if (knifeItemContext.stage() && knifeItemContext.stageTrick != null && moves != null && this.stagePose(knifeItemContext.stageTrick, knifeItemContext.stageTime, this.stage)) {
               Matrix4f matrix4f = moves.rig.local(this.stage, new Matrix4f());
               poses.translate(0.0F, -0.073F, 0.0F);
               poses.multiplyPositionMatrix(new Matrix4f().translation(0.0F, 0.073F, 0.0F).mul(matrix4f).translate(0.0F, -0.073F, 0.0F));
               poses.translate(0.0F, 0.073F, 0.0F);
               hingeAngle = rad(this.stage[15]);
               foldAngle = rad(this.stage[16]);
            }
         }

         ButterflyRenderer.draw(
            model, knifeItemContext.stage() ? 0 : 2, hingeAngle, foldAngle, camo, poses, knifeItemContext.collector, knifeItemContext.light, knifeItemContext.overlay, knifeItemContext.foil, knifeItemContext.camera, !sameContext, false
         );
      }
   }

   @Override
   public boolean dev(Hand hand, String[] entries) {
      if (entries.length > 0 && entries[0].equals("timing")) {
         KothBase.LOGGER.info("[knives] butterfly: {} (fps {})", ButterflyRenderer.timing(), MinecraftClient.getInstance().getCurrentFps());
         return true;
      } else {
         return super.dev(hand, entries);
      }
   }
}
