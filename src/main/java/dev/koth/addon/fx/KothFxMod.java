package dev.koth.addon.fx;

import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** The KothVisuals constants the ported visuals use. */
public final class KothFxMod {
   public static final Identifier SPAWNER_NOTIFY_SOUND_ID = Identifier.of("kothfx", "spawner_notify");
   public static final SoundEvent SPAWNER_NOTIFY_SOUND = SoundEvent.of(SPAWNER_NOTIFY_SOUND_ID);
   private KothFxMod() {}
}
