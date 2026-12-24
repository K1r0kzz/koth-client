package dev.koth.visuals.gui;

import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.annotations.Nullable;

public final class UiContext {
   public Canvas canvas;
   public float time;
   public float dt;
   public float mouseX;
   public float mouseY;
   public boolean mouseDown;
   private boolean masked;
   @Nullable
   private Object hoverTarget;
   private UiContext.CursorShape cursor = UiContext.CursorShape.ARROW;

   public void begin(Canvas canvas, float time, float dt, float mouseX, float mouseY, boolean mouseDown) {
      this.canvas = canvas;
      this.time = time;
      this.dt = dt;
      this.mouseX = mouseX;
      this.mouseY = mouseY;
      this.mouseDown = mouseDown;
      this.masked = false;
      this.hoverTarget = null;
      this.cursor = UiContext.CursorShape.ARROW;
   }

   public void mask(boolean masked) {
      this.masked = masked;
   }

   public boolean masked() {
      return this.masked;
   }

   public boolean inside(float minMouseX, float minMouseY, float width, float height) {
      return !this.masked && this.mouseX >= minMouseX && this.mouseY >= minMouseY && this.mouseX < minMouseX + width && this.mouseY < minMouseY + height;
   }

   public boolean insideCircle(float centerX, float centerY, float radius) {
      float deltaMouseX = this.mouseX - centerX;
      float deltaMouseY = this.mouseY - centerY;
      return !this.masked && deltaMouseX * deltaMouseX + deltaMouseY * deltaMouseY <= radius * radius;
   }

   public boolean hover(Object hoverTarget, float minMouseX, float minMouseY, float width, float height, UiContext.CursorShape cursor) {
      if (this.inside(minMouseX, minMouseY, width, height)) {
         this.claim(hoverTarget, cursor);
         return true;
      } else {
         return false;
      }
   }

   public void claim(Object hoverTarget, UiContext.CursorShape cursor) {
      this.hoverTarget = hoverTarget;
      this.cursor = cursor;
   }

   @Nullable
   public Object hoverTarget() {
      return this.hoverTarget;
   }

   public UiContext.CursorShape cursor() {
      return this.cursor;
   }

   public static enum CursorShape {
      ARROW,
      HAND,
      TEXT,
      MOVE;
   }
}
