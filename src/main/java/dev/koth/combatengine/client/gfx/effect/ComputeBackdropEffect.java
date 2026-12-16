package dev.koth.combatengine.client.gfx.effect;

import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.command.ComputePass;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.pipeline.ComputePipeline;
import dev.koth.combatengine.client.gfx.pipeline.ComputePipelineInfo;
import dev.koth.combatengine.client.gfx.sampler.Sampler;
import dev.koth.combatengine.client.gfx.sampler.SamplerInfo;
import dev.koth.combatengine.client.gfx.texture.Texture;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.render.BackdropMode;
import dev.koth.combatengine.client.render.math.RenderMath;
import java.nio.FloatBuffer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

public final class ComputeBackdropEffect implements BackdropPass {
   private final ComputePipeline downsample;
   private final ComputePipeline upsample;
   private final Sampler sampler;
   private final int maximumPasses;
   private Texture mipTexture;
   private final RenderDevice device;

   public ComputeBackdropEffect(RenderDevice device, int maximumPasses) {
      this.device = device;
      this.maximumPasses = maximumPasses;
      ComputePipelineInfo downInfo = new ComputePipelineInfo(device, "shaders/wgsl/compute/down.wgsl");
      ComputePipelineInfo upInfo = new ComputePipelineInfo(device, "shaders/wgsl/compute/up.wgsl");
      downInfo.pushConstantBytes = 8;
      upInfo.pushConstantBytes = 4;
      this.downsample = device.createComputePipeline(downInfo);
      this.upsample = device.createComputePipeline(upInfo);
      this.sampler = device.createSampler(SamplerInfo.builder().build());
      Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
      this.allocateMipTexture(framebuffer.textureWidth, framebuffer.textureHeight);
   }

   private void allocateMipTexture(int width, int height) {
      this.mipTexture = this.device
         .createTexture(
            TextureInfo.builder().width(width).height(height).format(TextureInfo.TextureFormat.RGBA8Unorm).usage(3).mipCount(this.maximumPasses + 1).build()
         );
   }

   @Override
   public BackdropPass.BackdropTextures render(CommandEncoder commands, TextureView input, boolean sourceYUp, float radius, BackdropMode mode) {
      int width = input.width(0);
      int height = input.height(0);
      if (this.mipTexture.width != width || this.mipTexture.height != height) {
         this.device.release(this.mipTexture);
         this.allocateMipTexture(width, height);
      }

      commands.transitionTexture(input, 4, TextureInfo.TextureAccess.SAMPLED, TextureInfo.TextureLayout.SHADER_READ_ONLY);
      commands.transitionTexture(this.mipTexture.views[1], 4, TextureInfo.TextureAccess.STORAGE_WRITE, TextureInfo.TextureLayout.GENERAL);
      ComputePass pass = commands.beginComputePass();
      MemoryStack stack = MemoryStack.stackPush();

      try {
         FloatBuffer constants = stack.callocFloat(2);
         long address = MemoryUtil.memAddress(constants);
         float scaledRadius = radius * mode.radiusMultiplier();
         pass.setPipeline(this.downsample);
         pass.setSampler(1, this.sampler);
         int downPasses = mode.downsamplePasses(this.maximumPasses);

         for (int level = 0; level < downPasses; level++) {
            int targetLevel = level + 1;
            int targetWidth = Math.max(1, this.mipTexture.width >> targetLevel);
            int targetHeight = Math.max(1, this.mipTexture.height >> targetLevel);
            TextureView source = level == 0 ? input : this.mipTexture.views[level];
            TextureView target = this.mipTexture.views[targetLevel];
            if (level > 0) {
               commands.transitionTexture(source, 4, TextureInfo.TextureAccess.SAMPLED, TextureInfo.TextureLayout.SHADER_READ_ONLY);
               commands.transitionTexture(target, 4, TextureInfo.TextureAccess.STORAGE_WRITE, TextureInfo.TextureLayout.GENERAL);
            }

            pass.setTexture(0, source);
            pass.setTexture(2, target);
            constants.put(0, (level + 0.5F) * scaledRadius);
            constants.put(1, level == 0 && sourceYUp ? 1.0F : 0.0F);
            pass.setPushConstants(address, 8);
            pass.dispatch(RenderMath.workgroupsForExtent(targetWidth), RenderMath.workgroupsForExtent(targetHeight), 1);
         }

         if (mode.upsamplePasses(this.maximumPasses) > 0) {
            pass.setPipeline(this.upsample);
            pass.setSampler(1, this.sampler);
            int retainedLevel = mode.retainedMipLevel(this.maximumPasses);

            for (int level = downPasses - 1; level >= retainedLevel; level--) {
               int targetWidth = Math.max(1, this.mipTexture.width >> level);
               int targetHeight = Math.max(1, this.mipTexture.height >> level);
               TextureView source = this.mipTexture.views[level + 1];
               TextureView target = this.mipTexture.views[level];
               commands.transitionTexture(source, level == 0 ? 6 : 4, TextureInfo.TextureAccess.SAMPLED, TextureInfo.TextureLayout.SHADER_READ_ONLY);
               commands.transitionTexture(target, 4, TextureInfo.TextureAccess.STORAGE_WRITE, TextureInfo.TextureLayout.GENERAL);
               pass.setTexture(0, source);
               pass.setTexture(2, target);
               constants.put(0, (level + 0.5F) * scaledRadius);
               pass.setPushConstants(address, 4);
               pass.dispatch(RenderMath.workgroupsForExtent(targetWidth), RenderMath.workgroupsForExtent(targetHeight), 1);
            }
         }
      } catch (Throwable var22) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var21) {
               var22.addSuppressed(var21);
            }
         }

         throw var22;
      }

      if (stack != null) {
         stack.close();
      }

      pass.end();
      TextureView result = this.mipTexture.views[mode.retainedMipLevel(this.maximumPasses)];
      commands.transitionTexture(result, 2, TextureInfo.TextureAccess.SAMPLED, TextureInfo.TextureLayout.SHADER_READ_ONLY);
      return mode == BackdropMode.FULL
         ? new BackdropPass.BackdropTextures(this.mipTexture.views[1], this.mipTexture.views[0])
         : new BackdropPass.BackdropTextures(result, result);
   }

   @Override
   public void close() {
      this.downsample.destroy();
      this.upsample.destroy();
      this.device.release(this.sampler);
      this.device.release(this.mipTexture);
   }
}
