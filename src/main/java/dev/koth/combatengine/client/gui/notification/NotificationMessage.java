package dev.koth.combatengine.client.gui.notification;

import dev.koth.combatengine.client.hud.HudIcon;

public record NotificationMessage(long id, CharSequence text, HudIcon icon) {
}
