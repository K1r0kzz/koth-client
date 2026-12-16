package dev.koth.combatengine.client.gui.dashboard;

import dev.koth.combatengine.client.config.StoreMeta;
import dev.koth.combatengine.client.gfx.texture.TextureView;

public final class ConfigCard {
   public final String id;
   public final String name;
   public final String serverLabel;
   public final String author;
   public final TextureView serverIcon;
   public final String updatedLabel;
   public boolean selected;
   public final boolean publicVisibility;
   public final String type;
   public final String description;
   public final boolean owned;
   public final String sourceId;
   public final String publishedId;
   public final boolean publishedChanges;
   public final boolean updateAvailable;
   public String sourceAuthor = "";

   public ConfigCard(StoreMeta metadata, String serverLabel, TextureView serverIcon, String updatedLabel, boolean selected) {
      this.id = metadata.id();
      this.name = metadata.name();
      this.serverLabel = serverLabel;
      this.author = metadata.author() == null ? "" : metadata.author();
      this.serverIcon = serverIcon;
      this.updatedLabel = updatedLabel;
      this.selected = selected;
      this.publicVisibility = metadata.publicVisibility();
      this.type = metadata.type();
      this.description = metadata.description();
      this.owned = metadata.owned();
      this.sourceId = metadata.sourceId();
      this.publishedId = metadata.publishedId();
      this.publishedChanges = metadata.publishedChanges();
      this.updateAvailable = metadata.updateAvailable();
   }

   public boolean isPublished() {
      return !this.publishedId.isBlank();
   }
}
