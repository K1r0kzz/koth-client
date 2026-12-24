package dev.koth.visuals.render.esp;

import dev.koth.visuals.render.ColorUtil;

final class EspGeometry {
   static final float INFLATE = 0.004F;
   private static final double WAVE = 1.9;
   private static final double PERIOD = 52.91103416572283;
   static final float SHADE_UP = 1.0F;
   static final float SHADE_DOWN = 0.74F;
   static final float SHADE_X = 0.86F;
   static final float SHADE_Z = 0.93F;

   private EspGeometry() {
   }

   static float arc(double x, double y, double z) {
      double wave = x * 0.55 + y * 0.8 + z * 0.35;
      return (float)(wave - Math.floor(wave / 52.91103416572283) * 52.91103416572283);
   }

   static void box(
      VertexBatch batch,
      EspFrame frame,
      EspStyle style,
      double minX,
      double minY,
      double minZ,
      double maxX,
      double maxY,
      double maxZ,
      int color,
      float appear,
      float flash
   ) {
      if (!(appear <= 0.001F)) {
         minX -= 0.004F;
         minY -= 0.004F;
         minZ -= 0.004F;
         maxX += 0.004F;
         maxY += 0.004F;
         maxZ += 0.004F;
         float localMinX = (float)(minX - frame.camX);
         float localMinY = (float)(minY - frame.camY);
         float localMinZ = (float)(minZ - frame.camZ);
         float localMaxX = (float)(maxX - frame.camX);
         float localMaxY = (float)(maxY - frame.camY);
         float localMaxZ = (float)(maxZ - frame.camZ);
         int tintedColor = flash > 0.001F ? ColorUtil.lerp(color, color | 16777215, Math.min(1.0F, flash) * 0.55F) : color;
         float easedAppear = easeOut(appear);
         float flashScale = 1.0F + 0.6F * flash;
         float seen = style.seen * flashScale;
         float hidden = style.hidden * flashScale;
         float radius = style.radius * (1.0F + 0.35F * flash);
         float reach = style.reach * (1.0F + 0.5F * flash);
         batch.box(localMinX, localMinY, localMinZ, localMaxX, localMaxY, localMaxZ, style.self * flashScale);
         if (style.style.equals("Corners")) {
            float bracketX = bracket(localMaxX - localMinX, style);
            float bracketY = bracket(localMaxY - localMinY, style);
            float bracketZ = bracket(localMaxZ - localMinZ, style);

            for (int corner = 0; corner < 8; corner++) {
               float cornerX = (corner & 1) == 0 ? localMinX : localMaxX;
               float cornerY = (corner & 2) == 0 ? localMinY : localMaxY;
               float cornerZ = (corner & 4) == 0 ? localMinZ : localMaxZ;
               float offsetX = (corner & 1) == 0 ? bracketX : -bracketX;
               float offsetY = (corner & 2) == 0 ? bracketY : -bracketY;
               float offsetZ = (corner & 4) == 0 ? bracketZ : -bracketZ;
               float wave = arc(cornerX + frame.camX, cornerY + frame.camY, cornerZ + frame.camZ);
               batch.edge(
                  cornerX,
                  cornerY,
                  cornerZ,
                  cornerX + offsetX,
                  cornerY,
                  cornerZ,
                  tintedColor,
                  radius,
                  reach,
                  seen,
                  hidden,
                  wave,
                  wave + Math.abs(offsetX) * 0.55F,
                  true,
                  easedAppear,
                  0.0F
               );
               batch.edge(
                  cornerX, cornerY, cornerZ, cornerX, cornerY + offsetY, cornerZ, tintedColor, radius, reach, seen, hidden, wave, wave + Math.abs(offsetY) * 0.8F, true, easedAppear, 0.0F
               );
               batch.edge(
                  cornerX,
                  cornerY,
                  cornerZ,
                  cornerX,
                  cornerY,
                  cornerZ + offsetZ,
                  tintedColor,
                  radius,
                  reach,
                  seen,
                  hidden,
                  wave,
                  wave + Math.abs(offsetZ) * 0.35F,
                  true,
                  easedAppear,
                  0.0F
               );
               batch.dot(cornerX, cornerY, cornerZ, tintedColor, (radius * 1.5F + 0.6F) * easedAppear, reach * 0.7F * easedAppear, seen * easedAppear, hidden * easedAppear);
            }
         } else {
            edge(batch, frame, localMinX, localMinY, localMinZ, localMaxX, localMinY, localMinZ, tintedColor, style, radius, reach, seen, hidden, easedAppear);
            edge(batch, frame, localMaxX, localMinY, localMinZ, localMaxX, localMinY, localMaxZ, tintedColor, style, radius, reach, seen, hidden, easedAppear);
            edge(batch, frame, localMaxX, localMinY, localMaxZ, localMinX, localMinY, localMaxZ, tintedColor, style, radius, reach, seen, hidden, easedAppear);
            edge(batch, frame, localMinX, localMinY, localMaxZ, localMinX, localMinY, localMinZ, tintedColor, style, radius, reach, seen, hidden, easedAppear);
            edge(batch, frame, localMinX, localMaxY, localMinZ, localMaxX, localMaxY, localMinZ, tintedColor, style, radius, reach, seen, hidden, easedAppear);
            edge(batch, frame, localMaxX, localMaxY, localMinZ, localMaxX, localMaxY, localMaxZ, tintedColor, style, radius, reach, seen, hidden, easedAppear);
            edge(batch, frame, localMaxX, localMaxY, localMaxZ, localMinX, localMaxY, localMaxZ, tintedColor, style, radius, reach, seen, hidden, easedAppear);
            edge(batch, frame, localMinX, localMaxY, localMaxZ, localMinX, localMaxY, localMinZ, tintedColor, style, radius, reach, seen, hidden, easedAppear);
            edge(batch, frame, localMinX, localMinY, localMinZ, localMinX, localMaxY, localMinZ, tintedColor, style, radius, reach, seen, hidden, easedAppear);
            edge(batch, frame, localMaxX, localMinY, localMinZ, localMaxX, localMaxY, localMinZ, tintedColor, style, radius, reach, seen, hidden, easedAppear);
            edge(batch, frame, localMaxX, localMinY, localMaxZ, localMaxX, localMaxY, localMaxZ, tintedColor, style, radius, reach, seen, hidden, easedAppear);
            edge(batch, frame, localMinX, localMinY, localMaxZ, localMinX, localMaxY, localMaxZ, tintedColor, style, radius, reach, seen, hidden, easedAppear);
         }

         float fill = style.fill;
         if (fill > 0.001F) {
            batch.box(localMinX, localMinY, localMinZ, localMaxX, localMaxY, localMaxZ, style.fillSelf * flashScale);
            int faceColor = ColorUtil.withAlpha(tintedColor, Math.min(1.0F, fill) * (ColorUtil.alpha(tintedColor) / 255.0F));
            float fillAlpha = smoothstep(0.3F, 1.0F, appear);
            float fillSeen = style.fillSeen;
            float fillHidden = style.fillHidden;
            float rimWeight = style.rimWeight;
            float width = localMaxX - localMinX;
            float height = localMaxY - localMinY;
            float depth = localMaxZ - localMinZ;
            batch.face(
               localMinX,
               localMinY,
               localMinZ,
               localMaxX,
               localMinY,
               localMinZ,
               localMaxX,
               localMinY,
               localMaxZ,
               localMinX,
               localMinY,
               localMaxZ,
               width,
               depth,
               faceColor,
               style.rim,
               15,
               fillSeen,
               fillHidden,
               fillAlpha,
               flash,
               rimWeight
            );
            batch.face(
               localMinX,
               localMaxY,
               localMinZ,
               localMaxX,
               localMaxY,
               localMinZ,
               localMaxX,
               localMaxY,
               localMaxZ,
               localMinX,
               localMaxY,
               localMaxZ,
               width,
               depth,
               faceColor,
               style.rim,
               15,
               fillSeen,
               fillHidden,
               fillAlpha,
               flash,
               rimWeight
            );
            batch.face(
               localMinX,
               localMinY,
               localMinZ,
               localMaxX,
               localMinY,
               localMinZ,
               localMaxX,
               localMaxY,
               localMinZ,
               localMinX,
               localMaxY,
               localMinZ,
               width,
               height,
               faceColor,
               style.rim,
               15,
               fillSeen,
               fillHidden,
               fillAlpha,
               flash,
               rimWeight
            );
            batch.face(
               localMinX,
               localMinY,
               localMaxZ,
               localMaxX,
               localMinY,
               localMaxZ,
               localMaxX,
               localMaxY,
               localMaxZ,
               localMinX,
               localMaxY,
               localMaxZ,
               width,
               height,
               faceColor,
               style.rim,
               15,
               fillSeen,
               fillHidden,
               fillAlpha,
               flash,
               rimWeight
            );
            batch.face(
               localMinX,
               localMinY,
               localMinZ,
               localMinX,
               localMinY,
               localMaxZ,
               localMinX,
               localMaxY,
               localMaxZ,
               localMinX,
               localMaxY,
               localMinZ,
               depth,
               height,
               faceColor,
               style.rim,
               15,
               fillSeen,
               fillHidden,
               fillAlpha,
               flash,
               rimWeight
            );
            batch.face(
               localMaxX,
               localMinY,
               localMinZ,
               localMaxX,
               localMinY,
               localMaxZ,
               localMaxX,
               localMaxY,
               localMaxZ,
               localMaxX,
               localMaxY,
               localMinZ,
               depth,
               height,
               faceColor,
               style.rim,
               15,
               fillSeen,
               fillHidden,
               fillAlpha,
               flash,
               rimWeight
            );
         }

         batch.noBox();
      }
   }

   private static void edge(
      VertexBatch batch,
      EspFrame frame,
      float localMinX,
      float localMinY,
      float localMinZ,
      float localMaxX,
      float localMaxY,
      float uvZ,
      int color,
      EspStyle style,
      float radius,
      float reach,
      float seen,
      float hidden,
      float appear
   ) {
      float startWave = arc(localMinX + frame.camX, localMinY + frame.camY, localMinZ + frame.camZ);
      float endWave = startWave + (localMaxX - localMinX) * 0.55F + (localMaxY - localMinY) * 0.8F + (uvZ - localMinZ) * 0.35F;
      batch.edge(localMinX, localMinY, localMinZ, localMaxX, localMaxY, uvZ, color, radius, reach, seen, hidden, startWave, endWave, false, appear, style.glint);
   }

   static void tracer(VertexBatch batch, EspFrame frame, EspStyle style, double x, double y, double z, int color, float strength) {
      float scale = Math.max(1.0F, frame.height / 1080.0F);
      batch.tracer(
         (float)(x - frame.camX),
         (float)(y - frame.camY),
         (float)(z - frame.camZ),
         color,
         style.tracerRadius * scale,
         style.tracerStrength * strength,
         style.node * scale
      );
   }

   static void arrow(VertexBatch batch, EspFrame espFrame, EspStyle espStyle, double x, double y, double z, int color, float ring, float strength) {
      float scale = sharp(espFrame);
      batch.arrow(
         (float)(x - espFrame.camX),
         (float)(y - espFrame.camY),
         (float)(z - espFrame.camZ),
         color,
         ring,
         espStyle.arrowSize * scale,
         espStyle.arrowReach * scale,
         espStyle.arrowGlow,
         espStyle.tracerStrength * strength
      );
   }

   static float sharp(EspFrame espFrame) {
      return Math.max(1.0F, espFrame.height / 1080.0F);
   }

   static void filled(
      VertexBatch batch, EspFrame frame, EspStyle style, double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int color, float flash
   ) {
      float localMinX = (float)(minX - 0.004F - frame.camX);
      float localMinY = (float)(minY - 0.004F - frame.camY);
      float localMinZ = (float)(minZ - 0.004F - frame.camZ);
      float localMaxX = (float)(maxX + 0.004F - frame.camX);
      float localMaxY = (float)(maxY + 0.004F - frame.camY);
      float localMaxZ = (float)(maxZ + 0.004F - frame.camZ);
      boolean minXVisible = localMinX > 0.0F;
      boolean maxXVisible = localMaxX < 0.0F;
      boolean minYVisible = localMinY > 0.0F;
      boolean maxYVisible = localMaxY < 0.0F;
      boolean minZVisible = localMinZ > 0.0F;
      boolean maxZVisible = localMaxZ < 0.0F;
      if (minXVisible || maxXVisible || minYVisible || maxYVisible || minZVisible || maxZVisible) {
         batch.noBox();
         int tintedColor = tint(color, style);
         float fillSeen = style.fillSeen;
         float fillHidden = style.fillHidden;
         if (minYVisible) {
            batch.fill(localMinX, localMinY, localMinZ, localMaxX, localMinY, localMinZ, localMaxX, localMinY, localMaxZ, localMinX, localMinY, localMaxZ, tintedColor, 0.74F, fillSeen, fillHidden, flash);
         }

         if (maxYVisible) {
            batch.fill(localMinX, localMaxY, localMinZ, localMaxX, localMaxY, localMinZ, localMaxX, localMaxY, localMaxZ, localMinX, localMaxY, localMaxZ, tintedColor, 1.0F, fillSeen, fillHidden, flash);
         }

         if (minZVisible) {
            batch.fill(localMinX, localMinY, localMinZ, localMaxX, localMinY, localMinZ, localMaxX, localMaxY, localMinZ, localMinX, localMaxY, localMinZ, tintedColor, 0.93F, fillSeen, fillHidden, flash);
         }

         if (maxZVisible) {
            batch.fill(localMinX, localMinY, localMaxZ, localMaxX, localMinY, localMaxZ, localMaxX, localMaxY, localMaxZ, localMinX, localMaxY, localMaxZ, tintedColor, 0.93F, fillSeen, fillHidden, flash);
         }

         if (minXVisible) {
            batch.fill(localMinX, localMinY, localMinZ, localMinX, localMinY, localMaxZ, localMinX, localMaxY, localMaxZ, localMinX, localMaxY, localMinZ, tintedColor, 0.86F, fillSeen, fillHidden, flash);
         }

         if (maxXVisible) {
            batch.fill(localMaxX, localMinY, localMinZ, localMaxX, localMinY, localMaxZ, localMaxX, localMaxY, localMaxZ, localMaxX, localMaxY, localMinZ, tintedColor, 0.86F, fillSeen, fillHidden, flash);
         }

         for (int xSide = 0; xSide < 2; xSide++) {
            boolean xSideVisible = xSide == 0 ? minXVisible : maxXVisible;
            boolean yVisibleOnOuter = xSide == 0 ? minYVisible : maxYVisible;
            float xCoord = xSide == 0 ? localMinX : localMaxX;
            float yCoord = xSide == 0 ? localMinY : localMaxY;

            for (int ySide = 0; ySide < 2; ySide++) {
               boolean ySideVisible = ySide == 0 ? minYVisible : maxYVisible;
               boolean zSideVisible = ySide == 0 ? minZVisible : maxZVisible;
               float innerYCoord = ySide == 0 ? localMinY : localMaxY;
               float zCoord = ySide == 0 ? localMinZ : localMaxZ;
               if (yVisibleOnOuter != zSideVisible) {
                  glow(batch, frame, style, localMinX, yCoord, zCoord, localMaxX, yCoord, zCoord, tintedColor);
               }

               if (xSideVisible != zSideVisible) {
                  glow(batch, frame, style, xCoord, localMinY, zCoord, xCoord, localMaxY, zCoord, tintedColor);
               }

               if (xSideVisible != ySideVisible) {
                  glow(batch, frame, style, xCoord, innerYCoord, localMinZ, xCoord, innerYCoord, localMaxZ, tintedColor);
               }
            }
         }
      }
   }

   static void filledVein(VertexBatch batch, EspFrame frame, EspStyle style, double[] faces, int faceCount, int[] sides, double[] edges, int edgeCount, int color, float flash) {
      batch.noBox();
      int tintedColor = tint(color, style);
      float fillSeen = style.fillSeen;
      float fillHidden = style.fillHidden;
      double camX = frame.camX;
      double camY = frame.camY;
      double camZ = frame.camZ;

      for (int i = 0; i < faceCount; i++) {
         int base = i * 12;
         int packed = sides[i] >> 4;
         int axis = packed & 3;
         boolean positive = (packed & 4) != 0;
         double coord = axis == 0 ? faces[base] - camX : (axis == 1 ? faces[base + 1] - camY : faces[base + 2] - camZ);
         coord += positive ? 0.004F : -0.004F;
         if (positive ? !(coord >= 0.0) : !(coord <= 0.0)) {
            float shade = axis == 1 ? (positive ? 1.0F : 0.74F) : (axis == 0 ? 0.86F : 0.93F);
            float offsetX = axis == 0 ? (positive ? 0.004F : -0.004F) : 0.0F;
            float offsetY = axis == 1 ? (positive ? 0.004F : -0.004F) : 0.0F;
            float offsetZ = axis == 2 ? (positive ? 0.004F : -0.004F) : 0.0F;
            batch.fill(
               (float)(faces[base] - camX) + offsetX,
               (float)(faces[base + 1] - camY) + offsetY,
               (float)(faces[base + 2] - camZ) + offsetZ,
               (float)(faces[base + 3] - camX) + offsetX,
               (float)(faces[base + 4] - camY) + offsetY,
               (float)(faces[base + 5] - camZ) + offsetZ,
               (float)(faces[base + 6] - camX) + offsetX,
               (float)(faces[base + 7] - camY) + offsetY,
               (float)(faces[base + 8] - camZ) + offsetZ,
               (float)(faces[base + 9] - camX) + offsetX,
               (float)(faces[base + 10] - camY) + offsetY,
               (float)(faces[base + 11] - camZ) + offsetZ,
               tintedColor,
               shade,
               fillSeen,
               fillHidden,
               flash
            );
         }
      }

      for (int j = 0; j < edgeCount; j++) {
         int glowBase = j * 6;
         glow(
            batch,
            frame,
            style,
            (float)(edges[glowBase] - camX),
            (float)(edges[glowBase + 1] - camY),
            (float)(edges[glowBase + 2] - camZ),
            (float)(edges[glowBase + 3] - camX),
            (float)(edges[glowBase + 4] - camY),
            (float)(edges[glowBase + 5] - camZ),
            tintedColor
         );
      }
   }

   private static int tint(int color, EspStyle style) {
      return ColorUtil.withAlpha(color, style.fill * (ColorUtil.alpha(color) / 255.0F));
   }

   private static void glow(VertexBatch batch, EspFrame frame, EspStyle style, float xCoord, float posY, float zCoord, float uvX, float uvY, float uvZ, int color) {
      float scale = Math.max(1.0F, frame.height / 1080.0F);
      batch.glow(xCoord, posY, zCoord, uvX, uvY, uvZ, color, style.glowWorld, 0.9F * scale, style.glowMax * scale, style.fillSeen, style.fillHidden, style.glowPeak);
   }

   private static float bracket(float size, EspStyle style) {
      return Math.min(size * style.bracket, 0.4F);
   }

   static float easeOut(float appear) {
      appear = Math.max(0.0F, Math.min(1.0F, appear));
      float inverse = 1.0F - appear;
      return 1.0F - inverse * inverse * inverse;
   }

   static float smoothstep(float lowerEdge, float upperEdge, float input) {
      float progress = Math.max(0.0F, Math.min(1.0F, (input - lowerEdge) / (upperEdge - lowerEdge)));
      return progress * progress * (3.0F - 2.0F * progress);
   }
}
