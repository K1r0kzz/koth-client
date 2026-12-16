package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.render.WorldRenderEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.mixin.accessor.PersistentProjectileEntityAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.world.WorldGeometry;
import dev.koth.combatengine.client.render.world.WorldProjection;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import dev.koth.combatengine.client.utils.trajectory.BlockImpactProjectileTrajectories;
import dev.koth.combatengine.client.utils.trajectory.BowTrajectories;
import dev.koth.combatengine.client.utils.trajectory.CrossbowTrajectories;
import dev.koth.combatengine.client.utils.trajectory.FluidAwareProjectileTrajectories;
import dev.koth.combatengine.client.utils.trajectory.ThrownProjectileTrajectories;
import dev.koth.combatengine.client.utils.trajectory.WindChargeTrajectories;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.thrown.PotionEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public class Trajectories extends Module {
   private static final int IMPACT_CIRCLE_SEGMENTS = 24;
   private static final double IMPACT_CIRCLE_RADIUS = 0.4;
   private static final double IMPACT_SURFACE_OFFSET = 0.02;
   private static final CharSequence PEARL = CatalogText.literal("Pearl");
   private static final CharSequence POTION = CatalogText.literal("Potion");
   private static final CharSequence WIND_CHARGE = CatalogText.literal("Wind Charge");
   private static final CharSequence BOW = CatalogText.literal("Bow");
   private static final CharSequence CROSSBOW = CatalogText.literal("Crossbow");
   private static final CharSequence FIREWORK = CatalogText.literal("Firework");
   private static final CharSequence ARROW = CatalogText.literal("Arrow");
   private static MultiChoiceSetting trajectories;
   private static ColorSetting pearlColor;
   private static ColorSetting potionColor;
   private static ColorSetting windChargeColor;
   private static ColorSetting bowColor;
   private static ColorSetting crossbowColor;
   private static ColorSetting fireworkColor;
   private static ColorSetting arrowColor;

   public Trajectories() {
      super(new ModuleInfo(CatalogText.literal("Trajectories"), CatalogText.literal("Renders projectile trajectories"), ModuleCategory.RENDER));
   }

   @Override
   public void postInitialize() {
      trajectories.setSelected(CatalogText.literal("Pearl"), true);
      trajectories.setSelected(CatalogText.literal("Potion"), true);
      trajectories.setSelected(CatalogText.literal("Wind Charge"), true);
      trajectories.setSelected(CatalogText.literal("Bow"), true);
      trajectories.setSelected(CatalogText.literal("Crossbow"), true);
      trajectories.setSelected(CatalogText.literal("Firework"), true);
      trajectories.setSelected(CatalogText.literal("Arrow"), true);
      pearlColor.setVisibilityPredicate(ignored -> showsPearls());
      potionColor.setVisibilityPredicate(ignored -> showsPotions());
      windChargeColor.setVisibilityPredicate(ignored -> showsWindCharges());
      bowColor.setVisibilityPredicate(ignored -> showsBow());
      crossbowColor.setVisibilityPredicate(ignored -> showsCrossbow());
      fireworkColor.setVisibilityPredicate(ignored -> showsFireworks());
      arrowColor.setVisibilityPredicate(ignored -> showsArrows());
      pearlColor.tooltip("Appearance");
      potionColor.tooltip("Appearance");
      windChargeColor.tooltip("Appearance");
      bowColor.tooltip("Appearance");
      crossbowColor.tooltip("Appearance");
      fireworkColor.tooltip("Appearance");
      arrowColor.tooltip("Appearance");
   }

   @Subscribe
   private void onWorldRender(WorldRenderEvent event) {
      if (!this.isOutsideWorld()) {
         WorldGeometry geometry = event.getRenderContext().getDepthTestedGeometry();
         float tickDelta = event.getTickProgress();
         if (showsPearls() && holdsItem(Items.ENDER_PEARL)) {
            this.drawTrajectory(geometry, FluidAwareProjectileTrajectories.fromPlayer(client.player, tickDelta), this.trajectoryColor(pearlColor));
         }

         if (showsPearls()) {
            int argb = this.trajectoryColor(pearlColor);

            for (Entity entity : client.world.getEntities()) {
               if (entity.getType() == EntityType.ENDER_PEARL) {
                  this.drawTrajectory(geometry, FluidAwareProjectileTrajectories.fromEntity(entity), argb);
               }
            }
         }

         if (showsPotions() && this.holdsPotion()) {
            this.drawTrajectory(geometry, ThrownProjectileTrajectories.fromPlayer(client.player, tickDelta), this.trajectoryColor(potionColor));
         }

         if (showsPotions()) {
            int argb = this.trajectoryColor(potionColor);

            for (Entity entityx : client.world.getEntities()) {
               if (entityx instanceof PotionEntity) {
                  this.drawTrajectory(geometry, ThrownProjectileTrajectories.fromEntity(entityx), argb);
               }
            }
         }

         if (showsWindCharges() && holdsItem(Items.WIND_CHARGE)) {
            this.drawTrajectory(geometry, WindChargeTrajectories.fromPlayer(client.player, tickDelta), this.trajectoryColor(windChargeColor));
         }

         if (showsWindCharges()) {
            int argb = this.trajectoryColor(windChargeColor);

            for (Entity entityxx : client.world.getEntities()) {
               if (entityxx.getType() == EntityType.WIND_CHARGE) {
                  this.drawTrajectory(geometry, WindChargeTrajectories.fromEntity(entityxx), argb);
               }
            }
         }

         if (showsBow() && holdsItem(Items.BOW)) {
            this.drawTrajectory(geometry, BowTrajectories.fromPlayer(client.player, this.bowChargeTicks(), tickDelta), this.trajectoryColor(bowColor));
         }

         if (showsCrossbow() && holdsItem(Items.CROSSBOW)) {
            ItemStack crossbow = this.heldCrossbow();
            if (!crossbow.isEmpty()) {
               int argb = this.trajectoryColor(crossbowColor);

               for (List<Vec3d> path : CrossbowTrajectories.fromPlayer(client.player, crossbow, tickDelta)) {
                  this.drawTrajectory(geometry, path, argb);
               }
            }
         }

         if (showsFireworks()) {
            int argb = this.trajectoryColor(fireworkColor);

            for (Entity entityxxx : client.world.getEntities()) {
               if (entityxxx instanceof FireworkRocketEntity firework) {
                  this.drawTrajectory(geometry, CrossbowTrajectories.fromFirework(firework), argb);
               }
            }
         }

         if (showsArrows()) {
            int argb = this.trajectoryColor(arrowColor);

            for (Entity entityxxxx : client.world.getEntities()) {
               if (entityxxxx instanceof PersistentProjectileEntity projectile && !((PersistentProjectileEntityAccessor)projectile).invokeIsInGround()) {
                  this.drawTrajectory(geometry, BlockImpactProjectileTrajectories.fromEntity(projectile), argb);
               }
            }
         }
      }
   }

   private int bowChargeTicks() {
      if (!client.player.isUsingItem()) {
         return 20;
      } else {
         ItemStack active = client.player.getActiveItem();
         if (!(active.getItem() instanceof BowItem)) {
            return 20;
         } else {
            int ticks = active.getMaxUseTime(client.player) - client.player.getItemUseTimeLeft();
            return MathHelper.clamp(ticks, 0, 20);
         }
      }
   }

   private static boolean showsPearls() {
      return trajectories.isSelected(PEARL);
   }

   private static boolean showsWindCharges() {
      return trajectories.isSelected(WIND_CHARGE);
   }

   private static boolean showsPotions() {
      return trajectories.isSelected(POTION);
   }

   private static boolean showsBow() {
      return trajectories.isSelected(BOW);
   }

   private static boolean showsCrossbow() {
      return trajectories.isSelected(CROSSBOW);
   }

   private static boolean showsFireworks() {
      return trajectories.isSelected(FIREWORK);
   }

   private static boolean showsArrows() {
      return trajectories.isSelected(ARROW);
   }

   private ItemStack heldCrossbow() {
      ItemStack mainHand = client.player.getMainHandStack();
      if (mainHand.getItem() instanceof CrossbowItem) {
         return mainHand;
      } else {
         ItemStack offHand = client.player.getOffHandStack();
         return offHand.getItem() instanceof CrossbowItem ? offHand : ItemStack.EMPTY;
      }
   }

   private boolean holdsPotion() {
      return holdsItem(Items.SPLASH_POTION) || holdsItem(Items.LINGERING_POTION);
   }

   private static boolean holdsItem(Item item) {
      return client.player.getMainHandStack().getItem() == item || client.player.getOffHandStack().getItem() == item;
   }

   private void drawTrajectory(WorldGeometry geometry, List<Vec3d> path, int argb) {
      if (path.size() >= 2) {
         for (int index = 0; index < path.size() - 1; index++) {
            Vec3d start = path.get(index);
            Vec3d end = path.get(index + 1);
            geometry.drawLine(start.x, start.y, start.z, end.x, end.y, end.z, argb);
         }

         Vec3d penultimate = path.get(path.size() - 2);
         Vec3d impact = path.get(path.size() - 1);
         Vec3d normal = new Vec3d(0.0, 1.0, 0.0);
         if (client.world != null) {
            BlockHitResult hit = client.world.raycast(new RaycastContext(penultimate, impact, ShapeType.COLLIDER, FluidHandling.NONE, client.player));
            if (hit.getType() != Type.MISS) {
               impact = hit.getPos();
               Direction side = hit.getSide();
               normal = new Vec3d(side.getOffsetX(), side.getOffsetY(), side.getOffsetZ());
               Vec3d towardPrevious = penultimate.subtract(impact);
               if (towardPrevious.lengthSquared() > 1.0E-6 && normal.dotProduct(towardPrevious) < 0.0) {
                  normal = normal.multiply(-1.0);
               }
            }
         }

         Vec3d center = impact.add(normal.normalize().multiply(0.02));
         WorldProjection.drawCircle(geometry, center, normal, 0.4, 24, argb);
      }
   }

   private int trajectoryColor(ColorSetting setting) {
      return ColorHelper.fromFloats(setting.getAlphaFraction(), setting.getRedFraction(), setting.getGreenFraction(), setting.getBlueFraction());
   }

   public static void appendBootstrapSettings(Trajectories Module) {
      CatalogSettings.append(Module, trajectories);
      CatalogSettings.append(Module, pearlColor);
      CatalogSettings.append(Module, potionColor);
      CatalogSettings.append(Module, windChargeColor);
      CatalogSettings.append(Module, bowColor);
      CatalogSettings.append(Module, crossbowColor);
      CatalogSettings.append(Module, fireworkColor);
      CatalogSettings.append(Module, arrowColor);
   }

   public static CharSequence bootstrapTrajectoriesOption2() {
      return PEARL;
   }

   public static CharSequence bootstrapTrajectoriesOption5() {
      return POTION;
   }

   public static CharSequence bootstrapTrajectoriesOption() {
      return WIND_CHARGE;
   }

   public static CharSequence bootstrapTrajectoriesOption3() {
      return BOW;
   }

   public static CharSequence bootstrapTrajectoriesOption4() {
      return CROSSBOW;
   }

   public static CharSequence bootstrapTrajectoriesOption7() {
      return FIREWORK;
   }

   public static CharSequence bootstrapTrajectoriesOption6() {
      return ARROW;
   }

   public static void assignBootstrapSettings(
      Trajectories Module,
      ColorSetting preparedArrowColor,
      ColorSetting preparedPearlColor,
      ColorSetting preparedWindChargeColor,
      ColorSetting preparedPotionColor,
      ColorSetting preparedFireworkColor,
      ColorSetting preparedBowColor,
      ColorSetting preparedCrossbowColor,
      MultiChoiceSetting preparedTrajectories
   ) {
      arrowColor = preparedArrowColor;
      pearlColor = preparedPearlColor;
      windChargeColor = preparedWindChargeColor;
      potionColor = preparedPotionColor;
      fireworkColor = preparedFireworkColor;
      bowColor = preparedBowColor;
      crossbowColor = preparedCrossbowColor;
      trajectories = preparedTrajectories;
   }
}
