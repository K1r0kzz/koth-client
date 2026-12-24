package dev.koth.visuals.module.impl.cosmetics.wings;

import dev.koth.visuals.hud.animation.AnimationTiming;
import dev.koth.visuals.hud.animation.Spring;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.profile.AvatarRenderer;
import dev.koth.visuals.profile.SkinHelper;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.render.ColorUtil;
import dev.koth.visuals.render.FontManager;
import dev.koth.visuals.render.TextAlign;
import dev.koth.visuals.render.TextBaseline;
import dev.koth.visuals.client.sound.UiSound;
import dev.koth.visuals.gui.ThemePalette;
import dev.koth.visuals.gui.UiContext;
import java.util.Locale;
import net.minecraft.entity.player.SkinTextures;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.cosmetics.WingsModule;
public final class WingWardrobe {
   private static final int LILAC = -4222985;
   private static final float TOP = 36.0F;
   private static final float STAGE = 268.0F;
   private static final float GAP = 12.0F;
   private static final float CARD = 96.0F;
   private static final float CARD_GAP = 7.0F;
   private static final float FOOT = 34.0F;
   public static final float HEIGHT = 446.0F;
   private static final WingDesign[] DESIGNS = WingDesign.values();
   private static final float BODY = 32.0F;
   private static final float GRAB = 16.0F;
   private final WingsModule module;
   private final Spring[] hovers = new Spring[DESIGNS.length + 1];
   private final Spring knobHover = Spring.smooth(0.0F);
   private final Spring knobHeld = Spring.smooth(0.0F);
   private final Spring knobShown = Spring.smooth(0.0F);
   private final AvatarRenderer.StagePose pose = new AvatarRenderer.StagePose();
   private final WingStudioRenderer stage = new WingStudioRenderer();
   private final WingStudioRenderer cards = new WingStudioRenderer();
   private final WingRig rig = new WingRig();
   private final WingRig.FlightInput in = new WingRig.FlightInput();
   private final WingPreview.PreviewRigs cardRigs = new WingPreview.PreviewRigs();
   private final float[] tip = new float[3];
   private final float[] shoulder = new float[3];
   private final float[] screen = new float[2];
   private final float[] from = new float[2];
   private float x;
   private float y;
   private float w;
   private float time;
   private boolean interactive;
   private boolean dragging;
   private boolean knobKnown;
   private float knobX;
   private float knobY;
   private float rootX;
   private float rootY;
   private boolean rightWing;
   @Nullable
   private WingDesign hovered;
   @Nullable
   private static WingWardrobe last;

   public WingWardrobe(WingsModule module) {
      this.module = module;

      for (int i = 0; i < this.hovers.length; i++) {
         this.hovers[i] = Spring.smooth(0.0F);
      }
   }

   public void render(UiContext context, float x, float y, float width, boolean enabled) {
      this.x = x;
      this.y = y;
      this.w = width;
      this.interactive = enabled && !context.masked();
      last = this;
      float dt = Math.min(context.dt, 0.1F);
      this.time += dt;
      Canvas canvas = context.canvas;
      WingDesign selected = this.module.selected();
      WingDesign displayed = this.hovered != null ? this.hovered : selected;
      if (this.hovered != null) {
         WingsRuntime.tryOn(this.hovered);
      }

      WingTextures.prepare();
      canvas.text(FontManager.MEDIUM, "Wardrobe", x, y + 10.0F, 13.5F, ThemePalette.TEXT);
      canvas.text(FontManager.REGULAR, "Drag a wingtip to size them", x + width, y + 12.0F, 10.5F, ThemePalette.TEXT_3, TextAlign.RIGHT, TextBaseline.TOP);
      this.stage(context, canvas, x, y + 36.0F, width, displayed, dt);
      float cardWidth = (width - (DESIGNS.length - 1) * 7.0F) / DESIGNS.length;
      float cardY = y + 36.0F + 268.0F + 12.0F;
      WingDesign hoveredDesign = null;
      int colour = this.module.colour.get();
      float glow = this.module.glow.get().floatValue();

      for (int i = 0; i < DESIGNS.length; i++) {
         WingDesign design = DESIGNS[i];
         float cardX = x + i * (cardWidth + 7.0F);
         boolean cardHovered = this.interactive && !this.dragging && context.hover(this.hovers[i], cardX, cardY, cardWidth, 96.0F, UiContext.CursorShape.HAND);
         float hoverAmount = this.hovers[i].target(cardHovered ? 1.0F : 0.0F).update(AnimationTiming.HOVER.dt(context.dt));
         if (cardHovered) {
            hoveredDesign = design;
         }

         boolean isSelected = design == selected;
         canvas.roundRect(cardX, cardY, cardWidth, 96.0F, 10.0F, ColorUtil.lerp(ClientBridge.themeTint(-15725031), ClientBridge.themeTint(-4222985), (isSelected ? 0.1F : 0.025F) + hoverAmount * 0.04F));
         canvas.roundRectOutline(
            cardX, cardY, cardWidth, 96.0F, 10.0F, isSelected ? 1.3F : 1.0F, ColorUtil.withAlpha(ClientBridge.themeTint(-4222985), isSelected ? 0.72F : 0.12F + hoverAmount * 0.2F)
         );
         float previewHeight = 58.0F;
         float centerX = cardX + cardWidth / 2.0F;
         canvas.glowCircle(
            centerX, cardY + previewHeight * 0.5F + 4.0F, cardWidth * 0.28F, cardWidth * 0.55F, ColorUtil.withAlpha(colour, 0.08F + 0.12F * hoverAmount + (isSelected ? 0.06F : 0.0F))
         );
         WingRig wingRig = this.cardRigs.step(design, hoverAmount, this.time);
         this.cards.build(design, wingRig.left, wingRig.right, 1.0F, colour, glow * 0.8F, 0.0F, wingRig.time());
         this.cards.card(canvas, design, cardX + 3.0F, cardY + 4.0F, cardWidth - 6.0F, previewHeight, hoverAmount, this.time);
         canvas.textEllipsized(
            FontManager.SEMIBOLD,
            design.label,
            centerX,
            cardY + 96.0F - 26.0F,
            11.0F,
            cardWidth - 10.0F,
            isSelected ? ThemePalette.TEXT : ColorUtil.lerp(ThemePalette.TEXT_2, ThemePalette.TEXT, hoverAmount),
            TextAlign.CENTER,
            TextBaseline.MIDDLE
         );
         canvas.textEllipsized(
            FontManager.MEDIUM,
            design.family.toUpperCase(Locale.ROOT),
            centerX,
            cardY + 96.0F - 12.0F,
            7.2F,
            cardWidth - 10.0F,
            ColorUtil.lerp(ThemePalette.TEXT_3, colour, 0.35F + 0.4F * Math.max(hoverAmount, isSelected ? 1.0F : 0.0F)),
            TextAlign.CENTER,
            TextBaseline.MIDDLE
         );
         if (isSelected) {
            canvas.circle(cardX + cardWidth - 11.0F, cardY + 11.0F, 5.5F, ClientBridge.themeTint(-4222985));
            canvas.icon("check", cardX + cardWidth - 11.0F, cardY + 11.0F, 8.0F, ThemePalette.BG_1);
         }
      }

      this.hovered = hoveredDesign;
      float footerY = y + 446.0F - 17.0F;
      canvas.circle(x + 3.0F, footerY, 2.5F, colour);
      canvas.textEllipsized(
         FontManager.REGULAR, displayed.description, x + 14.0F, footerY, 10.5F, width - 14.0F, ThemePalette.TEXT_2, TextAlign.LEFT, TextBaseline.MIDDLE
      );
   }

   private void stage(UiContext context, Canvas canvas, float x, float y, float width, WingDesign displayed, float dt) {
      canvas.roundRectGradient(x, y, width, 268.0F, 12.0F, 90.0F, ClientBridge.themeTint(-14870991), ClientBridge.themeTint(-16053995));
      canvas.roundRectOutline(x, y, width, 268.0F, 12.0F, 1.0F, ClientBridge.themeTint(633708021));
      canvas.pushClip(x + 1.0F, y + 1.0F, width - 2.0F, 266.0F, 11.0F);
      float centerX = x + width / 2.0F;
      float bottomInset = 18.0F;
      float floorY = y + 268.0F - bottomInset;
      float scale = Math.min(3.8525F, width / 118.0F);
      int colour = this.module.colour.get();
      canvas.glowCircle(centerX, floorY - 32.0F * scale * 0.62F, 32.0F * scale * 0.3F, 32.0F * scale * 1.1F, ColorUtil.withAlpha(colour, 0.16F));

      for (int i = 0; i < 16; i++) {
         float starX = x + 14.0F + hash(i * 3) * (width - 28.0F);
         float starY = y + 8.0F + hash(i * 3 + 1) * 209.04F;
         float twinkle = 0.5F + 0.5F * (float)Math.sin(this.time * (0.7F + hash(i * 3 + 2)) + i);
         canvas.circle(starX, starY, 0.6F + hash(i * 7) * 0.7F, ColorUtil.withAlpha(-1, 0.08F + 0.25F * twinkle));
      }

      canvas.push();
      canvas.translate(centerX, floorY);
      canvas.scale(1.0F, 0.24F);
      canvas.softCircle(0.0F, 0.0F, width * 0.16F, width * 0.12F, -1341979384);
      canvas.ring(0.0F, 0.0F, width * 0.26F, 0.8F, ColorUtil.withAlpha(ClientBridge.themeTint(-4222985), 0.2F));
      canvas.pop();
      boolean knobHovered = this.interactive && this.knobKnown && (this.dragging || context.insideCircle(this.knobX, this.knobY, 16.0F));
      if (knobHovered) {
         context.claim(this.knobHover, UiContext.CursorShape.MOVE);
      }

      boolean stageHovered = this.interactive
         && !knobHovered
         && !this.dragging
         && context.hover(this.hovers[this.hovers.length - 1], x, y, width, 268.0F, UiContext.CursorShape.HAND);
      float stageHover = this.hovers[this.hovers.length - 1].target(stageHovered ? 1.0F : 0.0F).update(AnimationTiming.HOVER.dt(context.dt));
      WingRig.FlightInput rigInput = this.in;
      rigInput.dt = dt;
      rigInput.restOpen = true;
      rigInput.kind = displayed.kind;
      rigInput.ground = true;
      if (this.dragging) {
         this.rig.act(WingRig.FlightState.SPREAD, 0.3F);
      }

      if (dt > 0.0F) {
         this.rig.update(rigInput);
      }

      SkinTextures skin = SkinHelper.skin();
      boolean hasCape = skin != null && skin.cape() != null;
      this.stage
         .build(displayed, this.rig.left, this.rig.right, this.module.size(), colour, this.module.glow.get().floatValue(), hasCape ? 1.0F : 0.0F, this.rig.time());
      float yawWobble = 0.12F * (float)Math.sin(this.time * 0.35F);
      this.pose.yaw = (float) Math.PI + yawWobble;
      this.pose.time = this.time;
      this.pose.headYaw = 0.15F * (float)Math.sin(this.time * 0.45F);
      this.pose.headPitch = 0.05F;
      this.pose.capeLean = 8.0F;
      boolean avatarDrawn = skin != null
         && AvatarRenderer.draw(canvas, skin, this.pose, x, y, width, 268.0F, scale, bottomInset, 1.0F, stageHover * 0.5F, this.time, this.stage);
      this.knob(canvas, context, avatarDrawn, y, dt, knobHovered);
      canvas.text(
         FontManager.MEDIUM,
         String.format(Locale.ROOT, "%02d / %s", displayed.ordinal() + 1, ClientBridge.translationsTr(displayed.label).toUpperCase(Locale.ROOT)),
         x + 14.0F,
         y + 17.0F,
         8.6F,
         ThemePalette.TEXT_2,
         TextAlign.LEFT,
         TextBaseline.TOP,
         0.06F
      );
      canvas.text(
         FontManager.REGULAR,
         "Click and they beat",
         centerX,
         y + 268.0F - 9.0F,
         9.0F,
         stageHover > 0.5F ? ThemePalette.TEXT_2 : ThemePalette.TEXT_3,
         TextAlign.CENTER,
         TextBaseline.MIDDLE
      );
      canvas.popClip();
   }

   private void knob(Canvas canvas, UiContext context, boolean avatarDrawn, float y, float dt, boolean hovered) {
      this.knobKnown = false;
      if (avatarDrawn) {
         float maxX = -Float.MAX_VALUE;

         for (int i = 0; i < 2; i++) {
            this.stage.tip(i == 1, this.tip, this.shoulder);
            if (AvatarRenderer.toCanvas(this.tip[0], this.tip[1], this.tip[2], this.screen)
               && AvatarRenderer.toCanvas(this.shoulder[0], this.shoulder[1], this.shoulder[2], this.from)
               && this.screen[0] > maxX) {
               maxX = this.screen[0];
               this.knobX = this.screen[0];
               this.knobY = this.screen[1];
               this.rootX = this.from[0];
               this.rootY = this.from[1];
               this.rightWing = i == 1;
               this.knobKnown = true;
            }
         }
      }

      float shown = this.knobShown.target(this.knobKnown && this.interactive ? 1.0F : 0.0F).update(AnimationTiming.MENU.dt(dt));
      float hover = this.knobHover.target(hovered ? 1.0F : 0.0F).update(AnimationTiming.HOVER.dt(dt));
      float held = this.knobHeld.target(this.dragging ? 1.0F : 0.0F).update(AnimationTiming.HOVER.dt(dt));
      if (this.knobKnown && !(shown < 0.01F)) {
         int accent = ClientBridge.themeAccent();
         canvas.pushAlpha(shown);
         float emphasis = 0.25F + 0.75F * Math.max(hover, held);
         canvas.line(
            this.rootX,
            this.rootY,
            this.knobX,
            this.knobY,
            1.4F,
            ColorUtil.withAlpha(accent, 0.0F),
            ColorUtil.withAlpha(ColorUtil.lerp(accent, -1, 0.3F), 0.35F + 0.4F * emphasis)
         );
         float radius = 6.5F * (1.0F + 0.22F * hover + 0.16F * held);
         canvas.glowCircle(this.knobX, this.knobY, radius, radius * 3.2F, ColorUtil.withAlpha(accent, 0.22F + 0.25F * Math.max(hover, held)));
         canvas.circle(this.knobX, this.knobY + 1.2F, radius + 1.0F, 1426063360);
         canvas.circle(this.knobX, this.knobY, radius, ColorUtil.lerp(accent, -1, 0.2F + 0.2F * hover));
         canvas.circle(this.knobX, this.knobY, radius * 0.42F, -1);
         canvas.ring(this.knobX, this.knobY, radius, 1.3F, ColorUtil.withAlpha(-1, 0.7F + 0.3F * hover));
         float active = Math.max(hover, held);
         if (active > 0.01F) {
            NumberSetting size = this.module.size;
            String text = "Size";
            String valueText = size.display();
            float labelWidth = canvas.textWidth(FontManager.MEDIUM, text, 10.5F);
            float valueWidth = canvas.textWidth(FontManager.SEMIBOLD, valueText, 12.0F);
            float pillWidth = labelWidth + valueWidth + 30.0F;
            float pillHeight = 26.0F;
            float pillX = this.knobX + 16.0F + pillWidth > this.x + this.w - 6.0F ? this.knobX - 16.0F - pillWidth : this.knobX + 16.0F;
            float pillY = Math.max(y + 6.0F, this.knobY - pillHeight - 10.0F);
            canvas.pushAlpha(active);
            canvas.shadow(pillX, pillY, pillWidth, pillHeight, pillHeight / 2.0F, 14.0F, 1426063360);
            canvas.roundRect(pillX, pillY, pillWidth, pillHeight, pillHeight / 2.0F, ColorUtil.withAlpha(-15725538, 0.86F));
            canvas.roundRectOutline(pillX, pillY, pillWidth, pillHeight, pillHeight / 2.0F, 1.0F, ColorUtil.withAlpha(accent, 0.5F));
            canvas.text(FontManager.MEDIUM, text, pillX + 12.0F, pillY + pillHeight / 2.0F, 10.5F, ThemePalette.TEXT_2, TextAlign.LEFT, TextBaseline.MIDDLE);
            canvas.text(FontManager.SEMIBOLD, valueText, pillX + 18.0F + labelWidth, pillY + pillHeight / 2.0F, 12.0F, ThemePalette.TEXT, TextAlign.LEFT, TextBaseline.MIDDLE);
            canvas.popAlpha();
         }

         canvas.popAlpha();
      }
   }

   private void flap() {
      this.rig.act(WingRig.FlightState.FLAP, 1.3F);
      WingsRuntime.rig().act(WingRig.FlightState.FLAP, 1.3F);
   }

   public boolean mouseDown(float mouseX, float mouseY, int button) {
      if (this.interactive && button == 0 && !(mouseX < this.x) && !(mouseX >= this.x + this.w)) {
         float localY = mouseY - this.y;
         if (this.knobKnown && localY >= 36.0F && localY < 304.0F) {
            float deltaX = mouseX - this.knobX;
            float deltaY = mouseY - this.knobY;
            if (deltaX * deltaX + deltaY * deltaY <= 256.0F) {
               this.dragging = true;
               ClientBridge.uiSoundsPlay(UiSound.CLICK);
               return true;
            }
         }

         if (localY >= 36.0F && localY < 304.0F) {
            this.flap();
            ClientBridge.uiSoundsPlay(UiSound.CLICK);
            return true;
         } else {
            float cardsY = 316.0F;
            float cardWidth = (this.w - (DESIGNS.length - 1) * 7.0F) / DESIGNS.length;
            int index = (int)((mouseX - this.x) / (cardWidth + 7.0F));
            if (!(localY < cardsY) && !(localY >= cardsY + 96.0F) && index < DESIGNS.length && !(mouseX - this.x - index * (cardWidth + 7.0F) > cardWidth)) {
               if (this.module.selected() != DESIGNS[index]) {
                  this.module.design.set(DESIGNS[index].label);
               }

               this.flap();
               ClientBridge.uiSoundsPlay(UiSound.SELECT);
               return true;
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   public void mouseDrag(float mouseX, float mouseY) {
      if (this.dragging) {
         NumberSetting size = this.module.size;
         float currentSize = this.module.size();
         this.stage.tip(this.rightWing, this.tip, this.shoulder);
         double minSize = size.min();
         double maxSize = size.max();
         double bestSize = currentSize;
         double bestDistance = Double.MAX_VALUE;
         int steps = 96;

         for (int i = 0; i <= steps; i++) {
            double candidateSize = minSize + (maxSize - minSize) * i / steps;
            double candidateDistance = this.distance((float)candidateSize / currentSize, mouseX, mouseY);
            if (candidateDistance < bestDistance) {
               bestDistance = candidateDistance;
               bestSize = candidateSize;
            }
         }

         bestSize = Math.round(bestSize / 0.01) * 0.01;
         bestSize = Math.max(minSize, Math.min(maxSize, bestSize));
         if (Math.abs(bestSize - size.get()) > 1.0E-6) {
            size.set(bestSize);
         }
      }
   }

   private double distance(float candidateSize, float targetX, float targetY) {
      float pointX = this.shoulder[0] + (this.tip[0] - this.shoulder[0]) * candidateSize;
      float pointY = this.shoulder[1] + (this.tip[1] - this.shoulder[1]) * candidateSize;
      float pointZ = this.shoulder[2] + (this.tip[2] - this.shoulder[2]) * candidateSize;
      if (!AvatarRenderer.toCanvas(pointX, pointY, pointZ, this.screen)) {
         return Double.MAX_VALUE;
      } else {
         double dx = this.screen[0] - targetX;
         double dy = this.screen[1] - targetY;
         return dx * dx + dy * dy;
      }
   }

   public void mouseUp() {
      this.dragging = false;
   }

   static void dev(String[] parts) {
      WingWardrobe wingWardrobe = last;
      if (wingWardrobe == null) {
         KothBase.LOGGER.info("Wings: no wardrobe drawn yet");
      } else {
         String command = parts[0];
         switch (command) {
            case "grab":
               wingWardrobe.mouseDown(wingWardrobe.knobX, wingWardrobe.knobY, 0);
               break;
            case "drag":
               float fraction = Float.parseFloat(parts[1]);
               wingWardrobe.mouseDrag(wingWardrobe.rootX + (wingWardrobe.knobX - wingWardrobe.rootX) * fraction, wingWardrobe.rootY + (wingWardrobe.knobY - wingWardrobe.rootY) * fraction);
               break;
            case "let":
               wingWardrobe.mouseUp();
         }

         KothBase.LOGGER
            .info(
               "Wings: wardrobe knob known {} held {} at {} {} shoulder {} {} ({} wing) size {}",
               new Object[]{
                  wingWardrobe.knobKnown, wingWardrobe.dragging, wingWardrobe.knobX, wingWardrobe.knobY, wingWardrobe.rootX, wingWardrobe.rootY, wingWardrobe.rightWing ? "right" : "left", wingWardrobe.module.size()
               }
            );
      }
   }

   private static float hash(int seed) {
      int hash = seed * 668265261;
      hash ^= hash >>> 15;
      hash *= 739982445;
      hash ^= hash >>> 12;
      return (hash & 65535) / 65535.0F;
   }
}
