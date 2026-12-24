package dev.koth.visuals.packages.client.sword;

import dev.koth.visuals.module.impl.cosmetics.knives.KnifeKind;
import dev.koth.visuals.module.impl.cosmetics.knives.KnifeRegistry;
import dev.koth.visuals.module.impl.cosmetics.KnivesModule;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;

public final class SwingController {
   private static final float CALM_HIT = 3.0F;
   private static final float CALM_SWING = 1.2F;
   private static final float CALM_HURT = 2.0F;
   private static final double STILL = 4.0E-4;
   private static final double WALKING = 0.01;
   private static final Random RANDOM = new Random();
   private static final Set<SoundEvent> SWORD_SOUNDS = Set.of(
      SoundEvents.ENTITY_PLAYER_ATTACK_CRIT,
      SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK,
      SoundEvents.ENTITY_PLAYER_ATTACK_NODAMAGE,
      SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,
      SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,
      SoundEvents.ENTITY_PLAYER_ATTACK_WEAK
   );
   private static final SwingController.SwingMemory[] HANDS = new SwingController.SwingMemory[]{new SwingController.SwingMemory(), new SwingController.SwingMemory()};
   private static Object level;
   private static Object player;
   private static long calmUntil;
   private static long lastAttack;
   private static float charge = 1.0F;
   private static boolean struck;
   private static int hurtTime;
   private static boolean held;

   private SwingController() {
   }

   public static void reset() {
      for (Hand hand : Hand.values()) {
         HANDS[hand.ordinal()].clear(hand);
      }

      player = null;
      level = null;
   }

   public static void tick(MinecraftClient client) {
      if (client.world != level || client.player != player || !KnifeRegistry.module().enabled()) {
         reset();
         level = client.world;
         player = client.player;
      }

      if (client.player != null) {
         if (client.player.hurtTime > hurtTime) {
            calm(2.0F);
         }

         hurtTime = client.player.hurtTime;
         boolean isFirstPerson = client.options.getPerspective().isFirstPerson() && client.player.isAlive() && !client.player.isSpectator();

         for (Hand hand : Hand.values()) {
            if (!isFirstPerson || !KnifeRegistry.shows(client.player.getStackInHand(hand), hand)) {
               HANDS[hand.ordinal()].clear(hand);
            }
         }
      }
   }

   public static boolean otherHandFree(Hand hand) {
      MinecraftClient client = MinecraftClient.getInstance();
      return hand == Hand.MAIN_HAND && client.player != null && client.player.getOffHandStack().isEmpty();
   }

   static float frame(Hand hand, ItemStack stack, KnifeKind kind, float attack) {
      SwingController.SwingMemory swingMemory = HANDS[hand.ordinal()];
      MinecraftClient client = MinecraftClient.getInstance();
      KnivesModule module = KnifeRegistry.module();
      long last = System.nanoTime();
      float deltaLast = swingMemory.last == 0L ? 0.0F : Math.min(0.1F, (float)(last - swingMemory.last) / 1.0E9F);
      swingMemory.last = last;
      if (swingMemory.item != stack.getItem() || swingMemory.kind != kind) {
         if (swingMemory.kind != null && swingMemory.kind != kind) {
            swingMemory.kind.reset(hand);
         }

         kind.reset(hand);
         swingMemory.item = stack.getItem();
         swingMemory.kind = kind;
         swingMemory.idle = 0.0F;
         swingMemory.queued = false;
         if (module.draw.enabled() && !held()) {
            kind.play(hand, KnifeKind.AnimationKind.DRAW);
         }
      }

      if (client.isPaused()) {
         return 0.0F;
      } else if (held()) {
         return deltaLast;
      } else {
         boolean shouldBusy = attack > 0.001F
            || client.player == null
            || client.player.handSwinging
            || client.player.isUsingItem()
            || client.currentScreen != null
            || client.getOverlay() != null
            || !client.isWindowFocused();
         if (shouldBusy) {
            if (!swingMemory.cancelled && kind.busy(hand)) {
               kind.cancel(hand);
            }

            swingMemory.cancelled = true;
            swingMemory.queued = false;
            swingMemory.idle = swingMemory.walked = 0.0F;
            return deltaLast;
         } else {
            swingMemory.cancelled = false;
            double horizontalLengthSquared = client.player.getVelocity().horizontalLengthSquared();
            boolean fighting = !fighting() && !client.options.attackKey.isPressed();
            boolean sameHand = hand == preferredHand(client);
            boolean busy = kind.busy(hand);
            if (busy) {
               swingMemory.idle = swingMemory.walked = 0.0F;
               if (swingMemory.queued && kind.canHandOver(hand)) {
                  swingMemory.queued = false;
                  kind.play(hand, KnifeKind.AnimationKind.INSPECT);
               }

               return deltaLast;
            } else if (swingMemory.queued) {
               swingMemory.queued = false;
               kind.play(hand, KnifeKind.AnimationKind.INSPECT);
               return deltaLast;
            } else {
               boolean belowHorizontalLengthSquared = horizontalLengthSquared < 4.0E-4 && client.player.isOnGround();
               swingMemory.idle = belowHorizontalLengthSquared ? swingMemory.idle + deltaLast : 0.0F;
               if (walking(client)) {
                  swingMemory.walked += deltaLast;
               }

               if (swingMemory.walkWait <= 0.0F) {
                  swingMemory.walkWait = module.walkInterval.get().floatValue() * (0.75F + 0.6F * RANDOM.nextFloat());
               }

               if (sameHand && fighting && module.idleTricks.enabled() && swingMemory.idle >= module.interval.get()) {
                  swingMemory.idle = 0.0F;
                  kind.play(hand, KnifeKind.AnimationKind.IDLE);
               } else if (sameHand && fighting && module.walkTricks.enabled() && swingMemory.walked >= swingMemory.walkWait && walking(client)) {
                  swingMemory.walked = swingMemory.walkWait = 0.0F;
                  kind.play(hand, KnifeKind.AnimationKind.WALK);
               }

               return deltaLast;
            }
         }
      }
   }

   private static boolean walking(MinecraftClient client) {
      ClientPlayerEntity player = client.player;
      double lastX = player.getX() - player.lastX;
      double lastZ = player.getZ() - player.lastZ;
      return player.isOnGround() && lastX * lastX + lastZ * lastZ > 0.01 && !player.hasVehicle() && !player.isTouchingWater() && !player.isGliding() && !player.isSwimming();
   }

   private static Hand preferredHand(MinecraftClient client) {
      return KnifeRegistry.shows(client.player.getMainHandStack(), Hand.MAIN_HAND) ? Hand.MAIN_HAND : Hand.OFF_HAND;
   }

   public static void onKey(int keyCode) {
      if (KnifeRegistry.module().enabled() && KnifeRegistry.module().inspectKey.matches(keyCode)) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null && client.currentScreen == null && client.options.getPerspective().isFirstPerson() && !client.player.isUsingItem()) {
            Hand hand = preferredHand(client);
            SwingController.SwingMemory swingMemory = HANDS[hand.ordinal()];
            if (swingMemory.kind != null) {
               if (swingMemory.kind.busy(hand)) {
                  swingMemory.queued = true;
               } else {
                  swingMemory.kind.play(hand, KnifeKind.AnimationKind.INSPECT);
               }
            }
         }
      }
   }

   public static void onSwing() {
      for (Hand hand : Hand.values()) {
         SwingController.SwingMemory swingMemory = HANDS[hand.ordinal()];
         if (swingMemory.kind != null && swingMemory.kind.busy(hand)) {
            swingMemory.kind.cancel(hand);
         }

         swingMemory.queued = false;
      }
   }

   private static boolean knifeAttacks(PlayerEntity player) {
      return player != null && player == MinecraftClient.getInstance().player && KnifeRegistry.shows(player.getMainHandStack(), Hand.MAIN_HAND);
   }

   private static void calm(float seconds) {
      long now = System.nanoTime() + (long)(seconds * 1.0E9);
      if (calmUntil == 0L || now - calmUntil > 0L) {
         calmUntil = now;
      }
   }

   public static boolean fighting() {
      return calmUntil != 0L && System.nanoTime() - calmUntil < 0L;
   }

   public static void attackStarts() {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      charge = player != null ? player.getAttackCooldownProgress(0.5F) : 1.0F;
      struck = false;
   }

   public static void attackSwings() {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      if (!struck && knifeAttacks(player)) {
         calm(1.2F);
         lastAttack = System.nanoTime();
         swish(charge);
         KnifeKind kind = HANDS[Hand.MAIN_HAND.ordinal()].kind;
         if (kind != null) {
            kind.attack(Hand.MAIN_HAND, false, false, charge);
         }
      }

      struck = false;
   }

   public static void onAttack(PlayerEntity player, Entity entity) {
      if (knifeAttacks(player)) {
         struck = true;
         float attackCooldownProgress = player.getAttackCooldownProgress(0.5F);
         boolean aboveAttackCooldownProgress = attackCooldownProgress > 0.9F;
         boolean shouldAttack = aboveAttackCooldownProgress
            && player.fallDistance > 0.0
            && !player.isOnGround()
            && !player.isClimbing()
            && !player.isTouchingWater()
            && !player.hasBlindnessEffect()
            && !player.hasVehicle()
            && entity instanceof LivingEntity
            && !player.isSprinting();
         calm(3.0F);
         lastAttack = System.nanoTime();
         swish(attackCooldownProgress);
         SwordSounds.attack("hit", aboveAttackCooldownProgress ? 0.95F : 0.45F + 0.4F * attackCooldownProgress, aboveAttackCooldownProgress && player.isSprinting() ? 0.92F : (aboveAttackCooldownProgress ? 1.0F : 1.1F));
         if (shouldAttack) {
            SwordSounds.attack("crit", 0.8F, 1.0F);
         }

         KnifeKind kind = HANDS[Hand.MAIN_HAND.ordinal()].kind;
         if (kind != null) {
            kind.attack(Hand.MAIN_HAND, true, shouldAttack, attackCooldownProgress);
         }
      }
   }

   private static void swish(float charge) {
      SwordSounds.attack("swing", charge > 0.9F ? 0.85F : 0.4F + 0.4F * charge, charge > 0.9F ? 1.0F : 1.08F);
   }

   public static boolean mutes(RegistryEntry<SoundEvent> registryEntry, double x, double y, double z) {
      // The knives are silent, so the sword is always heard.
      return false;
   }

   public static void hold(boolean holdHeld) {
      held = holdHeld;
   }

   public static boolean held() {
      return held;
   }

   public static boolean play(KnifeKind.AnimationKind animationKind) {
      SwingController.SwingMemory swingMemory = HANDS[Hand.MAIN_HAND.ordinal()];
      return swingMemory.kind != null && swingMemory.kind.play(Hand.MAIN_HAND, animationKind);
   }

   private static final class SwingMemory {
      Object item;
      KnifeKind kind;
      long last;
      float idle;
      float walked;
      float walkWait;
      boolean queued;
      boolean cancelled;

      void clear(Hand hand) {
         if (this.kind != null) {
            this.kind.reset(hand);
         }

         this.item = null;
         this.kind = null;
         this.last = 0L;
         this.idle = this.walked = this.walkWait = 0.0F;
         this.queued = this.cancelled = false;
      }
   }
}
