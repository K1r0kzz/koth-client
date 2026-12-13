package dev.koth.module.misc;

import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FireworksComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * Elytra Helper. Auto: left click while gliding with a rocket in hand arms it, and a new rocket is used each time the
 * last boost is over and you slow down under the set share of rocket speed. Switch: right click while gliding with
 * one of the chosen items swaps to your rockets, uses one and swaps back. Auto Correct: a key that eases your pitch
 * back to level.
 */
public final class ElytraHelper extends PortModule {
  public static final String NAME = "Elytra Helper";
  private static final double FIREWORK_SPEED = 33.5;

  private enum Phase { IDLE, SWAPPED, USED }

  private boolean armed, lastAttack, lastUse, lastCorrect;
  private int lastSlot = -1;
  private int ticksSinceFire;
  private Vec3d lastPos;
  private boolean ourUse;
  private Phase phase = Phase.IDLE;
  private int phaseTimer;
  private int swappedFrom = -1;
  private boolean ownsUse;
  private boolean correcting;
  private float correctFrom;
  private int correctTick;

  public ElytraHelper() {
    super(NAME);
  }

  private boolean auto() {
    return !is("Mode", "Switch");
  }

  private boolean swap() {
    return !is("Mode", "Auto");
  }

  @Override
  public void onEnable() {
    armed = lastCorrect = lastUse = lastAttack = false;
    lastSlot = -1;
    ticksSinceFire = 0;
    lastPos = null;
    phase = Phase.IDLE;
    phaseTimer = 0;
    ownsUse = false;
    correcting = false;
    swappedFrom = -1;
  }

  @Override
  public void onDisable() {
    if (phase != Phase.IDLE && inGame()) swapBack();
    armed = false;
    correcting = false;
    phase = Phase.IDLE;
    ownsUse = false;
  }

  @Override
  public void onTickHead() {
    if (!inGame() || mc.interactionManager == null) return;
    boolean gliding = mc.player.isGliding();
    int slot = Inv.selected();
    Vec3d pos = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
    double speed = lastPos == null ? 0 : pos.distanceTo(lastPos) * 20.0;
    lastPos = pos;
    ticksSinceFire++;
    tickCorrect();
    if (auto()) tickAuto(gliding, slot, speed);
    if (swap()) tickSwitch(gliding);
    lastSlot = slot;
  }

  private boolean swapItem(ItemStack stack) {
    if (stack.isEmpty()) return false;
    return multi("Swap From", "Any")
        || multi("Swap From", "Sword") && Inv.sword(stack)
        || multi("Swap From", "Axe") && Inv.axe(stack)
        || multi("Swap From", "Pickaxe") && Inv.pickaxe(stack)
        || multi("Swap From", "Mace") && Inv.mace(stack)
        || multi("Swap From", "Trident") && stack.isOf(Items.TRIDENT);
  }

  private void tickSwitch(boolean gliding) {
    boolean use = mc.options.useKey.isPressed();
    boolean pressed = use && !lastUse;
    lastUse = use;
    if (!use) ownsUse = false;
    if (phase != Phase.IDLE) {
      if (phaseTimer > 0) {
        phaseTimer--;
        return;
      }
      if (phase == Phase.SWAPPED) {
        Hand hand = fireworkHand();
        if (hand != null) useFirework(hand);
        phase = Phase.USED;
        phaseTimer = integer("Use Delay");
        return;
      }
      swapBack();
      phase = Phase.IDLE;
      return;
    }
    if (!pressed || !gliding || mc.currentScreen != null) return;
    if (!swapItem(mc.player.getMainHandStack())) return;
    Integer rocket = Inv.find(Items.FIREWORK_ROCKET);
    if (rocket == null || rocket < 0 || rocket > 8) return;
    ownsUse = true;
    swappedFrom = Inv.selected();
    Inv.select(rocket);
    Inv.sync();
    if (bool("Silent Swap")) {
      Hand hand = fireworkHand();
      if (hand != null) useFirework(hand);
      swapBack();
      return;
    }
    phase = Phase.SWAPPED;
    phaseTimer = integer("Swap Delay");
  }

  private void swapBack() {
    if (swappedFrom >= 0 && swappedFrom <= 8) {
      Inv.select(swappedFrom);
      Inv.sync();
    }
    swappedFrom = -1;
  }

  @Override
  public boolean onPacketOut(Packet<?> packet) {
    if (ourUse || !inGame() || !(packet instanceof PlayerInteractItemC2SPacket use)) return false;
    // While we swap for a rocket, your own right click is held back; while armed, your own rocket clicks are too.
    if (ownsUse) return true;
    return armed && mc.player.getStackInHand(use.getHand()).isOf(Items.FIREWORK_ROCKET);
  }

  private void tickAuto(boolean gliding, int slot, double speed) {
    Hand hand = fireworkHand();
    boolean attack = mc.options.attackKey.isPressed();
    boolean pressed = attack && !lastAttack;
    lastAttack = attack;
    if (pressed && hand != null && gliding && mc.currentScreen == null) armed = !armed;
    if (armed && (hand == null || lastSlot != -1 && slot != lastSlot)) armed = false;
    if (armed && hand != null && gliding && mc.currentScreen == null) {
      double floor = FIREWORK_SPEED * num("Speed") / 100.0;
      if (ticksSinceFire >= boostDuration(hand) && speed < floor) useFirework(hand);
    }
  }

  private void tickCorrect() {
    if (!bool("Auto Correct")) {
      correcting = false;
      return;
    }
    int code = key("Correct Key");
    boolean down = code > 0 && mc.currentScreen == null && GLFW.glfwGetKey(mc.getWindow().getHandle(), code) == GLFW.GLFW_PRESS;
    boolean pressed = down && !lastCorrect;
    lastCorrect = down;
    if (pressed && !correcting && Math.abs(mc.player.getPitch()) <= num("Tolerance")) {
      correcting = true;
      correctFrom = mc.player.getPitch();
      correctTick = 0;
    }
    if (!correcting) return;
    float q = Math.min(1.0F, ++correctTick / 15.0F);
    float smooth = q * q * (3.0F - 2.0F * q);
    mc.player.setPitch(MathHelper.lerp(smooth, correctFrom, 0.0F));
    if (q >= 1.0F) {
      mc.player.setPitch(0.0F);
      correcting = false;
    }
  }

  private int boostDuration(Hand hand) {
    FireworksComponent fireworks = mc.player.getStackInHand(hand).get(DataComponentTypes.FIREWORKS);
    int flight = fireworks != null ? fireworks.flightDuration() : 1;
    return 10 * (flight + 1);
  }

  private Hand fireworkHand() {
    if (mc.player == null) return null;
    if (mc.player.getMainHandStack().isOf(Items.FIREWORK_ROCKET)) return Hand.MAIN_HAND;
    return mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET) ? Hand.OFF_HAND : null;
  }

  private void useFirework(Hand hand) {
    ourUse = true;
    try {
      ActionResult result = mc.interactionManager.interactItem(mc.player, hand);
      if (result instanceof ActionResult.Success success && success.swingSource() == ActionResult.SwingSource.CLIENT) mc.player.swingHand(hand);
    } finally {
      ourUse = false;
    }
    ticksSinceFire = 0;
  }
}
