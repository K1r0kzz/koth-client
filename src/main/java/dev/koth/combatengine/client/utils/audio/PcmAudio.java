package dev.koth.combatengine.client.utils.audio;

import java.nio.ShortBuffer;

record PcmAudio(ShortBuffer samples, int channels, int sampleRate) {
}
