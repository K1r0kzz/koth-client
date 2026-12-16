package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

public final class Animations extends Module {
   private final IntegerSetting mode = new IntegerSetting("Mode", "Swing animation style.", 1, 1, 3);
   private final BooleanSetting slow = new BooleanSetting("Slow", "Slow the local swing animation.", true);

   public Animations() {
      super("Animations", IconsPngType.VISUAL);
      this.addSettings(new ConfigSetting[]{this.mode, this.slow});
   }

   public boolean slowEnabled() {
      return this.slow.isEnabled();
   }

   public void swing(MatrixStack matrices, Arm arm, float progress) {
      int side = arm == Arm.RIGHT ? 1 : -1;
      matrices.translate(side * 0.56F, -0.52F, -0.72F);
      int style = this.mode.getValue();
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      if (style == 3 && arm == Arm.RIGHT && player != null && player.getMainHandStack().isIn(ItemTags.SWORDS)) {
         matrices.translate(0.0F, 0.1F, -0.2F);
         matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * 65.0F));
         matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(side * -100.0F));
         matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 20.0F));
         matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -220.0F));
         matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * MathHelper.sin(MathHelper.sqrt(progress) * (float) Math.PI) * -40.0F));
         matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -45.0F));
      } else {
         float first = MathHelper.sin(progress * progress * (float) Math.PI);
         float second = MathHelper.sin(MathHelper.sqrt(progress) * (float) Math.PI);
         matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (style == 2 ? 45.0F : 45.0F - first * 20.0F)));
         matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * second * (style == 3 ? -20.0F : -10.0F)));
         matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(second * (style == 2 ? -40.0F : -80.0F)));
         matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -45.0F));
      }

      matrices.scale(2.0F, 2.0F, 2.0F);
   }
}
