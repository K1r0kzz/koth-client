package dev.koth.simon.blockin;

import dev.koth.mixin.SimonClientPlayerAccessor;
import dev.koth.mixin.SimonLivingEntityAccessor;
import dev.koth.module.KothRuntimeModules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.util.math.Vec2f;

/**
 * chat-v4 gg.simon.module.blatant.blockin.BlockPlacementGraph: the snapshot of the local player taken by
 * BlockPlacementGraph(EntityPlayerSP). Only the state the movement simulation reads (the aim node is BlockIn only).
 */
public class BlockPlacementGraph {
   public double positionX;
   public double positionY;
   public double positionZ;
   public double previousPositionX;
   public double previousPositionY;
   public double previousPositionZ;
   public double motionX;
   public double motionY;
   public double motionZ;
   public float yaw;
   public float pitch;
   public float previousYaw;
   public float previousPitch;
   public int sprintToggleTimer;
   public boolean onGround;
   public boolean sneaking;
   public boolean sprinting;
   public int jumpTicks;
   public float jumpMovementFactor;
   public float aiMoveSpeed;
   public boolean inWater;
   public List<EntityAttributeModifier> movementSpeedModifiers;
   public float moveStrafe;
   public float moveForward;
   public boolean jumpInput;
   public boolean sneakInput;
   public boolean forwardKeyDown;
   public boolean backwardKeyDown;
   public boolean leftKeyDown;
   public boolean rightKeyDown;
   public boolean sneakKeyDown;
   public boolean jumpKeyDown;
   public boolean sprintKeyDown;

   public BlockPlacementGraph(ClientPlayerEntity player) {
      this.positionX = player.getX();
      this.positionY = player.getY();
      this.positionZ = player.getZ();
      this.previousPositionX = player.lastX;
      this.previousPositionY = player.lastY;
      this.previousPositionZ = player.lastZ;
      this.motionX = player.getVelocity().x;
      this.motionY = player.getVelocity().y;
      this.motionZ = player.getVelocity().z;
      this.yaw = player.getYaw();
      this.pitch = player.getPitch();
      this.previousYaw = player.lastYaw;
      this.previousPitch = player.lastPitch;
      this.sprintToggleTimer = ((SimonClientPlayerAccessor)player).simon$getTicksLeftToDoubleTapSprint();
      this.onGround = player.isOnGround();
      this.sneaking = player.isSneaking();
      this.sprinting = player.isSprinting();
      this.jumpTicks = ((SimonLivingEntityAccessor)player).simon$getJumpingCooldown();
      this.jumpMovementFactor = ((SimonLivingEntityAccessor)player).simon$getOffGroundSpeed();
      this.aiMoveSpeed = player.getMovementSpeed();
      this.inWater = player.isTouchingWater();
      this.movementSpeedModifiers = new ArrayList<>(player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).getModifiers());
      Vec2f movementInput = player.input.getMovementInput();
      this.moveStrafe = movementInput.x;
      this.moveForward = movementInput.y;
      this.jumpInput = player.input.playerInput.jump();
      this.sneakInput = player.input.playerInput.sneak();
      GameOptions gameSettings = MinecraftClient.getInstance().options;
      // chat-v4 KeyBinding.isKeyDown(): raw pressed state (kothcombat overrides isPressed() with the last input)
      this.forwardKeyDown = ((dev.koth.mixin.SimonKeyBindingAccessor)gameSettings.forwardKey).simon$isPressedRaw();
      this.backwardKeyDown = ((dev.koth.mixin.SimonKeyBindingAccessor)gameSettings.backKey).simon$isPressedRaw();
      this.leftKeyDown = ((dev.koth.mixin.SimonKeyBindingAccessor)gameSettings.leftKey).simon$isPressedRaw();
      this.rightKeyDown = ((dev.koth.mixin.SimonKeyBindingAccessor)gameSettings.rightKey).simon$isPressedRaw();
      this.sneakKeyDown = ((dev.koth.mixin.SimonKeyBindingAccessor)gameSettings.sneakKey).simon$isPressedRaw();
      this.jumpKeyDown = ((dev.koth.mixin.SimonKeyBindingAccessor)gameSettings.jumpKey).simon$isPressedRaw();
      // chat-v4: sprint key down or its Sprint module on (KOTH Sprint module)
      this.sprintKeyDown = ((dev.koth.mixin.SimonKeyBindingAccessor)gameSettings.sprintKey).simon$isPressedRaw() || KothRuntimeModules.enabled("Sprint");
   }
}
