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

import java.util.Set;
import net.minecraft.*;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;

/** CombatUtil2 and its weighted RenderHelper26 result, without changing source thresholds. */
public final class KothPvpThreats {
    public record Threat(String kind, float damage, float weighted) {
        public boolean lethal(float health) { return kind != null && health - weighted <= 0; }
    }
    private static final Threat NONE = new Threat(null, 0, 0);
    private final KothPvpCrystalDamage crystals = new KothPvpCrystalDamage();
    public static Threat choose(Threat previous, String kind, float damage, float sensitivity) {
        if (damage <= 0) return previous;
        float weighted = damage * (kind.equals("Obsidian") ? .5f : 1f) * sensitivity;
        return weighted <= previous.weighted ? previous : new Threat(kind, damage, weighted);
    }
    public Threat predict(MinecraftClient client, PlayerEntity opponent, Set<String> selected, float sensitivity) {
        var self = client.player; var world = client.world;
        if (self == null || world == null || opponent == null) return NONE;
        Threat result = NONE;
        if (selected.contains("Crystals")) for (var entity : world.getEntities()) if (entity instanceof EndCrystalEntity) {
            float damage = (float)crystals.damage(client, self, entity.getBlockPos().toCenterPos());
            result = choose(result, "Crystals", damage, sensitivity);
        }
        if (selected.contains("Anchors")) result = blocks(client, opponent, sensitivity, true, result);
        if (selected.contains("Obsidian") && !self.isOnGround()) result = blocks(client, opponent, sensitivity, false, result);
        if (selected.contains("Mace") && KothPvpInventory.mace(opponent.getMainHandStack())
            && opponent.fallDistance > 1.5 && opponent.getY() > self.getY())
            result = choose(result, "Mace", (float)(6 + opponent.fallDistance * 5), sensitivity);
        return result;
    }
    private Threat blocks(MinecraftClient client, PlayerEntity opponent, float sensitivity, boolean anchors, Threat result) {
        var center = client.player.getBlockPos();
        var anchor = KothPvpInventory.block("respawn_anchor"); var obsidian = KothPvpInventory.block("obsidian");
        var air = KothPvpInventory.block("air");
        for (int x = -5; x <= 5; x++) for (int y = -5; y <= 5; y++) for (int z = -5; z <= 5; z++) {
            var pos = center.add(x,y,z);
            double dx = opponent.getX() - (pos.getX()+.5), dy = opponent.getY() - (pos.getY()+.5), dz = opponent.getZ() - (pos.getZ()+.5);
            if (dx*dx+dy*dy+dz*dz >= 25) continue;
            var state = client.world.getBlockState(pos);
            if (anchors) {
                if (state.getBlock() != anchor || KothPvpInventory.charges(client,pos) == 0) continue;
                result = choose(result,"Anchors",(float)anchorDamage(client,pos),sensitivity);
            } else {
                if (pos.getY() >= client.player.getY() || state.getBlock() != obsidian
                    || client.world.getBlockState(pos.up()).getBlock() != air) continue;
                result = choose(result,"Obsidian",(float)crystals.damage(client,client.player,pos.up().toCenterPos()),sensitivity);
            }
        }
        return result;
    }
    private double anchorDamage(MinecraftClient client, BlockPos anchor) {
        var self = client.player;
        if (self.getAbilities().creativeMode) return 0;
        var explosion = anchor.toCenterPos();
        var position = new Vec3d(self.getX(),self.getY(),self.getZ());
        double distance = position.distanceTo(explosion); if (distance > 10) return 0;
        var box = self.getBoundingBox();
        var view = new WithoutAnchor(client.world,anchor);
        double exposure = KothPvpCrystalExposure.exposure(new KothPvpCrystalExposure.Bounds(box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ),
            new KothPvpCrystalExposure.Point(explosion.x,explosion.y,explosion.z), (from,to) -> {
                var hit = view.raycast(new RaycastContext(new Vec3d(from.x(),from.y(),from.z()),new Vec3d(to.x(),to.y(),to.z()),RaycastContext.ShapeType.valueOf("COLLIDER"),RaycastContext.FluidHandling.valueOf("NONE"),self));
                return hit.getType().name().equals("MISS");
            });
        double impact = (1-distance/10)*exposure;
        double raw = (impact*impact+impact)/2*7*10+1;
        raw = KothPvpCrystalExposure.difficulty(raw,KothPvpCrystalExposure.Difficulty.valueOf(client.world.getDifficulty().name()));
        return KothPvpCrystalDamage.mitigate(client,self,raw,true);
    }
    private record WithoutAnchor(ClientWorld world,BlockPos anchor) implements BlockView {
        public BlockEntity getBlockEntity(BlockPos pos) { return world.getBlockEntity(pos); }
        public BlockState getBlockState(BlockPos pos) { return pos.equals(anchor)?KothPvpInventory.block("air").getDefaultState():world.getBlockState(pos); }
        public FluidState getFluidState(BlockPos pos) { return world.getFluidState(pos); }
        public int getHeight() { return world.getHeight(); }
        public int getBottomY() { return world.getBottomY(); }
    }
}
