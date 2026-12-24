package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.KothBase;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import dev.koth.visuals.annotations.Nullable;

final class SkinModelCache {
   private static final int KEEP = 96;
   private static final Map<SkinModelCache.SkinKey, SkinModelCache.SkinEntry> CACHE = new LinkedHashMap<SkinModelCache.SkinKey, SkinModelCache.SkinEntry>(32, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<SkinModelCache.SkinKey, SkinModelCache.SkinEntry> entry) {
         return this.size() > 96;
      }
   };
   private static final AtomicInteger BUILT = new AtomicInteger();
   private static final AtomicInteger FAILED = new AtomicInteger();

   private SkinModelCache() {
   }

   @Nullable
   static VoxelModel.ModelLayers get(Identifier texturePath, boolean kothv$slim) {
      SkinModelCache.SkinKey skinKey = new SkinModelCache.SkinKey(texturePath, kothv$slim);
      SkinModelCache.SkinEntry skinEntry = CACHE.get(skinKey);
      if (skinEntry == null) {
         skinEntry = new SkinModelCache.SkinEntry();
         CACHE.put(skinKey, skinEntry);
         start(texturePath, kothv$slim, skinEntry);
      }

      return skinEntry.skin;
   }

   @Nullable
   static VoxelModel.ModelLayers model(Identifier id) {
      SkinModelCache.SkinKey skinKey = new SkinModelCache.SkinKey(id, false);
      SkinModelCache.SkinEntry skinEntry = CACHE.get(skinKey);
      if (skinEntry == null) {
         skinEntry = new SkinModelCache.SkinEntry();
         CACHE.put(skinKey, skinEntry);
         SkinModelCache.SkinEntry modelSkinEntry = skinEntry;
         CompletableFuture.<VoxelModel.ModelLayers>supplyAsync(() -> readSculpture(id, false), Util.getMainWorkerExecutor())
            .whenComplete((modelLayers, error) -> done(modelSkinEntry, id, modelLayers, error));
      }

      return skinEntry.skin;
   }

   static void clear() {
      CACHE.clear();
   }

   static String stats() {
      int count = 0;
      int totalQuads = 0;

      for (SkinModelCache.SkinEntry skinEntry : CACHE.values()) {
         VoxelModel.ModelLayers modelLayers = skinEntry.skin;
         if (modelLayers != null) {
            count++;
            totalQuads += modelLayers.quads();
         }
      }

      return CACHE.size() + " skins (" + count + " ready, " + totalQuads + " quads), " + BUILT.get() + " built, " + FAILED.get() + " unreadable";
   }

   private static void start(Identifier texturePath, boolean kothv$slim, SkinModelCache.SkinEntry skinEntry) {
      Identifier id = SkinPreset.voxelModel(texturePath);
      if (id != null) {
         CompletableFuture.<VoxelModel.ModelLayers>supplyAsync(() -> readSculpture(id, kothv$slim), Util.getMainWorkerExecutor())
            .whenComplete((modelLayers, error) -> done(skinEntry, texturePath, modelLayers, error));
      } else {
         AbstractTexture texture;
         try {
            texture = MinecraftClient.getInstance().getTextureManager().getTexture(texturePath);
         } catch (RuntimeException exception) {
            skinEntry.failed = true;
            return;
         }

         if (texture instanceof NativeImageBackedTexture nativeImageBackedTexture) {
            NativeImage image = nativeImageBackedTexture.getImage();
            if (image == null || image.getWidth() != 64 || image.getHeight() != 64) {
               fail(skinEntry, texturePath, "not a 64x64 skin");
               return;
            }

            int[] copyPixelsArgb = image.copyPixelsArgb();
            CompletableFuture.<VoxelModel.ModelLayers>supplyAsync(() -> VoxelModel.build(copyPixelsArgb, kothv$slim), Util.getMainWorkerExecutor())
               .whenComplete((modelLayers, error) -> done(skinEntry, texturePath, modelLayers, error));
         } else {
            CompletableFuture.<VoxelModel.ModelLayers>supplyAsync(() -> VoxelModel.build(read(texturePath), kothv$slim), Util.getMainWorkerExecutor())
               .whenComplete((modelLayers, error) -> done(skinEntry, texturePath, modelLayers, error));
         }
      }
   }

   private static int[] read(Identifier texturePath) {
      Resource resource = MinecraftClient.getInstance()
         .getResourceManager()
         .getResource(texturePath)
         .orElseThrow(() -> new IllegalStateException("no such texture"));

      try {
         int[] copyPixelsArgb;
         try (InputStream inputStream = resource.getInputStream()) {
            NativeImage nativeImage = NativeImage.read(inputStream);

            try {
               if (nativeImage.getWidth() != 64 || nativeImage.getHeight() != 64) {
                  throw new IllegalStateException("not a 64x64 skin");
               }

               copyPixelsArgb = nativeImage.copyPixelsArgb();
            } catch (Throwable error) {
               if (nativeImage != null) {
                  try {
                     nativeImage.close();
                  } catch (Throwable readError) {
                     error.addSuppressed(readError);
                  }
               }

               throw error;
            }

            if (nativeImage != null) {
               nativeImage.close();
            }
         }

         return copyPixelsArgb;
      } catch (IOException exception) {
         throw new UncheckedIOException(exception);
      }
   }

   private static VoxelModel.ModelLayers readSculpture(Identifier id, boolean kothv$slim) {
      Resource resource = MinecraftClient.getInstance()
         .getResourceManager()
         .getResource(id)
         .orElseThrow(() -> new IllegalStateException("Missing voxel model " + id));

      try {
         VoxelModel.ModelLayers model;
         try (InputStream inputStream = resource.getInputStream()) {
            model = VoxelModel.readModel(inputStream, kothv$slim);
         }

         return model;
      } catch (IOException exception) {
         throw new UncheckedIOException(exception);
      }
   }

   private static void done(SkinModelCache.SkinEntry skinEntry, Identifier texturePath, @Nullable VoxelModel.ModelLayers modelLayers, @Nullable Throwable error) {
      if (modelLayers != null) {
         skinEntry.skin = modelLayers;
         BUILT.incrementAndGet();
      } else {
         fail(skinEntry, texturePath, error == null ? "unknown" : String.valueOf(error.getCause() != null ? error.getCause().getMessage() : error.getMessage()));
      }
   }

   private static void fail(SkinModelCache.SkinEntry skinEntry, Identifier texturePath, String text) {
      skinEntry.failed = true;
      FAILED.incrementAndGet();
      if (KothBase.DEV) {
         KothBase.LOGGER.info("3D Skins: {} stays flat ({})", texturePath, text);
      }
   }

   private static final class SkinEntry {
      @Nullable
      volatile VoxelModel.ModelLayers skin;
      volatile boolean failed;
   }

   private record SkinKey(Identifier texture, boolean slim) {
   }
}
