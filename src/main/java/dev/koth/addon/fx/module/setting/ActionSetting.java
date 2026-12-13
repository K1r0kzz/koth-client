package dev.koth.addon.fx.module.setting;

import com.google.gson.JsonElement;
import java.util.List;

/** A button in KothVisuals; KOTH has no button control in module cards, so it is not shown. */
public class ActionSetting extends Setting {
   private final Runnable action;
   public ActionSetting(String name, Runnable action) { super(name); this.action = action; }
   public void run() { this.action.run(); }
   @Override public List<JsonElement> kothRow() { return null; }
   @Override public void accept(JsonElement value) {}
}
