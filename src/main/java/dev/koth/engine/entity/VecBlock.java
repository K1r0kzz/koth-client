/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.entity;

import dev.koth.engine.entity.BoxVisibilityRaycaster;
import dev.koth.engine.entity.VecBlockingData;
import dev.koth.engine.inventory.BlockEntityUtils;
import dev.koth.engine.utils.AmountConstTime;
import dev.koth.engine.utils.BowGappleType;
import dev.koth.engine.utils.RayBudget;
import dev.koth.engine.utils.VecShieldUtilsToughness;
import dev.koth.engine.world.AbsorptionPosData;
import dev.koth.engine.world.BlockPosHelperGapple;
import dev.koth.engine.world.BoxLengthUtils;
import dev.koth.engine.world.HimEtaData;
import dev.koth.engine.world.PosBlockUtilsBonus;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntFunction;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.state.property.Property;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Position;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.World;

public final class VecBlock {
    private Set<Integer> vecBlockIntegerSet;
    private List<Source> copyOf;
    private final RayBudget powerTimeLimiter;
    private IntFunction<AmountConstTime> intFunction;
    private int minEtaTicks = 99;
    private List<HimEtaData> cellCenterHimEtaDataList;
    private PosBlockUtilsBonus.Armor powerArmor;
    private float secondSourceDamage;
    private float posAmount;
    private Vec3d vecBlockVec3d;
    private float registryEquipped;
    private final List<Source> powerSourceList;
    private long lastUpdateTick;
    private final List<Source> posSourceList;
    private BlockPos blockPos;
    private World world;
    private long vecBlockValue;
    private Threat maxMinData = Threat.INSTANCE;
    private float registryAmount;
    private BlockPosHelperGapple blockPosHelper;
    private BlockPos add;

    public float getMaxPower(Vec3d vec, Box box, List<VecBlockingData> list) {
        MinecraftClient instance = MinecraftClient.getInstance();
        if (instance.world != null && instance.player != null && vec != null && box != null) {
            ArrayList<Source> arrayList = new ArrayList<Source>(4);
            for (Source source : this.powerSourceList) {
                if (arrayList.size() >= 2) break;
                arrayList.add(source);
            }
            this.handlePowerDistance(arrayList, vec);
            arrayList.addAll(this.getCellCenter());
            float maxPower = 0.0f;
            for (Source source2 : arrayList) {
                float powerBound;
                double distanceTo = vec.distanceTo(source2.center());
                if (distanceTo > (double)source2.power() * 2.0) continue;
                if (this.powerTimeLimiter != null && !this.powerTimeLimiter.tryReserveRays(12, 3)) {
                    powerBound = VecBlock.getDifficultyInstance(distanceTo, source2.power(), source2.weight(), this.powerArmor);
                } else {
                    float raycastMin = BoxVisibilityRaycaster.computeVisibleFraction(source2.center(), box, (Entity)instance.player, source2.virtualSolid(), source2.virtualAir());
                    float powerValue = (float)BoxLengthUtils.getAmount3(distanceTo, raycastMin, source2.power());
                    powerBound = PosBlockUtilsBonus.getToughnessEpf(PosBlockUtilsBonus.getAmount(powerValue, this.powerArmor.difficulty()), this.powerArmor) * source2.weight();
                }
                maxPower = Math.max(maxPower, powerBound);
            }
            if (list != null) {
                for (VecBlockingData vecBlockingData : list) {
                    if (vecBlockingData.serverPos() == null || vecBlockingData.serverPos().distanceTo(vec) > 3.5 || vecBlockingData.main() != BowGappleType.SWORD && vecBlockingData.main() != BowGappleType.AXE && vecBlockingData.main() != BowGappleType.MACE) continue;
                    maxPower = Math.max(maxPower, VecShieldUtilsToughness.getToughnessAmp(9.0f, 0.0f, 1.0f, false, this.powerArmor, this.registryEquipped));
                }
            }
            return maxPower;
        }
        return 0.0f;
    }

    public void setIntFunction(IntFunction<AmountConstTime> intFunction) {
        this.intFunction = intFunction;
    }

    public VecBlock(RayBudget max, IntFunction<AmountConstTime> intFunction) {
        this.lastUpdateTick = Long.MIN_VALUE;
        this.vecBlockIntegerSet = new HashSet<Integer>();
        this.posSourceList = new ArrayList<Source>();
        this.powerSourceList = new ArrayList<Source>();
        this.vecBlockValue = Long.MIN_VALUE;
        this.cellCenterHimEtaDataList = List.of();
        this.copyOf = List.of();
        this.powerArmor = PosBlockUtilsBonus.Armor.INSTANCE;
        this.powerTimeLimiter = max;
        this.intFunction = intFunction;
    }

    private Map<Integer, Boolean> getPosAmount(World world2, ClientPlayerEntity entity, AbsorptionPosData absorptionPosData, List<VecBlockingData> list) {
        HashMap<Integer, Boolean> hashMap = new HashMap<Integer, Boolean>();
        BlockPos floored = BlockPos.ofFloored((Position)absorptionPosData.pos());
        ArrayList<VecBlockingData> arrayList = new ArrayList<VecBlockingData>();
        for (VecBlockingData vecBlockingData : list) {
            if (vecBlockingData.serverPos() == null || !(vecBlockingData.distance() <= 10.0)) continue;
            arrayList.add(vecBlockingData);
        }
        if (arrayList.isEmpty()) {
            this.blockPos = null;
            this.posAmount = 0.0f;
            this.secondSourceDamage = 0.0f;
            this.posSourceList.clear();
            return hashMap;
        }
        HashMap<Cell, Float> hashMap2 = new HashMap<Cell, Float>();
        for (int i = -1; i <= 0; ++i) {
            for (int j = -2; j <= 2; ++j) {
                block3: for (int k = -2; k <= 2; ++k) {
                    BlockPos add = floored.add(j, i, k);
                    boolean posFlag = BlockEntityUtils.canBedrockObsidian(add) && world2.isAir(add.up());
                    Vec3d vec3d = new Vec3d((double)add.getX() + 0.5, (double)add.getY() + 1.0, (double)add.getZ() + 0.5);
                    Box box = BlockEntityUtils.getBox(add);
                    Boolean boolean2 = null;
                    for (VecBlockingData vecBlockingData2 : arrayList) {
                        Vec3d vec3d2;
                        boolean posFlag2;
                        boolean bl = posFlag2 = vecBlockingData2.main() == BowGappleType.OBSIDIAN || vecBlockingData2.off() == BowGappleType.OBSIDIAN;
                        if (!posFlag && !posFlag2) continue;
                        Vec3d vec3d3 = vec3d2 = vecBlockingData2.velocity() == null ? Vec3d.ZERO : vecBlockingData2.velocity();
                        Vec3d vec = vecBlockingData2.serverPos().add(vec3d2.x * 4.0, vec3d2.y * 4.0 + 1.62, vec3d2.z * 4.0);
                        if (vec.distanceTo(vec3d) > 4.6 || BlockEntityUtils.getMinMax(vec, box) > 3.1) continue;
                        if (boolean2 == null) {
                            boolean2 = posFlag ? world2.getOtherEntities(null, BlockEntityUtils.getBox3(add)).isEmpty() : VecBlock.canDown(world2, add);
                        }
                        if (!boolean2.booleanValue()) continue block3;
                        hashMap.put(vecBlockingData2.id(), Boolean.TRUE);
                        Cell cell = new Cell(add, !posFlag);
                        float posValue = posFlag ? 1.0f : 0.6f;
                        hashMap2.merge(cell, Float.valueOf(posValue), Math::max);
                    }
                }
            }
        }
        ArrayList arrayList2 = new ArrayList(hashMap2.entrySet());
        Vec3d pos = absorptionPosData.pos();
        arrayList2.sort(Comparator.comparingDouble((java.util.Map.Entry entry) -> BlockEntityUtils.getAmount((LivingEntity)entity, pos.distanceTo(BlockEntityUtils.getVec3d(((Cell)entry.getKey()).pos())), 6.0f) * ((Float)entry.getValue()).floatValue()).reversed());
        ArrayList<Source> wordListed = new ArrayList<Source>();
        int posCounter = 0;
        boolean posFlag3 = false;
        for (Map.Entry entry2 : (Iterable<Map.Entry>)(Object)(arrayList2)) {
            if (posCounter >= 4) break;
            if (this.powerTimeLimiter != null && !this.powerTimeLimiter.tryReserveRays(45, 3)) {
                posFlag3 = true;
                break;
            }
            ++posCounter;
            Cell vecBlockCell = (Cell)entry2.getKey();
            Vec3d vec3d3 = BlockEntityUtils.getVec3d(vecBlockCell.pos());
            BlockPos blockPos = vecBlockCell.build() ? vecBlockCell.pos() : null;
            float creativeSpectator = BlockEntityUtils.getCreativeSpectator((LivingEntity)entity, vec3d3, pos, absorptionPosData.box(), blockPos, null, 6.0f);
            float posValue2 = PosBlockUtilsBonus.getToughnessEpf(creativeSpectator, this.powerArmor) * ((Float)entry2.getValue()).floatValue();
            wordListed.add(new Source(vecBlockCell.pos(), vec3d3, blockPos, null, 6.0f, ((Float)entry2.getValue()).floatValue(), posValue2));
        }
        if (posFlag3 && wordListed.isEmpty() && !arrayList2.isEmpty()) {
            return hashMap;
        }
        wordListed.sort(Comparator.<Source>comparingDouble(source -> source.damage()).reversed());
        this.posSourceList.clear();
        this.posSourceList.addAll(wordListed);
        this.blockPos = wordListed.isEmpty() ? null : ((Source)wordListed.get(0)).base();
        this.posAmount = wordListed.isEmpty() ? 0.0f : ((Source)wordListed.get(0)).damage();
        this.secondSourceDamage = wordListed.size() < 2 ? 0.0f : ((Source)wordListed.get(1)).damage();
        return hashMap;
    }

    private List<Source> getCellCenter() {
        BlockPosHelperGapple blockPosHelper3 = this.blockPosHelper;
        if (blockPosHelper3 == null) {
            return List.of();
        }
        List<HimEtaData> items = blockPosHelper3.getCopyOf();
        if (items != this.cellCenterHimEtaDataList) {
            ArrayList<Source> arrayList = new ArrayList<Source>(2);
            for (HimEtaData himEtaData : VecBlock.getDet(items)) {
                arrayList.add(new Source(himEtaData.cell(), Vec3d.ofCenter((Vec3i)himEtaData.cell()), null, himEtaData.cell(), 5.0f, himEtaData.pDet(), himEtaData.hitUs()));
            }
            this.cellCenterHimEtaDataList = items;
            this.copyOf = List.copyOf(arrayList);
        }
        return this.copyOf;
    }

    private static boolean canDown(World world2, BlockPos pos) {
        return BlockEntityUtils.canFlag(pos.down()) && BlockEntityUtils.isEmpty(pos);
    }

    public VecBlock(RayBudget rayBudget) {
        this(rayBudget, null);
    }

    public AmountConstTime getApply(int vecBlockValue) {
        IntFunction<AmountConstTime> intFunction = this.intFunction;
        return intFunction == null ? null : intFunction.apply(vecBlockValue);
    }

    private void handlePowerDistance(List<Source> list, Vec3d vec) {
        while (list.size() < 2) {
            Source source = null;
            float powerDistanceValue = 0.0f;
            for (Source up : this.posSourceList) {
                double distanceTo;
                if (list.contains(up) || (distanceTo = vec.distanceTo(up.center())) > (double)up.power() * 2.0) continue;
                float difficultyInstance = VecBlock.getDifficultyInstance(distanceTo, up.power(), up.weight(), this.powerArmor);
                if (source != null && !(difficultyInstance > powerDistanceValue)) continue;
                source = up;
                powerDistanceValue = difficultyInstance;
            }
            if (source == null) {
                return;
            }
            list.add(source);
        }
    }

    public Threat getMaxMinData() {
        return this.maxMinData;
    }

    public void setBlockPosHelperForBlockPosHelperGapple(BlockPosHelperGapple blockPosHelper) {
        this.blockPosHelper = blockPosHelper;
    }

    private void handleMaxRegistry(World world2, ClientPlayerEntity entity, AbsorptionPosData absorptionPosData, List<VecBlockingData> list) {
        this.registryAmount = 0.0f;
        this.add = null;
        if (world2.getRegistryKey() != World.NETHER) {
            BlockPos floored = BlockPos.ofFloored((Position)absorptionPosData.pos());
            Vec3d pos = absorptionPosData.pos();
            for (int i = -2; i <= 2; ++i) {
                for (int j = -5; j <= 5; ++j) {
                    for (int k = -5; k <= 5; ++k) {
                        float amount;
                        Vec3d center;
                        BlockPos add = floored.add(j, i, k);
                        BlockState blockState = world2.getBlockState(add);
                        if (!blockState.isOf(Blocks.RESPAWN_ANCHOR) || (Integer)blockState.get((Property)RespawnAnchorBlock.CHARGES) <= 0 || (center = Vec3d.ofCenter((Vec3i)add)).distanceTo(pos) > 10.0 || this.powerTimeLimiter != null && !this.powerTimeLimiter.tryReserveRays(45, 3) || !((amount = PosBlockUtilsBonus.getToughnessEpf(BlockEntityUtils.getCreativeSpectator((LivingEntity)entity, center, pos, absorptionPosData.box(), null, add, 5.0f), this.powerArmor)) > this.registryAmount)) continue;
                        this.registryAmount = amount;
                        this.add = add;
                    }
                }
            }
            this.handleGlowstoneMax(world2, entity, absorptionPosData, list);
        }
    }

    public void updateAmountMin() {
        this.maxMinData = Threat.INSTANCE;
        this.lastUpdateTick = Long.MIN_VALUE;
        this.vecBlockVec3d = null;
        this.vecBlockIntegerSet = new HashSet<Integer>();
        this.blockPos = null;
        this.posAmount = 0.0f;
        this.secondSourceDamage = 0.0f;
        this.posSourceList.clear();
        this.powerSourceList.clear();
        this.vecBlockValue = Long.MIN_VALUE;
        this.registryAmount = 0.0f;
        this.add = null;
        this.minEtaTicks = 99;
        this.cellCenterHimEtaDataList = List.of();
        this.copyOf = List.of();
        this.powerArmor = PosBlockUtilsBonus.Armor.INSTANCE;
        this.registryEquipped = 0.0f;
        this.world = null;
    }

    public Threat getMaxMin(long time, AbsorptionPosData absorptionPosData, List<VecBlockingData> list, int vecBlockBound) {
        MinecraftClient instance = MinecraftClient.getInstance();
        ClientWorld world = instance.world;
        ClientPlayerEntity player = instance.player;
        if (world != null && player != null && absorptionPosData != null) {
            int min;
            boolean vecBlockFlag3;
            if (world != this.world) {
                this.updateAmountMin();
                this.world = world;
            }
            List<VecBlockingData> list2 = list == null ? List.of() : list;
            this.powerArmor = absorptionPosData.armor() == null ? PosBlockUtilsBonus.Armor.INSTANCE : absorptionPosData.armor();
            Vec3d vec3d = absorptionPosData.pos();
            List entitiesByClass = world.getEntitiesByClass(EndCrystalEntity.class, absorptionPosData.box().expand(8.0), feetPos -> feetPos.isAlive() && !feetPos.isRemoved() && feetPos.getEntityPos().distanceTo(vec3d) <= 8.0);
            HashSet<Integer> set = new HashSet<Integer>();
            for (EndCrystalEntity endCrystalEntity : (Iterable<EndCrystalEntity>)(Object)(entitiesByClass)) {
                set.add(endCrystalEntity.getId());
            }
            boolean vecBlockFlag = !set.equals(this.vecBlockIntegerSet);
            boolean vecBlockFlag2 = this.vecBlockVec3d == null || vec3d.distanceTo(this.vecBlockVec3d) > 0.5;
            boolean bl = vecBlockFlag3 = this.lastUpdateTick == Long.MIN_VALUE || time - this.lastUpdateTick >= 2L;
            if (!(vecBlockFlag3 || vecBlockFlag || vecBlockFlag2)) {
                this.maxMinData = this.getLiveWorst(this.maxMinData, absorptionPosData);
                return this.maxMinData;
            }
            this.lastUpdateTick = time;
            this.vecBlockVec3d = vec3d;
            this.vecBlockIntegerSet = set;
            this.registryEquipped = BlockEntityUtils.getRegistryEquipped((LivingEntity)player);
            PosBlockUtilsBonus.Window window = new PosBlockUtilsBonus.Window(Math.max(0, vecBlockBound), absorptionPosData.lastScaledTaken());
            entitiesByClass.sort(Comparator.comparingDouble(obj -> ((EndCrystalEntity)obj).getEntityPos().squaredDistanceTo(vec3d)));
            float readyInstance2 = 0.0f;
            int vecBlockValue = -1;
            Vec3d vec3d2 = null;
            boolean vecBlockFlag4 = false;
            int min3 = 99;
            this.powerSourceList.clear();
            int vecBlockCounter = 0;
            for (EndCrystalEntity endCrystalEntity2 : (Iterable<EndCrystalEntity>)(Object)(entitiesByClass)) {
                if (vecBlockCounter >= 4) break;
                ++vecBlockCounter;
                Vec3d entityPos = endCrystalEntity2.getEntityPos();
                int serverPos = VecBlock.getServerPos(endCrystalEntity2.getBoundingBox(), list2);
                if (serverPos < 0) continue;
                if (this.powerTimeLimiter != null) {
                    this.powerTimeLimiter.tryReserveRays(45, 1);
                }
                float creativeSpectator = BlockEntityUtils.getCreativeSpectator((LivingEntity)player, entityPos, vec3d, absorptionPosData.box(), null, null, 6.0f);
                float readyInstance = PosBlockUtilsBonus.getReadyInstance(creativeSpectator, this.powerArmor, window, serverPos);
                this.powerSourceList.add(new Source(endCrystalEntity2.getBlockPos().down(), entityPos, null, null, 6.0f, 1.0f, readyInstance));
                min3 = Math.min(min3, serverPos);
                if (serverPos == 0) {
                    vecBlockFlag4 = true;
                }
                if (!(readyInstance > readyInstance2)) continue;
                readyInstance2 = readyInstance;
                vecBlockValue = endCrystalEntity2.getId();
                vec3d2 = entityPos;
            }
            this.powerSourceList.sort(Comparator.<Source>comparingDouble(source -> source.damage()).reversed());
            Map<Integer, Boolean> posAmount = this.getPosAmount((World)world, player, absorptionPosData, list2);
            if (this.vecBlockValue == Long.MIN_VALUE || time - this.vecBlockValue >= 4L) {
                this.vecBlockValue = time;
                if (this.blockPosHelper == null) {
                    this.handleMaxRegistry((World)world, player, absorptionPosData, list2);
                } else {
                    this.registryAmount = 0.0f;
                    this.add = null;
                    this.handleGlowstoneMax((World)world, player, absorptionPosData, list2);
                }
            }
            float pilotStatusBound = 0.0f;
            for (VecBlockingData vecBlockingData : list2) {
                if (vecBlockingData.distance() > 3.5 || vecBlockingData.main() != BowGappleType.SWORD && vecBlockingData.main() != BowGappleType.AXE && vecBlockingData.main() != BowGappleType.MACE) continue;
                pilotStatusBound = Math.max(pilotStatusBound, VecShieldUtilsToughness.getToughnessAmp(9.0f, 0.0f, 1.0f, false, this.powerArmor, this.registryEquipped));
            }
            float vecBlockLimit = Math.max(Math.max(readyInstance2, this.posAmount), Math.max(this.registryAmount, pilotStatusBound));
            if (vecBlockFlag4) {
                min = 0;
            } else {
                int min2;
                int min5 = 99;
                for (VecBlockingData vecBlockingData2 : list2) {
                    AmountConstTime amountConstTime;
                    int intersectsCenterBound = 99;
                    AmountConstTime amountConstTime2 = amountConstTime = this.intFunction == null ? null : this.intFunction.apply(vecBlockingData2.id());
                    if (amountConstTime != null) {
                        intersectsCenterBound = amountConstTime.getMinForLong(time);
                    }
                    if (Boolean.TRUE.equals(posAmount.get(vecBlockingData2.id()))) {
                        intersectsCenterBound = Math.min(intersectsCenterBound, 4);
                    }
                    min5 = Math.min(min5, Math.max(Math.max(0, vecBlockBound), intersectsCenterBound));
                }
                min = min2 = Math.min(min5, Math.max(Math.max(0, vecBlockBound), min3));
            }
            this.minEtaTicks = min;
            float absorptionHealth = absorptionPosData.getAbsorptionHealth();
            boolean vecBlockFlag5 = vecBlockLimit >= absorptionHealth - 1.0f;
            boolean vecBlockFlag6 = vecBlockFlag5 && !absorptionPosData.totemConfirmed();
            this.maxMinData = this.getLiveWorst(new Threat(vecBlockLimit, readyInstance2, vecBlockValue, vec3d2, this.blockPos, this.posAmount, this.secondSourceDamage, this.registryAmount, this.add, pilotStatusBound, min, vecBlockFlag6, vecBlockFlag5), absorptionPosData);
            return this.maxMinData;
        }
        this.maxMinData = Threat.INSTANCE;
        return this.maxMinData;
    }

    static int getDetEta(int detEtaBound, HimEtaData himEtaData) {
        return himEtaData != null && himEtaData.isCell() && !(himEtaData.pDet() < 0.6f) ? Math.min(detEtaBound, himEtaData.eta()) : detEtaBound;
    }

    static float getChargesEta(float chargesEtaBound, List<HimEtaData> list) {
        float maxHead = Math.max(0.0f, chargesEtaBound);
        if (list == null) {
            return maxHead;
        }
        for (HimEtaData himEtaData : list) {
            if (himEtaData == null || !himEtaData.isCell() || himEtaData.charges() < 1 && himEtaData.eta() > 2) continue;
            maxHead = Math.max(maxHead, himEtaData.hitUs());
        }
        return maxHead;
    }

    static BlockPos getCell(BlockPos pos, HimEtaData himEtaData) {
        return himEtaData != null && himEtaData.isCell() ? himEtaData.cell() : pos;
    }

    private void handleGlowstoneMax(World world2, ClientPlayerEntity entity, AbsorptionPosData absorptionPosData, List<VecBlockingData> list) {
        Vec3d pos;
        BlockPos add;
        if (world2.getRegistryKey() != World.NETHER && world2.getBlockState(add = BlockPos.ofFloored((Position)(pos = absorptionPosData.pos())).up(2)).isReplaceable()) {
            Vec3d center = Vec3d.ofCenter((Vec3i)add);
            for (VecBlockingData vecBlockingData : list) {
                float amount;
                boolean glowstoneFlag = vecBlockingData.main() == BowGappleType.ANCHOR || vecBlockingData.main() == BowGappleType.GLOWSTONE || vecBlockingData.off() == BowGappleType.ANCHOR || vecBlockingData.off() == BowGappleType.GLOWSTONE;
                if (!glowstoneFlag || vecBlockingData.eye() == null || vecBlockingData.eye().distanceTo(center) > 4.5) continue;
                if (this.powerTimeLimiter != null && !this.powerTimeLimiter.tryReserveRays(45, 3) || !((amount = PosBlockUtilsBonus.getToughnessEpf(BlockEntityUtils.getCreativeSpectator((LivingEntity)entity, center, pos, absorptionPosData.box(), null, add, 5.0f), this.powerArmor)) > this.registryAmount)) break;
                this.registryAmount = amount;
                this.add = add;
                break;
            }
        }
    }

    static List<HimEtaData> getDet(List<HimEtaData> list) {
        ArrayList<HimEtaData> arrayList = new ArrayList<HimEtaData>(2);
        if (list == null) {
            return arrayList;
        }
        ArrayList<HimEtaData> arrayList2 = new ArrayList<HimEtaData>();
        for (HimEtaData himEtaData : list) {
            if (himEtaData == null || !himEtaData.isCell() || !(himEtaData.pDet() > 0.0f)) continue;
            arrayList2.add(himEtaData);
        }
        arrayList2.sort(Comparator.<HimEtaData>comparingDouble(himEtaData2 -> himEtaData2.getDetHit()).reversed());
        for (HimEtaData totalPriceData : arrayList2) {
            if (arrayList.size() >= 2) break;
            arrayList.add(totalPriceData);
        }
        return arrayList;
    }

    static float getDifficultyInstance(double difficultyValue, float distanceValue, float difficultyFactor, PosBlockUtilsBonus.Armor armor) {
        PosBlockUtilsBonus.Armor armor3 = armor == null ? PosBlockUtilsBonus.Armor.INSTANCE : armor;
        float posBlockValue = (float)BoxLengthUtils.getAmount3(difficultyValue, 1.0, distanceValue);
        return PosBlockUtilsBonus.getToughnessEpf(PosBlockUtilsBonus.getAmount(posBlockValue, armor3.difficulty()), armor3) * difficultyFactor;
    }

   private static int getServerPos(Box box, List<VecBlockingData> list) {
      int serverPos = -1;

      for (VecBlockingData vecBlockingData : list) {
         Vec3d vec3d = vecBlockingData.eye() != null
            ? vecBlockingData.eye()
            : (vecBlockingData.serverPos() == null ? null : vecBlockingData.serverPos().add(0.0, 1.62, 0.0));
         if (vec3d != null) {
            if (BlockEntityUtils.getMinMax(vec3d, box) <= 3.2) {
               return 0;
            }

            Vec3d vec3d2 = vecBlockingData.velocity() == null ? Vec3d.ZERO : vecBlockingData.velocity();
            if (vecBlockingData.serverPos() != null) {
               Vec3d add = vecBlockingData.serverPos().add(vec3d2.x * 3.0, vec3d2.y * 3.0 + 1.62, vec3d2.z * 3.0);
               if (BlockEntityUtils.getMinMax(add, box) <= 3.2) {
                  serverPos = serverPos < 0 ? 3 : Math.min(serverPos, 3);
               } else {
                  double serverPosValue = BlockEntityUtils.getMinMax(vec3d, box) - 3.2;
                  int serverPosBound = (int)Math.ceil(serverPosValue / 0.28);
                  if (serverPosBound <= 20) {
                     serverPos = serverPos < 0 ? serverPosBound : Math.min(serverPos, serverPosBound);
                  }
               }
            }
         }
      }

      return serverPos;
   }

    private Threat getLiveWorst(Threat threat, AbsorptionPosData absorptionPosData) {
        float absorptionHealth;
        float liveWorstLimit;
        if (threat == null) {
            return Threat.INSTANCE;
        }
        float pilotStatusBound = this.registryAmount;
        BlockPos add = this.add;
        int liveWorstValue = this.minEtaTicks;
        BlockPosHelperGapple blockPosHelper3 = this.blockPosHelper;
        if (blockPosHelper3 != null) {
            pilotStatusBound = VecBlock.getChargesEta(this.registryAmount, blockPosHelper3.getCopyOf());
            add = VecBlock.getCell(this.add, blockPosHelper3.getPosHimEtaData());
            liveWorstValue = VecBlock.getDetEta(this.minEtaTicks, blockPosHelper3.getPosHimEtaData());
        }
        boolean liveWorstFlag = (liveWorstLimit = Math.max(Math.max(threat.liveMax(), threat.worstBaseDamage()), Math.max(pilotStatusBound, threat.meleeMax()))) >= (absorptionHealth = absorptionPosData.getAbsorptionHealth()) - 1.0f;
        boolean liveWorstFlag2 = liveWorstFlag && !absorptionPosData.totemConfirmed();
        return liveWorstLimit == threat.maxIncoming() && pilotStatusBound == threat.anchorMax() && Objects.equals(add, threat.chargedAnchor()) && liveWorstValue == threat.etaTicks() && liveWorstFlag2 == threat.lethal() && liveWorstFlag == threat.lethalAfterTotem() ? threat : new Threat(liveWorstLimit, threat.liveMax(), threat.liveCrystalId(), threat.liveCenter(), threat.worstBase(), threat.worstBaseDamage(), threat.secondBaseDamage(), pilotStatusBound, add, threat.meleeMax(), liveWorstValue, liveWorstFlag2, liveWorstFlag);
    }

    private record Source(BlockPos base, Vec3d center, BlockPos virtualSolid, BlockPos virtualAir, float power, float weight, float damage) {
    }

    public record Threat(float maxIncoming, float liveMax, int liveCrystalId, Vec3d liveCenter, BlockPos worstBase, float worstBaseDamage, float secondBaseDamage, float anchorMax, BlockPos chargedAnchor, float meleeMax, int etaTicks, boolean lethal, boolean lethalAfterTotem) {
        public static final Threat INSTANCE = new Threat(0.0f, 0.0f, -1, null, null, 0.0f, 0.0f, 0.0f, null, 0.0f, 99, false, false);
    }

    private record Cell(BlockPos pos, boolean build) {
    }
}

