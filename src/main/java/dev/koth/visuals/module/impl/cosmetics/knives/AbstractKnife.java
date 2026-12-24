package dev.koth.visuals.module.impl.cosmetics.knives;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.HandTrailRenderer;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import dev.koth.visuals.module.impl.cosmetics.KnivesModule;
public abstract class AbstractKnife implements KnifeKind {
   private static final float RARE_DRAW = 0.12F;
   private static final float RARE_INSPECT = 0.16F;
   private static final float RARE_WALK = 0.15F;
   private static final float STEP_WAIT = 0.5F;
   private static final float IDLE_INSPECTS = 0.4F;
   private static final float BLEND = 0.14F;
   private static final float WALK_BLEND = 0.16F;
   private static final float ATTACK_BLEND = 0.05F;
   private static final float CANCEL_BLEND = 0.16F;
   private static final float LOWER = 0.6F;
   private static final Random RANDOM = new Random();
   private final String id;
   private volatile KnifeMoves moves;
   private volatile boolean failed;
   private final AbstractKnife.SwingState[] hands = new AbstractKnife.SwingState[]{new AbstractKnife.SwingState(), new AbstractKnife.SwingState()};
   private final KnifeAnimator.FrameListener sounds = ClientBridge::swordSoundsPlay;
   private static final int HISTORY = 48;

   protected AbstractKnife(String id) {
      this.id = id;

      for (AbstractKnife.SwingState swingState : this.hands) {
         for (int i = 0; i < 48; i++) {
            swingState.frames[i] = new Matrix4f();
         }
      }
   }

   @Override
   public final String id() {
      return this.id;
   }

   public final KnifeMoves moves() {
      KnifeMoves moves = this.moves;
      if (moves == null && !this.failed) {
         synchronized (this) {
            if (this.moves == null && !this.failed) {
               String text = "/assets/kothgfx/knives/" + this.id + "/moves.txt";

               try (InputStream resourceAsStream = AbstractKnife.class.getResourceAsStream(text)) {
                  this.moves = KnifeMoves.load(resourceAsStream, text);
               } catch (Exception exception) {
                  this.failed = true;
                  KothBase.LOGGER.error("Knives: could not read {}", text, exception);
               }
            }

            moves = this.moves;
         }
      }

      return moves;
   }

   @Override
   public void warmUp() {
      this.moves();
   }

   @Override
   public List<String> showcase() {
      KnifeMoves moves = this.moves();
      ArrayList<String> labels = new ArrayList<>();
      if (moves != null) {
         for (KnifeClip.ClipKind sort : List.of(KnifeClip.ClipKind.DRAW, KnifeClip.ClipKind.INSPECT)) {
            for (KnifeClip knifeClip : moves.of(sort)) {
               if (!knifeClip.label.isEmpty()) {
                  labels.add(knifeClip.label);
               }
            }
         }
      }

      return labels;
   }

   protected final KnifeClip labelled(String stageTrick) {
      KnifeMoves moves = this.moves();
      if (moves != null && stageTrick != null) {
         for (KnifeClip clip : moves.clips) {
            if (clip.label.equals(stageTrick)) {
               return clip;
            }
         }
      }

      return null;
   }

   @Override
   public float showcaseLength(String stageTrick) {
      KnifeClip labelled = this.labelled(stageTrick);
      return labelled == null ? 1.0F : labelled.length;
   }

   @Override
   public void stageSounds(String stageTrick, float fromTime, float toTime) {
      KnifeClip labelled = this.labelled(stageTrick);
      if (labelled != null) {
         for (KnifeClip.SoundCue sound : labelled.sounds) {
            if (sound.time() > fromTime && sound.time() <= toTime) {
               ClientBridge.swordSoundsPlay(sound.name(), sound.volume(), sound.pitch());
            }
         }
      }
   }

   protected final boolean stagePose(String stageTrick, float min, float[] stage) {
      KnifeMoves moves = this.moves();
      if (moves == null) {
         return false;
      } else {
         KnifeClip labelled = this.labelled(stageTrick);
         if (labelled == null) {
            System.arraycopy(moves.rig.rest(), 0, stage, 0, 18);
            return stageTrick == null;
         } else {
            min = Math.min(min, labelled.length);
            labelled.sample(min, stage);
            KnifeClip.Keyframe keyframe = labelled.flight(min);
            if (keyframe != null) {
               float progress = 360.0F * keyframe.progress(min);
               stage[13] += progress * keyframe.tumble();
               stage[12] += progress * keyframe.spin();
               stage[14] += progress * keyframe.roll();
            }

            return true;
         }
      }
   }

   @Override
   public boolean play(Hand hand, KnifeKind.AnimationKind animationKind) {
      KnifeMoves moves = this.moves();
      if (moves == null) {
         return false;
      } else {
         AbstractKnife.SwingState swingState = this.hands[hand.ordinal()];
         KnivesModule module = KnifeRegistry.module();
         boolean enabled = module.rare.enabled();
         float floatValue = module.speed.get().floatValue();
         KnifeClip lastDraw;
         switch (animationKind) {
            case DRAW:
               lastDraw = moves.pick(KnifeClip.ClipKind.DRAW, enabled, 0.12F, swingState.lastDraw, RANDOM);
               if (lastDraw == null) {
                  return false;
               }

               swingState.lastDraw = lastDraw;
               swingState.motion().reset();
               swingState.count = 0;
               swingState.motion().play(lastDraw, floatValue, 0.0F);
               return true;
            case INSPECT:
               lastDraw = this.nextInspect(moves, swingState, enabled);
               break;
            case IDLE:
               boolean shouldNextInspect = module.autoInspect.enabled() && RANDOM.nextFloat() < 0.4F;
               lastDraw = shouldNextInspect ? this.nextInspect(moves, swingState, enabled) : moves.pick(KnifeClip.ClipKind.IDLE, false, 0.0F, swingState.lastIdle, RANDOM);
               if (lastDraw != null && lastDraw.sort == KnifeClip.ClipKind.IDLE) {
                  swingState.lastIdle = lastDraw;
               }
               break;
            case WALK:
               lastDraw = moves.pick(KnifeClip.ClipKind.WALK, enabled, 0.15F, swingState.lastWalk, RANDOM);
               if (lastDraw == null) {
                  return false;
               }

               swingState.lastWalk = lastDraw;
               swingState.pending = lastDraw;
               swingState.waited = 0.0F;
               return true;
            default:
               lastDraw = null;
         }

         if (lastDraw == null) {
            return false;
         } else {
            swingState.motion().play(lastDraw, floatValue, 0.14F);
            return true;
         }
      }
   }

   private KnifeClip nextInspect(KnifeMoves moves, AbstractKnife.SwingState swingState, boolean enabled) {
      ArrayList results = new ArrayList();
      ArrayList nextInspectResults = new ArrayList();

      for (KnifeClip knifeClip : moves.of(KnifeClip.ClipKind.INSPECT)) {
         (knifeClip.rare ? nextInspectResults : results).add(knifeClip);
      }

      if (!enabled || nextInspectResults.isEmpty() || !results.isEmpty() && !(RANDOM.nextFloat() < 0.16F)) {
         return results.isEmpty() ? null : (KnifeClip)results.get(swingState.inspect++ % results.size());
      } else {
         KnifeClip lastRare = nextInspectResults.size() > 1 ? moves.pick(KnifeClip.ClipKind.INSPECT, true, 1.0F, swingState.lastRare, RANDOM) : (KnifeClip)nextInspectResults.getFirst();
         swingState.lastRare = lastRare;
         return lastRare;
      }
   }

   @Override
   public boolean busy(Hand hand) {
      AbstractKnife.SwingState swingState = this.hands[hand.ordinal()];
      return swingState.pending != null || swingState.motion != null && swingState.motion.playing();
   }

   @Override
   public boolean canHandOver(Hand hand) {
      return !this.busy(hand);
   }

   @Override
   public void cancel(Hand hand) {
      AbstractKnife.SwingState swingState = this.hands[hand.ordinal()];
      swingState.pending = null;
      if (swingState.motion != null && swingState.motion.playing() && !attacking(swingState.motion.clip())) {
         swingState.motion.stop(0.16F);
      }
   }

   private static boolean attacking(KnifeClip clip) {
      return clip != null && clip.sort.ordinal() >= KnifeClip.ClipKind.SLASH.ordinal();
   }

   @Override
   public void reset(Hand hand) {
      AbstractKnife.SwingState swingState = this.hands[hand.ordinal()];
      if (swingState.motion != null) {
         swingState.motion.reset();
      }

      swingState.pending = null;
      swingState.count = 0;
   }

   @Override
   public void attack(Hand hand, boolean heavy, boolean shouldPick, float charge) {
      KnifeMoves moves = this.moves();
      if (moves != null && KnifeRegistry.module().slashes.enabled()) {
         AbstractKnife.SwingState swingState = this.hands[hand.ordinal()];
         KnifeClip pick = null;
         if (shouldPick) {
            pick = moves.pick(KnifeClip.ClipKind.STAB, false, 0.0F, null, RANDOM);
         } else if (charge < 0.55F) {
            pick = moves.pick(KnifeClip.ClipKind.QUICK, false, 0.0F, null, RANDOM);
         }

         if (pick == null) {
            List list = moves.of(KnifeClip.ClipKind.SLASH);
            if (list.isEmpty()) {
               return;
            }

            pick = (KnifeClip)list.get(swingState.slashes++ % list.size());
         }

         swingState.motion().play(pick, 1.0F, 0.05F);
      }
   }

   @Override
   public boolean drawFirstPerson(FirstPersonKnifeContext firstPersonKnifeContext) {
      KnifeMoves moves = this.moves();
      if (moves != null && this.ready()) {
         AbstractKnife.SwingState swingState = this.hands[firstPersonKnifeContext.hand.ordinal()];
         KnifeAnimator motion = swingState.motion();
         AbstractClientPlayerEntity player = firstPersonKnifeContext.player;
         KnivesModule module = KnifeRegistry.module();
         KnifeAnimator.AnimatorInput in = swingState.in;
         in.dt = ClientBridge.swingControllerHeld() ? 0.0F : firstPersonKnifeContext.dt;
         Vec3d velocity = player.getVelocity();
         in.speed = (float)velocity.horizontalLength() * 20.0F;
         in.vy = (float)velocity.y * 20.0F;
         in.walk = -player.getState().getReverseLerpedDistanceMoved(firstPersonKnifeContext.partialTick);
         in.yaw = player.getYaw(firstPersonKnifeContext.partialTick);
         in.pitch = player.getPitch(firstPersonKnifeContext.partialTick);
         in.ground = player.isOnGround() || player.getAbilities().flying;
         in.sprint = player.isSprinting();
         in.crouch = player.isInSneakingPose();
         in.hurt = player.hurtTime > swingState.hurtTime;
         swingState.hurtTime = player.hurtTime;
         in.sway = module.walkSway.get().floatValue();
         this.step(swingState, motion, in, module);
         motion.update(in, this.sounds);
         KnifeRig.HandRig solve = motion.solve(firstPersonKnifeContext.slim(), firstPersonKnifeContext.size, swingState.pose);
         Matrix4f matrix4f = new Matrix4f();
         KnifeClip clip = motion.clip();
         boolean hasClip = clip != null && clip.sort == KnifeClip.ClipKind.DRAW;
         Matrix4f arm = firstPersonKnifeContext.arm(new Matrix4f());
         if (firstPersonKnifeContext.attack > 0.0F && !attacking(clip)) {
            matrix4f.set(arm).mul(firstPersonKnifeContext.armAtRest(new Matrix4f()).invertAffine());
         } else if (!hasClip && firstPersonKnifeContext.equip > 0.0F) {
            matrix4f.translation(0.0F, -0.6F * firstPersonKnifeContext.equip, 0.0F);
         }

         matrix4f.mul(ClientBridge.handMovementPlacement(firstPersonKnifeContext.hand, 1, 1.0F, new Matrix4f()).invertAffine());
         MatrixStack poses = firstPersonKnifeContext.poses;
         firstPersonKnifeContext.trailsWithSwing(false);
         poses.push();
         poses.multiplyPositionMatrix(new Matrix4f(matrix4f).mul(solve.arm));
         firstPersonKnifeContext.drawArm(false);
         poses.pop();
         firstPersonKnifeContext.trailsWithSwing(true);
         poses.push();
         poses.multiplyPositionMatrix(new Matrix4f(matrix4f).mul(solve.root));
         this.record(swingState, firstPersonKnifeContext.dt, poses.peek().getPositionMatrix());
         if (firstPersonKnifeContext.side < 0) {
            poses.scale(1.0F, 1.0F, -1.0F);
         }

         this.drawKnife(firstPersonKnifeContext, motion.out);
         poses.pop();
         if (motion.playing() && attacking(motion.clip()) && swingState.count > 1) {
            firstPersonKnifeContext.trail(new AbstractKnife.SweepState(swingState));
         }

         return true;
      } else {
         return false;
      }
   }

   private void step(AbstractKnife.SwingState swingState, KnifeAnimator motion, KnifeAnimator.AnimatorInput in, KnivesModule module) {
      float lastWalked = in.walk;
      if (swingState.pending != null && in.dt > 0.0F) {
         swingState.waited = swingState.waited + in.dt;
         boolean isNaN = !Float.isNaN(swingState.lastWalked) && Math.floor(lastWalked) != Math.floor(swingState.lastWalked);
         if (isNaN || swingState.waited >= 0.5F) {
            motion.play(swingState.pending, module.speed.get().floatValue(), 0.16F);
            swingState.pending = null;
         }
      }

      swingState.lastWalked = lastWalked;
   }

   private void record(AbstractKnife.SwingState swingState, float dt, Matrix4f positionMatrix) {
      swingState.clock += dt;
      if (dt <= 0.0F && swingState.count > 0) {
         swingState.frames[swingState.head].set(positionMatrix);
      } else {
         swingState.head = (swingState.head + 1) % 48;
         swingState.frames[swingState.head].set(positionMatrix);
         swingState.times[swingState.head] = swingState.clock;
         swingState.count = Math.min(48, swingState.count + 1);
      }
   }

   protected abstract boolean ready();

   protected abstract void drawKnife(FirstPersonKnifeContext firstPersonKnifeContext, float[] out);

   @Override
   public boolean dev(Hand hand, String[] entries) {
      KnifeMoves moves = this.moves();
      if (moves != null && entries.length >= 2 && entries[0].equals("clip")) {
         KnifeClip clip = moves.clip(entries[1]);
         if (clip == null) {
            return false;
         } else {
            AbstractKnife.SwingState swingState = this.hands[hand.ordinal()];
            if (clip.sort != KnifeClip.ClipKind.DRAW && entries.length <= 2) {
               swingState.motion().play(clip, 1.0F, 0.14F);
            } else {
               swingState.motion().reset();
               swingState.motion().play(clip, 1.0F, 0.0F);
            }

            if (entries.length > 2) {
               swingState.motion().seek(Float.parseFloat(entries[2]));
            }

            return true;
         }
      } else {
         return false;
      }
   }

   private final class SwingState {
      KnifeAnimator motion;
      KnifeClip lastDraw;
      KnifeClip lastIdle;
      KnifeClip lastRare;
      KnifeClip lastWalk;
      KnifeClip pending;
      float waited;
      float lastWalked = Float.NaN;
      int inspect;
      int slashes;
      int hurtTime;
      final KnifeRig.HandRig pose = new KnifeRig.HandRig();
      final KnifeAnimator.AnimatorInput in = new KnifeAnimator.AnimatorInput();
      final float[] times = new float[48];
      final Matrix4f[] frames = new Matrix4f[48];
      int head;
      int count;
      float clock;

      KnifeAnimator motion() {
         if (this.motion == null) {
            this.motion = new KnifeAnimator(AbstractKnife.this.moves(), AbstractKnife.RANDOM);
         }

         return this.motion;
      }
   }

   private record SweepState(AbstractKnife.SwingState h) implements HandTrailRenderer.SweepPose {
      @Override
      public void apply(float age, Matrix4f matrix4f) {
         float deltaClock = this.h.clock - age;
         int head = this.h.head;

         for (int i = 1; i < this.h.count; i++) {
            int timeIndex = (head - 1 + 48) % 48;
            if (this.h.times[timeIndex] <= deltaClock) {
               float deltaTime = this.h.times[head] - this.h.times[timeIndex];
               float deltaDeltaClock = deltaTime > 1.0E-6F ? (deltaClock - this.h.times[timeIndex]) / deltaTime : 1.0F;
               matrix4f.set(this.h.frames[timeIndex]).lerp(this.h.frames[head], deltaDeltaClock);
               return;
            }

            head = timeIndex;
         }

         matrix4f.set(this.h.frames[head]);
      }

      @Override
      public boolean absolute() {
         return true;
      }
   }
}
