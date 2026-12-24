package dev.koth.visuals.module.impl.christmas.christmas;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.impl.cosmetics.halo.HeadBounds;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.EntityPose;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.christmas.ChristmasHat;
public final class HatRenderer {
   private static final HatRig RIG = new HatRig();
   private static final HatMeshBuilder.Mesh MESH = new HatMeshBuilder.Mesh();
   private static final float[] HEAD = new float[7];
   private static boolean built;
   @Nullable
   private static HatDesign devDesign;

   private HatRenderer() {
   }

   public static ChristmasHat module() {
      return ModuleManager.CHRISTMAS_HAT;
   }

   public static boolean wears(PlayerEntityRenderState state) {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      return module().wearing()
         && player != null
         && state.id == player.getId()
         && !state.invisible
         && !state.spectator
         && !state.isInPose(EntityPose.SLEEPING)
         && !false;
   }

   static HatMeshBuilder.Mesh update(PlayerEntityRenderState state, PlayerEntityModel contextModel) {
      ChristmasHat christmasHat = module();
      HatDesign design = devDesign != null ? devDesign : christmasHat.selected();
      boolean update = RIG.update(state, christmasHat.floppy.enabled(), design);
      if (!update && built) {
         return MESH;
      } else {
         built = true;
         HeadBounds.bounds(contextModel, state, HEAD);
         MESH.clear();
         HatMeshBuilder.build(MESH, design, HEAD, RIG, christmasHat.colour.get());
         return MESH;
      }
   }

   public static void raise(PlayerEntityRenderState state, float[] bounds) {
      if (wears(state)) {
         HatDesign hatDesign = devDesign != null ? devDesign : module().selected();
         float deltaBound = (bounds[3] - bounds[0]) / 2.0F;
         float raiseDeltaBound = (bounds[5] - bounds[2]) / 2.0F;
         float otherDeltaBound = Math.max(0.8F, Math.min(1.45F, Math.min(deltaBound, raiseDeltaBound) / 4.5F));

         float lift = switch (hatDesign) {
            case SANTA, FROST -> 7.5F;
            case ELF -> 9.5F;
            case REINDEER -> 8.0F;
            case BEANIE -> 6.0F;
         };
         bounds[1] -= lift * otherDeltaBound;
      }
   }

   public static void preview(boolean shouldKick) {
      if (shouldKick) {
         RIG.kick(0.0F, -2.5F, 5.5F);
      } else {
         RIG.kick(7.5F, 1.2F, 0.0F);
      }
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      String verb = split[0];
      switch (verb) {
         case "design":
            devDesign = split[1].equals("off") ? null : HatDesign.byLabel(split[1]);
            break;
         case "shake":
            preview(false);
            break;
         case "hop":
            preview(true);
            break;
         default:
            KothBase.LOGGER
               .info(
                  "Christmas hat: {} quads {} lean {} {}",
                  new Object[]{devDesign != null ? devDesign.label : module().selected().label, MESH.vertices / 4, RIG.leanX, RIG.leanZ}
               );
      }
   }
}
