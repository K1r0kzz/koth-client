package dev.koth.donut;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import dev.koth.donut.module.SusChunkFinderModule;

public final class LookupSupport3 {
  public static final float amount = 0.3F;
  public static final float amount2 = 0.45F;
  public static final float amount3 = 24.0F;
  public static final Map map = new HashMap();
  public static final Map map2 = new HashMap();
  public static long timestamp;

  public static void update() {
    map.clear();
    map2.clear();
    SusFlagRenderer.reset();
  }

  public static String getString() {
    StringBuilder builder = new StringBuilder();

    for (Entry entry : (java.lang.Iterable<Entry>) (java.lang.Iterable<?>) (map.entrySet())) {
      LookupSupport lookupSupport = (LookupSupport) entry.getValue();
      builder
          .append(new ChunkPos((Long) entry.getKey()))
          .append("{a=")
          .append(lookupSupport.amount)
          .append(",t=")
          .append(lookupSupport.amount2)
          .append(",f=")
          .append(lookupSupport.enabled)
          .append("} ");
    }

    for (Entry entry2 : (java.lang.Iterable<Entry>) (java.lang.Iterable<?>) (map2.entrySet())) {
      LookupSupport2 lookupSupport2 = (LookupSupport2) entry2.getValue();
      builder
          .append("zone")
          .append(new ChunkPos((Long) entry2.getKey()))
          .append("{a=")
          .append(lookupSupport2.amount3)
          .append(",s=")
          .append(lookupSupport2.amount)
          .append(",f=")
          .append(lookupSupport2.enabled)
          .append("} ");
    }

    return builder.toString();
  }

  public static void apply(
      Immediate immediate,
      MatrixStack matrixStack,
      Vec3d vec3d,
      SusChunkFinderModule susChunkFinderModule) {
    SuspiciousChunkScanner suspiciousChunkScanner = susChunkFinderModule.suspiciousChunkScanner;
    double doubleValue = (Double) susChunkFinderModule.renderYSetting.getValue();
    int count = ClientInitializer.getThemeManager().getColorPalette().getCount();
    float floatValue = susChunkFinderModule.fillOpacitySetting.floatValue() / 255.0F;
    boolean flag = (Boolean) susChunkFinderModule.smartModeSetting.getValue();
    int value = suspiciousChunkScanner.computeInt();
    updateTargets(suspiciousChunkScanner, flag, value);
    float floatValue2 = computeFloat();
    float floatValue3 = 1.0F - (float) Math.exp(-floatValue2 * 24.0F);
    boolean beam = susChunkFinderModule.flagStyleSetting.isSelected("Beam");
    java.util.List<SusFlagRenderer.Flag> flags = new java.util.ArrayList<>();
    Iterator iterator = map.entrySet().iterator();

    while (iterator.hasNext()) {
      Entry entry = (Entry) iterator.next();
      LookupSupport lookupSupport = (LookupSupport) entry.getValue();
      lookupSupport.amount =
          lookupSupport.amount
              + (lookupSupport.enabled ? floatValue2 / 0.3F : -floatValue2 / 0.45F);
      lookupSupport.amount = Math.clamp(lookupSupport.amount, 0.0F, 1.0F);
      if (!lookupSupport.enabled && lookupSupport.amount <= 0.0F) {
        iterator.remove();
      } else {
        double doubleValue2 = ChunkPos.getPackedX((Long) entry.getKey()) * 16.0;
        double doubleValue3 = ChunkPos.getPackedZ((Long) entry.getKey()) * 16.0;
        if (beam) {
          flags.add(new SusFlagRenderer.Flag(doubleValue2 + 8.0, doubleValue3 + 8.0, 8.0, lookupSupport.amount2, lookupSupport.amount, false, lookupSupport.chance));
          continue;
        }
        double value2 =
            VertexConsumerSupport.computeDouble(
                doubleValue, doubleValue2 + 8.0, doubleValue3 + 8.0);
        render(
            immediate,
            matrixStack,
            vec3d,
            doubleValue2,
            doubleValue3,
            doubleValue2 + 16.0,
            doubleValue3 + 16.0,
            value2,
            count,
            floatValue * lookupSupport.amount2 * lookupSupport.amount);
        if ((Boolean) susChunkFinderModule.centroidMarkerSetting.getValue()) {
          VertexConsumerSupport.render2(
              immediate,
              matrixStack,
              vec3d,
              doubleValue2 + 8.0,
              doubleValue3 + 8.0,
              value2 + 0.05,
              1.5,
              ArgbColors.withOpacity(count, 0.95F * lookupSupport.amount));
        }
      }
    }

    Iterator iterator2 = map2.entrySet().iterator();

    while (iterator2.hasNext()) {
      LookupSupport2 lookupSupport2 = (LookupSupport2) ((Entry) iterator2.next()).getValue();
      lookupSupport2.amount3 =
          lookupSupport2.amount3
              + (lookupSupport2.enabled ? floatValue2 / 0.3F : -floatValue2 / 0.45F);
      lookupSupport2.amount3 = Math.clamp(lookupSupport2.amount3, 0.0F, 1.0F);
      if (!lookupSupport2.enabled && lookupSupport2.amount3 <= 0.0F) {
        iterator2.remove();
      } else {
        lookupSupport2.value =
            lookupSupport2.value + (lookupSupport2.value3 - lookupSupport2.value) * floatValue3;
        lookupSupport2.value2 =
            lookupSupport2.value2 + (lookupSupport2.value4 - lookupSupport2.value2) * floatValue3;
        lookupSupport2.amount =
            lookupSupport2.amount + (lookupSupport2.amount2 - lookupSupport2.amount) * floatValue3;
        double doubleValue4 = lookupSupport2.amount / 2.0;
        if (beam) {
          flags.add(new SusFlagRenderer.Flag(lookupSupport2.value, lookupSupport2.value2, doubleValue4, lookupSupport2.amount4, lookupSupport2.amount3, true, lookupSupport2.chance));
          continue;
        }
        double value3 =
            VertexConsumerSupport.computeDouble(
                doubleValue, lookupSupport2.value, lookupSupport2.value2);
        render(
            immediate,
            matrixStack,
            vec3d,
            lookupSupport2.value - doubleValue4,
            lookupSupport2.value2 - doubleValue4,
            lookupSupport2.value + doubleValue4,
            lookupSupport2.value2 + doubleValue4,
            value3,
            count,
            floatValue * lookupSupport2.amount4 * lookupSupport2.amount3);
        if ((Boolean) susChunkFinderModule.centroidMarkerSetting.getValue()) {
          VertexConsumerSupport.render2(
              immediate,
              matrixStack,
              vec3d,
              lookupSupport2.value,
              lookupSupport2.value2,
              value3 + 0.05,
              2.0,
              ArgbColors.withOpacity(count, 0.95F * lookupSupport2.amount3));
        }
      }
    }

    VertexConsumerSupport.apply(immediate);
    if (beam && susChunkFinderModule.previewSetting.getValue()) addPreview(flags);
    if (beam) SusFlagRenderer.render(immediate, matrixStack, vec3d, flags, style(susChunkFinderModule));
    else SusFlagRenderer.clearLabels();
  }

  /** Preview: sample flags on every 4th chunk within 6 chunks of the player (one of them shown as a zone). */
  private static void addPreview(java.util.List<SusFlagRenderer.Flag> flags) {
    var player = net.minecraft.client.MinecraftClient.getInstance().player;
    if (player == null) return;
    ChunkPos here = player.getChunkPos();
    for (int dx = -6; dx <= 6; dx++) {
      for (int dz = -6; dz <= 6; dz++) {
        int cx = here.x + dx, cz = here.z + dz;
        if (Math.floorMod(cx, 4) != 0 || Math.floorMod(cz, 4) != 0) continue;
        boolean zone = Math.floorMod(cx + cz, 8) == 0;
        float strength = 0.55F + 0.45F * (Math.floorMod(cx * 7 + cz * 3, 5) / 4.0F);
        flags.add(new SusFlagRenderer.Flag(cx * 16 + 8.0, cz * 16 + 8.0, zone ? 16.0 : 8.0, strength, 1.0F, zone));
      }
    }
  }

  private static final SusFlagRenderer.Style STYLE = new SusFlagRenderer.Style();

  private static SusFlagRenderer.Style style(SusChunkFinderModule module) {
    SusFlagRenderer.Style style = STYLE;
    style.color = module.flagColorSetting.rgb();
    style.rainbow = module.rainbowSetting.getValue();
    style.beamHeight = module.beamHeightSetting.getValue();
    style.beamWidth = module.beamWidthSetting.floatValue();
    style.glow = module.glowSetting.floatValue();
    style.speed = module.animationSpeedSetting.floatValue();
    style.rings = module.ringsSetting.getValue();
    style.ripples = module.ripplesSetting.getValue();
    style.orbiters = module.orbitersSetting.intValue();
    style.crystals = module.crystalsSetting.getValue();
    style.particles = module.particlesSetting.getValue();
    style.chunk = module.chunkHighlightSetting.getValue();
    style.walls = module.chunkWallsSetting.getValue();
    style.helix = module.helixSetting.getValue();
    style.sunburst = module.sunburstSetting.getValue();
    style.crown = module.crownSetting.getValue();
    style.streaks = module.streaksSetting.getValue();
    style.color2 = module.secondColorSetting.rgb();
    style.gradient = module.gradientSetting.getValue();
    style.label = module.labelSetting.getValue();
    return style;
  }

  public static void render(
      Immediate immediate,
      MatrixStack matrixStack,
      Vec3d vec3d,
      double doubleValue,
      double doubleValue2,
      double doubleValue3,
      double doubleValue4,
      double doubleValue5,
      int intValue,
      float floatValue) {
    VertexConsumerSupport.render(
        immediate,
        matrixStack,
        vec3d,
        doubleValue,
        doubleValue2,
        doubleValue3,
        doubleValue4,
        doubleValue5,
        ArgbColors.withOpacity(intValue, floatValue));
  }

  public static void updateTargets(
      SuspiciousChunkScanner suspiciousChunkScanner, boolean flag, int intValue) {
    for (LookupSupport lookupSupport :
        (java.lang.Iterable<LookupSupport>) (java.lang.Iterable<?>) (map.values())) {
      lookupSupport.enabled = false;
    }

    for (LookupSupport2 lookupSupport2 :
        (java.lang.Iterable<LookupSupport2>) (java.lang.Iterable<?>) (map2.values())) {
      lookupSupport2.enabled = false;
    }

    if (flag) {
      for (WorldSignalTypeData worldSignalTypeData :
          (java.lang.Iterable<WorldSignalTypeData>)
              (java.lang.Iterable<?>) (suspiciousChunkScanner.getList3())) {
        if (worldSignalTypeData.set().size() == 1) {
          long longValue = (Long) worldSignalTypeData.set().iterator().next();
          LookupSupport lookupSupport3 =
              (dev.koth.donut.LookupSupport)
                  (map.computeIfAbsent(
                      longValue,
                      value -> {
                        return new LookupSupport();
                      }));
          lookupSupport3.enabled = true;
          lookupSupport3.amount2 = computeFloat(worldSignalTypeData.value4(), intValue);
          lookupSupport3.chance = chance(worldSignalTypeData.value4(), intValue, 1);
        } else {
          long MAX_VALUE = Long.MAX_VALUE;

          for (long longValue2 :
              (java.lang.Iterable<Long>) (java.lang.Iterable<?>) (worldSignalTypeData.set())) {
            MAX_VALUE = Math.min(MAX_VALUE, longValue2);
          }

          LookupSupport2 lookupSupport22 = (LookupSupport2) map2.get(MAX_VALUE);
          if (lookupSupport22 == null) {
            lookupSupport22 =
                new LookupSupport2(worldSignalTypeData.value(), worldSignalTypeData.value2());
            map2.put(MAX_VALUE, lookupSupport22);
          }

          lookupSupport22.enabled = true;
          lookupSupport22.value3 = worldSignalTypeData.value();
          lookupSupport22.value4 = worldSignalTypeData.value2();
          lookupSupport22.amount2 =
              Math.min(48.0F, 16.0F + (worldSignalTypeData.set().size() - 1) * 8.0F);
          lookupSupport22.amount4 = computeFloat(worldSignalTypeData.value4(), intValue);
          lookupSupport22.chance = chance(worldSignalTypeData.value4(), intValue, worldSignalTypeData.set().size());
        }
      }
    } else {
      for (WorldSignalTypeData3 worldSignalTypeData3 :
          (java.lang.Iterable<WorldSignalTypeData3>)
              (java.lang.Iterable<?>) (suspiciousChunkScanner.getList())) {
        LookupSupport chatMessageBuilder =
            (dev.koth.donut.LookupSupport)
                (map.computeIfAbsent(
                    worldSignalTypeData3.timestamp(),
                    value2 -> {
                      return new LookupSupport();
                    }));
        chatMessageBuilder.enabled = true;
        chatMessageBuilder.amount2 = 1.0F;
        chatMessageBuilder.chance = chance(worldSignalTypeData3.value(), intValue, 1);
      }
    }
  }

  /**
   * A realistic chance that a flag really hides a base, from how far its signals go past the sensitivity threshold
   * (a zone of several chunks adds a little). Just at the threshold it is about 40%; it climbs slowly and never
   * reaches 100%, because natural terrain can always look like a base.
   */
  public static float chance(double score, int threshold, int chunks) {
    if (threshold <= 0 || !(score > 0)) return -1;
    double ratio = score / threshold + 0.2 * Math.max(0, Math.min(6, chunks - 1));
    return (float) Math.min(0.95, 0.95 * (1 - Math.exp(-0.55 * ratio)));
  }

  public static float computeFloat(double doubleValue, int intValue) {
    if (intValue <= 0) {
      return 1.0F;
    }

    float floatValue = (float) ((doubleValue - intValue) / (intValue * 2.0));
    return 0.55F + 0.45F * Math.clamp(floatValue, 0.0F, 1.0F);
  }

  public static float computeFloat() {
    long timestamp2 = System.nanoTime();
    float floatValue = timestamp == 0L ? 0.016F : (float) (timestamp2 - timestamp) / 1.0E9F;
    timestamp = timestamp2;
    return Math.min(floatValue, 0.1F);
  }
}
