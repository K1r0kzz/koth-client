package dev.koth.engine.utils.visualfx;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.fabricmc.loader.api.FabricLoader;

public final class WindTerrainSupport {
   private static GpuBuffer uniform;
   private static final ByteBuffer DATA = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder());

   /** Swaps Minecraft's own terrain shader, so it stays off on macOS and phones: if it failed there, no terrain would show. */
   public static boolean nativeTerrain() {
      FabricLoader f = FabricLoader.getInstance();
      return !f.isModLoaded("iris") && !f.isModLoaded("sodium") && !dev.koth.render.RenderCompat.limitedPlatform();
   }

   public static void update(float x, float z, float time) {
      if (nativeTerrain()) {
         DATA.clear();
         DATA.putFloat(x).putFloat(z).putFloat(time).putFloat(0.0F).flip();
         if (uniform == null) {
            uniform = RenderSystem.getDevice().createBuffer(() -> "Visual wind", 136, DATA);
         } else {
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(uniform.slice(), DATA);
         }
      }
   }

   public static void bind(RenderPass pass) {
      if (nativeTerrain()) {
         if (uniform == null) {
            update(0.0F, 0.0F, 0.0F);
         }

         pass.setUniform("VisualWind", uniform);
      }
   }

   public static void close() {
      if (uniform != null) {
         uniform.close();
         uniform = null;
      }
   }

   private WindTerrainSupport() {
   }
}
