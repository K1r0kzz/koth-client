package dev.koth.visuals.render;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.texture.NativeImage;
import dev.koth.visuals.annotations.Nullable;

public final class Texture implements AutoCloseable {
   private final String name;
   private final int width;
   private final int height;
   @Nullable
   private GpuTexture texture;
   @Nullable
   private GpuTextureView view;
   @Nullable
   private NativeImage pending;

   private Texture(String name, NativeImage nativeImage) {
      this.name = name;
      this.width = nativeImage.getWidth();
      this.height = nativeImage.getHeight();
      this.pending = nativeImage;
   }

   public static Texture of(String name, NativeImage image) {
      return new Texture(name, image);
   }

   public static Texture load(String name) {
      try {
         Texture texture;
         try (InputStream resourceAccessOpen = ClientBridge.resourceAccessOpen("assets/kothgfx/" + name)) {
            texture = new Texture(name, NativeImage.read(resourceAccessOpen));
         }

         return texture;
      } catch (IOException exception) {
         throw new IllegalStateException("KOTH: failed to load texture " + name, exception);
      }
   }

   public int width() {
      return this.width;
   }

   public int height() {
      return this.height;
   }

   public float aspect() {
      return (float)this.width / this.height;
   }

   public GpuTextureView view() {
      if (this.view == null) {
         this.upload();
      }

      return this.view;
   }

   public GpuSampler sampler() {
      return RenderSystem.getSamplerCache().get(FilterMode.LINEAR, true);
   }

   private void upload() {
      NativeImage pending = this.pending;
      if (pending == null) {
         throw new IllegalStateException("KOTH texture " + this.name + " was closed");
      } else {
         this.pending = null;
         premultiply(pending);
         ArrayList<NativeImage> pendings = new ArrayList<>();
         pendings.add(pending);
         NativeImage nativeImage = pending;

         while (nativeImage.getWidth() > 1 && nativeImage.getHeight() > 1 && pendings.size() < 8) {
            nativeImage = downsample(nativeImage);
            pendings.add(nativeImage);
         }

         GpuDevice device = RenderSystem.getDevice();
         this.texture = device.createTexture(() -> "KOTH " + this.name, 5, TextureFormat.RGBA8, this.width, this.height, 1, pendings.size());
         CommandEncoder commandEncoder = device.createCommandEncoder();

         for (int i = 0; i < pendings.size(); i++) {
            NativeImage source = pendings.get(i);
            int width = this.texture.getWidth(i);
            int height = this.texture.getHeight(i);
            commandEncoder.writeToTexture(this.texture, source, i, 0, 0, 0, Math.min(width, source.getWidth()), Math.min(height, source.getHeight()), 0, 0);
            source.close();
         }

         this.view = device.createTextureView(this.texture);
      }
   }

   private static void premultiply(NativeImage nativeImage) {
      for (int i = 0; i < nativeImage.getHeight(); i++) {
         for (int j = 0; j < nativeImage.getWidth(); j++) {
            int colorArgb = nativeImage.getColorArgb(j, i);
            int alpha = colorArgb >>> 24;
            if (alpha != 255) {
               int red = (colorArgb >> 16 & 0xFF) * alpha / 255;
               int premultiplyColorArgb = (colorArgb >> 8 & 0xFF) * alpha / 255;
               int otherColorArgb = (colorArgb & 0xFF) * alpha / 255;
               nativeImage.setColorArgb(j, i, alpha << 24 | red << 16 | premultiplyColorArgb << 8 | otherColorArgb);
            }
         }
      }
   }

   private static NativeImage downsample(NativeImage nativeImage) {
      int width = Math.max(1, nativeImage.getWidth() >> 1);
      int height = Math.max(1, nativeImage.getHeight() >> 1);
      NativeImage downsampleNativeImage = new NativeImage(width, height, false);
      int downsampleWidth = nativeImage.getWidth();
      int downsampleHeight = nativeImage.getHeight();

      for (int i = 0; i < height; i++) {
         for (int j = 0; j < width; j++) {
            int x = Math.min(j * 2, downsampleWidth - 1);
            int otherWidth = Math.min(j * 2 + 1, downsampleWidth - 1);
            int y = Math.min(i * 2, downsampleHeight - 1);
            int otherHeight = Math.min(i * 2 + 1, downsampleHeight - 1);
            int colorArgb = nativeImage.getColorArgb(x, y);
            int downsampleColorArgb = nativeImage.getColorArgb(otherWidth, y);
            int otherColorArgb = nativeImage.getColorArgb(x, otherHeight);
            int nextColorArgb = nativeImage.getColorArgb(otherWidth, otherHeight);
            int alpha = (colorArgb >>> 24) + (downsampleColorArgb >>> 24) + (otherColorArgb >>> 24) + (nextColorArgb >>> 24) + 2 >> 2;
            int red = (colorArgb >> 16 & 0xFF) + (downsampleColorArgb >> 16 & 0xFF) + (otherColorArgb >> 16 & 0xFF) + (nextColorArgb >> 16 & 0xFF) + 2 >> 2;
            int localColorArgb = (colorArgb >> 8 & 0xFF) + (downsampleColorArgb >> 8 & 0xFF) + (otherColorArgb >> 8 & 0xFF) + (nextColorArgb >> 8 & 0xFF) + 2 >> 2;
            int secondColorArgb = (colorArgb & 0xFF) + (downsampleColorArgb & 0xFF) + (otherColorArgb & 0xFF) + (nextColorArgb & 0xFF) + 2 >> 2;
            downsampleNativeImage.setColorArgb(j, i, alpha << 24 | red << 16 | localColorArgb << 8 | secondColorArgb);
         }
      }

      return downsampleNativeImage;
   }

   @Override
   public void close() {
      if (this.pending != null) {
         this.pending.close();
         this.pending = null;
      }

      if (this.view != null) {
         this.view.close();
         this.view = null;
      }

      if (this.texture != null) {
         this.texture.close();
         this.texture = null;
      }
   }
}
