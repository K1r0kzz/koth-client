package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.hand.BounceHandAnimation;
import dev.koth.combatengine.client.render.hand.CustomHandAnimation;
import dev.koth.combatengine.client.render.hand.DefaultHandAnimation;
import dev.koth.combatengine.client.render.hand.ExhibitionHandAnimation;
import dev.koth.combatengine.client.render.hand.HandAnimation;
import dev.koth.combatengine.client.render.hand.KatanaHandAnimation;
import dev.koth.combatengine.client.render.hand.NoneHandAnimation;
import dev.koth.combatengine.client.render.hand.PunchHandAnimation;
import dev.koth.combatengine.client.render.hand.PushHandAnimation;
import dev.koth.combatengine.client.render.hand.ScaleHandAnimation;
import dev.koth.combatengine.client.render.hand.SigmaHandAnimation;
import dev.koth.combatengine.client.render.hand.SlashHandAnimation;
import dev.koth.combatengine.client.render.hand.SliceHandAnimation;
import dev.koth.combatengine.client.render.hand.SmoothHandAnimation;
import dev.koth.combatengine.client.render.hand.Spin360HandAnimation;
import dev.koth.combatengine.client.render.hand.SpinHandAnimation;
import dev.koth.combatengine.client.render.hand.StabHandAnimation;
import dev.koth.combatengine.client.render.hand.SwipeHandAnimation;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import java.util.Arrays;
import java.util.List;

public class ViewModel extends Module {
   public List<HandAnimation> animations;
   public static BooleanSetting eatingAnimation;
   public static FloatSetting eatingBob;
   public static ChoiceSetting styles;
   public static FloatSetting strengthMain;
   public static FloatSetting strengthOff;
   public static FloatSetting scaleMain;
   public static FloatSetting scaleOff;
   public static FloatSetting posXMain;
   public static FloatSetting posYMain;
   public static FloatSetting posZMain;
   public static FloatSetting posXOff;
   public static FloatSetting posYOff;
   public static FloatSetting posZOff;
   public static FloatSetting rotXMain;
   public static FloatSetting rotYMain;
   public static FloatSetting rotZMain;
   public static FloatSetting rotXOff;
   public static FloatSetting rotYOff;
   public static FloatSetting rotZOff;

   public ViewModel() {
      super(new ModuleInfo(CatalogText.literal("View Model"), CatalogText.literal("Modifies hand/item rendering"), ModuleCategory.RENDER, false));
   }

   @Override
   public void postInitialize() {
      this.animations = Arrays.asList(
         new DefaultHandAnimation(),
         new NoneHandAnimation(),
         new CustomHandAnimation(),
         new SmoothHandAnimation(),
         new BounceHandAnimation(),
         new SlashHandAnimation(),
         new PunchHandAnimation(),
         new SwipeHandAnimation(),
         new Spin360HandAnimation(),
         new ScaleHandAnimation(),
         new SpinHandAnimation(),
         new KatanaHandAnimation(),
         new SigmaHandAnimation(),
         new PushHandAnimation(),
         new StabHandAnimation(),
         new SliceHandAnimation(),
         new ExhibitionHandAnimation()
      );
      eatingAnimation.tooltip("Appearance");
      scaleMain.tooltip("Appearance");
      scaleOff.tooltip("Appearance");
   }

   public HandAnimation getSelectedAnimation() {
      for (HandAnimation animation : this.animations) {
         if (styles.isSelected(animation.displayName())) {
            return animation;
         }
      }

      return this.animations.get(0);
   }
}
