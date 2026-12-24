package dev.koth.visuals.gui;

import dev.koth.visuals.module.Module;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Relleno: el menú de KOTH no se porta. */
public final class ClickGuiScreen extends Screen {
   private ClickGuiScreen() {
      super(Text.empty());
   }

   public static ClickGuiScreen studio(Screen parent, Module module) {
      return null;
   }
}
