package dev.koth.addon.fx.module.impl.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.koth.addon.fx.module.ClientModule;
import dev.koth.addon.fx.module.ModuleCategory;
import dev.koth.addon.fx.module.setting.BooleanSetting;
import dev.koth.addon.fx.module.setting.ColorSetting;
import dev.koth.addon.fx.module.setting.ModeSetting;
import dev.koth.addon.fx.module.setting.NumberSetting;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.ColorHelper;

@Environment(EnvType.CLIENT)
public final class HandAuraModule extends ClientModule {
   public static volatile HandAuraModule active;
   private static final String COLOR_THEME = "Theme";
   private static final String COLOR_MANUAL = "Manual";
   private static final int WHITE = -1;
   private static final float SHEEN_LIFT = 0.55F;
   private static final long BREATH_NANOS = 3200000000L;
   private static final long SHEEN_NANOS = 4400000000L;
   private final ModeSetting style = this.addSetting("style", new ModeSetting("Style", "Galaxy", "Galaxy", "Bloom", "Outline"));
   private final ModeSetting colorMode = this.addSetting("color", new ModeSetting("Color", "Theme", "Theme", "Manual"));
   private final ColorSetting glowColor = this.addSetting("glow-color", new ColorSetting("Glow Color", -13338378));
   private final NumberSetting aura = this.addSetting("aura", new NumberSetting("Aura", 65.0F, 0.0F, 100.0F).step(5.0F));
   private final NumberSetting reach = this.addSetting("reach", new NumberSetting("Reach", 12.0F, 2.0F, 32.0F).step(1.0F));
   private final NumberSetting rim = this.addSetting("rim", new NumberSetting("Rim", 40.0F, 0.0F, 100.0F).step(5.0F));
   private final NumberSetting sheen = this.addSetting("sheen", new NumberSetting("Sheen", 25.0F, 0.0F, 100.0F).step(5.0F));
   private final ColorSetting sheenColor = this.addSetting("sheen-color", new ColorSetting("Sheen Color", -3153665));
   private final NumberSetting galaxyFill = this.addSetting("galaxy-fill", new NumberSetting("Galaxy Fill", 85.0F, 0.0F, 100.0F).step(5.0F));
   private final NumberSetting stars = this.addSetting("stars", new NumberSetting("Stars", 70.0F, 0.0F, 100.0F).step(5.0F));
   private final NumberSetting bloom = this.addSetting("bloom", new NumberSetting("Bloom", 60.0F, 0.0F, 100.0F).step(5.0F));
   private final BooleanSetting breathe = this.addSetting("breathe", new BooleanSetting("Breathe", true));

   public HandAuraModule() {
      super("hand-aura", "Hand Aura", "Wraps your hand and held item in a glow: a starry galaxy fill, a bright bloom or a clean outline.", ModuleCategory.VISUALS);
      this.glowColor.visibleWhen(this::manual);
      this.reach.visibleWhen(() -> this.aura.get() > 0.0F);
      this.sheenColor.visibleWhen(() -> this.sheen.get() > 0.0F && this.manual());
      this.galaxyFill.visibleWhen(() -> this.style.is("Galaxy"));
      this.stars.visibleWhen(() -> this.style.is("Galaxy"));
      this.bloom.visibleWhen(() -> !this.style.is("Outline"));
   }

   @Override
   protected void onEnable() {
      HandAuraPass.resetFailure();
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
      try {
         if (RenderSystem.isOnRenderThread()) {
            HandAuraPass.release();
         } else {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null) {
               mc.execute(HandAuraModule::releaseIfOff);
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private static void releaseIfOff() {
      if (active == null) {
         HandAuraPass.release();
      }
   }

   public static boolean beginCapture() {
      try {
         HandAuraModule module = active;
         return module != null && module.shows() && HandAuraPass.begin();
      } catch (Throwable ignored) {
         return false;
      }
   }

   public static void endCapture(boolean drawn) {
      if (HandAuraPass.end() && drawn) {
         try {
            HandAuraModule module = active;
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc == null || mc.getFramebuffer() == null) {
               return;
            }
            float scale = Math.max(1.0F, mc.getFramebuffer().textureHeight / 1080.0F);
            if (module == null) {
               HandAuraPass.compose(-1, 0.0F, 2.0F, 0.0F, 2.0F * scale, -1, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
            } else {
               long now = System.nanoTime();
               float phase = (float)(now % 4400000000L / 4.4E9);
               int glow = module.glowArgb();
               HandAuraPass.compose(
                  glow,
                  module.auraStrength(now),
                  module.reach.get() * scale,
                  module.rim.get() / 100.0F,
                  2.0F * scale,
                  module.sheenArgb(glow),
                  module.sheen.get() / 100.0F,
                  phase,
                  module.style.is("Galaxy") ? module.galaxyFill.get() / 100.0F : 0.0F,
                  module.stars.get() / 100.0F,
                  (float)(now % 600_000_000_000L / 1.0E9),
                  module.style.is("Outline") ? 0.0F : module.bloom.get() / 100.0F
               );
            }
         } catch (Throwable ignored) {
         }
      }
   }

   private boolean manual() {
      return this.colorMode.is("Manual");
   }

   private int glowArgb() {
      return this.manual() ? this.glowColor.argb() : CosmeticAccent.argb();
   }

   private int sheenArgb(int glow) {
      return this.manual() ? this.sheenColor.argb() : ColorHelper.lerp(0.55F, glow, -1);
   }

   private boolean shows() {
      return this.aura.get() > 0.0F || this.rim.get() > 0.0F || this.style.is("Galaxy") && this.galaxyFill.get() > 0.0F;
   }

   private float auraStrength(long now) {
      float strength = this.aura.get() / 100.0F;
      if (!this.breathe.get()) {
         return strength;
      }

      double cycle = now % 3200000000L / 3.2E9;
      float swell = (float)Math.sin(cycle * Math.PI);
      return strength * (0.6F + 0.4F * swell * swell);
   }
}
