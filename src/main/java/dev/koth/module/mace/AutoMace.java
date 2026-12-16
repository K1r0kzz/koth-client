package dev.koth.module.mace;

import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Targets;
import dev.koth.mixin.SimonEntityAccessor;
import dev.koth.mixin.SimonMinecraftClientInvoker;
import dev.koth.module.KothRuntimeModules;
import dev.koth.module.mace.automace.AutoMaceRotationController;
import dev.koth.simon.blockin.BlockPathPlanner;
import dev.koth.simon.blockin.BlockPlacementGraph;
import dev.koth.simon.control.SharedModuleControlClaims;
import dev.koth.simon.input.AttackKeyController;
import dev.koth.simon.input.SyntheticAttackRequestEvent;
import dev.koth.simon.rotation.RotationControlClaim;
import dev.koth.simon.rotation.RotationManager;
import dev.koth.simon.utils.ItemLimit;
import dev.koth.simon.utils.ItemStackScoreUtil;
import dev.koth.simon.utils.MathUtil;
import dev.koth.simon.utils.RotationUtil;
import dev.koth.simon.utils.TimerUtil;
import java.util.ArrayList;
import java.util.Random;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.AmbientEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.mob.GhastEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.SnowGolemEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.MaceItem;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import org.lwjgl.glfw.GLFW;

/**
 * chat-v4 gg.simon.module.utility.AutoMace on KOTH (Fabric 1.21.11), field and method names kept from chat-v4.
 *
 * chat-v4 event, KOTH hook: EventPreTick (HIGH) onTickHead; EventMouseButton / EventKeyPress on the attack key onMouse /
 * onKey; SyntheticAttackRequestEvent (HIGH) SyntheticAttackRequestEvent.listen. The fall prediction is chat-v4's
 * BlockPathPlanner player simulation (dev.koth.simon.blockin). chat-v4 HitSwap and ShieldBreaker have no KOTH
 * counterpart, so no synthetic attack source is excluded for them. Reach module off in KOTH: 3.0.
 */
public final class AutoMace extends PortModule {
   /** Stun Slam diagnostics in latest.log, tag [StunSlam]: one line per attack on a player while Stun Slam is on. */
   private static final org.slf4j.Logger STUN_LOG = org.slf4j.LoggerFactory.getLogger("KOTH");
   public static final String NAME = "Auto Mace";
   private static final String SELECTION_MANUAL = "Manual";
   private static final String SELECTION_AUTO = "Auto";
   private static final String TYPE_DENSITY = "Density";
   private static final String TYPE_BREACH = "Breach";
   private static AutoMace instance;
   private BlockPlacementGraph x;
   private boolean Y;
   private AutoMaceRotationController t;
   private boolean P;
   private final TimerUtil O6;
   private boolean p;
   private Item y;
   private final RotationControlClaim O5;
   private int K;
   private int l;
   private int Ok;
   private boolean a;
   private int v;
   private int A;
   private int OP;
   private AutoMace.ElytraState Oi;
   private boolean r;
   private boolean Oz;
   private boolean O4;
   private int Oj;
   private int e;
   private final Random random = new Random();
   /** Vape stunSlamFollowupPending target: entity id the axe hit went to; the mace follow-up only lands on it. */
   private int stunTargetId = -1;
   /** System.nanoTime() of the Stun Slam axe hit while the mace hit waits for "Stun Slam Delay"; 0 when none waits. */
   private long stunAxeHitAt;
   /** True while stunMaceSlot picks the mace: "Smash Only" is then not applied (mid-air stun slam). */
   private boolean stunSelecting;
   /** The slot Auto Mace itself selected (axe or mace); a slot restore only runs while that slot is still selected. */
   private int ownSlot = -1;
   /** The axe hit of the pending stun slam really went out (onPostAttackEntity saw it on the stun target). */
   private boolean axeHitSent;
   /** "Chance" is rolled once per shielded target (until its shield goes down), not on every click or tick. */
   private int chanceRolledFor = -1;
   private boolean chanceResult;
   /** The player entity the state belongs to: a new one (respawn, world change) resets everything. */
   private ClientPlayerEntity statePlayer;
   private static final String TIMING_VANILLA = "Vanilla";
   private static final String TIMING_SAME_TICK = "Same Tick";
   private static final String TIMING_DELAY = "Delay";

   public AutoMace() {
      super(NAME);
      instance = this;
      this.O6 = new TimerUtil();
      this.O5 = SharedModuleControlClaims.rotation;
      this.Ok = -1;
      this.OP = -1;
      this.A = -1;
      this.Oi = AutoMace.ElytraState.IDLE;
      this.v = -1;
      this.e = -1;
      this.O5.setPriority(this, 5);
      SyntheticAttackRequestEvent.listen(this::onPhysicalAttack);
   }

   public static AutoMace instance() {
      return instance;
   }

   /** Used by SpearMaceDoubleTap / EngineModule.autoMaceHits (KOTH): whether Auto Mace takes the smash. */
   public static boolean willSmash(double fallDistance) {
      if (instance == null || !instance.isEnabled() || !inGame()) return false;
      if (!instance.X$src$Z$15meugg()) return false;
      if (instance.bool("Smash Only") && !(fallDistance > instance.minimumFallDistance())) return false;
      // The caller then skips its own hit, so only say yes when Auto Mace really attacks this target by itself.
      if (!instance.bool("Attack") || !instance.canUseHeldItem()) return false;
      LivingEntity target = instance.S$src$La_BJ_$ugqo7s();
      return instance.takesTarget(target) && (instance.j(target) >= 0 || instance.D$src$Z$bfhv2e(mc.player));
   }

   /**
    * Whether Auto Mace takes this hit, so Hit Swap passes on it (Vape: AutoMace and HitSwap never swap on the same
    * attack). True while Auto Mace is in the middle of its own swap, or when it would swap on the crosshair target now.
    */
   public static boolean handlesHit() {
      if (instance == null || !instance.isEnabled() || !inGame() || !instance.X$src$Z$15meugg()) return false;
      if (instance.P) return true;
      if (!instance.canUseHeldItem()) return false;
      LivingEntity target = instance.S$src$La_BJ_$ugqo7s();
      if (!instance.takesTarget(target)) return false;
      return instance.j(target) >= 0 || instance.D$src$Z$bfhv2e(mc.player) || instance.stunSlamWouldFire(target);
   }

   /**
    * Whether Auto Mace owns shield breaking now, so Auto Shield Disabler stays out: while it is mid-swap, and in the air
    * with Stun Slam on when Auto Mace can do the stun slam (axe and mace in the hotbar, Chance roll passed for the
    * shielded target under the crosshair). Otherwise Shield Disabler may break the shield itself.
    */
   public static boolean ownsShieldHits() {
      if (instance == null || !instance.isEnabled() || !inGame() || !instance.X$src$Z$15meugg()) return false;
      if (instance.P) return true;
      if (!instance.bool("Stun Slam") || !instance.canUseHeldItem()) return false;
      if (!instance.isFallingForSmash(mc.player) && !airborne(mc.player)) return false;
      if (!instance.hasAxeReady(mc.player)) return false;
      LivingEntity aimed = instance.S$src$La_BJ_$ugqo7s();
      if (aimed != null && instance.stunSlamTarget(aimed) != null) {
         return instance.stunMaceSlot(aimed) >= 0 && instance.stunChance(aimed.getId());
      }

      return true;
   }

   /** The target settings, plus no armor stands (chat-v4 s() rule): the only entities Auto Mace swaps or attacks for. */
   private boolean takesTarget(LivingEntity target) {
      return target != null && !(target instanceof ArmorStandEntity) && this.isValidFilterTarget(target);
   }

   /** Stun Slam would start on this target if it were hit now. */
   private boolean stunSlamWouldFire(LivingEntity target) {
      return this.bool("Stun Slam")
         && mc.player != null
         && this.stunSlamTarget(target) != null
         && this.stunMaceSlot(target) >= 0
         && this.hasAxeReady(mc.player)
         && this.stunChance(target.getId());
   }

   /** "Chance", rolled once per shielded target: the same answer until the shield goes down or the target changes. */
   private boolean stunChance(int targetId) {
      if (this.chanceRolledFor != targetId) {
         this.chanceRolledFor = targetId;
         this.chanceResult = this.P$src$Z$15i0hpk();
      }

      return this.chanceResult;
   }

   /** chat-v4 dependent values. */
   public static boolean showsSetting(String label) {
      boolean aim = KothRuntimeModules.flag(NAME, "Aim", false);
      boolean attack = KothRuntimeModules.flag(NAME, "Attack", false);
      boolean autoUnequip = KothRuntimeModules.flag(NAME, "Auto Unequip Elytra", false);
      String selection = KothRuntimeModules.choice(NAME, "Mace Selection", SELECTION_MANUAL);
      boolean stunSlam = KothRuntimeModules.flag(NAME, "Stun Slam", false);
      boolean limitItems = KothRuntimeModules.flag(NAME, "Limit to Items", false);
      boolean smashOnly = KothRuntimeModules.flag(NAME, "Smash Only", true);
      String timing = KothRuntimeModules.choice(NAME, "Stun Slam Timing", TIMING_VANILLA);
      return switch (label) {
         // Only "Smash Only" reads it: with Smash Only off the mace swap happens at any fall.
         case "Minimum Fall Distance" -> smashOnly;
         case "Silent Aim", "Aim Range" -> aim;
         case "Extra Delay" -> attack;
         case "Re-Equip Elytra" -> autoUnequip;
         case "Mace Type" -> SELECTION_MANUAL.equals(selection);
         case "Chance", "Stun Slam Timing" -> stunSlam;
         case "Stun Slam Delay" -> stunSlam && TIMING_DELAY.equals(timing);
         case "Allowed Items" -> limitItems;
         default -> true;
      };
   }

   // ---- chat-v4 value helpers ---------------------------------------------------------------------
   /** chat-v4 RandomValue.getRandomValue(): uniform in [low, high]. */
   private double extraDelay() {
      Range range = this.range("Extra Delay");
      float low = range.low();
      float high = range.high();
      return high <= low ? low : low + this.random.nextDouble() * (high - low);
   }

   private static int level(ItemStack stack, net.minecraft.registry.RegistryKey<net.minecraft.enchantment.Enchantment> key) {
      // chat-v4 EnchantmentHelper.e(name, stack): the stack's level of that enchantment
      return Inv.level(stack, key);
   }

   private static PlayerInventory inventory(ClientPlayerEntity player) {
      return player.getInventory();
   }

   /** chat-v4 EntityTargetFilterValue.isValidTarget, with AutoMace's own target settings. */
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
               // 1.21.9+ mannequins (training dummies, NPC plugins) look and fight like players: "Players" covers them.
               boolean isMannequin = entity.getType() == net.minecraft.entity.EntityType.MANNEQUIN;
               boolean isMobEntity = entity instanceof HostileEntity
                  || entity instanceof SlimeEntity
                  || entity instanceof GhastEntity
                  || entity instanceof EnderDragonEntity;
               // Neutral: mobs that only turn hostile when provoked (wolves, bees, iron golems, llamas...).
               boolean isNeutralEntity = !isMobEntity && entity instanceof net.minecraft.entity.mob.Angerable;
               boolean isPeacefulEntity = !isNeutralEntity
                  && (entity instanceof AnimalEntity || entity instanceof VillagerEntity || entity instanceof SnowGolemEntity);
               if (isPlayer) {
                  if (!this.bool("Players")) {
                     return false;
                  } else if (this.bool("Ignore Naked") && RotationUtil.b$src$Z$reqs95(entityLivingBase)) {
                     return false;
                  } else {
                     return Targets.valid(entityLivingBase);
                  }
               } else if (isMannequin) {
                  return this.bool("Players");
               } else if (isMobEntity) {
                  return this.bool("Mobs");
               } else if (isNeutralEntity) {
                  return this.bool("Neutral");
               } else {
                  // Peaceful mobs, and every other living entity (as before).
                  return this.bool("Peaceful");
               }
            }
         }
      }
   }

   private boolean e(ClientPlayerEntity bm_12, ClientWorld pv_12) {
      if (!this.bool("Auto Unequip Elytra")) {
         this.J(inventory(bm_12));
         this.a(true);
         return bm_12.isGliding();
      } else {
         PlayerInventory ph_12 = inventory(bm_12);
         if (this.U$src$Z$acgo8d(false)) {
            return this.X(bm_12, ph_12);
         } else if (this.U$src$Z$acgo8d(true)) {
            this.M(bm_12, ph_12);
            return bm_12.isGliding();
         } else if (!bm_12.isGliding()) {
            this.g(bm_12);
            this.a(false);
            return false;
         } else if (this.Oi == AutoMace.ElytraState.WAITING_FOR_GLIDE_END) {
            if (++this.K > 8) {
               this.Oi = AutoMace.ElytraState.ABORTED_THIS_FLIGHT;
            }

            return true;
         } else if (this.Oi == AutoMace.ElytraState.ABORTED_THIS_FLIGHT) {
            return true;
         } else if (pv_12 == null) {
            return true;
         } else if (this.x == null) {
            return true;
         } else if (this.P) {
            return true;
         } else if (this.a) {
            return true;
         } else if (bm_12.isRemoved()) {
            return true;
         } else if (bm_12.isOnGround() || bm_12.hasVehicle() || bm_12.isTouchingWater() || bm_12.isClimbing() || bm_12.getAbilities().flying) {
            return true;
         } else if (!this.canUseHeldItem()) {
            return true;
         } else if (!this.canOperate()) {
            return true;
         } else if (!this.X$src$Z$15meugg()) {
            return true;
         } else {
            int n3 = this.b(ph_12);
            if (n3 < 0) {
               return true;
            } else if (SharedModuleControlClaims.rightClickUse.isClaimed()) {
               return true;
            } else {
               AutoMace.ImpactPrediction fb_22 = this.I(bm_12, pv_12, this.l$src$D$15xepsq());
               if (fb_22 == null) {
                  return true;
               } else {
                  this.e = ph_12.getSelectedSlot();
                  this.v = n3;
                  this.p = false;
                  this.l = 0;
                  ph_12.setSelectedSlot(n3);
                  this.O4 = false;
                  return true;
               }
            }
         }
      }
   }

   /** chat-v4 onPhysicalAttack (SyntheticAttackRequestEvent, HIGH); chat-v4 HitSwap / ShieldBreaker: none in KOTH. */
   public void onPhysicalAttack(SyntheticAttackRequestEvent wF) {
      if (!this.isEnabled() || !inGame()) {
         return;
      }

      if (wF.getSource() != this) {
         this.O6.reset();
         this.K(wF.isCanceled());
      }
   }

   private boolean X$src$Z$15meugg() {
      PlayerInventory ph_12 = inventory(mc.player);

      for (int k = 0; k < 9; k++) {
         ItemStack pk_02 = ph_12.getStack(k);
         if (!pk_02.isEmpty() && pk_02.getItem() instanceof MaceItem) {
            return true;
         }
      }

      return false;
   }

   /** chat-v4: held item allowed and the game window focused (InputEventDispatcher focus state). */
   private boolean canOperate() {
      return this.canUseHeldItem() && mc.isWindowFocused();
   }

   private boolean U$src$Z$acgo8d(boolean bl) {
      return this.v >= 0 && this.p == bl;
   }

   private void a(boolean bl) {
      this.Oi = AutoMace.ElytraState.IDLE;
      this.K = 0;
      this.O4 = false;
      if (bl) {
         this.r = false;
         this.Y = false;
         this.d$src$V$15t0dhc();
      }
   }

   private double o(ItemStack pk_02, boolean bl, LivingEntity bj_12) {
      if (this.bool("Smash Only") && !this.stunSelecting && !this.isFallingForSmash(mc.player)) {
         return -1.0;
      } else if (!pk_02.isEmpty()) {
         Item pd_12 = pk_02.getItem();
         if (!(pd_12 instanceof MaceItem)) {
            return -1.0;
         } else if (!bl) {
            return 0.0;
         } else {
            int n3 = level(pk_02, Enchantments.DENSITY);
            int n4 = level(pk_02, Enchantments.BREACH);
            if (this.N$src$Z$15gwwiu()) {
               return this.d(n3, n4, bj_12);
            } else if (this.x$src$Z$16409g0() && n3 > 0) {
               return n3; // Manual: the higher level wins (Density V over Density I)
            } else {
               return this.m$src$Z$15xyix1() && n4 > 0 ? n4 : -1.0;
            }
         }
      } else {
         return -1.0;
      }
   }

   /** chat-v4 onMouseButton (EventMouseButton, HIGH): the attack key bound to a mouse button, pressed. */
   @Override
   public void onMouse(int button, int action) {
      InputUtil.Key bound = InputUtil.fromTranslationKey(mc.options.attackKey.getBoundKeyTranslationKey());
      if (bound.getCategory() == InputUtil.Type.MOUSE && bound.getCode() == button && action == GLFW.GLFW_PRESS) {
         this.O6.reset();
         this.K(false);
      }
   }

   /** chat-v4 onKeyPress (EventKeyPress, HIGH): the attack key bound to a keyboard key, down. */
   @Override
   public void onKey(int key, int action) {
      InputUtil.Key bound = InputUtil.fromTranslationKey(mc.options.attackKey.getBoundKeyTranslationKey());
      // Only the press: holding the key sends GLFW_REPEAT, which is not a new attack.
      if (bound.getCategory() == InputUtil.Type.KEYSYM && bound.getCode() == key && action == GLFW.GLFW_PRESS) {
         this.O6.reset();
         this.K(false);
      }
   }

   private boolean f(ClientPlayerEntity bm_12, LivingEntity bj_12, double d) {
      if (!this.isFallingForSmash(bm_12)) {
         return false;
      } else {
         double d5 = bm_12.getX();
         double d4 = bm_12.getY() + bm_12.getStandingEyeHeight();
         double d3 = bm_12.getZ();
         return j(d5, d4, d3, bj_12, 0.0, 0.0, 0.0) <= d;
      }
   }

   private boolean x$src$Z$16409g0() {
      return this.is("Mace Type", TYPE_DENSITY);
   }

   @Override
   public void onDisable() {
      this.resetState(mc.player);
   }

   /** New world or server: the old player's slots and pending swaps mean nothing for the new one. */
   @Override
   public void onJoin() {
      this.resetState(null);
      this.statePlayer = null;
   }

   /**
    * Forgets every swap, stun slam and elytra step. With {@code player} (module turned off) the slot Auto Mace selected
    * is put back first; without one (respawn, world change) nothing is touched in the new inventory.
    */
   private void resetState(ClientPlayerEntity player) {
      if (player != null) {
         this.J(inventory(player));
         this.restoreOwnSlot(player);
      }

      this.x$src$V$16409ck();
      this.x = null;
      if (this.a) {
         AttackKeyController.releaseAttackKey();
      }

      this.a = false;
      this.P = false;
      this.Ok = -1;
      this.ownSlot = -1;
      this.Oj = 0;
      this.Oz = false;
      this.OP = -1;
      this.A = -1;
      this.stunTargetId = -1;
      this.stunAxeHitAt = 0L;
      this.axeHitSent = false;
      this.chanceRolledFor = -1;
      this.d$src$V$15t0dhc();
      this.a(true);
   }

   /** Selects a slot for Auto Mace's own swap and remembers it, so the restore knows whether it is still in charge. */
   private void selectOwn(ClientPlayerEntity player, int slot) {
      inventory(player).setSelectedSlot(slot);
      this.ownSlot = slot;
   }

   /**
    * Puts the slot from before the swap back, but only while the slot Auto Mace selected is still selected: a scroll by
    * the player or another module's swap in the meantime wins.
    */
   private void restoreOwnSlot(ClientPlayerEntity player) {
      if (player != null && this.Ok != -1 && this.ownSlot != -1 && inventory(player).getSelectedSlot() == this.ownSlot) {
         inventory(player).setSelectedSlot(this.Ok);
      }

      this.Ok = -1;
      this.ownSlot = -1;
   }

   private boolean t() {
      PlayerInventory ph_12 = inventory(mc.player);

      for (int k = 0; k < 9; k++) {
         ItemStack pk_02 = ph_12.getStack(k);
         if (this.r(pk_02)) {
            return true;
         }
      }

      return false;
   }

   /** chat-v4: Reach module distance, 3.0 when it is off (KOTH has no chat-v4 Reach module). */
   private double l$src$D$15xepsq() {
      return 3.0;
   }

   private boolean s(ClientPlayerEntity bm_12, LivingEntity bj_12) {
      if (bj_12 instanceof ArmorStandEntity) {
         return false;
      } else if (bj_12.equals(bm_12) || bj_12.isRemoved() || bj_12.getHealth() <= 0.0F) {
         return false;
      } else if (bj_12.equals(bm_12.getVehicle()) || Targets.friend(bj_12)) {
         return false;
      } else {
         return !this.isValidFilterTarget(bj_12) ? false : bj_12.getY() <= bm_12.getY() + 1.0;
      }
   }

   private boolean P$src$Z$15i0hpk() {
      double d = this.num("Chance");
      if (d <= 0.0) {
         return false;
      } else {
         return d >= 100.0 ? true : d > Math.random() * 100.0;
      }
   }

   public boolean d() {
      int n3 = this.j(this.S$src$La_BJ_$ugqo7s());
      return n3 >= 0;
   }

   private void M(ClientPlayerEntity bm_12, PlayerInventory ph_12) {
      if (ph_12.getSelectedSlot() != this.v) {
         this.d$src$V$15t0dhc();
         this.r = false;
         this.Y = false;
      } else {
         int n3 = this.l + 1;
         if (n3 == 2) {
            if (bm_12.isRemoved() || SharedModuleControlClaims.rightClickUse.isClaimed()) {
               return; // right click taken this tick: try again next tick
            }

            SharedModuleControlClaims.rightClickUse.blockUse();

            try {
               ((SimonMinecraftClientInvoker)mc).simon$doItemUse();
            } finally {
               SharedModuleControlClaims.rightClickUse.setClaimed(false);
            }
         }

         // The step counter has to move past 2 also after the right click (as in X()): before, it stayed at 1, so every
         // tick right-clicked again and the elytra and the chestplate kept swapping places.
         this.l = n3;
         if (this.l >= 4) {
            this.J(ph_12);
            this.r = false;
            this.Y = false;
         }
      }
   }

   private boolean S(ClientPlayerEntity bm_12, int n3) {
      if (n3 >= 0 && n3 < 9) {
         ItemStack pk_02 = inventory(bm_12).getStack(n3);
         return !pk_02.isEmpty() && pk_02.getItem() instanceof MaceItem;
      } else {
         return false;
      }
   }

   private boolean X(ClientPlayerEntity bm_12, PlayerInventory ph_12) {
      if (ph_12.getSelectedSlot() != this.v) {
         this.d$src$V$15t0dhc();
         this.Oi = this.O4 ? AutoMace.ElytraState.WAITING_FOR_GLIDE_END : AutoMace.ElytraState.ABORTED_THIS_FLIGHT;
         this.K = 0;
         return bm_12.isGliding();
      } else if (!bm_12.isGliding() && this.l < 2) {
         this.J(ph_12);
         this.a(false);
         return false;
      } else {
         int n3 = this.l + 1;
         if (n3 == 2) {
            if (bm_12.isRemoved() || SharedModuleControlClaims.rightClickUse.isClaimed()) {
               return true;
            }

            SharedModuleControlClaims.rightClickUse.blockUse();

            try {
               ((SimonMinecraftClientInvoker)mc).simon$doItemUse();
            } finally {
               SharedModuleControlClaims.rightClickUse.setClaimed(false);
            }

            this.O4 = this.c(ph_12.getStack(this.v));
            this.r = this.O4 && this.bool("Re-Equip Elytra");
            this.Y = false;
         }

         this.l = n3;
         if (this.l < 4) {
            return true;
         } else {
            this.J(ph_12);
            this.Oi = this.O4 ? AutoMace.ElytraState.WAITING_FOR_GLIDE_END : AutoMace.ElytraState.ABORTED_THIS_FLIGHT;
            this.K = 0;
            if (!bm_12.isGliding()) {
               this.a(false);
               return false;
            } else {
               return true;
            }
         }
      }
   }

   /** chat-v4 I(EntityOtherPlayerMP): blocking with a shield for at least 5 ticks. */
   private boolean I(PlayerEntity bt) {
      Hand hand = RotationUtil.q(bt);
      if (hand == null) {
         return false;
      } else {
         ItemStack itemStack = bt.getStackInHand(hand);
         // chat-v4 EntityLivingBase.d(hand): use time left when that hand is the active one
         float f2 = bt.getActiveHand() == hand ? bt.getItemUseTimeLeft() : 0;
         if (f2 <= 0.0F) {
            return false;
         } else {
            int n3 = itemStack.getItem().getMaxUseTime(itemStack, bt);
            float f6 = n3 - f2;
            return f6 >= 5.0F;
         }
      }
   }

   private static double x(double d, double d3, double d4) {
      return Math.max(d3, Math.min(d4, d));
   }

   /** chat-v4 AttackCooldownUtil.isAttackReady(f): cooled attack strength == 1. */
   private boolean k(float f2) {
      return !this.isFallingForSmash(mc.player) || !this.d() && !this.D$src$Z$bfhv2e(mc.player)
         ? mc.player.getAttackCooldownProgress(f2) == 1.0F
         : true;
   }

   /**
    * Auto selection: the expected damage of a mace with these Density / Breach levels on this target. On the ground
    * (or gliding) there is no smash, so both are scored on the base hit: Breach still wins on armored targets, and a
    * Density mace is no longer rejected outright.
    */
   private double d(int n3, int n4, LivingEntity bj_12) {
      ClientPlayerEntity bm_12 = mc.player;
      if (n3 <= 0 && n4 <= 0) {
         return -1.0;
      }

      float fall = bm_12.isOnGround() || bm_12.isGliding() ? 0.0F : (float)bm_12.fallDistance;
      return this.n(fall, bj_12, n3, n4);
   }

   private boolean m$src$Z$15xyix1() {
      return this.is("Mace Type", TYPE_BREACH);
   }

   /** chat-v4 onPreTick (EventPreTick, HIGH). */
   @Override
   public void onTickHead() {
      ClientPlayerEntity thePlayer = mc.player;
      ClientWorld world = mc.world;
      if (thePlayer != this.statePlayer) {
         // Respawn or world change: a stun slam or elytra step of the old player would otherwise stay stuck (the new
         // player's age starts near 0, so "age > A" never came) and keep Hit Swap / Shield Disabler locked out.
         if (this.statePlayer != null) {
            this.resetState(null);
         }

         this.statePlayer = thePlayer;
      }

      if (thePlayer == null) {
         this.x$src$V$16409ck();
      } else {
         this.x = new BlockPlacementGraph(thePlayer);
         LivingEntity aimedNow = this.S$src$La_BJ_$ugqo7s();
         if (aimedNow == null || aimedNow.getId() != this.chanceRolledFor || this.stunSlamTarget(aimedNow) == null) {
            this.chanceRolledFor = -1; // shield down or another target: the next shield gets a new Chance roll
         }

         if (this.e(thePlayer, world)) {
            this.x$src$V$16409ck();
            boolean bl = false;
            if (this.a) {
               AttackKeyController.releaseAttackKey();
               this.a = false;
               bl = true;
            }

            if (this.Oz && this.P) {
               this.tickStunSlamFollowup(thePlayer);
            } else {
               if (this.P && this.Oj++ > 1) {
                  this.restoreOwnSlot(thePlayer);

                  this.P = false;
                  this.Oj = 0;
                  this.OP = -1;
                  this.A = -1;
               }
            }
         } else {
            this.c(thePlayer, world);
            boolean blx = false;
            if (this.a) {
               AttackKeyController.releaseAttackKey();
               this.a = false;
               blx = true;
            }

            if (this.Oz && this.P) {
               this.tickStunSlamFollowup(thePlayer);
            } else {
               if (this.P && this.Oj++ > 1) {
                  this.restoreOwnSlot(thePlayer);

                  this.P = false;
                  this.Oj = 0;
                  this.OP = -1;
                  this.A = -1;
               }

               if (!blx) {
                  this.b(thePlayer);
               }
            }
         }
      }
   }

   private void c(ClientPlayerEntity bm_12, ClientWorld pv_12) {
      if (!this.bool("Aim") || pv_12 == null || this.x == null) {
         this.x$src$V$16409ck();
      } else if (!this.canUseHeldItem()) {
         this.x$src$V$16409ck();
      } else if (bm_12.isOnGround()
         || bm_12.isGliding()
         || bm_12.hasVehicle()
         || bm_12.isTouchingWater()
         || bm_12.isClimbing()
         || bm_12.getAbilities().flying) {
         this.x$src$V$16409ck();
      } else if (!this.X$src$Z$15meugg()) {
         this.x$src$V$16409ck();
      } else {
         LivingEntity bj_12 = this.D(bm_12);
         if (bj_12 == null) {
            this.x$src$V$16409ck();
         } else {
            double d = this.l$src$D$15xepsq();
            boolean bl = this.f(bm_12, bj_12, d);
            AutoMace.ImpactPrediction ue_22 = this.J(bm_12, pv_12, bj_12, d);
            if ((!ue_22.valid || ue_22.tick > 6) && !bl) {
               this.x$src$V$16409ck();
            } else if (this.O5.isBlockedFor(this)) {
               this.x$src$V$16409ck();
            } else {
               boolean bl2 = this.bool("Silent Aim");
               if (this.O5.isOwnedBy(this) || this.O5.acquire(this, bl2)) {
                  if (this.t == null || RotationManager.INSTANCE.getActiveController() != this.t) {
                     this.t = new AutoMaceRotationController(bl2);
                     this.t.setRetainAfterCompletion(true);
                     RotationManager.INSTANCE.setController(this.t);
                  }

                  this.t.setTargetEntity(bj_12);
                  this.t.setRenderLineWidth(d);
                  this.t.setPrediction(ue_22.valid, ue_22.tick, ue_22.sourceX, ue_22.sourceY, ue_22.sourceZ, ue_22.aimX, ue_22.aimY, ue_22.aimZ, bl);
               }
            }
         }
      }
   }

   private boolean canUseHeldItem() {
      return mc.currentScreen != null ? false : !this.bool("Limit to Items") || ItemLimit.matches(mc.player.getMainHandStack(), this.mode("Allowed Items"));
   }

   private double n(float f2, LivingEntity bj_12, int n3, int n4) {
      // Vanilla MaceItem: no smash bonus (and no Density bonus) unless the fall is over 1.5 blocks.
      double d = 6.0 + (f2 > 1.5F ? this.P(f2) + 0.5 * n3 * f2 : 0.0);
      if (bj_12 != null) {
         double d3 = bj_12.getAttributeValue(EntityAttributes.ARMOR);
         double d4 = bj_12.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
         double d5 = x(d3 - d / (2.0 + d4 / 4.0), d3 * 0.2, 20.0) / 25.0;
         d5 = x(d5 - 0.15 * n4, 0.0, 1.0);
         return d * (1.0 - d5);
      } else {
         return d;
      }
   }

   private static double j(double d, double d3, double d4, LivingEntity bj_12, double d5, double d8, double d9) {
      Box bb = bj_12.getBoundingBox();
      double d10 = bb.minX + d5;
      double d11 = bb.minY + d8;
      double d12 = bb.minZ + d9;
      double d13 = bb.maxX + d5;
      double d14 = bb.maxY + d8;
      double d15 = bb.maxZ + d9;
      double d16 = MathUtil.clamp(d, d10, d13);
      double d17 = MathUtil.clamp(d3, d11, d14);
      double d18 = MathUtil.clamp(d4, d12, d15);
      double d19 = d - d16;
      double d20 = d3 - d17;
      double d21 = d4 - d18;
      return Math.sqrt(d19 * d19 + d20 * d20 + d21 * d21);
   }

   private int p() {
      PlayerInventory ph_12 = inventory(mc.player);
      int n3 = ph_12.getSelectedSlot();

      for (int k = 0; k < 9; k++) {
         ItemStack pk_02;
         if (k != n3 && !(pk_02 = ph_12.getStack(k)).isEmpty() && isShieldBreaker(pk_02)) {
            return k;
         }
      }

      return -1;
   }

   private boolean N$src$Z$15gwwiu() {
      return this.is("Mace Selection", SELECTION_AUTO);
   }

   private int L(LivingEntity bj_12, boolean bl) {
      PlayerInventory ph_12 = inventory(mc.player);
      int n3 = ph_12.getSelectedSlot();
      boolean bl2 = this.D();
      int n4 = -1;
      double d = -1.0;

      for (int k = 0; k < 9; k++) {
         double d3;
         // Best score in both modes (Manual used to take the first match, not the highest level).
         if ((!bl || k != n3) && (d3 = this.o(ph_12.getStack(k), bl2, bj_12)) >= 0.0 && d3 > d) {
            n4 = k;
            d = d3;
         }
      }

      return n4;
   }

   /**
    * The mace slot for a stun slam. In the air (not gliding) "Smash Only" is skipped, so the stun slam also fires
    * while rising or at the start of a fall, not only once the fall passes the smash distance. On the ground: as C().
    */
   private int stunMaceSlot(LivingEntity target) {
      if (!airborne(mc.player)) {
         return this.C(target);
      }

      this.stunSelecting = true;
      try {
         return this.C(target);
      } finally {
         this.stunSelecting = false;
      }
   }

   private static boolean airborne(PlayerEntity player) {
      return player != null && !player.isOnGround() && !player.isGliding();
   }

   private int C(LivingEntity bj_12) {
      return this.L(bj_12, false);
   }

   private boolean r(ItemStack pk_02) {
      if (!pk_02.isEmpty()) {
         if (!(pk_02.getItem() instanceof MaceItem)) {
            return false;
         } else if (this.N$src$Z$15gwwiu()) {
            return level(pk_02, Enchantments.DENSITY) > 0 ? true : level(pk_02, Enchantments.BREACH) > 0;
         } else if (this.x$src$Z$16409g0()) {
            return level(pk_02, Enchantments.DENSITY) > 0;
         } else {
            return !this.m$src$Z$15xyix1() ? false : level(pk_02, Enchantments.BREACH) > 0;
         }
      } else {
         return false;
      }
   }

   private void x$src$V$16409ck() {
      if (this.t != null) {
         this.t.clearTarget();
         if (RotationManager.INSTANCE.getActiveController() == this.t) {
            RotationManager.INSTANCE.releaseController(this.t);
         }

         this.t = null;
      }

      this.O5.release(this);
   }

   private void b(ClientPlayerEntity bm_12) {
      if (this.bool("Attack")) {
         if (!this.P) {
            if (!this.a) {
               if (!bm_12.isRemoved()) {
                  if (!bm_12.isGliding()) {
                     if (this.x(bm_12)) {
                        if (this.O6.hasTimeElapsed(50L)) {
                           if (this.canOperate()) {
                              HitResult np = RotationManager.INSTANCE.getExtendedReachRayTrace();
                              if (np != null && np.getType() == HitResult.Type.ENTITY) {
                                 LivingEntity bj_12 = this.t(np);
                                 if (this.takesTarget(bj_12)) {
                                    if (this.k((float)(-this.extraDelay()))) {
                                       boolean bl2 = this.D$src$Z$bfhv2e(bm_12);
                                       boolean bl3 = this.j(bj_12) >= 0;
                                       boolean bl = this.stunSlamWouldFire(bj_12);
                                       if (bl2 || bl3 || bl) {
                                          SyntheticAttackRequestEvent mw_02 = new SyntheticAttackRequestEvent(null);
                                          this.K(mw_02.isCanceled(), true);
                                          if (!mw_02.isCanceled() && (this.D$src$Z$bfhv2e(bm_12) || this.Oz)) {
                                             AttackKeyController.releaseAttackKey();
                                             this.a = AttackKeyController.requestSyntheticAttack(this);
                                          }
                                       }
                                    }
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void J(PlayerInventory ph_12) {
      if (this.v >= 0 && this.e >= 0 && ph_12.getSelectedSlot() == this.v) {
         ph_12.setSelectedSlot(this.e);
      }

      this.d$src$V$15t0dhc();
   }

   private boolean c(ItemStack pk_02) {
      if (pk_02 != null && !pk_02.isEmpty()) {
         if (this.y == null) {
            this.y = Items.ELYTRA;
         }

         return this.y != null && pk_02.getItem().equals(this.y);
      } else {
         return false;
      }
   }

   private ArrayList<AutoMace.FallSample> L(ClientPlayerEntity bm_12, ClientWorld pv_12, boolean bl, int n3) {
      ArrayList<AutoMace.FallSample> arrayList = new ArrayList<>();
      if (this.x == null) {
         return arrayList;
      } else {
         BlockPathPlanner x32 = new BlockPathPlanner(bm_12, bm_12, pv_12, this.x);
         x32.applySnapshot(this.x);
         x32.initializeMovementController();
         PlayerEntity bg_12 = x32.getSimulatedPlayer();
         float f2 = (float)bm_12.fallDistance;
         double d = bg_12.getY();
         boolean bl2 = !bl;
         int n4 = 1;

         while (n4 <= 20) {
            if (!bl2 && bg_12.isGliding()) {
               if (bg_12.getVelocity().y > -0.5 && f2 > 1.0F) {
                  f2 = 1.0F;
               }

               if (n4 > n3) {
                  ((SimonEntityAccessor)bg_12).simon$setFlag(7, false);
                  bl2 = true;
               }
            }

            x32.simulateTick();
            double d3 = bg_12.getY();
            double d4 = d3 - d;
            if (d4 < 0.0) {
               f2 += (float)(-d4);
            }

            d = d3;
            AutoMace.FallSample uf_02 = new AutoMace.FallSample();
            uf_02.tick = n4++;
            uf_02.x = bg_12.getX();
            uf_02.y = d3 + bg_12.getStandingEyeHeight();
            uf_02.z = bg_12.getZ();
            uf_02.fallDistance = f2;
            uf_02.elytraFlying = bg_12.isGliding();
            arrayList.add(uf_02);
            if (bg_12.isOnGround()) {
               break;
            }
         }

         return arrayList;
      }
   }

   private int j(LivingEntity bj_12) {
      return this.L(bj_12, true);
   }

   private boolean D() {
      return this.t();
   }

   public boolean Z$src$Z$15nifn6() {
      return this.bool("Stun Slam") && mc.player != null && this.hasAxeReady(mc.player);
   }

   private void g(ClientPlayerEntity bm_12) {
      if (this.r) {
         if (!this.bool("Re-Equip Elytra")) {
            this.J(inventory(bm_12));
            this.r = false;
            this.Y = false;
         } else {
            PlayerInventory ph_12 = inventory(bm_12);
            if (this.U$src$Z$acgo8d(true)) {
               this.M(bm_12, ph_12);
            } else {
               double d = bm_12.getY() - bm_12.lastRenderY;
               if (d < -0.05) {
                  this.Y = true;
               }

               if (this.Y && !(d <= 0.05)) {
                  if (!this.P && !this.a && !bm_12.isRemoved()) {
                     if (!SharedModuleControlClaims.rightClickUse.isClaimed()) {
                        int n3 = this.T(ph_12);
                        if (n3 < 0) {
                           this.r = false;
                        } else {
                           this.e = ph_12.getSelectedSlot();
                           this.v = n3;
                           this.p = true;
                           this.l = 0;
                           ph_12.setSelectedSlot(n3);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private boolean X(ItemStack pk_02, boolean bl) {
      return this.o(pk_02, bl, this.S$src$La_BJ_$ugqo7s()) >= 0.0;
   }

   private boolean D$src$Z$bfhv2e(ClientPlayerEntity bm_12) {
      return this.o(bm_12.getMainHandStack(), this.D(), this.S$src$La_BJ_$ugqo7s()) >= 0.0;
   }

   private void d$src$V$15t0dhc() {
      this.l = 0;
      this.p = false;
      this.v = -1;
      this.e = -1;
   }

   private LivingEntity t(HitResult np) {
      if (np instanceof EntityHitResult entityHit && entityHit.getEntity() != null) {
         Entity bz_12 = entityHit.getEntity();
         return bz_12 instanceof LivingEntity living ? living : null;
      } else {
         return null;
      }
   }

   private int T(PlayerInventory ph_12) {
      for (int k = 0; k < 9; k++) {
         if (this.c(ph_12.getStack(k))) {
            return k;
         }
      }

      return -1;
   }

   private int b(PlayerInventory ph_12) {
      int n3 = -1;
      double d = -1.0;

      for (int k = 0; k < 9; k++) {
         ItemStack pk_02 = ph_12.getStack(k);
         double d3;
         if (!pk_02.isEmpty()
            && !this.c(pk_02)
            && ItemStackScoreUtil.t(pk_02) == 1
            && !(ItemStackScoreUtil.P(pk_02) <= 0.0)
            && (d3 = ItemStackScoreUtil.L(pk_02)) > d) {
            d = d3;
            n3 = k;
         }
      }

      return n3;
   }

   private AutoMace.ImpactPrediction I(ClientPlayerEntity bm_12, ClientWorld pv_12, double d) {
      ArrayList<AutoMace.FallSample> arrayList = this.L(bm_12, pv_12, true, 0);
      ArrayList<AutoMace.FallSample> arrayList2 = this.L(bm_12, pv_12, true, 1);
      if (!arrayList.isEmpty() && !arrayList2.isEmpty()) {
         ClientWorld px_02 = mc.world;
         if (px_02 == null) {
            return null;
         } else {
            AutoMace.ImpactPrediction fb_22 = null;
            double d3 = this.num("Aim Range");

            for (Entity e : new ArrayList<>((java.util.Collection<Entity>)toList(px_02.getEntities()))) {
               if (e instanceof LivingEntity bj_12) {
                  if (this.s(bm_12, bj_12) && (this.R(arrayList, bj_12, d3) || this.R(arrayList2, bj_12, d3))) {
                     AutoMace.ImpactPrediction ue_22 = this.u(arrayList, bj_12, d);
                     AutoMace.ImpactPrediction ue_23 = this.u(arrayList2, bj_12, d);
                     if (ue_22.valid && ue_23.valid && ue_22.tick >= 3 && ue_23.tick >= 3) {
                        int n3 = Math.max(ue_22.tick, ue_23.tick);
                        if (fb_22 == null || n3 < fb_22.tick) {
                           fb_22 = new AutoMace.ImpactPrediction();
                           fb_22.tick = n3;
                        }
                     }
                  }
               }
            }

            return fb_22;
         }
      } else {
         return null;
      }
   }

   private static java.util.List<Entity> toList(Iterable<Entity> entities) {
      ArrayList<Entity> list = new ArrayList<>();
      for (Entity entity : entities) {
         list.add(entity);
      }

      return list;
   }

   private boolean x(ClientPlayerEntity bm_12) {
      return !bm_12.isOnGround() && bm_12.getY() - bm_12.lastRenderY < 0.0;
   }

   private boolean R(ArrayList<AutoMace.FallSample> arrayList, LivingEntity bj_12, double d) {
      double d3 = bj_12.getVelocity().x;
      double d4 = bj_12.getVelocity().z;
      Box bb = bj_12.getBoundingBox();

      for (AutoMace.FallSample uf_02 : arrayList) {
         double d9 = Math.min(uf_02.tick, 5);
         double d10 = bb.minX + d3 * d9;
         double d11 = bb.maxX + d3 * d9;
         double d12 = bb.minZ + d4 * d9;
         double d13 = bb.maxZ + d4 * d9;
         double d14 = MathUtil.clamp(uf_02.x, d10, d11);
         double d15 = uf_02.x - d14;
         double d8;
         if (Math.sqrt(d15 * d15 + (d8 = uf_02.z - MathUtil.clamp(uf_02.z, d12, d13)) * d8) <= d) {
            return true;
         }
      }

      return false;
   }

   private AutoMace.ImpactPrediction u(ArrayList<AutoMace.FallSample> arrayList, LivingEntity bj_12, double d) {
      AutoMace.ImpactPrediction ue_22 = new AutoMace.ImpactPrediction();
      double d3 = bj_12.getVelocity().x;
      double d4 = bj_12.getVelocity().y;
      double d5 = bj_12.getVelocity().z;
      boolean bl = bj_12.isOnGround();
      Box bb = bj_12.getBoundingBox();

      for (AutoMace.FallSample uf_02 : arrayList) {
         double d8 = Math.min(uf_02.tick, 5);
         double d9 = d3 * d8;
         double d10 = d5 * d8;
         double d11 = bl ? 0.0 : d4 * Math.min(uf_02.tick, 3);
         double d12 = j(uf_02.x, uf_02.y, uf_02.z, bj_12, d9, d11, d10);
         if (!uf_02.elytraFlying && d12 <= d * 0.9 && uf_02.fallDistance > this.minimumFallDistance()) {
            ue_22.valid = true;
            ue_22.tick = uf_02.tick;
            ue_22.sourceX = uf_02.x;
            ue_22.sourceY = uf_02.y;
            ue_22.sourceZ = uf_02.z;
            double d13 = bb.minY + d11;
            double d14 = bb.maxY + d11;
            ue_22.aimX = (bb.minX + bb.maxX) * 0.5 + d9;
            ue_22.aimY = d13 + (d14 - d13) * 0.75;
            ue_22.aimZ = (bb.minZ + bb.maxZ) * 0.5 + d10;
            break;
         }
      }

      return ue_22;
   }

   private LivingEntity S$src$La_BJ_$ugqo7s() {
      HitResult np = RotationManager.INSTANCE.getExtendedReachRayTrace();
      return this.t(np);
   }

   /** chat-v4 K(AttackCancellationAdapter): the adapter only says whether the attack was already canceled. */
   private void K(boolean cancelled) {
      this.K(cancelled, false);
   }

   /** {@code auto}: called by "Attack" every tick, so the [StunSlam] check line is only written for real clicks. */
   private void K(boolean cancelled, boolean auto) {
      if (!auto) {
         this.logStunSlamCheck(cancelled);
      }

      if (!cancelled && !EngineModule.engineSwapping()) {
         if (!this.P) {
            if (this.canUseHeldItem()) {
               ClientPlayerEntity bm_12 = mc.player;
               if (bm_12 != null) {
                  if (!bm_12.isGliding()) {
                     if (!bm_12.isRemoved()) {
                        HitResult np = RotationManager.INSTANCE.getExtendedReachRayTrace();
                        if (np instanceof EntityHitResult entityHit && entityHit.getEntity() != null) {
                           int n4;
                           LivingEntity bt;
                           ItemStack ux_12;
                           // Vape shouldStunSlam: the shielded player is the one under the crosshair (chat-v4 took the
                           // first player within 5 blocks / 90 degrees, which could be someone else).
                           if (this.bool("Stun Slam")
                              && !(ux_12 = bm_12.getMainHandStack()).isEmpty()
                              && (bt = this.stunSlamTarget(entityHit.getEntity())) != null
                              && (n4 = this.stunMaceSlot(bt)) >= 0
                              && this.stunChance(bt.getId())) {
                              if (isShieldBreaker(ux_12)) {
                                 this.beginStunSlam(bm_12, -1, n4, bt.getId());
                                 return;
                              }

                              int n6 = this.p();
                              if (n6 >= 0) {
                                 // The swap happens before vanilla sends this attack (attackEntity syncs the slot first),
                                 // so this very click is the axe hit that disables the shield.
                                 this.beginStunSlam(bm_12, n6, n4, bt.getId());
                                 return;
                              }
                           }

                           LivingEntity target = this.t(np);
                           int n3;
                           // Only targets from the target settings (no friends, armor stands, filtered mobs).
                           if (this.takesTarget(target) && (n3 = this.j(target)) >= 0) {
                              // Already holding a mace that is as good: keep it (a swap would also reset the cooldown).
                              double heldScore = this.o(bm_12.getMainHandStack(), this.D(), target);
                              double bestScore = this.o(inventory(bm_12).getStack(n3), this.D(), target);
                              if (heldScore >= 0.0 && heldScore >= bestScore) {
                                 return;
                              }

                              this.Ok = inventory(bm_12).getSelectedSlot();
                              this.selectOwn(bm_12, n3);
                              this.P = true;
                              this.Oj = 0;
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private AutoMace.ImpactPrediction J(ClientPlayerEntity bm_12, ClientWorld pv_12, LivingEntity bj_12, double d) {
      return this.u(this.L(bm_12, pv_12, false, 0), bj_12, d);
   }

   private double P(float f2) {
      if (f2 <= 3.0F) {
         return 4.0 * f2;
      } else {
         return f2 <= 8.0F ? 12.0 + 2.0 * (f2 - 3.0) : 22.0 + f2 - 8.0;
      }
   }

   private LivingEntity D(ClientPlayerEntity bm_12) {
      ClientWorld px_02 = mc.world;
      if (px_02 == null) {
         return null;
      } else {
         double d = this.num("Aim Range");
         LivingEntity bj_12 = null;
         double d3 = Double.MAX_VALUE;

         for (Entity e : toList(px_02.getEntities())) {
            if (e instanceof LivingEntity bj_13) {
               double d4;
               double d5;
               double d8;
               if (this.s(bm_12, bj_13)
                  && !(Math.sqrt((d8 = bj_13.getX() - bm_12.getX()) * d8 + (d5 = bj_13.getZ() - bm_12.getZ()) * d5) > d)
                  && (d4 = bm_12.distanceTo(bj_13)) < d3) {
                  d3 = d4;
                  bj_12 = bj_13;
               }
            }
         }

         return bj_12;
      }
   }

   private PlayerEntity e() {
      ClientPlayerEntity bm_12 = mc.player;
      return RotationUtil.m(bm_12, 5.0, 90.0, true);
   }

   // ---- Stun Slam (Vape V4 flow on KOTH) ----------------------------------------------------------
   /**
    * The crosshair entity when it is a non-friend living entity holding up a shield; otherwise null. Not only players:
    * training dummies (1.21.9+ mannequins, NPC plugins) are often not player entities but block all the same.
    */
   private LivingEntity stunSlamTarget(Entity crosshair) {
      if (!(crosshair instanceof LivingEntity living) || living == mc.player || !living.isAlive() || !this.takesTarget(living)) {
         return null;
      }

      return living.isBlocking() || this.shieldBlocksOnServer(living) ? living : null;
   }

   /** The entity is using an item that blocks attacks (a shield, or anything with the 1.21.5+ blocks_attacks component). */
   private static boolean shieldRaised(LivingEntity living) {
      return living.isUsingItem() && !living.getActiveItem().isEmpty()
         && living.getActiveItem().get(net.minecraft.component.DataComponentTypes.BLOCKS_ATTACKS) != null;
   }

   /**
    * Whether the raised shield is past its block delay (shield: 0.25 s = 5 ticks) on the server by the time our axe hit
    * arrives there. The axe only disables a shield that really blocks: hit earlier and it just deals damage, the shield
    * stays up and the mace hit is blocked. The client learns the shield went up half a ping late and the axe hit takes
    * another half ping to arrive, so the client's own use ticks plus one round trip are what the server will count.
    */
   private boolean shieldBlocksOnServer(LivingEntity living) {
      if (!shieldRaised(living)) {
         return false;
      }

      var blocks = living.getActiveItem().get(net.minecraft.component.DataComponentTypes.BLOCKS_ATTACKS);
      int delayTicks = blocks == null ? 5 : Math.round(blocks.blockDelaySeconds() * 20.0F);
      return living.getItemUseTime() + this.pingTicks() >= delayTicks;
   }

   /** Our round trip to the server in whole ticks (rounded down, so the estimate never runs ahead of the server). */
   private int pingTicks() {
      if (mc.getNetworkHandler() == null || mc.player == null) {
         return 0;
      }

      var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
      return entry == null ? 0 : Math.max(0, entry.getLatency()) / 50;
   }

   /**
    * An item whose hit disables a raised shield: any axe, plus whatever the server gave the 1.21.5+ weapon component's
    * disable_blocking_for_seconds (that component is what the game itself checks).
    */
   private static boolean isShieldBreaker(ItemStack stack) {
      if (stack == null || stack.isEmpty()) return false;
      if (stack.getItem() instanceof AxeItem || stack.isIn(net.minecraft.registry.tag.ItemTags.AXES)) return true;
      var weapon = stack.get(net.minecraft.component.DataComponentTypes.WEAPON);
      return weapon != null && weapon.disableBlockingForSeconds() > 0.0F;
   }

   private boolean hasAxeReady(ClientPlayerEntity player) {
      return isShieldBreaker(player.getMainHandStack()) || this.p() >= 0;
   }

   /** Writes why Stun Slam will or will not fire on this attack (only while Stun Slam is on and a player is aimed at). */
   private void logStunSlamCheck(boolean cancelled) {
      try {
         ClientPlayerEntity player = mc.player;
         if (player == null || !this.bool("Stun Slam")) return;
         HitResult hit = RotationManager.INSTANCE.getExtendedReachRayTrace();
         Entity aimed = hit instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
         if (!(aimed instanceof LivingEntity target)) {
            STUN_LOG.info("[StunSlam] nothing living under crosshair (hit={}, entity={})", hit == null ? "null" : hit.getType(),
               aimed == null ? "none" : net.minecraft.registry.Registries.ENTITY_TYPE.getId(aimed.getType()));
            return;
         }
         STUN_LOG.info("[StunSlam] target={} type={} screen={} canceled={} engineSwap={} busy={} canUseItem={} gliding={} held={} blocking={} useTimeCheck={} friend={}"
               + " using={} activeItem={} useTicks={} shieldReady={} maceSlot={} axeSlot={} fall={} fallingForSmash={} minFall={} onGround={}",
            target.getName().getString(), net.minecraft.registry.Registries.ENTITY_TYPE.getId(target.getType()),
            mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getName(), cancelled, EngineModule.engineSwapping(), this.P, this.canUseHeldItem(), player.isGliding(),
            player.getMainHandStack().getItem(), target.isBlocking(), target instanceof PlayerEntity targetPlayer && this.I(targetPlayer),
            Targets.friend(target), target.isUsingItem(), target.getActiveItem().getItem(), target.getItemUseTime() + "+ping" + this.pingTicks(),
            this.shieldBlocksOnServer(target),
            this.stunMaceSlot(target), this.p(),
            String.format(java.util.Locale.ROOT, "%.2f", player.fallDistance), this.isFallingForSmash(player), this.minimumFallDistance(),
            player.isOnGround());
      } catch (RuntimeException error) {
         STUN_LOG.info("[StunSlam] check failed: {}", error.toString());
      }
   }

   /** Vape beginStunSlam: remembers the mace and the target; swaps to the axe first when {@code axeSlot} is set. */
   private void beginStunSlam(ClientPlayerEntity player, int axeSlot, int maceSlot, int targetId) {
      PlayerInventory inventory = inventory(player);
      this.Ok = inventory.getSelectedSlot();
      if (axeSlot >= 0) {
         this.selectOwn(player, axeSlot);
      } else {
         this.ownSlot = this.Ok; // the axe was already in hand
      }

      this.OP = maceSlot;
      this.A = player.age;
      this.stunTargetId = targetId;
      this.axeHitSent = false;
      STUN_LOG.info("[StunSlam] start: axe {} (held={}), mace slot {}", axeSlot >= 0 ? "slot " + axeSlot : "already held",
         player.getMainHandStack().getItem(), maceSlot);
      this.Oz = true;
      this.P = true;
      this.Oj = 0;
   }

   /**
    * Right after the axe hit on the stun target. "Stun Slam Timing":
    * Vanilla (default): nothing more this tick; the mace hit goes out next tick through the attack key, like a player
    * clicking again. A blocked axe hit leaves lastDamageTaken at 0, so the mace still deals its full damage.
    * Same Tick (Vape): swap to the mace and hit again now. Grim flags a slot change after an attack in one tick
    * (PacketOrderE). Delay: the mace hit waits "Stun Slam Delay" ms and is sent from a render frame (Grim: Post).
    */
   @Override
   public void onPostAttackEntity(Entity target) {
      if (!this.isEnabled() || !this.Oz || !this.P || target == null || target.getId() != this.stunTargetId) {
         return;
      }

      ClientPlayerEntity player = mc.player;
      if (player == null || mc.interactionManager == null) {
         return;
      }

      if (!isShieldBreaker(player.getMainHandStack())) {
         STUN_LOG.info("[StunSlam] abort: attack went out with {} instead of an axe", player.getMainHandStack().getItem());
         this.abortStunSlam(player);
         return;
      }

      this.axeHitSent = true;
      boolean sameTick = this.is("Stun Slam Timing", TIMING_SAME_TICK);
      boolean delayed = this.is("Stun Slam Timing", TIMING_DELAY);
      if (!sameTick && !delayed) {
         STUN_LOG.info("[StunSlam] axe hit sent, mace hit next tick");
         return;
      }

      if (delayed && this.stunSlamDelayMs() > 0) {
         // The mace hit waits for "Stun Slam Delay"; onFrame / onTickHead send it once the time is up.
         this.stunAxeHitAt = System.nanoTime();
         STUN_LOG.info("[StunSlam] axe hit sent, mace hit in {} ms", this.stunSlamDelayMs());
         return;
      }

      this.Oz = false;
      this.finishStunSlam(player, target);
      this.OP = -1;
   }

   private long stunSlamDelayMs() {
      return Math.max(0L, Math.round(this.num("Stun Slam Delay")));
   }

   /** Checked every frame (millisecond precision) and every tick: sends the delayed mace hit when its time is up. */
   @Override
   public void onFrame() {
      if (this.isEnabled() && inGame()) this.runDelayedStunSlam(mc.player);
   }

   /** True while a delayed mace hit is pending (also when it was just sent or dropped this call). */
   private boolean runDelayedStunSlam(ClientPlayerEntity player) {
      if (this.stunAxeHitAt == 0L || !this.Oz || !this.P) {
         this.stunAxeHitAt = 0L;
         return false;
      }

      long waited = (System.nanoTime() - this.stunAxeHitAt) / 1_000_000L;
      long delay = this.stunSlamDelayMs();
      if (waited < delay) {
         return true;
      }

      HitResult hit = RotationManager.INSTANCE.getExtendedReachRayTrace();
      Entity target = hit instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
      if (target == null || target.getId() != this.stunTargetId || waited > delay + 500L || mc.currentScreen != null) {
         STUN_LOG.info("[StunSlam] abort after {} ms: target left the crosshair (or a screen opened)", waited);
         this.stunAxeHitAt = 0L;
         this.abortStunSlam(player);
         return true;
      }

      this.stunAxeHitAt = 0L;
      this.Oz = false;
      STUN_LOG.info("[StunSlam] delayed mace hit after {} ms", waited);
      this.finishStunSlam(player, target);
      this.OP = -1;
      return true;
   }

   /**
    * The tick after the axe hit: the Vanilla timing's mace hit (also the fallback when a same-tick one did not run).
    * Pressed through the attack key, so vanilla doAttack sends it with its swing in this tick's input handling.
    */
   private void tickStunSlamFollowup(ClientPlayerEntity player) {
      if (this.stunAxeHitAt != 0L) {
         this.runDelayedStunSlam(player);
         return;
      }

      if (player.age < this.A) {
         this.abortStunSlam(player); // another player entity (respawn): nothing to follow up
         return;
      }

      if (player.age <= this.A) {
         return;
      }

      if (!this.axeHitSent) {
         // The axe attack never went out (canceled, no attack that tick): a mace hit now would go into the raised shield.
         STUN_LOG.info("[StunSlam] abort: the axe hit never went out");
         this.abortStunSlam(player);
         return;
      }

      HitResult hit = RotationManager.INSTANCE.getExtendedReachRayTrace();
      Entity target = hit instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
      if (target == null || target.getId() != this.stunTargetId || mc.currentScreen != null) {
         STUN_LOG.info("[StunSlam] abort next tick: target left the crosshair (or a screen opened)");
         this.abortStunSlam(player);
         return;
      }

      if (this.bool("Smash Only") && !airborne(player) && !this.isFallingForSmash(player)) {
         STUN_LOG.info("[StunSlam] abort next tick: landed before the mace hit");
         this.abortStunSlam(player);
         return;
      }

      STUN_LOG.info("[StunSlam] next-tick mace hit (fall={})", String.format(java.util.Locale.ROOT, "%.2f", player.fallDistance));
      this.Oz = false;
      this.axeHitSent = false;
      if (this.S(player, this.OP)) {
         this.selectOwn(player, this.OP);
         AttackKeyController.releaseAttackKey();
         this.a = AttackKeyController.requestSyntheticAttack(this);
      }

      this.OP = -1;
      this.A = -1;
      this.stunTargetId = -1;
   }

   /** Swaps to the remembered mace and attacks {@code target} now; false when the mace slot is no longer a mace. */
   private boolean finishStunSlam(ClientPlayerEntity player, Entity target) {
      boolean landed = false;
      this.axeHitSent = false;
      if (this.S(player, this.OP)) {
         this.selectOwn(player, this.OP);
         // attackEntity syncs the selected slot before the attack packet, so the server sees the mace.
         mc.interactionManager.attackEntity(player, target);
         player.swingHand(Hand.MAIN_HAND);
         landed = true;
      }

      STUN_LOG.info("[StunSlam] same-tick mace hit {} (fall={})", landed ? "sent" : "skipped: mace slot is no longer a mace",
         String.format(java.util.Locale.ROOT, "%.2f", player.fallDistance));

      this.A = -1;
      this.stunTargetId = -1;
      return landed;
   }

   /** Vape abortWeaponSwap: put the original slot back and forget the stun slam. */
   private void abortStunSlam(ClientPlayerEntity player) {
      this.restoreOwnSlot(player);
      this.axeHitSent = false;
      this.stunAxeHitAt = 0L;
      this.Oz = false;
      this.P = false;
      this.Oj = 0;
      this.OP = -1;
      this.A = -1;
      this.stunTargetId = -1;
   }

   /** "Minimum Fall Distance": never under vanilla's 1.5 blocks, below which the mace does not smash. */
   private double minimumFallDistance() {
      return Math.max(1.5, this.num("Minimum Fall Distance"));
   }

   private boolean isFallingForSmash(PlayerEntity player) {
      if (player == null) {
         return false;
      } else {
         double deltaY = player.getY() - player.lastRenderY;
         boolean falling = deltaY < 0.0;
         boolean hasFallDistance = player.fallDistance > this.minimumFallDistance();
         boolean isGliding = player.isGliding();
         return falling && hasFallDistance && !isGliding;
      }
   }

   private static enum ElytraState {
      IDLE,
      WAITING_FOR_GLIDE_END,
      ABORTED_THIS_FLIGHT;
   }

   private static class FallSample {
      public int tick;
      public double x;
      public double y;
      public double z;
      public float fallDistance;
      public boolean elytraFlying;

      private FallSample() {
      }
   }

   private static class ImpactPrediction {
      public boolean valid;
      public int tick;
      public double sourceX;
      public double sourceY;
      public double sourceZ;
      public double aimX;
      public double aimY;
      public double aimZ;

      private ImpactPrediction() {
      }
   }
}
