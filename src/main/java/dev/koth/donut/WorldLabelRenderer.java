package dev.koth.donut;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

/**
 * Tracers of the old client. The points are collected while the boxes are drawn and then
 * drawn as see-through lines from the centre of the view to each block.
 */
public final class WorldLabelRenderer {
  public static final int count = 1024;
  public static final double[] valueArray = new double[count];
  public static final double[] valueArray2 = new double[count];
  public static final double[] valueArray3 = new double[count];
  public static final int[] countArray = new int[count];
  public static final float[] amountArray = new float[count];
  public static final float[] amountArray2 = new float[count];
  public static int count2;

  private WorldLabelRenderer() {}

  public static void update() {
    count2 = 0;
  }

  public static void render(double x, double y, double z, int color, float width, float maxDistance) {
    if (count2 < count && color >>> 24 != 0 && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)) {
      valueArray[count2] = x;
      valueArray2[count2] = y;
      valueArray3[count2] = z;
      countArray[count2] = color;
      amountArray[count2] = width;
      amountArray2[count2] = maxDistance;
      count2++;
    }
  }

  public static void flush(Immediate immediate, MatrixStack matrixStack, Vec3d cameraPos) {
    if (count2 == 0) return;
    Camera camera = MinecraftClient.getInstance().gameRenderer.getCamera();
    Vec3d look = Vec3d.fromPolar(camera.getPitch(), camera.getYaw());
    float startX = (float) look.x, startY = (float) look.y, startZ = (float) look.z;
    VertexConsumer buffer = immediate.getBuffer(VertexConsumerSupport.renderLayer2);
    MatrixStack.Entry entry = matrixStack.peek();
    for (int index = 0; index < count2; index++) {
      double dx = valueArray[index] - cameraPos.x;
      double dy = valueArray2[index] - cameraPos.y;
      double dz = valueArray3[index] - cameraPos.z;
      double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
      float max = amountArray2[index];
      float fade = max <= 0.0F ? 1.0F : (float) Math.max(0.15, 1.0 - distance / max);
      int color = countArray[index];
      int alpha = Math.round((color >>> 24) * fade);
      int faded = (alpha << 24) | (color & 0xFFFFFF);
      VertexConsumerSupport4.render2(buffer, entry, startX, startY, startZ, (float) dx, (float) dy, (float) dz, faded, Math.max(1.0F, amountArray[index]));
    }
    count2 = 0;
    VertexConsumerSupport.apply(immediate);
  }
}
