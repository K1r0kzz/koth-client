package dev.koth.visuals.hud.music;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.hud.music.lyrics.Lyrics;

final class SampleTrack {
   static final String TITLE = "Violet Hour";
   static final String ARTIST = "KOTH";
   static final String ALBUM = "Nightfall Sessions";
   static final long DURATION = 46000L;
   static final Lyrics LYRICS = ClientBridge.lrcParserParse(
      "[00:03.20]Lilac light is pouring through the sky\n[00:07.40]every quiet star is burning slow\n[00:11.60]we can let the busy world go by\n[00:15.80]in the violet hour's gentle glow\n[00:20.40]\n[00:25.00]footsteps echo on the silver road\n[00:29.20]drifting softly where the rivers bend\n[00:33.40]all the colours of the night unfold\n[00:37.60]violet hour, stay until the end\n[00:42.20]\n"
   );

   private SampleTrack() {
   }
}
