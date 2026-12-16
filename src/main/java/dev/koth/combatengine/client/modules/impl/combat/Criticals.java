package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.event.interaction.AttackAttemptEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.handlers.SprintOverrideHandler;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.utils.simulation.PlayerPrediction;
import dev.koth.combatengine.client.utils.simulation.SimulatedPlayer;
import dev.koth.combatengine.client.utils.targeting.EntityRaycasts;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround;
import net.minecraft.util.math.Vec3d;

public class Criticals extends Module {
   private static final CharSequence RELEASE = CatalogText.literal("Release");
   private static final CharSequence DELAY = CatalogText.literal("Delay");
   private static final CharSequence UNSPRINT = CatalogText.literal("Unsprint");
   private static final CharSequence GROUND = CatalogText.literal("Ground");
   private static final CharSequence VANILLA = CatalogText.literal("Vanilla");
   private static ChoiceSetting mode;
   private static ChoiceSetting resume;
   private static FloatRangeSetting resumeDelay;
   private boolean sprintSuppressed;
   private int resumeTicks;

   public Criticals() {
      super(new ModuleInfo(CatalogText.literal("Criticals"), CatalogText.literal("Ensures critical hits"), ModuleCategory.COMBAT));
   }

   @Override
   public void postInitialize() {
      this.sprintSuppressed = false;
      this.resumeTicks = -1;
      mode.description(CatalogText.literal("Releases forward key to land criticals"));
      resume.setVisibilityPredicate(ignored -> mode.isSelected(RELEASE));
      resume.description(CatalogText.literal("When forward returns after the hit"));
      resumeDelay.setVisibilityPredicate(ignored -> {
         String[] controlState = SpearReach.readSharedControlState();
         ChoiceSetting condition = mode;
         CharSequence option = RELEASE;
         if (controlState == null) {
            if (!condition.isSelected(option)) {
               return false;
            }

            condition = resume;
            option = DELAY;
         }

         return condition.isSelected(option);
      });
      resumeDelay.tooltip("Timing");
   }

   @Override
   public void onDisable() {
      String[] controlState = SpearReach.readSharedControlState();
      if (controlState == null) {
         if (this.sprintSuppressed) {
            SprintOverrideHandler.setSuppressSprint(false);
            this.sprintSuppressed = false;
         }

         this.resumeTicks = -1;
      }

      super.onDisable();
   }

   @Override
   public CharSequence getSuffix() {
      return mode.getValue();
   }

   private static boolean isCurrentAttackReady() {
      String[] controlState = SpearReach.readSharedControlState();

      try {
         Class.forName(MinecraftClient.class.getName(), true, MinecraftClient.class.getClassLoader());
      } catch (ClassNotFoundException var2) {
         throw new IllegalStateException("Resolved class initialization failed", var2);
      }

      float difference = client.player.getAttackCooldownProgress(0.5F) - 0.9F;
      return controlState != null ? difference != 0.0F : difference > 0.0F;
   }

   private static boolean isNextAttackReady() {
      String[] controlState = SpearReach.readSharedControlState();

      try {
         Class.forName(MinecraftClient.class.getName(), true, MinecraftClient.class.getClassLoader());
      } catch (ClassNotFoundException var2) {
         throw new IllegalStateException("Resolved class initialization failed", var2);
      }

      float difference = client.player.getAttackCooldownProgress(1.5F) - 0.9F;
      return controlState != null ? difference != 0.0F : difference > 0.0F;
   }

   private static boolean willRemainAirborneWhileFalling(PlayerInputEvent input) {
      String[] controlState = SpearReach.readSharedControlState();
      boolean onGround = client.player.isOnGround();
      if (controlState != null) {
         return onGround;
      } else if (onGround) {
         return false;
      } else if (client.player.isGliding()) {
         return false;
      } else if (client.player.isTouchingWater()) {
         return false;
      } else {
         SimulatedPlayer simulation = PlayerPrediction.forWorld(client.world);

         try {
            simulation.copyFrom(
               client.player,
               client.player.getVelocity(),
               client.player.getYaw(),
               client.player.getPitch(),
               PlayerInputEvent.movementMultiplier(input.forward, input.backward) * 0.98F,
               PlayerInputEvent.movementMultiplier(input.left, input.right) * 0.98F,
               false
            );
            double initialY = simulation.getY();
            simulation.tickPrediction();
            if (simulation.isOnGround()) {
               return false;
            } else if (simulation.isTouchingWater()) {
               return false;
            } else if (simulation.isClimbing()) {
               return false;
            } else if (simulation.getY() >= initialY) {
               return false;
            } else {
               simulation.tickPrediction();
               return !simulation.isOnGround();
            }
         } catch (Throwable var6) {
            return false;
         }
      }
   }

   private static boolean hasTargetInReach() {
      Vec3d eyePosition = client.player.getEyePos();
      String[] controlState = SpearReach.readSharedControlState();
      double range = client.player.getEntityInteractionRange();

      for (Entity entity : client.world.getEntities()) {
         if (controlState != null || entity != client.player && entity instanceof LivingEntity) {
            LivingEntity target = (LivingEntity)entity;
            if (controlState != null || TargetSelection.isValidTarget(target)) {
               double difference = target.getBoundingBox().squaredMagnitude(eyePosition) - range * range;
               if (controlState != null) {
                  return difference != 0.0;
               }

               if (difference <= 0.0) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   @Subscribe
   private void onClientTick(ClientTickEvent event) {
      String[] controlState = SpearReach.readSharedControlState();
      if (controlState == null) {
         if (this.isOutsideWorld()) {
            return;
         }

         if (this.resumeTicks > 0) {
            this.resumeTicks--;
         }

         if (mode.isSelected(UNSPRINT)) {
            return;
         }

         if (!this.sprintSuppressed) {
            return;
         }
      } else if (this.resumeTicks == 0) {
         return;
      }

      SprintOverrideHandler.setSuppressSprint(false);
      this.sprintSuppressed = false;
   }

   private void updateSprintSuppression(PlayerInputEvent input) {
      String[] controlState = SpearReach.readSharedControlState();
      boolean shouldSuppress = isNextAttackReady();
      if (controlState == null) {
         shouldSuppress = shouldSuppress && hasTargetInReach() && willRemainAirborneWhileFalling(input);
         if (shouldSuppress) {
            SprintOverrideHandler.setSuppressSprint(true);
            this.sprintSuppressed = true;
            return;
         }

         if (!this.sprintSuppressed) {
            return;
         }
      } else if (!shouldSuppress) {
         return;
      }

      SprintOverrideHandler.setSuppressSprint(false);
      this.sprintSuppressed = false;
   }

   @Subscribe(
      priority = EventPriority.LOWEST
   )
   private void onPlayerInput(PlayerInputEvent input) {
      String[] controlState = SpearReach.readSharedControlState();
      boolean outsideWorld = this.isOutsideWorld();
      if (controlState != null) {
         if (outsideWorld) {
            this.updateSprintSuppression(input);
         } else if (mode.isSelected(RELEASE)) {
            this.resumeTicks = -1;
         } else {
            if (client.player.isTouchingWater()) {
               input.forward = false;
            }
         }
      } else if (!outsideWorld) {
         if (mode.isSelected(UNSPRINT)) {
            this.updateSprintSuppression(input);
         } else if (mode.isSelected(RELEASE)) {
            if (client.player.isOnGround() || client.player.getVelocity().y > 0.0 || client.player.isGliding() || client.player.isTouchingWater()) {
               this.resumeTicks = -1;
            } else if (this.resumeTicks != 0) {
               if (isNextAttackReady()) {
                  if (hasTargetInReach()) {
                     if (willRemainAirborneWhileFalling(input)) {
                        input.forward = false;
                     }
                  }
               }
            }
         }
      }
   }

   @Subscribe
   public void onAttackAttempt(AttackAttemptEvent event) {
      String[] controlState = SpearReach.readSharedControlState();
      boolean outsideWorld = this.isOutsideWorld();
      boolean sendPackets;
      if (controlState != null) {
         sendPackets = isCurrentAttackReady();
      } else {
         if (outsideWorld) {
            return;
         }

         if (!(event.getTarget() instanceof LivingEntity)) {
            return;
         }

         boolean critical = EntityRaycasts.isCriticalState();
         if (isCurrentAttackReady() && critical && !resume.isSelected(GROUND)) {
            this.resumeTicks = resume.isSelected(DELAY) ? Math.max(0, Math.round(resumeDelay.sampleGaussian())) : 0;
         }

         if (critical) {
            return;
         }

         sendPackets = mode.isSelected(VANILLA);
      }

      if (sendPackets) {
         client.player.networkHandler.sendPacket(new PositionAndOnGround(client.player.getX(), client.player.getY() + 0.2, client.player.getZ(), false, false));
         client.player.networkHandler.sendPacket(new PositionAndOnGround(client.player.getX(), client.player.getY() + 0.1, client.player.getZ(), false, false));
      }
   }

   public static void appendBootstrapSettings(Criticals Module) {
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, resume);
      CatalogSettings.append(Module, resumeDelay);
   }

   public static void assignBootstrapSettings(Criticals Module, ChoiceSetting preparedMode, ChoiceSetting preparedResume, FloatRangeSetting preparedResumeDelay) {
      mode = preparedMode;
      resume = preparedResume;
      resumeDelay = preparedResumeDelay;
   }
}
