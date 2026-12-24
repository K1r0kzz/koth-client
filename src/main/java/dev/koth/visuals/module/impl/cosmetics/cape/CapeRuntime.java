package dev.koth.visuals.module.impl.cosmetics.cape;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemStack;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import net.minecraft.util.AssetInfo.TextureAsset;
import net.minecraft.util.AssetInfo.TextureAssetInfo;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

import dev.koth.visuals.module.impl.cosmetics.CapeModule;
public final class CapeRuntime {
   static final int SCALE = 16;
   private static final int WIDTH = 1024;
   private static final int HEIGHT = 512;
   private static final int LEVELS = 5;
   private static final int GLOW_LEVELS = 4;
   private static final long FRAME_NANOS = 16666666L;
   static final int SWATCH_W = 128;
   static final int SWATCH_H = 205;
   private static final float SHOWN_GRACE = 1.5F;
   private static final double WRAP = 4096.0;
   public static final Identifier CAPE = KothBase.id("cape/live");
   public static final Identifier GLOW = KothBase.id("cape/glow");
   private static final TextureAsset ASSET = new TextureAssetInfo(KothBase.id("cape"), CAPE);
   private static final TextureAsset ELYTRA = new TextureAssetInfo(Identifier.ofVanilla("entity/equipment/wings/elytra"));
   private static final Identifier ELYTRA_TEXTURE = ELYTRA.texturePath();
   private static final RenderPipeline PIPELINE = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/cape"))
      .withVertexShader(KothBase.id("core/cape"))
      .withFragmentShader(KothBase.id("core/cape"))
      .withUniform("KothCape", UniformType.UNIFORM_BUFFER)
      .withSampler("MarkSampler")
      .withSampler("ElytraSampler")
      .withoutBlend()
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   private static final int PASSES = 9;
   private static final int SLICES = 10;
   private static final int BLOCK = 48;
   @Nullable
   private static CapeRuntime.MipmapTexture cape;
   @Nullable
   private static CapeRuntime.MipmapTexture glow;
   @Nullable
   private static GpuTexture swatches;
   @Nullable
   private static GpuTexture mark;
   @Nullable
   private static GpuTexture elytraMask;
   @Nullable
   private static GpuTextureView swatchView;
   @Nullable
   private static GpuTextureView markView;
   @Nullable
   private static GpuTextureView elytraMaskView;
   @Nullable
   private static GpuSampler trilinear;
   @Nullable
   private static GpuBuffer uniforms;
   @Nullable
   private static ByteBuffer staging;
   private static int stride;
   private static boolean broken;
   @Nullable
   private static String lastError;
   private static double clock;
   private static long lastFrame;
   private static long lastShown;
   private static long lastElytra;
   private static long lastDrawn;
   private static long drawnFor = -1L;
   private static long swatchesFor = -1L;
   @Nullable
   private static CapeDesign drawnDesign;
   private static long frameIndex;
   @Nullable
   private static CapeDesign preview;
   private static long previewUntil;
   private static double frozen = -1.0;
   private static float orbit;
   private static boolean timing;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingMillis;
   private static int timingFrames;
   private static long draws;
   private static long drawsLogged;
   private static long loggedAt;

   private CapeRuntime() {
   }

   public static SkinTextures dress(SkinTextures skinTextures) {
      return ModuleManager.CAPE.enabled() ? wear(skinTextures) : skinTextures;
   }

   public static SkinTextures wear(SkinTextures skin) {
      if (!ready()) {
         return skin;
      } else {
         lastShown = System.nanoTime();
         TextureAsset elytra = null;
         if (!ModuleManager.CAPE.elytra.enabled()) {
            elytra = skin.elytra() != null ? skin.elytra() : (skin.cape() != null && skin.cape() != ASSET ? skin.cape() : ELYTRA);
         }

         return new SkinTextures(skin.body(), ASSET, elytra, skin.model(), skin.secure());
      }
   }

   public static boolean wears(@Nullable SkinTextures skinTextures) {
      return skinTextures != null && skinTextures.cape() == ASSET;
   }

   public static void chest(ItemStack equippedChestStack) {
      if (!equippedChestStack.isEmpty() && equippedChestStack.contains(DataComponentTypes.GLIDER) && ModuleManager.CAPE.elytra.enabled()) {
         lastElytra = System.nanoTime();
      }
   }

   public static void frame() {
      frameIndex++;
      long now = System.nanoTime();
      float deltaNow = lastFrame == 0L ? 0.0F : Math.min((float)(now - lastFrame) / 1.0E9F, 0.1F);
      lastFrame = now;
      CapeModule capeModule = ModuleManager.CAPE;
      boolean previewing = now < previewUntil;
      if (!broken && (capeModule.enabled() || previewing)) {
         clock = (clock + deltaNow * capeModule.speed.floatValue()) % 4096.0;
         boolean recentlyShown = (float)(now - lastShown) / 1.0E9F < 1.5F || previewing;
         if (recentlyShown && cape != null && now - lastDrawn >= 15666666L) {
            draw();
         }
      }
   }

   public static void preview(@Nullable CapeDesign hovered) {
      preview = hovered;
      previewUntil = System.nanoTime() + 250000000L;
      lastShown = System.nanoTime();
      if (ready() && (drawnFor != frameIndex || showing() != drawnDesign)) {
         drawnFor = -1L;
         draw();
      }
   }

   public static CapeDesign showing() {
      return preview != null && System.nanoTime() < previewUntil ? preview : ModuleManager.CAPE.selected();
   }

   @Nullable
   public static GpuTextureView swatches() {
      if (!ready()) {
         return null;
      } else {
         if (swatchesFor != frameIndex) {
            swatchesFor = frameIndex;

            try {
               drawSwatches();
            } catch (RuntimeException exception) {
               fail(exception);
               return null;
            }
         }

         return swatchView;
      }
   }

   public static GpuSampler swatchSampler() {
      return RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
   }

   public static GpuSampler sampler() {
      return trilinear != null ? trilinear : RenderSystem.getSamplerCache().get(FilterMode.LINEAR, true);
   }

   public static void release() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (cape != null || glow != null) {
         client.getTextureManager().destroyTexture(CAPE);
         client.getTextureManager().destroyTexture(GLOW);
         cape = null;
         glow = null;
      }

      if (swatchView != null) {
         swatchView.close();
         swatches.close();
         swatchView = null;
         swatches = null;
      }

      if (elytraMaskView != null) {
         elytraMaskView.close();
         elytraMask.close();
         elytraMaskView = null;
         elytraMask = null;
      }

      drawnFor = -1L;
   }

   private static boolean ready() {
      if (broken) {
         return false;
      } else if (cape != null) {
         return true;
      } else {
         try {
            GpuDevice device = RenderSystem.getDevice();
            if (!device.precompilePipeline(PIPELINE).isValid()) {
               broken = true;
               KothBase.LOGGER.error("KOTH cape: the cape shader did not compile; capes stay as they are");
               return false;
            } else {
               if (trilinear == null) {
                  int anisotropy = Math.max(1, Math.min(16, device.getMaxSupportedAnisotropy()));
                  trilinear = device.createSampler(
                     AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, anisotropy, OptionalDouble.empty()
                  );
               }

               if (mark == null) {
                  try (InputStream resourceAccessOpen = ClientBridge.resourceAccessOpen("assets/kothgfx/textures/cape/mark_sdf.png")) {
                     NativeImage nativeImage = NativeImage.read(resourceAccessOpen);

                     try {
                        mark = device.createTexture(() -> "KOTH cape mark", 5, TextureFormat.RGBA8, nativeImage.getWidth(), nativeImage.getHeight(), 1, 1);
                        device.createCommandEncoder().writeToTexture(mark, nativeImage);
                        markView = device.createTextureView(mark);
                     } catch (Throwable error) {
                        if (nativeImage != null) {
                           try {
                              nativeImage.close();
                           } catch (Throwable suppressed) {
                              error.addSuppressed(suppressed);
                           }
                        }

                        throw error;
                     }

                     if (nativeImage != null) {
                        nativeImage.close();
                     }
                  }
               }

               if (elytraMask == null) {
                  loadElytraMask(device);
               }

               if (uniforms == null) {
                  stride = Math.max(48, align(48, device.getUniformOffsetAlignment()));
                  uniforms = device.createBuffer(() -> "KOTH cape", 136, stride * 10);
                  staging = MemoryUtil.memAlloc(stride * 10);
               }

               MinecraftClient client = MinecraftClient.getInstance();
               cape = new CapeRuntime.MipmapTexture("KOTH cape", 1, 5, trilinear);
               glow = new CapeRuntime.MipmapTexture("KOTH cape glow", 2, 4, trilinear);
               client.getTextureManager().registerTexture(CAPE, cape);
               client.getTextureManager().registerTexture(GLOW, glow);
               draw();
               return true;
            }
         } catch (Exception exception) {
            fail(exception);
            broken = true;
            return false;
         }
      }
   }

   private static void loadElytraMask(GpuDevice device) {
      NativeImage image = null;

      try {
         Optional optional = MinecraftClient.getInstance().getResourceManager().getResource(ELYTRA_TEXTURE);
         if (optional.isPresent()) {
            try (InputStream inputStream = ((Resource)optional.get()).getInputStream()) {
               image = NativeImage.read(inputStream);
            }
         }
      } catch (Exception exception) {
         KothBase.LOGGER.warn("KOTH cape: could not read the elytra texture, the wings stay rectangular", exception);
      }

      if (image != null && image.getWidth() * 32 == image.getHeight() * 64) {
         if (image.getWidth() != 64) {
            NativeImage scaled = new NativeImage(64, 32, true);
            int factor = image.getWidth() / 64;

            for (int i = 0; i < 32; i++) {
               for (int j = 0; j < 64; j++) {
                  scaled.setColorArgb(j, i, image.getColorArgb(j * factor + factor / 2, i * factor + factor / 2));
               }
            }

            image.close();
            image = scaled;
         }
      } else {
         if (image != null) {
            image.close();
         }

         image = new NativeImage(64, 32, true);
         image.fillRect(22, 0, 24, 22, -1);
      }

      NativeImage mask = image;

      try {
         elytraMask = device.createTexture(() -> "KOTH cape elytra", 5, TextureFormat.RGBA8, 64, 32, 1, 1);
         device.createCommandEncoder().writeToTexture(elytraMask, mask);
         elytraMaskView = device.createTextureView(elytraMask);
      } catch (Throwable error) {
         if (image != null) {
            try {
               mask.close();
            } catch (Throwable suppressed) {
               error.addSuppressed(suppressed);
            }
         }

         throw error;
      }

      if (image != null) {
         image.close();
      }
   }

   private static void draw() {
      if (cape != null && glow != null && drawnFor != frameIndex) {
         drawnFor = frameIndex;
         lastDrawn = System.nanoTime();
         draws++;

         try {
            CapeModule capeModule = ModuleManager.CAPE;
            CapeDesign capeDesign = showing();
            drawnDesign = capeDesign;
            float angle = (float)(frozen >= 0.0 ? frozen : clock);
            boolean wearingElytra = capeModule.elytra.enabled() && (float)(System.nanoTime() - lastElytra) / 1.0E9F < 1.5F;
            float glowStrength = capeModule.glow.floatValue();
            Std140Builder intoBuffer = Std140Builder.intoBuffer(staging.clear());

            for (int i = 0; i < 9; i++) {
               boolean isGlow = i >= 5;
               CapeRuntime.MipmapTexture texture = isGlow ? glow : cape;
               int level = isGlow ? i - 5 : i;
               staging.position(i * stride);
               intoBuffer.putVec4(angle, capeDesign.ordinal(), isGlow ? 1.0F : 0.0F, texture.texel(level))
                  .putVec4(0.0F, 0.0F, wearingElytra ? 0.0F : 1.0F, 0.0F)
                  .putVec4(glowStrength, 0.0F, 0.0F, 0.0F);
            }

            staging.position(0).limit(9 * stride);
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            commandEncoder.writeToBuffer(uniforms.slice(0L, 9 * stride), staging);
            staging.limit(staging.capacity());
            GpuQuery gpuQuery = timing ? beginTiming(commandEncoder) : null;

            try {
               for (int j = 0; j < 9; j++) {
                  boolean glowLayer = j >= 5;
                  CapeRuntime.MipmapTexture mipmap = glowLayer ? glow : cape;
                  int mip = glowLayer ? j - 5 : j;
                  RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH cape", mipmap.levels[mip], OptionalInt.of(0));

                  try {
                     renderPass.setPipeline(PIPELINE);
                     renderPass.setUniform("KothCape", uniforms.slice(j * stride, 48L));
                     bind(renderPass);
                     renderPass.draw(0, 6);
                  } catch (Throwable error) {
                     if (renderPass != null) {
                        try {
                           renderPass.close();
                        } catch (Throwable suppressed) {
                           error.addSuppressed(suppressed);
                        }
                     }

                     throw error;
                  }

                  if (renderPass != null) {
                     renderPass.close();
                  }
               }
            } finally {
               if (gpuQuery != null) {
                  commandEncoder.timerQueryEnd(gpuQuery);
                  pendingQuery = gpuQuery;
               }
            }

            lastError = null;
         } catch (RuntimeException exception) {
            fail(exception);
         }
      }
   }

   private static void drawSwatches() {
      GpuDevice device = RenderSystem.getDevice();
      int designCount = CapeDesign.values().length;
      if (swatches == null) {
         swatches = device.createTexture(() -> "KOTH cape swatches", 12, TextureFormat.RGBA8, 128 * designCount, 205, 1, 1);
         swatchView = device.createTextureView(swatches);
      }

      float angle = (float)(frozen >= 0.0 ? frozen : clock);
      int swatchPass = 9;
      Std140Builder intoBuffer = Std140Builder.intoBuffer(staging.clear());
      staging.position(swatchPass * stride);
      intoBuffer.putVec4(angle, 0.0F, 0.0F, 0.078125F).putVec4(designCount, designCount, 1.0F, 0.0F).putVec4(ModuleManager.CAPE.glow.floatValue(), 0.0F, 0.0F, 0.0F);
      staging.position(swatchPass * stride).limit(swatchPass * stride + 48);
      CommandEncoder commandEncoder = device.createCommandEncoder();
      commandEncoder.writeToBuffer(uniforms.slice(swatchPass * stride, 48L), staging);
      staging.clear();
      RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH cape swatches", swatchView, OptionalInt.of(0));

      try {
         renderPass.setPipeline(PIPELINE);
         renderPass.setUniform("KothCape", uniforms.slice(swatchPass * stride, 48L));
         bind(renderPass);
         renderPass.draw(0, designCount * 6);
      } catch (Throwable error) {
         if (renderPass != null) {
            try {
               renderPass.close();
            } catch (Throwable suppressed) {
               error.addSuppressed(suppressed);
            }
         }

         throw error;
      }

      if (renderPass != null) {
         renderPass.close();
      }
   }

   private static void bind(RenderPass renderPass) {
      renderPass.bindTexture("MarkSampler", markView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
      renderPass.bindTexture("ElytraSampler", elytraMaskView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
   }

   private static int align(int offset, int alignment) {
      return alignment <= 1 ? offset : (offset + alignment - 1) / alignment * alignment;
   }

   private static void fail(Exception exception) {
      String exceptionText = exception.toString();
      if (!exceptionText.equals(lastError)) {
         lastError = exceptionText;
         KothBase.LOGGER.error("KOTH cape could not draw", exception);
      }
   }

   @Nullable
   private static GpuQuery beginTiming(CommandEncoder commandEncoder) {
      if (pendingQuery != null) {
         OptionalLong optionalLong = pendingQuery.getValue();
         if (optionalLong.isEmpty()) {
            return null;
         }

         pendingQuery.close();
         pendingQuery = null;
         timingMillis = timingMillis + optionalLong.getAsLong() / 1000000.0;
         if (++timingFrames == 120) {
            KothBase.LOGGER.info("KOTH cape: {} ms GPU per frame ({})", String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames), showing().label);
            timingMillis = 0.0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      String verb = split[0];
      switch (verb) {
         case "design":
            ModuleManager.CAPE.design.set(CapeDesign.byLabel(split.length > 1 ? split[1].replace('_', ' ') : "KOTH").label);
            break;
         case "freeze":
            frozen = split.length > 1 ? Double.parseDouble(split[1]) : clock;
            break;
         case "unfreeze":
            frozen = -1.0;
            break;
         case "orbit":
            orbit = split.length > 1 ? Float.parseFloat(split[1]) : 0.0F;
            break;
         case "timing":
            timing = split.length < 2 || Boolean.parseBoolean(split[1]);
            timingMillis = 0.0;
            timingFrames = 0;
            break;
         default:
            long now = System.nanoTime();
            float rate = loggedAt == 0L ? 0.0F : (float)(draws - drawsLogged) / ((float)(now - loggedAt) / 1.0E9F);
            drawsLogged = draws;
            loggedAt = now;
            KothBase.LOGGER
               .info(
                  "KOTH cape: {} ({}), clock {}s, shown {}s ago, elytra {}s ago, {} draws/s, timing {} (pending {}), broken {}",
                  new Object[]{
                     showing().label,
                     ModuleManager.CAPE.enabled() ? "on" : "off",
                     String.format(Locale.ROOT, "%.1f", clock),
                     String.format(Locale.ROOT, "%.1f", (now - lastShown) / 1.0E9),
                     String.format(Locale.ROOT, "%.1f", (now - lastElytra) / 1.0E9),
                     String.format(Locale.ROOT, "%.1f", rate),
                     timing,
                     pendingQuery != null,
                     broken
                  }
               );
      }
   }

   public static float devOrbit() {
      return orbit;
   }

   private static final class MipmapTexture extends AbstractTexture {
      final GpuTextureView[] levels;
      private final int coarse;

      MipmapTexture(String text, int coarse, int levelCount, GpuSampler sampler) {
         this.coarse = coarse;
         this.levels = new GpuTextureView[levelCount];
         GpuDevice device = RenderSystem.getDevice();
         this.glTexture = device.createTexture(() -> text, 13, TextureFormat.RGBA8, 1024 / coarse, 512 / coarse, 1, levelCount);
         this.glTextureView = device.createTextureView(this.glTexture);
         this.sampler = sampler;

         for (int level = 0; level < levelCount; level++) {
            this.levels[level] = device.createTextureView(this.glTexture, level, 1);
         }
      }

      float texel(int level) {
         return (this.coarse << level) / 16.0F;
      }

      public void close() {
         for (GpuTextureView view : this.levels) {
            if (view != null) {
               view.close();
            }
         }

         super.close();
      }
   }
}
