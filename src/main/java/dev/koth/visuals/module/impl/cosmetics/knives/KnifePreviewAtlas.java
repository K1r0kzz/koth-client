package dev.koth.visuals.module.impl.cosmetics.knives;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.render.Renderer;
import java.util.Arrays;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.ProjectionMatrix2;
import net.minecraft.client.render.DiffuseLighting.Type;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4fStack;
import dev.koth.visuals.annotations.Nullable;

public final class KnifePreviewAtlas {
   private static final int SIZE = 2048;
   private static final int STAGE_H = 1024;
   private static final int CARD_W = 512;
   private static final int CARD_H = 256;
   private static final int CARDS_PER_ROW = 4;
   public static final int STAGE = 0;
   public static final int CARDS = 16;
   private static final long[] DRAWN = new long[17];
   private static final String[] KEYS = new String[17];
   @Nullable
   private static GpuTexture color;
   @Nullable
   private static GpuTexture depth;
   @Nullable
   private static GpuTextureView colorView;
   @Nullable
   private static GpuTextureView depthView;
   @Nullable
   private static ProjectionMatrix2 projection;
   private static boolean failed;

   private KnifePreviewAtlas() {
   }

   public static boolean draw(Canvas canvas, int kind, KnifePreviewAtlas.PreviewCell preview, float cardX, float cardY, float width, float stageHeight, int color) {
      if (!failed && !(width <= 1.0F) && !(stageHeight <= 1.0F) && kind >= 0 && kind <= 16) {
         int scissorX;
         int atlasY;
         int scissorWidth;
         int scissorHeight;
         if (kind == 0) {
            scissorWidth = 2048;
            scissorHeight = Math.round(2048.0F * stageHeight / width);
            if (scissorHeight > 1024) {
               scissorHeight = 1024;
               scissorWidth = Math.round(1024.0F * width / stageHeight);
            }

            scissorX = 0;
            atlasY = 0;
         } else {
            int slot = kind - 1;
            scissorWidth = 512;
            scissorHeight = Math.round(512.0F * stageHeight / width);
            if (scissorHeight > 256) {
               scissorHeight = 256;
               scissorWidth = Math.round(256.0F * width / stageHeight);
            }

            scissorX = slot % 4 * 512;
            atlasY = 1024 + slot / 4 * 256;
         }

         try {
            long frame = Renderer.get().frame();
            String text = kind == 0
               ? null
               : preview.kind().id()
                  + ":"
                  + preview.camo()
                  + ":"
                  + preview.time()
                  + ":"
                  + preview.trick()
                  + ":"
                  + preview.orbit()
                  + ":"
                  + preview.tilt()
                  + ":"
                  + preview.zoom()
                  + ":"
                  + scissorWidth
                  + "x"
                  + scissorHeight;
            boolean shouldEnsureTexture = kind == 0 ? DRAWN[kind] != frame : !text.equals(KEYS[kind]);
            if (shouldEnsureTexture) {
               ensureTexture();
               render(preview, scissorX, atlasY, scissorWidth, scissorHeight);
               DRAWN[kind] = frame;
               KEYS[kind] = text;
            }

            canvas.image(
               colorView,
               RenderSystem.getSamplerCache().get(FilterMode.LINEAR),
               true,
               cardX,
               cardY,
               width,
               stageHeight,
               scissorX / 2048.0F,
               (2048 - atlasY) / 2048.0F,
               (scissorX + scissorWidth) / 2048.0F,
               (2048 - atlasY - scissorHeight) / 2048.0F,
               0.0F,
               color
            );
            return true;
         } catch (Throwable error) {
            failed = true;
            KothBase.LOGGER.error("KOTH could not draw its knives in the menu", error);
            return false;
         }
      } else {
         return false;
      }
   }

   public static void forget() {
      Arrays.fill(KEYS, null);
   }

   public static void close() {
      if (colorView != null) {
         colorView.close();
         depthView.close();
         color.close();
         depth.close();
         depthView = null;
         colorView = null;
         depth = null;
         color = null;
      }

      if (projection != null) {
         projection.close();
         projection = null;
      }

      forget();
   }

   private static void ensureTexture() {
      if (color == null) {
         GpuDevice device = RenderSystem.getDevice();
         int usage = 13;
         color = device.createTexture(() -> "KOTH knives stage", usage, TextureFormat.RGBA8, 2048, 2048, 1, 1);
         depth = device.createTexture(() -> "KOTH knives stage depth", 9, TextureFormat.DEPTH32, 2048, 2048, 1, 1);
         colorView = device.createTextureView(color);
         depthView = device.createTextureView(depth);
         device.createCommandEncoder().clearColorAndDepthTextures(color, 0, depth, 1.0);
         projection = new ProjectionMatrix2("KOTH knives stage", -2000.0F, 2000.0F, true);
      }
   }

   private static void render(KnifePreviewAtlas.PreviewCell preview, int scissorX, int atlasY, int scissorWidth, int scissorHeight) {
      MinecraftClient client = MinecraftClient.getInstance();
      CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
      commandEncoder.clearColorAndDepthTextures(color, 0, depth, 1.0, scissorX, 2048 - atlasY - scissorHeight, scissorWidth, scissorHeight);
      GpuTextureView outputColorTextureOverride = RenderSystem.outputColorTextureOverride;
      GpuTextureView outputDepthTextureOverride = RenderSystem.outputDepthTextureOverride;
      RenderSystem.outputColorTextureOverride = colorView;
      RenderSystem.outputDepthTextureOverride = depthView;
      RenderSystem.backupProjectionMatrix();
      RenderSystem.setProjectionMatrix(projection.set(2048.0F, 2048.0F), ProjectionType.ORTHOGRAPHIC);
      Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
      modelViewStack.pushMatrix();
      modelViewStack.identity();

      try {
         client.gameRenderer.getDiffuseLighting().setShaderLights(Type.ITEMS_FLAT);
         MatrixStack matrices = new MatrixStack();
         float x = scissorHeight * preview.zoom();
         matrices.translate(scissorX + scissorWidth / 2.0F, atlasY + scissorHeight / 2.0F, 0.0F);
         matrices.scale(x, -x, x);
         matrices.multiply(RotationAxis.POSITIVE_X.rotation(preview.tilt()));
         matrices.multiply(RotationAxis.POSITIVE_Y.rotation(preview.orbit()));
         matrices.translate(-0.5F, -0.5F, -0.5F);
         RenderSystem.enableScissorForRenderTypeDraws(scissorX, 2048 - atlasY - scissorHeight, scissorWidth, scissorHeight);
         preview.kind()
            .drawItem(
               new KnifeItemContext(
                  ItemDisplayContext.NONE,
                  matrices,
                  client.gameRenderer.getEntityRenderCommandQueue(),
                  15728880,
                  OverlayTexture.DEFAULT_UV,
                  false,
                  preview.camo(),
                  null,
                  Math.max(0.0F, preview.time()),
                  preview.trick()
               )
            );
         client.gameRenderer.getEntityRenderDispatcher().render();
         client.getBufferBuilders().getEntityVertexConsumers().draw();
      } finally {
         RenderSystem.disableScissorForRenderTypeDraws();
         modelViewStack.popMatrix();
         RenderSystem.restoreProjectionMatrix();
         RenderSystem.outputColorTextureOverride = outputColorTextureOverride;
         RenderSystem.outputDepthTextureOverride = outputDepthTextureOverride;
      }
   }

   public record PreviewCell(KnifeKind kind, String camo, float time, @Nullable String trick, float orbit, float tilt, float zoom) {
   }
}
