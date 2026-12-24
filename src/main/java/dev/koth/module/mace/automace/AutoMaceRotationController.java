package dev.koth.module.mace.automace;

import dev.koth.simon.rotation.AdaptiveRotationController;
import dev.koth.simon.rotation.MouseRotationController;
import dev.koth.simon.rotation.PlayerMouseRotationApplier;
import dev.koth.simon.rotation.RotationManager;
import dev.koth.simon.utils.MathUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** chat-v4 gg.simon.module.combat.automace.AutoMaceRotationController. */
public class AutoMaceRotationController extends AdaptiveRotationController {
   private static final float MAX_ANGLE_PER_TICK = 12.0F;
   private static final float ROTATION_UPDATES_PER_TICK = 1.875F;
   /** Shortest time in ticks for a turn at "Speed" 10, and how much each step below adds. With more time left it uses all of it. */
   private static final float SHORTEST_TURN = 2.2F;
   private static final float SHORTEST_TURN_PER_STEP = 0.38F;
   /** Share of the shortest time left while a stun slam has to stay on the target. */
   private static final float SLAM_SHARE = 0.7F;
   /** The way back to the camera has no hurry. */
   private static final float RETURN_SHARE = 1.6F;
   /** Fastest turn in degrees per tick at "Speed" 10, and how much each step below takes off. Nothing turns faster. */
   private static final float TOP_TURN = 26.0F;
   private static final float TOP_TURN_PER_STEP = 1.6F;
   /** Degrees per tick the turn may gain and lose in one tick. It brakes harder than it speeds up: a late stop misses the target. */
   private static final float PICK_UP = 22.0F;
   private static final float BRAKING = 39.0F;
   private static final float PICK_UP_PER_STEP = 1.4F;
   private static final float BRAKING_PER_STEP = 2.1F;
   /**
    * Looking steeply down, a turn sideways moves the crosshair only a little: the same speed on the screen is more degrees
    * of yaw. At most this many times the usual limits.
    */
   private static final double STEEP_SHARE = 2.0;
   /** The turn is planned to be over this many ticks before the hit: a pass at the edge of the reach lasts a single tick. */
   private static final float EARLY = 1.5F;
   /** With the target in reach, the time for the last correction: at least this many ticks. */
   private static final float LAST_TURN = 1.0F;
   /** Peak speed of a minimum-jerk turn over its average. */
   private static final float PEAK_SHARE = 1.875F;
   /**
    * How early the turn starts: these ticks plus LEAD_PER_ROOT times the square root of the angle. A hand takes longer for a
    * wider turn, but not in proportion; a second of creeping towards the target looked odd. Each step of "Speed" below 10 adds a share.
    */
   private static final float LEAD_BASE = 2.0F;
   private static final float LEAD_PER_ROOT = 1.2F;
   private static final float LEAD_PER_STEP = 0.04F;
   /** This close (degrees) the crosshair is on the hitbox. */
   private static final float ON_TARGET = 4.0F;
   /** The fall prediction looks this many ticks ahead, so a slow turn cannot start earlier. */
   private static final int MAX_LEAD_TICKS = 20;
   private static final double MIN_HORIZONTAL_DISTANCE = 0.35;
   private static final double HITBOX_INSET = 0.15;
   /** Kept free of the reach, so a rounding error does not turn a hit into a miss. */
   private static final double REACH_MARGIN = 0.04;
   /** Yaws tried between the smallest turn and the nearest point of the hitbox. */
   private static final int TURN_STEPS = 6;
   private LivingEntity target;
   private boolean predictionValid;
   private int impactTick;
   private double sourceX;
   private double sourceY;
   private double sourceZ;
   private double aimX;
   private double aimY;
   private double aimZ;
   /** Where the hitbox of the target will be at the predicted hit. */
   private Box impactBox;
   private boolean directlyReachable;
   private boolean committedToAim;
   private boolean retainVisibleRotation = true;
   private float currentSpeed = 1.0F;
   private double reach = 3.0;
   /** The speed is planned once per tick; see planSpeed. */
   private boolean replanSpeed = true;
   private int speedAge = -1;
   private int turnSpeed = 10;
   private float shortestTurn = SHORTEST_TURN;
   private float topTurn = TOP_TURN;
   private float pickUp = PICK_UP;
   private float braking = BRAKING;
   /** Ticks until the predicted hit, counted down between predictions. */
   private float ticksLeft;
   private boolean slamming;
   private final SmoothTurn turn = new SmoothTurn();
   /** Where this tick's turn started, so a new plan in the same tick stays under the fastest turn per tick. */
   private float tickStartYaw;
   private float tickStartPitch;
   /** The point of the hitbox the silent aim goes for, chosen once per tick. */
   private Vec3d aimPoint;
   private LivingEntity aimPointTarget;
   private int aimPointAge = -1;
   private LivingEntity freeTarget;
   private int freeAge = -1;
   private boolean aimIsFree;

   private static ClientPlayerEntity player() {
      return MinecraftClient.getInstance().player;
   }

   public AutoMaceRotationController(boolean silent) {
      this.setSilent(silent);
      this.setClampStepToRemaining(true);
      this.setTolerance(0.0F);
      this.setRetainAfterCompletion(true);
   }

   public void setTargetEntity(LivingEntity target) {
      this.target = target;
   }

   public LivingEntity getTargetEntity() {
      return this.target;
   }

   public void setReach(double reach) {
      this.reach = reach;
   }

   /** "Speed" 1 to 10: every turn speeds up and slows down softly; lower ones turn slower and therefore start earlier. */
   public void setTurnSpeed(int speed) {
      this.turnSpeed = speed;
      int steps = stepsBelowTop(speed);
      this.shortestTurn = SHORTEST_TURN + SHORTEST_TURN_PER_STEP * steps;
      this.topTurn = TOP_TURN - TOP_TURN_PER_STEP * steps;
      this.pickUp = PICK_UP - PICK_UP_PER_STEP * steps;
      this.braking = BRAKING - BRAKING_PER_STEP * steps;
   }

   /** Between the axe and the mace hit of a stun slam the aim follows the target more closely. */
   public void setSlamming(boolean slamming) {
      this.slamming = slamming;
   }

   private static int stepsBelowTop(int speed) {
      return 10 - Math.max(1, Math.min(10, speed));
   }

   /** Ticks before the hit a turn of this many degrees has to start at this "Speed". */
   public static int leadTicks(float angle, int speed) {
      int steps = stepsBelowTop(speed);
      if (angle <= ON_TARGET) {
         return 2;
      }

      double shortest = SHORTEST_TURN + SHORTEST_TURN_PER_STEP * steps;
      double easy = (LEAD_BASE + LEAD_PER_ROOT * Math.sqrt(angle)) * (1.0 + LEAD_PER_STEP * steps);
      return Math.min(MAX_LEAD_TICKS, Math.max((int)Math.ceil(shortest) + 2, (int)Math.ceil(easy)));
   }

   public void setPrediction(
      boolean predictionValid, int impactTick, double sourceX, double sourceY, double sourceZ, double aimX, double aimY, double aimZ, boolean directlyReachable
   ) {
      this.predictionValid = predictionValid;
      this.impactTick = impactTick;
      this.ticksLeft = impactTick - EARLY;
      this.sourceX = sourceX;
      this.sourceY = sourceY;
      this.sourceZ = sourceZ;
      this.aimX = aimX;
      this.aimY = aimY;
      this.aimZ = aimZ;
      this.directlyReachable = directlyReachable;
      this.replanSpeed = true;
   }

   public void setImpactBox(Box impactBox) {
      this.impactBox = impactBox;
   }

   public boolean isDirectlyReachable() {
      return this.directlyReachable;
   }

   public boolean isCommittedToAim() {
      return this.committedToAim;
   }

   public void clearTarget() {
      this.predictionValid = false;
      this.directlyReachable = false;
      this.committedToAim = false;
      this.target = null;
   }

   /** A new target while the aim is still on its way back: the turn goes on at the speed it has. */
   public void continueFrom(MouseRotationController source) {
      if (source instanceof AutoMaceRotationController previous) {
         this.turn.continueFrom(previous.turn);
      }
   }

   @Override
   public void update(ClientPlayerEntity player, Screen screen) {
      if (player != null) {
         if (!this.isSilent() && !this.retainVisibleRotation) {
            this.setComplete(true);
         } else {
            this.refreshTargetRotation();
            this.setComplete(this.turnSoftly(player));
         }
      }
   }

   @Override
   public void refreshTargetRotation() {
      if (this.isRelativeMode()) {
         this.currentSpeed = this.isSilent() ? 10.0F : 7.0F; // back to the camera: about 19 (13) degrees per tick
         this.setSpeed(this.currentSpeed);
         super.refreshTargetRotation();
      } else {
         ClientPlayerEntity player = player();
         if (player != null && this.target != null) {
            if (this.directlyReachable || this.committedToAim && this.predictionValid && this.inReachNow(player)) {
               this.committedToAim = true;
               float[] angles = this.currentTargetAngles(player);
               this.planSpeed(player, this.angleTo(angles), 1);
               this.setTargetRotation(angles[0], angles[1]);
            } else if (!this.predictionValid) {
               this.committedToAim = false;
               this.freezeRotation();
            } else {
               float[] predictedAngles = this.impactBox == null
                  ? this.calculateAngles(this.sourceX, this.sourceY, this.sourceZ, this.aimX, this.aimY, this.aimZ)
                  : this.smallestTurn(new Vec3d(this.sourceX, this.sourceY, this.sourceZ), this.impactBox);
               float yawError = Math.abs(MathUtil.wrapAngleTo180(predictedAngles[0] - this.getCurrentYaw()));
               float pitchError = Math.abs(MathUtil.wrapAngleTo180(predictedAngles[1] - this.getCurrentPitch()));
               float maxError = Math.max(yawError, pitchError);
               int requiredTicks = this.requiredTicks(maxError);
               if (!this.committedToAim && this.impactTick > requiredTicks) {
                  this.committedToAim = false;
                  this.freezeRotation();
               } else {
                  this.committedToAim = true;
                  // Silent: on target two ticks before the impact instead of one.
                  this.planSpeed(player, maxError, this.impactTick - (this.isSilent() ? 2 : 1));
                  this.setTargetRotation(predictedAngles[0], predictedAngles[1]);
               }
            }
         }
      }
   }

   /**
    * One update of the turn, see {@link SmoothTurn}: spread over the time left until the hit, or as short as "Speed" allows
    * once the target is in reach.
    * Returns true once it is there.
    */
   private boolean turnSoftly(ClientPlayerEntity player) {
      boolean back = this.isRelativeMode();
      boolean waiting = !back && !this.committedToAim;
      boolean reachable = !back && !waiting && (this.directlyReachable || this.target != null && this.inReachNow(player));
      float time = 1.0F / Math.max(1.0F, Math.round(50.0F * RotationManager.INSTANCE.getSensitivityTimeScale()));
      this.ticksLeft -= time;
      float ticks = back ? this.shortestTurn * RETURN_SHARE : this.slamming ? this.shortestTurn * SLAM_SHARE : this.shortestTurn;
      if (!back && !waiting && !reachable) {
         ticks = Math.max(ticks, this.ticksLeft);
      }

      float yawError = waiting ? 0.0F : MathUtil.wrapAngleTo180(this.targetYaw - this.getCurrentYaw());
      float pitchError = waiting ? 0.0F : this.targetPitch - this.getCurrentPitch();
      double steep = Math.min(STEEP_SHARE, 1.0 / Math.max(0.2, Math.cos(Math.toRadians(this.getCurrentPitch()))));
      if (reachable) {
         // Every tick in reach counts, and a small correction needs no time for a wide turn: only what its angle takes.
         float angle = Math.max(Math.abs(yawError) / (float)steep, Math.abs(pitchError));
         ticks = Math.min(ticks, Math.max(LAST_TURN, PEAK_SHARE * angle / this.topTurn));
      }

      this.turn.updateEachAxis(yawError, pitchError, ticks, this.topTurn, this.pickUp, this.braking, time, steep);
      float degreesPerCount = this.getMouseScale() * 0.15F;
      this.pendingYawDelta += (float)this.turn.yawSpeed() * time / degreesPerCount;
      this.pendingPitchDelta += (float)this.turn.pitchSpeed() * time / degreesPerCount;
      return Math.abs(yawError) < 0.4F && Math.abs(pitchError) < 0.4F
         && Math.abs(this.turn.yawSpeed()) < 0.5 && Math.abs(this.turn.pitchSpeed()) < 0.5;
   }

   @Override
   public void applyMouseDelta(float yawDelta, float pitchDelta) {
      if (this.isSilent()) {
         super.applyMouseDelta(yawDelta, pitchDelta);
      } else {
         PlayerMouseRotationApplier.applyTrackedMouseDelta(yawDelta, pitchDelta);
      }
   }

   @Override
   public float getCurrentYaw() {
      return !this.isSilent() && !this.isRelativeMode() ? player().getYaw() : super.getCurrentYaw();
   }

   @Override
   public float getCurrentPitch() {
      return !this.isSilent() && !this.isRelativeMode() ? player().getPitch() : super.getCurrentPitch();
   }

   @Override
   public float getRenderedYaw() {
      return !this.isSilent() && !this.isRelativeMode() ? player().getYaw() : super.getRenderedYaw();
   }

   @Override
   public float getRenderedPitch() {
      return !this.isSilent() && !this.isRelativeMode() ? player().getPitch() : super.getRenderedPitch();
   }

   @Override
   public float getSpeed() {
      return this.currentSpeed;
   }

   @Override
   public boolean shouldRetainAfterCompletion() {
      return this.isSilent() ? super.shouldRetainAfterCompletion() : this.retainVisibleRotation;
   }

   @Override
   public void setRetainAfterCompletion(boolean retainAfterCompletion) {
      super.setRetainAfterCompletion(retainAfterCompletion);
      this.retainVisibleRotation = retainAfterCompletion;
   }

   private void freezeRotation() {
      this.currentSpeed = 1.0F;
      this.setSpeed(this.currentSpeed);
      this.setTargetRotation(this.getCurrentYaw(), this.getCurrentPitch());
   }

   /** After this tick's movement the target may already be in reach, before Auto Mace looks again at the next tick. */
   private boolean inReachNow(ClientPlayerEntity player) {
      return this.target.getBoundingBox().squaredMagnitude(eyes(player)) <= this.reach * this.reach;
   }

   private static Vec3d eyes(ClientPlayerEntity player) {
      return new Vec3d(player.getX(), player.getY() + player.getStandingEyeHeight(), player.getZ());
   }

   /**
    * Silent: the nearest point of the hitbox, a bit inside it. That is the shortest turn, and the crosshair trace reaches
    * the target as soon as it is in range. Visible: the upper chest, as before.
    */
   private float[] currentTargetAngles(ClientPlayerEntity player) {
      Box bounds = this.target.getBoundingBox();
      Vec3d eyes = eyes(player);
      float[] turn = this.smallestTurn(eyes, bounds);
      if (this.freePoint(player, eyes, onBox(eyes, turn, bounds))) {
         return turn;
      }

      if (this.aimPoint == null || this.aimPointTarget != this.target || this.aimPointAge != player.age) {
         this.aimPoint = this.visiblePoint(player, eyes, bounds);
         this.aimPointTarget = this.target;
         this.aimPointAge = player.age;
      }

      return this.anglesTo(eyes, this.aimPoint);
   }

   /**
    * The part of the hitbox nearest to where the soft aim looks already, so it rests on the target while you fall past it
    * instead of chasing the point nearest to your eyes. Out of reach there: moved towards that nearest point.
    */
   private Vec3d closestToAim(Vec3d eyes, Box bounds) {
      Vec3d look = Vec3d.fromPolar(this.getCurrentPitch(), this.getCurrentYaw());
      Vec3d ahead = eyes.add(look.multiply(eyes.distanceTo(bounds.getCenter())));
      Vec3d aimed = nearestPoint(ahead, bounds);
      Vec3d nearest = nearestPoint(eyes, bounds);
      double limit = this.reach - 0.1;
      for (int step = 0; step < 4; step++) {
         Vec3d point = aimed.lerp(nearest, step * 0.25);
         if (eyes.squaredDistanceTo(point) <= limit * limit) {
            return point;
         }
      }

      return nearest;
   }

   /**
    * The rotation closest to the current one whose crosshair hits the box within reach. Right above a target that is only
    * a look down, whatever the yaw: aiming at one fixed point there meant a turn of up to 180 degrees, and the fall was
    * over before it was done. High falls reach the target for a single tick, and then only the part of it nearest to you.
    */
   private float[] smallestTurn(Vec3d eyes, Box bounds) {
      float yaw = this.getCurrentYaw();
      float pitch = this.getCurrentPitch();
      double limit = this.reach - REACH_MARGIN;
      Vec3d nearest = nearestPoint(eyes, bounds);
      if (eyes.squaredDistanceTo(nearest) > limit * limit) {
         return this.anglesTo(eyes, nearest);
      }

      double insetX = Math.min(HITBOX_INSET, (bounds.maxX - bounds.minX) * 0.5);
      double insetZ = Math.min(HITBOX_INSET, (bounds.maxZ - bounds.minZ) * 0.5);
      double insetY = Math.min(HITBOX_INSET, (bounds.maxY - bounds.minY) * 0.5);
      double minX = bounds.minX + insetX - eyes.x, maxX = bounds.maxX - insetX - eyes.x;
      double minZ = bounds.minZ + insetZ - eyes.z, maxZ = bounds.maxZ - insetZ - eyes.z;
      double minY = bounds.minY + insetY - eyes.y, maxY = bounds.maxY - insetY - eyes.y;
      boolean above = minX <= 0.0 && maxX >= 0.0 && minZ <= 0.0 && maxZ >= 0.0;
      float first = yaw;
      if (!above) {
         // The yaws that cross the box, measured from its middle: the nearest of them is the smallest turn.
         double middle = yawTo((minX + maxX) * 0.5, (minZ + maxZ) * 0.5);
         double low = 0.0, high = 0.0;
         for (int corner = 0; corner < 4; corner++) {
            double side = MathHelper.wrapDegrees(yawTo((corner & 1) == 0 ? minX : maxX, (corner & 2) == 0 ? minZ : maxZ) - middle);
            low = Math.min(low, side);
            high = Math.max(high, side);
         }

         double side = MathHelper.wrapDegrees(yaw - middle);
         first = yaw + (float)(Math.max(low, Math.min(high, side)) - side);
      }

      double nearX = nearest.x - eyes.x, nearZ = nearest.z - eyes.z;
      float toNearest = nearX * nearX + nearZ * nearZ < 1.0E-4 ? 0.0F : MathHelper.wrapDegrees((float)yawTo(nearX, nearZ) - first);
      float[] best = null;
      double bestTurn = Double.MAX_VALUE;
      for (int step = 0; step <= TURN_STEPS; step++) {
         float tried = first + toNearest * step / TURN_STEPS;
         double dirX = -Math.sin(Math.toRadians(tried)), dirZ = Math.cos(Math.toRadians(tried));
         // How far along this yaw the box begins and ends.
         double from = 0.0, to = limit;
         if (Math.abs(dirX) > 1.0E-6) {
            from = Math.max(from, Math.min(minX / dirX, maxX / dirX));
            to = Math.min(to, Math.max(minX / dirX, maxX / dirX));
         } else if (minX > 0.0 || maxX < 0.0) {
            continue;
         }

         if (Math.abs(dirZ) > 1.0E-6) {
            from = Math.max(from, Math.min(minZ / dirZ, maxZ / dirZ));
            to = Math.min(to, Math.max(minZ / dirZ, maxZ / dirZ));
         } else if (minZ > 0.0 || maxZ < 0.0) {
            continue;
         }

         if (from > to + 1.0E-4) {
            continue;
         }

         // The pitches that hit it there without leaving the reach.
         double lowest = Double.MAX_VALUE, highest = -Double.MAX_VALUE;
         for (int part = 0; part <= 4; part++) {
            double ahead = from + (to - from) * part * 0.25;
            double tall = Math.sqrt(Math.max(0.0, limit * limit - ahead * ahead));
            double bottom = Math.max(minY, -tall), top = Math.min(maxY, tall);
            if (bottom <= top) {
               lowest = Math.min(lowest, -Math.toDegrees(Math.atan2(top, ahead)));
               highest = Math.max(highest, -Math.toDegrees(Math.atan2(bottom, ahead)));
            }
         }

         if (lowest > highest) {
            continue;
         }

         float wanted = (float)Math.max(lowest, Math.min(highest, pitch));
         double turn = Math.max(Math.abs(tried - yaw), Math.abs(wanted - pitch));
         if (turn < bestTurn - 0.01) {
            bestTurn = turn;
            best = new float[]{tried, wanted};
         }
      }

      return best == null ? this.anglesTo(eyes, nearest) : best;
   }

   private static double yawTo(double x, double z) {
      return Math.toDegrees(Math.atan2(z, x)) - 90.0;
   }

   /** The point of the box this rotation looks at (its nearest point when it misses). */
   private static Vec3d onBox(Vec3d eyes, float[] angles, Box bounds) {
      return bounds.contains(eyes) ? eyes
         : bounds.raycast(eyes, eyes.add(Vec3d.fromPolar(angles[1], angles[0]).multiply(8.0))).orElseGet(() -> nearestPoint(eyes, bounds));
   }

   private static Vec3d nearestPoint(Vec3d from, Box bounds) {
      return new Vec3d(nearest(from.x, bounds.minX, bounds.maxX), nearest(from.y, bounds.minY, bounds.maxY),
         nearest(from.z, bounds.minZ, bounds.maxZ));
   }

   /** free(), looked up once per tick: the turn is updated about 50 times a tick. */
   private boolean freePoint(ClientPlayerEntity player, Vec3d eyes, Vec3d point) {
      if (this.freeAge != player.age || this.freeTarget != this.target) {
         this.freeAge = player.age;
         this.freeTarget = this.target;
         this.aimIsFree = free(player, eyes, point);
      }

      return this.aimIsFree;
   }

   private float[] anglesTo(Vec3d eyes, Vec3d point) {
      double deltaX = point.x - eyes.x;
      double deltaY = point.y - eyes.y;
      double deltaZ = point.z - eyes.z;
      double horizontal = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      if (horizontal < 0.1) {
         // Right above (or below) the target: straight down hits it whatever the yaw, so the yaw does not spin.
         return new float[]{this.getCurrentYaw(), deltaY == 0.0 ? this.getCurrentPitch() : deltaY < 0.0 ? 90.0F : -90.0F};
      }

      return new float[]{(float)(Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0),
         MathUtil.clamp((float)(-Math.toDegrees(Math.atan2(deltaY, horizontal))), -90.0F, 90.0F)};
   }

   /**
    * The nearest point of the hitbox, unless a block is in the way: then the nearest other point in reach that is free
    * (a target half behind an edge or a wall). Nothing free: the nearest point, as before.
    */
   private Vec3d visiblePoint(ClientPlayerEntity player, Vec3d eyes, Box bounds) {
      Vec3d nearest = new Vec3d(nearest(eyes.x, bounds.minX, bounds.maxX), nearest(eyes.y, bounds.minY, bounds.maxY),
         nearest(eyes.z, bounds.minZ, bounds.maxZ));
      if (free(player, eyes, nearest)) {
         return nearest;
      }

      Vec3d best = nearest;
      double bestDistance = Math.min(this.reach, 3.0) * Math.min(this.reach, 3.0);
      for (double height : new double[]{0.95, 0.7, 0.4, 0.1}) {
         for (int side = 0; side < 5; side++) {
            double x = side == 1 ? bounds.minX + 0.05 : side == 2 ? bounds.maxX - 0.05 : (bounds.minX + bounds.maxX) * 0.5;
            double z = side == 3 ? bounds.minZ + 0.05 : side == 4 ? bounds.maxZ - 0.05 : (bounds.minZ + bounds.maxZ) * 0.5;
            Vec3d point = new Vec3d(x, bounds.minY + (bounds.maxY - bounds.minY) * height, z);
            double distance = eyes.squaredDistanceTo(point);
            if (distance < bestDistance && free(player, eyes, point)) {
               best = point;
               bestDistance = distance;
            }
         }
      }

      return best;
   }

   /** No block outline between the two points: the same test the crosshair makes. */
   private static boolean free(ClientPlayerEntity player, Vec3d from, Vec3d to) {
      return player.getEntityWorld().raycast(new RaycastContext(from, to, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, player))
         .getType() == HitResult.Type.MISS;
   }

   private static double nearest(double value, double min, double max) {
      double inset = Math.min(HITBOX_INSET, (max - min) * 0.5);
      return Math.max(min + inset, Math.min(max - inset, value));
   }

   private float angleTo(float[] angles) {
      float yawError = Math.abs(MathUtil.wrapAngleTo180(angles[0] - this.getCurrentYaw()));
      float pitchError = Math.abs(MathUtil.wrapAngleTo180(angles[1] - this.getCurrentPitch()));
      return Math.max(yawError, pitchError);
   }

   /**
    * Turns {@code angle} in {@code ticks}. update() runs about 50 times a tick; planning from the angle that is left each
    * time slows the turn down as it goes and covers only 64% of it, so the silent aim plans once per tick and keeps that
    * speed. The visible aim keeps the soft finish. The plan right before a hit (a new prediction at the tick's start) only
    * has the rest of the tick's updates left, a third of them at 60 fps: planned over a whole tick it stopped short and
    * the crosshair missed the target.
    */
   private void planSpeed(ClientPlayerEntity player, float angle, int ticks) {
      if (!this.isSilent()) {
         this.currentSpeed = this.speedForAngle(angle, ticks);
      } else if (this.replanSpeed || this.speedAge != player.age) {
         if (this.speedAge != player.age) {
            this.tickStartYaw = this.getCurrentYaw();
            this.tickStartPitch = this.getCurrentPitch();
         }

         this.replanSpeed = false;
         this.speedAge = player.age;
         float left = (float)RotationManager.INSTANCE.tickFractionLeft();
         float turned = Math.max(Math.abs(MathUtil.wrapAngleTo180(this.getCurrentYaw() - this.tickStartYaw)),
            Math.abs(this.getCurrentPitch() - this.tickStartPitch));
         float allowed = Math.max(0.0F, this.maximumSpeed() * ROTATION_UPDATES_PER_TICK - turned);
         float wanted = angle * 1.1F / (Math.max(ticks, 1) - 1 + left) * left; // this tick's share of the turn
         this.currentSpeed = Math.max(1.0F, Math.min(allowed, wanted) / (ROTATION_UPDATES_PER_TICK * left));
      }

      this.setSpeed(this.currentSpeed);
   }

   private float speedForAngle(float angle, int ticks) {
      float speed = angle / Math.max(1.875F * Math.max(ticks, 1), 0.01F);
      return Math.max(1.0F, Math.min(this.maximumSpeed(), speed));
   }

   private float maximumSpeed() {
      ClientPlayerEntity player = player();
      return player == null ? 75.0F : 75.0F + (int)(player.getY() * 100.0) % 5;
   }

   private int requiredTicks(float angle) {
      int ticks = (int)Math.ceil(angle / 12.0F) + 1;
      int planned = Math.max(2, Math.min(4, ticks));
      return Math.max(planned, leadTicks(angle, this.turnSpeed));
   }

   private float[] calculateAngles(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
      double deltaX = toX - fromX;
      double deltaY = toY - fromY;
      double deltaZ = toZ - fromZ;
      double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float yaw = horizontalDistance < 0.35 ? this.getCurrentYaw() : (float)(Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0);
      float pitch = (float)(-Math.toDegrees(Math.atan2(deltaY, Math.max(horizontalDistance, 1.0E-4))));
      return new float[]{yaw, MathUtil.clamp(pitch, -90.0F, 90.0F)};
   }
}
