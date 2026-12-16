package dev.koth.engine.config;

import dev.koth.engine.KothEngine;
import dev.koth.engine.render.KothfontAbcdefghijklmnopqrstuvwxyzTexture;
import dev.koth.engine.render.VertexTextureFont;
import java.io.InputStream;
import net.minecraft.client.util.math.MatrixStack;

public class ClientFonts {
   private final VertexTextureFont largeAltFallbackFont;
   private MatrixStack matrixStack = new MatrixStack();
   private VertexTextureFont smallTtfFont;
   private VertexTextureFont largeAltTtfFont;
   private final VertexTextureFont smallFont;
   private final VertexTextureFont largeFont = new VertexTextureFont(this.openFontStream(), 18.0F);
   private VertexTextureFont largeTtfFont;

   private void ensureTtfFontsLoaded() {
      if (this.largeTtfFont == null) {
         this.largeTtfFont = new KothfontAbcdefghijklmnopqrstuvwxyzTexture(18.0F);
         this.largeAltTtfFont = new KothfontAbcdefghijklmnopqrstuvwxyzTexture(18.0F);
         this.smallTtfFont = new KothfontAbcdefghijklmnopqrstuvwxyzTexture(13.0F);
      }
   }

   private InputStream openFontStream() {
      return KothEngine.class.getClassLoader().getResourceAsStream("assets/kothengine/font/font.ttf");
   }

   public VertexTextureFont getLargeFont() {
      this.ensureTtfFontsLoaded();
      return this.largeTtfFont;
   }

   public MatrixStack getMatrixStack() {
      return this.matrixStack;
   }

   public VertexTextureFont getSmallFont() {
      this.ensureTtfFontsLoaded();
      return this.smallTtfFont;
   }

   public VertexTextureFont getLargeAltFont() {
      this.ensureTtfFontsLoaded();
      return this.largeAltTtfFont;
   }

   public void setMatrixStack(MatrixStack matrices) {
      this.matrixStack = matrices != null ? matrices : new MatrixStack();
   }

   public ClientFonts() {
      this.largeAltFallbackFont = new VertexTextureFont(this.openFontStream(), 18.0F, 1);
      this.smallFont = new VertexTextureFont(this.openFontStream(), 13.0F, 1);
   }
}
