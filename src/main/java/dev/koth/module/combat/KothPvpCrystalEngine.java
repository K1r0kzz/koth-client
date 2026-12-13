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
    private float rememberedDamage;
    // Grim MultiActionsF: an entity attack and a block placement in the same tick (before the movement packet) flags.
    // A deferred hit sent in tick19 must not be followed by a crystal place in that tick's movementPre.
    private boolean attackedThisTick;

    public KothPvpCrystalEngine(Binding<E, B> binding, LongSupplier clock) {
        this.binding = binding;
        cycle = new KothPvpCrystalCycle<>(clock);
    }
    public void enable() { cycle.enable(); binding.resetHighlight(); }
    public void disable() { cycle.disable(); pendingBase = null; binding.resetHighlight(); }
    public boolean requestDisable(Options options) {
        return cycle.requestDisable(options.alwaysBreakLast(), binding.eligibleCrosshairEntity() != null);
    }
    private void dispatch(E entity, float yaw, float pitch) {
        if (!cycle.defer(entity, yaw, pitch)) { binding.attack(entity); attackedThisTick = true; }
    }
    public void tick19() {
        attackedThisTick = false;
        if (!binding.worldReady()) { cycle.missingWorld(); pendingBase = null; return; }
        var hit = cycle.poll(binding.controllerBlocked());
        if (hit != null && binding.alive(hit.entity()) && binding.deferredRayHits(hit)) { binding.attack(hit.entity()); attackedThisTick = true; }
    }
    public void movementPost() {
        if (!binding.worldReady()) { cycle.missingWorld(); pendingBase = null; return; }
        cycle.movementPost(binding.sprinting());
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
            if (binding.crosshairIsEntity()) {
                E target = binding.crosshairCombatEntity();
                if (target != null) {
                    if (options.pauseOnKill() && binding.deadBodyAt(target)) return;
                    dispatch(target, frame.yaw(), frame.pitch());
                    rememberedDamage = binding.rememberDamage(target, rememberedDamage);
                    pendingBase = null; binding.highlight(binding.entityBase(target));
                }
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
