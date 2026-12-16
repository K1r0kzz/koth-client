package dev.koth.combatengine.client.settings;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class TextSetting extends Setting {
   private String text = "";
   private String placeholder;
   private final List<String> entries = new ArrayList<>();
   private Consumer<String> entryAdded;
   private Consumer<String> entryRemoved;
   private boolean listMode;
   private int maximumLength = 32;

   public TextSetting(CharSequence label, String placeholder) {
      this(label, placeholder, false);
   }

   public TextSetting(CharSequence label, String placeholder, boolean listMode) {
      super(label);
      this.placeholder = placeholder;
      this.listMode = listMode;
   }

   public TextSetting(CharSequence label, String placeholder, Predicate<Object> visibleWhen) {
      this(label, placeholder, false, visibleWhen);
   }

   public TextSetting(CharSequence label, String placeholder, boolean listMode, Predicate<Object> visibleWhen) {
      this(label, placeholder, listMode);
      this.setVisibilityPredicate(visibleWhen);
   }

   public TextSetting(String label, String placeholder) {
      this((CharSequence)label, placeholder);
   }

   public TextSetting(String label, String placeholder, boolean listMode) {
      this((CharSequence)label, placeholder, listMode);
   }

   public TextSetting(String label, String placeholder, Predicate<Object> visibleWhen) {
      this((CharSequence)label, placeholder, visibleWhen);
   }

   public TextSetting(String label, String placeholder, boolean listMode, Predicate<Object> visibleWhen) {
      this((CharSequence)label, placeholder, listMode, visibleWhen);
   }

   public void addEntry(String entry) {
      String normalized = this.normalize(entry);
      if (!normalized.isEmpty() && !this.entries.contains(normalized)) {
         this.entries.add(normalized);
         if (this.entryAdded != null) {
            this.entryAdded.accept(normalized);
         }
      }
   }

   public void removeEntry(String entry) {
      String normalized = this.normalize(entry);
      if (this.entries.remove(normalized) && this.entryRemoved != null) {
         this.entryRemoved.accept(normalized);
      }
   }

   public void clearEntries() {
      this.entries.clear();
   }

   public boolean containsEntry(String entry) {
      return this.entries.contains(this.normalize(entry));
   }

   public String getText() {
      return this.text;
   }

   public String getPlaceholder() {
      return this.placeholder;
   }

   public void setText(String text) {
      this.text = this.normalize(text);
   }

   public void setMaximumLength(int maximumLength) {
      this.maximumLength = Math.max(1, maximumLength);
      this.text = this.normalize(this.text);
      List<String> normalized = new ArrayList<>();

      for (String entry : this.entries) {
         String value = this.normalize(entry);
         if (!value.isEmpty() && !normalized.contains(value)) {
            normalized.add(value);
         }
      }

      this.entries.clear();
      this.entries.addAll(normalized);
   }

   private String normalize(String value) {
      if (value == null) {
         return "";
      } else {
         String trimmed = value.trim();
         return trimmed.length() > this.maximumLength ? trimmed.substring(0, this.maximumLength) : trimmed;
      }
   }

   @Override
   public String getTypeId() {
      return "str";
   }

   public List<String> getEntries() {
      return this.entries;
   }

   public Consumer<String> getEntryAddedCallback() {
      return this.entryAdded;
   }

   public Consumer<String> getEntryRemovedCallback() {
      return this.entryRemoved;
   }

   public boolean isListMode() {
      return this.listMode;
   }

   public int getMaximumLength() {
      return this.maximumLength;
   }

   public void setPlaceholder(String placeholder) {
      this.placeholder = placeholder;
   }

   public void setEntryAddedCallback(Consumer<String> callback) {
      this.entryAdded = callback;
   }

   public void setEntryRemovedCallback(Consumer<String> callback) {
      this.entryRemoved = callback;
   }

   public void setListMode(boolean listMode) {
      this.listMode = listMode;
   }
}
