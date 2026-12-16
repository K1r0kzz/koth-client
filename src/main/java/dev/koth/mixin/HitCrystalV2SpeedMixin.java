package dev.koth.mixin;

import dev.koth.module.combat.HitCrystalBind;
import dev.koth.module.combat.KothPvpCrystalEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Auto Hit Crystal V2 at the vanilla limit: the same steps in the same order, as fast as a player pressing the keys.
 * <ul>
 *   <li>The key is read at the start of the tick ({@link HitCrystalBind}), and the first step does
 *       not wait for anything.</li>
 *   <li>The swap to obsidian and the obsidian click happen in the same tick, the way a number key and a click pressed
 *       together do (vanilla handles hotbar keys before the click in one tick).</li>
 *   <li>The swap to the crystal comes the tick right after the obsidian (vanilla cannot swap back after a click in the
 *       same tick), instead of two ticks later.</li>
 *   <li>Delay is counted in ticks: up to 50 ms is the one tick vanilla needs anyway, so it adds nothing. Comparing
 *       milliseconds lost a whole tick whenever two ticks ran close together.</li>
 *   <li>Aiming at bedrock goes straight to the crystal, like aiming at obsidian.</li>
 *   <li>An entity under the crosshair at the start no longer cancels: the sequence waits half a second for the block.</li>
 *   <li>With Crystal on anything but None, the engine's own place and break steps run after the swap: it has them, but
 *       stopped before. The crystal is placed in the tick of the swap and hit as soon as it appears. Fresh
 *       obsidian leaves the crosshair on its side, below the crystal: Silent Rotations covers that.</li>
 *   <li>While Held places and hits again for as long as the key is down, two ticks a crystal: a hit crystal leaves the
 *       client at once. A crystal that never shows up is placed again after the ping, and looking at other obsidian
 *       moves the sequence there.</li>
 *   <li>Fast Place runs the sequence from the key event and goes on from the obsidian to the crystal in the same tick. The
 *       hotbar still draws the obsidian slot for a moment ({@link HitCrystalBind#shownSlot}).</li>
 *   <li>With Crystal on None, Auto Crystal goes on from the swap if it is on: its first crystal does not wait for its delay.</li>
 * </ul>
 * Without Fast Place, still one click per tick.
 */
@Pseudo
@Mixin(targets = "dev.koth.engine.categories.combat.AutoHitCrystalV2", remap = false)
abstract class HitCrystalV2SpeedMixin {
    @Shadow private int stage;
    @Shadow private double rolledDelay;
    @Shadow private double rolledCrystalDelay;
    @Shadow private long actionTime;
    @Shadow private int lastActionAge;
    @Shadow private BlockPos placedBase;
    @Shadow private long sequenceStart;
    @Shadow private ClientWorld sequenceWorld;
    @Shadow private ClientPlayerEntity sequencePlayer;

    @Shadow public abstract float onMovementEvent(boolean silent);
    @Shadow protected abstract void advance(int next);
    @Shadow protected abstract boolean ready(double wait);
    @Shadow protected abstract boolean anotherActionThisTick();
    @Shadow protected abstract boolean hasDeathDrops(BlockPos pos);
    @Shadow protected abstract void attack(EndCrystalEntity crystal, boolean silent);
    @Shadow protected abstract boolean useItem(Item item, BlockHitResult hit);

    @Unique private boolean koth$inner;
    /** The tick of an obsidian click that Fast Place goes on from. */
    @Unique private int koth$fastAge = Integer.MIN_VALUE;

    /** Auto Crystal reports every click packet as someone's action, the sequence's own obsidian too. */
    @Inject(method = "anotherActionThisTick()Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$ownClick(CallbackInfoReturnable<Boolean> callback) {
        if (MinecraftClient.getInstance().player.age == koth$fastAge) callback.setReturnValue(false);
    }

    @Inject(method = "onEnable()V", at = @At("HEAD"), require = 0)
    private void koth$startNow(CallbackInfo callback) {
        rolledDelay = -1;
        // Otherwise the first run in a world starts over halfway through its first step.
        sequenceWorld = MinecraftClient.getInstance().world;
        sequencePlayer = MinecraftClient.getInstance().player;
    }

    @Inject(method = "advance(I)V", at = @At("RETURN"), require = 0)
    private void koth$delayInTicks(int next, CallbackInfo callback) {
        rolledDelay = koth$inTicks(rolledDelay);
        rolledCrystalDelay = koth$inTicks(rolledCrystalDelay);
    }

    /** Half a tick less, so a longer delay ends on the nearest tick instead of the one after it. */
    @Unique
    private static double koth$inTicks(double delay) {
        return delay <= 50 ? -1 : delay - 25;
    }

    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void koth$crystalSettings(CallbackInfo callback) {
        HitCrystalBind.attach(this);
    }

    /** The engine switches off after the swap to the crystal. Go on to its place step (setEnabled(true) changes nothing). */
    @ModifyArg(method = "onMovementEvent(Z)F", at = @At(value = "INVOKE",
        target = "Ldev/koth/engine/categories/combat/AutoHitCrystalV2;setEnabled(Z)V", ordinal = 4), require = 0)
    private boolean koth$thenPlace(boolean enabled) {
        if (!HitCrystalBind.usesCrystal()) return enabled;
        advance(3);
        return true;
    }

    /** And after placing it, to its break step. */
    @ModifyArg(method = "onMovementEvent(Z)F", at = @At(value = "INVOKE",
        target = "Ldev/koth/engine/categories/combat/AutoHitCrystalV2;setEnabled(Z)V", ordinal = 5), require = 0)
    private boolean koth$thenBreak(boolean enabled) {
        advance(stage + 1);
        return true;
    }

    /** "Two ticks after the obsidian" becomes one. */
    @ModifyConstant(method = "onMovementEvent(Z)F", constant = @Constant(intValue = 2, ordinal = 4), require = 0)
    private int koth$swapSooner(int ticks) {
        return 1;
    }

    /** A swap is not a click: right after one, the next step runs in the same tick. */
    @Inject(method = "onMovementEvent(Z)F", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$sameTick(boolean silent, CallbackInfoReturnable<Float> callback) {
        if (koth$inner) return;
        koth$inner = true;
        callback.setReturnValue(Float.NaN);
        try {
            HitCrystalBind.refreshAim();
            long now = System.currentTimeMillis();
            boolean held = HitCrystalBind.held();
            if (held) sequenceStart = now;
            if (HitCrystalBind.takePress()) {
                BlockHitResult aimed = HitCrystalBind.aimedBlock();
                sequenceStart = now;
                if (stage >= 3 && placedBase != null && aimed != null && !placedBase.equals(aimed.getBlockPos())) {
                    // Pressed again on another spot: start over there.
                    stage = 0;
                    placedBase = null;
                } else {
                    HitCrystalBind.owe(true);
                }
            }
            if (HitCrystalBind.whileHeld() && !held
                && (stage == 5 && !HitCrystalBind.repeats() || stage <= 1 && now - sequenceStart > 500)) {
                boolean placed = stage == 5;
                HitCrystalBind.stop(this);
                if (placed) HitCrystalBind.finished();
                return;
            }
            if (held && (stage == 3 || stage == 5)) {
                BlockPos other = HitCrystalBind.aimedBase();
                if (other != null) placedBase = other;
            }
            if (HitCrystalBind.whileHeld() && (stage == 3 || stage == 5) && HitCrystalBind.breaks() && HitCrystalBind.crystalOn(placedBase) != null) {
                // There is a crystal on it already: hit that one.
                advance(stage + 1);
                if (stage == 6) HitCrystalBind.owe(false);
            }
            if ((stage == 4 || stage == 6) && now - actionTime > HitCrystalBind.patience() && now - sequenceStart < 1500
                && HitCrystalBind.crystalOn(placedBase) == null && HitCrystalBind.crystalFits(placedBase)) {
                stage--;
            }
            if (stage == 0 && HitCrystalBind.entityInTheWay() && System.currentTimeMillis() - sequenceStart < 500) return;
            if (stage >= 3 && !held && System.currentTimeMillis() - actionTime > 1500) {
                // The crystal was refused, or the view moved away.
                HitCrystalBind.stop(this);
                return;
            }
            boolean hadCrystal = HitCrystalBind.holdingCrystal();
            if (stage == 0 && HitCrystalBind.onBedrock() && HitCrystalBind.swordAllows()) {
                placedBase = HitCrystalBind.aimedBlock().getBlockPos().toImmutable();
                stage = 2;
            }
            boolean swapped = true;
            int obsidianSlot = -1;
            BlockPos handedOver = null;
            while (swapped) {
                int before = stage;
                BlockPos base = placedBase;
                if (before == 3 || before == 5) {
                    if (!HitCrystalBind.crystalFits(placedBase) || hasDeathDrops(placedBase.up())) break;
                    if (HitCrystalBind.onBedrock()) {
                        // The engine's own place step only takes obsidian.
                        if (koth$mayClick(before == 5) && useItem(Items.END_CRYSTAL, HitCrystalBind.aimedBlock())) {
                            advance(before + 1);
                            if (stage == 6) HitCrystalBind.owe(false);
                        }
                        break;
                    }
                }
                EndCrystalEntity crystal = before == 4 || before == 6 ? HitCrystalBind.crystalOn(placedBase) : null;
                if (crystal != null && !HitCrystalBind.entityUnderCrosshair() && HitCrystalBind.aimedAt(crystal)) {
                    if (koth$mayClick(before == 6) && !hasDeathDrops(crystal.getBlockPos())) attack(crystal, false);
                } else {
                    onMovementEvent(silent);
                }
                if (before == 2 && stage == 0 && !HitCrystalBind.usesCrystal() && HitCrystalBind.holdingCrystal()) handedOver = base;
                swapped = before == 0 && stage != 0 || before == 2 && stage == 3;
                if (before == 2 && obsidianSlot >= 0 && HitCrystalBind.holdingCrystal()) HitCrystalBind.passedThrough(obsidianSlot);
                if (before == 1 && stage == 2) HitCrystalBind.placed(placedBase);
                if (before == 2 && HitCrystalBind.holdingCrystal()) HitCrystalBind.mark("swap");
                if (before == 1 && stage == 2 && rolledDelay < 0 && HitCrystalBind.fastPlace()) {
                    // Straight on to the crystal. The new block is what the crosshair is on now.
                    obsidianSlot = MinecraftClient.getInstance().player.getInventory().getSelectedSlot();
                    koth$fastAge = lastActionAge;
                    lastActionAge = Integer.MIN_VALUE;
                    HitCrystalBind.refreshAim();
                    swapped = true;
                }
                if (swapped) rolledDelay = -1;
                if (before == 5 && stage == 6) HitCrystalBind.owe(false);
                if (before >= 4 && stage == 0) HitCrystalBind.finished();
            }
            if ((stage == 4 || stage == 6) && !HitCrystalBind.betweenTicks()) HitCrystalBind.aimAt(placedBase);
            if (stage == 0 && !hadCrystal && HitCrystalBind.holdingCrystal()) HitCrystalBind.crystalInHand();
            if (handedOver != null) KothPvpCrystalEvents.takeOver(handedOver, HitCrystalBind.fastPlace());
        } finally {
            koth$inner = false;
            HitCrystalBind.waiting(((dev.koth.engine.core.Module) (Object) this).isEnabled() && stage <= 1);
        }
    }

    @Unique
    private boolean koth$mayClick(boolean repeated) {
        return HitCrystalBind.canClick() && lastActionAge != MinecraftClient.getInstance().player.age && !anotherActionThisTick()
            && ready(rolledDelay) && (!repeated || ready(rolledCrystalDelay));
    }
}
