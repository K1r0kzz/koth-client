package dev.koth.visuals.packages.client.fire;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.player.LowFire;
import dev.koth.visuals.render.RenderPipelines;
import java.nio.ByteBuffer;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class LowFireRenderer {
   static final int MAX_TONGUES = 48;
   static final int MAX_EMBERS = 96;
   private static final int HEADER_VECTORS = 14;
   private static final int UBO_SIZE = 6368;
   private static final float FRONT_SPACING = 0.085F;
   private static final float BACK_SPACING = 0.115F;
   private static final float FRONT_HEIGHT = 0.92F;
   private static final float BACK_HEIGHT = 1.2F;
   private static final float SLIM = 0.23F;
   private static final float PIXEL_TILE = 0.34F;
   private static final double TAU = Math.PI * 2;
   private static final float RISE_STIFFNESS = 140.0F;
   private static final float RISE_DAMPING = 13.0F;
   private static final float SINK_STIFFNESS = 30.0F;
   private static final float QUENCH_STIFFNESS = 300.0F;
   private static final float STEAM_SECONDS = 1.9F;
   private static final float FLARE_GAP = 0.3F;
   private static final float EMBER_RATE = 16.0F;
   private static long lastNanos;
   @Nullable
   private static ClientWorld lastLevel;
   private static boolean burning;
   private static boolean quenched;
   private static float presence;
   private static float presenceVelocity;
   private static float flare;
   private static float flash;
   private static float steam = 1.0F;
   private static float calm;
   private static float clock;
   private static float lean;
   private static float lift;
   private static float sinceFlare = 10.0F;
   private static int lastHurtTime;
   private static float lastYaw;
   private static float lastPitch;
   private static boolean looked;
   private static final EmberParticles EMBERS = new EmberParticles();
   private static final float[] styles = new float[3];
   private static float height;
   private static float opacity;
   private static float haze;
   private static final float[] palette = new float[9];
   private static final float[] paletteTarget = new float[9];
   private static boolean settled;
   private static GpuBuffer uniforms;
   private static ByteBuffer staging;
   private static GpuTexture scene;
   private static GpuTexture blank;
   private static GpuTextureView sceneView;
   private static GpuTextureView blankView;
   private static int sceneWidth;
   private static int sceneHeight;
   private static final float[] sprite = new float[4];
   private static final float[] uv = new float[4];
   private static final float[] tongues = new float[768];
   private static final int[] reach = new int[2];
   private static float tonguesTop;
   private static float tonguesPeak;
   @Nullable
   private static String lastError;
   @Nullable
   private static String forced;
   private static boolean timing;
   private static GpuQuery pendingQuery;
   private static double timingGpu;
   private static double timingCpu;
   private static int timingFrames;

   private LowFireRenderer() {
   }

   public static boolean replacesOverlay() {
      return ModuleManager.LOW_FIRE.enabled() && ready();
   }

   public static float vanillaDrop() {
      LowFire lowFire = ModuleManager.LOW_FIRE;
      if (!lowFire.enabled()) {
         return 0.0F;
      } else {
         float fovRadians = (MinecraftClient.getInstance().options.getFov().getValue()).intValue() * (float) (Math.PI / 180.0);
         float dropOffset = (2.0F * lowFire.height.floatValue() - 1.0F) * 0.5F * (float)Math.tan(fovRadians * 0.5F);
         return Math.max(0.0F, 0.2F - dropOffset);
      }
   }

   public static void render(boolean render) {
      FireSpriteRecolor.update();
      long now = System.nanoTime();
      boolean hasRecentFrame = lastNanos != 0L && now - lastNanos < 500000000L;
      float deltaSeconds = hasRecentFrame ? Math.min((float)(now - lastNanos) / 1.0E9F, 0.1F) : 0.0F;
      lastNanos = now;
      LowFire lowFire = ModuleManager.LOW_FIRE;
      MinecraftClient client = MinecraftClient.getInstance();
      ClientPlayerEntity player = client.player;
      if (!lowFire.enabled() || player == null || client.world == null || client.world != lastLevel) {
         lastLevel = client.world;
         reset();
         if (!lowFire.enabled() || player == null) {
            return;
         }
      }

      long drawStart = System.nanoTime();

      try {
         update(lowFire, client, player, deltaSeconds);
         if (client.options.getPerspective().isFirstPerson() && !render && !player.isSpectator() && ready() && visible()) {
            draw(lowFire, client);
            if (timing) {
               timingCpu = timingCpu + (System.nanoTime() - drawStart) / 1000000.0;
            }
         }
      } catch (Throwable error) {
         fail(error);
      }
   }

   private static void reset() {
      burning = false;
      quenched = false;
      presence = 0.0F;
      presenceVelocity = 0.0F;
      flare = 0.0F;
      flash = 0.0F;
      steam = 1.0F;
      lean = 0.0F;
      lift = 0.0F;
      looked = false;
      settled = false;
      EMBERS.clear();
   }

   private static boolean visible() {
      return presence > 0.002F || steam < 1.0F || EMBERS.count() > 0 || flash > 0.01F;
   }

   private static void update(LowFire lowFire, MinecraftClient client, ClientPlayerEntity player, float deltaSeconds) {
      boolean fireResistant = player.hasStatusEffect(StatusEffects.FIRE_RESISTANCE);
      String text = lowFire.resistance.get();
      boolean onFire = player.isOnFire() && !player.isSpectator() && (!fireResistant || !text.equals("Hide"));
      if (forced != null) {
         onFire = !forced.equals("off") && !forced.equals("water");
      }

      ease(lowFire, deltaSeconds);
      float visibleHeight = height * Math.max(presence, 0.0F);
      float aspect = (float)client.getWindow().getFramebufferWidth() / Math.max(1, client.getWindow().getFramebufferHeight());
      if (onFire && !burning) {
         quenched = false;
         steam = 1.0F;
         if (presence < 0.25F) {
            flash = 1.0F;
            flare = Math.max(flare, 0.45F);
            EMBERS.burst(Math.round(20.0F * lowFire.embers.floatValue()), aspect, height, 1.0F);
         }
      } else if (!onFire && burning) {
         quenched = player.isTouchingWaterOrRain() || player.inPowderSnow || player.wasInPowderSnow || "water".equals(forced);
         if (quenched) {
            steam = 0.0F;
            EMBERS.quench();
         } else {
            EMBERS.burst(Math.round(6.0F * lowFire.embers.floatValue()), aspect, visibleHeight, 0.4F);
         }
      }

      burning = onFire;
      sinceFlare += deltaSeconds;
      int playerHurtTime = player.hurtTime;
      if (playerHurtTime > lastHurtTime && burning && lowFire.flare.enabled() && sinceFlare > 0.3F) {
         DamageSource recentDamageSource = player.getRecentDamageSource();
         if (recentDamageSource != null && recentDamageSource.isIn(DamageTypeTags.IS_FIRE)) {
            flare();
         }
      }

      lastHurtTime = playerHurtTime;
      stepPresence(deltaSeconds);
      flare = flare * (float)Math.exp(-deltaSeconds * 3.2F);
      flash = flash * (float)Math.exp(-deltaSeconds * 2.2F);
      steam = Math.min(1.0F, steam + deltaSeconds / 1.9F);
      float calmTarget = burning && fireResistant && text.equals("Calm") ? 1.0F : 0.0F;
      calm = calm + (calmTarget - calm) * (1.0F - (float)Math.exp(-deltaSeconds * 3.0F));
      Camera camera = client.gameRenderer.getCamera();
      float amount = camera.getYaw();
      float pitch = camera.getPitch();
      float yawDelta = looked ? MathHelper.wrapDegrees(amount - lastYaw) : 0.0F;
      float pitchDelta = looked ? pitch - lastPitch : 0.0F;
      lastYaw = amount;
      lastPitch = pitch;
      looked = true;
      Vec3d multiply = player.getVelocity().multiply(20.0);
      float yawRadians = amount * (float) (Math.PI / 180.0);
      float localVelocityX = (float)(-multiply.x * Math.cos(yawRadians) - multiply.z * Math.sin(yawRadians));
      float localVelocityZ = (float)(-multiply.x * Math.sin(yawRadians) + multiply.z * Math.cos(yawRadians));
      float verticalVelocity = player.isOnGround() ? 0.0F : (float)(-multiply.y);
      boolean swayEnabled = lowFire.sway.enabled();
      float yawSpeed = deltaSeconds > 0.0F ? yawDelta / deltaSeconds : 0.0F;
      float leanTarget = swayEnabled ? Math.clamp(-yawSpeed / 420.0F - localVelocityX / 9.0F, -1.0F, 1.0F) : 0.0F;
      float liftTarget = swayEnabled ? Math.clamp(verticalVelocity / 24.0F, -0.25F, 0.6F) - Math.clamp(localVelocityZ / 40.0F, 0.0F, 0.15F) : 0.0F;
      lean = lean + (leanTarget - lean) * (1.0F - (float)Math.exp(-deltaSeconds * 5.0F));
      lift = lift + (liftTarget - lift) * (1.0F - (float)Math.exp(-deltaSeconds * 4.0F));
      float speedSetting = lowFire.speed.floatValue();
      clock = clock + deltaSeconds * speedSetting * (1.0F - 0.45F * calm) * (1.0F + 0.5F * flare + 0.25F * Math.abs(lift));
      if (clock > 3600.0F) {
         clock -= 3600.0F;
      }

      float emberRate = burning ? 16.0F * lowFire.embers.floatValue() * (1.0F - 0.6F * calm) * (1.0F + 1.5F * flare) : 0.0F;
      float fovDegrees = (client.options.getFov().getValue()).intValue();
      float driftX = swayEnabled ? -yawDelta / fovDegrees * 0.6F : 0.0F;
      float driftY = swayEnabled ? pitchDelta / fovDegrees * 0.6F : 0.0F;
      float windX = swayEnabled ? -localVelocityX * 0.03F : 0.0F;
      float windY = swayEnabled ? verticalVelocity * 0.025F : 0.0F;
      EMBERS.update(deltaSeconds * speedSetting, emberRate, aspect, currentHeight(), windX, windY, driftX, driftY);
   }

   private static void flare() {
      flare = 1.0F;
      sinceFlare = 0.0F;
      MinecraftClient client = MinecraftClient.getInstance();
      float aspect = (float)client.getWindow().getFramebufferWidth() / Math.max(1, client.getWindow().getFramebufferHeight());
      EMBERS.burst(Math.round(9.0F * ModuleManager.LOW_FIRE.embers.floatValue()), aspect, currentHeight(), 0.8F);
   }

   private static void stepPresence(float deltaTime) {
      float targetPresence = burning ? 1.0F : 0.0F;
      float stiffness = burning ? 140.0F : (quenched ? 300.0F : 30.0F);
      float damping = burning ? 13.0F : 2.0F * (float)Math.sqrt(stiffness);

      while (deltaTime > 0.0F) {
         float step = Math.min(deltaTime, 0.004166667F);
         presenceVelocity = presenceVelocity + (-stiffness * (presence - targetPresence) - damping * presenceVelocity) * step;
         presence = presence + presenceVelocity * step;
         deltaTime -= step;
      }

      if (!burning && presence < 0.002F) {
         presence = 0.0F;
         presenceVelocity = 0.0F;
      }
   }

   private static float currentHeight() {
      return height * Math.max(presence, 0.0F) * (1.0F + 0.3F * flare) * (1.0F - 0.45F * calm) * (1.0F + 0.35F * lift);
   }

   private static void ease(LowFire lowFire, float deltaSeconds) {
      Palette paletteColor = Palette.resolve(lowFire.palette.get(), lowFire.color.argb());
      set(paletteTarget, 0, paletteColor.first);
      set(paletteTarget, 3, paletteColor.second);
      set(paletteTarget, 6, paletteColor.accent);
      float blend = settled ? 1.0F - (float)Math.exp(-deltaSeconds * 6.0) : 1.0F;

      for (int i = 0; i < palette.length; i++) {
         palette[i] = palette[i] + (paletteTarget[i] - palette[i]) * blend;
      }

      String text = lowFire.style.get();
      styles[0] = styles[0] + ((text.equals("Flames") ? 1.0F : 0.0F) - styles[0]) * blend;
      styles[1] = styles[1] + ((text.equals("Pixel") ? 1.0F : 0.0F) - styles[1]) * blend;
      styles[2] = styles[2] + ((text.equals("Glow") ? 1.0F : 0.0F) - styles[2]) * blend;
      height = height + (lowFire.height.floatValue() - height) * blend;
      opacity = opacity + (lowFire.opacity.floatValue() - opacity) * blend;
      haze = haze + ((lowFire.haze.enabled() && !text.equals("Glow") ? 1.0F : 0.0F) - haze) * blend;
      settled = true;
   }

   private static void draw(LowFire lowFire, MinecraftClient client) {
      Framebuffer framebuffer = client.getFramebuffer();
      GpuTextureView colorView = framebuffer.getColorAttachmentView();
      GpuTexture colorAttachment = framebuffer.getColorAttachment();
      if (colorView != null && colorAttachment != null) {
         int textureWidth = framebuffer.textureWidth;
         int textureHeight = framebuffer.textureHeight;
         float pixelScale = Math.max(0.75F, textureHeight / 1080.0F);
         float aspect = (float)textureWidth / textureHeight;
         float flameHeight = currentHeight() * (1.0F - 0.4F * styles[2]);
         float heightScale = Math.clamp(height / 0.3F, 0.5F, 1.6F);
         tongues(flameHeight, aspect, heightScale);
         float peakHeight = tonguesPeak * 1.3F + 0.03F;
         float hazeStrength = haze * Math.min(1.0F, presence * 2.0F) * (1.0F - 0.5F * calm);
         float topExtent = tonguesTop + 3.0F * (0.028F + 0.04F * styles[2]) * heightScale + 0.02F;
         topExtent = Math.max(topExtent, 7.0F * (0.022F + 0.05F * Math.max(height, 0.1F)) * (1.0F + 0.8F * styles[2]) + 0.01F);
         if (hazeStrength > 0.001F) {
            topExtent = Math.max(topExtent, peakHeight + 0.01F);
         }

         if (steam < 1.0F) {
            float steamHeight = Math.max(height, 0.12F);
            topExtent = Math.max(topExtent, steamHeight * (1.1F + 1.9F * steam) + 0.02F);
         }

         if (flash > 0.001F) {
            topExtent = Math.max(topExtent, (Math.max(height, 0.1F) * 1.6F + 0.05F) * 1.35F + 0.02F);
         }

         topExtent = Math.min(topExtent, 1.0F);
         GpuDevice device = RenderSystem.getDevice();
         CommandEncoder commandEncoder = device.createCommandEncoder();
         ensureResources(device);
         GpuTextureView pixelView = blankView;
         float flamesWeight = styles[0];
         float pixelWeight = styles[1];
         int spriteIndex = 0;
         if (pixelWeight > 0.001F) {
            FireSprite fireSprite = FireSprite.PALETTE;
            NativeImageBackedTexture texture = fireSprite.ensure(Palette.resolve(lowFire.palette.get(), lowFire.color.argb())) ? fireSprite.texture() : null;
            if (texture != null) {
               pixelView = texture.getGlTextureView();
               spriteIndex = fireSprite.sprite(1, ticks(client), sprite);
            } else {
               flamesWeight += pixelWeight;
               pixelWeight = 0.0F;
            }
         }

         int columnCount = Math.max(2, (int)Math.ceil(aspect / 0.34F) + 1);
         float columnSpacing = aspect / (columnCount - 1) * 1.02F;
         GpuTextureView sceneTextureView = blankView;
         if (hazeStrength > 0.001F) {
            ensureScene(device, textureWidth, textureHeight);
            int sceneCopyHeight = Math.min(textureHeight, (int)Math.ceil((peakHeight + 0.02F) * textureHeight) + 8);
            commandEncoder.copyTextureToTexture(colorAttachment, scene, 0, 0, 0, 0, 0, textureWidth, sceneCopyHeight);
            sceneTextureView = sceneView;
         }

         float[] rampColors = FireSprite.ramp(palette);
         Std140Builder putVec = Std140Builder.intoBuffer(staging.clear())
            .putVec4(textureWidth, textureHeight, pixelScale, clock)
            .putVec4(-1.0F, -1.0F, 1.0F, topExtent * 2.0F - 1.0F)
            .putVec4(flameHeight, opacity, lean, tonguesTop)
            .putVec4(flamesWeight, pixelWeight, styles[2], calm)
            .putVec4(flare, flash, steam, Math.max(presence, 0.0F))
            .putVec4(hazeStrength, peakHeight, heightScale, height)
            .putVec4(sprite[0], sprite[1], sprite[2], sprite[3])
            .putVec4(spriteIndex, columnSpacing, columnCount, 0.0F)
            .putVec4(0.085F, 0.115F, reach[0], reach[1])
            .putVec4(rampColors[0], rampColors[1], rampColors[2], 0.0F)
            .putVec4(rampColors[3], rampColors[4], rampColors[5], 0.0F)
            .putVec4(rampColors[6], rampColors[7], rampColors[8], 0.0F)
            .putVec4(rampColors[9], rampColors[10], rampColors[11], 0.0F)
            .putVec4(palette[6], palette[7], palette[8], 0.0F);

         for (int tongueIndex = 0; tongueIndex < tongues.length; tongueIndex += 4) {
            putVec.putVec4(tongues[tongueIndex], tongues[tongueIndex + 1], tongues[tongueIndex + 2], tongues[tongueIndex + 3]);
         }

         EMBERS.write(putVec, textureHeight, pixelScale);
         commandEncoder.writeToBuffer(uniforms.slice(), putVec.get());
         GpuQuery gpuQuery = timing ? beginTiming(commandEncoder) : null;

         try {
            RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH low fire", colorView, OptionalInt.empty());

            try {
               renderPass.setPipeline(RenderPipelines.FIRE);
               renderPass.setUniform("KothFire", uniforms);
               renderPass.bindTexture("PixelSampler", pixelView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
               renderPass.bindTexture("SceneSampler", sceneTextureView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
               renderPass.draw(0, 6 + EMBERS.count() * 6);
            } catch (Throwable renderError) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable closeError) {
                     renderError.addSuppressed(closeError);
                  }
               }

               throw renderError;
            }

            if (renderPass != null) {
               renderPass.close();
            }
         } finally {
            if (gpuQuery != null) {
               commandEncoder.timerQueryEnd(gpuQuery);
               pendingQuery = gpuQuery;
            }
         }
      }
   }

   private static void tongues(float flameHeight, float aspect, float heightScale) {
      double tonguesClock = clock;
      tonguesTop = 0.0F;
      tonguesPeak = 0.0F;
      float baseHeight = 3.0F * (0.028F + 0.04F * styles[2]) * heightScale;

      for (int i = 0; i < 2; i++) {
         float rowSpacing = i == 0 ? 0.085F : 0.115F;
         float rowHeight = i == 0 ? 0.92F : 1.2F;
         float rowOffset = 0.5F * rowSpacing * i;
         float maxHalfWidth = 0.0F;

         for (int j = 0; j < 48; j++) {
            int tongueIndex = j - 2;
            float jitter = hash(tongueIndex, i, 1);
            float phaseSeed = hash(tongueIndex, i, 2);
            float widthSeed = hash(tongueIndex, i, 3);
            float centerX = rowOffset + (tongueIndex + 0.5F) * rowSpacing + (jitter - 0.5F) * rowSpacing * 0.5F;
            float widthFactor = 0.6F + 0.5F * widthSeed;
            float noiseFactor = 0.78F + 0.22F * noise(tonguesClock * (0.8 + 0.7 * jitter) + jitter * 17.0, tongueIndex) + 0.05F * noise(tonguesClock * 6.0 + phaseSeed * 9.0, tongueIndex + 1000);
            float tongueHeight = flameHeight * rowHeight * profile(centerX / aspect) * widthFactor * noiseFactor;
            float halfWidth = tongueHeight * 0.23F * (0.85F + 0.3F * phaseSeed);
            float xOffset = (noise(tonguesClock * 0.6 + jitter * 11.0, tongueIndex + 2000) - 0.5F) * 1.2F * halfWidth;
            float tipFactor = -1.0F;
            if (i == 0) {
               double fraction = frac(tonguesClock * (0.7 + 0.6 * phaseSeed) + jitter * 3.0);
               if (fraction < 0.55) {
                  tipFactor = (float)(fraction / 0.55);
               }
            }

            float wavePhase = (float)(((Math.PI * 2) * tonguesClock * (1.1 + 0.7 * phaseSeed) - jitter * 6.0) % (Math.PI * 2));
            float waveAmplitude = 0.55F * halfWidth;
            int baseIndex = (i * 48 + j) * 8;
            tongues[baseIndex] = centerX;
            tongues[baseIndex + 1] = tongueHeight;
            tongues[baseIndex + 2] = halfWidth;
            tongues[baseIndex + 3] = xOffset;
            tongues[baseIndex + 4] = wavePhase;
            tongues[baseIndex + 5] = waveAmplitude;
            tongues[baseIndex + 6] = tipFactor;
            tongues[baseIndex + 7] = centerX + xOffset + (float)Math.sin((Math.PI * 5.0 / 2.0) - wavePhase) * waveAmplitude + (widthSeed - 0.5F) * halfWidth * 0.8F * Math.max(tipFactor, 0.0F);
            maxHalfWidth = Math.max(maxHalfWidth, 1.8F * halfWidth);
            tonguesTop = Math.max(tonguesTop, tongueHeight * (tipFactor >= 0.0F ? 1.45F : 1.0F));
            tonguesPeak = Math.max(tonguesPeak, tongueHeight);
         }

         reach[i] = Math.clamp((long)((int)Math.floor((maxHalfWidth + 0.012F * heightScale + baseHeight) / rowSpacing + 0.75F)), 1, 6);
      }
   }

   private static float profile(float position) {
      float distance = Math.abs(position - 0.5F) * 2.0F;
      float falloff = Math.clamp((distance - 0.1F) / 0.85F, 0.0F, 1.0F);
      return 0.55F + 0.45F * falloff * falloff * (3.0F - 2.0F * falloff);
   }

   private static long ticks(MinecraftClient client) {
      return client.world == null ? 0L : client.world.getTime();
   }

   private static boolean ready() {
      return RenderSystem.getDevice().precompilePipeline(RenderPipelines.FIRE).isValid();
   }

   private static void ensureResources(GpuDevice device) {
      if (uniforms == null) {
         uniforms = device.createBuffer(() -> "KOTH low fire", 136, 6368L);
         staging = MemoryUtil.memAlloc(6368);
         blank = device.createTexture(() -> "KOTH low fire blank", 5, TextureFormat.RGBA8, 1, 1, 1, 1);
         blankView = device.createTextureView(blank);
         NativeImage nativeImage = new NativeImage(1, 1, true);

         try {
            device.createCommandEncoder().writeToTexture(blank, nativeImage);
         } catch (Throwable resourceError) {
            try {
               nativeImage.close();
            } catch (Throwable closeError) {
               resourceError.addSuppressed(closeError);
            }

            throw resourceError;
         }

         nativeImage.close();
      }
   }

   private static void ensureScene(GpuDevice device, int textureWidth, int textureHeight) {
      if (scene == null || sceneWidth != textureWidth || sceneHeight != textureHeight) {
         if (scene != null) {
            sceneView.close();
            scene.close();
         }

         scene = device.createTexture(() -> "KOTH low fire scene", 5, TextureFormat.RGBA8, textureWidth, textureHeight, 1, 1);
         sceneView = device.createTextureView(scene);
         sceneWidth = textureWidth;
         sceneHeight = textureHeight;
      }
   }

   public static boolean renderEntityFlame(Entry matrix, VertexConsumerProvider vertexConsumerProvider, EntityRenderState entityRenderState, Quaternionf quaternion) {
      LowFire lowFire = ModuleManager.LOW_FIRE;
      boolean lowFireActive = lowFire.enabled() && lowFire.world.enabled();
      if (!lowFireActive && !FireSpriteRecolor.active()) {
         return false;
      } else {
         try {
            FireSprite fireSprite = lowFireActive ? FireSprite.PALETTE : FireSprite.VANILLA;
            if (!fireSprite.ensure(Palette.resolve(lowFire.palette.get(), lowFire.color.argb()))) {
               return false;
            } else {
               long worldTicks = ticks(MinecraftClient.getInstance());
               float flameWidth = entityRenderState.width * 1.4F;
               matrix.scale(flameWidth, flameWidth, flameWidth);
               float halfWidth = 0.5F;
               float remainingHeight = entityRenderState.height / flameWidth;
               float verticalOffset = 0.0F;
               matrix.rotate(quaternion);
               matrix.translate(0.0F, 0.0F, 0.3F - (int)remainingHeight * 0.02F);
               float depthOffset = 0.0F;
               int frameIndex = 0;

               for (VertexConsumer vertexConsumer = vertexConsumerProvider.getBuffer(RenderLayers.entityCutout(fireSprite.id())); remainingHeight > 0.0F; frameIndex++) {
                  fireSprite.frame(frameIndex % 2, worldTicks, uv);
                  float uMin = uv[0];
                  float vMin = uv[1];
                  float uMax = uv[2];
                  float vMax = uv[3];
                  if (frameIndex / 2 % 2 == 0) {
                     float swap = uMax;
                     uMax = uMin;
                     uMin = swap;
                  }

                  flameVertex(matrix, vertexConsumer, -halfWidth, -verticalOffset, depthOffset, uMax, vMax);
                  flameVertex(matrix, vertexConsumer, halfWidth, -verticalOffset, depthOffset, uMin, vMax);
                  flameVertex(matrix, vertexConsumer, halfWidth, 1.4F - verticalOffset, depthOffset, uMin, vMin);
                  flameVertex(matrix, vertexConsumer, -halfWidth, 1.4F - verticalOffset, depthOffset, uMax, vMin);
                  remainingHeight -= 0.45F;
                  verticalOffset -= 0.45F;
                  halfWidth *= 0.9F;
                  depthOffset -= 0.03F;
               }

               return true;
            }
         } catch (Throwable error) {
            fail(error);
            return false;
         }
      }
   }

   private static void flameVertex(Entry matrix, VertexConsumer vertexConsumer, float x, float y, float z, float uMax, float vMax) {
      vertexConsumer.vertex(matrix, x, y, z).color(-1).texture(uMax, vMax).overlay(0, 10).light(240).normal(matrix, 0.0F, 1.0F, 0.0F);
   }

   public static void devForce(String text) {
      forced = text.equals("end") ? null : (text.equals("flare") ? "on" : text);
      if (text.equals("flare") && burning) {
         flare();
      }
   }

   public static void setTiming(boolean enabled) {
      timing = enabled;
      timingGpu = 0.0;
      timingCpu = 0.0;
      timingFrames = 0;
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
         timingGpu = timingGpu + optionalLong.getAsLong() / 1000000.0;
         if (++timingFrames == 240) {
            KothBase.LOGGER
               .info(
                  "KOTH low fire: {} ms CPU, {} ms GPU per frame ({} embers, {})",
                  new Object[]{
                     String.format(Locale.ROOT, "%.3f", timingCpu / timingFrames),
                     String.format(Locale.ROOT, "%.3f", timingGpu / timingFrames),
                     EMBERS.count(),
                     ModuleManager.LOW_FIRE.style.get()
                  }
               );
            timingGpu = 0.0;
            timingCpu = 0.0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }

   private static void fail(Throwable error) {
      String errorText = error.toString();
      if (!errorText.equals(lastError)) {
         lastError = errorText;
         KothBase.LOGGER.error("KOTH low fire failed", error);
      }
   }

   static float hash(int x, int y, int z) {
      int mixed = x * -1640531527 + y * -2048144789 + z * -1028477387;
      mixed ^= mixed >>> 15;
      mixed *= 739982445;
      mixed ^= mixed >>> 12;
      mixed *= 695872825;
      mixed ^= mixed >>> 15;
      return (mixed >>> 8) / 1.6777216E7F;
   }

   private static float noise(double coordinate, int seed) {
      double floorValue = Math.floor(coordinate);
      int cell = (int)floorValue;
      float fraction = (float)(coordinate - floorValue);
      float smooth = fraction * fraction * (3.0F - 2.0F * fraction);
      float noiseLow = hash(cell, seed, 7);
      float noiseHigh = hash(cell + 1, seed, 7);
      return noiseLow + (noiseHigh - noiseLow) * smooth;
   }

   static double frac(double frac) {
      return frac - Math.floor(frac);
   }

   private static void set(float[] channels, int index, int argb) {
      channels[index] = (argb >> 16 & 0xFF) / 255.0F;
      channels[index + 1] = (argb >> 8 & 0xFF) / 255.0F;
      channels[index + 2] = (argb & 0xFF) / 255.0F;
   }
}
