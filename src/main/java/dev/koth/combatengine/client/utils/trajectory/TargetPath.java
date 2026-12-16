package dev.koth.combatengine.client.utils.trajectory;

import java.util.List;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public record TargetPath(Vec3d launchPosition, Vec3d inheritedVelocity, Box[] targetBoxes, List<Box> obstructionBoxes) {
   public TargetPath withTargetBoxes(Box[] boxes) {
      return new TargetPath(this.launchPosition, this.inheritedVelocity, boxes, this.obstructionBoxes);
   }

   public TargetPath withoutObstructions() {
      return new TargetPath(this.launchPosition, this.inheritedVelocity, this.targetBoxes, List.of());
   }
}
