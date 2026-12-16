package dev.koth.combatengine.client.runtime;

import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import dev.koth.combatengine.client.settings.Setting;
import dev.koth.combatengine.client.settings.TextSetting;
import java.util.Objects;
import org.mozilla.javascript.NativeArray;
import org.mozilla.javascript.NativeObject;
import org.mozilla.javascript.Undefined;

public final class SettingValueReader {
   private SettingValueReader() {
   }

   public static Object toJs(Setting setting) {
      Objects.requireNonNull(setting);

      return switch (setting) {
         case BooleanSetting value -> value.getValue();
         case IntSetting valuex -> valuex.getValue();
         case FloatSetting valuexx -> valuexx.getValue();
         case ChoiceSetting valuexxx -> valuexxx.getValue().toString();
         case TextSetting valuexxxx -> valuexxxx.getText();
         case ColorSetting valuexxxxx -> valuexxxxx.getArgb();
         case KeybindSetting valuexxxxxx -> valuexxxxxx.getKey();
         case FloatRangeSetting valuexxxxxxx -> {
            NativeObject range = new NativeObject();
            range.defineProperty("min", valuexxxxxxx.getLower(), 0);
            range.defineProperty("max", valuexxxxxxx.getUpper(), 0);
            yield range;
         }
         case MultiChoiceSetting valuexxxxxxxx -> {
            NativeObject group = new NativeObject();
            valuexxxxxxxx.toStringMap().forEach((name, enabled) -> group.defineProperty(name, enabled, 0));
            yield group;
         }
         case HotbarSlotsSetting valuexxxxxxxxx -> {
            NativeArray slots = new NativeArray(9L);

            for (int index = 0; index < 9; index++) {
               slots.put(index, slots, valuexxxxxxxxx.isSelected(index));
            }

            yield slots;
         }
         default -> Undefined.instance;
      };
   }
}
