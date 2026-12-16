package dev.koth.combatengine.client.gui.dashboard;

import dev.koth.combatengine.client.settings.Setting;
import java.util.List;

public record SettingSection(CharSequence title, List<Setting> settings) {
}
