package dev.koth.donut.module;

import dev.koth.donut.BlockEntityScanner;
import dev.koth.donut.setting.BlockListSetting;
import dev.koth.donut.setting.BooleanSetting;
import dev.koth.donut.setting.ChoiceSetting;
import dev.koth.donut.setting.NumberSetting;

public class BlockESPModule extends Module {
  public final BlockListSetting targetBlocksSetting =
      (BlockListSetting)
          this.registerSetting(
              new BlockListSetting("Target Blocks", "Pick which blocks to highlight"));
  public final ChoiceSetting modeSetting =
      (ChoiceSetting)
          this.registerSetting(
              new ChoiceSetting(
                  "Mode", "Box style", "Outline", new String[] {"Outline", "Full"}));
  public final BooleanSetting tracersSetting =
      (BooleanSetting)
          this.registerSetting(
              new BooleanSetting("Tracers", "Lines from the view to nearby blocks", false));
  public final NumberSetting highlightAlphaSetting =
      (NumberSetting)
          this.registerSetting(
              new NumberSetting("Highlight Alpha", "Box opacity", 255.0, 0.0, 255.0, 5.0));
  public final NumberSetting rangeExtraChunksSetting =
      (NumberSetting)
          this.registerSetting(
              new NumberSetting(
                  "Range Extra Chunks",
                  "Extra scan radius beyond render distance",
                  1.0,
                  0.0,
                  4.0,
                  1.0));
  public final NumberSetting maxYLevelSetting =
      (NumberSetting)
          this.registerSetting(
              new NumberSetting(
                  "Max Y Level",
                  "Only scan blocks at or below this Y level",
                  319.0,
                  -64.0,
                  319.0,
                  1.0));

  public BlockESPModule() {
    super("Block Scanner", "Highlights chosen blocks through walls", ModuleCategory.DONUTSMP);
    this.targetBlocksSetting.update3();
  }

  @Override
  public void onTick() {
    BlockEntityScanner.scan(this);
  }

  @Override
  public void onDisable() {
    BlockEntityScanner.update();
  }
}
