package dev.koth.combatengine.client.event.interaction;

import dev.koth.combatengine.client.event.Event;
import dev.koth.combatengine.client.event.input.KeybindingEvent;
import dev.koth.combatengine.client.utils.targeting.AttackEvaluation;
import java.lang.invoke.MethodHandles;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;

public class ItemUsageTickEvent extends Event {
   private final LivingEntity user;
   private final ItemStack stack;
   private final int remainingUseTicks;
   private final List<AttackEvaluation> attackEvaluations;

   public ItemUsageTickEvent(LivingEntity user, ItemStack stack, int remainingUseTicks, List<AttackEvaluation> attackEvaluations) {
      this.user = user;
      this.stack = stack;
      this.remainingUseTicks = remainingUseTicks;
      this.attackEvaluations = attackEvaluations;
   }

   public int getElapsedUseTicks() {
      initializePayloadType(ItemStack.class);
      ItemStack currentStack = this.stack;
      initializePayloadType(LivingEntity.class);
      LivingEntity currentUser = this.user;
      return currentStack.getMaxUseTime(currentUser) - this.remainingUseTicks;
   }

   public boolean hasAvailableAttack() {
      return this.attackEvaluations.stream().anyMatch(AttackEvaluation::isAvailable);
   }

   public boolean willDamage() {
      return this.attackEvaluations.stream().anyMatch(ItemUsageTickEvent::matchesDamage);
   }

   private static boolean matchesDamage(AttackEvaluation evaluation) {
      String[] sentinel = KeybindingEvent.getInputSentinel();
      return sentinel == null && !evaluation.isAvailable() ? false : evaluation.damage();
   }

   public LivingEntity getUser() {
      initializePayloadType(LivingEntity.class);
      return this.user;
   }

   public ItemStack getStack() {
      initializePayloadType(ItemStack.class);
      return this.stack;
   }

   public int getRemainingUseTicks() {
      return this.remainingUseTicks;
   }

   public List<AttackEvaluation> getAttackEvaluations() {
      return this.attackEvaluations;
   }

   private static void initializePayloadType(Class<?> type) {
      try {
         MethodHandles.lookup().ensureInitialized(type);
      } catch (IllegalAccessException var2) {
         throw new IllegalAccessError(var2.getMessage());
      }
   }
}
