package dev.koth.combatengine.client.gui.dashboard;

import dev.koth.combatengine.client.settings.Setting;

public record SettingRow(Setting setting, float x, float y, float height, int column) {
}
