package dev.koth.combatengine.client.modules.hud;

import dev.koth.combatengine.client.hud.HudElementLayout;
import dev.koth.combatengine.client.hud.HudElementType;
import dev.koth.combatengine.client.hud.HudRenderer;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.HudModule;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.ui.UiSize;
import net.minecraft.client.MinecraftClient;

public abstract class HudElement extends HudModule {
   private final HudElementType elementType;
   private final FloatSetting scale = new FloatSetting(CatalogText.literal("Scale"), 1.0F, 0.5F, 2.0F, 0.05F, CatalogText.literal("x"));
   private final FloatSetting opacity = new FloatSetting(CatalogText.literal("Opacity"), 1.0F, 0.1F, 1.0F, 0.05F);

   protected HudElement(ModuleInfo info, HudElementType elementType) {
      super(info);
      this.elementType = elementType;
      this.configurePosition(elementType.defaultX(), elementType.defaultY(), elementType.defaultWidth(), elementType.defaultHeight(), 1920.0F, 1080.0F, false);
   }

   @Override
   public void postInitialize() {
      super.postInitialize();
      this.scale.tooltip("Appearance");
      this.opacity.tooltip("Appearance");
   }

   public HudElementType getElementType() {
      return this.elementType;
   }

   public float getScale() {
      return this.scale.getValue();
   }

   public float getOpacity() {
      return this.opacity.getValue();
   }

   @Override
   public float getWidth() {
      return HudRenderer.INSTANCE.getElementSize(this.elementType).width() * this.getEffectiveScale();
   }

   @Override
   public float getHeight() {
      return HudRenderer.INSTANCE.getElementSize(this.elementType).height() * this.getEffectiveScale();
   }

   private float getEffectiveScale() {
      return HudRenderer.INSTANCE.getCanvasScale() * this.scale.getValue();
   }

   public UiSize measure(HudElementLayout layout) {
      return UiSize.fromDefaults(this.elementType);
   }

   public void render(HudElementLayout layout) {
      if (this.shouldRender()) {
         this.renderAt(layout, this.getX(), this.getY());
      }
   }

   public void renderAt(HudElementLayout layout, float x, float y) {
      UiSize size = HudRenderer.INSTANCE.getElementSize(this.elementType);
      layout.beginElement(this.elementType, x, y, size.width(), size.height());

      try {
         this.renderContents(layout);
      } finally {
         layout.endElement();
      }
   }

   protected abstract void renderContents(HudElementLayout var1);

   protected boolean shouldRender() {
      return true;
   }

   protected boolean isRightOfScreenCenter() {
      int viewportWidth = (int)Math.ceil(MinecraftClient.getInstance().getWindow().getFramebufferWidth() / 2.0);
      return this.getX() + this.getWidth() * 0.5F > viewportWidth * 0.5F;
   }

   public static void appendBootstrapSettings(HudElement Module) {
      CatalogSettings.append(Module, Module.scale);
      CatalogSettings.append(Module, Module.opacity);
   }
}
