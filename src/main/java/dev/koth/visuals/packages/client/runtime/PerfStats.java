package dev.koth.visuals.packages.client.runtime;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

public final class PerfStats {
   private static final long SECOND = 1000000000L;
   private static final LongArrayFIFOQueue[] CLICKS = new LongArrayFIFOQueue[]{new LongArrayFIFOQueue(), new LongArrayFIFOQueue()};
   public static final float[] FRAME_TIMES = new float[96];
   private static int frameIndex;
   private static float fps = 60.0F;
   private static float fpsTimer;
   private static int fpsFrames;
   private static float fpsAccumulated;
   private static double lastX;
   private static double lastZ;
   private static double lastY;
   private static boolean hasLast;
   private static float speed;
   private static float verticalSpeed;
   private static long sessionStart;
   private static boolean inWorld;

   private PerfStats() {
   }

   public static void onClick(int mouseButton) {
      if (mouseButton >= 0 && mouseButton < CLICKS.length) {
         CLICKS[mouseButton].enqueue(System.nanoTime());
      }
   }

   public static int cps(int button) {
      LongArrayFIFOQueue longArrayFIFOQueue = CLICKS[button];
      long now = System.nanoTime() - 1000000000L;

      while (!longArrayFIFOQueue.isEmpty() && longArrayFIFOQueue.firstLong() < now) {
         longArrayFIFOQueue.dequeueLong();
      }

      return longArrayFIFOQueue.size();
   }

   public static void frame(float deltaSeconds) {
      FRAME_TIMES[frameIndex] = deltaSeconds;
      frameIndex = (frameIndex + 1) % FRAME_TIMES.length;
      fpsTimer += deltaSeconds;
      fpsFrames++;
      fpsAccumulated += deltaSeconds;
      if (fpsTimer >= 0.25F) {
         fps = fpsFrames / Math.max(1.0E-4F, fpsAccumulated);
         fpsTimer = 0.0F;
         fpsFrames = 0;
         fpsAccumulated = 0.0F;
      }
   }

   public static int fps() {
      return Math.round(fps);
   }

   public static float frameTime(int index) {
      return FRAME_TIMES[Math.floorMod(frameIndex - 1 - index, FRAME_TIMES.length)];
   }

   public static void tick(MinecraftClient client) {
      ClientPlayerEntity player = client.player;
      boolean hasPlayer = player != null && client.world != null;
      if (hasPlayer && !inWorld) {
         sessionStart = System.currentTimeMillis();
         hasLast = false;
      }

      inWorld = hasPlayer;
      if (!hasPlayer) {
         hasLast = false;
         speed = 0.0F;
      } else {
         double x = player.getX();
         double y = player.getY();
         double z = player.getZ();
         if (hasLast) {
            double endLastX = x - lastX;
            double endLastZ = z - lastZ;
            float length = (float)Math.sqrt(endLastX * endLastX + endLastZ * endLastZ) * 20.0F;
            speed = speed + (length - speed) * 0.5F;
            verticalSpeed = verticalSpeed + ((float)(y - lastY) * 20.0F - verticalSpeed) * 0.5F;
         }

         lastX = x;
         lastY = y;
         lastZ = z;
         hasLast = true;
      }
   }

   public static float speed() {
      return speed;
   }

   public static float verticalSpeed() {
      return verticalSpeed;
   }

   public static long sessionMillis() {
      return inWorld ? System.currentTimeMillis() - sessionStart : 0L;
   }
}
