package dev.koth.combatengine.client.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import dev.koth.combatengine.client.settings.NamedRangeGroupSetting;
import dev.koth.combatengine.client.settings.RegistryListSetting;
import dev.koth.combatengine.client.settings.Setting;
import dev.koth.combatengine.client.settings.TextSetting;
import dev.koth.combatengine.client.settings.range.NamedRange;
import dev.koth.combatengine.client.utils.strings.Concat;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.InputUtil.Key;
import net.minecraft.client.util.InputUtil.Type;
import net.minecraft.util.Identifier;

final class SettingCodec {
   private SettingCodec() {
   }

   static String uniqueKey(Setting setting, Set<String> usedKeys) {
      String key = Concat.shortHash(Concat.sequences(setting.getTypeId(), setting.getLabel(), setting.getUnit()));

      for (int suffix = 2; !usedKeys.add(key); suffix++) {
         key = Concat.shortHash(Concat.sequences(setting.getTypeId(), setting.getLabel(), setting.getUnit(), Integer.toString(suffix)));
      }

      return key;
   }

   static JsonElement encode(Setting setting) {
      if (setting instanceof BooleanSetting value) {
         return new JsonPrimitive(value.getValue());
      } else if (setting instanceof IntSetting value) {
         return new JsonPrimitive(value.getValue());
      } else if (setting instanceof FloatSetting value) {
         return new JsonPrimitive(value.getValue());
      } else if (setting instanceof FloatRangeSetting value) {
         JsonObject range = new JsonObject();
         range.addProperty("min", value.getLower());
         range.addProperty("max", value.getUpper());
         return range;
      } else if (setting instanceof ChoiceSetting value) {
         String selected = Concat.shortHash(value.getValue());
         return (JsonElement)(selected == null ? JsonNull.INSTANCE : new JsonPrimitive(selected));
      } else if (setting instanceof MultiChoiceSetting value) {
         JsonObject choices = new JsonObject();

         for (Entry<CharSequence, Boolean> entry : value.getOptions().entrySet()) {
            choices.addProperty(Concat.shortHash(entry.getKey()), entry.getValue());
         }

         return choices;
      } else if (setting instanceof TextSetting value) {
         String text = value.getText();
         return (JsonElement)(text == null ? JsonNull.INSTANCE : new JsonPrimitive(text));
      } else if (setting instanceof ColorSetting value) {
         return new JsonPrimitive(value.getArgb());
      } else if (setting instanceof KeybindSetting value) {
         return new JsonPrimitive(value.getKey().toString());
      } else if (setting instanceof RegistryListSetting<?> value) {
         JsonArray selected = new JsonArray();

         for (Identifier id : value.getSelectedIds()) {
            selected.add(id.toString());
         }

         return selected;
      } else if (!(setting instanceof HotbarSlotsSetting value)) {
         if (setting instanceof NamedRangeGroupSetting valuex) {
            JsonArray ranges = new JsonArray();

            for (NamedRange range : valuex.getRanges()) {
               JsonObject entry = new JsonObject();
               entry.addProperty("n", Concat.shortHash(range.getLabel()));
               entry.addProperty("e", range.isEnabled());
               if (valuex.hasBounds()) {
                  entry.addProperty("min", range.getLower());
                  entry.addProperty("max", range.getUpper());
               }

               ranges.add(entry);
            }

            return ranges;
         } else {
            return null;
         }
      } else {
         JsonArray slots = new JsonArray();

         for (int slot = 0; slot < 9; slot++) {
            slots.add(value.isSelected(slot));
         }

         return slots;
      }
   }

   static void apply(Setting setting, JsonElement data) {
      Objects.requireNonNull(setting);
      if (setting instanceof BooleanSetting value) {
         value.setValue(data.getAsBoolean());
      } else if (setting instanceof IntSetting value) {
         value.setValue(data.getAsInt());
      } else if (setting instanceof FloatSetting value) {
         value.setValue(data.getAsFloat());
      } else if (setting instanceof FloatRangeSetting value) {
         JsonObject range = data.getAsJsonObject();
         if (range.has("min")) {
            value.setLower(range.get("min").getAsFloat());
         }

         if (range.has("max")) {
            value.setUpper(range.get("max").getAsFloat());
         }
      } else if (setting instanceof ChoiceSetting value) {
         CharSequence option = findChoice(value, data.getAsString());
         if (option != null) {
            value.setValue(option);
         }
      } else if (setting instanceof MultiChoiceSetting valuex) {
         JsonObject incoming = data.getAsJsonObject();
         Map<CharSequence, Boolean> choices = new LinkedHashMap<>(valuex.getOptions());

         for (Entry<String, JsonElement> entry : incoming.entrySet()) {
            CharSequence option = findChoice(valuex, entry.getKey());
            if (option != null) {
               choices.put(option, entry.getValue().getAsBoolean());
            }
         }

         valuex.replaceOptions(choices);
      } else if (setting instanceof TextSetting valuex) {
         valuex.setText(data.getAsString());
      } else if (setting instanceof ColorSetting valuex) {
         valuex.setArgb(data.getAsInt());
      } else if (setting instanceof KeybindSetting valuex) {
         valuex.setKey(readKey(data));
      } else if (setting instanceof RegistryListSetting<?> valuex) {
         if (data.isJsonArray()) {
            Set<Identifier> ids = new HashSet<>();

            for (JsonElement entryx : data.getAsJsonArray()) {
               try {
                  ids.add(Identifier.of(entryx.getAsString()));
               } catch (Exception var19) {
               }
            }

            valuex.replaceSelectedIds(ids);
         }
      } else if (setting instanceof HotbarSlotsSetting valuexx) {
         if (data.isJsonArray()) {
            JsonArray slots = data.getAsJsonArray();

            for (int slot = 0; slot < 9; slot++) {
               valuexx.setSelected(slot, slot < slots.size() && slots.get(slot).getAsBoolean());
            }
         }
      } else if (setting instanceof NamedRangeGroupSetting valuexxx && data.isJsonArray()) {
         applyRanges(valuexxx, data.getAsJsonArray());
      }
   }

   static CharSequence findChoice(ChoiceSetting setting, String hash) {
      if (hash == null) {
         return null;
      } else {
         for (CharSequence option : setting.getOptions()) {
            if (hash.equals(Concat.shortHash(option))) {
               return option;
            }
         }

         return null;
      }
   }

   static CharSequence findChoice(MultiChoiceSetting setting, String hash) {
      if (hash == null) {
         return null;
      } else {
         for (CharSequence option : setting.getOptions().keySet()) {
            if (hash.equals(Concat.shortHash(option))) {
               return option;
            }
         }

         return null;
      }
   }

   static void applyRanges(NamedRangeGroupSetting setting, JsonArray data) {
      int destination = 0;

      for (JsonElement element : data) {
         if (element.isJsonObject()) {
            JsonObject incoming = element.getAsJsonObject();
            String hash = ProfileCodec.textField(incoming, "n");
            List<NamedRange> ranges = setting.getRanges();

            for (int index = 0; index < ranges.size(); index++) {
               NamedRange range = ranges.get(index);
               if (Concat.shortHash(range.getLabel()).equals(hash)) {
                  if (incoming.has("e")) {
                     range.setEnabled(incoming.get("e").getAsBoolean());
                  }

                  if (incoming.has("min") && incoming.has("max")) {
                     setting.setRange(range, incoming.get("min").getAsFloat(), incoming.get("max").getAsFloat());
                  }

                  setting.moveRange(index, destination++);
                  break;
               }
            }
         }
      }
   }

   static InputKey readKey(JsonElement data) {
      if (data == null || !data.isJsonPrimitive()) {
         return InputKey.NONE;
      } else if (!data.getAsJsonPrimitive().isNumber()) {
         String text = data.getAsString();
         if (!text.startsWith("key.") && !text.startsWith("scancode.")) {
            return InputKey.parse(text);
         } else {
            Key translated;
            try {
               translated = InputUtil.fromTranslationKey(text);
            } catch (IllegalArgumentException var4) {
               return InputKey.NONE;
            }

            return translated.getCategory() == Type.MOUSE ? InputKey.fromMouseCode(translated.getCode()) : InputKey.fromCode(translated.getCode());
         }
      } else {
         int code = data.getAsInt();
         if (code == -1) {
            return InputKey.NONE;
         } else {
            return (code & -2147483648) != 0 ? InputKey.fromMouseCode(code & 0xFF) : InputKey.fromCode(code);
         }
      }
   }
}
