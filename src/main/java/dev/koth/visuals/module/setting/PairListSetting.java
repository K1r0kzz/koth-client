package dev.koth.visuals.module.setting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import dev.koth.visuals.annotations.Nullable;

public final class PairListSetting extends Setting<List<PairListSetting.NamePair>> {
   public static final int MAX_LENGTH = 64;

   public PairListSetting(String id, String name, @Nullable String description) {
      super(id, name, description, List.of());
   }

   protected List<PairListSetting.NamePair> sanitize(List<PairListSetting.NamePair> namePairs) {
      ArrayList<dev.koth.visuals.module.setting.PairListSetting.NamePair> results = new ArrayList<>(namePairs.size());

      for (PairListSetting.NamePair namePair : namePairs) {
         if (namePair != null) {
            results.add(new PairListSetting.NamePair(cut(namePair.from()), cut(namePair.to())));
         }
      }

      return List.copyOf(results);
   }

   private static String cut(@Nullable String text) {
      if (text == null) {
         return "";
      } else {
         String replace = text.replace('\n', ' ').replace('\r', ' ');
         return replace.length() > 64 ? replace.substring(0, 64) : replace;
      }
   }

   @Override
   public JsonElement save() {
      JsonArray array = new JsonArray();

      for (PairListSetting.NamePair namePair : this.value) {
         JsonObject json = new JsonObject();
         json.addProperty("from", namePair.from());
         json.addProperty("to", namePair.to());
         array.add(json);
      }

      return array;
   }

   @Override
   public void load(JsonElement element) {
      if (element.isJsonArray()) {
         ArrayList<dev.koth.visuals.module.setting.PairListSetting.NamePair> namePairs = new ArrayList<>();

         for (JsonElement loadElement : element.getAsJsonArray()) {
            if (loadElement.isJsonObject()) {
               JsonObject asJsonObject = loadElement.getAsJsonObject();
               String asString = asJsonObject.has("from") && asJsonObject.get("from").isJsonPrimitive() ? asJsonObject.get("from").getAsString() : "";
               String text = asJsonObject.has("to") && asJsonObject.get("to").isJsonPrimitive() ? asJsonObject.get("to").getAsString() : "";
               if (!asString.isBlank() || !text.isBlank()) {
                  namePairs.add(new PairListSetting.NamePair(asString, text));
               }
            }
         }

         this.set(namePairs);
      }
   }

   public record NamePair(String from, String to) {
      public boolean complete() {
         return !this.from.isBlank() && !this.to.isBlank();
      }
   }
}
