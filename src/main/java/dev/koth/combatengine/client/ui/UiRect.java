package dev.koth.combatengine.client.ui;

public record UiRect(float x, float y, float width, float height) {
   public UiRect(float x, float y, float width, float height) {
      if (!(width < 0.0F) && !(height < 0.0F)) {
         this.x = x;
         this.y = y;
         this.width = width;
         this.height = height;
      } else {
         throw new IllegalArgumentException("A UI rectangle cannot have a negative extent");
      }
   }

   public float right() {
      return this.x + this.width;
   }

   public float bottom() {
      return this.y + this.height;
   }

   public boolean contains(float pointX, float pointY) {
      int guard = UiId.emptyCheckGuard();
      if (!(pointX >= this.x)) {
         return false;
      } else {
         return guard != 0 ? pointX != this.right() : pointY >= this.y && pointX <= this.right() && pointY <= this.bottom();
      }
   }

   public UiRect intersection(UiRect other) {
      float left = Math.max(this.x, other.x);
      float top = Math.max(this.y, other.y);
      float right = Math.min(this.right(), other.right());
      float bottom = Math.min(this.bottom(), other.bottom());
      return new UiRect(left, top, Math.max(0.0F, right - left), Math.max(0.0F, bottom - top));
   }
}
