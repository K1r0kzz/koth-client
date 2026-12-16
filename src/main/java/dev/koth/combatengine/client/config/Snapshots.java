package dev.koth.combatengine.client.config;

import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.settings.Setting;
import dev.koth.combatengine.client.utils.strings.Concat;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class Snapshots {
   private Snapshots() {
   }

   public static Snapshots.DisplayResult displayRows(List<BindSnapshot> snapshots) {
      Objects.requireNonNull(snapshots, "snapshots");
      List<SnapshotDiff> arrayRows = new ArrayList<>();
      List<SnapshotEntry> keybindRows = new ArrayList<>();

      for (BindSnapshot snapshot : snapshots) {
         ModuleCategory moduleCategory = snapshot.Module().getCategory();
         if (snapshot.enabled()) {
            Optional<String> keyLabel = snapshot.binding() == InputKey.NONE ? Optional.empty() : Optional.of(snapshot.binding().displayLabel());
            arrayRows.add(new SnapshotDiff(snapshot.id(), snapshot.label(), moduleCategory, keyLabel, snapshot.pressed()));
         }

         List<SnapshotEntry> settings = snapshot.enabled() ? settingRows(snapshot, moduleCategory) : List.of();
         if (snapshot.binding() != InputKey.NONE || !settings.isEmpty()) {
            keybindRows.add(
               new SnapshotEntry(
                  snapshot.id(),
                  snapshot.label(),
                  moduleCategory,
                  snapshot.binding() == InputKey.NONE ? "-" : snapshot.binding().displayLabel(),
                  snapshot.enabled(),
                  snapshot.pressed()
               )
            );
            keybindRows.addAll(settings);
         }
      }

      return new Snapshots.DisplayResult(arrayRows, keybindRows);
   }

   private static List<SnapshotEntry> settingRows(BindSnapshot snapshot, ModuleCategory moduleCategory) {
      List<SnapshotEntry> result = new ArrayList<>();

      for (Setting setting : snapshot.Module().settings) {
         if (setting instanceof KeybindSetting binding && binding.getKey() != InputKey.NONE) {
            result.add(
               new SnapshotEntry(
                  snapshot.id() + "/" + Concat.shortHash(binding.getLabel()),
                  binding.getLabel(),
                  moduleCategory,
                  binding.getKey().displayLabel(),
                  true,
                  binding.getKey().isPressed()
               )
            );
         }
      }

      return result;
   }

   public static List<SnapshotDiff> arrayRows(List<BindSnapshot> snapshots) {
      return displayRows(snapshots).arrayRows();
   }

   public static List<SnapshotEntry> keybindRows(List<BindSnapshot> snapshots) {
      return displayRows(snapshots).keybindRows();
   }

   private record DisplayResult(List<SnapshotDiff> arrayRows, List<SnapshotEntry> keybindRows) {
   }
}
