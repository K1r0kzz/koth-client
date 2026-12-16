package dev.koth.engine.gui;

import net.minecraft.client.gui.DrawContext;

public interface RotateQuaternionfApi {
   boolean canQuaternionfRotate(double var1, double var3, int var5, int var6, int var7, int var8, int var9);

   void updateQuaternionfRotate();

   void renderQuaternionfRotate(DrawContext var1, int var2, int var3, int var4, int var5);

   void handleQuaternionfRotate(double var1, double var3);
}
