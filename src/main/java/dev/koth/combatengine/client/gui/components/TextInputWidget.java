package dev.koth.combatengine.client.gui.components;

public final class TextInputWidget {
   public final String placeholder;
   private String text;
   private int cursorPos;
   private boolean focused;

   public TextInputWidget(String placeholder) {
      this.placeholder = placeholder;
      this.text = "";
   }

   public String getText() {
      return this.text;
   }

   public void setText(String text) {
      this.text = text == null ? "" : text;
      this.cursorPos = this.text.length();
   }

   public void appendChar(char c) {
      this.text = this.text.substring(0, this.cursorPos) + c + this.text.substring(this.cursorPos);
      this.cursorPos++;
   }

   public void backspace() {
      if (this.cursorPos > 0) {
         this.text = this.text.substring(0, this.cursorPos - 1) + this.text.substring(this.cursorPos);
         this.cursorPos--;
      }
   }

   public int getCursorPos() {
      return this.cursorPos;
   }

   public boolean isFocused() {
      return this.focused;
   }

   public void setFocused(boolean focused) {
      this.focused = focused;
   }
}
