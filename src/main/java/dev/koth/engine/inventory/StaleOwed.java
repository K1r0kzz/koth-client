/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.inventory;

import dev.koth.engine.categories.combat.AutoInventoryTotem;
import dev.koth.engine.entity.ClientThreadUtils;
import dev.koth.engine.entity.EntityCenterUtils;
import dev.koth.engine.entity.FloorMathUtilsBlock;
import dev.koth.engine.entity.PosBlockUtilsSelf;
import dev.koth.engine.entity.VecBlockingData;
import dev.koth.engine.inventory.BlockEntityUtils;
import dev.koth.engine.inventory.BlockPosHelperBlocked;
import dev.koth.engine.inventory.BlockPosUtilsRespawn;
import dev.koth.engine.inventory.InventoryStackUtilsEmpty;
import dev.koth.engine.inventory.UnsafeCharge;
import dev.koth.engine.utils.BlockHitResolver;
import dev.koth.engine.utils.BonusLevelData;
import dev.koth.engine.utils.BowGappleType;
import dev.koth.engine.utils.CarefulBalancedType;
import dev.koth.engine.utils.CaseMaxData;
import dev.koth.engine.utils.ComboTradeData;
import dev.koth.engine.utils.ConnectionTimeUtils;
import dev.koth.engine.utils.EntityDamageUtils;
import dev.koth.engine.utils.HotbarSlotRules;
import dev.koth.engine.utils.HotbarSlotSwitcher;
import dev.koth.engine.utils.HumanAimRotator;
import dev.koth.engine.utils.IframeComboUtils;
import dev.koth.engine.utils.RefBareData;
import dev.koth.engine.utils.SelfPopData;
import dev.koth.engine.utils.SurroundKitType;
import dev.koth.engine.utils.UnplacedAntiUtils;
import dev.koth.engine.world.AbsorptionPosData;
import dev.koth.engine.world.BlockStateUtilsDirections;
import dev.koth.engine.world.BoxLengthUtils;
import dev.koth.engine.world.CenterVecData;
import dev.koth.engine.world.ClientInstance;
import dev.koth.engine.world.MathClampUtils;
import dev.koth.engine.world.PosBlockUtilsBonus;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Position;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.World;

public final class StaleOwed {
    public static final String FIRED = "fired";
    private BlockPos blockPos;
    private int idleOwedValue = -1;
    private SelfPopData hitStartSelfPopData;
    public static final String DIG = "dig";
    private float owedAmount;
    private long lastPopTick;
    private long idleTime;
    private final HotbarSlotSwitcher sneaking;
    private boolean vetoedDoneFlag;
    public static final String STALE_REACH = "stale reach";
    private float fireFullAmount;
    private BlockPos longValue;
    private final Map<Long, Long> forcedRefusedMap = new HashMap<Long, Long>();
    private float costOwedPlan;
    private PosBlockUtilsSelf.Plan posBlockData;
    private final Map<Long, Strike> forcedRefusedStrikeMap = new HashMap<Long, Strike>();
    private Predicate<Vec3d> predicate;
    public static final String STALE_HIT = "stale hit";
    private Fire firedFire;
    private long idleTimeVecPos;
    public static final String HIT = "hit";
    private double owedAmountFired;
    private final Map<Long, Fire> tickFireMap;
    private long staleNetherValue;
    private final UnsafeCharge nether;
    public static final String UNPLACED = "unplaced";
    public static final String ARMED = "armed";
    private Vec3d vecPosVec3d;
    private long startIdleTime;
    private boolean killGoneFlag;
    public static final String PLACED = "placed";
    public static final String STALE_FAR = "stale far";
    private String hit = "idle";
    public static final String WEAK = "weak";
    private long entityIdleTime;
    private ComboTradeData data2Idle;
    private BlockPos blockPosIdle;
    private final ClientInstance clientInstance;
    private int idleValue = -1;
    private BlockPos blockPosForcedPos;
    private boolean owedPlanFlag;
    public static final String OWED = "owed";
    private long netherDoneValue;
    private boolean kills;
    private long tickIdle;
    public static final String STALE_AWAY = "stale away";
    public static final String INSTANT = "instant";
    private boolean netherDoneActive;
    private long idleWeakTime;
    private final Map<Long, Owed> doneFiredMap = new HashMap<Long, Owed>();
    private static final String TIMEOUT = "timeout";
    private static final Direction[] posDirections = Direction.values();

    public boolean canFiredDone(BlockPos pos) {
        return pos != null && this.doneFiredMap.containsKey(pos.asLong());
    }

    private static float getCalibration(VecBlockingData vecBlockingData) {
        if (vecBlockingData == null) {
            return Float.POSITIVE_INFINITY;
        }
        float calibrationDivisor = vecBlockingData.calibration() > 0.0f && Float.isFinite(vecBlockingData.calibration()) ? vecBlockingData.calibration() : 1.0f;
        return vecBlockingData.getHealthTrusted() / calibrationDivisor;
    }

    private static float getSelfInstance(SelfPopData selfPopData, BlockPos pos, int selfValue) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player != null && selfPopData.self() != null) {
            float boxBounding = EntityCenterUtils.getBoxBounding(pos, null, null);
            return PosBlockUtilsBonus.getScaledInstance(boxBounding, BlockEntityUtils.getAttributeArmor((LivingEntity)player), new PosBlockUtilsBonus.Window(selfPopData.selfClosedFor(), selfPopData.self().lastScaledTaken()), selfValue);
        }
        return Float.NaN;
    }

    static String formatStaleAway(boolean staleAwayFlag, boolean staleNetherFlag, boolean staleAwayFlag3, boolean staleAwayFlag4, boolean staleAwayFlag5) {
        if (!staleAwayFlag) {
            return STALE_FAR;
        }
        if (staleNetherFlag) {
            return STALE_REACH;
        }
        if (staleAwayFlag3 && !staleAwayFlag4) {
            return STALE_HIT;
        }
        return staleAwayFlag5 ? STALE_AWAY : null;
    }

    private boolean canFreshTaken(SelfPopData selfPopData) {
        AbsorptionPosData absorptionPosData = selfPopData == null ? null : selfPopData.self();
        VecBlockingData vecBlockingData = selfPopData == null ? null : selfPopData.target();
        return absorptionPosData != null && vecBlockingData != null && !StaleOwed.canTerminator(selfPopData) ? StaleOwed.canFlag(absorptionPosData.ticksSinceFresh(), absorptionPosData.lastScaledTaken(), vecBlockingData.distance()) : false;
    }

    public boolean canFiredDone(SelfPopData selfPopData) {
        return !this.doneFiredMap.isEmpty() && this.getFiredInstance(selfPopData) != null;
    }

    public void updateNetherGone() {
        if (this.nether.isCoverArmedType()) {
            if (this.nether.getImmutable() == null || !this.canFiredDone(this.nether.getImmutable()) || BlockPosUtilsRespawn.getChargesRespawn(this.nether.getImmutable()) < 0) {
                this.handleForcedRefused(this.nether.getImmutable());
            }
            this.posBlockData = null;
            this.vetoedDoneFlag = false;
        }
        this.nether.updateUnsafeCharge();
        this.killGoneFlag = false;
        this.netherDoneActive = false;
        this.startIdleTime = Long.MIN_VALUE;
    }

    static boolean canFlag(int staleOwedLimit) {
        return staleOwedLimit >= 2;
    }

    static float getMax(float staleOwedValue) {
        return Math.max(2.0f, Math.min(4.0f, 0.5f * staleOwedValue));
    }

    private boolean canNetherClient(BlockPos pos) {
        PosBlockUtilsSelf.Plan unsafe = this.nether.getUnsafe();
        if (unsafe != null && unsafe.kills()) {
            SelfPopData selfPopData = this.hitStartSelfPopData;
            if (selfPopData != null && pos != null && selfPopData.tick() == this.clientInstance.getTime() && selfPopData.target() != null) {
                PosBlockUtilsSelf.Plan posBlockData = this.getPosBlockData(selfPopData, pos, false);
                if (posBlockData == null) {
                    return false;
                }
                if (this.nether.canUnsafeArmed(posBlockData)) {
                    this.posBlockData = posBlockData;
                }
                return true;
            }
            return true;
        }
        return true;
    }

    static boolean canFlag(long staleOwedLimit, long staleOwedValue) {
        return staleOwedLimit == Long.MIN_VALUE || staleOwedValue < staleOwedLimit || staleOwedValue - staleOwedLimit >= 2L;
    }

    static boolean canCfgPlaystyle(SelfPopData selfPopData) {
        CarefulBalancedType carefulBalancedType = selfPopData != null && selfPopData.cfg() != null && selfPopData.cfg().playstyle() != null ? selfPopData.cfg().playstyle() : CarefulBalancedType.TERMINATOR;
        return carefulBalancedType != CarefulBalancedType.CAREFUL;
    }

    static int getValue(int staleOwedBound, int rocketsBuyBound) {
        return Math.max(1, Math.min(8, Math.max(staleOwedBound, rocketsBuyBound)));
    }

    static boolean canSightLine(String sightLineText) {
        return sightLineText == null || !sightLineText.endsWith("no line of sight") && !"unsafe".equals(sightLineText);
    }

    static int getValue(int[] staleOwedValues, int staleOwedValue, boolean[] staleOwedFlags, boolean[] selectedShieldFlags) {
        if (staleOwedValues == null) {
            return 0;
        }
        int staleOwedTotal = 0;
        for (int i = 0; i < staleOwedValues.length && i < 9; ++i) {
            if (staleOwedValues[i] <= 0 || HotbarSlotRules.isSlotUnavailable(i, staleOwedValue, staleOwedFlags, selectedShieldFlags, false)) continue;
            staleOwedTotal += staleOwedValues[i];
        }
        return staleOwedTotal;
    }

    static boolean canFlag(boolean staleOwedFlag, int staleOwedValue, int selectedSlot, int slotMatching, int staleOwedLimit) {
        if (staleOwedFlag && selectedSlot < 0) {
            return false;
        }
        return (staleOwedFlag || staleOwedValue <= 0) && slotMatching < 0 ? false : staleOwedLimit >= 0;
    }

    private PosBlockUtilsSelf.Plan getPosBlockData(SelfPopData selfPopData, BlockPos pos, boolean posBlockFlag) {
        return this.getSelfCalibration(selfPopData, pos, posBlockFlag, null);
    }

    static boolean canFlag(float staleOwedLimit, float staleOwedValue, float staleOwedValue2) {
        return staleOwedLimit >= staleOwedValue2 || staleOwedLimit >= StaleOwed.getMax(staleOwedValue);
    }

    private boolean canStaleNether(SelfPopData selfPopData) {
        if (this.nether.isCoverArmedType() && selfPopData != null && selfPopData.self() != null && selfPopData.target() != null && selfPopData.target().entity() != null) {
            boolean staleNetherFlag;
            this.staleNetherValue = this.clientInstance.getTime();
            BlockPos immutable = this.nether.getImmutable();
            if (immutable == null) {
                return false;
            }
            VecBlockingData target = selfPopData.target();
            AbsorptionPosData self = selfPopData.self();
            Vec3d pos = self.pos();
            Vec3d vec3d = self.eye() != null ? self.eye() : pos;
            boolean bl = staleNetherFlag = pos != null && vec3d != null && StaleOwed.canFlag(BlockEntityUtils.getMinMax(vec3d, BlockEntityUtils.getBoxForBlockPos(immutable)), BlockPosUtilsRespawn.getRangeInteraction());
            if (this.canFiredDone(immutable) && BlockPosUtilsRespawn.getChargesRespawn(immutable) >= 0) {
                if (!staleNetherFlag && selfPopData.getSelfPop().on()) {
                    this.canClientTaken(selfPopData, target, immutable, StaleOwed.getValue(StaleOwed.getValue(this.nether.getCoverArmedType(), BlockPosUtilsRespawn.getChargesRespawn(immutable)), selfPopData.targetReadyIn()));
                }
                if (!staleNetherFlag) {
                    return false;
                }
                this.handleGoneKill(immutable, STALE_REACH);
                return true;
            }
            if (!selfPopData.getSelfPop().on()) {
                int chargesRespawn = BlockPosUtilsRespawn.getChargesRespawn(immutable);
                PosBlockUtilsSelf.Plan unsafe = this.nether.getUnsafe();
                float staleNetherValue = unsafe == null ? 0.0f : unsafe.targetDamage();
                float armorEntity = this.getArmorEntity(target, immutable, StaleOwed.getValue(StaleOwed.getValue(this.nether.getCoverArmedType(), chargesRespawn), selfPopData.targetReadyIn()));
                boolean staleNetherFlag2 = this.canFreshTaken(selfPopData) && !StaleOwed.canFlagForLong(this.startIdleTime, this.clientInstance.getTime()) && !this.netherDoneActive;
                boolean staleNetherFlag3 = StaleOwed.canFlagForInt(chargesRespawn, selfPopData.targetReadyIn()) || chargesRespawn >= 1 && this.canEntityArmor(selfPopData, immutable);
                Vec3d vec3d2 = self.velocity() == null ? Vec3d.ZERO : self.velocity();
                Vec3d vec3d3 = target.pos() != null ? target.pos() : target.entity().getEntityPos();
                boolean staleNetherFlag4 = pos != null && vec3d3 != null && StaleOwed.canFlag(pos.x, pos.z, vec3d2.x, vec3d2.z, vec3d3.x, vec3d3.z, (double)immutable.getX() + 0.5, (double)immutable.getZ() + 0.5);
                String formatStaleAway2 = StaleOwed.formatStaleAway(StaleOwed.canFlag(armorEntity, staleNetherValue, StaleOwed.getCalibration(target)), staleNetherFlag, staleNetherFlag2, staleNetherFlag3, staleNetherFlag4);
                if (formatStaleAway2 == null) {
                    return false;
                }
                this.handleGoneKill(immutable, formatStaleAway2, StaleOwed.canStaleAway(formatStaleAway2));
                return true;
            }
            if (staleNetherFlag) {
                this.handleGoneKill(immutable, STALE_REACH, false);
                return true;
            }
            if (this.canClientTaken(selfPopData, target, immutable, StaleOwed.getValue(StaleOwed.getValue(this.nether.getCoverArmedType(), BlockPosUtilsRespawn.getChargesRespawn(immutable)), selfPopData.targetReadyIn()))) {
                return false;
            }
            this.handleGoneKill(immutable, STALE_FAR, true);
            return true;
        }
        return false;
    }

    static boolean canPlace(UnsafeCharge.Phase phase, int staleOwedValue) {
        return phase == UnsafeCharge.Phase.PLACE && staleOwedValue < 0;
    }

    static boolean canFlag(float staleOwedLimit, float routedPartialValue) {
        return Float.isFinite(staleOwedLimit) && !(staleOwedLimit <= 0.0f) ? staleOwedLimit >= 4.0f || Float.isFinite(routedPartialValue) && routedPartialValue > 0.0f && staleOwedLimit >= routedPartialValue : false;
    }

    private void handleFiredDone(BlockPos pos, long firedDoneValue) {
        long long2 = pos.asLong();
        Owed donefiredmap = this.doneFiredMap.get(long2);
        if (donefiredmap != null) {
            int failsOffset = donefiredmap.fails() + 1;
            if (failsOffset >= 3) {
                this.doneFiredMap.remove(long2);
                this.forcedRefusedMap.put(long2, ConnectionTimeUtils.getTimeTimeMillis() + 3000L);
            } else {
                this.doneFiredMap.put(long2, new Owed(donefiredmap.since(), firedDoneValue + 2L, failsOffset));
            }
        }
    }

    private Predicate<Vec3d> getPredicate(Predicate<Vec3d> predicate, ClientWorld world) {
        return anchorsOnlyx -> {
            if (anchorsOnlyx == null) {
                return true;
            }
            BlockPos floored = BlockPos.ofFloored((Position)anchorsOnlyx);
            if (this.canForcedPos(floored)) {
                return true;
            }
            return world != null && !world.getBlockState(floored).isOf(Blocks.RESPAWN_ANCHOR) ? true : predicate != null && predicate.test((Vec3d)anchorsOnlyx);
        };
    }

    private void handleFiredDoneForBlockPosLong(BlockPos pos, long firedDoneValue) {
        if (pos != null) {
            this.doneFiredMap.putIfAbsent(pos.asLong(), new Owed(firedDoneValue, Long.MIN_VALUE, 0));
            if (this.doneFiredMap.size() > 4) {
                long immutablePosValue = 0L;
                long firedDoneLimit = Long.MAX_VALUE;
                for (Map.Entry<Long, Owed> entry : this.doneFiredMap.entrySet()) {
                    if (entry.getValue().since() >= firedDoneLimit) continue;
                    firedDoneLimit = entry.getValue().since();
                    immutablePosValue = entry.getKey();
                }
                this.doneFiredMap.remove(immutablePosValue);
            }
        }
    }

   private static boolean canEyeEntity(Box box, Vec3d vec, List<VecBlockingData> list) {
      if (vec != null && BlockEntityUtils.getMinMax(vec, box) <= 4.5) {
         return true;
      } else if (list == null) {
         return false;
      } else {
         for (VecBlockingData vecBlockingData : list) {
            Vec3d vec3d = vecBlockingData == null
               ? null
               : (vecBlockingData.eye() != null ? vecBlockingData.eye() : (vecBlockingData.entity() != null ? vecBlockingData.entity().getEyePos() : null));
            if (vec3d != null && BlockEntityUtils.getMinMax(vec3d, box) <= 4.5) {
               return true;
            }
         }

         return false;
      }
   }

    public String getReplace() {
        return this.hit != null && !this.hit.isBlank() ? this.hit.trim().replace(' ', '_') : "-";
    }

    static boolean canFlag(RefBareData refBareData, float staleOwedLimit, float staleOwedValue, float routedPartialValue) {
        return refBareData != null && refBareData.canFlag(staleOwedLimit, staleOwedValue, Float.isFinite(routedPartialValue) && routedPartialValue > 0.0f && staleOwedLimit >= routedPartialValue);
    }

    private boolean canClicksTarget(SelfPopData selfPopData, PosBlockUtilsSelf.Plan plan) {
        VecBlockingData target = selfPopData.target();
        if (target != null && target.entity() != null && plan != null && plan.anchor() != null && plan.steady()) {
            boolean clicksTargetFlag = StaleOwed.canFlag(target.onGround(), target.velocity() == null ? 0.0 : target.velocity().y);
            int clicksTargetValue = IframeComboUtils.getValue(plan.turn());
            if (!StaleOwed.canFlag(plan.clicks(), selfPopData.targetReadyIn(), clicksTargetValue, clicksTargetFlag)) {
                return false;
            }
            int valueForInt = StaleOwed.getValueForInt(plan.clicks(), clicksTargetValue);
            float minTargetDamage = Math.min(plan.targetDamage(), this.getArmorEntity(target, plan.anchor(), StaleOwed.getValue(valueForInt, selfPopData.targetReadyIn())));
            float staleOwedBound = this.data2Idle == null ? 3.0f : this.data2Idle.minDamage();
            return StaleOwed.canFlag(minTargetDamage, StaleOwed.getCalibration(target), staleOwedBound, false);
        }
        return false;
    }

    public BlockPos getNether() {
        return this.isGoneKill() ? this.nether.getImmutable() : null;
    }

    static boolean canFlag(RefBareData refBareData, float staleOwedValue, float full, float staleOwedValue3, float staleOwedValue4, boolean staleOwedFlag, boolean staleOwedFlag2, boolean staleOwedFlag3, boolean staleOwedFlag4) {
        if (refBareData == null || !refBareData.canBare(refBareData.getBareRef(staleOwedValue, full), staleOwedValue3, refBareData.canBareBehind(staleOwedFlag2, staleOwedFlag))) {
            return false;
        }
        if (staleOwedFlag) {
            return true;
        }
        return staleOwedFlag3 && refBareData.canBareRef(staleOwedValue, full) ? true : staleOwedFlag4 && refBareData.canRef(staleOwedValue4, false, staleOwedValue, full, false);
    }

    public Vec3d getVecPos(SelfPopData selfPopData, ComboTradeData comboTradeData, CenterVecData centerVecData) {
        if (!this.nether.isCoverArmedType() && selfPopData != null && comboTradeData != null && selfPopData.target() != null) {
            PosBlockUtilsSelf.Plan posBlockData = this.posBlockData;
            if (posBlockData == null || posBlockData.anchor() == null || this.formatGlowstoneSneaking(selfPopData) != null) {
                return null;
            }
            if (!StaleOwed.canAnchorAvailable(selfPopData, comboTradeData, centerVecData)) {
                return null;
            }
            BlockPos blockPos = posBlockData.anchor();
            long idleTime = this.clientInstance.getTime();
            if (this.idleTimeVecPos == idleTime && blockPos.equals((Object)this.blockPos)) {
                return this.vecPosVec3d;
            }
            this.idleTimeVecPos = idleTime;
            this.blockPos = blockPos;
            this.vecPosVec3d = this.getPos(posBlockData);
            return this.vecPosVec3d;
        }
        return null;
    }

    static Vec3d getPosFloored(VecBlockingData vecBlockingData, AbsorptionPosData absorptionPosData, ClientWorld world) {
        if (vecBlockingData != null && absorptionPosData != null && world != null && absorptionPosData.pos() != null && vecBlockingData.onGround()) {
            Vec3d vec3d;
            BowGappleType main = vecBlockingData.main();
            if (main != BowGappleType.CRYSTAL && main != BowGappleType.OBSIDIAN && main != BowGappleType.ANCHOR && main != BowGappleType.GLOWSTONE) {
                return null;
            }
            Vec3d vec3d2 = vec3d = vecBlockingData.serverPos() != null ? vecBlockingData.serverPos() : vecBlockingData.pos();
            if (vec3d == null) {
                return null;
            }
            if (!IframeComboUtils.canFlag(BlockStateUtilsDirections.getOffsetDirections((World)world, BlockPos.ofFloored((double)vec3d.x, (double)(vec3d.y + 0.001), (double)vec3d.z)), true)) {
                return null;
            }
            double deltaX = absorptionPosData.pos().x - vec3d.x;
            double deltaZ = absorptionPosData.pos().z - vec3d.z;
            double hypot = Math.hypot(deltaX, deltaZ);
            return hypot > 1.0E-6 && !(hypot > 6.0) ? new Vec3d(deltaX / hypot, 0.0, deltaZ / hypot) : null;
        }
        return null;
    }

    static int getValue(UnsafeCharge.Phase phase, int staleOwedLimit) {
        if (phase == null) {
            return 0;
        }
        return switch (phase) {
            case UnsafeCharge.Phase.PLACE -> {
                if (staleOwedLimit < 0) {
                    yield 3;
                }
                yield 2;
            }
            case UnsafeCharge.Phase.COVER, UnsafeCharge.Phase.CHARGE -> {
                if (staleOwedLimit >= 1) {
                    yield 1;
                }
                yield 2;
            }
            case UnsafeCharge.Phase.ARMED, UnsafeCharge.Phase.DETONATE -> 1;
            default -> 0;
        };
    }

    public PosBlockUtilsSelf.Plan getPosBlockData() {
        return this.posBlockData;
    }

    public boolean canHitStart(SelfPopData data) {
        if (!this.nether.isCoverArmedType() && data != null && data.target() != null) {
            this.hitStartSelfPopData = data;
            if (this.formatGlowstoneSneaking(data) != null) {
                return false;
            }
            if (this.canOwedVetoed(data)) {
                return true;
            }
            this.handleIdleVetoed(data);
            PosBlockUtilsSelf.Plan posBlockData = this.posBlockData;
            if (posBlockData == null) {
                return false;
            }
            VecBlockingData target = data.target();
            if (!StaleOwed.canTerminator(data) && data.targetReadyIn() > StaleOwed.getValue(posBlockData.prepTicks(), StaleOwed.canFlag(target.main(), target.off()))) {
                this.hit = "wait";
                return false;
            }
            PosBlockUtilsSelf.Plan vetoedWeak = this.getVetoedWeak(data, posBlockData);
            if (vetoedWeak == null) {
                this.hit = "no plan";
                return false;
            }
            boolean clicksTarget = this.canClicksTarget(data, vetoedWeak);
            if (this.canFreshTaken(data) && !clicksTarget) {
                this.hit = HIT;
                return false;
            }
            this.killGoneFlag = false;
            if (this.canStartSneaking(data, vetoedWeak, clicksTarget)) {
                return true;
            }
            if (vetoedWeak.anchor() != null) {
                this.forcedRefusedMap.put(vetoedWeak.anchor().asLong(), ConnectionTimeUtils.getTimeTimeMillis() + 3000L);
            }
            this.posBlockData = null;
            this.hit = "can't start";
            return false;
        }
        return false;
    }

    private void handleGoneKill(BlockPos pos, String hit, boolean goneKillFlag) {
        this.entityIdleTime = ClientThreadUtils.getTime();
        if (goneKillFlag && pos != null) {
            this.forcedRefusedMap.put(pos.asLong(), ConnectionTimeUtils.getTimeTimeMillis() + 3000L);
            this.forcedRefusedStrikeMap.remove(pos.asLong());
        } else {
            this.handleForcedRefused(pos);
        }
        this.nether.updateUnsafeCharge();
        this.posBlockData = null;
        this.vetoedDoneFlag = false;
        this.killGoneFlag = false;
        this.netherDoneActive = false;
        this.startIdleTime = Long.MIN_VALUE;
        this.hit = hit;
    }

    private boolean canPosBlock(BlockPos pos) {
        return this.blockPosForcedPos != null && pos != null && pos.equals((Object)this.blockPosForcedPos) && ConnectionTimeUtils.getTimeTimeMillis() <= this.netherDoneValue;
    }

    private BlockPos getFiredInstance(SelfPopData selfPopData) {
        if (selfPopData == null) {
            return null;
        }
        if (this.lastPopTick == selfPopData.tick()) {
            this.handleOwedPlan(this.firedFire);
            return this.longValue;
        }
        this.lastPopTick = selfPopData.tick();
        this.longValue = null;
        this.firedFire = Fire.INSTANCE;
        this.owedAmountFired = 0.0;
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (!this.doneFiredMap.isEmpty() && selfPopData.target() != null && selfPopData.target().entity() != null && player != null && MinecraftClient.getInstance().world != null) {
            long tick = selfPopData.tick();
            this.doneFiredMap.entrySet().removeIf(entry -> BlockPosUtilsRespawn.getChargesRespawn(BlockPos.fromLong((long)((Long)entry.getKey()))) < 0 || tick - ((Owed)entry.getValue()).since() > 200L);
            Vec3d eyePos = player.getEyePos();
            double rangeInteraction = BlockPosUtilsRespawn.getRangeInteraction();
            Vec3d entityPos = selfPopData.target().entity().getEntityPos();
            ArrayList<Object> arrayList = new ArrayList<Object>(this.doneFiredMap.size());
            for (Map.Entry<Long, Owed> entryItem : this.doneFiredMap.entrySet()) {
                BlockPos blockPos = BlockPos.fromLong((long)entryItem.getKey());
                Owed owed = entryItem.getValue();
                if (tick < owed.retryAt() || this.canPosBlock(blockPos) || BlockEntityUtils.getMinMax(eyePos, BlockEntityUtils.getBoxForBlockPos(blockPos)) > rangeInteraction || this.predicate != null && this.predicate.test(Vec3d.ofCenter((Vec3i)blockPos))) continue;
                arrayList.add(entryItem);
            }
            arrayList.sort(Comparator.comparingDouble(his -> Vec3d.ofCenter((Vec3i)BlockPos.fromLong((long)((Long)((Map.Entry)his).getKey()))).squaredDistanceTo(entityPos)));
            int firedCounter = 0;
            for (Map.Entry entry2 : (Iterable<Map.Entry>)(Object)(arrayList)) {
                BlockPos longValue = BlockPos.fromLong((long)((Long)entry2.getKey()));
                Owed staleOwedOwed = (Owed)entry2.getValue();
                if (firedCounter >= 2) break;
                ++firedCounter;
                if (!this.canTimeTick(selfPopData, longValue, staleOwedOwed.since())) continue;
                Fire data = this.tickFireMap.get(longValue.asLong());
                float[] wrapDegrees = MathClampUtils.getWrapDegrees(eyePos, Vec3d.ofCenter((Vec3i)longValue));
                double owedAmount = BoxLengthUtils.getAmount(this.clientInstance.getAmount(), this.clientInstance.getAmountFloat(), wrapDegrees[0], wrapDegrees[1]);
                if (StaleOwed.canFlag(owedAmount, data.pops()) || BlockHitResolver.findNearestRotationHit(longValue, rangeInteraction, this.clientInstance.getAmount(), this.clientInstance.getAmountFloat()) == null || this.longValue != null && !(data.dealt() > this.firedFire.dealt())) continue;
                this.longValue = longValue;
                this.firedFire = data;
                this.owedAmountFired = owedAmount;
            }
            this.handleOwedPlan(this.firedFire);
            return this.longValue;
        }
        return null;
    }

    private boolean canEntityArmor(SelfPopData selfPopData, BlockPos pos) {
        if (selfPopData != null && pos != null && selfPopData.tick() == this.clientInstance.getTime() && selfPopData.targetReadyIn() > 0) {
            VecBlockingData target = selfPopData.target();
            if (target != null && target.entity() != null) {
                float lastScaledTaken = target.lastScaledTaken();
                if (Float.isFinite(lastScaledTaken) && !(lastScaledTaken >= Float.MAX_VALUE)) {
                    float boxBounding = EntityCenterUtils.getBoxBounding(target.entity(), null, pos, null);
                    PosBlockUtilsBonus.Armor armor = target.armor() != null ? target.armor() : BlockEntityUtils.getAttributeArmor(target.entity());
                    float toughnessEpf = PosBlockUtilsBonus.getToughnessEpf(Math.max(0.0f, boxBounding - lastScaledTaken), armor);
                    return StaleOwed.canFlag(toughnessEpf, StaleOwed.getCalibration(target));
                }
                return false;
            }
            return false;
        }
        return false;
    }

    public boolean isGoneKill() {
        return this.killGoneFlag && this.nether.isCoverArmedType();
    }

    public BlockPos getNetherBlockPos() {
        return this.nether.isCoverArmedType() ? this.nether.getImmutable() : null;
    }

    static long getTime(long staleOwedValue, int staleOwedValue2, int staleOwedBound) {
        return staleOwedValue + (long)StaleOwed.getValueForInt(staleOwedValue2, staleOwedBound) + 2L;
    }

    public UnsafeCharge.Phase getNetherPhase() {
        return this.nether.getCoverArmedType();
    }

    static boolean canFlag(int staleOwedValue, int staleOwedValue2) {
        return StaleOwed.canFlag(staleOwedValue, staleOwedValue2, 0, false);
    }

    public boolean isNetherCharge() {
        return this.nether.isCoverArmedType() && (this.nether.getCoverArmedType() == UnsafeCharge.Phase.PLACE || this.nether.getCoverArmedType() == UnsafeCharge.Phase.COVER || this.nether.getCoverArmedType() == UnsafeCharge.Phase.CHARGE);
    }

    private boolean canFlooredCenter(ClientPlayerEntity player, ClientWorld world) {
        Vec3d eyePos = player.getEyePos();
        double rangeInteraction = BlockPosUtilsRespawn.getRangeInteraction();
        int flooredCenterLimit = (int)Math.ceil(rangeInteraction);
        BlockPos floored = BlockPos.ofFloored((Position)eyePos);
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int i = -flooredCenterLimit; i <= flooredCenterLimit; ++i) {
            for (int j = -flooredCenterLimit; j <= flooredCenterLimit; ++j) {
                for (int k = -flooredCenterLimit; k <= flooredCenterLimit; ++k) {
                    mutable.set(floored.getX() + i, floored.getY() + j, floored.getZ() + k);
                    if (!world.getBlockState((BlockPos)mutable).isOf(Blocks.RESPAWN_ANCHOR) || BlockPosUtilsRespawn.getChargesRespawn((BlockPos)mutable) <= 0 || Vec3d.ofCenter((Vec3i)mutable).distanceTo(eyePos) > rangeInteraction + 0.5 || this.canForcedPos((BlockPos)mutable) && !this.canFiredDone((BlockPos)mutable)) continue;
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean canInstantOwed(String instantOwedText) {
        return INSTANT.equals(instantOwedText) || UNPLACED.equals(instantOwedText) || PLACED.equals(instantOwedText) || ARMED.equals(instantOwedText) || OWED.equals(instantOwedText);
    }

    public void updateIdleTime() {
        this.nether.updateUnsafeCharge();
        this.forcedRefusedMap.clear();
        this.forcedRefusedStrikeMap.clear();
        this.doneFiredMap.clear();
        this.tickFireMap.clear();
        this.tickIdle = Long.MIN_VALUE;
        this.lastPopTick = Long.MIN_VALUE;
        this.longValue = null;
        this.firedFire = Fire.INSTANCE;
        this.owedAmountFired = 0.0;
        this.blockPosForcedPos = null;
        this.netherDoneValue = Long.MIN_VALUE;
        this.idleTimeVecPos = Long.MIN_VALUE;
        this.blockPos = null;
        this.vecPosVec3d = null;
        this.staleNetherValue = Long.MIN_VALUE;
        this.startIdleTime = Long.MIN_VALUE;
        this.posBlockData = null;
        this.vetoedDoneFlag = false;
        this.idleWeakTime = Long.MIN_VALUE;
        this.idleOwedValue = -1;
        this.hit = "idle";
        this.idleTime = Long.MIN_VALUE;
        this.blockPosIdle = null;
        this.entityIdleTime = Long.MIN_VALUE;
        this.killGoneFlag = false;
        this.netherDoneActive = false;
        this.idleValue = -1;
        this.predicate = null;
        this.data2Idle = null;
        this.hitStartSelfPopData = null;
    }

    public boolean isNether() {
        return this.nether.isCoverArmedType();
    }

    static boolean canFlag(boolean staleOwedFlag, int staleOwedValue, int staleOwedValue2, long staleOwedLimit, long staleOwedValue3) {
        return !staleOwedFlag || staleOwedValue != staleOwedValue2 || staleOwedValue3 < staleOwedLimit || staleOwedValue3 - staleOwedLimit >= 4L;
    }

    private static boolean canDamageTarget(VecBlockingData vecBlockingData, PosBlockUtilsSelf.Plan plan) {
        return vecBlockingData != null && plan != null && plan.targetDamage() >= vecBlockingData.getHealthTrusted();
    }

    private boolean canForcedPos(BlockPos pos) {
        if (pos == null) {
            return false;
        }
        if (this.blockPosForcedPos != null && ConnectionTimeUtils.getTimeTimeMillis() > this.netherDoneValue) {
            this.blockPosForcedPos = null;
        }
        if (this.blockPosForcedPos != null && pos.equals((Object)this.blockPosForcedPos)) {
            return true;
        }
        Long forcedrefusedmap = this.forcedRefusedMap.get(pos.asLong());
        if (forcedrefusedmap == null) {
            return false;
        }
        if (ConnectionTimeUtils.getTimeTimeMillis() >= forcedrefusedmap) {
            this.forcedRefusedMap.remove(pos.asLong());
            return false;
        }
        return true;
    }

    public StaleOwed(ClientInstance clientInstance, HotbarSlotSwitcher sneaking) {
        this.tickFireMap = new HashMap<Long, Fire>();
        this.tickIdle = Long.MIN_VALUE;
        this.lastPopTick = Long.MIN_VALUE;
        this.firedFire = Fire.INSTANCE;
        this.netherDoneValue = Long.MIN_VALUE;
        this.idleTimeVecPos = Long.MIN_VALUE;
        this.staleNetherValue = Long.MIN_VALUE;
        this.startIdleTime = Long.MIN_VALUE;
        this.idleWeakTime = Long.MIN_VALUE;
        this.idleTime = Long.MIN_VALUE;
        this.entityIdleTime = Long.MIN_VALUE;
        this.clientInstance = clientInstance;
        this.sneaking = sneaking;
        this.nether = new UnsafeCharge(clientInstance);
    }

    static boolean canFlag(float staleOwedLimit, float staleOwedLimit2, float staleOwedValue, boolean staleOwedFlag, int staleOwedValue2, boolean selfTakenFlag, boolean staleOwedFlag3, boolean staleOwedFlag4, boolean staleOwedFlag5, boolean staleOwedFlag6, boolean staleOwedFlag7, boolean staleOwedFlag8, boolean staleOwedFlag9, float staleOwedValue3) {
        boolean staleOwedFlag11;
        boolean staleOwedFlag10;
        boolean bl = staleOwedFlag10 = staleOwedLimit >= staleOwedValue - 1.0f;
        if (staleOwedFlag10) {
            if (!staleOwedFlag) {
                return false;
            }
            if (staleOwedFlag3) {
                return true;
            }
            return staleOwedValue2 <= 1 ? false : selfTakenFlag || staleOwedFlag5 && staleOwedFlag6 && staleOwedFlag7;
        }
        boolean bl2 = staleOwedFlag11 = selfTakenFlag && staleOwedFlag3;
        if (!staleOwedFlag9 && staleOwedLimit2 > staleOwedValue3 && !staleOwedFlag11) {
            return false;
        }
        if (!staleOwedFlag) {
            float f = staleOwedFlag9 ? 2.0f : 4.0f;
            if (staleOwedLimit > staleOwedValue - f && !staleOwedFlag11) {
                return false;
            }
        }
        return !(selfTakenFlag || staleOwedFlag5 || staleOwedLimit2 <= 0.1f) ? staleOwedFlag7 && staleOwedFlag8 : true;
    }

    static int getMax(int staleOwedValue) {
        return Math.max(0, staleOwedValue - 1);
    }

    private PosBlockUtilsSelf.Plan getVetoedWeak(SelfPopData selfPopData, PosBlockUtilsSelf.Plan vetoedWeak) {
        if (!StaleOwed.canFlag(this.idleWeakTime, selfPopData.tick())) {
            return vetoedWeak;
        }
        this.vetoedDoneFlag = false;
        this.handleIdleVetoed(selfPopData);
        return this.posBlockData;
    }

    private boolean canTargetDamage(SelfPopData selfPopData, PosBlockUtilsSelf.Plan plan) {
        VecBlockingData target = selfPopData.target();
        if (target != null && target.entity() != null && plan.anchor() != null) {
            float minTargetDamage = Math.min(plan.targetDamage(), this.getArmorEntity(target, plan.anchor(), StaleOwed.getValue(plan.prepTicks(), selfPopData.targetReadyIn())));
            RefBareData selfPop = selfPopData.getSelfPop();
            if (selfPop.on()) {
                return StaleOwed.canFlag(selfPop, minTargetDamage, plan.knock(), StaleOwed.getCalibration(target));
            }
            float targetDamageValue = this.data2Idle == null ? 3.0f : this.data2Idle.minDamage();
            return StaleOwed.canFlag(minTargetDamage, StaleOwed.getCalibration(target), targetDamageValue, false);
        }
        return false;
    }

    static int getValueForInt(int staleOwedValue, int staleOwedBound) {
        return Math.max(0, staleOwedBound) + Math.max(0, staleOwedValue - 1) * 2;
    }

    private PosBlockUtilsSelf.Plan getOwedAmount(BlockPos pos, float owedValue) {
        int chargesRespawn = BlockPosUtilsRespawn.getChargesRespawn(pos);
        int posBlockBound = chargesRespawn >= 1 ? 1 : 2;
        return new PosBlockUtilsSelf.Plan(pos, null, false, chargesRespawn, this.owedAmount, this.costOwedPlan, this.fireFullAmount, this.fireFullAmount >= owedValue - 1.0f, this.kills, posBlockBound, PosBlockUtilsSelf.getValue(posBlockBound), this.owedAmount);
    }

    public boolean canNether(BlockPos pos) {
        BlockPos nether = this.getNether();
        return nether != null && pos != null && !nether.equals((Object)pos) && StaleOwed.canPlace(this.nether.getCoverArmedType(), BlockPosUtilsRespawn.getChargesRespawn(nether));
    }

    static boolean canFlag(double staleOwedValue, boolean staleOwedFlag) {
        return !staleOwedFlag && !(staleOwedValue <= 60.0);
    }

    static boolean canFlag(boolean staleOwedFlag, double staleOwedValue) {
        return staleOwedFlag || Double.isFinite(staleOwedValue) && staleOwedValue <= 0.0;
    }

    public int getIdleValue() {
        return this.idleValue;
    }

    private Vec3d getPos(PosBlockUtilsSelf.Plan plan) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player != null && MinecraftClient.getInstance().world != null) {
            BlockPos anchor = plan.anchor();
            float posValue = this.clientInstance.getAmount();
            float amountFloat = this.clientInstance.getAmountFloat();
            double amountDouble = this.clientInstance.getAmountDouble();
            if (plan.placeAnchor() && BlockPosUtilsRespawn.getChargesRespawn(anchor) < 0) {
                Vec3d eyePos = player.getEyePos();
                BlockHitResult blockHitResult = null;
                double posLimit = Double.MAX_VALUE;
                for (Direction direction : posDirections) {
                    float[] wrapDegrees;
                    double posValue4;
                    BlockHitResult eyeInstance;
                    Direction opposite;
                    BlockPos offset = anchor.offset(direction);
                    if (BlockPosUtilsRespawn.canReplaceableAir(offset) || !BlockEntityUtils.canBlockSquare(offset, opposite = direction.getOpposite()) || (eyeInstance = BlockHitResolver.findBlockHitAmongFaces(offset, new Direction[]{opposite}, opposite, amountDouble, posValue, amountFloat)) == null || !((posValue4 = BoxLengthUtils.getAmount(posValue, amountFloat, (wrapDegrees = MathClampUtils.getWrapDegrees(eyePos, eyeInstance.getPos()))[0], wrapDegrees[1])) < posLimit)) continue;
                    posLimit = posValue4;
                    blockHitResult = eyeInstance;
                }
                if (blockHitResult == null) {
                    return null;
                }
                BlockHitResult posCenter = BlockHitResolver.chooseLessRotationHit(blockHitResult, new Direction[]{blockHitResult.getSide()}, blockHitResult.getSide(), amountDouble, posValue, amountFloat, anchor, HumanAimRotator.getMaxStepDegrees());
                return posCenter == null ? null : posCenter.getPos();
            }
            BlockHitResult chooseLessRotationHit = BlockHitResolver.chooseLessRotationHit(BlockHitResolver.findNearestRotationHit(anchor, amountDouble, posValue, amountFloat), posDirections, null, amountDouble, posValue, amountFloat, anchor, HumanAimRotator.getMaxStepDegrees());
            return chooseLessRotationHit == null ? null : chooseLessRotationHit.getPos();
        }
        return null;
    }

    static boolean canFlag(double staleOwedLimit, double staleOwedValue) {
        return staleOwedLimit > staleOwedValue + 0.5;
    }

    private void handleGoneKill(BlockPos pos, String goneKillText) {
        this.entityIdleTime = ClientThreadUtils.getTime();
        this.nether.updateUnsafeCharge();
        this.posBlockData = null;
        this.vetoedDoneFlag = false;
        this.killGoneFlag = false;
        this.netherDoneActive = false;
        this.startIdleTime = Long.MIN_VALUE;
        this.hit = "owed:" + goneKillText;
    }

    public boolean isNetherFlag() {
        return StaleOwed.canDetonateCharge(this.nether.getCoverArmedType());
    }

    public CaseMaxData getNetherOwed(SelfPopData data, ComboTradeData data2, Predicate<Vec3d> predicate) {
        BlockPos firedInstance;
        this.predicate = predicate;
        this.data2Idle = data2;
        this.hitStartSelfPopData = data;
        String hit = this.formatGlowstoneSneaking(data);
        if (hit != null) {
            this.hit = hit;
            return CaseMaxData.getCaseMaxData(SurroundKitType.ANCHOR, hit);
        }
        if (this.nether.isCoverArmedType() && this.canStaleNether(data)) {
            return CaseMaxData.getCaseMaxData(SurroundKitType.ANCHOR, this.hit);
        }
        if (this.nether.isCoverArmedType() && !this.netherDoneActive && StaleOwed.canPlace(this.nether.getCoverArmedType(), BlockPosUtilsRespawn.getChargesRespawn(this.nether.getImmutable())) && (firedInstance = this.getFiredInstance(data)) != null && !firedInstance.equals((Object)this.nether.getImmutable())) {
            this.nether.updateUnsafeCharge();
            this.posBlockData = null;
            this.vetoedDoneFlag = false;
            this.killGoneFlag = false;
        }
        if (this.nether.isCoverArmedType()) {
            PosBlockUtilsSelf.Plan posBlockData = this.posBlockData;
            double netherOwedValue = posBlockData == null ? 0.0 : posBlockData.value();
            BlockPos immutable = this.nether.getImmutable();
            int staleOwedValue = immutable == null ? -1 : BlockPosUtilsRespawn.getChargesRespawn(immutable);
            int netherOwedValue3 = !this.netherDoneActive && StaleOwed.canPlace(this.nether.getCoverArmedType(), staleOwedValue) && this.nether.isArmedCoverFlag() ? 10 : Math.min(this.nether.getPosBlock(), 9);
            return new CaseMaxData(SurroundKitType.ANCHOR, true, netherOwedValue, netherOwedValue3, posBlockData != null && StaleOwed.canDamageTarget(data.target(), posBlockData), posBlockData != null && posBlockData.kills(), StaleOwed.formatArmedUnplaced(this.netherDoneActive, this.nether.getCoverArmedType(), staleOwedValue));
        }
        BlockPos firedInstance2 = this.getFiredInstance(data);
        if (firedInstance2 != null) {
            this.hit = OWED;
            return new CaseMaxData(SurroundKitType.ANCHOR, true, Math.max(this.owedAmount, 0.25f), IframeComboUtils.getValue(this.owedAmountFired), this.owedPlanFlag, this.kills, OWED);
        }
        VecBlockingData target = data.target();
        this.handleIdleVetoed(data);
        PosBlockUtilsSelf.Plan plan = this.posBlockData;
        if (plan == null) {
            this.hit = "no plan";
            return CaseMaxData.getCaseMaxData(SurroundKitType.ANCHOR, this.hit);
        }
        boolean freshTaken = this.canFreshTaken(data);
        if (freshTaken && !this.canClicksTarget(data, plan)) {
            this.hit = HIT;
            return CaseMaxData.getCaseMaxData(SurroundKitType.ANCHOR, this.hit);
        }
        int powBound = StaleOwed.canTerminator(data) ? 0 : Math.max(0, data.targetReadyIn() - plan.prepTicks());
        double netherOwedValue5 = data.getSelfPop().getAmount(plan.value() * (double)PosBlockUtilsBonus.getPow(powBound));
        String string = this.hit = freshTaken ? INSTANT : "ok";
        if (!freshTaken && plan.dig() > 0) {
            this.hit = DIG;
        }
        return new CaseMaxData(SurroundKitType.ANCHOR, true, netherOwedValue5, plan.prepTicks(), StaleOwed.canDamageTarget(target, plan), plan.kills(), this.hit);
    }

    private boolean canVelocityTarget(SelfPopData selfPopData) {
        VecBlockingData target = selfPopData.target();
        return target != null && selfPopData.targetReadyIn() <= 5 && StaleOwed.canFlag(target.onGround(), target.velocity() == null ? 0.0 : target.velocity().y);
    }

    static CarefulBalancedType getCfgPlaystyle(SelfPopData selfPopData) {
        return selfPopData != null && selfPopData.cfg() != null && selfPopData.cfg().playstyle() != null ? selfPopData.cfg().playstyle() : CarefulBalancedType.TERMINATOR;
    }

    private static boolean canGlowstoneAnchor(BowGappleType bowGappleType) {
        return bowGappleType == BowGappleType.GLOWSTONE || bowGappleType == BowGappleType.ANCHOR;
    }

    static boolean canAnchorAvailable(SelfPopData selfPopData, ComboTradeData comboTradeData, CenterVecData centerVecData) {
        if (comboTradeData.lane() == SurroundKitType.ANCHOR) {
            return true;
        }
        if (centerVecData != null) {
            return centerVecData.lane() == SurroundKitType.ANCHOR && centerVecData.anchor() == null;
        }
        if (comboTradeData.lane() != SurroundKitType.NONE) {
            return false;
        }
        CaseMaxData options = selfPopData.getOptions(SurroundKitType.ANCHOR);
        if (options.available() && Double.isFinite(options.value())) {
            CaseMaxData options2 = selfPopData.getOptions(SurroundKitType.CRYSTAL);
            CaseMaxData options3 = selfPopData.getOptions(SurroundKitType.MELEE);
            return (!options2.available() || options.value() >= options2.value()) && (!options3.available() || options.value() >= options3.value());
        }
        return false;
    }

    private boolean canTimeTick(SelfPopData selfPopData, BlockPos pos, long tickValue) {
        if (selfPopData != null && pos != null) {
            Fire fire;
            if (this.tickIdle != selfPopData.tick()) {
                this.tickFireMap.clear();
                this.tickIdle = selfPopData.tick();
            }
            if ((fire = this.tickFireMap.get(pos.asLong())) == null) {
                fire = this.getSelfTaken(selfPopData, pos, tickValue);
                this.tickFireMap.put(pos.asLong(), fire);
            }
            this.handleOwedPlan(fire);
            return fire.ok();
        }
        return false;
    }

    static boolean canFlagForLong(long staleOwedLimit, long staleOwedValue) {
        return staleOwedLimit != Long.MIN_VALUE && staleOwedValue <= staleOwedLimit;
    }

    public boolean isIdleEntity() {
        return this.entityIdleTime == ClientThreadUtils.getTime();
    }

    static boolean canStaleAway(String staleAwayText) {
        return STALE_FAR.equals(staleAwayText) || STALE_REACH.equals(staleAwayText) || STALE_AWAY.equals(staleAwayText);
    }

    private int getSneakingTotem(SelfPopData selfPopData, PosBlockUtilsSelf.Plan plan) {
        boolean sneakingTotemFlag;
        boolean bl = sneakingTotemFlag = selfPopData.self() != null && selfPopData.self().totemConfirmed();
        if (plan.needsTotem() && !sneakingTotemFlag) {
            int selectedSlot = this.sneaking.findSlotMatching(stack -> stack.isOf(Items.TOTEM_OF_UNDYING), true);
            return selectedSlot >= 0 && !AutoInventoryTotem.isSlotInPendingSwap(selectedSlot) ? selectedSlot : -1;
        }
        int slotMatching = this.sneaking.findSlotMatching(InventoryStackUtilsEmpty::canSwordsEmpty, false);
        return slotMatching >= 0 ? slotMatching : this.sneaking.findSlotMatching(BlockPosUtilsRespawn::canRespawnGlowstone, false);
    }

    private void handleIdleVetoed(SelfPopData selfPopData) {
        long idleWeakTime = selfPopData.tick();
        int idleOwedValue = selfPopData.target().id();
        if (StaleOwed.canFlag(this.vetoedDoneFlag, this.idleOwedValue, idleOwedValue, this.idleWeakTime, idleWeakTime)) {
            PosBlockUtilsSelf.Plan posBlockData = this.getPosBlockData(selfPopData, null, true);
            this.posBlockData = posBlockData != null && this.canTargetDamage(selfPopData, posBlockData) ? posBlockData : null;
            this.vetoedDoneFlag = true;
            this.idleWeakTime = idleWeakTime;
            this.idleOwedValue = idleOwedValue;
        }
    }

    private PosBlockUtilsSelf.Plan getSelfCalibration(SelfPopData selfPopData, BlockPos pos, boolean selfCalibrationFlag, BlockEntityUtils.Predicted predicted) {
        MinecraftClient instance = MinecraftClient.getInstance();
        ClientPlayerEntity player = instance.player;
        ClientWorld world = instance.world;
        VecBlockingData target = selfPopData.target();
        AbsorptionPosData self = selfPopData.self();
        if (player != null && world != null && target != null && target.entity() != null && self != null) {
            RefBareData selfPop;
            boolean allowTotemTrade2;
            float maxSelfDamage2;
            int selfCalibrationValue = Math.max(2, Math.min(8, selfPopData.targetReadyIn()));
            BlockEntityUtils.Predicted predicted2 = predicted != null ? predicted : BlockEntityUtils.getInterpolatorInstance(target.entity(), selfCalibrationValue, false, true);
            BlockEntityUtils.Predicted predicted3 = self.pos() != null && self.box() != null ? new BlockEntityUtils.Predicted(self.pos(), self.box()) : null;
            Vec3d posFloored = StaleOwed.getPosFloored(target, self, world);
            ComboTradeData data2Idle07 = this.data2Idle;
            BonusLevelData minData = BonusLevelData.getMinData();
            if (data2Idle07 != null) {
                float v = data2Idle07.weights() == null ? minData.offWeight() : data2Idle07.weights().off();
                minData = minData.getBonusLevelForFloat(data2Idle07.minDamage()).getBonusLevelPlanCone(data2Idle07.selfWeight()).getBonusLevel(v);
                maxSelfDamage2 = data2Idle07.maxSelfDamage();
                allowTotemTrade2 = data2Idle07.allowTotemTrade();
            } else {
                maxSelfDamage2 = UnplacedAntiUtils.getBareRef(self.health(), self.absorption(), self.totemConfirmed(), selfPopData.ticksSinceOwnPop(), 11.0f, selfPopData.getSelfPop());
                allowTotemTrade2 = false;
            }
            if (StaleOwed.canCfgPlaystyle(selfPopData)) {
                minData = minData.getBonusLevel(selfPopData.selfSpent(), false);
            }
            if ((selfPop = selfPopData.getSelfPop()).on()) {
                minData = minData.getBonusLevel(selfPop).getBonusLevelPlanCone(selfPop.getAmount(minData.selfWeight()));
            }
            float selfCalibrationDivisor = target.calibration() > 0.0f && Float.isFinite(target.calibration()) ? target.calibration() : 1.0f;
            int selectedSlot = this.sneaking.findSlotMatching(stack -> stack.isOf(Items.RESPAWN_ANCHOR), false);
            int slotMatching = this.sneaking.findSlotMatching(stack2 -> stack2.isOf(Items.GLOWSTONE), false);
            int selfCalibrationValue4 = slotMatching < 0 ? 0 : StaleOwed.getInventoryGlowstone(player);
            Predicate<Vec3d> predicate = this.getPredicate(this.predicate, (ClientWorld)(selectedSlot < 0 ? world : null));
            PosBlockUtilsSelf.Request request = new PosBlockUtilsSelf.Request(target.entity(), predicted2, predicted3, this.clientInstance.getAmount(), this.clientInstance.getAmountFloat(), maxSelfDamage2, allowTotemTrade2, new PosBlockUtilsBonus.Window(selfPopData.targetReadyIn(), target.lastScaledTaken()), new PosBlockUtilsBonus.Window(selfPopData.selfClosedFor(), self.lastScaledTaken()), target.getHealthTrusted() / selfCalibrationDivisor, target.totemInHand(), selfCalibrationFlag, selfCalibrationValue4, minData, predicate, pos, posFloored);
            PosBlockUtilsSelf.Plan forcedImmutable = PosBlockUtilsSelf.getForcedImmutable(request);
            if (forcedImmutable == null || forcedImmutable.anchor() == null) {
                return null;
            }
            if (pos == null && this.canForcedPos(forcedImmutable.anchor())) {
                return null;
            }
            return !StaleOwed.canFlag(forcedImmutable.placeAnchor(), forcedImmutable.charges(), selectedSlot, slotMatching, this.getSneakingTotem(selfPopData, forcedImmutable)) ? null : forcedImmutable;
        }
        return null;
    }

    private void handleForcedRefused(BlockPos pos) {
        if (pos != null) {
            int staleOwedLimit;
            long forcedRefusedValue = ConnectionTimeUtils.getTimeTimeMillis();
            long long2 = pos.asLong();
            Strike strike = this.forcedRefusedStrikeMap.get(long2);
            int n = staleOwedLimit = strike != null && forcedRefusedValue < strike.until() ? strike.count() + 1 : 1;
            if (StaleOwed.canFlag(staleOwedLimit)) {
                this.forcedRefusedStrikeMap.remove(long2);
                this.forcedRefusedMap.put(long2, forcedRefusedValue + 3000L);
            } else {
                this.forcedRefusedStrikeMap.put(long2, new Strike(staleOwedLimit, forcedRefusedValue + 3000L));
            }
        }
    }

    public static boolean canTerminator(SelfPopData selfPopData) {
        return selfPopData != null && (selfPopData.getSelfPop().on() || StaleOwed.getCfgPlaystyle(selfPopData) == CarefulBalancedType.TERMINATOR);
    }

    public boolean isIdleTime() {
        return this.idleTime == ClientThreadUtils.getTime();
    }

    private static int getInventoryGlowstone(ClientPlayerEntity player) {
        int[] ints = new int[9];
        boolean[] booleans = new boolean[9];
        boolean[] selectedShieldFlags = new boolean[9];
        for (int i = 0; i < 9; ++i) {
            ItemStack stack = player.getInventory().getStack(i);
            ints[i] = stack.isOf(Items.GLOWSTONE) ? stack.getCount() : 0;
            booleans[i] = AutoInventoryTotem.wasTotemSlot(i);
            selectedShieldFlags[i] = AutoInventoryTotem.isSlotInPendingSwap(i);
        }
        return StaleOwed.getValue(ints, AutoInventoryTotem.getReserveSlotIfEnabled(), booleans, selectedShieldFlags);
    }

    private boolean canClientTaken(SelfPopData selfPopData, VecBlockingData vecBlockingData, BlockPos pos, int clientTakenValue) {
        LivingEntity entity = vecBlockingData.entity();
        float maxBoxBounding = Math.max(EntityCenterUtils.getBoxBounding(entity, null, pos, null), EntityCenterUtils.getBoxBounding(entity, BlockEntityUtils.getInterpolatorInstance(entity, clientTakenValue, false, true), pos, null));
        PosBlockUtilsBonus.Armor armor = vecBlockingData.armor() != null ? vecBlockingData.armor() : BlockEntityUtils.getAttributeArmor(entity);
        float scaledInstance = PosBlockUtilsBonus.getScaledInstance(maxBoxBounding, armor, new PosBlockUtilsBonus.Window(selfPopData.targetReadyIn(), vecBlockingData.lastScaledTaken()), clientTakenValue);
        float difficultyInstance = PosBlockUtilsBonus.getDifficultyInstance(maxBoxBounding, armor, 5.0f);
        float calibration = StaleOwed.getCalibration(vecBlockingData);
        if (selfPopData.getSelfPop().ref()) {
            int landTicks = Math.max(1, StaleOwed.getValue(this.nether.getCoverArmedType(), BlockPosUtilsRespawn.getChargesRespawn(pos)));
            float scaledInstance2 = PosBlockUtilsBonus.getScaledInstance(maxBoxBounding, armor, new PosBlockUtilsBonus.Window(selfPopData.targetReadyIn(), vecBlockingData.lastScaledTaken()), landTicks);
            this.clientInstance.handleAmountTime(scaledInstance2, difficultyInstance, Float.isFinite(calibration) && calibration > 0.0f && scaledInstance2 >= calibration, calibration, StaleOwed.getSelfInstance(selfPopData, pos, landTicks));
        } else {
            this.clientInstance.handle(scaledInstance, difficultyInstance, Float.isFinite(calibration) && calibration > 0.0f && scaledInstance >= calibration, calibration);
        }
        return StaleOwed.canFlag(selfPopData.getSelfPop(), scaledInstance, difficultyInstance, calibration);
    }

    public BlockPos getPosBlock() {
        return this.isIdleTime() ? this.blockPosIdle : null;
    }

    public String getHit() {
        return this.hit;
    }

    private String formatGlowstoneSneaking(SelfPopData selfPopData) {
        if (selfPopData == null || selfPopData.target() == null || selfPopData.target().entity() == null) {
            return "no target";
        }
        if (selfPopData.cfg() != null && !selfPopData.cfg().anchors()) {
            return "off";
        }
        if (!BlockPosUtilsRespawn.isRegistryWorld()) {
            return "nether";
        }
        if (this.nether.isCoverArmedType()) {
            return null;
        }
        MinecraftClient instance = MinecraftClient.getInstance();
        ClientPlayerEntity player = instance.player;
        ClientWorld world = instance.world;
        if (player != null && world != null) {
            if (player.getOffHandStack().isOf(Items.GLOWSTONE)) {
                return "glowstone in offhand";
            }
            if (!player.isSneaking() && !this.clientInstance.isSprintSneak()) {
                boolean glowstoneSneakingFlag2;
                boolean glowstoneSneakingFlag = this.sneaking.findSlotMatching(stack -> stack.isOf(Items.RESPAWN_ANCHOR), false) >= 0;
                boolean bl = glowstoneSneakingFlag2 = this.sneaking.findSlotMatching(stack2 -> stack2.isOf(Items.GLOWSTONE), false) >= 0;
                if (glowstoneSneakingFlag && glowstoneSneakingFlag2) {
                    return null;
                }
                if (!this.canFlooredCenter(player, world)) {
                    return glowstoneSneakingFlag ? "no glowstone" : "no anchors";
                }
                return null;
            }
            return "sneaking";
        }
        return "no world";
    }

    public List<BlockPos> getFiredPos(Vec3d vec, List<VecBlockingData> list) {
        boolean posBlock = this.canPosBlock(this.blockPosForcedPos);
        if (vec != null && (!this.doneFiredMap.isEmpty() || posBlock)) {
            SelfPopData hitStartSelfPopData02 = this.hitStartSelfPopData;
            LivingEntity livingEntity = hitStartSelfPopData02 != null && hitStartSelfPopData02.target() != null ? hitStartSelfPopData02.target().entity() : null;
            Vec3d vec3d = livingEntity == null ? null : livingEntity.getEyePos();
            double rangeInteractionOffset = BlockPosUtilsRespawn.getRangeInteraction() + 0.5;
            ArrayList<BlockPos> arrayList = new ArrayList<BlockPos>();
            for (long firedPosValue : this.doneFiredMap.keySet()) {
                Box box;
                BlockPos long2 = BlockPos.fromLong((long)firedPosValue);
                if (BlockPosUtilsRespawn.getChargesRespawn(long2) < 0 || BlockEntityUtils.getMinMax(vec, box = BlockEntityUtils.getBoxForBlockPos(long2)) > rangeInteractionOffset || StaleOwed.canEyeEntity(box, vec3d, list)) continue;
                arrayList.add(long2);
            }
            if (posBlock && !arrayList.contains(this.blockPosForcedPos)) {
                arrayList.add(this.blockPosForcedPos);
            }
            return arrayList;
        }
        return List.of();
    }

    private void handleOwedPlan(Fire fire) {
        Fire fire2 = fire == null ? Fire.INSTANCE : fire;
        this.owedAmount = fire2.dealt();
        this.costOwedPlan = fire2.cost();
        this.fireFullAmount = fire2.full();
        this.owedPlanFlag = fire2.pops();
        this.kills = fire2.kills();
    }

    static boolean canFlag(double staleOwedValue, double staleOwedValue2, double staleOwedFactor, double staleOwedFactor2, double staleOwedValue3, double staleOwedValue4, double staleOwedValue5, double staleOwedValue6) {
        double staleOwedFactor3 = staleOwedValue3 - staleOwedValue;
        double staleOwedFactor4 = staleOwedValue4 - staleOwedValue2;
        double distance = Math.sqrt(staleOwedFactor3 * staleOwedFactor3 + staleOwedFactor4 * staleOwedFactor4);
        if (distance < 1.0E-6) {
            return false;
        }
        double staleOwedFactor5 = staleOwedFactor3 / distance;
        double staleOwedFactor6 = staleOwedFactor4 / distance;
        double staleOwedValue7 = (staleOwedValue5 - staleOwedValue) * staleOwedFactor5 + (staleOwedValue6 - staleOwedValue2) * staleOwedFactor6;
        double staleOwedValue8 = staleOwedFactor * staleOwedFactor5 + staleOwedFactor2 * staleOwedFactor6;
        return staleOwedValue7 < -0.5 && staleOwedValue8 < -0.08;
    }

    static boolean canDetonateCharge(UnsafeCharge.Phase phase) {
        return phase == UnsafeCharge.Phase.CHARGE || phase == UnsafeCharge.Phase.ARMED || phase == UnsafeCharge.Phase.DETONATE;
    }

    static BlockEntityUtils.Predicted getFeetBox(CenterVecData.AnchorStep anchorStep) {
        return anchorStep != null && anchorStep.feetAt() != null && anchorStep.boxAt() != null ? new BlockEntityUtils.Predicted(anchorStep.feetAt(), anchorStep.boxAt()) : null;
    }

    private Fire getSelfTaken(SelfPopData selfPopData, BlockPos pos, long selfTakenValue) {
        VecBlockingData target = selfPopData.target();
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (target != null && target.entity() != null && player != null && selfPopData.self() != null) {
            LivingEntity entity = target.entity();
            int selfTakenLimit = BlockPosUtilsRespawn.getChargesRespawn(pos) >= 1 ? 1 : 2;
            float maxBoxBounding = Math.max(EntityCenterUtils.getBoxBounding(entity, null, pos, null), EntityCenterUtils.getBoxBounding(entity, BlockEntityUtils.getInterpolatorInstance(entity, selfTakenLimit, false, true), pos, null));
            PosBlockUtilsBonus.Armor armor = target.armor() != null ? target.armor() : BlockEntityUtils.getAttributeArmor(entity);
            float scaledInstance = PosBlockUtilsBonus.getScaledInstance(maxBoxBounding, armor, new PosBlockUtilsBonus.Window(selfPopData.targetReadyIn(), target.lastScaledTaken()), selfTakenLimit);
            float difficultyInstance = PosBlockUtilsBonus.getDifficultyInstance(maxBoxBounding, armor, 5.0f);
            float calibration = StaleOwed.getCalibration(target);
            boolean selfTakenFlag = Float.isFinite(calibration) && calibration > 0.0f && scaledInstance >= calibration;
            float boxBounding = EntityCenterUtils.getBoxBounding(pos, null, null);
            PosBlockUtilsBonus.Armor attributeArmor = BlockEntityUtils.getAttributeArmor((LivingEntity)player);
            float toughnessEpf = PosBlockUtilsBonus.getToughnessEpf(boxBounding, attributeArmor);
            float scaledInstance2 = PosBlockUtilsBonus.getScaledInstance(boxBounding, attributeArmor, new PosBlockUtilsBonus.Window(selfPopData.selfClosedFor(), selfPopData.self().lastScaledTaken()), 1);
            boolean selfTakenFlag2 = BlockEntityUtils.getMinMax(entity.getEyePos(), BlockEntityUtils.getBoxForBlockPos(pos)) <= 4.5;
            boolean selfTakenFlag3 = scaledInstance >= 1.0f || difficultyInstance >= 0.25f;
            boolean selfTakenFlag4 = StaleOwed.canTerminator(selfPopData) || selfPopData.targetReadyIn() <= 0 || StaleOwed.canFlag(scaledInstance, calibration) || selfPopData.tick() - selfTakenValue >= 10L;
            float staleOwedValue = player.getHealth() + player.getAbsorptionAmount();
            boolean selfTakenFlag5 = selfTakenFlag && !target.totemInHand();
            boolean selfTakenFlag6 = selfPopData.targetReadyIn() <= selfTakenLimit;
            float full = selfTakenLimit == 1 ? scaledInstance2 : PosBlockUtilsBonus.getScaledInstance(boxBounding, attributeArmor, new PosBlockUtilsBonus.Window(selfPopData.selfClosedFor(), selfPopData.self().lastScaledTaken()), selfTakenLimit);
            boolean selfTakenFlag7 = selfPopData.getSelfPop().ref() ? StaleOwed.canFlag(selfPopData.getSelfPop(), toughnessEpf, full, staleOwedValue, scaledInstance, selfTakenFlag, selfTakenFlag5, selfTakenFlag2, selfTakenFlag3) : StaleOwed.canFlag(toughnessEpf, scaledInstance2, staleOwedValue, selfPopData.self().totemConfirmed(), selfPopData.self().totems(), selfTakenFlag, selfTakenFlag5, selfPopData.isSelfTarget(), selfTakenFlag2, selfTakenFlag6, selfTakenFlag3, selfTakenFlag4, selfPopData.getSelfPop().on(), this.clientInstance.getAbsorptionAmount());
            boolean selfTakenFlag8 = selfTakenFlag7 && (selfTakenLimit == 1 || selfTakenFlag || selfTakenFlag2 || selfTakenFlag3);
            return new Fire(selfTakenFlag8, scaledInstance, scaledInstance2, toughnessEpf, selfTakenFlag, selfTakenFlag5);
        }
        return Fire.INSTANCE;
    }

    private boolean canStartSneaking(SelfPopData selfPopData, PosBlockUtilsSelf.Plan plan, boolean sneakingFlag) {
        MinecraftClient instance = MinecraftClient.getInstance();
        ClientPlayerEntity player = instance.player;
        if (player != null && instance.world != null && plan.anchor() != null) {
            int sneakingTotem;
            int slotMatching;
            int selectedSlot;
            int chargesRespawn = BlockPosUtilsRespawn.getChargesRespawn(plan.anchor());
            if (!StaleOwed.canFlag(chargesRespawn < 0, chargesRespawn, selectedSlot = this.sneaking.findSlotMatching(stack -> stack.isOf(Items.RESPAWN_ANCHOR), false), slotMatching = this.sneaking.findSlotMatching(stack2 -> stack2.isOf(Items.GLOWSTONE), false), sneakingTotem = this.getSneakingTotem(selfPopData, plan))) {
                return false;
            }
            this.idleValue = chargesRespawn < 0 ? -1 : 2;
            this.netherDoneActive = false;
            boolean unsafeImmutable = this.nether.canUnsafeImmutable(plan, selectedSlot, slotMatching, sneakingTotem, !StaleOwed.canTerminator(selfPopData));
            this.startIdleTime = unsafeImmutable && sneakingFlag ? StaleOwed.getTime(this.clientInstance.getTime(), plan.clicks(), IframeComboUtils.getValue(plan.turn())) : Long.MIN_VALUE;
            this.hit = unsafeImmutable ? "start" : "can't start";
            return unsafeImmutable;
        }
        return false;
    }

    public static boolean canFlag(BowGappleType bowGappleType, BowGappleType bowGappleType2) {
        return !StaleOwed.canGlowstoneAnchor(bowGappleType) && !StaleOwed.canGlowstoneAnchor(bowGappleType2);
    }

    static boolean canFlag(int staleOwedLimit, int staleOwedValue, int staleOwedBound, boolean staleOwedFlag) {
        if (staleOwedLimit >= 1 && staleOwedLimit <= 3) {
            int valueForInt = StaleOwed.getValueForInt(staleOwedLimit, staleOwedBound);
            return valueForInt <= 5 && staleOwedValue <= valueForInt && (staleOwedFlag || staleOwedLimit <= 1);
        }
        return false;
    }

    public void handleNetherDone(boolean netherDoneFlag) {
        SelfPopData selfPopData;
        if (this.nether.isCoverArmedType() && ((selfPopData = this.hitStartSelfPopData) == null || selfPopData.tick() != this.clientInstance.getTime() || this.staleNetherValue == this.clientInstance.getTime() || !this.canStaleNether(selfPopData))) {
            BlockPos blockPos = this.nether.getImmutable();
            if (blockPos != null && this.predicate != null && this.predicate.test(Vec3d.ofCenter((Vec3i)blockPos))) {
                this.nether.updateUnsafeCharge();
                this.posBlockData = null;
                this.vetoedDoneFlag = false;
                this.hit = "vetoed";
            } else {
                if (!netherDoneFlag && this.nether.getCoverArmedType() == UnsafeCharge.Phase.ARMED && this.canEntityArmor(selfPopData, blockPos)) {
                    netherDoneFlag = true;
                }
                if (!netherDoneFlag && this.nether.getCoverArmedType() == UnsafeCharge.Phase.ARMED && selfPopData != null && StaleOwed.canTerminator(selfPopData)) {
                    netherDoneFlag = true;
                }
                if (netherDoneFlag && this.nether.getCoverArmedType() == UnsafeCharge.Phase.ARMED && !this.canNetherClient(blockPos) && !this.canFiredDone(blockPos)) {
                    this.entityIdleTime = ClientThreadUtils.getTime();
                    if (blockPos != null) {
                        this.forcedRefusedMap.put(blockPos.asLong(), ConnectionTimeUtils.getTimeTimeMillis() + 3000L);
                    }
                    this.nether.updateUnsafeCharge();
                    this.posBlockData = null;
                    this.vetoedDoneFlag = false;
                    this.killGoneFlag = false;
                    this.hit = "kill gone";
                } else {
                    if (netherDoneFlag) {
                        this.nether.updateGoneCharge();
                    }
                    if (blockPos != null && this.netherDoneActive && BlockPosUtilsRespawn.getChargesRespawn(blockPos) >= 0) {
                        this.handleFiredDoneForBlockPosLong(blockPos, ClientThreadUtils.getTime());
                    }
                    Owed owed = blockPos == null ? null : this.doneFiredMap.get(blockPos.asLong());
                    this.nether.setUnsafeCoverFlag(owed != null && selfPopData != null && selfPopData.tick() == this.clientInstance.getTime() && this.canTimeTick(selfPopData, blockPos, owed.since()));
                    UnsafeCharge.Phase coverArmedType = this.nether.getCoverArmedType();
                    BlockPosHelperBlocked.Result netherArmed = this.nether.getNetherArmed();
                    if (this.idleValue < 0 && coverArmedType == UnsafeCharge.Phase.PLACE) {
                        if (netherArmed == BlockPosHelperBlocked.Result.ACTED || this.nether.isArmedCoverCoverArmedType()) {
                            this.idleValue = 1;
                        } else if (this.nether.isArmedCover()) {
                            this.idleValue = 0;
                        } else if (netherArmed != BlockPosHelperBlocked.Result.FAILED && this.nether.getCoverArmedType() != UnsafeCharge.Phase.PLACE) {
                            this.idleValue = 2;
                        }
                    }
                    long idleTime = ClientThreadUtils.getTime();
                    UnsafeCharge.Phase coverArmedType2 = this.nether.getCoverArmedType();
                    if (blockPos != null && (coverArmedType2 == UnsafeCharge.Phase.ARMED || coverArmedType2 == UnsafeCharge.Phase.DETONATE || netherArmed == BlockPosHelperBlocked.Result.ACTED && coverArmedType2 == UnsafeCharge.Phase.CHARGE || this.netherDoneActive && (coverArmedType2 == UnsafeCharge.Phase.COVER || coverArmedType2 == UnsafeCharge.Phase.CHARGE) && BlockPosUtilsRespawn.getChargesRespawn(blockPos) >= 0)) {
                        this.handleFiredDoneForBlockPosLong(blockPos, idleTime);
                    }
                    if (netherArmed == BlockPosHelperBlocked.Result.ACTED) {
                        this.netherDoneActive = true;
                    }
                    if (netherArmed == BlockPosHelperBlocked.Result.ACTED && this.nether.getCoverArmedType() == UnsafeCharge.Phase.DETONATE) {
                        Owed owed2;
                        this.idleTime = idleTime;
                        this.blockPosIdle = blockPos;
                        this.blockPosForcedPos = blockPos;
                        this.netherDoneValue = ConnectionTimeUtils.getTimeTimeMillis() + (long)EntityDamageUtils.getCachedHurtTimeLimit() + 100L;
                        FloorMathUtilsBlock.handleImmutableAmount(blockPos, 5.0f, this.netherDoneValue);
                        Owed owed3 = owed2 = blockPos == null ? null : this.doneFiredMap.get(blockPos.asLong());
                        if (owed2 != null) {
                            int failsOffset = owed2.fails() + 1;
                            if (failsOffset >= 3) {
                                this.doneFiredMap.remove(blockPos.asLong());
                                this.forcedRefusedMap.put(blockPos.asLong(), ConnectionTimeUtils.getTimeTimeMillis() + 3000L);
                            } else {
                                long netherDoneValue = idleTime + 1L + (long)((int)Math.ceil((double)((long)EntityDamageUtils.getCachedHurtTimeLimit() + 100L) / 50.0));
                                this.doneFiredMap.put(blockPos.asLong(), new Owed(owed2.since(), netherDoneValue, failsOffset));
                            }
                        }
                        this.hit = FIRED;
                        this.posBlockData = null;
                        this.vetoedDoneFlag = false;
                        this.nether.updateUnsafeCharge();
                        this.killGoneFlag = false;
                        this.netherDoneActive = false;
                        this.startIdleTime = Long.MIN_VALUE;
                    } else if (netherArmed == BlockPosHelperBlocked.Result.FAILED) {
                        boolean netherDoneFlag2;
                        this.entityIdleTime = idleTime;
                        String netherDoneText = this.nether.getText();
                        this.hit = netherDoneText == null ? "failed" : netherDoneText;
                        BlockPos immutable = this.nether.getImmutable();
                        if (immutable != null && this.canFiredDone(immutable) && BlockPosUtilsRespawn.getChargesRespawn(immutable) >= 0) {
                            this.handleFiredDone(immutable, netherDoneText, idleTime);
                            return;
                        }
                        boolean bl = netherDoneFlag2 = TIMEOUT.equals(netherDoneText) && coverArmedType == UnsafeCharge.Phase.ARMED || coverArmedType == UnsafeCharge.Phase.CHARGE && netherDoneText != null && netherDoneText.endsWith("no line of sight") || coverArmedType == UnsafeCharge.Phase.PLACE && netherDoneText != null && netherDoneText.endsWith("entity");
                        if (immutable != null && netherDoneFlag2) {
                            this.handleForcedRefused(immutable);
                        } else if (immutable != null) {
                            this.forcedRefusedMap.put(immutable.asLong(), ConnectionTimeUtils.getTimeTimeMillis() + 3000L);
                        }
                        this.posBlockData = null;
                        this.vetoedDoneFlag = false;
                        this.nether.updateUnsafeCharge();
                        this.killGoneFlag = false;
                    } else if (netherArmed == BlockPosHelperBlocked.Result.DONE) {
                        if (blockPos != null) {
                            this.doneFiredMap.remove(blockPos.asLong());
                        }
                        this.hit = "done";
                        this.posBlockData = null;
                        this.vetoedDoneFlag = false;
                        this.nether.updateUnsafeCharge();
                        this.killGoneFlag = false;
                    } else {
                        this.hit = this.nether.getCoverArmedType().name().toLowerCase(Locale.ROOT);
                    }
                }
            }
        }
    }

    static boolean canFlag(float staleOwedLimit, float staleOwedValue, float staleOwedBound, boolean staleOwedFlag) {
        return staleOwedLimit >= staleOwedValue ? true : staleOwedLimit >= (staleOwedFlag ? 2.0f : Math.max(3.0f, staleOwedBound));
    }

    private void handleFiredDone(BlockPos pos, String firedDoneText, long firedDoneValue) {
        long long2 = pos.asLong();
        Owed donefiredmap = this.doneFiredMap.get(long2);
        if (donefiredmap != null) {
            int firedDoneLimit = donefiredmap.fails() + (StaleOwed.canSightLine(firedDoneText) ? 1 : 0);
            if (firedDoneLimit >= 3) {
                this.doneFiredMap.remove(long2);
                this.forcedRefusedMap.put(long2, ConnectionTimeUtils.getTimeTimeMillis() + 3000L);
            } else {
                this.doneFiredMap.put(long2, new Owed(donefiredmap.since(), firedDoneValue + 2L, firedDoneLimit));
            }
        }
        this.handleGoneKill(pos, firedDoneText);
    }

    private float getArmorEntity(VecBlockingData vecBlockingData, BlockPos pos, int armorEntityValue) {
        LivingEntity entity = vecBlockingData.entity();
        float boxBounding = EntityCenterUtils.getBoxBounding(entity, null, pos, null);
        float rocketsElytraBound = EntityCenterUtils.getBoxBounding(entity, BlockEntityUtils.getInterpolatorInstance(entity, armorEntityValue, false, true), pos, null);
        PosBlockUtilsBonus.Armor armor = vecBlockingData.armor() != null ? vecBlockingData.armor() : BlockEntityUtils.getAttributeArmor(entity);
        return PosBlockUtilsBonus.getToughnessEpf(Math.max(boxBounding, rocketsElytraBound), armor);
    }

    private boolean canOwedVetoed(SelfPopData selfPopData) {
        BlockPos firedInstance = this.getFiredInstance(selfPopData);
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (firedInstance != null && player != null) {
            this.posBlockData = this.getOwedAmount(firedInstance, player.getHealth() + player.getAbsorptionAmount());
            this.vetoedDoneFlag = true;
            this.idleWeakTime = selfPopData.tick();
            this.idleOwedValue = selfPopData.target().id();
            this.killGoneFlag = false;
            if (this.canStartSneaking(selfPopData, this.posBlockData, false)) {
                this.hit = OWED;
                return true;
            }
            this.handleFiredDone(firedInstance, selfPopData.tick());
            this.posBlockData = null;
            this.vetoedDoneFlag = false;
            return false;
        }
        return false;
    }

    public String formatNether() {
        return this.nether.isCoverArmedType() ? this.nether.getCoverArmedType().name() : "-";
    }

    static int getValue(int staleOwedValue, boolean staleOwedFlag) {
        return Math.max(0, staleOwedValue - 1 + (staleOwedFlag ? 1 : 0));
    }

    static boolean canFlagForInt(int staleOwedLimit, int staleOwedValue) {
        return staleOwedLimit >= 1 && staleOwedValue <= 0;
    }

    static String formatArmedUnplaced(boolean armedUnplacedFlag, UnsafeCharge.Phase phase, int armedUnplacedValue) {
        if (armedUnplacedValue < 1 && phase != UnsafeCharge.Phase.ARMED && phase != UnsafeCharge.Phase.DETONATE) {
            return armedUnplacedFlag ? PLACED : UNPLACED;
        }
        return ARMED;
    }

    public boolean canHitIdle(SelfPopData data, CenterVecData.AnchorStep anchorStep) {
        if (!this.nether.isCoverArmedType() && data != null && data.target() != null && anchorStep != null && anchorStep.cell() != null) {
            this.hitStartSelfPopData = data;
            if (this.formatGlowstoneSneaking(data) != null) {
                this.entityIdleTime = ClientThreadUtils.getTime();
                return false;
            }
            BlockPos immutable = anchorStep.cell().toImmutable();
            if (this.canForcedPos(immutable)) {
                this.entityIdleTime = ClientThreadUtils.getTime();
                return false;
            }
            if (BlockPosUtilsRespawn.getChargesRespawn(immutable) < 0 && FloorMathUtilsBlock.canInterpolatorLerped(immutable, FloorMathUtilsBlock.getValueInt())) {
                this.hit = "entity";
                return false;
            }
            boolean freshTaken = this.canFreshTaken(data);
            if (freshTaken && !StaleOwed.canFlagForInt(BlockPosUtilsRespawn.getChargesRespawn(immutable), data.targetReadyIn()) && !this.canVelocityTarget(data)) {
                this.entityIdleTime = ClientThreadUtils.getTime();
                this.hit = HIT;
                return false;
            }
            PosBlockUtilsSelf.Plan posBlockData = this.getSelfCalibration(data, immutable, true, StaleOwed.getFeetBox(anchorStep));
            if (posBlockData == null) {
                this.entityIdleTime = ClientThreadUtils.getTime();
                this.forcedRefusedMap.put(immutable.asLong(), ConnectionTimeUtils.getTimeTimeMillis() + 3000L);
                this.hit = "forced refused";
                return false;
            }
            boolean clicksTarget = this.canClicksTarget(data, posBlockData);
            if (freshTaken && !StaleOwed.canFlagForInt(BlockPosUtilsRespawn.getChargesRespawn(immutable), data.targetReadyIn()) && !clicksTarget) {
                this.entityIdleTime = ClientThreadUtils.getTime();
                this.hit = HIT;
                return false;
            }
            if (!StaleOwed.canFlag(posBlockData.targetDamage(), StaleOwed.getCalibration(data.target()), 0.0f, true) && !StaleOwed.canFlag(data.getSelfPop(), posBlockData.targetDamage(), posBlockData.knock(), StaleOwed.getCalibration(data.target()))) {
                this.entityIdleTime = ClientThreadUtils.getTime();
                this.handleForcedRefused(immutable);
                this.hit = WEAK;
                return false;
            }
            this.posBlockData = posBlockData;
            this.vetoedDoneFlag = true;
            this.idleWeakTime = data.tick();
            this.idleOwedValue = data.target().id();
            this.killGoneFlag = true;
            if (!this.canStartSneaking(data, posBlockData, clicksTarget)) {
                this.entityIdleTime = ClientThreadUtils.getTime();
                return false;
            }
            return true;
        }
        return false;
    }

    static boolean canFlag(int staleOwedValue, float routedPartialValue, double iframeComboValue) {
        return IframeComboUtils.canFlag(staleOwedValue, routedPartialValue, iframeComboValue);
    }

    private record Owed(long since, long retryAt, int fails) {
    }

    private record Fire(boolean ok, float dealt, float cost, float full, boolean pops, boolean kills) {
        static final Fire INSTANCE = new Fire(false, 0.0f, 0.0f, 0.0f, false, false);
    }

    private record Strike(int count, long until) {
    }
}

