package dev.koth.visuals.packages.client.cute;

import dev.koth.visuals.mixin.ModelPartAccessorMixin;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import net.minecraft.client.model.ModelPart.Quad;
import net.minecraft.client.model.ModelPart.Vertex;
import net.minecraft.client.render.entity.model.EntityModel;

public final class HeadLayout {
   private static final Map<EntityModel<?>, List<CuteFacePainter.FaceRegion>> LAYOUTS = new WeakHashMap<>();
   public static final List<CuteFacePainter.FaceRegion> PLAYER = List.of(
      new CuteFacePainter.FaceRegion(0.125, 0.125, 0.25, 0.25, CuteFacePainter.RegionKind.PLAYER), new CuteFacePainter.FaceRegion(0.625, 0.125, 0.75, 0.25, CuteFacePainter.RegionKind.HAT)
   );

   private HeadLayout() {
   }

   public static List<CuteFacePainter.FaceRegion> of(EntityModel<?> entityModel) {
      return LAYOUTS.computeIfAbsent(entityModel, HeadLayout::read);
   }

   private static List<CuteFacePainter.FaceRegion> read(EntityModel<?> entityModel) {
      ArrayList<CuteFacePainter.FaceRegion> faceRegions = new ArrayList<>();
      findHeads(entityModel.getRootPart(), faceRegions);
      String simpleName = entityModel.getClass().getSimpleName();
      if (simpleName.equals("FrogModel")) {
         faceRegions.replaceAll(faceRegion -> new CuteFacePainter.FaceRegion(faceRegion.u0(), faceRegion.v0(), faceRegion.u1(), faceRegion.v1(), CuteFacePainter.RegionKind.CHEEKS));
         findNamed(entityModel.getRootPart(), "left_eye", CuteFacePainter.RegionKind.EYE, faceRegions);
         findNamed(entityModel.getRootPart(), "right_eye", CuteFacePainter.RegionKind.EYE, faceRegions);
      }

      if (!faceRegions.isEmpty() || !simpleName.contains("Ghast") && !simpleName.contains("Bee")) {
         if (simpleName.equals("SlimeModel")) {
            findNamed(entityModel.getRootPart(), "cube", CuteFacePainter.RegionKind.CHEEKS, faceRegions);
            findNamed(entityModel.getRootPart(), "left_eye", CuteFacePainter.RegionKind.EYE, faceRegions);
            findNamed(entityModel.getRootPart(), "right_eye", CuteFacePainter.RegionKind.EYE, faceRegions);
         }
      } else {
         findNamed(entityModel.getRootPart(), "body", CuteFacePainter.RegionKind.MOB, faceRegions);
      }

      return List.copyOf(faceRegions);
   }

   private static void findHeads(ModelPart rootPart, List<CuteFacePainter.FaceRegion> faceRegions) {
      for (var entry : ((ModelPartAccessorMixin)(Object)rootPart).kothv$children().entrySet()) {
         String text = entry.getKey();
         if (text.equals("head") || text.endsWith("_head")) {
            front(entry.getValue(), CuteFacePainter.RegionKind.MOB, faceRegions);
         }

         findHeads(entry.getValue(), faceRegions);
      }
   }

   private static void findNamed(ModelPart rootPart, String text, CuteFacePainter.RegionKind regionKind, List<CuteFacePainter.FaceRegion> faceRegions) {
      for (var entry : ((ModelPartAccessorMixin)(Object)rootPart).kothv$children().entrySet()) {
         if ((entry.getKey()).equals(text)) {
            front(entry.getValue(), regionKind, faceRegions);
         } else {
            findNamed(entry.getValue(), text, regionKind, faceRegions);
         }
      }
   }

   private static void front(ModelPart modelPart, CuteFacePainter.RegionKind regionKind, List<CuteFacePainter.FaceRegion> faceRegions) {
      Quad side = null;
      Cuboid kothv$cube = null;
      float deltaMaxX = 0.0F;

      for (Cuboid cuboid : ((ModelPartAccessorMixin)(Object)modelPart).kothv$cubes()) {
         float minDeltaMaxX = (cuboid.maxX - cuboid.minX) * (cuboid.maxY - cuboid.minY);
         if (!(minDeltaMaxX <= deltaMaxX)) {
            for (Quad quad : cuboid.sides) {
               if (quad.direction().z() < -0.9F) {
                  side = quad;
                  kothv$cube = cuboid;
                  deltaMaxX = minDeltaMaxX;
               }
            }
         }
      }

      if (side != null && !(deltaMaxX < 2.0F)) {
         double min = 1.0;
         double minMax = 1.0;
         double max = 0.0;
         double frontMax = 0.0;

         for (Vertex vertice : side.vertices()) {
            min = Math.min(min, (double)vertice.u());
            minMax = Math.min(minMax, (double)vertice.v());
            max = Math.max(max, (double)vertice.u());
            frontMax = Math.max(frontMax, (double)vertice.v());
         }

         if (min >= 0.0 && minMax >= 0.0 && max <= 1.0 && frontMax <= 1.0 && max > min && frontMax > minMax) {
            double eyesAboveSnout = 0.54;
            if (regionKind == CuteFacePainter.RegionKind.MOB && kothv$cube != null) {
               eyesAboveSnout = eyesAboveSnout(modelPart, kothv$cube, 0.0F, 0.0F, eyesAboveSnout);

               for (var entry : ((ModelPartAccessorMixin)(Object)modelPart).kothv$children().entrySet()) {
                  if ((entry.getKey()).equals("nose") || (entry.getKey()).equals("snout") || (entry.getKey()).equals("muzzle")) {
                     ModelPart frontModelPart = entry.getValue();
                     eyesAboveSnout = eyesAboveSnout(frontModelPart, kothv$cube, frontModelPart.originY, frontModelPart.originZ, eyesAboveSnout);
                  }
               }
            }

            faceRegions.add(new CuteFacePainter.FaceRegion(min, minMax, max, frontMax, regionKind, eyesAboveSnout));
         }
      }
   }

   private static double eyesAboveSnout(ModelPart modelPart, Cuboid cuboid, float originY, float originZ, double eyesAboveSnout) {
      for (Cuboid kothv$cube : ((ModelPartAccessorMixin)(Object)modelPart).kothv$cubes()) {
         if (kothv$cube != cuboid && kothv$cube.minZ + originZ < cuboid.minZ - 0.1F && kothv$cube.maxX - kothv$cube.minX >= (cuboid.maxX - cuboid.minX) * 0.4F) {
            double deltaMinY = (kothv$cube.minY + originY - cuboid.minY) / (cuboid.maxY - cuboid.minY);
            if (deltaMinY > 0.25) {
               eyesAboveSnout = Math.max(0.28, Math.min(eyesAboveSnout, deltaMinY - 0.16));
            }
         }
      }

      return eyesAboveSnout;
   }
}
