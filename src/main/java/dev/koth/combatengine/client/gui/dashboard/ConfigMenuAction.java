package dev.koth.combatengine.client.gui.dashboard;

public enum ConfigMenuAction {
   EDIT("Edit details", false),
   ADD_COPY("Add another copy", false),
   PUBLISH("Publish", false),
   UPDATE_PUBLIC("Update public", false),
   GET_UPDATE("Get update", false),
   UNPUBLISH("Unpublish", false),
   DELETE("Delete", true);

   private static final String CONFIRM_UNPUBLISH = "Click to unpublish";
   private static final String CONFIRM_REPLACE = "Click to replace";
   private static final String CONFIRM_PUBLISHED_DELETE = "Delete and unpublish";
   private static final String CONFIRM_DELETE = "Click to delete";
   public final String label;
   public final boolean destructive;

   private ConfigMenuAction(String label, boolean destructive) {
      this.label = label;
      this.destructive = destructive;
   }

   public String confirmationLabel(ConfigCard card) {
      if (this == UNPUBLISH) {
         return "Click to unpublish";
      } else if (this == GET_UPDATE) {
         return "Click to replace";
      } else {
         return card.isPublished() ? "Delete and unpublish" : "Click to delete";
      }
   }
}
