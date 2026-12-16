package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;

public class LightESP extends Module {
   private static IntSetting maxY;
   private static IntSetting minLight;
   private static ColorSetting color;
   private static BooleanSetting outline;
   private static BooleanSetting tracers;
   private static String colorTooltip;
   private static String renderTooltip;

   public LightESP() {
      super(new ModuleInfo(CatalogText.literal("Light ESP"), CatalogText.literal("Scans for out of place light sources"), ModuleCategory.RENDER, false));
   }

   @Override
   public void postInitialize() {
      maxY.onChange(this::rebuildLightSources);
      minLight.onChange(this::rebuildLightSources);
      color.onChange(this::rebuildLightSources);
      outline.onChange(() -> KothCombatClient.ChunkScanManager.setOutline(this, outline.getValue()));
      tracers.onChange(() -> KothCombatClient.ChunkScanManager.setTracers(this, tracers.getValue()));
      if (colorTooltip == null) {
         colorTooltip = "Appearance";
      }

      color.tooltip(colorTooltip);
      if (renderTooltip == null) {
         renderTooltip = "Appearance";
      }

      outline.tooltip(renderTooltip);
      tracers.tooltip(renderTooltip);
   }

   @Override
   public void onEnable() {
      super.onEnable();
      this.rebuildLightSources();
   }

   @Override
   public void onDisable() {
      super.onDisable();
      KothCombatClient.ChunkScanManager.unregister(this);
   }

   private void rebuildLightSources() {
      if (!this.isOutsideWorld() && this.isEnabled()) {
         Object2IntOpenHashMap<Block> colors = new Object2IntOpenHashMap();
         int minimum = minLight.getValue();

         for (Block block : Registries.BLOCK) {
            int luminance = block.getDefaultState().getLuminance();
            if (luminance >= minimum) {
               colors.put(block, this.packedColorForLightLevel(luminance));
            }
         }

         KothCombatClient.ChunkScanManager.register(this, colors, outline.getValue(), tracers.getValue());
      }
   }

   private float[] colorForLightLevel(int lightLevel) {
      return LightSourceColors.rgba(lightLevel, color);
   }

   private int packedColorForLightLevel(int lightLevel) {
      float[] rgba = this.colorForLightLevel(lightLevel);
      return (int)(rgba[3] * 255.0F) << 24 | (int)(rgba[0] * 255.0F) << 16 | (int)(rgba[1] * 255.0F) << 8 | (int)(rgba[2] * 255.0F);
   }

   public static void appendBootstrapSettings(LightESP Module) {
      CatalogSettings.append(Module, maxY);
      CatalogSettings.append(Module, minLight);
      CatalogSettings.append(Module, color);
      CatalogSettings.append(Module, outline);
      CatalogSettings.append(Module, tracers);
   }

   public static void assignBootstrapSettings(
      LightESP Module,
      IntSetting preparedMaxY,
      IntSetting preparedMinLight,
      BooleanSetting preparedTracers,
      BooleanSetting preparedOutline,
      ColorSetting preparedColor
   ) {
      maxY = preparedMaxY;
      minLight = preparedMinLight;
      tracers = preparedTracers;
      outline = preparedOutline;
      color = preparedColor;
   }
}
