package dev.koth.donut.module;

import dev.koth.donut.LookupSupport3;
import dev.koth.donut.SuspiciousChunkScanner;
import dev.koth.donut.setting.BooleanSetting;
import dev.koth.donut.setting.ChoiceSetting;
import dev.koth.donut.setting.ColorSetting;
import dev.koth.donut.setting.NumberSetting;

public class SusChunkFinderModule extends Module {
  public final NumberSetting sensitivitySetting =
      (NumberSetting)
          this.registerSetting(
              new NumberSetting(
                      "Sensitivity",
                      "Higher = stricter: more weighted evidence before a chunk flags",
                      3.0,
                      1.0,
                      10.0,
                      1.0)
                  .withFormatter(
                      doubleValue -> {
                        return (int) doubleValue + " (" + (int) doubleValue * 5 + ")";
                      }));
  public final BooleanSetting amethystSetting =
      (BooleanSetting)
          this.registerSetting(
              new BooleanSetting(
                  "Amethyst",
                  "Hidden grown clusters via block-light halo detection",
                  true));
  public final BooleanSetting kelpSetting =
      (BooleanSetting)
          this.registerSetting(
              new BooleanSetting("Kelp", "Fully grown / unusually tall kelp columns", true));
  public final BooleanSetting bambooSetting =
      (BooleanSetting)
          this.registerSetting(
              new BooleanSetting("Bamboo", "Fully grown, max-height bamboo", true));
  public final BooleanSetting berriesSetting =
      (BooleanSetting)
          this.registerSetting(
              new BooleanSetting("Berries", "Sweet berry bushes at max growth stage", true));
  public final BooleanSetting vinesSetting =
      (BooleanSetting)
          this.registerSetting(
              new BooleanSetting("Vines", "Vines grown far down from their support", true));
  public final BooleanSetting dripstoneSetting =
      (BooleanSetting)
          this.registerSetting(
              new BooleanSetting(
                  "Dripstone", "Dripstone spikes longer than natural generation", true));
  public final BooleanSetting beehiveSetting =
      (BooleanSetting)
          this.registerSetting(
              new BooleanSetting(
                  "Beehives", "Bee nests and hives full of honey: bees worked there a long time", true));
  public final NumberSetting scanSpeedSetting =
      (NumberSetting)
          this.registerSetting(
              new NumberSetting("Scan Speed", "Chunks scanned per tick", 10.0, 2.0, 24.0, 1.0));
  public final NumberSetting renderYSetting =
      (NumberSetting)
          this.registerSetting(
              new NumberSetting(
                  "Render Y",
                  "Height the flat chunk highlights render at",
                  100.0,
                  -64.0,
                  320.0,
                  1.0));
  public final NumberSetting fillOpacitySetting =
      (NumberSetting)
          this.registerSetting(
              new NumberSetting(
                  "Fill Opacity", "Fill opacity of the chunk quads", 90.0, 0.0, 255.0, 1.0));
  public final BooleanSetting smartModeSetting =
      (BooleanSetting)
          this.registerSetting(
              new BooleanSetting(
                  "Smart Mode", "Merge nearby flags into zones with a centroid marker", true));
  public final NumberSetting mergeRadiusSetting =
      (NumberSetting)
          this.registerSetting(
              new NumberSetting(
                  "Merge Radius",
                  "Flags within this many chunks merge into one zone",
                  3.0,
                  1.0,
                  8.0,
                  1.0,
                  " ch"));
  public final BooleanSetting centroidMarkerSetting =
      (BooleanSetting)
          this.registerSetting(
              new BooleanSetting(
                  "Centroid Marker",
                  "Mark each zone's weighted centre — the likely base spot",
                  true));
  public final BooleanSetting showOnRadarSetting =
      (BooleanSetting)
          this.registerSetting(
              new BooleanSetting(
                  "Show on Radar",
                  "Pulse sus zones on the Radar; far zones clamp to the edge",
                  true));
  public final ChoiceSetting notificationsSetting =
      (ChoiceSetting)
          this.registerSetting(
              new ChoiceSetting(
                  "Notifications",
                  "Announce each new zone once; Off disables messages and sounds",
                  "Toast",
                  new String[] {"Toast", "Chat", "Off"}));
  public final BooleanSetting notificationSoundSetting =
      (BooleanSetting)
          this.registerSetting(
              new BooleanSetting(
                  "Notification Sound", "Play a sound when a new zone toast appears", true));
  // Beam look (see SusFlagRenderer).
  public final ChoiceSetting flagStyleSetting = (ChoiceSetting) this.registerSetting(
      new ChoiceSetting("Flag Style", "Beam: light beam with animated rings. Classic: flat squares.", "Beam", new String[] {"Beam", "Classic"}));
  public final ColorSetting flagColorSetting = (ColorSetting) this.registerSetting(
      new ColorSetting("Flag Color", "Colour of the beams, rings and lights.", 0xFFFF3355));
  public final ColorSetting secondColorSetting = (ColorSetting) this.registerSetting(
      new ColorSetting("Second Color", "Colour the beam blends into towards the top.", 0xFFFFB347));
  public final BooleanSetting gradientSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Gradient", "Blend the beam from Flag Color at the foot to Second Color at the top.", true));
  public final BooleanSetting rainbowSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Rainbow", "Slowly cycles the flag colour.", false));
  public final NumberSetting beamHeightSetting = (NumberSetting) this.registerSetting(
      new NumberSetting("Beam Height", "Height of the beam in blocks (surer finds are taller).", 90.0, 10.0, 256.0, 1.0));
  public final NumberSetting beamWidthSetting = (NumberSetting) this.registerSetting(
      new NumberSetting("Beam Width", "Thickness of the beam.", 1.0, 0.3, 3.0, 0.1));
  public final NumberSetting glowSetting = (NumberSetting) this.registerSetting(
      new NumberSetting("Glow", "Brightness of the glow.", 1.0, 0.2, 2.0, 0.1));
  public final BooleanSetting ringsSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Rings", "Rotating rings, ticks and arrows on the ground, and halos rising up the beam.", true));
  public final BooleanSetting ripplesSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Ripples", "Shock waves spreading out from the beam.", true));
  public final NumberSetting orbitersSetting = (NumberSetting) this.registerSetting(
      new NumberSetting("Orbiters", "Glowing circles with trails flying around the chunk.", 4.0, 0.0, 12.0, 1.0));
  public final BooleanSetting crystalsSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Crystals", "Floating crystals tied to the beam.", true));
  public final BooleanSetting particlesSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Particles", "Sparks rising from the chunk.", true));
  public final BooleanSetting chunkHighlightSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Chunk Highlight", "Lights up the chunk under the beam: glowing tile, block grid, pulse and corners.", true));
  public final BooleanSetting chunkWallsSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Chunk Walls", "Light curtains on the chunk border with pillars on the corners.", true));
  public final BooleanSetting helixSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Helix", "Three ribbons of light twisting up around the beam.", true));
  public final BooleanSetting sunburstSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Sunburst", "Light rays fanning out over the ground from the beam.", true));
  public final BooleanSetting crownSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Crown", "A star of light with turning rays and a bursting ring on top of the beam.", true));
  public final BooleanSetting streaksSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Energy Streaks", "Bright streaks rushing up inside the beam.", true));
  public final BooleanSetting labelSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Label", "Name, distance and how sure the find is.", true));
  public final BooleanSetting previewSetting = (BooleanSetting) this.registerSetting(
      new BooleanSetting("Preview", "Shows sample flags on one chunk out of every 4 around you, to see the look. They are not real finds.", false));
  public final NumberSetting animationSpeedSetting = (NumberSetting) this.registerSetting(
      new NumberSetting("Animation Speed", "Speed of every animation.", 1.0, 0.2, 3.0, 0.1));

  public final SuspiciousChunkScanner suspiciousChunkScanner = new SuspiciousChunkScanner(this);

  public SusChunkFinderModule() {
    super(
        "Sus Chunk Scanner",
        "Finds long-loaded chunks — bases — via amethyst light & growth",
        ModuleCategory.DONUTSMP);
    this.notificationSoundSetting.setVisibilityCondition(
        () -> {
          return this.notificationsSetting.isSelected("Toast");
        });
  }

  @Override
  public void onTick() {
    this.suspiciousChunkScanner.update2();
  }

  @Override
  public void onDisable() {
    this.suspiciousChunkScanner.update();
    LookupSupport3.update();
  }
}
