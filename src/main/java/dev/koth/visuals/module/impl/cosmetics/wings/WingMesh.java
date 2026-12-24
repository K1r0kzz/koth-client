package dev.koth.visuals.module.impl.cosmetics.wings;

import java.util.Arrays;
import org.joml.Matrix3f;
import org.joml.Vector3f;

final class WingMesh {
   static final int SURFACE = 1;
   static final int GLOW = 2;
   private static final float DEG = (float) (Math.PI / 180.0);
   private static final int GRID = 640;
   float[] pos = new float[49152];
   float[] uv = new float[32768];
   float[] nrm = new float[49152];
   int[] colour = new int[16384];
   int[] light = new int[16384];
   byte[] passes = new byte[4096];
   int vertices;
   final float[] tips = new float[6];
   final float[] shoulders = new float[6];
   private final float[] gp = new float[1920];
   private final float[] gn = new float[1920];
   private final float[] gr = new float[1920];
   private final float[] gu = new float[1280];
   private final int[] gc = new int[640];
   private final int[] gg = new int[640];
   private final Matrix3f shoulder = new Matrix3f();
   private final Matrix3f upper = new Matrix3f();
   private final Matrix3f fore = new Matrix3f();
   private final Matrix3f hand = new Matrix3f();
   private final Vector3f root = new Vector3f();
   private final Vector3f elbow = new Vector3f();
   private final Vector3f wrist = new Vector3f();
   private final Vector3f end = new Vector3f();
   private final Vector3f t0 = new Vector3f();
   private final Vector3f t1 = new Vector3f();
   private final Vector3f t2 = new Vector3f();
   private final Vector3f t3 = new Vector3f();
   private final Vector3f t4 = new Vector3f();
   private final Vector3f d = new Vector3f();
   private final Vector3f n = new Vector3f();
   private final Vector3f w = new Vector3f();
   private final Vector3f at = new Vector3f();
   private final Vector3f dOpen = new Vector3f();
   private final Vector3f dFold = new Vector3f();
   private final Vector3f nOpen = new Vector3f();
   private final Vector3f nFold = new Vector3f();
   private float foldAmount;
   private float foldWrist;
   private static final WingMesh.WingGeometry SERAPH = new WingMesh.WingGeometry(
      new float[]{12.4F, 13.5F, 13.8F, 13.4F, 12.8F, 12.1F, 11.4F, 10.8F, 10.3F, 9.9F},
      3.3F,
      new float[]{9.8F, 9.9F, 10.0F, 10.0F, 10.0F, 9.9F, 9.8F, 9.7F, 9.5F, 9.3F, 9.0F},
      3.4F,
      new float[]{8.8F, 8.3F, 7.7F, 6.9F},
      3.4F,
      WingAtlas.SERAPH_PRIMARY,
      WingAtlas.SERAPH_P,
      WingAtlas.SERAPH_SECONDARY,
      WingAtlas.SERAPH_S,
      WingAtlas.SERAPH_TERTIAL,
      WingAtlas.SERAPH_T,
      WingAtlas.SERAPH_COVERT,
      WingAtlas.SERAPH_C,
      WingAtlas.SERAPH_DOWN,
      WingAtlas.SERAPH_D,
      0.28F,
      1.0F,
      0.035F,
      0.95F
   );
   private static final WingMesh.WingGeometry RAVEN = new WingMesh.WingGeometry(
      new float[]{12.6F, 14.0F, 14.5F, 14.2F, 13.5F, 12.6F, 11.7F, 10.9F, 10.3F, 9.9F},
      3.0F,
      new float[]{9.9F, 10.0F, 10.0F, 10.0F, 9.9F, 9.8F, 9.7F, 9.5F, 9.3F, 9.1F, 8.8F},
      3.2F,
      new float[]{8.6F, 8.0F, 7.4F, 6.6F},
      3.2F,
      WingAtlas.RAVEN_PRIMARY,
      WingAtlas.RAVEN_P,
      WingAtlas.RAVEN_SECONDARY,
      WingAtlas.RAVEN_S,
      WingAtlas.RAVEN_TERTIAL,
      WingAtlas.RAVEN_T,
      WingAtlas.RAVEN_COVERT,
      WingAtlas.RAVEN_C,
      WingAtlas.RAVEN_DOWN,
      WingAtlas.RAVEN_D,
      0.62F,
      1.35F,
      0.03F,
      0.6F
   );
   private static final WingMesh.WingGeometry PHOENIX = new WingMesh.WingGeometry(
      new float[]{15.8F, 17.0F, 16.8F, 16.0F, 15.0F, 14.0F, 13.0F, 12.2F, 11.5F, 11.0F},
      2.9F,
      new float[]{11.2F, 11.4F, 11.5F, 11.5F, 11.4F, 11.2F, 11.0F, 10.8F, 10.5F, 10.2F, 9.8F},
      3.1F,
      new float[]{10.2F, 9.6F, 8.8F, 7.8F},
      3.1F,
      WingAtlas.PHOENIX_PRIMARY,
      WingAtlas.PHOENIX_P,
      WingAtlas.PHOENIX_SECONDARY,
      WingAtlas.PHOENIX_S,
      WingAtlas.PHOENIX_TERTIAL,
      WingAtlas.PHOENIX_T,
      WingAtlas.PHOENIX_COVERT,
      WingAtlas.PHOENIX_C,
      WingAtlas.PHOENIX_DOWN,
      WingAtlas.PHOENIX_D,
      0.3F,
      1.15F,
      0.03F,
      1.7F
   );
   private static final float[] PRIMARY_AT = new float[10];
   private static final float[] SECONDARY_AT = new float[11];
   private static final float[] TERTIAL_AT = new float[]{0.94F, 0.8F, 0.64F, 0.48F};
   private static final float[] PRIMARY_OPEN = new float[]{6.0F, 12.0F, 19.0F, 27.0F, 35.0F, 43.0F, 51.0F, 59.0F, 67.0F, 75.0F};
   private static final float[] PRIMARY_FOLD = new float[]{0.0F, 0.5F, 1.0F, 1.5F, 2.0F, 2.5F, 3.0F, 3.5F, 4.0F, 4.5F};
   private static final float[] SECONDARY_OPEN = new float[11];
   private static final float[] SECONDARY_FOLD = new float[11];
   private static final float[] TERTIAL_OPEN = new float[]{100.0F, 104.0F, 109.0F, 115.0F};
   private static final float[] TERTIAL_FOLD = new float[]{3.0F, 4.0F, 5.0F, 6.0F};
   private final float[] flightAt = new float[75];
   private final float[] flightDir = new float[75];
   private final float[] flightNormal = new float[75];
   private final float[] flightC = new float[25];
   private final float[] flightLength = new float[25];
   private static final float WRIST_T = 0.72F;
   private final Vector3f lead = new Vector3f();
   private final Vector3f arm = new Vector3f();
   private final Vector3f layer = new Vector3f();
   private final Vector3f tangent = new Vector3f();
   private final Vector3f trail = new Vector3f();
   private final Vector3f[] fingerTips = new Vector3f[]{new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
   private final Vector3f body = new Vector3f();
   private final Matrix3f restFrame = new Matrix3f();
   private static final float[] FINGER_ANGLE;
   private static final float[] FINGER_LENGTH;
   private static final float D_UPPER;
   private static final float D_FORE;
   private static final float D_UPPER_ANGLE;
   private static final float D_ELBOW_FLEX;
   private static final WingAtlas.AtlasData CLAW_SHAPE;

   void clear() {
      this.vertices = 0;
   }

   int quads() {
      return this.vertices / 4;
   }

   private void skeleton(
      WingPose pose, Vector3f origin, float scale, float upperLength, float foreLength, float handLength, float upperOpen, float upperFold, float foreOpen, float foreFold, float handOpen, float handFold
   ) {
      float fold = clamp01(pose.fold);
      this.foldAmount = fold;
      this.foldWrist = clamp01((fold - 0.06F) / 0.94F);
      float upperAngle = lerp(upperOpen, upperFold, ease(fold)) + pose.sweep;
      float foreAngle = lerp(foreOpen, foreFold, fold) - pose.lagRaise * 0.35F;
      float handAngle = lerp(handOpen, handFold, this.foldWrist) + pose.lagRaise * 0.45F;
      float unfold = 1.0F - fold;
      this.shoulder.identity().rotateY(-pose.stroke).rotateZ(-pose.raise).rotateX(pose.twist);
      this.upper.set(this.shoulder).rotateZ(upperAngle);
      this.fore.set(this.upper).rotateZ(-foreAngle).rotateY(-(pose.elbowBend * unfold + pose.lagStroke * 0.4F));
      this.hand.set(this.fore).rotateZ(handAngle).rotateY(-(pose.wristBend * unfold + pose.lagStroke * 0.6F));
      this.root.set(origin);
      this.upper.getColumn(0, this.t0);
      this.elbow.set(this.t0).mul(upperLength * scale).add(this.root);
      this.fore.getColumn(0, this.t0);
      this.wrist.set(this.t0).mul(foreLength * scale).add(this.elbow);
      this.hand.getColumn(0, this.t0);
      this.end.set(this.t0).mul(handLength * scale).add(this.wrist);
   }

   private void chain(float along, Vector3f vector3f) {
      if (along <= 1.0F) {
         vector3f.set(this.root).lerp(this.elbow, clamp01(along));
      } else if (along <= 2.0F) {
         vector3f.set(this.elbow).lerp(this.wrist, along - 1.0F);
      } else {
         vector3f.set(this.wrist).lerp(this.end, Math.min(1.0F, along - 2.0F));
      }
   }

   private Matrix3f frameAt(float section) {
      return section < 1.0F ? this.upper : (section < 2.0F ? this.fore : this.hand);
   }

   private static void direction(Matrix3f matrix3f, float spread, float lift, Vector3f dir, Vector3f tmp) {
      float cosSpread = (float)Math.cos(spread);
      float sinSpread = (float)Math.sin(spread);
      float cosLift = (float)Math.cos(lift);
      float sinLift = (float)Math.sin(lift);
      matrix3f.getColumn(0, dir).mul(cosSpread * cosLift);
      matrix3f.getColumn(1, tmp).mul(sinSpread * cosLift);
      dir.add(tmp);
      matrix3f.getColumn(2, tmp).mul(sinLift);
      dir.add(tmp).normalize();
   }

   void build(WingDesign design, WingPose leftPose, WingPose rightPose, Vector3f origin, float scale, WingPalette palette, float glow, float time) {
      this.clear();

      for (int i = 0; i < 2; i++) {
         int startVertex = this.vertices;
         WingPose pose = i == 0 ? leftPose : rightPose;
         Vector3f wingOrigin = this.at.set(origin);
         if (i == 1) {
            wingOrigin.z += 0.15F;
         }

         switch (design.kind) {
            case FEATHERS:
               this.feathered(design, pose, wingOrigin, scale, palette, glow, i);
               break;
            case MEMBRANE:
               this.dragon(pose, wingOrigin, scale, palette, glow, i);
               break;
            case BUTTERFLY:
               this.butterfly(pose, wingOrigin, scale, palette, glow, i);
         }

         if (i == 1) {
            this.mirror(startVertex);
         }

         int base = i * 3;
         this.shoulders[base] = i == 0 ? origin.x : -origin.x;
         this.shoulders[base + 1] = origin.y;
         this.shoulders[base + 2] = origin.z;
      }
   }

   private void mirror(int start) {
      for (int vertex = start; vertex < this.vertices; vertex++) {
         this.pos[vertex * 3] = -this.pos[vertex * 3];
         this.nrm[vertex * 3] = -this.nrm[vertex * 3];
      }

      for (int quad = start / 4; quad < this.vertices / 4; quad++) {
         this.swap(quad * 4 + 1, quad * 4 + 3);
      }

      this.tips[3] = -this.tips[3];
   }

   private void swap(int a, int quad) {
      for (int i = 0; i < 3; i++) {
         float componentTmp = this.pos[a * 3 + i];
         this.pos[a * 3 + i] = this.pos[quad * 3 + i];
         this.pos[quad * 3 + i] = componentTmp;
         componentTmp = this.nrm[a * 3 + i];
         this.nrm[a * 3 + i] = this.nrm[quad * 3 + i];
         this.nrm[quad * 3 + i] = componentTmp;
      }

      for (int j = 0; j < 2; j++) {
         float uvTmp = this.uv[a * 2 + j];
         this.uv[a * 2 + j] = this.uv[quad * 2 + j];
         this.uv[quad * 2 + j] = uvTmp;
      }

      int intTmp = this.colour[a];
      this.colour[a] = this.colour[quad];
      this.colour[quad] = intTmp;
      intTmp = this.light[a];
      this.light[a] = this.light[quad];
      this.light[quad] = intTmp;
   }

   private void feathered(WingDesign design, WingPose pose, Vector3f wingOrigin, float scale, WingPalette palette, float glow, int side) {
      WingMesh.WingGeometry family = design == WingDesign.RAVEN ? RAVEN : (design == WingDesign.PHOENIX ? PHOENIX : SERAPH);
      float fold = clamp01(pose.fold);
      this.skeleton(
         pose,
         wingOrigin,
         scale,
         lerp(6.0F, 8.2F, fold),
         lerp(10.0F, 8.2F, fold),
         6.5F,
         -0.10471976F,
         1.3613569F,
         (float) (Math.PI / 10),
         2.75762F,
         0.4886922F,
         2.9321532F
      );
      float foldValue = this.foldAmount;
      float wristFold = this.foldWrist;
      float unfold = 1.0F - foldValue;
      float clock = pose.clock;
      boolean ember = design == WingDesign.PHOENIX;
      float camberFactor = 1.0F - 0.7F * foldValue;
      float wristShift = -0.7F * wristFold * scale;
      float glowAmount = family.glow * glow;
      int seed = side * 101;

      for (int i = 0; i < 25; i++) {
         float along;
         float length;
         float openAngle;
         float foldAngle;
         Matrix3f matrix3f;
         if (i < 10) {
            along = PRIMARY_AT[i];
            length = family.primaries[i];
            openAngle = PRIMARY_OPEN[i] * (1.0F + 0.22F * (family.fan - 1.0F)) - pose.fan * (9 - i) * 1.0F;
            foldAngle = PRIMARY_FOLD[i];
            matrix3f = this.hand;
         } else if (i < 21) {
            int secondaryIndex = i - 10;
            along = SECONDARY_AT[secondaryIndex];
            length = family.secondaries[secondaryIndex];
            openAngle = SECONDARY_OPEN[secondaryIndex];
            foldAngle = SECONDARY_FOLD[secondaryIndex];
            matrix3f = this.fore;
         } else {
            int tertialIndex = i - 21;
            along = TERTIAL_AT[tertialIndex];
            length = family.tertials[tertialIndex];
            openAngle = TERTIAL_OPEN[tertialIndex];
            foldAngle = TERTIAL_FOLD[tertialIndex];
            matrix3f = this.upper;
         }

         float ruffleAngle = pose.ruffle * 0.13F * (float)Math.sin(clock * 29.0F + i * 2.3F + seed)
            + pose.flutter * 0.035F * (10 - Math.min(10, i)) / 10.0F * (float)Math.sin(clock * 37.0F + i * 1.7F + seed);
         float twistAngle = pose.ruffle * 0.09F * (float)Math.sin(clock * 23.0F + i * 3.1F + seed)
            + pose.flutter * 0.05F * (float)Math.sin(clock * 41.0F + i);
         direction(matrix3f, openAngle * (float) (Math.PI / 180.0) + ruffleAngle, twistAngle, this.dOpen, this.t1);
         direction(this.hand, foldAngle * (float) (Math.PI / 180.0) + ruffleAngle * 0.4F, twistAngle * 0.3F, this.dFold, this.t1);
         float foldMix = i < 10 ? wristFold : smooth(0.05F, 0.8F, foldValue);
         slerp(this.dOpen, this.dFold, foldMix, this.d);
         matrix3f.getColumn(2, this.nOpen);
         this.hand.getColumn(2, this.nFold);
         this.n.set(this.nOpen).lerp(this.nFold, foldMix);
         orthonormal(this.n, this.d);
         this.chain(along, this.t2);
         float offset = (0.045F * i + (i < 10 ? wristShift : 0.0F)) * scale;
         this.t2.fma(offset, this.n);
         put3(this.flightAt, i, this.t2);
         put3(this.flightDir, i, this.d);
         put3(this.flightNormal, i, this.n);
         this.flightC[i] = along;
         this.flightLength[i] = length * scale;
      }

      this.t2.set(get(this.flightAt, 0, this.t3)).fma(this.flightLength[0], get(this.flightDir, 0, this.t4));
      this.tips[side * 3] = this.t2.x;
      this.tips[side * 3 + 1] = this.t2.y;
      this.tips[side * 3 + 2] = this.t2.z;

      for (int j = 0; j < 25; j++) {
         WingAtlas.AtlasSprite shape = j < 10 ? family.primary : (j < 21 ? family.secondary : family.tertial);
         WingAtlas.AtlasData profile = j < 10 ? family.primaryShape : (j < 21 ? family.secondaryShape : family.tertialShape);
         float width = (j < 10 ? family.primaryWidth : (j < 21 ? family.secondaryWidth : family.tertialWidth)) * scale;
         float curl = pose.curl + pose.lagStroke * 0.7F + (j < 10 ? pose.flutter * 0.04F * (float)Math.sin(clock * 43.0F + j * 1.3F + seed) : 0.0F);
         if (j < 6) {
            curl += (6 - j) * 0.012F * unfold * (family.fan - 0.6F);
         }

         float flickerGlow = glowAmount * flicker(ember, clock, j + seed);
         this.feather(
            get(this.flightAt, j, this.t2),
            get(this.flightDir, j, this.d),
            get(this.flightNormal, j, this.n),
            this.flightLength[j],
            width,
            shape,
            profile,
            family.camber * camberFactor,
            curl,
            0.1F,
            palette.root,
            palette.middle,
            palette.tip,
            palette.sheen,
            family.sheen,
            0.6F,
            palette.glow,
            flickerGlow,
            3
         );
      }

      float ruffleShift = pose.ruffle * 0.35F * scale;

      for (int k = 0; k < 25; k++) {
         get(this.flightAt, k, this.t2);
         get(this.flightDir, k, this.d);
         get(this.flightNormal, k, this.n);
         this.frameAt(this.flightC[k]).getColumn(1, this.t3);
         this.t2.fma(-0.35F * scale, this.t3).fma(0.32F * scale + ruffleShift * (0.5F + 0.5F * (float)Math.sin(clock * 21.0F + k)), this.n);
         float covertLength = this.flightLength[k] * (k < 10 ? 0.36F : 0.44F);
         float covertWidth = (k < 10 ? family.primaryWidth : family.secondaryWidth) * 0.98F * scale;
         this.feather(
            this.t2,
            this.d,
            this.n,
            covertLength,
            covertWidth,
            family.covert,
            family.covertShape,
            0.02F * camberFactor,
            pose.curl * 0.5F,
            0.08F,
            palette.covert,
            palette.covert,
            palette.covertTip,
            palette.sheen,
            family.sheen * 0.6F,
            0.78F,
            palette.glow,
            glowAmount * 0.6F * flicker(ember, clock, k + 40 + seed),
            2
         );
      }

      for (int index = 0; index < 15; index++) {
         float aroundAt = 2.85F - index * 0.16071428F;
         this.flightAround(aroundAt, this.t2, this.d, this.n);
         this.frameAt(aroundAt).getColumn(1, this.t3);
         this.t2.fma(-1.0F * scale, this.t3).fma(0.58F * scale + ruffleShift, this.n);
         this.feather(
            this.t2,
            this.d,
            this.n,
            3.6F * scale,
            2.6F * scale,
            family.covert,
            family.covertShape,
            0.02F,
            pose.curl * 0.3F,
            0.07F,
            palette.covert,
            palette.covert,
            palette.covertTip,
            palette.sheen,
            family.sheen * 0.5F,
            0.82F,
            palette.glow,
            glowAmount * 0.45F * flicker(ember, clock, index + 70 + seed),
            1
         );
      }

      this.lesserCoverts(pose, scale, palette, family.covert, family.covertShape, family.sheen, glowAmount * 0.4F);
      this.limb(scale, palette, glowAmount * 0.5F);

      for (int alulaIndex = 0; alulaIndex < 3; alulaIndex++) {
         this.chain(2.04F + alulaIndex * 0.05F, this.t2);
         direction(this.hand, (-6 + alulaIndex * 5) * (float) (Math.PI / 180.0), 0.05F, this.d, this.t1);
         this.hand.getColumn(2, this.n);
         orthonormal(this.n, this.d);
         this.t2.fma((0.95F + alulaIndex * 0.04F) * scale + wristShift * 0.5F, this.n);
         this.feather(
            this.t2,
            this.d,
            this.n,
            (4.6F - alulaIndex * 0.7F) * scale,
            1.7F * scale,
            WingAtlas.ALULA,
            WingAtlas.ALULA_F,
            0.03F,
            0.02F,
            0.06F,
            palette.covert,
            palette.covertTip,
            palette.covertTip,
            palette.sheen,
            family.sheen * 0.5F,
            0.9F,
            palette.glow,
            glowAmount * 0.5F,
            1
         );
      }

      for (int downIndex = 0; downIndex < 5; downIndex++) {
         this.t2.set(this.root);
         this.upper.getColumn(0, this.t3);
         this.t2.fma((0.4F + downIndex * 0.55F) * scale, this.t3);
         get(this.flightDir, 24, this.dOpen);
         this.dFold.set(0.03F + downIndex * 0.02F, 1.0F, 0.1F).normalize();
         slerp(this.dFold, this.dOpen, 0.55F * unfold + 0.15F, this.d);
         this.upper.getColumn(2, this.n);
         orthonormal(this.n, this.d);
         this.t2.fma((1.15F + 0.06F * downIndex) * scale + ruffleShift, this.n);
         this.feather(
            this.t2,
            this.d,
            this.n,
            (6.2F - downIndex * 0.55F) * scale,
            3.0F * scale,
            family.down,
            family.downShape,
            0.03F,
            0.02F,
            0.08F,
            palette.covert,
            palette.covert,
            palette.covertTip,
            palette.sheen,
            family.sheen * 0.5F,
            0.85F,
            palette.glow,
            glowAmount * 0.35F,
            2
         );
      }

      if (ember && glow > 0.0F) {
         this.embers(pose, scale, palette, glow, seed);
      }
   }

   private void flightAround(float along, Vector3f vector3f, Vector3f dir, Vector3f normal) {
      int index = 0;

      for (int i = 0; i < 25; i++) {
         if (this.flightC[i] >= along) {
            index = i;
         }
      }

      int next = Math.min(24, index + 1);
      float current = this.flightC[index];
      float following = this.flightC[next];
      float blend = current == following ? 0.0F : clamp01((current - along) / (current - following));
      get(this.flightDir, index, dir);
      get(this.flightDir, next, this.t4);
      dir.lerp(this.t4, blend).normalize();
      get(this.flightNormal, index, normal);
      get(this.flightNormal, next, this.t4);
      normal.lerp(this.t4, blend);
      orthonormal(normal, dir);
      this.chain(along, vector3f);
      get(this.flightAt, index, this.t3);
      get(this.flightAt, next, this.t4);
      this.t3.lerp(this.t4, blend);
      this.chain(along, this.t4);
      float offset = this.t3.sub(this.t4).dot(normal);
      vector3f.fma(offset, normal);
   }

   private void embers(WingPose pose, float scale, WingPalette palette, float glow, int seed) {
      for (int i = 0; i < 14; i++) {
         float period = 1.6F + 0.9F * WingAtlas.hash(i, 7 + seed);
         float clock = (pose.clock + WingAtlas.hash(i, 3 + seed) * period) % period / period;
         int featherIndex = (int)(WingAtlas.hash(i, 11 + seed) * 24.99F);
         get(this.flightAt, featherIndex, this.t2);
         get(this.flightDir, featherIndex, this.d);
         get(this.flightNormal, featherIndex, this.n);
         this.t2.fma(this.flightLength[featherIndex] * (0.7F + 0.35F * WingAtlas.hash(i, 13 + seed)), this.d);
         this.t2.add(0.0F, -clock * 9.0F * scale, clock * 2.5F * scale).fma((float)Math.sin(pose.clock * 3.0F + i) * 0.8F * scale * clock, this.n);
         float size = (0.55F + 0.45F * WingAtlas.hash(i, 17 + seed)) * (1.0F - clock) * scale;
         int colour = WingPalette.mix(palette.spots, palette.glow, clock);
         float alpha = glow * (1.0F - clock) * (clock < 0.1F ? clock * 10.0F : 1.0F);
         this.t3.set(this.d).mul(size);
         this.t4.set(this.d).cross(this.n).normalize().mul(size);
         this.sprite(this.t2, this.t3, this.t4, colour, alpha);
      }
   }

   private void sprite(Vector3f center, Vector3f across, Vector3f up, int colour, float alpha) {
      WingAtlas.AtlasSprite ember = WingAtlas.EMBER;

      for (int i = 0; i < 4; i++) {
         float uSign = i != 0 && i != 3 ? 1.0F : -1.0F;
         float vSign = i < 2 ? -1.0F : 1.0F;
         int index = this.vertices + i;
         this.ensure(index + 1);
         this.pos[index * 3] = center.x + across.x * uSign + up.x * vSign;
         this.pos[index * 3 + 1] = center.y + across.y * uSign + up.y * vSign;
         this.pos[index * 3 + 2] = center.z + across.z * uSign + up.z * vSign;
         this.uv[index * 2] = uSign < 0.0F ? ember.u0 : ember.u1;
         this.uv[index * 2 + 1] = vSign < 0.0F ? ember.v0 : ember.v1;
         this.nrm[index * 3] = 0.0F;
         this.nrm[index * 3 + 1] = -1.0F;
         this.nrm[index * 3 + 2] = 0.0F;
         this.colour[index] = 0;
         this.light[index] = alphaOf(colour, alpha);
      }

      this.passes[this.vertices / 4] = 2;
      this.vertices += 4;
   }

   private void feather(
      Vector3f base,
      Vector3f spine,
      Vector3f normal,
      float length,
      float width,
      WingAtlas.AtlasSprite shape,
      WingAtlas.AtlasData profile,
      float curve,
      float tipCurve,
      float taper,
      int rootColour,
      int middleColour,
      int tipColour,
      int sheenColour,
      float sheen,
      float opacity,
      int glowColour,
      float glow,
      int segments
   ) {
      this.w.set(spine).cross(normal).normalize();
      float shaft = profile.shaft();
      int rows = segments + 1;

      for (int row = 0; row < rows; row++) {
         float radial = (float)row / segments;
         float bend = length * (curve * 4.0F * radial * (1.0F - radial) + tipCurve * radial * radial);
         float x = base.x + spine.x * length * radial + normal.x * bend;
         float y = base.y + spine.y * length * radial + normal.y * bend;
         float z = base.z + spine.z * length * radial + normal.z * bend;
         int colour = WingPalette.along(rootColour, middleColour, tipColour, radial);
         float alpha = opacity + (1.0F - opacity) * smooth(0.0F, 0.5F, radial);

         for (int column = 0; column < 3; column++) {
            float across = column == 0 ? 0.0F : (column == 1 ? shaft : 1.0F);
            float lateral = (shaft - across) * width;
            float shade = taper * Math.abs(lateral);
            int index = row * 3 + column;
            this.gp[index * 3] = x + this.w.x * lateral - normal.x * shade;
            this.gp[index * 3 + 1] = y + this.w.y * lateral - normal.y * shade;
            this.gp[index * 3 + 2] = z + this.w.z * lateral - normal.z * shade;
            this.gr[index * 3] = normal.x;
            this.gr[index * 3 + 1] = normal.y;
            this.gr[index * 3 + 2] = normal.z;
            this.gu[index * 2] = shape.u(across);
            this.gu[index * 2 + 1] = shape.v(0.008F + 0.988F * radial);
            int vertexColour = column == 1 ? WingPalette.mix(colour, sheenColour, sheen * 0.55F) : colour;
            this.gc[index] = WingPalette.scale(vertexColour, alpha);
            this.gg[index] = alphaOf(glowColour, glow);
         }
      }

      this.grid(rows, 3, glow > 0.004F);
   }

   private void leading(float leadingAt, Vector3f vector3f) {
      if (leadingAt <= 0.72F) {
         vector3f.set(this.root).lerp(this.wrist, leadingAt / 0.72F);
      } else {
         vector3f.set(this.wrist).lerp(this.end, (leadingAt - 0.72F) / 0.27999997F * 0.95F);
      }
   }

   private static float armAt(float leadingAt) {
      return leadingAt <= 0.72F ? 2.0F * leadingAt / 0.72F : 2.0F + 0.95F * (leadingAt - 0.72F) / 0.27999997F;
   }

   private float leadingAt(float fraction) {
      float upperLength = this.root.distance(this.wrist);
      float foreLength = 0.95F * this.wrist.distance(this.end);
      float distance = fraction * (upperLength + foreLength);
      return distance <= upperLength ? 0.72F * distance / Math.max(1.0E-4F, upperLength) : 0.72F + 0.27999997F * (distance - upperLength) / Math.max(1.0E-4F, foreLength);
   }

   private void edgeAt(float leadingAt) {
      float armT = armAt(leadingAt);
      this.flightAround(armT, this.arm, this.d, this.n);
      this.chain(armT, this.t4);
      this.layer.set(this.arm).sub(this.t4);
      this.leading(leadingAt, this.lead);
      this.lead.add(this.layer);
      this.leading(Math.min(1.0F, leadingAt + 0.01F), this.t3);
      this.leading(Math.max(0.0F, leadingAt - 0.01F), this.t4);
      this.tangent.set(this.t3).sub(this.t4);
      if (this.tangent.lengthSquared() < 1.0E-8F) {
         this.frameAt(armT).getColumn(0, this.tangent);
      }

      this.tangent.normalize();
      orthonormal(this.n, this.tangent);
      this.trail.set(this.n).cross(this.tangent).normalize();
   }

   private void lesserCoverts(WingPose pose, float scale, WingPalette palette, WingAtlas.AtlasSprite shape, WingAtlas.AtlasData profile, float sheen, float glow) {
      int rows = 11;

      for (int i = 0; i < 4; i++) {
         float rowT = i / 3.0F;

         for (int j = 0; j < rows; j++) {
            float leadingAt = this.leadingAt((j + 0.35F + (i & 1) * 0.5F) / (rows + 0.4F));
            this.edgeAt(leadingAt);
            float armT = armAt(leadingAt);
            this.frameAt(armT).getColumn(1, this.w);
            orthonormal(this.w, this.n);
            this.t2.set(this.lead).fma(-0.45F * scale, this.trail);
            this.t3.set(this.arm).fma(0.9F * scale, this.w);
            this.t2.lerp(this.t3, rowT);
            float span = this.lead.distance(this.arm);
            float length = Math.max(2.7F * scale, Math.min(4.8F * scale, span * 0.5F + 1.8F * scale));
            this.t2.fma((0.86F + 0.07F * (3 - i) + 0.008F * j) * scale + pose.ruffle * 0.2F * scale, this.n);
            this.t3.set(this.n);
            this.feather(
               this.t2,
               this.d,
               this.t3,
               length,
               2.3F * scale,
               shape,
               profile,
               0.02F,
               pose.curl * 0.3F,
               0.05F,
               palette.covert,
               palette.covert,
               palette.covertTip,
               palette.sheen,
               sheen * 0.4F,
               0.9F,
               palette.glow,
               glow,
               1
            );
         }
      }
   }

   private void limb(float scale, WingPalette palette, float glow) {
      int rows = 16;
      int sides = 6;
      WingAtlas.AtlasSprite shape = WingAtlas.LIMB;

      for (int i = 0; i <= rows; i++) {
         float leadingAt = 0.01F + 0.97F * i / rows;
         this.edgeAt(leadingAt);
         float radius = (1.0F - 0.3F * Math.max(0.0F, (leadingAt - 0.72F) / 0.27999997F)) * scale;
         this.lead.fma(0.2F * scale, this.trail).fma(0.55F * scale, this.n);

         for (int j = 0; j <= sides; j++) {
            float angle = (float)((Math.PI * 2) * j / sides);
            float cos = (float)Math.cos(angle);
            float sin = (float)Math.sin(angle);
            int index = i * (sides + 1) + j;
            float x = this.trail.x * cos * 0.95F + this.n.x * sin * 0.62F;
            float y = this.trail.y * cos * 0.95F + this.n.y * sin * 0.62F;
            float z = this.trail.z * cos * 0.95F + this.n.z * sin * 0.62F;
            this.gp[index * 3] = this.lead.x + x * radius;
            this.gp[index * 3 + 1] = this.lead.y + y * radius;
            this.gp[index * 3 + 2] = this.lead.z + z * radius;
            this.gr[index * 3] = x;
            this.gr[index * 3 + 1] = y;
            this.gr[index * 3 + 2] = z;
            this.gu[index * 2] = shape.u((float)i / rows);
            this.gu[index * 2 + 1] = shape.vDown((float)j / sides);
            this.gc[index] = WingPalette.scale(palette.covert, 0.9F + 0.1F * Math.max(0.0F, sin));
            this.gg[index] = alphaOf(palette.glow, glow * Math.max(0.0F, -cos));
         }
      }

      this.grid(rows + 1, sides + 1, glow > 0.004F);
   }

   private void dragon(WingPose pose, Vector3f wingOrigin, float scale, WingPalette palette, float glow, int side) {
      this.skeleton(pose, wingOrigin, scale, D_UPPER, D_FORE, 0.0F, D_UPPER_ANGLE, 1.2915436F, D_ELBOW_FLEX, 2.7227137F, 0.0F, 0.0F);
      float fold = this.foldAmount;
      float wristFold = this.foldWrist;
      float unfold = 1.0F - fold;
      float glowScaled = 1.0F * glow;

      for (int i = 0; i < 4; i++) {
         float fingerAngle = lerp(FINGER_ANGLE[i], (166.0F + 2.5F * i) * (float) (Math.PI / 180.0), wristFold)
            + pose.fan * 0.05F * i
            + pose.lagRaise * 0.3F * (i + 1) / 4.0F;
         float fingerBend = (pose.wristBend * unfold + pose.lagStroke * 0.7F) * (0.6F + 0.15F * i);
         this.hand.set(this.fore).rotateZ(fingerAngle).rotateY(-fingerBend);
         this.hand.getColumn(0, this.t0);
         this.fingerTips[i].set(this.t0).mul(FINGER_LENGTH[i] * (1.0F - 0.38F * wristFold) * scale).add(this.wrist);
         this.fore.getColumn(2, this.t1);
         this.fingerTips[i].fma(-(0.25F + 0.18F * i) * wristFold * scale, this.t1);
      }

      this.tips[side * 3] = this.fingerTips[0].x;
      this.tips[side * 3 + 1] = this.fingerTips[0].y;
      this.tips[side * 3 + 2] = this.fingerTips[0].z;
      this.restFrame.identity().rotateY(-pose.stroke * 0.35F).rotateZ(-pose.raise * 0.3F);
      this.restFrame.getColumn(0, this.t0).mul(WingAtlas.D_BODY[0] * scale);
      this.restFrame.getColumn(1, this.t1).mul(WingAtlas.D_BODY[1] * 0.78F * scale);
      this.body.set(this.root).add(this.t0).add(this.t1);
      this.body.z += 0.2F * scale;
      this.shoulder.getColumn(2, this.n);

      for (int j = 0; j < 3; j++) {
         this.panel(
            this.wrist,
            this.fingerTips[j],
            this.wrist,
            this.fingerTips[j + 1],
            WingAtlas.D_WRIST,
            WingAtlas.D_TIPS[j],
            WingAtlas.D_WRIST,
            WingAtlas.D_TIPS[j + 1],
            pose.billow,
            scale,
            palette,
            glowScaled,
            7,
            4
         );
      }

      this.armPanel(pose.billow, scale, palette, glowScaled);
      this.fore.getColumn(2, this.n);
      this.bone(this.root, this.elbow, 0.95F * scale, 0.85F * scale, palette, 0.0F);
      this.bone(this.elbow, this.wrist, 0.85F * scale, 0.75F * scale, palette, 0.0F);

      for (int k = 0; k < 4; k++) {
         this.bone(this.wrist, this.fingerTips[k], (0.62F - 0.06F * k) * scale, 0.16F * scale, palette, 0.0F);
      }

      this.fore.getColumn(1, this.t1);
      this.fore.getColumn(0, this.t0);
      this.d.set(this.t0).mul(0.45F).sub(this.t1).normalize();
      this.fore.getColumn(2, this.n);
      orthonormal(this.n, this.d);
      this.t2.set(this.wrist).fma(0.3F * scale, this.n);
      this.feather(
         this.t2,
         this.d,
         this.n,
         3.4F * scale,
         1.6F * scale,
         WingAtlas.CLAW,
         CLAW_SHAPE,
         0.0F,
         0.05F,
         0.0F,
         palette.claw,
         palette.claw,
         palette.claw,
         palette.claw,
         0.0F,
         0.8F,
         palette.glow,
         0.0F,
         1
      );
      this.t3.set(this.d).cross(this.n).normalize();
      this.feather(
         this.t2,
         this.d,
         this.t3,
         3.4F * scale,
         1.6F * scale,
         WingAtlas.CLAW,
         CLAW_SHAPE,
         0.0F,
         0.05F,
         0.0F,
         palette.claw,
         palette.claw,
         palette.claw,
         palette.claw,
         0.0F,
         0.8F,
         palette.glow,
         0.0F,
         1
      );
      this.scalePatch(scale, palette);
   }

   private void panel(
      Vector3f fromA,
      Vector3f fromB,
      Vector3f toA,
      Vector3f toB,
      float[] uvFromA,
      float[] uvFromB,
      float[] uvToA,
      float[] uvToB,
      float billow,
      float scale,
      WingPalette palette,
      float glow,
      int rows,
      int columns
   ) {
      WingAtlas.AtlasSprite shape = WingAtlas.MEMBRANE;
      int stride = columns + 1;

      for (int row = 0; row <= rows; row++) {
         float rowT = (float)row / rows;

         for (int column = 0; column <= columns; column++) {
            float columnT = (float)column / columns;
            int index = row * stride + column;
            this.t0.set(fromA).lerp(fromB, rowT);
            this.t1.set(toA).lerp(toB, rowT);
            this.t0.lerp(this.t1, columnT);
            float bulge = billow * (float)Math.sin(Math.PI * columnT) * (float)Math.sin(Math.PI * Math.min(1.0F, rowT * 1.15F)) * 1.6F * scale;
            this.t0.fma(bulge, this.n);
            put3(this.gp, index, this.t0);
            put3(this.gr, index, this.n);
            float panelColumnT = lerp(lerp(uvFromA[0], uvFromB[0], rowT), lerp(uvToA[0], uvToB[0], rowT), columnT);
            float otherColumnT = lerp(lerp(uvFromA[1], uvFromB[1], rowT), lerp(uvToA[1], uvToB[1], rowT), columnT);
            this.membraneVertex(index, shape, panelColumnT, otherColumnT, palette, glow);
         }
      }

      this.grid(rows + 1, stride, glow > 0.004F);
   }

   private void armPanel(float billow, float scale, WingPalette palette, float glow) {
      WingAtlas.AtlasSprite shape = WingAtlas.MEMBRANE;
      int rows = 8;
      int columns = 5;
      int stride = columns + 1;
      float[] wristUv = WingAtlas.D_WRIST;
      float[] elbowUv = WingAtlas.D_ELBOW;
      float[] shoulderUv = WingAtlas.D_SHOULDER;
      float[] tipUv = WingAtlas.D_TIPS[3];
      float[] bodyUv = WingAtlas.D_BODY;

      for (int i = 0; i <= rows; i++) {
         float rowT = (float)i / rows;
         if (rowT < 0.5F) {
            this.t2.set(this.wrist).lerp(this.elbow, rowT * 2.0F);
         } else {
            this.t2.set(this.elbow).lerp(this.root, rowT * 2.0F - 1.0F);
         }

         float uFrom = rowT < 0.5F ? lerp(wristUv[0], elbowUv[0], rowT * 2.0F) : lerp(elbowUv[0], shoulderUv[0], rowT * 2.0F - 1.0F);
         float vFrom = rowT < 0.5F ? lerp(wristUv[1], elbowUv[1], rowT * 2.0F) : lerp(elbowUv[1], shoulderUv[1], rowT * 2.0F - 1.0F);
         this.t3.set(this.fingerTips[3]).lerp(this.body, rowT);
         float uTo = lerp(tipUv[0], bodyUv[0], rowT);
         float vTo = lerp(tipUv[1], bodyUv[1], rowT);

         for (int j = 0; j <= columns; j++) {
            float columnT = (float)j / columns;
            int index = i * stride + j;
            this.t0.set(this.t2).lerp(this.t3, columnT);
            float bulge = billow * (float)Math.sin(Math.PI * columnT) * (float)Math.sin(Math.PI * rowT) * 1.3F * scale;
            this.t0.fma(bulge, this.n);
            put3(this.gp, index, this.t0);
            put3(this.gr, index, this.n);
            this.membraneVertex(index, shape, lerp(uFrom, uTo, columnT), lerp(vFrom, vTo, columnT), palette, glow);
         }
      }

      this.grid(rows + 1, stride, glow > 0.004F);
   }

   private void membraneVertex(int index, WingAtlas.AtlasSprite shape, float membraneVertexColumnT, float columnT, WingPalette palette, float glow) {
      float atlasU = (membraneVertexColumnT - -2.5F) / 38.5F;
      float atlasV = (columnT - -9.5F) / 38.5F;
      this.gu[index * 2] = shape.u(atlasU);
      this.gu[index * 2 + 1] = shape.vDown(atlasV);
      float radial = clamp01((float)Math.hypot(membraneVertexColumnT - WingAtlas.D_WRIST[0], columnT - WingAtlas.D_WRIST[1]) / 22.0F);
      this.gc[index] = WingPalette.along(palette.root, palette.middle, palette.tip, radial);
      this.gg[index] = alphaOf(palette.glow, glow);
   }

   private void bone(Vector3f from, Vector3f to, float radiusFrom, float radiusTo, WingPalette palette, float glow) {
      int rings = 3;
      int sides = 6;
      WingAtlas.AtlasSprite shape = WingAtlas.BONE;
      this.d.set(to).sub(from);
      float length = this.d.length();
      if (!(length < 1.0E-4F)) {
         this.d.div(length);
         this.t1.set(this.n);
         orthonormal(this.t1, this.d);
         this.t4.set(this.d).cross(this.t1).normalize();

         for (int i = 0; i <= rings; i++) {
            float ringT = (float)i / rings;
            this.t2.set(from).lerp(to, ringT);
            float radius = lerp(radiusFrom, radiusTo, ringT);

            for (int j = 0; j <= sides; j++) {
               float angle = (float)((Math.PI * 2) * j / sides);
               float cos = (float)Math.cos(angle);
               float sin = (float)Math.sin(angle);
               float x = this.t4.x * cos + this.t1.x * sin;
               float y = this.t4.y * cos + this.t1.y * sin;
               float z = this.t4.z * cos + this.t1.z * sin;
               int index = i * (sides + 1) + j;
               this.gp[index * 3] = this.t2.x + x * radius;
               this.gp[index * 3 + 1] = this.t2.y + y * radius;
               this.gp[index * 3 + 2] = this.t2.z + z * radius;
               this.gr[index * 3] = x;
               this.gr[index * 3 + 1] = y;
               this.gr[index * 3 + 2] = z;
               this.gu[index * 2] = shape.u(ringT);
               this.gu[index * 2 + 1] = shape.vDown((float)j / sides);
               this.gc[index] = palette.bone;
               this.gg[index] = alphaOf(palette.glow, glow);
            }
         }

         this.grid(rings + 1, sides + 1, false);
      }
   }

   private void scalePatch(float scale, WingPalette palette) {
      WingAtlas.AtlasSprite shape = WingAtlas.DRAGON_SCALE;
      int rows = 5;
      this.upper.getColumn(2, this.n);
      this.upper.getColumn(1, this.t3);

      for (int i = 0; i <= rows; i++) {
         float rowT = (float)i / rows;
         this.t2.set(this.root).lerp(this.elbow, rowT * 0.95F);

         for (int j = 0; j < 3; j++) {
            float columnT = j / 2.0F;
            int index = i * 3 + j;
            this.t4
               .set(this.t2)
               .fma((-1.1F + 3.2F * columnT * (1.0F - 0.5F * rowT)) * scale, this.t3)
               .fma((0.9F + 0.25F * (float)Math.sin(Math.PI * columnT)) * scale, this.n);
            put3(this.gp, index, this.t4);
            put3(this.gr, index, this.n);
            this.gu[index * 2] = shape.u(columnT);
            this.gu[index * 2 + 1] = shape.vDown(rowT);
            this.gc[index] = WingPalette.mix(palette.covert, palette.covertTip, rowT);
            this.gg[index] = 0;
         }
      }

      this.grid(rows + 1, 3, false);
   }

   private void butterfly(WingPose pose, Vector3f wingOrigin, float scale, WingPalette palette, float glow, int side) {
      this.shoulder.identity().rotateY(-pose.stroke).rotateZ(-pose.raise).rotateX(pose.twist);
      this.root.set(wingOrigin);
      this.root.x -= 0.6F * scale;
      float panelGlow = 0.95F * glow;
      this.wingPanel(WingAtlas.FORE, WingAtlas.FORE_SPOTS, -1.0F, -13.2F, 17.4F, this.shoulder, pose, scale, palette, panelGlow, 0.0F);
      this.tips[side * 3] = this.t2.x;
      this.tips[side * 3 + 1] = this.t2.y;
      this.tips[side * 3 + 2] = this.t2.z;
      this.restFrame.set(this.shoulder).rotateZ((10.0F + 14.0F * pose.fold) * (float) (Math.PI / 180.0)).rotateY(-0.12F);
      this.wingPanel(WingAtlas.HIND, WingAtlas.HIND_SPOTS, -1.0F, -0.6F, 15.4F, this.restFrame, pose, scale, palette, panelGlow, -0.05F * scale);
   }

   private void wingPanel(
      WingAtlas.AtlasSprite mainShape,
      WingAtlas.AtlasSprite spotShape,
      float centerX,
      float centerY,
      float extent,
      Matrix3f matrix3f,
      WingPose pose,
      float scale,
      WingPalette palette,
      float glow,
      float lift
   ) {
      int cells = 8;
      int stride = cells + 1;
      scale *= 1.4F;
      float margin = extent * 0.03F;
      centerX += margin;
      centerY += margin;
      float span = extent - 2.0F * margin;
      float uvStart = margin / extent;
      float uvSpan = span / extent;
      matrix3f.getColumn(0, this.t0);
      matrix3f.getColumn(1, this.t1);
      matrix3f.getColumn(2, this.n);
      float bestEdge = -1.0E9F;

      for (int layerIndex = 0; layerIndex < 3; layerIndex++) {
         float layerOffset = layerIndex == 0 ? 0.0F : (layerIndex == 1 ? 0.04F * scale : -0.04F * scale);

         for (int row = 0; row <= cells; row++) {
            for (int column = 0; column <= cells; column++) {
               float x = centerX + span * column / cells;
               float y = centerY + span * row / cells;
               float radial = (float)Math.hypot(x, y) / 15.0F;
               float bulge = (pose.curl + pose.lagStroke * 0.8F) * radial * radial * 6.0F * scale + pose.billow * (float)Math.sin(Math.PI * clamp01(radial)) * scale;
               int index = row * stride + column;
               this.t2.set(this.root).fma(x * scale, this.t0).fma(y * scale, this.t1).fma(bulge + layerOffset + lift, this.n);
               put3(this.gp, index, this.t2);
               put3(this.gr, index, this.n);
               WingAtlas.AtlasSprite shape = layerIndex == 0 ? mainShape : spotShape;
               this.gu[index * 2] = shape.u(uvStart + uvSpan * column / cells);
               this.gu[index * 2 + 1] = shape.vDown(uvStart + uvSpan * row / cells);
               float colourT = clamp01(radial);
               this.gc[index] = layerIndex == 0 ? WingPalette.along(palette.root, palette.middle, palette.tip, colourT) : palette.spots;
               this.gg[index] = layerIndex == 0 ? alphaOf(palette.glow, glow) : 0;
               if (layerIndex == 0 && x - y > bestEdge) {
                  bestEdge = x - y;
                  this.t3.set(this.t2);
               }
            }
         }

         this.grid(stride, stride, layerIndex == 0 && glow > 0.004F);
      }

      this.t2.set(this.t3);
   }

   private void grid(int rows, int columns, boolean glow) {
      for (int i = 0; i < rows; i++) {
         for (int j = 0; j < columns; j++) {
            int index = i * columns + j;
            int prevRow = Math.max(0, i - 1);
            int nextRow = Math.min(rows - 1, i + 1);
            int prevColumn = Math.max(0, j - 1);
            int nextColumn = Math.min(columns - 1, j + 1);
            float rowDx = this.gp[(nextRow * columns + j) * 3] - this.gp[(prevRow * columns + j) * 3];
            float rowDy = this.gp[(nextRow * columns + j) * 3 + 1] - this.gp[(prevRow * columns + j) * 3 + 1];
            float rowDz = this.gp[(nextRow * columns + j) * 3 + 2] - this.gp[(prevRow * columns + j) * 3 + 2];
            float columnDx = this.gp[(i * columns + nextColumn) * 3] - this.gp[(i * columns + prevColumn) * 3];
            float columnDy = this.gp[(i * columns + nextColumn) * 3 + 1] - this.gp[(i * columns + prevColumn) * 3 + 1];
            float columnDz = this.gp[(i * columns + nextColumn) * 3 + 2] - this.gp[(i * columns + prevColumn) * 3 + 2];
            float crossX = rowDy * columnDz - rowDz * columnDy;
            float crossY = rowDz * columnDx - rowDx * columnDz;
            float crossZ = rowDx * columnDy - rowDy * columnDx;
            float length = (float)Math.sqrt(crossX * crossX + crossY * crossY + crossZ * crossZ);
            float normalX = this.gr[index * 3];
            float normalY = this.gr[index * 3 + 1];
            float normalZ = this.gr[index * 3 + 2];
            if (length < 1.0E-6F) {
               crossX = normalX;
               crossY = normalY;
               crossZ = normalZ;
               length = Math.max(1.0E-6F, (float)Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ));
            }

            if (crossX * normalX + crossY * normalY + crossZ * normalZ < 0.0F) {
               length = -length;
            }

            this.gn[index * 3] = crossX / length;
            this.gn[index * 3 + 1] = crossY / length;
            this.gn[index * 3 + 2] = crossZ / length;
         }
      }

      byte pass = (byte)(1 | (glow ? 2 : 0));

      for (int row = 0; row + 1 < rows; row++) {
         for (int column = 0; column + 1 < columns; column++) {
            int a = row * columns + column;
            int source = (row + 1) * columns + column;
            int gpIndex = (row + 1) * columns + column + 1;
            int gridRow = row * columns + column + 1;
            float acX = this.gp[gpIndex * 3] - this.gp[a * 3];
            float acY = this.gp[gpIndex * 3 + 1] - this.gp[a * 3 + 1];
            float acZ = this.gp[gpIndex * 3 + 2] - this.gp[a * 3 + 2];
            float bdX = this.gp[gridRow * 3] - this.gp[source * 3];
            float bdY = this.gp[gridRow * 3 + 1] - this.gp[source * 3 + 1];
            float bdZ = this.gp[gridRow * 3 + 2] - this.gp[source * 3 + 2];
            float faceX = acY * bdZ - acZ * bdY;
            float faceY = acZ * bdX - acX * bdZ;
            float faceZ = acX * bdY - acY * bdX;
            float sumX = this.gn[a * 3] + this.gn[source * 3] + this.gn[gpIndex * 3] + this.gn[gridRow * 3];
            float sumY = this.gn[a * 3 + 1] + this.gn[source * 3 + 1] + this.gn[gpIndex * 3 + 1] + this.gn[gridRow * 3 + 1];
            float sumZ = this.gn[a * 3 + 2] + this.gn[source * 3 + 2] + this.gn[gpIndex * 3 + 2] + this.gn[gridRow * 3 + 2];
            if (faceX * sumX + faceY * sumY + faceZ * sumZ >= 0.0F) {
               this.emit(a, source, gpIndex, gridRow, pass);
            } else {
               this.emit(a, gridRow, gpIndex, source, pass);
            }
         }
      }
   }

   private void emit(int a, int source, int gpIndex, int row, byte pass) {
      this.ensure(this.vertices + 4);
      this.passes[this.vertices / 4] = pass;
      this.copy(a);
      this.copy(source);
      this.copy(gpIndex);
      this.copy(row);
   }

   private void copy(int source) {
      int target = this.vertices++;
      System.arraycopy(this.gp, source * 3, this.pos, target * 3, 3);
      System.arraycopy(this.gn, source * 3, this.nrm, target * 3, 3);
      System.arraycopy(this.gu, source * 2, this.uv, target * 2, 2);
      this.colour[target] = this.gc[source];
      this.light[target] = this.gg[source];
   }

   private void ensure(int needed) {
      if (needed > this.colour.length) {
         int capacity = Math.max(needed, this.colour.length * 2);
         this.pos = Arrays.copyOf(this.pos, capacity * 3);
         this.nrm = Arrays.copyOf(this.nrm, capacity * 3);
         this.uv = Arrays.copyOf(this.uv, capacity * 2);
         this.colour = Arrays.copyOf(this.colour, capacity);
         this.light = Arrays.copyOf(this.light, capacity);
         this.passes = Arrays.copyOf(this.passes, capacity / 4 + 1);
      }
   }

   private static float flicker(boolean enabled, float clock, int seed) {
      if (!enabled) {
         return 1.0F;
      } else {
         float waveA = (float)Math.sin(clock * 7.3F + seed * 1.91F);
         float waveB = (float)Math.sin(clock * 12.9F + seed * 0.73F);
         return 0.72F + 0.17F * waveA + 0.11F * waveB;
      }
   }

   private static int alphaOf(int colour, float alpha) {
      int alphaByte = Math.round(clamp01(alpha) * 255.0F);
      return alphaByte << 24 | colour & 16777215;
   }

   private static void orthonormal(Vector3f vector, Vector3f vector3f) {
      float projection = vector.dot(vector3f);
      vector.fma(-projection, vector3f);
      float length = vector.length();
      if (length < 1.0E-5F) {
         vector.set(0.0F, 0.0F, 1.0F);
      } else {
         vector.div(length);
      }
   }

   private static void slerp(Vector3f from, Vector3f to, float foldMix, Vector3f vector3f) {
      float dot = Math.max(-1.0F, Math.min(1.0F, from.dot(to)));
      float angle = (float)Math.acos(dot);
      if (angle < 0.001F) {
         vector3f.set(from).lerp(to, foldMix).normalize();
      } else {
         float sinAngle = (float)Math.sin(angle);
         float weightFrom = (float)Math.sin((1.0F - foldMix) * angle) / sinAngle;
         float weightTo = (float)Math.sin(foldMix * angle) / sinAngle;
         vector3f.set(from.x * weightFrom + to.x * weightTo, from.y * weightFrom + to.y * weightTo, from.z * weightFrom + to.z * weightTo).normalize();
      }
   }

   private static void put3(float[] array, int index, Vector3f vector3f) {
      array[index * 3] = vector3f.x;
      array[index * 3 + 1] = vector3f.y;
      array[index * 3 + 2] = vector3f.z;
   }

   private static Vector3f get(float[] array, int index, Vector3f vector3f) {
      return vector3f.set(array[index * 3], array[index * 3 + 1], array[index * 3 + 2]);
   }

   private static float ease(float fold) {
      fold = clamp01(fold);
      return fold * fold * (3.0F - 2.0F * fold) * 0.5F + fold * 0.5F;
   }

   static float clamp01(float progress) {
      return progress < 0.0F ? 0.0F : Math.min(progress, 1.0F);
   }

   static float smooth(float lowerEdge, float upperEdge, float foldValue) {
      float progress = clamp01((foldValue - lowerEdge) / (upperEdge - lowerEdge));
      return progress * progress * (3.0F - 2.0F * progress);
   }

   static float lerp(float from, float to, float progress) {
      return from + (to - from) * progress;
   }

   static {
      for (int primaryIndex = 0; primaryIndex < 10; primaryIndex++) {
         PRIMARY_AT[primaryIndex] = 3.0F - primaryIndex * 0.099999994F;
      }

      for (int secondaryIndex = 0; secondaryIndex < 11; secondaryIndex++) {
         SECONDARY_AT[secondaryIndex] = 1.97F - secondaryIndex * 0.089999996F;
         SECONDARY_OPEN[secondaryIndex] = 99.0F + 11 * secondaryIndex / 10.0F;
         SECONDARY_FOLD[secondaryIndex] = 3.0F + 0.5F * secondaryIndex;
      }

      FINGER_ANGLE = new float[4];
      FINGER_LENGTH = new float[4];
      float[] shoulderPoint = WingAtlas.D_SHOULDER;
      float[] elbowPoint = WingAtlas.D_ELBOW;
      float[] wristPoint = WingAtlas.D_WRIST;
      D_UPPER = (float)Math.hypot(elbowPoint[0] - shoulderPoint[0], elbowPoint[1] - shoulderPoint[1]);
      D_FORE = (float)Math.hypot(wristPoint[0] - elbowPoint[0], wristPoint[1] - elbowPoint[1]);
      D_UPPER_ANGLE = (float)Math.atan2(elbowPoint[1] - shoulderPoint[1], elbowPoint[0] - shoulderPoint[0]);
      float elbowAngle = (float)Math.atan2(wristPoint[1] - elbowPoint[1], wristPoint[0] - elbowPoint[0]);
      D_ELBOW_FLEX = D_UPPER_ANGLE - elbowAngle;

      for (int finger = 0; finger < 4; finger++) {
         float[] tipPoint = WingAtlas.D_TIPS[finger];
         FINGER_LENGTH[finger] = (float)Math.hypot(tipPoint[0] - wristPoint[0], tipPoint[1] - wristPoint[1]);
         FINGER_ANGLE[finger] = (float)Math.atan2(tipPoint[1] - wristPoint[1], tipPoint[0] - wristPoint[0]) - elbowAngle;
      }

      CLAW_SHAPE = new WingAtlas.AtlasData(0.38F, 0.2F, 0.2F, 0.0F, 1.0F, 0.0F, 0.0F, 2.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0, 0);
   }

   private record WingGeometry(
      float[] primaries,
      float primaryWidth,
      float[] secondaries,
      float secondaryWidth,
      float[] tertials,
      float tertialWidth,
      WingAtlas.AtlasSprite primary,
      WingAtlas.AtlasData primaryShape,
      WingAtlas.AtlasSprite secondary,
      WingAtlas.AtlasData secondaryShape,
      WingAtlas.AtlasSprite tertial,
      WingAtlas.AtlasData tertialShape,
      WingAtlas.AtlasSprite covert,
      WingAtlas.AtlasData covertShape,
      WingAtlas.AtlasSprite down,
      WingAtlas.AtlasData downShape,
      float sheen,
      float fan,
      float camber,
      float glow
   ) {
   }
}
