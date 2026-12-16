package dev.koth.combatengine.client.render.ui;

import net.minecraft.client.MinecraftClient;

public final class GuiDimensions {
   public static final double SCALE = 2.0;

   private GuiDimensions() {
   }

   public static int width() {
      return (int)Math.ceil(MinecraftClient.getInstance().getWindow().getFramebufferWidth() / 2.0);
   }

   public static int height() {
      return (int)Math.ceil(MinecraftClient.getInstance().getWindow().getFramebufferHeight() / 2.0);
   }
}
