package dev.koth.combatengine.client.hud;

public record KeybindRow(String id, CharSequence name, CharSequence detail, String binding, HudIcon icon, boolean enabled) {
}
