package dev.koth.combatengine.client.modules.impl.utility;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.event.movement.RotationContext;
import dev.koth.combatengine.client.event.movement.RotationEvent;
import dev.koth.combatengine.client.event.network.PacketSendEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.LatencyTracker;
import dev.koth.combatengine.client.handlers.MouseSensitivity;
import dev.koth.combatengine.client.handlers.rotation.AimTransition;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationSettings;
import dev.koth.combatengine.client.handlers.rotation.RotationVisibility;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.utils.Rotation;
import dev.koth.combatengine.client.utils.placement.BlockPlacement;
import dev.koth.combatengine.client.utils.targeting.BlockRaycasts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.AbstractCandleBlock;
import net.minecraft.block.AnvilBlock;
import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.Blocks;
import net.minecraft.block.CartographyTableBlock;
import net.minecraft.block.CraftingTableBlock;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.LoomBlock;
import net.minecraft.block.NoteBlock;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.block.StonecutterBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

/**
 * One press closes your feet in: a block in front of you, one on each side and one behind you, like a hole you stand in. In
 * every tick the Silent Aim turns to the next place and the block goes down with a vanilla right click in that same tick, one
 * per tick at most. Where your own body hangs over a side it takes a small step to the middle of your block first, with your
 * movement keys. Then your slot and your look come back and the module switches itself off.
 */
public class Surround extends Module {
   public static final String NAME = "Surround";
   /** Without a block going down for this long the rest is left as it is. Not counted: ticks in the air, with full hands, or on the way. */
   private static final int GIVE_UP_TICKS = 12;
   /** It never stays on for longer than this, whatever it waits for. */
   private static final int LONGEST_TICKS = 40;
   /** How often one place is tried: a server that takes the block back is asked once more, not forever. */
   private static final int MAX_TRIES = 2;
   /** How far below your feet the floor may be when you press it in a jump. */
   private static final int FLOOR_DEPTH = 2;
   /** The most it turns in one tick, in degrees: this, and so much more for each point of Rotation Speed. */
   private static final double TOP_TURN = 10.0;
   private static final double TOP_TURN_PER_POINT = 8.0;
   /** With the camera itself (Silent Aim off): how fast it gets going and slows down, per tick, as a share of the top turn. */
   private static final double PICK_UP = 1.0;
   private static final double BRAKING = 1.2;
   /** No tick turns the camera further than this share of the top turn, whatever the frames do. */
   private static final double TICK_LIMIT = 1.1;
   /** What a tick weighs on the way over the places. The width of the turns only decides between ways of the same length. */
   private static final double TICK_COST = 1000.0;
   /** The look is back when it is this close to yours. */
   private static final double HOME = 1.2;
   /** The turn back when it is over before the look is home. */
   private static final float RETURN_SPEED = 120.0F;
   /** High enough for the engine to follow every step at once. */
   private static final float FOLLOW_SPEED = 6000.0F;
   /** Points on a face that are aimed at, off its centre. The ones near its corners are next to the place beside it. */
   private static final double[] FACE_POINTS = {0.0, -0.22, 0.22, -0.44, 0.44};
   /** From this blast resistance on a block stands up to crystals and anchors. */
   private static final float BLAST_PROOF = 600.0F;
   /** Your feet are this deep in a block when you stand on a slab: the sides go on top of the slabs around you then. */
   private static final double ON_A_SLAB = 0.4;
   /** How far off the middle of your block you stand clear of all four sides, with a hair to spare. */
   private static final double ROOM = 0.195;
   /** What is left of your speed from one tick to the next, on the floor and in the air, and the most one key adds in the air. */
   private static final double FLOOR_DRAG = 0.546;
   private static final double AIR_DRAG = 0.91;
   private static final double AIR_PUSH = 0.02;
   private static final double GRAVITY = 0.08;
   private static final double FALL_DRAG = 0.98;
   /** The longest jump that is thought ahead. */
   private static final int LANDING_TICKS = 16;
   private static BooleanSetting silentAim;
   private static FloatSetting rotationSpeed;
   private static IntSetting placeDelay;
   private static BooleanSetting blastProofOnly;
   private static BooleanSetting center;
   private final Map<BlockPos, Integer> tries = new HashMap<>();
   /** How far each tick turned: one just like an earlier one is never sent (Grim DuplicateRotPlace). */
   private final List<Double> turns = new ArrayList<>();
   private Direction front;
   /** The block your feet are in, or will be: it follows you until the first block stands. */
   private BlockPos base;
   private boolean started;
   /** The point to look at now, and the places that take a block now. */
   private Spot aim;
   private List<BlockPos> free = List.of();
   /** A side is still open, but only later: somebody, a crystal or you yourself are in it, or you still fall. */
   private boolean occupied;
   /** The room you still go through until you land. */
   private List<Box> fall = List.of();
   /** A side is still open, so your keys take you to the middle of your block. */
   private boolean stepping;
   private int startAge;
   private int lastProgressAge;
   private int nextPlaceAge;
   private int lastClickAge = -1;
   private int verifyUntilAge;
   private boolean finished;
   private double turnYaw;
   private double turnPitch;
   private double turnedThisTick;
   private long lastTurnNanos;

   public Surround() {
      super(new ModuleInfo(CatalogText.literal(NAME), CatalogText.literal("Puts a block on all four sides of your feet"), ModuleCategory.UTILITY));
   }

   @Override
   public void onEnable() {
      this.tries.clear();
      this.turns.clear();
      this.front = null;
      this.base = null;
      this.started = false;
      this.aim = null;
      this.free = List.of();
      this.stepping = false;
      this.nextPlaceAge = 0;
      this.lastClickAge = -1;
      this.verifyUntilAge = 0;
      this.finished = false;
      this.stopTurn();
      if (client.player != null) {
         this.begin();
         if (silentAim.getValue()) {
            this.hold(this.rotations().effectiveRotation()); // from the first tick on nobody else turns or clicks in between
         }
      }

      super.onEnable();
   }

   private void begin() {
      this.front = Direction.fromHorizontalDegrees(client.player.getYaw());
      this.startAge = client.player.age;
      this.lastProgressAge = client.player.age;
   }

   @Override
   public void onDisable() {
      if (!this.finished) {
         this.finished = true;
         this.letGo();
         this.handBackLook();
      }

      super.onDisable();
   }

   @Subscribe
   private void onInputPost(HandleInputEvent.Post event) {
      this.turnedThisTick = 0.0;
      this.stepping = false;
      if (this.finished || this.isOutsideWorld()) {
         return;
      }

      if (this.front == null || client.player.age < this.lastProgressAge) {
         this.begin();
      }

      if (MinecraftRenderState.getScreen() != null
         || client.player.age - this.lastProgressAge > GIVE_UP_TICKS
         || client.player.age - this.startAge > LONGEST_TICKS) {
         this.finish(null);
         return;
      }

      boolean busy = client.player.isUsingItem() || dev.koth.combat.TotemFirst.needsHands() || dev.koth.combat.Rotations.held();
      if (busy || !client.player.isOnGround()) {
         this.lastProgressAge = Math.max(this.lastProgressAge, client.player.age - 1);
      }

      if (busy) {
         return; // a totem, the food in your hand or a mace hit goes first
      }

      this.choosePlace();
      if (this.aim == null) {
         // Nothing to do now, so your hands and your look are free: a server may still take a block back, or a side
         // is occupied.
         this.letGo();
         this.turnHome();
         this.stepping = center.getValue() && this.occupied && this.started; // you still stay in the middle of the others
         if (!this.occupied && client.player.age >= this.verifyUntilAge) {
            this.finish(null);
         }

         return;
      }

      int slot = findBlockSlot();
      if (slot == -1) {
         this.finish(blastProofOnly.getValue() ? "No blast proof block in your hotbar" : "No block to place in your hotbar");
         return;
      }

      this.stepping = center.getValue();
      if (distance(this.rotations().effectiveRotation(), this.aim.look()) > topTurn() && !this.free.isEmpty()) {
         this.lastProgressAge = client.player.age;
      }

      if (silentAim.getValue()) {
         this.turnTo(this.aim.look());
      }

      if (client.player.age < this.nextPlaceAge || this.lastClickAge == client.player.age) {
         return;
      }

      BlockPos cell = this.cellInLook();
      if (cell != null && DeferredActionQueue.ensureSelected(this, slot, -1, false)) {
         BlockHitResult hit = this.lookedAt();
         if (hit != null && client.player.getInventory().getSelectedSlot() == slot && isUsable(client.player.getMainHandStack())) {
            this.place(cell, hit);
         }
      }
   }

   /** The place the look is on now: on its way to one it may be on another. */
   private BlockPos cellInLook() {
      for (BlockPos cell : this.free) {
         if (this.lookPlaces(cell)) {
            return cell;
         }
      }

      return null;
   }

   private void place(BlockPos cell, BlockHitResult hit) {
      this.tries.merge(cell, 1, Integer::sum);
      this.started = true;
      boolean placed = BlockPlacement.interactMainHand(hit, true).isAccepted();
      this.nextPlaceAge = client.player.age + 1 + placeDelay.getValue();
      if (placed) {
         this.rotations().acknowledgeRotation();
         this.lastProgressAge = client.player.age;
         this.verifyUntilAge = client.player.age + 2 + LatencyTracker.milliseconds() / 50;
      }

      this.choosePlace();
      if (this.aim == null) {
         this.stepping = false;
         this.letGo(); // that was the last one: your slot is back in the next tick
      }
   }

   /** One click per tick, whoever makes it. */
   @Subscribe
   private void onPacketSend(PacketSendEvent event) {
      if (client.player != null
         && (event.getPacket() instanceof PlayerInteractBlockC2SPacket
            || event.getPacket() instanceof PlayerInteractItemC2SPacket
            || event.getPacket() instanceof PlayerInteractEntityC2SPacket)) {
         this.lastClickAge = client.player.age;
      }
   }

   /** The silent look moves once per tick and is only held here. The camera itself, with Silent Aim off, moves in every frame. */
   @Subscribe
   private void onMouseMovement(MouseMovementEvent.Post event) {
      if (this.finished || this.isOutsideWorld()) {
         return;
      }

      if (silentAim.getValue()) {
         if (this.aim != null || this.rotations().isOwnedBy(this)) {
            this.hold(this.rotations().effectiveRotation()); // also asks for it before the next tick when another one had it in this
         }
      } else if (this.aim != null && MinecraftRenderState.getScreen() == null) {
         Vec3d eye = client.player.getCameraPosVec(client.getRenderTickCounter().getTickProgress(false));
         this.hold(this.turn(this.rotations().effectiveRotation(), Rotation.lookingAt(eye, this.aim.point())));
      } else if (this.rotations().isOwnedBy(this)) {
         this.rotations().cancel(this);
         this.stopTurn();
      }
   }

   private boolean hold(Rotation look) {
      return this.follow(look, FOLLOW_SPEED);
   }

   private boolean follow(Rotation look, float speed) {
      boolean silent = silentAim.getValue();
      Vec3d eye = client.player.getCameraPosVec(silent ? 1.0F : client.getRenderTickCounter().getTickProgress(false));
      return this.rotations()
         .aim(
            this,
            RotationPriority.CRITICAL,
            eye.add(client.player.getRotationVector(look.pitch(), look.yaw()).multiply(4.0)),
            RotationSettings.uniform(silent ? RotationVisibility.SILENT : RotationVisibility.VISIBLE, AimTransition.EASED, speed)
         );
   }

   /**
    * One tick of the silent turn, straight towards this look in even steps and in whole counts of your mouse. It is there at
    * once, so the click of this tick and the look that goes out with it are the same.
    */
   private void turnTo(Rotation target) {
      Rotation look = this.rotations().effectiveRotation();
      Rotation sent = this.rotations().serverRotation() == null ? look : this.rotations().serverRotation();
      float step = Math.max(1.0E-4F, MouseSensitivity.angularStep(false));
      double part = 1.0 / Math.max(1.0, Math.ceil(distance(look, target) / topTurn()));
      float yaw = look.yaw() + Math.round(MathHelper.wrapDegrees(target.yaw() - look.yaw()) * part / step) * step;
      float pitch = look.pitch() + Math.round((target.pitch() - look.pitch()) * part / step) * step;
      while (this.turnedBefore(Math.abs(yaw - sent.yaw()), step)) {
         yaw += step;
      }

      this.turns.add((double)Math.abs(yaw - sent.yaw()));
      if (this.hold(look)) {
         this.rotations().cancel(this);
         this.rotations().continueFrom(new Rotation(yaw, pitch));
         this.hold(new Rotation(yaw, pitch));
      }
   }

   private boolean turnedBefore(double turn, float step) {
      return turn > 1.9 && this.turns.stream().anyMatch(earlier -> Math.abs(earlier - turn) < step * 0.5);
   }

   private static double topTurn() {
      return TOP_TURN + TOP_TURN_PER_POINT * rotationSpeed.getValue();
   }

   private void turnHome() {
      if (silentAim.getValue() && this.rotations().isOwnedBy(this)) {
         Rotation yours = new Rotation(client.player.getYaw(), client.player.getPitch());
         if (distance(this.rotations().effectiveRotation(), yours) >= HOME) {
            this.turnTo(yours);
         } else {
            this.rotations().cancel(this);
         }
      }
   }

   /** The engine takes the rest of the way home, on or off. */
   private void handBackLook() {
      if (this.rotations().isOwnedBy(this)) {
         if (silentAim.getValue() && !this.isOutsideWorld()) {
            this.follow(this.rotations().effectiveRotation(), RETURN_SPEED);
            this.rotations().beginReturn(this);
         } else {
            this.rotations().cancel(this);
         }
      }
   }

   /**
    * One frame of the sweep. Up-down and left-right each get going and slow down on their own, like a hand does, and both
    * together keep under the top turn.
    */
   private Rotation turn(Rotation look, Rotation target) {
      long now = System.nanoTime();
      double ticks = this.lastTurnNanos == 0L ? 0.33 : MathHelper.clamp((now - this.lastTurnNanos) / 5.0E7, 0.02, 1.0);
      this.lastTurnNanos = now;
      double top = topTurn();
      double yaw = MathHelper.wrapDegrees(target.yaw() - look.yaw());
      double pitch = target.pitch() - look.pitch();
      this.turnYaw = axis(this.turnYaw, yaw, top, ticks);
      this.turnPitch = axis(this.turnPitch, pitch, top, ticks);
      double speed = Math.hypot(this.turnYaw, this.turnPitch);
      if (speed > top) {
         this.turnYaw *= top / speed;
         this.turnPitch *= top / speed;
         speed = top;
      }

      double step = speed * ticks;
      double allowed = Math.max(0.0, top * TICK_LIMIT - this.turnedThisTick);
      double part = step > allowed ? allowed / step : 1.0;
      this.turnedThisTick += step * part;
      return new Rotation((float)(look.yaw() + this.turnYaw * ticks * part), (float)(look.pitch() + this.turnPitch * ticks * part));
   }

   /** The new speed of one axis, in degrees per tick, with this much left to go. */
   private static double axis(double speed, double left, double top, double ticks) {
      double brake = top * BRAKING;
      double wanted = Math.signum(left) * Math.min(Math.min(top, Math.sqrt(2.0 * brake * Math.abs(left))), Math.abs(left) / ticks);
      boolean slower = wanted * speed <= 0.0 || Math.abs(wanted) < Math.abs(speed);
      double limit = (slower ? brake * 1.5 : top * PICK_UP) * ticks;
      return speed + MathHelper.clamp(wanted - speed, -limit, limit);
   }

   private void stopTurn() {
      this.turnYaw = 0.0;
      this.turnPitch = 0.0;
      this.lastTurnNanos = 0L;
   }

   /** The keys for the step to the middle of your block, so that no side has your body in it. They also stop you out of a run. */
   @Subscribe
   private void onPlayerInput(PlayerInputEvent event) {
      if (!this.stepping || this.finished || this.isOutsideWorld()) {
         return;
      }

      Vec3d speed = client.player.getVelocity();
      double push = client.player.isOnGround() ? client.player.getMovementSpeed() : AIR_PUSH;
      float yaw = client.player.getYaw();
      float walking = RotationEvent.dispatch(RotationContext.MOVEMENT, yaw, client.player.getPitch()).getYaw();
      double least = this.offCenter(speed);
      boolean fits = least < 1.0E-3;
      int best = -1;
      for (int way = 0; way < 8 && !fits; way++) {
         double angle = Math.toRadians(walking - 45.0F * way);
         double off = this.offCenter(speed.add(-Math.sin(angle) * push, 0.0, Math.cos(angle) * push));
         if (off < least - 1.0E-3) {
            least = off;
            best = way;
         }
      }

      // The Silent Aim turns your keys along with the look, so they are turned back by as much here.
      int key = Math.floorMod(best - Math.round(MathHelper.wrapDegrees(walking - yaw) / 45.0F), 8);
      event.forward = best != -1 && (key <= 1 || key == 7);
      event.left = best != -1 && key >= 1 && key <= 3;
      event.backward = best != -1 && key >= 3 && key <= 5;
      event.right = best != -1 && key >= 5;
      event.jump &= fits;
   }

   /** How much of you would hang over the sides in the next tick and once you stand, going on at this speed. */
   private double offCenter(Vec3d speed) {
      Vec3d next = client.player.getEntityPos().add(speed);
      Vec3d rest = this.restingPlace(speed, null);
      return this.overhang(next) + this.overhang(rest);
   }

   private double overhang(Vec3d place) {
      return Math.max(0.0, Math.abs(place.x - this.base.getX() - 0.5) - ROOM) + Math.max(0.0, Math.abs(place.z - this.base.getZ() - 0.5) - ROOM);
   }

   /** Where you come to stand without a key pressed: out of a run, or where a jump takes you. The way down goes into the list. */
   private Vec3d restingPlace(Vec3d speed, List<Box> way) {
      Vec3d place = client.player.getEntityPos();
      if (!client.player.isOnGround()) {
         Box body = client.player.getBoundingBox().offset(place.negate());
         for (int tick = 0; tick < LANDING_TICKS; tick++) {
            Vec3d next = place.add(speed);
            double floor = speed.y < 0.0 ? floorBetween(next, place.y) : Double.NaN;
            place = Double.isNaN(floor) ? next : new Vec3d(next.x, floor, next.z);
            if (way != null) {
               way.add(body.offset(place));
            }

            if (!Double.isNaN(floor)) {
               speed = speed.multiply(FLOOR_DRAG, 0.0, FLOOR_DRAG);
               break;
            }

            speed = new Vec3d(speed.x * AIR_DRAG, (speed.y - GRAVITY) * FALL_DRAG, speed.z * AIR_DRAG);
         }
      }

      return place.add(speed.x / (1.0 - FLOOR_DRAG), 0.0, speed.z / (1.0 - FLOOR_DRAG));
   }

   /** The top of the block you fall onto between this place and that height, if there is one. */
   private static double floorBetween(Vec3d place, double from) {
      for (int y = MathHelper.floor(from); y >= MathHelper.floor(place.y); y--) {
         double top = topOf(new BlockPos(MathHelper.floor(place.x), y, MathHelper.floor(place.z)));
         if (top >= place.y && top <= from) {
            return top;
         }
      }

      return Double.NaN;
   }

   /** How high the block in this cell stands, or not a number without one you can stand on. */
   private static double topOf(BlockPos cell) {
      VoxelShape shape = client.world.getBlockState(cell).getCollisionShape(client.world, cell);
      return shape.isEmpty() ? Double.NaN : cell.getY() + shape.getMax(Direction.Axis.Y);
   }

   /** The next place and what is free now. Without anything left to place there is nothing to aim at. */
   private void choosePlace() {
      this.occupied = false;
      List<List<Spot>> places = new ArrayList<>();
      List<List<Spot>> later = new ArrayList<>();
      List<BlockPos> free = new ArrayList<>();
      BlockPos ahead = null;
      List<BlockPos> sides = this.sides();
      for (BlockPos side : sides) {
         List<Spot> spots = this.spotsToClose(side);
         if (!spots.isEmpty()) {
            BlockPos cell = spots.getFirst().cell();
            if (BlockPlacement.hasBlockingEntity(cell)) {
               this.occupied = true;
            } else if (this.isInYourWay(cell)) {
               if (center.getValue()) {
                  later.add(spots); // you are on your way out of it: look there already
               } else {
                  this.occupied = true;
               }
            } else {
               places.add(spots);
               free.add(cell);
               ahead = side == sides.getFirst() ? cell : ahead;
            }
         } else if (!client.player.isOnGround() && this.isOpen(side)) {
            this.occupied = true; // still too far below you
         }
      }

      int now = (1 << places.size()) - 1;
      places.addAll(later);
      this.free = free;
      this.aim = places.isEmpty() ? null : nextOf(this.rotations().effectiveRotation(), places, now, ahead);
   }

   /** The first place of the way over all of them that takes the fewest ticks, with the block in front first if that costs none more. */
   private static Spot nextOf(Rotation look, List<List<Spot>> places, int now, BlockPos ahead) {
      int count = places.size();
      int all = (1 << count) - 1;
      double[][][] rest = new double[all + 1][count][];
      for (int left = 0; left < all; left++) {
         for (int at = 0; at < count; at++) {
            if ((left >> at & 1) == 0) {
               List<Spot> spots = places.get(at);
               rest[left][at] = new double[spots.size()];
               for (int index = 0; index < spots.size() && left != 0; index++) {
                  rest[left][at][index] = cheapest(spots.get(index).look(), places, rest, left, now, null).cost();
               }
            }
         }
      }

      return cheapest(look, places, rest, all, now, ahead).spot();
   }

   private static Step cheapest(Rotation look, List<List<Spot>> places, double[][][] rest, int left, int now, BlockPos ahead) {
      Spot best = null;
      double least = Double.MAX_VALUE;
      int candidates = (left & now) == 0 ? left : left & now;
      for (int at = 0; at < places.size(); at++) {
         if ((candidates >> at & 1) != 0) {
            List<Spot> spots = places.get(at);
            double[] after = rest[left & ~(1 << at)][at];
            double first = ahead == null || spots.getFirst().cell().equals(ahead) ? 0.0 : TICK_COST;
            for (int index = 0; index < after.length; index++) {
               double turn = distance(look, spots.get(index).look());
               double cost = first + Math.max(1.0, Math.ceil(turn / topTurn())) * TICK_COST + turn * turn / 200.0 + after[index];
               if (cost < least) {
                  least = cost;
                  best = spots.get(index);
               }
            }
         }
      }

      return new Step(best, least);
   }

   private static double distance(Rotation from, Rotation to) {
      return Math.hypot(MathHelper.wrapDegrees(to.yaw() - from.yaw()), to.pitch() - from.pitch());
   }

   /** A point on a face where a right click puts a block into the cell. */
   private record Spot(BlockPos cell, Vec3d point, Rotation look) {
   }

   private record Step(Spot spot, double cost) {
   }

   /** In front, left, right and behind, at your feet. */
   private List<BlockPos> sides() {
      this.fall = new ArrayList<>();
      Vec3d rest = this.restingPlace(client.player.getVelocity(), this.fall);
      if (!this.started || this.base == null) {
         this.base = standingCell(rest);
      }

      boolean onSlab = client.player.isOnGround() && client.player.getY() - this.base.getY() >= ON_A_SLAB;
      List<BlockPos> sides = new ArrayList<>();
      for (Direction side : new Direction[]{this.front, this.front.rotateYCounterclockwise(), this.front.rotateYClockwise(), this.front.getOpposite()}) {
         BlockPos cell = this.base.offset(side);
         sides.add(onSlab && topOf(cell) <= client.player.getY() ? cell.up() : cell);
      }

      return sides;
   }

   /** The cell your feet are in at this place. Over an edge it is the one that carries you. */
   private static BlockPos standingCell(Vec3d place) {
      BlockPos cell = BlockPos.ofFloored(place.x, place.y + 0.2, place.z);
      Box body = client.player.getBoundingBox().offset(place.subtract(client.player.getEntityPos()));
      BlockPos nearest = null;
      double distance = Double.MAX_VALUE;
      for (BlockPos near : BlockPos.iterate(cell.add(-1, 0, -1), cell.add(1, 0, 1))) {
         double off = MathHelper.square(place.x - near.getX() - 0.5) + MathHelper.square(place.z - near.getZ() - 0.5);
         if (off < distance && body.intersects(new Box(near).stretch(0.0, 1.0, 0.0)) && !BlockPlacement.isReplaceable(near.down())) {
            distance = off;
            nearest = near.toImmutable();
         }
      }

      if (nearest != null) {
         return nearest;
      }

      for (int depth = 1; depth <= FLOOR_DEPTH; depth++) {
         if (!BlockPlacement.isReplaceable(cell.down(depth + 1))) {
            return cell.down(depth);
         }
      }

      return cell;
   }

   /** Where to click to close this side, or for a block beside or under it that it can be put on when it has nothing yet. */
   private List<Spot> spotsToClose(BlockPos side) {
      if (!this.isOpen(side)) {
         return List.of();
      }

      List<Spot> spots = spotsFor(side);
      if (spots.isEmpty()) {
         Vec3d eye = client.player.getCameraPosVec(1.0F);
         for (Direction direction : new Direction[]{Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) {
            BlockPos helper = side.offset(direction);
            if (!helper.equals(this.base) && this.isOpen(helper) && !this.isInYourWay(helper) && canSee(eye, Vec3d.ofCenter(side).offset(direction, 0.49))) {
               spots = spotsFor(helper);
               if (!spots.isEmpty()) {
                  break;
               }
            }
         }
      }

      return spots;
   }

   private boolean isOpen(BlockPos cell) {
      return this.tries.getOrDefault(cell, 0) < MAX_TRIES && BlockPlacement.isReplaceable(cell);
   }

   /** Your body is in it, or will be on the way down. */
   private boolean isInYourWay(BlockPos cell) {
      return BlockPlacement.intersectsPlayer(cell) || this.fall.stream().anyMatch(new Box(cell)::intersects);
   }

   private static boolean canSee(Vec3d eye, Vec3d point) {
      return client.world.raycast(new RaycastContext(eye, point, ShapeType.OUTLINE, FluidHandling.NONE, client.player)).getType() == Type.MISS;
   }

   /** The points in sight and in reach where a right click puts a block into the cell. */
   private static List<Spot> spotsFor(BlockPos cell) {
      Vec3d eye = client.player.getCameraPosVec(1.0F);
      List<Spot> spots = new ArrayList<>();
      VoxelShape plant = client.world.getBlockState(cell).getOutlineShape(client.world, cell);
      if (!plant.isEmpty()) {
         addSpots(spots, cell, eye, plant.getBoundingBox().offset(cell), null); // grass, snow: the block takes its place
      }

      for (Direction direction : Direction.values()) {
         BlockPos against = cell.offset(direction);
         BlockState state = client.world.getBlockState(against);
         VoxelShape shape = state.getOutlineShape(client.world, against);
         if (spots.isEmpty() || plant.isEmpty()) {
            if (!shape.isEmpty() && !state.isReplaceable() && !isClickable(state)) {
               addSpots(spots, cell, eye, shape.getBoundingBox().offset(against), direction.getOpposite());
            }
         }
      }

      return spots;
   }

   /** Points on this face of the box, or in the middle of its height without one. */
   private static void addSpots(List<Spot> spots, BlockPos cell, Vec3d eye, Box box, Direction face) {
      Vec3d center = box.getCenter();
      if (face != null) {
         center = center.offset(face, face.getAxis().choose(box.getLengthX(), box.getLengthY(), box.getLengthZ()) * 0.5);
         if (eye.subtract(center).dotProduct(Vec3d.of(face.getVector())) <= 0.0) {
            return; // its back
         }
      }

      for (double u : FACE_POINTS) {
         for (double v : FACE_POINTS) {
            Vec3d point = switch (face == null ? Direction.Axis.Y : face.getAxis()) {
               case X -> center.add(0.0, u * box.getLengthY(), v * box.getLengthZ());
               case Y -> center.add(u * box.getLengthX(), 0.0, v * box.getLengthZ());
               case Z -> center.add(u * box.getLengthX(), v * box.getLengthY(), 0.0);
            };
            if (clickPlaces(eye, point, cell)) {
               spots.add(new Spot(cell, point, Rotation.lookingAt(eye, point)));
            }
         }
      }
   }

   private static boolean clickPlaces(Vec3d eye, Vec3d point, BlockPos cell) {
      Vec3d way = point.subtract(eye);
      double reach = client.player.getBlockInteractionRange() - 0.1;
      if (way.lengthSquared() > reach * reach) {
         return false;
      }

      Vec3d end = eye.add(way.normalize().multiply(reach));
      return placesInto(client.world.raycast(new RaycastContext(eye, end, ShapeType.OUTLINE, FluidHandling.NONE, client.player)), cell);
   }

   private static boolean placesInto(BlockHitResult hit, BlockPos cell) {
      if (hit == null || hit.getType() != Type.BLOCK) {
         return false;
      } else if (hit.getBlockPos().equals(cell)) {
         return BlockPlacement.isReplaceable(cell);
      } else {
         return hit.getBlockPos().offset(hit.getSide()).equals(cell)
            && !BlockPlacement.isReplaceable(hit.getBlockPos())
            && !isClickable(client.world.getBlockState(hit.getBlockPos()));
      }
   }

   /** The look that goes out with this tick is on a face that takes the block, with nobody in between. */
   private boolean lookPlaces(BlockPos cell) {
      BlockHitResult hit = this.lookedAt();
      return this.rotations().isRotationReady() && placesInto(hit, cell) && BlockRaycasts.matchesHit(hit, true);
   }

   private BlockHitResult lookedAt() {
      Rotation look = this.rotations().effectiveRotation();
      return BlockRaycasts.raycast(look.yaw(), look.pitch());
   }

   /** The toughest full block in the hotbar. */
   private static int findBlockSlot() {
      int best = -1;
      float toughest = -1.0F;
      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = client.player.getInventory().getStack(slot);
         if (isUsable(stack)) {
            float resistance = ((BlockItem)stack.getItem()).getBlock().getBlastResistance();
            if (resistance > toughest) {
               toughest = resistance;
               best = slot;
            }
         }
      }

      return best;
   }

   private static boolean isUsable(ItemStack stack) {
      if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem item)) {
         return false;
      }

      Block block = item.getBlock();
      return BlockPlacement.isDefaultStateFullCube(block)
         && !(block instanceof BlockWithEntity)
         && !(block instanceof FallingBlock)
         && block != Blocks.RESPAWN_ANCHOR
         && block != Blocks.GLOWSTONE
         && block != Blocks.TNT
         && (!blastProofOnly.getValue() || block.getBlastResistance() >= BLAST_PROOF);
   }

   /** Blocks that do something on a right click (a charged anchor blows up) instead of taking the block. */
   private static boolean isClickable(BlockState state) {
      Block block = state.getBlock();
      return block instanceof BlockWithEntity
         || block instanceof RespawnAnchorBlock
         || block instanceof CraftingTableBlock
         || block instanceof AnvilBlock
         || block instanceof BedBlock
         || block instanceof NoteBlock
         || block instanceof LoomBlock
         || block instanceof CartographyTableBlock
         || block instanceof StonecutterBlock
         || block instanceof TrapdoorBlock
         || block instanceof AbstractCandleBlock;
   }

   /** Your slot back in the next tick, never in the one a block went down in. */
   private void letGo() {
      if (DeferredActionQueue.contains(this)) {
         int slot = DeferredActionQueue.selectedSlot(this);
         if (slot == -1) {
            DeferredActionQueue.finish(this, true);
         } else {
            DeferredActionQueue.ensureSelected(this, slot, 1, true);
         }
      }

   }

   private void finish(String notice) {
      this.finished = true;
      this.stepping = false;
      this.aim = null;
      this.letGo();
      this.handBackLook();
      dev.koth.combat.Port.setEnabled(NAME, false);
      if (notice != null && dev.koth.combat.Port.host() != null) {
         dev.koth.combat.Port.host().notify(NAME, notice);
      }
   }

   public static void assignBootstrapSettings(
      BooleanSetting preparedSilentAim,
      FloatSetting preparedRotationSpeed,
      IntSetting preparedPlaceDelay,
      BooleanSetting preparedBlastProofOnly,
      BooleanSetting preparedCenter
   ) {
      silentAim = preparedSilentAim;
      rotationSpeed = preparedRotationSpeed;
      placeDelay = preparedPlaceDelay;
      blastProofOnly = preparedBlastProofOnly;
      center = preparedCenter;
   }

   public static void appendBootstrapSettings(Surround module) {
      CatalogSettings.append(module, silentAim);
      CatalogSettings.append(module, rotationSpeed);
      CatalogSettings.append(module, placeDelay);
      CatalogSettings.append(module, blastProofOnly);
      CatalogSettings.append(module, center);
   }
}
