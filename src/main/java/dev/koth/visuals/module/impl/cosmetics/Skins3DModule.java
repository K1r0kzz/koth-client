package dev.koth.visuals.module.impl.cosmetics;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.KeybindSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;

import dev.koth.visuals.module.impl.cosmetics.skins3d.SkinPreset;
import dev.koth.visuals.module.impl.cosmetics.skins3d.Skins3DRenderer;
import dev.koth.visuals.module.impl.cosmetics.skins3d.SpiderMask;
public final class Skins3DModule extends Module {
   public final ModeSetting skin = this.mode("skin", "Skin", "What you wear", SkinPreset.OWN.label, SkinPreset.labels());
   public final BooleanSetting size = this.bool("size", "Own size", "Each skin its own height and build, only for you", true);
   public final BooleanSetting hideArmor = this.bool("hide_armor", "Hide armor", "Your armor is not drawn over your skin in third person", false);
   public final NumberSetting depth = this.section("3D layer")
      .number("depth", "Depth", "How far the outer layer stands out", 1.0, 0.5, 1.5, 0.05, NumberSetting.NumberFormat.MULTIPLIER);
   public final BooleanSetting others = this.bool("others", "Other players", "Everyone's skin in 3D, not only yours", true);
   public final BooleanSetting firstPerson = this.bool("first_person", "First person", "Your sleeves in 3D on your hands", true);
   public final BooleanSetting uwuVoice = this.section("UwU Girl")
      .bool("uwu_voice", "UwU voice", "Occasionally says uwu, more often at three hunger icons or less", true);
   public final NumberSetting uwuVolume = this.number(
      "uwu_volume", "Voice volume", "Also follows the game's Players volume", 0.55, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final KeybindSetting maskKey = this.section("Spider-Man")
      .keybind("mask_key", "Mask key", "Take off and throw the mask; press again nearby to pick it up and wear it");

   public Skins3DModule() {
      super("skins_3d", "3D Skins", "Real 3D skins, and a wardrobe of new ones", "shirt", ModuleCategory.COSMETICS);
      this.uwuVoice.visibleWhen(() -> this.preset() == SkinPreset.UWU_GIRL);
      this.uwuVolume.visibleWhen(() -> this.preset() == SkinPreset.UWU_GIRL && this.uwuVoice.enabled());
      this.maskKey.visibleWhen(() -> this.preset() == SkinPreset.SPIDERMAN);
   }

   public SkinPreset preset() {
      return SkinPreset.byLabel(this.skin.get());
   }

   @Override
   protected void onDisable() {
      SpiderMask.cancelAction();
      ClientBridge.uwuVoiceStop(MinecraftClient.getInstance());
      Skins3DRenderer.release();
   }
}
