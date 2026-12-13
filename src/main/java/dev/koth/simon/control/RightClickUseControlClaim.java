package dev.koth.simon.control;

/** chat-v4 gg.simon.module.control.RightClickUseControlClaim: blockUse() marks the right click as taken. */
public class RightClickUseControlClaim extends ModuleControlClaim {
   public void blockUse() {
      this.setClaimed(true);
   }
}
