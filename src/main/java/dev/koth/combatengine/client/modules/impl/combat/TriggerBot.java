package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.AttackKeyEvent;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.handlers.AttackCooldownTracker;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.settings.ItemListSetting;
import dev.koth.combatengine.client.utils.CooldownTimer;
import dev.koth.combatengine.client.utils.strings.Concat;
import dev.koth.combatengine.client.utils.targeting.EntityPredicates;
import dev.koth.combatengine.client.utils.targeting.EntityRaycasts;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.util.hit.EntityHitResult;

public class TriggerBot extends Module {
   private static final CharSequence CRIT_NONE = CatalogText.literal("None");
   private static final CharSequence CRIT_PRECISE = CatalogText.literal("pCrit");
   private static final CharSequence CRIT_NORMAL = CatalogText.literal("Normal");
   private static final CharSequence EMPTY_SUFFIX = Concat.strings();
   private static ChoiceSetting critMode;
   private static BooleanSetting critOnlyOnSpace;
   private static BooleanSetting attackShields;
   private static BooleanSetting hurtTimeCheck;
   private static BooleanSetting noSweepOrPickHits;
   private static FloatRangeSetting cooldown;
   private static FloatRangeSetting critCooldown;
   private static FloatRangeSetting critRange;
   private static FloatSetting attackDistance;
   private static FloatRangeSetting reactionDelay;
   private static FloatRangeSetting attackDelay;
   private static ItemListSetting itemWhitelist;
   private static HotbarSlotsSetting hotbarWhitelist;
   private CooldownTimer reactionTimer;
   private CooldownTimer attackTimer;
   private CooldownTimer criticalWindowTimer;
   private boolean targetAcquired;
   private long lastAttackTick;
   private long reactionDelayMillis;
   private long attackDelayMillis;
   private double sampledAttackCooldown;
   private static String cooldownTooltip;
   private static String timingTooltip;
   private static String itemWhitelistTooltip;
   private static String otherConditionsTooltip;

   public TriggerBot() {
      super(new ModuleInfo(CatalogText.literal("Trigger Bot"), CatalogText.literal("Attacks when aiming at targets"), ModuleCategory.COMBAT));
   }

   @Override
   public void postInitialize() {
      this.reactionTimer = new CooldownTimer();
      this.attackTimer = new CooldownTimer();
      this.criticalWindowTimer = new CooldownTimer();
      this.lastAttackTick = -1L;
      this.sampledAttackCooldown = 0.9;
      critRange.setAllowOutOfRange(true);
      attackDistance.setAllowOutOfRange(true);
      attackDistance.displayAs(0.0F, CatalogText.literal("Vanilla Reach"));
      attackDelay.description(CatalogText.literal("Delay between attacks"));
      reactionDelay.description(CatalogText.literal("Time on target before attacking"));
      attackDistance.description(CatalogText.literal("Only attack when the crosshair hit on the hitbox is within this distance, 0 uses vanilla reach"));
      if (cooldownTooltip == null) {
         cooldownTooltip = "Timing";
      }

      cooldown.tooltip(cooldownTooltip);
      if (timingTooltip == null) {
         timingTooltip = "Timing";
      }

      critCooldown.tooltip(timingTooltip);
      reactionDelay.tooltip(timingTooltip);
      attackDelay.tooltip(timingTooltip);
      if (itemWhitelistTooltip == null) {
         itemWhitelistTooltip = "Conditions";
      }

      itemWhitelist.tooltip(itemWhitelistTooltip);
      if (otherConditionsTooltip == null) {
         otherConditionsTooltip = "Conditions";
      }

      hotbarWhitelist.tooltip(otherConditionsTooltip);
      noSweepOrPickHits.tooltip(otherConditionsTooltip);
   }

   @Override
   public CharSequence getSuffix() {
      return critMode.isSelected(CRIT_NONE) ? EMPTY_SUFFIX : critMode.getValue();
   }

   @Override
   public void onEnable() {
      super.onEnable();
      this.reactionTimer.reset();
      this.attackTimer.reset();
      this.criticalWindowTimer.reset();
      this.targetAcquired = false;
      this.lastAttackTick = -1L;
      this.reactionDelayMillis = 0L;
      this.attackDelayMillis = 0L;
      this.sampleAttackCooldown();
   }

   @Subscribe
   private void onAttackKey(AttackKeyEvent event) {
      if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null) {
         if (itemWhitelist.acceptsHeldItem() && hotbarWhitelist.permitsCurrentSlot()) {
            float distance = attackDistance.getValue();
            EntityHitResult hit = this.findAttackTarget(distance);
            if (hit != null && hit.getEntity() instanceof LivingEntity target) {
               double var9 = client.player.getEyePos().squaredDistanceTo(hit.getPos());
               if (distance > 0.0F && var9 > distance * distance) {
                  this.resetTargetAcquisition();
               } else if (!TargetSelection.isValidTarget(target)) {
                  this.resetTargetAcquisition();
               } else {
                  LivingEntity selected = TargetSelection.resolveTarget(target);
                  if (selected != null && selected == target) {
                     if (!this.targetAcquired) {
                        this.targetAcquired = true;
                        this.reactionTimer.reset();
                        this.reactionDelayMillis = (long)reactionDelay.sampleGaussian();
                     }

                     if (!hurtTimeCheck.getValue() || !AttackCooldownTracker.hasAttackCooldown(target)) {
                        if (!target.isDead() && target.isAlive()) {
                           if (!(
                              target instanceof PlayerEntity player
                                 && !attackShields.getValue()
                                 && EntityPredicates.isBlocking(player)
                                 && !EntityPredicates.isOutsideBlockingArc(player)
                           )) {
                              float tickProgress = (float)this.sampledAttackCooldown - AttackCooldownTracker.confirmedDamageDelayTicks(target);
                              if (!(client.player.getAttackCooldownProgress(tickProgress) < this.sampledAttackCooldown)) {
                                 if (this.reactionTimer.hasElapsedMillis((double)this.reactionDelayMillis)) {
                                    if (this.attackTimer.hasElapsedMillis((double)this.attackDelayMillis)) {
                                       if (this.lastAttackTick != client.player.age) {
                                          if (this.allowsCriticalTiming(var9)) {
                                             if (!noSweepOrPickHits.getValue() || !EntityRaycasts.wouldSweepAttack() && !EntityRaycasts.wouldPickHit()) {
                                                event.addClick();
                                                this.attackTimer.reset();
                                                this.attackDelayMillis = (long)attackDelay.sampleGaussian();
                                                this.sampleAttackCooldown();
                                                this.lastAttackTick = client.player.age;
                                             }
                                          }
                                       }
                                    }
                                 }
                              }
                           }
                        }
                     }
                  } else {
                     this.resetTargetAcquisition();
                  }
               }
            } else {
               this.resetTargetAcquisition();
            }
         } else {
            this.resetTargetAcquisition();
         }
      }
   }

   private EntityHitResult findAttackTarget(float distance) {
      EntityHitResult hit;
      if (distance == 0.0F) {
         hit = client.crosshairTarget instanceof EntityHitResult entityHit ? entityHit : null;
      } else {
         hit = EntityRaycasts.raycastEntity(client.player, distance);
      }

      if (hit != null) {
         return hit;
      } else {
         SpearReach spearReach = (SpearReach)KothCombatClient.ModuleManager.findFeature(SpearReach.class);
         return spearReach == null ? null : spearReach.findExtendedReachTarget();
      }
   }

   private void sampleAttackCooldown() {
      FloatRangeSetting selected = EntityRaycasts.isCriticalState() && !critMode.isSelected(CRIT_NONE) ? critCooldown : cooldown;
      this.sampledAttackCooldown = selected.sampleGaussian() / 100.0;
   }

   private void resetTargetAcquisition() {
      if (this.targetAcquired) {
         this.reactionTimer.reset();
         this.targetAcquired = false;
      }
   }

   private boolean allowsNonCriticalTiming() {
      return EntityRaycasts.allowsNonCriticalHit() ? true : critOnlyOnSpace.getValue() && !client.options.jumpKey.isPressed() && !client.player.isOnGround();
   }

   private boolean allowsCriticalTiming(double squaredDistance) {
      float lower = critRange.getLower();
      float upper = critRange.getUpper();
      if (!(squaredDistance < lower * lower) && !(squaredDistance > upper * upper)) {
         boolean allow = !critOnlyOnSpace.getValue() || !client.options.jumpKey.isPressed() || !client.player.isOnGround();
         boolean critical = EntityRaycasts.isCriticalState();
         if (critMode.isSelected(CRIT_PRECISE)) {
            if (critical && this.criticalWindowTimer.hasElapsedMillis(0.0) && !client.player.isSprinting()) {
               this.criticalWindowTimer.reset();
            } else {
               allow = this.allowsNonCriticalTiming();
            }
         } else if (critMode.isSelected(CRIT_NORMAL)) {
            if (critical && this.criticalWindowTimer.hasElapsedMillis(0.0)) {
               this.criticalWindowTimer.reset();
            } else {
               allow = this.allowsNonCriticalTiming();
            }
         }

         return allow;
      } else {
         return true;
      }
   }

   @Subscribe
   private void onPacketReceive(PacketReceiveEvent event) {
      if (!this.isOutsideWorld()) {
         Packet<?> packet = event.getPacket();
         if (packet instanceof PlayerPositionLookS2CPacket || packet instanceof PlayerRespawnS2CPacket) {
            this.resetTargetAcquisition();
         }
      }
   }

   public static void appendBootstrapSettings(TriggerBot Module) {
      CatalogSettings.append(Module, critMode);
      CatalogSettings.append(Module, critOnlyOnSpace);
      CatalogSettings.append(Module, attackShields);
      CatalogSettings.append(Module, hurtTimeCheck);
      CatalogSettings.append(Module, noSweepOrPickHits);
      CatalogSettings.append(Module, cooldown);
      CatalogSettings.append(Module, critCooldown);
      CatalogSettings.append(Module, critRange);
      CatalogSettings.append(Module, attackDistance);
      CatalogSettings.append(Module, reactionDelay);
      CatalogSettings.append(Module, attackDelay);
      CatalogSettings.append(Module, itemWhitelist);
      CatalogSettings.append(Module, hotbarWhitelist);
   }

   public static void assignBootstrapSettings(
      TriggerBot Module,
      FloatRangeSetting preparedCooldown,
      ChoiceSetting preparedCritMode,
      FloatRangeSetting preparedReactionDelay,
      BooleanSetting preparedCritOnlyOnSpace,
      FloatRangeSetting preparedAttackDelay,
      ItemListSetting preparedItemWhitelist,
      FloatSetting preparedAttackDistance,
      BooleanSetting preparedNoSweepOrPickHits,
      HotbarSlotsSetting preparedHotbarWhitelist,
      BooleanSetting preparedHurtTimeCheck,
      BooleanSetting preparedAttackShields,
      FloatRangeSetting preparedCritRange,
      FloatRangeSetting preparedCritCooldown
   ) {
      cooldown = preparedCooldown;
      critMode = preparedCritMode;
      reactionDelay = preparedReactionDelay;
      critOnlyOnSpace = preparedCritOnlyOnSpace;
      attackDelay = preparedAttackDelay;
      itemWhitelist = preparedItemWhitelist;
      attackDistance = preparedAttackDistance;
      noSweepOrPickHits = preparedNoSweepOrPickHits;
      hotbarWhitelist = preparedHotbarWhitelist;
      hurtTimeCheck = preparedHurtTimeCheck;
      attackShields = preparedAttackShields;
      critRange = preparedCritRange;
      critCooldown = preparedCritCooldown;
   }
}
