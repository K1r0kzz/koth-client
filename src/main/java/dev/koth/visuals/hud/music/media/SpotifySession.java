package dev.koth.visuals.hud.music.media;

import com.sun.jna.Pointer;
import com.sun.jna.ptr.PointerByReference;
import java.io.IOException;
import java.util.Locale;
import dev.koth.visuals.annotations.Nullable;

/**
 * Spotify in Windows' media controls (song, position, cover and buttons), through Windows' own API inside the game: no
 * other program is started and no file is written. It uses Spotify's session when there is one, else the current one.
 * Every user keeps its own object and calls it from a single thread. After an error the object closes itself and the
 * next call opens it again.
 */
public final class SpotifySession {
   private static final String MANAGER = "Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager";
   private static final String MANAGER_STATICS = "2050C4EE-11A0-57DE-AED7-C97C70338245";
   private static final long TICKS_PER_MS = 10000L;
   private static final long OPEN_TIMEOUT = 5000L;
   private static final long READ_TIMEOUT = 3000L;
   private static final long COMMAND_TIMEOUT = 5000L;
   private static final long REOPEN_AFTER = 5000000000L;
   private static final int PLAYING = 4;
   private static final int MAX_SESSIONS = 128;
   @Nullable
   private Pointer manager;
   private boolean refused;
   private long refusedAt;

   /** What the session plays now. {@code positionMs} already counts the time since Windows last heard from the player. */
   public record State(String title, String artist, int positionSec, int endSec, boolean playing, long positionMs) {
   }

   /** The cover the player publishes, with the title it belongs to. */
   public record Cover(String title, byte[] image) {
   }

   /** The plain buttons, with their method number in IGlobalSystemMediaTransportControlsSession. */
   public enum Button {
      PLAY(10),
      PAUSE(11),
      NEXT(16),
      PREVIOUS(17),
      TOGGLE(20);

      private final int slot;

      Button(int slot) {
         this.slot = slot;
      }
   }

   private interface Task<T> {
      T run(Pointer session) throws WinRtInterop.HResultException;
   }

   /** Connects to Windows' media controls ahead of the first call. */
   public void open() throws IOException {
      try {
         this.connect();
      } catch (WinRtInterop.HResultException | RuntimeException | LinkageError error) {
         throw this.failed(error);
      }
   }

   public void close() {
      Pointer old = this.manager;
      this.manager = null;
      if (old != null) {
         WinRtInterop.release(old);
      }
   }

   /** The song on now, or null when nothing publishes one. */
   @Nullable
   public State state() throws IOException {
      return this.call(session -> {
         String title;
         String artist;
         Pointer properties = properties(session);
         if (properties == null) {
            return null;
         }

         try {
            title = WinRtInterop.getString(properties, 6, "Title");
            artist = WinRtInterop.getString(properties, 9, "Artist");
         } finally {
            WinRtInterop.release(properties);
         }

         long end;
         long position;
         long updated;
         Pointer timeline = WinRtInterop.getRequired(session, 8, "GetTimelineProperties");

         try {
            end = WinRtInterop.getLong(timeline, 7, "EndTime");
            position = WinRtInterop.getLong(timeline, 10, "Position");
            updated = WinRtInterop.getLong(timeline, 11, "LastUpdatedTime");
         } finally {
            WinRtInterop.release(timeline);
         }

         boolean playing;
         Pointer playback = WinRtInterop.getRequired(session, 9, "GetPlaybackInfo");

         try {
            playing = WinRtInterop.getInt(playback, 7, "PlaybackStatus") == PLAYING;
         } finally {
            WinRtInterop.release(playback);
         }

         long positionMs = position / TICKS_PER_MS;
         if (playing) {
            long age = (WinRtInterop.preciseFileTime() - updated) / TICKS_PER_MS;
            if (age > 0L && age < 900000L) {
               positionMs += age;
            }
         }

         return new State(title, artist, seconds(position), seconds(end), playing, positionMs);
      });
   }

   /** The cover of the song on now, or null when the player publishes none (yet). */
   @Nullable
   public Cover cover() throws IOException {
      return this.call(session -> {
         Pointer properties = properties(session);
         if (properties == null) {
            return null;
         }

         try {
            byte[] image = MediaSession.readArt(properties);
            return image == null || image.length == 0 ? null : new Cover(WinRtInterop.getString(properties, 6, "Title"), image);
         } finally {
            WinRtInterop.release(properties);
         }
      });
   }

   /** Presses a button. False when nothing is playing or the player refused it. */
   public boolean press(Button button) throws IOException {
      return Boolean.TRUE.equals(this.call(session -> {
         PointerByReference operation = new PointerByReference();
         WinRtInterop.check(WinRtInterop.call(session, button.slot, operation), button.name());
         return accepted(operation, button.name());
      }));
   }

   /** Jumps to a position of the song. False when nothing is playing or the player refused it. */
   public boolean seek(long millis) throws IOException {
      return Boolean.TRUE.equals(this.call(session -> {
         PointerByReference operation = new PointerByReference();
         WinRtInterop.check(WinRtInterop.call(session, 24, Math.max(0L, millis) * TICKS_PER_MS, operation), "TryChangePlaybackPositionAsync");
         return accepted(operation, "TryChangePlaybackPositionAsync");
      }));
   }

   /** Repeat mode: 0 off, 1 this song, 2 the whole list, or -1 when the player does not say. */
   public int repeatMode() throws IOException {
      Integer mode = this.call(SpotifySession::readRepeat);
      return mode == null ? -1 : mode;
   }

   /** Off, the whole list, this song, off again: the order of Spotify's own button. Returns the new mode, or -1 when refused. */
   public int nextRepeatMode() throws IOException {
      Integer mode = this.call(session -> {
         int next = switch (readRepeat(session)) {
            case 0 -> 2;
            case 2 -> 1;
            default -> 0;
         };
         PointerByReference operation = new PointerByReference();
         WinRtInterop.check(WinRtInterop.call(session, 21, next, operation), "TryChangeAutoRepeatModeAsync");
         return accepted(operation, "TryChangeAutoRepeatModeAsync") ? next : -1;
      });
      return mode == null ? -1 : mode;
   }

   @Nullable
   private <T> T call(Task<T> task) throws IOException {
      try {
         Pointer session = pick(this.connect());
         if (session == null) {
            return null;
         }

         try {
            return task.run(session);
         } finally {
            WinRtInterop.release(session);
         }
      } catch (WinRtInterop.HResultException | RuntimeException | LinkageError error) {
         throw this.failed(error);
      }
   }

   private IOException failed(Throwable error) {
      this.close();
      return new IOException("Windows' media controls did not answer", error);
   }

   private Pointer connect() throws IOException, WinRtInterop.HResultException {
      if (this.manager != null) {
         return this.manager;
      }

      if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")) {
         throw new IOException("Media controls need Windows");
      }

      // A Windows without these controls refuses every time: do not ask it several times a second.
      if (this.refused && System.nanoTime() - this.refusedAt < REOPEN_AFTER) {
         throw new IOException("Windows' media controls are not available");
      }

      this.refused = true;
      this.refusedAt = System.nanoTime();
      WinRtInterop.initThread();
      Pointer factory = WinRtInterop.activationFactory(MANAGER, WinRtInterop.guid(MANAGER_STATICS));

      try {
         Pointer opened = WinRtInterop.awaitObject(WinRtInterop.getRequired(factory, 6, "RequestAsync"), OPEN_TIMEOUT, "RequestAsync");
         if (opened == null) {
            throw new IOException("Windows gave no media session manager");
         }

         this.manager = opened;
         this.refused = false;
         return opened;
      } finally {
         WinRtInterop.release(factory);
      }
   }

   /** Spotify's session, else the one Windows calls current, else null. The caller releases it. */
   @Nullable
   private static Pointer pick(Pointer manager) throws WinRtInterop.HResultException {
      Pointer sessions = WinRtInterop.getRequired(manager, 7, "GetSessions");

      try {
         int count = Math.min(WinRtInterop.getInt(sessions, 7, "Sessions.Size"), MAX_SESSIONS);

         for (int i = 0; i < count; i++) {
            PointerByReference item = new PointerByReference();
            WinRtInterop.check(WinRtInterop.call(sessions, 6, i, item), "Sessions.GetAt");
            Pointer session = item.getValue();
            if (session != null) {
               boolean spotify = false;

               try {
                  spotify = MediaSession.isSpotify(WinRtInterop.getString(session, 6, "SourceAppUserModelId"));
               } finally {
                  if (!spotify) {
                     WinRtInterop.release(session);
                  }
               }

               if (spotify) {
                  return session;
               }
            }
         }
      } finally {
         WinRtInterop.release(sessions);
      }

      return WinRtInterop.getObject(manager, 6, "GetCurrentSession");
   }

   @Nullable
   private static Pointer properties(Pointer session) throws WinRtInterop.HResultException {
      Pointer operation = WinRtInterop.getRequired(session, 7, "TryGetMediaPropertiesAsync");
      return WinRtInterop.awaitObject(operation, READ_TIMEOUT, "TryGetMediaPropertiesAsync");
   }

   private static int readRepeat(Pointer session) throws WinRtInterop.HResultException {
      Pointer playback = WinRtInterop.getRequired(session, 9, "GetPlaybackInfo");

      try {
         return WinRtInterop.getReferenceInt(playback, 9, "AutoRepeatMode", -1);
      } finally {
         WinRtInterop.release(playback);
      }
   }

   private static boolean accepted(PointerByReference operation, String text) throws WinRtInterop.HResultException {
      Pointer pointer = operation.getValue();
      return pointer != null && WinRtInterop.awaitBoolean(pointer, COMMAND_TIMEOUT, text);
   }

   private static int seconds(long ticks) {
      return (int)Math.rint(ticks / 1.0E7);
   }
}
