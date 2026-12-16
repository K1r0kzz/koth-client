package dev.koth.combatengine.client.gui.dashboard;

public record DashboardTransform(
   float viewportLeft,
   float viewportTop,
   float viewportScale,
   float zoom,
   float animationScale,
   float pivotX,
   float pivotY,
   float localOffsetX,
   float localOffsetY,
   float verticalOffset
) {
   public float renderX(float logicalX) {
      float center = this.viewportLeft + 1920.0F * this.viewportScale * 0.5F;
      float animated = this.pivotX + (logicalX - this.pivotX) * this.animationScale;
      return center + (animated - 960.0F + this.localOffsetX) * this.viewportScale * this.zoom;
   }

   public float renderY(float logicalY) {
      float center = this.viewportTop + 1080.0F * this.viewportScale * 0.5F;
      float animated = this.pivotY + (logicalY - this.pivotY) * this.animationScale + this.localOffsetY;
      return center + (animated - 540.0F) * this.viewportScale * this.zoom + this.verticalOffset * this.viewportScale;
   }

   public float renderSize(float logicalSize) {
      return logicalSize * this.viewportScale * this.zoom * this.animationScale;
   }
}
