package dev.koth.hud;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;
import com.sun.jna.*;
import com.sun.jna.ptr.PointerByReference;
import java.nio.file.*;
import java.util.concurrent.*;

/** Driver GPU utilization, sampled off the render thread; unavailable is never reported as zero. */
public final class KothGpuTelemetry {
 public interface Api extends Library {
  int nvmlInit_v2();int nvmlShutdown();int nvmlDeviceGetHandleByIndex_v2(int index,PointerByReference device);
  int nvmlDeviceGetUtilizationRates(Pointer device,Utilization rates);
 }
 @Structure.FieldOrder({"gpu","memory"})
 public static class Utilization extends Structure {public int gpu,memory;}
 private static final ScheduledExecutorService WORKER=Executors.newSingleThreadScheduledExecutor(r->{var t=new Thread(r,"KOTH GPU telemetry");t.setDaemon(true);return t;});
 private static volatile boolean requested;
 private static volatile int value=-1;
 private static Api api;private static Pointer device;private static boolean unavailable;
 private static ScheduledFuture<?> task;
 public static synchronized void request(boolean enabled){
  if(requested==enabled)return;requested=enabled;
  if(enabled){unavailable=false;task=WORKER.scheduleWithFixedDelay(KothGpuTelemetry::sample,0,1,TimeUnit.SECONDS);}
  else {if(task!=null)task.cancel(false);WORKER.execute(()->{if(!requested)release();});}
 }
 private static void sample(){
  if(!requested||unavailable)return;
  try{
   if(api==null){String windows=System.getenv("SystemRoot");if(windows==null)throw new IllegalStateException("No NVML on this platform");
    Path dll=Path.of(windows,"System32","nvml.dll");if(!Files.isRegularFile(dll))throw new IllegalStateException("NVML not installed");
    api=Native.load(dll.toString(),Api.class);if(api.nvmlInit_v2()!=0)throw new IllegalStateException("NVML initialization unavailable");
    var handle=new PointerByReference();if(api.nvmlDeviceGetHandleByIndex_v2(0,handle)!=0)throw new IllegalStateException("GPU unavailable");device=handle.getValue();
   }
   var rates=new Utilization();int result=api.nvmlDeviceGetUtilizationRates(device,rates);rates.read();
   value=result==0?Math.clamp(rates.gpu,0,100):-1;
  }catch(RuntimeException|LinkageError error){value=-1;unavailable=true;org.slf4j.LoggerFactory.getLogger("KOTH").info("GPU utilization unavailable: {}",error.getMessage());release();}
 }
 public static int value(){return value;}
 private static void release(){if(api!=null){try{api.nvmlShutdown();}catch(RuntimeException|LinkageError ignored){}api=null;device=null;}value=-1;}
}
