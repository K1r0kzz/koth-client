/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.entity.DeflectZone;
import dev.koth.engine.entity.FloorMathUtilsDirection;
import dev.koth.engine.inventory.CooldownEscape;
import dev.koth.engine.inventory.InventoryStackUtilsHandle;
import dev.koth.engine.utils.AnchorBreaker;
import dev.koth.engine.utils.Cells;
import dev.koth.engine.utils.DeflectAmountsUtils;
import dev.koth.engine.utils.ExtUtils;
import dev.koth.engine.utils.HotbarSlotUtils;
import dev.koth.engine.utils.HunterBody;
import dev.koth.engine.utils.McCells;
import dev.koth.engine.utils.McViews;
import dev.koth.engine.utils.StandFinder;
import dev.koth.engine.world.CenterVecData;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.World;

public final class PearlHop {
    private Shot currentShot;
    private long cooldownUntilTick;
    private final McCells mcCells;
    private String aiming = "";
    private final HunterBody hunterBody;
    private long lastNoShotTick;
    private long pearlThrownTick;
    private Vec3d throwPos;
    private Vec3d failedAimPos;
    public static final String ANCHOR_HUNTER = "anchor-hunter";
    private boolean swapPending;
    private int throwCount;
    private long aimStartTick;
    private final MinecraftClient client = MinecraftClient.getInstance();
    private State hopState = State.IDLE;
    private final Object inventoryContext;

    public State getState() {
        return this.hopState;
    }

    static int findNonPickaxeHotbarSlot(PlayerInventory playerInventory) {
        for (int i = 8; i >= 0; --i) {
            if (AnchorBreaker.isUsableMiningPickaxe(playerInventory.getStack(i)) || i == playerInventory.getSelectedSlot()) continue;
            return i;
        }
        return -1;
    }

    public void onPearlThrown(long flyingTime) {
        ClientPlayerEntity player = this.client.player;
        this.hopState = State.FLYING;
        this.pearlThrownTick = flyingTime;
        this.throwPos = player == null ? Vec3d.ZERO : player.getEntityPos();
        ++this.throwCount;
        this.aiming = "flying";
    }

    public PearlHop(HunterBody hunterBody, McCells mcCells, Object object) {
        this.hunterBody = hunterBody;
        this.mcCells = mcCells;
        this.inventoryContext = object;
    }

    public boolean canThrowPearl(ClientPlayerEntity player) {
        if (player == null || !PearlHop.hasEnoughArmor(player) || !PearlHop.hasEnoughHealth(player)) {
            return false;
        }
        if (player.isOnGround() && !player.isTouchingWater() && !player.isUsingItem() && !player.isSneaking()) {
            return player.getItemCooldownManager().isCoolingDown(new ItemStack((ItemConvertible)Items.ENDER_PEARL)) ? false : PearlHop.findInventoryPearlSlot(player.getInventory()) >= 0;
        }
        return false;
    }

    private Act tickAiming(long pearlReachTime, ClientPlayerEntity player) {
        if (pearlReachTime - this.aimStartTick > 40L) {
            this.abortAiming(pearlReachTime, "aim timeout");
            return Act.IDLE;
        }
        if (!this.canThrowPearl(player)) {
            this.abortAiming(pearlReachTime, "not ready");
            return Act.IDLE;
        }
        this.hunterBody.rotateTowardYaw(this.currentShot.yaw(), this.currentShot.pitch(), 2);
        PlayerInventory inventory = player.getInventory();
        int enderStack = PearlHop.findHotbarPearlSlot(inventory);
        if (enderStack < 0) {
            if (!this.tryMovePearlToHotbar(player, inventory)) {
                this.failedAimPos = player.getEntityPos();
                this.lastNoShotTick = pearlReachTime;
                this.abortAiming(pearlReachTime, "no pearl in reach");
            }
            return Act.BUSY;
        }
        this.hunterBody.selectHotbarSlot(enderStack);
        if (!this.hunterBody.isSlotSelectedAndSettled(enderStack)) {
            return Act.BUSY;
        }
        if (Math.abs(player.getX() - player.lastX) > 0.003 || Math.abs(player.getZ() - player.lastZ) > 0.003) {
            return Act.BUSY;
        }
        if (!(Math.abs(MathHelper.wrapDegrees((float)(this.currentShot.yaw() - player.getYaw()))) > 0.75f) && !(Math.abs(this.currentShot.pitch() - player.getPitch()) > 0.75f)) {
            FloorMathUtilsDirection.Result ground = this.simulateThrow(player, player.getYaw(), player.getPitch(), true);
            if (ground != null && ground.entityValue < 0 && ground.movedFlag && ground.vec3d3VecMoved != null && CooldownEscape.canDistance(ground.vec3d3VecMoved, this.currentShot.landing(), 2.0) && this.findStandPosNear(ground.vec3d3VecMoved) != null) {
                return Act.THROW;
            }
            this.abortAiming(pearlReachTime, "landing moved");
            return Act.IDLE;
        }
        return Act.BUSY;
    }

    public int getThrowCount() {
        return this.throwCount;
    }

    public Shot getShot() {
        return this.currentShot;
    }

    private List<BlockPos> findFallbackLandingSpots(Vec3d vec, BlockPos pos, double floorFactor) {
        ArrayList<BlockPos> arrayList = new ArrayList<BlockPos>();
        if (!(floorFactor < 10.0) && this.client.world != null) {
            double deltaZ;
            double floorValue = (double)pos.getX() + 0.5 - vec.x;
            double hypot = Math.hypot(floorValue, deltaZ = (double)pos.getZ() + 0.5 - vec.z);
            if (hypot < 0.001) {
                return arrayList;
            }
            int floor = MathHelper.floor((double)(vec.x + floorValue / hypot * floorFactor));
            int floor4 = MathHelper.floor((double)(vec.z + deltaZ / hypot * floorFactor));
            ArrayList<int[]> arrayList2 = new ArrayList<int[]>();
            for (int i = -3; i <= 3; ++i) {
                for (int j = -3; j <= 3; ++j) {
                    if (i * i + j * j > 9) continue;
                    arrayList2.add(new int[]{i, j});
                }
            }
            arrayList2.sort((obj, obj2) -> Integer.compare(((int[])obj)[0] * ((int[])obj)[0] + ((int[])obj)[1] * ((int[])obj)[1], ((int[])obj2)[0] * ((int[])obj2)[0] + ((int[])obj2)[1] * ((int[])obj2)[1]));
            for (int[] floorValues : arrayList2) {
                if (arrayList.size() >= 3) break;
                BlockPos chunkTop = McViews.getSurfaceStandPos(this.mcCells, (World)this.client.world, floor + floorValues[0], floor4 + floorValues[1]);
                if (chunkTop == null) continue;
                arrayList.add(chunkTop);
            }
            return arrayList;
        }
        return arrayList;
    }

    private Shot planShot(long hunterLandingValue, ClientPlayerEntity player, BlockPos pos, List<BlockPos> list) {
        Vec3d entityPos = player.getEntityPos();
        double horizontalDistanceTo2 = PearlHop.horizontalDistanceTo(entityPos, pos);
        if (horizontalDistanceTo2 < 18.0) {
            return null;
        }
        ArrayList<BlockPos> arrayList = new ArrayList<BlockPos>();
        if (horizontalDistanceTo2 <= 42.0) {
            for (BlockPos blockPos : list) {
                if (arrayList.size() >= 3) break;
                if (blockPos == null || !(PearlHop.horizontalDistanceTo(entityPos, blockPos) <= 42.0)) continue;
                arrayList.add(blockPos);
            }
        }
        if (arrayList.isEmpty()) {
            arrayList.addAll(this.findFallbackLandingSpots(entityPos, pos, Math.min(34.0, horizontalDistanceTo2 - 10.0)));
        }
        if (arrayList.isEmpty()) {
            return null;
        }
        Vec3d eye = FloorMathUtilsDirection.getEye((LivingEntity)player);
        double[] doubles = new double[]{0.0, 0.0, 0.0};
        Shot hunterLanding = null;
        double negativeInfinity = Double.NEGATIVE_INFINITY;
        for (BlockPos blockPos2 : arrayList) {
            double hunterLandingLimit;
            FloorMathUtilsDirection.Result ground;
            double hunterLandingValue5;
            BlockPos cellsFloored;
            float long2floatopenhashmap;
            Vec3d bottomCenter = Vec3d.ofBottomCenter((Vec3i)blockPos2);
            CenterVecData.PearlShot vecDistance = DeflectZone.getVecDistance(eye, doubles, bottomCenter, 90, 2.0, hunterLandingValue, ANCHOR_HUNTER, -55.0, 45.0, long2floatopenhashmap = FloorMathUtilsDirection.getAmount(eye, bottomCenter, 1.5, 0.03));
            if (vecDistance == null || vecDistance.landing() == null || (cellsFloored = this.findStandPosNear(vecDistance.landing())) == null || (hunterLandingValue5 = horizontalDistanceTo2 - PearlHop.horizontalDistanceTo(Vec3d.ofBottomCenter((Vec3i)cellsFloored), pos)) < 10.0 || (ground = this.simulateThrow(player, vecDistance.yaw(), vecDistance.pitch(), true)) == null || ground.entityValue >= 0 || ground.vec3d3VecMoved == null || !CooldownEscape.canDistance(ground.vec3d3VecMoved, vecDistance.landing(), 2.0) || !((hunterLandingLimit = hunterLandingValue5 - 0.05 * (double)vecDistance.flightTicks()) > negativeInfinity)) continue;
            negativeInfinity = hunterLandingLimit;
            hunterLanding = new Shot(vecDistance.yaw(), vecDistance.pitch(), vecDistance.landing(), cellsFloored, vecDistance.flightTicks(), List.copyOf(ground.vecVec3dList));
        }
        return hunterLanding;
    }

    private FloorMathUtilsDirection.Result simulateThrow(ClientPlayerEntity player, float groundValue, float groundValue2, boolean groundFlag) {
        double deflectValue = player.getX() - player.lastX;
        double groundValue4 = player.getZ() - player.lastZ;
        double groundValue5 = player.isOnGround() ? 0.0 : player.getY() - player.lastY;
        double[] groundValues = DeflectAmountsUtils.getAmounts(groundValue, groundValue2, deflectValue, groundValue5, groundValue4);
        return FloorMathUtilsDirection.getBoundingBox(FloorMathUtilsDirection.getEye((LivingEntity)player), new Vec3d(groundValues[0], groundValues[1], groundValues[2]), false, 0, null, (Entity)player, groundFlag, 200);
    }

    BlockPos findStandPosNear(Vec3d vec) {
        int cellsFlooredLimit;
        BlockPos floored = BlockPos.ofFloored((double)vec.x, (double)(vec.y + 0.01), (double)vec.z);
        if (Cells.hasAnyFlag(this.mcCells.getCellFlags(floored.getX(), floored.getY(), floored.getZ()), 1)) {
            floored = floored.up();
        }
        if ((cellsFlooredLimit = StandFinder.measureFallDepth(this.mcCells, floored.getX(), floored.getY(), floored.getZ(), 4)) > 3) {
            return null;
        }
        BlockPos down = floored.down(cellsFlooredLimit);
        return McViews.isSafeStandSpot(this.mcCells, down.getX(), down.getY(), down.getZ()) ? down : null;
    }

    static int findHotbarPearlSlot(PlayerInventory playerInventory) {
        for (int i = 0; i <= 8; ++i) {
            if (!playerInventory.getStack(i).isOf(Items.ENDER_PEARL)) continue;
            return i;
        }
        return -1;
    }

    private boolean tryMovePearlToHotbar(ClientPlayerEntity player, PlayerInventory playerInventory) {
        if (!this.swapPending && !ExtUtils.isAction()) {
            if (player.currentScreenHandler != player.playerScreenHandler) {
                return false;
            }
            for (int i = 9; i <= 35; ++i) {
                if (!playerInventory.getStack(i).isOf(Items.ENDER_PEARL)) continue;
                int stackPickaxes = AnchorBreaker.findFreeHotbarSlot(playerInventory);
                if (AnchorBreaker.isUsableMiningPickaxe(playerInventory.getStack(stackPickaxes))) {
                    stackPickaxes = PearlHop.findNonPickaxeHotbarSlot(playerInventory);
                }
                if (stackPickaxes < 0) {
                    return false;
                }
                if (!InventoryStackUtilsHandle.canFlagForObject(this.inventoryContext)) {
                    return true;
                }
                int stackValue = i;
                int elytraAnchorValue = stackPickaxes;
                ExtUtils.handleExt(() -> {
                    ClientPlayerEntity var3x = this.client.player;
                    if (var3x != null && this.client.interactionManager != null && var3x.currentScreenHandler == var3x.playerScreenHandler && var3x.getInventory().getStack(stackValue).isOf(Items.ENDER_PEARL) && !AnchorBreaker.isUsableMiningPickaxe(var3x.getInventory().getStack(elytraAnchorValue))) {
                        this.client.interactionManager.clickSlot(var3x.playerScreenHandler.syncId, HotbarSlotUtils.toScreenSlot(stackValue), HotbarSlotUtils.requireHotbarSlot(elytraAnchorValue), SlotActionType.SWAP, (PlayerEntity)var3x);
                    }
                }, true);
                this.swapPending = true;
                return true;
            }
            return false;
        }
        return true;
    }

    static int findInventoryPearlSlot(PlayerInventory playerInventory) {
        for (int i = 0; i <= 35; ++i) {
            if (!playerInventory.getStack(i).isOf(Items.ENDER_PEARL)) continue;
            return i;
        }
        return -1;
    }

    public static boolean hasEnoughHealth(ClientPlayerEntity player) {
        return player != null && player.getHealth() + player.getAbsorptionAmount() >= 12.0f;
    }

    private static double horizontalDistanceTo(Vec3d vec, BlockPos pos) {
        return Math.hypot((double)pos.getX() + 0.5 - vec.x, (double)pos.getZ() + 0.5 - vec.z);
    }

    public static boolean hasEnoughArmor(ClientPlayerEntity player) {
        return player != null && player.getArmor() >= 12;
    }

    public String getAimStatus() {
        return this.aiming;
    }

    public void reset() {
        this.hopState = State.IDLE;
        this.currentShot = null;
        this.throwCount = 0;
        this.cooldownUntilTick = -2305843009213693952L;
        this.failedAimPos = null;
        this.swapPending = false;
        this.aiming = "";
    }

    public void abortAiming(long aimingValue, String aiming) {
        if (this.hopState != State.FLYING) {
            this.hopState = State.IDLE;
            this.cooldownUntilTick = aimingValue + 60L;
            this.aiming = aiming;
        }
    }

    public boolean isBusy() {
        return this.hopState != State.IDLE;
    }

    public Act updateAndGetAct(long pearlReachTime, BlockPos pos, Supplier<List<BlockPos>> supplier) {
        ClientPlayerEntity player = this.client.player;
        if (player != null && this.client.world != null) {
            if (this.swapPending && !ExtUtils.isAction()) {
                this.swapPending = false;
            }
            if (pos == null && this.hopState != State.FLYING) {
                if (this.hopState == State.AIM) {
                    this.abortAiming(pearlReachTime, "no target");
                }
                return Act.IDLE;
            }
            switch (this.hopState.ordinal()) {
                case 1: {
                    return this.tickAiming(pearlReachTime, player);
                }
                case 2: {
                    if (!(player.getEntityPos().distanceTo(this.throwPos) > 3.0) && pearlReachTime - this.pearlThrownTick <= (long)(this.currentShot.flight() + 30)) {
                        return Act.BUSY;
                    }
                    this.hopState = State.IDLE;
                    this.cooldownUntilTick = pearlReachTime + 20L;
                    return Act.IDLE;
                }
            }
            if (pearlReachTime >= this.cooldownUntilTick && this.throwCount < 6 && this.canThrowPearl(player)) {
                if (this.failedAimPos != null && player.getEntityPos().distanceTo(this.failedAimPos) < 6.0 && pearlReachTime - this.lastNoShotTick < 100L) {
                    return Act.IDLE;
                }
                this.cooldownUntilTick = pearlReachTime + 20L;
                Shot shot = this.planShot(pearlReachTime, player, pos, supplier == null ? List.of() : supplier.get());
                if (shot == null) {
                    this.failedAimPos = player.getEntityPos();
                    this.lastNoShotTick = pearlReachTime;
                    return Act.IDLE;
                }
                this.failedAimPos = null;
                this.currentShot = shot;
                this.hopState = State.AIM;
                this.aimStartTick = pearlReachTime;
                this.aiming = "aiming";
                return this.tickAiming(pearlReachTime, player);
            }
            return Act.IDLE;
        }
        return Act.IDLE;
    }

    public static enum State {
        IDLE,
        AIM,
        FLYING;

    }

    public static enum Act {
        IDLE,
        BUSY,
        THROW;

    }

    public record Shot(float yaw, float pitch, Vec3d landing, BlockPos stand, int flight, List<Vec3d> arc) {
    }
}

