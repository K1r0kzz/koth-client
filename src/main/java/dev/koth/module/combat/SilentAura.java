package dev.koth.module.combat;

import dev.koth.combat.Keys;
import dev.koth.combat.Port;
import dev.koth.combat.PortModule;
import dev.koth.combat.Render3D;
import dev.koth.combat.Targets;
import dev.koth.module.KothRuntimeModules;
import dev.koth.module.combat.silentaura.SilentAuraAimJitter;
import dev.koth.module.combat.silentaura.SilentAuraEntityIdComparator;
import dev.koth.module.combat.silentaura.SilentAuraRotationController;
import dev.koth.module.mace.AutoMace;
import dev.koth.simon.control.SharedModuleControlClaims;
import dev.koth.simon.input.AttackKeyController;
import dev.koth.simon.rotation.AdaptiveRotationController;
import dev.koth.simon.rotation.MouseRotationController;
import dev.koth.simon.rotation.RotationAngles;
import dev.koth.simon.rotation.RotationControlClaim;
import dev.koth.simon.rotation.RotationManager;
import dev.koth.simon.utils.EntityAngleComparator;
import dev.koth.simon.utils.EntityArmorValueComparator;
import dev.koth.simon.utils.EntityDistanceComparator;
import dev.koth.simon.utils.EntityEquipmentValueComparator;
import dev.koth.simon.utils.EntityHealthComparator;
import dev.koth.simon.utils.ItemLimit;
import dev.koth.simon.utils.MathUtil;
import dev.koth.simon.utils.RotationUtil;
import dev.koth.simon.utils.TimerUtil;
import java.util.ArrayList;
import java.util.Random;
import dev.koth.mixin.SimonKeyBindingAccessor;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.mob.AmbientEntity;
import net.minecraft.entity.mob.GhastEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.SnowGolemEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.MaceItem;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * chat-v4 gg.simon.module.combat.SilentAura, copied line for line onto KOTH (Fabric 1.21.11, Yarn).
 * Trigger click mode only (the CPS clicker, SilentAuraClicker, is not ported). Aiming goes through the chat-v4
 * Silent Aim system in dev.koth.simon.rotation; the attack is the vanilla attack key (AttackKeyController).
 * Settings: chat-v4 values -> KOTH settings of the same name in pvp-port-settings.json.
 */
public final class SilentAura extends PortModule {
   public static final String NAME = "Silent Aura";
   private static SilentAura instance;
   private final SilentAuraAimJitter xJitter;
   private long nextBreakBlockTime = 0L;
   private final SilentAuraAimJitter pitchJitter;
   private boolean perfectSwingAttackPending = false;
   private float yawIntegralScale = 1.0F;
   private AdaptiveRotationController rotationController;
   private final RotationControlClaim rotationClaim;
   private LivingEntity target = null;
   private boolean readyToAttack;
   private float yawIntegral = 0.0F;
   private float pitchIntegral = 0.0F;
   private float pitchProportionalScale = 1.0F;
   private boolean onTarget = false;
   private final SilentAuraAimJitter zJitter;
   private boolean breakingBlocks;
   private boolean toggledOff = false;
   private int earlyHitTicks = 0;
   private long mouseOverTime = 0L;
   private boolean hasBeenHit = false;
   private boolean hasClickedOnce = false;
   private boolean wasReadyToAttack = false;
   private boolean attackMissPending = false;
   private boolean mouseDown = false;
   private boolean attackCanceled = false;
   private final TimerUtil clickTimer = new TimerUtil();
   private int playerHurtTime = 0;
   private boolean lastOnTarget = false;
   private int mouseOverTicks = -1;
   private long mouseOverDelayTarget = 0L;
   private final TimerUtil mouseOverTimer = new TimerUtil();
   private int firstHitTargetId = -1;
   private boolean waitingForFirstHit = false;
   private boolean selectFirstHitWaiting = false;
   private final TimerUtil firstHitTimer = new TimerUtil();
   private final Random random;
   private final TimerUtil breakBlocksTimer;
   private float yawProportionalScale = 1.0F;
   private float pitchIntegralScale = 1.0F;
   private boolean deathHandled = false;

   public LivingEntity getTarget() {
      return this.target;
   }

   public RotationControlClaim getRotationClaim() {
      return this.rotationClaim;
   }

   public float getAimSpeed() {
      return this.num("Aim Speed");
   }

   /** The current Silent Aura target, or null (used by other KOTH modules). */
   public static LivingEntity currentTarget() {
      return instance != null && instance.isEnabled() ? instance.target : null;
   }

   /** KOTH GUI: chat-v4 dependent value visibility. */
   public static boolean showsSetting(String label) {
      boolean showTarget = KothRuntimeModules.flag(NAME, "Show Target", false);
      boolean breakBlocks = KothRuntimeModules.flag(NAME, "Break Blocks", false);
      boolean breakBlocksWhitelist = KothRuntimeModules.flag(NAME, "Break Blocks Whitelist", false);
      boolean limitItems = KothRuntimeModules.flag(NAME, "Limit to Items", false);
      boolean requireMouseDown = KothRuntimeModules.flag(NAME, "Require Mouse Down", false);
      return switch (label) {
         case "Ignore Activation Click" -> requireMouseDown;
         case "Target Color", "Attack Color", "Render Type" -> showTarget;
         case "Break Blocks Delay", "Break Blocks Whitelist" -> breakBlocks;
         case "Block Breaking Items" -> breakBlocks && breakBlocksWhitelist;
         case "Allowed Items" -> limitItems;
         default -> true;
      };
   }

   // ---- chat-v4 value helpers -------------------------------------------------------------------
   /** chat-v4 RandomValue.getRandomValue(): uniform in [low, high]. */
   private double randomValue(String key) {
      Range r = this.range(key);
      float low = r.low();
      float high = r.high();
      return high <= low ? low : low + this.random.nextDouble() * (high - low);
   }

   private double maximumValue(String key) {
      return this.range(key).high();
   }

   /**
    * chat-v4 EntityTargetFilterValue.isValidTarget. Teams/AntiBot go through KOTH's bot filter (Targets.valid);
    * chat-v4's reserved entity ids and Enemy list have no KOTH counterpart.
    */
   private boolean isValidFilterTarget(Entity entity) {
      if (entity == null) {
         return false;
      } else if (!this.bool("Peaceful") && entity instanceof AmbientEntity) {
         return false;
      } else {
         ClientPlayerEntity entityPlayerSP = mc.player;
         if (entity.equals(entityPlayerSP)) {
            return false;
         } else if (!(entity instanceof LivingEntity entityLivingBase)) {
            return false;
         } else {
            if (entityLivingBase.getHealth() <= 0.0F) {
               return false;
            } else if (this.bool("Ignore Invisible") && RotationUtil.k(entityLivingBase)) {
               return false;
            } else if (this.bool("Ignore Behind Walls") && !entityPlayerSP.canSee(entity)) {
               return false;
            } else if (Targets.friend(entityLivingBase)) {
               return false;
            } else {
               boolean isPlayer = entity instanceof OtherClientPlayerEntity;
               boolean isMobEntity = entity instanceof HostileEntity
                  || entity instanceof SlimeEntity
                  || entity instanceof GhastEntity
                  || entity instanceof EnderDragonEntity;
               boolean isPeacefulEntity = entity instanceof AnimalEntity || entity instanceof VillagerEntity || entity instanceof SnowGolemEntity;
               if (isPlayer) {
                  if (!this.bool("Players")) {
                     return false;
                  } else if (this.bool("Ignore Naked") && RotationUtil.b$src$Z$reqs95(entityLivingBase)) {
                     return false;
                  } else {
                     return Targets.valid(entityLivingBase);
                  }
               } else if (isMobEntity && !this.bool("Mobs")) {
                  return false;
               } else {
                  return isPeacefulEntity && !this.bool("Peaceful")
                     ? false
                     : isMobEntity || isPeacefulEntity || this.bool("Peaceful");
               }
            }
         }
      }
   }

   @Override
   public void onRenderWorld(float tickDelta) {
      if (this.bool("Show Target") && this.target != null && mc.currentScreen == null) {
         float ringRadius = !(this.target instanceof PlayerEntity) && !(this.target instanceof OtherClientPlayerEntity) ? this.target.getWidth() : 0.7F;
         // chat-v4 Entity.c()/A()/Z(): lastTickPos + (pos - lastTickPos) * partialTicks
         double x = this.target.lastRenderX + (this.target.getX() - this.target.lastRenderX) * tickDelta;
         double y = this.target.lastRenderY + (this.target.getY() - this.target.lastRenderY) * tickDelta;
         double z = this.target.lastRenderZ + (this.target.getZ() - this.target.lastRenderZ) * tickDelta;
         int color = this.isLookingAtTarget() ? this.color("Attack Color") : this.color("Target Color");
         if (this.is("Render Type", "Ring")) {
            Render3D.cylinder(x, y, z, 50.0F, ringRadius, this.target.getHeight(), color);
         } else {
            // chat-v4 RenderUtil.k(target, 1.0, null, color, ticks): filled box, width + 0.15 each side, no outline
            double d8 = 0.15;
            double width = this.target.getWidth();
            Render3D.box(
               new Box(x - width / 2.0F - d8, y, z - width / 2.0F - d8, x - width / 2.0F - d8 + width + d8 * 2.0, y + this.target.getHeight(), z - width / 2.0F - d8 + width + d8 * 2.0),
               color,
               0
            );
         }
      }
   }

   private boolean passesItemFilter(LivingEntity target) {
      if (this.bool("Limit to Items")) {
         ItemStack itemStack = mc.player.getMainHandStack();
         return !ItemLimit.matches(itemStack, this.mode("Allowed Items")) ? false : this.isValidFilterTarget(target);
      } else {
         return this.isValidFilterTarget(target);
      }
   }

   public boolean isValidTarget(LivingEntity candidate) {
      if (candidate == null) {
         return false;
      } else if (candidate.equals(mc.player)) {
         return false;
      } else if (candidate.getHealth() <= 0.0F || candidate.isRemoved()) {
         return false;
      } else if (!this.isInRange(candidate)) {
         return false;
      } else if (RotationUtil.a(mc.player, candidate) > Math.round(this.num("Max Angle")) / 2) {
         return false;
      } else if (Targets.friend(candidate)) {
         return false;
      } else if (candidate.equals(mc.player.getVehicle())) {
         return false;
      } else {
         if (this.isTriggerMode() && this.bool("Shield Check")) {
            boolean enforceShieldCheck = true;
            // chat-v4 ShieldBreaker.hasAxeInHotbar -> KOTH Auto Shield Disabler; chat-v4 HitSwap has no KOTH module
            if (Port.enabled("Auto Shield Disabler") && hasAxeInHotbar()) {
               enforceShieldCheck = false;
            }

            AutoMace autoMace = AutoMace.instance();
            if (autoMace != null && autoMace.isEnabled() && autoMace.Z$src$Z$15nifn6()) {
               enforceShieldCheck = false;
            }

            if (enforceShieldCheck && candidate instanceof OtherClientPlayerEntity player && RotationUtil.isBlockingShield(player)) {
               return false;
            }
         }

         return this.passesItemFilter(candidate);
      }
   }

   private static boolean hasAxeInHotbar() {
      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (!stack.isEmpty() && stack.getItem() instanceof AxeItem) {
            return true;
         }
      }

      return false;
   }

   private boolean isInRange(LivingEntity target) {
      double[] aimCoordinates = this.computeAimCoords(target);
      double distance = Math.sqrt(mc.player.squaredDistanceTo(aimCoordinates[0], aimCoordinates[1], aimCoordinates[2]));
      return distance <= this.getAttackRange();
   }

   private void randomizeGainFactors() {
      this.pitchProportionalScale = 0.85F + this.random.nextFloat() * 0.3F;
      this.pitchIntegralScale = 0.85F + this.random.nextFloat() * 0.3F;
      this.yawProportionalScale = 0.8F + this.random.nextFloat() * 0.4F;
      this.yawIntegralScale = 0.85F + this.random.nextFloat() * 0.3F;
   }

   /** chat-v4: 1.9+ and Click mode Trigger. Only Trigger is ported, so always true. */
   private boolean isTriggerMode() {
      return true;
   }

   private boolean isMaceAttackReady() {
      if (!RotationUtil.u(mc.player)) {
         return false;
      } else {
         AutoMace autoMace = AutoMace.instance();
         if (autoMace != null && autoMace.isEnabled() && autoMace.d()) {
            return true;
         } else {
            ItemStack heldItem = mc.player.getMainHandStack();
            return !heldItem.isEmpty() && heldItem.getItem() instanceof MaceItem;
         }
      }
   }

   private void resetEarlyHit() {
      this.earlyHitTicks = 0;
      this.attackMissPending = false;
   }

   private void randomizeEarlyHitTicks() {
      int earlyHitChanceValue = Math.round(this.num("Early Hit Chance"));
      this.earlyHitTicks = earlyHitChanceValue > 0 && this.random.nextInt(100) < earlyHitChanceValue ? 2 + this.random.nextInt(2) : 0;
   }

   private boolean checkAttackReadyWithEarlyHit() {
      this.randomizeEarlyHitTicks();
      if (this.isMaceAttackReady()) {
         return true;
      } else {
         float attackStrength = mc.player.getAttackCooldownProgress((float)(-this.randomValue("Extra Delay")) + this.earlyHitTicks);
         return attackStrength == 1.0F;
      }
   }

   private void resetFirstHit() {
      this.firstHitTargetId = -1;
      this.waitingForFirstHit = false;
      this.selectFirstHitWaiting = false;
      this.firstHitTimer.reset();
   }

   private boolean canHitTargetWithoutFirstHitBlock() {
      return !this.bool("Select First Hit") || this.firstHitTargetId == -1 || !this.waitingForFirstHit;
   }

   public boolean isAttackCooldownReady() {
      return this.checkAttackReadyWithEarlyHit();
   }

   private boolean handleBreakBlocks() {
      ClientPlayerEntity player = mc.player;
      if (player == null) {
         return false;
      } else {
         if (this.bool("Break Blocks") && this.breakBlocksTimer.hasTimeElapsed(this.nextBreakBlockTime)) {
            if (this.bool("Break Blocks Whitelist") && !ItemLimit.matches(player.getMainHandStack(), this.mode("Block Breaking Items"))) {
               return false;
            }

            if (mc.currentScreen instanceof HandledScreen<?>) {
               return false;
            }

            HitResult rayTraceResult = rayTraceO();
            if (rayTraceResult != null && rayTraceResult.getType() == HitResult.Type.BLOCK && Keys.physical(mc.options.attackKey)) {
               // chat-v4 KeyBindingHelper.updateKeyBinding(attack, true, false) -> KeyBinding.setKeyBindState
               KeyBinding.setKeyPressed(InputUtil.fromTranslationKey(mc.options.attackKey.getBoundKeyTranslationKey()), true);
               return true;
            }

            this.nextBreakBlockTime = (long)this.randomValue("Break Blocks Delay");
            this.breakBlocksTimer.reset();
         }

         return false;
      }
   }

   /** chat-v4 RayTraceUtil.o() on 1.20.6+: y(renderViewEntity, 3.0F, 0.0F, false, null), real camera rotation. */
   private static HitResult rayTraceO() {
      Entity entityLivingBase = mc.getCameraEntity();
      return entityLivingBase == null || mc.player == null ? null : RotationManager.rayTraceM(entityLivingBase, 3.0F, 0.0F, null);
   }

   public SilentAura() {
      super(NAME);
      instance = this;
      this.breakBlocksTimer = new TimerUtil();
      this.rotationClaim = SharedModuleControlClaims.rotation;
      this.random = new Random();
      this.pitchJitter = new SilentAuraAimJitter(-0.3, 0.25);
      this.xJitter = new SilentAuraAimJitter(-0.15, 0.15);
      this.zJitter = new SilentAuraAimJitter(-0.15, 0.15);
      this.rotationClaim.setPriority(this, 5);
   }

   public boolean canAttack() {
      if (!this.checkAttackReadyWithEarlyHit()) {
         return false;
      } else if (!this.canHitTargetWithoutFirstHitBlock()) {
         return false;
      } else if (this.bool("Shield Check")
         && this.target != null
         && this.target instanceof OtherClientPlayerEntity player
         && RotationUtil.isBlockingShield(player)) {
         return false;
      } else {
         if (this.bool("Air Crits")) {
            ClientPlayerEntity player = mc.player;
            // chat-v4 N() - W(): posY - lastTickPosY
            if (!player.isOnGround() && player.getY() - player.lastRenderY >= 0.0) {
               return false;
            }
         }

         return true;
      }
   }

   private void updateRotationColors() {
      if (this.target != null && this.isControllingRotation()) {
         this.onTarget = this.isLookingAtTarget();
         this.rotationController.setSecondaryColor(this.color("Attack Color"));
         this.rotationController.setPrimaryColor(this.color("Target Color"));
         this.rotationController.setUseSecondaryColor(this.onTarget);
      }
   }

   /** chat-v4 handleAttackInput: returns true to cancel the click. */
   private boolean handleAttackInput(boolean isDown) {
      boolean cancel = false;
      if (this.bool("Require Mouse Down") && isDown && !this.mouseDown) {
         this.mouseDown = true;
         this.clickTimer.reset();
         this.resetEarlyHit();
         if (this.bool("Ignore Activation Click") && mc.currentScreen == null && mc.isWindowFocused()) {
            boolean shouldCancel = false;
            if (!this.checkAttackReadyWithEarlyHit()) {
               shouldCancel = true;
            }

            HitResult rayTraceResult;
            if ((rayTraceResult = RotationManager.INSTANCE.getExtendedReachRayTrace()) != null
               && rayTraceResult.getType() == HitResult.Type.MISS) {
               shouldCancel = true;
            }

            if (shouldCancel) {
               this.attackCanceled = true;
               cancel = true;
            }
         }
      } else {
         if (isDown) {
            this.resetEarlyHit();
         }
      }

      return cancel;
   }

   /** chat-v4 onMouseButton / onKeyPress for the attack key (physical presses only). */
   @Override
   public boolean onAttackKey() {
      if (mc.player != null && this.isTriggerMode() && !Port.syntheticAttack()) {
         return this.handleAttackInput(true);
      }

      return false;
   }

   private void resetMouseOverDelay() {
      this.mouseOverTicks = -1;
      this.mouseOverDelayTarget = 0L;
      this.mouseOverTimer.reset();
   }

   private void updateFirstHitTimeout() {
      if (this.bool("Select First Hit") && this.firstHitTargetId != -1) {
         if (!this.selectFirstHitWaiting) {
            this.selectFirstHitWaiting = true;
            this.firstHitTimer.reset();
         } else {
            if (this.firstHitTimer.hasTimeElapsed(1000L)) {
               this.resetFirstHit();
            }
         }
      }
   }

   private boolean isTargetInAttackRange() {
      return this.target == null ? false : mc.player.distanceTo(this.target) <= 3.0 + this.num("Extra Swing Distance");
   }

   private boolean hasMouseOverDelayRemaining() {
      if (this.maximumValue("Mouse Over Delay") <= 0.0) {
         return false;
      } else {
         if (this.mouseOverDelayTarget == 0L) {
            this.mouseOverDelayTarget = (long)this.randomValue("Mouse Over Delay");
            this.mouseOverTimer.reset();
         }

         return !this.mouseOverTimer.hasTimeElapsed(this.mouseOverDelayTarget);
      }
   }

   private void handleTargetMiss() {
      if (this.lastOnTarget && !this.hasMouseOverDelayRemaining()) {
         if (this.isTargetInAttackRange() && this.canHitTargetWithoutFirstHitBlock() && this.checkAttackReadyWithEarlyHit()) {
            int missChance = Math.round(this.num("Target Miss Chance"));
            this.attackMissPending = missChance > 0 && this.random.nextInt(100) < missChance;
            if (this.attackMissPending) {
               AttackKeyController.releaseAttackKey();
               this.perfectSwingAttackPending = AttackKeyController.requestSyntheticAttack(this);
               this.attackMissPending = false;
            }
         }
      }
   }

   private void handleTriggerAttack() {
      if (this.clickTimer.hasTimeElapsed(50L)) {
         if (this.perfectSwingAttackPending) {
            AttackKeyController.releaseAttackKey();
            this.perfectSwingAttackPending = false;
         } else if (this.target != null && this.isControllingRotation()) {
            if (this.onTarget) {
               if (this.canAttack()) {
                  AttackKeyController.releaseAttackKey();
                  this.perfectSwingAttackPending = AttackKeyController.requestSyntheticAttack(this);
               }
            } else {
               this.resetMouseOverDelay();
               this.updateFirstHitTimeout();
               this.handleTargetMiss();
            }

            this.lastOnTarget = this.onTarget;
         } else {
            this.lastOnTarget = false;
         }
      }
   }

   // TEMP diagnostic: one log line every 10 ticks while enabled. Remove after debugging.
   private int debugTicks;

   private void debugState(String stage) {
      if (mc.player == null || ++this.debugTicks % 10 != 0) {
         return;
      }

      HitResult extended = RotationManager.INSTANCE.getExtendedReachRayTrace();
      String hit = extended == null ? "null" : extended.getType() + (extended instanceof EntityHitResult e ? ":" + e.getEntity().getName().getString() : "");
      String crosshair = mc.crosshairTarget == null ? "null" : mc.crosshairTarget.getType().toString();
      org.slf4j.LoggerFactory.getLogger("SimonDebug").info("[SilentAuraDebug] " + stage
         + " enabled=" + this.isEnabled()
         + " toggledOff=" + this.toggledOff
         + " breaking=" + this.breakingBlocks
         + " focused=" + mc.isWindowFocused()
         + " target=" + (this.target == null ? "null" : this.target.getName().getString())
         + " claimOwned=" + this.rotationClaim.isOwnedBy(this)
         + " claimBlocked=" + this.rotationClaim.isBlockedFor(this)
         + " ctrl=" + (this.rotationController != null)
         + " controlling=" + this.isControllingRotation()
         + " active=" + (RotationManager.INSTANCE.getActiveController() == null ? "null" : RotationManager.INSTANCE.getActiveController().getClass().getSimpleName())
         + " adaptive=" + RotationManager.INSTANCE.hasAdaptiveController()
         + " managed=" + RotationManager.INSTANCE.getManagedYaw() + "/" + RotationManager.INSTANCE.getManagedPitch()
         + " player=" + mc.player.getYaw() + "/" + mc.player.getPitch()
         + " hit=" + hit
         + " crosshair=" + crosshair
         + " onTarget=" + this.onTarget
         + " canAttack=" + (this.target != null && this.canAttack())
         + " cooldown=" + mc.player.getAttackCooldownProgress(0.0F)
         + " lastSent=" + ((dev.koth.mixin.SimonClientPlayerAccessor)mc.player).simon$getLastYawClient()
         + "/" + ((dev.koth.mixin.SimonClientPlayerAccessor)mc.player).simon$getLastPitchClient()
         + " kothRot=" + (dev.koth.combat.Rotations.lastSent() == null ? "none" : dev.koth.combat.Rotations.lastSent().yaw + "/" + dev.koth.combat.Rotations.lastSent().pitch)
         + " dist=" + (this.target == null ? -1.0 : Math.sqrt(mc.player.squaredDistanceTo(this.target))));
   }

   /** chat-v4 onTick(EventPreTick) at LOWEST priority: after the RotationManager tick. */
   @Override
   public void onTickHeadLowest() {
      int hurtTime = mc.player == null ? 0 : mc.player.hurtTime;
      boolean playerWasHurt = this.playerHurtTime <= 0 && hurtTime > 0;
      this.playerHurtTime = hurtTime;
      if (this.attackCanceled) {
         // chat-v4 gameSettings.keyBindAttack.onTick(0): pressTime = 0
         ((SimonKeyBindingAccessor)mc.options.attackKey).simon$setTimesPressed(0);
         this.attackCanceled = false;
      }

      this.breakingBlocks = this.handleBreakBlocks();
      if (this.perfectSwingAttackPending && !this.isTriggerMode()) {
         this.perfectSwingAttackPending = false;
         AttackKeyController.releaseAttackKey();
      }

      if (mc.player == null) {
         this.resetTargeting();
      } else if (!this.toggledOff && this.isEnabled() && !this.breakingBlocks) {
         this.updateRotationColors();
         if (this.bool("Disable on Death")) {
            if (mc.player.isRemoved() || mc.player.getHealth() <= 0.0F) {
               this.toggle();
               return;
            }

            if (mc.currentScreen != null) {
               if (!this.deathHandled && mc.currentScreen instanceof DeathScreen) {
                  this.deathHandled = true;
                  this.toggle();
                  return;
               }

               this.deathHandled = false;
            }
         }

         if (this.bool("Require Mouse Down")
            && this.isTriggerMode()
            && this.mouseDown
            && !Keys.physical(mc.options.attackKey)) {
            this.mouseDown = false;
            this.attackCanceled = false;
            this.resetFirstHit();
         }

         if (this.isTriggerMode() && this.bool("Select First Hit") && this.waitingForFirstHit && this.firstHitTargetId != -1 && playerWasHurt) {
            this.waitingForFirstHit = false;
         }

         if (mc.isWindowFocused() && (!this.bool("Require Mouse Down") || Keys.physical(mc.options.attackKey))) {
            this.updateTarget();
            this.updateAim();
            if (this.readyToAttack && !this.wasReadyToAttack) {
               this.mouseOverTime = System.currentTimeMillis() + (long)this.randomValue("Mouse Over Delay");
            }

            this.wasReadyToAttack = this.readyToAttack;
            if (this.isTriggerMode()) {
               this.handleTriggerAttack();
            }

            this.debugState("run");
         } else {
            this.debugState("unfocused");
            this.resetTargeting();
         }
      } else {
         this.debugState("skip");
         this.resetTargeting();
      }
   }

   private boolean isControllingRotation() {
      MouseRotationController mouseRotationController = RotationManager.INSTANCE.getActiveController();
      return mouseRotationController != null && mouseRotationController.equals(this.rotationController);
   }

   private void updateTarget() {
      ArrayList<LivingEntity> candidates = new ArrayList<>();
      if (!this.shouldSkip()) {
         for (Entity entity : mc.world.getEntities()) {
            LivingEntity candidate;
            if (entity instanceof LivingEntity && this.isValidTarget(candidate = (LivingEntity)entity)) {
               candidates.add(candidate);
            }
         }

         String targetMode = this.mode("Target Mode");
         if (targetMode.equals("Yaw")) {
            candidates.sort(new EntityAngleComparator());
         } else if (targetMode.equals("Distance")) {
            candidates.sort(new EntityDistanceComparator());
         } else if (targetMode.equals("Threat")) {
            candidates.sort(new EntityArmorValueComparator());
         } else if (targetMode.equals("Armor")) {
            candidates.sort(new EntityEquipmentValueComparator());
         } else if (targetMode.equals("Health")) {
            candidates.sort(new EntityHealthComparator());
         }

         if (this.bool("Switch")) {
            candidates.sort(new SilentAuraEntityIdComparator());
         }

         if (!candidates.isEmpty()) {
            LivingEntity selectedTarget = candidates.get(0);
            boolean targetChanged = this.target != null && !this.target.equals(selectedTarget);
            if (this.target == null || targetChanged) {
               AttackKeyController.releaseAttackKey();
               this.randomizeGainFactors();
            }

            if (this.target == null || !this.target.equals(selectedTarget)) {
               this.hasBeenHit = false;
            }

            this.target = selectedTarget;
            if (!this.rotationClaim.isOwnedBy(this)) {
               this.rotationClaim.acquire(this, true);
            }

            this.readyToAttack = false;
            if (this.rotationController != null) {
               HitResult rayTrace = RotationManager.INSTANCE.getExtendedReachRayTrace();
               if (rayTrace instanceof EntityHitResult entityHit && entityHit.getEntity().equals(this.target)) {
                  this.readyToAttack = true;
               }
            }
         } else {
            this.resetTargeting();
         }
      }
   }

   private double[] computeAimCoords(LivingEntity target) {
      if (this.is("Target Area", "Closest")) {
         Vec3d closestPoint = RotationUtil.T(mc.player, target.getBoundingBox(), 0.0, 0.0, 0.0);
         double motionX = target.getX() - target.lastX;
         double motionZ = target.getZ() - target.lastZ;
         double currentX = closestPoint.getX();
         double currentY = target.getY();
         double currentZ = closestPoint.getZ();
         double previousX = currentX - motionX;
         double previousY = target.lastY;
         double previousZ = currentZ - motionZ;
         return new double[]{currentX, currentY, currentZ, previousX, previousY, previousZ};
      } else {
         return new double[]{target.getX(), target.getY(), target.getZ(), target.lastX, target.lastY, target.lastZ};
      }
   }

   private void updateAim() {
      if (mc.world == null) {
         this.resetTargeting();
      } else {
         boolean hasValidTarget = this.target != null && this.isValidTarget(this.target);
         boolean ownsRotation = this.rotationClaim.isOwnedBy(this);
         if (hasValidTarget && ownsRotation) {
            this.resetJitter();
            ClientPlayerEntity player = mc.player;
            double[] aimCoordinates = this.computeAimCoords(this.target);
            double targetX = aimCoordinates[0];
            double targetY = aimCoordinates[1];
            double targetZ = aimCoordinates[2];
            double previousTargetX = aimCoordinates[3];
            double previousTargetZ = aimCoordinates[5];
            double distanceToTarget = Math.sqrt(player.squaredDistanceTo(targetX, targetY, targetZ));
            double targetMotionX = targetX - previousTargetX;
            double targetMotionZ = targetZ - previousTargetZ;
            double horizontalTargetMotion = Math.sqrt(targetMotionX * targetMotionX + targetMotionZ * targetMotionZ);
            double jitteredTargetX = targetX + this.xJitter.getCurrentOffset() * (1.0 + horizontalTargetMotion);
            double jitteredTargetZ = targetZ + this.zJitter.getCurrentOffset() * (1.0 + horizontalTargetMotion);
            double targetHeight = this.target.getHeight();
            double playerEyeY = player.getY() + 1.62;
            double jitteredTargetY = playerEyeY < targetY
               ? targetY + this.pitchJitter.getCurrentOffset() * 0.5
               : Math.min(playerEyeY, targetY + targetHeight) - 0.275 + this.pitchJitter.getCurrentOffset();
            if (this.rotationController == null) {
               this.rotationController = new SilentAuraRotationController(this);
               this.rotationController.setRelativeMode(false);
               this.rotationController.setRetainAfterCompletion(true);
               this.rotationController.setClampStepToRemaining(true);
               this.rotationController.setTolerance(0.0F);
               this.rotationController.setScaleAxesProportionally(false);
               this.rotationController.setLinearAcceleration(false);
               RotationManager.INSTANCE.setController(this.rotationController);
            } else {
               this.rotationController.setRelativeMode(false);
               this.rotationController.setScaleAxesProportionally(false);
               this.rotationController.setLinearAcceleration(false);
               RotationAngles desiredRotation = this.rotationController.calculateRotation(new Vec3d(jitteredTargetX, jitteredTargetY, jitteredTargetZ));
               float targetPitch = (float)RotationUtil.h(player, targetX, jitteredTargetY, targetZ);
               float managedYaw = RotationManager.INSTANCE.getManagedYaw();
               float managedPitch = RotationManager.INSTANCE.getManagedPitch();
               float yawError = MathUtil.wrapAngleTo180(desiredRotation.getYaw() - managedYaw);
               float pitchError = MathUtil.wrapAngleTo180(targetPitch - managedPitch);
               float previousPitchStep = managedPitch - RotationManager.INSTANCE.getPreviousManagedPitch();
               float previousYawStep = managedYaw - RotationManager.INSTANCE.getPreviousManagedYaw();
               float integrationStep = 0.05F;
               boolean yawContinuingInSameDirection = Math.signum(yawError) == Math.signum(previousYawStep);
               Vec3d playerVelocity = player.getVelocity();
               double playerHorizontalSpeed = Math.sqrt(playerVelocity.x * playerVelocity.x + playerVelocity.z * playerVelocity.z);
               float pitchProportionalGain = 0.45F * this.pitchProportionalScale;
               float pitchIntegralGain = 0.91F * this.pitchIntegralScale;
               float yawProportionalGain = (this.onTarget ? 0.05F : 0.1F) * this.yawProportionalScale;
               float yawIntegralGain = 0.33F * this.yawIntegralScale;
               double playerVerticalMotion = playerVelocity.y;
               if (Math.abs(playerVerticalMotion) > 0.1) {
                  pitchError *= (float)(1.0 + Math.random() * 0.32);
               }

               if (yawContinuingInSameDirection && Math.abs(yawError) < 20.0F) {
                  yawProportionalGain *= 2.5F;
                  previousYawStep *= (float)(1.0 + Math.min(horizontalTargetMotion + playerHorizontalSpeed, 0.25));
               }

               if (distanceToTarget < 0.8) {
                  double distanceScale = distanceToTarget / 0.8;
                  pitchError *= (float)(distanceScale * distanceScale);
                  yawError *= (float)distanceScale;
               }

               float pitchControlError = pitchError - previousPitchStep + previousYawStep * integrationStep * (Math.random() >= 0.5 ? -1 : 1);
               float yawControlError = yawError - previousYawStep;
               this.pitchIntegral += pitchControlError * integrationStep;
               this.yawIntegral += yawControlError * integrationStep;
               float pitchAdjustment = pitchProportionalGain * pitchControlError + pitchIntegralGain * this.pitchIntegral;
               float yawAdjustment = yawProportionalGain * yawControlError + yawIntegralGain * this.yawIntegral;
               if (Math.abs(yawError) > 120.0F) {
                  this.yawIntegral = 0.0F;
                  yawAdjustment = 0.0F;
               }

               if (mc.currentScreen != null) {
                  this.yawIntegral = 0.0F;
                  this.pitchIntegral = 0.0F;
               }

               this.rotationController.setTargetRotation(managedYaw + yawError + yawAdjustment / 3.0F, managedPitch + pitchAdjustment);
            }

            if (RotationManager.INSTANCE.getActiveController() == null || !this.isControllingRotation() && RotationManager.INSTANCE.hasAdaptiveController()) {
               RotationManager.INSTANCE.setController(this.rotationController);
            }
         } else {
            this.resetTargeting();
         }
      }
   }

   /** chat-v4 setEnabled(true): integrals and toggledOff reset. */
   @Override
   public void onEnable() {
      this.pitchIntegral = 0.0F;
      this.yawIntegral = 0.0F;
      this.toggledOff = false;
   }

   private boolean isLookingAtTarget() {
      HitResult rayTraceResult;
      return this.target != null
         && this.isControllingRotation()
         && this.isInRange(this.target)
         && (rayTraceResult = RotationManager.INSTANCE.getExtendedReachRayTrace()) != null
         && rayTraceResult instanceof EntityHitResult entityHit
         && this.target.equals(entityHit.getEntity());
   }

   public void resetTargeting() {
      this.pitchIntegral = 0.0F;
      this.yawIntegral = 0.0F;
      this.target = null;
      this.readyToAttack = false;
      if (this.rotationController != null && this.isControllingRotation()) {
         this.rotationController.setScaleAxesProportionally(true);
         this.rotationController.setLinearAcceleration(true);
         RotationManager.INSTANCE.releaseController(this.rotationController);
      }

      if (RotationManager.INSTANCE.getActiveController() == null
         || RotationManager.INSTANCE.getActiveController() != this.rotationController
         || this.rotationController != null && this.rotationController.isRelativeMode() && this.rotationController.isComplete()) {
         this.rotationController = null;
         this.rotationClaim.release(this);
         this.toggledOff = false;
      }
   }

   private double getAttackRange() {
      return 3.0 + this.num("Extra Swing Distance");
   }

   private void resetJitter() {
      this.pitchJitter.update();
      this.xJitter.update();
      this.zJitter.update();
   }

   private boolean shouldSkip() {
      return this.toggledOff
         || Port.enabled("Freecam")
         || this.breakingBlocks
         || this.rotationClaim.isBlockedFor(this) && !this.rotationClaim.acquire(this, true);
   }

   /**
    * chat-v4 setEnabled(false) while controlling the rotation only sets toggledOff; the next tick's resetTargeting
    * releases the controller (relative-mode hand-back in RotationManager) and onDisable runs after it completes.
    * KOTH has already switched the module off when this runs, so the same release happens here first; the
    * RotationManager finishes the hand-back on its own.
    */
   @Override
   public void onDisable() {
      this.pitchIntegral = 0.0F;
      this.yawIntegral = 0.0F;
      if (this.isControllingRotation()) {
         this.target = null;
         this.readyToAttack = false;
         this.rotationController.setScaleAxesProportionally(true);
         this.rotationController.setLinearAcceleration(true);
         RotationManager.INSTANCE.releaseController(this.rotationController);
      }

      this.toggledOff = false;
      if (this.rotationController != null) {
         this.rotationController = null;
      }

      if (this.perfectSwingAttackPending) {
         AttackKeyController.releaseAttackKey();
         this.perfectSwingAttackPending = false;
      }

      this.mouseDown = false;
      this.attackCanceled = false;
      this.lastOnTarget = false;
      this.resetEarlyHit();
      this.resetMouseOverDelay();
      this.resetFirstHit();
      this.rotationClaim.release(this);
   }
}
