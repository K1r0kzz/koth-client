package dev.koth.visuals.render.targetesp;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.bots.MaceBot.MaceBot;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.combat.spear.SpearLanceController;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

import dev.koth.visuals.module.impl.render.TargetEsp;
public final class TargetEspRenderer {
   static final int MAX_MARKS = 4;
   private static final int MARK_VEC4S = 16;
   private static final int UBO_SIZE = 1248;
   private static final String[] STYLES = new String[]{"Orbit", "Ghosts", "Circle", "Marker", "Crystals", "Square", "Helix", "Focus", "Pulse", "Sparkles"};
   private static final int HELIX_SEGMENTS = 64;
   private static final int[] VERTICES = new int[]{1542, 738, 576, 6, 192, 6, 768, 6, 6, 72};
   private static final RenderPipeline[] PIPELINES = new RenderPipeline[STYLES.length];
   public static final float LOCK = 0.45F;
   public static final float RELEASE = 0.36F;
   public static final float KILL_RELEASE = 0.6F;
   public static final float PULSE = 0.14F;
   private static final double RANGE = 32.0;
   private static final double AIM_RANGE = 16.0;
   private static final float AIM_DWELL = 0.3F;
   private static final float THROUGH_WALLS = 0.32F;
   private static final List<TargetEspRenderer.Mark> marks;
   @Nullable
   private static ClientWorld lastLevel;
   @Nullable
   private static LivingEntity fighting;
   private static long fightAt;
   @Nullable
   private static LivingEntity aimed;
   private static long aimedSince;
   @Nullable
   private static LivingEntity previewed;
   private static double clock;
   private static long lastFrame;
   private static boolean framed;
   private static final Matrix4f viewProj;
   private static final Matrix4f inverse;
   private static final Vector3f right;
   private static final Vector3f up;
   private static double camX;
   private static double camY;
   private static double camZ;
   private static float partialTick;
   @Nullable
   private static GpuBufferSlice fog;
   private static GpuBuffer uniforms;
   private static ByteBuffer staging;
   private static final float[] block;
   private static String lastError;
   private static double frozen;
   private static float heldLock;
   private static float heldPulse;
   private static boolean timing;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingMillis;
   private static int timingFrames;
   private static final Vector3f point;
   private static final Vector3f axisU;
   private static final Vector3f axisV;
   private static final Quaternionf turn;
   private static final float[][] crystals;

   private TargetEspRenderer() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(TargetEspRenderer::tick);
      AttackEntityCallback.EVENT.register((AttackEntityCallback)(player, world, hand, target, hitResult) -> {
         if (world.isClient()) {
            onAttack(target);
         }

         return ActionResult.PASS;
      });
   }

   @Nullable
   public static LivingEntity target() {
      TargetEspRenderer.Mark mark = current();
      return mark == null ? null : mark.entity;
   }

   @Nullable
   private static TargetEspRenderer.Mark current() {
      for (int index = marks.size() - 1; index >= 0; index--) {
         if (marks.get(index).gone < 0L) {
            return marks.get(index);
         }
      }

      return null;
   }

   private static void onAttack(Entity target) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (ModuleManager.TARGET_ESP.enabled() && client.player != null && target instanceof LivingEntity living && markable(client.player, living)) {
         fighting = living;
         fightAt = System.nanoTime();
      }
   }

   private static void tick(MinecraftClient client) {
      if (client.world != lastLevel) {
         lastLevel = client.world;
         marks.clear();
         fighting = null;
         aimed = null;
      }

      long now = System.nanoTime();

      for (TargetEspRenderer.Mark mark : marks) {
         mark.watch(now);
      }

      ClientPlayerEntity player = client.player;
      if (previewed != null && (previewed.isRemoved() || previewed.getEntityWorld() != client.world)) {
         previewed = null;
      }

      LivingEntity entity = previewed != null ? previewed : (ModuleManager.TARGET_ESP.enabled() && player != null ? choose(client, player) : null);
      TargetEspRenderer.Mark activeMark = current();
      if (activeMark != null && activeMark.entity != entity) {
         activeMark.letGo(now);
      }

      if (entity != null && (activeMark == null || activeMark.entity != entity)) {
         lockOn(entity);
      }
   }

   @Nullable
   private static LivingEntity choose(MinecraftClient client, ClientPlayerEntity player) {
      TargetEsp targetEsp = ModuleManager.TARGET_ESP;
      long now = System.nanoTime();
      long holdNanos = (long)(targetEsp.hold.get() * 1.0E9);
      LivingEntity botTarget = MaceBot.target();
      if (botTarget != null && markable(player, botTarget)) {
         fighting = botTarget;
         fightAt = now;
         return botTarget;
      } else {
         LivingEntity spearTarget = SpearLanceController.target();
         if (spearTarget != null && markable(player, spearTarget)) {
            fighting = spearTarget;
            fightAt = now;
            return spearTarget;
         } else {
            LivingEntity loaderTarget = ClientBridge.silentAuraTarget();
            if (loaderTarget != null && markable(player, loaderTarget)) {
               fighting = loaderTarget;
               fightAt = now;
               return loaderTarget;
            } else {
               if (targetEsp.aim.enabled()) {
                  LivingEntity aimedEntity = aimedAt(client, player);
                  if (aimedEntity == null) {
                     aimed = null;
                  } else if (aimedEntity != aimed) {
                     aimed = aimedEntity;
                     aimedSince = now;
                  }

                  boolean fightHeld = fighting != null && now - fightAt < holdNanos && markable(player, fighting);
                  if (aimed != null && (aimed == fighting || !fightHeld && now - aimedSince >= 300000000L)) {
                     fighting = aimed;
                     fightAt = now;
                  }
               }

               if (fighting != null && (now - fightAt >= holdNanos || !markable(player, fighting))) {
                  fighting = null;
               }

               return fighting;
            }
         }
      }
   }

   private static boolean markable(ClientPlayerEntity player, LivingEntity living) {
      TargetEsp targetEsp = ModuleManager.TARGET_ESP;
      if (living != player
         && living.isAlive()
         && !living.isRemoved()
         && !living.isSpectator()
         && !(living instanceof ArmorStandEntity)
         && !living.isInvisibleTo(player)
         && living.getEntityWorld() == player.getEntityWorld()
         && !(living.squaredDistanceTo(player) > 1024.0)) {
         return living instanceof PlayerLikeEntity ? targetEsp.players.enabled() : targetEsp.mobs.enabled();
      } else {
         return false;
      }
   }

   @Nullable
   private static LivingEntity aimedAt(MinecraftClient client, ClientPlayerEntity player) {
      Entity cameraEntity = client.getCameraEntity();
      if (cameraEntity != null && client.world != null) {
         Vec3d eyePos = cameraEntity.getCameraPosVec(1.0F);
         Vec3d lookVec = cameraEntity.getRotationVec(1.0F);
         Vec3d reachPos = eyePos.add(lookVec.multiply(16.0));
         BlockHitResult raycast = client.world.raycast(new RaycastContext(eyePos, reachPos, ShapeType.COLLIDER, FluidHandling.NONE, cameraEntity));
         double blockDistance = raycast.getType() == Type.MISS ? 256.0 : raycast.getPos().squaredDistanceTo(eyePos);
         Box expand = cameraEntity.getBoundingBox().stretch(lookVec.multiply(16.0)).expand(1.0);
         EntityHitResult entityHitResult = ProjectileUtil.raycast(cameraEntity, eyePos, reachPos, expand, entity -> entity instanceof LivingEntity livingCandidate && markable(player, livingCandidate), blockDistance);
         return entityHitResult != null && entityHitResult.getEntity() instanceof LivingEntity living ? living : null;
      } else {
         return null;
      }
   }

   private static void lockOn(LivingEntity entity) {
      for (TargetEspRenderer.Mark mark : marks) {
         if (mark.entity == entity && mark.gone >= 0L) {
            marks.remove(mark);
            marks.add(mark);
            mark.gone = -1L;
            return;
         }
      }

      if (marks.size() >= 4) {
         marks.removeFirst();
      }

      marks.add(new TargetEspRenderer.Mark(entity, System.nanoTime()));
   }

   public static void clear() {
      long now = System.nanoTime();

      for (TargetEspRenderer.Mark mark : marks) {
         mark.letGo(now);
      }

      fighting = null;
      aimed = null;
      previewed = null;
   }

   public static void preview(@Nullable LivingEntity entity) {
      long now = System.nanoTime();
      if (entity != null) {
         for (TargetEspRenderer.Mark mark : marks) {
            mark.letGo(now);
         }

         if (marks.size() >= 4) {
            marks.removeFirst();
         }

         marks.add(new TargetEspRenderer.Mark(entity, now));
      } else {
         for (TargetEspRenderer.Mark mark : marks) {
            if (mark.entity == previewed) {
               mark.letGo(now);
            }
         }
      }

      previewed = entity;
   }

   public static void previewHit() {
      TargetEspRenderer.Mark mark = current();
      if (mark != null && mark.entity == previewed) {
         mark.hit = System.nanoTime();
      }
   }

   public static void previewKill() {
      TargetEspRenderer.Mark mark = current();
      if (mark != null && mark.entity == previewed) {
         long now = System.nanoTime();
         mark.kill = true;
         mark.hit = now;
         mark.letGo(now);
      }

      previewed = null;
   }

   public static void beginFrame(Camera camera, Matrix4fc matrix4fc, Matrix4fc projection, GpuBufferSlice gpuBufferSlice) {
      framed = !marks.isEmpty();
      if (framed) {
         viewProj.set(projection).mul(matrix4fc);
         viewProj.invert(inverse);
         Vec3d cameraPos = camera.getCameraPos();
         camX = cameraPos.x;
         camY = cameraPos.y;
         camZ = cameraPos.z;
         Vector3fc diagonalPlane = camera.getDiagonalPlane();
         right.set(diagonalPlane).negate();
         up.set(camera.getVerticalPlane());
         partialTick = camera.getLastTickProgress();
         fog = gpuBufferSlice;
      }
   }

   public static void render() {
      boolean wasFramed = framed;
      framed = false;
      MinecraftClient client = MinecraftClient.getInstance();
      long now = System.nanoTime();
      float deltaNow = lastFrame == 0L ? 0.0F : Math.min(0.1F, (float)(now - lastFrame) / 1.0E9F);
      lastFrame = now;
      clock = clock + deltaNow * ModuleManager.TARGET_ESP.speed.get();
      marks.removeIf(mark -> mark.gone >= 0L && (float)(now - mark.gone) / 1.0E9F >= mark.fade());
      if (wasFramed && client.world != null && !marks.isEmpty() && !client.options.hudHidden) {
         RenderPipeline pipeline = PIPELINES[style()];
         if (RenderSystem.getDevice().precompilePipeline(pipeline).isValid()) {
            try {
               draw(client, pipeline, now, deltaNow);
            } catch (Throwable error) {
               String errorText = error.toString();
               if (!errorText.equals(lastError)) {
                  lastError = errorText;
                  KothBase.LOGGER.error("KOTH target ESP failed", error);
               }
            }
         }
      }
   }

   private static void draw(MinecraftClient client, RenderPipeline pipeline, long now, float deltaNow) {
      Framebuffer framebuffer = client.getFramebuffer();
      GpuTextureView colorView = framebuffer.getColorAttachmentView();
      GpuTextureView depthView = framebuffer.getDepthAttachmentView();
      if (colorView != null && depthView != null && fog != null) {
         TargetEsp targetEsp = ModuleManager.TARGET_ESP;
         Palette resolve = Palette.resolve(targetEsp.palette.get(), targetEsp.color.argb());
         int styleIndex = style();
         float elapsed = (float)((frozen >= 0.0 ? frozen : clock) % 3600.0);
         if (uniforms == null) {
            uniforms = RenderSystem.getDevice().createBuffer(() -> "KOTH target ESP", 136, 1248L);
            staging = MemoryUtil.memAlloc(1248);
         }

         Std140Builder putVec = Std140Builder.intoBuffer(staging.clear())
            .putMat4f(viewProj)
            .putMat4f(inverse)
            .putVec4(framebuffer.textureWidth, framebuffer.textureHeight, marks.size(), elapsed)
            .putVec4(right.x, right.y, right.z, targetEsp.walls.enabled() ? 0.32F : 0.0F)
            .putVec4(up.x, up.y, up.z, 0.0F)
            .putVec4(channel(resolve.first, 16), channel(resolve.first, 8), channel(resolve.first, 0), 0.0F)
            .putVec4(channel(resolve.second, 16), channel(resolve.second, 8), channel(resolve.second, 0), 0.0F)
            .putVec4(channel(resolve.accent, 16), channel(resolve.accent, 8), channel(resolve.accent, 0), 0.0F);
         double drawFrozen = frozen >= 0.0 ? frozen : clock;

         for (int i = 0; i < 4; i++) {
            Arrays.fill(block, 0.0F);
            if (i < marks.size()) {
               TargetEspRenderer.Mark mark = marks.get(i);
               mark.follow(partialTick, deltaNow);
               write(mark, styleIndex, targetEsp, now, drawFrozen);
            }

            for (int j = 0; j < 16; j++) {
               putVec.putVec4(block[j * 4], block[j * 4 + 1], block[j * 4 + 2], block[j * 4 + 3]);
            }
         }

         CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
         commandEncoder.writeToBuffer(uniforms.slice(), putVec.get());
         GpuQuery gpuQuery = timing ? beginTiming(commandEncoder) : null;

         try {
            RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH target ESP", colorView, OptionalInt.empty());

            try {
               renderPass.setPipeline(pipeline);
               RenderSystem.bindDefaultUniforms(renderPass);
               renderPass.setUniform("Fog", fog);
               renderPass.setUniform("KothTargetEsp", uniforms);
               renderPass.bindTexture("DepthSampler", depthView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
               renderPass.draw(0, marks.size() * VERTICES[styleIndex]);
            } catch (Throwable closeFailure) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable suppressedFailure) {
                     closeFailure.addSuppressed(suppressedFailure);
                  }
               }

               throw closeFailure;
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

   private static void write(TargetEspRenderer.Mark mark, int styleIndex, TargetEsp targetEsp, long now, double frozen) {
      float age = (float)(now - mark.born) / 1.0E9F;
      float lock = heldLock >= 0.0F ? heldLock : Math.min(1.0F, age / 0.45F);
      float fade = mark.gone < 0L ? 0.0F : Math.min(1.0F, (float)(now - mark.gone) / 1.0E9F / mark.fade());
      float hit = targetEsp.hits.enabled() && mark.hit >= 0L ? (float)Math.exp((float)(-(now - mark.hit)) / 1.0E9F / 0.14F) : 0.0F;
      if (heldPulse >= 0.0F) {
         hit = heldPulse;
      }

      float appear = ClientBridge.espShapesSmoothstep(0.0F, 0.55F, lock) * (1.0F - ClientBridge.espShapesSmoothstep(0.0F, 1.0F, fade));
      float size = targetEsp.size.floatValue();
      float glow = targetEsp.glow.floatValue();
      float radius = mark.radius * size;
      float height = mark.height;
      float halfHeight = height * 0.5F;
      float angle = (float)((frozen + mark.seed * 37.0) % 3600.0);
      float dx = (float)(mark.x - camX);
      float dy = (float)(mark.y + halfHeight - camY);
      float dz = (float)(mark.z - camZ);
      put(0, dx, dy, dz, radius);
      put(1, halfHeight, appear, hit, glow);
      put(2, lock, fade, mark.seed, size);
      float killScale = 1.0F + (mark.kill ? 0.42F : 0.16F) * ClientBridge.espShapesEaseOut(fade);
      float scale = killScale + 0.035F * hit;
      String text = STYLES[styleIndex];
      switch (text) {
         case "Square":
            float sqEase = 1.0F - ClientBridge.espShapesEaseOut(lock);
            float sqWave = ClientBridge.espShapesEaseOutBack(lock);
            float sqLen = ClientBridge.espShapesSquareSize(height) * size * ClientBridge.espShapesSquareBreath(angle) * (1.0F + 1.1F * (1.0F - sqWave)) * killScale * (1.0F - 0.12F * hit);
            put(0, dx, dy + height * 0.06F, dz, radius);
            put(3, ClientBridge.espShapesSquareTurn(angle) - sqEase * (float) (Math.PI * 2) * 0.25F, ClientBridge.espShapesSquareInnerTurn(angle) + sqEase * 1.4F, ClientBridge.espShapesSquareInner(angle), sqLen);
            put(4, angle * 0.06F % 1.0F, ClientBridge.espShapesSquareCorners(angle), 0.0F, 0.0F);
            break;
         case "Helix":
            float helixEase = 1.0F - ClientBridge.espShapesEaseOut(lock);
            float helixRadius = ClientBridge.espShapesHelixRadius(radius) * (1.0F + 0.55F * helixEase) * scale;
            float helixAngle = angle / 3.2F * (float) (Math.PI * 2) + helixEase * helixEase * 2.2F;
            float helixFade = ClientBridge.espShapesEaseOut(Math.min(1.0F, lock * 1.2F));
            float helixPhase = angle / 1.7F % 1.0F;
            put(3, wrap(helixAngle), helixFade, helixPhase, helixRadius);
            put(4, 0.022F * (float)Math.sqrt(size), 0.13F * size, -halfHeight + height * 0.02F, height * 1.04F);
            put(5, flash(hit) / 0.3F, angle * 0.05F % 1.0F, 0.0F, 0.0F);
            break;
         case "Focus":
            float focusRadius = ClientBridge.espShapesFocusMargin(mark.radius) * size;
            float focusScale = ClientBridge.espShapesFocusSnap(lock) * ClientBridge.espShapesFocusBreath(angle) * killScale * (1.0F - 0.07F * hit);
            float focusX = (mark.radius + focusRadius) * focusScale;
            float focusY = (halfHeight + focusRadius * 0.62F) * focusScale;
            put(0, dx, dy + focusRadius * 0.15F, dz, mark.radius);
            put(3, focusX, focusY, Math.min(focusX, focusY) * 0.42F * ClientBridge.espShapesFocusArms(angle), Math.min(0.08F, Math.min(focusX, focusY) * 0.13F));
            put(4, angle * 0.05F % 1.0F, 0.022F * (float)Math.sqrt(size), 0.16F * size, 0.0F);
            break;
         case "Pulse":
            writePulse(mark, dx, dy, dz, height, lock, hit, killScale, size, angle);
            break;
         case "Sparkles":
            writeSparkles(mark, dx, dy, dz, radius, halfHeight, height, lock, hit, killScale, size, angle);
            break;
         case "Ghosts":
            float ghostEase = 1.0F - ClientBridge.espShapesEaseOut(lock);
            float ghostRadius = ClientBridge.espShapesGhostRadius(radius) * (1.0F + 1.1F * ghostEase) * scale;
            float ghostAngle = angle / 1.3F * (float) (Math.PI * 2) + ghostEase * ghostEase * 2.4F;
            float ghostPhase = angle / 11.0F * (float) (Math.PI * 2);
            put(3, wrap(ghostAngle), wrap(ghostPhase), 3.1F * (0.35F + 0.65F * ClientBridge.espShapesEaseOut(lock)), 0.6F);
            put(4, 0.3F * size * (1.0F + 0.25F * hit), 0.17F * size, ghostRadius, height * 0.06F);
            break;
         case "Circle":
            float circleRadius = ClientBridge.espShapesCircleRadius(radius) * (1.0F + 0.7F * (1.0F - ClientBridge.espShapesEaseOut(lock))) * scale;
            float circleAngle = angle / 2.6F * (float) (Math.PI * 2) + mark.seed * (float) (Math.PI * 2);
            float startCircleY = -halfHeight + height * ClientBridge.espShapesCircleHeight(circleAngle);
            float endCircleY = -halfHeight + height * ClientBridge.espShapesCircleHeight(circleAngle - 0.7F);
            put(0, dx, dy, dz, circleRadius);
            put(3, startCircleY, endCircleY, 0.019F * (float)Math.sqrt(size), 0.2F * size);
            put(4, angle * 0.05F % 1.0F, 0.6F, 0.0F, 0.0F);
            break;
         case "Marker":
            float markerEase = ClientBridge.espShapesEaseOutBack(lock);
            float markerRadius = ClientBridge.espShapesMarkerSize(height) * size * (1.0F + 1.0F * (1.0F - markerEase) + 0.1F * ClientBridge.espShapesEaseOut(fade) - 0.06F * hit);
            float markerAngle = angle * 0.42F * (float) (Math.PI * 2) - (1.0F - ClientBridge.espShapesEaseOut(lock)) * 2.2F;
            float writeMarkerAngle = angle * -0.06F * (float) (Math.PI * 2) + (1.0F - ClientBridge.espShapesEaseOut(lock)) * 1.2F;
            float markerPulse = 0.5F + 0.5F * (float)Math.sin(angle / 1.9F * (float) (Math.PI * 2));
            put(0, dx, dy + height * 0.06F, dz, radius);
            put(3, wrap(markerAngle), wrap(writeMarkerAngle), markerPulse, markerRadius);
            break;
         case "Crystals":
            writeCrystals(mark, dx, dy, dz, radius, halfHeight, lock, fade, hit, size, angle);
            break;
         default:
            float orbitEase = 1.0F - ClientBridge.espShapesEaseOut(lock);
            float orbitRadius = ClientBridge.espShapesOrbitRadius(radius) * (1.0F - 0.35F * orbitEase) * scale;
            float dirX = -dx;
            float dirZ = -dz;
            float dirLen = (float)Math.sqrt(dirX * dirX + dirZ * dirZ);
            if (dirLen < 1.0E-4F) {
               dirX = 0.0F;
               dirZ = 1.0F;
            } else {
               dirX /= dirLen;
               dirZ /= dirLen;
            }

            ClientBridge.espShapesOrbitAxes(dirX, dirZ, angle, axisU, axisV);
            float orbitAngle = angle / 2.2F * (float) (Math.PI * 2) + orbitEase * orbitEase * 3.0F;
            put(0, dx, dy + height * 0.04F, dz, radius);
            put(3, axisU.x, axisU.y, axisU.z, orbitRadius);
            put(4, axisV.x, axisV.y, axisV.z, wrap(orbitAngle));
            put(5, 2.4F, 0.045F * size, 0.2F * size, angle * 0.04F % 1.0F);
            put(6, 0.26F * size * (1.0F + 0.3F * hit), angle, 0.0F, 0.0F);
      }
   }

   private static void writeCrystals(
      TargetEspRenderer.Mark mark, float dx, float dy, float dz, float radius, float halfHeight, float lock, float fade, float hit, float size, float angle
   ) {
      float crystalEase = 1.0F - ClientBridge.espShapesEaseOut(lock);
      float crystalRadius = ClientBridge.espShapesCrystalRadius(radius) * (1.0F + 0.9F * crystalEase + 0.2F * ClientBridge.espShapesEaseOut(fade) + 0.06F * hit);

      for (int i = 0; i < 4; i++) {
         float progress = Math.clamp((lock - i * 0.08F) / 0.68F, 0.0F, 1.0F);
         float crystalSize = ClientBridge.espShapesEaseOutBack(progress) * (1.0F + 0.12F * hit) * size;
         ClientBridge.espShapesCrystal(i, angle + crystalEase * crystalEase * 1.6F, crystalRadius, halfHeight, turn, point);
         float[] crystal = crystals[i];
         crystal[0] = dx + point.x;
         crystal[1] = dy + point.y;
         crystal[2] = dz + point.z;
         crystal[3] = crystalSize;
         crystal[4] = turn.x;
         crystal[5] = turn.y;
         crystal[6] = turn.z;
         crystal[7] = turn.w;
         crystal[8] = i;
      }

      Arrays.sort(
         crystals,
         (a, values) -> Float.compare(
            values[0] * values[0] + values[1] * values[1] + values[2] * values[2], a[0] * a[0] + a[1] * a[1] + a[2] * a[2]
         )
      );

      for (int i = 0; i < 4; i++) {
         float[] crystal = crystals[i];
         put(3 + i * 2, crystal[0], crystal[1], crystal[2], crystal[3]);
         put(4 + i * 2, crystal[4], crystal[5], crystal[6], crystal[7]);
      }

      put(11, crystals[0][8], crystals[1][8], crystals[2][8], crystals[3][8]);
      put(12, angle, 0.0F, 0.0F, 0.0F);
   }

   private static void writePulse(
      TargetEspRenderer.Mark mark, float dx, float dy, float dz, float height, float lock, float hit, float killScale, float size, float angle
   ) {
      float pulseRadius = ClientBridge.espShapesPulseReach(height) * size * (0.4F + 0.6F * ClientBridge.espShapesEaseOut(lock)) * killScale;
      float pulseIndex = (float)Math.floor(angle / 1.35F);

      for (int i = 0; i < 4; i++) {
         float spark = ClientBridge.espShapesPulseAge(i, angle);
         block[12 + i] = ClientBridge.espShapesPulseSpread(spark) * pulseRadius;
         block[16 + i] = ClientBridge.espShapesPulseFade(spark) * ((i & 1) == 1 ? 0.6F : 1.0F);
         block[20 + i] = ((pulseIndex - (i >> 1)) * 0.37F + (i & 1) * 0.5F) % 1.0F;
      }

      float flashValue = flash(hit);
      put(0, dx, dy + height * 0.12F, dz, mark.radius * size);
      put(6, ClientBridge.espShapesPulseSpread(flashValue / 0.8F) * pulseRadius * 1.15F, flashValue < 0.0F ? 0.0F : ClientBridge.espShapesPulseFade(flashValue / 0.8F) * 1.3F, ClientBridge.espShapesPulseHeart(height) * size, Math.max(ClientBridge.espShapesPulseSwell(angle), hit));
      put(7, angle * 0.04F % 1.0F, 0.0F, 0.0F, 0.0F);
   }

   private static void writeSparkles(
      TargetEspRenderer.Mark mark,
      float dx,
      float dy,
      float dz,
      float radius,
      float halfHeight,
      float height,
      float lock,
      float hit,
      float killScale,
      float size,
      float angle
   ) {
      float sparkleEase = 1.0F - ClientBridge.espShapesEaseOut(lock);
      float sparkleRadius = ClientBridge.espShapesSparkleRadius(radius) * (1.0F + 0.8F * sparkleEase) * killScale * (1.0F + 0.08F * hit);

      for (int i = 0; i < 12; i++) {
         float progress = Math.clamp((lock - i * 0.03F) / 0.6F, 0.0F, 1.0F);
         float sparkle = ClientBridge.espShapesSparkle(i, angle, mark.seed, sparkleRadius, height, point) * ClientBridge.espShapesEaseOutBack(progress) * (1.0F + 0.35F * hit);
         put(3 + i, dx + point.x, dy - halfHeight + point.y, dz + point.z, sparkle * 0.16F * size);
      }

      put(15, angle, 0.0F, 0.0F, 0.0F);
   }

   private static float flash(float strength) {
      return strength > 0.002F ? -0.14F * (float)Math.log(strength) : -1.0F;
   }

   private static int style() {
      return Math.max(0, Arrays.asList(STYLES).indexOf(ModuleManager.TARGET_ESP.style.get()));
   }

   private static void put(int index, float x, float y, float z, float w) {
      block[index * 4] = x;
      block[index * 4 + 1] = y;
      block[index * 4 + 2] = z;
      block[index * 4 + 3] = w;
   }

   private static float wrap(float dividend) {
      return MathHelper.floorMod(dividend, (float) (Math.PI * 2));
   }

   private static float channel(int color, int shift) {
      return (color >>> shift & 0xFF) / 255.0F;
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
         if (++timingFrames == 240) {
            KothBase.LOGGER
               .info(
                  "KOTH target ESP: {} ms GPU per frame ({} marks, {})",
                  new Object[]{String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames), marks.size(), ModuleManager.TARGET_ESP.style.get()}
               );
            timingMillis = 0.0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      MinecraftClient client = MinecraftClient.getInstance();
      String subcommand = split[0];
      switch (subcommand) {
         case "mark":
            ClientPlayerEntity player = client.player;
            if (player == null || client.world == null) {
               return;
            }

            LivingEntity devLiving = client.targetedEntity instanceof LivingEntity targeted && markable(player, targeted) ? targeted : null;
            if (devLiving == null) {
               double nearest = Double.MAX_VALUE;

               for (Entity entity : client.world.getEntities()) {
                  if (entity instanceof LivingEntity living && markable(player, living) && living.squaredDistanceTo(player) < nearest) {
                     nearest = living.squaredDistanceTo(player);
                     devLiving = living;
                  }
               }
            }

            if (devLiving != null) {
               fighting = devLiving;
               fightAt = System.nanoTime() + 3600000000000L;
            }

            KothBase.LOGGER.info("Target ESP: marking {}", devLiving);
            break;
         case "hit":
            TargetEspRenderer.Mark mark = current();
            if (mark != null) {
               mark.hit = System.nanoTime();
            }
            break;
         case "release":
            fighting = null;
            fightAt = 0L;
            break;
         case "freeze":
            frozen = split.length > 1 ? Double.parseDouble(split[1]) : 1.0;
            break;
         case "unfreeze":
            frozen = -1.0;
            break;
         case "lock":
            heldLock = split.length > 1 ? Float.parseFloat(split[1]) : -1.0F;
            break;
         case "pulse":
            heldPulse = split.length > 1 ? Float.parseFloat(split[1]) : -1.0F;
            break;
         case "timing":
            timing = split.length < 2 || Boolean.parseBoolean(split[1]);
            timingMillis = 0.0;
            timingFrames = 0;
            break;
         default:
            KothBase.LOGGER.info("Target ESP: {} marks, current {}, frozen at {}", new Object[]{marks.size(), target(), frozen});
      }
   }

   static {
      for (int i = 0; i < STYLES.length; i++) {
         String styleName = STYLES[i].toLowerCase(Locale.ROOT);
         PIPELINES[i] = RenderPipeline.builder(new Snippet[0])
            .withLocation(KothBase.id("pipeline/target_esp_" + styleName))
            .withVertexShader(KothBase.id("core/target_esp_" + styleName))
            .withFragmentShader(KothBase.id("core/target_esp_" + styleName))
            .withUniform("Fog", UniformType.UNIFORM_BUFFER)
            .withUniform("KothTargetEsp", UniformType.UNIFORM_BUFFER)
            .withSampler("DepthSampler")
            .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withCull(false)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .build();
      }

      marks = new ArrayList<>();
      viewProj = new Matrix4f();
      inverse = new Matrix4f();
      right = new Vector3f();
      up = new Vector3f();
      block = new float[64];
      frozen = -1.0;
      heldLock = -1.0F;
      heldPulse = -1.0F;
      point = new Vector3f();
      axisU = new Vector3f();
      axisV = new Vector3f();
      turn = new Quaternionf();
      crystals = new float[4][9];
   }

   private static final class Mark {
      final LivingEntity entity;
      final long born;
      final float seed;
      long gone = -1L;
      long hit = -1L;
      boolean kill;
      int hurtTime;
      double x;
      double y;
      double z;
      float radius;
      float height;
      private boolean sized;

      Mark(LivingEntity entity, long born) {
         this.entity = entity;
         this.born = born;
         this.seed = entity.getId() * 0.618034F % 1.0F;
         this.hurtTime = entity.hurtTime;
         this.follow(1.0F, 0.0F);
      }

      void letGo(long now) {
         if (this.gone < 0L) {
            this.gone = now;
         }
      }

      float fade() {
         return this.kill ? 0.6F : 0.36F;
      }

      void watch(long now) {
         int hurt = this.entity.hurtTime;
         if (hurt > this.hurtTime && this.gone < 0L) {
            this.hit = now;
         }

         this.hurtTime = hurt;
         if (this.gone < 0L && this.entity.isDead()) {
            this.kill = true;
            this.hit = now;
            this.letGo(now);
         }
      }

      void follow(float tickDelta, float deltaSeconds) {
         if (!this.entity.isRemoved()) {
            this.x = MathHelper.lerp(tickDelta, this.entity.lastRenderX, this.entity.getX());
            this.y = MathHelper.lerp(tickDelta, this.entity.lastRenderY, this.entity.getY());
            this.z = MathHelper.lerp(tickDelta, this.entity.lastRenderZ, this.entity.getZ());
            Box boundingBox = this.entity.getBoundingBox();
            float halfWidth = (float)Math.max(boundingBox.getLengthX(), boundingBox.getLengthZ()) * 0.5F;
            float boxHeight = (float)boundingBox.getLengthY();
            if (!this.sized) {
               this.sized = true;
               this.radius = halfWidth;
               this.height = boxHeight;
            } else {
               float smoothing = 1.0F - (float)Math.exp(-deltaSeconds / 0.08F);
               this.radius = this.radius + (halfWidth - this.radius) * smoothing;
               this.height = this.height + (boxHeight - this.height) * smoothing;
            }
         }
      }
   }
}
