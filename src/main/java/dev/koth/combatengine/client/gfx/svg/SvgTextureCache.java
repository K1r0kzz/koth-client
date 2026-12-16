package dev.koth.combatengine.client.gfx.svg;

import com.github.weisj.jsvg.SVGDocument;
import com.github.weisj.jsvg.parser.LoaderContext;
import com.github.weisj.jsvg.parser.SVGLoader;
import dev.koth.combatengine.client.gfx.ImageDecoder;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.gfx.util.ClientResources;
import dev.koth.combatengine.client.render.svg.SvgColorMode;
import dev.koth.combatengine.client.render.svg.SvgRasterizer;
import dev.koth.combatengine.client.render.svg.SvgTextureKey;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;

public final class SvgTextureCache implements AutoCloseable {
   private final RenderDevice device;
   private final Logger logger;
   private final SvgTextureCache.Rasterizer rasterizer = new SvgTextureCache.Rasterizer();
   private final Map<SvgTextureKey, TextureView> textures = new HashMap<>();
   private final Map<SvgTextureKey, CompletableFuture<ByteBuffer>> pending = new HashMap<>();
   private final ExecutorService rasterThread = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("KOTH-Svg-Raster").daemon(true).factory());

   public SvgTextureCache(RenderDevice device, Logger logger) {
      this.device = device;
      this.logger = logger;
   }

   public TextureView getOrSchedule(String resourcePath, int width, int height, SvgColorMode mode) {
      SvgTextureKey key = new SvgTextureKey(resourcePath, Math.max(1, width), Math.max(1, height), mode);
      TextureView texture = this.textures.get(key);
      if (texture != null) {
         return texture;
      } else {
         CompletableFuture<ByteBuffer> task = this.pending.computeIfAbsent(key, this::rasterizeAsync);
         if (task.isDone() && !task.isCompletedExceptionally()) {
            ByteBuffer pixels = task.join();
            this.pending.remove(key);

            TextureView var9;
            try {
               texture = ImageDecoder.uploadRgba(this.device, pixels, key.width(), key.height());
               this.textures.put(key, texture);
               var9 = texture;
            } finally {
               MemoryUtil.memFree(pixels);
            }

            return var9;
         } else {
            return null;
         }
      }
   }

   private CompletableFuture<ByteBuffer> rasterizeAsync(SvgTextureKey key) {
      return CompletableFuture.<ByteBuffer>supplyAsync(() -> this.rasterizer.rasterize(key), this.rasterThread).whenComplete((pixels, failure) -> {
         if (failure != null) {
            this.logger.error("Failed to rasterize svg {}", key.resourcePath(), failure);
         }
      });
   }

   public void invalidateSized() {
      for (TextureView texture : this.textures.values()) {
         this.device.release(texture.texture);
      }

      this.textures.clear();
      this.pending.values().forEach(task -> task.thenAccept(pixels -> MemoryUtil.memFree(pixels)));
      this.pending.clear();
   }

   public int cachedTextureCount() {
      return this.textures.size();
   }

   @Override
   public void close() {
      this.rasterThread.shutdownNow();
      this.invalidateSized();
      this.rasterizer.clear();
   }

   private static final class Rasterizer {
      private final Map<String, SVGDocument> documents = new ConcurrentHashMap<>();

      ByteBuffer rasterize(SvgTextureKey key) {
         ByteBuffer pixels = MemoryUtil.memAlloc(key.width() * key.height() * 4);

         try {
            SVGDocument document = this.documents.computeIfAbsent(key.resourcePath(), this::load);
            SvgRasterizer.downsample(SvgRasterizer.renderSupersampled(document, key.width(), key.height()), key.width(), key.height(), key.colorMode(), pixels);
            return pixels.flip();
         } catch (Error | RuntimeException var4) {
            MemoryUtil.memFree(pixels);
            throw var4;
         }
      }

      SVGDocument load(String resourcePath) {
         byte[] contents = ClientResources.readBytes(resourcePath);
         if (contents == null) {
            throw new IllegalArgumentException("SVG not found: " + resourcePath);
         } else {
            SVGDocument document = new SVGLoader()
               .load(new ByteArrayInputStream(contents), URI.create("resource:/" + resourcePath.replace(' ', '_')), LoaderContext.createDefault());
            if (document == null) {
               throw new IllegalStateException("Failed to parse SVG: " + resourcePath);
            } else {
               return document;
            }
         }
      }

      void clear() {
         this.documents.clear();
      }
   }
}
