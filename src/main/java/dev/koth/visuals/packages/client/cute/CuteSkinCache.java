package dev.koth.visuals.packages.client.cute;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

public final class CuteSkinCache {
   private static final Map<CuteSkinCache.FacePlan, CuteSkinCache.SkinTexture> CACHE = new LinkedHashMap<>(32, 0.75F, true);
   private static final Map<CuteSkinCache.FacePlan, Long> RETRY = new LinkedHashMap<>();
   private static final Set<CuteSkinCache.FacePlan> PENDING = new HashSet<>();
   private static final ConcurrentLinkedQueue<CuteSkinCache.CacheEntry> READY = new ConcurrentLinkedQueue<>();
   private static final ThreadPoolExecutor WORKER = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(12), runnable -> {
      Thread thread = new Thread(runnable, "KOTH cute skins");
      thread.setDaemon(true);
      return thread;
   });
   private static volatile int generation;
   private static int cachedPixels;
   private static CuteFacePainter.ExpressionStyle lastLook;
   private static int lastTargets;
   private static Object lastLevel;

   private CuteSkinCache() {
   }

   public static boolean applies(LivingEntityRenderState livingEntityRenderState) {
      dev.koth.visuals.module.impl.render.CuteWorld cuteWorld = ModuleManager.CUTE_WORLD;
      return cuteWorld.enabled() && (livingEntityRenderState instanceof PlayerEntityRenderState ? cuteWorld.players.get() : cuteWorld.mobs.get());
   }

   public static Identifier texture(Identifier id, LivingEntityRenderState livingEntityRenderState, EntityModel<?> entityModel) {
      if (!applies(livingEntityRenderState)) {
         return id;
      } else {
         boolean keepColor = livingEntityRenderState instanceof PlayerEntityRenderState;
         CuteSkinCache.FacePlan facePlan = new CuteSkinCache.FacePlan(id, keepColor ? HeadLayout.PLAYER : HeadLayout.of(entityModel), keepColor);
         MinecraftClient client = MinecraftClient.getInstance();
         AbstractTexture texture = client.getTextureManager().getTexture(id);
         Object item = texture instanceof NativeImageBackedTexture nativeImageBackedTexture ? nativeImageBackedTexture.getImage() : texture;
         CuteSkinCache.SkinTexture skinTexture = CACHE.get(facePlan);
         if (skinTexture != null) {
            if (skinTexture.sourceIdentity == item) {
               return skinTexture.texture;
            }

            CACHE.remove(facePlan);
            release(skinTexture);
         }

         if (!PENDING.contains(facePlan) && PENDING.size() < 12 && System.nanoTime() >= RETRY.getOrDefault(facePlan, 0L)) {
            CuteFacePainter.Bitmap bitmap = null;
            if (texture instanceof NativeImageBackedTexture textureNativeImageBackedTexture) {
               NativeImage nativeImage = textureNativeImageBackedTexture.getImage();
               if (nativeImage == null || !supported(nativeImage.getWidth(), nativeImage.getHeight())) {
                  return id;
               }

               bitmap = new CuteFacePainter.Bitmap(nativeImage.getWidth(), nativeImage.getHeight(), nativeImage.copyPixelsArgb());
            }

            CuteFacePainter.Bitmap textureBitmap = bitmap;
            CuteFacePainter.ExpressionStyle expressionStyle = look();
            int textureGeneration = generation;
            ResourceManager resourceManager = client.getResourceManager();
            PENDING.add(facePlan);

            try {
               WORKER.execute(
                  () -> {
                     if (textureGeneration == generation) {
                        try {
                           CuteFacePainter.Bitmap executeBitmap = textureBitmap;
                           if (textureBitmap == null) {
                              try (InputStream inputStream = resourceManager.getResourceOrThrow(id).getInputStream()) {
                                 NativeImage nativeImage = NativeImage.read(inputStream);

                                 try {
                                    if (!supported(nativeImage.getWidth(), nativeImage.getHeight())) {
                                       throw new IllegalArgumentException("Unsupported texture dimensions");
                                    }

                                    executeBitmap = new CuteFacePainter.Bitmap(nativeImage.getWidth(), nativeImage.getHeight(), nativeImage.copyPixelsArgb());
                                 } catch (Throwable error) {
                                    if (nativeImage != null) {
                                       try {
                                          nativeImage.close();
                                       } catch (Throwable executeError) {
                                          error.addSuppressed(executeError);
                                       }
                                    }

                                    throw error;
                                 }

                                 if (nativeImage != null) {
                                    nativeImage.close();
                                 }
                              }
                           }

                           List<CuteFacePainter.FaceRegion> faces = facePlan.faces;
                           if (keepColor && executeBitmap.height() * 2 == executeBitmap.width()) {
                              faces = faces.stream()
                                 .map(faceRegion -> new CuteFacePainter.FaceRegion(faceRegion.u0(), faceRegion.v0() * 2.0, faceRegion.u1(), faceRegion.v1() * 2.0, faceRegion.kind()))
                                 .toList();
                           }

                           CuteFacePainter.Bitmap transform = CuteFacePainter.transform(executeBitmap, faces, expressionStyle, keepColor);
                           if (textureGeneration == generation) {
                              READY.add(new CuteSkinCache.CacheEntry(facePlan, item, textureGeneration, transform, null));
                           }
                        } catch (Exception exception) {
                           if (textureGeneration == generation) {
                              READY.add(new CuteSkinCache.CacheEntry(facePlan, item, textureGeneration, null, exception));
                           }
                        }
                     }
                  }
               );
            } catch (RejectedExecutionException rejectedExecutionException) {
               PENDING.remove(facePlan);
            }

            return id;
         } else {
            return id;
         }
      }
   }

   private static boolean supported(int width, int height) {
      return width > 0 && height > 0 && width <= 1024 && height <= 1024;
   }

   private static CuteFacePainter.ExpressionStyle look() {
      dev.koth.visuals.module.impl.render.CuteWorld cuteWorld = ModuleManager.CUTE_WORLD;
      return new CuteFacePainter.ExpressionStyle(cuteWorld.expression.get(), cuteWorld.blush.get(), cuteWorld.adapt.get(), cuteWorld.softness.get());
   }

   public static void tick(MinecraftClient client) {
      dev.koth.visuals.module.impl.render.CuteWorld cuteWorld = ModuleManager.CUTE_WORLD;
      CuteFacePainter.ExpressionStyle expressionStyle = look();
      int tickLastTargets = cuteWorld.enabled() ? 1 + (cuteWorld.players.get() ? 2 : 0) + (cuteWorld.mobs.get() ? 4 : 0) : 0;
      if (!expressionStyle.equals(lastLook) || tickLastTargets != lastTargets || client.world != lastLevel) {
         clear();
         lastLook = expressionStyle;
         lastTargets = tickLastTargets;
         lastLevel = client.world;
      }

      for (int i = 0; i < 2; i++) {
         CuteSkinCache.CacheEntry cacheEntry = READY.poll();
         if (cacheEntry == null) {
            break;
         }

         if (cacheEntry.generation == generation) {
            PENDING.remove(cacheEntry.key);
            if (cacheEntry.failure != null) {
               if (RETRY.size() >= 128) {
                  RETRY.remove(RETRY.keySet().iterator().next());
               }

               RETRY.put(cacheEntry.key, System.nanoTime() + 30000000000L);
               KothBase.LOGGER.debug("Cute World kept original texture {}: {}", cacheEntry.key.source, cacheEntry.failure.toString());
            } else {
               CuteFacePainter.Bitmap picture = cacheEntry.picture;
               int width = picture.width() * picture.height();

               while (!CACHE.isEmpty() && (CACHE.size() >= 96 || cachedPixels + width > 4194304)) {
                  Iterator iterator = CACHE.entrySet().iterator();
                  CuteSkinCache.SkinTexture skinTexture = (CuteSkinCache.SkinTexture)((Entry)iterator.next()).getValue();
                  iterator.remove();
                  release(skinTexture);
               }

               NativeImage nativeImage = new NativeImage(picture.width(), picture.height(), false);

               for (int k = 0; k < picture.height(); k++) {
                  for (int j = 0; j < picture.width(); j++) {
                     nativeImage.setColorArgb(j, k, picture.pixels()[k * picture.width() + j]);
                  }
               }

               Identifier id = KothBase.id("cute_world/" + UUID.nameUUIDFromBytes(cacheEntry.key.toString().getBytes(StandardCharsets.UTF_8)));
               client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(id::toString, nativeImage));
               CACHE.put(cacheEntry.key, new CuteSkinCache.SkinTexture(id, cacheEntry.sourceIdentity, width));
               cachedPixels += width;
               RETRY.remove(cacheEntry.key);
            }
         }
      }
   }

   public static void clear() {
      generation++;
      WORKER.getQueue().clear();
      PENDING.clear();
      READY.clear();
      RETRY.clear();
      CACHE.values().forEach(CuteSkinCache::release);
      CACHE.clear();
      cachedPixels = 0;
   }

   private static void release(CuteSkinCache.SkinTexture skinTexture) {
      MinecraftClient.getInstance().getTextureManager().destroyTexture(skinTexture.texture);
      cachedPixels = cachedPixels - skinTexture.pixels;
   }

   public static void close() {
      clear();
      WORKER.shutdownNow();
   }

   private record CacheEntry(CuteSkinCache.FacePlan key, Object sourceIdentity, int generation, CuteFacePainter.Bitmap picture, Exception failure) {
   }

   private record FacePlan(Identifier source, List<CuteFacePainter.FaceRegion> faces, boolean player) {
   }

   private record SkinTexture(Identifier texture, Object sourceIdentity, int pixels) {
   }
}
