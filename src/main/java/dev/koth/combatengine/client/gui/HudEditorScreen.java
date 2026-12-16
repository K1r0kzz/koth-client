package dev.koth.combatengine.client.gui;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.EventBus;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.render.HudRenderEvent;
import dev.koth.combatengine.client.event.render.InGameHudEvent;
import dev.koth.combatengine.client.hud.HudElementLayout;
import dev.koth.combatengine.client.hud.HudElementType;
import dev.koth.combatengine.client.hud.HudRenderer;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.HudModule;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleManager;
import dev.koth.combatengine.client.modules.hud.HudElement;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.GuiDimensions;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

public final class HudEditorScreen extends ClientScreen {
   private static final int GRID_MAJOR_INTERVAL = 10;
   private static final int GRID_COLOR = 184549375;
   private static final int GRID_MAJOR_COLOR = 419430399;
   private static final int BACKGROUND_COLOR = -1476395008;
   private static final int OUTLINE_COLOR = 1509949439;
   private static final int ACTIVE_OUTLINE_COLOR = -1;
   private static final int GUIDE_COLOR = -11756801;
   private static final float SNAP_DISTANCE = 8.0F;
   private static final String HUD_TITLE = "Modify HUD";
   private static final String AUTOSAVE_PROFILE = "_autosave";
   private HudModule hoveredElement;
   private HudModule draggedElement;
   private HudModule selectedElement;
   private float snapGuideX = Float.NaN;
   private float snapGuideY = Float.NaN;
   private float dragOffsetX;
   private float dragOffsetY;
   private float mouseX;
   private float mouseY;

   public HudEditorScreen() {
      super(Text.literal("Modify HUD"));
   }

   protected void init() {
      super.init();
      EventBus.register(this);
   }

   public void removed() {
      super.removed();
      EventBus.unregister(this);
      this.draggedElement = null;
      this.hoveredElement = null;
      this.selectedElement = null;
      if (KothCombatClient.ModuleConfig != null) {
         KothCombatClient.ModuleConfig.saveAsync("_autosave");
      }
   }

   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      this.mouseX = this.toUiX(mouseX);
      this.mouseY = this.toUiY(mouseY);
      if (this.draggedElement == null) {
         this.hoveredElement = this.elementAt(this.mouseX, this.mouseY);
      }
   }

   @Subscribe
   public void onInGameHudRender(InGameHudEvent event) {
      event.cancel();
   }

   @Subscribe
   public void onHudRender(HudRenderEvent event) {
      UiRenderer renderer = event.getRenderer();
      float width = GuiDimensions.width();
      float height = GuiDimensions.height();
      renderer.drawBackdrop(renderer.halfResolutionBackdrop, 0.0F, 0.0F, width, height, 0.0F, 1.0F);
      renderer.drawRoundedRect(0.0F, 0.0F, width, height, 0.0F, -1476395008);
      this.drawGrid(renderer, width, height);
      HudRenderer.INSTANCE.prepareHudFrame(renderer);

      for (HudModule Module : enabledElements()) {
         HudElement element = (HudElement)Module;
         HudElementLayout layout = HudRenderer.INSTANCE.createLayout(renderer, renderer.fullResolutionBackdrop, element.getScale(), element.getOpacity());
         element.renderAt(layout, Module.getX(), Module.getY());
      }

      for (HudModule Module : enabledElements()) {
         this.drawElementOutline(renderer, Module);
      }

      if (this.draggedElement != null) {
         this.drawSnapGuides(renderer, width, height);
      }

      HudModule active = this.draggedElement != null ? this.draggedElement : (this.selectedElement != null ? this.selectedElement : this.hoveredElement);
      if (active != null) {
         this.drawAnchor(renderer, active);
      }
   }

   private void drawSnapGuides(UiRenderer renderer, float width, float height) {
      if (!Float.isNaN(this.snapGuideX)) {
         renderer.drawRoundedRect(MathHelper.clamp(this.snapGuideX - 0.5F, 0.0F, width - 1.0F), 0.0F, 1.0F, height, 0.0F, -11756801);
      }

      if (!Float.isNaN(this.snapGuideY)) {
         renderer.drawRoundedRect(0.0F, MathHelper.clamp(this.snapGuideY - 0.5F, 0.0F, height - 1.0F), width, 1.0F, 0.0F, -11756801);
      }
   }

   private void drawAnchor(UiRenderer renderer, HudModule Module) {
      float radius = Math.max(2.0F, 4.0F * HudRenderer.INSTANCE.getCanvasScale());
      float x = Module.getX() + Module.getWidth() * Module.getHorizontalAnchor();
      float y = Module.getY() + Module.getHeight() * Module.getVerticalAnchor();
      renderer.drawRoundedRect(x - radius, y - radius, radius * 2.0F, radius * 2.0F, radius, -11756801, 1.0F, -1);
   }

   private void drawGrid(UiRenderer renderer, float width, float height) {
      float spacing = 10.0F * HudRenderer.INSTANCE.getCanvasScale();
      if (!(spacing <= 0.0F)) {
         float centerX = width * 0.5F;
         float centerY = height * 0.5F;

         for (int index = -MathHelper.floor(centerX / spacing); centerX + index * spacing <= width; index++) {
            renderer.drawRoundedRect(centerX + index * spacing - 0.5F, 0.0F, 1.0F, height, 0.0F, index % 10 == 0 ? 419430399 : 184549375);
         }

         for (int index = -MathHelper.floor(centerY / spacing); centerY + index * spacing <= height; index++) {
            renderer.drawRoundedRect(0.0F, centerY + index * spacing - 0.5F, width, 1.0F, 0.0F, index % 10 == 0 ? 419430399 : 184549375);
         }
      }
   }

   private void drawElementOutline(UiRenderer renderer, HudModule Module) {
      boolean active = Module == this.draggedElement || Module == this.hoveredElement || Module == this.selectedElement;
      float x = Module.getX();
      float y = Module.getY();
      float width = Module.getWidth();
      float height = Module.getHeight();
      renderer.drawRoundedRect(x, y, width, height, 6.0F, 0, active ? 2.0F : 1.0F, active ? -1 : 1509949439);
      if (active) {
         CharSequence name = Module.getName();
         float scale = HudRenderer.INSTANCE.getCanvasScale();
         float fontSize = Math.max(5.5F, 11.0F * scale);
         float textWidth = renderer.measureText(FontAsset.INTER_SEMI_BOLD, name, fontSize);
         float labelHeight = 18.0F * scale;
         float labelY = Math.max(3.0F, y - 20.0F * scale);
         renderer.drawRoundedRect(x, labelY, textWidth + 12.0F * scale, labelHeight, 4.0F * scale, -267119596);
         float fontHeight = renderer.measureFontHeight(FontAsset.INTER_SEMI_BOLD, fontSize);
         renderer.drawText(FontAsset.INTER_SEMI_BOLD, name, x + 6.0F * scale, labelY + (labelHeight - fontHeight) * 0.5F, fontSize, -1);
      }
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      if (!InputKey.MOUSE_LEFT.matches(click.button())) {
         return super.mouseClicked(click, doubled);
      } else {
         float x = this.toUiX((float)click.x());
         float y = this.toUiY((float)click.y());
         this.draggedElement = this.elementAt(x, y);
         this.selectedElement = this.draggedElement;
         if (this.draggedElement == null) {
            return super.mouseClicked(click, doubled);
         } else {
            this.dragOffsetX = x - this.draggedElement.getX();
            this.dragOffsetY = y - this.draggedElement.getY();
            return true;
         }
      }
   }

   public boolean mouseDragged(Click click, double offsetX, double offsetY) {
      if (this.draggedElement == null) {
         return super.mouseDragged(click, offsetX, offsetY);
      } else {
         float x = this.toUiX((float)click.x()) - this.dragOffsetX;
         float y = this.toUiY((float)click.y()) - this.dragOffsetY;
         this.snapGuideX = Float.NaN;
         this.snapGuideY = Float.NaN;
         if (!InputKey.LEFT_ALT.isPressed() && !InputKey.RIGHT_ALT.isPressed()) {
            float distance = 8.0F * HudRenderer.INSTANCE.getCanvasScale();
            x = this.snapAxis(x, this.draggedElement.getWidth(), true, distance);
            y = this.snapAxis(y, this.draggedElement.getHeight(), false, distance);
         }

         moveWithinViewport(this.draggedElement, x, y);
         return true;
      }
   }

   public boolean keyPressed(KeyInput input) {
      HudModule Module = this.selectedElement != null ? this.selectedElement : this.hoveredElement;
      if (Module != null && this.draggedElement == null) {
         float step = (input.hasShift() ? 10.0F : 1.0F) / 2.0F;
         float dx = input.isLeft() ? -step : (input.isRight() ? step : 0.0F);
         float dy = input.isUp() ? -step : (input.isDown() ? step : 0.0F);
         if (dx == 0.0F && dy == 0.0F) {
            return super.keyPressed(input);
         } else {
            moveWithinViewport(Module, Module.getX() + dx, Module.getY() + dy);
            return true;
         }
      } else {
         return super.keyPressed(input);
      }
   }

   private static void moveWithinViewport(HudModule Module, float x, float y) {
      float maxX = Math.max(0.0F, GuiDimensions.width() - Module.getWidth());
      float maxY = Math.max(0.0F, GuiDimensions.height() - Module.getHeight());
      Module.setPosition(MathHelper.clamp(x, 0.0F, maxX), MathHelper.clamp(y, 0.0F, maxY));
   }

   private float snapAxis(float position, float size, boolean horizontal, float threshold) {
      List<HudModule> elements = enabledElements();
      float nearest = threshold;
      float offset = 0.0F;
      float guide = Float.NaN;

      for (int index = -1; index < elements.size(); index++) {
         float targetPosition = 0.0F;
         float targetSize = horizontal ? GuiDimensions.width() : GuiDimensions.height();
         if (index >= 0) {
            HudModule target = elements.get(index);
            if (target == this.draggedElement) {
               continue;
            }

            targetPosition = horizontal ? target.getX() : target.getY();
            targetSize = horizontal ? target.getWidth() : target.getHeight();
         }

         for (int targetAnchor = 0; targetAnchor <= 2; targetAnchor++) {
            float targetCoordinate = targetPosition + targetSize * targetAnchor * 0.5F;

            for (int movingAnchor = 0; movingAnchor <= 2; movingAnchor++) {
               float delta = targetCoordinate - (position + size * movingAnchor * 0.5F);
               if (Math.abs(delta) < nearest) {
                  nearest = Math.abs(delta);
                  offset = delta;
                  guide = targetCoordinate;
               }
            }
         }
      }

      if (horizontal) {
         this.snapGuideX = guide;
      } else {
         this.snapGuideY = guide;
      }

      return position + offset;
   }

   public boolean mouseReleased(Click click) {
      if (this.draggedElement == null) {
         return super.mouseReleased(click);
      } else {
         this.draggedElement = null;
         this.snapGuideX = Float.NaN;
         this.snapGuideY = Float.NaN;
         return true;
      }
   }

   private HudModule elementAt(float x, float y) {
      List<HudModule> elements = enabledElements();

      for (int index = elements.size() - 1; index >= 0; index--) {
         HudModule element = elements.get(index);
         if (!(x < element.getX()) && x <= element.getX() + element.getWidth() && !(y < element.getY()) && y <= element.getY() + element.getHeight()) {
            return element;
         }
      }

      return null;
   }

   private static HudElementType elementType(HudModule Module) {
      return ((HudElement)Module).getElementType();
   }

   private static List<HudModule> enabledElements() {
      List<HudModule> result = new ArrayList<>();

      for (Module Module : ModuleManager.allFeatures()) {
         if (Module instanceof HudElement element && element.isEnabled()) {
            result.add(element);
         }
      }

      return result;
   }

   public boolean shouldPause() {
      return false;
   }
}
