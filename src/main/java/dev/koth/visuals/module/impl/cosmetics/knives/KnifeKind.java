package dev.koth.visuals.module.impl.cosmetics.knives;

import java.util.List;
import net.minecraft.util.Hand;

public interface KnifeKind {
   String id();

   String name();

   String description();

   String credit();

   List<String> camos();

   int[] swatch(String camo);

   default List<String> showcase() {
      return List.of();
   }

   default float showcaseLength(String playing) {
      return 2.0F;
   }

   default void stageSounds(String playing, float previousTime, float playTime) {
   }

   default void warmUp() {
   }

   default boolean dev(Hand hand, String[] entries) {
      return false;
   }

   boolean play(Hand hand, KnifeKind.AnimationKind animationKind);

   boolean busy(Hand hand);

   boolean canHandOver(Hand hand);

   void cancel(Hand hand);

   void reset(Hand hand);

   default void attack(Hand hand, boolean heavy, boolean shouldAttack, float charge) {
   }

   boolean drawFirstPerson(FirstPersonKnifeContext firstPersonKnifeContext);

   void drawItem(KnifeItemContext knifeItemContext);

   public static enum AnimationKind {
      DRAW,
      INSPECT,
      IDLE,
      WALK;
   }
}
