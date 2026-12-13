package dev.koth.module.combat;

import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;

/** Pvp TotemHit: if you hit a player while holding a totem, the hit is made with your sword instead. */
public final class TotemHit extends PortModule {
    public TotemHit() { super("Totem Hit"); }

    @Override public boolean onAttackEntity(Entity target) {
        if (!(target instanceof PlayerEntity) || mc.player.getMainHandStack().getItem() != Items.TOTEM_OF_UNDYING) return false;
        Integer sword = null;
        for (int slot = 0; slot <= 8; slot++) if (Inv.sword(mc.player.getInventory().getStack(slot))) { sword = slot; break; }
        if (sword == null) return false;
        Inv.withSlot(sword, () -> Inv.attack(target), true);
        return true;
    }
}
