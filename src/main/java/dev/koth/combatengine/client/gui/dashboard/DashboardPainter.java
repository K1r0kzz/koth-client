package dev.koth.combatengine.client.gui.dashboard;

import dev.koth.combatengine.client.render.font.FontAsset;

public interface DashboardPainter {
   void backdropPanel(float var1, float var2, float var3, float var4, float var5, int var6, float var7, int var8);

   void panel(float var1, float var2, float var3, float var4, float var5, int var6, float var7, int var8);

   void roundedRect(float var1, float var2, float var3, float var4, float var5, int var6);

   float textWidth(FontAsset var1, CharSequence var2, float var3);

   void text(FontAsset var1, CharSequence var2, float var3, float var4, float var5, int var6);

   void icon(DashboardIcon var1, float var2, float var3, float var4, float var5, float var6, int var7);
}
