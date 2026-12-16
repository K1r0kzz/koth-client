package dev.koth.combatengine.client.modules;

import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

public abstract class HudModule extends Module {
   public static final CharSequence LEFT = CatalogText.literal("Left");
   public static final CharSequence RIGHT = CatalogText.literal("Right");
   public static final CharSequence TOP = CatalogText.literal("Top");
   public static final CharSequence BOTTOM = CatalogText.literal("Bottom");
   public static final CharSequence CENTER = CatalogText.literal("Center");
   public static final CharSequence NONE = CatalogText.literal("None");
   public static final CharSequence TOP_LEFT = CatalogText.literal("Top Left");
   public static final CharSequence TOP_CENTER = CatalogText.literal("Top Center");
   public static final CharSequence TOP_RIGHT = CatalogText.literal("Top Right");
   public static final CharSequence MIDDLE_LEFT = CatalogText.literal("Middle Left");
   public static final CharSequence MIDDLE = CatalogText.literal("Middle");
   public static final CharSequence MIDDLE_RIGHT = CatalogText.literal("Middle Right");
   public static final CharSequence BOTTOM_LEFT = CatalogText.literal("Bottom Left");
   public static final CharSequence BOTTOM_CENTER = CatalogText.literal("Bottom Center");
   public static final CharSequence BOTTOM_RIGHT = CatalogText.literal("Bottom Right");
   private final FloatSetting relativeX = new FloatSetting(CatalogText.literal("Hud Module X Position"), 0.01F, 0.0F, 1.0F, 0.01F);
   private final FloatSetting relativeY = new FloatSetting(CatalogText.literal("Hud Module Y Position"), 0.01F, 0.0F, 1.0F, 0.01F);
   private final ChoiceSetting anchor = new ChoiceSetting(
      CatalogText.literal("Hud Module Anchor"),
      NONE,
      LEFT,
      RIGHT,
      TOP,
      BOTTOM,
      CENTER,
      NONE,
      TOP_LEFT,
      TOP_CENTER,
      TOP_RIGHT,
      MIDDLE_LEFT,
      MIDDLE,
      MIDDLE_RIGHT,
      BOTTOM_LEFT,
      BOTTOM_CENTER,
      BOTTOM_RIGHT
   );

   public HudModule(ModuleInfo info) {
      super(info);
   }

   public abstract float getWidth();

   public abstract float getHeight();

   @Override
   public void postInitialize() {
      this.relativeX.setVisibilityPredicate(context -> false);
      this.relativeY.setVisibilityPredicate(context -> false);
      this.anchor.setVisibilityPredicate(context -> false);
   }

   public float getX() {
      float screenWidth = viewportWidth();
      float width = this.getWidth();
      if (screenWidth <= width) {
         return 0.0F;
      } else {
         float x;
         if (!this.hasLegacyAnchor()) {
            x = this.relativeX.getValue() * screenWidth - this.getHorizontalAnchor() * width;
         } else if (this.anchor.isSelected(LEFT)) {
            x = 0.0F;
         } else if (this.anchor.isSelected(RIGHT)) {
            x = screenWidth - width;
         } else if (this.anchor.isSelected(CENTER)) {
            x = (screenWidth - width) * 0.5F;
         } else {
            x = this.relativeX.getValue() * screenWidth;
         }

         return MathHelper.clamp(x, 0.0F, screenWidth - width);
      }
   }

   public float getY() {
      float screenHeight = viewportHeight();
      float height = this.getHeight();
      if (screenHeight <= height) {
         return 0.0F;
      } else {
         float y;
         if (!this.hasLegacyAnchor()) {
            y = this.relativeY.getValue() * screenHeight - this.getVerticalAnchor() * height;
         } else if (this.anchor.isSelected(TOP)) {
            y = 0.0F;
         } else if (this.anchor.isSelected(BOTTOM)) {
            y = screenHeight - height;
         } else if (this.anchor.isSelected(CENTER)) {
            y = (screenHeight - height) * 0.5F;
         } else {
            y = this.relativeY.getValue() * screenHeight;
         }

         return MathHelper.clamp(y, 0.0F, screenHeight - height);
      }
   }

   public float getHorizontalAnchor() {
      if (this.anchor.isSelected(RIGHT) || this.anchor.isSelected(TOP_RIGHT) || this.anchor.isSelected(MIDDLE_RIGHT) || this.anchor.isSelected(BOTTOM_RIGHT)) {
         return 1.0F;
      } else {
         return !this.anchor.isSelected(CENTER)
               && !this.anchor.isSelected(TOP_CENTER)
               && !this.anchor.isSelected(MIDDLE)
               && !this.anchor.isSelected(BOTTOM_CENTER)
            ? 0.0F
            : 0.5F;
      }
   }

   public float getVerticalAnchor() {
      if (this.anchor.isSelected(BOTTOM)
         || this.anchor.isSelected(BOTTOM_LEFT)
         || this.anchor.isSelected(BOTTOM_CENTER)
         || this.anchor.isSelected(BOTTOM_RIGHT)) {
         return 1.0F;
      } else {
         return !this.anchor.isSelected(CENTER)
               && !this.anchor.isSelected(MIDDLE_LEFT)
               && !this.anchor.isSelected(MIDDLE)
               && !this.anchor.isSelected(MIDDLE_RIGHT)
            ? 0.0F
            : 0.5F;
      }
   }

   private boolean hasLegacyAnchor() {
      return this.anchor.isSelected(NONE)
         || this.anchor.isSelected(LEFT)
         || this.anchor.isSelected(RIGHT)
         || this.anchor.isSelected(TOP)
         || this.anchor.isSelected(BOTTOM)
         || this.anchor.isSelected(CENTER);
   }

   public void setPosition(float x, float y) {
      this.configurePosition(x, y, this.getWidth(), this.getHeight(), viewportWidth(), viewportHeight(), true);
   }

   protected void configurePosition(float x, float y, float width, float height, float screenWidth, float screenHeight, boolean notifyChanges) {
      int column = classifyScreenThird(x + width * 0.5F, screenWidth);
      int row = classifyScreenThird(y + height * 0.5F, screenHeight);
      CharSequence selectedAnchor;
      if (row == 0) {
         selectedAnchor = column == 0 ? TOP_LEFT : (column == 1 ? TOP_CENTER : TOP_RIGHT);
      } else if (row == 1) {
         selectedAnchor = column == 0 ? MIDDLE_LEFT : (column == 1 ? MIDDLE : MIDDLE_RIGHT);
      } else {
         selectedAnchor = column == 0 ? BOTTOM_LEFT : (column == 1 ? BOTTOM_CENTER : BOTTOM_RIGHT);
      }

      this.anchor.setValue(selectedAnchor);
      setPositionValue(this.relativeX, (x + column * 0.5F * width) / screenWidth, notifyChanges);
      setPositionValue(this.relativeY, (y + row * 0.5F * height) / screenHeight, notifyChanges);
   }

   private static int classifyScreenThird(float coordinate, float extent) {
      if (coordinate < extent / 3.0F) {
         return 0;
      } else {
         return coordinate > extent * 2.0F / 3.0F ? 2 : 1;
      }
   }

   private static void setPositionValue(FloatSetting setting, float value, boolean notifyChanges) {
      if (notifyChanges) {
         setting.setValue(value);
      } else {
         setting.setValueSilently(value);
      }
   }

   public FloatSetting getRelativeX() {
      return this.relativeX;
   }

   public FloatSetting getRelativeY() {
      return this.relativeY;
   }

   public ChoiceSetting getAnchor() {
      return this.anchor;
   }

   private static int viewportWidth() {
      return (int)Math.ceil(MinecraftClient.getInstance().getWindow().getFramebufferWidth() / 2.0);
   }

   private static int viewportHeight() {
      return (int)Math.ceil(MinecraftClient.getInstance().getWindow().getFramebufferHeight() / 2.0);
   }

   public static void appendBootstrapSettings(HudModule Module) {
      CatalogSettings.append(Module, Module.relativeX);
      CatalogSettings.append(Module, Module.relativeY);
      CatalogSettings.append(Module, Module.anchor);
   }
}
