package dev.koth.combatengine.client.gui.dashboard;

import java.util.ArrayList;
import java.util.List;

public final class ConfigCardRules {
   private final List<ConfigCard> cards;
   private final ConfigCardRules.PublishingAccess publishing;

   public ConfigCardRules(List<ConfigCard> cards, ConfigCardRules.PublishingAccess publishing) {
      this.cards = cards;
      this.publishing = publishing;
   }

   public ConfigCard find(String id) {
      if (id != null && !id.isBlank()) {
         for (ConfigCard card : this.cards) {
            if (card.id.equals(id)) {
               return card;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public ConfigCard firstCopy(ConfigCard source) {
      for (ConfigCard card : this.cards) {
         if (!card.publicVisibility && card.sourceId.equals(source.id)) {
            return card;
         }
      }

      return null;
   }

   public int copyCount(ConfigCard source) {
      int count = 0;

      for (ConfigCard card : this.cards) {
         if (!card.publicVisibility && card.sourceId.equals(source.id)) {
            count++;
         }
      }

      return count;
   }

   public ConfigPrimaryAction primaryAction(ConfigCard card) {
      if (!card.publicVisibility) {
         return ConfigPrimaryAction.LOAD;
      } else if (card.owned) {
         return ConfigPrimaryAction.LOAD_OWN;
      } else {
         int copies = this.copyCount(card);
         if (copies > 1) {
            return ConfigPrimaryAction.SHOW_COPIES;
         } else {
            return copies == 1 ? ConfigPrimaryAction.LOAD_COPY : ConfigPrimaryAction.ADD;
         }
      }
   }

   public boolean hasLocalLoadTarget(ConfigCard card) {
      if (!card.publicVisibility) {
         return true;
      } else {
         return card.owned ? false : this.firstCopy(card) != null;
      }
   }

   public boolean localNameExists(String name) {
      for (ConfigCard card : this.cards) {
         if (!card.publicVisibility && card.name.equalsIgnoreCase(name)) {
            return true;
         }
      }

      return false;
   }

   public void select(String activeId) {
      for (ConfigCard card : this.cards) {
         card.selected = card.id.equals(activeId);
      }
   }

   public List<ConfigMenuAction> menuActions(ConfigCard card) {
      List<ConfigMenuAction> actions = new ArrayList<>();
      if (card.publicVisibility) {
         actions.add(ConfigMenuAction.ADD_COPY);
         return actions;
      } else {
         actions.add(ConfigMenuAction.EDIT);
         if (this.publishing.canPublish()) {
            actions.add(card.isPublished() ? ConfigMenuAction.UPDATE_PUBLIC : ConfigMenuAction.PUBLISH);
         }

         if (card.selected && card.updateAvailable) {
            actions.add(ConfigMenuAction.GET_UPDATE);
         }

         if (card.isPublished()) {
            actions.add(ConfigMenuAction.UNPUBLISH);
         }

         actions.add(ConfigMenuAction.DELETE);
         return actions;
      }
   }

   public interface PublishingAccess {
      boolean canPublish();
   }
}
