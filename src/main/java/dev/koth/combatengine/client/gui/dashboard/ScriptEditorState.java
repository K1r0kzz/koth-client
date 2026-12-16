package dev.koth.combatengine.client.gui.dashboard;

import net.minecraft.client.MinecraftClient;

public final class ScriptEditorState {
   private String text;
   private String[] lines;
   private int caret;
   private int selectionAnchor = -1;
   private int firstVisibleLine;
   private float displayedFirstLine;
   private float autoScrollRemainder;
   private float characterAdvance = 7.8F;
   private boolean saved = true;

   public ScriptEditorState(String text) {
      this.text = text;
      this.lines = text.split("\n", -1);
      this.caret = text.length();
   }

   public String text() {
      return this.text;
   }

   public String[] lines() {
      return this.lines;
   }

   public int caret() {
      return this.caret;
   }

   public int firstVisibleLine() {
      return this.firstVisibleLine;
   }

   public float displayedFirstLine() {
      return this.displayedFirstLine;
   }

   public float characterAdvance() {
      return this.characterAdvance;
   }

   public void setCharacterAdvance(float value) {
      this.characterAdvance = value;
   }

   public void setDisplayedFirstLine(float value) {
      this.displayedFirstLine = value;
   }

   public boolean isSaved() {
      return this.saved;
   }

   public int selectionAnchor() {
      return this.selectionAnchor;
   }

   public void setSelectionAnchor(int value) {
      this.selectionAnchor = value;
   }

   public void setCaret(int value) {
      this.caret = value;
   }

   public void setFirstVisibleLine(int value) {
      this.firstVisibleLine = value;
   }

   public void setSaved(boolean value) {
      this.saved = value;
   }

   public void resetAutoScroll() {
      this.autoScrollRemainder = 0.0F;
   }

   public void replaceText(String value) {
      this.text = value;
      this.rebuildLines();
   }

   public void updateMeasurements(float characterAdvance, float displayedFirstLine) {
      this.characterAdvance = characterAdvance;
      this.displayedFirstLine = displayedFirstLine;
   }

   public boolean hasSelection() {
      return this.selectionAnchor >= 0 && this.selectionAnchor != this.caret;
   }

   public int selectionStart() {
      return Math.min(this.selectionAnchor, this.caret);
   }

   public int selectionEnd() {
      return Math.max(this.selectionAnchor, this.caret);
   }

   public void clearSelection() {
      this.selectionAnchor = -1;
   }

   public void copySelection() {
      if (this.hasSelection()) {
         MinecraftClient.getInstance().keyboard.setClipboard(this.text.substring(this.selectionStart(), this.selectionEnd()));
      }
   }

   public void insert(String value) {
      int start = this.hasSelection() ? this.selectionStart() : this.caret;
      int end = this.hasSelection() ? this.selectionEnd() : this.caret;
      this.text = this.text.substring(0, start) + value + this.text.substring(end);
      this.rebuildLines();
      this.caret = start + value.length();
      this.clearSelection();
      this.saved = false;
      this.revealCaret();
   }

   public boolean deleteSelection() {
      if (!this.hasSelection()) {
         return false;
      } else {
         int start = this.selectionStart();
         int end = this.selectionEnd();
         this.text = this.text.substring(0, start) + this.text.substring(end);
         this.rebuildLines();
         this.caret = start;
         this.clearSelection();
         this.saved = false;
         this.revealCaret();
         return true;
      }
   }

   public void prepareSelection(boolean extending) {
      if (extending) {
         if (this.selectionAnchor < 0) {
            this.selectionAnchor = this.caret;
         }
      } else {
         this.clearSelection();
      }
   }

   public void moveHorizontal(int direction, boolean extending, boolean byWord) {
      if (!extending && this.hasSelection()) {
         this.caret = direction < 0 ? this.selectionStart() : this.selectionEnd();
         this.clearSelection();
         this.revealCaret();
      } else {
         this.prepareSelection(extending);
         if (direction < 0 && this.caret > 0) {
            this.caret = byWord ? this.previousWord(this.caret) : this.text.offsetByCodePoints(this.caret, -1);
         } else if (direction > 0 && this.caret < this.text.length()) {
            this.caret = byWord ? this.nextWord(this.caret) : this.text.offsetByCodePoints(this.caret, 1);
         }

         this.revealCaret();
      }
   }

   public void moveVertical(int direction) {
      int column = this.caret - this.lineStart(this.caret);
      int adjacent;
      if (direction < 0) {
         int start = this.lineStart(this.caret);
         if (start == 0) {
            return;
         }

         adjacent = start - 1;
      } else {
         int end = this.lineEnd(this.caret);
         if (end >= this.text.length()) {
            return;
         }

         adjacent = end + 1;
      }

      int start = this.lineStart(adjacent);
      this.caret = Math.min(start + column, this.lineEnd(adjacent));
      this.revealCaret();
   }

   public int previousWord(int offset) {
      int index = Math.max(0, Math.min(this.text.length(), offset));

      while (index > 0 && Character.isWhitespace(this.text.charAt(index - 1))) {
         index--;
      }

      if (index > 0 && isWordCharacter(this.text.charAt(index - 1))) {
         while (index > 0 && isWordCharacter(this.text.charAt(index - 1))) {
            index--;
         }
      } else if (index > 0) {
         index--;
      }

      return index;
   }

   public int nextWord(int offset) {
      int index = Math.max(0, Math.min(this.text.length(), offset));
      if (index < this.text.length() && isWordCharacter(this.text.charAt(index))) {
         while (index < this.text.length() && isWordCharacter(this.text.charAt(index))) {
            index++;
         }
      } else if (index < this.text.length()) {
         index++;
      }

      while (index < this.text.length() && Character.isWhitespace(this.text.charAt(index))) {
         index++;
      }

      return index;
   }

   public static boolean isWordCharacter(char value) {
      return Character.isLetterOrDigit(value) || value == '_';
   }

   public int lineStart(int offset) {
      return this.text.lastIndexOf(10, offset - 1) + 1;
   }

   public int lineEnd(int offset) {
      int newline = this.text.indexOf(10, offset);
      return newline < 0 ? this.text.length() : newline;
   }

   public int caretLine() {
      int line = 0;

      for (int index = 0; index < this.caret; index++) {
         if (this.text.charAt(index) == '\n') {
            line++;
         }
      }

      return line;
   }

   public int caretColumn() {
      return this.caret - this.lineStart(this.caret);
   }

   public String linePrefix() {
      return this.text.substring(this.lineStart(this.caret), this.caret);
   }

   public void placeCaret(float mouseX, float mouseY) {
      int line = (int)Math.floor(this.displayedFirstLine + (mouseY - 108.0F) / 23.0F);
      line = Math.max(0, Math.min(line, this.lines.length - 1));
      int column = Math.max(0, Math.min(this.lines[line].length(), Math.round((mouseX - 402.0F) / Math.max(0.01F, this.characterAdvance))));
      int start = 0;

      for (int index = 0; index < line; index++) {
         start += this.lines[index].length() + 1;
      }

      this.caret = Math.min(this.text.length(), start + column);
   }

   public void autoScroll(float mouseY, float deltaSeconds) {
      float direction;
      float distance;
      if (mouseY < 108.0F) {
         direction = -1.0F;
         distance = 108.0F - mouseY;
      } else {
         if (!(mouseY > 917.0F)) {
            this.autoScrollRemainder = 0.0F;
            return;
         }

         direction = 1.0F;
         distance = mouseY - 917.0F;
      }

      float speed = 5.0F + Math.min(22.0F, distance / 7.0F);
      this.autoScrollRemainder += direction * speed * deltaSeconds;
      int wholeLines = (int)this.autoScrollRemainder;
      if (wholeLines != 0) {
         int maximum = Math.max(0, this.lines.length - 35);
         this.firstVisibleLine = Math.max(0, Math.min(maximum, this.firstVisibleLine + wholeLines));
         this.autoScrollRemainder -= wholeLines;
      }
   }

   private void rebuildLines() {
      this.lines = this.text.split("\n", -1);
   }

   public void revealCaret() {
      int line = this.caretLine();
      if (line < this.firstVisibleLine) {
         this.firstVisibleLine = line;
      } else if (line >= this.firstVisibleLine + 35) {
         this.firstVisibleLine = line - 35 + 1;
      }
   }

   public void deleteBackward(boolean byWord) {
      if (!this.deleteSelection()) {
         if (this.caret > 0) {
            int start = byWord ? this.previousWord(this.caret) : this.text.offsetByCodePoints(this.caret, -1);
            this.text = this.text.substring(0, start) + this.text.substring(this.caret);
            this.rebuildLines();
            this.caret = start;
            this.saved = false;
            this.revealCaret();
         }
      }
   }

   public void deleteForward(boolean byWord) {
      if (!this.deleteSelection()) {
         if (this.caret < this.text.length()) {
            int end = byWord ? this.nextWord(this.caret) : this.text.offsetByCodePoints(this.caret, 1);
            this.text = this.text.substring(0, this.caret) + this.text.substring(end);
            this.rebuildLines();
            this.saved = false;
         }
      }
   }
}
