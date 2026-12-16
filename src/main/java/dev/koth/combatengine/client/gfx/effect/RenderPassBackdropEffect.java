package dev.koth.combatengine.client.gfx.effect;

import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.command.RenderPass;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipeline;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipelineInfo;
import dev.koth.combatengine.client.gfx.sampler.Sampler;
import dev.koth.combatengine.client.gfx.sampler.SamplerInfo;
import dev.koth.combatengine.client.gfx.texture.Texture;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.render.BackdropMode;
import java.nio.FloatBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

public final class RenderPassBackdropEffect implements BackdropPass {
   private final GraphicsPipeline downsample;
   private final GraphicsPipeline upsample;
   private final Sampler sampler;
   private final int maximumPasses;
   private Texture[] textures;
   private TextureView[] views;
   private final RenderDevice device;

   public RenderPassBackdropEffect(RenderDevice device, int maximumPasses, int width, int height) {
      this.device = device;
      this.maximumPasses = maximumPasses;
      GraphicsPipelineInfo downInfo = new GraphicsPipelineInfo(device, "shaders/wgsl/down.wgsl");
      GraphicsPipelineInfo upInfo = new GraphicsPipelineInfo(device, "shaders/wgsl/up.wgsl");
      downInfo.blendEnabled = false;
      downInfo.cullEnabled = false;
      downInfo.depthTestEnabled = false;
      downInfo.pushConstantBytes = 8;
      upInfo.blendEnabled = false;
      upInfo.cullEnabled = false;
      upInfo.depthTestEnabled = false;
      upInfo.pushConstantBytes = 4;
      this.downsample = device.createGraphicsPipeline(downInfo);
      this.upsample = device.createGraphicsPipeline(upInfo);
      this.sampler = device.createSampler(SamplerInfo.builder().build());
      this.allocateLevels(width, height);
   }

   private void allocateLevels(int width, int height) {
      this.textures = new Texture[this.maximumPasses + 1];
      this.views = new TextureView[this.maximumPasses + 1];

      for (int level = 0; level <= this.maximumPasses; level++) {
         this.textures[level] = this.device
            .createTexture(
               TextureInfo.builder()
                  .width(Math.max(1, width >> level))
                  .height(Math.max(1, height >> level))
                  .format(TextureInfo.TextureFormat.BGRA8Unorm)
                  .usage(9)
                  .mipCount(1)
                  .build()
            );
         this.views[level] = this.textures[level].views[0];
      }
   }

   private void releaseLevels() {
      for (Texture texture : this.textures) {
         this.device.release(texture);
      }
   }

   @Override
   public BackdropPass.BackdropTextures render(CommandEncoder commands, TextureView input, boolean sourceYUp, float radius, BackdropMode mode) {
      int width = input.width(0);
      int height = input.height(0);
      if (this.textures[0].width != width || this.textures[0].height != height) {
         this.releaseLevels();
         this.allocateLevels(width, height);
      }

      commands.transitionTexture(input, 2, TextureInfo.TextureAccess.SAMPLED, TextureInfo.TextureLayout.SHADER_READ_ONLY);
      commands.transitionTexture(this.views[1], 2, TextureInfo.TextureAccess.COLOR_ATTACHMENT, TextureInfo.TextureLayout.COLOR_ATTACHMENT);
      RenderPass pass = commands.beginRenderPass(this.views[1], OptionalInt.empty(), null, OptionalDouble.empty());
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
            TextureView source = level == 0 ? input : this.views[level];
            TextureView target = this.views[targetLevel];
            if (level > 0) {
               commands.transitionTexture(source, 2, TextureInfo.TextureAccess.SAMPLED, TextureInfo.TextureLayout.SHADER_READ_ONLY);
               commands.transitionTexture(target, 2, TextureInfo.TextureAccess.COLOR_ATTACHMENT, TextureInfo.TextureLayout.COLOR_ATTACHMENT);
               pass.setAttachments(target, null);
            }

            pass.setTexture(0, source);
            pass.setViewport(0, 0, this.textures[targetLevel].width, this.textures[targetLevel].height);
            constants.put(0, (level + 0.5F) * scaledRadius);
            constants.put(1, level == 0 && sourceYUp ? 1.0F : 0.0F);
            pass.setPushConstants(address, 8);
            pass.draw(4, 1, 0);
         }

         if (mode.upsamplePasses(this.maximumPasses) > 0) {
            pass.setPipeline(this.upsample);
            pass.setSampler(1, this.sampler);
            int retainedLevel = mode.retainedMipLevel(this.maximumPasses);

            for (int level = downPasses - 1; level >= retainedLevel; level--) {
               TextureView source = this.views[level + 1];
               TextureView target = this.views[level];
               commands.transitionTexture(source, 2, TextureInfo.TextureAccess.SAMPLED, TextureInfo.TextureLayout.SHADER_READ_ONLY);
               commands.transitionTexture(target, 2, TextureInfo.TextureAccess.COLOR_ATTACHMENT, TextureInfo.TextureLayout.COLOR_ATTACHMENT);
               pass.setAttachments(target, null);
               pass.setViewport(0, 0, this.textures[level].width, this.textures[level].height);
               pass.setTexture(0, source);
               constants.put(0, (level + 0.5F) * scaledRadius);
               pass.setPushConstants(address, 4);
               pass.draw(4, 1, 0);
            }
         }
      } catch (Throwable var20) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var19) {
               var20.addSuppressed(var19);
            }
         }

         throw var20;
      }

      if (stack != null) {
         stack.close();
      }

      pass.end();
      TextureView result = this.views[mode.retainedMipLevel(this.maximumPasses)];
      commands.transitionTexture(result, 2, TextureInfo.TextureAccess.SAMPLED, TextureInfo.TextureLayout.SHADER_READ_ONLY);
      return mode == BackdropMode.FULL ? new BackdropPass.BackdropTextures(this.views[1], this.views[0]) : new BackdropPass.BackdropTextures(result, result);
   }

   @Override
   public void close() {
      this.downsample.destroy();
      this.upsample.destroy();
      this.device.release(this.sampler);
      this.releaseLevels();
   }
}
