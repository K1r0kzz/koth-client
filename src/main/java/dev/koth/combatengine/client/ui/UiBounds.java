package dev.koth.combatengine.client.ui;

public record UiBounds(float x, float y, float width, float height) {
   public float right() {
      return this.x + this.width;
   }

   public float bottom() {
      return this.y + this.height;
   }

   public float centerX() {
      return this.x + this.width * 0.5F;
   }

   public float centerY() {
      return this.y + this.height * 0.5F;
   }

   public UiBounds expand(float amount) {
      return new UiBounds(this.x - amount, this.y - amount, this.width + amount * 2.0F, this.height + amount * 2.0F);
   }
}
