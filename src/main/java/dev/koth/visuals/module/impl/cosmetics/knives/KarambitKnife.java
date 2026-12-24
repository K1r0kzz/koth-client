package dev.koth.visuals.module.impl.cosmetics.knives;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.render.ColorUtil;
import java.util.List;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class KarambitKnife extends AbstractKnife {
   private static final float DEG = (float) (Math.PI / 180.0);
   private static final float FILL = 0.94F;
   private static final float STAGE_MOVES = 0.35F;
   private static boolean broken;
   private final float[] stage = new float[18];
   private Matrix4f restSeen;
   private final Vector3f restMiddle = new Vector3f();
   private float restSize = 1.0F;
   private static final float HELD_SCALE = 3.0F;
   private static final float HELD_AT = 0.22F;
   private static final Vector3f GRIP = new Vector3f(0.0F, 0.07F, 0.0F);

   public KarambitKnife() {
      super("karambit");
   }

   @Override
   public String name() {
      return "Karambit";
   }

   @Override
   public String description() {
      return "A claw with a ring that spins round your finger";
   }

   @Override
   public String credit() {
      return "Model: \"knife\" by chernyi.r (CC BY 4.0)";
   }

   @Override
   public List<String> camos() {
      return KarambitCamos.names();
   }

   @Override
   public int[] swatch(String camo) {
      KarambitCamos.Skin skin = KarambitCamos.of(camo);
      if (!skin.accent()) {
         return skin.swatch();
      } else {
         int color = 0xFF000000 | ClientBridge.themeAccent();
         return new int[]{color, ColorUtil.lerp(color, -1, 0.55F), -1};
      }
   }

   @Override
   public void warmUp() {
      KarambitMesh.lod(0);
      KarambitMesh.lod(1);
      super.warmUp();
   }

   @Override
   protected boolean ready() {
      if (broken) {
         return false;
      } else {
         try {
            KarambitMesh.lod(0);
            return true;
         } catch (Throwable error) {
            broken = true;
            KothBase.LOGGER.error("The karambit could not be loaded", error);
            return false;
         }
      }
   }

   @Override
   protected void drawKnife(FirstPersonKnifeContext firstPersonKnifeContext, float[] pose) {
      KarambitRenderer.submit(
         KarambitMesh.lod(0),
         KarambitCamos.of(firstPersonKnifeContext.camo),
         firstPersonKnifeContext.poses,
         firstPersonKnifeContext.collector,
         firstPersonKnifeContext.light,
         OverlayTexture.DEFAULT_UV,
         firstPersonKnifeContext.foil,
         KarambitRenderer.SHEEN,
         false,
         true
      );
   }

   @Override
   public void drawItem(KnifeItemContext knifeItemContext) {
      if (this.ready()) {
         KarambitCamos.Skin skin = KarambitCamos.of(knifeItemContext.camo);
         MatrixStack poses = knifeItemContext.poses;
         Vector3f vector3f = new Vector3f(KarambitRenderer.SHEEN);
         if (knifeItemContext.camera != null) {
            knifeItemContext.camera.transform(vector3f);
         }

         if (knifeItemContext.context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND && knifeItemContext.context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
            KnifeMoves moves = this.moves();
            if (moves != null) {
               boolean stage = knifeItemContext.stage();
               this.measure(moves);
               Matrix4f matrix4f = new Matrix4f(this.restSeen);
               if (stage && knifeItemContext.stageTrick != null && this.stagePose(knifeItemContext.stageTrick, knifeItemContext.stageTime, this.stage)) {
                  Matrix4f local = moves.rig.local(this.stage, new Matrix4f());
                  Vector3f mul = local.getTranslation(new Vector3f()).mul(0.35F);
                  matrix4f.mul(local.setTranslation(mul));
               }

               float restSize = 0.94F / this.restSize;
               poses.translate(0.5F, 0.5F, 0.5F);
               poses.scale(restSize, restSize, restSize);
               poses.translate(-this.restMiddle.x, -this.restMiddle.y, -this.restMiddle.z);
               poses.multiplyPositionMatrix(matrix4f);
               KarambitRenderer.submit(KarambitMesh.lod(stage ? 0 : 1), skin, poses, knifeItemContext.collector, knifeItemContext.light, knifeItemContext.overlay, knifeItemContext.foil, vector3f, true, false);
            }
         } else {
            poses.translate(0.22F, 0.22F, 0.5F);
            poses.multiply(new Quaternionf().rotationZ((float) (-Math.PI / 4)));
            poses.scale(3.0F, 3.0F, 3.0F);
            poses.translate(-GRIP.x, -GRIP.y, -GRIP.z);
            KarambitRenderer.submit(KarambitMesh.lod(1), skin, poses, knifeItemContext.collector, knifeItemContext.light, knifeItemContext.overlay, knifeItemContext.foil, vector3f, false, false);
         }
      }
   }

   private synchronized void measure(KnifeMoves moves) {
      if (this.restSeen == null) {
         KnifeRig.HandRig solve = moves.rig.solve(moves.rig.rest(), false, 1.0F, new KnifeRig.HandRig());
         Matrix4f restSeen = new Matrix4f(solve.root).setTranslation(0.0F, 0.0F, 0.0F);
         KarambitMesh lod = KarambitMesh.lod(1);
         Vector3f vector3f = new Vector3f(Float.MAX_VALUE);
         Vector3f vector = new Vector3f(-Float.MAX_VALUE);
         Vector3f measureVector = new Vector3f();

         for (int i = 0; i < lod.vertices; i++) {
            restSeen.transformPosition(measureVector.set(lod.x[i], lod.y[i], lod.z[i]));
            vector3f.min(measureVector);
            vector.max(measureVector);
         }

         this.restMiddle.set(vector3f).add(vector).mul(0.5F);
         this.restSize = Math.max(vector.x - vector3f.x, vector.y - vector3f.y);
         this.restSeen = restSeen;
      }
   }
}
