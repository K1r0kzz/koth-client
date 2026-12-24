package dev.koth.visuals.packages.client.hand;

import dev.koth.visuals.hud.animation.Spring;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.impl.player.HandMovementModule;
import dev.koth.visuals.player.hand.HandTrailRenderer;
import dev.koth.visuals.player.hand.PlacementPreset;
import dev.koth.visuals.player.hand.SwingStyle;
import dev.koth.visuals.mixin.LivingEntityInvokerMixin;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.setting.NumberSetting;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerLikeState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import dev.koth.visuals.annotations.Nullable;

public final class HandMovement {
   static final float PIVOT_X = 0.56F;
   static final float PIVOT_Y = -0.52F;
   static final float PIVOT_Z = -0.72F;
   private static final float BODY_Y = -0.55F;
   private static final float BODY_Z = -0.72F;
   private static final float FADE_SECONDS = 0.35F;
   private static final float DEMO_SWING_PERIOD = 1.05F;
   private static long lastNanos;
   private static float dt;
   private static double clock;
   private static float fadeLinear;
   private static float fade;
   private static boolean placementSettled;
   private static final float[] mainShown = new float[]{0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F};
   private static final float[] offShown = new float[]{0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F};
   private static final float[] mainVelocity = new float[7];
   private static final float[] offVelocity = new float[7];
   private static String lastPreset = "";
   private static final SwingChain MAIN = new SwingChain();
   private static final SwingChain OFF = new SwingChain();
   private static final SwingStyle.SwingTransform scratch = new SwingStyle.SwingTransform();
   private static boolean swayReady;
   private static float swayPitch;
   private static float swayYaw;
   private static float swayPitchVelocity;
   private static float swayYawVelocity;
   private static float lagPitch;
   private static float lagYaw;
   private static final Spring STRAFE = new Spring(0.0F, 90.0F, 14.0F);
   private static final Spring FORWARD = new Spring(0.0F, 80.0F, 15.0F);
   private static final Spring RISE = new Spring(0.0F, 70.0F, 13.0F);
   private static final Spring LANDING = new Spring(0.0F, 170.0F, 12.0F);
   private static final Spring BREATH = Spring.smooth(0.0F);
   private static boolean wasOnGround = true;
   private static float lastFall;
   private static boolean demoSwing;
   private static boolean demoWalk;
   private static float demoSwingTimer;
   private static float demoWalkDistance;
   private static final Spring DEMO_WALK = Spring.smooth(0.0F);
   @Nullable
   private static ItemStack preview;
   private static boolean previewEmpty;
   private static float frozen = -1.0F;
   private static double hitAt = Double.NEGATIVE_INFINITY;
   private static float hitCooldown = 12.5F;
   private static double traceUntil = Double.NEGATIVE_INFINITY;
   private static double traceFrom;

   private HandMovement() {
   }

   private static HandMovementModule module() {
      return ModuleManager.HAND_MOVEMENT;
   }

   public static boolean active() {
      return fade > 0.0F;
   }

   public static boolean swingsOwned() {
      return module().enabled();
   }

   public static double clock() {
      return clock;
   }

   public static void frame() {
      long now = System.nanoTime();
      boolean continuous = lastNanos != 0L && now - lastNanos < 500000000L;
      dt = continuous ? Math.min((float)(now - lastNanos) / 1.0E9F, 0.1F) : 0.0F;
      lastNanos = now;
      clock = clock + dt;
      HandMovementModule handMovementModule = module();
      boolean enabled = handMovementModule.enabled();
      fadeLinear = continuous ? approach(fadeLinear, enabled ? 1.0F : 0.0F, dt / 0.35F) : (enabled ? 1.0F : 0.0F);
      fade = fadeLinear * fadeLinear * (3.0F - 2.0F * fadeLinear);
      presets(handMovementModule);
      ease(handMovementModule.main, mainShown, mainVelocity);
      ease(handMovementModule.offPlacement(), offShown, offVelocity);
      placementSettled = true;
      MinecraftClient client = MinecraftClient.getInstance();
      ClientPlayerEntity player = client.player;
      if (player == null) {
         swayReady = false;
      } else {
         sway(player);
         momentum(player);
         demo();
      }
   }

   private static void presets(HandMovementModule handMovementModule) {
      String text = handMovementModule.preset.get();
      if (!text.equals(lastPreset) && !lastPreset.isEmpty()) {
         handMovementModule.choosePreset(text);
      }

      String name = "Custom";

      for (PlacementPreset.Preset preset : PlacementPreset.ALL) {
         if (handMovementModule.edited().matches(preset.values())) {
            name = preset.name();
         }
      }

      handMovementModule.preset.set(name);
      lastPreset = name;
   }

   private static void ease(HandMovementModule.HandTransform main, float[] shown, float[] velocity) {
      NumberSetting[] all = main.all();
      if (!placementSettled) {
         for (int i = 0; i < 7; i++) {
            shown[i] = all[i].floatValue();
            velocity[i] = 0.0F;
         }
      } else {
         float remaining = dt;

         while (remaining > 0.0F) {
            float step = Math.min(remaining, 0.004166667F);

            for (int j = 0; j < 7; j++) {
               float target = all[j].floatValue();
               float accel = 260.0F * (target - shown[j]) - 30.0F * velocity[j];
               velocity[j] += accel * step;
               shown[j] += velocity[j] * step;
            }

            remaining -= step;
         }
      }
   }

   private static void sway(ClientPlayerEntity player) {
      float pitch = player.getPitch(1.0F);
      float yaw = player.getYaw(1.0F);
      if (!swayReady || Math.abs(pitch - swayPitch) > 120.0F || Math.abs(yaw - swayYaw) > 240.0F) {
         swayPitch = pitch;
         swayYaw = yaw;
         swayYawVelocity = 0.0F;
         swayPitchVelocity = 0.0F;
         swayReady = true;
      }

      float stiffness = 380.0F;
      float damping = 27.0F;
      float remaining = dt;

      while (remaining > 0.0F) {
         float step = Math.min(remaining, 0.004166667F);
         swayPitchVelocity = swayPitchVelocity + (stiffness * (pitch - swayPitch) - damping * swayPitchVelocity) * step;
         swayYawVelocity = swayYawVelocity + (stiffness * (yaw - swayYaw) - damping * swayYawVelocity) * step;
         swayPitch = swayPitch + swayPitchVelocity * step;
         swayYaw = swayYaw + swayYawVelocity * step;
         remaining -= step;
      }

      lagPitch = Math.clamp(pitch - swayPitch, -45.0F, 45.0F);
      lagYaw = Math.clamp(yaw - swayYaw, -45.0F, 45.0F);
   }

   private static void momentum(ClientPlayerEntity player) {
      Vec3d velocity = player.getVelocity();
      float yawRadians = player.getYaw() * (float) (Math.PI / 180.0);
      float strafe = (float)(-velocity.x * Math.cos(yawRadians) - velocity.z * Math.sin(yawRadians));
      float forward = (float)(-velocity.x * Math.sin(yawRadians) + velocity.z * Math.cos(yawRadians));
      boolean flying = player.getAbilities().flying;
      float rise = !flying && !player.isOnGround() ? (float)velocity.y : 0.0F;
      if (player.hasVehicle() || player.isSpectator()) {
         rise = 0.0F;
         forward = 0.0F;
         strafe = 0.0F;
      }

      float demoWeight = DEMO_WALK.value();
      forward += demoWeight * 0.21F;
      STRAFE.target(Math.clamp(strafe, -0.4F, 0.4F)).update(dt);
      FORWARD.target(Math.clamp(forward, -0.4F, 0.4F)).update(dt);
      RISE.target(Math.clamp(rise, -1.2F, 0.6F)).update(dt);
      boolean onGround = player.isOnGround();
      if (onGround && !wasOnGround && lastFall < -0.25F) {
         LANDING.impulse(-Math.min(1.6F, -lastFall * 1.3F));
      }

      wasOnGround = onGround;
      lastFall = (float)velocity.y;
      LANDING.target(0.0F).update(dt);
      boolean idle = Math.abs(strafe) + Math.abs(forward) < 0.02F && rise == 0.0F && !player.isUsingItem();
      BREATH.target(idle && demoWeight < 0.05F ? 1.0F : 0.0F).update(dt * 0.6F);
   }

   private static void demo() {
      DEMO_WALK.target(demoWalk ? 1.0F : 0.0F).update(dt);
      if (DEMO_WALK.value() > 0.001F) {
         demoWalkDistance = demoWalkDistance + dt * 2.6F * DEMO_WALK.value();
      }

      if (demoSwing) {
         demoSwingTimer = demoSwingTimer - dt;
         if (demoSwingTimer <= 0.0F) {
            hitOnce();
            demoSwingTimer = Math.max(1.05F, hitCooldown / 20.0F + 0.45F);
         }
      }
   }

   public static void onSwing(Hand hand, int swingTicks) {
      if (frozen < 0.0F) {
         startSwing(hand, swingTicks);
      }
   }

   private static void startSwing(Hand hand, int swingTicks) {
      HandMovementModule handMovementModule = module();
      float duration = Math.max(1, swingTicks) * 0.05F / handMovementModule.swingSpeed.floatValue();
      track(hand).push(clock, duration, handMovementModule.swingStyle(), handMovementModule.swingAmount.floatValue());
   }

   private static SwingChain track(Hand hand) {
      return hand == Hand.MAIN_HAND ? MAIN : OFF;
   }

   public static void swingAt(Hand hand, boolean arm, double swingAtClock, SwingStyle.SwingTransform scratch) {
      if (frozen >= 0.0F) {
         HandMovementModule handMovementModule = module();
         float deltaFrozen = Math.max(0.0F, frozen - (float)(clock - swingAtClock) / 0.3F);
         if (hand == Hand.MAIN_HAND) {
            if (arm) {
               handMovementModule.swingStyle().arm(deltaFrozen, handMovementModule.swingAmount.floatValue(), scratch);
            } else {
               handMovementModule.swingStyle().item(deltaFrozen, handMovementModule.swingAmount.floatValue(), scratch);
            }
         } else {
            scratch.rest(45.0F);
         }
      } else {
         track(hand).evaluate(swingAtClock, arm, scratch);
      }
   }

   public static boolean swingingWithin(Hand hand, float windowSeconds) {
      return frozen >= 0.0F ? hand == Hand.MAIN_HAND : track(hand).within(clock, windowSeconds);
   }

   public static Hand lastSwung() {
      return OFF.lastStart() > MAIN.lastStart() ? Hand.OFF_HAND : Hand.MAIN_HAND;
   }

   public static float swingSeconds(Hand hand) {
      float duration = track(hand).lastDuration();
      return duration > 0.0F ? duration : 0.3F / module().swingSpeed.floatValue();
   }

   public static void beginHands(MatrixStack matrices, float tickDelta, ClientPlayerEntity player) {
      if (active()) {
         HandMovementModule handMovementModule = module();
         MinecraftClient client = MinecraftClient.getInstance();
         Entity cameraEntity = client.getCameraEntity();
         boolean bobbing = client.options.getBobView().getValue() && cameraEntity instanceof AbstractClientPlayerEntity;
         if (bobbing) {
            ClientPlayerLikeState state = ((AbstractClientPlayerEntity)cameraEntity).getState();
            float distance = state.getReverseLerpedDistanceMoved(tickDelta);
            float movement = state.lerpMovement(tickDelta);
            float bobScale = 1.0F + (handMovementModule.bobbing.floatValue() - 1.0F) * fade;
            if (Math.abs(bobScale - 1.0F) > 0.001F && movement > 0.0F) {
               Matrix4f invert = bob(new Matrix4f(), distance, movement, 1.0F).invert();
               matrices.multiplyPositionMatrix(bob(invert, distance, movement, bobScale));
            }

            float demoWeight = DEMO_WALK.value();
            if (demoWeight > 0.001F) {
               matrices.multiplyPositionMatrix(bob(new Matrix4f(), demoWalkDistance, 0.1F * demoWeight, bobScale));
            }
         }

         float momentumAmount = handMovementModule.momentum.floatValue() * fade;
         float breathing = handMovementModule.breathing.floatValue() * fade * BREATH.value();
         float beginHandsClock = (float)clock;
         float strafe = STRAFE.value();
         float forward = FORWARD.value();
         float rise = RISE.value();
         float landing = LANDING.value();
         float offsetX = -strafe * 0.16F * momentumAmount;
         float offsetY = (-rise * 0.05F + landing * 0.05F - forward * 0.05F) * momentumAmount + breathing * 0.01F * (float)Math.sin(beginHandsClock * 1.75F);
         float offsetZ = forward * 0.14F * momentumAmount;
         float roll = strafe * 18.0F * momentumAmount;
         float pitch = (landing * 5.0F + rise * 3.0F) * momentumAmount + breathing * 1.1F * (float)Math.sin(beginHandsClock * 1.75F - 0.9F);
         if (Math.abs(offsetX) + Math.abs(offsetY) + Math.abs(offsetZ) + Math.abs(roll) + Math.abs(pitch) > 1.0E-5F) {
            matrices.translate(offsetX, offsetY, offsetZ);
            matrices.translate(0.0F, -0.55F, -0.72F);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(roll));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
            matrices.translate(0.0F, 0.55F, 0.72F);
         }
      }
   }

   private static Matrix4f bob(Matrix4f matrix4f, float walk, float movement, float scale) {
      float amplitude = movement * scale;
      float angle = walk * (float) Math.PI;
      matrix4f.translate(MathHelper.sin(angle) * amplitude * 0.5F, -Math.abs(MathHelper.cos(angle) * amplitude), 0.0F);
      matrix4f.rotate(RotationAxis.POSITIVE_Z.rotationDegrees(MathHelper.sin(angle) * amplitude * 3.0F));
      matrix4f.rotate(RotationAxis.POSITIVE_X.rotationDegrees(Math.abs(MathHelper.cos(angle - 0.2F) * amplitude) * 5.0F));
      return matrix4f;
   }

   public static float swayPitch(float pitch) {
      return active() ? MathHelper.lerp(fade, pitch, lagPitch * 0.1F * module().sway.floatValue()) : pitch;
   }

   public static float swayYaw(float yaw) {
      return active() ? MathHelper.lerp(fade, yaw, lagYaw * 0.1F * module().sway.floatValue()) : yaw;
   }

   public static void place(MatrixStack matrices, Hand hand, int side) {
      if (active()) {
         float[] shown = hand == Hand.MAIN_HAND ? mainShown : offShown;
         float x = shown[0] * fade;
         float y = shown[1] * fade;
         float z = shown[2] * fade;
         float pitch = shown[3] * fade;
         float amount = shown[4] * fade;
         float roll = shown[5] * fade;
         float scale = 1.0F + (shown[6] - 1.0F) * fade;
         if (!(Math.abs(x) + Math.abs(y) + Math.abs(z) + Math.abs(pitch) + Math.abs(amount) + Math.abs(roll) + Math.abs(scale - 1.0F) < 1.0E-5F)) {
            matrices.translate(side * x, y, -z);
            float pivotX = side * 0.56F;
            matrices.translate(pivotX, -0.52F, -0.72F);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-side * amount));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-pitch));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-side * roll));
            matrices.scale(scale, scale, scale);
            matrices.translate(-pivotX, 0.52F, 0.72F);
         }
      }
   }

   public static Matrix4f placement(Hand hand, int side, float equipProgress, Matrix4f matrix4f) {
      matrix4f.identity();
      if (!active()) {
         return matrix4f;
      } else {
         float[] shown = hand == Hand.MAIN_HAND ? mainShown : offShown;
         float alpha = fade * equipProgress;
         float scale = 1.0F + (shown[6] - 1.0F) * alpha;
         float pivotX = side * 0.56F;
         return matrix4f.translate(side * shown[0] * alpha, shown[1] * alpha, -shown[2] * alpha)
            .translate(pivotX, -0.52F, -0.72F)
            .rotateY((float)Math.toRadians(-side * shown[4] * alpha))
            .rotateX((float)Math.toRadians(-shown[3] * alpha))
            .rotateZ((float)Math.toRadians(-side * shown[5] * alpha))
            .scale(scale)
            .translate(-pivotX, 0.52F, 0.72F);
      }
   }

   public static float equip(Hand hand, float equipProgress) {
      if (active() && !(equipProgress <= 0.0F)) {
         HandMovementModule handMovementModule = module();
         String text = handMovementModule.equip.get();

         float eased = switch (text) {
            case "Smooth" -> equipProgress * equipProgress * (3.0F - 2.0F * equipProgress);
            case "Instant" -> 0.0F;
            default -> equipProgress;
         };
         float[] shown = hand == Hand.MAIN_HAND ? mainShown : offShown;
         float offset = (1.0F + Math.max(0.0F, shown[1]) * 1.6F) / Math.max(0.4F, shown[6]);
         return MathHelper.lerp(fade, equipProgress, eased * offset);
      } else {
         return equipProgress;
      }
   }

   public static boolean instantSwitch() {
      return module().enabled() && module().equip.is("Instant");
   }

   public static boolean cooldownDip() {
      return !module().enabled() || module().cooldownDip.enabled();
   }

   public static boolean emptyHandShown() {
      return !module().enabled() || module().emptyHand.enabled();
   }

   public static boolean swingItem(MatrixStack matrices, Hand hand, int side) {
      if (!swingsOwned()) {
         return false;
      } else {
         HandTrailRenderer.swingFrom(matrices, hand, side, false);
         swingAt(hand, false, clock, scratch);
         scratch.applyItem(matrices, side);
         return true;
      }
   }

   public static void armPose(MatrixStack matrices, Hand hand, int side, float equipProgress) {
      matrices.translate(side * 0.64000005F, -0.6F + equipProgress * -0.6F, -0.71999997F);
      HandTrailRenderer.swingFrom(matrices, hand, side, true);
      swingAt(hand, true, clock, scratch);
      scratch.applyArm(matrices, side);
      matrices.translate(side * -1.0F, 3.6F, 3.5F);
      matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 120.0F));
      matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(200.0F));
      matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -135.0F));
      matrices.translate(side * 5.6F, 0.0F, 0.0F);
   }

   @Nullable
   public static ItemStack preview(Hand hand) {
      if (hand != Hand.MAIN_HAND) {
         return null;
      } else {
         return previewEmpty ? ItemStack.EMPTY : preview;
      }
   }

   public static void setPreview(@Nullable ItemStack stack) {
      preview = stack != null && !stack.isEmpty() ? stack : null;
      previewEmpty = stack != null && stack.isEmpty();
   }

   public static void setDemoSwing(boolean swing) {
      if (swing && !demoSwing) {
         demoSwingTimer = 0.25F;
      }

      demoSwing = swing;
   }

   public static boolean demoSwing() {
      return demoSwing;
   }

   public static void setDemoWalk(boolean walk) {
      demoWalk = walk;
   }

   public static boolean demoWalk() {
      return demoWalk;
   }

   public static void hitOnce() {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      if (player != null) {
         ItemStack stack = preview(Hand.MAIN_HAND);
         if (stack == null) {
            startSwing(Hand.MAIN_HAND, ((LivingEntityInvokerMixin)player).kothv$swingDuration());
            hitCooldown = player.getAttackCooldownProgressPerTick();
         } else {
            startSwing(Hand.MAIN_HAND, swingTicks(player, stack));
            hitCooldown = cooldownTicks(player, stack);
         }

         hitAt = clock;
      }
   }

   private static int swingTicks(ClientPlayerEntity player, ItemStack stack) {
      int base = stack.getSwingAnimation().duration();
      if (StatusEffectUtil.hasHaste(player)) {
         return base - (1 + StatusEffectUtil.getHasteAmplifier(player));
      } else {
         StatusEffectInstance statusEffect = player.getStatusEffect(StatusEffects.MINING_FATIGUE);
         return statusEffect != null ? base + (1 + statusEffect.getAmplifier()) * 2 : base;
      }
   }

   private static float cooldownTicks(ClientPlayerEntity player, ItemStack stack) {
      double attackSpeed = (stack.getOrDefault(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT))
         .applyOperations(EntityAttributes.ATTACK_SPEED, player.getAttributeBaseValue(EntityAttributes.ATTACK_SPEED), EquipmentSlot.MAINHAND);
      return (float)(20.0 / Math.max(0.05, attackSpeed));
   }

   public static float studioLowered(ItemStack stack) {
      double ticks = (clock - hitAt) / 0.05;
      if (ticks >= 0.0 && !(ticks > hitCooldown + 12.0)) {
         int elapsedTicks = (int)ticks;
         boolean dip = cooldownDip();
         float previous = 1.0F;
         float current = 1.0F;

         for (int i = 0; i <= elapsedTicks; i++) {
            float progress = Math.min(1.0F, (i + 1) / hitCooldown);
            previous = current;
            current += MathHelper.clamp((dip ? progress * progress * progress : 1.0F) - current, -0.4F, 0.4F);
            if (current >= 1.0F && i + 1 >= hitCooldown) {
               if (i < elapsedTicks) {
                  previous = 1.0F;
               }
               break;
            }
         }

         float lowered = MathHelper.lerp((float)(ticks - elapsedTicks), previous, current);
         return MinecraftClient.getInstance().getItemModelManager().getSwapAnimationScale(stack) * (1.0F - lowered);
      } else {
         return 0.0F;
      }
   }

   public static void trace(float seconds) {
      traceFrom = clock;
      traceUntil = clock + seconds;
   }

   public static void traceLowered(float loweredValue) {
      if (clock <= traceUntil) {
         KothBase.LOGGER.info("Hand trace {} ms: lowered {}", Math.round((clock - traceFrom) * 1000.0), String.format(Locale.ROOT, "%.4f", loweredValue));
      }
   }

   public static void freeze(float freezeFrozen) {
      frozen = freezeFrozen;
   }

   public static float[] shown(Hand hand) {
      return hand == Hand.MAIN_HAND ? mainShown : offShown;
   }

   private static float approach(float current, float target, float maxStep) {
      return current < target ? Math.min(target, current + maxStep) : Math.max(target, current - maxStep);
   }
}
