package dev.koth.visuals.hud.music.media;

import com.sun.jna.Memory;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import java.io.ByteArrayOutputStream;
import java.util.Locale;
import dev.koth.visuals.annotations.Nullable;

final class MediaSession {
   private static final String MANAGER = "Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager";
   private static final Memory IID_MANAGER_STATICS = WinRtInterop.guid("2050C4EE-11A0-57DE-AED7-C97C70338245");
   private static final long TICKS_PER_MS = 10000L;
   private static final long SESSIONS_EVERY = 1000000000L;
   private static final long CONTROLS_EVERY = 500000000L;
   private static final long PROPERTIES_EVERY = 250000000L;
   private static final int MAX_ART = 8388608;
   @Nullable
   private Pointer manager;
   @Nullable
   private Pointer session;
   private String app = "";
   private boolean spotifyOnly = true;
   private long sessionsAt;
   private long controlsAt;
   private long propertiesAt;
   private int controls;
   private String title = "";
   private String artist = "";
   private String album = "";
   private long track;
   private boolean artPending;
   private int artTries;
   private long durationTicks = -1L;
   private long lastPositionMs = -1L;
   private NowPlaying.PlaybackStatus lastStatus = NowPlaying.PlaybackStatus.CLOSED;
   @Nullable
   byte[] art;

   boolean open() {
      return this.manager != null;
   }

   void start() throws WinRtInterop.HResultException {
      WinRtInterop.initThread();
      Pointer managerFactory = WinRtInterop.activationFactory("Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager", IID_MANAGER_STATICS);

      try {
         Pointer requestOperation = WinRtInterop.getRequired(managerFactory, 6, "RequestAsync");
         Pointer requestedManager = WinRtInterop.awaitObject(requestOperation, 5000L, "RequestAsync");
         if (requestedManager == null) {
            throw new WinRtInterop.HResultException("RequestAsync returned null", -2147467259);
         }

         this.manager = requestedManager;
      } finally {
         WinRtInterop.release(managerFactory);
      }
   }

   void close() {
      this.dropSession();
      WinRtInterop.release(this.manager);
      this.manager = null;
   }

   private void dropSession() {
      WinRtInterop.release(this.session);
      this.session = null;
      this.app = "";
      this.title = this.artist = this.album = "";
      this.durationTicks = -1L;
      this.controls = 0;
      this.artPending = false;
   }

   @Nullable
   NowPlaying poll(boolean spotifyOnly, boolean force) throws WinRtInterop.HResultException {
      Pointer manager = this.manager;
      if (manager == null) {
         return null;
      } else {
         long now = System.nanoTime();
         if (spotifyOnly != this.spotifyOnly) {
            this.spotifyOnly = spotifyOnly;
            this.sessionsAt = 0L;
         }

         if (this.session == null || force || now - this.sessionsAt > 1000000000L) {
            this.sessionsAt = now;
            this.pickSession(manager);
         }

         Pointer pointer = this.session;
         if (pointer == null) {
            return null;
         } else {
            Pointer timeline = WinRtInterop.getRequired(pointer, 8, "GetTimelineProperties");

            long startTime;
            long endTime;
            long position;
            long lastUpdated;
            try {
               startTime = WinRtInterop.getLong(timeline, 6, "StartTime");
               endTime = WinRtInterop.getLong(timeline, 7, "EndTime");
               position = WinRtInterop.getLong(timeline, 10, "Position");
               lastUpdated = WinRtInterop.getLong(timeline, 11, "LastUpdatedTime");
            } finally {
               WinRtInterop.release(timeline);
            }

            long fileTime = WinRtInterop.preciseFileTime();
            long timestamp = System.nanoTime();
            Pointer playbackInfo = WinRtInterop.getRequired(pointer, 9, "GetPlaybackInfo");

            NowPlaying.PlaybackStatus status;
            int repeatMode;
            int shuffleActive;
            try {
               status = NowPlaying.PlaybackStatus.of(WinRtInterop.getInt(playbackInfo, 7, "PlaybackStatus"));
               repeatMode = WinRtInterop.getReferenceInt(playbackInfo, 9, "AutoRepeatMode", -1);
               shuffleActive = WinRtInterop.getReferenceBoolean(playbackInfo, 11, "IsShuffleActive");
               if (force || now - this.controlsAt > 500000000L) {
                  this.controlsAt = now;
                  this.controls = readControls(playbackInfo);
               }
            } finally {
               WinRtInterop.release(playbackInfo);
            }

            long duration = endTime - startTime;
            long positionMs = (position - startTime) / 10000L;
            if (status == NowPlaying.PlaybackStatus.PLAYING && lastUpdated > 0L) {
               long elapsed = fileTime - lastUpdated;
               if (elapsed > 0L && elapsed < 36000000000L) {
                  positionMs += elapsed / 10000L;
               }
            }

            boolean changed = duration != this.durationTicks || status != this.lastStatus || this.lastPositionMs > 3000L && positionMs < 1500L;
            this.durationTicks = duration;
            this.lastStatus = status;
            this.lastPositionMs = positionMs;
            if (force || changed || this.artPending || now - this.propertiesAt > 250000000L) {
               this.propertiesAt = now;
               this.readProperties(pointer);
            }

            long durationMs = Math.max(0L, duration / 10000L);
            return new NowPlaying(
               this.app,
               this.track,
               this.title,
               this.artist,
               this.album,
               durationMs,
               Math.max(0L, positionMs),
               timestamp,
               status,
               shuffleActive,
               NowPlaying.RepeatMode.of(repeatMode),
               this.controls
            );
         }
      }
   }

   private void pickSession(Pointer manager) throws WinRtInterop.HResultException {
      Pointer selected = preferred(manager, this.spotifyOnly);
      String appId = "";
      if (selected == null && !this.spotifyOnly) {
         selected = WinRtInterop.getObject(manager, 6, "GetCurrentSession");
         if (selected == null || !playing(selected)) {
            Pointer alternative = preferred(manager, false);
            if (alternative != null) {
               WinRtInterop.release(selected);
               selected = alternative;
            }
         }

         if (selected != null) {
            appId = WinRtInterop.getString(selected, 6, "SourceAppUserModelId");
         }
      }

      if (selected == null && !this.spotifyOnly) {
         Pointer sessions = WinRtInterop.getRequired(manager, 7, "GetSessions");

         try {
            int count = WinRtInterop.getInt(sessions, 7, "Sessions.Size");

            for (int i = 0; i < count && selected == null; i++) {
               PointerByReference pointerByReference = new PointerByReference();
               WinRtInterop.check(WinRtInterop.call(sessions, 6, i, pointerByReference), "Sessions.GetAt");
               Pointer pointer = pointerByReference.getValue();
               if (pointer != null) {
                  String candidateAppId = WinRtInterop.getString(pointer, 6, "SourceAppUserModelId");
                  if (this.spotifyOnly && !isSpotify(candidateAppId)) {
                     WinRtInterop.release(pointer);
                  } else {
                     selected = pointer;
                     appId = candidateAppId;
                  }
               }
            }
         } finally {
            WinRtInterop.release(sessions);
         }
      }

      if (selected != null) {
         appId = WinRtInterop.getString(selected, 6, "SourceAppUserModelId");
      }

      if (selected != null && this.session != null && appId.equals(this.app)) {
         WinRtInterop.release(this.session);
         this.session = selected;
      } else {
         this.dropSession();
         this.session = selected;
         this.app = appId;
         if (selected != null) {
            this.propertiesAt = 0L;
            this.controlsAt = 0L;
         }
      }
   }

   static boolean isSpotify(String lower) {
      return lower.toLowerCase(Locale.ROOT).contains("spotify");
   }

   private static boolean playing(Pointer pointer) {
      try {
         Pointer playbackInfo = WinRtInterop.getRequired(pointer, 9, "GetPlaybackInfo");

         boolean isPlaying;
         try {
            isPlaying = NowPlaying.PlaybackStatus.of(WinRtInterop.getInt(playbackInfo, 7, "PlaybackStatus")) == NowPlaying.PlaybackStatus.PLAYING;
         } finally {
            WinRtInterop.release(playbackInfo);
         }

         return isPlaying;
      } catch (WinRtInterop.HResultException exception) {
         return false;
      }
   }

   @Nullable
   private static Pointer preferred(Pointer manager, boolean spotifyOnly) throws WinRtInterop.HResultException {
      Pointer sessions = WinRtInterop.getRequired(manager, 7, "GetSessions");
      Pointer best = null;
      int bestRank = 0;
      boolean success = false;

      try {
         int count = WinRtInterop.getInt(sessions, 7, "Sessions.Size");

         for (int i = 0; i < Math.min(count, 128) && bestRank < 4; i++) {
            PointerByReference pointerByReference = new PointerByReference();
            WinRtInterop.check(WinRtInterop.call(sessions, 6, i, pointerByReference), "Sessions.GetAt");
            Pointer pointer = pointerByReference.getValue();
            if (pointer != null) {
               boolean accepted = false;

               try {
                  String WinRtInteropText = WinRtInterop.getString(pointer, 6, "SourceAppUserModelId");
                  Pointer playbackInfo = WinRtInterop.getRequired(pointer, 9, "GetPlaybackInfo");

                  int rank;
                  try {
                     boolean isPlaying = NowPlaying.PlaybackStatus.of(WinRtInterop.getInt(playbackInfo, 7, "PlaybackStatus")) == NowPlaying.PlaybackStatus.PLAYING;
                     boolean isMusic = WinRtInterop.getReferenceInt(playbackInfo, 8, "PlaybackType", -1) == 1;
                     rank = AppRanker.rank(WinRtInteropText, isPlaying, isMusic, spotifyOnly);
                  } finally {
                     WinRtInterop.release(playbackInfo);
                  }

                  if (rank > bestRank) {
                     WinRtInterop.release(best);
                     best = pointer;
                     bestRank = rank;
                     accepted = true;
                  }
               } catch (WinRtInterop.HResultException exception) {
               } finally {
                  if (!accepted) {
                     WinRtInterop.release(pointer);
                  }
               }
            }
         }

         success = true;
      } finally {
         WinRtInterop.release(sessions);
         if (!success) {
            WinRtInterop.release(best);
         }
      }

      return best;
   }

   private static int readControls(Pointer pointer) throws WinRtInterop.HResultException {
      Pointer controls = WinRtInterop.getObject(pointer, 6, "Controls");
      if (controls == null) {
         return 0;
      } else {
         int result;
         try {
            int flags = 0;
            flags |= WinRtInterop.getBoolean(controls, 6, "IsPlayEnabled") ? 1 : 0;
            flags |= WinRtInterop.getBoolean(controls, 7, "IsPauseEnabled") ? 2 : 0;
            flags |= WinRtInterop.getBoolean(controls, 12, "IsNextEnabled") ? 4 : 0;
            flags |= WinRtInterop.getBoolean(controls, 13, "IsPreviousEnabled") ? 8 : 0;
            flags |= WinRtInterop.getBoolean(controls, 16, "IsPlayPauseToggleEnabled") ? 128 : 0;
            flags |= WinRtInterop.getBoolean(controls, 17, "IsShuffleEnabled") ? 32 : 0;
            flags |= WinRtInterop.getBoolean(controls, 18, "IsRepeatEnabled") ? 64 : 0;
            flags |= WinRtInterop.getBoolean(controls, 20, "IsPlaybackPositionEnabled") ? 16 : 0;
            result = flags;
         } finally {
            WinRtInterop.release(controls);
         }

         return result;
      }
   }

   private void readProperties(Pointer pointer) throws WinRtInterop.HResultException {
      Pointer propertiesOperation = WinRtInterop.getRequired(pointer, 7, "TryGetMediaPropertiesAsync");
      Pointer awaitObject = WinRtInterop.awaitObject(propertiesOperation, 1500L, "TryGetMediaPropertiesAsync");
      if (awaitObject != null) {
         try {
            String title = WinRtInterop.getString(awaitObject, 6, "Title");
            String artist = WinRtInterop.getString(awaitObject, 9, "Artist");
            String album = WinRtInterop.getString(awaitObject, 10, "AlbumTitle");
            if (artist.isEmpty()) {
               artist = WinRtInterop.getString(awaitObject, 8, "AlbumArtist");
            }

            if (!title.equals(this.title) || !artist.equals(this.artist) || !album.equals(this.album)) {
               this.title = title;
               this.artist = artist;
               this.album = album;
               this.track++;
               this.art = null;
               this.artPending = !title.isEmpty();
               this.artTries = 0;
            }

            if (this.artPending) {
               byte[] art = readArt(awaitObject);
               if (art != null && art.length > 0) {
                  this.art = art;
                  this.artPending = false;
               } else if (++this.artTries > 24) {
                  this.artPending = false;
               }
            }
         } finally {
            WinRtInterop.release(awaitObject);
         }
      }
   }

   @Nullable
   static byte[] readArt(Pointer pointer) throws WinRtInterop.HResultException {
      Pointer thumbnail = WinRtInterop.getObject(pointer, 15, "Thumbnail");
      if (thumbnail == null) {
         return null;
      } else {
         Object readArt;
         try {
            Pointer openOperation = WinRtInterop.getRequired(thumbnail, 6, "OpenReadAsync");
            Pointer openedStream = WinRtInterop.awaitObject(openOperation, 3000L, "OpenReadAsync");
            if (openedStream != null) {
               try {
                  Pointer streamOver = WinRtInterop.streamOver(openedStream);

                  try {
                     ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream(65536);
                     Memory memory = new Memory(65536L);
                     IntByReference intByReference = new IntByReference();

                     while (byteArrayOutputStream.size() < 8388608) {
                        int readResult = WinRtInterop.call(streamOver, 3, memory, (int)memory.size(), intByReference);
                        WinRtInterop.check(readResult, "IStream.Read");
                        int read = intByReference.getValue();
                        if (read > 0) {
                           byteArrayOutputStream.write(memory.getByteArray(0L, read), 0, read);
                        }

                        if (readResult == 1 || read <= 0) {
                           break;
                        }
                     }

                     return byteArrayOutputStream.toByteArray();
                  } finally {
                     WinRtInterop.release(streamOver);
                  }
               } finally {
                  WinRtInterop.release(openedStream);
               }
            }

            readArt = null;
         } finally {
            WinRtInterop.release(thumbnail);
         }

         return (byte[])readArt;
      }
   }

   boolean send(MediaCommand command) throws WinRtInterop.HResultException {
      Pointer pointer = this.session;
      if (pointer == null) {
         return false;
      } else {
         PointerByReference pointerByReference = new PointerByReference();
         String text;
         int result;
         switch (command) {
            case MediaCommand.Refresh playCommand:
               text = "TryPlayAsync";
               result = WinRtInterop.call(pointer, 10, pointerByReference);
               break;
            case MediaCommand.TogglePlay pauseCommand:
               text = "TryPauseAsync";
               result = WinRtInterop.call(pointer, 11, pointerByReference);
               break;
            case MediaCommand.NextTrack toggleCommand:
               text = "TryTogglePlayPauseAsync";
               result = WinRtInterop.call(pointer, 20, pointerByReference);
               break;
            case MediaCommand.PreviousTrack nextCommand:
               text = "TrySkipNextAsync";
               result = WinRtInterop.call(pointer, 16, pointerByReference);
               break;
            case MediaCommand.StopPlayback previousCommand:
               text = "TrySkipPreviousAsync";
               result = WinRtInterop.call(pointer, 17, pointerByReference);
               break;
            case MediaCommand.Seek seekCommand:
               text = "TryChangePlaybackPositionAsync";
               result = WinRtInterop.call(pointer, 24, Math.max(0L, seekCommand.positionMs()) * 10000L, pointerByReference);
               break;
            case MediaCommand.SetShuffle shuffleCommand:
               text = "TryChangeShuffleActiveAsync";
               result = WinRtInterop.call(pointer, 23, (byte)(shuffleCommand.on() ? 1 : 0), pointerByReference);
               break;
            case MediaCommand.SetRepeat repeatCommand:
               text = "TryChangeAutoRepeatModeAsync";
               result = WinRtInterop.call(pointer, 21, repeatCommand.mode().winrt(), pointerByReference);
               break;
            default:
               return false;
         }

         WinRtInterop.check(result, text);
         Pointer sendPointer = pointerByReference.getValue();
         return sendPointer != null && WinRtInterop.awaitBoolean(sendPointer, 2000L, text);
      }
   }
}
