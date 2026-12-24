package dev.koth.module.combat;

import dev.koth.combat.Damage;
import dev.koth.combat.Flags;
import dev.koth.combat.Hotbar;
import dev.koth.combat.Inv;
import dev.koth.combat.Keys;
import dev.koth.combat.Loot;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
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
        /** What it does to the target against what it costs you; the best one wins. */
        double score;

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
    /** Your slot could not be given back yet, because a stronger module has the hotbar. */
    private boolean slotOwed;
    /** Since when, and for how long it is still given back: later the crystals in your hand are your own choice. */
    private int slotOwedAge;
    private static final int OWED_TICKS = 40;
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
    /** How far past the limit a target has to be before the look goes round to the other side. */
    private static final float BACK_SLACK = 15.0F;
    private static final double COLLISION_MARGIN = 0.1;

    /** Entity reach of survival players; a hit from farther away is a Reach flag. */
    private static final double HIT_REACH = 3.0;
    private static final double PLACE_REACH = 4.5;
    /** A spot is only taken when its crystal is clearly within reach: right at 3.0 the look ends just short of it. */
    private static final double SURE_REACH = 2.98;
    /** How much losing all of your health weighs against a perfect hit. */
    private static final double SELF_WEIGHT = 0.35;
    /** The same block again needs no turn: worth this much damage. */
    private static final double CHAIN_BONUS = 0.02;
    /** What a crystal that stands already, or a block for one, is worth more than a spot that needs obsidian first. */
    private static final double READY_CRYSTAL = 0.3, READY_BASE = 0.15;
    /** Ticks of protection left on the target from which that does not count, as nothing gets through before. */
    private static final int PROTECTED_TICKS = 3;
    /** What stands already is used when it does as much as the best spot, give or take this. */
    private static final double AS_GOOD = 0.01;
    /** How much more another spot has to do before the look leaves the one it is going to. */
    private static final double BETTER_SPOT = 0.08;
    /** A crystal that kills the target comes before anything else. */
    private static final double KILL_BONUS = 1.0;
    /** Ticks of looking straight at a crystal without a clear hit before it is let go, and for how long. */
    private static final int MAX_MISSES = 5, SKIP_TICKS = 20;
    /**
     * Crystals already hit, with the player's age then. The server has blown them up, but they stay visible here for a
     * round trip: they are neither hit again nor in the way of the next one.
     */
    private static final Map<Integer, Integer> hitCrystals = new HashMap<>();
    /** Player age when the current spot was first clicked: without a crystal after a round trip, another spot is looked for. */
    private int autoPlacedAge;
    /** Rapid fire: the block of the crystal hit last tick. The next one goes out at once, there unless another is better. */
    private BlockPos chainBlock;
    private int misses, missedCrystal = -1, skippedCrystal = -1, skippedAge;

    // ---- Auto Attack: a sword hit lifts the target, so the crystals go off under its feet ------------
    /** Auto Attack only lifts the target while the crystals reach less of it than this: above it, a hit costs more than it wins. */
    private static final float STRIKE_BELOW_EFFICIENCY = 0.5F;
    private static final boolean STRIKE_OPENS = true;
    /** Blocks per tick. One that runs jumps by itself, and is mostly off the ground by the time the hit arrives. */
    private static final double STRIKE_MAX_SPEED = 0.2;
    /** For how many ticks what the crystals reach is taken as known. */
    private static final int SPOT_MEMORY_TICKS = 10;
    /** Ticks the crystals wait for a hit that is due before it is given up, and how long until the next try. */
    private static final int MAX_STRIKE_TICKS = 5, STRIKE_RETRY_TICKS = 10;
    /** Without obsidian: how far from the target a block for a crystal is looked for, and for how many ticks the answer holds. */
    private static final int BASE_RANGE = 4, BASE_MEMORY_TICKS = 4;
    private LivingEntity baseTarget;
    private int baseAge = -1000;
    private boolean baseNear;
    /** A hit that is due this soon keeps Anchor Aura from starting an anchor first. */
    private static final int STRIKE_AHEAD_TICKS = 6;
    /**
     * Turns with Anchor Aura. After an anchor this module has the first number of ticks for itself, while it has a spot for
     * a crystal. When there is one but nothing goes off for the second number, it counts as having nothing.
     */
    private static final int LEAD_TICKS = 14, LEAD_WITHOUT_BLAST_TICKS = 40;
    /** Without a spot: how long an anchor is followed by none, and how long a gap between two crystals can take at most. */
    private static final int NO_SPOT_AFTER_ANCHOR_TICKS = 12, SPOT_GAP_TICKS = 8;
    /** How long a new target without a spot for a crystal is left to this module. */
    private static final int NEW_TARGET_TICKS = 6;
    /** How much more than a crystal an anchor has to do. It also takes about that much longer to go off. */
    private static final double ANCHOR_MARGIN = 1.1;
    /** What a crystal is worth against an anchor while it still has to be placed, or its obsidian too: the target moves on meanwhile. */
    private static final double OFFER_TO_PLACE = 0.9, OFFER_WITH_OBSIDIAN = 0.75;
    /** How much your own damage counts when an anchor and a crystal are compared. */
    public static final double TURN_SELF_WEIGHT = 0.6;
    /** What the best crystal was worth on that target, whether it finishes it, and when that was. */
    private double offerValue;
    private boolean offerKills;
    private int offerAge = -1000;
    /** Player age when a crystal was last on its way, since when that has been so, and when the last one was hit. */
    private int busyAge = -1000, busySince = -1000, lastBlastAge = -1000;
    /** Whom the crystals go for first, and since when. */
    private LivingEntity leadTarget;
    private int leadAge = -1000;
    private boolean hitLanded;
    private LivingEntity lifted;
    private double liftY;
    private int liftAge;
    private int strikeAge = -1000, strikeWait, strikeTicks;
    private boolean strikeAimed;
    /** What the best crystal reached of the target on the ground, when, and of whom. */
    private float spotEfficiency;
    private int spotAge = -1000;
    private LivingEntity spotTarget;
    /** Player age when the crystals last found no spot at all: the sword has the time for itself then. */
    private int noSpotAge = -1000;
    /** While updateOffer() looks for a spot: the target is about to be lifted. */
    private boolean expectLift;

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
            case "Auto Attack", "Loot Protect" -> isAuto;
            case "Attack Interval" -> isAuto && KothRuntimeModules.flag(NAME, "Auto Attack", false);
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
        chainBlock = null;
        misses = 0;
        skippedCrystal = -1;
        lifted = leadTarget = null;
        strikeAge = spotAge = -1000;
        spotTarget = null;
        strikeWait = strikeTicks = 0;
        strikeAimed = false;
        placementSent = false;
        attacked = attackedLastTick = false;
        crystalSlot = -1;
        previousSlot = -1;
        slotOwed = false;
        statusLabel = null;
        pendingRemoveEntityId = -1;
        autoDelayStartMs = 0L;
        autoDelayTargetMs = 0L;
        hitCrystals.clear();
        autoPlacedAge = 0;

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
        // Whoever has the hotbar puts the crystals back, not your slot: that one is still owed then, and nothing else is touched.
        int owedFor = mc.player.age - slotOwedAge;
        if (slotOwed && (owedFor < 0 || owedFor > OWED_TICKS)) {
            slotOwed = false;
            previousSlot = -1;
        }
        if (previousSlot != -1 && (!slotOwed || holdsOwnItem())) {
            if (!slotOwed) slotOwedAge = mc.player.age;
            slotOwed = !Inv.select(previousSlot);
            if (!slotOwed) previousSlot = -1;
        }
        if (manualSavedSlot != -1) {
            Inv.select(manualSavedSlot);
            manualSavedSlot = -1;
        }
    }

    /**
     * A stronger module (Auto Totem, Anti Web...) took the hotbar and has put this slot back: ask for it again, or no
     * click goes out until Hotbar forgets that it was lost, a second later.
     */
    private static void regainHotbar() {
        if (!NAME.equals(Hotbar.owner()) && Hotbar.blocked()) Inv.select(Inv.selected());
    }

    /** What this module puts in your hand to place. */
    private static boolean holdsOwnItem() { return Inv.holding(Items.END_CRYSTAL) || Inv.holding(Items.OBSIDIAN); }

    /** Notes the slot to go back to. One that is still owed only counts while the crystals are in your hand. */
    private void rememberSlot() {
        if (previousSlot == -1 || slotOwed && !holdsOwnItem()) previousSlot = Inv.selected();
        slotOwed = false;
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
            if (entity == target) {
                hitLanded = true;
                lifted = target.isOnGround() ? target : null;
                liftY = target.getY();
                liftAge = mc.player.age;
            }
            if (currentAction != null && currentAction.type == ActionType.ATTACKING_CRYSTAL && entity instanceof EndCrystalEntity) {
                markHit(entity);
                currentAction = null;
                placementSent = false;
            }
        } else {
            if (manualState == ManualState.BREAKING_CRYSTAL && entity instanceof EndCrystalEntity) {
                markHit(entity);
                manualCrystal = null;
                manualState = ManualState.PLACING_CRYSTAL;
                resetManualDelay();
            }
        }
        return false;
    }

    private void markHit(Entity crystal) {
        hitCrystals.put(crystal.getId(), mc.player.age);
        lastBlastAge = mc.player.age;
        Loot.blast(crystal.getEntityPos(), Loot.CRYSTAL, null);
        if (is("Optimization", "Predict") && !mc.isInSingleplayer()) pendingRemoveEntityId = crystal.getId();
    }

    /** Ticks a crystal placed or hit now can take to show up or vanish here: a round trip and a bit. */
    private static int roundTripTicks() { return MathHelper.clamp(latencyTicks() + 3, 3, 12); }

    /** Your ping in ticks. */
    public static int latencyTicks() {
        var entry = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return entry == null ? 0 : entry.getLatency() / 50;
    }

    /**
     * Whether the server has this one in a block's place, or will when the click gets there. What is drawn here trails
     * behind: it glides for three ticks to where the server last said it was. A block placed into it shows up here, the
     * server refuses it, and it is a ghost until the answer comes back.
     */
    public static boolean serverStandsIn(LivingEntity entity, BlockPos place) {
        if (entity == null) return false;
        var glide = entity.getInterpolator();
        Vec3d at = entity.getEntityPos();
        Vec3d behind = (glide == null ? at : glide.getLerpedPos()).subtract(at);
        Vec3d step = new Vec3d(entity.getX() - entity.lastX, 0.0, entity.getZ() - entity.lastZ).multiply(latencyTicks() + 1);
        Box known = entity.getBoundingBox().offset(behind), block = new Box(place);
        return known.intersects(block) || known.offset(step).intersects(block);
    }

    /** Something is in the way of this one: it was let go a moment ago. */
    private boolean skipped(Entity crystal) {
        int since = mc.player.age - skippedAge;
        return crystal.getId() == skippedCrystal && since >= 0 && since < SKIP_TICKS;
    }

    private static boolean alreadyHit(Entity crystal) { return hitCrystals.containsKey(crystal.getId()); }

    @Override
    public boolean onPacketOut(Packet<?> packet) {
        if (packet instanceof PlayerMoveC2SPacket move && move.changesLook()) {
            sent = new Rotation(move.getYaw(0.0F), move.getPitch(0.0F));
        }
        if (packet instanceof PlayerInteractBlockC2SPacket && currentAction != null) {
            if (currentAction.type == ActionType.PLACING_OBSIDIAN || currentAction.type == ActionType.PLACING_CRYSTAL) {
                if (!placementSent) autoPlacedAge = mc.player.age;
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

        // One that is still there after a round trip did not blow up after all: it may be hit again.
        int waited = roundTripTicks(), age = mc.player.age;
        hitCrystals.values().removeIf(at -> age < at || age - at > waited);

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

        // A totem goes first. Only the look goes on, so there is nothing to catch up with in the next tick.
        if (dev.koth.combat.TotemFirst.needsHands()) {
            statusLabel = "totem";
            if (is("Mode", "Auto") && currentAction != null) {
                validateExistingAutoAction();
                aimAtAutoAction();
            }
            return;
        }

        // You hold Anchor Aura's key: it gets the hotbar and the rotation until its anchor has exploded.
        if (dev.koth.combatengine.client.modules.impl.combat.AutoAnchor.wantsHands()) {
            statusLabel = "anchor";
            if (is("Mode", "Auto")) resetAuto();
            else clearManual();
            return;
        }

        if (is("Mode", "Auto")) {
            if (manualState != ManualState.IDLE) clearManual();
            tickAuto();
            noteBusy();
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
        strikeAimed = false;
        strikeTicks = 0;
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

        if (currentAction != null && !stillWorthIt(currentAction)) invalidateAutoAction();
        if (tickStrike()) return;

        repickSpot();
        if (currentAction == null && (chainBlock != null || hasAutoDelayElapsed())) {
            currentAction = findBestAutoAction(PLACE_REACH);
            noteSpot(currentAction);
            chainBlock = null;
            if (currentAction == null) {
                noSpotAge = mc.player.age;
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
                rememberSlot();
                if (!Inv.select(neededSlot)) return;
            } else {
                regainHotbar();
            }

            aimAtAutoAction();
            executeAutoAction();
        } else {
            Flags.obbyCrystalBusy = false;
            if (managingRotation) handBackToCamera();
        }
    }

    /**
     * Auto Attack. Works like Silent Aura, but at the one moment it helps the crystals: the target stands on the ground
     * (in the air a hit does not lift it) and the last blast has worn off (until then a weaker hit does nothing at all).
     * One tick turns to the target, still placing with the look of the tick before; the next one hits and turns back to
     * the crystal. Hit and placement never share a tick. Returns whether this tick was the sword's.
     */
    private boolean tickStrike() {
        if (!strikeDue(0)) {
            strikeAimed = false;
            strikeTicks = 0;
            return false;
        }
        if (strikeAimed && target.hurtTime - latencyTicks() <= 0 && seesTarget()) {
            boolean hit = strike();
            strikeAimed = false;
            strikeTicks = 0;
            if (hit) {
                if (currentAction != null && !placementSent && currentAction.type != ActionType.ATTACKING_CRYSTAL) invalidateAutoAction();
                if (currentAction == null && crystalSlot != -1 && (chainBlock != null || hasAutoDelayElapsed())) currentAction = findBestAutoAction(PLACE_REACH);
                chainBlock = null;
                if (currentAction != null) aimAtAutoAction();
            }
            return true; // also when it was held back: Displace may still send that hit in this tick
        }
        if (++strikeTicks > MAX_STRIKE_TICKS) {
            // Something keeps the look off the target: back to the crystals for a while.
            waitForStrike(STRIKE_RETRY_TICKS);
            strikeAimed = false;
            strikeTicks = 0;
            return false;
        }
        boolean aimedBefore = strikeAimed;
        strikeAimed = true;
        if (!aimedBefore && currentAction != null && currentAction.type != ActionType.ATTACKING_CRYSTAL
            && Inv.selected() == (currentAction.type == ActionType.PLACING_OBSIDIAN ? findObsidianSlot() : crystalSlot)) {
            executeAutoAction();
        }
        Vec3d eyes = nextEyes();
        rotateSilentlyTowards(eyes, strikePoint(eyes));
        return true;
    }

    /** Whether the crystals do well enough on the target as it stands. */
    private boolean crystalsReachWell() {
        int since = mc.player.age - spotAge;
        if (spotTarget != target || since < 0 || since > SPOT_MEMORY_TICKS) {
            String labelBefore = statusLabel;
            noteSpot(findBestAutoAction(PLACE_REACH));
            statusLabel = labelBefore;
        }
        return spotEfficiency >= STRIKE_BELOW_EFFICIENCY;
    }

    private void noteSpot(ActionCandidate spot) {
        if (expectLift || !target.isOnGround() || liftAhead() > 0.0) return; // only what they reach without a lift
        spotTarget = target;
        spotAge = mc.player.age;
        spotEfficiency = spot == null ? 0.0F : spot.efficiency;
    }

    /** Whether the target can be hit and lifted within this many ticks from now. */
    private boolean strikeDue(int ahead) {
        if (!bool("Auto Attack") || swordSlot() == -1 || mc.player.isUsingItem() || !hasMaterials()) return false;
        int since = mc.player.age - strikeAge;
        if (since >= 0 && since + ahead < strikeWait) return false;
        if (target.isBlocking() || target.hurtTime - latencyTicks() > 1 + ahead) return false;
        Vec3d eyes = nextEyes();
        Vec3d nearest = closestPointOnBox(eyes, target.getBoundingBox());
        if (eyes.distanceTo(nearest) > SURE_REACH || !canRaySeePoint(eyes, strikePoint(eyes))) return false;
        if (crystalsHaveNothing() || STRIKE_OPENS && noBlastSoon()) return true;
        return target.isOnGround() && Math.hypot(target.getX() - target.lastX, target.getZ() - target.lastZ) <= STRIKE_MAX_SPEED && !crystalsReachWell();
    }

    /**
     * The protection of the last hit is over and the next blast still takes some ticks: a hit now starts the next ten ticks
     * at once, and the blast comes in the middle of them, for all it does on top of the hit.
     */
    private boolean noBlastSoon() {
        return currentAction == null || currentAction.type != ActionType.ATTACKING_CRYSTAL && !placementSent;
    }

    /** Auto Attack hits in this tick or turns to the target for it: Anchor Aura starts its anchor right after. */
    public static boolean strikesFirst() {
        CrystalAura module = instance;
        if (!running() || !module.is("Mode", "Auto") || !module.bool("Auto Attack")) return false;
        LivingEntity targetBefore = module.target;
        module.updateAutoTarget();
        boolean due = module.target != null && module.strikeDue(0);
        module.target = targetBefore;
        return due;
    }

    /** No spot for a crystal a moment ago: a plain hit costs nothing then, also on a target in the air. */
    private boolean crystalsHaveNothing() {
        int since = mc.player.age - noSpotAge;
        return currentAction == null && since >= 0 && since <= MAX_STRIKE_TICKS;
    }

    /**
     * Whether the crystals can do anything with what is in the hotbar: a crystal, and obsidian or a block near the target
     * that already takes one. Without that Auto Attack does not hit.
     */
    private boolean hasMaterials() {
        if (findCrystalSlot() == -1) return false;
        if (findObsidianSlot() != -1 || currentAction != null && !currentAction.requiresObsidian) return true;
        int since = mc.player.age - baseAge;
        if (baseTarget != target || since < 0 || since > BASE_MEMORY_TICKS) {
            baseTarget = target;
            baseAge = mc.player.age;
            baseNear = baseNearTarget();
        }
        return baseNear;
    }

    private boolean baseNearTarget() {
        Vec3d eyes = mc.player.getEyePos();
        BlockPos feet = BlockPos.ofFloored(target.getX(), target.getY(), target.getZ());
        for (BlockPos pos : BlockPos.iterate(feet.add(-BASE_RANGE, -3, -BASE_RANGE), feet.add(BASE_RANGE, 1, BASE_RANGE))) {
            if (isCrystalBaseBlock(mc.world.getBlockState(pos)) && mc.world.isAir(pos.up())
                && eyes.distanceTo(closestPointOnBox(eyes, new Box(pos))) <= PLACE_REACH) return true;
        }
        return false;
    }

    /** The middle of the target at the height of your eyes, or as near to it as its body goes. */
    private Vec3d strikePoint(Vec3d eyes) {
        Box box = target.getBoundingBox().offset(target.getX() - target.lastX, 0.0, target.getZ() - target.lastZ);
        return new Vec3d((box.minX + box.maxX) / 2.0, MathHelper.clamp(eyes.y, box.minY + 0.3, box.maxY - 0.2), (box.minZ + box.maxZ) / 2.0);
    }

    /** The look the server has meets the target within reach and before any block. */
    private boolean seesTarget() {
        Vec3d eyes = mc.player.getEyePos();
        Box box = target.getBoundingBox();
        if (box.contains(eyes)) return true;
        Vec3d entry = box.raycast(eyes, eyes.add(direction(sent.yaw, sent.pitch).multiply(HIT_REACH))).orElse(null);
        return entry != null && canRaySeePoint(eyes, entry);
    }

    private boolean strike() {
        int slot = swordSlot();
        if (Inv.selected() != slot) {
            rememberSlot();
            if (!Inv.select(slot)) {
                waitForStrike(2);
                return false;
            }
        }
        hitLanded = false;
        Inv.attack(target); // onAttackEntity notes the hit
        if (!hitLanded) {
            waitForStrike(2); // held back this tick, or Displace took it
            return false;
        }
        waitForStrike(Math.round(sampleRange("Attack Interval") / 50.0F));
        return true;
    }

    private void waitForStrike(int ticks) {
        strikeAge = mc.player.age;
        strikeWait = ticks;
    }

    /** The sword you were holding, or the first one in the hotbar. */
    private int swordSlot() {
        int held = previousSlot != -1 ? previousSlot : Inv.selected();
        if (Inv.sword(mc.player.getInventory().getStack(held))) return held;
        for (int i = 0; i < 9; i++) if (Inv.sword(mc.player.getInventory().getStack(i))) return i;
        return -1;
    }

    /** How much higher than now the target will be when a crystal placed now goes off, after a hit that lifted it. */
    private double liftAhead() {
        if (expectLift) return liftAfter(3);
        if (lifted == null || lifted != target) return 0.0;
        int since = mc.player.age - liftAge;
        if (since < 0 || since > 12) return 0.0;
        double risen = target.getY() - liftY;
        if (since > latencyTicks() + 3 && risen < 0.1) return 0.0; // the hit did not lift it
        return Math.max(0.0, liftAfter(since + 3) - risen);
    }

    /** How high above the ground a hit has the target after this many ticks. Netherite armor takes a tenth off per piece. */
    private double liftAfter(int ticks) {
        double velocity = 0.4, height = 0.0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var piece = target.getEquippedStack(slot);
            if (piece.isOf(Items.NETHERITE_HELMET) || piece.isOf(Items.NETHERITE_CHESTPLATE) || piece.isOf(Items.NETHERITE_LEGGINGS)
                || piece.isOf(Items.NETHERITE_BOOTS)) velocity -= 0.04;
        }
        for (int tick = 0; tick < ticks; tick++) {
            height += velocity;
            if (height <= 0.0) return 0.0;
            velocity = (velocity - 0.08) * 0.98;
        }
        return height;
    }

    /** The target may have moved, or your health dropped, since the spot was chosen. */
    private boolean stillWorthIt(ActionCandidate action) {
        Vec3d at = action.targetCrystal != null ? action.targetCrystal.getEntityPos() : action.explosionPos;
        BlockPos base = action.type == ActionType.PLACING_OBSIDIAN ? action.blockPos.offset(action.face) : null;
        if (Loot.threatened(at, Loot.CRYSTAL, null)) return false;
        // A little below the minimum is fine: letting go of a spot at the very limit costs more than it wins.
        return computeDamageEfficiency(at, base, predictTargetOffset(false)) >= num("Min Efficiency") / 100.0F * 0.85F
            && isSafeSelfDamage(selfDamage(at, base));
    }

    /**
     * Crystal damage to you: vanilla power 6, felt up to 12 blocks away. Not Damage.explosion(.., 6.0): that one reaches 23
     * blocks and gives about twice the damage, so nearly every spot looked like suicide.
     */
    private static double selfDamage(Vec3d at, BlockPos newObsidian) {
        return Damage.crystal(mc.player, at, newObsidian, Vec3d.ZERO);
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
            } else if (mc.player.age - autoPlacedAge > roundTripTicks()) {
                invalidateAutoAction(); // it never showed up: look for a spot again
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
            if (eyes.distanceTo(nearest) > HIT_REACH) {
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
            if (hasBlockingEntities(placeBox) || serverStandsIn(target, targetPos)) {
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
                BlockHitResult hit = raycastBlock(eyes, lookRot, PLACE_REACH);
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
            if (strikeAimed || !hasAutoDelayElapsed()) return; // the sword goes first: right after a blast it would do nothing
            if (waitsAfterAnchor()) return;
            if (!canHit(eyes, look, crystal)) {
                boolean onIt = angle(lookRot, towards(eyes, hitPoint(eyes, crystal, currentAction.blockPos), lookRot)) < 3.0F;
                if (missedCrystal != crystal.getId()) misses = 0; // those were of another one
                missedCrystal = crystal.getId();
                if (onIt && ++misses > MAX_MISSES) {
                    skippedCrystal = crystal.getId();
                    skippedAge = mc.player.age;
                    misses = 0;
                    invalidateAutoAction();
                }
            } else {
                misses = 0;
                ActionCandidate done = currentAction;
                Inv.attack(crystal); // onAttackEntity marks the crystal and ends the action
                if (!alreadyHit(crystal)) return; // held back this tick: try again
                resetAutoDelay();
                if (is("Optimization", "Rapid fire") && done.efficiency >= num("Rapid Min Efficiency") / 100.0F
                    && isCrystalBaseBlock(mc.world.getBlockState(done.blockPos))) {
                    // The next crystal goes out in the very next tick. Not in this one: a client cannot hit and place
                    // in one tick (Grim MultiActionsF and PacketOrderJ).
                    chainBlock = done.blockPos;
                }
            }
        }
    }

    /**
     * Your eyes after the move of this tick. The look is sent after that move and used at the start of the next tick, so
     * a look worked out from where you are now would be a step behind while you run.
     */
    private static Vec3d nextEyes() {
        double dy = mc.player.isOnGround() ? 0.0 : mc.player.getVelocity().y;
        return mc.player.getEyePos().add(mc.player.getX() - mc.player.lastX, dy, mc.player.getZ() - mc.player.lastZ);
    }

    private void aimAtAutoAction() {
        if (currentAction == null) return;
        Vec3d eyes = nextEyes();
        Vec3d aimTarget;
        if (currentAction.type == ActionType.ATTACKING_CRYSTAL && currentAction.targetCrystal != null && currentAction.targetCrystal.isAlive()) {
            aimTarget = hitPoint(eyes, currentAction.targetCrystal, currentAction.blockPos);
        } else {
            Vec3d hitPt = findBestPlacementHitPoint(eyes, currentAction.blockPos, currentAction.face, 4.5);
            aimTarget = hitPt != null ? hitPt : interactionPoint(currentAction.blockPos, currentAction.face);
        }
        rotateSilentlyTowards(eyes, aimTarget);
    }

    private ActionCandidate findBestAutoAction(double searchRange) {
        int obbySlot = findObsidianSlot();
        int playerY = MathHelper.floor(mc.player.getY());
        ActionCandidate best = null;
        String status = null;
        // From one up down to the floor you stand on, also while you are in the air, and on to the floor of the target
        // if that is higher or lower: the best of all, not the first.
        int targetY = target == null ? playerY : MathHelper.floor(target.getY());
        int top = Math.min(playerY + 3, Math.max(playerY + 1, targetY));
        int floor = Math.max(playerY - 3, Math.min(mc.player.isOnGround() ? playerY - 1 : playerY - 2, targetY - 1));
        for (int y = top; y >= floor; y--) {
            ActionCandidate found = findActionAtYLevel(searchRange, y, obbySlot);
            if ("blocking".equals(statusLabel)) return null;
            if (found != null && (best == null || found.score > best.score)) best = found;
            if (statusPriority(statusLabel) > statusPriority(status)) status = statusLabel;
        }
        statusLabel = best != null ? null : status;
        return best;
    }

    /** What a spot is worth more for going off sooner: a crystal that stands only has to be hit, a base needs no obsidian first. */
    private double readiness(ActionCandidate action) {
        if (target.hurtTime - latencyTicks() > PROTECTED_TICKS) return action.requiresObsidian ? 0.0 : AS_GOOD; // the last blast still protects it: there is time for the best spot
        return action.type == ActionType.ATTACKING_CRYSTAL ? READY_CRYSTAL : action.requiresObsidian ? 0.0 : READY_BASE;
    }

    /** While nothing has been clicked yet: the target moves, and another spot may do clearly more by now. */
    private void repickSpot() {
        if (currentAction == null || placementSent || currentAction.type == ActionType.ATTACKING_CRYSTAL) return;
        BlockPos base = currentAction.requiresObsidian ? currentAction.blockPos.up() : null;
        double now = score(computeDamageEfficiency(currentAction.explosionPos, base, predictTargetOffset(false)), selfDamage(currentAction.explosionPos, base), currentAction.blockPos)
            + readiness(currentAction) + (kills(currentAction) ? KILL_BONUS : 0.0);
        String labelBefore = statusLabel;
        ActionCandidate other = findBestAutoAction(PLACE_REACH);
        statusLabel = labelBefore;
        if (other != null && other.score > now + BETTER_SPOT) currentAction = other;
    }

    private boolean kills(ActionCandidate action) {
        BlockPos base = action.requiresObsidian ? action.blockPos.up() : null;
        return Damage.crystal(target, action.explosionPos, base, predictTargetOffset(false)) >= target.getHealth() + target.getAbsorptionAmount();
    }

    /** Damage to the target against damage to you, which counts for more the less health you have left. */
    private double score(float efficiency, double selfDamage, BlockPos base) {
        double health = Math.max(1.0, mc.player.getHealth() + mc.player.getAbsorptionAmount());
        return efficiency - Math.min(1.0, selfDamage / health) * SELF_WEIGHT + (base.equals(chainBlock) ? CHAIN_BONUS : 0.0);
    }

    /** Where your eyes will be when a crystal placed now can be hit. */
    private static Vec3d eyesAtHit() {
        int ticks = roundTripTicks() - 1;
        return mc.player.getEyePos().add((mc.player.getX() - mc.player.lastX) * ticks, 0.0, (mc.player.getZ() - mc.player.lastZ) * ticks);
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
        ActionCandidate bestCrystal = null;
        double bestDirectScore = Double.NEGATIVE_INFINITY, bestObbyScore = Double.NEGATIVE_INFINITY, bestCrystalScore = Double.NEGATIVE_INFINITY;
        Vec3d hitEyes = eyesAtHit();
        boolean foundBase = false;
        boolean sawLowEff = false, sawBlocked = false, sawOutRange = false, sawNoPlace = false, sawLoot = false;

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
                        if (alreadyHit(crystal) || skipped(crystal) || eyes.distanceTo(cPos) > 4.5) continue;
                        if (crystal.getX() < x || crystal.getX() > x + 1.0 || crystal.getZ() < z || crystal.getZ() > z + 1.0) continue;
                        double selfDmg = selfDamage(cPos, null);
                        if (mc.player.isBlocking() && selfDmg > 0.0) {
                            statusLabel = "blocking";
                            return null;
                        }
                        if (isSafeSelfDamage(selfDmg)) {
                            Vec3d nearest = closestPointOnBox(eyes, crystal.getBoundingBox().contract(0.01, 0.0, 0.01));
                            if (eyes.distanceTo(nearest) <= SURE_REACH && canRaySeePoint(eyes, nearest)) {
                                float eff = computeDamageEfficiency(cPos, null, dmgOffset);
                                if (eff < minEff) {
                                    sawLowEff |= eff > 0.0F;
                                } else if (Loot.threatened(cPos, Loot.CRYSTAL, null)) {
                                    sawLoot = true;
                                } else if (score(eff, selfDmg, new BlockPos(x, searchY, z)) > bestCrystalScore) {
                                    bestCrystalScore = score(eff, selfDmg, new BlockPos(x, searchY, z));
                                    bestCrystal = new ActionCandidate(new BlockPos(x, searchY, z), Direction.UP, cPos, eff, false);
                                    bestCrystal.type = ActionType.ATTACKING_CRYSTAL;
                                    bestCrystal.targetCrystal = crystal;
                                    bestCrystal.score = bestCrystalScore;
                                }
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

                    boolean needsObby = autoObby && state.isReplaceable();
                    if (!hasBase && !needsObby) continue;

                    // Vanilla: the block above the base has to be air, nothing more.
                    if (!mc.world.isAir(pos.up())) {
                        sawBlocked = true;
                        continue;
                    }

                    if (hitEyes.distanceTo(closestPointOnBox(hitEyes, crystalBox(pos))) > SURE_REACH) {
                        sawOutRange = true; // it could be placed there, but not hit
                        continue;
                    }
                    double limit = efficiencyLimit(new Vec3d(x + 0.5, searchY + 1.0, z + 0.5), dmgOffset);
                    if (limit < minEff) {
                        sawLowEff = true; // too far away whatever stands between: no need to trace it
                        continue;
                    }
                    if (limit + CHAIN_BONUS <= (hasBase ? bestDirectScore : bestObbyScore)) continue;

                    if (hasBase) {
                        Vec3d explosionPos = new Vec3d(x + 0.5, searchY + 1.0, z + 0.5);
                        if (eyes.distanceTo(explosionPos) > 4.5) { sawOutRange = true; continue; }
                        float eff = computeDamageEfficiency(explosionPos, null, dmgOffset);
                        if (eff > 0.0F && eff < minEff) sawLowEff = true;
                        if (eff < minEff || eff + CHAIN_BONUS <= bestDirectScore) continue;

                        double selfDmg = selfDamage(explosionPos, null);
                        if (mc.player.isBlocking() && selfDmg > 0.0) { statusLabel = "blocking"; return null; }
                        if (!isSafeSelfDamage(selfDmg)) continue;
                        double score = score(eff, selfDmg, pos);
                        if (score <= bestDirectScore) continue;
                        if (Loot.threatened(explosionPos, Loot.CRYSTAL, null)) { sawLoot = true; continue; }

                        if (crystalSpaceTaken(pos)) { sawBlocked = true; continue; }

                        Direction face = findVisibleCrystalFace(eyes, pos, searchRange);
                        if (face == null) { sawOutRange = true; continue; }

                        bestDirectScore = score;
                        bestDirect = new ActionCandidate(pos, face, explosionPos, eff, false);
                        bestDirect.score = score;
                    } else {
                        // Auto Obsidian placement on support block below (x, searchY - 1, z)
                        BlockPos supportPos = pos.down();
                        BlockState supportState = mc.world.getBlockState(supportPos);
                        if (supportState.isReplaceable() || supportState.getCollisionShape(mc.world, supportPos).isEmpty() || takesClick(supportState)) {
                            sawNoPlace = true;
                            continue;
                        }
                        Vec3d explosionPos = new Vec3d(x + 0.5, searchY + 1.0, z + 0.5);
                        if (eyes.distanceTo(explosionPos) > 4.5) { sawOutRange = true; continue; }

                        if (hasBlockingEntities(new Box(pos)) || serverStandsIn(target, pos) || crystalSpaceTaken(pos) || wouldTargetIntersect(pos, colOffset)) {
                            sawBlocked = true;
                            continue;
                        }

                        float eff = computeDamageEfficiency(explosionPos, pos, dmgOffset);
                        if (eff > 0.0F && eff < minEff) sawLowEff = true;
                        if (eff < minEff || eff <= bestObbyScore) continue;

                        double selfDmg = selfDamage(explosionPos, pos);
                        if (mc.player.isBlocking() && selfDmg > 0.0) { statusLabel = "blocking"; return null; }
                        if (!isSafeSelfDamage(selfDmg)) continue;
                        double score = score(eff, selfDmg, pos);
                        if (score <= bestObbyScore) continue;
                        if (Loot.threatened(explosionPos, Loot.CRYSTAL, null)) { sawLoot = true; continue; }

                        Vec3d supportHit = findBestPlacementHitPoint(eyes, supportPos, Direction.UP, searchRange);
                        if (supportHit == null) { sawOutRange = true; continue; }

                        bestObbyScore = score;
                        bestObby = new ActionCandidate(supportPos, Direction.UP, explosionPos, eff, true);
                        bestObby.score = score;
                    }
                }
            }
            if (bestCrystal != null || bestDirect != null || bestObby != null || (pass == 0 && targetIsClose)) break;
        }

        // The most damage wins, whatever it takes to get there.
        ActionCandidate result = null;
        for (ActionCandidate found : new ActionCandidate[] {bestCrystal, bestDirect, bestObby}) {
            if (found == null) continue;
            found.score += readiness(found) + (kills(found) ? KILL_BONUS : 0.0);
            if (result == null || found.score > result.score) result = found;
        }
        if (result == null) {
            if (sawLoot) statusLabel = "loot";
            else if (sawLowEff) statusLabel = "low eff";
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
            if (halfAngle < 180.0F && cameraAngleTo(living) > halfAngle) continue; // 360 is all around, up and down too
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
        if (autoDelayStartMs == 0L) return true; // the delay lies between two crystals, not before the first one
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
        regainHotbar();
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
        Vec3d eyes = nextEyes();
        Vec3d targetPt;
        if (manualState == ManualState.BREAKING_CRYSTAL && manualCrystal != null && manualCrystal.isAlive()) {
            targetPt = hitPoint(eyes, manualCrystal, manualObsidian);
        } else if (manualState == ManualState.BREAKING_CRYSTAL) {
            targetPt = new Vec3d(manualObsidian.getX() + 0.5, manualObsidian.getY() + 1.0, manualObsidian.getZ() + 0.5);
        } else if (manualState == ManualState.PLACING_CRYSTAL) {
            Direction face = findVisibleCrystalFace(eyes, manualObsidian, PLACE_REACH);
            Vec3d best = face != null ? findBestPlacementHitPoint(eyes, manualObsidian, face, PLACE_REACH) : null;
            targetPt = best != null ? best : new Vec3d(manualObsidian.getX() + 0.5, manualObsidian.getY() + 1.0, manualObsidian.getZ() + 0.5);
        } else if (manualState == ManualState.PLACING_OBSIDIAN && manualObsidianSupport != null && manualObsidianFace != null) {
            Vec3d best = findBestPlacementHitPoint(eyes, manualObsidianSupport, manualObsidianFace, PLACE_REACH);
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
        BlockHitResult hit = raycastBlock(mc.player.getEyePos(), lookRot, PLACE_REACH);
        if (hit != null && hit.getType() == HitResult.Type.BLOCK
            && hit.getBlockPos().equals(manualObsidianSupport)
            && hit.getSide() == manualObsidianFace) {
            Inv.interactBlock(hit, Hand.MAIN_HAND);
        }
    }

    private void handleManualPlacingCrystal() {
        if (manualObsidian == null) { clearManual(); return; }
        EndCrystalEntity existing = findCrystalAbove(manualObsidian);
        if (existing != null) {
            manualCrystal = existing;
            manualState = ManualState.BREAKING_CRYSTAL;
            return;
        }
        if (!canPlaceCrystalAbove(manualObsidian)) { clearManual(); return; }
        if (!hasManualDelayElapsed()) return;
        if (manualCrystalSlot != -1 && Inv.selected() != manualCrystalSlot) {
            if (manualSavedSlot == -1) manualSavedSlot = Inv.selected();
            if (!Inv.select(manualCrystalSlot)) return;
        }
        Rotation lookRot = sent != null ? sent : new Rotation(managedYaw, managedPitch);
        BlockHitResult hit = raycastBlock(mc.player.getEyePos(), lookRot, PLACE_REACH);
        if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(manualObsidian)) {
            Inv.interactBlock(hit, Hand.MAIN_HAND);
            manualState = ManualState.BREAKING_CRYSTAL;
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
        double selfDmg = selfDamage(manualCrystal.getEntityPos(), null);
        if (!isSafeSelfDamage(selfDmg)) {
            clearManual();
            return;
        }
        Rotation lookRot = sent != null ? sent : new Rotation(managedYaw, managedPitch);
        Vec3d eyes = mc.player.getEyePos();
        if (hasManualDelayElapsed() && canHit(eyes, direction(lookRot.yaw, lookRot.pitch), manualCrystal)) {
            EndCrystalEntity crystal = manualCrystal;
            Inv.attack(crystal); // onAttackEntity marks the crystal and goes on to placing
            if (!alreadyHit(crystal)) return;
            // onAttackEntity went on to placing: the next tick places again, never this one (Grim MultiActionsF).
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
        return isSafeSelfDamage(selfDamage(expPos, null)) ? COLOR_PLACE : COLOR_ATTACK;
    }

    @Override
    public void onRenderHud(DrawContext context, float tickDelta) {
        if (!inGame() || mc.currentScreen != null || !is("Mode", "Auto") || !bool("Center Screen")) return;
        boolean working = currentAction != null;
        boolean tell = !working && ("no target".equals(statusLabel) || "no crystal".equals(statusLabel) || getActiveDisplayTarget() != null);
        dev.koth.hud.pill.PillCrystals.render(context, countCrystalsInHotbar(), tell ? statusLabel : null, working, lastBlastAge);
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
        // The look never crosses your back. A target that did is reached round the front: the short way ends at the limit for good.
        float turned = managedYaw - mc.player.getYaw() + dy;
        if (Math.abs(turned) > BACK_LIMIT + BACK_SLACK && Math.abs(turned) <= 540.0F) dy -= Math.copySign(360.0F, turned);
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

    /** The look this module sent last, for Anchor Aura to go on from; it lets go of the rotation. Null when it was not aiming. */
    public static float[] takeLook() {
        if (instance == null || !instance.isEnabled() || !instance.managingRotation || instance.sent == null) return null;
        instance.managingRotation = false;
        instance.returnTicks = 0;
        return new float[]{instance.sent.yaw, instance.sent.pitch};
    }

    // ---- Turns with Anchor Aura and Trigger Bot --------------------------------------------------------
    private static boolean running() { return instance != null && instance.isEnabled() && inGame(); }

    /** The player this module is on, or was on a moment ago; Anchor Aura goes for the same one. */
    public static LivingEntity currentTarget() {
        if (!running()) return null;
        if (instance.target != null) return instance.target;
        LivingEntity last = instance.lastTarget;
        return last != null && last.isAlive() && !last.isRemoved()
            && System.currentTimeMillis() - instance.lastTargetTimeMs <= TARGET_MEMORY_MS ? last : null;
    }

    /** A crystal is placed or about to be hit, or the sword is on its way: not the moment to take over. */
    public static boolean midCycle() {
        if (!running()) return false;
        ActionCandidate action = instance.currentAction;
        return instance.strikeAimed || action != null && (instance.placementSent || action.type == ActionType.ATTACKING_CRYSTAL);
    }

    /** A crystal that can hurt the target is on its way. One in front of a raised shield does not count. */
    private void noteBusy() {
        if (currentAction == null || target == null || Damage.shielded(target, target.getEntityPos(), currentAction.explosionPos)) return;
        int age = mc.player.age;
        if (age < busyAge || age - busyAge > LEAD_TICKS) busySince = age;
        busyAge = age;
    }

    /** Whom the next crystal is for; what this module is doing stays as it is. */
    private LivingEntity nextTarget() {
        LivingEntity targetBefore = target;
        updateAutoTarget();
        LivingEntity next = target;
        target = targetBefore;
        if (next != null && (next != leadTarget || mc.player.age < leadAge)) {
            leadTarget = next;
            leadAge = mc.player.age;
            offerAge = -1000;
        }
        return next;
    }

    /** That target if crystals can do something about it. Behind a raised shield only an anchor gets through. */
    private static LivingEntity contested() {
        if (!running() || !instance.is("Mode", "Auto") || findCrystalSlot() == -1) return null;
        LivingEntity next = instance.nextTarget();
        return next != null && Damage.shielded(next, next.getEntityPos(), mc.player.getEntityPos())
            && !within(mc.player.age, instance.busyAge, 2) ? null : next;
    }

    /**
     * Whether it is this module's turn whatever an anchor would do: one has just gone off, or no crystal has since then
     * although one is on its way. So there are never two anchors in a row while the crystals have a spot.
     */
    public static boolean holdsTurn(int anchorAge) {
        if (contested() == null) return false;
        int age = mc.player.age;
        if (within(age, anchorAge, NO_SPOT_AFTER_ANCHOR_TICKS)) return true;
        return within(age, instance.busyAge, spotGap())
            && within(age, anchorAge, instance.lastBlastAge > anchorAge ? LEAD_TICKS : LEAD_WITHOUT_BLAST_TICKS);
    }

    /**
     * Whether an anchor is the better one now: it finishes the target and a crystal does not, or it does clearly more. A
     * moment without a spot between two crystals does not count: then the last one is what the anchor is compared with.
     */
    public static boolean outbid(double anchor, boolean anchorKills) {
        LivingEntity next = contested();
        if (next == null) return true;
        CrystalAura module = instance;
        int age = mc.player.age;
        module.updateOffer(next);
        if (!within(age, module.offerAge, spotGap())) {
            return !within(age, module.busyAge, spotGap()) && !within(age, module.lastBlastAge, spotGap()) && !within(age, module.leadAge, NEW_TARGET_TICKS);
        }
        if (!within(age, module.lastBlastAge, LEAD_WITHOUT_BLAST_TICKS) && !within(age, module.busySince, LEAD_WITHOUT_BLAST_TICKS)
            && !within(age, module.leadAge, LEAD_WITHOUT_BLAST_TICKS)) return true;
        return anchorKills != module.offerKills ? anchorKills : anchor > module.offerValue * ANCHOR_MARGIN;
    }

    /** Works out what the best crystal would do to that target now, less a share of your own damage. Without a spot the last one stays. */
    private void updateOffer(LivingEntity next) {
        LivingEntity targetBefore = target;
        String labelBefore = statusLabel;
        target = next;
        expectLift = strikeDue(STRIKE_AHEAD_TICKS);
        ActionCandidate best = findBestAutoAction(PLACE_REACH);
        if (best != null && !Damage.shielded(next, next.getEntityPos(), best.explosionPos)) {
            BlockPos obsidian = best.requiresObsidian ? best.blockPos.up() : null;
            double damage = Damage.crystal(next, best.explosionPos, obsidian, predictTargetOffset(false));
            double sure = best.type == ActionType.ATTACKING_CRYSTAL ? 1.0 : best.requiresObsidian ? OFFER_WITH_OBSIDIAN : OFFER_TO_PLACE;
            double value = damage * sure - TURN_SELF_WEIGHT * selfDamage(best.explosionPos, obsidian);
            if (value > 0.0) {
                offerValue = value;
                offerKills = damage >= next.getHealth() + next.getAbsorptionAmount();
                offerAge = mc.player.age;
            }
        }
        expectLift = false;
        target = targetBefore;
        statusLabel = labelBefore;
    }

    /**
     * After Anchor Aura's blast the target is protected for ten ticks: a crystal going off then does nothing and only
     * throws it out of reach. It is placed meanwhile, and goes off as soon as it counts in full.
     */
    private boolean waitsAfterAnchor() {
        return target.hurtTime - latencyTicks() > 0 && within(mc.player.age,
            dev.koth.combatengine.client.modules.impl.combat.AutoAnchor.lastBlastAge(), 10 + latencyTicks());
    }

    /** The next spot only shows once the last crystal is gone here too, so your ping counts. */
    private static int spotGap() { return SPOT_GAP_TICKS + latencyTicks(); }

    private static boolean within(int age, int since, int ticks) { return since <= age && age - since < ticks; }

    /** Trigger Bot leaves this one to Crystal Aura: its own crystals, and the hits it times itself or that would do nothing. */
    public static boolean takesHit(Entity entity) {
        if (!running()) return false;
        if (!instance.is("Mode", "Auto")) return instance.manualState != ManualState.IDLE;
        if (instance.target == null) return false;
        if (entity instanceof EndCrystalEntity) return true;
        return entity == instance.target && (instance.strikeAimed || instance.strikeDue(STRIKE_AHEAD_TICKS)
            || instance.target.hurtTime - latencyTicks() > 0);
    }

    /** Whether this module goes on aiming when Anchor Aura is done (see takeBack). */
    public static boolean canTakeBack() {
        return instance != null && instance.isEnabled() && instance.sent != null && inGame() && mc.currentScreen == null
            && instance.is("Mode", "Auto") && findCrystalSlot() != -1;
    }

    /**
     * Anchor Aura has let go of the rotation: keep its last look for this tick and go on from there. Waiting for it to
     * turn back to the camera first kept this module from aiming.
     */
    public static void takeBack() {
        CrystalAura module = instance;
        module.managedYaw = module.sent.yaw;
        module.managedPitch = module.sent.pitch;
        module.managingRotation = true;
        module.returnTicks = 40;
        module.applySilentRotation(module.sent);
    }

    private void applySilentRotation(Rotation rot) {
        if (EngineRotations.available()) {
            if (!EngineRotations.aim(rot.yaw, rot.pitch) && sent != null) {
                // Another module is turning: nothing of this went out, so go on from what the server really has.
                managedYaw = sent.yaw;
                managedPitch = sent.pitch;
            }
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
        if (!forCollision) oy = Math.max(oy, liftAhead());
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

    /** The hitbox of a crystal on this base. */
    private static Box crystalBox(BlockPos base) {
        return new Box(base.getX() - 0.5, base.getY() + 1.0, base.getZ() - 0.5,
            base.getX() + 1.5, base.getY() + 3.0, base.getZ() + 1.5);
    }

    /** The efficiency with nothing in between: computeDamageEfficiency can only be lower. */
    private double efficiencyLimit(Vec3d explosionPos, Vec3d offset) {
        double impact = 1.0 - target.getEntityPos().add(offset).distanceTo(explosionPos) / 12.0;
        return impact <= 0.0 ? 0.0 : ((impact * impact + impact) / 2.0 * 84.0 + 1.0) / 85.0;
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
        for (Entity e : mc.world.getOtherEntities(null, box, ent -> ent.intersectionChecked)) { // as vanilla: not items, arrows or experience
            if (!e.isRemoved()) return true;
        }
        return false;
    }

    /** A click on it does something else than place a block: a charged anchor goes off, a container opens. */
    private static boolean takesClick(BlockState state) {
        if (mc.player.isSneaking()) return false;
        return state.isOf(Blocks.RESPAWN_ANCHOR) ? state.get(RespawnAnchorBlock.CHARGES) > 0
            : state.isOf(Blocks.CRAFTING_TABLE) || dev.koth.combatengine.client.utils.blocks.ContainerBlocks.isContainer(state.getBlock());
    }

    private static boolean isCrystalBaseBlock(BlockState state) {
        return state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK);
    }

    private static boolean canPlaceCrystalAbove(BlockPos base) {
        return mc.world.isAir(base.up()) && !crystalSpaceTaken(base); // vanilla asks for no more
    }

    /** Vanilla refuses a crystal while any entity, dropped items too, is in the two blocks above the base. */
    private static boolean crystalSpaceTaken(BlockPos base) {
        Box box = new Box(base.getX(), base.getY() + 1.0, base.getZ(),
            base.getX() + 1.0, base.getY() + 3.0, base.getZ() + 1.0);
        for (Entity e : mc.world.getOtherEntities(null, box)) {
            if (!e.isRemoved() && !alreadyHit(e)) return true;
        }
        return false;
    }

    private static boolean hasObsidianAndCrystalSpace(BlockPos pos) {
        return mc.world.getBlockState(pos).isReplaceable()
            && mc.world.isAir(pos.up())
            && !hasBlockingEntities(new Box(pos));
    }

    private static EndCrystalEntity findCrystalAbove(BlockPos base) {
        if (base == null) return null;
        Box box = new Box(base.getX(), base.getY() + 1.0, base.getZ(),
            base.getX() + 1.0, base.getY() + 3.0, base.getZ() + 1.0);
        List<EndCrystalEntity> list = mc.world.getEntitiesByClass(EndCrystalEntity.class, box, c -> c.isAlive() && !alreadyHit(c));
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
            case "loot" -> 7;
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

    /** The look meets the crystal within reach and before any block. */
    private static boolean canHit(Vec3d eyes, Vec3d look, EndCrystalEntity crystal) {
        Box box = crystal.getBoundingBox();
        if (box.contains(eyes)) return true;
        Vec3d entry = box.raycast(eyes, eyes.add(look.multiply(HIT_REACH))).orElse(null);
        return entry != null && canRaySeePoint(eyes, entry);
    }

    /**
     * Where to look to hit a crystal: at its base when the way there leads through the crystal. Then hitting it and
     * placing the next one take the same look, and nothing has to turn in between.
     */
    private Vec3d hitPoint(Vec3d eyes, EndCrystalEntity crystal, BlockPos base) {
        if (base != null && isCrystalBaseBlock(mc.world.getBlockState(base))) {
            Vec3d shared = findBestPlacementHitPoint(eyes, base, Direction.UP, PLACE_REACH);
            if (shared != null && canHit(eyes, shared.subtract(eyes).normalize(), crystal)) return shared;
        }
        return closestPointOnBox(eyes, crystal.getBoundingBox().contract(0.05));
    }
}
