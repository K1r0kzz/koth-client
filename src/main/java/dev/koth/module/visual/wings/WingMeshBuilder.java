// Adapted from the KOTH Wings implementation for Fabric 1.21.11.
package dev.koth.module.visual.wings;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack.Entry;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
public final class WingMeshBuilder {
   public static final int PRIMARY_ROW = 0;
   public static final int SECONDARY_ROW = 1;
   public static final int TERTIAL_ROW = 2;
   public static final int COVERT_ROW = 3;
   public static final int MID_COVERT_ROW = 4;
   public static final int DOWN_ROW = 5;
   public static final int MEMBRANE_ROW = 6;
   private static final float[] SEGMENT_LENGTHS = new float[]{6.8F, 6.4F, 5.2F};
   private static final float[] FOLDED_ANGLES = new float[]{58.0F, -86.0F, -106.0F};
   private static final float[] EXTENDED_ANGLES = new float[]{50.0F, 24.0F, -6.0F};
   private static final float FOLD_OFFSET = 2.2F;
   private static final int SEGMENT_COUNT = 3;
   public static final List<WingMeshBuilder.WingFeatherPlacement> FEATHER_PLACEMENTS = createFeatherPlacements();
   public static final List<WingMeshBuilder.WingFeatherPlacement> MEMBRANE_PLACEMENTS = List.of(
      new WingMeshBuilder.WingFeatherPlacement(MEMBRANE_ROW, FeatherTextureAtlas.FeatherKind.FORE, 0.25F, 19.0F, 19.0F, 60.0F, 22.0F, 0.0F, 1.0F, 0.0F, 0.2F, 0.0F),
      new WingMeshBuilder.WingFeatherPlacement(MEMBRANE_ROW, FeatherTextureAtlas.FeatherKind.HIND, 0.3F, 13.5F, 13.5F, 18.0F, -28.0F, 0.15F, 0.6F, 0.0F, 0.7F, 0.0F)
   );
   private static final float[] jointX = new float[4];
   private static final float[] jointY = new float[4];
   private static final float[] segmentAngles = new float[3];
   private static final Matrix4f wingTransform = new Matrix4f();
   private static final Matrix3f normalTransform = new Matrix3f();
   private static final Vector3f vertexPosition = new Vector3f();
   private static final Vector3f vertexNormal = new Vector3f();
   private static final float[] featherJointX = new float[4];
   private static final float[] featherJointY = new float[4];
   private static final float[] featherJointAngles = new float[4];
   private static final int[] featherJointColors = new int[4];
   private static final int[] featherJointGlow = new int[4];

   private WingMeshBuilder() {
   }

   private static List<WingFeatherPlacement> createFeatherPlacements() {
      List<WingFeatherPlacement> placements = new ArrayList<>();
      int rootCovert = 0;

      while (rootCovert < 4) {
         float rootCovertFraction = rootCovert / 3.0F;
         placements.add(
            new WingMeshBuilder.WingFeatherPlacement(
               COVERT_ROW, FeatherTextureAtlas.FeatherKind.COVERT,
               0.05F + 0.28F * rootCovertFraction,
               6.6F - 1.2F * rootCovertFraction,
               3.4F,
               -98.0F - 4.0F * rootCovertFraction,
               -120.0F + 10.0F * rootCovertFraction,
               -0.62F,
               0.02F + 0.06F * rootCovertFraction,
               4.0F,
               samplePlacementNoise(rootCovert, 1),
               0.0F
            )
         );
         rootCovert++;
      }

      float[] primaryLengths = new float[]{9.9F, 10.7F, 11.5F, 12.3F, 13.0F, 13.5F, 13.8F, 13.7F, 13.1F, 11.7F};
      int primary = 0;

      while (primary < 10) {
         float primaryFraction = primary / 9.0F;
         float primaryNoise = samplePlacementNoise(primary, 2);
         float primaryAngle = -82.0F + 88.0F * (float)Math.pow(primaryFraction, 0.8F) + (primaryNoise - 0.5F) * 2.0F;
         placements.add(
            new WingMeshBuilder.WingFeatherPlacement(
               PRIMARY_ROW, FeatherTextureAtlas.FeatherKind.PRIMARY,
               2.0F + 0.98F * primaryFraction,
               primaryLengths[primary] * (0.97F + 0.06F * primaryNoise),
               3.4F,
               -100.0F - 8.0F * primaryFraction,
               primaryAngle,
               0.08F + 0.016F * (9 - primary),
               0.72F + 0.28F * primaryFraction,
               7.0F + 5.0F * primaryFraction,
               primaryNoise,
               0.0F
            )
         );
         primary++;
      }

      for (int secondary = 0; secondary < 11; secondary++) {
         float secondaryFraction = secondary / 10.0F;
         float secondaryNoise = samplePlacementNoise(secondary, 3);
         placements.add(
            new WingMeshBuilder.WingFeatherPlacement(
               SECONDARY_ROW, FeatherTextureAtlas.FeatherKind.SECONDARY,
               2.0F - 0.95F * secondaryFraction,
               (9.7F + 0.6F * secondaryFraction) * (0.97F + 0.06F * secondaryNoise),
               3.6F,
               -100.0F + 8.0F * secondaryFraction,
               -88.0F - 9.0F * secondaryFraction + (secondaryNoise - 0.5F) * 2.5F,
               0.02F * secondaryFraction,
               0.68F - 0.33F * secondaryFraction,
               4.0F,
               secondaryNoise,
               0.0F
            )
         );
      }

      float[] tertialLengths = new float[]{9.8F, 9.1F, 8.1F, 6.9F};
      int tertial = 0;

      while (tertial < 4) {
         float tertialIndex = tertial;
         float tertialFraction = tertialIndex / 3.0F;
         placements.add(
            new WingMeshBuilder.WingFeatherPlacement(
               TERTIAL_ROW, FeatherTextureAtlas.FeatherKind.TERTIAL,
               0.95F - 0.6F * tertialFraction,
               tertialLengths[tertial],
               3.8F,
               -92.0F + 2.0F * tertialFraction,
               -102.0F - 16.0F * tertialFraction,
               -0.06F,
               0.33F - 0.2F * tertialFraction,
               3.0F,
               samplePlacementNoise(tertial, 4),
               0.0F
            )
         );
         tertial++;
      }

      int outerCovert = 0;

      while (outerCovert < 11) {
         float outerCovertFraction = outerCovert / 10.0F;
         float outerCovertNoise = samplePlacementNoise(outerCovert, 5);
         float covertLengthNoise = outerCovertNoise;
         placements.add(
            new WingMeshBuilder.WingFeatherPlacement(
               COVERT_ROW, FeatherTextureAtlas.FeatherKind.COVERT,
               2.0F - 0.95F * outerCovertFraction,
               (4.7F + 0.3F * outerCovertFraction) * (0.94F + 0.12F * covertLengthNoise),
               3.5F,
               -98.0F + 7.0F * outerCovertFraction,
               -84.0F - 9.0F * outerCovertFraction + (covertLengthNoise - 0.5F) * 4.0F,
               -0.24F,
               0.68F - 0.33F * outerCovertFraction,
               3.0F,
               covertLengthNoise,
               0.25F
            )
         );
         outerCovert++;
      }

      int tipCovert = 0;

      while (tipCovert < 8) {
         float tipCovertFraction = tipCovert / 7.0F;
         float tipCovertNoise = samplePlacementNoise(tipCovert, 6);
         float tipCovertAngle = -80.0F + 76.0F * (float)Math.pow(tipCovertFraction, 0.8F) + (tipCovertNoise - 0.5F) * 4.0F;
         placements.add(
            new WingMeshBuilder.WingFeatherPlacement(
               COVERT_ROW, FeatherTextureAtlas.FeatherKind.COVERT,
               2.02F + 0.86F * tipCovertFraction,
               (4.6F - 0.9F * tipCovertFraction) * (0.94F + 0.12F * tipCovertNoise),
               3.1F,
               -100.0F - 6.0F * tipCovertFraction,
               tipCovertAngle,
               -0.22F,
               0.72F + 0.22F * tipCovertFraction,
               3.0F,
               tipCovertNoise,
               0.25F
            )
         );
         tipCovert++;
      }

      int midCovert = 0;

      while (midCovert < 14) {
         float midCovertFraction = midCovert / 13.0F;
         float midCovertNoise = samplePlacementNoise(midCovert, 7);
         float midCovertAnchor = 0.3F + 2.5F * midCovertFraction;
         placements.add(
            new WingMeshBuilder.WingFeatherPlacement(
               MID_COVERT_ROW, FeatherTextureAtlas.FeatherKind.COVERT,
               midCovertAnchor,
               (3.9F - 0.9F * midCovertFraction) * (0.92F + 0.16F * midCovertNoise),
               3.4F - 0.5F * midCovertFraction,
               -92.0F - 12.0F * midCovertFraction,
               extendedAngleAt(midCovertAnchor) + 10.0F + (midCovertNoise - 0.5F) * 6.0F,
               -0.4F,
               anchorToSpanFraction(midCovertAnchor),
               2.0F,
               midCovertNoise,
               0.75F
            )
         );
         midCovert++;
      }

      int down = 0;

      while (down < 20) {
         float downFraction = down / 19.0F;
         float downNoise = samplePlacementNoise(down, 8);
         float downAnchor = 0.02F + 2.9F * downFraction;
         placements.add(
            new WingMeshBuilder.WingFeatherPlacement(
               DOWN_ROW, FeatherTextureAtlas.FeatherKind.DOWN,
               downAnchor,
               (3.0F - 0.8F * downFraction) * (0.9F + 0.2F * downNoise),
               3.1F - 0.6F * downFraction,
               -100.0F - 8.0F * downFraction,
               extendedAngleAt(downAnchor) + 32.0F + (downNoise - 0.5F) * 8.0F,
               -0.56F,
               anchorToSpanFraction(downAnchor),
               0.0F,
               downNoise,
               1.25F
            )
         );
         down++;
      }

      return List.copyOf(placements);
   }

   private static float extendedAngleAt(float anchor) {

      if (anchor < 1.0F) {
         return -102.0F - 16.0F * (1.0F - anchor) * 0.6F;
      }


      return anchor < 2.0F ? -88.0F - 9.0F * (2.0F - anchor) : -82.0F + 88.0F * (float)Math.pow(Math.min(1.0F, (anchor - 2.0F) / 0.98F), 0.8F);
   }

   private static float anchorToSpanFraction(float anchor) {
      return Math.min(1.0F, anchor / 3.0F) * 0.9F;
   }

   private static float samplePlacementNoise(int index, int seed) {
      int hash = index * 668265261 + seed * 374761393;
      hash ^= hash >>> 15;
      hash *= 739982445;
      hash ^= hash >>> 12;
      return (hash & 65535) / 65535.0F;
   }

   public static void build(WingMeshBuilder.WingGeometryEmitter geometry, WingPose pose, boolean firstWing, Vector3f attachment, WingDesign design, int tint, float glow, float time) {
      float scale = pose.scale;
      float spread = clampSpread(pose.spread);
      float foldOffset = FOLD_OFFSET * (1.0F - smoothSpread(spread)) * scale;
      wingTransform.identity()
         .translate(firstWing ? attachment.x : -attachment.x, attachment.y - foldOffset, attachment.z)
         .scale(firstWing ? 1.0F : -1.0F, -1.0F, -1.0F)
         .rotateZ(pose.roll)
         .rotateY(pose.yaw)
         .rotateX(pose.pitch)
         .scale(scale);
      wingTransform.normal(normalTransform);

      for (int joint = 0; joint < SEGMENT_COUNT; joint++) {
         segmentAngles[joint] = (float)Math.toRadians(
            lerp(
               FOLDED_ANGLES[joint],
               EXTENDED_ANGLES[joint],
               joint == 0 ? smoothSpread(spread) : spread
            )
         );
      }

      jointX[0] = 0.0F;
      jointY[0] = 0.0F;

      for (int segment = 0; segment < SEGMENT_COUNT; segment++) {
         jointX[segment + 1] = jointX[segment] + SEGMENT_LENGTHS[segment] * (float)Math.cos(segmentAngles[segment]);
         jointY[segment + 1] = jointY[segment] + SEGMENT_LENGTHS[segment] * (float)Math.sin(segmentAngles[segment]);
      }


      for (WingMeshBuilder.WingFeatherPlacement placement : design.membranous ? MEMBRANE_PLACEMENTS : FEATHER_PLACEMENTS) {
         appendPlacement(geometry, pose, placement, firstWing, design, tint, glow, time, spread);
      }
   }

   private static void appendPlacement(WingMeshBuilder.WingGeometryEmitter geometry, WingPose pose, WingMeshBuilder.WingFeatherPlacement placement, boolean firstWing, WingDesign design, int tint, float glow, float time, float spread) {
      float segmentPosition = Math.max(0.0F, Math.min(2.999F, placement.anchor));
      int segment = (int)segmentPosition;

      float segmentFraction = segmentPosition - segment;
      float anchorX = jointX[segment] + (jointX[segment + 1] - jointX[segment]) * segmentFraction;
      float anchorY = jointY[segment] + (jointY[segment + 1] - jointY[segment]) * segmentFraction;
      float segmentAngle = segmentAngles[segment];
      float rootX = anchorX + -((float)Math.sin(segmentAngle)) * placement.lead;
      float rootY = anchorY + (float)Math.cos(segmentAngle) * placement.lead;
      float spreadBlend;
      if (placement.row == 0) {
         spreadBlend = (float)Math.pow(spread, 1.35F);
      } else {

         spreadBlend = placement.row != 1 && placement.row != 2 ? (float)Math.pow(spread, 0.8F) : spread;
      }


      float featherAngle = lerp(placement.folded, placement.spread, spreadBlend);

      if (placement.row == 0) {
         float twist = pose.featherTwist * 14.0F * placement.out;

         featherAngle += twist * spreadBlend;
      } else if (placement.row == 1) {
         featherAngle += pose.featherTwist * 3.0F * spreadBlend;
      }

      featherAngle += pose.impactFlutter * 4.5F * (float)Math.sin(time * 37.0F + placement.seed * 50.0F) * (0.4F + placement.out);
      float animatedAngle = featherAngle + pose.airflowFlutter * 2.2F * (float)Math.sin(time * 23.0F + placement.seed * 31.0F) * placement.out;
      float length = placement.length;
      float width = placement.width;
      if (placement.row == 6) {
         appendMembrane(geometry, pose, placement, firstWing, design, tint, glow, time, spread, rootX, rootY, animatedAngle);
      } else {
         float bendRadians = (float)Math.toRadians(placement.bend * (0.4F + 0.6F * spreadBlend) + pose.featherFlex * 6.0F * placement.out);
         float rootAngle = (float)Math.toRadians(animatedAngle);
         featherJointX[0] = rootX;
         featherJointY[0] = rootY;
         featherJointAngles[0] = rootAngle;

         for (int joint = 1; joint <= 3; joint++) {
            float midpoint = (joint - 0.5F) / 3.0F;
            float stepAngle = rootAngle - bendRadians * midpoint;
            featherJointX[joint] = featherJointX[joint - 1] + length / 3.0F * (float)Math.cos(stepAngle);
            featherJointY[joint] = featherJointY[joint - 1] + length / 3.0F * (float)Math.sin(stepAngle);
            featherJointAngles[joint] = rootAngle - bendRadians * joint / 3.0F;
         }

         int[] segmentColors = featherJointColors;
         int[] segmentGlow = featherJointGlow;

         for (int colorJoint = 0; colorJoint <= 3; colorJoint++) {
            float alongFeather = colorJoint / 3.0F;
            segmentColors[colorJoint] = design.feather(placement.row, placement.out, alongFeather, placement.seed, time, tint);
            segmentGlow[colorJoint] = design.light(placement.row, placement.out, alongFeather, placement.seed, time, tint, glow);
         }

         FeatherTextureAtlas.FeatherKind textureKind = placement.cell;
         float halfWidth = width / 2.0F;

         for (int featherSegment = 0; featherSegment < 3; featherSegment++) {
            int quadStart = geometry.vertexCount;
            appendFeatherVertex(geometry, pose, placement, featherSegment, halfWidth, true, textureKind.interpolateU(0.0F), textureKind.interpolateV(featherSegment / 3.0F), segmentColors[featherSegment], segmentGlow[featherSegment]);

            appendFeatherVertex(geometry, pose, placement, featherSegment, halfWidth, false, textureKind.interpolateU(1.0F), textureKind.interpolateV(featherSegment / 3.0F), segmentColors[featherSegment], segmentGlow[featherSegment]);
            appendFeatherVertex(geometry, pose, placement, featherSegment + 1, halfWidth, false, textureKind.interpolateU(1.0F), textureKind.interpolateV((featherSegment + 1) / 3.0F), segmentColors[featherSegment + 1], segmentGlow[featherSegment + 1]);
            appendFeatherVertex(geometry, pose, placement, featherSegment + 1, halfWidth, true, textureKind.interpolateU(0.0F), textureKind.interpolateV((featherSegment + 1) / 3.0F), segmentColors[featherSegment + 1], segmentGlow[featherSegment + 1]);
            if (!firstWing) {
               geometry.reverseQuadWinding(quadStart);
            }
         }
      }
   }

   private static void appendFeatherVertex(WingMeshBuilder.WingGeometryEmitter geometry, WingPose pose, WingMeshBuilder.WingFeatherPlacement placement, int joint, float halfWidth, boolean positiveEdge, float u, float v, int color, int glowColor) {
      float angle = featherJointAngles[joint];
      float lateralOffset = positiveEdge ? halfWidth : -halfWidth;
      float x = featherJointX[joint] - (float)Math.sin(angle) * lateralOffset;
      float y = featherJointY[joint] + (float)Math.cos(angle) * lateralOffset;
      float lengthFraction = joint / 3.0F;
      float radiusSquared = (x * x + y * y) / (26.0F * 26.0F);
      float z = placement.depth - 0.04F * placement.length * (float)Math.sin(Math.PI * lengthFraction) + pose.camber * radiusSquared;
      float normalSlope = 2.0F * pose.camber / (26.0F * 26.0F);
      vertexNormal.set(-normalSlope * x, -normalSlope * y, 1.0F).normalize();
      vertexPosition.set(x, y, z);
      wingTransform.transformPosition(vertexPosition);
      normalTransform.transform(vertexNormal).normalize();
      geometry.appendVertex(vertexPosition, vertexNormal, u, v, color, glowColor);
   }

   private static void appendMembrane(WingMeshBuilder.WingGeometryEmitter geometry, WingPose pose, WingMeshBuilder.WingFeatherPlacement placement, boolean firstWing, WingDesign design, int tint, float glow, float time, float spread, float rootX, float rootY, float angleDegrees) {
      float angle = (float)Math.toRadians(angleDegrees - 45.0F);
      float span = placement.length * (0.55F + 0.45F * (float)Math.sqrt(clampSpread(spread)));
      float uAxisX = (float)Math.cos(angle) * span;
      float uAxisY = (float)Math.sin(angle) * span;

      float vAxisX = -((float)Math.sin(angle)) * span;
      float vAxisY = (float)Math.cos(angle) * span;
      int subdivisions = 4;

      for (int row = 0; row < subdivisions; row++) {
         for (int column = 0; column < subdivisions; column++) {
            int quadStart = geometry.vertexCount;
            appendMembraneVertex(geometry, pose, placement, design, tint, glow, time, rootX, rootY, uAxisX, uAxisY, vAxisX, vAxisY, (float)column / subdivisions, (float)row / subdivisions);
            appendMembraneVertex(geometry, pose, placement, design, tint, glow, time, rootX, rootY, uAxisX, uAxisY, vAxisX, vAxisY, (float)(column + 1) / subdivisions, (float)row / subdivisions);
            appendMembraneVertex(geometry, pose, placement, design, tint, glow, time, rootX, rootY, uAxisX, uAxisY, vAxisX, vAxisY, (float)(column + 1) / subdivisions, (float)(row + 1) / subdivisions);
            appendMembraneVertex(geometry, pose, placement, design, tint, glow, time, rootX, rootY, uAxisX, uAxisY, vAxisX, vAxisY, (float)column / subdivisions, (float)(row + 1) / subdivisions);
            if (!firstWing) {
               geometry.reverseQuadWinding(quadStart);
            }
         }

      }
   }

   private static void appendMembraneVertex(WingMeshBuilder.WingGeometryEmitter geometry, WingPose pose, WingMeshBuilder.WingFeatherPlacement placement, WingDesign design, int tint, float glow, float time, float rootX, float rootY, float uAxisX, float uAxisY, float vAxisX, float vAxisY, float u, float v) {
      float x = rootX + uAxisX * u + vAxisX * v;
      float y = rootY + uAxisY * u + vAxisY * v;
      float distanceFraction = (float)Math.hypot(u, v) / 1.4142F;
      float radiusSquared = (x * x + y * y) / (26.0F * 26.0F);
      float z = placement.depth
         + pose.camber * radiusSquared * 1.3F
         - 0.6F * (float)Math.sin(Math.PI * Math.min(1.0F, u)) * (float)Math.sin(Math.PI * Math.min(1.0F, v));
      float normalSlope = 2.0F * pose.camber * 1.3F / (26.0F * 26.0F);
      vertexNormal.set(-normalSlope * x, -normalSlope * y, 1.0F).normalize();
      vertexPosition.set(x, y, z);
      wingTransform.transformPosition(vertexPosition);
      normalTransform.transform(vertexNormal).normalize();
      FeatherTextureAtlas.FeatherKind cell = placement.cell;
      int color = design.feather(placement.row, placement.out * distanceFraction, distanceFraction, placement.seed, time, tint);
      int glowColor = design.light(placement.row, placement.out * distanceFraction, distanceFraction, placement.seed, time, tint, glow);
      geometry.appendVertex(
         vertexPosition, vertexNormal, cell.interpolateU(u), cell.interpolateV(v), color, glowColor
      );
   }

   private static float clampSpread(float value) {
      return value < 0.0F ? 0.0F : Math.min(value, 1.0F);
   }

   private static float smoothSpread(float value) {
      float spread = clampSpread(value);
      return spread * spread * (3.0F - 2.0F * spread);
   }

   private static float lerp(float start, float end, float fraction) {
      return start + (end - start) * fraction;
   }

   public record WingFeatherPlacement(
      int row,
      FeatherTextureAtlas.FeatherKind cell,
      float anchor,
      float length,
      float width,
      float folded,
      float spread,
      float depth,
      float out,
      float bend,
      float seed,
      float lead
   ) {}

   public static final class WingGeometryEmitter {
      private static final int VERTEX_CAPACITY = 3120;
      public final float[] positions = new float[9360];
      public final float[] normals = new float[9360];
      public final float[] textureCoordinates = new float[6240];
      public final int[] colors = new int[3120];
      public final int[] glowColors = new int[3120];
      public int vertexCount;
      public boolean hasGlow;
      private float lightX;
      private float lightY = -0.9F;
      private float lightZ;

      public void clear() {
         this.vertexCount = 0;
         this.hasGlow = false;
      }

      private void appendVertex(Vector3f position, Vector3f normal, float u, float v, int color, int glowColor) {
         int index = this.vertexCount++;
         this.positions[index * 3] = position.x;
         this.positions[index * 3 + 1] = position.y;
         this.positions[index * 3 + 2] = position.z;
         this.normals[index * 3] = normal.x;
         this.normals[index * 3 + 1] = normal.y;
         this.normals[index * 3 + 2] = normal.z;
         this.textureCoordinates[index * 2] = u;
         this.textureCoordinates[index * 2 + 1] = v;
         this.colors[index] = color;
         this.glowColors[index] = glowColor;
         if (glowColor >>> 24 > 3) {
            this.hasGlow = true;
         }
      }

      private void reverseQuadWinding(int firstVertex) {
         int second = firstVertex + 1;
         int fourth = firstVertex + 3;
         for (int axis = 0; axis < 3; axis++) {
            int a = second * 3 + axis;
            int b = fourth * 3 + axis;
            float position = this.positions[a];
            this.positions[a] = this.positions[b];
            this.positions[b] = position;
            float normal = this.normals[a];
            this.normals[a] = this.normals[b];
            this.normals[b] = normal;
         }

         for (int axis = 0; axis < 2; axis++) {
            int a = second * 2 + axis;
            int b = fourth * 2 + axis;
            float coordinate = this.textureCoordinates[a];
            this.textureCoordinates[a] = this.textureCoordinates[b];
            this.textureCoordinates[b] = coordinate;
         }

         int color = this.colors[second];
         this.colors[second] = this.colors[fourth];
         this.colors[fourth] = color;
         int glow = this.glowColors[second];
         this.glowColors[second] = this.glowColors[fourth];
         this.glowColors[fourth] = glow;
      }

      public void emit(Entry entry, VertexConsumer vertices, int light, int overlay) {
         for (int quadStart = 0; quadStart < this.vertexCount; quadStart += 4) {
            for (int frontVertex = 0; frontVertex < 4; frontVertex++) {
               this.emitLitVertex(entry, vertices, quadStart + frontVertex, 1.0F, light, overlay);
            }

            for (int backVertex = 0; backVertex < 4; backVertex++) {
               this.emitLitVertex(entry, vertices, quadStart + (4 - backVertex) % 4, -1.0F, light, overlay);
            }
         }
      }

      private void emitLitVertex(Entry entry, VertexConsumer vertices, int vertex, float normalSign, int light, int overlay) {
         float normalX = this.normals[vertex * 3] * normalSign * 0.55F + this.lightX;
         float normalY = this.normals[vertex * 3 + 1] * normalSign * 0.55F + this.lightY;
         float normalZ = this.normals[vertex * 3 + 2] * normalSign * 0.55F + this.lightZ;
         float normalLength = (float)Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);
         vertices.vertex(
               entry, this.positions[vertex * 3] / 16.0F, this.positions[vertex * 3 + 1] / 16.0F, this.positions[vertex * 3 + 2] / 16.0F
            )
            .color(this.colors[vertex])
            .texture(this.textureCoordinates[vertex * 2], this.textureCoordinates[vertex * 2 + 1])
            .overlay(overlay)
            .light(light)
            .normal(entry, normalX / normalLength, normalY / normalLength, normalZ / normalLength);
      }

      public void lightFrom(float x, float y, float z) {
         this.lightX = x;
         this.lightY = y;
         this.lightZ = z;
      }

      public void emitLight(Entry entry, VertexConsumer vertices, int light) {
         for (int quadStart = 0; quadStart < this.vertexCount; quadStart += 4) {
            int combinedGlowAlpha = (
                  this.glowColors[quadStart] | this.glowColors[quadStart + 1] | this.glowColors[quadStart + 2] | this.glowColors[quadStart + 3]
               )
               >>> 24;
            if (combinedGlowAlpha > 2) {
               for (int faceVertex = 0; faceVertex < 8; faceVertex++) {
                  int vertex = quadStart + (faceVertex < 4 ? faceVertex : (8 - faceVertex) % 4);
                  vertices.vertex(
                        entry, this.positions[vertex * 3] / 16.0F, this.positions[vertex * 3 + 1] / 16.0F, this.positions[vertex * 3 + 2] / 16.0F
                     )
                     .color(this.glowColors[vertex])
                     .texture(this.textureCoordinates[vertex * 2], this.textureCoordinates[vertex * 2 + 1])
                     .overlay(0)
                     .light(light)
                     .normal(entry, this.normals[vertex * 3], this.normals[vertex * 3 + 1], this.normals[vertex * 3 + 2]);
               }
            }
         }
      }

   }
}
