package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.hud.animation.Easing;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.setting.NumberSetting;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Vector3fc;
import dev.koth.visuals.annotations.Nullable;
import dev.koth.visuals.render.freelook.FreelookCut;
import dev.koth.visuals.render.freelook.FreelookDev;

public final class Freelook extends Module {
   public static final double MIN_DISTANCE = 1.5;
   public static final double MAX_DISTANCE = 12.0;
   private static final double DEGREES_PER_UNIT = 0.15;
   private static final float MAX_PITCH = 90.0F;
   private static final float OUT_SECONDS = 0.45F;
   private static final float BACK_SECONDS = 0.42F;
   private static final double ZOOM_SECONDS = 0.3;
   private static final double SCROLL_STEP = 1.12;
   private static final double INSIDE_HEAD = 0.45;
   private static final double BODY_CLEAR = 1.2;
   private static final double HANDS_UNTIL = 0.35;
   private static final double WALL_EASE = 9.0;
   private static final double WALL_STEP = 0.0625;
   private static final double OPEN_SECONDS = 0.12;
   private static final double CLOSE_SECONDS = 0.5;
   private static final double OPEN_HOLD = 0.8;
   private static final double SEE_HOLD = 2.0;
   private static final double SEE_NEAR = 0.35;
   private static final double TOUR_TURN = 9.0;
   private static final double TOUR_PITCH = 23.0;
   private static final double TOUR_NOD = 8.0;
   private static final double TOUR_BREATH = 0.14;
   private static final double TOUR_NOD_SECONDS = 37.0;
   private static final double TOUR_BREATH_SECONDS = 53.0;
   private static final double TOUR_WAIT = 2.5;
   private static final double TOUR_START = 1.6;
   private static final double TOUR_SOFT = 5.0;
   private static final double TOUR_BEHIND = 1.3;
   public final ModeSetting activation;
   public final BooleanSetting animation;
   public final NumberSetting animationSpeed;
   public final NumberSetting distance;
   public final BooleanSetting throughWalls;
   private boolean down;
   private boolean engaged;
   @Nullable
   private volatile Perspective before;
   @Nullable
   private ClientWorld level;
   private float yaw;
   private float pitch;
   private float presenceFrom;
   private float presenceTo;
   private float turnedFrom;
   private float turnedTo;
   private float turned;
   private long tweenStart;
   private float tweenSeconds;
   private float presence;
   private float frozen = -1.0F;
   public boolean devHold;
   private double wanted = 4.0;
   private double reach = 4.0;
   private double reachSpeed;
   private double held;
   private boolean glued = true;
   private int wallFrame = -1;
   private double shown;
   private boolean behindWall;
   private double sinceWall = 2.0;
   private double sinceNear = 2.0;
   private float behind;
   private int openFrame = -1;
   private long lastFrame;
   private double frameSeconds;
   private int frame;
   private long scrolledAt;
   @Nullable
   private NumberSetting tour;
   private boolean toured;
   private long turnedAt;
   private double tourPace;
   private double tourSeconds;
   private double steadyY;
   private double steadySpeed;
   private int steadyFrame = -1;
   static final String TRACE = "shown,open,behind";

   public Freelook() {
      super("freelook", "Freelook", "Look around without turning", "scan-eye", ModuleCategory.RENDER);
      this.setKey(342);
      this.enabledByDefault();
      this.activation = this.mode("activation", "Activation", "Hold the key or click to toggle", "Hold", new String[]{"Hold", "Toggle"});
      this.animation = this.bool("animation", "Animation", "Glide from close to far and back. Off, it jumps at once", true);
      this.animationSpeed = this.number(
         "animation_speed", "Animation speed", "How fast the camera glides out and back", 1.0, 0.25, 3.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
      );
      this.animationSpeed.visibleWhen(this.animation::enabled);
      this.distance = this.number("distance", "Distance", "How far away it floats. Scroll to change it", 4.0, MIN_DISTANCE, MAX_DISTANCE, 0.1, NumberSetting.NumberFormat.unit(" blocks"));
      this.throughWalls = this.bool("through_walls", "Through walls", "See yourself through the wall behind you", false);
   }

   @Override
   public boolean keybindToggles() {
      return false;
   }

   public void init() {
      ClientTickEvents.START_CLIENT_TICK.register(this::tick);
      ClientPlayConnectionEvents.DISCONNECT.register((clientPlayNetworkHandler, client) -> client.execute(() -> this.reset(client)));
   }

   @Override
   protected void onDisable() {
      if (this.tour == null) {
         this.release();
      }
   }

   public void tour(MinecraftClient client, NumberSetting numberSetting) {
      ClientPlayerEntity player = client.player;
      if (!this.engaged && player != null && player.isAlive() && !player.isSleeping() && client.getCameraEntity() == player && !ModuleManager.FREECAM.detached()) {
         this.tour = numberSetting;
         this.toured = true;
         this.tourPace = 0.0;
         this.turnedAt = 0L;
         this.engage(client);
      }
   }

   public void tourOver(MinecraftClient client, boolean photoBusy) {
      if (this.tour != null) {
         this.tour = null;
         if (photoBusy) {
            this.finish(client);
         } else {
            this.release();
         }
      }
   }

   public boolean touring() {
      return this.tour != null;
   }

   private void tourOn(NumberSetting numberSetting, long now) {
      double frameSeconds = this.frameSeconds;
      double firstPerson = this.turnedAt != 0L && !((now - this.turnedAt) / 1.0E9 > 2.5) ? 0.0 : 1.0;
      this.tourPace = this.tourPace + (firstPerson - this.tourPace) * (1.0 - Math.exp(-frameSeconds * (firstPerson > this.tourPace ? 0.625 : 12.0)));
      double tourOnFrameSeconds = frameSeconds * this.tourPace;
      this.tourSeconds += tourOnFrameSeconds;
      this.yaw += (float)(TOUR_TURN * tourOnFrameSeconds);
      double angle = TOUR_PITCH + TOUR_NOD * Math.sin(this.tourSeconds * 2.0 * Math.PI / TOUR_NOD_SECONDS);
      this.pitch = this.pitch + (float)((angle - this.pitch) * (1.0 - Math.exp(-tourOnFrameSeconds * 1.1)));
      this.wanted = numberSetting.get() * (1.0 + TOUR_BREATH * Math.sin(this.tourSeconds * 2.0 * Math.PI / TOUR_BREATH_SECONDS));
   }

   private double steady(double steadyY) {
      if (this.steadyFrame != this.frame) {
         if (this.steadyFrame >= 0 && !(Math.abs(steadyY - this.steadyY) > 8.0)) {
            double deltaSteadyY = this.steadyY - steadyY;
            double perspective = this.steadySpeed + 5.0 * deltaSteadyY;
            double decay = Math.exp(-5.0 * this.frameSeconds);
            this.steadyY = steadyY + (deltaSteadyY + perspective * this.frameSeconds) * decay;
            this.steadySpeed = (this.steadySpeed - 5.0 * perspective * this.frameSeconds) * decay;
         } else {
            this.steadyY = steadyY;
            this.steadySpeed = 0.0;
         }

         this.steadyFrame = this.frame;
      }

      return MathHelper.clamp(this.steadyY - steadyY, -1.3, 1.3);
   }

   public boolean through() {
      return this.toured || this.throughWalls.enabled();
   }

   private double far() {
      return (this.tour == null ? this.distance : this.tour).get();
   }

   public boolean active() {
      return this.before != null;
   }

   public boolean engaged() {
      return this.engaged;
   }

   public void onKey(int key, int action) {
      if (key != -1 && key == this.key() && this.tour == null) {
         MinecraftClient client = MinecraftClient.getInstance();
         boolean isToggle = this.activation.is("Toggle");
         if (action == 0) {
            this.down = false;
            if (!isToggle) {
               this.release();
            }
         } else if (action == 1 && !this.down) {
            this.down = true;
            if (client.currentScreen != null || client.getOverlay() != null) {
               return;
            }

            if (isToggle && this.engaged) {
               this.release();
            } else if (this.mayLook(client)) {
               this.engage(client);
            }
         }
      }
   }

   public void turn(double value, double turnFreelookPlayer) {
      this.yaw += (float)(value * DEGREES_PER_UNIT);
      this.pitch = MathHelper.clamp(this.pitch + (float)(turnFreelookPlayer * DEGREES_PER_UNIT), -MAX_PITCH, MAX_PITCH);
      this.turnedAt = System.nanoTime();
   }

   public boolean onScroll(double value, double scrollValue) {
      double perspective = scrollValue == 0.0 ? -value : scrollValue;
      if (!this.engaged || !Double.isFinite(perspective) || perspective == 0.0) {
         return false;
      } else if (this.tour != null) {
         this.tour.set(this.tour.get() * Math.pow(SCROLL_STEP, -MathHelper.clamp(perspective, -10.0, 10.0)));
         this.scrolledAt = System.nanoTime();
         return true;
      } else {
         this.wanted = MathHelper.clamp(this.wanted * Math.pow(SCROLL_STEP, -MathHelper.clamp(perspective, -10.0, 10.0)), MIN_DISTANCE, MAX_DISTANCE);
         this.distance.set(this.wanted);
         this.scrolledAt = System.nanoTime();
         return true;
      }
   }

   public float sinceScroll() {
      return this.scrolledAt == 0L ? Float.MAX_VALUE : (float)(System.nanoTime() - this.scrolledAt) / 1.0E9F;
   }

   public double wantedDistance() {
      return this.tour == null ? this.wanted : this.tour.get();
   }

   private boolean mayLook(MinecraftClient client) {
      ClientPlayerEntity player = client.player;
      return this.enabled()
         && client.world != null
         && player != null
         && player.isAlive()
         && !player.isSleeping()
         && client.getCameraEntity() == player
         && (this.devHold || client.isWindowFocused() && client.mouse.isCursorLocked())
         && !ModuleManager.FREECAM.detached();
   }

   private void engage(MinecraftClient client) {
      ClientPlayerEntity player = client.player;
      if (player != null) {
         if (!this.active()) {
            this.before = client.options.getPerspective();
            boolean sameBefore = this.before == Perspective.THIRD_PERSON_FRONT;
            this.yaw = player.getYaw() + (sameBefore ? 180 : 0);
            this.pitch = sameBefore ? -player.getPitch() : player.getPitch();
            this.wanted = this.reach = this.far();
            this.reachSpeed = 0.0;
            this.presence = 0.0F;
            this.turned = 1.0F;
            this.glued = true;
            this.shown = 0.0;
            this.level = client.world;
            if (this.before.isFirstPerson()) {
               client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            }
         } else {
            this.wanted = this.far();
         }

         this.engaged = true;
         this.tween(1.0F, this.glide(0.45F) * (1.0F - this.presence));
      }
   }

   private void release() {
      if (this.engaged) {
         this.engaged = false;
         this.tween(0.0F, this.glide(BACK_SECONDS) * Math.max(0.35F, this.presence));
      }
   }

   private float glide(float amount) {
      return this.animation.enabled() ? amount / this.animationSpeed.floatValue() : 0.0F;
   }

   private void tween(float presenceTo, float glide) {
      this.presenceFrom = this.presence;
      this.presenceTo = presenceTo;
      this.turnedFrom = this.turned;
      this.turnedTo = presenceTo;
      this.tweenStart = System.nanoTime();
      this.tweenSeconds = glide <= 0.0F ? 0.0F : Math.max(0.05F, glide);
   }

   private void finish(MinecraftClient client) {
      if (this.before != null && client.options.getPerspective() != this.before) {
         client.options.setPerspective(this.before);
      }

      this.before = null;
      this.tour = null;
      this.toured = false;
      this.steadyFrame = -1;
      this.engaged = this.devHold = false;
      this.presence = this.turned = 0.0F;
      this.shown = 0.0;
      this.noWalls();
   }

   private void reset(MinecraftClient client) {
      if (this.active()) {
         this.finish(client);
      }
   }

   private void tick(MinecraftClient client) {
      if (this.active()) {
         while (client.options.togglePerspectiveKey.wasPressed()) {
         }

         if (this.engaged) {
            boolean hasTour = this.tour != null
               || this.activation.is("Toggle")
               || this.devHold
               || client.isWindowFocused() && InputUtil.isKeyPressed(client.getWindow(), this.key());
            if (!hasTour || !this.mayStay(client)) {
               this.down = false;
               this.tour = null;
               this.release();
            }
         }
      }
   }

   private boolean mayStay(MinecraftClient client) {
      ClientPlayerEntity player = client.player;
      return (this.enabled() || this.tour != null) && player != null && player.isAlive() && !player.isSleeping() && client.getCameraEntity() == player;
   }

   public void frame() {
      MinecraftClient client = MinecraftClient.getInstance();
      long now = System.nanoTime();
      this.frameSeconds = this.lastFrame == 0L ? 0.0 : MathHelper.clamp((now - this.lastFrame) / 1.0E9, 0.0, 0.1);
      this.lastFrame = now;
      this.frame++;
      if (this.active()) {
         FreelookDev.frame(this);
         if (this.through()) {
            FreelookCut.hookEntityCulling();
         }

         if (client.world != null
            && client.world == this.level
            && client.player != null
            && client.getCameraEntity() == client.player
            && !ModuleManager.FREECAM.detached()) {
            float frozen = this.frozen >= 0.0F
               ? this.frozen
               : (this.tweenSeconds <= 0.0F ? 1.0F : Math.min(1.0F, (float)(now - this.tweenStart) / 1.0E9F / this.tweenSeconds));
            float perspective = this.presenceTo > this.presenceFrom ? Easing.CUBIC_OUT.apply(frozen) : Easing.CUBIC_IN_OUT.apply(frozen);
            this.presence = MathHelper.lerp(perspective, this.presenceFrom, this.presenceTo);
            this.turned = MathHelper.lerp(perspective, this.turnedFrom, this.turnedTo);
            if (this.tour != null && this.engaged) {
               this.tourOn(this.tour, now);
            }

            double firstPerson = this.animation.enabled() ? 6.64 * this.animationSpeed.get() / 0.3 : 1000000.0;
            double deltaReach = this.reach - this.wanted;
            double reachSpeed = this.reachSpeed + firstPerson * deltaReach;
            double decay = Math.exp(-firstPerson * this.frameSeconds);
            this.reach = this.wanted + (deltaReach + reachSpeed * this.frameSeconds) * decay;
            this.reachSpeed = (this.reachSpeed - firstPerson * reachSpeed * this.frameSeconds) * decay;
            if (!this.engaged && frozen >= 1.0F && this.frozen < 0.0F) {
               this.finish(client);
            }
         } else {
            this.reset(client);
         }
      }
   }

   public Freelook.View view(Vec3d position, Vec3d pos, float yaw, float pitch) {
      Perspective perspective = this.before;
      boolean firstPerson = perspective == null || perspective.isFirstPerson();
      double presence = MathHelper.clamp(this.presence, 0.0F, 1.0F);
      float viewPlayer = yaw + MathHelper.wrapDegrees(this.yaw - yaw) * this.turned;
      float viewPitch = pitch + (this.pitch - pitch) * this.turned;
      double distanceTo = firstPerson ? 0.0 : pos.distanceTo(position);
      double viewDistanceTo = distanceTo + (this.reach - distanceTo) * presence;
      Vec3d multiply = Vec3d.ZERO;
      if (!firstPerson) {
         Vec3d subtract = position.subtract(Vec3d.fromPolar(pitch, yaw).multiply(distanceTo));
         multiply = pos.subtract(subtract).multiply(1.0 - presence);
      }

      if (this.toured && FreelookCut.available()) {
         multiply = multiply.add(0.0, this.steady(position.y) * presence, 0.0);
      }

      return new Freelook.View(viewPlayer, viewPitch, viewDistanceTo, multiply);
   }

   public double afterWalls(double distance, double held) {
      if (this.wallFrame == this.frame) {
         return Math.min(this.shown, held);
      } else {
         this.wallFrame = this.frame;
         if (!this.glued && !(held < this.held)) {
            this.held = this.held + (held - this.held) * (1.0 - Math.exp(-WALL_EASE * this.frameSeconds));
         } else {
            this.held = held;
         }

         this.glued = this.held >= distance - 0.001;
         this.shown = Math.max(0.0, this.held);
         return this.shown;
      }
   }

   public static double clearance(World world, Entity entity, Vec3d position, Vector3fc vector3fc, double distance) {
      double firstPerson = distance;

      for (int i = 0; i < 8; i++) {
         Vec3d start = position.add(((i & 1) * 2 - 1) * 0.1, ((i >> 1 & 1) * 2 - 1) * 0.1, ((i >> 2 & 1) * 2 - 1) * 0.1);
         Vec3d end = start.add(-vector3fc.x() * distance, -vector3fc.y() * distance, -vector3fc.z() * distance);
         BlockHitResult blockHitResult = world.raycast(new RaycastContext(start, end, ShapeType.VISUAL, FluidHandling.NONE, entity));
         if (blockHitResult.getType() != Type.MISS) {
            firstPerson = Math.min(firstPerson, blockHitResult.getPos().distanceTo(position));
         }
      }

      return firstPerson;
   }

   public static double throughFirstWall(World world, Entity entity, Vec3d position, Vector3fc vector3fc, double distance) {
      Vec3d otherPosition = new Vec3d(-vector3fc.x(), -vector3fc.y(), -vector3fc.z());
      BlockHitResult blockHitResult = world.raycast(new RaycastContext(position, position.add(otherPosition.multiply(distance)), ShapeType.VISUAL, FluidHandling.NONE, entity));
      if (blockHitResult.getType() == Type.MISS) {
         return distance;
      } else {
         double distanceTo = blockHitResult.getPos().distanceTo(position);
         Mutable mutable = new Mutable();
         double throughFirstWall = distanceTo;

         for (double otherDistanceTo = distanceTo + WALL_STEP; otherDistanceTo < distance; otherDistanceTo += WALL_STEP) {
            Vec3d pos = position.add(otherPosition.multiply(otherDistanceTo));
            mutable.set(MathHelper.floor(pos.x), MathHelper.floor(pos.y), MathHelper.floor(pos.z));
            VoxelShape cameraCollisionShape = world.getBlockState(mutable).getCameraCollisionShape(world, mutable, ShapeContext.absent());
            if (cameraCollisionShape.isEmpty() || !cameraCollisionShape.getBoundingBox().offset(mutable).expand(1.0E-4).contains(pos)) {
               return throughFirstWall;
            }

            throughFirstWall = otherDistanceTo;
         }

         return distance;
      }
   }

   public void walls(Entity entity, Vec3d position, Vec3d pos, double distance, double firstPerson) {
      double frameSeconds = this.openFrame == this.frame ? 0.0 : this.frameSeconds;
      this.openFrame = this.frame;
      this.behindWall = firstPerson < distance - 0.001;
      this.sinceWall = this.behindWall ? 0.0 : this.sinceWall + frameSeconds;
      this.sinceNear = !this.behindWall && !nextToWall(entity.getEntityWorld(), pos) ? this.sinceNear + frameSeconds : 0.0;
      float maxBehind = this.sinceWall < 0.8 ? 1.0F : 0.0F;
      float wallsFrameSeconds = (float)(frameSeconds / (maxBehind > this.behind ? 0.12 : 0.5));
      this.behind = maxBehind > this.behind ? Math.min(maxBehind, this.behind + wallsFrameSeconds) : Math.max(maxBehind, this.behind - wallsFrameSeconds);
      FreelookCut.frame(entity, position, pos, distance, frameSeconds);
   }

   public void noWalls() {
      this.behindWall = false;
      this.sinceWall = 2.0;
      this.sinceNear = 2.0;
      this.behind = 0.0F;
      FreelookCut.off();
   }

   public float behind() {
      return this.behind;
   }

   public boolean seesThrough() {
      return this.active() && this.sinceNear < 2.0;
   }

   private static boolean nextToWall(World entityWorld, Vec3d position) {
      Mutable mutable = new Mutable();

      for (int i = 0; i < 8; i++) {
         mutable.set(
            MathHelper.floor(position.x + ((i & 1) * 2 - 1) * 0.35),
            MathHelper.floor(position.y + ((i >> 1 & 1) * 2 - 1) * 0.35),
            MathHelper.floor(position.z + ((i >> 2 & 1) * 2 - 1) * 0.35)
         );
         if (entityWorld.getBlockState(mutable).isOpaque()) {
            return true;
         }
      }

      return false;
   }

   public static CameraSubmersionType eyeFog(@Nullable Entity cameraEntity) {
      if (cameraEntity != null && cameraEntity.isSubmergedIn(FluidTags.LAVA)) {
         return CameraSubmersionType.LAVA;
      } else {
         return cameraEntity != null && cameraEntity.isSubmergedIn(FluidTags.WATER) ? CameraSubmersionType.WATER : CameraSubmersionType.NONE;
      }
   }

   public boolean hidesBody() {
      return !this.fromEyes() ? false : this.shown < INSIDE_HEAD || this.presence < 0.999F && this.shown < BODY_CLEAR;
   }

   public float handsDown() {
      if (this.active() && this.fromEyes()) {
         double value = Math.max(this.shown / BODY_CLEAR, this.presence / HANDS_UNTIL);
         return (float)MathHelper.clamp(value, 0.0, 1.0);
      } else {
         return 1.0F;
      }
   }

   public boolean inHead() {
      return this.active() && this.handsDown() < 1.0F;
   }

   private boolean fromEyes() {
      return this.before == null || this.before.isFirstPerson();
   }

   public boolean passesWalls() {
      return this.active() && this.through();
   }

   public void freeze(float amount) {
      if (amount < 0.0F && this.frozen >= 0.0F) {
         this.tweenStart = System.nanoTime() - (long)(this.frozen * this.tweenSeconds * 1.0E9);
      }

      this.frozen = amount < 0.0F ? -1.0F : MathHelper.clamp(amount, 0.0F, 1.0F);
   }

   public String trace() {
      return String.format(Locale.ROOT, "%.2f,%.2f,%.2f,%d", this.yaw, this.shown, this.behind, this.behindWall ? 1 : 0);
   }

   public String describe(MinecraftClient client) {
      ClientPlayerEntity player = client.player;
      Vec3d position = client.gameRenderer.getCamera().getCameraPos();
      return String.format(
         Locale.ROOT,
         "active %s, engaged %s, presence %.3f, reach %.2f (wanted %.2f, setting %.1f), shown %.2f, glued %s, behind %s %.2f (can %s), orbit %.1f %.1f, camera %.2f %.2f %.2f, body %s, view %s, hands %.2f",
         this.active(),
         this.engaged,
         this.presence,
         this.reach,
         this.wanted,
         this.distance.get(),
         this.shown,
         this.glued,
         this.behindWall,
         this.behind,
         FreelookCut.available(),
         this.yaw,
         this.pitch,
         position.x,
         position.y,
         position.z,
         player == null
            ? "none"
            : String.format(Locale.ROOT, "%.2f %.2f %.2f yaw %.1f pitch %.1f", player.getX(), player.getEyeY(), player.getZ(), player.getYaw(), player.getPitch()),
         client.options.getPerspective(),
         this.handsDown()
      );
   }

   public record View(float yaw, float pitch, double distance, Vec3d offset) {
   }
}
