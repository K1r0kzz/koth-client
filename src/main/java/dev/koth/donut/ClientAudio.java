package dev.koth.donut;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;

/** Notification sound of the old client, played with a vanilla sound. */
public final class ClientAudio {
  private ClientAudio() {}

  public static void apply2(boolean positive) {
    MinecraftClient client = MinecraftClient.getInstance();
    if (client.getSoundManager() == null) return;
    client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), positive ? 1.6F : 0.8F, 0.7F));
  }
}
