package dev.koth.module.visual.halo;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

// Geometry ported from KOTH.

public final class HaloMeshBuilder {
   public static final float BASE_HALO_RADIUS = 5.2F;
   private static final float BASE_HALO_WIDTH = 2.6F;
   private static final float FULL_CIRCLE_RADIANS = (float) (Math.PI * 2);
   private static final int NEUTRAL_HIGHLIGHT_COLOR = -2068;
   private static final int DEEP_SHADOW_COLOR = -15922666;
   private static final int WARM_ACCENT_COLOR = -19833;
   private HaloVertexBuffer vertexBuffer;
   private HaloMeshBuilder.HaloCoordinateFrame coordinateFrame;
   private HaloMeshBuilder.HaloSurfaceParameters surfaceParameters;
   private int baseHaloColor;
   private int accentHaloColor;
   private int hueShiftedHaloColor;
   private int warmHaloColor;
   private int shadowHaloColor;
   private float emissiveScale;
   private float haloWidthScale;
   private float flashAmountSquared;
   private float currentWorldX;
   private float currentWorldY;
   private float currentWorldZ;
   private float queuedPointPending;
   private float queuedPointWidth;
   private float queuedPointHeight;
   private float queuedPointDepth;
   private float queuedPointRed;
   private float queuedPointGreen;
   private float queuedPointBlue;
   private int queuedPointPrimaryColor;
   private int queuedPointSecondaryColor;

   public void build(HaloVertexBuffer vertexBuffer, HaloDesign design, HaloCoordinateFrame coordinateFrame,
      HaloSurfaceParameters surfaceParameters) {
      this.vertexBuffer = vertexBuffer;
      this.coordinateFrame = coordinateFrame;
      this.surfaceParameters = surfaceParameters;
      vertexBuffer.clear();
      vertexBuffer.centreX = coordinateFrame.originX;
      vertexBuffer.centreZ = coordinateFrame.originZ;
      if (surfaceParameters.visibility <= 0.002F) {
         return;
      }

      int sourceColor = surfaceParameters.color | 0xFF000000;
      this.baseHaloColor = HaloColorMath.lerp(sourceColor, NEUTRAL_HIGHLIGHT_COLOR, 0.52F);
      this.accentHaloColor = HaloColorMath.lerp(HaloColorMath.saturate(sourceColor, 0.12F), NEUTRAL_HIGHLIGHT_COLOR, 0.12F);
      this.hueShiftedHaloColor = HaloColorMath.lerp(HaloColorMath.hue(sourceColor, 0.075F), NEUTRAL_HIGHLIGHT_COLOR, 0.45F);
      this.warmHaloColor = HaloColorMath.lerp(sourceColor, WARM_ACCENT_COLOR, 0.55F);
      this.shadowHaloColor = HaloColorMath.lerp(DEEP_SHADOW_COLOR, sourceColor, 0.13F);
      this.flashAmountSquared = surfaceParameters.flash * surfaceParameters.flash;
      this.emissiveScale = (0.32F + 0.68F * surfaceParameters.colorIntensity)
         * (1.0F + 0.45F * this.flashAmountSquared);
      this.haloWidthScale = BASE_HALO_WIDTH * (0.42F + 0.7F * surfaceParameters.colorIntensity)
         * (1.0F + 0.25F * this.flashAmountSquared);
      float haloRadius = BASE_HALO_RADIUS * surfaceParameters.scale;

      switch (design) {
         case SERAPH -> buildSeraph(haloRadius);
         case SIGIL -> buildSigil(haloRadius);
         case CROWN -> buildCrown(haloRadius);
         case STARDUST -> buildStardust(haloRadius);
         case ECLIPSE -> buildEclipse(haloRadius);
         case FALLEN -> buildFallen(haloRadius);
      }
   }
   private void buildSeraph(float haloRadius) {
      float animationTime = surfaceParameters.animationTimeSeconds;
      float breathingScale = 0.93F + 0.07F * (float)Math.sin(animationTime * 1.25F);
      float innerRadius = 0.3F * surfaceParameters.scale;
      this.emitRing(haloRadius, 0.0F, 72, (angleRadians, edgeHighlight) -> {
         float shapePulse = angularGaussian(angleRadians, animationTime * 1.05F)
            + 0.55F * angularGaussian(angleRadians, -animationTime * 0.66F + 2.2F)
            + this.flourishFactor(angleRadians)
            + edgeHighlight;
         float huePulse = 0.5F + 0.5F * (float)Math.sin(angleRadians + animationTime * 0.35F);
         int ringColor = HaloColorMath.lerp(baseHaloColor, hueShiftedHaloColor, 0.28F * huePulse);
         this.queuePoint(
            innerRadius * (1.0F + 0.12F * shapePulse),
            haloWidthScale * (1.0F + 0.3F * shapePulse),
            0.95F + 0.45F * shapePulse,
            emissiveScale * 0.62F * breathingScale * (0.9F + 0.6F * shapePulse),
            1.0F,
            0.55F + 0.35F * Math.min(shapePulse, 1.0F),
            ringColor,
            HaloColorMath.lerp(accentHaloColor, hueShiftedHaloColor, 0.3F * huePulse)
         );
      });
   }
   private void buildSigil(float haloRadius) {
      float animationTime = surfaceParameters.animationTimeSeconds;
      float modelScale = surfaceParameters.scale;
      this.emitRing(haloRadius * 0.74F, 0.0F, 64, (angleRadians, edgeHighlight) -> {
         float shapePulse = angularGaussian(angleRadians, -animationTime * 1.4F)
            + this.flourishFactor(angleRadians)
            + edgeHighlight;
         this.queuePoint(
            0.17F * modelScale * (1.0F + 0.2F * shapePulse),
            haloWidthScale * 0.75F * (1.0F + 0.4F * shapePulse),
            0.82F + 0.5F * shapePulse,
            emissiveScale * 0.42F * (0.75F + 0.8F * shapePulse),
            1.0F,
            0.45F + 0.4F * Math.min(shapePulse, 1.0F),
            baseHaloColor,
            accentHaloColor
         );
      });

      float rotationPhase = animationTime * 0.32F;
      for (int orbitIndex = 0; orbitIndex < 4; orbitIndex++) {
         float orbitAngle = orbitIndex * FULL_CIRCLE_RADIANS / 4.0F + rotationPhase;
         float orbitPulse = 0.5F + 0.5F * (float)Math.sin(animationTime * 1.7F - orbitIndex * FULL_CIRCLE_RADIANS / 4.0F);
         float halfArcWidth = 0.56F;
         int orbitParity = orbitIndex % 2;
         this.emitSurfaceArc(haloRadius, 0.0F, orbitAngle - halfArcWidth, orbitAngle + halfArcWidth,
            (angleRadians, progress) -> {
               float edgeProgress = Math.min(progress, 1.0F - progress);
               float edgeBlend = 0.45F + 0.55F * smooth(0.0F, 0.2F, edgeProgress);
               float detailPulse = this.flourishFactor(angleRadians)
                  + 0.6F * angularGaussian(angleRadians, orbitAngle + (orbitPulse - 0.5F) * 0.6F) * orbitPulse;
               this.queuePoint(
                  0.27F * modelScale * edgeBlend * (1.0F + 0.15F * detailPulse),
                  haloWidthScale * (1.0F + 0.35F * detailPulse),
                  (0.88F + 0.32F * orbitPulse + 0.4F * detailPulse) * (0.75F + 0.25F * edgeBlend),
                  emissiveScale * 0.6F * (0.8F + 0.45F * orbitPulse + 0.6F * detailPulse),
                  1.0F,
                  0.5F + 0.3F * orbitPulse,
                  HaloColorMath.lerp(baseHaloColor, hueShiftedHaloColor, 0.18F * orbitParity),
                  accentHaloColor
               );
            });

         float billboardAngle = orbitAngle + (float)(Math.PI / 4.0);
         float billboardPulse = (float)Math.pow(
            0.5 + 0.5 * Math.sin(animationTime * 2.2F - orbitIndex * FULL_CIRCLE_RADIANS / 4.0F - (float)(Math.PI / 4.0)),
            4.0
         );
         float visibility = this.visibleArcFactor(billboardAngle + coordinateFrame.phaseRadians);
         if (visibility > 0.01F) {
            this.emitBillboard(
               haloRadius,
               0.0F,
               billboardAngle,
               0.3F * modelScale * (0.8F + 0.4F * billboardPulse),
               haloWidthScale * 0.8F * (1.0F + billboardPulse),
               (1.0F + 0.8F * billboardPulse) * visibility,
               emissiveScale * 0.7F * (0.6F + billboardPulse) * visibility,
               0.75F + 0.25F * billboardPulse,
               baseHaloColor,
               accentHaloColor,
               0.35F + 0.55F * billboardPulse
            );
         }
      }
   }
   private void buildCrown(float haloRadius) {
      float animationTime = surfaceParameters.animationTimeSeconds;
      float modelScale = surfaceParameters.scale;
      this.emitRing(haloRadius, 0.0F, 72, (angleRadians, edgeHighlight) -> {
         float pulse = cosinePulse(angleRadians, animationTime);
         float shapePulse = 0.6F * pulse + this.flourishFactor(angleRadians) + edgeHighlight;
         this.queuePoint(
            0.28F * modelScale * (1.0F + 0.12F * shapePulse),
            haloWidthScale * (1.0F + 0.4F * shapePulse),
            0.92F + 0.5F * shapePulse,
            emissiveScale * 0.55F * (0.85F + 0.8F * shapePulse),
            1.0F,
            0.5F + 0.35F * Math.min(shapePulse, 1.0F),
            baseHaloColor,
            accentHaloColor
         );
      });

      int crownPointCount = 10;
      for (int pointIndex = 0; pointIndex < crownPointCount; pointIndex++) {
         float angle = pointIndex * FULL_CIRCLE_RADIANS / crownPointCount;
         float visibility = this.visibleArcFactor(angle + coordinateFrame.phaseRadians);
         if (visibility <= 0.01F) {
            continue;
         }

         boolean tallPoint = pointIndex % 2 == 0;
         float pointHeight = (tallPoint ? 2.6F : 1.55F) * modelScale * smooth(0.0F, 1.0F, visibility);
         float pulse = cosinePulse(angle, animationTime);
         float radialDepth = (0.85F + 0.6F * pulse + this.flourishFactor(angle)) * visibility;
         if (!vertexBuffer.beginPiece(0, false, 0.0F)) {
            return;
         }

         for (int layerIndex = 0; layerIndex <= 4; layerIndex++) {
            float layerProgress = layerIndex / 4.0F;
            float layerRadius = haloRadius + 0.25F * modelScale * layerProgress * layerProgress;
            float layerDepth = radialDepth * (1.0F - 0.35F * layerProgress)
               + 0.5F * pulse * (float)Math.exp(-(layerProgress - 0.85F) * (layerProgress - 0.85F) / 0.04F) * visibility;
            this.setPolarPosition(layerRadius, pointHeight * layerProgress, angle + coordinateFrame.phaseRadians);
            this.appendHaloVertex(
               0.3F * modelScale * (1.0F - 0.9F * (float)Math.pow(layerProgress, 0.9F)),
               haloWidthScale * 0.75F * (0.7F + 0.5F * pulse),
               layerDepth,
               emissiveScale * 0.7F * layerDepth,
               1.0F,
               0.55F + 0.35F * pulse,
               HaloColorMath.lerp(baseHaloColor, hueShiftedHaloColor, 0.25F * layerProgress),
               accentHaloColor
            );
         }
         vertexBuffer.endPiece();

         if (tallPoint) {
            this.emitBillboard(
               haloRadius + 0.25F * modelScale,
               pointHeight + 0.15F * modelScale,
               angle,
               0.15F * modelScale * (0.7F + 0.6F * pulse),
               haloWidthScale * 0.45F,
               (0.6F + 0.8F * pulse) * visibility,
               emissiveScale * 0.45F * (0.4F + pulse) * visibility,
               0.6F,
               baseHaloColor,
               accentHaloColor,
               0.15F + 0.6F * pulse
            );
         }
      }
   }
   private void buildStardust(float haloRadius) {
      float animationTime = surfaceParameters.animationTimeSeconds;
      float modelScale = surfaceParameters.scale;
      this.emitRing(haloRadius, 0.0F, 64, (angleRadians, edgeHighlight) -> {
         float shapePulse = 0.5F * angularGaussian(angleRadians, animationTime * 0.5F)
            + this.flourishFactor(angleRadians)
            + edgeHighlight;
         this.queuePoint(
            0.12F * modelScale * (1.0F + 0.3F * shapePulse),
            haloWidthScale * 0.8F * (1.0F + 0.4F * shapePulse),
            0.55F + 0.45F * shapePulse,
            emissiveScale * 0.34F * (0.8F + 0.8F * shapePulse),
            0.8F,
            0.4F + 0.3F * Math.min(shapePulse, 1.0F),
            baseHaloColor,
            accentHaloColor
         );
      });

      for (int particleIndex = 0; particleIndex < 26; particleIndex++) {
         float particleAngle = deterministicNoise(particleIndex, 1) * FULL_CIRCLE_RADIANS
            + animationTime * (0.16F + 0.3F * deterministicNoise(particleIndex, 2))
            + coordinateFrame.phaseRadians;
         float visibility = this.visibleArcFactor(particleAngle);
         if (visibility <= 0.01F) {
            continue;
         }

         float particleRadius = haloRadius * (0.88F + 0.24F * deterministicNoise(particleIndex, 3));
         float particleHeight = (deterministicNoise(particleIndex, 4) - 0.5F) * 1.5F * modelScale;
         float pulse = (float)Math.pow(
            0.5 + 0.5 * Math.sin(animationTime * (1.1F + 2.4F * deterministicNoise(particleIndex, 5))
               + deterministicNoise(particleIndex, 6) * FULL_CIRCLE_RADIANS),
            3.0
         );
         boolean featuredParticle = particleIndex % 6 == 0;
         float particleSize = (0.15F + 0.22F * deterministicNoise(particleIndex, 7)) * modelScale
            * (featuredParticle ? 1.35F : 1.0F);
         float particleOpacity = (0.55F + 0.85F * pulse + (featuredParticle ? 0.35F : 0.0F)
            + this.flourishFactor(particleAngle)) * visibility;
         int particleColor = HaloColorMath.lerp(baseHaloColor,
            deterministicNoise(particleIndex, 8) > 0.5F ? hueShiftedHaloColor : NEUTRAL_HIGHLIGHT_COLOR, 0.35F);
         float localAngle = particleAngle - coordinateFrame.phaseRadians;
         float width = particleSize * (0.75F + 0.45F * pulse);
         float height = haloWidthScale * 0.55F * (0.7F + 0.6F * pulse);
         float emissive = emissiveScale * 0.45F * particleOpacity;
         float red = featuredParticle ? 0.25F + 0.75F * pulse : 0.3F * pulse;
         this.emitBillboard(particleRadius, particleHeight, localAngle,
            width, height, particleOpacity, emissive, 0.8F, particleColor, accentHaloColor, red);
      }
   }
   private void buildEclipse(float haloRadius) {
      float animationTime = surfaceParameters.animationTimeSeconds;
      float modelScale = surfaceParameters.scale;
      float ringHeight = 0.12F * modelScale;

      this.emitRing(haloRadius - 0.44F * modelScale, ringHeight, 64, (angleRadians, edgeHighlight) -> {
         float twinLobePulse = 0.6F * (angularGaussian(angleRadians, animationTime * 0.4F + 1.2F)
            + angularGaussian(angleRadians, animationTime * 0.4F + 1.2F + (float)Math.PI))
            + this.flourishFactor(angleRadians)
            + edgeHighlight;
         this.queuePoint(
            0.07F * modelScale,
            haloWidthScale * 0.6F * (1.0F + 0.4F * twinLobePulse),
            0.6F + 0.6F * twinLobePulse,
            emissiveScale * 0.3F * (0.7F + twinLobePulse),
            0.9F,
            0.5F,
            baseHaloColor,
            accentHaloColor
         );
      });

      this.emitRing(haloRadius, 0.0F, 64, (angleRadians, edgeHighlight) -> {
         float flourishPulse = this.flourishFactor(angleRadians) + edgeHighlight;
         this.queuePoint(
            0.5F * modelScale,
            haloWidthScale * 0.5F,
            1.0F,
            emissiveScale * 0.12F * flourishPulse,
            1.0F,
            0.0F,
            HaloColorMath.lerp(shadowHaloColor, baseHaloColor, 0.12F * flourishPulse),
            accentHaloColor
         );
      });

      this.emitRing(haloRadius + 0.44F * modelScale, ringHeight, 72, (angleRadians, edgeHighlight) -> {
         float twinLobePulse = angularGaussian(angleRadians, animationTime * 0.4F + 1.2F)
            + angularGaussian(angleRadians, animationTime * 0.4F + 1.2F + (float)Math.PI)
            + this.flourishFactor(angleRadians)
            + edgeHighlight;
         this.queuePoint(
            0.11F * modelScale * (1.0F + 0.25F * twinLobePulse),
            haloWidthScale * 1.25F * (1.0F + 0.6F * twinLobePulse),
            0.9F + 0.8F * twinLobePulse,
            emissiveScale * 0.8F * (0.75F + 1.1F * twinLobePulse),
            1.0F,
            0.6F + 0.3F * Math.min(twinLobePulse, 1.0F),
            HaloColorMath.lerp(baseHaloColor, NEUTRAL_HIGHLIGHT_COLOR, 0.2F),
            accentHaloColor
         );
      });
   }
   private void buildFallen(float haloRadius) {
      float animationTime = surfaceParameters.animationTimeSeconds;
      float modelScale = surfaceParameters.scale;

      for (int archIndex = 0; archIndex < 3; archIndex++) {
         float archPulse = 0.5F + 0.5F * (float)Math.sin(animationTime * 0.75F + archIndex * 2.09F);
         float archHeight = 0.4F * modelScale * archPulse;
         float verticalOffset = (0.18F * (float)Math.sin(animationTime * 0.6F + archIndex * 1.7F) - 0.12F) * modelScale;
         float archBend = 0.08F * (float)Math.sin(animationTime * 0.5F + archIndex * 2.6F);
         float startAngle = archIndex * FULL_CIRCLE_RADIANS / 3.0F + 0.1F;
         float endAngle = (archIndex + 1) * FULL_CIRCLE_RADIANS / 3.0F - 0.1F;
         float archCenterAngle = (startAngle + endAngle) / 2.0F;
         this.emitClippedSurfaceArc(haloRadius + archHeight, verticalOffset, startAngle, endAngle, 22,
            (angleRadians, progress) -> {
               float edgeProgress = Math.min(progress, 1.0F - progress);
               float archEdgeFade = 1.0F - smooth(0.0F, 0.12F, edgeProgress);
               float flourishPulse = this.flourishFactor(angleRadians)
                  + 0.35F * angularGaussian(angleRadians, archCenterAngle + 0.6F * (float)Math.sin(animationTime * 0.4F));
               int archColor = HaloColorMath.lerp(baseHaloColor,
                  HaloColorMath.lerp(warmHaloColor, NEUTRAL_HIGHLIGHT_COLOR, 0.3F), archEdgeFade);
               this.queuePoint(
                  0.3F * modelScale * (0.75F + 0.25F * smooth(0.0F, 0.06F, edgeProgress)),
                  haloWidthScale * (1.0F + 0.35F * archEdgeFade + 0.3F * flourishPulse),
                  0.88F + 0.42F * archEdgeFade + 0.4F * flourishPulse,
                  emissiveScale * 0.55F * (0.8F + 0.7F * archEdgeFade + 0.6F * flourishPulse),
                  1.0F,
                  0.35F + 0.3F * archEdgeFade,
                  archColor,
                  HaloColorMath.lerp(accentHaloColor, warmHaloColor, 0.6F * archEdgeFade)
               );
            },
            (angleRadians, progress) -> archBend * (progress - 0.5F) * 2.0F * modelScale);
      }

      for (int orbitIndex = 0; orbitIndex < 3; orbitIndex++) {
         float orbitAngle = orbitIndex * FULL_CIRCLE_RADIANS / 3.0F;
         float visibility = this.visibleArcFactor(orbitAngle + coordinateFrame.phaseRadians);
         for (int streamIndex = 0; streamIndex < 2; streamIndex++) {
            float progress = fractionalPart(animationTime / 1.8F + streamIndex * 0.5F + orbitIndex * 0.23F);
            float streamOpacity = smooth(0.0F, 0.12F, progress) * (float)Math.pow(1.0F - progress, 1.5) * visibility;
            if (streamOpacity <= 0.01F) {
               continue;
            }

            float streamWobble = (float)Math.sin(progress * 5.0F + orbitIndex + streamIndex * 2) * 0.35F * modelScale;
            this.emitBillboard(
               haloRadius + 0.3F * modelScale * progress,
               (0.2F + 1.5F * progress) * modelScale,
               orbitAngle + streamWobble / haloRadius,
               0.13F * modelScale * (1.0F - 0.6F * progress),
               haloWidthScale * 0.35F,
               0.95F * streamOpacity,
               emissiveScale * 0.4F * streamOpacity,
               0.7F,
               HaloColorMath.lerp(warmHaloColor, NEUTRAL_HIGHLIGHT_COLOR, 0.35F),
               warmHaloColor,
               0.15F * streamOpacity
            );
         }
      }
   }
   private void emitRing(float radius, float height, int segmentCount, HaloRingSampleConsumer sampleConsumer) {
      float visibility = easeOutCubic(surfaceParameters.visibility);
      if (visibility >= 0.999F) {
         if (vertexBuffer.beginPiece(0, true, 0.0F)) {
            for (int segmentIndex = 0; segmentIndex < segmentCount; segmentIndex++) {
               float angle = segmentIndex * FULL_CIRCLE_RADIANS / segmentCount;
               this.setPolarPosition(radius, height, angle);
               sampleConsumer.accept(angle - coordinateFrame.phaseRadians, 0.0F);
               this.flushQueuedPoint();
            }
            vertexBuffer.endPiece();
         }
         return;
      }

      float visibleHalfAngle = (float)Math.PI * visibility;
      int visibleSegmentCount = Math.max(2, Math.round(segmentCount * visibility) + 1);
      if (vertexBuffer.beginPiece(0, false, 0.0F)) {
         for (int sampleIndex = 0; sampleIndex <= visibleSegmentCount; sampleIndex++) {
            float progress = (float)sampleIndex / visibleSegmentCount;
            float angle = (float)Math.PI - visibleHalfAngle + 2.0F * visibleHalfAngle * progress;
            float distanceToVisibleEdge = Math.min(progress, 1.0F - progress) * 2.0F * visibleHalfAngle;
            float edgeHighlight = 1.4F * (float)Math.exp(-distanceToVisibleEdge * distanceToVisibleEdge / 0.05F);
            this.setPolarPosition(radius, height, angle);
            sampleConsumer.accept(angle - coordinateFrame.phaseRadians, edgeHighlight);
            this.flushQueuedPoint();
         }
         vertexBuffer.endPiece();
      }
   }

   private void emitSurfaceArc(float radius, float verticalOffset, float startAngle, float endAngle, HaloSurfaceSampleConsumer sampleConsumer) {
      this.emitClippedSurfaceArc(radius, verticalOffset, startAngle, endAngle, 14, sampleConsumer, null);
   }

   private void emitClippedSurfaceArc(float radius, float verticalOffset, float startAngle, float endAngle, int segmentCount, HaloSurfaceSampleConsumer sampleConsumer, HaloRadialOffsetSampler radialOffsetSampler) {
      float phaseRadians = coordinateFrame.phaseRadians;
      if (!vertexBuffer.beginPiece(0, false, 0.0F)) {
         return;
      }

      boolean stripHasVertices = false;
      for (int sampleIndex = 0; sampleIndex <= segmentCount; sampleIndex++) {
         float progress = (float)sampleIndex / segmentCount;
         float angle = startAngle + (endAngle - startAngle) * progress;
         float visibility = this.visibleArcFactor(angle + phaseRadians);
         if (visibility <= 0.02F) {
            if (stripHasVertices) {
               vertexBuffer.endPiece();
               if (!vertexBuffer.beginPiece(0, false, 0.0F)) {
                  return;
               }
               stripHasVertices = false;
            }
            continue;
         }

         float sampledOffset = radialOffsetSampler == null ? 0.0F : radialOffsetSampler.sampleOffset(angle, progress);
         this.setPolarPosition(radius, verticalOffset + sampledOffset, angle + phaseRadians);
         sampleConsumer.accept(angle, progress);
         this.scaleQueuedPoint(visibility);
         this.flushQueuedPoint();
         stripHasVertices = true;
      }

      vertexBuffer.endPiece();
   }

   private void emitBillboard(float radius, float verticalOffset, float angleRadians, float width, float height, float depth, float red, float green, int primaryColor, int secondaryColor, float opacity) {
      if (!vertexBuffer.beginPiece(1, false, Math.clamp(opacity, 0.0F, 1.0F))) {
         return;
      }

      this.setPolarPosition(radius, verticalOffset, angleRadians + coordinateFrame.phaseRadians);
      this.appendHaloVertex(width, height, depth, red, green, 0.75F, primaryColor, secondaryColor);
      vertexBuffer.endPiece();
   }

   private void setPolarPosition(float radius, float height, float angleRadians) {
      float cosine = (float)Math.cos(angleRadians);
      float sine = (float)Math.sin(angleRadians);
      float axisX = radius * cosine;
      float axisZ = radius * sine;
      float scale = coordinateFrame.modelScale;
      currentWorldX = coordinateFrame.originX
         + (axisX * coordinateFrame.basisXx + height * coordinateFrame.basisYx + axisZ * coordinateFrame.basisZx) * scale;
      currentWorldY = coordinateFrame.originY
         + (axisX * coordinateFrame.basisXy + height * coordinateFrame.basisYy + axisZ * coordinateFrame.basisZy) * scale;
      currentWorldZ = coordinateFrame.originZ
         + (axisX * coordinateFrame.basisXz + height * coordinateFrame.basisYz + axisZ * coordinateFrame.basisZz) * scale;
   }

   private void queuePoint(float width, float height, float depth, float red, float green, float blue, int primaryColor, int secondaryColor) {
      queuedPointWidth = width;
      queuedPointHeight = height;
      queuedPointDepth = depth;
      queuedPointRed = red;
      queuedPointGreen = green;
      queuedPointBlue = blue;
      queuedPointPrimaryColor = primaryColor;
      queuedPointSecondaryColor = secondaryColor;
      queuedPointPending = 1.0F;
   }

   private void scaleQueuedPoint(float visibility) {
      queuedPointDepth *= visibility;
      queuedPointRed *= visibility;
      queuedPointWidth *= 0.4F + 0.6F * visibility;
   }

   private void flushQueuedPoint() {
      if (queuedPointPending <= 0.0F) {
         return;
      }

      queuedPointPending = 0.0F;
      this.appendHaloVertex(queuedPointWidth, queuedPointHeight, queuedPointDepth, queuedPointRed,
         queuedPointGreen, queuedPointBlue, queuedPointPrimaryColor, queuedPointSecondaryColor);
   }

   private void appendHaloVertex(float width, float height, float depth, float red, float green, float blue,
      int primaryColor, int secondaryColor) {
      float modelScale = coordinateFrame.modelScale;
      float flash = flashAmountSquared;
      vertexBuffer.addVertex(currentWorldX, currentWorldY, currentWorldZ,
         width * modelScale, height * modelScale, depth * (1.0F + 0.2F * flash),
         red, green, Math.min(1.0F, blue + 0.25F * flash), primaryColor, secondaryColor);
   }
   private float visibleArcFactor(float angleRadians) {
      float easedVisibility = easeOutCubic(surfaceParameters.visibility);
      if (easedVisibility >= 0.999F) {
         return 1.0F;
      }

      float distanceFromBack = Math.abs(wrap(angleRadians - (float)Math.PI));
      float visibleHalfAngle = (float)Math.PI * easedVisibility;
      return 1.0F - smooth(visibleHalfAngle - 0.05F, visibleHalfAngle + 0.2F, distanceFromBack);
   }

   private float flourishFactor(float angleRadians) {
      float flourish = surfaceParameters.flourish;
      if (flourish <= 0.001F) {
         return 0.0F;
      }

      float peakOffset = (1.0F - flourish) * (float)Math.PI * 1.15F;
      float angleFromPeak = Math.abs(wrap(angleRadians + coordinateFrame.phaseRadians - (float)Math.PI));
      float distanceFromPeak = angleFromPeak - peakOffset;
      return 1.6F * flourish * (float)Math.exp(-distanceFromPeak * distanceFromPeak / 0.06F);
   }

   private static float angularGaussian(float angleRadians, float peakRadians) {
      float wrappedDistance = wrap(angleRadians - peakRadians);
      return (float)Math.exp(-wrappedDistance * wrappedDistance / 0.09F);
   }

   private static float cosinePulse(float angleRadians, float animationTime) {
      return (float)Math.pow(0.5 + 0.5 * Math.cos(angleRadians - animationTime * 1.6F), 5.0);
   }

   private static float easeOutCubic(float value) {
      float clampedValue = Math.clamp(value, 0.0F, 1.0F);
      float remaining = 1.0F - clampedValue;
      return 1.0F - remaining * remaining * remaining;
   }

   public static float wrap(float angleRadians) {
      float wrapped = (angleRadians + (float)Math.PI) % FULL_CIRCLE_RADIANS;
      if (wrapped < 0.0F) {
         wrapped += FULL_CIRCLE_RADIANS;
      }
      return wrapped - (float)Math.PI;
   }

   public static float smooth(float edgeStart, float edgeEnd, float value) {
      float amount = Math.clamp((value - edgeStart) / (edgeEnd - edgeStart), 0.0F, 1.0F);
      return amount * amount * (3.0F - 2.0F * amount);
   }

   private static float fractionalPart(float value) {
      return value - (float)Math.floor(value);
   }

   private static float deterministicNoise(int seed, int channel) {
      int hash = seed * 668265261 + channel * 374761393;
      hash ^= hash >>> 15;
      hash *= 739982445;
      hash ^= hash >>> 12;
      hash *= 695872825;
      hash ^= hash >>> 15;
      return (hash & 65535) / 65535.0F;
   }

   public static final class HaloColorMath {
      private HaloColorMath() {
      }

      public static int lerp(int startArgb, int endArgb, float amount) {
         float clampedAmount = Math.clamp(amount, 0.0F, 1.0F);
         int alpha = Math.round((startArgb >>> 24 & 0xFF) + ((endArgb >>> 24 & 0xFF) - (startArgb >>> 24 & 0xFF)) * clampedAmount);
         int red = Math.round((startArgb >>> 16 & 0xFF) + ((endArgb >>> 16 & 0xFF) - (startArgb >>> 16 & 0xFF)) * clampedAmount);
         int green = Math.round((startArgb >>> 8 & 0xFF) + ((endArgb >>> 8 & 0xFF) - (startArgb >>> 8 & 0xFF)) * clampedAmount);
         int blue = Math.round((startArgb & 0xFF) + ((endArgb & 0xFF) - (startArgb & 0xFF)) * clampedAmount);
         return alpha << 24 | red << 16 | green << 8 | blue;
      }

      public static int hue(int argb, float hueOffset) {
         float[] hsv = hsv(argb);
         float hue = (hsv[0] + hueOffset % 1.0F + 1.0F) % 1.0F;
         return rgb(argb >>> 24, hue, hsv[1], hsv[2]);
      }

      public static int saturate(int argb, float saturationIncrease) {
         float[] hsv = hsv(argb);
         float saturation = Math.clamp(hsv[1] + saturationIncrease, 0.0F, 1.0F);
         return rgb(argb >>> 24, hsv[0], saturation, hsv[2]);
      }

      public static float[] hsv(int argb) {
         float red = (argb >>> 16 & 0xFF) / 255.0F;
         float green = (argb >>> 8 & 0xFF) / 255.0F;
         float blue = (argb & 0xFF) / 255.0F;
         float maximum = Math.max(red, Math.max(green, blue));
         float minimum = Math.min(red, Math.min(green, blue));
         float chroma = maximum - minimum;
         float hue = 0.0F;

         if (chroma > 1.0E-5F) {
            if (maximum == red) {
               hue = (green - blue) / chroma % 6.0F;
            } else if (maximum == green) {
               hue = (blue - red) / chroma + 2.0F;
            } else {
               hue = (red - green) / chroma + 4.0F;
            }
            hue /= 6.0F;
            if (hue < 0.0F) {
               hue++;
            }
         }

         float saturation = maximum <= 0.0F ? 0.0F : chroma / maximum;
         return new float[] {hue, saturation, maximum};
      }

      public static int rgb(int alphaByte, float hue, float saturation, float value) {
         float chroma = value * saturation;
         float hueSector = hue * 6.0F;
         float secondary = chroma * (1.0F - Math.abs(hueSector % 2.0F - 1.0F));
         float red;
         float green;
         float blue;
         if (hueSector < 1.0F) {
            red = chroma;
            green = secondary;
            blue = 0.0F;
         } else if (hueSector < 2.0F) {
            red = secondary;
            green = chroma;
            blue = 0.0F;
         } else if (hueSector < 3.0F) {
            red = 0.0F;
            green = chroma;
            blue = secondary;
         } else if (hueSector < 4.0F) {
            red = 0.0F;
            green = secondary;
            blue = chroma;
         } else if (hueSector < 5.0F) {
            red = secondary;
            green = 0.0F;
            blue = chroma;
         } else {
            red = chroma;
            green = 0.0F;
            blue = secondary;
         }

         float brightnessOffset = value - chroma;
         return (alphaByte & 0xFF) << 24
            | Math.round((red + brightnessOffset) * 255.0F) << 16
            | Math.round((green + brightnessOffset) * 255.0F) << 8
            | Math.round((blue + brightnessOffset) * 255.0F);
      }
   }
   public static final class HaloCoordinateFrame {
      public float originX;
      public float originY;
      public float originZ;
      public float basisXx = 1.0F;
      public float basisXy;
      public float basisXz;
      public float basisZx;
      public float basisZy;
      public float basisZz = 1.0F;
      public float basisYx;
      public float basisYy = 1.0F;
      public float basisYz;
      public float modelScale = 1.0F;
      public float phaseRadians;

      public void basis(float basisXx, float basisXy, float basisXz, float basisYx, float basisYy, float basisYz,
         float basisZx, float basisZy, float basisZz) {
         this.basisXx = basisXx;
         this.basisXy = basisXy;
         this.basisXz = basisXz;
         this.basisYx = basisYx;
         this.basisYy = basisYy;
         this.basisYz = basisYz;
         this.basisZx = basisZx;
         this.basisZy = basisZy;
         this.basisZz = basisZz;
      }
   }

   private interface HaloRadialOffsetSampler {
      float sampleOffset(float angleRadians, float progress);
   }

   private interface HaloRingSampleConsumer {
      void accept(float angleRadians, float progress);
   }

   public static final class HaloSurfaceParameters {
      public int color = -4222985;
      public float colorIntensity = 0.7F;
      public float scale = 1.0F;
      public float animationTimeSeconds;
      public float visibility = 1.0F;
      public float flash;
      public float flourish;
   }

   private interface HaloSurfaceSampleConsumer {
      void accept(float angleRadians, float progress);
   }
}
