package dev.koth.visuals.render;

import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.visuals.module.impl.christmas.christmas.SnowfallRenderer;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import java.util.List;
import net.minecraft.client.gl.GpuSampler;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import dev.koth.visuals.annotations.Nullable;

public final class Canvas {
   private static final int STACK = 64;
   private static final float AA = 1.5F;
   private static final float OPEN = 1000000.0F;
   private final QuadBuffer quads;
   private final Matrix3x2fStack transform = new Matrix3x2fStack(64);
   private final Matrix3x2f shear = new Matrix3x2f();
   private final float[] alphaStack = new float[64];
   private int alphaDepth;
   private float alpha = 1.0F;
   private final float[] clipStack = new float[320];
   private int clipDepth;
   private float clipX0 = -1000000.0F;
   private float clipY0 = -1000000.0F;
   private float clipX1 = 1000000.0F;
   private float clipY1 = 1000000.0F;
   private float clipR;
   private float width;
   private float height;
   private float pixelScale = 1.0F;
   private float blurStrength = 1.0F;

   Canvas(QuadBuffer quads) {
      this.quads = quads;
   }

   void begin(float width, float height, float pixelScale) {
      this.width = width;
      this.height = height;
      this.pixelScale = pixelScale;
      this.transform.clear();
      this.alphaDepth = 0;
      this.alpha = 1.0F;
      this.clipDepth = 0;
      this.clipX0 = -1000000.0F;
      this.clipY0 = -1000000.0F;
      this.clipX1 = 1000000.0F;
      this.clipY1 = 1000000.0F;
      this.clipR = 0.0F;
      this.blurStrength = 1.0F;
   }

   @Nullable
   String unbalanced() {
      return this.alphaDepth == 0 && this.clipDepth == 0 ? null : "alpha depth " + this.alphaDepth + ", clip depth " + this.clipDepth;
   }

   public float width() {
      return this.width;
   }

   public float height() {
      return this.height;
   }

   public float pixelScale() {
      return this.pixelScale;
   }

   public void push() {
      this.transform.pushMatrix();
   }

   public void pop() {
      this.transform.popMatrix();
   }

   public void translate(float x, float y) {
      this.transform.translate(x, y);
   }

   public void scale(float factor) {
      this.transform.scale(factor);
   }

   public void scale(float x, float y) {
      this.transform.scale(x, y);
   }

   public void rotate(float angle) {
      this.transform.rotate(angle);
   }

   public void scaleAround(float factor, float centerX, float centerY) {
      this.transform.translate(centerX, centerY).scale(factor).translate(-centerX, -centerY);
   }

   public void rotateAround(float angle, float centerX, float centerY) {
      this.transform.translate(centerX, centerY).rotate(angle).translate(-centerX, -centerY);
   }

   public void shear(float factor) {
      this.transform.mul(this.shear.set(1.0F, 0.0F, factor, 1.0F, 0.0F, 0.0F));
   }

   public Matrix3x2f transform() {
      return this.transform;
   }

   public void pushAlpha(float alphaFactor) {
      this.alphaStack[this.alphaDepth++] = this.alpha;
      this.alpha = this.alpha * Math.max(0.0F, Math.min(1.0F, alphaFactor));
   }

   public void popAlpha() {
      this.alpha = this.alphaStack[--this.alphaDepth];
   }

   public float alpha() {
      return this.alpha;
   }

   public void pushClip(float x, float y, float width, float height, float radius) {
      int stackIndex = this.clipDepth++ * 5;
      this.clipStack[stackIndex] = this.clipX0;
      this.clipStack[stackIndex + 1] = this.clipY0;
      this.clipStack[stackIndex + 2] = this.clipX1;
      this.clipStack[stackIndex + 3] = this.clipY1;
      this.clipStack[stackIndex + 4] = this.clipR;
      float topLeftX = this.tx(x, y);
      float topLeftY = this.ty(x, y);
      float topRightX = this.tx(x + width, y);
      float topRightY = this.ty(x + width, y);
      float bottomRightX = this.tx(x + width, y + height);
      float bottomRightY = this.ty(x + width, y + height);
      float bottomLeftX = this.tx(x, y + height);
      float bottomLeftY = this.ty(x, y + height);
      this.clipX0 = Math.max(this.clipX0, min4(topLeftX, topRightX, bottomRightX, bottomLeftX));
      this.clipY0 = Math.max(this.clipY0, min4(topLeftY, topRightY, bottomRightY, bottomLeftY));
      this.clipX1 = Math.min(this.clipX1, max4(topLeftX, topRightX, bottomRightX, bottomLeftX));
      this.clipY1 = Math.min(this.clipY1, max4(topLeftY, topRightY, bottomRightY, bottomLeftY));
      this.clipR = radius * this.transformScale();
   }

   public void pushClip(float x, float y, float width, float height) {
      this.pushClip(x, y, width, height, 0.0F);
   }

   public void popClip() {
      int stackIndex = --this.clipDepth * 5;
      this.clipX0 = this.clipStack[stackIndex];
      this.clipY0 = this.clipStack[stackIndex + 1];
      this.clipX1 = this.clipStack[stackIndex + 2];
      this.clipY1 = this.clipStack[stackIndex + 3];
      this.clipR = this.clipStack[stackIndex + 4];
   }

   public float deviceX(float x, float y) {
      return this.tx(x, y) * this.pixelScale;
   }

   public float deviceY(float x, float y) {
      return this.ty(x, y) * this.pixelScale;
   }

   public float deviceScale() {
      return this.transformScale() * this.pixelScale;
   }

   public boolean upright() {
      Matrix3x2fStack transform = this.transform;
      return Math.abs(transform.m01()) < 1.0E-4F && Math.abs(transform.m10()) < 1.0E-4F && transform.m00() > 0.0F && transform.m11() > 0.0F;
   }

   public void deviceClip(float[] clip) {
      clip[0] = this.clipX0 * this.pixelScale;
      clip[1] = this.clipY0 * this.pixelScale;
      clip[2] = this.clipX1 * this.pixelScale;
      clip[3] = this.clipY1 * this.pixelScale;
   }

   public void snowLedge(Object item, float x, float y, float width, float height, float radius) {
      SnowfallRenderer.ledge(this, item, x, y, width, height, radius);
   }

   public void snowDome(Object item, float x, float y, float radius) {
      SnowfallRenderer.dome(this, item, x, y, radius);
   }

   public void snowContour(Object item, float x, float y, float width, float height, float[] contour) {
      SnowfallRenderer.contour(this, item, x, y, width, height, contour);
   }

   public void captureBackdrop() {
      this.quads.requestCapture(this.blurStrength);
   }

   public void blurStrength(float strength) {
      this.blurStrength = Math.max(0.0F, Math.min(1.0F, strength));
   }

   public void rect(float x, float y, float width, float height, int color) {
      this.box(x, y, width, height, 0.0F, 0.0F, 0.0F, 0.0F, color, color, color, color, 0.0F, 0, 0);
   }

   public void roundRect(float x, float y, float width, float height, float radius, int color) {
      this.box(x, y, width, height, radius, radius, radius, radius, color, color, color, color, 0.0F, 0, 0);
   }

   public void roundRect(float x, float y, float width, float height, float topLeftRadius, float topRightRadius, float bottomRightRadius, float bottomLeftRadius, int color) {
      this.box(x, y, width, height, topLeftRadius, topRightRadius, bottomRightRadius, bottomLeftRadius, color, color, color, color, 0.0F, 0, 0);
   }

   public void roundRectCorners(float x, float y, float width, float height, float radius, int topLeftColor, int topRightColor, int bottomRightColor, int bottomLeftColor) {
      this.box(x, y, width, height, radius, radius, radius, radius, topLeftColor, topRightColor, bottomRightColor, bottomLeftColor, 0.0F, 0, 0);
   }

   public void roundRectGradient(float x, float y, float width, float height, float radius, float angle, int colorStart, int colorEnd) {
      double otherAngle = Math.toRadians(angle);
      float cosine = (float)Math.cos(otherAngle);
      float sine = (float)Math.sin(otherAngle);
      float halfWidth = width * 0.5F;
      float halfHeight = height * 0.5F;
      float extent = Math.abs(halfWidth * cosine) + Math.abs(halfHeight * sine);
      this.box(
         x,
         y,
         width,
         height,
         radius,
         radius,
         radius,
         radius,
         ColorUtil.lerp(colorStart, colorEnd, 0.5F + (-halfWidth * cosine - halfHeight * sine) / (2.0F * extent)),
         ColorUtil.lerp(colorStart, colorEnd, 0.5F + (halfWidth * cosine - halfHeight * sine) / (2.0F * extent)),
         ColorUtil.lerp(colorStart, colorEnd, 0.5F + (halfWidth * cosine + halfHeight * sine) / (2.0F * extent)),
         ColorUtil.lerp(colorStart, colorEnd, 0.5F + (-halfWidth * cosine + halfHeight * sine) / (2.0F * extent)),
         0.0F,
         0,
         0
      );
   }

   public void roundRectRadial(float x, float y, float width, float height, float radius, int color, int centerColor) {
      this.box(x, y, width, height, radius, radius, radius, radius, color, color, color, color, 0.0F, centerColor, 8);
   }

   public void roundRectBordered(float x, float y, float width, float height, float radius, int color, float borderWidth, int borderColor) {
      this.box(x, y, width, height, radius, radius, radius, radius, color, color, color, color, borderWidth, borderColor, 0);
   }

   public void roundRectOutline(float x, float y, float width, float height, float radius, float borderWidth, int borderColor) {
      this.box(x, y, width, height, radius, radius, radius, radius, 0, 0, 0, 0, borderWidth, borderColor, 0);
   }

   public void roundRectOutlineGradient(float x, float y, float width, float height, float radius, float borderWidth, float angle, int colorStart, int colorEnd) {
      double otherAngle = Math.toRadians(angle);
      float cosine = (float)Math.cos(otherAngle);
      float sine = (float)Math.sin(otherAngle);
      float halfWidth = width * 0.5F;
      float halfHeight = height * 0.5F;
      float extent = Math.abs(halfWidth * cosine) + Math.abs(halfHeight * sine);
      this.box(
         x,
         y,
         width,
         height,
         radius,
         radius,
         radius,
         radius,
         ColorUtil.lerp(colorStart, colorEnd, 0.5F + (-halfWidth * cosine - halfHeight * sine) / (2.0F * extent)),
         ColorUtil.lerp(colorStart, colorEnd, 0.5F + (halfWidth * cosine - halfHeight * sine) / (2.0F * extent)),
         ColorUtil.lerp(colorStart, colorEnd, 0.5F + (halfWidth * cosine + halfHeight * sine) / (2.0F * extent)),
         ColorUtil.lerp(colorStart, colorEnd, 0.5F + (-halfWidth * cosine + halfHeight * sine) / (2.0F * extent)),
         borderWidth,
         0,
         32
      );
   }

   public void circle(float centerX, float centerY, float radius, int color) {
      this.box(centerX - radius, centerY - radius, radius * 2.0F, radius * 2.0F, radius, radius, radius, radius, color, color, color, color, 0.0F, 0, 0);
   }

   public void circleRadial(float centerX, float centerY, float radius, int color, int centerColor) {
      this.roundRectRadial(centerX - radius, centerY - radius, radius * 2.0F, radius * 2.0F, radius, color, centerColor);
   }

   public void shadow(float x, float y, float width, float height, float radius, float softness, int color) {
      this.shadow(x, y, width, height, radius, softness, 0.0F, 0.0F, 0.0F, color);
   }

   public void shadow(float x, float y, float width, float height, float radius, float softness, float spread, float offsetX, float offsetY, int color) {
      this.softBox(x - spread + offsetX, y - spread + offsetY, width + spread * 2.0F, height + spread * 2.0F, Math.max(0.0F, radius + spread), softness, color, 0);
   }

   public void glow(float x, float y, float width, float height, float radius, float softness, int color) {
      this.softBox(x, y, width, height, radius, softness, color, 16);
   }

   public void glowCircle(float centerX, float centerY, float radius, float softness, int color) {
      this.softBox(centerX - radius, centerY - radius, radius * 2.0F, radius * 2.0F, radius, softness, color, 16);
   }

   public void softCircle(float centerX, float centerY, float radius, float softness, int color) {
      this.softBox(centerX - radius, centerY - radius, radius * 2.0F, radius * 2.0F, radius, softness, color, 0);
   }

   private void softBox(float x, float y, float width, float height, float radius, float softness, int color, int flags) {
      if (!(width <= 0.0F) && !(height <= 0.0F)) {
         float blurRadius = Math.max(0.01F, softness * 0.5F);
         float halfWidth = width * 0.5F;
         float halfHeight = height * 0.5F;
         float padding = blurRadius * 3.0F + this.pixelSize();
         float clampedRadius = Math.min(radius, Math.min(halfWidth, halfHeight));
         int fadedColor = ColorUtil.fade(color, this.alpha);
         if (fadedColor >>> 24 != 0) {
            this.quad(
               null,
               null,
               x + halfWidth,
               y + halfHeight,
               halfWidth + padding,
               halfHeight + padding,
               halfWidth,
               halfHeight,
               clampedRadius,
               clampedRadius,
               clampedRadius,
               clampedRadius,
               1,
               0.0F,
               blurRadius,
               flags,
               0.0F,
               0.0F,
               fadedColor,
               fadedColor,
               fadedColor,
               fadedColor,
               0,
               0.0F,
               0.0F,
               0.0F,
               0.0F
            );
         }
      }
   }

   public void ring(float centerX, float centerY, float radius, float thickness, int color) {
      this.arc(centerX, centerY, radius, thickness, 0.0F, 360.0F, color, color, true);
   }

   public void arc(float centerX, float centerY, float radius, float thickness, float startAngle, float sweepAngle, int color) {
      this.arc(centerX, centerY, radius, thickness, startAngle, sweepAngle, color, color, true);
   }

   public void arc(float centerX, float centerY, float radius, float thickness, float startAngle, float sweepAngle, int startColor, int endColor, boolean roundCaps) {
      if (sweepAngle != 0.0F && !(thickness <= 0.0F)) {
         if (sweepAngle < 0.0F) {
            startAngle += sweepAngle;
            sweepAngle = -sweepAngle;
            int swapColor = startColor;
            startColor = endColor;
            endColor = swapColor;
         }

         float sweepRadians = (float)Math.toRadians(Math.min(sweepAngle, 360.0F));
         float startRadians = (float)Math.toRadians(startAngle);
         float halfThickness = thickness * 0.5F;
         float outerRadius = radius + halfThickness + this.pixelSize() * 1.5F;
         int flags = (roundCaps ? 2 : 0) | (startColor != endColor ? 4 : 0);
         int fadedStart = ColorUtil.fade(startColor, this.alpha);
         int fadedEnd = ColorUtil.fade(endColor, this.alpha);
         this.quad(
            null,
            null,
            centerX,
            centerY,
            outerRadius,
            outerRadius,
            radius,
            radius,
            startRadians,
            sweepRadians,
            halfThickness,
            0.0F,
            2,
            0.0F,
            0.0F,
            flags,
            0.0F,
            0.0F,
            fadedStart,
            fadedStart,
            fadedStart,
            fadedStart,
            fadedEnd,
            0.0F,
            0.0F,
            0.0F,
            0.0F
         );
      }
   }

   public void line(float startX, float startY, float endX, float endY, float thickness, int color) {
      this.line(startX, startY, endX, endY, thickness, color, color);
   }

   public void line(float startX, float startY, float endX, float endY, float thickness, int startColor, int endColor) {
      float dx = endX - startX;
      float dy = endY - startY;
      float length = (float)Math.sqrt(dx * dx + dy * dy);
      float halfThickness = thickness * 0.5F;
      this.push();
      this.translate((startX + endX) * 0.5F, (startY + endY) * 0.5F);
      this.rotate((float)Math.atan2(dy, dx));
      this.box(-length * 0.5F - halfThickness, -halfThickness, length + thickness, thickness, halfThickness, halfThickness, halfThickness, halfThickness, startColor, endColor, endColor, startColor, 0.0F, 0, 0);
      this.pop();
   }

   public void triangle(float x, float y, float thirdX, float endY, float endX, float thirdY, int color) {
      this.triangle(x, y, thirdX, endY, endX, thirdY, color, color, color);
   }

   public void triangle(float x, float y, float thirdX, float endY, float endX, float thirdY, int color, int triangleColor, int otherColor) {
      float startScreenX = this.tx(x, y);
      float startScreenY = this.ty(x, y);
      float endScreenX = this.tx(thirdX, endY);
      float endScreenY = this.ty(thirdX, endY);
      float thirdScreenX = this.tx(endX, thirdY);
      float thirdScreenY = this.ty(endX, thirdY);
      if (!(Math.max(startScreenX, Math.max(endScreenX, thirdScreenX)) < this.clipX0)
         && !(Math.min(startScreenX, Math.min(endScreenX, thirdScreenX)) > this.clipX1)
         && !(Math.max(startScreenY, Math.max(endScreenY, thirdScreenY)) < this.clipY0)
         && !(Math.min(startScreenY, Math.min(endScreenY, thirdScreenY)) > this.clipY1)) {
         color = ColorUtil.fade(color, this.alpha);
         triangleColor = ColorUtil.fade(triangleColor, this.alpha);
         otherColor = ColorUtil.fade(otherColor, this.alpha);
         if ((color | triangleColor | otherColor) >>> 24 != 0) {
            long address = this.quads.reserve(null, null);
            QuadBuffer.shared(
               address,
               1000000.0F,
               1000000.0F,
               0.0F,
               0.0F,
               0.0F,
               0.0F,
               0,
               0.0F,
               0.0F,
               0,
               this.clipX0,
               this.clipY0,
               this.clipX1,
               this.clipY1,
               this.clipR,
               this.pixelSize(),
               0.0F,
               0.0F,
               0
            );
            QuadBuffer.corner(address, 0, startScreenX, startScreenY, 0.0F, 0.0F, 0.0F, 0.0F, ColorUtil.toAbgr(color));
            QuadBuffer.corner(address, 1, endScreenX, endScreenY, 0.0F, 0.0F, 0.0F, 0.0F, ColorUtil.toAbgr(triangleColor));
            QuadBuffer.corner(address, 2, thirdScreenX, thirdScreenY, 0.0F, 0.0F, 0.0F, 0.0F, ColorUtil.toAbgr(otherColor));
            QuadBuffer.corner(address, 3, thirdScreenX, thirdScreenY, 0.0F, 0.0F, 0.0F, 0.0F, ColorUtil.toAbgr(otherColor));
         }
      }
   }

   public void image(Texture texture, float x, float y, float width, float height) {
      this.image(texture, x, y, width, height, 0.0F, -1);
   }

   public void image(Texture texture, float x, float y, float width, float height, float radius, int color) {
      this.image(texture.view(), texture.sampler(), true, x, y, width, height, 0.0F, 0.0F, 1.0F, 1.0F, radius, color);
   }

   public void logo(Texture texture, float x, float y, float width, float height, int color) {
      this.picture(texture.view(), texture.sampler(), x, y, width, height, 0.0F, 0.0F, 1.0F, 1.0F, 0.0F, color, 128);
   }

   public void imageSheen(Texture glow, float x, float y, float width, float height, int color, float sheenAngle, float sheenCenter, float sheenHalfWidth) {
      if (!(width <= 0.0F) && !(height <= 0.0F)) {
         int fadedColor = ColorUtil.fade(color, this.alpha);
         if (fadedColor >>> 24 != 0) {
            float halfWidth = width * 0.5F;
            float halfHeight = height * 0.5F;
            float padding = this.pixelSize() * 1.5F;
            float du = padding / width;
            float dv = padding / height;
            this.quad(
               glow.view(),
               glow.sampler(),
               x + halfWidth,
               y + halfHeight,
               halfWidth + padding,
               halfHeight + padding,
               halfWidth,
               halfHeight,
               0.0F,
               0.0F,
               0.0F,
               0.0F,
               3,
               sheenAngle,
               0.0F,
               80,
               sheenCenter,
               sheenHalfWidth,
               fadedColor,
               fadedColor,
               fadedColor,
               fadedColor,
               0,
               -du,
               -dv,
               1.0F + du,
               1.0F + dv
            );
         }
      }
   }

   public void image(
      GpuTextureView texture,
      GpuSampler sampler,
      boolean premultiplied,
      float x,
      float y,
      float width,
      float height,
      float stepX,
      float deltaMouseY,
      float thickness,
      float mouseY,
      float radius,
      int color
   ) {
      this.picture(texture, sampler, x, y, width, height, stepX, deltaMouseY, thickness, mouseY, radius, color, premultiplied ? 0 : 1);
   }

   public void screenPicture(
      GpuTextureView texture, GpuSampler sampler, float x, float y, float width, float height, float deltaMouseX, float deltaMouseY, float mouseX, float mouseY, float radius
   ) {
      this.picture(texture, sampler, x, y, width, height, deltaMouseX, deltaMouseY, mouseX, mouseY, radius, -1, 16);
   }

   private void picture(
      GpuTextureView texture,
      GpuSampler sampler,
      float x,
      float y,
      float width,
      float height,
      float deltaMouseX,
      float deltaMouseY,
      float mouseX,
      float mouseY,
      float radius,
      int color,
      int flags
   ) {
      if (!(width <= 0.0F) && !(height <= 0.0F)) {
         int fadedColor = ColorUtil.fade(color, this.alpha);
         if (fadedColor >>> 24 != 0) {
            float halfWidth = width * 0.5F;
            float halfHeight = height * 0.5F;
            float padding = this.pixelSize() * 1.5F;
            float clampedRadius = Math.min(radius, Math.min(halfWidth, halfHeight));
            float du = (mouseX - deltaMouseX) * padding / width;
            float dv = (mouseY - deltaMouseY) * padding / height;
            this.quad(
               texture,
               sampler,
               x + halfWidth,
               y + halfHeight,
               halfWidth + padding,
               halfHeight + padding,
               halfWidth,
               halfHeight,
               clampedRadius,
               clampedRadius,
               clampedRadius,
               clampedRadius,
               3,
               0.0F,
               0.0F,
               flags,
               0.0F,
               0.0F,
               fadedColor,
               fadedColor,
               fadedColor,
               fadedColor,
               0,
               deltaMouseX - du,
               deltaMouseY - dv,
               mouseX + du,
               mouseY + dv
            );
         }
      }
   }

   public void imageCorners(
      GpuTextureView texture,
      GpuSampler sampler,
      boolean premultiplied,
      float x,
      float y,
      float width,
      float height,
      float deltaCenterX,
      float deltaCenterY,
      float centerX,
      float centerY,
      float topLeftRadius,
      float topRightRadius,
      float bottomRightRadius,
      float bottomLeftRadius,
      int topLeftColor,
      int topRightColor,
      int bottomRightColor,
      int bottomLeftColor
   ) {
      if (!(width <= 0.0F) && !(height <= 0.0F)) {
         int fadedTopLeft = ColorUtil.fade(topLeftColor, this.alpha);
         int fadedTopRight = ColorUtil.fade(topRightColor, this.alpha);
         int fadedBottomRight = ColorUtil.fade(bottomRightColor, this.alpha);
         int fadedBottomLeft = ColorUtil.fade(bottomLeftColor, this.alpha);
         if ((fadedTopLeft | fadedTopRight | fadedBottomRight | fadedBottomLeft) >>> 24 != 0) {
            float halfWidth = width * 0.5F;
            float halfHeight = height * 0.5F;
            float padding = this.pixelSize() * 1.5F;
            float clampedRadius = Math.min(halfWidth, halfHeight);
            float du = (centerX - deltaCenterX) * padding / width;
            float dv = (centerY - deltaCenterY) * padding / height;
            this.quad(
               texture,
               sampler,
               x + halfWidth,
               y + halfHeight,
               halfWidth + padding,
               halfHeight + padding,
               halfWidth,
               halfHeight,
               Math.min(Math.max(topLeftRadius, 0.0F), clampedRadius),
               Math.min(Math.max(topRightRadius, 0.0F), clampedRadius),
               Math.min(Math.max(bottomRightRadius, 0.0F), clampedRadius),
               Math.min(Math.max(bottomLeftRadius, 0.0F), clampedRadius),
               3,
               0.0F,
               0.0F,
               premultiplied ? 0 : 1,
               0.0F,
               0.0F,
               fadedTopLeft,
               fadedTopRight,
               fadedBottomRight,
               fadedBottomLeft,
               0,
               deltaCenterX - du,
               deltaCenterY - dv,
               centerX + du,
               centerY + dv
            );
         }
      }
   }

   public void glass(float x, float y, float width, float height, float radius, int color) {
      this.glass(x, y, width, height, radius, color, 1.0F, 1.25F, 0.018F);
   }

   public void glass(float x, float y, float width, float height, float radius, int color, float opacity, float saturation, float noise) {
      if (!(width <= 0.0F) && !(height <= 0.0F)) {
         float fadedOpacity = opacity * this.alpha;
         if (!(fadedOpacity <= 0.0F)) {
            float halfWidth = width * 0.5F;
            float halfHeight = height * 0.5F;
            float padding = this.pixelSize() * 1.5F;
            float clampedRadius = Math.min(radius, Math.min(halfWidth, halfHeight));
            this.quads.ensureBackdrop(this.blurStrength);
            this.quad(
               null,
               null,
               x + halfWidth,
               y + halfHeight,
               halfWidth + padding,
               halfHeight + padding,
               halfWidth,
               halfHeight,
               clampedRadius,
               clampedRadius,
               clampedRadius,
               clampedRadius,
               5,
               0.0F,
               fadedOpacity,
               0,
               saturation,
               noise,
               color,
               color,
               color,
               color,
               0,
               0.0F,
               0.0F,
               0.0F,
               0.0F
            );
         }
      }
   }

   public float text(Font font, CharSequence translationsDisplay, float x, float y, float scale, int color) {
      return this.text(font, translationsDisplay, x, y, scale, color, TextAlign.LEFT, TextBaseline.TOP, 0.0F);
   }

   public float text(Font font, CharSequence translationsDisplay, float x, float y, float scale, int color, TextAlign align, TextBaseline baseline) {
      return this.text(font, translationsDisplay, x, y, scale, color, align, baseline, 0.0F);
   }

   public float text(Font font, CharSequence translationsDisplay, float x, float y, float scale, int color, TextAlign align, TextBaseline baseline, float letterSpacing) {
      return this.drawText(font, translationsDisplay, x, y, scale, color, color, align, baseline, letterSpacing, 0.0F, 0.0F, 0.0F, 0, Float.NaN, 0.0F);
   }

   public float textGradient(
      Font font, CharSequence translationsDisplay, float x, float y, float scale, int colorStart, int colorEnd, TextAlign align, TextBaseline baseline, float letterSpacing
   ) {
      return this.drawText(font, translationsDisplay, x, y, scale, colorStart, colorEnd, align, baseline, letterSpacing, 0.0F, 0.0F, 0.0F, 0, Float.NaN, 0.0F);
   }

   public float textSweep(
      Font font,
      CharSequence translationsDisplay,
      float x,
      float y,
      float scale,
      int colorStart,
      int colorEnd,
      float sweepCenter,
      float sweepHalfWidth,
      TextAlign align,
      TextBaseline baseline,
      float letterSpacing
   ) {
      return this.drawText(font, translationsDisplay, x, y, scale, colorStart, colorEnd, align, baseline, letterSpacing, 0.0F, 0.0F, 0.0F, 0, sweepCenter, Math.max(0.01F, sweepHalfWidth));
   }

   public float paragraph(Font font, String subtitle, float x, float y, float size, float maxWidth, float lineSpacing, int color, TextAlign align) {
      List textLayoutWrap = ClientBridge.textLayoutWrap(font, subtitle, size, maxWidth, 0.0F);
      float lineHeight = size * lineSpacing;
      float lineX = x + maxWidth * align.factor;

      for (int i = 0; i < textLayoutWrap.size(); i++) {
         this.text(font, (CharSequence)textLayoutWrap.get(i), lineX, y + i * lineHeight, size, color, align, TextBaseline.TOP, 0.0F);
      }

      return textLayoutWrap.size() * lineHeight;
   }

   public float textEllipsized(Font font, String text, float x, float y, float size, float maxWidth, int color, TextAlign align, TextBaseline baseline) {
      return this.text(font, ClientBridge.textLayoutEllipsize(font, text, size, maxWidth, 0.0F), x, y, size, color, align, baseline, 0.0F);
   }

   public void textGlow(
      Font font, CharSequence translationsDisplay, float x, float y, float scale, int color, TextAlign align, TextBaseline baseline, float letterSpacing, float weight, float softness
   ) {
      this.drawText(font, translationsDisplay, x, y, scale, color, color, align, baseline, letterSpacing, weight, Math.max(0.01F, softness), 0.0F, 0, Float.NaN, 0.0F);
   }

   public void textOutlined(
      Font font, CharSequence translationsDisplay, float x, float y, float scale, int color, int outlineColor, float outlineWidth, TextAlign align, TextBaseline baseline, float letterSpacing
   ) {
      this.drawText(font, translationsDisplay, x, y, scale, color, color, align, baseline, letterSpacing, 0.0F, 0.0F, outlineWidth, outlineColor, Float.NaN, 0.0F);
   }

   public float textWidth(Font font, CharSequence display, float size) {
      return font.width(display, size, 0.0F);
   }

   public float textWidth(Font font, CharSequence display, float size, float letterSpacing) {
      return font.width(display, size, letterSpacing);
   }

   private float drawText(
      Font font,
      CharSequence translationsDisplay,
      float x,
      float y,
      float scale,
      int colorStart,
      int colorEnd,
      TextAlign align,
      TextBaseline baseline,
      float letterSpacing,
      float weight,
      float softness,
      float outlineWidth,
      int outlineColor,
      float sweepCenter,
      float sweepHalfWidth
   ) {
      translationsDisplay = ClientBridge.translationsDisplay(translationsDisplay);
      int fadedStart = ColorUtil.fade(colorStart, this.alpha);
      int fadedEnd = ColorUtil.fade(colorEnd, this.alpha);
      boolean sweep = !Float.isNaN(sweepCenter);
      boolean gradient = fadedStart != fadedEnd && !sweep;
      float textWidth = font.measure(translationsDisplay, scale, letterSpacing);
      if ((fadedStart | fadedEnd) >>> 24 != 0 && !translationsDisplay.isEmpty()) {
         float penX = x - textWidth * align.factor;
         float startX = penX;
         float spanWidth = Math.max(textWidth, 0.001F);

         float baselineY = switch (baseline) {
            case TOP -> y + font.ascent * scale;
            case MIDDLE -> y + font.capHeight * scale * 0.5F;
            case BASELINE -> y;
            case BOTTOM -> y - font.descent * scale;
         };
         float pixelHeight = scale * this.pixelScale * this.transformScale();
         float pxRange = 0.25F * pixelHeight;
         float adjustedWeight = weight + (pixelHeight < 24.0F ? (24.0F - pixelHeight) * 0.012F : 0.0F);
         int fadedOutlineColor = ColorUtil.fade(outlineColor, this.alpha);
         GpuSampler sampler = FontManager.ATLAS.sampler();
         Glyph previousGlyph = null;
         int index = 0;

         while (index < translationsDisplay.length()) {
            int codepoint = Character.codePointAt(translationsDisplay, index);
            index += Character.charCount(codepoint);
            Glyph glyph = font.glyph(codepoint);
            if (previousGlyph != null) {
               penX += font.kerning(previousGlyph, glyph) * scale;
            }

            if (glyph.ready()) {
               int glyphStart = fadedStart;
               int glyphEnd = fadedStart;
               if (sweep) {
                  float glyphLeftX = penX + glyph.left() * scale;
                  float glyphRightX = penX + glyph.right() * scale;
                  glyphStart = ColorUtil.lerp(fadedEnd, fadedStart, Math.max(0.0F, Math.min(1.0F, (sweepCenter - glyphLeftX) / sweepHalfWidth + 0.5F)));
                  glyphEnd = ColorUtil.lerp(fadedEnd, fadedStart, Math.max(0.0F, Math.min(1.0F, (sweepCenter - glyphRightX) / sweepHalfWidth + 0.5F)));
               } else if (gradient) {
                  glyphStart = ColorUtil.lerp(fadedStart, fadedEnd, (penX + glyph.left() * scale - startX) / spanWidth);
                  glyphEnd = ColorUtil.lerp(fadedStart, fadedEnd, (penX + glyph.right() * scale - startX) / spanWidth);
               }

               this.glyph(glyph, penX, baselineY, scale, sampler, glyphStart, glyphEnd, fadedOutlineColor, pxRange, adjustedWeight, softness, outlineWidth);
            }

            penX += (glyph.advance + letterSpacing) * scale;
            previousGlyph = glyph;
         }

         return textWidth;
      } else {
         return textWidth;
      }
   }

   private void glyph(
      Glyph glyph, float x, float y, float scale, GpuSampler sampler, int startColor, int endColor, int outlineColor, float pxRange, float weight, float softness, float outlineWidth
   ) {
      float leftX = x + glyph.left() * scale;
      float topY = y + glyph.top() * scale;
      float halfWidth = (glyph.right() - glyph.left()) * scale * 0.5F;
      float halfHeight = (glyph.bottom() - glyph.top()) * scale * 0.5F;
      this.quad(
         glyph.pageView(),
         sampler,
         leftX + halfWidth,
         topY + halfHeight,
         halfWidth,
         halfHeight,
         halfWidth,
         halfHeight,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         4,
         weight,
         pxRange,
         0,
         softness,
         outlineWidth,
         startColor,
         endColor,
         endColor,
         startColor,
         outlineColor,
         glyph.u0(),
         glyph.v0(),
         glyph.u1(),
         glyph.v1()
      );
   }

   public void icon(String icon, float x, float y, float size, int color) {
      int codepoint = IconCodepoints.codepoint(icon);
      if (codepoint >= 0) {
         this.icon(codepoint, x, y, size, color);
      }
   }

   public void icon(int codepoint, float x, float y, float size, int color) {
      Font font = FontManager.ICONS;
      Glyph glyph = font.glyph(codepoint);
      if (glyph.ready()) {
         int fadedColor = ColorUtil.fade(color, this.alpha);
         if (fadedColor >>> 24 != 0) {
            float ascent = -font.ascent;
            float descent = font.descent;
            float penX = x - glyph.advance * size * 0.5F;
            float baselineY = y - (ascent + descent) * 0.5F * size;
            float deviceScale = size * this.pixelScale * this.transformScale();
            float pxRange = 0.25F * deviceScale;
            float weight = deviceScale < 24.0F ? (24.0F - deviceScale) * 0.01F : 0.0F;
            this.glyph(glyph, penX, baselineY, size, FontManager.ATLAS.sampler(), fadedColor, fadedColor, 0, pxRange, weight, 0.0F, 0.0F);
         }
      }
   }

   private void box(
      float x,
      float y,
      float width,
      float height,
      float topLeftRadius,
      float topRightRadius,
      float bottomRightRadius,
      float bottomLeftRadius,
      int topLeftColor,
      int topRightColor,
      int bottomRightColor,
      int bottomLeftColor,
      float borderWidth,
      int borderColor,
      int flags
   ) {
      if (!(width <= 0.0F) && !(height <= 0.0F)) {
         float halfWidth = width * 0.5F;
         float halfHeight = height * 0.5F;
         float minHalf = Math.min(halfWidth, halfHeight);
         float padding = this.pixelSize() * 1.5F;
         float alpha = this.alpha;
         topLeftColor = ColorUtil.fade(topLeftColor, alpha);
         topRightColor = ColorUtil.fade(topRightColor, alpha);
         bottomRightColor = ColorUtil.fade(bottomRightColor, alpha);
         bottomLeftColor = ColorUtil.fade(bottomLeftColor, alpha);
         int fadedBorderColor = ColorUtil.fade(borderColor, alpha);
         if ((topLeftColor | topRightColor | bottomRightColor | bottomLeftColor) >>> 24 != 0 || !(borderWidth <= 0.0F) && fadedBorderColor >>> 24 != 0 || (flags & 8) != 0) {
            this.quad(
               null,
               null,
               x + halfWidth,
               y + halfHeight,
               halfWidth + padding,
               halfHeight + padding,
               halfWidth,
               halfHeight,
               Math.min(Math.max(topLeftRadius, 0.0F), minHalf),
               Math.min(Math.max(topRightRadius, 0.0F), minHalf),
               Math.min(Math.max(bottomRightRadius, 0.0F), minHalf),
               Math.min(Math.max(bottomLeftRadius, 0.0F), minHalf),
               0,
               borderWidth,
               0.0F,
               flags,
               0.0F,
               0.0F,
               topLeftColor,
               topRightColor,
               bottomRightColor,
               bottomLeftColor,
               fadedBorderColor,
               0.0F,
               0.0F,
               0.0F,
               0.0F
            );
         }
      }
   }

   private void quad(
      @Nullable GpuTextureView texture,
      @Nullable GpuSampler sampler,
      float centerX,
      float centerY,
      float localHalfWidth,
      float localHalfHeight,
      float halfWidth,
      float halfHeight,
      float topLeftRadius,
      float topRightRadius,
      float bottomRightRadius,
      float bottomLeftRadius,
      int mode,
      float weight,
      float softness,
      int flags,
      float extraZ,
      float extraW,
      int topLeftColor,
      int topRightColor,
      int bottomRightColor,
      int bottomLeftColor,
      int color,
      float du,
      float dv,
      float quadDu,
      float quadDv
   ) {
      float left = centerX - localHalfWidth;
      float top = centerY - localHalfHeight;
      float right = centerX + localHalfWidth;
      float bottom = centerY + localHalfHeight;
      Matrix3x2fStack matrix = this.transform;
      float value = matrix.m00();
      float quadValue = matrix.m01();
      float otherValue = matrix.m10();
      float nextValue = matrix.m11();
      float localValue = matrix.m20();
      float secondValue = matrix.m21();
      float topLeftX = value * left + otherValue * top + localValue;
      float topLeftY = quadValue * left + nextValue * top + secondValue;
      float topRightX = value * right + otherValue * top + localValue;
      float topRightY = quadValue * right + nextValue * top + secondValue;
      float bottomRightX = value * right + otherValue * bottom + localValue;
      float bottomRightY = quadValue * right + nextValue * bottom + secondValue;
      float bottomLeftX = value * left + otherValue * bottom + localValue;
      float bottomLeftY = quadValue * left + nextValue * bottom + secondValue;
      if (!(max4(topLeftX, topRightX, bottomRightX, bottomLeftX) < this.clipX0)
         && !(min4(topLeftX, topRightX, bottomRightX, bottomLeftX) > this.clipX1)
         && !(max4(topLeftY, topRightY, bottomRightY, bottomLeftY) < this.clipY0)
         && !(min4(topLeftY, topRightY, bottomRightY, bottomLeftY) > this.clipY1)) {
         float scale = (float)Math.sqrt(Math.abs(value * nextValue - quadValue * otherValue));
         float pixelSize = 1.0F / (this.pixelScale * Math.max(scale, 1.0E-4F));
         long address = this.quads.reserve(texture, sampler);
         QuadBuffer.shared(
            address,
            halfWidth,
            halfHeight,
            topLeftRadius,
            topRightRadius,
            bottomRightRadius,
            bottomLeftRadius,
            mode,
            weight,
            softness,
            flags,
            this.clipX0,
            this.clipY0,
            this.clipX1,
            this.clipY1,
            this.clipR,
            pixelSize,
            extraZ,
            extraW,
            ColorUtil.toAbgr(color)
         );
         QuadBuffer.corner(address, 0, topLeftX, topLeftY, -localHalfWidth, -localHalfHeight, du, dv, ColorUtil.toAbgr(topLeftColor));
         QuadBuffer.corner(address, 1, bottomLeftX, bottomLeftY, -localHalfWidth, localHalfHeight, du, quadDv, ColorUtil.toAbgr(bottomLeftColor));
         QuadBuffer.corner(address, 2, bottomRightX, bottomRightY, localHalfWidth, localHalfHeight, quadDu, quadDv, ColorUtil.toAbgr(bottomRightColor));
         QuadBuffer.corner(address, 3, topRightX, topRightY, localHalfWidth, -localHalfHeight, quadDu, dv, ColorUtil.toAbgr(topRightColor));
      }
   }

   private float pixelSize() {
      return 1.0F / (this.pixelScale * Math.max(this.transformScale(), 1.0E-4F));
   }

   private float transformScale() {
      Matrix3x2fStack transform = this.transform;
      return (float)Math.sqrt(Math.abs(transform.m00() * transform.m11() - transform.m01() * transform.m10()));
   }

   private float tx(float x, float y) {
      Matrix3x2fStack transform = this.transform;
      return transform.m00() * x + transform.m10() * y + transform.m20();
   }

   private float ty(float x, float y) {
      Matrix3x2fStack transform = this.transform;
      return transform.m01() * x + transform.m11() * y + transform.m21();
   }

   private static float min4(float a, float topRightX, float bottomRightX, float bottomLeftX) {
      return Math.min(Math.min(a, topRightX), Math.min(bottomRightX, bottomLeftX));
   }

   private static float max4(float a, float topRightX, float bottomRightX, float bottomLeftX) {
      return Math.max(Math.max(a, topRightX), Math.max(bottomRightX, bottomLeftX));
   }
}
