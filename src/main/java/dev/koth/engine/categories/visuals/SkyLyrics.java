package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;

final class SkyLyrics {
   final BooleanSetting enabled = new BooleanSetting("Sky Lyrics", "Display synchronized lyrics in the sky.", true);
   final BooleanSetting follow = new BooleanSetting("Sky Follow", "Smoothly follow the camera horizontally.", true);
   final BooleanSetting title = new BooleanSetting("Sky Title", "Show the song title above the lyrics.", true);
   final DoubleSetting height = new DoubleSetting("Sky Height", "Elevation above the horizon in degrees.", 28.0, 0.0, 75.0, 1.0);
   final DoubleSetting size = new DoubleSetting("Sky Size", "Size of lyrics in the sky.", 1.0, 0.4, 2.5, 0.1);
   final DoubleSetting opacity = new DoubleSetting("Sky Opacity", "Maximum text opacity.", 0.9, 0.1, 1.0, 0.05);
   final BooleanSetting emojis = new BooleanSetting("Sky Emojis", "Show emoji matched to lyrics.", true);
   final EnumSetting emojiStyle = new EnumSetting("Sky Emoji Style", "Position of lyric emoji.", "Behind", "Beside", "Behind", "Replace Word");
   final DoubleSetting emojiSize = new DoubleSetting("Sky Emoji Size", "Size of lyric emoji.", 1.35, 0.3, 3.0, 0.05);
   final DoubleSetting titleSize = new DoubleSetting("Sky Title Size", "Size of the song title.", 1.0, 0.3, 3.0, 0.05);
   final DoubleSetting glow = new DoubleSetting("Sky Glow", "Strength of the glow behind the lyrics.", 0.6, 0.0, 1.0, 0.05);
   final ColorSetting textColor = new ColorSetting("Sky Text Color", "Color of the lyrics.", -1);
   final ColorSetting titleColor = new ColorSetting("Sky Title Color", "Color of the song title.", -1447442);
   final ColorSetting glowColor = new ColorSetting("Sky Glow Color", "Color of the glow.", 0xFFFFF4E6);

   void reset() {
      dev.koth.engine.skylyrics.SkyLyrics.reset();
   }
}
