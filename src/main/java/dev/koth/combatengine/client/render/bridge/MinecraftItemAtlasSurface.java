package dev.koth.combatengine.client.render.bridge;

import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.ProjectionMatrix2;
import net.minecraft.client.render.DiffuseLighting.Type;
import net.minecraft.client.render.item.KeyedItemRenderState;
import net.minecraft.client.util.math.MatrixStack;

public final class MinecraftItemAtlasSurface {
   public static final int SIZE = 2048;
   private final MatrixStack matrices;
   private final ProjectionMatrix2 projection;
   private GpuTexture color;
   private GpuTextureView colorView;
   private GpuTexture depth;
   private GpuTextureView depthView;

   public MinecraftItemAtlasSurface() {
      this(new MatrixStack(), new ProjectionMatrix2("kothcombat items", -1000.0F, 1000.0F, true));
   }

   MinecraftItemAtlasSurface(MatrixStack matrices, ProjectionMatrix2 projection) {
      this.matrices = matrices;
      this.projection = projection;
   }

   public void allocate() {
      this.allocate(RenderSystem.getDevice());
   }

   void allocate(GpuDevice device) {
      this.color = device.createTexture("kothcombat items atlas", 12, TextureFormat.RGBA8, 2048, 2048, 1, 1);
      this.colorView = device.createTextureView(this.color);
      this.depth = device.createTexture("kothcombat items atlas depth", 8, TextureFormat.DEPTH32, 2048, 2048, 1, 1);
      this.depthView = device.createTextureView(this.depth);
      device.createCommandEncoder().clearColorAndDepthTextures(this.color, 0, this.depth, 1.0);
   }

   public GpuTextureView colorView() {
      return this.colorView;
   }

   public boolean hasColorTexture() {
      return this.color != null;
   }

   public void renderTile(KeyedItemRenderState state, int x, int y, int tileSize, boolean clearExisting) {
      int bottom = y + tileSize;
      if (clearExisting) {
         RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(this.color, 0, this.depth, 1.0, x, 2048 - bottom, tileSize, tileSize);
      }

      this.matrices.push();
      this.matrices.translate(x + tileSize / 2.0F, y + tileSize / 2.0F, 0.0F);
      this.matrices.scale(tileSize, -tileSize, tileSize);
      RenderSystem.outputColorTextureOverride = this.colorView;
      RenderSystem.outputDepthTextureOverride = this.depthView;
      RenderSystem.setProjectionMatrix(this.projection.set(2048.0F, 2048.0F), ProjectionType.ORTHOGRAPHIC);
      RenderSystem.enableScissorForRenderTypeDraws(x, 2048 - bottom, tileSize, tileSize);
      MinecraftClient client = MinecraftClient.getInstance();
      client.gameRenderer.getDiffuseLighting().setShaderLights(state.isSideLit() ? Type.ITEMS_3D : Type.ITEMS_FLAT);
      state.render(this.matrices, client.gameRenderer.getEntityRenderCommandQueue(), 15728880, OverlayTexture.DEFAULT_UV, 0);
      client.gameRenderer.getEntityRenderDispatcher().render();
      client.getBufferBuilders().getEntityVertexConsumers().draw();
      RenderSystem.disableScissorForRenderTypeDraws();
      RenderSystem.outputColorTextureOverride = null;
      RenderSystem.outputDepthTextureOverride = null;
      this.matrices.pop();
   }

   public void releaseTextures() {
      if (this.color != null) {
         this.colorView.close();
         this.color.close();
         this.depthView.close();
         this.depth.close();
         this.color = null;
         this.colorView = null;
         this.depth = null;
         this.depthView = null;
      }
   }
}
