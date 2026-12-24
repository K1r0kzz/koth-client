package dev.koth.visuals.module.setting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.Map.Entry;
import java.util.function.Supplier;
import net.minecraft.item.ItemStack;
import dev.koth.visuals.annotations.Nullable;

public final class MultiSelectSetting extends Setting<MultiSelectSetting.Selection> {
   private final String singular;
   private final String plural;
   private final String icon;
   private Supplier<List<MultiSelectSetting.Option>> catalog = List::of;
   @Nullable
   private List<MultiSelectSetting.Option> choices;
   private int generation;

   public MultiSelectSetting(String id, String name, @Nullable String description, String singular, String plural, String icon, Collection<String> defaults) {
      super(id, name, description, new MultiSelectSetting.Selection(List.copyOf(defaults), Map.of()));
      this.singular = singular;
      this.plural = plural;
      this.icon = icon;
   }

   public MultiSelectSetting catalog(Supplier<List<MultiSelectSetting.Option>> catalog) {
      this.catalog = catalog;
      this.choices = null;
      return this;
   }

   public List<MultiSelectSetting.Option> choices() {
      if (this.choices == null) {
         this.choices = List.copyOf(this.catalog.get());
      }

      return this.choices;
   }

   @Nullable
   public MultiSelectSetting.Option choice(String text) {
      for (MultiSelectSetting.Option choice : this.choices()) {
         if (choice.id().equals(text)) {
            return choice;
         }
      }

      return null;
   }

   public String singular() {
      return this.singular;
   }

   public String plural() {
      return this.plural;
   }

   public String icon() {
      return this.icon;
   }

   public int generation() {
      return this.generation;
   }

   public void set(MultiSelectSetting.Selection selection) {
      MultiSelectSetting.Selection setSelection = this.value;
      super.set(selection);
      if (!this.value.equals(setSelection)) {
         this.generation++;
      }
   }

   @Override
   public void reset() {
      this.set(this.defaultValue());
   }

   public boolean has(String id) {
      return this.value.has(id);
   }

   public int count() {
      return this.value.ids().size();
   }

   public void choose(String id, boolean select) {
      if (this.has(id) != select) {
         TreeSet seen = new TreeSet<>(this.value.ids());
         if (select) {
            seen.add(id);
         } else {
            seen.remove(id);
         }

         this.set(new MultiSelectSetting.Selection(List.copyOf(seen), this.value.colors()));
      }
   }

   public void toggle(String id) {
      this.choose(id, !this.has(id));
   }

   public void chooseAll(Collection<String> entries, boolean select) {
      TreeSet seen = new TreeSet<>(this.value.ids());
      if (select) {
         seen.addAll(entries);
      } else {
         seen.removeAll(entries);
      }

      this.set(new MultiSelectSetting.Selection(List.copyOf(seen), this.value.colors()));
   }

   public int customColor(String id) {
      Integer color = this.value.colors().get(id);
      return color == null ? -1 : color | 0xFF000000;
   }

   public int colorOf(String id, int color) {
      Integer colorOfColor = this.value.colors().get(id);
      return (colorOfColor == null ? color : colorOfColor) | 0xFF000000;
   }

   public void color(String id, int color) {
      TreeMap map = new TreeMap<>(this.value.colors());
      if (color == -1) {
         map.remove(id);
      } else {
         map.put(id, color | 0xFF000000);
      }

      this.set(new MultiSelectSetting.Selection(this.value.ids(), map));
   }

   @Override
   public JsonElement save() {
      JsonObject json = new JsonObject();
      JsonArray array = new JsonArray();

      for (String id : this.value.ids()) {
         array.add(id);
      }

      json.add("ids", array);
      JsonObject saveJson = new JsonObject();

      for (var entry : this.value.colors().entrySet()) {
         saveJson.add(entry.getKey(), new JsonPrimitive(String.format(Locale.ROOT, "#%06X", entry.getValue() & 16777215)));
      }

      json.add("colors", saveJson);
      return json;
   }

   @Override
   public void load(JsonElement element) {
      if (element.isJsonObject()) {
         JsonObject asJsonObject = element.getAsJsonObject();
         ArrayList<String> asStrings = new ArrayList<>();
         JsonElement loadElement = asJsonObject.get("ids");
         if (loadElement instanceof JsonArray) {
            for (JsonElement otherElement : (JsonArray)loadElement) {
               if (otherElement.isJsonPrimitive()) {
                  asStrings.add(otherElement.getAsString());
               }
            }
         }

         TreeMap<String, Integer> map = new TreeMap<>();
         if (asJsonObject.get("colors") instanceof JsonObject json) {
            for (var entry : json.entrySet()) {
               try {
                  map.put(entry.getKey(), Integer.parseUnsignedInt((entry.getValue()).getAsString().replace("#", ""), 16) | 0xFF000000);
               } catch (RuntimeException exception) {
               }
            }
         }

         this.set(new MultiSelectSetting.Selection(asStrings, map));
      }
   }

   public record Option(String id, String name, Supplier<ItemStack> icon, String group, int color, @Nullable String note, boolean literal) {
   }

   public record Selection(List<String> ids, Map<String, Integer> colors) {
      public Selection(List<String> ids, Map<String, Integer> colors) {
         ids = List.copyOf(new TreeSet(ids));
         colors = Collections.unmodifiableMap(new TreeMap(colors));
         this.ids = ids;
         this.colors = colors;
      }

      public boolean has(String id) {
         return Collections.binarySearch(this.ids, id) >= 0;
      }
   }
}
