package dev.koth.combatengine.client.render;

public enum BackdropMode {
   FULL,
   HUD_GLASS;

   public int downsamplePasses(int requestedPasses) {
      int nonnegativePasses = Math.max(0, requestedPasses);
      return this == FULL ? nonnegativePasses : Math.min(2, nonnegativePasses);
   }

   public int upsamplePasses(int requestedPasses) {
      return Math.max(0, this.downsamplePasses(requestedPasses) - this.retainedMipLevel(requestedPasses));
   }

   public int retainedMipLevel(int requestedPasses) {
      return this == FULL ? 0 : Math.min(1, this.downsamplePasses(requestedPasses));
   }

   public float radiusMultiplier() {
      return this == FULL ? 1.0F : 1.5F;
   }
}
