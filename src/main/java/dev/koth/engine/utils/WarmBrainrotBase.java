package dev.koth.engine.utils;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public abstract class WarmBrainrotBase {
   private volatile KothengineWarm classKothengineWarm;
   private final AtomicBoolean atomicBoolean = new AtomicBoolean();
   private volatile KothengineWarm classKothengine;
   private volatile KothengineWarm classThrowableThread;
   private volatile Throwable throwable;
   private static final ExecutorService threadExecutor = Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, "koth-brainrot-warm");
      thread.setDaemon(true);
      thread.setPriority(1);
      return thread;
   });

   public abstract String formatTungDinString();

   public float getAmount(KothengineWarm kothengineWarm) {
      return kothengineWarm.kothengineWarmAmount + 0.42F * (kothengineWarm.boundsMaxY - kothengineWarm.kothengineWarmAmount);
   }

   public String formatNoteBlock() {
      return null;
   }

   public final KothengineWarm getClassThrowableThread() {
      return this.classThrowableThread;
   }

   public final Throwable getThrowable() {
      return this.throwable;
   }

   public abstract String formatTungDin();

   public final synchronized KothengineWarm getClassClassKothengineWarm() {
      if (this.classKothengineWarm == null) {
         this.classKothengineWarm = this.getClassForFloatIntArray(1.0F, null);
      }

      return this.classKothengineWarm;
   }

   public int getValue() {
      return 1;
   }

   protected abstract void handleShinFoot(LatheLoft var1);

   public final synchronized KothengineWarm getKothengine() {
      if (this.classKothengine == null) {
         this.classKothengine = this.getClassForFloatIntArray(0.5F, this.getClassClassKothengineWarm().kothengineValues);
      }

      return this.classKothengine;
   }

   public final KothengineWarm getClassKothengine() {
      return this.classKothengine;
   }

   public float getAmountFloat() {
      return 1.0F;
   }

   public abstract void handleShinProgress(PoseProgress var1, ForeShinScale var2);

   protected int getValueInt() {
      return 512;
   }

   private KothengineWarm getClassForFloatIntArray(float classValue, int[] classValues) {
      LatheLoft latheLoft = new LatheLoft(this.getValueInt(), this.getValueInt(), classValue, classValues != null);
      this.handleShinFoot(latheLoft);
      return latheLoft.getMax(this.formatTungDin(), classValues);
   }

   public final void updateThrowableThread() {
      if (this.classThrowableThread == null && this.throwable == null && this.atomicBoolean.compareAndSet(false, true)) {
         threadExecutor.execute(() -> {
            try {
               this.getKothengineClassThrowableThread();
            } catch (Throwable var2) {
               this.throwable = var2;
            }
         });
      }
   }

   public final synchronized KothengineWarm getKothengineClassThrowableThread() {
      if (this.classThrowableThread == null) {
         this.getKothengine();
         this.classThrowableThread = this.getClassForFloatIntArray(0.25F, this.getClassClassKothengineWarm().kothengineValues);
      }

      return this.classThrowableThread;
   }

   public final KothengineWarm getClassKothengineWarm() {
      return this.classKothengineWarm;
   }
}
