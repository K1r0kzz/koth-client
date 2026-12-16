package dev.koth.combatengine.client.gfx.window;

public interface WindowSystem {
   long currentContextWindow();

   void makeContextCurrent(long var1);

   void setSwapInterval(int var1);

   void swapBuffers(long var1);

   int refreshRate(long var1);
}
