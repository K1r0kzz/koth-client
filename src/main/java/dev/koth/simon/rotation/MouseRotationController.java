package dev.koth.simon.rotation;

import dev.koth.combat.Port;
import dev.koth.simon.utils.MathUtil;
import dev.koth.simon.utils.TimerUtil;
import java.util.Random;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayerEntity;

/** chat-v4 gg.simon.rotation.MouseRotationController. */
public abstract class MouseRotationController {
   private int yawJitterDirection;
   private boolean randomizeMovement;
   public float tolerance = 3.0F;
   private int jitterTicks;
   private TimerUtil jitterTimer;
   public float savedYaw;
   public float pendingPitchDelta;
   private boolean complete;
   float savedPreviousPitch;
   float savedPreviousYaw;
   public float savedPitch;
   private int yawJitter;
   public float pitchDistance;
   private int pitchJitterDirection;
   private int pitchJitter;
   private boolean retainAfterCompletion;
   public float pendingYawDelta;
   public float yawDistance;
   public float speed = 1.0F;
   private final Random random = new Random();

   public boolean isComplete() {
      return this.complete;
   }

   public float getYawDistance() {
      return this.yawDistance;
   }

   public void onPostRenderTick(ClientPlayerEntity player) {
   }

   public void onPreMouseUpdate(ClientPlayerEntity player) {
   }

   public void applyMouseDelta(float yawDelta, float pitchDelta) {
      PlayerMouseRotationApplier.applyTrackedMouseDelta(yawDelta, pitchDelta);
   }

   public void setRandomizeMovement(boolean randomizeMovement) {
      this.randomizeMovement = randomizeMovement;
   }

   public MouseRotationController setTolerance(float tolerance) {
      this.tolerance = tolerance;
      return this;
   }

   public void setRetainAfterCompletion(boolean retainAfterCompletion) {
      this.retainAfterCompletion = retainAfterCompletion;
   }

   public void capturePlayerRotation(ClientPlayerEntity player) {
      this.savedYaw = player.getYaw();
      this.savedPitch = player.getPitch();
      this.savedPreviousYaw = player.lastYaw;
      this.savedPreviousPitch = player.lastPitch;
   }

   public float getSpeed() {
      return this.speed;
   }

   public abstract boolean updateYaw();

   public float getPitchDistance() {
      return this.pitchDistance;
   }

   public boolean isMovementRandomized() {
      return this.randomizeMovement;
   }

   public float getPendingPitchDelta() {
      return this.pendingPitchDelta;
   }

   public void update(ClientPlayerEntity player, Screen screen) {
      if (player != null && screen == null) {
         boolean yawComplete = this.updateYaw();
         boolean pitchComplete = this.updatePitch();
         if (yawComplete && pitchComplete && Math.abs(this.pendingYawDelta) < 1.0F && Math.abs(this.pendingPitchDelta) < 1.0F) {
            this.complete = true;
         }
      }
   }

   public boolean waitUntilComplete(long timeoutMillis) {
      int attempts = 0;

      while (!this.isComplete()) {
         try {
            Thread.sleep(10L);
         } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return true;
         }

         if (++attempts > timeoutMillis / 10L) {
            return true;
         }
      }

      return false;
   }

   public abstract boolean updatePitch();

   public boolean shouldRetainAfterCompletion() {
      return this.retainAfterCompletion;
   }

   public MouseRotationController setSpeed(float speed) {
      this.speed = speed;
      return this;
   }

   public void setComplete(boolean complete) {
      this.complete = complete;
   }

   private void updateJitter() {
      this.jitterTicks++;
      if (this.jitterTicks >= 250 + this.random.nextInt(50)) {
         this.jitterTicks = MathUtil.randomExclusiveUpper(this.random, -100, -50);
         this.yawJitterDirection = MathUtil.randomExclusiveUpper(this.random, -1, 2);
         this.pitchJitterDirection = -MathUtil.randomExclusiveUpper(this.random, -1, 2);
      }

      int yawStep = this.yawJitterDirection;
      int pitchStep = this.pitchJitterDirection;
      if (this.random.nextInt(10) < 2) {
         yawStep = 0;
      }

      if (this.random.nextInt(10) < 2) {
         pitchStep = 0;
      }

      if (this.jitterTicks < 0) {
         yawStep = 0;
         pitchStep = 0;
      }

      if (this.random.nextInt(20) == 1) {
         this.yawJitter += yawStep;
         this.pitchJitter += pitchStep;
      }

      if (this.pendingYawDelta > 0.0F && this.yawJitter < 0 || this.pendingYawDelta < 0.0F && this.yawJitter > 0) {
         this.yawJitter = 0;
      }
   }

   public void applyPendingMovement(Screen screen) {
      if (this.randomizeMovement) {
         if (this.jitterTimer == null) {
            this.jitterTimer = new TimerUtil();
            this.jitterTimer.x(-1L);
         }

         long elapsedMillis = this.jitterTimer.getLastMS();
         this.jitterTimer.reset();

         while (elapsedMillis-- > 0L) {
            this.updateJitter();
         }

         this.pendingYawDelta = this.pendingYawDelta + this.yawJitter;
         this.pendingPitchDelta = this.pendingPitchDelta + this.pitchJitter;
      }

      int yawSteps = (int)this.pendingYawDelta;
      int pitchSteps = (int)this.pendingPitchDelta;
      float remainingYaw = this.pendingYawDelta - yawSteps;
      float remainingPitch = this.pendingPitchDelta - pitchSteps;
      boolean hasYawMovement = Math.abs(yawSteps) > 0;
      boolean hasPitchMovement = Math.abs(pitchSteps) > 0;
      if (!hasYawMovement) {
         yawSteps = 0;
      }

      if (!hasPitchMovement) {
         pitchSteps = 0;
      }

      float sensitivity = RotationManager.INSTANCE.getMouseSensitivity();
      float sensitivityBase = sensitivity * 0.6F + 0.2F;
      float mouseScale = sensitivityBase * sensitivityBase * sensitivityBase * 8.0F;
      float yawDelta = yawSteps * mouseScale;
      float pitchDelta = pitchSteps * mouseScale;
      int pitchDirection = -1;
      if (!Port.enabled("Freecam") && screen == null) {
         this.applyMouseDelta(yawDelta, pitchDelta * pitchDirection);
      }

      this.yawDistance = (float)(this.yawDistance + Math.abs(yawDelta * 0.15));
      this.pitchDistance = (float)(this.pitchDistance + Math.abs(pitchDelta * 0.15));
      this.pendingYawDelta = remainingYaw;
      this.pendingPitchDelta = remainingPitch;
      this.yawJitter = 0;
      this.pitchJitter = 0;
   }

   public float getPendingYawDelta() {
      return this.pendingYawDelta;
   }
}
