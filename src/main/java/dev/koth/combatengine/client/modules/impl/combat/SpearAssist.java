package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.rotation.AimTransition;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationSettings;
import dev.koth.combatengine.client.handlers.rotation.RotationVisibility;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.targeting.AimPointMode;
import dev.koth.combatengine.client.utils.targeting.AimPointSettings;
import dev.koth.combatengine.client.utils.targeting.EntityRaycasts;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;

public class SpearAssist extends Module {
   private static final CharSequence BLATANT = CatalogText.literal("Blatant");
   private static final CharSequence CLOSEST = CatalogText.literal("Closest");
   private static final CharSequence NATURAL = CatalogText.literal("Natural");
   private static ChoiceSetting aimMath;
   private static ChoiceSetting aimVector;
   private static ChoiceSetting targetPriority;
   private static BooleanSetting random;
   private static BooleanSetting silentRotations;
   private static BooleanSetting throughWalls;
   private static FloatSetting horizontalSpeed;
   private static FloatSetting verticalSpeed;
   private static FloatSetting range;
   private static FloatSetting fov;
   private static FloatSetting multipoint;
   private boolean waitingForRotationRelease;

   public SpearAssist() {
      super(
         new ModuleInfo(CatalogText.literal("Spear Assist"), CatalogText.literal("Automatically aims at targets while holding a spear"), ModuleCategory.COMBAT)
      );
   }

   @Override
   public void postInitialize() {
      this.waitingForRotationRelease = false;
      horizontalSpeed.setVisibilityPredicate(value -> !aimMath.isSelected(BLATANT));
      verticalSpeed.setVisibilityPredicate(value -> !aimMath.isSelected(BLATANT));
      horizontalSpeed.tooltip("Timing");
      verticalSpeed.tooltip("Timing");
   }

   @Override
   public CharSequence getSuffix() {
      return aimMath.getValue();
   }

   @Override
   public void onEnable() {
      this.waitingForRotationRelease = false;
      super.onEnable();
   }

   @Override
   public void onDisable() {
      if (silentRotations.getValue() && this.rotations().isOwnedBy(this)) {
         this.waitingForRotationRelease = true;
      } else {
         this.waitingForRotationRelease = false;
         this.rotations().cancel(this);
         super.onDisable();
      }
   }

   @Subscribe
   private void onMouseMovement(MouseMovementEvent.Post event) {
      if (this.waitingForRotationRelease) {
         this.finishDisable();
      } else if (this.isOutsideWorld() || MinecraftRenderState.getScreen() != null) {
         this.rotations().beginReturn(this);
      } else if (this.isUsingSpear()) {
         double distance = range.getValue();
         double distanceSquared = distance * distance;
         Vec3d eyes = client.player.getCameraPosVec(1.0F);
         List<LivingEntity> candidates = client.world
            .getEntitiesByClass(LivingEntity.class, client.player.getBoundingBox().expand(distance), entity -> this.isCandidate(eyes, distanceSquared, entity));
         LivingEntity selected = EntityRaycasts.selectTarget(client.player, candidates, eyes, targetPriority);
         LivingEntity target = TargetSelection.resolveTarget(selected);
         if (target == null || eyes.squaredDistanceTo(target.getEntityPos()) > distanceSquared) {
            this.clearAim();
         } else if (!this.isWithinFov(target)) {
            this.clearAim();
         } else {
            boolean aimed = this.rotations()
               .aim(
                  this,
                  RotationPriority.HIGH,
                  target,
                  new AimPointSettings(
                     aimVector.isSelected(CLOSEST) ? AimPointMode.CLOSEST : AimPointMode.STRAIGHT,
                     multipoint.getValue(),
                     random.getValue(),
                     throughWalls.getValue()
                  ),
                  new RotationSettings(
                     silentRotations.getValue() ? RotationVisibility.SILENT : RotationVisibility.VISIBLE,
                     this.transition(),
                     horizontalSpeed.getValue() * 20.0F,
                     verticalSpeed.getValue() * 20.0F
                  )
               );
            if (!aimed) {
               this.clearAim();
            }
         }
      } else if (!silentRotations.getValue()
         || !this.rotations().isOwnedBy(this)
         || !DeferredActionQueue.contains(MaceSwap.class) && !DeferredActionQueue.contains(SpearReach.class)) {
         this.clearAim();
      }
   }

   private void clearAim() {
      if (silentRotations.getValue()) {
         this.rotations().beginReturn(this);
      } else {
         this.rotations().cancel(this);
      }
   }

   private void finishDisable() {
      if (!this.rotations().beginReturn(this)) {
         this.waitingForRotationRelease = false;
         super.onDisable();
      }
   }

   private AimTransition transition() {
      if (aimMath.isSelected(NATURAL)) {
         return AimTransition.NATURAL;
      } else {
         return aimMath.isSelected(BLATANT) ? AimTransition.SNAP : AimTransition.EASED;
      }
   }

   private boolean isWithinFov(LivingEntity target) {
      return EntityRaycasts.isWithinFov(client.player, target, fov.getValue());
   }

   private boolean isUsingSpear() {
      if (!this.isOutsideWorld() && client.player.isUsingItem()) {
         ItemStack active = client.player.getActiveItem();
         return active.isEmpty() ? false : InventoryItems.isSpear(active.getItem());
      } else {
         return false;
      }
   }

   private boolean isCandidate(Vec3d eyes, double distanceSquared, LivingEntity entity) {
      return entity != client.player
         && !entity.isRemoved()
         && entity.isAlive()
         && TargetSelection.isValidTarget(entity)
         && eyes.squaredDistanceTo(entity.getEntityPos()) <= distanceSquared
         && this.isWithinFov(entity);
   }

   public static void appendBootstrapSettings(SpearAssist Module) {
      CatalogSettings.append(Module, aimMath);
      CatalogSettings.append(Module, aimVector);
      CatalogSettings.append(Module, targetPriority);
      CatalogSettings.append(Module, random);
      CatalogSettings.append(Module, silentRotations);
      CatalogSettings.append(Module, throughWalls);
      CatalogSettings.append(Module, horizontalSpeed);
      CatalogSettings.append(Module, verticalSpeed);
      CatalogSettings.append(Module, range);
      CatalogSettings.append(Module, fov);
      CatalogSettings.append(Module, multipoint);
   }

   public static void assignBootstrapSettings(
      SpearAssist Module,
      ChoiceSetting preparedAimMath,
      BooleanSetting preparedThroughWalls,
      ChoiceSetting preparedAimVector,
      FloatSetting preparedMultipoint,
      FloatSetting preparedVerticalSpeed,
      ChoiceSetting preparedTargetPriority,
      FloatSetting preparedRange,
      FloatSetting preparedHorizontalSpeed,
      FloatSetting preparedFov,
      BooleanSetting preparedRandom,
      BooleanSetting preparedSilentRotations
   ) {
      aimMath = preparedAimMath;
      throughWalls = preparedThroughWalls;
      aimVector = preparedAimVector;
      multipoint = preparedMultipoint;
      verticalSpeed = preparedVerticalSpeed;
      targetPriority = preparedTargetPriority;
      range = preparedRange;
      horizontalSpeed = preparedHorizontalSpeed;
      fov = preparedFov;
      random = preparedRandom;
      silentRotations = preparedSilentRotations;
   }
}
