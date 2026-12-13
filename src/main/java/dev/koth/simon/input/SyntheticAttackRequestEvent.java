package dev.koth.simon.input;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** chat-v4 gg.simon.event.impl.SyntheticAttackRequestEvent: posted before a module presses attack for you. */
public class SyntheticAttackRequestEvent {
   private static final List<Consumer<SyntheticAttackRequestEvent>> listeners = new CopyOnWriteArrayList<>();
   private final Object source;
   private boolean canceled;

   public SyntheticAttackRequestEvent(Object source) {
      this.source = source;
   }

   public static void listen(Consumer<SyntheticAttackRequestEvent> listener) {
      listeners.add(listener);
   }

   public Object getSource() {
      return this.source;
   }

   public boolean isCanceled() {
      return this.canceled;
   }

   public void setCanceled(boolean canceled) {
      this.canceled = canceled;
   }

   /** Fires to every listener; true if one canceled it. */
   public boolean fire() {
      for (Consumer<SyntheticAttackRequestEvent> listener : listeners) {
         listener.accept(this);
      }

      return this.canceled;
   }
}
