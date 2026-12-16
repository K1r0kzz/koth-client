package dev.koth.combatengine.client.rendering.api;

public interface Draw3D {
   void box(double var1, double var3, double var5, double var7, double var9, double var11, int var13);

   void line(double var1, double var3, double var5, double var7, double var9, double var11, int var13);

   void tracer(double var1, double var3, double var5, double var7, double var9, double var11, int var13);

   void particle(double var1, double var3, double var5, float var7, int var8);

   void voxel(int var1, int var2, int var3, int var4);

   void flush();

   int vertexCount();
}
