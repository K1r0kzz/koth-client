package dev.koth.combatengine.client.utils.interaction;

public final class ActionReadiness {
   private static final double VERTICAL_DISPLACEMENT_THRESHOLD = 0.05;
   private ActionReadinessState state = ActionReadinessState.IDLE;

   public void beginWaiting() {
      this.state = ActionReadinessState.WAITING;
   }

   public void update(double verticalDisplacement, boolean supported) {
      if (this.state != ActionReadinessState.IDLE && this.state != ActionReadinessState.READY) {
         if (!supported && (this.state != ActionReadinessState.DESCENDING || !(verticalDisplacement > 0.05))) {
            if (verticalDisplacement < -0.05) {
               this.state = ActionReadinessState.DESCENDING;
            }
         } else {
            this.state = ActionReadinessState.READY;
         }
      }
   }

   public boolean isReady() {
      return this.state == ActionReadinessState.READY;
   }

   public void reset() {
      this.state = ActionReadinessState.IDLE;
   }
}
