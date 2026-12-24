package dev.koth.engine.skylyrics;

import dev.koth.engine.categories.visuals.SpotifyHUD;

public record SkyLyricsSource(
   String title,
   boolean playing,
   String currentLine,
   /** How much of the line has been sung, 0 to 1. */
   float sung,
   boolean skyFollow,
   boolean skyTitle,
   float skyHeight,
   float skySize,
   float skyOpacity,
   boolean skyEmojis,
   SkyLyricsSource.SkyEmojiStyle skyEmojiStyle,
   float skyEmojiSize,
   float skyTitleSize,
   float skyGlow,
   int skyTextColor,
   int skyTitleColor,
   int skyGlowColor
) {
   public static SkyLyricsSource active() {
      return SpotifyHUD.skyLyricsSnapshot();
   }

   public boolean skyLyrics() {
      return true;
   }

   public static enum SkyEmojiStyle {
      BESIDE,
      BEHIND,
      REPLACE_WORD;
   }
}
