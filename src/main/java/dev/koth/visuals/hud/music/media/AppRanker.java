package dev.koth.visuals.hud.music.media;

import java.util.Locale;

final class AppRanker {
   private AppRanker() {
   }

   static int rank(String appId, boolean playing, boolean isMusic, boolean spotifyOnly) {
      String lowerAppId = appId.toLowerCase(Locale.ROOT);
      if (lowerAppId.contains("spotify")) {
         return playing ? 4 : 1;
      } else if (!playing) {
         return 0;
      } else if (!spotifyOnly) {
         return 2;
      } else {
         boolean isBrowser = lowerAppId.contains("chrome")
            || lowerAppId.contains("msedge")
            || lowerAppId.contains("firefox")
            || lowerAppId.contains("brave")
            || lowerAppId.contains("opera")
            || lowerAppId.contains("vivaldi");
         return isBrowser && isMusic ? 2 : 0;
      }
   }
}
