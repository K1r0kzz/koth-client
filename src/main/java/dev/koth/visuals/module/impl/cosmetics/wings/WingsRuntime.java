package dev.koth.visuals.module.impl.cosmetics.wings;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.cosmetics.WingsModule;
public final class WingsRuntime {
   static final float ROOT_X = 1.6F;
   static final float ROOT_Y = 2.4F;
   static final float ROOT_Z = 2.25F;
   private static final WingRig RIG = new WingRig();
   private static final WingRig.FlightInput INPUT = new WingRig.FlightInput();
   private static final WingMesh MESH = new WingMesh();
   private static final WingPalette PALETTE = new WingPalette();
   private static final Vector3f ROOT = new Vector3f();
   private static final Vector3f V = new Vector3f();
   @Nullable
   private static WingDesign trying;
   private static long tryingUntil;
   private static boolean built;
   @Nullable
   private static WingDesign devDesign;
   private static float lastYaw;
   private static float yawRate;
   private static long lastYawNanos;
   private static final double[] DRAWN = new double[13];
   private static final double[] MEASURED = new double[12];
   private static long drawnNanos;

   private WingsRuntime() {
   }

   public static WingsModule module() {
      return ModuleManager.WINGS;
   }

   public static boolean wears(PlayerEntityRenderState state) {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      return module().enabled()
         && player != null
         && state.id == player.getId()
         && !state.invisible
         && !state.spectator
         && !state.isInPose(EntityPose.SLEEPING)
         && !false;
   }

   public static boolean hidesElytra(PlayerEntityRenderState state) {
      return module().elytra.enabled() && wears(state);
   }

   public static WingDesign shown() {
      if (devDesign != null) {
         return devDesign;
      } else {
         return trying != null && System.nanoTime() < tryingUntil ? trying : module().selected();
      }
   }

   public static void tryOn(@Nullable WingDesign hovered) {
      trying = hovered;
      tryingUntil = System.nanoTime() + 400000000L;
   }

   public static WingRig rig() {
      return RIG;
   }

   public static void preview(WingRig.FlightState flightState, float duration) {
      RIG.act(flightState, duration);
   }

   static WingMesh update(PlayerEntityRenderState state, int light) {
      WingsModule wingsModule = module();
      WingDesign design = shown();
      read(state, design, wingsModule);
      boolean advanced = RIG.advance(INPUT);
      if (!advanced && built) {
         return MESH;
      } else {
         built = true;
         boolean chestCovered = covered(state.equippedChestStack);
         boolean capeVisible = state.capeVisible && state.skinTextures != null && state.skinTextures.cape() != null && !chestCovered;
         ROOT.set(1.6F, 2.4F, 2.25F + (chestCovered ? 1.05F : 0.0F) + (capeVisible ? 0.9F : 0.0F));
         float glow = wingsModule.glow.get().floatValue() * darkness(light);
         MESH.build(design, RIG.left, RIG.right, ROOT, wingsModule.size(), PALETTE.of(design, wingsModule.colour.get()), glow, RIG.time());
         return MESH;
      }
   }

   private static void read(PlayerEntityRenderState state, WingDesign design, WingsModule wingsModule) {
      MinecraftClient client = MinecraftClient.getInstance();
      WingRig.FlightInput input = INPUT;
      Entity entityById = client.world == null ? null : client.world.getEntityById(state.id);
      Vec3d velocity = entityById == null ? Vec3d.ZERO : entityById.getVelocity();
      input.ground = entityById == null || entityById.isOnGround();
      input.flying = entityById instanceof ClientPlayerEntity player && player.getAbilities().flying;
      input.sprint = entityById != null && entityById.isSprinting();
      input.vy = (float)velocity.y;
      input.speed = (float)Math.hypot(velocity.x, velocity.z);
      input.elytra = state.isGliding;
      input.water = state.touchingWater || state.isSwimming;
      input.seated = state.hasVehicle || state.isInPose(EntityPose.SPIN_ATTACK);
      input.crouch = state.isInSneakingPose;
      input.hurt = state.hurt;
      input.pitch = state.pitch;
      input.walk = state.limbSwingAnimationProgress;
      input.walkSpeed = state.limbSwingAmplitude;
      input.restOpen = wingsModule.restsOpen();
      input.flapOnJump = wingsModule.flapOnJump();
      input.kind = design.kind;
      float bodyYaw = (float)Math.toRadians(state.bodyYaw);
      long now = System.nanoTime();
      float dt = (float)(now - lastYawNanos) / 1.0E9F;
      if (lastYawNanos == 0L || dt > 0.5F) {
         yawRate = 0.0F;
         lastYaw = bodyYaw;
         lastYawNanos = now;
      } else if (dt > 5.0E-4F) {
         float yawDelta = (float)Math.IEEEremainder(bodyYaw - lastYaw, Math.PI * 2);
         yawRate = yawRate + (yawDelta / dt - yawRate) * Math.min(1.0F, dt * 12.0F);
         lastYaw = bodyYaw;
         lastYawNanos = now;
      }

      input.yawRate = yawRate;
   }

   private static float darkness(int light) {
      ClientWorld world = MinecraftClient.getInstance().world;
      float blockLight = LightmapTextureManager.getBlockLightCoordinates(light) / 15.0F;
      float skyLight = LightmapTextureManager.getSkyLightCoordinates(light) / 15.0F;
      float skyBrightness = world == null ? 1.0F : (world.getDimension().hasSkyLight() ? 1.0F - world.getAmbientDarkness() / 11.0F : 0.0F);
      float brightness = Math.max(blockLight, skyLight * Math.max(0.0F, Math.min(1.0F, skyBrightness)));
      return 1.0F - 0.7F * brightness;
   }

   private static boolean covered(ItemStack equippedChestStack) {
      EquippableComponent equippableComponent = equippedChestStack.get(DataComponentTypes.EQUIPPABLE);
      return equippableComponent != null && equippableComponent.slot() == EquipmentSlot.CHEST && !equippedChestStack.isOf(Items.ELYTRA) && !equippedChestStack.contains(DataComponentTypes.GLIDER);
   }

   static void emitSurface(WingMesh update, Entry matrix, VertexConsumer vertexConsumer, int light, int overlay) {
      int quadCount = update.quads();

      for (int i = 0; i < quadCount; i++) {
         if ((update.passes[i] & 1) != 0) {
            for (int j = 0; j < 4; j++) {
               int vertexIndex = i * 4 + j;
               vertexConsumer.vertex(matrix, update.pos[vertexIndex * 3] / 16.0F, update.pos[vertexIndex * 3 + 1] / 16.0F, update.pos[vertexIndex * 3 + 2] / 16.0F)
                  .color(update.colour[vertexIndex] | 0xFF000000)
                  .texture(update.uv[vertexIndex * 2], update.uv[vertexIndex * 2 + 1])
                  .overlay(overlay)
                  .light(light)
                  .normal(matrix, update.nrm[vertexIndex * 3], update.nrm[vertexIndex * 3 + 1], update.nrm[vertexIndex * 3 + 2]);
            }
         }
      }
   }

   static boolean emitGlow(WingMesh update, Entry entry, VertexConsumer vertexConsumer) {
      int quadCount = update.quads();
      boolean emitted = false;

      for (int i = 0; i < quadCount; i++) {
         if ((update.passes[i] & 2) != 0) {
            int base = i * 4;
            int maxAlpha = (update.light[base] | update.light[base + 1] | update.light[base + 2] | update.light[base + 3]) >>> 24;
            if (maxAlpha > 2) {
               emitted = true;

               for (int j = 0; j < 8; j++) {
                  int vertexIndex = base + (j < 4 ? j : (8 - j) % 4);
                  vertexConsumer.vertex(entry, update.pos[vertexIndex * 3] / 16.0F, update.pos[vertexIndex * 3 + 1] / 16.0F, update.pos[vertexIndex * 3 + 2] / 16.0F)
                     .color(update.light[vertexIndex])
                     .texture(update.uv[vertexIndex * 2], update.uv[vertexIndex * 2 + 1])
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(entry, update.nrm[vertexIndex * 3], update.nrm[vertexIndex * 3 + 1], update.nrm[vertexIndex * 3 + 2]);
               }
            }
         }
      }

      return emitted;
   }

   static boolean glows(WingMesh update) {
      int quadCount = update.quads();

      for (int i = 0; i < quadCount; i++) {
         if ((update.passes[i] & 2) != 0 && update.light[i * 4] >>> 24 > 2) {
            return true;
         }
      }

      return false;
   }

   static void drawn(PlayerEntityRenderState state, Matrix4f positionMatrix, WingMesh update) {
      if (!IrisShadowCompat.drawing()) {
         Vec3d cameraPos = MinecraftClient.getInstance().gameRenderer.getCamera().getCameraPos();

         for (int i = 0; i < 4; i++) {
            float[] points = i < 2 ? update.tips : update.shoulders;
            int corner = i & 1;
            positionMatrix.transformPosition(V.set(points[corner * 3] / 16.0F, points[corner * 3 + 1] / 16.0F, points[corner * 3 + 2] / 16.0F));
            double x = V.x + cameraPos.x;
            double y = V.y + cameraPos.y;
            double z = V.z + cameraPos.z;
            if (Math.abs(x - state.x) > 6.0 || Math.abs(y - state.y) > 6.0 || Math.abs(z - state.z) > 6.0) {
               return;
            }

            MEASURED[i * 3] = x;
            MEASURED[i * 3 + 1] = y;
            MEASURED[i * 3 + 2] = z;
         }

         System.arraycopy(MEASURED, 0, DRAWN, 0, 12);
         DRAWN[12] = module().size();
         drawnNanos = System.nanoTime();
      }
   }

   public static boolean drawn(double[] out) {
      if (drawnNanos != 0L && System.nanoTime() - drawnNanos <= 250000000L) {
         System.arraycopy(DRAWN, 0, out, 0, DRAWN.length);
         return true;
      } else {
         return false;
      }
   }

   public static void dev(String command) {
      String[] parts = command.split(";");
      String text = parts[0];
      switch (text) {
         case "act":
            RIG.act(WingRig.FlightState.valueOf(parts[1].toUpperCase(Locale.ROOT)), parts.length > 2 ? Float.parseFloat(parts[2]) : 2.5F);
            break;
         case "hold":
            WingPose wingPose = new WingPose();
            wingPose.raise = (float)Math.toRadians(Float.parseFloat(parts[1]));
            wingPose.stroke = (float)Math.toRadians(Float.parseFloat(parts[2]));
            wingPose.fold = Float.parseFloat(parts[3]);
            wingPose.twist = parts.length > 4 ? (float)Math.toRadians(Float.parseFloat(parts[4])) : 0.0F;
            wingPose.fan = parts.length > 5 ? Float.parseFloat(parts[5]) : 0.0F;
            RIG.hold(wingPose);
            break;
         case "release":
            RIG.hold(null);
            break;
         case "knob":
         case "grab":
         case "drag":
         case "let":
            WingWardrobe.dev(parts);
            break;
         case "freeze":
            RIG.freeze(parts.length > 1 ? Float.parseFloat(parts[1]) : RIG.time());
            break;
         case "unfreeze":
            RIG.freeze(-1.0F);
            break;
         case "design":
            devDesign = parts[1].equals("off") ? null : WingDesign.byLabel(parts[1]);
            break;
         case "elytra":
            ClientPlayerEntity player = MinecraftClient.getInstance().player;
            if (player != null && player.checkGliding()) {
               player.networkHandler.sendPacket(new ClientCommandC2SPacket(player, Mode.START_FALL_FLYING));
            }
            break;
         case "dump":
            try {
               WingTextures.dump(Path.of("wings-atlas"));
               KothBase.LOGGER.info("Wings: atlases saved to wings-atlas/");
            } catch (IOException exception) {
               KothBase.LOGGER.error("Wings: could not save the atlases", exception);
            }
            break;
         default:
            KothBase.LOGGER
               .info(
                  "Wings: design {} ready {} quads {} left raise {} stroke {} fold {} tip {} {} {}",
                  new Object[]{
                     shown().label,
                     WingTextures.ready(),
                     MESH.quads(),
                     Math.toDegrees(RIG.left.raise),
                     Math.toDegrees(RIG.left.stroke),
                     RIG.left.fold,
                     DRAWN[0],
                     DRAWN[1],
                     DRAWN[2]
                  }
               );
      }
   }
}
