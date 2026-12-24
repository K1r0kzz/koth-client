package dev.koth.visuals.packages.client.radiance;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.visuals.render.afterglow.AfterglowManager;
import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.mixin.ModelPartAccessorMixin;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.packages.client.resources.IrisCompat;
import dev.koth.visuals.module.impl.render.Radiance;
import dev.koth.visuals.render.RenderPipelines;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class RadianceRenderer {
   static final int MAX_SLOTS = 128;
   private static final int MAX_RECTS = 16;
   private static final int SLOT_FLOATS = 16;
   private static final int UBO_SIZE = 352;
   private static final int SLOTS_SIZE = 8192;
   private static final int MAX_STEPS = 8;
   private static final int MAX_REACH = 126;
   private static final int ARM = 1;
   private static final int HELD = 2;
   private static final int FIRST_ENTITY = 3;
   private static final int MARKER = 1006632960;
   private static final float FADE_SECONDS = 0.35F;
   private static final float REVEAL_SECONDS = 0.6F;
   private static final float RIPPLE_SECONDS = 0.7F;
   private static final float HAND_GONE_SECONDS = 0.25F;
   private static final long FORGET_NANOS = 2000000000L;
   private static final int ROSE = 16740252;
   private static final int[] RARITY = new int[]{0, 16767354, 8840959, 16746220};
   private static final RenderStateDataKey<RadianceRenderer.SlotMark> MARK = RenderStateDataKey.create(() -> "kothgfx:radiance");
   private static final RadianceBuffer WORLD = new RadianceBuffer(
      "world"
   );
   private static final RadianceBuffer HAND = new RadianceBuffer(
      "hand"
   );
   private static final Int2ObjectOpenHashMap<RadianceRenderer.GlowTrack> TRACKS = new Int2ObjectOpenHashMap();
   private static final RadianceRenderer.GlowTrack ARM_TRACK = new RadianceRenderer.GlowTrack(0.137F);
   private static final RadianceRenderer.GlowTrack HELD_TRACK = new RadianceRenderer.GlowTrack(0.571F);
   private static long lastNanos;
   private static long frame;
   private static float dt;
   private static float flow;
   private static float fadeLinear;
   private static float fade;
   private static boolean active;
   private static boolean inLevel;
   @Nullable
   private static ClientWorld lastLevel;
   private static final Matrix4f levelViewProjection = new Matrix4f();
   private static final Matrix4f hudProjection = new Matrix4f();
   private static final Matrix4f handMatrix = new Matrix4f();
   private static final Vector4f corner = new Vector4f();
   private static int width = 1;
   private static int height = 1;
   private static float px = 1.0F;
   private static final float[] slots = new float[2048];
   private static int slotCount = 3;
   private static boolean maskStarted;
   private static boolean handDrawn;
   private static long handSeen;
   private static final Item[] heldNow = new Item[2];
   private static final Item[] heldLast = new Item[2];
   private static boolean submittingItem;
   private static final float[] armBounds = new float[4];
   private static final float[] heldBounds = new float[4];
   private static float line;
   private static float halo;
   private static float wisps;
   private static float lineWidth;
   private static float glow;
   private static float fill;
   private static float sparkles;
   private static final float[] palette = new float[9];
   private static final float[] paletteTarget = new float[9];
   private static boolean settled;
   private static final RadianceTextures TARGETS = new RadianceTextures();
   private static GpuBuffer uniforms;
   private static GpuBuffer slotUniforms;
   private static GpuBuffer stepUniforms;
   private static ByteBuffer staging;
   private static ByteBuffer slotStaging;
   private static ByteBuffer stepStaging;
   private static int stepStride;
   private static final float[] rects = new float[64];
   private static int rectCount;
   @Nullable
   private static String lastError;
   private static boolean timing;
   private static GpuQuery pendingQuery;
   private static double timingGpu;
   private static double timingCpu;
   private static int timingFrames;

   private RadianceRenderer() {
   }

   public static void beginFrame(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
      if (false) {
         inLevel = false;
      } else {
         long nowNanos = System.nanoTime();
         boolean recent = lastNanos != 0L && nowNanos - lastNanos < 500000000L;
         dt = recent ? Math.min((float)(nowNanos - lastNanos) / 1.0E9F, 0.1F) : 0.0F;
         lastNanos = nowNanos;
         frame++;
         MinecraftClient client = MinecraftClient.getInstance();
         Radiance radiance = ModuleManager.RADIANCE;
         if (client.world != lastLevel) {
            lastLevel = client.world;
            TRACKS.clear();
            ARM_TRACK.restart();
            HELD_TRACK.restart();
            settled = false;
         }

         fadeLinear = recent ? approach(fadeLinear, radiance.enabled() ? 1.0F : 0.0F, dt / 0.35F) : (radiance.enabled() ? 1.0F : 0.0F);
         fade = fadeLinear * fadeLinear * (3.0F - 2.0F * fadeLinear);
         WORLD.reset();
         HAND.reset();
         slotCount = 3;
         maskStarted = false;
         handDrawn = false;
         active = fade > 0.0F && client.world != null && client.player != null && !client.gameRenderer.isRenderingPanorama() && ready();
         if (!active) {
            settled = false;
            inLevel = false;
         } else {
            inLevel = true;
            ease(radiance);
            flow = flow + dt * radiance.speed.floatValue();
            if (flow > 3600.0F) {
               flow -= 3600.0F;
            }

            levelViewProjection.set(projectionMatrix).mul(viewMatrix);
            Framebuffer framebuffer = client.getFramebuffer();
            width = framebuffer.textureWidth;
            height = framebuffer.textureHeight;
            px = Math.max(0.75F, height / 1080.0F);
            if (!TRACKS.isEmpty()) {
               TRACKS.values().removeIf(track -> nowNanos - track.seen > 2000000000L);
            }
         }
      }
   }

   public static void endLevel() {
      inLevel = false;
   }

   private static void ease(Radiance radiance) {
      Palette resolve = Palette.resolve(radiance.palette.get(), radiance.color.argb());
      set(paletteTarget, 0, resolve.first);
      set(paletteTarget, 3, resolve.second);
      set(paletteTarget, 6, resolve.accent);
      float smoothing = settled ? 1.0F - (float)Math.exp(-dt * 6.0) : 1.0F;

      for (int index = 0; index < palette.length; index++) {
         palette[index] = palette[index] + (paletteTarget[index] - palette[index]) * smoothing;
      }

      String text = radiance.style.get();
      boolean aura = text.equals("Aura");
      boolean outline = text.equals("Outline");
      line = line + ((aura ? 0.5F : 1.0F) - line) * smoothing;
      halo = halo + ((aura ? 0.3F : (outline ? 0.14F : 1.0F)) - halo) * smoothing;
      wisps = wisps + ((aura ? 1.0F : 0.0F) - wisps) * smoothing;
      lineWidth = lineWidth + (radiance.width.floatValue() - lineWidth) * smoothing;
      glow = glow + (radiance.glow.floatValue() - glow) * smoothing;
      fill = fill + (radiance.fill.floatValue() - fill) * smoothing;
      sparkles = sparkles + ((radiance.sparkles.enabled() ? 1.0F : 0.0F) - sparkles) * smoothing;
      settled = true;
   }

   public static void extract(Entity entity, EntityRenderState entityRenderState) {
      if (active && inLevel && !entityRenderState.invisible) {
         try {
            Radiance radiance = ModuleManager.RADIANCE;
            MinecraftClient client = MinecraftClient.getInstance();
            if (!radiates(entity, radiance, client) || slotCount >= 128) {
               return;
            }

            double distance = Math.sqrt(entityRenderState.squaredDistanceToCamera);
            float maxRange = radiance.range.floatValue();
            if (distance > maxRange) {
               return;
            }

            RadianceRenderer.GlowTrack track = TRACKS.get(entity.getId());
            long nowNanos = System.nanoTime();
            if (track == null) {
               track = new RadianceRenderer.GlowTrack(hash(entity.getId()));
               TRACKS.put(entity.getId(), track);
            }

            track.seen = nowNanos;
            float totalVisibility = 1.0F - smoothstep(maxRange * 0.8F, maxRange, (float)distance);
            totalVisibility *= visibility(client, (float)distance);
            if (entity instanceof LivingEntity living && living.isDead()) {
               totalVisibility *= 1.0F - Math.min(1.0F, living.deathTime / 10.0F);
            }

            int tintColor = 0;
            float tintAmount = 0.0F;
            if (radiance.health.enabled() && entity instanceof LivingEntity extractLiving && extractLiving.getMaxHealth() > 0.0F) {
               float health = Math.clamp(extractLiving.getHealth() / extractLiving.getMaxHealth(), 0.0F, 1.0F);
               tintColor = 16740252;
               tintAmount = 0.9F * (1.0F - smoothstep(0.3F, 0.95F, health));
            }

            if (radiance.rarity.enabled() && entity instanceof ItemEntity itemEntity) {
               int tint = RARITY[itemEntity.getStack().getRarity().ordinal()];
               if (tint != 0) {
                  tintColor = tint;
                  tintAmount = 0.8F;
               }
            }

            step(track, totalVisibility, entity == client.targetedEntity, tintColor, tintAmount);
            int slot = slotCount++;
            int slotOffset = slot * 16;
            float height = Math.max(0.6F, 0.35F * Math.max(entityRenderState.width, entityRenderState.height));
            float width = entityRenderState.width * 0.5F + height;
            Vec3d cameraPos = client.gameRenderer.getCamera().getCameraPos();
            project(
               levelViewProjection, (float)(entityRenderState.x - cameraPos.x), (float)(entityRenderState.y - cameraPos.y), (float)(entityRenderState.z - cameraPos.z), width, -height, entityRenderState.height + height, slotOffset
            );
            float deltaSlot = slots[slotOffset + 3] - slots[slotOffset + 1];
            float scale = Math.clamp(deltaSlot / (150.0F * px), entity instanceof ItemEntity ? 0.6F : 0.5F, 1.0F);
            clampToScreen(slotOffset);
            fillSlot(slotOffset, track, scale, (float)distance);
            ((FabricRenderState)entityRenderState).setData(MARK, new RadianceRenderer.SlotMark(frame, slot));
         } catch (Throwable error) {
            fail(error);
         }
      }
   }

   private static boolean radiates(Entity entity, Radiance radiance, MinecraftClient client) {
      if (!(entity instanceof PlayerEntity)) {
         if (entity instanceof ItemEntity) {
            return radiance.drops.enabled();
         } else if (!(entity instanceof ArmorStandEntity) && entity instanceof LivingEntity) {
            String mobs = radiance.mobs.get();

            return switch (mobs) {
               case "Monsters" -> entity instanceof Monster;
               case "All" -> true;
               default -> false;
            };
         } else {
            return false;
         }
      } else {
         return radiance.players.enabled() && (entity != client.player || !client.options.getPerspective().isFirstPerson());
      }
   }

   public static OrderedRenderCommandQueue collector(EntityRenderState returnValue, OrderedRenderCommandQueue root) {
      if (false) {
         return root;
      } else {
         RadianceRenderer.SlotMark mark = ((FabricRenderState)returnValue).getData(MARK);
         if (mark != null && mark.frame == frame && active && !AfterglowManager.dissolving(returnValue)) {
            int marker = 1006632960 | mark.slot;
            return new RadianceOutline(root, root, () -> marker);
         } else {
            return root;
         }
      }
   }

   public static void onDamage(@Nullable Entity entity, int sourceCauseId, int sourceDirectId) {
      if (entity != null && (sourceCauseId >= 0 || sourceDirectId >= 0) && ModuleManager.RADIANCE.enabled() && ModuleManager.RADIANCE.hits.enabled()) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (entity == client.player) {
            hit(ARM_TRACK);
            hit(HELD_TRACK);
         }

         RadianceRenderer.GlowTrack track = TRACKS.get(entity.getId());
         if (track != null) {
            hit(track);
         }
      }
   }

   private static void hit(RadianceRenderer.GlowTrack track) {
      track.flash = 1.0F;
      track.ripple = 0.0F;
   }

   @Nullable
   public static VertexConsumer maskBuffer(int packedSlot, RenderLayer renderLayer) {
      if ((packedSlot & 0xFF000000) != 1006632960) {
         return null;
      } else {
         int slot = packedSlot & 0xFF;
         RenderLayer layer = renderLayer.isOutline() ? renderLayer : renderLayer.getAffectedOutline().orElse(null);
         return (active && layer != null && slot > 0 && slot < 128
            ? (slot < 3 ? HAND : WORLD).consumer(slot, layer)
            : RadianceRenderer.NoopVertexConsumer.INSTANCE);
      }
   }

   public static void drawWorldMask() {
      if (!false) {
         if (active) {
            try {
               if (WORLD.isEmpty()) {
                  return;
               }

               Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
               GpuTextureView depthAttachmentView = framebuffer.getDepthAttachmentView();
               if (depthAttachmentView == null) {
                  WORLD.reset();
                  return;
               }

               TARGETS.ensure(framebuffer.textureWidth, framebuffer.textureHeight);
               WORLD.draw(TARGETS.maskView, depthAttachmentView, !maskStarted);
               maskStarted = true;
            } catch (Throwable error) {
               WORLD.reset();
               fail(error);
            }
         }
      }
   }

   public static void hudProjection(int width, int height, float fovDegrees) {
      hudProjection.setPerspective(fovDegrees * (float) (Math.PI / 180.0), (float)width / height, 0.05F, 100.0F);
   }

   public static float handLight(float[] handLightPalette) {
      System.arraycopy(palette, 0, handLightPalette, 0, palette.length);
      Radiance radiance = ModuleManager.RADIANCE;
      return !active || !radiance.hand.enabled() && !radiance.items.enabled() ? 0.0F : fade;
   }

   public static OrderedRenderCommandQueue handCollector(OrderedRenderCommandQueue root) {
      if (!active) {
         return root;
      } else {
         Radiance radiance = ModuleManager.RADIANCE;
         boolean handEnabled = radiance.hand.enabled();
         boolean itemsEnabled = radiance.items.enabled();
         if (!handEnabled && !itemsEnabled) {
            return root;
         } else {
            handMatrix.set(hudProjection).mul(RenderSystem.getModelViewMatrix());
            reset(armBounds);
            reset(heldBounds);
            submittingItem = false;
            heldNow[0] = heldNow[1] = null;
            return new RadianceOutline(root, root, new RadianceRenderer.HandOutlineMarker(handEnabled, itemsEnabled));
         }
      }
   }

   public static void submittingItem(@Nullable ItemStack stack) {
      submittingItem = stack != null;
      if (stack != null && !stack.isEmpty()) {
         heldNow[heldNow[0] == null ? 0 : 1] = stack.getItem();
      }
   }

   public static void drawHandMask() {
      if (active) {
         try {
            if (HAND.isEmpty()) {
               return;
            }

            MinecraftClient client = MinecraftClient.getInstance();
            ClientPlayerEntity player = client.player;
            long nowNanos = System.nanoTime();
            if ((float)(nowNanos - handSeen) > 2.5E8F) {
               ARM_TRACK.restart();
               HELD_TRACK.restart();
            }

            handSeen = nowNanos;
            if (heldNow[0] != heldLast[0] || heldNow[1] != heldLast[1]) {
               HELD_TRACK.reveal = 0.0F;
            }

            heldLast[0] = heldNow[0];
            heldLast[1] = heldNow[1];
            Radiance radiance = ModuleManager.RADIANCE;
            float health = player == null ? 1.0F : Math.clamp(player.getHealth() / Math.max(player.getMaxHealth(), 1.0F), 0.0F, 1.0F);
            int tint = radiance.health.enabled() ? 16740252 : 0;
            float tintAmount = radiance.health.enabled() ? 0.9F * (1.0F - smoothstep(0.3F, 0.95F, health)) : 0.0F;
            step(ARM_TRACK, 1.0F, false, tint, tintAmount);
            int heldTint = tint;
            float heldTintAmount = tintAmount;
            if (radiance.rarity.enabled() && player != null) {
               int rarityTint = RARITY[Math.max(player.getMainHandStack().getRarity().ordinal(), player.getOffHandStack().getRarity().ordinal())];
               if (rarityTint != 0 && tintAmount < 0.5F) {
                  heldTint = rarityTint;
                  heldTintAmount = 0.8F;
               }
            }

            step(HELD_TRACK, 1.0F, false, heldTint, heldTintAmount);
            handSlot(1, ARM_TRACK, armBounds);
            handSlot(2, HELD_TRACK, heldBounds);
            Framebuffer framebuffer = client.getFramebuffer();
            GpuTextureView depthView = framebuffer.getDepthAttachmentView();
            if (depthView == null) {
               HAND.reset();
               return;
            }

            TARGETS.ensure(framebuffer.textureWidth, framebuffer.textureHeight);
            HAND.draw(TARGETS.maskView, depthView, !maskStarted);
            maskStarted = true;
            handDrawn = true;
         } catch (Throwable error) {
            HAND.reset();
            fail(error);
         }
      }
   }

   private static void handSlot(int slot, RadianceRenderer.GlowTrack track, float[] bounds) {
      int base = slot * 16;
      System.arraycopy(bounds, 0, slots, base, 4);
      clampToScreen(base);
      if (slots[base] >= slots[base + 2] || slots[base + 1] >= slots[base + 3]) {
         slots[base] = slots[base + 1] = 0.0F;
         slots[base + 2] = slots[base + 3] = -1.0F;
      }

      fillSlot(base, track, 1.0F, 0.0F);
   }

   private static void measure(ModelPart modelPart, MatrixStack matrices, float[] bounds) {
      ModelPartAccessorMixin accessor = (ModelPartAccessorMixin)(Object)modelPart;
      if (modelPart.visible) {
         matrices.push();
         modelPart.applyTransform(matrices);
         if (!modelPart.hidden) {
            Matrix4f matrix = matrices.peek().getPositionMatrix();

            for (Cuboid cube : accessor.kothv$cubes()) {
               for (int cornerIndex = 0; cornerIndex < 8; cornerIndex++) {
                  include(
                     matrix,
                     ((cornerIndex & 1) == 0 ? cube.minX : cube.maxX) / 16.0F,
                     ((cornerIndex & 2) == 0 ? cube.minY : cube.maxY) / 16.0F,
                     ((cornerIndex & 4) == 0 ? cube.minZ : cube.maxZ) / 16.0F,
                     bounds
                  );
               }
            }
         }

         for (ModelPart child : accessor.kothv$children().values()) {
            measure(child, matrices, bounds);
         }

         matrices.pop();
      }
   }

   private static void include(Matrix4f matrix, float x, float y, float z, float[] bounds) {
      matrix.transform(corner.set(x, y, z, 1.0F));
      handMatrix.transform(corner);
      if (!(corner.w <= 1.0E-4F)) {
         float screenX = (corner.x / corner.w * 0.5F + 0.5F) * width;
         float screenY = (corner.y / corner.w * 0.5F + 0.5F) * height;
         bounds[0] = Math.min(bounds[0], screenX);
         bounds[1] = Math.min(bounds[1], screenY);
         bounds[2] = Math.max(bounds[2], screenX);
         bounds[3] = Math.max(bounds[3], screenY);
      }
   }

   private static void step(RadianceRenderer.GlowTrack track, float totalVisibility, boolean focused, int tintColor, float tintAmount) {
      float presenceRate = 1.0F - (float)Math.exp(-dt * 9.0);
      track.presence = track.presence + (totalVisibility - track.presence) * presenceRate;
      track.focus = track.focus + ((focused ? 1.0F : 0.0F) - track.focus) * (1.0F - (float)Math.exp(-dt * 8.0));
      track.reveal = Math.min(1.0F, track.reveal + dt / 0.6F);
      track.flash = track.flash * (float)Math.exp(-dt * 5.0);
      track.ripple = Math.min(1.0F, track.ripple + dt / 0.7F);
      float tintRate = track.tint <= 0.001F && tintAmount > 0.0F ? 1.0F : 1.0F - (float)Math.exp(-dt * 4.0);
      if (tintAmount > 0.0F) {
         track.tintR = track.tintR + ((tintColor >> 16 & 0xFF) / 255.0F - track.tintR) * tintRate;
         track.tintG = track.tintG + ((tintColor >> 8 & 0xFF) / 255.0F - track.tintG) * tintRate;
         track.tintB = track.tintB + ((tintColor & 0xFF) / 255.0F - track.tintB) * tintRate;
      }

      track.tint = track.tint + (tintAmount - track.tint) * (1.0F - (float)Math.exp(-dt * 4.0));
   }

   private static void fillSlot(int offset, RadianceRenderer.GlowTrack track, float scale, float depth) {
      slots[offset + 4] = track.tintR;
      slots[offset + 5] = track.tintG;
      slots[offset + 6] = track.tintB;
      slots[offset + 7] = track.tint;
      slots[offset + 8] = track.presence;
      slots[offset + 9] = track.focus;
      slots[offset + 10] = track.flash;
      slots[offset + 11] = track.ripple;
      slots[offset + 12] = smoothstep(0.0F, 1.0F, track.reveal);
      slots[offset + 13] = scale;
      slots[offset + 14] = track.seed;
      slots[offset + 15] = depth;
   }

   private static void project(Matrix4f levelViewProjection, float x, float y, float z, float extent, float yMin, float yMax, int slotOffset) {
      float minX = Float.POSITIVE_INFINITY;
      float minY = Float.POSITIVE_INFINITY;
      float maxX = Float.NEGATIVE_INFINITY;
      float maxY = Float.NEGATIVE_INFINITY;

      for (int cornerIndex = 0; cornerIndex < 8; cornerIndex++) {
         levelViewProjection.transform(
            corner.set(x + ((cornerIndex & 1) == 0 ? -extent : extent), y + ((cornerIndex & 2) == 0 ? yMin : yMax), z + ((cornerIndex & 4) == 0 ? -extent : extent), 1.0F)
         );
         if (corner.w <= 0.05F) {
            minY = 0.0F;
            minX = 0.0F;
            maxX = width;
            maxY = height;
            break;
         }

         float screenX = (corner.x / corner.w * 0.5F + 0.5F) * width;
         float screenY = (corner.y / corner.w * 0.5F + 0.5F) * height;
         minX = Math.min(minX, screenX);
         minY = Math.min(minY, screenY);
         maxX = Math.max(maxX, screenX);
         maxY = Math.max(maxY, screenY);
      }

      slots[slotOffset] = minX;
      slots[slotOffset + 1] = minY;
      slots[slotOffset + 2] = maxX;
      slots[slotOffset + 3] = maxY;
   }

   private static void clampToScreen(int slotOffset) {
      slots[slotOffset] = Math.max(0.0F, slots[slotOffset]);
      slots[slotOffset + 1] = Math.max(0.0F, slots[slotOffset + 1]);
      slots[slotOffset + 2] = Math.min((float)width, slots[slotOffset + 2]);
      slots[slotOffset + 3] = Math.min((float)height, slots[slotOffset + 3]);
   }

   private static float visibility(MinecraftClient client, float distance) {
      CameraSubmersionType submersion = client.gameRenderer.getCamera().getSubmersionType();

      float maxDistance = switch (submersion) {
         case WATER -> 30.0F;
         case LAVA, POWDER_SNOW -> 3.0F;
         default -> Float.MAX_VALUE;
      };
      ClientPlayerEntity player = client.player;
      if (player != null && (player.hasStatusEffect(StatusEffects.BLINDNESS) || player.hasStatusEffect(StatusEffects.DARKNESS))) {
         maxDistance = Math.min(maxDistance, 8.0F);
      }

      return maxDistance == Float.MAX_VALUE ? 1.0F : 1.0F - smoothstep(maxDistance * 0.45F, maxDistance, distance);
   }

   public static void composite() {
      boolean hadMask = maskStarted;
      maskStarted = false;
      if (active && hadMask) {
         long start = System.nanoTime();

         try {
            MinecraftClient client = MinecraftClient.getInstance();
            Framebuffer framebuffer = client.getFramebuffer();
            GpuTextureView colorView = framebuffer.getColorAttachmentView();
            if (colorView == null || !TARGETS.fits(framebuffer.textureWidth, framebuffer.textureHeight)) {
               return;
            }

            int reachPx = reach();
            if (!rects(reachPx)) {
               return;
            }

            GpuDevice device = RenderSystem.getDevice();
            CommandEncoder encoder = device.createCommandEncoder();
            ensureUniforms(device);
            writeUniforms(encoder, reachPx);
            int stepCount = writeSteps(encoder, reachPx);
            GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
            GpuQuery query = timing ? beginTiming(encoder) : null;

            try {
               int vertexCount = rectCount * 6;
               pass(
                  encoder,
                  "coarse field",
                  TARGETS.coarseAView,
                  true,
                  RenderPipelines.RADIANCE_SEED,
                  vertexCount,
                  renderPass -> renderPass.bindTexture("MaskSampler", TARGETS.maskView, sampler)
               );
               GpuTextureView read = TARGETS.coarseAView;
               GpuTextureView write = TARGETS.coarseBView;

               for (int stepIndex = 0; stepIndex < stepCount; stepIndex++) {
                  GpuTextureView previous = read;
                  long stepOffset = (long)stepIndex * stepStride;
                  pass(encoder, "flood " + stepIndex, write, stepIndex == 0, RenderPipelines.RADIANCE_FLOOD, vertexCount, renderPass -> {
                     renderPass.setUniform("RadianceStep", stepUniforms.slice(stepOffset, 16L));
                     renderPass.bindTexture("FloodSampler", previous, sampler);
                  });
                  read = write;
                  write = previous;
               }

               GpuTextureView fieldSource = read;
               pass(encoder, "field", TARGETS.fieldView, true, RenderPipelines.RADIANCE_REFINE, vertexCount, renderPass -> {
                  renderPass.bindTexture("MaskSampler", TARGETS.maskView, sampler);
                  renderPass.bindTexture("FloodSampler", fieldSource, sampler);
               });
               pass(encoder, "light", colorView, false, RenderPipelines.RADIANCE, vertexCount, renderPass -> {
                  renderPass.bindTexture("MaskSampler", TARGETS.maskView, sampler);
                  renderPass.bindTexture("FieldSampler", TARGETS.fieldView, sampler);
               });
            } finally {
               if (query != null) {
                  encoder.timerQueryEnd(query);
                  pendingQuery = query;
               }
            }

            if (timing) {
               timingCpu = timingCpu + (System.nanoTime() - start) / 1000000.0;
            }
         } catch (Throwable error) {
            fail(error);
         }
      }
   }

   private static void pass(CommandEncoder encoder, String text, GpuTextureView textureView, boolean clear, RenderPipeline pipeline, int vertexCount, Consumer<RenderPass> setup) {
      RenderPass renderPass = encoder.createRenderPass(() -> "KOTH radiance " + text, textureView, clear ? OptionalInt.of(0) : OptionalInt.empty());

      try {
         renderPass.setPipeline(pipeline);
         renderPass.setUniform("KothRadiance", uniforms);
         renderPass.setUniform("KothRadianceSlots", slotUniforms);
         setup.accept(renderPass);
         renderPass.draw(0, vertexCount);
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

   private static int reach() {
      float haloRadius = haloReach() * halo;
      float auraRadius = auraReach() * 2.05F * wisps;
      float radius = Math.max(haloRadius, auraRadius);

      for (int slot = 1; slot < slotCount; slot++) {
         if (slots[slot * 16 + 11] < 1.0F) {
            radius = Math.max(radius, 52.0F);
            break;
         }
      }

      if (sparkles > 0.01F) {
         radius = Math.max(radius, 12.0F);
      }

      return Math.min(126, (int)Math.ceil((lineWidth + radius) * px + 3.0F));
   }

   private static boolean rects(int reachPx) {
      rectCount = 0;
      float[] candidates = new float[slotCount * 4];
      int count = 0;

      for (int slot = 1; slot < slotCount; slot++) {
         int base = slot * 16;
         if (!(slots[base + 2] < slots[base]) && !(slots[base + 8] <= 0.002F) && (slot >= 3 || handDrawn)) {
            float deltaSlot = Math.max(0.0F, slots[base] - reachPx);
            float maxSlot = Math.max(0.0F, slots[base + 1] - reachPx);
            float rectsSlot = Math.min((float)width, slots[base + 2] + reachPx);
            float otherSlot = Math.min((float)height, slots[base + 3] + reachPx);
            if (!(deltaSlot >= rectsSlot) && !(maxSlot >= otherSlot)) {
               candidates[count * 4] = deltaSlot;
               candidates[count * 4 + 1] = maxSlot;
               candidates[count * 4 + 2] = rectsSlot;
               candidates[count * 4 + 3] = otherSlot;
               count++;
            }
         }
      }

      if (count == 0) {
         return false;
      } else {
         boolean merged = true;

         while (merged) {
            merged = false;

            for (int a = 0; a < count && !merged; a++) {
               for (int i = a + 1; i < count; i++) {
                  if (candidates[a * 4] <= candidates[i * 4 + 2]
                     && candidates[i * 4] <= candidates[a * 4 + 2]
                     && candidates[a * 4 + 1] <= candidates[i * 4 + 3]
                     && candidates[i * 4 + 1] <= candidates[a * 4 + 3]) {
                     candidates[a * 4] = Math.min(candidates[a * 4], candidates[i * 4]);
                     candidates[a * 4 + 1] = Math.min(candidates[a * 4 + 1], candidates[i * 4 + 1]);
                     candidates[a * 4 + 2] = Math.max(candidates[a * 4 + 2], candidates[i * 4 + 2]);
                     candidates[a * 4 + 3] = Math.max(candidates[a * 4 + 3], candidates[i * 4 + 3]);
                     System.arraycopy(candidates, --count * 4, candidates, i * 4, 4);
                     merged = true;
                     break;
                  }
               }
            }
         }

         if (count > 16) {
            for (int index = 1; index < count; index++) {
               candidates[0] = Math.min(candidates[0], candidates[index * 4]);
               candidates[1] = Math.min(candidates[1], candidates[index * 4 + 1]);
               candidates[2] = Math.max(candidates[2], candidates[index * 4 + 2]);
               candidates[3] = Math.max(candidates[3], candidates[index * 4 + 3]);
            }

            count = 1;
         }

         for (int index = 0; index < count; index++) {
            rects[index * 4] = (float)Math.floor(candidates[index * 4]) / width * 2.0F - 1.0F;
            rects[index * 4 + 1] = (float)Math.floor(candidates[index * 4 + 1]) / height * 2.0F - 1.0F;
            rects[index * 4 + 2] = (float)Math.ceil(candidates[index * 4 + 2]) / width * 2.0F - 1.0F;
            rects[index * 4 + 3] = (float)Math.ceil(candidates[index * 4 + 3]) / height * 2.0F - 1.0F;
         }

         rectCount = count;
         return true;
      }
   }

   private static void writeUniforms(CommandEncoder encoder, int reach) {
      float haloRadius = haloReach() * px;
      float auraRadius = auraReach() * px;
      Std140Builder builder = Std140Builder.intoBuffer(staging.clear())
         .putVec4(width, height, px, flow)
         .putVec4(lineWidth * px, line, halo, wisps)
         .putVec4(haloRadius, auraRadius, 0.4F + 0.8F * glow, fill)
         .putVec4(palette[0], palette[1], palette[2], fade)
         .putVec4(palette[3], palette[4], palette[5], reach)
         .putVec4(palette[6], palette[7], palette[8], sparkles);

      for (int index = 0; index < 16; index++) {
         builder.putVec4(rects[index * 4], rects[index * 4 + 1], rects[index * 4 + 2], rects[index * 4 + 3]);
      }

      encoder.writeToBuffer(uniforms.slice(), builder.get());
      Std140Builder slotBuilder = Std140Builder.intoBuffer(slotStaging.clear());

      for (int offset = 0; offset < slotCount * 16; offset += 4) {
         slotBuilder.putVec4(slots[offset], slots[offset + 1], slots[offset + 2], slots[offset + 3]);
      }

      encoder.writeToBuffer(slotUniforms.slice(0L, slotCount * 16L * 4L), slotBuilder.get());
   }

   private static float haloReach() {
      return 12.0F + 36.0F * glow;
   }

   private static float auraReach() {
      return 14.0F + 34.0F * glow;
   }

   private static int writeSteps(CommandEncoder encoder, int reachPx) {
      int radiance = Integer.highestOneBit(Math.max(1, (reachPx + 1) / 2));
      int number = 0;
      stepStaging.clear();

      for (int distance = radiance; distance >= 1 && number < 8; distance >>= 1) {
         stepStaging.putFloat(number++ * stepStride, distance);
      }

      stepStaging.limit(number * stepStride);
      encoder.writeToBuffer(stepUniforms.slice(0L, (long)number * stepStride), stepStaging);
      return number;
   }

   private static boolean ready() {
      GpuDevice device = RenderSystem.getDevice();
      return !IrisCompat.inUse()
         && valid(device, RenderPipelines.RADIANCE_MASK)
         && valid(device, RenderPipelines.RADIANCE_SEED)
         && valid(device, RenderPipelines.RADIANCE_FLOOD)
         && valid(device, RenderPipelines.RADIANCE_REFINE)
         && valid(device, RenderPipelines.RADIANCE);
   }

   private static boolean valid(GpuDevice device, RenderPipeline pipeline) {
      return device.precompilePipeline(pipeline).isValid();
   }

   private static void ensureUniforms(GpuDevice device) {
      if (uniforms == null) {
         uniforms = device.createBuffer(() -> "KOTH radiance uniforms", 136, 352L);
         staging = MemoryUtil.memAlloc(352);
         slotUniforms = device.createBuffer(() -> "KOTH radiance slots", 136, 8192L);
         slotStaging = MemoryUtil.memAlloc(8192);
         stepStride = Math.max(16, device.getUniformOffsetAlignment());
         stepUniforms = device.createBuffer(() -> "KOTH radiance flood steps", 136, stepStride * 8L);
         stepStaging = MemoryUtil.memCalloc(stepStride * 8);
      }
   }

   private static void fail(Throwable error) {
      String errorText = error.toString();
      if (!errorText.equals(lastError)) {
         lastError = errorText;
         KothBase.LOGGER.error("KOTH radiance failed", error);
      }
   }

   public static void setTiming(boolean otherTiming) {
      timing = otherTiming;
      timingGpu = 0.0;
      timingCpu = 0.0;
      timingFrames = 0;
   }

   @Nullable
   private static GpuQuery beginTiming(CommandEncoder encoder) {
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
                  "KOTH radiance: {} ms CPU, {} ms GPU per frame ({} slots, {} rects, {}x{}, {})",
                  new Object[]{
                     String.format(Locale.ROOT, "%.3f", timingCpu / timingFrames),
                     String.format(Locale.ROOT, "%.3f", timingGpu / timingFrames),
                     slotCount - 3 + (handDrawn ? 2 : 0),
                     rectCount,
                     width,
                     height,
                     ModuleManager.RADIANCE.style.get()
                  }
               );
            timingGpu = 0.0;
            timingCpu = 0.0;
            timingFrames = 0;
         }
      }

      return encoder.timerQueryBegin();
   }

   private static void reset(float[] armBounds) {
      armBounds[0] = armBounds[1] = Float.POSITIVE_INFINITY;
      armBounds[2] = armBounds[3] = Float.NEGATIVE_INFINITY;
   }

   private static float hash(int id) {
      int hashId = id * -1640531527;
      hashId ^= hashId >>> 15;
      hashId *= -2048144789;
      hashId ^= hashId >>> 13;
      return (hashId & 65535) / 65536.0F;
   }

   private static float smoothstep(float maxRange, float smoothstepMaxRange, float radiance) {
      float deltaRadiance = Math.clamp((radiance - maxRange) / (smoothstepMaxRange - maxRange), 0.0F, 1.0F);
      return deltaRadiance * deltaRadiance * (3.0F - 2.0F * deltaRadiance);
   }

   private static float approach(float fadeLinear, float maxFadeLinear, float radiance) {
      return fadeLinear < maxFadeLinear ? Math.min(maxFadeLinear, fadeLinear + radiance) : Math.max(maxFadeLinear, fadeLinear - radiance);
   }

   private static void set(float[] paletteTarget, int paletteTargetIndex, int radiance) {
      paletteTarget[paletteTargetIndex] = (radiance >> 16 & 0xFF) / 255.0F;
      paletteTarget[paletteTargetIndex + 1] = (radiance >> 8 & 0xFF) / 255.0F;
      paletteTarget[paletteTargetIndex + 2] = (radiance & 0xFF) / 255.0F;
   }

   private static final class GlowTrack {
      final float seed;
      float presence;
      float focus;
      float flash;
      float ripple = 1.0F;
      float reveal;
      float tintR;
      float tintG;
      float tintB;
      float tint;
      long seen;

      GlowTrack(float seed) {
         this.seed = seed;
      }

      void restart() {
         this.presence = 0.0F;
         this.reveal = 0.0F;
         this.flash = 0.0F;
         this.ripple = 1.0F;
      }
   }

   private record HandOutlineMarker(boolean arm, boolean held) implements RadianceOutline.QuadSink {
      @Override
      public int marker() {
         if (RadianceRenderer.submittingItem) {
            return this.held ? 1006632962 : 0;
         } else {
            return this.arm ? 1006632961 : 0;
         }
      }

      private float[] bounds() {
         return RadianceRenderer.submittingItem ? RadianceRenderer.heldBounds : RadianceRenderer.armBounds;
      }

      @Override
      public void model(Model<?> model, MatrixStack matrices) {
         RadianceRenderer.measure(model.getRootPart(), matrices, this.bounds());
      }

      @Override
      public void part(ModelPart part, MatrixStack matrices) {
         RadianceRenderer.measure(part, matrices, this.bounds());
      }

      @Override
      public void quads(List<BakedQuad> quads, MatrixStack matrices) {
         Matrix4f matrix = matrices.peek().getPositionMatrix();
         float[] bounds = this.bounds();

         for (BakedQuad quad : quads) {
            for (int vertex = 0; vertex < 4; vertex++) {
               Vector3fc position = quad.getPosition(vertex);
               RadianceRenderer.include(matrix, position.x(), position.y(), position.z(), bounds);
            }
         }
      }

      @Override
      public void block(MatrixStack matrices) {
         Matrix4f matrix = matrices.peek().getPositionMatrix();
         float[] bounds = this.bounds();

         for (int cornerIndex = 0; cornerIndex < 8; cornerIndex++) {
            RadianceRenderer.include(matrix, (float)(cornerIndex & 1), (float)(cornerIndex >> 1 & 1), (float)(cornerIndex >> 2 & 1), bounds);
         }
      }
   }

   private record SlotMark(long frame, int slot) {
   }

   private static final class NoopVertexConsumer implements VertexConsumer {
      static final RadianceRenderer.NoopVertexConsumer INSTANCE = new RadianceRenderer.NoopVertexConsumer();

      public VertexConsumer vertex(float x, float radiance, float z) {
         return this;
      }

      public VertexConsumer color(int red, int radiance, int blue, int distance) {
         return this;
      }

      public VertexConsumer color(int argb) {
         return this;
      }

      public VertexConsumer texture(float u, float radiance) {
         return this;
      }

      public VertexConsumer overlay(int u, int radiance) {
         return this;
      }

      public VertexConsumer light(int u, int radiance) {
         return this;
      }

      public VertexConsumer normal(float x, float radiance, float z) {
         return this;
      }

      public VertexConsumer lineWidth(float width) {
         return this;
      }
   }
}
