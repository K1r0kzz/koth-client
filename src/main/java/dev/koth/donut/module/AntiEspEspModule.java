package dev.koth.donut.module;

import dev.koth.donut.AntiEspRenderer;
import dev.koth.donut.AntiEspScanner;
import dev.koth.donut.setting.BooleanSetting;
import dev.koth.donut.setting.ColorSetting;

/**
 * DonutSMP's anti-ESP sends the bottom of the world (Y -63) as plain deepslate. A chunk that comes with anything else
 * there was sent unmasked, which usually means a player has been there. After a relog this shows which chunks around
 * you are still unmasked.
 */
public final class AntiEspEspModule extends Module {
  public final AntiEspScanner scanner = new AntiEspScanner();
  public final ColorSetting colorSetting = (ColorSetting) this.registerSetting(
      new ColorSetting("Chunk Color", "Main colour of the unmasked chunks.", 0xFF7FD4FF));
  public final ColorSetting secondColorSetting = (ColorSetting) this.registerSetting(
      new ColorSetting("Second Color", "Colour the waves fade into.", 0xFF2F6BFF));
  public final BooleanSetting wallsSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Chunk Walls", "Light curtains on the chunk border.", true));
  public final BooleanSetting notifySetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Notify", "A KOTH notice when new unmasked chunks show up.", true));

  public AntiEspEspModule() {
    super("Anti ESP ESP", "Shows chunks the server sent without its anti-ESP", ModuleCategory.DONUTSMP);
  }

  @Override
  public void onEnable() {
    scanner.reset();
  }

  @Override
  public void onDisable() {
    scanner.reset();
    AntiEspRenderer.reset();
  }

  @Override
  public void onTick() {
    scanner.tick(this);
  }
}
