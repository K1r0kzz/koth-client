package dev.koth.visuals.render.xray;

import java.util.ArrayList;
import java.util.List;

public final class XRayBones {
   public static final int HEAD = 0;
   public static final int BODY = 1;
   public static final int RIGHT_ARM = 2;
   public static final int LEFT_ARM = 3;
   public static final int RIGHT_LEG = 4;
   public static final int LEFT_LEG = 5;
   public static final int PARTS = 6;
   public static final int CAPSULE = 0;
   public static final int ELLIPSOID = 1;
   public static final int FLOATS = 16;
   public static final float[][] CANONICAL = new float[][]{
      {-4.0F, -8.0F, -4.0F, 4.0F, 0.0F, 4.0F},
      {-4.0F, 0.0F, -2.0F, 4.0F, 12.0F, 2.0F},
      {-3.0F, -2.0F, -2.0F, 1.0F, 10.0F, 2.0F},
      {-1.0F, -2.0F, -2.0F, 3.0F, 10.0F, 2.0F},
      {-2.0F, 0.0F, -2.0F, 2.0F, 12.0F, 2.0F},
      {-2.0F, 0.0F, -2.0F, 2.0F, 12.0F, 2.0F}
   };
   private static final List<XRayBones.Solid> SOLIDS = build();
   private static final List<XRayBones.Line> LINES = new ArrayList<>();
   private static final List<XRayBones.Joint> JOINTS = new ArrayList<>();

   private XRayBones() {
   }

   public static List<XRayBones.Solid> solids() {
      return SOLIDS;
   }

   public static List<XRayBones.Line> lines() {
      return LINES;
   }

   public static List<XRayBones.Joint> joints() {
      return JOINTS;
   }

   public static float[] packed() {
      float[] packedData = new float[SOLIDS.size() * 16];

      for (int i = 0; i < SOLIDS.size(); i++) {
         SOLIDS.get(i).write(packedData, i * 16);
      }

      return packedData;
   }

   private static List<XRayBones.Solid> build() {
      ArrayList mirroreds = new ArrayList();
      XRayBones.Builder main = new XRayBones.Builder().on(0);
      XRayBones.Builder builder = new XRayBones.Builder().on(0);
      head(main, builder);
      mirroreds.addAll(main.solids);
      mirroreds.addAll(builder.solids);

      for (XRayBones.Solid solid : builder.solids) {
         mirroreds.add(solid.mirrored(0));
      }

      main = new XRayBones.Builder().on(1);
      builder = new XRayBones.Builder().on(1);
      body(main, builder);
      mirroreds.addAll(main.solids);
      mirroreds.addAll(builder.solids);

      for (XRayBones.Solid solid : builder.solids) {
         mirroreds.add(solid.mirrored(1));
      }

      XRayBones.Builder armBuilder = new XRayBones.Builder().on(2);
      arm(armBuilder);
      mirroreds.addAll(armBuilder.solids);

      for (XRayBones.Solid solid : armBuilder.solids) {
         mirroreds.add(solid.mirrored(3));
      }

      XRayBones.Builder legBuilder = new XRayBones.Builder().on(4);
      leg(legBuilder);
      mirroreds.addAll(legBuilder.solids);

      for (XRayBones.Solid solid : legBuilder.solids) {
         mirroreds.add(solid.mirrored(5));
      }

      return List.copyOf(mirroreds);
   }

   private static void head(XRayBones.Builder main, XRayBones.Builder builder) {
      main.ellipsoid(0.0F, -4.75F, 0.45F, 3.55F, 3.2F, 3.6F, 0.9F, 0.62F);
      builder.chain(0.36F, 1.0F, -2.95F, -4.7F, -2.35F, -1.55F, -5.05F, -3.2F, 0.0F, -5.0F, -3.4F);
      builder.ellipsoid(-1.5F, -3.9F, -3.05F, 1.25F, 1.1F, 0.55F, 0.0F, 18.0F, 0.0F, 0.68F, 1.0F);
      main.ellipsoid(0.0F, -2.75F, -3.3F, 0.5F, 0.72F, 0.35F, 0.55F, 0.9F);
      builder.chain(0.32F, 1.0F, -2.35F, -3.05F, -2.6F, -2.9F, -3.2F, -1.2F, -2.8F, -3.05F, 0.35F);
      main.ellipsoid(0.0F, -2.0F, -2.2F, 2.25F, 0.85F, 1.45F, 0.7F, 0.8F);
      builder.detail(1);

      for (int i = 0; i < 4; i++) {
         float angle = 0.2F + 0.4F * i;
         float offsetX = -1.75F * (float)Math.sin(angle);
         float offsetZ = -1.35F - 1.55F * (float)Math.cos(angle);
         float degrees = (float)Math.toDegrees(angle);
         builder.ellipsoid(offsetX, -1.5F, offsetZ, 0.26F, 0.4F, 0.2F, 0.0F, -degrees, 0.0F, 0.0F, 1.25F);
         builder.ellipsoid(offsetX * 0.93F, -0.95F, offsetZ * 0.97F + 0.05F, 0.24F, 0.36F, 0.18F, 0.0F, -degrees, 0.0F, 0.0F, 1.2F);
      }

      builder.detail(0);
      builder.chain(0.4F, 1.0F, -2.55F, -2.45F, 0.95F, -2.4F, -0.85F, 0.85F, -2.1F, -0.5F, -0.85F, -1.15F, -0.42F, -2.35F, 0.0F, -0.4F, -2.75F);
      main.ellipsoid(0.0F, -0.5F, -2.6F, 0.85F, 0.42F, 0.42F, 0.0F, 1.0F);
      main.ellipsoid(0.0F, -1.3F, 1.05F, 0.72F, 0.32F, 0.66F, 0.0F, 0.9F);
      main.ellipsoid(0.0F, -0.4F, 1.05F, 0.72F, 0.32F, 0.66F, 0.0F, 0.9F);
   }

   private static void body(XRayBones.Builder main, XRayBones.Builder builder) {
      float[] spine = new float[]{0.45F, 1.2F, 1.95F, 2.7F, 3.45F, 4.2F, 4.95F, 5.7F, 6.45F, 7.25F, 8.1F, 8.95F};

      for (int i = 0; i < spine.length; i++) {
         float height = spine[i];
         float length = (float)i / (spine.length - 1);
         float radiusX = 0.58F + 0.24F * length;
         float radiusY = 0.28F + 0.1F * length;
         float radiusZ = 0.52F + 0.14F * length;
         main.ellipsoid(0.0F, height, 0.95F, radiusX, radiusY, radiusZ, 0.0F, 1.0F);
         main.detail(1);
         main.capsule(0.0F, height + 0.05F, 1.3F, 0.0F, height + 0.3F, 1.72F, 0.15F, 0.85F);
         builder.detail(1);
         builder.capsule(-0.2F, height - 0.05F, 1.15F, -0.95F - 0.1F * length, height - 0.1F, 1.3F, 0.13F, 0.8F);
         main.detail(0);
         builder.detail(0);
      }

      main.ellipsoid(0.0F, 9.95F, 1.05F, 0.95F, 0.9F, 0.45F, -18.0F, 0.0F, 0.0F, 0.35F, 1.0F);
      main.capsule(0.0F, 10.85F, 1.1F, 0.0F, 11.4F, 0.8F, 0.18F, 0.9F);
      float[] widths = new float[]{2.25F, 2.85F, 3.2F, 3.4F, 3.45F, 3.35F, 3.1F};

      for (int j = 0; j < widths.length; j++) {
         float baseY = 1.4F + 0.7F * j;
         float yScale = 1.25F + 0.12F * j;
         float width = widths[j];
         float[] points = new float[24];

         for (int k = 0; k < 8; k++) {
            float along = k / 7.0F;
            float angle = (float)Math.toRadians(78.0F - 136.0F * along);
            float smooth = along * along * (3.0F - 2.0F * along);
            points[k * 3] = -width * (float)Math.cos(angle) - 0.35F * (1.0F - along) * (1.0F - along);
            points[k * 3 + 1] = baseY + yScale * (0.35F * along + 0.65F * smooth);
            points[k * 3 + 2] = -0.15F + 1.7F * (float)Math.sin(angle);
         }

         builder.chain(0.23F, 1.35F, points);
         float tipX = points[21];
         float tipY = points[22];
         float tipZ = points[23];
         if (j < 5) {
            builder.capsule(tipX, tipY, tipZ, -0.42F, 1.75F + 0.62F * j, -1.8F, 0.15F, 0.35F);
         } else {
            builder.capsule(tipX, tipY, tipZ, tipX + 0.5F, tipY - 0.9F, tipZ - 0.02F, 0.14F, 0.35F);
         }
      }

      main.ellipsoid(0.0F, 1.25F, -1.72F, 0.62F, 0.5F, 0.2F, 0.0F, 1.0F);
      main.ellipsoid(0.0F, 3.3F, -1.8F, 0.4F, 1.6F, 0.18F, 0.0F, 1.0F);
      main.capsule(0.0F, 4.95F, -1.8F, 0.0F, 5.5F, -1.7F, 0.12F, 0.8F);
      builder.chain(0.25F, 1.0F, -0.5F, 0.8F, -1.55F, -2.2F, 0.5F, -1.4F, -3.8F, 0.3F, -0.6F);
      builder.ellipsoid(-2.15F, 2.7F, 1.62F, 1.2F, 1.6F, 0.16F, 0.0F, 0.0F, -12.0F, 0.0F, 0.55F);
      builder.capsule(-1.25F, 1.65F, 1.72F, -3.6F, 0.8F, 1.35F, 0.15F, 0.8F);
      builder.ellipsoid(-2.2F, 9.3F, 0.35F, 1.75F, 1.2F, 0.42F, 0.0F, 28.0F, -24.0F, 0.72F, 1.0F);
      builder.chain(0.2F, 0.9F, -0.75F, 8.95F, 0.95F, -2.1F, 8.35F, 0.75F, -3.35F, 8.65F, 0.1F, -3.55F, 9.3F, -0.55F);
      builder.ellipsoid(-1.85F, 11.05F, 0.0F, 0.66F, 0.6F, 0.66F, 0.55F, 1.0F);
      builder.chain(0.26F, 1.0F, -1.45F, 11.0F, -0.55F, -0.4F, 11.2F, -1.2F);
      builder.chain(0.24F, 1.0F, -0.4F, 11.45F, -1.1F, -0.95F, 11.8F, -0.3F, -1.45F, 11.75F, 0.35F, -1.95F, 11.4F, 0.4F);
      main.capsule(-0.3F, 11.3F, -1.2F, 0.3F, 11.3F, -1.2F, 0.24F, 0.9F);
   }

   private static void arm(XRayBones.Builder armBuilder) {
      armBuilder.ellipsoid(-0.85F, -0.85F, 0.05F, 0.92F, 0.88F, 0.92F, 0.0F, 1.0F);
      armBuilder.capsule(-1.0F, -0.35F, 0.0F, -1.0F, 3.25F, 0.08F, 0.52F, 0.55F, 1.0F);
      armBuilder.ellipsoid(-1.0F, 3.6F, 0.1F, 0.98F, 0.4F, 0.58F, 0.0F, 1.0F);
      armBuilder.capsule(-1.05F, 3.95F, -0.4F, -1.1F, 6.7F, -0.5F, 0.27F, 0.45F, 1.0F);
      armBuilder.ellipsoid(-1.1F, 6.8F, -0.45F, 0.48F, 0.28F, 0.45F, 0.0F, 1.0F);
      armBuilder.capsule(-0.95F, 3.85F, 0.45F, -0.95F, 6.7F, 0.38F, 0.24F, 0.45F, 1.0F);
      armBuilder.ellipsoid(-0.95F, 3.65F, 0.8F, 0.34F, 0.45F, 0.3F, 0.0F, 1.0F);
      armBuilder.ellipsoid(-1.0F, 7.25F, 0.0F, 0.58F, 0.34F, 0.75F, 0.0F, 0.8F);
      armBuilder.detail(1);
      float[] offsets = new float[]{-0.72F, -0.24F, 0.24F, 0.7F};

      for (int i = 0; i < offsets.length; i++) {
         float fingerX = offsets[i];
         float fingerY = 8.75F - (i == 3 ? 0.12F : 0.0F);
         armBuilder.capsule(-1.0F, 7.6F, fingerX * 0.8F, -1.0F, fingerY, fingerX, 0.13F, 0.6F);
         armBuilder.capsule(-1.0F, fingerY + 0.18F, fingerX * 1.02F, -1.0F, fingerY + 0.62F, fingerX * 1.02F, 0.11F, 0.6F);
         armBuilder.capsule(-1.0F, fingerY + 0.78F, fingerX * 1.02F, -0.98F, fingerY + 1.1F, fingerX * 1.02F, 0.095F, 0.6F);
      }

      armBuilder.capsule(-1.2F, 7.45F, -0.75F, -1.45F, 8.25F, -1.3F, 0.14F, 0.7F);
      armBuilder.capsule(-1.48F, 8.42F, -1.36F, -1.6F, 9.0F, -1.55F, 0.11F, 0.7F);
      armBuilder.detail(0);
   }

   private static void leg(XRayBones.Builder legBuilder) {
      legBuilder.ellipsoid(0.5F, 0.45F, 0.0F, 0.7F, 0.7F, 0.7F, 0.0F, 1.0F);
      legBuilder.capsule(0.4F, 0.55F, 0.0F, -0.25F, 1.1F, 0.0F, 0.4F, 1.0F);
      legBuilder.ellipsoid(-0.6F, 0.9F, 0.1F, 0.48F, 0.55F, 0.48F, 0.0F, 1.0F);
      legBuilder.capsule(-0.2F, 1.1F, 0.0F, 0.05F, 5.35F, -0.05F, 0.58F, 0.55F, 1.0F);
      legBuilder.ellipsoid(0.05F, 5.72F, 0.12F, 1.08F, 0.5F, 0.74F, 0.0F, 1.0F);
      legBuilder.ellipsoid(0.05F, 5.75F, -0.95F, 0.45F, 0.55F, 0.2F, 0.0F, 1.0F);
      legBuilder.ellipsoid(0.1F, 6.35F, 0.05F, 0.98F, 0.34F, 0.7F, 0.0F, 1.0F);
      legBuilder.capsule(0.15F, 6.5F, -0.05F, 0.25F, 10.75F, 0.05F, 0.48F, 0.5F, 1.0F);
      legBuilder.capsule(-0.75F, 6.55F, 0.3F, -0.68F, 10.85F, 0.3F, 0.19F, 0.9F);
      legBuilder.ellipsoid(0.55F, 11.0F, 0.1F, 0.34F, 0.36F, 0.34F, 0.0F, 1.0F);
      legBuilder.ellipsoid(-0.7F, 11.1F, 0.3F, 0.3F, 0.38F, 0.3F, 0.0F, 1.0F);
      legBuilder.ellipsoid(0.05F, 11.3F, 0.15F, 0.64F, 0.3F, 0.55F, 0.0F, 1.0F);
      legBuilder.ellipsoid(0.0F, 11.55F, 1.1F, 0.52F, 0.36F, 0.72F, 0.0F, 1.0F);
      legBuilder.ellipsoid(0.1F, 11.45F, -0.5F, 0.8F, 0.28F, 0.45F, 0.0F, 1.0F);
      legBuilder.detail(1);
      float[] offsets = new float[]{-0.72F, -0.22F, 0.28F, 0.78F};

      for (float offset : offsets) {
         legBuilder.capsule(offset * 0.8F + 0.1F, 11.55F, -0.8F, offset, 11.72F, -1.6F, 0.14F, 0.7F);
         legBuilder.capsule(offset, 11.76F, -1.75F, offset, 11.8F, -1.95F, 0.11F, 0.7F);
      }

      legBuilder.detail(0);
   }

   private static void buildLines() {
      float pelvisY = 0.35F;
      XRayBones.Joint joint = new XRayBones.Joint(0, 0.0F, -4.3F, -0.1F, 3.1F, true);
      JOINTS.add(joint);
      JOINTS.add(new XRayBones.Joint(1, 0.0F, pelvisY, 0.3F, 0.55F, false));
      JOINTS.add(new XRayBones.Joint(1, 0.0F, 10.6F, 0.2F, 0.55F, false));

      for (int i = 0; i < 2; i++) {
         int armPart = i == 0 ? 2 : 3;
         int legPart = i == 0 ? 4 : 5;
         float side = i == 0 ? 1.0F : -1.0F;
         JOINTS.add(new XRayBones.Joint(armPart, -1.0F * side, -0.8F, 0.0F, 0.6F, false));
         JOINTS.add(new XRayBones.Joint(armPart, -1.0F * side, 3.6F, 0.0F, 0.5F, false));
         JOINTS.add(new XRayBones.Joint(armPart, -1.0F * side, 7.3F, 0.0F, 0.45F, false));
         JOINTS.add(new XRayBones.Joint(legPart, 0.2F * side, 0.4F, 0.0F, 0.6F, false));
         JOINTS.add(new XRayBones.Joint(legPart, 0.05F * side, 5.85F, 0.0F, 0.55F, false));
         JOINTS.add(new XRayBones.Joint(legPart, 0.1F * side, 11.1F, 0.15F, 0.45F, false));
         LINES.add(new XRayBones.Line(1, 0.0F, pelvisY, 0.3F, armPart, -1.0F * side, -0.8F, 0.0F));
         LINES.add(new XRayBones.Line(armPart, -1.0F * side, -0.8F, 0.0F, armPart, -1.0F * side, 3.6F, 0.0F));
         LINES.add(new XRayBones.Line(armPart, -1.0F * side, 3.6F, 0.0F, armPart, -1.0F * side, 7.3F, 0.0F));
         LINES.add(new XRayBones.Line(armPart, -1.0F * side, 7.3F, 0.0F, armPart, -1.0F * side, 9.4F, -0.1F));
         LINES.add(new XRayBones.Line(1, 0.0F, 10.6F, 0.2F, legPart, 0.2F * side, 0.4F, 0.0F));
         LINES.add(new XRayBones.Line(legPart, 0.2F * side, 0.4F, 0.0F, legPart, 0.05F * side, 5.85F, 0.0F));
         LINES.add(new XRayBones.Line(legPart, 0.05F * side, 5.85F, 0.0F, legPart, 0.1F * side, 11.1F, 0.15F));
         LINES.add(new XRayBones.Line(legPart, 0.1F * side, 11.1F, 0.15F, legPart, 0.1F * side, 11.6F, -1.8F));
      }

      LINES.add(new XRayBones.Line(0, 0.0F, -1.15F, 0.2F, 1, 0.0F, pelvisY, 0.3F));
      LINES.add(new XRayBones.Line(1, 0.0F, pelvisY, 0.3F, 1, 0.0F, 10.6F, 0.2F));
   }

   private static float sq(float sq) {
      return sq * sq;
   }

   static float[] quaternion(float angleX, float angleY, float angleZ) {
      float halfX = (float)Math.toRadians(angleX) * 0.5F;
      float halfY = (float)Math.toRadians(angleY) * 0.5F;
      float halfZ = (float)Math.toRadians(angleZ) * 0.5F;
      float[] qx = new float[]{(float)Math.sin(halfX), 0.0F, 0.0F, (float)Math.cos(halfX)};
      float[] qy = new float[]{0.0F, (float)Math.sin(halfY), 0.0F, (float)Math.cos(halfY)};
      float[] qz = new float[]{0.0F, 0.0F, (float)Math.sin(halfZ), (float)Math.cos(halfZ)};
      return mul(qz, mul(qy, qx));
   }

   private static float[] mul(float[] a, float[] mul) {
      return new float[]{
         a[3] * mul[0] + a[0] * mul[3] + a[1] * mul[2] - a[2] * mul[1],
         a[3] * mul[1] - a[0] * mul[2] + a[1] * mul[3] + a[2] * mul[0],
         a[3] * mul[2] + a[0] * mul[1] - a[1] * mul[0] + a[2] * mul[3],
         a[3] * mul[3] - a[0] * mul[0] - a[1] * mul[1] - a[2] * mul[2]
      };
   }

   static float[] rotation(float x, float y, float z, float qw) {
      return new float[]{
         1.0F - 2.0F * (y * y + z * z),
         2.0F * (x * y - z * qw),
         2.0F * (x * z + y * qw),
         2.0F * (x * y + z * qw),
         1.0F - 2.0F * (x * x + z * z),
         2.0F * (y * z - x * qw),
         2.0F * (x * z - y * qw),
         2.0F * (y * z + x * qw),
         1.0F - 2.0F * (x * x + y * y)
      };
   }

   static {
      buildLines();
   }

   private static final class Builder {
      final List<XRayBones.Solid> solids = new ArrayList<>();
      int part;
      int detail;

      XRayBones.Builder on(int part) {
         this.part = part;
         return this;
      }

      XRayBones.Builder detail(int detail) {
         this.detail = detail;
         return this;
      }

      void capsule(float startX, float startY, float fingerX, float startZ, float endX, float endFingerX, float radius, float hollow, float weight) {
         this.solids.add(new XRayBones.Solid(0, this.part, startX, startY, fingerX, startZ, endX, endFingerX, radius, hollow, weight, this.detail, 0.0F, 0.0F, 0.0F, 1.0F));
      }

      void capsule(float startX, float startY, float fingerX, float startZ, float endX, float endFingerX, float radius, float weight) {
         this.capsule(startX, startY, fingerX, startZ, endX, endFingerX, radius, 0.0F, weight);
      }

      void ellipsoid(float x, float y, float z, float radiusX, float radiusY, float radiusZ, float angleX, float angleY, float angleZ, float hollow, float weight) {
         float[] quat = XRayBones.quaternion(angleX, angleY, angleZ);
         this.solids
            .add(new XRayBones.Solid(1, this.part, x, y, z, radiusX, radiusY, radiusZ, 0.0F, hollow, weight, this.detail, quat[0], quat[1], quat[2], quat[3]));
      }

      void ellipsoid(float x, float y, float z, float radiusX, float radiusY, float radiusZ, float hollow, float weight) {
         this.ellipsoid(x, y, z, radiusX, radiusY, radiusZ, 0.0F, 0.0F, 0.0F, hollow, weight);
      }

      void chain(float radius, float weight, float... points) {
         for (int index = 0; index + 5 < points.length; index += 3) {
            this.capsule(points[index], points[index + 1], points[index + 2], points[index + 3], points[index + 4], points[index + 5], radius, weight);
         }
      }
   }

   public record Joint(int part, float x, float y, float z, float size, boolean ring) {
   }

   public record Line(int partA, float ax, float ay, float az, int partB, float bx, float by, float bz) {
   }

   public record Solid(
      int kind,
      int part,
      float ax,
      float ay,
      float az,
      float bx,
      float by,
      float bz,
      float r,
      float hollow,
      float weight,
      int detail,
      float qx,
      float qy,
      float qz,
      float qw
   ) {
      void write(float[] target, int offset) {
         target[offset] = this.ax;
         target[offset + 1] = this.ay;
         target[offset + 2] = this.az;
         target[offset + 3] = this.kind;
         target[offset + 4] = this.bx;
         target[offset + 5] = this.by;
         target[offset + 6] = this.bz;
         target[offset + 7] = this.part;
         target[offset + 8] = this.r;
         target[offset + 9] = this.hollow;
         target[offset + 10] = this.weight;
         target[offset + 11] = this.detail;
         target[offset + 12] = this.qx;
         target[offset + 13] = this.qy;
         target[offset + 14] = this.qz;
         target[offset + 15] = this.qw;
      }

      XRayBones.Solid mirrored(int part) {
         return new XRayBones.Solid(
            this.kind,
            part,
            -this.ax,
            this.ay,
            this.az,
            this.kind == 0 ? -this.bx : this.bx,
            this.by,
            this.bz,
            this.r,
            this.hollow,
            this.weight,
            this.detail,
            this.qx,
            -this.qy,
            -this.qz,
            this.qw
         );
      }

      float[] bounds() {
         if (this.kind == 0) {
            return new float[]{
               Math.min(this.ax, this.bx) - this.r,
               Math.min(this.ay, this.by) - this.r,
               Math.min(this.az, this.bz) - this.r,
               Math.max(this.ax, this.bx) + this.r,
               Math.max(this.ay, this.by) + this.r,
               Math.max(this.az, this.bz) + this.r
            };
         } else {
            float[] matrix = XRayBones.rotation(this.qx, this.qy, this.qz, this.qw);
            float[] result = new float[6];

            for (int axis = 0; axis < 3; axis++) {
               float extent = (float)Math.sqrt(
                  XRayBones.sq(matrix[axis * 3] * this.bx) + XRayBones.sq(matrix[axis * 3 + 1] * this.by) + XRayBones.sq(matrix[axis * 3 + 2] * this.bz)
               );
               float center = axis == 0 ? this.ax : (axis == 1 ? this.ay : this.az);
               result[axis] = center - extent;
               result[axis + 3] = center + extent;
            }

            return result;
         }
      }
   }
}
