package dev.koth.visuals.render.glass;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.visuals.render.afterglow.AfterglowManager;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.BeforeTranslucent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.render.GlassModule;
public final class GlassRenderer {
   static final int MAX_BODIES = 64;
   private static final int MAX_MARKED = 192;
   private static final RenderStateDataKey<GlassRenderer.FrameKey> MARK = RenderStateDataKey.create(() -> "kothgfx:glass");
   private static final GlassGeometry WORLD = new GlassGeometry();
   private static final GlassGeometry HAND = new GlassGeometry();
   private static final Set<ModelPart> SKIN_LAYERS = Collections.newSetFromMap(new WeakHashMap<>());
   private static final float TRAVEL_WORLD = 0.32F;
   private static final float TRAVEL_HAND = 0.07F;
   private static final GlassUniforms WORLD_FRAME = new GlassUniforms();
   private static final GlassUniforms HAND_FRAME = new GlassUniforms();
   private static final float[] bodies = new float[512];
   private static final float[] handBody = new float[8];
   private static final float[] handBounds = new float[6];
   private static int slotCount = 1;
   private static int marked;
   private static long frame;
   private static boolean framed;
   private static boolean handFramed;
   private static int itemDepth;
   @Nullable
   private static ClientWorld lastLevel;
   private static long lastNanos;
   private static float dt;
   private static final Matrix4f view = new Matrix4f();
   private static final Matrix4f handProjection = new Matrix4f();
   private static double camX;
   private static double camY;
   private static double camZ;
   @Nullable
   private static GpuBufferSlice fog;
   @Nullable
   private static GpuTextureView opaqueDepth;
   private static final float[] tint = new float[]{1.0F, 1.0F, 1.0F};
   private static final float[] tintTarget = new float[3];
   private static float frost;
   private static float glow;
   private static float shimmer;
   private static boolean settled;
   private static final Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F);
   private static final Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F);
   private static final Vector3f back = new Vector3f(0.0F, 0.0F, 1.0F);
   static double frozenTime = -1.0;
   private static boolean keepDepth = true;
   static float sweep = -1.0F;
   private static boolean devHurt;
   @Nullable
   private static String lastError;

   private GlassRenderer() {
   }

   public static void beginFrame(Camera camera, Matrix4fc positionMatrix, Matrix4fc basicProjectionMatrix, GpuBufferSlice fogBuffer) {
      if (!false) {
         long now = System.nanoTime();
         dt = lastNanos != 0L && now - lastNanos < 500000000L ? (float)(now - lastNanos) / 1.0E9F : 0.0F;
         lastNanos = now;
         frame++;
         WORLD.reset();
         opaqueDepth = null;
         slotCount = 1;
         marked = 0;
         itemDepth = 0;
         MinecraftClient client = MinecraftClient.getInstance();
         GlassModule glassModule = ModuleManager.GLASS;
         if (client.world != lastLevel) {
            lastLevel = client.world;
            settled = false;
         }

         framed = glassModule.enabled() && client.world != null && !client.gameRenderer.isRenderingPanorama() && GlassLayerRenderer.ready();
         if (!framed) {
            settled = false;
         } else {
            try {
               view.set(positionMatrix);
               Vec3d cameraPos = camera.getCameraPos();
               camX = cameraPos.x;
               camY = cameraPos.y;
               camZ = cameraPos.z;
               fog = fogBuffer;
               Matrix4f invert = new Matrix4f(positionMatrix).invert();
               invert.transformDirection(right.set(1.0F, 0.0F, 0.0F)).normalize();
               invert.transformDirection(up.set(0.0F, 1.0F, 0.0F)).normalize();
               invert.transformDirection(back.set(0.0F, 0.0F, 1.0F)).normalize();
               ease(glassModule);
               GlassUniforms glassUniforms = WORLD_FRAME;
               glassUniforms.hand = false;
               glassUniforms.model.identity();
               glassUniforms.clip.set(basicProjectionMatrix).mul(positionMatrix);
               glassUniforms.clip.invert(glassUniforms.inverse);
               glassUniforms.up.set(0.0F, 1.0F, 0.0F);
               glassUniforms.right.set(right);
               glassUniforms.key.set(right).mul(-2.6F).add(up.x * 3.2F, up.y * 3.2F, up.z * 3.2F).add(back.x * 1.6F, back.y * 1.6F, back.z * 1.6F);
               glassUniforms.fill.set(right).mul(3.0F).add(up.x * 0.6F, up.y * 0.6F, up.z * 0.6F).add(back.x * 0.8F, back.y * 0.8F, back.z * 0.8F);
               glassUniforms.travel = 0.32F;
               glassUniforms.bodies = bodies;
               light(client, camera, glassUniforms);
               glassUniforms.look(tint, frost, glow, shimmer);
            } catch (Throwable error) {
               framed = false;
               fail(error);
            }
         }
      }
   }

   private static void ease(GlassModule glassModule) {
      int argb = glassModule.color.argb();
      tintTarget[0] = (argb >> 16 & 0xFF) / 255.0F;
      tintTarget[1] = (argb >> 8 & 0xFF) / 255.0F;
      tintTarget[2] = (argb & 0xFF) / 255.0F;
      float blend = settled ? 1.0F - (float)Math.exp(-dt * 6.0) : 1.0F;

      for (int i = 0; i < 3; i++) {
         tint[i] = tint[i] + (tintTarget[i] - tint[i]) * blend;
      }

      frost = frost + (glassModule.frost.floatValue() - frost) * blend;
      glow = glow + (glassModule.glow.floatValue() - glow) * blend;
      shimmer = shimmer + ((glassModule.shimmer.enabled() ? 1.0F : 0.0F) - shimmer) * blend;
      settled = true;
   }

   private static void light(MinecraftClient client, Camera camera, GlassUniforms glassUniforms) {
      float[] horizon = glassUniforms.horizon;
      float[] sky = glassUniforms.sky;
      float[] sunColor = glassUniforms.sunColor;
      Vector3f sun = glassUniforms.sun;
      float lastTickProgress = camera.getLastTickProgress();
      ClientWorld world = client.world;
      int skyColor = camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.SKY_COLOR_VISUAL, lastTickProgress);
      int fogColor = camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.FOG_COLOR_VISUAL, lastTickProgress);
      rgb(fogColor, horizon);
      boolean hasWorld = world != null && world.getDimension().hasSkyLight();
      float sunStrength;
      float daylight;
      if (hasWorld) {
         rgb(skyColor, sky);
         float sunAngle = camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.SUN_ANGLE_VISUAL, lastTickProgress) * (float) (Math.PI / 180.0);
         daylight = MathHelper.clamp(camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.SKY_LIGHT_FACTOR_VISUAL, lastTickProgress), 0.0F, 1.0F);
         float cos = MathHelper.cos(sunAngle);
         sun.set(-MathHelper.sin(sunAngle), cos, 0.0F).normalize();
         if (cos > -0.08F) {
            float progress = 1.0F - MathHelper.clamp(cos / 0.35F, 0.0F, 1.0F);
            sunStrength = MathHelper.clamp((cos + 0.08F) / 0.2F, 0.0F, 1.0F) * (1.0F - world.getRainGradient(lastTickProgress) * 0.85F);
            sunColor[0] = 1.0F;
            sunColor[1] = 0.94F - 0.22F * progress;
            sunColor[2] = 0.86F - 0.4F * progress;
         } else {
            sun.negate();
            sunStrength = 0.35F * MathHelper.clamp((-cos - 0.08F) / 0.2F, 0.0F, 1.0F) * (1.0F - world.getRainGradient(lastTickProgress));
            sunColor[0] = 0.72F;
            sunColor[1] = 0.8F;
            sunColor[2] = 1.0F;
         }
      } else {
         System.arraycopy(horizon, 0, sky, 0, 3);
         daylight = 0.0F;
         sunStrength = 0.0F;
      }

      glassUniforms.sunStrength = sunStrength;
      glassUniforms.daylight = daylight;
      glassUniforms.time = time();
      glassUniforms.sweep = sweep;
   }

   private static void rgb(int color, float[] horizon) {
      horizon[0] = (color >> 16 & 0xFF) / 255.0F;
      horizon[1] = (color >> 8 & 0xFF) / 255.0F;
      horizon[2] = (color & 0xFF) / 255.0F;
   }

   static float time() {
      double timeFrozenTime = frozenTime >= 0.0 ? frozenTime : System.nanoTime() / 1.0E9;
      return (float)(timeFrozenTime % 3600.0);
   }

   public static void playerModel(PlayerEntityModel model) {
      SKIN_LAYERS.add(model.hat);
      SKIN_LAYERS.add(model.jacket);
      SKIN_LAYERS.add(model.leftSleeve);
      SKIN_LAYERS.add(model.rightSleeve);
      SKIN_LAYERS.add(model.leftPants);
      SKIN_LAYERS.add(model.rightPants);
   }

   public static void extract(Entity entity, EntityRenderState returnValue) {
      if (framed && !returnValue.invisible && marked < 192 && !false && !AfterglowManager.dissolving(returnValue) && !IrisShadowPass.drawing()) {
         try {
            GlassModule glassModule = ModuleManager.GLASS;
            MinecraftClient client = MinecraftClient.getInstance();
            boolean enabled = glassModule.items.enabled();
            boolean extractEnabled;
            if (!(entity instanceof PlayerLikeEntity)) {
               if (entity instanceof ItemEntity) {
                  if (!enabled) {
                     return;
                  }

                  extractEnabled = true;
               } else {
                  if (!enabled || !holdsItems(entity)) {
                     return;
                  }

                  extractEnabled = false;
               }
            } else {
               extractEnabled = entity == client.player ? glassModule.self.enabled() || ClientBridge.livePreviewShowsYou(glassModule) : glassModule.players.enabled();
               if (!extractEnabled && (!enabled || !holdsItems(entity))) {
                  return;
               }
            }

            marked++;
            int slot = slotCount < 64 ? slotCount++ : 0;
            if (slot > 0) {
               int bodyIndex = slot * 8;
               float returnValueHeight = returnValue.height * 0.5F;
               bodies[bodyIndex] = (float)(returnValue.x - camX);
               bodies[bodyIndex + 1] = (float)(returnValue.y + returnValueHeight - camY);
               bodies[bodyIndex + 2] = (float)(returnValue.z - camZ);
               bodies[bodyIndex + 3] = Math.max(0.2F, Math.max(returnValue.width, returnValue.height) * 0.5F + 0.05F);
               bodies[bodyIndex + 4] = hurt(entity);
               bodies[bodyIndex + 5] = hash(entity.getId());
               bodies[bodyIndex + 6] = entity instanceof ItemEntity ? 1.0F : 0.0F;
               bodies[bodyIndex + 7] = 0.0F;
            }

            ((net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState) returnValue).setData(MARK, new GlassRenderer.FrameKey(frame, slot, extractEnabled, enabled));
         } catch (Throwable error) {
            fail(error);
         }
      }
   }

   private static boolean holdsItems(Entity entity) {
      return entity instanceof LivingEntity living
         ? !living.getMainHandStack().isEmpty() || !living.getOffHandStack().isEmpty()
         : entity instanceof ItemFrameEntity itemFrameEntity && !itemFrameEntity.getHeldItemStack().isEmpty();
   }

   private static float hurt(Entity entity) {
      if (devHurt) {
         return 1.0F;
      } else if (entity instanceof LivingEntity living && living.hurtTime > 0) {
         float tickProgress = MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false);
         float deltaHurtTime = (living.hurtTime - tickProgress) / Math.max(1, living.maxHurtTime);
         return MathHelper.clamp(deltaHurtTime, 0.0F, 1.0F);
      } else {
         return 0.0F;
      }
   }

   public static OrderedRenderCommandQueue collector(EntityRenderState state, OrderedRenderCommandQueue queue) {
      GlassRenderer.FrameKey frameKey = ((net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState) state).getData(MARK);
      return (frameKey != null && frameKey.frame == frame && framed && !false && !IrisShadowPass.drawing()
         ? new GlassCollector(queue, queue, WORLD, frameKey.slot, frameKey.body, frameKey.items, ModuleManager.GLASS.armour.enabled(), SKIN_LAYERS)
         : queue);
   }

   public static void enterItem() {
      itemDepth++;
   }

   public static void exitItem() {
      if (itemDepth > 0) {
         itemDepth--;
      }
   }

   static boolean inItem() {
      return itemDepth > 0;
   }

   public static void hudProjection(int perspective, int hudProjectionPerspective, float otherPerspective) {
      handProjection.setPerspective(otherPerspective * (float) (Math.PI / 180.0), (float)perspective / hudProjectionPerspective, 0.05F, 100.0F);
   }

   public static void beginHands(int slot) {
      HAND.reset();
      GlassModule glassModule = ModuleManager.GLASS;
      MinecraftClient client = MinecraftClient.getInstance();
      handFramed = glassModule.enabled() && (glassModule.self.enabled() || glassModule.items.enabled()) && client.world != null && client.player != null && GlassLayerRenderer.ready();
      if (handFramed) {
         HAND_FRAME.model.set(RenderSystem.getModelViewMatrix());
         handBody[4] = client.player != null && client.player.hurtTime > 0
            ? MathHelper.clamp((client.player.hurtTime - client.getRenderTickCounter().getTickProgress(false)) / Math.max(1, client.player.maxHurtTime), 0.0F, 1.0F)
            : 0.0F;
         handBody[5] = 0.37F;
         handBody[6] = 0.0F;
      }
   }

   public static OrderedRenderCommandQueue handCollector(OrderedRenderCommandQueue root) {
      if (!handFramed) {
         return root;
      } else {
         GlassModule glassModule = ModuleManager.GLASS;
         return new GlassCollector(root, root, HAND, 0, glassModule.self.enabled(), glassModule.items.enabled(), glassModule.armour.enabled(), SKIN_LAYERS);
      }
   }

   private static void beforeTranslucent() {
      if (framed && !WORLD.isEmpty() && !false && keepDepth) {
         try {
            Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
            if (framebuffer.getDepthAttachment() != null) {
               opaqueDepth = GlassLayerRenderer.WORLD.keepDepth(framebuffer.getDepthAttachment(), framebuffer.textureWidth, framebuffer.textureHeight);
            }
         } catch (Throwable error) {
            opaqueDepth = null;
            fail(error);
         }
      }
   }

   public static void renderWorld() {
      boolean renderWorldFramed = framed;
      framed = false;
      if (renderWorldFramed && !WORLD.isEmpty() && !false) {
         try {
            Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
            if (framebuffer.getColorAttachment() == null || framebuffer.getColorAttachmentView() == null) {
               return;
            }

            WORLD_FRAME.bodyCount = slotCount;
            GlassLayerRenderer.WORLD
               .draw(
                  WORLD,
                  framebuffer.getColorAttachment(),
                  framebuffer.getColorAttachmentView(),
                  framebuffer.textureWidth,
                  framebuffer.textureHeight,
                  WORLD_FRAME,
                  opaqueDepth != null ? opaqueDepth : framebuffer.getDepthAttachmentView(),
                  fog
               );
         } catch (Throwable error) {
            fail(error);
         }
      }
   }

   public static void renderHand() {
      boolean renderHandHandFramed = handFramed;
      handFramed = false;
      if (renderHandHandFramed && !HAND.isEmpty()) {
         try {
            Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
            if (framebuffer.getColorAttachment() == null || framebuffer.getColorAttachmentView() == null) {
               return;
            }

            GlassUniforms glassUniforms = HAND_FRAME;
            glassUniforms.hand = true;
            glassUniforms.clip.set(handProjection);
            glassUniforms.clip.invert(glassUniforms.inverse);
            view.transformDirection(glassUniforms.up.set(0.0F, 1.0F, 0.0F)).normalize();
            glassUniforms.right.set(1.0F, 0.0F, 0.0F);
            glassUniforms.key.set(-0.9F, 1.05F, 0.45F);
            glassUniforms.fill.set(1.1F, 0.25F, 0.35F);
            view.transformDirection(glassUniforms.sun.set(WORLD_FRAME.sun)).normalize();
            glassUniforms.sunStrength = WORLD_FRAME.sunStrength;
            System.arraycopy(WORLD_FRAME.sunColor, 0, glassUniforms.sunColor, 0, 3);
            System.arraycopy(WORLD_FRAME.sky, 0, glassUniforms.sky, 0, 3);
            System.arraycopy(WORLD_FRAME.horizon, 0, glassUniforms.horizon, 0, 3);
            glassUniforms.daylight = WORLD_FRAME.daylight;
            glassUniforms.time = time();
            glassUniforms.sweep = sweep;
            glassUniforms.travel = 0.07F;
            glassUniforms.look(tint, frost, glow, shimmer);
            handMiddle(glassUniforms.model);
            glassUniforms.bodies = handBody;
            glassUniforms.bodyCount = 1;
            GlassLayerRenderer.HAND
               .draw(HAND, framebuffer.getColorAttachment(), framebuffer.getColorAttachmentView(), framebuffer.textureWidth, framebuffer.textureHeight, glassUniforms, null, null);
         } catch (Throwable error) {
            fail(error);
         }
      }
   }

   private static void handMiddle(Matrix4f matrix4f) {
      float[] vertices = HAND.data();
      Vector4f vector4f = new Vector4f();
      handBounds[0] = handBounds[1] = handBounds[2] = Float.POSITIVE_INFINITY;
      handBounds[3] = handBounds[4] = handBounds[5] = Float.NEGATIVE_INFINITY;

      for (int i = 0; i < HAND.vertices(); i++) {
         int offset = i * 12;
         matrix4f.transform(vector4f.set(vertices[offset], vertices[offset + 1], vertices[offset + 2], 1.0F));
         handBounds[0] = Math.min(handBounds[0], vector4f.x);
         handBounds[1] = Math.min(handBounds[1], vector4f.y);
         handBounds[2] = Math.min(handBounds[2], vector4f.z);
         handBounds[3] = Math.max(handBounds[3], vector4f.x);
         handBounds[4] = Math.max(handBounds[4], vector4f.y);
         handBounds[5] = Math.max(handBounds[5], vector4f.z);
      }

      handBody[0] = (handBounds[0] + handBounds[3]) * 0.5F;
      handBody[1] = (handBounds[1] + handBounds[4]) * 0.5F;
      handBody[2] = (handBounds[2] + handBounds[5]) * 0.5F;
      float deltaHandBound = handBounds[3] - handBounds[0];
      float handMiddleDeltaHandBound = handBounds[4] - handBounds[1];
      float otherDeltaHandBound = handBounds[5] - handBounds[2];
      handBody[3] = Math.max(0.1F, 0.5F * (float)Math.sqrt(deltaHandBound * deltaHandBound + handMiddleDeltaHandBound * handMiddleDeltaHandBound + otherDeltaHandBound * otherDeltaHandBound));
   }

   static void look(GlassUniforms glassUniforms) {
      if (!settled) {
         ease(ModuleManager.GLASS);
         settled = false;
      }

      glassUniforms.look(tint, frost, glow, shimmer);
      glassUniforms.sweep = sweep;
   }

   public static void clear() {
      WORLD.reset();
      HAND.reset();
      framed = false;
      handFramed = false;
   }

   static void fail(Throwable error) {
      String failureText = error.toString();
      if (!failureText.equals(lastError)) {
         lastError = failureText;
         KothBase.LOGGER.error("KOTH glass failed", error);
      }
   }

   static float hash(int id) {
      int hashId = id * -1640531527;
      hashId ^= hashId >>> 15;
      hashId *= -2048144789;
      hashId ^= hashId >>> 13;
      return (hashId & 65535) / 65536.0F;
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      String verb = split[0];
      switch (verb) {
         case "freeze":
            frozenTime = split.length > 1 ? Double.parseDouble(split[1]) : 1.0;
            break;
         case "unfreeze":
            frozenTime = -1.0;
            break;
         case "hurt":
            devHurt = split.length < 2 || Boolean.parseBoolean(split[1]);
            break;
         case "sweep":
            sweep = split.length > 1 ? Float.parseFloat(split[1]) : -1.0F;
            break;
         case "keepdepth":
            keepDepth = split.length < 2 || Boolean.parseBoolean(split[1]);
            break;
         case "timing":
            GlassLayerRenderer.setTiming(split.length < 2 || Boolean.parseBoolean(split[1]));
            break;
         default:
            KothBase.LOGGER
               .info(
                  "Glass: {} marked, {} slots, {} world vertices in {} runs, {} hand vertices, depth kept before translucent: {}; frost {}, glow {}, tint {} {} {}",
                  new Object[]{
                     marked, slotCount, WORLD.vertices(), WORLD.runs().size(), HAND.vertices(), opaqueDepth != null, frost, glow, tint[0], tint[1], tint[2]
                  }
               );
      }
   }

   static {
      WorldRenderEvents.BEFORE_TRANSLUCENT.register((BeforeTranslucent)worldRenderContext -> beforeTranslucent());
   }

   private record FrameKey(long frame, int slot, boolean body, boolean items) {
   }
}
