package dev.koth.addon.fx.util;

import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gl.BufferManager;
import org.lwjgl.opengl.GL;

@Environment(EnvType.CLIENT)
public final class RenderBackend {
   private static final boolean VULKAN_MOD_LOADED = FabricLoader.getInstance().isModLoaded("vulkanmod");
   private static volatile Boolean glAvailable;

   private RenderBackend() {
   }

   public static boolean isVulkan() {
      return VULKAN_MOD_LOADED || !isOpenGl();
   }

   public static boolean isOpenGl() {
      if (VULKAN_MOD_LOADED) {
         return false;
      }
      Boolean cached = glAvailable;
      if (cached != null) {
         return cached;
      }
      try {
         GpuDevice device = RenderSystem.getDevice();
         if (device == null) {
            return false;
         }
         if (!(device instanceof BufferManager)) {
            glAvailable = false;
            return false;
         }
         if (GL.getCapabilities() == null) {
            return false;
         }
         glAvailable = true;
         return true;
      } catch (Throwable t) {
         return false;
      }
   }
}
