package dev.koth.module.combat.silentaura;

import java.util.Comparator;
import net.minecraft.entity.LivingEntity;

/** chat-v4 gg.simon.module.combat.silentaura.SilentAuraEntityIdComparator (Switch: sorts by hurt time). */
public class SilentAuraEntityIdComparator implements Comparator<LivingEntity> {
   public int compare(LivingEntity first, LivingEntity second) {
      return Integer.compare(first.hurtTime, second.hurtTime);
   }
}
