package dev.koth.combatengine.client.render.font;

public class GlyphCoverageGrid {
   public final int firstCodePoint;
   public final int glyphCount;
   public final boolean[] hasOutline;
   public final float[] advanceWidths;
   public final float[][] glyphOffsets;
   public final float[][] glyphSizes;
   public final int[][] coverageBandReferences;
   public final float[][] kerningAdvances;
   public float ascent;
   public float lineHeight;

   public GlyphCoverageGrid(int firstCodePoint, int glyphCount, boolean kerning) {
      this.firstCodePoint = firstCodePoint;
      this.glyphCount = glyphCount;
      this.hasOutline = new boolean[glyphCount];
      this.advanceWidths = new float[glyphCount];
      this.glyphOffsets = new float[2][glyphCount];
      this.glyphSizes = new float[2][glyphCount];
      this.coverageBandReferences = new int[2][glyphCount];
      this.kerningAdvances = kerning ? new float[glyphCount][glyphCount] : null;
   }

   public int indexOf(int codePoint) {
      int index = codePoint - this.firstCodePoint;
      return index >= 0 && index < this.glyphCount ? index : -1;
   }
}
