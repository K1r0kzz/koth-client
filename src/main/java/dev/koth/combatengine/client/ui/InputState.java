package dev.koth.combatengine.client.ui;

import dev.koth.combatengine.client.keyboard.InputKey;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class InputState {
   public static final int INPUT_COUNT = InputKey.MOUSE_8.code() + 1;
   private final boolean[] down = new boolean[INPUT_COUNT];
   private final boolean[] pressed = new boolean[INPUT_COUNT];
   private final boolean[] released = new boolean[INPUT_COUNT];
   private final List<KeyStroke> keyEvents = new ArrayList<>();
   private final List<Integer> characters = new ArrayList<>();
   private float mouseX = -Float.MAX_VALUE;
   private float mouseY = -Float.MAX_VALUE;
   private double horizontalScroll;
   private double verticalScroll;

   public void setPointer(float x, float y) {
      this.mouseX = x;
      this.mouseY = y;
   }

   public void setDown(int inputCode, boolean isDown) {
      if (inputCode >= 0 && inputCode < INPUT_COUNT) {
         if (isDown && !this.down[inputCode]) {
            this.pressed[inputCode] = true;
         }

         if (!isDown && this.down[inputCode]) {
            this.released[inputCode] = true;
         }

         this.down[inputCode] = isDown;
      }
   }

   public void addScroll(double horizontalAmount, double verticalAmount) {
      this.horizontalScroll += horizontalAmount;
      this.verticalScroll += verticalAmount;
   }

   public void addKeyEvent(int keyCode, int scanCode, int modifiers) {
      this.keyEvents.add(new KeyStroke(keyCode, scanCode, modifiers));
   }

   public void addCharacter(int character) {
      this.characters.add(character);
   }

   public float mouseX() {
      return this.mouseX;
   }

   public float mouseY() {
      return this.mouseY;
   }

   public boolean isDown(int inputCode) {
      return validInputCode(inputCode) && this.down[inputCode];
   }

   public boolean wasPressed(int inputCode) {
      return validInputCode(inputCode) && this.pressed[inputCode];
   }

   public boolean wasReleased(int inputCode) {
      return validInputCode(inputCode) && this.released[inputCode];
   }

   public double horizontalScroll() {
      return this.horizontalScroll;
   }

   public double verticalScroll() {
      return this.verticalScroll;
   }

   public List<KeyStroke> keyEvents() {
      return Collections.unmodifiableList(this.keyEvents);
   }

   public List<Integer> characters() {
      return Collections.unmodifiableList(this.characters);
   }

   public void endFrame() {
      Arrays.fill(this.pressed, false);
      Arrays.fill(this.released, false);
      this.horizontalScroll = 0.0;
      this.verticalScroll = 0.0;
      this.keyEvents.clear();
      this.characters.clear();
   }

   private static boolean validInputCode(int inputCode) {
      return inputCode >= 0 && inputCode < INPUT_COUNT;
   }
}
