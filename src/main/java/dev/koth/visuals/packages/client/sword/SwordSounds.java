package dev.koth.visuals.packages.client.sword;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/** The knives make no sound of their own: Minecraft's sword sounds are heard instead. */
@Environment(EnvType.CLIENT)
public final class SwordSounds {
   private SwordSounds() {
   }

   public static void play(String text, float volume, float pitch) {
   }

   public static void attack(String text, float attackCooldownProgress, float pitch) {
   }
}
