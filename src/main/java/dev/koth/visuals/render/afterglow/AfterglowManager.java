package dev.koth.visuals.render.afterglow;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.mixin.LivingEntityRendererInvokerMixin;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.render.RenderPipelines;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2FloatMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.EntityRenderState.ShadowPiece;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.CreakingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Vector3f;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.render.AfterglowModule;
public final class AfterglowManager {
   private static final RenderStateDataKey<EntityDissolve> DISSOLVE = RenderStateDataKey.create(() -> "kothgfx:afterglow");
   private static final float DURATION = 1.45F;
   private static final float DISSOLVE_START = 0.08F;
   private static final float EDGE = 0.05F;
   private static final float DENSITY = 5.0F;
   private static final float MIN_MOTES = 14.0F;
   private static final float MAX_MOTES = 200.0F;
   private static final float YOURS_WINDOW = 8.0F;
   private static final float PREVIEW_GONE = 0.55F;
   private static final float PREVIEW_BACK = 1.0F;
   private static final Int2ObjectOpenHashMap<EntityDissolve> DISSOLVES = new Int2ObjectOpenHashMap();
   private static final Int2FloatOpenHashMap HITS = new Int2FloatOpenHashMap();
   private static final MoteRenderer MOTES = new MoteRenderer();
   private static final Random RANDOM = Random.create();
   private static final Vector3f POINT = new Vector3f();
   private static long lastNanos;
   private static float time;
   @Nullable
   private static ClientWorld lastLevel;
   private static float freeze = -1.0F;
   private static boolean timing;
   private static double timingCpu;
   private static int timingFrames;
   private static final float[] palette = new float[9];
   private static final float[] paletteTarget = new float[9];
   private static float glow;
   private static boolean settled;
   private static float packedFirst;
   private static float packedSecond;
   private static float packedAccent;

   private AfterglowManager() {
   }

   public static void beginFrame() {
      if (!false) {
         long now = System.nanoTime();
         boolean recent = lastNanos != 0L && now - lastNanos < 500000000L;
         float deltaNow = recent ? Math.min((float)(now - lastNanos) / 1.0E9F, 0.1F) : 0.0F;
         lastNanos = now;
         time += deltaNow;
         MinecraftClient client = MinecraftClient.getInstance();
         AfterglowModule afterglowModule = ModuleManager.AFTERGLOW;
         if (client.world != lastLevel) {
            lastLevel = client.world;
            DISSOLVES.clear();
            HITS.clear();
            MOTES.clear();
         }

         if (!afterglowModule.enabled()) {
            DISSOLVES.clear();
            settled = false;
         } else {
            ease(afterglowModule, deltaNow);
         }

         ObjectIterator dissolveIterator = DISSOLVES.values().iterator();

         while (dissolveIterator.hasNext()) {
            EntityDissolve entityDissolve = (EntityDissolve)dissolveIterator.next();
            if (!entityDissolve.ghost) {
               LivingEntity entity = entityDissolve.entity;
               if (entity.isRemoved()) {
                  if (entityDissolve.state == null || entityDissolve.finished() || entity == client.player) {
                     dissolveIterator.remove();
                     continue;
                  }

                  entityDissolve.ghost = true;
               } else if (!entity.isDead() && !entityDissolve.preview) {
                  dissolveIterator.remove();
                  continue;
               }
            }

            advance(entityDissolve, afterglowModule, deltaNow);
            if (entityDissolve.preview && entityDissolve.age >= entityDissolve.duration + 0.55F + 1.0F) {
               dissolveIterator.remove();
            } else if (entityDissolve.ghost && entityDissolve.finished()) {
               if (KothBase.DEV) {
                  KothBase.LOGGER
                     .info(
                        "KOTH afterglow: {} dissolved ({} quads, {} square blocks, height {}, {} motes)",
                        new Object[]{
                           entityDissolve.entity.getType().getUntranslatedName(),
                           entityDissolve.quadCount,
                           String.format(Locale.ROOT, "%.2f", entityDissolve.area),
                           String.format(Locale.ROOT, "%.2f", entityDissolve.height),
                           entityDissolve.released
                        }
                     );
               }

               dissolveIterator.remove();
            }
         }

         MOTES.update(deltaNow, time);
         ObjectIterator hitIterator = HITS.int2FloatEntrySet().iterator();

         while (hitIterator.hasNext()) {
            if (time - ((Entry)hitIterator.next()).getFloatValue() > 8.0F) {
               hitIterator.remove();
            }
         }

         if (timing && (!DISSOLVES.isEmpty() || MOTES.count > 0)) {
            timingCpu = timingCpu + (System.nanoTime() - now) / 1000000.0;
            if (++timingFrames == 120) {
               KothBase.LOGGER
                  .info(
                     "KOTH afterglow: {} ms CPU per frame ({} dissolving, {} motes)",
                     new Object[]{String.format(Locale.ROOT, "%.3f", timingCpu / timingFrames), DISSOLVES.size(), MOTES.count}
                  );
               timingCpu = 0.0;
               timingFrames = 0;
            }
         }
      }
   }

   private static void advance(EntityDissolve entityDissolve, AfterglowModule afterglowModule, float deltaNow) {
      entityDissolve.age = freeze >= 0.0F ? freeze * entityDissolve.duration : entityDissolve.age + deltaNow;
      float progress = Math.clamp(entityDissolve.age / entityDissolve.duration, 0.0F, 1.0F);
      if (entityDissolve.preview && entityDissolve.age > entityDissolve.duration + 0.55F) {
         float fade = Math.clamp((entityDissolve.age - entityDissolve.duration - 0.55F) / 1.0F, 0.0F, 1.0F);
         float eased = 1.0F - fade * fade * (3.0F - 2.0F * fade);
         entityDissolve.progress = Math.min(eased, 0.999F);
         entityDissolve.front = front(eased);
         entityDissolve.charge = smoothstep(0.0F, 0.3F, eased);
         entityDissolve.flash = 0.6F * flash(eased);
      } else {
         entityDissolve.progress = progress;
         entityDissolve.front = front(progress);
         entityDissolve.charge = smoothstep(0.0F, 0.14F, progress);
         entityDissolve.flash = flash(progress);
         release(entityDissolve, afterglowModule, deltaNow);
      }
   }

   private static float front(float progress) {
      float curve = Math.clamp((progress - 0.08F) / 0.92F, 0.0F, 1.0F);
      curve = curve * curve * (3.0F - 2.0F * curve);
      return -0.05F + 1.051F * curve;
   }

   private static float flash(float progress) {
      float clamped = Math.clamp(progress / 0.2F, 0.0F, 1.0F);
      float wave = MathHelper.sin(clamped * (float) Math.PI);
      return wave * wave * (1.0F - 0.4F * clamped);
   }

   private static void ease(AfterglowModule afterglowModule, float deltaNow) {
      Palette resolved = Palette.resolve(afterglowModule.palette.get(), afterglowModule.color.argb());
      set(paletteTarget, 0, resolved.first);
      set(paletteTarget, 3, resolved.second);
      set(paletteTarget, 6, resolved.accent);
      float blend = settled ? 1.0F - (float)Math.exp(-deltaNow * 3.5) : 1.0F;

      for (int i = 0; i < palette.length; i++) {
         palette[i] = palette[i] + (paletteTarget[i] - palette[i]) * blend;
      }

      glow = glow + (afterglowModule.glow.floatValue() - glow) * blend;
      settled = true;
      packedFirst = pack(palette, 0);
      packedSecond = pack(palette, 3);
      packedAccent = pack(palette, 6);
   }

   private static void release(EntityDissolve entityDissolve, AfterglowModule afterglowModule, float deltaNow) {
      if (entityDissolve.quadCount != 0) {
         float[] sparks = entityDissolve.sparks;
         if (sparks == null) {
            float moteCount = Math.clamp(entityDissolve.area * 5.0F, 14.0F, 200.0F) * afterglowModule.amount.floatValue();
            entityDissolve.plan(Math.round(moteCount), RANDOM);
            sparks = entityDissolve.sparks;
         }

         if (sparks != null && entityDissolve.sparkCount != 0) {
            float flashBoost = 1.0F + 0.6F * entityDissolve.flash;
            if (freeze >= 0.0F) {
               for (int remaining = Math.round(entityDissolve.sparkCount * deltaNow / entityDissolve.duration * (1.0F + RANDOM.nextFloat())); remaining > 0; remaining--) {
                  int sparkIndex = RANDOM.nextInt(entityDissolve.sparkCount);
                  if (Math.abs(sparks[sparkIndex * 4 + 3] - entityDissolve.front) < 0.12F) {
                     spark(entityDissolve, sparks, sparkIndex, flashBoost);
                  }
               }
            } else {
               while (entityDissolve.released < entityDissolve.sparkCount && sparks[entityDissolve.released * 4 + 3] <= entityDissolve.front) {
                  spark(entityDissolve, sparks, entityDissolve.released++, flashBoost);
               }
            }
         }
      }
   }

   private static void spark(EntityDissolve entityDissolve, float[] sparks, int sparkIndex, float flashBoost) {
      int quadIndex = (int)sparks[sparkIndex * 4];
      if (quadIndex < entityDissolve.quadCount) {
         entityDissolve.point(quadIndex, sparks[sparkIndex * 4 + 1], sparks[sparkIndex * 4 + 2], POINT);
         double worldX = entityDissolve.feetX + POINT.x;
         double worldY = entityDissolve.feetY + POINT.y;
         double worldZ = entityDissolve.feetZ + POINT.z;
         float normalX = entityDissolve.normal(quadIndex, 0);
         float normalY = entityDissolve.normal(quadIndex, 1);
         float normalZ = entityDissolve.normal(quadIndex, 2);
         MOTES.emit(entityDissolve.style, worldX, worldY, worldZ, normalX, normalY, normalZ, flashBoost);
         if (RANDOM.nextBoolean()) {
            MOTES.emit(MoteStyle.BLOOM, worldX, worldY, worldZ, normalX, normalY, normalZ, 1.0F);
         }
      }
   }

   public static void addPass(FrameGraphBuilder frameGraphBuilder, DefaultFramebufferSet framebufferSet, GpuBufferSlice shaderFog) {
      if (!false) {
         if (MOTES.count > 0) {
            MOTES.addPass(frameGraphBuilder, framebufferSet, shaderFog, palette, glow, time);
         }
      }
   }

   public static void extract(Entity entity, EntityRenderState state) {
      AfterglowModule afterglowModule = ModuleManager.AFTERGLOW;
      if (afterglowModule.enabled() && entity instanceof LivingEntity living && state instanceof LivingEntityRenderState livingEntityRenderState) {
         EntityDissolve entityDissolve = DISSOLVES.get(living.getId());
         if (entityDissolve == null || entityDissolve.entity != living) {
            if (!living.isDead() || !takes(living, afterglowModule) || !ready()) {
               return;
            }

            entityDissolve = new EntityDissolve(living, (living.getId() * 625341585 ^ 1597334677) & 16777215, MoteStyle.byName(afterglowModule.style.get()));
            entityDissolve.duration = 1.45F / afterglowModule.speed.floatValue();
            DISSOLVES.put(living.getId(), entityDissolve);
            advance(entityDissolve, afterglowModule, 0.0F);
         }

         entityDissolve.state = state;
         entityDissolve.feetX = state.x;
         entityDissolve.feetY = state.y;
         entityDissolve.feetZ = state.z;
         if (entityDissolve.quadCount == 0) {
            entityDissolve.bottom = 0.0F;
            entityDissolve.height = Math.max(state.height, 0.2F);
         }

         entityDissolve.yaw = (180.0F - livingEntityRenderState.bodyYaw) * (float) (Math.PI / 180.0);
         if (entityDissolve.preview) {
            livingEntityRenderState.deathTime = entityDissolve.age <= entityDissolve.duration + 0.55F ? entityDissolve.age * 20.0F : 0.0F;
         }

         if (afterglowModule.fall.enabled()) {
            float fallFactor = Math.min(1.0F, MathHelper.sqrt(Math.max(0.0F, (livingEntityRenderState.deathTime - 1.0F) / 20.0F * 1.6F)));
            entityDissolve.flip = fallFactor * flipDegrees(living) * (float) (Math.PI / 180.0);
         } else {
            livingEntityRenderState.deathTime = 0.0F;
            entityDissolve.flip = 0.0F;
         }

         livingEntityRenderState.hurt = false;
         state.onFire = false;
         ((FabricRenderState) state).setData(DISSOLVE, entityDissolve);
      }
   }

   public static boolean beginSubmit(EntityRenderState state, double x, double y, double z) {
      EntityDissolve entityDissolve = ((FabricRenderState) state).getData(DISSOLVE);
      if (entityDissolve == null) {
         return false;
      } else if (entityDissolve.finished()) {
         return true;
      } else {
         entityDissolve.originX = (float)x;
         entityDissolve.originY = (float)y;
         entityDissolve.originZ = (float)z;
         return false;
      }
   }

   public static boolean dissolving(EntityRenderState returnValue) {
      return ((FabricRenderState) returnValue).getData(DISSOLVE) != null;
   }

   public static OrderedRenderCommandQueue collector(EntityRenderState state, OrderedRenderCommandQueue queue) {
      EntityDissolve dissolve = ((FabricRenderState) state).getData(DISSOLVE);
      return (dissolve == null ? queue : new DissolveBufferSource(queue, queue, dissolve));
   }

   public static List<ShadowPiece> shadow(EntityRenderState state, List<ShadowPiece> shadowPieces) {
      EntityDissolve entityDissolve = ((FabricRenderState) state).getData(DISSOLVE);
      return entityDissolve == null ? shadowPieces : entityDissolve.shadow(shadowPieces);
   }

   public static void submitGhosts(EntityRenderManager entityRenderManager, WorldRenderState worldRenderState, MatrixStack matrices, OrderedRenderCommandQueue queue) {
      if (!DISSOLVES.isEmpty()) {
         Vec3d pos = worldRenderState.cameraRenderState.pos;
         ObjectIterator iterator = DISSOLVES.values().iterator();

         while (iterator.hasNext()) {
            EntityDissolve entityDissolve = (EntityDissolve)iterator.next();
            EntityRenderState state = entityDissolve.state;
            if (entityDissolve.ghost && state != null && !entityDissolve.finished()) {
               state.outlineColor = 0;
               entityRenderManager.render(state, worldRenderState.cameraRenderState, state.x - pos.x, state.y - pos.y, state.z - pos.z, matrices, queue);
            }
         }
      }
   }

   public static boolean hidesPoof(LivingEntity living) {
      return ModuleManager.AFTERGLOW.enabled() && DISSOLVES.containsKey(living.getId());
   }

   public static boolean preview(LivingEntity entity) {
      AfterglowModule afterglowModule = ModuleManager.AFTERGLOW;
      if (!ready()) {
         return false;
      } else {
         EntityDissolve entityDissolve = new EntityDissolve(
            entity, (entity.getId() * 625341585 ^ 1597334677 ^ RANDOM.nextInt(65536)) & 16777215, MoteStyle.byName(afterglowModule.style.get())
         );
         entityDissolve.duration = 1.45F / afterglowModule.speed.floatValue();
         entityDissolve.preview = true;
         DISSOLVES.put(entity.getId(), entityDissolve);
         advance(entityDissolve, afterglowModule, 0.0F);
         return true;
      }
   }

   public static boolean previewReady() {
      return ready();
   }

   public static float previewLength() {
      return 1.45F / ModuleManager.AFTERGLOW.speed.floatValue() + 0.55F + 1.0F;
   }

   public static float previewGone() {
      return 1.45F / ModuleManager.AFTERGLOW.speed.floatValue() + 0.55F;
   }

   public static void previewEnd(LivingEntity living) {
      EntityDissolve entityDissolve = DISSOLVES.get(living.getId());
      if (entityDissolve != null && entityDissolve.preview) {
         DISSOLVES.remove(living.getId());
      }
   }

   public static void onDamage(@Nullable Entity entityById, int entityId) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (entityById != null && client.player != null && entityId == client.player.getId() && entityById != client.player) {
         HITS.put(entityById.getId(), time);
      }
   }

   private static boolean takes(LivingEntity living, AfterglowModule afterglowModule) {
      if (!(living instanceof EnderDragonEntity) && !(living instanceof WitherEntity) && !(living instanceof CreakingEntity) && !(living instanceof ArmorStandEntity)) {
         boolean playerLike = living instanceof PlayerLikeEntity;
         String text = afterglowModule.who.get();

         boolean included = switch (text) {
            case "Players" -> playerLike;
            case "Players & monsters" -> playerLike || living instanceof Monster;
            default -> true;
         };
         return included && (!afterglowModule.yours.enabled() || yours(living));
      } else {
         return false;
      }
   }

   private static boolean ready() {
      GpuDevice device = RenderSystem.getDevice();
      return !ClientBridge.irisCompatInUse()
         && device.precompilePipeline(RenderPipelines.AFTERGLOW).isValid()
         && device.precompilePipeline(RenderPipelines.AFTERGLOW_TRANSLUCENT).isValid()
         && device.precompilePipeline(RenderPipelines.AFTERGLOW_EMISSIVE).isValid();
   }

   private static boolean yours(LivingEntity living) {
      return HITS.containsKey(living.getId()) && time - HITS.get(living.getId()) <= 8.0F;
   }

   private static float flipDegrees(LivingEntity living) {
      return MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(living) instanceof LivingEntityRenderer livingEntityRenderer
         ? ((LivingEntityRendererInvokerMixin)livingEntityRenderer).kothv$flipDegrees()
         : 90.0F;
   }

   static float packedFirst() {
      return packedFirst;
   }

   static float packedSecond() {
      return packedSecond;
   }

   static float packedAccent() {
      return packedAccent;
   }

   static float glow() {
      return glow;
   }

   public static void setFreeze(float otherFreeze) {
      freeze = otherFreeze < 0.0F ? -1.0F : Math.min(otherFreeze, 0.999F);
   }

   public static void setTiming(boolean enabled) {
      timing = enabled;
      timingCpu = 0.0;
      timingFrames = 0;
      MOTES.setTiming(enabled);
   }

   static float smoothstep(float lowerEdge, float upperEdge, float progress) {
      float deltaProgress = Math.clamp((progress - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F);
      return deltaProgress * deltaProgress * (3.0F - 2.0F * deltaProgress);
   }

   private static void set(float[] target, int offset, int color) {
      target[offset] = (color >> 16 & 0xFF) / 255.0F;
      target[offset + 1] = (color >> 8 & 0xFF) / 255.0F;
      target[offset + 2] = (color & 0xFF) / 255.0F;
   }

   private static float pack(float[] palette, int offset) {
      int red = Math.round(Math.clamp(palette[offset], 0.0F, 1.0F) * 255.0F);
      int green = Math.round(Math.clamp(palette[offset + 1], 0.0F, 1.0F) * 255.0F);
      int blue = Math.round(Math.clamp(palette[offset + 2], 0.0F, 1.0F) * 255.0F);
      return red << 16 | green << 8 | blue;
   }
}
