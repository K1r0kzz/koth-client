package dev.koth.visuals.hud.music.media;

public sealed interface MediaCommand
   permits MediaCommand.Refresh,
   MediaCommand.TogglePlay,
   MediaCommand.NextTrack,
   MediaCommand.PreviousTrack,
   MediaCommand.StopPlayback,
   MediaCommand.Seek,
   MediaCommand.SetShuffle,
   MediaCommand.SetRepeat,
   MediaCommand.SetVolume,
   MediaCommand.SetMuted {
   public record SetMuted(boolean muted) implements MediaCommand {
   }

   public record NextTrack() implements MediaCommand {
   }

   public record PreviousTrack() implements MediaCommand {
   }

   public record SetShuffle(boolean on) implements MediaCommand {
   }

   public record SetVolume(float level) implements MediaCommand {
   }

   public record TogglePlay() implements MediaCommand {
   }

   public record StopPlayback() implements MediaCommand {
   }

   public record Seek(long positionMs) implements MediaCommand {
   }

   public record SetRepeat(NowPlaying.RepeatMode mode) implements MediaCommand {
   }

   public record Refresh() implements MediaCommand {
   }
}
