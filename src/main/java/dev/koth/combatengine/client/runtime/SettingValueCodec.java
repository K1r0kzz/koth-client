package dev.koth.combatengine.client.runtime;

import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.settings.Setting;
import dev.koth.combatengine.client.settings.TextSetting;
import java.util.Objects;
import org.mozilla.javascript.NativeObject;

public class SettingValueCodec {
   public static Object toJs(Setting setting) {
      return SettingValueReader.toJs(setting);
   }

   public static void fromJs(Setting setting, Object value) {
      Objects.requireNonNull(setting);
      switch (setting) {
         case BooleanSetting target:
            target.setValue(ScriptValues.toBoolean(value));
            break;
         case IntSetting targetx:
            if (value instanceof Number number) {
               targetx.setValue(number.intValue());
            }
            break;
         case FloatSetting targetxx:
            if (value instanceof Number number) {
               targetxx.setValue(number.floatValue());
            }
            break;
         case ChoiceSetting targetxxx:
            if (value instanceof String text) {
               targetxxx.setValue(text);
            }
            break;
         case TextSetting targetxxxx:
            if (value instanceof String text) {
               targetxxxx.setText(text);
            }
            break;
         case ColorSetting targetxxxxx:
            if (value instanceof Number number) {
               targetxxxxx.setRgb(number.intValue());
            }
            break;
         case KeybindSetting targetxxxxxx:
            if (value instanceof CharSequence text) {
               targetxxxxxx.setKey(InputKey.parse(text.toString()));
            }
            break;
         case FloatRangeSetting targetxxxxxxx:
            if (value instanceof NativeObject range) {
               Object minimum = range.get("min", range);
               Object maximum = range.get("max", range);
               if (minimum instanceof Number number) {
                  targetxxxxxxx.setLower(number.floatValue());
               }

               if (maximum instanceof Number number) {
                  targetxxxxxxx.setUpper(number.floatValue());
               }
            }
            break;
         default:
      }
   }
}
