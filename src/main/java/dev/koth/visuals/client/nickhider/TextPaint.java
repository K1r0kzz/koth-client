package dev.koth.visuals.client.nickhider;

record TextPaint(int rgb, int on, int off) {
   static final int BOLD = 1;
   static final int ITALIC = 2;
   static final int UNDERLINED = 4;
   static final int STRIKETHROUGH = 8;
   static final int OBFUSCATED = 16;
   static final int ALL = 31;

   static TextPaint color(int rgb) {
      return new TextPaint(rgb, 0, ALL);
   }

   TextPaint with(int flag) {
      return new TextPaint(this.rgb, this.on | flag, this.off & ~flag);
   }

   boolean has(int flag) {
      return (this.on & flag) != 0;
   }

   boolean clears(int flag) {
      return (this.off & flag) != 0;
   }
}
