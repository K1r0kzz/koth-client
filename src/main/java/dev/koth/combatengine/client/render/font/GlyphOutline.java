package dev.koth.combatengine.client.render.font;

import java.util.ArrayList;
import java.util.List;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTTVertex;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.stb.STBTTVertex.Buffer;

public final class GlyphOutline {
   public final List<float[]> curves = new ArrayList<>();
   private final float scale;
   private final float left;
   private final float top;
   private final float width;
   private final float height;
   private final float padding;
   private float currentX;
   private float currentY;
   private float contourX;
   private float contourY;
   private boolean contourOpen;

   public GlyphOutline(float scale, float left, float top, float width, float height, float padding) {
      this.scale = scale;
      this.left = left;
      this.top = top;
      this.width = width;
      this.height = height;
      this.padding = padding;
   }

   public boolean readCodepoint(STBTTFontinfo font, int codepoint) {
      Buffer vertices = STBTruetype.stbtt_GetCodepointShape(font, codepoint);
      if (vertices != null && vertices.hasRemaining()) {
         for (int index = 0; index < vertices.limit(); index++) {
            STBTTVertex vertex = (STBTTVertex)vertices.get(index);
            switch (vertex.type()) {
               case 1:
                  this.moveTo(vertex.x(), vertex.y());
                  break;
               case 2:
                  this.lineTo(vertex.x(), vertex.y());
                  break;
               case 3:
                  this.quadraticTo(vertex.cx(), vertex.cy(), vertex.x(), vertex.y());
                  break;
               case 4:
                  this.cubicTo(vertex.cx(), vertex.cy(), vertex.cx1(), vertex.cy1(), vertex.x(), vertex.y());
            }
         }

         this.closeContour();
         STBTruetype.stbtt_FreeShape(font, vertices);
         return !this.curves.isEmpty();
      } else {
         return false;
      }
   }

   private void moveTo(float x, float y) {
      this.closeContour();
      this.currentX = x;
      this.currentY = y;
      this.contourX = x;
      this.contourY = y;
      this.contourOpen = true;
   }

   private void lineTo(float x, float y) {
      this.appendQuadratic(this.currentX, this.currentY, (this.currentX + x) * 0.5F, (this.currentY + y) * 0.5F, x, y);
      this.currentX = x;
      this.currentY = y;
   }

   private void quadraticTo(float controlX, float controlY, float x, float y) {
      this.appendQuadratic(this.currentX, this.currentY, controlX, controlY, x, y);
      this.currentX = x;
      this.currentY = y;
   }

   private void cubicTo(float control1X, float control1Y, float control2X, float control2Y, float x, float y) {
      float controlX = (3.0F * (control1X + control2X) - (this.currentX + x)) * 0.25F;
      float controlY = (3.0F * (control1Y + control2Y) - (this.currentY + y)) * 0.25F;
      this.appendQuadratic(this.currentX, this.currentY, controlX, controlY, x, y);
      this.currentX = x;
      this.currentY = y;
   }

   private void closeContour() {
      if (this.contourOpen && (this.currentX != this.contourX || this.currentY != this.contourY)) {
         this.lineTo(this.contourX, this.contourY);
      }

      this.contourOpen = false;
   }

   private void appendQuadratic(float x0, float y0, float x1, float y1, float x2, float y2) {
      this.curves
         .add(new float[]{this.normalizeX(x0), this.normalizeY(y0), this.normalizeX(x1), this.normalizeY(y1), this.normalizeX(x2), this.normalizeY(y2)});
   }

   private float normalizeX(float x) {
      return ((x - this.left) * this.scale + this.padding) / this.width;
   }

   private float normalizeY(float y) {
      return ((this.top - y) * this.scale + this.padding) / this.height;
   }
}
