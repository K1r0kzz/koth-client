package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.StairsBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.shape.VoxelShape;

public class FastStairs extends Module {
   private static final double MAX_CENTER_DISTANCE = 1.01;

   public FastStairs() {
      super(
         new ModuleInfo(CatalogText.literal("Fast Stairs"), CatalogText.literal("Perfectly jump while walking up on stairs"), ModuleCategory.MOVEMENT, false)
      );
   }

   @Subscribe
   private void onPlayerInput(PlayerInputEvent event) {
      if (!this.isOutsideWorld() && this.isEnabled()) {
         try {
            Class.forName(Screen.class.getName(), true, Screen.class.getClassLoader());
         } catch (ClassNotFoundException var30) {
            throw new IllegalStateException("Resolved class initialization failed", var30);
         }

         if (MinecraftClient.getInstance().currentScreen == null) {
            if (!client.player.isDead()
               && client.player.isOnGround()
               && !client.player.isTouchingWater()
               && !client.player.isInLava()
               && client.player.isSprinting()
               && event.forward) {
               float yawRadians = client.player.getYaw() * (float) (Math.PI / 180.0);
               double forwardX = -MathHelper.sin(yawRadians);
               double forwardZ = MathHelper.cos(yawRadians);
               ShapeContext context = ShapeContext.of(client.player);
               BlockPos feet = BlockPos.ofFloored(client.player.getX(), client.player.getBoundingBox().minY, client.player.getZ());
               BlockState above = client.world.getBlockState(feet.up());
               if (above.getCollisionShape(client.world, feet.up(), context).isEmpty()) {
                  BlockState twoAbove = client.world.getBlockState(feet.up(2));
                  if (twoAbove.getCollisionShape(client.world, feet.up(2), context).isEmpty()) {
                     double aheadX = client.player.getX() + forwardX;
                     double aheadZ = client.player.getZ() + forwardZ;
                     BlockPos ahead = BlockPos.ofFloored(aheadX, client.player.getBlockY(), aheadZ);
                     BlockState stair = client.world.getBlockState(ahead);
                     if (stair.getBlock() instanceof StairsBlock) {
                        VoxelShape collision = stair.getCollisionShape(client.world, ahead, context);
                        if (!collision.isEmpty() && collision.getMax(Axis.Y) >= 0.5) {
                           double centerX = ahead.getX() + 0.5;
                           double centerZ = ahead.getZ() + 0.5;
                           double playerX = client.player.getX();
                           double playerZ = client.player.getZ();
                           double deltaX = centerX - playerX;
                           double deltaZ = centerZ - playerZ;
                           if (!(Math.sqrt(deltaX * deltaX + deltaZ * deltaZ) > 1.01)) {
                              if (client.player.isOnGround()) {
                                 event.jump = true;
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
