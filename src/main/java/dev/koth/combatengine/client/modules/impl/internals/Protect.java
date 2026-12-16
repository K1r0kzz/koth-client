package dev.koth.combatengine.client.modules.impl.internals;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.render.SkinTexturesEvent;
import dev.koth.combatengine.client.event.render.TextTransformEvent;
import dev.koth.combatengine.client.gui.ScreenManager;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.TextSetting;
import java.util.Optional;
import net.minecraft.component.type.ProfileComponent;

public class Protect extends Module {
   public static TextSetting nickname;
   public static TextSetting skin;

   public Protect() {
      super(
         new ModuleInfo(CatalogText.literal("Protect"), CatalogText.literal("Replaces your name and skin everywhere they are shown"), ModuleCategory.INTERNALS)
      );
   }

   @Subscribe
   private void onTextTransform(TextTransformEvent event) {
      String replacement = nickname.getText();
      if (!replacement.isEmpty()) {
         String username = client.getSession().getUsername();
         if (!username.isEmpty() && !username.equals(replacement)) {
            event.text = event.text.replace(username, replacement);
         }
      }
   }

   @Subscribe
   private void onSkinTextures(SkinTexturesEvent event) {
      String profileName = skin.getText();
      if (!profileName.isEmpty() && ScreenManager.focusedSetting != skin) {
         if (client.uuidEquals(event.playerId)) {
            client.getPlayerSkinCache()
               .getFuture(ProfileComponent.ofDynamic(profileName))
               .getNow(Optional.empty())
               .ifPresent(entry -> event.textures = entry.getTextures());
         }
      }
   }
}
