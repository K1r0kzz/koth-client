package dev.koth.module.combat;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import java.util.function.LongSupplier;

/**
 * Decision flow ported from OpenPvp AutoCrystal. The Minecraft binding supplies
 * the original helper contracts; no registration occurs until that binding is complete.
 */
public final class KothPvpCrystalEngine<E, B> {
    public record Options(boolean inAir, boolean damageTick, boolean pauseOnKill, boolean switchCrystals,
                   boolean headBob, boolean render, int color, boolean alwaysBreakLast) {
        public static Options defaults() { return new Options(false, false, false, false, false, true, 0xFF8376FC, true); }
    }
    public record Aimed<E>(E entity, float pitch) {}
    public record Damage(boolean allowed, float remembered) {}
    public interface Frame {
        float yaw(); float pitch(); void pitch(float value); void cancel();
    }
    public interface Binding<E, B> {
        boolean worldReady(); boolean focusedWithoutScreen(); boolean usingItem(); boolean onGround();
        boolean sprinting(); boolean controllerBlocked(); boolean otherCrystalModuleActive();
        boolean hasCrosshair(); boolean crystalInHand(); boolean switchToCrystal();
        E eligibleCrosshairEntity(); boolean alive(E entity); B entityBase(E entity);
        default E crosshairCombatEntity() { return eligibleCrosshairEntity(); }
        B crosshairBlock(); boolean crosshairIsEntity(); boolean deadBodyAt(E entity);
        Aimed<E> headBobTarget(B base, float yaw);
        Damage damageGate(float remembered, boolean enabled);
        /** The pitch that meets the crystal this block will hold, at this yaw; NaN out of reach. */
        float headBobPitch(B base, float yaw);
        /** The crystal on this block, if this rotation hits it. */
        E crystalAt(B base, float yaw, float pitch);
        int patienceTicks(); void mark(String step);
        float rememberDamage(E entity, float previous);
        boolean placeableCrystalBase(B base);
        void placeCrosshairCrystal(); void attack(E entity);
        boolean deferredRayHits(KothPvpCrystalCycle.Hit<E> hit);
        float currentDelay(); float rolledDelay(); void rerollDelay();
        void highlight(B base); void resetHighlight(); void disableModule();
    }

    private final Binding<E, B> binding;
    private final KothPvpCrystalCycle<E> cycle;
    private B pendingBase;
    private B opening;
    private boolean openingPlaced, aimSent;
    private int openingAge, openingWait;
    private float sentYaw, sentPitch;
    private float rememberedDamage;
    // Grim MultiActionsF: an entity attack and a block placement in the same tick (before the movement packet) flags.
    // A deferred hit sent in tick19 must not be followed by a crystal place in that tick's movementPre.
    private boolean attackedThisTick;

    public KothPvpCrystalEngine(Binding<E, B> binding, LongSupplier clock) {
        this.binding = binding;
        cycle = new KothPvpCrystalCycle<>(clock);
    }
    public void enable() { cycle.enable(); binding.resetHighlight(); }
    public void disable() { cycle.disable(); pendingBase = null; endOpening(); binding.resetHighlight(); }
    public boolean requestDisable(Options options) {
        return cycle.requestDisable(options.alwaysBreakLast(), binding.eligibleCrosshairEntity() != null);
    }
    private void dispatch(E entity, float yaw, float pitch) {
        if (!cycle.defer(entity, yaw, pitch)) { binding.attack(entity); attackedThisTick = true; }
    }
    public void tick19(Options options) {
        attackedThisTick = false;
        if (!binding.worldReady()) { cycle.missingWorld(); pendingBase = null; endOpening(); return; }
        var hit = cycle.poll(binding.controllerBlocked());
        if (hit != null && binding.alive(hit.entity()) && binding.deferredRayHits(hit)) { binding.attack(hit.entity()); attackedThisTick = true; }
        hitOpening(options);
    }
    public void movementPost() {
        if (!binding.worldReady()) { cycle.missingWorld(); pendingBase = null; return; }
        cycle.movementPost(binding.sprinting());
    }
    /**
     * Auto Hit Crystal V2 with Crystal on None brought the crystal to hand over this block. The opening is that first crystal:
     * placed and hit as soon as it can be, in the air too, without the delay, which counts again from the hit on.
     * With {@code now} it is placed at once; if it cannot be, the next movement tries.
     */
    public void takeOver(B base, Options options, boolean now) {
        if (!binding.worldReady() || cycle.finishing()) return;
        pendingBase = null;
        opening = base;
        openingPlaced = aimSent = false;
        openingAge = openingWait = 0;
        cycle.skipDelay();
        // It comes before this tick's own clicks: "blocked" and "attacked" still speak of the tick before.
        if (now) placeOpening(true);
    }
    private boolean mayAct() { return mayActAfterTick() && !binding.controllerBlocked(); }
    private boolean mayActAfterTick() {
        return binding.focusedWithoutScreen() && !binding.usingItem() && !binding.otherCrystalModuleActive();
    }
    private void placeOpening(boolean newTick) {
        if (!(newTick ? mayActAfterTick() : mayAct()) || !binding.crystalInHand() || !opening.equals(binding.crosshairBlock()) || !binding.placeableCrystalBase(opening)) return;
        binding.placeCrosshairCrystal(); binding.highlight(opening);
        binding.mark(openingPlaced ? "crystal again" : "crystal");
        openingPlaced = true; openingWait = 0;
    }
    private void endOpening() { opening = null; aimSent = false; }
    /** The rotation that points at the crystal went out with the last movement, before the crystal was here: hit it on sight. */
    private void hitOpening(Options options) {
        if (opening == null || !aimSent || attackedThisTick || cycle.finishing() || !mayAct()) return;
        E target = binding.crystalAt(opening, sentYaw, sentPitch);
        if (target == null || options.pauseOnKill() && binding.deadBodyAt(target)) return;
        Damage damage = binding.damageGate(rememberedDamage, options.damageTick());
        rememberedDamage = damage.remembered();
        if (!damage.allowed()) return;
        binding.attack(target); attackedThisTick = true;
        binding.mark("hit");
        rememberedDamage = binding.rememberDamage(target, rememberedDamage);
        binding.highlight(opening);
        endOpening();
        binding.rerollDelay(); cycle.resetDelay();
    }
    /** One movement of the opening. False when it is over and the normal cycle goes on. */
    private boolean moveOpening(Frame frame, Options options) {
        B aimed = binding.crosshairBlock();
        boolean stuck = !openingPlaced || openingWait >= binding.patienceTicks();
        if (++openingAge > 30 || !binding.crystalInHand() || stuck && aimed != null && !aimed.equals(opening)) {
            binding.mark("opening left");
            endOpening();
            return false;
        }
        if (mayAct()) {
            frame.cancel();
            if (openingPlaced) openingWait++;
            boolean free = binding.placeableCrystalBase(opening);
            if (free && !attackedThisTick && (!openingPlaced || openingWait >= binding.patienceTicks())) placeOpening(false);
            // The camera's own rotation goes out right before a second try: that click is on the block, not on the crystal.
            if (options.headBob()) {
                Aimed<E> there = free ? null : binding.headBobTarget(opening, frame.yaw());
                float pitch = there != null ? there.pitch()
                    : openingPlaced && openingWait < binding.patienceTicks() - 1 ? binding.headBobPitch(opening, frame.yaw()) : Float.NaN;
                if (Float.isFinite(pitch)) frame.pitch(pitch);
            }
        }
        sentYaw = frame.yaw(); sentPitch = frame.pitch(); aimSent = true;
        return true;
    }
    public void movementPre(Frame frame, Options options) {
        if (!binding.worldReady()) { cycle.missingWorld(); pendingBase = null; return; }
        if (cycle.finishing()) {
            E target = binding.eligibleCrosshairEntity();
            if (cycle.finishExpired(target != null)) { binding.disableModule(); return; }
            if (binding.focusedWithoutScreen() && !binding.usingItem() && !binding.controllerBlocked()) {
                frame.cancel(); dispatch(target, frame.yaw(), frame.pitch());
                pendingBase = null; binding.highlight(binding.entityBase(target));
            }
            return;
        }
        if (opening != null && moveOpening(frame, options)) return;
        if (!binding.focusedWithoutScreen() || binding.usingItem() || !(binding.onGround() || options.inAir())
            || !cycle.delayReady(binding.currentDelay(), Float.NEGATIVE_INFINITY)
            || binding.otherCrystalModuleActive() || binding.controllerBlocked() || !binding.hasCrosshair()) return;
        frame.cancel();
        if (!binding.crystalInHand()) {
            if (options.switchCrystals() && binding.switchToCrystal()) cycle.resetDelay();
            return;
        }
        if (!cycle.delayReady(Float.NEGATIVE_INFINITY, binding.rolledDelay())) return;
        binding.rerollDelay(); cycle.resetDelay();
        Damage damage = binding.damageGate(rememberedDamage, options.damageTick());
        rememberedDamage = damage.remembered();
        if (damage.allowed()) {
            E crosshair = binding.crosshairIsEntity() ? binding.crosshairCombatEntity() : null;
            if (crosshair != null) {
                if (options.pauseOnKill() && binding.deadBodyAt(crosshair)) return;
                dispatch(crosshair, frame.yaw(), frame.pitch());
                rememberedDamage = binding.rememberDamage(crosshair, rememberedDamage);
                pendingBase = null; binding.highlight(binding.entityBase(crosshair));
            // A player crossing the crosshair does not stop Head Bob: the crystal it placed is still there.
            } else if (options.headBob()) {
                B base = pendingBase == null ? binding.crosshairBlock() : pendingBase;
                if (base == null) return;
                Aimed<E> target = binding.headBobTarget(base, frame.yaw());
                if (target != null) {
                    // The binding preserves source entity iteration, nearest-point geometry,
                    // 2.7/2.9 distance limits, 0.1 expansion and Pause On Kill filtering.
                    frame.pitch(target.pitch()); dispatch(target.entity(), frame.yaw(), target.pitch());
                    rememberedDamage = binding.rememberDamage(target.entity(), rememberedDamage);
                    pendingBase = null; binding.highlight(binding.entityBase(target.entity()));
                    return;
                }
            }
        }
        B base = binding.crosshairBlock();
        if (!attackedThisTick && base != null && binding.placeableCrystalBase(base) && binding.crystalInHand()) {
            binding.placeCrosshairCrystal(); pendingBase = base; binding.highlight(base);
        }
    }
}
