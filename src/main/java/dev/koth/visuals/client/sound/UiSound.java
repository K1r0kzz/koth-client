package dev.koth.visuals.client.sound;

import dev.koth.visuals.KothBase;
import net.minecraft.sound.SoundEvent;

public enum UiSound {
   HOVER("hover", UiSound.Group.HOVER, 0.55F, 0.05F, 70),
   TYPE("type", UiSound.Group.TICKS, 0.55F, 0.07F, 24),
   SLIDER_TICK("slider_tick", UiSound.Group.TICKS, 0.5F, 0.0F, 34),
   ORBIT_TICK("orbit_tick", UiSound.Group.FEEDBACK, 0.6F, 0.025F, 45),
   TAB("tab", UiSound.Group.FEEDBACK, 0.6F, 0.02F, 60),
   CLICK("click", UiSound.Group.FEEDBACK, 0.6F, 0.03F, 50),
   TOGGLE_ON("toggle_on", UiSound.Group.FEEDBACK, 0.6F, 0.0F, 70),
   TOGGLE_OFF("toggle_off", UiSound.Group.FEEDBACK, 0.6F, 0.0F, 70),
   SELECT("select", UiSound.Group.TRANSITIONS, 0.55F, 0.0F, 150),
   OPEN("open", UiSound.Group.TRANSITIONS, 0.55F, 0.0F, 300),
   CLOSE("close", UiSound.Group.TRANSITIONS, 0.55F, 0.0F, 250),
   EXPAND("expand", UiSound.Group.TRANSITIONS, 0.6F, 0.0F, 110),
   COLLAPSE("collapse", UiSound.Group.TRANSITIONS, 0.6F, 0.0F, 110),
   KEY_SET("key_set", UiSound.Group.FEEDBACK, 0.6F, 0.0F, 110),
   DENY("deny", UiSound.Group.FEEDBACK, 0.55F, 0.0F, 200),
   TARGET_LOCK("target_lock", UiSound.Group.TRANSITIONS, 0.5F, 0.02F, 350),
   TARGET_RELEASE("target_release", UiSound.Group.TRANSITIONS, 0.45F, 0.02F, 350),
   TARGET_POP("target_pop", UiSound.Group.FEEDBACK, 0.6F, 0.0F, 90),
   TARGET_KILL("target_kill", UiSound.Group.FEEDBACK, 0.6F, 0.0F, 600),
   STAFF_ALERT("staff_alert", UiSound.Group.TRANSITIONS, 0.55F, 0.0F, 900);

   public final SoundEvent event;
   public final UiSound.Group group;
   public final float volume;
   public final float pitchJitter;
   public final long minIntervalNanos;
   public long lastPlayed;

   private UiSound(String name, UiSound.Group group, float volume, float pitchJitter, int minIntervalMillis) {
      this.event = SoundEvent.of(KothBase.id("ui." + name));
      this.group = group;
      this.volume = volume;
      this.pitchJitter = pitchJitter;
      this.minIntervalNanos = minIntervalMillis * 1000000L;
   }

   public static enum Group {
      HOVER,
      TICKS,
      FEEDBACK,
      TRANSITIONS;
   }
}
