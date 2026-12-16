package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.render.WorldRenderEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.world.DepthTestedWorldGeometry;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.utils.Rotation;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttackRangeComponent;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public class AimVisualizer extends Module {
   private static FloatSetting size;
   private static ColorSetting serverColor;
   private static ColorSetting clientColor;

   public AimVisualizer() {
      super(
         new ModuleInfo(
            CatalogText.literal("Aim Visualizer"), CatalogText.literal("Shows where server-side rotations are aiming"), ModuleCategory.RENDER, false
         )
      );
   }

   @Override
   public void postInitialize() {
      size.tooltip("Appearance");
      serverColor.tooltip("Appearance");
      clientColor.tooltip("Appearance");
   }

   private Vec3d findEndpoint(Vec3d origin, float pitch, float yaw, AttackRangeComponent range) {
      Vec3d direction = client.player.getRotationVector(pitch, yaw);
      float hitboxMargin = range.hitboxMargin();
      Vec3d minimum = origin.add(direction.multiply(range.getEffectiveMinRange(client.player)));
      Vec3d maximum = origin.add(
         direction.multiply(range.getEffectiveMaxRange(client.player) + Math.max(0.0, client.player.getMovement().dotProduct(direction)))
      );
      BlockHitResult blockHit = client.world.raycast(new RaycastContext(origin, maximum, ShapeType.OUTLINE, FluidHandling.NONE, client.player));
      if (blockHit.getType() != Type.MISS) {
         maximum = blockHit.getPos();
         if (origin.squaredDistanceTo(maximum) < origin.squaredDistanceTo(minimum)) {
            return maximum;
         }
      }

      Box search = Box.of(minimum, hitboxMargin, hitboxMargin, hitboxMargin).stretch(maximum.subtract(minimum)).expand(1.0);
      EntityHitResult entityHit = ProjectileUtil.getEntityCollision(
         client.world, client.player, minimum, maximum, search, EntityPredicates.CAN_HIT, hitboxMargin
      );
      return entityHit != null ? entityHit.getPos() : maximum;
   }

   @Subscribe
   private void onWorldRender(WorldRenderEvent event) {
      if (!this.isOutsideWorld()) {
         if (client.player != null && client.world != null) {
            float tickProgress = event.getTickProgress();
            Vec3d origin = client.player.getCameraPosVec(tickProgress);
            ItemStack heldStack = client.player.getMainHandStack();
            AttackRangeComponent range = (AttackRangeComponent)heldStack.get(DataComponentTypes.ATTACK_RANGE);
            if (range == null) {
               range = AttackRangeComponent.defaultForEntity(client.player);
            }

            boolean showServerAim = this.rotations().isSilentRotationActive();
            Vec3d serverEndpoint = null;
            if (showServerAim) {
               float[] angles = this.getServerAngles();
               float yaw = angles[0];
               float pitch = angles[1];
               serverEndpoint = this.findEndpoint(origin, pitch, yaw, range);
            }

            float clientYaw = client.player.getLerpedYaw(tickProgress);
            float clientPitch = client.player.getLerpedPitch(tickProgress);
            Vec3d clientEndpoint = this.findEndpoint(origin, clientPitch, clientYaw, range);
            int serverArgb = ColorHelper.fromFloats(
               serverColor.getAlphaFraction(), serverColor.getRedFraction(), serverColor.getGreenFraction(), serverColor.getBlueFraction()
            );
            int clientArgb = ColorHelper.fromFloats(
               clientColor.getAlphaFraction(), clientColor.getRedFraction(), clientColor.getGreenFraction(), clientColor.getBlueFraction()
            );
            float serverSize = size.getValue();
            double clientSize = serverSize - 0.001;
            DepthTestedWorldGeometry geometry = event.getRenderContext().getDepthTestedGeometry();
            if (showServerAim) {
               geometry.drawBox(
                  serverEndpoint.x - serverSize * 0.5,
                  serverEndpoint.y - serverSize * 0.5,
                  serverEndpoint.z - serverSize * 0.5,
                  serverSize,
                  serverSize,
                  serverSize,
                  serverArgb
               );
            }

            geometry.drawBox(
               clientEndpoint.x - clientSize * 0.5,
               clientEndpoint.y - clientSize * 0.5,
               clientEndpoint.z - clientSize * 0.5,
               clientSize,
               clientSize,
               clientSize,
               clientArgb
            );
         }
      }
   }

   private float[] getServerAngles() {
      if (this.rotations().isSilentRotationActive()) {
         Rotation rotation = this.rotations().effectiveRotation();
         return new float[]{rotation.yaw(), rotation.pitch()};
      } else {
         Rotation rotation = this.rotations().effectiveRotation();
         return new float[]{rotation.yaw(), rotation.pitch()};
      }
   }

   public static void appendBootstrapSettings(AimVisualizer Module) {
      CatalogSettings.append(Module, size);
      CatalogSettings.append(Module, serverColor);
      CatalogSettings.append(Module, clientColor);
   }

   public static void assignBootstrapSettings(
      AimVisualizer Module, FloatSetting preparedSize, ColorSetting preparedServerColor, ColorSetting preparedClientColor
   ) {
      size = preparedSize;
      serverColor = preparedServerColor;
      clientColor = preparedClientColor;
   }
}
