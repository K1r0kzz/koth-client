package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.interaction.CrosshairTargetEvent;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.RegistryListSetting;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.block.Block;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public final class Piercing extends Module {
   private static final CharSequence HURT_TIME = CatalogText.literal("Hurt Time");
   public static BooleanSetting blocks;
   public static BooleanSetting interact;
   public static ChoiceSetting sortTargetsBy;
   public static RegistryListSetting<Block> holdingBlock = new PiercingBlockSelectionSetting(CatalogText.literal("Holding Block"), () -> Registries.BLOCK);

   public Piercing() {
      super(new ModuleInfo(CatalogText.literal("Piercing"), CatalogText.literal("Hit through entities and blocks"), ModuleCategory.COMBAT));
   }

   @Subscribe
   private void onCrosshairTarget(CrosshairTargetEvent event) {
      if (!this.isOutsideWorld()) {
         if (interact.getValue() && client.options.useKey.isPressed() && this.interactionHand() != null) {
            BlockHitResult hit = this.interactionBlockHit();
            if (hit != null && hit.getType() == Type.BLOCK) {
               event.target = hit;
            }
         } else if (!client.player.isUsingItem() && !client.options.useKey.isPressed()) {
            PiercingRay ray = this.attackRay();
            if (ray != null) {
               PiercingTarget target = this.selectTarget(ray, this.maximumAttackDistanceSquared(ray));
               if (target != null) {
                  event.target = target.toHitResult();
               }
            }
         }
      }
   }

   private Hand interactionHand() {
      Item mainItem = client.player.getMainHandStack().getItem();
      Item offhandItem = client.player.getOffHandStack().getItem();
      if (mainItem instanceof BlockItem blockItem && holdingBlock.isEntrySelected(blockItem.getBlock())) {
         return Hand.MAIN_HAND;
      } else {
         return offhandItem instanceof BlockItem blockItem && holdingBlock.isEntrySelected(blockItem.getBlock()) ? Hand.OFF_HAND : null;
      }
   }

   private PiercingTarget selectTarget(PiercingRay ray, double maximumDistanceSquared) {
      List<PiercingTarget> targets = this.collectTargets(ray, maximumDistanceSquared);
      return targets.isEmpty() ? null : this.selectBest(targets);
   }

   private PiercingRay attackRay() {
      if (this.isOutsideWorld()) {
         return null;
      } else {
         ClientPlayerEntity player = client.player;
         Vec3d eye = player.getCameraPosVec(1.0F);
         return new PiercingRay(player, eye, eye.add(player.getRotationVec(1.0F).multiply(this.attackRayLength(player))));
      }
   }

   private double attackRayLength(ClientPlayerEntity player) {
      double attackReach = player.getAttackRange().getEffectiveMaxRange(player);
      return Math.max(attackReach, player.getBlockInteractionRange());
   }

   private double maximumAttackDistanceSquared(PiercingRay ray) {
      ClientPlayerEntity player = ray.player();
      double reach = player.getAttackRange().getEffectiveMaxRange(player);
      double maximum = reach * reach;
      if (blocks.getValue()) {
         return maximum;
      } else {
         BlockHitResult hit = this.raycastBlocks(ray);
         if (hit.getType() == Type.MISS) {
            return maximum;
         } else {
            double hitDistance = ray.start().squaredDistanceTo(hit.getPos());
            return hitDistance < maximum ? hitDistance : maximum;
         }
      }
   }

   private BlockHitResult interactionBlockHit() {
      PiercingRay ray = this.interactionRay();
      return ray == null ? null : this.raycastBlocks(ray);
   }

   private PiercingRay interactionRay() {
      if (this.isOutsideWorld()) {
         return null;
      } else {
         ClientPlayerEntity player = client.player;
         Vec3d eye = player.getCameraPosVec(1.0F);
         Vec3d end = eye.add(player.getRotationVec(1.0F).multiply(player.getBlockInteractionRange()));
         return new PiercingRay(player, eye, end);
      }
   }

   private BlockHitResult raycastBlocks(PiercingRay ray) {
      return client.world.raycast(new RaycastContext(ray.start(), ray.end(), ShapeType.OUTLINE, FluidHandling.NONE, ray.player()));
   }

   private List<PiercingTarget> collectTargets(PiercingRay ray, double maximumDistanceSquared) {
      List<PiercingTarget> targets = new ArrayList<>();
      Box search = ray.player().getBoundingBox().stretch(ray.end().subtract(ray.start())).expand(1.0, 1.0, 1.0);

      for (Entity entity : client.world.getOtherEntities(ray.player(), search, EntityPredicates.CAN_HIT)) {
         if (entity instanceof LivingEntity living && TargetSelection.isValidTarget(living)) {
            Box bounds = entity.getBoundingBox().expand(entity.getTargetingMargin());
            Optional<Vec3d> intersection = bounds.raycast(ray.start(), ray.end());
            if (!intersection.isEmpty()) {
               Vec3d position = intersection.get();
               if (!(ray.start().squaredDistanceTo(position) > maximumDistanceSquared) && ray.player().getAttackRange().isWithinRange(ray.player(), position)) {
                  targets.add(new PiercingTarget(living, position));
               }
            }
         }
      }

      return targets;
   }

   private PiercingTarget selectBest(List<PiercingTarget> targets) {
      if (targets.size() == 1) {
         return targets.get(0);
      } else {
         if (sortTargetsBy.isSelected(HURT_TIME)) {
            targets.sort(Comparator.comparingInt(target -> target.entity().hurtTime));
         } else {
            targets.sort(Comparator.comparingDouble(target -> target.entity().getHealth()));
         }

         return targets.get(0);
      }
   }
}
