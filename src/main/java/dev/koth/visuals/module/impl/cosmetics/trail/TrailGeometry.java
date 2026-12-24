package dev.koth.visuals.module.impl.cosmetics.trail;

import java.util.Arrays;

final class TrailGeometry {
   static final int LINE = 0;
   static final int BAND = 1;
   static final int MOTE = 2;
   static final int ORB = 3;
   static final int FLOATS = 20;
   static final float LINE_RADIUS = 0.03F;
   static final float GLOW_REACH = 0.3F;
   static final float PATH_WIDTH = 0.5F;
   static final float PATH_LINE = 0.024F;
   static final float PATH_LIFT = 0.02F;
   static final float HELIX_RADIUS = 0.12F;
   static final float HELIX_PITCH = 1.35F;
   static final float HEAD_FADE = 0.3F;
   private static final int MAX_CONTROLS = 2050;
   private static final int MAX_SAMPLES = 12300;
   private final float[] px = new float[2050];
   private final float[] py = new float[2050];
   private final float[] pz = new float[2050];
   private final float[] pAge = new float[2050];
   private final float[] pOdo = new float[2050];
   private final float[] cx = new float[12300];
   private final float[] cy = new float[12300];
   private final float[] cz = new float[12300];
   private final float[] cAge = new float[12300];
   private final float[] cOdo = new float[12300];
   private final float[] cArc = new float[12300];
   private final float[] tx = new float[12300];
   private final float[] ty = new float[12300];
   private final float[] tz = new float[12300];
   private int samples;
   private final float[] lx = new float[12300];
   private final float[] ly = new float[12300];
   private final float[] lz = new float[12300];
   private final float[] radius = new float[12300];
   private final float[] reach = new float[12300];
   private final float[] shade = new float[12300];
   private final float[] sideX = new float[12300];
   private final float[] sideZ = new float[12300];
   private final float[] v = new float[20];

   int path(TrailPath path, double clock, TrailGeometry.Particle settings, TrailGeometry.VertexSink emitter) {
      if (settings.style != TrailStyle.STARDUST && path.hasHead() && path.count() != 0) {
         int count = 0;
         int pointCount = path.count();
         int runStart = 0;

         for (int pointIndex = 1; pointIndex <= pointCount; pointIndex++) {
            if (pointIndex == pointCount || path.runStart(pointIndex)) {
               count += this.run(path, runStart, pointIndex, pointIndex == pointCount, clock, settings, emitter);
               runStart = pointIndex;
            }
         }

         return count;
      } else {
         return 0;
      }
   }

   private int run(TrailPath path, int start, int end, boolean includeHead, double clock, TrailGeometry.Particle settings, TrailGeometry.VertexSink emitter) {
      int first = start;
      int cursor = start + 1;

      while (cursor < end && clock - path.time(cursor) >= settings.life) {
         first = cursor++;
      }

      cursor = 0;

      for (int pointIndex = first; pointIndex < end && cursor < 2049; pointIndex++) {
         cursor = this.control(cursor, path.x(pointIndex), path.y(pointIndex), path.z(pointIndex), (float)((clock - path.time(pointIndex)) / settings.life), (float)path.odo(pointIndex), settings);
      }

      if (includeHead) {
         int lastIndex = end - 1;
         double dx = path.headX() - path.x(lastIndex);
         double dy = path.headY() - path.y(lastIndex);
         double dz = path.headZ() - path.z(lastIndex);
         if (dx * dx + dy * dy + dz * dz > 1.0E-6) {
            cursor = this.control(cursor, path.headX(), path.headY(), path.headZ(), (float)((clock - path.headTime()) / settings.life), (float)path.headOdo(), settings);
         }
      }

      if (cursor >= 2 && !(this.pAge[cursor - 1] >= 1.0F)) {
         this.curve(cursor, settings);
         this.tangents();

         return switch (settings.style) {
            case LINE -> this.line(settings, emitter);
            case PATH -> this.band(settings, emitter);
            case HELIX -> this.helix(settings, emitter);
            case STARDUST -> 0;
         };
      } else {
         return 0;
      }
   }

   private int control(int index, double x, double y, double z, float age, float odo, TrailGeometry.Particle settings) {
      this.px[index] = (float)(x - settings.camX);
      this.py[index] = (float)(y - settings.camY);
      this.pz[index] = (float)(z - settings.camZ);
      this.pAge[index] = Math.min(age, 1.0F);
      this.pOdo[index] = odo;
      return index + 1;
   }

   private void curve(int controlCount, TrailGeometry.Particle settings) {
      int sampleCount = 0;

      for (int j = 0; j < controlCount - 1 && sampleCount < 12292; j++) {
         int previous = j - 1;
         int afterNext = j + 2;
         float curveP0y = previous >= 0 ? this.px[previous] : 2.0F * this.px[j] - this.px[j + 1];
         float p0y = previous >= 0 ? this.py[previous] : 2.0F * this.py[j] - this.py[j + 1];
         float p0z = previous >= 0 ? this.pz[previous] : 2.0F * this.pz[j] - this.pz[j + 1];
         float curveP3y = afterNext < controlCount ? this.px[afterNext] : 2.0F * this.px[j + 1] - this.px[j];
         float p3y = afterNext < controlCount ? this.py[afterNext] : 2.0F * this.py[j + 1] - this.py[j];
         float p3z = afterNext < controlCount ? this.pz[afterNext] : 2.0F * this.pz[j + 1] - this.pz[j];
         float curveP1y = this.px[j];
         float p1y = this.py[j];
         float p1z = this.pz[j];
         float curveP2y = this.px[j + 1];
         float p2y = this.py[j + 1];
         float p2z = this.pz[j + 1];
         float bendAngle = angle(curveP1y - curveP0y, p1y - p0y, p1z - p0z, curveP2y - curveP1y, p2y - p1y, p2z - p1z)
            + angle(curveP2y - curveP1y, p2y - p1y, p2z - p1z, curveP3y - curveP2y, p3y - p2y, p3z - p2z);
         int steps = Math.clamp((long)((int)Math.ceil(bendAngle / 0.06F)), 1, 6);
         if (settings.style == TrailStyle.HELIX) {
            float twist = Math.abs(this.pOdo[j + 1] - this.pOdo[j]) * (float) (Math.PI * 2) / 1.35F;
            steps = Math.max(steps, Math.clamp((long)((int)Math.ceil(twist / 0.12F)), 1, 6));
         }

         float knot = 0.0F;
         float curveKnot = knot + knot(curveP0y, p0y, p0z, curveP1y, p1y, p1z);
         float otherKnot = curveKnot + knot(curveP1y, p1y, p1z, curveP2y, p2y, p2z);
         float nextKnot = otherKnot + knot(curveP2y, p2y, p2z, curveP3y, p3y, p3z);

         for (int k = 0; k < steps; k++) {
            float fraction = (float)k / steps;
            float knotAt = curveKnot + (otherKnot - curveKnot) * fraction;
            this.cx[sampleCount] = centripetal(curveP0y, curveP1y, curveP2y, curveP3y, knot, curveKnot, otherKnot, nextKnot, knotAt);
            this.cy[sampleCount] = centripetal(p0y, p1y, p2y, p3y, knot, curveKnot, otherKnot, nextKnot, knotAt);
            this.cz[sampleCount] = centripetal(p0z, p1z, p2z, p3z, knot, curveKnot, otherKnot, nextKnot, knotAt);
            this.cAge[sampleCount] = this.pAge[j] + (this.pAge[j + 1] - this.pAge[j]) * fraction;
            this.cOdo[sampleCount] = this.pOdo[j] + (this.pOdo[j + 1] - this.pOdo[j]) * fraction;
            sampleCount++;
         }
      }

      this.cx[sampleCount] = this.px[controlCount - 1];
      this.cy[sampleCount] = this.py[controlCount - 1];
      this.cz[sampleCount] = this.pz[controlCount - 1];
      this.cAge[sampleCount] = this.pAge[controlCount - 1];
      this.cOdo[sampleCount] = this.pOdo[controlCount - 1];
      this.samples = ++sampleCount;
      this.cArc[sampleCount - 1] = 0.0F;

      for (int sampleIndex = sampleCount - 2; sampleIndex >= 0; sampleIndex--) {
         this.cArc[sampleIndex] = this.cArc[sampleIndex + 1]
            + distance(this.cx[sampleIndex], this.cy[sampleIndex], this.cz[sampleIndex], this.cx[sampleIndex + 1], this.cy[sampleIndex + 1], this.cz[sampleIndex + 1]);
      }
   }

   private static float knot(float ax, float ay, float az, float bx, float by, float bz) {
      return Math.max((float)Math.sqrt(distance(ax, ay, az, bx, by, bz)), 0.001F);
   }

   static float centripetal(float p0y, float p1y, float p2y, float p3y, float centripetalKnot, float knotAt, float otherKnot, float knot, float nextKnot) {
      float centripetalDeltaKnot = ((knotAt - nextKnot) * p0y + (nextKnot - centripetalKnot) * p1y) / (knotAt - centripetalKnot);
      float deltaKnot = ((otherKnot - nextKnot) * p1y + (nextKnot - knotAt) * p2y) / (otherKnot - knotAt);
      float otherDeltaKnot = ((knot - nextKnot) * p2y + (nextKnot - otherKnot) * p3y) / (knot - otherKnot);
      float nextDeltaKnot = ((otherKnot - nextKnot) * centripetalDeltaKnot + (nextKnot - centripetalKnot) * deltaKnot) / (otherKnot - centripetalKnot);
      float localDeltaKnot = ((knot - nextKnot) * deltaKnot + (nextKnot - knotAt) * otherDeltaKnot) / (knot - knotAt);
      return ((otherKnot - nextKnot) * nextDeltaKnot + (nextKnot - knotAt) * localDeltaKnot) / (otherKnot - knotAt);
   }

   private void tangents() {
      int count = this.samples;

      for (int i = 0; i < count; i++) {
         int previous = Math.max(i - 1, 0);
         int next = Math.min(i + 1, count - 1);
         float dx = this.cx[next] - this.cx[previous];
         float dy = this.cy[next] - this.cy[previous];
         float dz = this.cz[next] - this.cz[previous];
         float length = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
         if (length < 1.0E-6F) {
            this.tx[i] = i > 0 ? this.tx[i - 1] : 1.0F;
            this.ty[i] = i > 0 ? this.ty[i - 1] : 0.0F;
            this.tz[i] = i > 0 ? this.tz[i - 1] : 0.0F;
         } else {
            this.tx[i] = dx / length;
            this.ty[i] = dy / length;
            this.tz[i] = dz / length;
         }
      }
   }

   private int line(TrailGeometry.Particle settings, TrailGeometry.VertexSink emitter) {
      int count = this.samples;

      for (int j = 0; j < count; j++) {
         float age = this.cAge[j];
         float taper = (float)Math.sqrt(1.0F - age);
         this.lx[j] = this.cx[j];
         this.ly[j] = this.cy[j];
         this.lz[j] = this.cz[j];
         this.radius[j] = 0.03F * settings.size * taper;
         this.reach[j] = this.radius[j] + 0.3F * settings.size * (0.4F + 0.6F * taper);
         this.shade[j] = this.headFade(j, settings);
      }

      return this.segments(emitter, 0);
   }

   private int band(TrailGeometry.Particle settings, TrailGeometry.VertexSink emitter) {
      int count = this.samples;
      float savedSideX = 1.0F;
      float savedSideZ = 0.0F;

      for (int j = 0; j < count; j++) {
         float sideX = -this.tz[j];
         float sideZ = this.tx[j];
         float length = (float)Math.sqrt(sideX * sideX + sideZ * sideZ);
         if (length > 0.2F) {
            sideX /= length;
            sideZ /= length;
            savedSideX = sideX;
            savedSideZ = sideZ;
         } else {
            sideX = savedSideX;
            sideZ = savedSideZ;
         }

         this.sideX[j] = sideX;
         this.sideZ[j] = sideZ;
         float taper = (float)Math.sqrt(1.0F - this.cAge[j]);
         this.reach[j] = 0.5F * settings.size * (0.45F + 0.55F * taper);
         this.radius[j] = 0.024F * settings.size * (0.5F + 0.5F * taper);
         this.shade[j] = this.headFade(j, settings);
      }

      int quads = 0;

      for (int k = 0; k < count - 1; k++) {
         if (!this.gone(k)) {
            int next = k + 1;
            this.bandVertex(emitter, k, -1.0F);
            this.bandVertex(emitter, next, -1.0F);
            this.bandVertex(emitter, next, 1.0F);
            this.bandVertex(emitter, k, 1.0F);
            quads++;
         }
      }

      return quads;
   }

   private void bandVertex(TrailGeometry.VertexSink emitter, int index, float side) {
      float[] vertex = this.v;
      float reach = this.reach[index];
      vertex[0] = this.cx[index] + this.sideX[index] * reach * side;
      vertex[1] = this.cy[index] + 0.02F;
      vertex[2] = this.cz[index] + this.sideZ[index] * reach * side;
      vertex[3] = 1.0F;
      vertex[4] = side;
      vertex[5] = reach;
      vertex[6] = this.radius[index];
      vertex[7] = 0.0F;
      vertex[8] = 0.0F;
      vertex[9] = 0.0F;
      vertex[10] = 0.0F;
      vertex[11] = 0.0F;
      vertex[12] = this.cAge[index];
      vertex[13] = this.cArc[index];
      vertex[14] = this.shade[index];
      vertex[15] = this.cOdo[index];
      vertex[16] = 0.0F;
      vertex[17] = 0.0F;
      vertex[18] = 0.0F;
      vertex[19] = 0.0F;
      emitter.vertex(vertex, -1);
   }

   private int helix(TrailGeometry.Particle settings, TrailGeometry.VertexSink emitter) {
      int count = this.samples;
      int total = 0;

      for (int j = 0; j < 2; j++) {
         float savedSideX = 1.0F;
         float savedSideZ = 0.0F;

         for (int k = 0; k < count; k++) {
            float tangentX = this.tx[k];
            float tangentY = this.ty[k];
            float tangentZ = this.tz[k];
            float sideX = -tangentZ;
            float sideLength = (float)Math.sqrt(sideX * sideX + tangentX * tangentX);
            float sideZ;
            if (sideLength > 0.2F) {
               sideX /= sideLength;
               sideZ = tangentX / sideLength;
               savedSideX = sideX;
               savedSideZ = sideZ;
            } else {
               sideX = savedSideX;
               sideZ = savedSideZ;
            }

            float normalX = tangentY * sideZ;
            float normalY = tangentZ * sideX - tangentX * sideZ;
            float normalZ = -tangentY * sideX;
            float normalLength = (float)Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);
            if (normalLength > 1.0E-6F) {
               normalX /= normalLength;
               normalY /= normalLength;
               normalZ /= normalLength;
            }

            float age = this.cAge[k];
            float fade = smoothstep(0.0F, 0.9F, this.cArc[k]) * (1.0F - 0.65F * age * age);
            float helixRadius = 0.12F * settings.size * fade;
            float twistAngle = this.cOdo[k] * (float) (Math.PI * 2) / 1.35F - settings.time * 1.1F + j * (float) Math.PI;
            float cosTheta = (float)Math.cos(twistAngle);
            float sinTheta = (float)Math.sin(twistAngle);
            float offsetX = (sideX * cosTheta + normalX * sinTheta) * helixRadius;
            float offsetY = normalY * sinTheta * helixRadius;
            float offsetZ = (sideZ * cosTheta + normalZ * sinTheta) * helixRadius;
            this.lx[k] = this.cx[k] + offsetX;
            this.ly[k] = this.cy[k] + offsetY;
            this.lz[k] = this.cz[k] + offsetZ;
            float taper = (float)Math.sqrt(1.0F - age);
            this.radius[k] = 0.0216F * settings.size * taper;
            this.reach[k] = this.radius[k] + 0.22500001F * settings.size * (0.4F + 0.6F * taper);
            float offsetLength = (float)Math.sqrt(offsetX * offsetX + offsetY * offsetY + offsetZ * offsetZ);
            float centerDistance = (float)Math.sqrt(this.cx[k] * this.cx[k] + this.cy[k] * this.cy[k] + this.cz[k] * this.cz[k]);
            float facing = offsetLength > 1.0E-5F && centerDistance > 1.0E-5F
               ? -(offsetX * this.cx[k] + offsetY * this.cy[k] + offsetZ * this.cz[k]) / (offsetLength * centerDistance)
               : 0.0F;
            this.shade[k] = this.headFade(k, settings) * (0.8F + 0.2F * facing);
         }

         total += this.segments(emitter, j);
      }

      return total;
   }

   private float headFade(int index, TrailGeometry.Particle settings) {
      return smoothstep(0.0F, Math.max(settings.headFade, 0.3F), this.cArc[index]);
   }

   private boolean gone(int index) {
      return this.cAge[index] >= 1.0F && this.cAge[index + 1] >= 1.0F || this.shade[index] <= 0.0F && this.shade[index + 1] <= 0.0F;
   }

   private int segments(TrailGeometry.VertexSink emitter, int strand) {
      int quadCount = 0;
      float[] vertex = this.v;

      for (int i = 0; i < this.samples - 1; i++) {
         if (!this.gone(i)) {
            int next = i + 1;
            vertex[0] = this.lx[i];
            vertex[1] = this.ly[i];
            vertex[2] = this.lz[i];
            vertex[3] = 0.0F;
            vertex[4] = this.lx[next];
            vertex[5] = this.ly[next];
            vertex[6] = this.lz[next];
            vertex[7] = strand;
            vertex[8] = this.radius[i];
            vertex[9] = this.radius[next];
            vertex[10] = this.reach[i];
            vertex[11] = this.reach[next];
            vertex[12] = this.cAge[i];
            vertex[13] = this.cAge[next];
            vertex[14] = this.cArc[i];
            vertex[15] = this.cArc[next];
            vertex[16] = this.shade[i];
            vertex[17] = this.shade[next];
            vertex[18] = this.cOdo[i];
            vertex[19] = this.cOdo[next];

            for (int j = 0; j < 4; j++) {
               emitter.vertex(vertex, -1);
            }

            quadCount++;
         }
      }

      return quadCount;
   }

   int motes(MoteParticles motes, TrailGeometry.Particle settings, TrailGeometry.VertexSink emitter) {
      float[] vertex = this.v;
      Arrays.fill(vertex, 0.0F);

      for (int j = 0; j < motes.count(); j++) {
         vertex[0] = (float)(motes.x(j) - settings.camX);
         vertex[1] = (float)(motes.y(j) - settings.camY);
         vertex[2] = (float)(motes.z(j) - settings.camZ);
         vertex[3] = 2.0F;
         vertex[4] = motes.size(j);
         vertex[5] = motes.phase(j);
         vertex[12] = motes.progress(j);

         for (int k = 0; k < 4; k++) {
            emitter.vertex(vertex, 0xFF000000 | motes.color(j));
         }
      }

      return motes.count();
   }

   int orb(float x, float y, float z, float size, TrailGeometry.VertexSink emitter) {
      float[] vertex = this.v;
      Arrays.fill(vertex, 0.0F);
      vertex[0] = x;
      vertex[1] = y;
      vertex[2] = z;
      vertex[3] = 3.0F;
      vertex[4] = size;

      for (int i = 0; i < 4; i++) {
         emitter.vertex(vertex, -1);
      }

      return 1;
   }

   private static float distance(float ax, float ay, float az, float bx, float by, float bz) {
      float dx = bx - ax;
      float dy = by - ay;
      float dz = bz - az;
      return (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   private static float angle(float ax, float ay, float az, float bx, float by, float bz) {
      float lengthA = (float)Math.sqrt(ax * ax + ay * ay + az * az);
      float lengthB = (float)Math.sqrt(bx * bx + by * by + bz * bz);
      if (!(lengthA < 1.0E-6F) && !(lengthB < 1.0E-6F)) {
         float cosine = Math.clamp((ax * bx + ay * by + az * bz) / (lengthA * lengthB), -1.0F, 1.0F);
         return (float)Math.acos(cosine);
      } else {
         return 0.0F;
      }
   }

   static float smoothstep(float lowerEdge, float upperEdge, float deltaAnchorY) {
      float deltaDeltaAnchorY = Math.clamp((deltaAnchorY - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F);
      return deltaDeltaAnchorY * deltaDeltaAnchorY * (3.0F - 2.0F * deltaDeltaAnchorY);
   }

   interface VertexSink {
      void vertex(float[] vertexData, int color);
   }

   static final class Particle {
      TrailStyle style = TrailStyle.LINE;
      float life = 1.2F;
      float size = 1.0F;
      float glow = 0.6F;
      float time;
      double camX;
      double camY;
      double camZ;
      float headFade = 0.3F;
   }
}
