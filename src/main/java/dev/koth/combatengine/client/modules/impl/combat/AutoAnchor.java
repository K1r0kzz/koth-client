package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.input.SelectedSlotEvent;
import dev.koth.combatengine.client.event.interaction.EntityAttackEvent;
import dev.koth.combatengine.client.event.interaction.ItemUseEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.event.network.PacketSendEvent;
import dev.koth.combatengine.client.event.render.WorldRenderEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.rotation.AimTransition;
import dev.koth.combatengine.client.handlers.rotation.RotationManager;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationSettings;
import dev.koth.combatengine.client.handlers.rotation.RotationVisibility;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.keyboard.KeybindingCache;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.render.world.DepthTestedWorldGeometry;
import dev.koth.combatengine.client.render.world.WorldProjection;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.placement.AnchorController;
import dev.koth.combatengine.client.utils.placement.BlockPlacement;
import dev.koth.combatengine.client.utils.placement.PlacementTarget;
import dev.koth.combatengine.client.utils.targeting.BlockFaceSamples;
import dev.koth.combatengine.client.utils.targeting.BlockRaycasts;
import dev.koth.combatengine.client.utils.targeting.ExplosionDamage;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.RaycastContext;

public class AutoAnchor extends Module {
   private static final CharSequence styleOption = CatalogText.literal("KOTH");
   private static final CharSequence styleOption2 = CatalogText.literal("Classic");
   private static final CharSequence modeOption = CatalogText.literal("Hold");
   private static final CharSequence modeOption2 = CatalogText.literal("Click");
   private static final CharSequence modeOption3 = CatalogText.literal("Auto");
   private static final int USE_COOLDOWN_TICKS = 4;
   private static final int RETURN_DELAY_TICKS = 1;
   private static final int MAX_CHARGES = 4;
   private static final float ORIGINAL_RANGE_CONSTANT = 1.7F;
   private static final int EXPLODED_ANCHOR_TIMEOUT_TICKS = 20;
   private static final int PHASE_TIMEOUT_TICKS = 40;
   private static final int PLACE_MEMORY_TICKS = 6;
   /** How far an anchor blast reaches, and what it does at most before armor. */
   private static final double BLAST_REACH = 10.0;
   private static final double BLAST_MAX = 71.0;
   /** What your own damage counts against the target's (as in Crystal Aura), and how much better another place has to be. */
   private static final double SELF_WEIGHT = 0.35;
   private static final double KEEP_PLACE_BONUS = 4.0;
   /** An anchor that stands already is used if it is worth at least this share of the best place for a new one. */
   private static final double READY_SHARE = 0.9;
   /** From placing to the blast, about. The target is aimed for where it will be by then. */
   private static final int BLAST_AHEAD_TICKS = 4;
   /** Auto: the share of the full blast that has to reach the target. A small one is worth it too: it opens the ground around the target. */
   private static final double AUTO_MIN_SHARE = 0.12;
   /** Auto: the longest a charged anchor waits for a better moment. */
   private static final int AUTO_HOLD_TICKS = 10;
   /** Auto: how long one that would do nothing now, or too much to you, keeps the hands. It stays there for later. */
   private static final int AUTO_POINTLESS_TICKS = 3;
   /** How much the place you are in now counts next to the one you will be in when the anchor goes off. */
   private static final double NOW_SHARE = 0.5;
   /** Auto: how long an anchor waits while there is no place for the block around you. */
   private static final int COVER_MISSING_TICKS = 1;
   /** Ticks from placing the block around you to the blast. */
   private static final int COVER_AHEAD_TICKS = 3;
   /** Auto: from this share of a full blast on, you count as open and one more block goes down. */
   private static final double OPEN_SHARE = 0.35;
   /** Degrees per second for each point of Rotation Speed. */
   private static final float TURN_PER_POINT = 40.0F;
   /** Auto: how long a step that does not work out keeps the hands. */
   private static final int AUTO_STUCK_TICKS = 16;
   /** Auto: the anchor is placed so late that it goes off as the target's protection ends, and this many ticks sooner. */
   private static final int START_MARGIN_TICKS = 1;
   /** Auto: the share of the blast that still has to get through the protection of a weak hit to set the anchor off at once. */
   private static final double WORTH_NOW = 0.5;
   private static ChoiceSetting style;
   private static AnchorController anchorController = new AnchorController(ignored -> !isKOTHStyle());
   private static ChoiceSetting mode;
   private static KeybindSetting activateKey;
   private static BooleanSetting glowstoneStart;
   private static BooleanSetting repeat;
   private static BooleanSetting autoAim;
   private static BooleanSetting silentAim;
   private static FloatSetting rotationSpeed;
   private static BooleanSetting renderPosition;
   private static ColorSetting fillColor;
   private static ColorSetting outlineColor;
   private static BooleanSetting canPlaceLegit;
   private static BooleanSetting safeAnchor;
   private static IntSetting safetyTimeout;
   private static FloatSetting minDamage;
   private static FloatRangeSetting safeBlockDelay;
   private static FloatRangeSetting charges;
   private static FloatRangeSetting chargeDelay;
   private static IntSetting explodeSlot;
   private static FloatRangeSetting explodeDelay;
   private static AutoAnchor instance;
   /** Where the next anchor was going to go: kept unless another place is clearly better. */
   private BlockPos preferredPosition;
   private boolean sequenceRequested;
   private boolean activateWasPressed;
   private boolean restorePending;
   private boolean holdSequenceCompleted;
   private int useCooldownTicks;
   private AutoAnchor.Phase phase;
   private BlockPos anchorPosition;
   private BlockPos queuedAnchor;
   private int chargesRemaining;
   private int nextActionTick;
   private boolean glowstoneStartActive;
   private Vec3d anchorAimPoint;
   private long safetyStartMillis;
   private boolean interacting;
   private boolean suppressPacketFlush;
   private Vec3d lastSentPosition;
   private BlockPos recentlyExplodedAnchor;
   private int explodedAtTick;
   private int placeCheckedTick = -1;
   private int placeSeenTick = -1000;
   private int autoCheckedTick = -1;
   private boolean autoWanted;
   /** Auto: an anchor that already stands in a good place, from an earlier turn or placed by somebody else. */
   private BlockPos readyAnchor;
   /** This anchor got its second block already. */
   private boolean coveredAgain;
   private int coverMissing;
   /** Whose protection is watched, its health a tick ago, and what the hit that protects it did (-1: not known). */
   private LivingEntity hitTarget;
   private float hitHealth;
   private int hitTime;
   private float hitDamage = -1.0F;
   private int meleeAge = -1000;
   private int lastUseAttemptTick;
   private int lastUseCompletedTick;
   private static String renderSection;
   private static String colorSection;
   private static String chargesSection;
   private static String actionTimingSection;
   private static String classicChargeToggleSection;
   private static String classicChargeSection;
   private static String classicExplodeToggleSection;
   private static String classicExplodeSection;
   private static String classicSafetyToggleSection;
   private static String classicSafetySection;
   private static String itemConditionsSection;
   private static String hotbarConditionsSection;
   private static String switchDelaySection;
   private static String switchChanceSection;

   public AutoAnchor() {
      super(
         new ModuleInfo(
            CatalogText.literal("Auto Anchor"),
            CatalogText.literal("Automates anchor placement, charging, and detonation near your target"),
            ModuleCategory.COMBAT
         )
      );
      instance = this;
   }

   /**
    * True while the activate key makes this module place, charge or explode. It needs the hotbar and the rotation for
    * itself then: Crystal Aura and Anchor Macro wait until it is done.
    */
   public static boolean wantsHands() {
      AutoAnchor module = instance;
      if (module == null || !module.isEnabled() || !isKOTHStyle() || module.isOutsideWorld()) {
         return false;
      } else if (MinecraftRenderState.getScreen() != null || activateKey.isListeningForKey()) {
         return false;
      } else if (module.hasSequence()) {
         return true;
      } else if (isAuto()) {
         // Its item is still in your hand for a moment after the last anchor: until your own slot is back, nobody else acts.
         return DeferredActionQueue.contains(module) || module.autoWants();
      } else {
         return module.wantsSequence()
            && (!module.activationUsesUseKey() || module.holdingAnchor())
            && findGlowstoneSlot() != -1
            && InventoryItems.findStackInHotbar(stack -> stack.isOf(Items.RESPAWN_ANCHOR)) != -1
            && module.hasSomewhereToPlace();
      }
   }

   /**
    * Whether an anchor can go somewhere, now or a few ticks ago (between two anchors there is none for a moment).
    * Without this, holding the key where no anchor fits kept Crystal Aura waiting for nothing.
    */
   private boolean hasSomewhereToPlace() {
      int tick = client.player.age;
      if (tick != this.placeCheckedTick) {
         this.placeCheckedTick = tick;
         if (this.crosshairBlock() != null || autoAim.getValue() && !this.activationUsesUseKey() && this.findAnchorPlacement(1.0F) != null) {
            this.placeSeenTick = tick;
         }
      }

      int since = tick - this.placeSeenTick;
      return since >= 0 && since <= PLACE_MEMORY_TICKS;
   }

   private static boolean isAuto() {
      return mode.isSelected(modeOption3);
   }

   /** Hold and Auto both go on for as long as they are wanted: by the key, or by themselves. */
   private static boolean isContinuous() {
      return mode.isSelected(modeOption) || isAuto();
   }

   private static boolean aims() {
      return autoAim.getValue() || isAuto();
   }

   private static boolean repeats() {
      return repeat.getValue() || isAuto();
   }

   private static boolean startsWithGlowstone() {
      return glowstoneStart.getValue() && !isAuto();
   }

   private boolean activatePressed() {
      return isAuto() ? this.autoWants() : activateKey.getKey().isPressed();
   }

   /** Auto: your own right click (eating, a pearl, a block) comes first. */
   private boolean usingHands() {
      return client.player.isUsingItem() || client.options.useKey.isPressed();
   }

   /** Auto: whether the next anchor should go out now. Worked out once per tick. */
   private boolean autoWants() {
      int tick = client.player.age;
      if (tick != this.autoCheckedTick) {
         this.autoCheckedTick = tick;
         this.autoWanted = this.hasSequence() || this.worthAnAnchor();
      }

      return this.autoWanted;
   }

   /** Your age at the last anchor this module set off. */
   public static int lastBlastAge() {
      return instance == null ? -1000 : instance.explodedAtTick;
   }

   private boolean worthAnAnchor() {
      this.readyAnchor = null;
      if (this.usingHands()
         || dev.koth.module.combat.CrystalAura.holdsTurn(this.explodedAtTick)
         || dev.koth.module.combat.CrystalAura.strikesFirst()
         || client.player.isSpectator()
         || findGlowstoneSlot() == -1
         || dev.koth.module.combat.CrystalAura.midCycle()) {
         return false;
      }

      LivingEntity target = this.anchorTarget(client.player.getCameraPosVec(1.0F), 1.0F);
      if (target == null) {
         return false;
      }

      Box box = aheadBox(target, target.getBoundingBox());
      BlockPos position = this.findReadyAnchor(target, box);
      if (InventoryItems.findStackInHotbar(stack -> stack.isOf(Items.RESPAWN_ANCHOR)) != -1) {
         PlacementTarget placement = this.findAnchorPlacement(1.0F);
         if (placement != null
            && (position == null || this.placeValue(position, target, box, 0.0) < this.placeValue(placement.position(), target, box, 0.0) * READY_SHARE)) {
            position = placement.position();
         }
      }

      this.readyAnchor = position != null && this.isAnchor(position) ? position : null;

      if (position == null || this.anchorsOnlySetSpawn(position)) {
         return false;
      }

      if (blastOn(target, box, position) < BLAST_MAX * AUTO_MIN_SHARE) {
         return false;
      }

      Vec3d center = Vec3d.ofCenter(position);
      if (dev.koth.combat.Loot.threatened(center, dev.koth.combat.Loot.ANCHOR, position)) {
         return false;
      }

      double damage = dev.koth.combat.Damage.anchor(target, center);
      double own = dev.koth.combat.Damage.anchor(client.player, center);
      return damage > SELF_WEIGHT * own
         && dev.koth.module.combat.CrystalAura.outbid(
            damage - dev.koth.module.combat.CrystalAura.TURN_SELF_WEIGHT * own, damage >= target.getHealth() + target.getAbsorptionAmount()
         );
   }

   /** The best anchor that already stands around the target, or null. A new one may still be better (see worthAnAnchor). */
   private BlockPos findReadyAnchor(LivingEntity target, Box box) {
      BlockPos feet = BlockPos.ofFloored(target.getEntityPos());
      BlockPos best = null;
      double bestValue = BLAST_MAX * AUTO_MIN_SHARE;

      for (BlockPos position : BlockPos.iterate(feet.add(-2, -1, -2), feet.add(2, 2, 2))) {
         if (this.isAnchor(position) && this.canReach(position)) {
            double value = this.placeValue(position, target, box, bestValue);
            if (value > bestValue && !this.wouldKillYou(position)) {
               bestValue = value;
               best = position.toImmutable();
            }
         }
      }

      return best;
   }

   /** Where the target will be when the anchor goes off, unless a block is in the way. */
   private static Box aheadBox(LivingEntity target, Box box) {
      double velocityX = target.getX() - target.lastX;
      double velocityY = target.isOnGround() ? 0.0 : target.getY() - target.lastY;
      double velocityZ = target.getZ() - target.lastZ;
      double x = 0.0;
      double y = 0.0;
      double z = 0.0;

      for (int tick = 0; tick < BLAST_AHEAD_TICKS; tick++) {
         x += velocityX;
         y += velocityY;
         z += velocityZ;
         velocityX *= 0.91;
         velocityZ *= 0.91;
         velocityY = target.isOnGround() ? 0.0 : (velocityY - 0.08) * 0.98;
      }

      Vec3d from = new Vec3d((box.minX + box.maxX) / 2.0, box.minY + 0.05, (box.minZ + box.maxZ) / 2.0);
      HitResult hit = client.world
         .raycast(new RaycastContext(from, from.add(x, y, z), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, target));
      Vec3d moved = hit.getPos().subtract(from);
      return hit.getType() == Type.MISS ? box.offset(x, y, z) : box.offset(moved.x * 0.8, moved.y, moved.z * 0.8);
   }

   /** What an anchor at this position does to an entity in this box, before armor (at most BLAST_MAX). Nothing in front of a raised shield. */
   private static double blastOn(LivingEntity entity, Box box, BlockPos position) {
      return blastOn(entity, box, position, null);
   }

   /** The same, with one more block standing at the given place. */
   private static double blastOn(LivingEntity entity, Box box, BlockPos position, BlockPos cover) {
      Vec3d center = Vec3d.ofCenter(position);
      Vec3d feet = new Vec3d((box.minX + box.maxX) / 2.0, box.minY, (box.minZ + box.maxZ) / 2.0);
      double distance = center.distanceTo(feet) / BLAST_REACH;
      if (distance >= 1.0 || entity != client.player && dev.koth.combat.Damage.shielded(entity, feet, center)) {
         return 0.0;
      } else {
         double impact = (1.0 - distance) * ExplosionDamage.exposure(center, box, entity, position, cover);
         return (impact * impact + impact) / 2.0 * 7.0 * BLAST_REACH + 1.0;
      }
   }

   /** The blast on the target less a share of the one on you. Below the value to beat, only the first part is worked out. */
   private double placeValue(BlockPos position, LivingEntity target, Box box, double toBeat) {
      double value = blastOn(target, box, position);
      return value <= toBeat ? value : value - SELF_WEIGHT * blastOn(client.player, client.player.getBoundingBox(), position);
   }

   /** Auto: this blast would hurt you more than the target, or there is no target any more. */
   private boolean isPointless() {
      LivingEntity target = this.anchorTarget(client.player.getCameraPosVec(1.0F), 1.0F);
      return target == null
         || blastOn(target, target.getBoundingBox(), this.anchorPosition) <= blastOn(client.player, client.player.getBoundingBox(), this.anchorPosition) * SELF_WEIGHT;
   }

   /** Auto: the target still has the protection of its last hit, so a blast now would only count for what it does on top of that. */
   private boolean isTargetCovered() {
      LivingEntity target = this.anchorTarget(client.player.getCameraPosVec(1.0F), 1.0F);
      return target != null && coveredTicks(target) > 0 && !this.getsThrough(target, this.anchorPosition);
   }

   /** How many ticks from now a blast still meets the protection of the target's last hit. */
   private static int coveredTicks(LivingEntity target) {
      return target.hurtTime - dev.koth.module.combat.CrystalAura.latencyTicks() - 1;
   }

   /** The last hit was a weak one (a sword): the blast still does most of its damage on top of it. */
   private boolean getsThrough(LivingEntity target, BlockPos position) {
      if (target != this.hitTarget || this.hitDamage < 0.0F) {
         return false;
      }

      double blast = dev.koth.combat.Damage.anchor(target, Vec3d.ofCenter(position));
      return blast - this.hitDamage >= blast * WORTH_NOW;
   }

   /** Follows the health of the target, to tell a weak hit from a strong one while its protection lasts. */
   private void watchTarget() {
      LivingEntity target = isAuto() ? this.anchorTarget(client.player.getCameraPosVec(1.0F), 1.0F) : null;
      if (target != null) {
         float health = target.getHealth() + target.getAbsorptionAmount();
         float lost = this.hitHealth - health;
         if (target != this.hitTarget) {
            this.hitDamage = -1.0F;
         } else if (target.hurtTime > this.hitTime) {
            // Without a health to see (some servers hide it) your own sword tells: nothing else of yours hit since.
            int since = client.player.age - this.meleeAge - dev.koth.module.combat.CrystalAura.latencyTicks();
            this.hitDamage = lost > 0.0F ? lost : since >= 0 && since <= 2 ? 0.0F : -1.0F;
         } else if (lost > 0.0F && target.hurtTime > 0) {
            this.hitDamage = Math.max(0.0F, this.hitDamage) + lost; // a second hit on top of it, or the health came later
         }

         this.hitHealth = health;
         this.hitTime = target.hurtTime;
      }

      this.hitTarget = target;
   }

   @Subscribe
   private void onAttack(EntityAttackEvent.Post event) {
      if (event.getPlayer() == client.player && event.getTarget() instanceof LivingEntity) {
         this.meleeAge = client.player.age;
      }
   }

   /**
    * Auto: an anchor placed now would be charged long before the blast counts, and stand there for the target to use or
    * to walk away from. The aim is on its place already; it goes down in time to be placed, covered, charged and set off in one go.
    */
   private boolean isTooEarly(BlockPos position) {
      LivingEntity target = isAuto() ? this.anchorTarget(client.player.getCameraPosVec(1.0F), 1.0F) : null;
      if (target == null || this.getsThrough(target, position)) {
         return false;
      }

      int steps = Math.round(charges.getUpper()) * Math.max(1, Math.round(chargeDelay.getUpper())) + Math.max(1, Math.round(explodeDelay.getUpper()))
         + (safeAnchor.getValue() && ExplosionDamage.anchorDamage(client.player, position, null) >= minDamage.getValue() ? 1 : 0);
      return coveredTicks(target) > steps + START_MARGIN_TICKS;
   }

   /** In the Nether an anchor does not explode. */
   private boolean anchorsOnlySetSpawn(BlockPos position) {
      return (Boolean)client.world.getEnvironmentAttributes().getAttributeValue(net.minecraft.world.attribute.EnvironmentAttributes.RESPAWN_ANCHOR_WORKS_GAMEPLAY, position);
   }

   /** This anchor would kill you, with the blocks that stand between you and it now. */
   private boolean wouldKillYou(BlockPos position) {
      return dev.koth.combat.Damage.anchor(client.player, Vec3d.ofCenter(position)) >= client.player.getHealth() + client.player.getAbsorptionAmount();
   }

   /** Auto goes for the player Crystal Aura is on, else the closest one that is no friend and no bot. */
   private LivingEntity anchorTarget(Vec3d eye, float partialTick) {
      if (!isAuto()) {
         return TargetSelection.findNearestTarget(eye, partialTick);
      } else {
         LivingEntity shared = dev.koth.module.combat.CrystalAura.currentTarget();
         LivingEntity target = shared != null ? shared : dev.koth.combat.Targets.closestPlayer();
         return target == null || target.isInvisible() || target.isSpectator() ? null : target;
      }
   }

   /** The key was let go, but the anchor is already there: charge and explode it instead of leaving it behind. */
   private boolean finishesAfterRelease() {
      return this.hasSequence() && !this.glowstoneStartActive && client.player != null && client.player.age - this.nextActionTick <= PHASE_TIMEOUT_TICKS;
   }

   private static boolean isKOTHStyle() {
      return style.isSelected(styleOption);
   }

   @Override
   public void postInitialize() {
      this.lastUseAttemptTick = -1;
      this.lastUseCompletedTick = -1;
      activateKey.description(
         CatalogText.literal("If this matches your Use Key, start the sequence while holding a respawn anchor so vanilla use packets are not duplicated")
      );
      glowstoneStart.description(CatalogText.literal("Hold the activate key and right-click glowstone on a placed anchor to charge and detonate it"));
      autoAim.description(CatalogText.literal("Rotate for anchor placement, safety blocks, and charge or explode. Same-use-key placement stays manual"));
      canPlaceLegit.description(CatalogText.literal("Require the crosshair raycast to hit the correct block face for placements and anchor interactions"));
      safeAnchor.description(CatalogText.literal("Place a block between you and the anchor before charging, preferring the spot that reduces self-damage most"));
      safetyTimeout.description(
         CatalogText.literal("After this long, skip safety if placement still is not possible and you can interact with the anchor. 0 disables the timeout")
      );
      minDamage.description(CatalogText.literal("Skip the safety block if the anchor wouldn't deal at least this much damage to you"));
      safeBlockDelay.description(CatalogText.literal("Random delay before placing the safety block"));
      mode.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      activateKey.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && !AutoAnchor.isAuto();
         }
      });
      glowstoneStart.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && !AutoAnchor.isAuto();
         }
      });
      repeat.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.mode.isSelected(AutoAnchor.modeOption);
         }
      });
      autoAim.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && !AutoAnchor.isAuto();
         }
      });
      silentAim.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.aims();
         }
      });
      rotationSpeed.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.aims();
         }
      });
      renderPosition.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      fillColor.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.renderPosition.getValue();
         }
      });
      outlineColor.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.renderPosition.getValue();
         }
      });
      canPlaceLegit.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      safeAnchor.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      safetyTimeout.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.safeAnchor.getValue();
         }
      });
      minDamage.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.safeAnchor.getValue();
         }
      });
      safeBlockDelay.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.safeAnchor.getValue();
         }
      });
      charges.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      chargeDelay.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      explodeSlot.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      explodeDelay.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      this.settings.addAll(anchorController.getSettings());
      if (renderSection == null) {
         renderSection = "Appearance";
      }

      renderPosition.tooltip(renderSection);
      if (colorSection == null) {
         colorSection = "Appearance";
      }

      fillColor.tooltip(colorSection);
      outlineColor.tooltip(colorSection);
      if (chargesSection == null) {
         chargesSection = "Timing";
      }

      charges.tooltip(chargesSection);
      if (actionTimingSection == null) {
         actionTimingSection = "Timing";
      }

      chargeDelay.tooltip(actionTimingSection);
      explodeSlot.tooltip(actionTimingSection);
      explodeDelay.tooltip(actionTimingSection);
      if (classicChargeToggleSection == null) {
         classicChargeToggleSection = "Charge";
      }

      anchorController.autoCharge.tooltip(classicChargeToggleSection);
      if (classicChargeSection == null) {
         classicChargeSection = "Charge";
      }

      anchorController.chargeChance.tooltip(classicChargeSection);
      anchorController.charges.tooltip(classicChargeSection);
      anchorController.glowstoneDelay.tooltip(classicChargeSection);
      anchorController.glowstoneChance.tooltip(classicChargeSection);
      if (classicExplodeToggleSection == null) {
         classicExplodeToggleSection = "Explode";
      }

      anchorController.autoExplode.tooltip(classicExplodeToggleSection);
      if (classicExplodeSection == null) {
         classicExplodeSection = "Explode";
      }

      anchorController.explodeSlot.tooltip(classicExplodeSection);
      anchorController.explodeDelay.tooltip(classicExplodeSection);
      anchorController.explodeChance.tooltip(classicExplodeSection);
      if (classicSafetyToggleSection == null) {
         classicSafetyToggleSection = "Safe Anchor";
      }

      anchorController.safeAnchor.tooltip(classicSafetyToggleSection);
      if (classicSafetySection == null) {
         classicSafetySection = "Safe Anchor";
      }

      anchorController.safeBlockDelay.tooltip(classicSafetySection);
      if (itemConditionsSection == null) {
         itemConditionsSection = "Conditions";
      }

      anchorController.itemWhitelist.tooltip(itemConditionsSection);
      if (hotbarConditionsSection == null) {
         hotbarConditionsSection = "Conditions";
      }

      anchorController.hotbarWhitelist.tooltip(hotbarConditionsSection);
      if (switchDelaySection == null) {
         switchDelaySection = "Switch";
      }

      anchorController.switchDelay.tooltip(switchDelaySection);
      if (switchChanceSection == null) {
         switchChanceSection = "Switch";
      }

      anchorController.switchChance.tooltip(switchChanceSection);
   }

   @Override
   public CharSequence getSuffix() {
      return style.getValue();
   }

   @Override
   public void onEnable() {
      super.onEnable();
      this.sequenceRequested = false;
      this.activateWasPressed = false;
      this.restorePending = false;
      this.holdSequenceCompleted = false;
      this.useCooldownTicks = 0;
      this.resetSequence();
      initializeAnchorControllerType();
      AnchorController controller = anchorController;
      initializeAnchorControllerType();
      controller.reset();
   }

   @Override
   public void onDisable() {
      try {
         Class.forName(SpearReach.class.getName(), true, SpearReach.class.getClassLoader());
      } catch (ClassNotFoundException var3) {
         throw new IllegalStateException("Resolved class initialization failed", var3);
      }

      this.sequenceRequested = false;
      this.activateWasPressed = false;
      this.restorePending = false;
      this.holdSequenceCompleted = false;
      this.useCooldownTicks = 0;
      DeferredActionQueue.finish(this, !this.hasSequence());
      this.resetSequence();
      initializeRotationType();
      RotationManager rotations = this.rotations();
      initializeRotationType();
      if (rotations.isOwnedBy(this)) {
         initializeRotationType();
         RotationManager current = this.rotations();
         initializeRotationType();
         current.cancel(this);
      }

      super.onDisable();
   }

   @Subscribe
   private void onItemUse(ItemUseEvent.Pre event) {
      if (!isKOTHStyle()) {
         anchorController.onItemUse(event);
      } else if (event.getPlayer() == client.player && event.getHand() == Hand.MAIN_HAND) {
         if (MinecraftRenderState.getScreen() == null && !activateKey.isListeningForKey()) {
            if (this.lastUseAttemptTick == client.player.age) {
               event.cancel();
            } else if (!this.handleGlowstoneStart(event)) {
               if (event.getHit() instanceof BlockHitResult hit && this.isRecentlyExploded(hit.getBlockPos())) {
                  event.cancel();
               } else if (!this.activationUsesUseKey()) {
                  if (!isAuto() && (this.wantsSequence() || DeferredActionQueue.contains(this))) {
                     event.cancel();
                  }
               } else if (!mode.isSelected(modeOption) || activateKey.getKey().isPressed() || this.hasSequence()) {
                  if (this.isManualChargedAnchorUse(event)) {
                     this.sequenceRequested = false;
                     this.resetSequence();
                     this.finishWithoutRestore();
                     this.useCooldownTicks = 4;
                  } else {
                     boolean start = !this.hasSequence() && event.getStack().isOf(Items.RESPAWN_ANCHOR);
                     if (start && this.anchorFromHit(event.getHit()) == null && findGlowstoneSlot() == -1) {
                        this.sequenceRequested = false;
                     } else {
                        if (start) {
                           this.queuedAnchor = this.anchorFromHit(event.getHit());
                        }

                        if (start || this.hasSequence() || DeferredActionQueue.contains(this) || this.restorePending || this.useCooldownTicks > 0) {
                           if (!mode.isSelected(modeOption) && start) {
                              this.sequenceRequested = true;
                              if (!this.hasSequence()) {
                                 this.restorePending = false;
                                 this.useCooldownTicks = 0;
                              }
                           }

                           event.cancel();
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Subscribe
   private void onItemUseComplete(ItemUseEvent.Post event) {
      if (!isKOTHStyle()) {
         anchorController.onItemUseComplete(event);
      } else {
         if (client.player != null) {
            this.lastUseCompletedTick = client.player.age;
         }
      }
   }

   @Subscribe
   private void onSelectedSlot(SelectedSlotEvent event) {
   }

   @Subscribe
   private void onWorldRender(WorldRenderEvent event) {
      if (isKOTHStyle() && !this.isOutsideWorld() && renderPosition.getValue()) {
         boolean fill = fillColor.getAlpha() > 0;
         boolean outline = outlineColor.getAlpha() > 0;
         if (fill || outline) {
            PlacementTarget target = this.findAnchorPlacement(event.getTickProgress());
            if (target != null) {
               BlockPos position = target.position();
               DepthTestedWorldGeometry geometry = event.getRenderContext().getDepthTestedGeometry();
               if (fill) {
                  geometry.drawBox(position.getX(), position.getY(), position.getZ(), 1.0, 1.0, 1.0, fillColor.getArgb());
               }

               if (outline) {
                  WorldProjection.drawBoxOutline(geometry, new Box(position), outlineColor.getArgb());
               }
            }
         }
      }
   }

   @Subscribe
   private void onTick(ClientTickEvent event) {
      if (isKOTHStyle() && !this.isOutsideWorld()) {
         if (MinecraftRenderState.getScreen() != null || activateKey.isListeningForKey()) {
            this.sequenceRequested = false;
            this.cancelSequence();
            this.activateWasPressed = false;
         }
      }
   }

   @Subscribe
   private void onInputPre(HandleInputEvent.Pre event) {
      if (!isKOTHStyle()) {
         anchorController.onInputPre();
      }
   }

   @Subscribe
   private void onInputPost(HandleInputEvent.Post event) {
      if (!isKOTHStyle()) {
         anchorController.onInputPost();
      } else {
         if (this.useCooldownTicks > 0) {
            this.useCooldownTicks--;
         }

         if (!DeferredActionQueue.contains(this)) {
            this.restorePending = false;
         }

         if (this.recentlyExplodedAnchor != null) {
            this.isRecentlyExploded(this.recentlyExplodedAnchor);
         }

         if (!this.isOutsideWorld()) {
            this.watchTarget();
         }

         if (!this.isOutsideWorld() && dev.koth.combat.TotemFirst.needsHands()) {
            return; // a totem goes first; the anchor goes on from here in the next tick
         }

         if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null && !activateKey.isListeningForKey()) {
            boolean sameUseKey = this.activationUsesUseKey();
            boolean pressed = this.activatePressed();
            boolean hold = isContinuous();
            if (hold && !pressed) {
               this.holdSequenceCompleted = false;
            }

            if (!hold && pressed && !this.activateWasPressed && (!sameUseKey || this.holdingAnchor())) {
               this.sequenceRequested = true;
               if (!this.hasSequence()) {
                  this.restorePending = false;
                  this.useCooldownTicks = 0;
               }
            }

            boolean active = hold ? pressed || this.finishesAfterRelease() : this.sequenceRequested || this.hasSequence();
            if (this.glowstoneStartActive) {
               active = pressed;
            }

            if (isAuto() && this.hasSequence() && this.usingHands()) {
               return; // you are eating or using something: the anchor waits
            }

            if (!active) {
               this.cancelSequence();
               this.activateWasPressed = pressed;
            } else if (hold && !repeats() && this.holdSequenceCompleted && !this.hasSequence()) {
               this.cancelSequence();
               this.activateWasPressed = pressed;
            } else if (sameUseKey && !this.hasSequence() && !this.holdingAnchor()) {
               if (!hold) {
                  this.sequenceRequested = false;
               }

               if (!DeferredActionQueue.contains(this)) {
                  this.cancelSequence();
               }

               this.activateWasPressed = pressed;
            } else if (this.hasSequence()) {
               this.advanceSequence();
               this.activateWasPressed = pressed;
            } else if (!startsWithGlowstone() || !this.useKeyPressed() || sameUseKey && !client.player.getMainHandStack().isOf(Items.GLOWSTONE)) {
               BlockPos anchor = this.consumeQueuedAnchor();
               if (anchor == null && isAuto()) {
                  anchor = this.readyAnchor;
               } else if (anchor == null) {
                  BlockHitResult hit = this.crosshairBlock();
                  if (hit != null && this.isAnchor(hit.getBlockPos())) {
                     anchor = hit.getBlockPos();
                  }
               }

               if (anchor != null) {
                  if (!this.canReach(anchor)) {
                     if (!hold) {
                        this.sequenceRequested = false;
                     }

                     this.cancelSequence();
                     this.activateWasPressed = pressed;
                  } else {
                     this.beginSequence(anchor, this.requestedCharges());
                     this.activateWasPressed = pressed;
                  }
               } else if (startsWithGlowstone() && client.player.getMainHandStack().isOf(Items.GLOWSTONE)) {
                  this.activateWasPressed = pressed;
               } else {
                  this.activateWasPressed = pressed;
                  this.placeFreshAnchor(hold, sameUseKey);
               }
            } else {
               this.activateWasPressed = pressed;
            }
         } else {
            this.sequenceRequested = false;
            this.cancelSequence();
            this.activateWasPressed = false;
         }
      }
   }

   private void placeFreshAnchor(boolean hold, boolean sameUseKey) {
      boolean useAim = aims() && !sameUseKey;
      PlacementTarget placement = null;
      BlockHitResult fallback = null;
      boolean aimed = false;
      if (useAim) {
         placement = this.findAnchorPlacement(this.tickDelta());
         if (placement != null) {
            aimed = true;
         } else if (!isAuto()) {
            fallback = this.crosshairBlock();
         }

         if (fallback == null && !aimed) {
            if (!hold) {
               this.sequenceRequested = false;
            }

            this.cancelSequence();
            return;
         }
      } else {
         fallback = this.crosshairBlock();
         if (fallback == null) {
            if (!hold) {
               this.sequenceRequested = false;
            }

            this.cancelSequence();
            return;
         }
      }

      if (findGlowstoneSlot() == -1) {
         if (!hold) {
            this.sequenceRequested = false;
         }

         this.cancelSequence();
      } else {
         int slot = sameUseKey ? client.player.getInventory().getSelectedSlot() : InventoryItems.findStackInHotbar(stack -> stack.isOf(Items.RESPAWN_ANCHOR));
         if (slot == -1) {
            this.sequenceRequested = false;
            this.cancelSequence();
         } else {
            this.restorePending = false;
            if (sameUseKey || DeferredActionQueue.ensureSelected(this, slot, -1, false)) {
               if (this.useCooldownTicks <= 0 && client.player.getMainHandStack().isOf(Items.RESPAWN_ANCHOR)) {
                  BlockHitResult hit;
                  BlockPos position;
                  if (aimed) {
                     if (placement == null || !this.canUsePlacement(placement)) {
                        return;
                     }

                     hit = placement.hitResult();
                     position = placement.position();
                  } else {
                     hit = fallback;
                     position = BlockPlacement.placementPosition(fallback);
                     if (!this.isPlaceable(position)) {
                        if (!hold) {
                           this.sequenceRequested = false;
                        }

                        this.cancelSequence();
                        return;
                     }

                     if (!BlockRaycasts.intersectsBlock(this.effectiveYaw(), this.effectivePitch(), fallback.getBlockPos())) {
                        return;
                     }

                     if (!this.rotations().isRotationReady() || !this.sentRayHits(fallback.getBlockPos())) {
                        return;
                     }
                  }

                  if (!this.isRecentlyExploded(hit.getBlockPos()) && !this.usedItemThisTick() && !this.isTooEarly(position)) {
                     ActionResult result = this.interact(hit);
                     this.useCooldownTicks = 4;
                     if (result.isAccepted()) {
                        this.rotations().acknowledgeRotation();
                     }

                     if (result.isAccepted() && position != null) {
                        this.beginSequence(position, this.requestedCharges());
                     } else if (!hold) {
                        this.finishSequence();
                     }

                     if (hold && !result.isAccepted()) {
                        this.useCooldownTicks = Math.max(this.useCooldownTicks, 1);
                     }
                  }
               }
            }
         }
      }
   }

   @Subscribe
   private void onMouseMovement(MouseMovementEvent.Post event) {
      if (isKOTHStyle()) {
         if (aims()
            && !this.isOutsideWorld()
            && MinecraftRenderState.getScreen() == null
            && this.wantsSequence()
            && (!this.activationUsesUseKey() || this.hasSequence())) {
            Vec3d point = this.aimPoint();
            if (point == null) {
               this.releaseAim();
            } else {
               RotationSettings settings = RotationSettings.uniform(
                  silentAim.getValue() ? RotationVisibility.SILENT : RotationVisibility.VISIBLE, AimTransition.EASED, rotationSpeed()
               );
               if (silentAim.getValue() && this.rotations().canRequest(this, RotationPriority.HIGH)) {
                  // Crystal Aura was aiming: go on from its look instead of jumping back to the camera first.
                  float[] look = dev.koth.module.combat.CrystalAura.takeLook();
                  if (look != null) {
                     this.rotations().continueFrom(new dev.koth.combatengine.client.utils.Rotation(look[0], look[1]));
                  }
               }

               if (!this.rotations().aim(this, RotationPriority.HIGH, point, settings)) {
                  this.releaseAim();
               }
            }
         } else {
            this.releaseAim();
         }
      }
   }

   private void beginSequence(BlockPos position, int desiredCharges) {
      this.anchorPosition = position;
      this.chargesRemaining = Math.max(0, desiredCharges - this.chargeCount(position));
      this.coveredAgain = false;
      this.coverMissing = 0;
      FloatRangeSetting delay;
      if (safeAnchor.getValue() && this.needsSafety(this.rankedSafetyCandidates())) {
         this.phase = AutoAnchor.Phase.PLACE_SAFETY;
         delay = safeBlockDelay;
      } else if (this.chargesRemaining <= 0) {
         this.phase = AutoAnchor.Phase.EXPLODE;
         delay = explodeDelay;
      } else {
         this.phase = AutoAnchor.Phase.CHARGE;
         delay = chargeDelay;
      }

      this.nextActionTick = client.player.age + this.sampleDelay(delay);
      this.restorePending = false;
      this.anchorAimPoint = BlockFaceSamples.findClearAimPoint(position, 1.0F);
      this.safetyStartMillis = System.currentTimeMillis();
   }

   private void advanceSequence() {
      if (!this.isAnchor(this.anchorPosition) || !this.canReach(this.anchorPosition)) {
         this.finishSequence();
      } else if (client.player.age >= this.nextActionTick) {
         if (this.phase != AutoAnchor.Phase.PLACE_SAFETY && client.player.age - this.nextActionTick > (isAuto() ? AUTO_STUCK_TICKS : 40)) {
            this.finishSequence();
         } else {
            switch (this.phase) {
               case PLACE_SAFETY:
                  this.placeSafety();
                  break;
               case CHARGE:
                  this.chargeAnchor();
                  break;
               case EXPLODE:
                  this.explodeAnchor();
            }
         }
      }
   }

   private void finishSequence() {
      this.resetSequence();
      if (isAuto() || mode.isSelected(modeOption) && activateKey.getKey().isPressed()) {
         if (!repeats()) {
            this.holdSequenceCompleted = true;
            this.finishWithoutRestore();
            this.releaseAim();
         } else if (this.activationUsesUseKey()) {
            this.scheduleRestore(1);
         }
      } else {
         this.holdSequenceCompleted = false;
         this.sequenceRequested = false;
         this.finishWithoutRestore();
      }
   }

   private void resetSequence() {
      initializePhaseType();
      this.phase = null;
      initializePositionType();
      this.anchorPosition = null;
      initializePositionType();
      this.queuedAnchor = null;
      this.chargesRemaining = 0;
      this.nextActionTick = 0;
      this.glowstoneStartActive = false;
      initializeVectorType();
      this.anchorAimPoint = null;
   }

   private boolean hasSequence() {
      initializePhaseType();
      if (this.phase == null) {
         return false;
      } else {
         initializePositionType();
         return this.anchorPosition != null;
      }
   }

   private void enterChargePhase() {
      if (this.coveredAgain && this.chargeCount(this.anchorPosition) > 0) {
         this.enterExplodePhase();
         return;
      }

      this.phase = AutoAnchor.Phase.CHARGE;
      this.nextActionTick = client.player.age + this.sampleDelay(chargeDelay);
   }

   private void enterExplodePhase() {
      if (this.chargeCount(this.anchorPosition) <= 0) {
         this.finishSequence();
      } else {
         this.phase = AutoAnchor.Phase.EXPLODE;
         this.nextActionTick = client.player.age + this.sampleDelay(explodeDelay);
      }
   }

   private void placeSafety() {
      List<BlockPos> candidates = this.rankedSafetyCandidates();
      if (!this.needsSafety(candidates)) {
         this.enterChargePhase();
      } else {
         PlacementTarget placement = this.safetyPlacement(candidates);
         if (placement != null) {
            this.useSafetyPlacement(placement);
         }

         // Auto: no place for the block around you now. You move, so it gets one more tick, but not the whole timeout.
         this.coverMissing = isAuto() && this.firstSafetyPlacement(candidates) == null ? this.coverMissing + 1 : 0;
         if (this.phase == AutoAnchor.Phase.PLACE_SAFETY && this.coverMissing > COVER_MISSING_TICKS) {
            this.enterChargePhase();
         } else if (this.phase == AutoAnchor.Phase.PLACE_SAFETY && this.safetyTimedOut() && this.anchorHit(this.anchorPosition) != null) {
            this.enterChargePhase();
         }
      }
   }

   private PlacementTarget safetyPlacement(List<BlockPos> candidates) {
      if (aims()) {
         PlacementTarget placement = this.firstSafetyPlacement(candidates);
         return placement != null && this.canUsePlacement(placement) ? placement : null;
      } else {
         BlockHitResult hit = this.crosshairBlock();
         if (hit == null) {
            return null;
         } else {
            BlockPos support = hit.getBlockPos();
            if (support.equals(this.anchorPosition)) {
               return null;
            } else if (!BlockRaycasts.intersectsBlock(this.effectiveYaw(), this.effectivePitch(), support)) {
               return null;
            } else if (this.rotations().isRotationReady() && this.sentRayHits(support)) {
               BlockPos position = support.offset(hit.getSide());
               return !position.equals(this.anchorPosition)
                     && BlockPlacement.isReplaceable(position)
                     && !BlockPlacement.intersectsPlayer(position)
                     && !BlockPlacement.hasBlockingEntity(position)
                  ? new PlacementTarget(position, hit)
                  : null;
            } else {
               return null;
            }
         }
      }
   }

   private boolean safetyTimedOut() {
      int timeout = safetyTimeout.getValue();
      return timeout > 0 && System.currentTimeMillis() - this.safetyStartMillis >= timeout;
   }

   private void useSafetyPlacement(PlacementTarget placement) {
      int slot = this.findSafetyBlockSlot();
      if (slot == -1) {
         this.enterChargePhase();
      } else if (DeferredActionQueue.ensureSelected(this, slot, -1, false)) {
         if (4 - this.useCooldownTicks >= 1) {
            if (client.player.getMainHandStack().getItem() instanceof BlockItem && !this.usedItemThisTick()) {
               ActionResult result = this.interact(placement.hitResult());
               this.useCooldownTicks = 4;
               if (result.isAccepted()) {
                  this.rotations().acknowledgeRotation();
                  if (this.isSolidSafetyBlock(placement.position())) {
                     this.enterChargePhase();
                  }
               }
            }
         }
      }
   }

   /** Where you are when the anchor goes off, if you go on as you do now. */
   private Box boxAtBlast() {
      int ticks = Math.max(1, this.phase == AutoAnchor.Phase.EXPLODE ? 1 : COVER_AHEAD_TICKS);
      Vec3d step = new Vec3d(client.player.getX() - client.player.lastX, 0.0, client.player.getZ() - client.player.lastZ);
      Box box = client.player.getBoundingBox();
      Vec3d from = new Vec3d(box.getCenter().x, box.minY + 0.6, box.getCenter().z);
      HitResult hit = client.world
         .raycast(new RaycastContext(from, from.add(step.multiply(ticks)), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, client.player));
      Vec3d moved = hit.getPos().subtract(from);
      return box.offset(moved.x, 0.0, moved.z);
   }

   /** Auto: the blast would reach you in full although you wanted cover, and there is a place for one more block. Once per anchor. */
   private boolean coverAgain() {
      if (!isAuto() || !safeAnchor.getValue() || this.coveredAgain) {
         return false;
      }

      double own = blastOn(client.player, client.player.getBoundingBox(), this.anchorPosition);
      if (own < BLAST_MAX * OPEN_SHARE) {
         return false;
      }

      List<BlockPos> candidates = this.rankedSafetyCandidates();
      PlacementTarget placement = this.needsSafety(candidates) ? this.firstSafetyPlacement(candidates) : null;
      return placement != null && blastOn(client.player, client.player.getBoundingBox(), this.anchorPosition, placement.position()) < own * 0.5;
   }

   private boolean needsSafety(List<BlockPos> candidates) {
      if (safeAnchor.getValue() && client.player != null && client.world != null && this.anchorPosition != null) {
         float minimum = minDamage.getValue();
         if (minimum > 0.0F && ExplosionDamage.anchorDamage(client.player, this.anchorPosition, null) < minimum) {
            return false;
         } else {
            BlockPos best = candidates.isEmpty() ? null : candidates.get(0);
            return best == null || !this.isSolidSafetyBlock(best);
         }
      } else {
         return false;
      }
   }

   private List<BlockPos> rankedSafetyCandidates() {
      if (client.player != null && this.anchorPosition != null) {
         BlockPos playerBlock = BlockPos.ofFloored(client.player.getLerpedPos(this.tickDelta()));
         Vec3d anchorCenter = Vec3d.ofCenter(this.anchorPosition);
         Vec3d playerCenter = client.player.getBoundingBox().getCenter();
         Vec3d towardAnchor = anchorCenter.subtract(playerCenter);
         LinkedHashSet<BlockPos> candidates = new LinkedHashSet<>(20);
         this.addSafetyRayCandidates(candidates, playerBlock, playerCenter, anchorCenter, towardAnchor);
         int bottom = client.player.isOnGround() ? 0 : -1;

         for (int y = 0; y >= bottom; y--) {
            for (int x = -1; x <= 1; x++) {
               for (int z = -1; z <= 1; z++) {
                  if (x != 0 || z != 0) {
                     BlockPos position = playerBlock.add(x, y, z);
                     if (towardAnchor(position, playerCenter, towardAnchor)) {
                        candidates.add(position);
                     }
                  }
               }
            }
         }

         List<BlockPos> ranked = new ArrayList<>(candidates);
         Box now = client.player.getBoundingBox();
         Box later = this.boxAtBlast();
         ranked.sort(Comparator.comparingDouble(positionx -> blastOn(client.player, now, this.anchorPosition, positionx) * NOW_SHARE
            + blastOn(client.player, later, this.anchorPosition, positionx)));
         return ranked;
      } else {
         return List.of();
      }
   }

   private void addSafetyRayCandidates(Set<BlockPos> candidates, BlockPos playerBlock, Vec3d playerCenter, Vec3d anchorCenter, Vec3d towardAnchor) {
      Vec3d displacement = anchorCenter.subtract(playerCenter);
      double length = displacement.length();
      if (!(length < 1.0E-4)) {
         Vec3d direction = displacement.multiply(1.0 / length);
         int steps = Math.min(MathHelper.ceil(length), 3);

         for (int step = 1; step <= steps; step++) {
            BlockPos position = BlockPos.ofFloored(playerCenter.add(direction.multiply(step * 0.95)));
            if (!position.equals(playerBlock)
               && !position.equals(this.anchorPosition)
               && Math.abs(position.getY() - playerBlock.getY()) <= 1
               && towardAnchor(position, playerCenter, towardAnchor)) {
               candidates.add(position);
            }
         }
      }
   }

   private static boolean towardAnchor(BlockPos position, Vec3d playerCenter, Vec3d direction) {
      Vec3d displacement = Vec3d.ofCenter(position).subtract(playerCenter);
      return displacement.x * direction.x + displacement.z * direction.z > 0.0;
   }

   private PlacementTarget firstSafetyPlacement(List<BlockPos> candidates) {
      for (BlockPos position : candidates) {
         PlacementTarget placement = this.findSafetyPlacement(position);
         if (placement != null) {
            return placement;
         }
      }

      return null;
   }

   private PlacementTarget findSafetyPlacement(BlockPos position) {
      if (position == null || client.world == null || client.player == null || position.equals(this.anchorPosition)) {
         return null;
      } else if (BlockPlacement.isReplaceable(position)
         && BlockPlacement.hasSupport(position)
         && !BlockPlacement.intersectsPlayer(position)
         && !BlockPlacement.hasBlockingEntity(position)
         && !(dev.koth.module.combat.CrystalAura.serverStandsIn(this.anchorTarget(client.player.getCameraPosVec(1.0F), 1.0F), position))) {
         PlacementTarget placement = BlockPlacement.find(position, canPlaceLegit.getValue());
         if (placement != null
            && !placement.hitResult().getBlockPos().equals(this.anchorPosition)
            && !this.isRecentlyExploded(placement.hitResult().getBlockPos())) {
            Vec3d eye = client.player.getCameraPosVec(1.0F);
            double reach = client.player.getBlockInteractionRange();
            return eye.squaredDistanceTo(placement.hitResult().getPos()) > reach * reach ? null : placement;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private boolean isSolidSafetyBlock(BlockPos position) {
      if (client.world != null && position != null) {
         BlockState state = client.world.getBlockState(position);
         return !state.isAir() && !state.isReplaceable();
      } else {
         return false;
      }
   }

   private static int findGlowstoneSlot() {
      return InventoryItems.findStackInHotbar(stack -> stack.isOf(Items.GLOWSTONE));
   }

   private int findSafetyBlockSlot() {
      int glowstone = InventoryItems.findStackInHotbar(stack -> stack.isOf(Items.GLOWSTONE));
      return glowstone != -1 ? glowstone : InventoryItems.findStackInHotbar(new Predicate<ItemStack>() {
         public boolean test(ItemStack stack) {
            return stack.getItem() instanceof BlockItem && !stack.isOf(Items.RESPAWN_ANCHOR);
         }
      });
   }

   private void chargeAnchor() {
      int existingCharges = this.chargeCount(this.anchorPosition);
      if (this.chargesRemaining > 0 && existingCharges < 4) {
         int slot = findGlowstoneSlot();
         if (slot == -1) {
            this.chargesRemaining = 0;
            this.enterExplodePhase();
         } else if (DeferredActionQueue.ensureSelected(this, slot, -1, false)) {
            if (client.player.getMainHandStack().isOf(Items.GLOWSTONE)) {
               BlockHitResult hit = this.anchorHit(this.anchorPosition);
               if (hit != null && !this.usedItemThisTick()) {
                  ActionResult result = this.interact(hit);
                  if (result.isAccepted()) {
                     this.rotations().acknowledgeRotation();
                     this.chargesRemaining--;
                     if (this.chargesRemaining <= 0) {
                        this.phase = AutoAnchor.Phase.EXPLODE;
                        this.nextActionTick = client.player.age + this.sampleDelay(explodeDelay);
                     } else {
                        this.nextActionTick = client.player.age + this.sampleDelay(chargeDelay);
                     }
                  }
               }
            }
         }
      } else {
         this.enterExplodePhase();
      }
   }

   private void explodeAnchor() {
      int existingCharges = this.chargeCount(this.anchorPosition);
      if (existingCharges <= 0) {
         if (!this.glowstoneStartActive) {
            this.finishSequence();
         }
      } else if (isAuto() && (this.wouldKillYou(this.anchorPosition) || this.isPointless()
         || dev.koth.combat.Loot.threatened(Vec3d.ofCenter(this.anchorPosition), dev.koth.combat.Loot.ANCHOR, this.anchorPosition))) {
         if (client.player.age - this.nextActionTick > AUTO_POINTLESS_TICKS) {
            this.finishSequence(); // it stays there, and is used as soon as it is worth it
         }
      } else if (this.coverAgain()) {
         this.phase = AutoAnchor.Phase.PLACE_SAFETY; // you have moved out from behind the block
         this.coveredAgain = true;
         this.safetyStartMillis = System.currentTimeMillis();
         this.nextActionTick = client.player.age + 1;
      } else if (!isAuto() || client.player.age - this.nextActionTick > AUTO_HOLD_TICKS || !this.isTargetCovered()) {
         int slot = this.explodingSlot(existingCharges);
         if (DeferredActionQueue.ensureSelected(this, slot, -1, false)) {
            if (client.player.getInventory().getStack(slot).isOf(Items.GLOWSTONE) && existingCharges < 4) {
               this.finishSequence();
            } else {
               BlockHitResult hit = this.anchorHit(this.anchorPosition);
               if (hit != null && !this.usedItemThisTick()) {
                  ActionResult result = this.interact(hit);
                  if (result.isAccepted()) {
                     this.rotations().acknowledgeRotation();
                     this.useCooldownTicks = 4;
                     this.recentlyExplodedAnchor = this.anchorPosition;
                     this.explodedAtTick = client.player.age;
                     dev.koth.combat.Loot.blast(Vec3d.ofCenter(this.anchorPosition), dev.koth.combat.Loot.ANCHOR, this.anchorPosition);
                     this.finishSequence();
                  }
               }
            }
         }
      }
   }

   /** Explode Slot, unless it holds glowstone (that click would charge): then the totem, or any slot without glowstone. */
   private int explodingSlot(int existingCharges) {
      int slot = explodeSlot.getValue() - 1;
      if (existingCharges >= MAX_CHARGES || !client.player.getInventory().getStack(slot).isOf(Items.GLOWSTONE)) {
         return slot;
      } else {
         int other = InventoryItems.findStackInHotbar(stack -> stack.isOf(Items.TOTEM_OF_UNDYING));
         if (other == -1) {
            other = InventoryItems.findStackInHotbar(stack -> !stack.isOf(Items.GLOWSTONE));
         }

         return other == -1 ? slot : other;
      }
   }

   private Vec3d aimPoint() {
      if (this.hasSequence()) {
         if (this.phase == AutoAnchor.Phase.PLACE_SAFETY) {
            List<BlockPos> candidates = this.rankedSafetyCandidates();
            if (this.needsSafety(candidates)) {
               PlacementTarget placement = this.firstSafetyPlacement(candidates);
               if (placement != null) {
                  return placement.hitResult().getPos();
               }
            }
         }

         return this.anchorAimPoint(this.anchorPosition);
      } else {
         BlockHitResult hit = isAuto() ? null : this.crosshairBlock();
         if (hit != null && this.isAnchor(hit.getBlockPos())) {
            return hit.getPos();
         } else {
            PlacementTarget placement = this.findAnchorPlacement(this.tickDelta());
            if (placement != null) {
               return placement.hitResult().getPos();
            } else {
               hit = isAuto() ? null : this.crosshairBlock();
               return hit != null ? hit.getPos() : null;
            }
         }
      }
   }

   private Vec3d anchorAimPoint(BlockPos position) {
      if (position == null) {
         return null;
      } else if (client.player == null) {
         return Vec3d.ofCenter(position);
      } else if (this.anchorAimPoint != null && position.equals(this.anchorPosition)) {
         Vec3d eye = client.player.getCameraPosVec(1.0F);
         if (BlockFaceSamples.rayHitsBlock(eye, this.anchorAimPoint, position)) {
            return this.anchorAimPoint;
         } else {
            this.anchorAimPoint = BlockFaceSamples.findClearAimPoint(position, 1.0F);
            return this.anchorAimPoint != null ? this.anchorAimPoint : Vec3d.ofCenter(position);
         }
      } else {
         Vec3d point = BlockFaceSamples.findClearAimPoint(position, 1.0F);
         return point != null ? point : Vec3d.ofCenter(position);
      }
   }

   private boolean canUsePlacement(PlacementTarget placement) {
      float yaw = this.effectiveYaw();
      float pitch = this.effectivePitch();
      if (!this.rotations().isRotationReady() || !this.sentRayHits(placement.hitResult().getBlockPos())) {
         return false;
      } else if (!canPlaceLegit.getValue()) {
         BlockHitResult hit = placement.hitResult();
         return !BlockPlacement.facesEye(hit, client.player.getCameraPosVec(1.0F)) ? false : BlockRaycasts.intersectsBlock(yaw, pitch, hit.getBlockPos());
      } else {
         BlockHitResult hit = BlockRaycasts.raycast(yaw, pitch);
         if (hit == null || hit.getType() != Type.BLOCK) {
            return false;
         } else if (!hit.getBlockPos().equals(placement.hitResult().getBlockPos())) {
            return false;
         } else {
            return hit.getSide() != placement.hitResult().getSide() ? false : !this.rayHitsEntity(hit.getPos());
         }
      }
   }

   private BlockHitResult anchorHit(BlockPos position) {
      if (this.canReach(position) && this.rotations().isRotationReady() && this.sentRayHits(position)) {
         float yaw = this.effectiveYaw();
         float pitch = this.effectivePitch();
         if (!canPlaceLegit.getValue()) {
            Vec3d eye = client.player.getCameraPosVec(1.0F);
            Vec3d end = eye.add(client.player.getRotationVector(pitch, yaw).multiply(client.player.getBlockInteractionRange() + 1.0));
            return VoxelShapes.fullCube().raycast(eye, end, position);
         } else {
            BlockHitResult hit = BlockRaycasts.raycast(yaw, pitch);
            if (hit != null && hit.getType() == Type.BLOCK && hit.getBlockPos().equals(position)) {
               return this.rayHitsEntity(hit.getPos()) ? null : hit;
            } else {
               return null;
            }
         }
      } else {
         return null;
      }
   }

   private PlacementTarget findAnchorPlacement(float partialTick) {
      Vec3d eye = client.player.getCameraPosVec(partialTick);
      LivingEntity target = this.anchorTarget(eye, partialTick);
      if (target == null) {
         return null;
      } else {
         Vec3d currentEye = client.player.getCameraPosVec(1.0F);
         double reach = client.player.getBlockInteractionRange();
         double reachSquared = reach * reach;
         Vec3d targetPosition = target.getLerpedPos(partialTick);
         Vec3d displacement = targetPosition.subtract(target.getEntityPos());
         Box targetBox = target.getBoundingBox().offset(displacement);
         Vec3d feet = new Vec3d(targetPosition.x, targetBox.minY, targetPosition.z);
         int x = MathHelper.floor(feet.x);
         int y = MathHelper.floor(feet.y);
         int z = MathHelper.floor(feet.z);
         Box aheadBox = aheadBox(target, targetBox);
         PlacementTarget best = null;
         double bestValue = -Double.MAX_VALUE;

         for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
               for (int dy = -1; dy <= 2; dy++) {
                  BlockPos position = new BlockPos(x + dx, y + dy, z + dz);
                  if (BlockPlacement.isReplaceable(position) && BlockPlacement.hasSupport(position)) {
                     PlacementTarget placement = BlockPlacement.find(position, canPlaceLegit.getValue());
                     if (placement != null
                        && !this.isRecentlyExploded(placement.hitResult().getBlockPos())
                        && !BlockPlacement.intersectsPlayer(position)
                        && !BlockPlacement.hasBlockingEntity(new Box(position))
                        && !dev.koth.module.combat.CrystalAura.serverStandsIn(target, position)
                        && !(currentEye.squaredDistanceTo(placement.hitResult().getPos()) > reachSquared)) {
                        // A moving target would make the aim jump between places that are as good.
                        double keep = position.equals(this.preferredPosition) ? KEEP_PLACE_BONUS : 0.0;
                        double value = this.placeValue(position, target, aheadBox, bestValue - keep) + keep;
                        if (value > bestValue && this.wouldKillYou(position)) {
                           value = isAuto() ? -Double.MAX_VALUE : value - 10.0 * BLAST_MAX; // with the key: only if there is no other place
                        }

                        if (value > bestValue) {
                           bestValue = value;
                           best = placement;
                        }
                     }
                  }
               }
            }
         }

         this.preferredPosition = best == null ? null : best.position();
         return best;
      }
   }

   private boolean sentRayHits(BlockPos position) {
      if (this.lastSentPosition == null) {
         return true;
      } else {
         Box block = new Box(position);
         Vec3d eye = this.lastSentPosition.add(0.0, client.player.getStandingEyeHeight(), 0.0);
         if (block.contains(eye)) {
            return true;
         } else {
            Vec3d end = eye.add(client.player.getRotationVector(this.effectivePitch(), this.effectiveYaw()).multiply(client.player.getBlockInteractionRange()));
            return block.raycast(eye, end).isPresent();
         }
      }
   }

   private boolean usedItemThisTick() {
      return this.lastUseCompletedTick == client.player.age;
   }

   private ActionResult interact(BlockHitResult hit) {
      this.lastUseAttemptTick = client.player.age;
      this.interacting = true;

      ActionResult var2;
      try {
         var2 = BlockPlacement.interactMainHand(hit, true);
      } finally {
         this.interacting = false;
      }

      return var2;
   }

   @Subscribe
   private void onPacketReceive(PacketReceiveEvent event) {
      if (!isKOTHStyle() && event.getPacket() instanceof BlockUpdateS2CPacket update) {
         anchorController.onBlockUpdate(update);
      }

      if (!isKOTHStyle() && event.getPacket() instanceof ExplosionS2CPacket explosion) {
         anchorController.onExplosion(explosion.center());
      }
   }

   @Subscribe
   private void onPacketSend(PacketSendEvent event) {
      if (event.getPacket() instanceof PlayerMoveC2SPacket movement && movement.changesPosition()) {
         this.lastSentPosition = new Vec3d(movement.getX(0.0), movement.getY(0.0), movement.getZ(0.0));
      }

      if (!(event.getPacket() instanceof PlayerMoveC2SPacket) && !(event.getPacket() instanceof ClientTickEndC2SPacket)) {
         if (this.interacting || anchorController.isInteracting()) {
            this.suppressPacketFlush = true;
         }

         if (this.suppressPacketFlush) {
            event.setFlush(false);
         }
      } else {
         this.suppressPacketFlush = false;
      }
   }

   private boolean rayHitsEntity(Vec3d end) {
      Vec3d eye = client.player.getCameraPosVec(1.0F);
      return ProjectileUtil.raycast(client.player, eye, end, new Box(eye, end).expand(1.0), EntityPredicates.CAN_HIT, eye.squaredDistanceTo(end)) != null;
   }

   private float tickDelta() {
      return client.getRenderTickCounter().getTickProgress(false);
   }

   private float effectiveYaw() {
      return this.rotations().effectiveRotation().yaw();
   }

   private float effectivePitch() {
      return this.rotations().effectiveRotation().pitch();
   }

   private boolean wantsSequence() {
      if (isContinuous()) {
         return !this.activatePressed() ? this.finishesAfterRelease() : repeats() || !this.holdSequenceCompleted || this.hasSequence();
      } else {
         return this.sequenceRequested || this.hasSequence();
      }
   }

   private boolean activationUsesUseKey() {
      if (!isAuto() && client != null && client.options != null && client.options.useKey != null) {
         return activateKey.getKey() == InputKey.NONE ? false : activateKey.getKey() == KeybindingCache.getKey(client.options.useKey);
      } else {
         return false;
      }
   }

   private boolean useKeyPressed() {
      return client.options != null && client.options.useKey != null && KeybindingCache.isPressed(client.options.useKey);
   }

   private boolean isManualChargedAnchorUse(ItemUseEvent.Pre event) {
      if (!this.hasSequence() && event.getStack().isOf(Items.RESPAWN_ANCHOR)) {
         BlockPos position = this.anchorFromHit(event.getHit());
         return position != null && this.chargeCount(position) > 0 && this.canReach(position);
      } else {
         return false;
      }
   }

   private boolean handleGlowstoneStart(ItemUseEvent.Pre event) {
      if (startsWithGlowstone() && event.getStack().isOf(Items.GLOWSTONE) && activateKey.getKey().isPressed()) {
         BlockPos position = this.anchorFromHit(event.getHit());
         if (position != null && this.canReach(position)) {
            if (!this.hasSequence()) {
               this.anchorPosition = position;
               this.phase = AutoAnchor.Phase.EXPLODE;
               this.chargesRemaining = 0;
               this.glowstoneStartActive = true;
               this.restorePending = false;
               this.nextActionTick = client.player.age;
               this.anchorAimPoint = BlockFaceSamples.findClearAimPoint(position, 1.0F);
               this.advanceSequence();
            }

            if (this.chargeCount(position) > 0) {
               event.cancel();
            }

            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private boolean holdingAnchor() {
      return client.player != null && client.player.getMainHandStack().isOf(Items.RESPAWN_ANCHOR);
   }

   private BlockHitResult crosshairBlock() {
      return client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK ? hit : null;
   }

   private BlockPos consumeQueuedAnchor() {
      BlockPos position = this.queuedAnchor;
      this.queuedAnchor = null;
      if (position == null) {
         return null;
      } else {
         return this.isAnchor(position) ? position : null;
      }
   }

   private BlockPos anchorFromHit(HitResult hitResult) {
      if (hitResult instanceof BlockHitResult hit && hit.getType() == Type.BLOCK) {
         return this.isAnchor(hit.getBlockPos()) ? hit.getBlockPos() : null;
      } else {
         return null;
      }
   }

   private boolean isPlaceable(BlockPos position) {
      return position != null
         && BlockPlacement.isReplaceable(position)
         && !BlockPlacement.intersectsPlayer(position)
         && !BlockPlacement.hasBlockingEntity(position);
   }

   private boolean isAnchor(BlockPos position) {
      return position != null && client.world != null && BlockPlacement.isBlock(position, Blocks.RESPAWN_ANCHOR) && !this.isRecentlyExploded(position);
   }

   private boolean isRecentlyExploded(BlockPos position) {
      if (this.recentlyExplodedAnchor != null && client.player != null && this.recentlyExplodedAnchor.equals(position)) {
         if (client.player.age - this.explodedAtTick <= 20 && BlockPlacement.isBlock(position, Blocks.RESPAWN_ANCHOR)) {
            return true;
         } else {
            this.recentlyExplodedAnchor = null;
            return false;
         }
      } else {
         return false;
      }
   }

   private int chargeCount(BlockPos position) {
      return !this.isAnchor(position) ? 0 : (Integer)client.world.getBlockState(position).get(RespawnAnchorBlock.CHARGES);
   }

   private boolean canReach(BlockPos position) {
      return client.player != null && position != null && client.player.canInteractWithBlockAt(position, 0.0);
   }

   private void cancelSequence() {
      boolean hadSequence = this.hasSequence();
      this.resetSequence();
      if (hadSequence) {
         this.finishWithoutRestore();
      } else if (DeferredActionQueue.contains(this) && !this.restorePending) {
         if (isAuto()) {
            DeferredActionQueue.finish(this, true); // your slot back at once: Crystal Aura may go on in the next tick
         } else {
            this.scheduleRestore(1);
         }
      }

      this.releaseAim();
   }

   private void scheduleRestore(int delay) {
      if (DeferredActionQueue.contains(this)) {
         int slot = DeferredActionQueue.selectedSlot(this);
         if (slot == -1) {
            DeferredActionQueue.finish(this, true);
            this.restorePending = false;
         } else {
            DeferredActionQueue.ensureSelected(this, slot, delay, true);
            this.restorePending = true;
         }
      }
   }

   private void finishWithoutRestore() {
      DeferredActionQueue.finish(this, false);
      this.restorePending = false;
   }

   private void releaseAim() {
      if (this.rotations().isOwnedBy(this)) {
         if (!this.rotations().isSilentRotationActive() && !silentAim.getValue()) {
            this.rotations().cancel(this);
         } else if (silentAim.getValue() && !wantsHands() && dev.koth.module.combat.CrystalAura.canTakeBack()) {
            // Crystal Aura goes on from this look; turning back to the camera first would only hold it up.
            this.rotations().cancel(this);
            dev.koth.module.combat.CrystalAura.takeBack();
         } else {
            this.rotations().beginReturn(this);
         }
      }
   }

   private static float rotationSpeed() {
      return rotationSpeed.getValue() * TURN_PER_POINT;
   }

   private int requestedCharges() {
      return MathHelper.clamp(Math.round(charges.sampleUniform()), 1, 4);
   }

   private int sampleDelay(FloatRangeSetting delay) {
      return Math.max(0, Math.round(delay.sampleGaussian()));
   }

   private static void initializeAnchorControllerType() {
      try {
         Class.forName(AnchorController.class.getName(), true, AnchorController.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   private static void initializeRotationType() {
      try {
         Class.forName(RotationManager.class.getName(), true, RotationManager.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   private static void initializePhaseType() {
      try {
         Class.forName(AutoAnchor.Phase.class.getName(), true, AutoAnchor.Phase.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   private static void initializePositionType() {
      try {
         Class.forName(BlockPos.class.getName(), true, BlockPos.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   private static void initializeVectorType() {
      try {
         Class.forName(Vec3d.class.getName(), true, Vec3d.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   public static void appendBootstrapSettings(AutoAnchor Module) {
      CatalogSettings.append(Module, style);
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, activateKey);
      CatalogSettings.append(Module, glowstoneStart);
      CatalogSettings.append(Module, repeat);
      CatalogSettings.append(Module, autoAim);
      CatalogSettings.append(Module, silentAim);
      CatalogSettings.append(Module, rotationSpeed);
      CatalogSettings.append(Module, renderPosition);
      CatalogSettings.append(Module, fillColor);
      CatalogSettings.append(Module, outlineColor);
      CatalogSettings.append(Module, canPlaceLegit);
      CatalogSettings.append(Module, safeAnchor);
      CatalogSettings.append(Module, safetyTimeout);
      CatalogSettings.append(Module, minDamage);
      CatalogSettings.append(Module, safeBlockDelay);
      CatalogSettings.append(Module, charges);
      CatalogSettings.append(Module, chargeDelay);
      CatalogSettings.append(Module, explodeSlot);
      CatalogSettings.append(Module, explodeDelay);
   }

   public static CharSequence bootstrapModeOption() {
      return modeOption;
   }

   public static CharSequence bootstrapModeOption2() {
      return modeOption2;
   }

   public static CharSequence bootstrapModeOption3() {
      return modeOption3;
   }

   public static CharSequence bootstrapStyleOption() {
      return styleOption;
   }

   public static CharSequence bootstrapStyleOption2() {
      return styleOption2;
   }

   public static void assignBootstrapSettings(
      AutoAnchor Module,
      FloatSetting preparedMinDamage,
      BooleanSetting preparedCanPlaceLegit,
      FloatRangeSetting preparedSafeBlockDelay,
      ColorSetting preparedOutlineColor,
      IntSetting preparedSafetyTimeout,
      ChoiceSetting preparedMode,
      BooleanSetting preparedGlowstoneStart,
      FloatRangeSetting preparedChargeDelay,
      BooleanSetting preparedRenderPosition,
      BooleanSetting preparedSafeAnchor,
      IntSetting preparedExplodeSlot,
      BooleanSetting preparedRepeat,
      ChoiceSetting preparedStyle,
      FloatRangeSetting preparedCharges,
      FloatRangeSetting preparedExplodeDelay,
      BooleanSetting preparedAutoAim,
      FloatSetting preparedRotationSpeed,
      ColorSetting preparedFillColor,
      KeybindSetting preparedActivateKey,
      BooleanSetting preparedSilentAim
   ) {
      minDamage = preparedMinDamage;
      canPlaceLegit = preparedCanPlaceLegit;
      safeBlockDelay = preparedSafeBlockDelay;
      outlineColor = preparedOutlineColor;
      safetyTimeout = preparedSafetyTimeout;
      mode = preparedMode;
      glowstoneStart = preparedGlowstoneStart;
      chargeDelay = preparedChargeDelay;
      renderPosition = preparedRenderPosition;
      safeAnchor = preparedSafeAnchor;
      explodeSlot = preparedExplodeSlot;
      repeat = preparedRepeat;
      style = preparedStyle;
      charges = preparedCharges;
      explodeDelay = preparedExplodeDelay;
      autoAim = preparedAutoAim;
      rotationSpeed = preparedRotationSpeed;
      fillColor = preparedFillColor;
      activateKey = preparedActivateKey;
      silentAim = preparedSilentAim;
   }

   private static enum Phase {
      PLACE_SAFETY,
      CHARGE,
      EXPLODE;
   }
}
