package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public final class VisualQualityModule extends Module {
   private final EnumSetting quality = new EnumSetting("Quality", "Base quality for imported effects.", "HIGH", "LOW", "MEDIUM", "HIGH", "ULTRA");
   private final BooleanSetting adaptive = new BooleanSetting("FPS-sensitive effects", "Reduce effect cost when FPS is below the target.", true);
   private final BooleanSetting bloom = new BooleanSetting("Reduced bloom", "Disable imported-effect bloom.", false);
   private final BooleanSetting performance = new BooleanSetting("Performance mode", "Reduce imported-effect detail.", false);
   private final DoubleSetting target = new DoubleSetting("Target FPS", "FPS target for adaptive quality.", 60.0, 30.0, 10000.0, 10.0);
   private final IntegerSetting cap = new IntegerSetting("Entity cap", "Maximum number of effect entities.", 128, 16, 512);
   private final EnumSetting animation = new EnumSetting("Animation quality", "Animation detail for imported effects.", "Full", "Off", "Reduced", "Full");

   public VisualQualityModule() {
      super("Visual Performance", IconsPngType.VISUAL);
      this.addSettings(new ConfigSetting[]{this.quality, this.adaptive, this.target, this.bloom, this.cap, this.animation, this.performance});
      this.setEnabled(true);
   }

   public String quality() {
      return this.quality.getCurrentOption();
   }

   public boolean adaptive() {
      return this.adaptive.isEnabled();
   }

   public boolean reducedBloom() {
      return this.bloom.isEnabled();
   }

   public boolean performanceMode() {
      return this.performance.isEnabled();
   }

   public double target() {
      return this.target.getValue();
   }

   public int entityCap() {
      return this.cap.getValue();
   }

   public String animation() {
      return this.animation.getCurrentOption();
   }
}
