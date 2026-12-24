package dev.koth.visuals.player.hand;

import org.lwjgl.glfw.GLFW;
import dev.koth.visuals.hud.animation.AnimationTiming;
import dev.koth.visuals.hud.animation.Easing;
import dev.koth.visuals.hud.animation.Spring;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.render.ColorUtil;
import dev.koth.visuals.render.FontManager;
import dev.koth.visuals.render.Renderer;
import dev.koth.visuals.render.TextAlign;
import dev.koth.visuals.render.TextBaseline;
import dev.koth.visuals.client.sound.UiSound;
import dev.koth.visuals.gui.ClickGuiScreen;
import dev.koth.visuals.gui.StudioPanel;
import dev.koth.visuals.gui.ThemePalette;
import dev.koth.visuals.gui.UiContext;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.player.HandMovementModule;
public final class HandStudio implements StudioPanel {
   private static final float HULL_MARGIN = 10.0F;
   private static final long DOUBLE_CLICK = 320L;
   private static final float BAR_H = 30.0F;
   private static final float HINT_H = 17.0F;
   private static final double SNAP_OFFSET = 0.015;
   private static final double SNAP_ANGLE = 2.5;
   private static boolean open;
   private final HandMovementModule module;
   private boolean closeRequested;
   private HandStudio.ItemView shown = HandStudio.ItemView.HELD;
   @Nullable
   private Perspective cameraBefore;
   private boolean hideGuiBefore;
   private final float[][] hulls = new float[][]{new float[512], new float[512]};
   private final int[] hullPoints = new int[2];
   private final float[] scratch = new float[512];
   private final Spring[] light = new Spring[]{Spring.smooth(0.0F), Spring.smooth(0.0F)};
   private final Spring[] selected = new Spring[]{Spring.smooth(0.0F), Spring.smooth(0.0F)};
   private final Object[] handKeys = new Object[]{new Object(), new Object()};
   private final Spring appear = Spring.smooth(0.0F);
   private final Spring pop = Spring.bouncy(0.0F);
   private float pixelScale = 1.0F;
   private float width;
   private float height;
   private float freeLeft;
   private float freeRight;
   private float mouseX;
   private float mouseY;
   @Nullable
   private Hand hovered;
   @Nullable
   private Hand grabbed;
   private int grabButton;
   private float lastX;
   private float lastY;
   private float downX;
   private float downY;
   private boolean moved;
   private double rawA;
   private double rawB;
   private boolean snapA;
   private boolean snapB;
   private long lastClick;
   @Nullable
   private Hand lastClickHand;
   private String readout = "";
   private float readoutAt = -10.0F;
   private final Spring readoutAlpha = Spring.smooth(0.0F);
   private final Spring guide = Spring.smooth(0.0F);
   private final float[] bar = new float[4];
   private final Spring barY = new Spring(0.0F, 260.0F, 32.0F);
   private boolean barPlaced;
   private float resetArmedAt = -10.0F;
   private String hint = "";
   private String previousHint = "";
   private float hintChangedAt = -10.0F;
   private final Spring hintW = new Spring(0.0F, 420.0F, 41.0F);

   public HandStudio(HandMovementModule module) {
      this.module = module;
   }

   public static boolean measuring() {
      return open;
   }

   public static void open(MinecraftClient client) {
      client.setScreen(ClickGuiScreen.studio(client.currentScreen, ModuleManager.HAND_MOVEMENT));
   }

   @Override
   public String title() {
      return "Hand Studio";
   }

   @Override
   public String subtitle() {
      return "Drag your hand into place and watch it move, live";
   }

   @Override
   public String icon() {
      return "hand-grab";
   }

   @Override
   public StudioPanel.Corner dock() {
      return side(Hand.MAIN_HAND) > 0 ? StudioPanel.Corner.TOP_LEFT : StudioPanel.Corner.TOP_RIGHT;
   }

   @Override
   public void setOpen(boolean wanted) {
      this.grabbed = null;
      this.hovered = null;
      this.readoutAt = -10.0F;
      if (open != wanted) {
         open = wanted;
         this.module.setPreviewing(wanted);
         MinecraftClient client = MinecraftClient.getInstance();
         if (wanted) {
            this.cameraBefore = client.options.getPerspective();
            this.hideGuiBefore = client.options.hudHidden;
            client.options.setPerspective(Perspective.FIRST_PERSON);
            client.options.hudHidden = false;
            ClientBridge.handMovementSetPreview(this.shown.stack());
            this.barPlaced = false;
            this.appear.snap(0.0F);
         } else {
            if (this.cameraBefore != null) {
               client.options.setPerspective(this.cameraBefore);
               client.options.hudHidden = this.hideGuiBefore;
               this.cameraBefore = null;
            }

            ClientBridge.handMovementSetPreview(null);
            ClientBridge.handMovementSetDemoSwing(false);
            ClientBridge.handMovementSetDemoWalk(false);
            this.grabbed = null;
            this.hovered = null;
         }
      }
   }

   @Override
   public boolean consumeCloseRequest() {
      boolean requested = this.closeRequested;
      this.closeRequested = false;
      return requested;
   }

   @Override
   public void render(UiContext uiContext, float docked, float panelEdge) {
      Canvas canvas = uiContext.canvas;
      float fade = this.appear.target(open ? 1.0F : 0.0F).update(AnimationTiming.MENU.dt(uiContext.dt)) * docked;
      this.pixelScale = canvas.pixelScale();
      this.width = canvas.width();
      this.height = canvas.height();
      boolean dockedRight = this.dock().right();
      this.freeLeft = dockedRight ? 0.0F : panelEdge + 16.0F;
      this.freeRight = dockedRight ? panelEdge - 16.0F : this.width;
      this.mouseX = uiContext.mouseX;
      this.mouseY = uiContext.mouseY;
      if (!(fade <= 0.01F)) {
         this.measure();
         boolean overBar = inside(this.bar, uiContext.mouseX, uiContext.mouseY);
         boolean canHover = !uiContext.masked() && this.free(uiContext.mouseX);
         this.hovered = this.grabbed != null ? this.grabbed : (canHover && !overBar ? this.handAt(uiContext.mouseX, uiContext.mouseY) : null);
         if (this.hovered != null) {
            uiContext.claim(this.handKeys[index(this.hovered)], UiContext.CursorShape.MOVE);
         }

         canvas.pushAlpha(fade);
         this.hands(uiContext, canvas);
         this.guides(uiContext, canvas);
         this.label(uiContext, canvas);
         this.toolbar(uiContext, canvas, fade);
         canvas.popAlpha();
      }
   }

   private void measure() {
      MinecraftClient client = MinecraftClient.getInstance();
      Framebuffer framebuffer = client.getFramebuffer();
      Matrix4f mul = new Matrix4f(HandTrailRenderer.projection()).mul(HandTrailRenderer.modelView());

      for (Hand hand : Hand.values()) {
         int handIndex = index(hand);
         int pointCount = HandTrailRenderer.geometry().hull(hand, mul, framebuffer.textureWidth, framebuffer.textureHeight, this.scratch);

         for (int i = 0; i < pointCount * 2; i++) {
            this.hulls[handIndex][i] = this.scratch[i] / this.pixelScale;
         }

         this.hullPoints[handIndex] = pointCount;
      }
   }

   private void hands(UiContext uiContext, Canvas canvas) {
      Hand edited = this.editedHand();
      boolean mirrored = this.module.mirror.enabled();

      for (Hand hand : Hand.values()) {
         int slot = index(hand);
         boolean hovered = this.hovered != null && (this.hovered == hand || mirrored);
         float hoverAmount = this.light[slot].target(hovered ? 1.0F : 0.0F).update(AnimationTiming.HOVER.dt(uiContext.dt));
         float selectedAmount = this.selected[slot].target(edited != hand && !mirrored ? 0.0F : 1.0F).update(AnimationTiming.HOVER.dt(uiContext.dt));
         int points = this.hullPoints[slot];
         if (points >= 3 && !(hoverAmount + selectedAmount * 0.4F <= 0.01F)) {
            float[] hull = this.hulls[slot];
            boolean grabbed = this.grabbed != null && (this.grabbed == hand || mirrored);
            int accent = grabbed ? ThemePalette.MAGENTA : ClientBridge.themeTint(-3558657);
            float intensity = Math.max(hoverAmount, 0.32F * selectedAmount);
            float centerX = 0.0F;
            float centerY = 0.0F;

            for (int i = 0; i < points; i++) {
               centerX += hull[i * 2];
               centerY += hull[i * 2 + 1];
            }

            centerX /= points;
            centerY /= points;
            int fillColor = ColorUtil.withAlpha(ThemePalette.VIOLET, 0.07F * hoverAmount);

            for (int j = 0; j < points; j++) {
               int next = (j + 1) % points;
               if (hoverAmount > 0.01F) {
                  canvas.triangle(centerX, centerY, hull[j * 2], hull[j * 2 + 1], hull[next * 2], hull[next * 2 + 1], fillColor);
               }
            }

            for (int k = 0; k < points; k++) {
               int next = (k + 1) % points;
               canvas.line(
                  hull[k * 2], hull[k * 2 + 1], hull[next * 2], hull[next * 2 + 1], 7.0F, ColorUtil.withAlpha(ThemePalette.PURPLE, 0.1F * intensity)
               );
            }

            for (int hullIndex = 0; hullIndex < points; hullIndex++) {
               int next = (hullIndex + 1) % points;
               canvas.line(hull[hullIndex * 2], hull[hullIndex * 2 + 1], hull[next * 2], hull[next * 2 + 1], 1.4F, ColorUtil.withAlpha(accent, 0.85F * intensity));
            }
         }
      }
   }

   private void guides(UiContext uiContext, Canvas canvas) {
      boolean dragging = this.grabbed != null && this.grabButton == 0 && this.moved;
      float guideAmount = this.guide.target(dragging ? 1.0F : 0.0F).update(AnimationTiming.HOVER.dt(uiContext.dt));
      Hand grabbed = this.grabbed != null ? this.grabbed : this.editedHand();
      if (!(guideAmount <= 0.01F)) {
         int handSide = side(grabbed);
         float[] offset = ClientBridge.handMovementShown(grabbed);
         float[] origin = this.project(handSide * 0.56F, -0.52F, -0.72F);
         float[] tip = this.project(handSide * (0.56F + offset[0]), -0.52F + offset[1], -0.72F - offset[2]);
         if (origin != null && tip != null) {
            canvas.pushAlpha(guideAmount);
            float length = (float)Math.hypot(tip[0] - origin[0], tip[1] - origin[1]);
            if (length > 8.0F) {
               int segments = (int)(length / 9.0F);

               for (int i = 0; i < segments; i++) {
                  float progress = (i + 0.2F) / segments;
                  float guidesSegments = (i + 0.7F) / segments;
                  canvas.line(
                     lerp(origin[0], tip[0], progress),
                     lerp(origin[1], tip[1], progress),
                     lerp(origin[0], tip[0], guidesSegments),
                     lerp(origin[1], tip[1], guidesSegments),
                     1.2F,
                     ColorUtil.withAlpha(ClientBridge.themeTint(-1449985), 0.45F)
                  );
               }
            }

            boolean near = length < 3.0F;
            canvas.ring(origin[0], origin[1], 7.0F, 1.2F, ColorUtil.withAlpha(near ? ThemePalette.MAGENTA : ClientBridge.themeTint(-1449985), near ? 0.95F : 0.55F));
            canvas.text(
               FontManager.SEMIBOLD,
               "VANILLA",
               origin[0],
               origin[1] + 16.0F,
               7.5F,
               ColorUtil.withAlpha(ClientBridge.themeTint(-1449985), 0.6F),
               TextAlign.CENTER,
               TextBaseline.MIDDLE,
               0.1F
            );
            canvas.glowCircle(tip[0], tip[1], 3.2F, 8.0F, ColorUtil.withAlpha(ThemePalette.MAGENTA, 0.5F));
            canvas.circle(tip[0], tip[1], 3.2F, -1);
            canvas.popAlpha();
         }
      }
   }

   @Nullable
   private float[] project(float x, float y, float z) {
      Vector4f transform = HandTrailRenderer.projection().transform(new Vector4f(x, y, z, 1.0F));
      return transform.w <= 1.0E-4F ? null : new float[]{(transform.x / transform.w * 0.5F + 0.5F) * this.width, (0.5F - transform.y / transform.w * 0.5F) * this.height};
   }

   private void label(UiContext uiContext, Canvas canvas) {
      Hand hovered = this.hovered;
      boolean dragged = this.grabbed != null && this.moved;
      String handName = !dragged && !(uiContext.time - this.readoutAt < 1.2F) ? (hovered == null ? "" : this.handName(hovered)) : this.readout;
      float alpha = this.readoutAlpha.target((hovered == null || handName.isEmpty()) && !dragged ? 0.0F : 1.0F).update(AnimationTiming.HOVER.dt(uiContext.dt));
      if (!(alpha <= 0.01F) && !handName.isEmpty()) {
         Hand hand = hovered != null ? hovered : this.editedHand();
         int points = this.hullPoints[index(hand)];
         if (points >= 3) {
            float[] hull = this.hulls[index(hand)];
            float minX = Float.MAX_VALUE;
            float maxX = -Float.MAX_VALUE;
            float minY = Float.MAX_VALUE;

            for (int i = 0; i < points; i++) {
               minX = Math.min(minX, hull[i * 2]);
               maxX = Math.max(maxX, hull[i * 2]);
               minY = Math.min(minY, hull[i * 2 + 1]);
            }

            float popScale = this.pop.update(uiContext.dt);
            float textSize = 9.5F;
            float textWidth = canvas.textWidth(FontManager.SEMIBOLD, handName, textSize);
            float boxW = textWidth + 26.0F;
            float boxH = 22.0F;
            float minLeft = Math.max(this.freeLeft, 12.0F);
            float maxLeft = Math.max(minLeft, Math.min(this.freeRight, this.width - 12.0F) - boxW);
            float boxX = Math.clamp((Math.max(minX, this.freeLeft) + Math.min(maxX, this.freeRight)) / 2.0F - boxW / 2.0F, minLeft, maxLeft);
            float boxY = minY - boxH - 12.0F;
            if (boxY < 12.0F) {
               boxX = Math.clamp(this.mouseX + 16.0F, minLeft, maxLeft);
               boxY = Math.clamp(this.mouseY - boxH - 14.0F, 12.0F, this.height - boxH - 12.0F);
            }

            canvas.pushAlpha(alpha);
            canvas.push();
            canvas.scaleAround(1.0F + 0.08F * popScale, boxX + boxW / 2.0F, boxY + boxH / 2.0F);
            canvas.shadow(boxX, boxY, boxW, boxH, boxH / 2.0F, 14.0F, 0.0F, 0.0F, 4.0F, 1711276032);
            canvas.roundRect(boxX, boxY, boxW, boxH, boxH / 2.0F, ClientBridge.themeTint(-233566170));
            canvas.roundRectOutline(
               boxX, boxY, boxW, boxH, boxH / 2.0F, 1.0F, ColorUtil.lerp(654311423, ColorUtil.withAlpha(ThemePalette.MAGENTA, 0.6F), dragged ? 1.0F : 0.0F)
            );
            canvas.circle(boxX + 11.0F, boxY + boxH / 2.0F, 2.5F, dragged ? ThemePalette.MAGENTA : ThemePalette.PURPLE);
            canvas.text(FontManager.SEMIBOLD, handName, boxX + 18.0F, boxY + boxH / 2.0F, textSize, ThemePalette.TEXT, TextAlign.LEFT, TextBaseline.MIDDLE);
            canvas.pop();
            canvas.popAlpha();
         }
      }
   }

   private void toolbar(UiContext uiContext, Canvas canvas, float alpha) {
      Renderer renderer = Renderer.get();
      MinecraftClient client = MinecraftClient.getInstance();
      float bottomY = renderer.fromGui(client.getWindow().getScaledHeight() - 50) - 10.0F;
      float minX = Math.max(this.freeLeft, 16.0F);
      float maxX = Math.min(this.freeRight, this.width - 16.0F);
      String title = "Hand Studio";
      float titleWidth = canvas.textWidth(FontManager.SEMIBOLD, title, 9.5F);
      float chipsWidth = 0.0F;

      for (HandStudio.ToolbarButton button : HandStudio.ToolbarButton.values()) {
         chipsWidth += this.chipWidth(canvas, button) + (gapBefore(button) ? 14 : 5);
      }

      float barWidth = 30.0F + titleWidth + chipsWidth + 8.0F;
      float barX = this.dock().right() ? Math.min(maxX - barWidth, (minX + maxX) / 2.0F - barWidth / 2.0F) : Math.max(minX, (minX + maxX) / 2.0F - barWidth / 2.0F);
      float targetY = bottomY - 30.0F;
      if (!this.barPlaced) {
         this.barY.snap(targetY + 14.0F);
         this.barPlaced = true;
      }

      float barY = this.barY.target(targetY).update(AnimationTiming.MENU.dt(uiContext.dt));
      this.bar[0] = barX;
      this.bar[1] = barY - 17.0F - 6.0F;
      this.bar[2] = barWidth;
      this.bar[3] = 53.0F;
      this.hint(uiContext, canvas, barX + barWidth / 2.0F, barY - 6.0F - 17.0F);
      canvas.shadow(barX, barY, barWidth, 30.0F, 15.0F, 20.0F, 0.0F, 0.0F, 6.0F, 1711276032);
      canvas.roundRect(barX, barY, barWidth, 30.0F, 15.0F, ClientBridge.themeTint(-300872416));
      canvas.roundRectOutlineGradient(barX, barY, barWidth, 30.0F, 15.0F, 1.0F, 90.0F, 788529151, 184549375);
      canvas.icon("hand-grab", barX + 12.0F + 6.0F, barY + 15.0F, 12.0F, ThemePalette.PURPLE);
      canvas.text(FontManager.SEMIBOLD, title, barX + 12.0F + 12.0F + 6.0F, barY + 15.0F, 9.5F, ThemePalette.TEXT, TextAlign.LEFT, TextBaseline.MIDDLE);
      float cursorX = barX + 12.0F + 12.0F + 6.0F + titleWidth;

      for (HandStudio.ToolbarButton button : HandStudio.ToolbarButton.values()) {
         float gap = gapBefore(button) ? 14.0F : 5.0F;
         if (gapBefore(button)) {
            canvas.rect(cursorX + gap / 2.0F - 0.5F, barY + 8.0F, 1.0F, 14.0F, 486539263);
         }

         cursorX += gap;
         float chipW = this.chipWidth(canvas, button);
         float chipH = 22.0F;
         float chipY = barY + (30.0F - chipH) / 2.0F;
         button.rect[0] = cursorX;
         button.rect[1] = chipY;
         button.rect[2] = chipW;
         button.rect[3] = chipH;
         boolean hovered = this.grabbed == null && !uiContext.masked() && inside(button.rect, uiContext.mouseX, uiContext.mouseY);
         if (hovered) {
            uiContext.claim(button, UiContext.CursorShape.HAND);
         }

         float hoverAmount = button.hover.target(hovered ? 1.0F : 0.0F).update(AnimationTiming.HOVER.dt(uiContext.dt));
         boolean active = this.isActive(button);
         boolean confirming = button == HandStudio.ToolbarButton.RESET && this.resetArmed(uiContext.time);
         if (confirming) {
            canvas.roundRectGradient(
               cursorX,
               chipY,
               chipW,
               chipH,
               chipH / 2.0F,
               0.0F,
               ColorUtil.withAlpha(ThemePalette.MAGENTA, 0.85F + 0.15F * hoverAmount),
               ColorUtil.withAlpha(ThemePalette.PINK, 0.85F + 0.15F * hoverAmount)
            );
         } else if (active) {
            canvas.roundRectGradient(
               cursorX,
               chipY,
               chipW,
               chipH,
               chipH / 2.0F,
               0.0F,
               ColorUtil.withAlpha(ThemePalette.INDIGO, 0.85F + 0.15F * hoverAmount),
               ColorUtil.withAlpha(ThemePalette.PURPLE, 0.85F + 0.15F * hoverAmount)
            );
         } else {
            canvas.roundRect(cursorX, chipY, chipW, chipH, chipH / 2.0F, ColorUtil.lerp(352321535, 620756991, hoverAmount));
         }

         canvas.roundRectOutline(cursorX, chipY, chipW, chipH, chipH / 2.0F, 1.0F, ColorUtil.lerp(452984831, 1090519039, hoverAmount));
         int textColor = !active && !confirming ? ColorUtil.lerp(ThemePalette.TEXT_2, ThemePalette.TEXT, hoverAmount) : ThemePalette.TEXT;
         String iconName = button == HandStudio.ToolbarButton.SWING && ClientBridge.handMovementDemoSwing() ? "pause" : button.icon;
         if (button.label == null) {
            canvas.icon(iconName, cursorX + chipW / 2.0F, chipY + chipH / 2.0F, 12.0F, textColor);
         } else {
            String text = confirming ? "Confirm" : button.label;
            canvas.icon(
               iconName,
               cursorX + 11.0F + 5.5F,
               chipY + chipH / 2.0F,
               11.0F,
               button == HandStudio.ToolbarButton.DONE ? ColorUtil.lerp(ThemePalette.PURPLE, ThemePalette.TEXT, hoverAmount) : textColor
            );
            canvas.text(FontManager.MEDIUM, text, cursorX + 11.0F + 11.0F + 5.0F, chipY + chipH / 2.0F, 8.8F, textColor, TextAlign.LEFT, TextBaseline.MIDDLE);
         }

         cursorX += chipW;
      }
   }

   private static boolean gapBefore(HandStudio.ToolbarButton button) {
      return button == HandStudio.ToolbarButton.SWING || button == HandStudio.ToolbarButton.HELD || button == HandStudio.ToolbarButton.RESET;
   }

   private float chipWidth(Canvas canvas, HandStudio.ToolbarButton button) {
      if (button.label == null) {
         return 26.0F;
      } else {
         String text = button == HandStudio.ToolbarButton.RESET && this.resetArmed(Renderer.get().time()) ? "Confirm" : button.label;
         return 27.0F + canvas.textWidth(FontManager.MEDIUM, text, 8.8F) + 11.0F;
      }
   }

   private boolean isActive(HandStudio.ToolbarButton button) {
      return switch (button) {
         case SWING -> ClientBridge.handMovementDemoSwing();
         case WALK -> ClientBridge.handMovementDemoWalk();
         default -> button.shown() == this.shown;
      };
   }

   private boolean resetArmed(float now) {
      return now - this.resetArmedAt < 2.5F;
   }

   private void hint(UiContext uiContext, Canvas canvas, float centerX, float topY) {
      String hint = this.hintText(uiContext.time);
      if (!hint.equals(this.hint)) {
         this.previousHint = this.hint;
         this.hint = hint;
         this.hintChangedAt = uiContext.time;
      }

      float targetWidth = canvas.textWidth(FontManager.MEDIUM, this.hint, 7.8F) + 22.0F;
      float boxWidth = this.hintW.value() <= 0.0F ? this.hintW.snap(targetWidth).value() : this.hintW.target(targetWidth).update(uiContext.dt);
      float boxX = centerX - boxWidth / 2.0F;
      float progress = Easing.STANDARD.apply(Math.max(0.0F, Math.min(1.0F, (uiContext.time - this.hintChangedAt) / 0.22F)));
      float textY = topY + 8.5F;
      canvas.roundRect(boxX, topY, boxWidth, 17.0F, 8.5F, ClientBridge.themeTint(-703525600));
      canvas.roundRectOutline(boxX, topY, boxWidth, 17.0F, 8.5F, 1.0F, 452984831);
      canvas.pushClip(boxX, topY, boxWidth, 17.0F, 8.5F);
      if (progress < 1.0F && !this.previousHint.isEmpty()) {
         canvas.pushAlpha(1.0F - progress);
         canvas.text(FontManager.MEDIUM, this.previousHint, centerX, textY - 5.0F * progress, 7.8F, ThemePalette.TEXT_2, TextAlign.CENTER, TextBaseline.MIDDLE);
         canvas.popAlpha();
      }

      canvas.pushAlpha(progress);
      canvas.text(FontManager.MEDIUM, this.hint, centerX, textY + 5.0F * (1.0F - progress), 7.8F, ThemePalette.TEXT_2, TextAlign.CENTER, TextBaseline.MIDDLE);
      canvas.popAlpha();
      canvas.popClip();
   }

   private String hintText(float now) {
      if (this.resetArmed(now)) {
         return "Click again to put " + this.handName(this.editedHand()).toLowerCase(Locale.ROOT) + " back where Minecraft holds it";
      } else if (this.grabbed != null && this.moved) {
         return switch (this.grabButton) {
            case 0 -> "Near where Minecraft holds it, it settles there  ·  Hold Alt to place it freely";
            default -> alt() ? "Turning freely" : (shift() ? "Rolling  ·  Let go of Shift to turn" : "Turning  ·  Hold Shift to roll");
         };
      } else if (this.hovered != null) {
         return "Drag to move  ·  Right-drag to turn  ·  Scroll to resize  ·  Double-click to reset";
      } else if (this.hullPoints[0] < 3 && this.hullPoints[1] < 3) {
         return "Your hand is out of view: pick something to hold below";
      } else {
         return !this.module.switchedOn()
            ? "Hand Movement is off: turn it isActive to use this in game"
            : "Point at your hand, then drag it where you like it  ·  Space to hit";
      }
   }

   @Override
   public boolean mouseDown(float mouseX, float mouseY, int button) {
      if (!open) {
         return false;
      } else if (inside(this.bar, mouseX, mouseY)) {
         if (button == 0) {
            this.click(mouseX, mouseY);
         }

         return true;
      } else {
         Hand lastClickHand = this.free(mouseX) ? this.handAt(mouseX, mouseY) : null;
         if (lastClickHand != null && button <= 1) {
            if (!this.module.mirror.enabled()) {
               this.module.editing.set(lastClickHand == Hand.MAIN_HAND ? "Main hand" : "Off hand");
            }

            long now = System.currentTimeMillis();
            if (button == 0 && this.lastClickHand == lastClickHand && now - this.lastClick < 320L) {
               this.lastClickHand = null;
               this.placement(lastClickHand).reset();
               this.readout = "Back where Minecraft holds it";
               this.readoutAt = Renderer.get().time();
               this.pop.snap(0.0F).impulse(10.0F);
               ClientBridge.uiSoundsPlayWith(UiSound.SELECT, 1.0F, 0.7F);
               return true;
            } else {
               this.lastClick = now;
               this.lastClickHand = lastClickHand;
               this.grabbed = lastClickHand;
               this.grabButton = button;
               this.lastX = this.downX = mouseX;
               this.lastY = this.downY = mouseY;
               this.moved = false;
               HandMovementModule.HandTransform handTransform = this.placement(lastClickHand);
               this.rawA = button == 0 ? handTransform.x.get() : (shift() ? handTransform.roll.get() : handTransform.yaw.get());
               this.rawB = button == 0 ? handTransform.y.get() : handTransform.pitch.get();
               this.snapA = this.snapB = false;
               ClientBridge.uiSoundsPlayWith(UiSound.CLICK, 1.05F, 0.8F);
               return true;
            }
         } else {
            return false;
         }
      }
   }

   @Override
   public void mouseDrag(float mouseX, float mouseY) {
      Hand grabbed = this.grabbed;
      if (grabbed != null) {
         float dx = mouseX - this.lastX;
         float dy = mouseY - this.lastY;
         this.lastX = mouseX;
         this.lastY = mouseY;
         if (this.moved || !(Math.hypot(mouseX - this.downX, mouseY - this.downY) < 2.0)) {
            this.moved = true;
            HandMovementModule.HandTransform handTransform = this.placement(grabbed);
            int handSide = side(grabbed);
            if (this.grabButton == 0) {
               float[] offset = ClientBridge.handMovementShown(grabbed);
               float depth = 0.72F + offset[2];
               double scale = depth * Math.tan(Math.toRadians(HandTrailRenderer.fov()) / 2.0) / (this.height / 2.0F);
               this.rawA += handSide * dx * scale;
               this.rawB -= dy * scale;
               this.snapA = this.settle(handTransform.x, this.rawA, 0.015, this.snapA);
               this.snapB = this.settle(handTransform.y, this.rawB, 0.015, this.snapB);
               this.readout = "Sideways " + handTransform.x.display() + "   Height " + handTransform.y.display();
            } else if (shift()) {
               this.rawA += handSide * dx * 0.45;
               this.snapA = this.settle(handTransform.roll, this.rawA, 2.5, this.snapA);
               this.readout = "Roll " + handTransform.roll.display();
            } else {
               this.rawA += handSide * dx * 0.45;
               this.rawB += dy * 0.45;
               this.snapA = this.settle(handTransform.yaw, this.rawA, 2.5, this.snapA);
               this.snapB = this.settle(handTransform.pitch, this.rawB, 2.5, this.snapB);
               this.readout = "Turn " + handTransform.yaw.display() + "   Tilt " + handTransform.pitch.display();
            }

            this.readoutAt = Renderer.get().time();
         }
      }
   }

   private boolean settle(NumberSetting numberSetting, double rawA, double threshold, boolean wasSnapped) {
      boolean snapped = !alt() && Math.abs(rawA) < threshold;
      numberSetting.set(snapped ? 0.0 : rawA);
      if (snapped && !wasSnapped) {
         ClientBridge.uiSoundsPlayWith(UiSound.ORBIT_TICK, 1.1F, 0.6F);
      }

      return snapped;
   }

   @Override
   public void mouseUp(float mouseX, float mouseY, int button) {
      if (this.grabbed != null && this.moved) {
         ClientBridge.uiSoundsPlayWith(UiSound.TAB, 0.95F);
      }

      this.grabbed = null;
   }

   @Override
   public boolean scroll(float mouseX, float mouseY, double steps) {
      if (open && steps != 0.0 && this.free(mouseX)) {
         Hand handAt = this.handAt(mouseX, mouseY);
         if (handAt == null) {
            handAt = this.editedHand();
         }

         HandMovementModule.HandTransform handTransform = this.placement(handAt);
         int direction = steps > 0.0 ? 1 : -1;
         NumberSetting placementZ = shift() ? handTransform.z : handTransform.size;
         double before = placementZ.get();
         placementZ.set(before + (shift() ? -0.02 : 0.05) * direction);
         if (placementZ.get() == before) {
            ClientBridge.uiSoundsPlayWith(UiSound.DENY, 1.0F, 0.6F);
            return true;
         } else {
            this.readout = (shift() ? "Depth " : "Size ") + placementZ.display();
            this.readoutAt = Renderer.get().time();
            this.pop.snap(0.0F).impulse(12.0F);
            ClientBridge.uiSoundsPlayWith(UiSound.SLIDER_TICK, 0.8F + 0.5F * (float)placementZ.normalized());
            return true;
         }
      } else {
         return false;
      }
   }

   @Override
   public boolean keyPressed(int key) {
      if (!open) {
         return false;
      } else {
         HandMovementModule.HandTransform handTransform = this.placement(this.editedHand());
         double step = shift() ? 0.05 : 0.01;
         switch (key) {
            case GLFW.GLFW_KEY_SPACE:
               ClientBridge.handMovementHitOnce();
               return true;
            case GLFW.GLFW_KEY_RIGHT:
               nudge(handTransform.x, step * side(this.editedHand()));
               break;
            case GLFW.GLFW_KEY_LEFT:
               nudge(handTransform.x, -step * side(this.editedHand()));
               break;
            case GLFW.GLFW_KEY_DOWN:
               nudge(handTransform.y, -step);
               break;
            case GLFW.GLFW_KEY_UP:
               nudge(handTransform.y, step);
               break;
            default:
               return false;
         }

         this.readout = "Sideways " + handTransform.x.display() + "   Height " + handTransform.y.display();
         this.readoutAt = Renderer.get().time();
         return true;
      }
   }

   private static void nudge(NumberSetting placementX, double value) {
      placementX.set(placementX.get() + value);
      ClientBridge.uiSoundsPlayWith(UiSound.SLIDER_TICK, 0.8F + 0.5F * (float)placementX.normalized(), 0.7F);
   }

   private void click(float mouseX, float mouseY) {
      for (HandStudio.ToolbarButton toolbarButton : HandStudio.ToolbarButton.values()) {
         if (inside(toolbarButton.rect, mouseX, mouseY)) {
            float now = Renderer.get().time();
            switch (toolbarButton) {
               case SWING:
                  ClientBridge.handMovementSetDemoSwing(!ClientBridge.handMovementDemoSwing());
                  ClientBridge.uiSoundsPlay(ClientBridge.handMovementDemoSwing() ? UiSound.TOGGLE_ON : UiSound.TOGGLE_OFF);
                  break;
               case WALK:
                  ClientBridge.handMovementSetDemoWalk(!ClientBridge.handMovementDemoWalk());
                  ClientBridge.uiSoundsPlay(ClientBridge.handMovementDemoWalk() ? UiSound.TOGGLE_ON : UiSound.TOGGLE_OFF);
                  break;
               case HELD:
               case SWORD:
               case PICKAXE:
               case AXE:
               case BLOCK:
               case HAND:
               default:
                  HandStudio.ItemView shown = toolbarButton.shown();
                  if (shown != null && shown != this.shown) {
                     this.shown = shown;
                     ClientBridge.handMovementSetPreview(shown.stack());
                     ClientBridge.uiSoundsPlayWith(UiSound.SELECT, 1.1F, 0.7F);
                  }
                  break;
               case RESET:
                  if (this.resetArmed(now)) {
                     this.resetArmedAt = -10.0F;
                     this.placement(this.editedHand()).reset();
                     ClientBridge.uiSoundsPlay(UiSound.COLLAPSE);
                  } else {
                     this.resetArmedAt = now;
                     ClientBridge.uiSoundsPlayWith(UiSound.TAB, 1.15F);
                  }
                  break;
               case DONE:
                  this.closeRequested = true;
                  ClientBridge.uiSoundsPlay(UiSound.CLICK);
            }

            return;
         }
      }
   }

   public void devDrag(float dx, float dy, int button, boolean hold) {
      int points = this.hullPoints[0];
      if (points >= 3) {
         float centerX = 0.0F;
         float centerY = 0.0F;

         for (int i = 0; i < points; i++) {
            centerX += this.hulls[0][i * 2];
            centerY += this.hulls[0][i * 2 + 1];
         }

         centerX = Math.max(this.freeLeft + 4.0F, Math.min(centerX / points, this.freeRight - 4.0F));
         centerY /= points;
         if (this.mouseDown(centerX, centerY, button)) {
            for (int step = 1; step <= 10; step++) {
               this.mouseDrag(centerX + dx * step / 10.0F, centerY + dy * step / 10.0F);
            }

            if (!hold) {
               this.mouseUp(centerX + dx, centerY + dy, button);
            }
         }
      }
   }

   public void devScroll(int steps) {
      float x = side(Hand.MAIN_HAND) > 0 ? this.width - 60.0F : 60.0F;

      for (int i = 0; i < Math.abs(steps); i++) {
         this.scroll(x, this.height - 120.0F, Integer.signum(steps));
      }
   }

   public void devChip(String text) {
      HandStudio.ToolbarButton toolbarButton = HandStudio.ToolbarButton.valueOf(text.toUpperCase(Locale.ROOT));
      if (toolbarButton.rect[2] > 0.0F) {
         this.click(toolbarButton.rect[0] + toolbarButton.rect[2] / 2.0F, toolbarButton.rect[1] + toolbarButton.rect[3] / 2.0F);
      }
   }

   private boolean free(float x) {
      return x >= this.freeLeft && x <= this.freeRight;
   }

   @Nullable
   private Hand handAt(float x, float y) {
      Hand best = null;
      float bestDistance = 10.0F;

      for (Hand hand : Hand.values()) {
         int slot = index(hand);
         float nearest = distance(this.hulls[slot], this.hullPoints[slot], x, y);
         if (nearest < bestDistance) {
            bestDistance = nearest;
            best = hand;
         }
      }

      return best;
   }

   private static float distance(float[] points, int count, float x, float y) {
      if (count < 3) {
         return Float.MAX_VALUE;
      } else {
         boolean contained = true;
         float sign = 0.0F;
         float nearest = Float.MAX_VALUE;

         for (int i = 0; i < count; i++) {
            int next = (i + 1) % count;
            float ax = points[i * 2];
            float ay = points[i * 2 + 1];
            float bx = points[next * 2];
            float by = points[next * 2 + 1];
            float cross = (bx - ax) * (y - ay) - (by - ay) * (x - ax);
            if (cross != 0.0F) {
               if (sign == 0.0F) {
                  sign = Math.signum(cross);
               } else if (Math.signum(cross) != sign) {
                  contained = false;
               }
            }

            float edgeX = bx - ax;
            float edgeY = by - ay;
            float distanceSquared = Math.clamp(((x - ax) * edgeX + (y - ay) * edgeY) / Math.max(1.0E-6F, edgeX * edgeX + edgeY * edgeY), 0.0F, 1.0F);
            nearest = Math.min(nearest, (float)Math.hypot(x - (ax + edgeX * distanceSquared), y - (ay + edgeY * distanceSquared)));
         }

         return contained ? 0.0F : nearest;
      }
   }

   private HandMovementModule.HandTransform placement(Hand hand) {
      return hand != Hand.MAIN_HAND && !this.module.mirror.enabled() ? this.module.off : this.module.main;
   }

   private Hand editedHand() {
      return !this.module.mirror.enabled() && !this.module.editing.is("Main hand") ? Hand.OFF_HAND : Hand.MAIN_HAND;
   }

   private String handName(Hand hovered) {
      if (this.module.mirror.enabled()) {
         return "Both hands";
      } else {
         return hovered == Hand.MAIN_HAND ? "Main hand" : "Off hand";
      }
   }

   private static int side(Hand grabbed) {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      Arm mainArm = player != null ? player.getMainArm() : Arm.RIGHT;
      Arm arm = grabbed == Hand.MAIN_HAND ? mainArm : mainArm.getOpposite();
      return arm == Arm.RIGHT ? 1 : -1;
   }

   private static int index(Hand hand) {
      return hand == Hand.MAIN_HAND ? 0 : 1;
   }

   private static boolean shift() {
      Window window = MinecraftClient.getInstance().getWindow();
      return InputUtil.isKeyPressed(window, 340) || InputUtil.isKeyPressed(window, 344);
   }

   private static boolean alt() {
      Window window = MinecraftClient.getInstance().getWindow();
      return InputUtil.isKeyPressed(window, 342) || InputUtil.isKeyPressed(window, 346);
   }

   private static boolean inside(float[] rect, float x, float y) {
      return rect[2] > 0.0F && x >= rect[0] && x <= rect[0] + rect[2] && y >= rect[1] && y <= rect[1] + rect[3];
   }

   private static float lerp(float from, float to, float progress) {
      return from + (to - from) * progress;
   }

   private static enum ItemView {
      HELD("Held", "hand-grab", null),
      SWORD("Sword", "sword", Items.DIAMOND_SWORD),
      PICKAXE("Pickaxe", "pickaxe", Items.DIAMOND_PICKAXE),
      AXE("Axe", "axe", Items.DIAMOND_AXE),
      BLOCK("Block", "box", Items.AMETHYST_BLOCK),
      HAND("Hand", "hand", Items.AIR);

      final String label;
      final String icon;
      @Nullable
      final Item item;

      private ItemView(String text, String icon, @Nullable Item item) {
         this.label = text;
         this.icon = icon;
         this.item = item;
      }

      @Nullable
      ItemStack stack() {
         return this.item == null ? null : (this.item == Items.AIR ? ItemStack.EMPTY : new ItemStack(this.item));
      }
   }

   private static enum ToolbarButton {
      SWING("Swing", "play"),
      WALK("Walk", "footprints"),
      HELD(null, "hand-grab"),
      SWORD(null, "sword"),
      PICKAXE(null, "pickaxe"),
      AXE(null, "axe"),
      BLOCK(null, "box"),
      HAND(null, "hand"),
      RESET("Reset", "rotate-ccw"),
      DONE("Done", "check");

      @Nullable
      final String label;
      final String icon;
      final float[] rect = new float[4];
      final Spring hover = Spring.smooth(0.0F);

      private ToolbarButton(@Nullable String text, String icon) {
         this.label = text;
         this.icon = icon;
      }

      @Nullable
      HandStudio.ItemView shown() {
         return switch (this) {
            case HELD -> HandStudio.ItemView.HELD;
            case SWORD -> HandStudio.ItemView.SWORD;
            case PICKAXE -> HandStudio.ItemView.PICKAXE;
            case AXE -> HandStudio.ItemView.AXE;
            case BLOCK -> HandStudio.ItemView.BLOCK;
            case HAND -> HandStudio.ItemView.HAND;
            default -> null;
         };
      }
   }
}
