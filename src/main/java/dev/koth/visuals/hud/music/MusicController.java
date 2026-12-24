package dev.koth.visuals.hud.music;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.hud.music.media.MediaCommand;
import dev.koth.visuals.hud.music.media.MediaManager;
import dev.koth.visuals.hud.music.media.NowPlaying;
import dev.koth.visuals.hud.music.lyrics.Lyrics;
import dev.koth.visuals.hud.music.lyrics.LyricsService;
import dev.koth.visuals.client.nickhider.TextProcessor;
import dev.koth.visuals.render.Renderer;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import dev.koth.visuals.annotations.Nullable;

public final class MusicController {
   private static final MusicController INSTANCE = new MusicController();
   private static final long LOOKUP_DELAY = 350000000L;
   private static final long[] RETRY_AFTER = new long[]{3L, 6L, 12L, 20L, 30L};
   private static final long LENGTH_CHANGED = 2000L;
   private static final long[] WORDS_AGAIN = new long[]{20L, 45L, 90L};
   private static final long VOLUME_EVERY = 40000000L;
   private final PlaybackState live = new PlaybackState(false, new AlbumArt());
   private final PlaybackState sample = new PlaybackState(true, null);
   private long frame = -1L;
   @Nullable
   private LyricsService service;
   @Nullable
   private CompletableFuture<Lyrics> lookup;
   private long lookupAt;
   private long lookupLength;
   private long retryAt;
   private int retries;
   private boolean partial;
   private long wordsAt = Long.MAX_VALUE;
   private int wordsTries;
   private boolean devSample;
   private boolean devSync;
   private boolean devLookups;
   private long devLookupAt;
   private long devSyncAt;
   private long devSyncBase = Long.MIN_VALUE;
   private final Map<String, String> shown = new HashMap<>();
   private long shownAt;

   private MusicController() {
      MediaManager.get().logTo(container -> KothBase.LOGGER.warn("Spotify Player: {}", container));
      this.sample.track = new PlaybackState.TrackInfo("sample", "Violet Hour", "KOTH", "Nightfall Sessions", 46000L);
      this.sample.lyrics = SampleTrack.LYRICS;
      this.sample.lyricsState = PlaybackState.LyricsStatus.READY;
      this.sample.playing = true;
      this.sample.volume = 0.72F;
      this.sample.controls = 255;
      this.sample.shuffle = true;
      this.sample.position = 1800.0;
   }

   public static MusicController get() {
      return INSTANCE;
   }

   public PlaybackState live() {
      return this.live;
   }

   public PlaybackState sample() {
      return this.sample;
   }

   public PlaybackState pick(boolean editing) {
      return !this.devSample && (!editing || this.live.track != null) ? this.live : this.sample;
   }

   public void devSample(boolean devSample) {
      this.devSample = devSample;
   }

   public void devSync(boolean devSync) {
      this.devSync = devSync;
      this.devSyncBase = Long.MIN_VALUE;
   }

   public void devLookups(boolean devLookups) {
      this.devLookups = devLookups;
   }

   public void keepAlive(boolean enabled) {
      MediaManager.get().keepAlive(enabled);
   }

   static double timingMillis() {
      return 0.0;
   }

   public String shown(String text) {
      long now = System.nanoTime();
      if (now - this.shownAt > 3000000000L) {
         this.shown.clear();
         this.shownAt = now;
      }

      return this.shown.computeIfAbsent(text, TextProcessor::plain);
   }

   public void frame() {
      Renderer renderer = Renderer.get();
      if (renderer.frame() != this.frame) {
         this.frame = renderer.frame();
         float delta = renderer.delta();
         float time = renderer.time();
         long now = System.nanoTime();
         this.updateLive(now, delta, time);
         this.updateSample(delta, time);
      }
   }

   private void updateLive(long volumeSentAt, float amount, float now) {
      PlaybackState state = this.live;
      MediaManager media = MediaManager.get();
      media.spotifyOnly(false);
      NowPlaying nowPlaying = media.state();
      if (nowPlaying != null && !nowPlaying.title().isBlank()) {
         String text = nowPlaying.app() + "\n" + nowPlaying.title() + "\n" + nowPlaying.artist() + "\n" + nowPlaying.album();
         if (state.track == null || !text.equals(state.track.key())) {
            this.newTrack(state, text, volumeSentAt);
         }

         state.track = new PlaybackState.TrackInfo(text, nowPlaying.title(), nowPlaying.artist(), nowPlaying.album(), nowPlaying.durationMs());
         state.controls = nowPlaying.controls();
         if (state.playWanted >= 0 && (state.playWanted == 1 == nowPlaying.playing() || volumeSentAt > state.playWantedUntil)) {
            state.playWanted = -1;
         }

         state.playing = state.playWanted >= 0 ? state.playWanted == 1 : nowPlaying.playing();
         if (state.shuffleWanted >= 0 && (state.shuffleWanted == 1 == (nowPlaying.shuffle() == 1) || volumeSentAt > state.shuffleWantedUntil)) {
            state.shuffleWanted = -1;
         }

         state.shuffle = state.shuffleWanted >= 0 ? state.shuffleWanted == 1 : nowPlaying.shuffle() == 1;
         if (state.repeatWanted != null && (state.repeatWanted == nowPlaying.repeat() || volumeSentAt > state.repeatWantedUntil)) {
            state.repeatWanted = null;
         }

         state.repeat = state.repeatWanted != null ? state.repeatWanted : nowPlaying.repeat();
         state.clock.report(nowPlaying.positionMs(), state.playing, nowPlaying.anchorNanos());
         state.position = Math.max(0.0, Math.min(nowPlaying.durationMs() > 0L ? nowPlaying.durationMs() : Double.MAX_VALUE, state.clock.update(volumeSentAt)));
         if (this.devSync) {
            this.logSync(state, nowPlaying, volumeSentAt);
         }

         if (state.volumeToSend >= 0.0F && volumeSentAt - state.volumeSentAt > VOLUME_EVERY) {
            media.send(new MediaCommand.SetVolume(state.volumeToSend));
            state.volumeToSend = -1.0F;
            state.volumeSentAt = volumeSentAt;
         }

         float volume = media.volume();
         if (state.volumeWanted >= 0.0F && (volumeSentAt > state.volumeWantedUntil || Math.abs(volume - state.volumeWanted) < 0.005F)) {
            state.volumeWanted = -1.0F;
         }

         state.volume = state.volumeWanted >= 0.0F ? state.volumeWanted : volume;
         state.muted = media.muted();
         float peak = media.peak();
         float decibels = 20.0F * (float)Math.log10(Math.max(peak, 1.0E-5F));
         this.level(state, state.playing ? Math.max(0.0F, Math.min(1.0F, (decibels + 44.0F) / 44.0F)) : 0.0F, amount, now);
         MediaManager.ArtData artwork = media.artwork();
         if (state.art != null) {
            state.art.want(text);
            if (artwork != null && artwork.track() == nowPlaying.track()) {
               state.art.offer(text, artwork.data());
            }

            state.art.update(amount);
         }

         this.updateLyrics(state, nowPlaying, volumeSentAt);
      } else {
         if (state.track != null) {
            state.track = null;
            state.clock.reset();
            state.lyrics = Lyrics.NONE;
            state.lyricsState = PlaybackState.LyricsStatus.LOADING;
            this.lookup = null;
            if (state.art != null) {
               state.art.clear();
            }
         }

         state.level = 0.0F;
         if (state.art != null) {
            state.art.update(amount);
         }
      }
   }

   private void newTrack(PlaybackState state, String now, long volumeSentAt) {
      state.clock.reset();
      state.lyrics = Lyrics.NONE;
      state.lyricsState = PlaybackState.LyricsStatus.LOADING;
      this.lookup = null;
      this.lookupAt = volumeSentAt + LOOKUP_DELAY;
      this.retries = 0;
      this.partial = false;
      this.wordsAt = Long.MAX_VALUE;
      this.wordsTries = 0;
      if (state.track != null) {
         state.skipDirection = volumeSentAt - state.askedAt < 2000000000L ? state.askedDirection : 1;
         state.skips++;
      }
   }

   private void updateLyrics(PlaybackState playbackState, NowPlaying now, long lookupAt) {
      boolean state = this.lookup != null || playbackState.lyricsState == PlaybackState.LyricsStatus.READY;
      if (state && Math.abs(now.durationMs() - this.lookupLength) > LENGTH_CHANGED && !playbackState.lyrics.synced()) {
         this.lookup = null;
         playbackState.lyrics = Lyrics.NONE;
         playbackState.lyricsState = PlaybackState.LyricsStatus.LOADING;
         this.lookupAt = lookupAt;
      }

      boolean media = playbackState.lyricsState == PlaybackState.LyricsStatus.OFFLINE || this.partial;
      boolean nowPlaying = playbackState.lyricsState == PlaybackState.LyricsStatus.LOADING || media && lookupAt > this.retryAt;
      boolean key = playbackState.lyricsState == PlaybackState.LyricsStatus.READY && !this.partial && playbackState.lyrics.synced() && !playbackState.lyrics.wordTimed();
      if (key && this.lookup == null && lookupAt > this.wordsAt) {
         this.wordsAt = this.wordsTries < WORDS_AGAIN.length ? lookupAt + WORDS_AGAIN[this.wordsTries++] * 1000000000L : Long.MAX_VALUE;
         nowPlaying = this.service().wordsPending(new LyricsService.Request(now.title(), now.artist(), now.album(), now.durationMs()));
      }

      if (nowPlaying && this.lookup == null && lookupAt >= this.lookupAt) {
         this.lookup = this.service().lookup(new LyricsService.Request(now.title(), now.artist(), now.album(), now.durationMs()));
         this.lookupLength = now.durationMs();
         if (this.devLookups) {
            this.devLookupAt = lookupAt;
            KothBase.LOGGER
               .info(
                  String.format(
                     Locale.ROOT,
                     "Spotify dev: looking up \"%s\" by \"%s\" (%d ms long), try %d",
                     now.title(),
                     now.artist(),
                     now.durationMs(),
                     this.retries + 1
                  )
               );
         }
      }

      CompletableFuture volume = this.lookup;
      if (volume != null && volume.isDone()) {
         this.lookup = null;

         try {
            Lyrics peak = (Lyrics)volume.join();
            if (playbackState.lyricsState != PlaybackState.LyricsStatus.READY || this.partial || peak.wordTimed() || !playbackState.lyrics.synced()) {
               playbackState.lyrics = peak;
            }

            if (playbackState.lyricsState != PlaybackState.LyricsStatus.READY) {
               this.wordsAt = lookupAt + WORDS_AGAIN[0] * 1000000000L;
            }

            playbackState.lyricsState = PlaybackState.LyricsStatus.READY;
            this.partial = false;
            if (this.devLookups) {
               KothBase.LOGGER
                  .info(
                     String.format(
                        Locale.ROOT,
                        "Spotify dev: lyrics %s, %d lines%s, after %d ms",
                        playbackState.lyrics.kind(),
                        playbackState.lyrics.lines().size(),
                        playbackState.lyrics.wordTimed() ? " (words timed)" : "",
                        (lookupAt - this.devLookupAt) / 1000000L
                     )
                  );
            }
         } catch (CancellationException cancellationException) {
         } catch (RuntimeException exception) {
            Lyrics decibels = exception.getCause() instanceof LyricsService.FetchException artwork ? artwork.found() : Lyrics.NONE;
            if (decibels.kind() != Lyrics.Kind.NONE) {
               playbackState.lyrics = decibels;
               playbackState.lyricsState = PlaybackState.LyricsStatus.READY;
               this.partial = true;
            } else if (!this.partial && (playbackState.lyricsState != PlaybackState.LyricsStatus.READY || !playbackState.lyrics.synced())) {
               playbackState.lyricsState = PlaybackState.LyricsStatus.OFFLINE;
            }

            this.retryAt = lookupAt + RETRY_AFTER[Math.min(this.retries, RETRY_AFTER.length - 1)] * 1000000000L;
            this.retries++;
            if (this.devLookups) {
               KothBase.LOGGER
                  .info(
                     String.format(
                        Locale.ROOT,
                        "Spotify dev: lyrics sources unreachable after %d ms (%s; meanwhile %s), asking again in %d s",
                        (lookupAt - this.devLookupAt) / 1000000L,
                        exception.getCause() != null ? exception.getCause().getMessage() : exception.getMessage(),
                        decibels.kind(),
                        (this.retryAt - lookupAt) / 1000000000L
                     )
                  );
            }
         }
      }
   }

   private void logSync(PlaybackState playbackState, NowPlaying now, long devSyncAt) {
      long state = now.anchorNanos() / 1000000L - now.positionMs();
      boolean nowPlaying = this.devSyncBase == Long.MIN_VALUE || Math.abs(state - this.devSyncBase) > 2L;
      if (nowPlaying || devSyncAt - this.devSyncAt >= 100000000L) {
         this.devSyncAt = devSyncAt;
         KothBase.LOGGER
            .info(
               String.format(
                  Locale.ROOT,
                  "Spotify sync: wall %d shown %.0f reported %d lyrics %.0f %s%s",
                  System.currentTimeMillis(),
                  playbackState.position,
                  now.positionAt(devSyncAt),
                  playbackState.lyricsTime(),
                  now.playing() ? "playing" : "paused",
                  nowPlaying && this.devSyncBase != Long.MIN_VALUE ? String.format(Locale.ROOT, " report moved %+d ms", state - this.devSyncBase) : ""
               )
            );
         this.devSyncBase = state;
      }
   }

   private void updateSample(float amount, float now) {
      PlaybackState sample = this.sample;
      if (sample.playing) {
         sample.position += amount * 1000.0;
         if (sample.position >= 46000.0) {
            sample.position -= 46000.0;
         }
      }

      float beat = (float)Math.pow(Math.max(0.0, Math.sin(now * Math.PI * 2.0 * 1.35)), 3.0);
      float state = sample.playing ? 0.45F + 0.3F * beat + 0.12F * (float)Math.sin(now * 0.9) : 0.0F;
      this.level(sample, state, amount, now);
   }

   private void level(PlaybackState playbackState, float maxLevel, float amount, float now) {
      float state = maxLevel > playbackState.level ? 22.0F : 5.5F;
      playbackState.level = playbackState.level + (maxLevel - playbackState.level) * Math.min(1.0F, state * amount);

      for (int media = 0; media < playbackState.bars.length; media++) {
         float nowPlaying = 0.5F + 0.5F * (float)(Math.sin(now * (7.3 + media * 2.9) + media * 1.7) * Math.sin(now * (3.1 + media * 1.3) + media));
         float key = playbackState.playing ? Math.max(0.14F, playbackState.level * (0.45F + 0.55F * nowPlaying)) : 0.14F;
         float volume = key > playbackState.bars[media] ? 26.0F : 7.0F;
         playbackState.bars[media] = playbackState.bars[media] + (key - playbackState.bars[media]) * Math.min(1.0F, volume * amount);
      }
   }

   private LyricsService service() {
      if (this.service == null) {
         String text = FabricLoader.getInstance()
            .getModContainer("kothclient")
            .map(container -> container.getMetadata().getVersion().getFriendlyString())
            .orElse("dev");
         Path now = FabricLoader.getInstance().getGameDir().resolve("kothgfx").resolve("cache").resolve("lyrics");
         this.service = new LyricsService(
            "KOTH/" + text + " (Minecraft mod; Spotify Player lyrics)", now, container -> KothBase.LOGGER.warn("Spotify Player: {}", container)
         );
      }

      return this.service;
   }

   @Nullable
   public String problem() {
      return switch (MediaManager.get().health()) {
         case UNSUPPORTED -> "The Spotify Player works on Windows 10 and 11";
         case FAILED -> "Windows' media controls are not available";
         default -> null;
      };
   }
}
