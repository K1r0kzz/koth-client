package dev.koth.module.combat;

import dev.koth.combat.Damage;
import dev.koth.combat.Flags;
import dev.koth.combat.Inv;
import dev.koth.combat.Keys;
import dev.koth.combat.Port;
import dev.koth.combat.PortModule;
import dev.koth.combat.Render3D;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Targets;
import dev.koth.module.KothRuntimeModules;
import dev.koth.module.mace.EngineRotations;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Port of Vape V4's CrystalAura (Auto & Manual sub-modules) to KOTH (Fabric 1.21.11).
 *
 * Implements both Vape V4 modes faithfully:
 * - Auto mode (CrystalAuraPlacementSubModule): target selection (Distance / Yaw / Armor / Health),
 *   2-pass directional search on player Y and Y+1, existing crystal detonation, damage efficiency scoring
 *   (0-100%) with 3-tick movement + attack-velocity prediction, virtual Auto Obsidian placement simulation,
 *   multi-inset face-corner raycast (ClutchPlacementPathUtils), self-damage & Anti Suicide protection,
 *   Optimization modes (None / Rapid fire / Predict), hotbar swap + restore, Center Screen HUD & 3D visuals.
 * - Manual mode (CrystalAuraTargetSubModule): hold Right-Click while holding an End Crystal on obsidian/bedrock
 *   (or any solid surface when Place Obsidian is on) to silently aim and cycle Place Obsidian -> Place Crystal ->
 *   Break Crystal with Delay, Anti Suicide, Max Self Damage, Optimization (None / Rapid fire / Predict),
 *   dynamic target block switching, and color-coded Target Block highlight.
 */
public final class CrystalAura extends PortModule {
    public static final String NAME = "Crystal Aura";
    private static CrystalAura instance;

    private enum ActionType { PLACING_OBSIDIAN, PLACING_CRYSTAL, ATTACKING_CRYSTAL }
    private enum ManualState { IDLE, PLACING_OBSIDIAN, PLACING_CRYSTAL, BREAKING_CRYSTAL }

    private static final class ActionCandidate {
        ActionType type;
        BlockPos blockPos;
        Direction face;
        Vec3d explosionPos;
        float efficiency;
        boolean requiresObsidian;
        EndCrystalEntity targetCrystal;

        ActionCandidate(BlockPos blockPos, Direction face, Vec3d explosionPos, float efficiency, boolean requiresObsidian) {
            this.blockPos = blockPos;
            this.face = face;
            this.explosionPos = explosionPos;
            this.efficiency = efficiency;
            this.requiresObsidian = requiresObsidian;
            this.type = requiresObsidian ? ActionType.PLACING_OBSIDIAN : ActionType.PLACING_CRYSTAL;
        }
    }

    // ---- Shared silent rotation & state --------------------------------------------------------------
    private Rotation sent;
    private float managedYaw, managedPitch;
    private boolean managingRotation;
    private int returnTicks;
    private int pendingRemoveEntityId = -1;

    // ---- Auto Mode state (Vape V4 CrystalAuraPlacementSubModule) -------------------------------------
    private LivingEntity target;
    private LivingEntity lastTarget;
    private long lastTargetTimeMs;
    private ActionCandidate currentAction;
    private boolean placementSent;
    private boolean attacked, attackedLastTick;
    private int crystalSlot = -1;
    private int previousSlot = -1;
    private long autoDelayStartMs;
    private long autoDelayTargetMs;
    private String statusLabel;

    // ---- Manual Mode state (Vape V4 CrystalAuraTargetSubModule) --------------------------------------
    private ManualState manualState = ManualState.IDLE;
    private BlockPos manualObsidian;
    private BlockPos manualObsidianSupport;
    private Direction manualObsidianFace;
    private EndCrystalEntity manualCrystal;
    private int manualCrystalSlot = -1;
    private int manualObsidianSlot = -1;
    private int manualSavedSlot = -1;
    private long manualDelayStartMs;
    private long manualDelayTargetMs;

    private static final long TARGET_MEMORY_MS = 1200L;
    private static final float BACK_LIMIT = 175.0F;
    private static final double COLLISION_MARGIN = 0.1;

    private static final int COLOR_OBSIDIAN = 0x450055FF;
    private static final int COLOR_PLACE    = 0x4500FFFF;
    private static final int COLOR_ATTACK   = 0x45FF0028;

    public CrystalAura() {
        super(NAME);
        instance = this;
    }

    /** Higher rotation priority than SilentAura (mirrors Vape V4 priority 6 vs 5). */
    public static boolean isControllingRotation() {
        return instance != null && instance.isEnabled() && instance.managingRotation;
    }

    /** Dynamic setting visibility in KOTH's GUIs (mirrors Vape V4 Auto / Manual sub-modules). */
    public static boolean showsSetting(String label) {
        String mode = KothRuntimeModules.choice(NAME, "Mode", "Auto");
        boolean isAuto = "Auto".equals(mode);
        String opt = KothRuntimeModules.choice(NAME, "Optimization", "None");
        boolean showTarget = KothRuntimeModules.flag(NAME, "Show Target", false);
        return switch (label) {
            case "Mode", "Aim Speed", "Anti Suicide", "Max Self Damage", "Delay", "Optimization" -> true;
            case "Target Mode", "Range", "Max Angle", "Min Efficiency", "Auto Obsidian",
                 "Predict Attack Velocity", "Center Screen", "Show Target",
                 "Players Only", "Invisibles" -> isAuto;
            case "Rapid Min Efficiency" -> isAuto && "Rapid fire".equals(opt);
            case "Target Color", "Attack Color" -> isAuto && showTarget;
            case "Place Obsidian", "Show Target Block" -> !isAuto;
            default -> true;
        };
    }

    // ---- Lifecycle -----------------------------------------------------------------------------------
    @Override public void onEnable() { resetAll(); sent = null; }
    @Override public void onDisable() { restoreSlot(); resetAll(); }
    @Override public void onJoin() { resetAll(); sent = null; }

    private void resetAll() {
        target = null;
        lastTarget = null;
        lastTargetTimeMs = 0L;
        currentAction = null;
        placementSent = false;
        attacked = attackedLastTick = false;
        crystalSlot = -1;
        previousSlot = -1;
        statusLabel = null;
        pendingRemoveEntityId = -1;
        autoDelayStartMs = 0L;
        autoDelayTargetMs = 0L;

        manualState = ManualState.IDLE;
        manualObsidian = null;
        manualObsidianSupport = null;
        manualObsidianFace = null;
        manualCrystal = null;
        manualCrystalSlot = -1;
        manualObsidianSlot = -1;
        manualSavedSlot = -1;
        manualDelayStartMs = 0L;
        manualDelayTargetMs = 0L;

        managingRotation = false;
        returnTicks = 0;
        Flags.obbyCrystalBusy = false;
        if (!EngineRotations.available()) Rotations.clear();
    }

    private void restoreSlot() {
        if (!inGame()) { previousSlot = -1; manualSavedSlot = -1; return; }
        if (previousSlot != -1) {
            Inv.select(previousSlot);
            previousSlot = -1;
        }
        if (manualSavedSlot != -1) {
            Inv.select(manualSavedSlot);
            manualSavedSlot = -1;
        }
    }

    // ---- Prevent vanilla right-click conflict during Manual mode -------------------------------------
    @Override
    public boolean onUseKey() {
        if (!inGame() || mc.currentScreen != null) return false;
        if (is("Mode", "Manual") && manualState != ManualState.IDLE) {
            return true;
        }
        return false;
    }

    // ---- Track attacks & block placements (Vape V4 onPacketSend) -------------------------------------
    @Override
    public boolean onAttackEntity(Entity entity) {
        if (!inGame() || entity == null) return false;
        if (is("Mode", "Auto")) {
            if (bool("Predict Attack Velocity") && entity instanceof LivingEntity living && living.hurtTime <= 13) {
                attacked = true;
            }
            if (currentAction != null && currentAction.type == ActionType.ATTACKING_CRYSTAL && entity instanceof EndCrystalEntity) {
                if (is("Optimization", "Predict") && !mc.isInSingleplayer()) {
                    pendingRemoveEntityId = entity.getId();
                }
                currentAction = null;
                placementSent = false;
            }
        } else {
            if (manualState == ManualState.BREAKING_CRYSTAL && entity instanceof EndCrystalEntity) {
                if (is("Optimization", "Predict") && !mc.isInSingleplayer()) {
                    pendingRemoveEntityId = entity.getId();
                }
                manualCrystal = null;
                manualState = ManualState.PLACING_CRYSTAL;
                resetManualDelay();
            }
        }
        return false;
    }

    @Override
    public boolean onPacketOut(Packet<?> packet) {
        if (packet instanceof PlayerMoveC2SPacket move && move.changesLook()) {
            sent = new Rotation(move.getYaw(0.0F), move.getPitch(0.0F));
        }
        if (packet instanceof PlayerInteractBlockC2SPacket && currentAction != null) {
            if (currentAction.type == ActionType.PLACING_OBSIDIAN || currentAction.type == ActionType.PLACING_CRYSTAL) {
                placementSent = true;
            }
        }
        return false;
    }

    // ---- Main Tick (Pre-tick + Post-tick transitions) ------------------------------------------------
    @Override
    public void onTickHead() {
        if (!inGame()) { resetAll(); return; }
        if (sent == null) {
            sent = new Rotation(mc.player.getYaw(), mc.player.getPitch());
            managedYaw = sent.yaw;
            managedPitch = sent.pitch;
        }

        // Execute Predict client-side entity pre-removal (Vape V4 onPostTick)
        if (pendingRemoveEntityId != -1) {
            Entity pending = mc.world.getEntityById(pendingRemoveEntityId);
            if (pending instanceof EndCrystalEntity && !pending.isRemoved()) {
                pending.remove(Entity.RemovalReason.KILLED);
                pending.setRemoved(Entity.RemovalReason.KILLED);
                pending.onRemoved();
            }
            pendingRemoveEntityId = -1;
        }

        if (mc.currentScreen != null || mc.player.isSpectator() || Port.enabled("Freecam")) {
            Flags.obbyCrystalBusy = false;
            if (is("Mode", "Auto")) resetAuto();
            else clearManual();
            return;
        }

        if (is("Mode", "Auto")) {
            if (manualState != ManualState.IDLE) clearManual();
            tickAuto();
        } else {
            if (currentAction != null || target != null) resetAuto();
            tickManual();
        }
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) return;
        if (is("Mode", "Auto")) {
            postTickAuto();
        } else {
            postTickManual();
        }
    }

    // ==================================================================================================
    // AUTO MODE (Vape V4 CrystalAuraPlacementSubModule)
    // ==================================================================================================
    private void resetAuto() {
        rememberTarget(target);
        target = null;
        currentAction = null;
        placementSent = false;
        attacked = attackedLastTick = false;
        autoDelayStartMs = 0L;
        Flags.obbyCrystalBusy = false;
        restoreSlot();
        if (managingRotation) handBackToCamera();
    }

    private void invalidateAutoAction() {
        currentAction = null;
        placementSent = false;
    }

    private void tickAuto() {
        if (attacked && attackedLastTick) attacked = false;
        attackedLastTick = attacked;

        crystalSlot = findCrystalSlot();
        if (crystalSlot == -1) {
            statusLabel = "no crystal";
            resetAuto();
            return;
        }

        validateExistingAutoAction();
        updateAutoTarget();
        if (target == null) {
            statusLabel = "no target";
            resetAuto();
            return;
        }

        if (currentAction == null && hasAutoDelayElapsed()) {
            currentAction = findBestAutoAction(4.0);
            if (currentAction == null) {
                resetAuto();
                if (statusLabel == null) statusLabel = "no candidate";
                return;
            }
            statusLabel = null;
            if (currentAction.type != ActionType.ATTACKING_CRYSTAL) {
                currentAction.type = currentAction.requiresObsidian ? ActionType.PLACING_OBSIDIAN : ActionType.PLACING_CRYSTAL;
            }
        }

        if (currentAction != null) {
            Flags.obbyCrystalBusy = true;
            int neededSlot;
            if (currentAction.type == ActionType.PLACING_OBSIDIAN) {
                neededSlot = findObsidianSlot();
                if (neededSlot == -1) {
                    statusLabel = "no obby";
                    invalidateAutoAction();
                    return;
                }
            } else {
                neededSlot = crystalSlot;
            }

            if (Inv.selected() != neededSlot) {
                if (previousSlot == -1) previousSlot = Inv.selected();
                if (!Inv.select(neededSlot)) return;
            }

            aimAtAutoAction();
            executeAutoAction();
        } else {
            Flags.obbyCrystalBusy = false;
            if (managingRotation) handBackToCamera();
        }
    }

    private void postTickAuto() {
        if (currentAction == null) return;
        if (!placementSent) return;

        if (currentAction.type == ActionType.PLACING_OBSIDIAN) {
            BlockPos placedPos = currentAction.blockPos.offset(currentAction.face);
            BlockState st = mc.world.getBlockState(placedPos);
            if (isCrystalBaseBlock(st)) {
                currentAction.type = ActionType.PLACING_CRYSTAL;
                currentAction.blockPos = placedPos;
                currentAction.face = Direction.UP;
                currentAction.requiresObsidian = false;
                placementSent = false;
            } else {
                invalidateAutoAction();
            }
        } else if (currentAction.type == ActionType.PLACING_CRYSTAL) {
            EndCrystalEntity crystal = findCrystalAbove(currentAction.blockPos);
            if (crystal != null) {
                currentAction.type = ActionType.ATTACKING_CRYSTAL;
                currentAction.targetCrystal = crystal;
                placementSent = false;
            } else {
                Vec3d eyes = mc.player.getEyePos();
                Vec3d inter = interactionPoint(currentAction.blockPos, currentAction.face);
                if (eyes.distanceTo(inter) > 3.5) {
                    double curDist = horizontalDist(mc.player.getX(), mc.player.getZ(), inter.x, inter.z);
                    double prevDist = horizontalDist(mc.player.lastX, mc.player.lastZ, inter.x, inter.z);
                    if (curDist > prevDist) {
                        invalidateAutoAction();
                    }
                }
            }
        }
    }

    private void validateExistingAutoAction() {
        if (currentAction == null) return;
        Vec3d eyes = mc.player.getEyePos();
        if (currentAction.type == ActionType.PLACING_CRYSTAL) {
            EndCrystalEntity existing = findCrystalAbove(currentAction.blockPos);
            if (existing != null) {
                currentAction.type = ActionType.ATTACKING_CRYSTAL;
                currentAction.targetCrystal = existing;
            }
        }
        if (currentAction.type == ActionType.PLACING_OBSIDIAN || currentAction.type == ActionType.PLACING_CRYSTAL) {
            if (findBestPlacementHitPoint(eyes, currentAction.blockPos, currentAction.face, 4.5) == null) {
                statusLabel = "out range";
                invalidateAutoAction();
                return;
            }
        }
        if (currentAction != null && currentAction.type == ActionType.ATTACKING_CRYSTAL) {
            EndCrystalEntity crystal = currentAction.targetCrystal;
            if (crystal == null || crystal.isRemoved() || !crystal.isAlive()) {
                invalidateAutoAction();
                return;
            }
            Vec3d nearest = closestPointOnBox(eyes, crystal.getBoundingBox());
            if (eyes.distanceTo(nearest) > 3.5) {
                statusLabel = "out range";
                invalidateAutoAction();
                return;
            }
        }
        if (currentAction != null && currentAction.type == ActionType.PLACING_CRYSTAL
            && !isCrystalBaseBlock(mc.world.getBlockState(currentAction.blockPos))) {
            statusLabel = "no place";
            invalidateAutoAction();
        }
    }

    private void executeAutoAction() {
        if (currentAction == null || !managingRotation) return;
        Vec3d eyes = mc.player.getEyePos();
        Vec3d inter = interactionPoint(currentAction.blockPos, currentAction.face);
        if (eyes.distanceTo(inter) > 4.5) {
            invalidateAutoAction();
            return;
        }

        Rotation lookRot = sent != null ? sent : new Rotation(managedYaw, managedPitch);

        if (currentAction.type == ActionType.PLACING_OBSIDIAN) {
            BlockPos targetPos = currentAction.blockPos.offset(currentAction.face);
            Box placeBox = new Box(targetPos.getX(), targetPos.getY(), targetPos.getZ(),
                targetPos.getX() + 1.0, targetPos.getY() + 1.0, targetPos.getZ() + 1.0);
            if (hasBlockingEntities(placeBox)) {
                invalidateAutoAction();
                return;
            }
            BlockHitResult hit = raycastBlock(eyes, lookRot, 4.5);
            if (hit != null && hit.getType() == HitResult.Type.BLOCK
                && hit.getBlockPos().equals(currentAction.blockPos)
                && hit.getSide() == currentAction.face) {
                if (Inv.interactBlock(hit, Hand.MAIN_HAND)) {
                    placementSent = true;
                }
            }
        } else if (currentAction.type == ActionType.PLACING_CRYSTAL) {
            EndCrystalEntity existing = findCrystalAbove(currentAction.blockPos);
            if (existing != null) {
                currentAction.type = ActionType.ATTACKING_CRYSTAL;
                currentAction.targetCrystal = existing;
            } else {
                BlockHitResult hit = raycastBlock(eyes, lookRot, 4.5);
                if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(currentAction.blockPos)) {
                    if (Inv.interactBlock(hit, Hand.MAIN_HAND)) {
                        placementSent = true;
                    }
                }
            }
        }

        if (currentAction != null && currentAction.type == ActionType.ATTACKING_CRYSTAL) {
            if (target == null || !target.isAlive() || target.getHealth() <= 0.0F) {
                invalidateAutoAction();
                return;
            }
            EndCrystalEntity crystal = currentAction.targetCrystal;
            if (crystal == null || !crystal.isAlive()) {
                crystal = findCrystalAbove(currentAction.blockPos);
                currentAction.targetCrystal = crystal;
            }
            if (crystal == null || !crystal.isAlive()) {
                invalidateAutoAction();
                return;
            }
            Vec3d look = direction(lookRot.yaw, lookRot.pitch);
            if (hitsBox(eyes, look, crystal.getBoundingBox().expand(0.05), 3.5)) {
                boolean rapidFire = is("Optimization", "Rapid fire")
                    && currentAction.efficiency >= (num("Rapid Min Efficiency") / 100.0F);
                Inv.attack(crystal);
                if (is("Optimization", "Predict") && !mc.isInSingleplayer()) {
                    pendingRemoveEntityId = crystal.getId();
                }
                if (rapidFire && isCrystalBaseBlock(mc.world.getBlockState(currentAction.blockPos))) {
                    BlockHitResult replaceHit = new BlockHitResult(
                        interactionPoint(currentAction.blockPos, currentAction.face),
                        currentAction.face, currentAction.blockPos, false);
                    Inv.interactBlock(replaceHit, Hand.MAIN_HAND);
                }
                resetAutoDelay();
                invalidateAutoAction();
            }
        }
    }

    private void aimAtAutoAction() {
        if (currentAction == null) return;
        Vec3d eyes = mc.player.getEyePos();
        Vec3d aimTarget;
        if (currentAction.type == ActionType.ATTACKING_CRYSTAL && currentAction.targetCrystal != null && currentAction.targetCrystal.isAlive()) {
            aimTarget = closestPointOnBox(eyes, currentAction.targetCrystal.getBoundingBox().contract(0.05));
        } else {
            Vec3d hitPt = findBestPlacementHitPoint(eyes, currentAction.blockPos, currentAction.face, 4.5);
            aimTarget = hitPt != null ? hitPt : interactionPoint(currentAction.blockPos, currentAction.face);
        }
        rotateSilentlyTowards(eyes, aimTarget);
    }

    private ActionCandidate findBestAutoAction(double searchRange) {
        int obbySlot = findObsidianSlot();
        int playerY = MathHelper.floor(mc.player.getY());
        ActionCandidate lvl0 = findActionAtYLevel(searchRange, playerY, obbySlot);
        if (lvl0 != null) return lvl0;
        String st0 = statusLabel;
        ActionCandidate lvl1 = findActionAtYLevel(searchRange, playerY + 1, obbySlot);
        if (lvl1 != null) return lvl1;
        if (statusPriority(st0) > statusPriority(statusLabel)) statusLabel = st0;
        return null;
    }

    private ActionCandidate findActionAtYLevel(double searchRange, int searchY, int obbySlot) {
        if (target == null) { statusLabel = null; return null; }

        Vec3d eyes = mc.player.getEyePos();
        int px = MathHelper.floor(mc.player.getX());
        int pz = MathHelper.floor(mc.player.getZ());
        double playerX = mc.player.getX(), playerZ = mc.player.getZ();
        double targetOffX = target.getX() - playerX, targetOffZ = target.getZ() - playerZ;
        boolean targetIsClose = mc.player.distanceTo(target) <= 1.75;

        double minEff = num("Min Efficiency") / 100.0;
        boolean autoObby = bool("Auto Obsidian") && obbySlot != -1;
        int radius = (int) Math.ceil(searchRange);

        // Precompute predicted target offset (Vape V4 CrystalAuraSearchContext: 3 ticks + attack knockback)
        Vec3d dmgOffset = predictTargetOffset(false);
        Vec3d colOffset = predictTargetOffset(true);

        ActionCandidate bestDirect = null;
        ActionCandidate bestObby = null;
        float bestDirectEff = 0.0F;
        float bestObbyEff = 0.0F;
        boolean foundBase = false;
        boolean sawLowEff = false, sawBlocked = false, sawOutRange = false, sawNoPlace = false;

        for (int pass = 0; pass < 2; pass++) {
            for (int x = px - radius; x <= px + radius; x++) {
                for (int z = pz - radius; z <= pz + radius; z++) {
                    if (x == px && z == pz) continue;
                    if (!targetIsClose) {
                        double dot = targetOffX * (x - playerX) + targetOffZ * (z - playerZ);
                        if (pass == 0 ? dot < 0.0 : dot >= 0.0) continue;
                    }

                    // 1) Check existing End Crystal above (x, searchY, z)
                    Box crystalSearch = new Box(x - COLLISION_MARGIN, searchY + 1.0, z - COLLISION_MARGIN,
                        x + 1.0 + COLLISION_MARGIN, searchY + 3.0, z + 1.0 + COLLISION_MARGIN);
                    for (EndCrystalEntity crystal : mc.world.getEntitiesByClass(EndCrystalEntity.class, crystalSearch, EndCrystalEntity::isAlive)) {
                        Vec3d cPos = crystal.getEntityPos();
                        if (eyes.distanceTo(cPos) > 4.0) continue;
                        if (crystal.getX() < x || crystal.getX() > x + 1.0 || crystal.getZ() < z || crystal.getZ() > z + 1.0) continue;
                        double selfDmg = Damage.explosion(mc.player, cPos, 6.0);
                        if (mc.player.isBlocking() && selfDmg > 0.0) {
                            statusLabel = "blocking";
                            return null;
                        }
                        if (isSafeSelfDamage(selfDmg)) {
                            Vec3d nearest = closestPointOnBox(eyes, crystal.getBoundingBox().contract(0.01, 0.0, 0.01));
                            if (eyes.distanceTo(nearest) <= 3.5 && canRaySeePoint(eyes, nearest)) {
                                float eff = computeDamageEfficiency(cPos, null, dmgOffset);
                                ActionCandidate cand = new ActionCandidate(new BlockPos(x, searchY, z), Direction.UP, cPos, eff, false);
                                cand.type = ActionType.ATTACKING_CRYSTAL;
                                cand.targetCrystal = crystal;
                                return cand;
                            } else {
                                sawOutRange = true;
                            }
                        }
                    }

                    // 2) Evaluate crystal placement on existing obsidian/bedrock or virtual Auto Obsidian
                    BlockPos pos = new BlockPos(x, searchY, z);
                    BlockState state = mc.world.getBlockState(pos);
                    boolean hasBase = isCrystalBaseBlock(state);
                    if (hasBase) foundBase = true;

                    if (!mc.world.getBlockState(pos.up()).isReplaceable() || !mc.world.getBlockState(pos.up(2)).isReplaceable()) {
                        sawBlocked = true;
                        continue;
                    }

                    boolean needsObby = autoObby && state.isReplaceable();
                    if (!hasBase && !needsObby) continue;

                    if (hasBase) {
                        Vec3d explosionPos = new Vec3d(x + 0.5, searchY + 1.0, z + 0.5);
                        if (eyes.distanceTo(explosionPos) > 4.5) { sawOutRange = true; continue; }
                        float eff = computeDamageEfficiency(explosionPos, null, dmgOffset);
                        if (eff > 0.0F && eff < minEff) sawLowEff = true;
                        if (eff < minEff || eff <= bestDirectEff) continue;

                        double selfDmg = Damage.explosion(mc.player, explosionPos, 6.0);
                        if (mc.player.isBlocking() && selfDmg > 0.0) { statusLabel = "blocking"; return null; }
                        if (!isSafeSelfDamage(selfDmg)) continue;

                        Box space = new Box(x - COLLISION_MARGIN, searchY + 1.0, z - COLLISION_MARGIN,
                            x + 1.0 + COLLISION_MARGIN, searchY + 2.0, z + 1.0 + COLLISION_MARGIN);
                        if (hasBlockingEntities(space)) { sawBlocked = true; continue; }

                        Direction face = findVisibleCrystalFace(eyes, pos, searchRange);
                        if (face == null) { sawOutRange = true; continue; }

                        bestDirectEff = eff;
                        bestDirect = new ActionCandidate(pos, face, explosionPos, eff, false);
                    } else {
                        // Auto Obsidian placement on support block below (x, searchY - 1, z)
                        BlockPos supportPos = pos.down();
                        BlockState supportState = mc.world.getBlockState(supportPos);
                        if (supportState.isReplaceable() || supportState.getCollisionShape(mc.world, supportPos).isEmpty()) {
                            sawNoPlace = true;
                            continue;
                        }
                        Vec3d explosionPos = new Vec3d(x + 0.5, searchY + 1.0, z + 0.5);
                        if (eyes.distanceTo(explosionPos) > 4.5) { sawOutRange = true; continue; }

                        Box space = new Box(x - COLLISION_MARGIN, searchY + 1.0, z - COLLISION_MARGIN,
                            x + 1.0 + COLLISION_MARGIN, searchY + 2.0, z + 1.0 + COLLISION_MARGIN);
                        if (hasBlockingEntities(space) || wouldTargetIntersect(pos, colOffset)) {
                            sawBlocked = true;
                            continue;
                        }

                        float eff = computeDamageEfficiency(explosionPos, pos, dmgOffset);
                        if (eff > 0.0F && eff < minEff) sawLowEff = true;
                        if (eff < minEff || eff <= bestObbyEff) continue;

                        double selfDmg = Damage.explosion(mc.player, explosionPos, 6.0, null, pos, Blocks.OBSIDIAN.getDefaultState(), false);
                        if (mc.player.isBlocking() && selfDmg > 0.0) { statusLabel = "blocking"; return null; }
                        if (!isSafeSelfDamage(selfDmg)) continue;

                        Vec3d supportHit = findBestPlacementHitPoint(eyes, supportPos, Direction.UP, searchRange);
                        if (supportHit == null) { sawOutRange = true; continue; }

                        bestObbyEff = eff;
                        bestObby = new ActionCandidate(supportPos, Direction.UP, explosionPos, eff, true);
                    }
                }
            }
            if (bestDirect != null || bestObby != null || (pass == 0 && targetIsClose)) break;
        }

        ActionCandidate result = bestDirect != null ? bestDirect : bestObby;
        if (result == null) {
            if (sawLowEff) statusLabel = "low eff";
            else if (sawBlocked) statusLabel = "blocked";
            else if (sawOutRange) statusLabel = "out range";
            else if (sawNoPlace) statusLabel = bool("Auto Obsidian") && obbySlot == -1 ? "no obsidian" : "no place";
            else if (!bool("Auto Obsidian") && !foundBase) statusLabel = "no placement block";
            else statusLabel = "no candidate";
        } else {
            statusLabel = null;
        }
        return result;
    }

    private void updateAutoTarget() {
        List<LivingEntity> candidates = new ArrayList<>();
        double maxRange = num("Range");
        float halfAngle = num("Max Angle") / 2.0F;
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof LivingEntity living)) continue;
            if (living == mc.player || !living.isAlive() || living.getHealth() <= 0.0F) continue;
            if (living.equals(mc.player.getVehicle())) continue;
            if (living.isInvisible() && !bool("Invisibles")) continue;
            if (bool("Players Only") && !Targets.playerLike(living)) continue;
            if (!Targets.valid(living)) continue;
            if (living instanceof PlayerEntity && Targets.friend(living)) continue;
            if (mc.player.distanceTo(living) > maxRange) continue;
            if (cameraAngleTo(living) > halfAngle) continue;
            candidates.add(living);
        }
        if (candidates.isEmpty()) {
            target = null;
            return;
        }
        Comparator<LivingEntity> cmp = switch (mode("Target Mode")) {
            case "Yaw" -> Comparator.comparingDouble(this::cameraAngleTo);
            case "Armor" -> Comparator.comparingDouble(this::armorScore);
            case "Health" -> Comparator.comparingDouble(e -> e.getHealth() + e.getAbsorptionAmount());
            default -> Comparator.comparingDouble(e -> mc.player.distanceTo(e));
        };
        candidates.sort(cmp);
        target = candidates.get(0);
        rememberTarget(target);
    }

    private void rememberTarget(LivingEntity t) {
        if (t != null && t.isAlive()) {
            lastTarget = t;
            lastTargetTimeMs = System.currentTimeMillis();
        }
    }

    private LivingEntity getActiveDisplayTarget() {
        if (target != null && target.isAlive()) {
            rememberTarget(target);
            return target;
        }
        if (lastTarget != null && lastTarget.isAlive() && System.currentTimeMillis() - lastTargetTimeMs <= TARGET_MEMORY_MS) {
            return lastTarget;
        }
        lastTarget = null;
        return null;
    }

    private boolean hasAutoDelayElapsed() {
        Range r = range("Delay");
        if (r.high() <= 0.0F) return true;
        long now = System.currentTimeMillis();
        if (autoDelayStartMs == 0L) {
            autoDelayStartMs = now;
            autoDelayTargetMs = (long) sampleRange("Delay");
        }
        return now - autoDelayStartMs >= autoDelayTargetMs;
    }

    private void resetAutoDelay() {
        autoDelayStartMs = System.currentTimeMillis();
        autoDelayTargetMs = (long) sampleRange("Delay");
    }

    // ==================================================================================================
    // MANUAL MODE (Vape V4 CrystalAuraTargetSubModule)
    // ==================================================================================================
    private void clearManual() {
        manualState = ManualState.IDLE;
        manualObsidian = null;
        manualObsidianSupport = null;
        manualObsidianFace = null;
        manualCrystal = null;
        manualCrystalSlot = -1;
        manualObsidianSlot = -1;
        Flags.obbyCrystalBusy = false;
        restoreSlot();
        if (managingRotation) handBackToCamera();
    }

    private void resetManualDelay() {
        manualDelayStartMs = System.currentTimeMillis();
        manualDelayTargetMs = (long) sampleRange("Delay");
    }

    private boolean hasManualDelayElapsed() {
        Range r = range("Delay");
        if (r.high() <= 0.0F) return true;
        long now = System.currentTimeMillis();
        if (manualDelayStartMs == 0L) {
            resetManualDelay();
            return true;
        }
        return now - manualDelayStartMs >= manualDelayTargetMs;
    }

    private void tickManual() {
        if (!Keys.physical(mc.options.useKey)) {
            if (manualState != ManualState.IDLE || manualObsidian != null || managingRotation) {
                clearManual();
            }
            return;
        }
        boolean holdingCrystal = mc.player.getMainHandStack().getItem() == Items.END_CRYSTAL;
        if (!holdingCrystal && manualState != ManualState.PLACING_OBSIDIAN) {
            if (manualState != ManualState.IDLE || manualObsidian != null) clearManual();
            return;
        }

        BlockHitResult screenHit = raycastScreenCenter(5.0);
        if (manualState == ManualState.IDLE) {
            if (!acquireManualTarget(screenHit)) return;
        }

        if (manualObsidian != null && manualState != ManualState.PLACING_OBSIDIAN
            && !isCrystalBaseBlock(mc.world.getBlockState(manualObsidian))) {
            clearManual();
            return;
        }

        switchManualTargetIfHovered(screenHit);
        if (manualState != ManualState.PLACING_OBSIDIAN && mc.player.getMainHandStack().getItem() != Items.END_CRYSTAL) {
            clearManual();
            return;
        }
        if (manualState != ManualState.PLACING_OBSIDIAN) {
            manualCrystalSlot = Inv.selected();
        }

        Flags.obbyCrystalBusy = true;
        aimManual();

        switch (manualState) {
            case PLACING_OBSIDIAN -> handleManualPlacingObsidian();
            case PLACING_CRYSTAL  -> handleManualPlacingCrystal();
            case BREAKING_CRYSTAL -> handleManualBreakingCrystal();
            default -> {}
        }
    }

    private void postTickManual() {
        if (manualState != ManualState.IDLE && manualObsidian != null) {
            aimManual();
        }
    }

    private boolean acquireManualTarget(BlockHitResult hit) {
        if (hit == null || hit.getType() != HitResult.Type.BLOCK) return false;
        BlockPos pos = hit.getBlockPos();
        if (isCrystalBaseBlock(mc.world.getBlockState(pos))) {
            manualCrystalSlot = Inv.selected();
            manualObsidian = pos;
            EndCrystalEntity existing = findCrystalAbove(pos);
            if (existing != null) {
                manualCrystal = existing;
                manualState = ManualState.BREAKING_CRYSTAL;
            } else {
                if (!canPlaceCrystalAbove(pos)) { manualObsidian = null; return false; }
                manualState = ManualState.PLACING_CRYSTAL;
            }
            return true;
        }
        if (!bool("Place Obsidian")) return false;
        int obbySlot = findObsidianSlot();
        if (obbySlot == -1 || mc.world.getBlockState(pos).isReplaceable()) return false;
        BlockPos placePos = pos.offset(hit.getSide());
        if (!hasObsidianAndCrystalSpace(placePos)) return false;
        manualCrystalSlot = Inv.selected();
        manualObsidianSlot = obbySlot;
        manualObsidianSupport = pos;
        manualObsidianFace = hit.getSide();
        manualObsidian = placePos;
        manualState = ManualState.PLACING_OBSIDIAN;
        return true;
    }

    private void switchManualTargetIfHovered(BlockHitResult hit) {
        if (!bool("Place Obsidian") || hit == null || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos hovered = hit.getBlockPos();
        if (hovered.equals(manualObsidian) || (manualState == ManualState.PLACING_OBSIDIAN && hovered.equals(manualObsidianSupport))) {
            return;
        }
        int savedCrystalSlot = manualCrystalSlot;
        if (isCrystalBaseBlock(mc.world.getBlockState(hovered))) {
            EndCrystalEntity existing = findCrystalAbove(hovered);
            if (existing != null || canPlaceCrystalAbove(hovered)) {
                manualObsidianSupport = null;
                manualObsidianFace = null;
                manualCrystal = existing;
                manualCrystalSlot = savedCrystalSlot;
                manualObsidian = hovered;
                manualState = existing != null ? ManualState.BREAKING_CRYSTAL : ManualState.PLACING_CRYSTAL;
            }
        } else {
            int obbySlot = findObsidianSlot();
            if (obbySlot != -1 && !mc.world.getBlockState(hovered).isReplaceable()) {
                BlockPos placePos = hovered.offset(hit.getSide());
                if (hasObsidianAndCrystalSpace(placePos)) {
                    manualCrystal = null;
                    manualCrystalSlot = savedCrystalSlot;
                    manualObsidianSlot = obbySlot;
                    manualObsidianSupport = hovered;
                    manualObsidianFace = hit.getSide();
                    manualObsidian = placePos;
                    manualState = ManualState.PLACING_OBSIDIAN;
                }
            }
        }
    }

    private void aimManual() {
        if (manualObsidian == null) return;
        Vec3d eyes = mc.player.getEyePos();
        Vec3d targetPt;
        if (manualState == ManualState.BREAKING_CRYSTAL && manualCrystal != null && manualCrystal.isAlive()) {
            targetPt = closestPointOnBox(eyes, manualCrystal.getBoundingBox());
        } else if (manualState == ManualState.BREAKING_CRYSTAL) {
            targetPt = new Vec3d(manualObsidian.getX() + 0.5, manualObsidian.getY() + 1.0, manualObsidian.getZ() + 0.5);
        } else if (manualState == ManualState.PLACING_CRYSTAL) {
            Direction face = findVisibleCrystalFace(eyes, manualObsidian, 5.0);
            Vec3d best = face != null ? findBestPlacementHitPoint(eyes, manualObsidian, face, 5.0) : null;
            targetPt = best != null ? best : new Vec3d(manualObsidian.getX() + 0.5, manualObsidian.getY() + 1.0, manualObsidian.getZ() + 0.5);
        } else if (manualState == ManualState.PLACING_OBSIDIAN && manualObsidianSupport != null && manualObsidianFace != null) {
            Vec3d best = findBestPlacementHitPoint(eyes, manualObsidianSupport, manualObsidianFace, 5.0);
            targetPt = best != null ? best : interactionPoint(manualObsidianSupport, manualObsidianFace);
        } else {
            return;
        }
        rotateSilentlyTowards(eyes, targetPt);
    }

    private void handleManualPlacingObsidian() {
        if (manualObsidianSupport == null || manualObsidianFace == null || manualObsidian == null) { clearManual(); return; }
        if (manualObsidianSlot == -1 || mc.player.getInventory().getStack(manualObsidianSlot).getItem() != Items.OBSIDIAN) {
            manualObsidianSlot = findObsidianSlot();
            if (manualObsidianSlot == -1) { clearManual(); return; }
        }
        BlockState cur = mc.world.getBlockState(manualObsidian);
        if (!cur.isReplaceable()) {
            if (isCrystalBaseBlock(cur)) {
                manualObsidianSupport = null;
                manualObsidianFace = null;
                if (manualCrystalSlot != -1) Inv.select(manualCrystalSlot);
                manualState = ManualState.PLACING_CRYSTAL;
            } else {
                clearManual();
            }
            return;
        }
        if (Inv.selected() != manualObsidianSlot) {
            if (manualSavedSlot == -1) manualSavedSlot = Inv.selected();
            if (!Inv.select(manualObsidianSlot)) return;
        }
        Rotation lookRot = sent != null ? sent : new Rotation(managedYaw, managedPitch);
        BlockHitResult hit = raycastBlock(mc.player.getEyePos(), lookRot, 5.0);
        if (hit != null && hit.getType() == HitResult.Type.BLOCK
            && hit.getBlockPos().equals(manualObsidianSupport)
            && hit.getSide() == manualObsidianFace) {
            Inv.interactBlock(hit, Hand.MAIN_HAND);
        }
    }

    private void handleManualPlacingCrystal() {
        if (manualObsidian == null || !canPlaceCrystalAbove(manualObsidian)) { clearManual(); return; }
        if (!hasManualDelayElapsed()) return;
        EndCrystalEntity existing = findCrystalAbove(manualObsidian);
        if (existing != null) {
            manualCrystal = existing;
            manualState = ManualState.BREAKING_CRYSTAL;
            return;
        }
        if (manualCrystalSlot != -1 && Inv.selected() != manualCrystalSlot) {
            if (manualSavedSlot == -1) manualSavedSlot = Inv.selected();
            if (!Inv.select(manualCrystalSlot)) return;
        }
        Rotation lookRot = sent != null ? sent : new Rotation(managedYaw, managedPitch);
        BlockHitResult hit = raycastBlock(mc.player.getEyePos(), lookRot, 5.0);
        if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(manualObsidian)) {
            if (Inv.interactBlock(hit, Hand.MAIN_HAND)) {
                manualState = ManualState.BREAKING_CRYSTAL;
            }
        }
    }

    private void handleManualBreakingCrystal() {
        if (manualCrystal == null || manualCrystal.isRemoved() || !manualCrystal.isAlive()) {
            manualCrystal = findCrystalAbove(manualObsidian);
            if (manualCrystal == null) {
                manualState = ManualState.PLACING_CRYSTAL;
                resetManualDelay();
                return;
            }
        }
        double selfDmg = Damage.explosion(mc.player, manualCrystal.getEntityPos(), 6.0);
        if (!isSafeSelfDamage(selfDmg)) {
            clearManual();
            return;
        }
        Rotation lookRot = sent != null ? sent : new Rotation(managedYaw, managedPitch);
        Vec3d eyes = mc.player.getEyePos();
        if (hitsBox(eyes, direction(lookRot.yaw, lookRot.pitch), manualCrystal.getBoundingBox().expand(0.05), 4.5)) {
            boolean rapidFire = is("Optimization", "Rapid fire");
            Inv.attack(manualCrystal);
            if (is("Optimization", "Predict") && !mc.isInSingleplayer()) {
                pendingRemoveEntityId = manualCrystal.getId();
            }
            if (rapidFire && manualObsidian != null && isCrystalBaseBlock(mc.world.getBlockState(manualObsidian))) {
                BlockHitResult replaceHit = new BlockHitResult(
                    new Vec3d(manualObsidian.getX() + 0.5, manualObsidian.getY() + 1.0, manualObsidian.getZ() + 0.5),
                    Direction.UP, manualObsidian, false);
                Inv.interactBlock(replaceHit, Hand.MAIN_HAND);
            }
            manualCrystal = null;
            manualState = ManualState.PLACING_CRYSTAL;
            resetManualDelay();
        }
    }

    // ==================================================================================================
    // 3D VISUALS & HUD (Vape V4 onRender3D & Center Screen HUD)
    // ==================================================================================================
    @Override
    public void onRenderWorld(float tickDelta) {
        if (!inGame() || mc.currentScreen != null) return;
        if (is("Mode", "Auto")) {
            if (currentAction != null && currentAction.blockPos != null) {
                int col = switch (currentAction.type) {
                    case ATTACKING_CRYSTAL -> COLOR_ATTACK;
                    case PLACING_CRYSTAL   -> COLOR_PLACE;
                    case PLACING_OBSIDIAN  -> COLOR_OBSIDIAN;
                };
                Box b = new Box(currentAction.blockPos);
                Render3D.box(b, col, Render3D.alpha(col, 0.90F));
            }
            LivingEntity disp = getActiveDisplayTarget();
            if (bool("Show Target") && disp != null) {
                int col = (currentAction != null && currentAction.type == ActionType.ATTACKING_CRYSTAL)
                    ? color("Attack Color") : color("Target Color");
                double ix = MathHelper.lerp(tickDelta, disp.lastX, disp.getX());
                double iy = MathHelper.lerp(tickDelta, disp.lastY, disp.getY());
                double iz = MathHelper.lerp(tickDelta, disp.lastZ, disp.getZ());
                float radius = disp instanceof PlayerEntity ? 0.7F : Math.max(0.45F, disp.getWidth() * 0.75F);
                double wave = (Math.sin(System.currentTimeMillis() * 0.004) * 0.5 + 0.5) * disp.getHeight();
                Render3D.ring(new Vec3d(ix, iy + wave, iz), radius, Render3D.alpha(col, 0.35F), Render3D.alpha(col, 0.90F));
            }
        } else if (bool("Show Target Block") && manualState != ManualState.IDLE && manualObsidian != null && Keys.physical(mc.options.useKey)) {
            int col = computeManualBlockColor();
            Render3D.box(new Box(manualObsidian), col, Render3D.alpha(col, 0.90F));
        }
    }

    private int computeManualBlockColor() {
        if (manualObsidian == null) return COLOR_ATTACK;
        if (manualState == ManualState.PLACING_OBSIDIAN) return COLOR_OBSIDIAN;
        if (mc.player.getMainHandStack().getItem() != Items.END_CRYSTAL) return COLOR_ATTACK;
        if (!isCrystalBaseBlock(mc.world.getBlockState(manualObsidian))) return COLOR_ATTACK;
        if (manualState == ManualState.PLACING_CRYSTAL && !canPlaceCrystalAbove(manualObsidian)) return COLOR_ATTACK;
        Vec3d expPos = (manualState == ManualState.BREAKING_CRYSTAL && manualCrystal != null && manualCrystal.isAlive())
            ? manualCrystal.getEntityPos()
            : new Vec3d(manualObsidian.getX() + 0.5, manualObsidian.getY() + 1.0, manualObsidian.getZ() + 0.5);
        return isSafeSelfDamage(Damage.explosion(mc.player, expPos, 6.0)) ? COLOR_PLACE : COLOR_ATTACK;
    }

    @Override
    public void onRenderHud(DrawContext context, float tickDelta) {
        if (!inGame() || mc.currentScreen != null || !is("Mode", "Auto") || !bool("Center Screen")) return;
        int count = countCrystalsInHotbar();
        int countColor = count >= 32 ? 0xFF02BE3A : (count >= 16 ? 0xFFFFF912 : 0xFFFF1414);
        String text = String.valueOf(count);
        if (currentAction == null && statusLabel != null
            && ("no target".equals(statusLabel) || "no crystal".equals(statusLabel) || getActiveDisplayTarget() != null)) {
            text = text + " [" + statusLabel + "]";
        }
        String suffix = " (CrystalAura)";
        String full = text + suffix;
        int cx = mc.getWindow().getScaledWidth() / 2;
        int cy = mc.getWindow().getScaledHeight() / 2 + 16;
        int fullW = mc.textRenderer.getWidth(full);
        int textW = mc.textRenderer.getWidth(text);
        int startX = cx - fullW / 2;
        context.drawTextWithShadow(mc.textRenderer, text, startX, cy, countColor);
        context.drawTextWithShadow(mc.textRenderer, suffix, startX + textW, cy, currentAction != null ? 0xFFFFFFFF : 0xFFA8A8B8);
    }

    // ==================================================================================================
    // ROTATION, DAMAGE EFFICIENCY, PREDICTION & GEOMETRY HELPERS (Vape V4 faithful)
    // ==================================================================================================
    private void rotateSilentlyTowards(Vec3d eyes, Vec3d point) {
        if (!managingRotation) {
            managedYaw = sent != null ? sent.yaw : mc.player.getYaw();
            managedPitch = sent != null ? sent.pitch : mc.player.getPitch();
            managingRotation = true;
        }
        returnTicks = 40;

        Rotation desired = towards(eyes, point, new Rotation(managedYaw, managedPitch));
        float dy = MathHelper.wrapDegrees(desired.yaw - managedYaw);
        float dp = desired.pitch - managedPitch;
        float dist = (float) Math.sqrt(dy * dy + dp * dp);
        float maxStep = MathHelper.clamp(num("Aim Speed") * 9.0F, 8.0F, 90.0F);
        if (dist > maxStep && dist > 1.0E-4F) {
            float scale = maxStep / dist;
            dy *= scale;
            dp *= scale;
        }

        float cameraYaw = mc.player.getYaw();
        float offset = managedYaw - cameraYaw;
        if (Math.abs(offset) > 540.0F) offset = MathHelper.wrapDegrees(offset);
        float nextYaw = cameraYaw + MathHelper.clamp(offset + dy, -BACK_LIMIT, BACK_LIMIT);
        float nextPitch = MathHelper.clamp(managedPitch + dp, -90.0F, 90.0F);

        Rotation quantized = quantizeGcd(managedYaw, managedPitch, nextYaw, nextPitch);
        managedYaw = quantized.yaw;
        managedPitch = quantized.pitch;
        applySilentRotation(quantized);
    }

    private void handBackToCamera() {
        if (returnTicks <= 0) {
            managingRotation = false;
            if (!EngineRotations.available()) Rotations.clear();
            return;
        }
        Rotation cam = new Rotation(mc.player.getYaw(), mc.player.getPitch());
        if (--returnTicks == 0 || angle(new Rotation(managedYaw, managedPitch), cam) < 2.0F) {
            returnTicks = 0;
            managingRotation = false;
            if (!EngineRotations.available()) Rotations.clear();
            return;
        }
        float speed = Math.max(15.0F, num("Aim Speed") * 8.0F);
        float dy = MathHelper.clamp(MathHelper.wrapDegrees(cam.yaw - managedYaw), -speed, speed);
        float dp = MathHelper.clamp(cam.pitch - managedPitch, -speed * 0.8F, speed * 0.8F);
        Rotation next = quantizeGcd(managedYaw, managedPitch, managedYaw + dy, MathHelper.clamp(managedPitch + dp, -90.0F, 90.0F));
        managedYaw = next.yaw;
        managedPitch = next.pitch;
        applySilentRotation(next);
    }

    private void applySilentRotation(Rotation rot) {
        if (EngineRotations.available()) {
            EngineRotations.aim(rot.yaw, rot.pitch);
        } else {
            Rotations.set(rot);
        }
    }

    /** Vape V4 CrystalAuraSearchContext: 3-tick kinematic + attack-knockback prediction offset. */
    private Vec3d predictTargetOffset(boolean forCollision) {
        if (target == null || !(target instanceof PlayerEntity)) return Vec3d.ZERO;
        double vx = target.getX() - target.lastX;
        double vy = target.getY() - target.lastY;
        double vz = target.getZ() - target.lastZ;
        if (bool("Predict Attack Velocity") && attacked) {
            vy = target.isOnGround() ? Math.min(0.4, vy / 2.0 + 0.4) : 0.4;
            if (forCollision) {
                double dx = mc.player.getX() - target.getX();
                double dz = mc.player.getZ() - target.getZ();
                double hd = Math.sqrt(dx * dx + dz * dz);
                if (hd > 1.0E-4) {
                    vx = vx / 2.0 - (dx / hd) * 0.3;
                    vz = vz / 2.0 - (dz / hd) * 0.3;
                }
            }
        }
        double ox = 0.0, oy = 0.0, oz = 0.0;
        for (int t = 0; t < 3; t++) {
            ox += vx;
            oy += vy;
            oz += vz;
            vx *= 0.91;
            vz *= 0.91;
            vy = (vy - 0.08) * 0.98;
            if (target.isOnGround() && oy < 0.0) { oy = 0.0; vy = 0.0; }
        }
        return new Vec3d(ox, oy, oz);
    }

    /** Vape V4 normalized crystal damage efficiency (0.0..1.0) against the current target. */
    private float computeDamageEfficiency(Vec3d explosionPos, BlockPos virtualObsidian, Vec3d offset) {
        if (target == null) return -1.0F;
        double diameter = 12.0;
        Vec3d predictedPos = target.getEntityPos().add(offset);
        double normDist = predictedPos.distanceTo(explosionPos) / diameter;
        if (normDist > 1.0) return -1.0F;
        Box predictedBox = target.getBoundingBox().offset(offset);
        double exposure = virtualObsidian != null
            ? Damage.exposure(explosionPos, predictedBox, target, false, null, virtualObsidian, Blocks.OBSIDIAN.getDefaultState())
            : Damage.exposure(explosionPos, predictedBox, target, false, null, null, null);
        double impact = (1.0 - normDist) * exposure;
        double maxRaw = 7.0 * diameter + 1.0;
        double raw = (impact * impact + impact) / 2.0 * 7.0 * diameter + 1.0;
        return (float) MathHelper.clamp(raw / maxRaw, 0.0, 1.0);
    }

    private boolean isSafeSelfDamage(double selfDamage) {
        if (selfDamage <= 0.0) return true;
        float effHealth = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        if (bool("Anti Suicide") && effHealth <= selfDamage) return false;
        return selfDamage <= num("Max Self Damage");
    }

    private boolean wouldTargetIntersect(BlockPos basePos, Vec3d colOffset) {
        if (target == null) return false;
        Box crystalSpace = new Box(basePos.getX(), basePos.getY() + 1.0, basePos.getZ(),
            basePos.getX() + 1.0, basePos.getY() + 3.0, basePos.getZ() + 1.0);
        if (target.getBoundingBox().intersects(crystalSpace)) return true;
        return target.getBoundingBox().offset(colOffset).intersects(crystalSpace);
    }

    private static boolean hasBlockingEntities(Box box) {
        for (Entity e : mc.world.getOtherEntities(null, box, ent -> !(ent instanceof ItemEntity))) {
            if (!e.isRemoved()) return true;
        }
        return false;
    }

    private static boolean isCrystalBaseBlock(BlockState state) {
        return state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK);
    }

    private static boolean canPlaceCrystalAbove(BlockPos base) {
        if (!mc.world.getBlockState(base.up()).isReplaceable() || !mc.world.getBlockState(base.up(2)).isReplaceable()) {
            return false;
        }
        Box box = new Box(base.getX(), base.getY() + 1.0, base.getZ(),
            base.getX() + 1.0, base.getY() + 3.0, base.getZ() + 1.0);
        return !hasBlockingEntities(box);
    }

    private static boolean hasObsidianAndCrystalSpace(BlockPos pos) {
        return mc.world.getBlockState(pos).isReplaceable()
            && mc.world.getBlockState(pos.up()).isReplaceable()
            && mc.world.getBlockState(pos.up(2)).isReplaceable()
            && !hasBlockingEntities(new Box(pos));
    }

    private static EndCrystalEntity findCrystalAbove(BlockPos base) {
        if (base == null) return null;
        Box box = new Box(base.getX(), base.getY() + 1.0, base.getZ(),
            base.getX() + 1.0, base.getY() + 3.0, base.getZ() + 1.0);
        List<EndCrystalEntity> list = mc.world.getEntitiesByClass(EndCrystalEntity.class, box, EndCrystalEntity::isAlive);
        return list.isEmpty() ? null : list.get(0);
    }

    /** Vape V4 ClutchPlacementPathUtils.findBestPlacementHitPoint: multi-inset face-corner raycast. */
    private Vec3d findBestPlacementHitPoint(Vec3d eyes, BlockPos pos, Direction face, double maxReach) {
        Box b = new Box(pos).contract(0.002);
        double bestAng = Double.MAX_VALUE;
        Vec3d bestPt = null;
        Rotation curRot = new Rotation(managedYaw, managedPitch);
        int fx = face.getOffsetX(), fy = face.getOffsetY(), fz = face.getOffsetZ();

        for (int inset = 10; inset <= 90; inset += 20) {
            double s = inset / 100.0;
            double lo = 0.5 - 0.45 * s, hi = 0.5 + 0.45 * s;
            Vec3d[] pts = faceSamplePoints(b, face, lo, hi, fx, fy, fz);
            for (Vec3d pt : pts) {
                if (eyes.distanceTo(pt) > maxReach) continue;
                BlockHitResult trace = mc.world.raycast(new RaycastContext(eyes, pt,
                    RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
                if (trace.getType() == HitResult.Type.BLOCK && trace.getBlockPos().equals(pos) && trace.getSide() == face) {
                    float ang = angle(curRot, towards(eyes, pt, curRot));
                    if (ang < bestAng) {
                        bestAng = ang;
                        bestPt = pt;
                        if (ang < 1.5F) return pt;
                    }
                }
            }
        }
        return bestPt;
    }

    private static Vec3d[] faceSamplePoints(Box b, Direction face, double lo, double hi, int fx, int fy, int fz) {
        double x0 = b.minX + lo * b.getLengthX(), x1 = b.minX + hi * b.getLengthX();
        double y0 = b.minY + lo * b.getLengthY(), y1 = b.minY + hi * b.getLengthY();
        double z0 = b.minZ + lo * b.getLengthZ(), z1 = b.minZ + hi * b.getLengthZ();
        return switch (face) {
            case UP    -> new Vec3d[]{ new Vec3d(x0, b.maxY, z0), new Vec3d(x1, b.maxY, z0), new Vec3d(x1, b.maxY, z1), new Vec3d(x0, b.maxY, z1) };
            case DOWN  -> new Vec3d[]{ new Vec3d(x0, b.minY, z0), new Vec3d(x1, b.minY, z0), new Vec3d(x1, b.minY, z1), new Vec3d(x0, b.minY, z1) };
            case NORTH -> new Vec3d[]{ new Vec3d(x0, y0, b.minZ), new Vec3d(x1, y0, b.minZ), new Vec3d(x1, y1, b.minZ), new Vec3d(x0, y1, b.minZ) };
            case SOUTH -> new Vec3d[]{ new Vec3d(x0, y0, b.maxZ), new Vec3d(x1, y0, b.maxZ), new Vec3d(x1, y1, b.maxZ), new Vec3d(x0, y1, b.maxZ) };
            case WEST  -> new Vec3d[]{ new Vec3d(b.minX, y0, z0), new Vec3d(b.minX, y0, z1), new Vec3d(b.minX, y1, z1), new Vec3d(b.minX, y1, z0) };
            case EAST  -> new Vec3d[]{ new Vec3d(b.maxX, y0, z0), new Vec3d(b.maxX, y0, z1), new Vec3d(b.maxX, y1, z1), new Vec3d(b.maxX, y1, z0) };
        };
    }

    private Direction findVisibleCrystalFace(Vec3d eyes, BlockPos pos, double maxReach) {
        Direction[] order = { Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN };
        for (Direction d : order) {
            if (findBestPlacementHitPoint(eyes, pos, d, maxReach) != null) return d;
        }
        return null;
    }

    private static Vec3d interactionPoint(BlockPos pos, Direction face) {
        return switch (face) {
            case DOWN  -> new Vec3d(pos.getX() + 0.5, pos.getY(),        pos.getZ() + 0.5);
            case UP    -> new Vec3d(pos.getX() + 0.5, pos.getY() + 1.0,  pos.getZ() + 0.5);
            case NORTH -> new Vec3d(pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ());
            case SOUTH -> new Vec3d(pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 1.0);
            case WEST  -> new Vec3d(pos.getX(),       pos.getY() + 0.75, pos.getZ() + 0.5);
            case EAST  -> new Vec3d(pos.getX() + 1.0, pos.getY() + 0.75, pos.getZ() + 0.5);
        };
    }

    private static boolean canRaySeePoint(Vec3d eyes, Vec3d target) {
        BlockHitResult hit = mc.world.raycast(new RaycastContext(eyes, target,
            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS;
    }

    private static BlockHitResult raycastBlock(Vec3d eyes, Rotation rot, double reach) {
        Vec3d end = eyes.add(direction(rot.yaw, rot.pitch).multiply(reach));
        return mc.world.raycast(new RaycastContext(eyes, end,
            RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
    }

    private static BlockHitResult raycastScreenCenter(double reach) {
        Vec3d eyes = mc.player.getEyePos();
        Vec3d end = eyes.add(direction(mc.player.getYaw(), mc.player.getPitch()).multiply(reach));
        return mc.world.raycast(new RaycastContext(eyes, end,
            RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
    }

    private static int findCrystalSlot() {
        Integer slot = Inv.find(Items.END_CRYSTAL);
        return slot == null ? -1 : slot;
    }

    private static int findObsidianSlot() {
        Integer slot = Inv.find(Items.OBSIDIAN);
        return slot == null ? -1 : slot;
    }

    private static int countCrystalsInHotbar() {
        int count = 0;
        for (int i = 0; i < 9; i++) {
            ItemStack s = mc.player.getInventory().getStack(i);
            if (s.getItem() == Items.END_CRYSTAL) count += s.getCount();
        }
        return count;
    }

    private double cameraAngleTo(LivingEntity entity) {
        Vec3d eyes = mc.player.getEyePos();
        Rotation cam = new Rotation(mc.player.getYaw(), mc.player.getPitch());
        return angle(cam, towards(eyes, entity.getBoundingBox().getCenter(), cam));
    }

    private double armorScore(LivingEntity entity) {
        if (!(entity instanceof PlayerEntity player)) return mc.player.distanceTo(entity);
        double score = player.getArmor();
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack s = player.getEquippedStack(slot);
            if (!s.isEmpty()) score += Inv.level(s, Enchantments.PROTECTION) * 1.5;
        }
        return score;
    }

    private static int statusPriority(String status) {
        if (status == null) return 0;
        return switch (status) {
            case "low eff" -> 6;
            case "blocked", "out range", "no place" -> 5;
            case "no candidate" -> 4;
            case "no placement block" -> 3;
            case "no target" -> 2;
            default -> 1;
        };
    }

    private float sampleRange(String key) {
        Range r = range(key);
        float lo = r.low(), hi = r.high();
        if (hi <= lo) return lo;
        return lo + RANDOM.nextFloat() * (hi - lo);
    }

    private static Vec3d closestPointOnBox(Vec3d eyes, Box box) {
        return new Vec3d(
            MathHelper.clamp(eyes.x, box.minX, box.maxX),
            MathHelper.clamp(eyes.y, box.minY, box.maxY),
            MathHelper.clamp(eyes.z, box.minZ, box.maxZ)
        );
    }

    private static double horizontalDist(double x1, double z1, double x2, double z2) {
        double dx = x1 - x2, dz = z1 - z2;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static Rotation quantizeGcd(float fromYaw, float fromPitch, float toYaw, float toPitch) {
        double sens = mc.options.getMouseSensitivity().getValue();
        float f = (float) (sens * 0.6 + 0.2);
        float gcd = f * f * f * 8.0F * 0.15F;
        if (gcd < 1.0E-4F) return new Rotation(toYaw, MathHelper.clamp(toPitch, -90.0F, 90.0F));
        float qYaw = fromYaw + Math.round((toYaw - fromYaw) / gcd) * gcd;
        float qPitch = MathHelper.clamp(fromPitch + Math.round((toPitch - fromPitch) / gcd) * gcd, -90.0F, 90.0F);
        return new Rotation(qYaw, qPitch);
    }

    private static Vec3d direction(float yaw, float pitch) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        return new Vec3d(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
    }

    private static Rotation towards(Vec3d eyes, Vec3d point, Rotation near) {
        double dx = point.x - eyes.x, dy = point.y - eyes.y, dz = point.z - eyes.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        return new Rotation(near.yaw + MathHelper.wrapDegrees(yaw - near.yaw), MathHelper.clamp(pitch, -90.0F, 90.0F));
    }

    private static float angle(Rotation a, Rotation b) {
        float dy = MathHelper.wrapDegrees(b.yaw - a.yaw), dp = b.pitch - a.pitch;
        return (float) Math.sqrt(dy * dy + dp * dp);
    }

    private static boolean hitsBox(Vec3d eyes, Vec3d dir, Box box, double range) {
        return box.contains(eyes) || box.raycast(eyes, eyes.add(dir.multiply(range))).isPresent();
    }
}
