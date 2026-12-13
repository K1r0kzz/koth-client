package dev.koth.module.combat;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Pvp PearlFollowHelper: a throwaway projectile ticked by hand to find where a pearl lands (blocks and entities). */
public final class PearlSim extends PersistentProjectileEntity {
    public boolean landed;

    public PearlSim(World world, LivingEntity owner, ItemStack stack) { super(EntityType.ARROW, owner, world, stack, stack); }

    @Override public void tick() {
        HitResult hit = ProjectileUtil.getCollision(this, this::canHit);
        if (hit.getType() != HitResult.Type.MISS) { onCollision(hit); return; }
        tickBlockCollision();
        if (landed) return;
        Vec3d velocity = getVelocity();
        double x = getX() + velocity.x, y = getY() + velocity.y, z = getZ() + velocity.z;
        updateRotation();
        setVelocity(velocity.multiply(isTouchingWater() ? 0.8F : 0.99F));
        if (!hasNoGravity()) { Vec3d v = getVelocity(); setVelocity(v.x, v.y - 0.03, v.z); }
        setPosition(x, y, z);
    }
    @Override protected void onBlockHit(BlockHitResult hit) { landed = true; setPosition(hit.getPos()); }
    @Override protected void onEntityHit(EntityHitResult hit) { landed = true; setPosition(hit.getPos()); }
    @Override protected ItemStack asItemStack() { return null; }
    @Override protected ItemStack getDefaultItemStack() { return null; }
}
