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
import org.joml.Vector3f;

public final class HuntingKnife extends AbstractKnife {
   private static final float SLOT_SCALE = 1.62F;
   private static final float MIDDLE = -0.0155F;
   private static final float HELD_SCALE = 0.85F;
   private static final float HELD_AT = 0.22F;
   private static final float GRIP = -0.205F;
   private final float[] stage = new float[18];

   public HuntingKnife() {
      super("hunting");
   }

   @Override
   public String name() {
      return "Hunting Knife";
   }

   @Override
   public String description() {
      return "A folding knife that flicks open and locks";
   }

   @Override
   public String credit() {
      return "Model: \"Hunting Knife [4K]\" by Lyndschoko (CC BY 4.0)";
   }

   @Override
   public List<String> camos() {
      ArrayList<String> names = new ArrayList<>();
      HuntingKnifeRenderer.CAMOS.forEach(skin -> names.add(skin.name()));
      return names;
   }

   @Override
   public int[] swatch(String camo) {
      HuntingKnifeRenderer.Skin skin = HuntingKnifeRenderer.camo(camo);
      return new int[]{skin.swatchA(), skin.swatchB()};
   }

   @Override
   public void warmUp() {
      HuntingKnifeRenderer.model();
      super.warmUp();
   }

   @Override
   protected boolean ready() {
      return HuntingKnifeRenderer.model() != null;
   }

   @Override
   protected void drawKnife(FirstPersonKnifeContext firstPersonKnifeContext, float[] pose) {
      MatrixStack poses = firstPersonKnifeContext.poses;
      int size = HuntingKnifeRenderer.size(MinecraftClient.getInstance().getWindow().getFramebufferHeight() * 0.35F * firstPersonKnifeContext.size);
      HuntingKnifeRenderer.draw(
         HuntingKnifeRenderer.model(),
         pose[15],
         HuntingKnifeRenderer.camo(firstPersonKnifeContext.camo),
         size,
         poses,
         firstPersonKnifeContext.collector,
         firstPersonKnifeContext.light,
         OverlayTexture.DEFAULT_UV,
         firstPersonKnifeContext.foil,
         HuntingKnifeRenderer.RenderStyle.VIEW,
         null,
         poses.peek().getPositionMatrix().determinant3x3() < 0.0F
      );
   }

   @Override
   public void drawItem(KnifeItemContext knifeItemContext) {
      HuntingKnifeModel model = HuntingKnifeRenderer.model();
      if (model != null) {
         MatrixStack poses = knifeItemContext.poses;
         HuntingKnifeRenderer.Skin camo = HuntingKnifeRenderer.camo(knifeItemContext.camo);
         float angle = 0.0F;
         if (knifeItemContext.context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND && knifeItemContext.context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
            poses.translate(0.5F, 0.5F, 0.5F);
            poses.multiplyPositionMatrix(new Matrix4f().rotationZ((float)Math.toRadians(45.0)));
            poses.scale(1.62F, 1.62F, 1.62F);
            poses.translate(0.0155F, 0.0F, 0.0F);
            KnifeMoves moves = this.moves();
            if (knifeItemContext.stage() && knifeItemContext.stageTrick != null && moves != null && this.stagePose(knifeItemContext.stageTrick, knifeItemContext.stageTime, this.stage)) {
               Matrix4f matrix4f = moves.rig.local(this.stage, new Matrix4f());
               poses.multiplyPositionMatrix(matrix4f.setTranslation(matrix4f.getTranslation(new Vector3f()).mul(0.4F)));
               angle = this.stage[15];
            }

            HuntingKnifeRenderer.draw(
               model, angle, camo, knifeItemContext.stage() ? 512 : 64, poses, knifeItemContext.collector, knifeItemContext.light, knifeItemContext.overlay, knifeItemContext.foil, HuntingKnifeRenderer.RenderStyle.FLAT, null, false
            );
         } else {
            poses.translate(0.22F, 0.22F, 0.5F);
            poses.multiplyPositionMatrix(new Matrix4f().rotationZ((float)Math.toRadians(45.0)));
            poses.scale(0.85F, 0.85F, 0.85F);
            poses.translate(0.205F, 0.0F, 0.0F);
            HuntingKnifeRenderer.draw(
               model, 0.0F, camo, 128, poses, knifeItemContext.collector, knifeItemContext.light, knifeItemContext.overlay, knifeItemContext.foil, HuntingKnifeRenderer.RenderStyle.WORLD, knifeItemContext.camera, false
            );
         }
      }
   }

   @Override
   public boolean dev(Hand hand, String[] entries) {
      if (entries.length > 0 && entries[0].equals("timing")) {
         MinecraftClient client = MinecraftClient.getInstance();
         KothBase.LOGGER
            .info(
               "[knives] hunting: {} (fps {}, arms {})",
               new Object[]{HuntingKnifeRenderer.timing(), client.getCurrentFps(), client.player == null ? "?" : client.player.getSkin().model()}
            );
         return true;
      } else {
         return super.dev(hand, entries);
      }
   }
}
