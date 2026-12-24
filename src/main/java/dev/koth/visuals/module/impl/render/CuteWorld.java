package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;

public final class CuteWorld extends Module {
   public final BooleanSetting players;
   public final BooleanSetting mobs;
   public final ModeSetting expression;
   public final BooleanSetting blush;
   public final BooleanSetting adapt;
   public final NumberSetting softness;
   public final BooleanSetting scenery;
   public final ModeSetting palette;
   public final BooleanSetting hearts;
   public final NumberSetting amount;

   public CuteWorld() {
      super("cute_world", "Cute World", "Sparkling eyes, rosy cheeks and a world full of little smiles", "heart", ModuleCategory.RENDER);
      this.section("Little faces");
      this.players = this.bool("players", "Player faces", "Give each player's own skin a cute expression", true);
      this.mobs = this.bool("mobs", "Mob faces", "Cute creatures, from creepers to cows", true);
      this.expression = this.mode("expression", "Expression", "Choose their little personality", "Sparkle", new String[]{"Sparkle", "Happy", "Sleepy"});
      this.blush = this.bool("blush", "Rosy cheeks", "A soft touch of pink beneath the eyes", true);
      this.adapt = this.bool("adapt", "Read skin colours", "Use the face's own skin tone and eye colour; keep hair and clothes", true);
      this.softness = this.number("softness", "Plush colours", "Soften mob textures into pastels", 0.3, 0.0, 0.7, 0.05, NumberSetting.NumberFormat.PERCENT);
      this.section("A softer world");
      this.scenery = this.bool("scenery", "Pastel scenery", "Candy-coloured leaves, soft grass, water, sky and clouds", true);
      this.palette = this.mode("palette", "Palette", "The colours of your little world", "Sakura", new String[]{"Sakura", "Peach", "Lavender"});
      this.section("A little love");
      this.hearts = this.bool("hearts", "Hearts & sparkles", "Occasional hearts over creatures and sparkles in the air", true);
      this.amount = this.number("amount", "Sprinkles", "How often little hearts and sparkles appear", 0.5, 0.1, 1.0, 0.1, NumberSetting.NumberFormat.PERCENT);
      this.amount.visibleWhen(this.hearts::get);
      this.palette.visibleWhen(this.scenery::get);
      this.softness.visibleWhen(this.mobs::get);
      this.adapt.visibleWhen(this.players::get);
   }
}
