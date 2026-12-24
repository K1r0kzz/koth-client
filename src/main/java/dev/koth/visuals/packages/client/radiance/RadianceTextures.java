package dev.koth.visuals.packages.client.radiance;

import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;

final class RadianceTextures {
   private GpuTexture mask;
   private GpuTexture coarseA;
   private GpuTexture coarseB;
   private GpuTexture field;
   GpuTextureView maskView;
   GpuTextureView coarseAView;
   GpuTextureView coarseBView;
   GpuTextureView fieldView;
   private int width;
   private int height;

   void ensure(int width, int height) {
      if (this.mask == null || this.width != width || this.height != height) {
         this.close();
         GpuDevice device = RenderSystem.getDevice();
         int usage = 13;
         int ensureWidth = (width + 1) / 2;
         int ensureHeight = (height + 1) / 2;
         this.mask = device.createTexture(() -> "KOTH radiance mask", usage, TextureFormat.RED8, width, height, 1, 1);
         this.coarseA = device.createTexture(() -> "KOTH radiance coarse field A", usage, TextureFormat.RGBA8, ensureWidth, ensureHeight, 1, 1);
         this.coarseB = device.createTexture(() -> "KOTH radiance coarse field B", usage, TextureFormat.RGBA8, ensureWidth, ensureHeight, 1, 1);
         this.field = device.createTexture(() -> "KOTH radiance field", usage, TextureFormat.RGBA8, width, height, 1, 1);
         this.maskView = device.createTextureView(this.mask);
         this.coarseAView = device.createTextureView(this.coarseA);
         this.coarseBView = device.createTextureView(this.coarseB);
         this.fieldView = device.createTextureView(this.field);
         this.width = width;
         this.height = height;
      }
   }

   boolean fits(int textureWidth, int textureHeight) {
      return this.mask != null && this.width == textureWidth && this.height == textureHeight;
   }

   void close() {
      if (this.mask != null) {
         this.maskView.close();
         this.coarseAView.close();
         this.coarseBView.close();
         this.fieldView.close();
         this.mask.close();
         this.coarseA.close();
         this.coarseB.close();
         this.field.close();
         this.mask = null;
      }
   }
}
