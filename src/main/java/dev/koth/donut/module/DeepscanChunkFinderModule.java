package dev.koth.donut.module;

import dev.koth.donut.DeepscanNotifications;
import dev.koth.donut.DeepscanWorker;
import dev.koth.donut.DeepscanChunkRenderer;
import dev.koth.donut.setting.BooleanSetting;
import dev.koth.donut.setting.ColorSetting;

public final class DeepscanChunkFinderModule extends Module {
  public final DeepscanWorker deepscanWorker = new DeepscanWorker();
  public final ColorSetting colorSetting = (ColorSetting) this.registerSetting(
      new ColorSetting("Chunk Color", "Colour of the found chunks.", 0xFF38D9FF));
  public final ColorSetting secondColorSetting = (ColorSetting) this.registerSetting(
      new ColorSetting("Second Color", "Colour the beam blends into towards the top.", 0xFFB38CFF));
  public final BooleanSetting beamSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Beam", "A slim light beam on each found chunk.", true));
  public final BooleanSetting wallsSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Chunk Walls", "Light curtains on the chunk border.", true));

  public DeepscanChunkFinderModule() {
    super("Deepscan Chunk Finder", "It detects signals", ModuleCategory.DONUTSMP);
  }

  @Override
  public void onEnable() {
    this.deepscanWorker.update();
    DeepscanNotifications.update();
  }

  @Override
  public void onDisable() {
    this.deepscanWorker.update();
    DeepscanNotifications.update2();
    DeepscanChunkRenderer.reset();
  }

  @Override
  public void onTick() {
    this.deepscanWorker.tick();
  }
}
