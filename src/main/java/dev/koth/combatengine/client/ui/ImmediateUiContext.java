package dev.koth.combatengine.client.ui;

import dev.koth.combatengine.client.keyboard.InputKey;
import java.util.ArrayDeque;
import java.util.Deque;

public final class ImmediateUiContext {
   private static final int PRIMARY_BUTTON = InputKey.MOUSE_LEFT.code();
   private final InputState input = new InputState();
   private final Deque<UiId> ids = new ArrayDeque<>();
   private final Deque<UiRect> clips = new ArrayDeque<>();
   private LayoutMetrics canvas = LayoutMetrics.fit(1920.0F, 1080.0F, 1920.0F, 1080.0F);
   private UiId hoveredId = UiId.NONE;
   private UiId activeId = UiId.NONE;
   private UiId focusedId = UiId.NONE;
   private boolean enabled = true;
   private boolean pressConsumed;
   private boolean releaseConsumed;

   public void beginFrame(float screenWidth, float screenHeight, float logicalWidth, float logicalHeight) {
      this.canvas = LayoutMetrics.fit(screenWidth, screenHeight, logicalWidth, logicalHeight);
      this.hoveredId = UiId.NONE;
      this.pressConsumed = false;
      this.releaseConsumed = false;
      this.ids.clear();
      this.ids.push(UiId.ROOT);
      this.clips.clear();
      this.clips.push(new UiRect(0.0F, 0.0F, logicalWidth, logicalHeight));
   }

   public void endFrame() {
      if (this.input.wasReleased(PRIMARY_BUTTON) && !this.releaseConsumed) {
         this.activeId = UiId.NONE;
      }

      this.input.endFrame();
      this.ids.clear();
      this.clips.clear();
   }

   public Interaction interact(CharSequence label, UiRect bounds) {
      return this.interact(this.id(label), bounds);
   }

   public Interaction interact(UiId id, UiRect bounds) {
      if (this.enabled && !this.clips.isEmpty()) {
         float mouseX = this.mouseX();
         float mouseY = this.mouseY();
         UiRect clipped = bounds.intersection(this.clips.peek());
         boolean hovered = clipped.width() > 0.0F && clipped.height() > 0.0F && clipped.contains(mouseX, mouseY);
         if (hovered) {
            this.hoveredId = id;
         }

         boolean pressed = hovered && this.input.wasPressed(PRIMARY_BUTTON) && !this.pressConsumed;
         if (pressed) {
            this.activeId = id;
            this.pressConsumed = true;
         }

         boolean held = this.activeId.equals(id) && this.input.isDown(PRIMARY_BUTTON);
         boolean released = this.activeId.equals(id) && this.input.wasReleased(PRIMARY_BUTTON) && !this.releaseConsumed;
         boolean clicked = released && hovered;
         if (released) {
            this.releaseConsumed = true;
            this.activeId = UiId.NONE;
         }

         return new Interaction(hovered, held, pressed, released, clicked);
      } else {
         return Interaction.NONE;
      }
   }

   public UiId id(CharSequence label) {
      return this.ids.peek().child(label);
   }

   public void pushId(CharSequence label) {
      this.ids.push(this.id(label));
   }

   public void pushId(int value) {
      this.ids.push(this.ids.peek().child(value));
   }

   public void popId() {
      if (this.ids.size() <= 1) {
         throw new IllegalStateException("Cannot pop the root widget ID");
      } else {
         this.ids.pop();
      }
   }

   public void pushClip(UiRect clip) {
      this.clips.push(clip.intersection(this.clips.peek()));
   }

   public void popClip() {
      if (this.clips.size() <= 1) {
         throw new IllegalStateException("Cannot pop the root clip");
      } else {
         this.clips.pop();
      }
   }

   public void focus(UiId id) {
      this.focusedId = id;
   }

   public void clearFocus() {
      this.focusedId = UiId.NONE;
   }

   public boolean isFocused(UiId id) {
      return this.focusedId.equals(id);
   }

   public boolean isHovered(UiId id) {
      return this.hoveredId.equals(id);
   }

   public boolean isActive(UiId id) {
      return this.activeId.equals(id);
   }

   public UiId hoveredId() {
      return this.hoveredId;
   }

   public UiId activeId() {
      return this.activeId;
   }

   public LayoutMetrics canvas() {
      return this.canvas;
   }

   public InputState input() {
      return this.input;
   }

   public float mouseX() {
      return this.canvas.toLogicalX(this.input.mouseX());
   }

   public float mouseY() {
      return this.canvas.toLogicalY(this.input.mouseY());
   }

   public void setEnabled(boolean enabled) {
      if (this.enabled && !enabled) {
         this.resetInteraction();
      }

      this.enabled = enabled;
   }

   public void resetInteraction() {
      this.hoveredId = UiId.NONE;
      this.activeId = UiId.NONE;
      this.focusedId = UiId.NONE;
      this.pressConsumed = false;
      this.releaseConsumed = false;
   }

   public boolean enabled() {
      return this.enabled;
   }
}
