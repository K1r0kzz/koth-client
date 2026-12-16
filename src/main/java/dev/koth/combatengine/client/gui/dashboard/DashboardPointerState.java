package dev.koth.combatengine.client.gui.dashboard;

import dev.koth.combatengine.client.ui.InputState;
import dev.koth.combatengine.client.ui.LayoutMetrics;

public final class DashboardPointerState {
   private final InputState input;
   private final DashboardPointerState.CaptureState capture;
   private LayoutMetrics canvas;
   private DashboardTransform transform;
   private float mouseX = -1.0F;
   private float mouseY = -1.0F;

   public DashboardPointerState(InputState input, LayoutMetrics canvas, DashboardTransform transform, DashboardPointerState.CaptureState capture) {
      this.input = input;
      this.capture = capture;
      this.canvas = canvas;
      this.transform = transform;
   }

   public void updateCanvas(LayoutMetrics canvas, DashboardTransform transform) {
      this.canvas = canvas;
      this.transform = transform;
   }

   public void move(double x, double y) {
      this.mouseX = this.inputX((float)x);
      this.mouseY = this.inputY((float)y);
      float screenY = this.canvas.toScreenY(this.mouseY);
      float screenX = this.canvas.toScreenX(this.mouseX);
      this.input.setPointer(screenX, screenY);
   }

   public boolean press(double x, double y, int button) {
      this.move(x, y);
      this.input.setDown(button, true);
      return this.capture.overlayCapturesInput() || this.capture.modalOpen() || this.canvas.contains(this.mouseX, this.mouseY);
   }

   public boolean release(double x, double y, int button) {
      this.move(x, y);
      this.input.setDown(button, false);
      return this.capture.overlayCapturesInput() || this.capture.modalOpen() || this.canvas.contains(this.mouseX, this.mouseY);
   }

   public boolean drag(double x, double y, int button) {
      this.move(x, y);
      return this.input.isDown(button);
   }

   public boolean scroll(double x, double y, double amount) {
      this.move(x, y);
      this.input.addScroll(0.0, amount);
      return this.capture.overlayCapturesInput() || this.capture.modalOpen() || this.canvas.contains(this.mouseX, this.mouseY);
   }

   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      this.input.addKeyEvent(keyCode, scanCode, modifiers);
      return true;
   }

   public boolean characterTyped(int character) {
      this.input.addCharacter(character);
      return true;
   }

   public float mouseX() {
      return this.mouseX;
   }

   public float mouseY() {
      return this.mouseY;
   }

   private float inputX(float x) {
      float center = this.transform.viewportLeft() + 1920.0F * this.transform.viewportScale() * 0.5F;
      return 960.0F + (x - center) / Math.max(this.transform.viewportScale() * this.transform.zoom(), 1.0E-4F);
   }

   private float inputY(float y) {
      float center = this.transform.viewportTop()
         + 1080.0F * this.transform.viewportScale() * 0.5F
         + this.transform.verticalOffset() * this.transform.viewportScale();
      return 540.0F + (y - center) / Math.max(this.transform.viewportScale() * this.transform.zoom(), 1.0E-4F);
   }

   public interface CaptureState {
      boolean overlayCapturesInput();

      boolean modalOpen();
   }
}
