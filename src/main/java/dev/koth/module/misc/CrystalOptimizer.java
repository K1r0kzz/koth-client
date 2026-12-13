package dev.koth.module.misc;

import dev.koth.Gamemode;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.AttackEntityEvent;
import java.util.Set;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.Entity.RemovalReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;

public class CrystalOptimizer extends Module {
    public CrystalOptimizer() {
        dev.koth.ui.bridge.Bootstrap.pre(this);
    }

    @Override
    public Set getGamemodes() {
        return Set.of(Gamemode.Crystal);
    }

    @Subscribe
    public void onAttackEntity(AttackEntityEvent event) {
        Entity target = event.getTarget();
        if (target instanceof EndCrystalEntity && mc.player != null) {
            var weakness = mc.player.getStatusEffect(StatusEffects.WEAKNESS);
            if (weakness != null && !canBreakThroughWeakness(weakness.getAmplifier())) {
                return;
            }

            target.remove(RemovalReason.KILLED);
            target.setRemoved(RemovalReason.KILLED);
            target.onRemoved();
        }
    }

    private boolean canBreakThroughWeakness(int weaknessAmp) {
        var strength = mc.player.getStatusEffect(StatusEffects.STRENGTH);
        double bonus = strength != null ? (strength.getAmplifier() + 1) * 3.0 : 0.0;
        double penalty = (weaknessAmp + 1) * 4.0;
        ItemStack held = mc.player.getMainHandStack();
        double weaponDamage = 1.0;
        var modifiers = held.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (modifiers != null) {
            for (var entry : modifiers.modifiers()) {
                if (entry.attribute().equals(EntityAttributes.ATTACK_DAMAGE)) {
                    weaponDamage += entry.modifier().value();
                }
            }
        }
        return (weaponDamage + bonus - penalty) > 0.0;
    }
}
