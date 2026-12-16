package dev.koth.combatengine.client.rendering.api;

public interface Draw2D {
   void rect(float var1, float var2, float var3, float var4, int var5);

   void gradient(float var1, float var2, float var3, float var4, int var5, int var6);

   void text(String var1, float var2, float var3, float var4, int var5);

   void texture(int var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, float var9, int var10);

   void scissor(float var1, float var2, float var3, float var4);

   void resetScissor();

   float width();

   float height();
}
