package dev.koth.visuals.render.xray;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.HandMaskRenderer;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.BeforeEntities;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.BeforeTranslucent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4fc;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.render.XRayModule;
public final class KothXRay {
   static final float APPEAR = 0.6F;
   private static final double MOB_RANGE = 48.0;
   private static final float DETAIL_PIXELS = 110.0F;
   private static final RenderStateDataKey<KothXRay.Mark> MARK = RenderStateDataKey.create(() -> "kothgfx:xray");
   private static final XRayGeometry GEOMETRY = new XRayGeometry();
   private static final XRayFrame FRAME = new XRayFrame();
   private static final Int2ObjectOpenHashMap<KothXRay.SeenBody> SEEN = new Int2ObjectOpenHashMap();
   private static long frame;
   private static boolean framed;
   private static float fade;
   private static long lastNanos;
   private static float dt;
   private static double camX;
   private static double camY;
   private static double camZ;
   private static int screenHeight;
   @Nullable
   private static ClientWorld lastLevel;
   private static boolean shaders;
   private static final float[] palette = new float[9];
   private static final float[] paletteTarget = new float[9];
   private static float glow;
   private static float skin;
   private static boolean settled;
   @Nullable
   private static GpuTexture sceneCopy;
   @Nullable
   private static GpuTexture terrainCopy;
   @Nullable
   private static GpuTextureView sceneCopyView;
   @Nullable
   private static GpuTextureView terrainCopyView;
   private static int copyWidth;
   private static int copyHeight;
   private static boolean sceneKept;
   private static boolean terrainKept;
   private static double frozenTime = -1.0;
   private static boolean devHurt;
   @Nullable
   private static String lastError;

   private KothXRay() {
   }

   static double clock() {
      return System.nanoTime() / 1.0E9;
   }

   static float time() {
      double seconds = frozenTime >= 0.0 ? frozenTime : clock();
      return (float)(seconds % 3600.0);
   }

   public static void beginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix, GpuBufferSlice gpuBufferSlice) {
      if (!false) {
         long nowNanos = System.nanoTime();
         dt = lastNanos != 0L && nowNanos - lastNanos < 500000000L ? (float)(nowNanos - lastNanos) / 1.0E9F : 0.0F;
         lastNanos = nowNanos;
         frame++;
         GEOMETRY.reset();
         FRAME.clear();
         terrainKept = false;
         sceneKept = false;
         MinecraftClient client = MinecraftClient.getInstance();
         XRayModule module = ModuleManager.XRAY;
         if (client.world != lastLevel) {
            lastLevel = client.world;
            SEEN.clear();
         }

         boolean enabled = module.enabled();
         fade = MathHelper.clamp(fade + (enabled ? dt : -dt) / 0.6F, 0.0F, 1.0F);
         framed = fade > 0.0F && client.world != null && !client.gameRenderer.isRenderingPanorama() && XRayPipelines.ready();
         if (!framed) {
            settled = false;
            if (!enabled) {
               SEEN.clear();
            }
         } else {
            try {
               FRAME.viewProj.set(projectionMatrix).mul(viewMatrix);
               FRAME.viewProj.invert(FRAME.inverse);
               FRAME.focal = Math.abs(projectionMatrix.m11());
               Vec3d cameraPos = camera.getCameraPos();
               camX = cameraPos.x;
               camY = cameraPos.y;
               camZ = cameraPos.z;
               screenHeight = client.getFramebuffer().textureHeight;
               ease(module);
               FRAME.style = module.styleIndex();
               FRAME.glow = glow;
               FRAME.skin = skin;
               FRAME.scan = module.scan.enabled();
               FRAME.walls = module.walls.enabled();
               FRAME.time = time();
               FRAME.fade = fade;
               FRAME.terrain = true;
               System.arraycopy(palette, 0, FRAME.palette, 0, palette.length);
               shaders = ClientBridge.irisCompatInUse();
               if (shaders) {
                  HandMaskRenderer.want();
               }

               double nowSeconds = clock();
               if (SEEN.size() > 64) {
                  SEEN.values().removeIf(seen -> nowSeconds - seen.last > 2.0);
               }
            } catch (Throwable error) {
               framed = false;
               fail(error);
            }
         }
      }
   }

   private static void ease(XRayModule module) {
      Palette resolvedPalette = Palette.resolve(module.palette.get(), module.color.argb());
      rgb(resolvedPalette.first, paletteTarget, 0);
      rgb(resolvedPalette.second, paletteTarget, 3);
      rgb(resolvedPalette.accent, paletteTarget, 6);
      float blend = settled ? 1.0F - (float)Math.exp(-dt * 6.0) : 1.0F;

      for (int i = 0; i < palette.length; i++) {
         palette[i] = palette[i] + (paletteTarget[i] - palette[i]) * blend;
      }

      glow = glow + (module.glow.floatValue() - glow) * blend;
      skin = skin + (module.skin.floatValue() - skin) * blend;
      settled = true;
   }

   static void look(XRayFrame xRayFrame) {
      XRayModule module = ModuleManager.XRAY;
      if (!settled) {
         ease(module);
         settled = false;
      }

      System.arraycopy(palette, 0, xRayFrame.palette, 0, palette.length);
      xRayFrame.glow = glow;
      xRayFrame.skin = skin;
      xRayFrame.scan = module.scan.enabled();
      xRayFrame.walls = false;
   }

   public static void extract(Entity entity, EntityRenderState state) {
      if (framed && !state.invisible && entity instanceof LivingEntity living && !IrisShadow.drawing() && !false) {
         try {
            XRayModule module = ModuleManager.XRAY;
            MinecraftClient client = MinecraftClient.getInstance();
            double relX = state.x - camX;
            double relY = state.y - camY;
            double relZ = state.z - camZ;
            double distanceSq = relX * relX + relY * relY + relZ * relZ;
            boolean tracked;
            if (entity instanceof PlayerLikeEntity) {
               if (state instanceof PlayerEntityRenderState playerState && playerState.spectator) {
                  return;
               }

               tracked = entity == client.player ? module.self.enabled() || ClientBridge.livePreviewShowsYou(module) : module.players.enabled();
            } else {
               tracked = module.mobs.enabled() && entity instanceof MobEntity && !(entity instanceof AbstractSkeletonEntity) && distanceSq < 2304.0;
            }

            if (!tracked) {
               return;
            }

            int slot = FRAME.addBody();
            if (slot < 0) {
               return;
            }

            double nowSeconds = clock();
            KothXRay.SeenBody seen = SEEN.computeIfAbsent(entity.getId(), id -> new KothXRay.SeenBody(nowSeconds));
            if (nowSeconds - seen.last > 0.5) {
               seen.first = nowSeconds;
            }

            seen.last = nowSeconds;
            float appear = Math.min(fade, (float)Math.min(1.0, (nowSeconds - seen.first) / 0.6F));
            float distance = (float)Math.sqrt(distanceSq);
            float projectedPixels = state.height * FRAME.focal * screenHeight * 0.5F / Math.max(distance, 0.1F);
            float hash = frozenTime >= 0.0 ? 0.0F : hash(entity.getId()) * 3.8F;
            FRAME.body(slot, (float)relX, (float)relY, (float)relZ, state.height, hurt(living), appear, hash, projectedPixels > 110.0F ? 1.0F : 0.0F);
            ((net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState) state).setData(MARK, new KothXRay.Mark(frame, slot));
         } catch (Throwable error) {
            fail(error);
         }
      }
   }

   public static void previewAppear(Entity entity) {
      SEEN.remove(entity.getId());
   }

   private static float hurt(LivingEntity entity) {
      if (devHurt) {
         return 1.0F;
      } else if (entity.hurtTime <= 0) {
         return 0.0F;
      } else {
         float tickProgress = MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false);
         return MathHelper.clamp((entity.hurtTime - tickProgress) / Math.max(1, entity.maxHurtTime), 0.0F, 1.0F);
      }
   }

   public static OrderedRenderCommandQueue collector(EntityRenderState state, OrderedRenderCommandQueue queue) {
      KothXRay.Mark mark = ((net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState) state).getData(MARK);
      return (mark != null && mark.frame == frame && framed && !false && !IrisShadow.drawing()
         ? new XRayCollector(queue, queue, GEOMETRY, FRAME, mark.slot)
         : queue);
   }

   public static void moduleChanged(boolean enabled) {
      if (enabled) {
         SEEN.clear();
      }
   }

   private static void keepDepth(boolean scenePass) {
      if (framed && FRAME.bodies != 0 && !false) {
         try {
            Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
            GpuTexture depthTexture = framebuffer.getDepthAttachment();
            if (depthTexture == null) {
               return;
            }

            GpuDevice device = RenderSystem.getDevice();
            if (sceneCopy == null || copyWidth != framebuffer.textureWidth || copyHeight != framebuffer.textureHeight) {
               releaseCopies();
               sceneCopy = device.createTexture(() -> "KOTH X-Ray scene depth", 5, TextureFormat.DEPTH32, framebuffer.textureWidth, framebuffer.textureHeight, 1, 1);
               sceneCopyView = device.createTextureView(sceneCopy);
               terrainCopy = device.createTexture(() -> "KOTH X-Ray terrain depth", 5, TextureFormat.DEPTH32, framebuffer.textureWidth, framebuffer.textureHeight, 1, 1);
               terrainCopyView = device.createTextureView(terrainCopy);
               copyWidth = framebuffer.textureWidth;
               copyHeight = framebuffer.textureHeight;
            }

            device.createCommandEncoder().copyTextureToTexture(depthTexture, scenePass ? sceneCopy : terrainCopy, 0, 0, 0, 0, 0, framebuffer.textureWidth, framebuffer.textureHeight);
            if (scenePass) {
               sceneKept = true;
            } else {
               terrainKept = true;
            }
         } catch (Throwable error) {
            fail(error);
         }
      }
   }

   private static void releaseCopies() {
      if (sceneCopy != null) {
         sceneCopyView.close();
         sceneCopy.close();
         terrainCopyView.close();
         terrainCopy.close();
         terrainCopy = null;
         sceneCopy = null;
         terrainCopyView = null;
         sceneCopyView = null;
      }
   }

   public static void render() {
      boolean wasFramed = framed;
      framed = false;
      if (wasFramed && FRAME.bodies != 0 && !false) {
         try {
            Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
            GpuTextureView colorView = framebuffer.getColorAttachmentView();
            GpuTextureView depthView = framebuffer.getDepthAttachmentView();
            if (colorView == null || depthView == null) {
               return;
            }

            GpuTextureView sceneDepthView = sceneKept && copyWidth == framebuffer.textureWidth && copyHeight == framebuffer.textureHeight ? sceneCopyView : depthView;
            GpuTextureView terrainDepthView = terrainKept && copyWidth == framebuffer.textureWidth && copyHeight == framebuffer.textureHeight ? terrainCopyView : sceneDepthView;
            FRAME.terrain = terrainDepthView != sceneDepthView;
            GpuTextureView handMaskView = shaders ? HandMaskRenderer.draw() : null;
            XRayRenderer.WORLD.draw(FRAME, GEOMETRY, colorView, framebuffer.textureWidth, framebuffer.textureHeight, sceneDepthView, terrainDepthView, handMaskView);
         } catch (Throwable error) {
            fail(error);
         }
      }
   }

   private static void rgb(int color, float[] out, int offset) {
      out[offset] = (color >> 16 & 0xFF) / 255.0F;
      out[offset + 1] = (color >> 8 & 0xFF) / 255.0F;
      out[offset + 2] = (color & 0xFF) / 255.0F;
   }

   static float hash(int id) {
      int h = id * -1640531527;
      h ^= h >>> 15;
      h *= -2048144789;
      h ^= h >>> 13;
      return (h & 65535) / 65536.0F;
   }

   static void fail(Throwable error) {
      String text = error.toString();
      if (!text.equals(lastError)) {
         lastError = text;
         KothBase.LOGGER.error("KOTH X-Ray failed", error);
      }
   }

   public static void dev(String command) {
      String[] parts = command.split(";");
      String text = parts[0];
      switch (text) {
         case "freeze":
            frozenTime = parts.length > 1 ? Double.parseDouble(parts[1]) : 1.0;
            break;
         case "unfreeze":
            frozenTime = -1.0;
            break;
         case "appear":
            SEEN.clear();
            break;
         case "hurt":
            devHurt = parts.length < 2 || Boolean.parseBoolean(parts[1]);
            break;
         case "timing":
            XRayRenderer.setTiming(parts.length < 2 || Boolean.parseBoolean(parts[1]));
            break;
         default:
            KothBase.LOGGER
               .info(
                  "X-Ray: {} bodies, {} film vertices in {} runs, fade {}, style {}, scene depth kept {}, terrain depth kept {}, shaders {}",
                  new Object[]{FRAME.bodies, GEOMETRY.vertices(), GEOMETRY.runs().size(), fade, FRAME.style, sceneKept, terrainKept, shaders}
               );
      }
   }

   static {
      WorldRenderEvents.BEFORE_ENTITIES.register((BeforeEntities)context -> keepDepth(false));
      WorldRenderEvents.BEFORE_TRANSLUCENT.register((BeforeTranslucent)context -> keepDepth(true));
   }

   private record Mark(long frame, int slot) {
   }

   private static final class SeenBody {
      double first;
      double last;

      SeenBody(double timestamp) {
         this.first = timestamp;
         this.last = timestamp;
      }
   }
}
