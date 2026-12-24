package dev.koth.visuals.packages.client.sword;

import dev.koth.visuals.module.impl.cosmetics.knives.KnifeItemContext;
import dev.koth.visuals.module.impl.cosmetics.knives.KnifeKind;
import dev.koth.visuals.module.impl.cosmetics.knives.KnifeRegistry;
import dev.koth.visuals.module.impl.cosmetics.KnivesModule;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.item.ItemRenderState.Glint;
import net.minecraft.client.render.item.ItemRenderState.LayerRenderState;
import net.minecraft.client.render.item.model.special.SpecialModelRenderer;
import net.minecraft.client.render.model.json.Transformation;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.HeldItemContext;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import dev.koth.visuals.annotations.Nullable;

public final class SwordHud {
   private static final SwordHud.KnifeRenderer RENDERER = new SwordHud.KnifeRenderer();
   private static final Transformation THIRD_RIGHT = transform(0.0F, -90.0F, 55.0F, 0.0F, 4.0F, 0.5F, 0.85F);
   private static final Transformation THIRD_LEFT = transform(0.0F, 90.0F, -55.0F, 0.0F, 4.0F, 0.5F, 0.85F);
   private static final Vector3fc[] CUBE = new Vector3fc[8];
   private static int revision;

   private SwordHud() {
   }

   public static boolean update(ItemRenderState itemRenderState, ItemStack stack, ItemDisplayContext itemDisplayContext, @Nullable HeldItemContext heldItemContext) {
      if (!shown(stack, itemDisplayContext, heldItemContext)) {
         return false;
      } else {
         KnifeKind selected = KnifeRegistry.selected();
         SwordHud.KnifeRef modelKey = new SwordHud.KnifeRef(selected, KnifeRegistry.camo(selected));
         itemRenderState.addModelKey(RENDERER);
         itemRenderState.addModelKey(modelKey);
         if (revision != 0) {
            itemRenderState.addModelKey(revision);
         }

         LayerRenderState newLayer = itemRenderState.newLayer();
         if (stack.hasGlint()) {
            newLayer.setGlint(Glint.STANDARD);
            itemRenderState.markAnimated();
            itemRenderState.addModelKey(Glint.STANDARD);
         }

         newLayer.setSpecialModel(RENDERER, modelKey);
         newLayer.setUseLight(false);
         newLayer.setTransform(
            itemDisplayContext == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
               ? THIRD_LEFT
               : (itemDisplayContext == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND ? THIRD_RIGHT : Transformation.IDENTITY)
         );
         newLayer.setVertices(() -> CUBE);
         return true;
      }
   }

   public static boolean shown(ItemStack stack, ItemDisplayContext itemDisplayContext, @Nullable HeldItemContext heldItemContext) {
      KnivesModule module = KnifeRegistry.module();
      if (!module.enabled() || !KnifeRegistry.sword(stack)) {
         return false;
      } else if (itemDisplayContext == ItemDisplayContext.GUI) {
         return true;
      } else if (itemDisplayContext != ItemDisplayContext.THIRD_PERSON_LEFT_HAND && itemDisplayContext != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
         return false;
      } else {
         ClientPlayerEntity player = MinecraftClient.getInstance().player;
         if (player != null && heldItemContext == player) {
            boolean offhand = player.getOffHandStack() == stack && player.getMainHandStack() != stack;
            return !offhand || module.offhand.enabled();
         } else {
            return false;
         }
      }
   }

   public static void retune() {
      revision++;
   }

   private static Transformation transform(float rotationX, float rotationY, float rotationZ, float translationX, float translationY, float translationZ, float scale) {
      return new Transformation(new Vector3f(rotationX, rotationY, rotationZ), new Vector3f(translationX / 16.0F, translationY / 16.0F, translationZ / 16.0F), new Vector3f(scale, scale, scale));
   }

   static {

      for (int index = 0; index < 8; index++) {
         CUBE[index] = new Vector3f(index & 1, index >> 1 & 1, index >> 2 & 1);
      }
   }

   private static final class KnifeRenderer implements SpecialModelRenderer<SwordHud.KnifeRef> {
      public void render(
         @Nullable SwordHud.KnifeRef knifeRef, ItemDisplayContext displayContext, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay, boolean glint, int outlineColor
      ) {
         if (knifeRef != null) {
            matrices.push();

            try {
               knifeRef.kind()
                  .drawItem(
                     new KnifeItemContext(
                        displayContext,
                        matrices,
                        queue,
                        light,
                        overlay,
                        glint,
                        knifeRef.camo(),
                        displayContext == ItemDisplayContext.GUI ? null : MinecraftClient.getInstance().gameRenderer.getCamera().getRotation(),
                        -1.0F,
                        null
                     )
                  );
            } finally {
               matrices.pop();
            }
         }
      }

      public void collectVertices(Consumer<Vector3fc> consumer) {
         for (Vector3fc vector3fc : SwordHud.CUBE) {
            consumer.accept(vector3fc);
         }
      }

      @Nullable
      public SwordHud.KnifeRef getData(ItemStack stack) {
         return null;
      }
   }

   record KnifeRef(KnifeKind kind, String camo) {
   }
}
