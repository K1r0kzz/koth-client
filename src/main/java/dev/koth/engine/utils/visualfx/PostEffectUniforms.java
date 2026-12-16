package dev.koth.engine.utils.visualfx;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.koth.engine.mixins.PostPassAccessor;
import dev.koth.engine.mixins.PostProcessorAccessor;
import java.nio.ByteBuffer;
import java.util.Map;
import net.minecraft.client.gl.PostEffectPass;
import net.minecraft.client.gl.PostEffectProcessor;

public final class PostEffectUniforms {
   static boolean needsReplacement(GpuBuffer buffer, int bytes) {
      return buffer.isClosed() || buffer.size() != bytes || (buffer.usage() & 8) == 0;
   }

   public static void upload(PostEffectProcessor effect, String name, ByteBuffer data) {
      GpuDevice device = RenderSystem.getDevice();

      for (PostEffectPass pass : ((PostProcessorAccessor)effect).visuals$passes()) {
         Map<String, GpuBuffer> uniforms = ((PostPassAccessor)pass).visuals$uniforms();
         GpuBuffer old = uniforms.get(name);
         if (old != null) {
            ByteBuffer payload = data.duplicate();
            if (needsReplacement(old, payload.remaining())) {
               GpuBuffer next = device.createBuffer(() -> "Visual post effect " + name, 136, payload);
               uniforms.put(name, next);
               old.close();
            } else {
               device.createCommandEncoder().writeToBuffer(old.slice(), payload);
            }
         }
      }
   }

   private PostEffectUniforms() {
   }
}
