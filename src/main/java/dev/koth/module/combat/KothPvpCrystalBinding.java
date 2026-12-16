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

import java.util.function.Supplier;
import net.minecraft.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.mob.MagmaCubeEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;

/** Minecraft implementation of the extracted engine contracts. Policies must be supplied by runtime. */
public final class KothPvpCrystalBinding implements KothPvpCrystalEngine.Binding<Entity, BlockPos> {
    public interface Policies {
        boolean controllerBlocked(); void recordInteraction();
        boolean otherCrystalModuleActive();
        boolean friend(PlayerEntity player); boolean validTarget(PlayerEntity player);
        float currentDelay(); float rolledDelay(); void rerollDelay();
        void highlight(BlockPos base); void resetHighlight(); void disableModule();
    }
    private final MinecraftClient client;
    private final Policies policies;
    private final Supplier<KothPvpCrystalEngine.Options> options;
    private final KothPvpCrystalTarget target = new KothPvpCrystalTarget();

    public KothPvpCrystalBinding(MinecraftClient client, Policies policies, Supplier<KothPvpCrystalEngine.Options> options) {
        this.client = java.util.Objects.requireNonNull(client);
        this.policies = java.util.Objects.requireNonNull(policies);
        this.options = java.util.Objects.requireNonNull(options);
    }
    public boolean worldReady() { return client.player != null && client.world != null; }
    public boolean focusedWithoutScreen() { return client.currentScreen == null && client.isWindowFocused(); }
    public boolean usingItem() { return client.player.isUsingItem(); }
    public boolean onGround() { return client.player.isOnGround(); }
    public boolean sprinting() { return client.player.isSprinting(); }
    public boolean controllerBlocked() { return policies.controllerBlocked(); }
    public boolean otherCrystalModuleActive() { return policies.otherCrystalModuleActive(); }
    public boolean hasCrosshair() { return client.crosshairTarget != null; }
    public boolean crystalInHand() { return KothPvpCrystalActions.crystalInHand(client.player); }
    public boolean switchToCrystal() { return KothPvpCrystalActions.switchToCrystal(client.player); }
    public Entity eligibleCrosshairEntity() {
        var entity = crosshairCombatEntity();
        return entity != null && entity.isAlive() ? entity : null;
    }
    public Entity crosshairCombatEntity() {
        if (!(client.crosshairTarget instanceof EntityHitResult hit)) return null;
        var entity = hit.getEntity();
        return (entity instanceof EndCrystalEntity || entity instanceof SlimeEntity || entity instanceof MagmaCubeEntity)
            ? entity : null;
    }
    public boolean alive(Entity entity) { return entity.isAlive(); }
    public BlockPos entityBase(Entity entity) {
        return new BlockPos((int)Math.floor(entity.getX()), (int)Math.floor(entity.getY()) - 1,
            (int)Math.floor(entity.getZ()));
    }
    public BlockPos crosshairBlock() {
        return client.crosshairTarget instanceof BlockHitResult hit && hit.getType().name().equals("BLOCK") ? hit.getBlockPos() : null;
    }
    public boolean crosshairIsEntity() { return client.crosshairTarget instanceof EntityHitResult; }
    public boolean deadBodyAt(Entity entity) {
        return KothPvpCrystalActions.pauseOnKill(client.world, entityBase(entity).up());
    }
    public KothPvpCrystalEngine.Aimed<Entity> headBobTarget(BlockPos base, float yaw) {
        return KothPvpCrystalGeometry.headBob(client.world.getEntities(), base,
            client.player.getEyePos(), yaw, client.player.getPitch(),
            crystal -> options.get().pauseOnKill() && deadBodyAt(crystal));
    }
    public float headBobPitch(BlockPos base, float yaw) {
        return KothPvpCrystalGeometry.headBobPitch(HitCrystalBind.crystalBox(base), client.player.getEyePos(), yaw, client.player.getPitch());
    }
    public Entity crystalAt(BlockPos base, float yaw, float pitch) {
        var crystal = HitCrystalBind.crystalOn(base);
        return crystal != null && KothPvpCrystalGeometry.deferredRayHits(crystal, client.player.getEyePos(), yaw, pitch) ? crystal : null;
    }
    public int patienceTicks() { return (int)Math.ceil(HitCrystalBind.patience() / 50.0); }
    public void mark(String step) { HitCrystalBind.mark(step); }
    public KothPvpCrystalEngine.Damage damageGate(float remembered, boolean enabled) {
        return target.evaluate(client, remembered, enabled, policies::friend, policies::validTarget);
    }
    public float rememberDamage(Entity entity, float previous) { return target.remember(client, entity, previous); }
    public boolean placeableCrystalBase(BlockPos base) { return KothPvpCrystalActions.crystalBase(client.world, base); }
    public void placeCrosshairCrystal() { KothPvpCrystalActions.place(client, (BlockHitResult)client.crosshairTarget, policies::recordInteraction); }
    public void attack(Entity entity) { KothPvpCrystalActions.attack(client, entity, policies::recordInteraction); }
    public boolean deferredRayHits(KothPvpCrystalCycle.Hit<Entity> hit) {
        return KothPvpCrystalGeometry.deferredRayHits(hit.entity(), client.player.getEyePos(), hit.yaw(), hit.pitch());
    }
    public float currentDelay() { return policies.currentDelay(); }
    public float rolledDelay() { return policies.rolledDelay(); }
    public void rerollDelay() { policies.rerollDelay(); }
    public void highlight(BlockPos base) { policies.highlight(base); }
    public void resetHighlight() { policies.resetHighlight(); }
    public void disableModule() { policies.disableModule(); }
}
