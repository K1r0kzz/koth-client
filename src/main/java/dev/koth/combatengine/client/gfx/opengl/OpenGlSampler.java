package dev.koth.combatengine.client.gfx.opengl;

import dev.koth.combatengine.client.gfx.sampler.Sampler;
import dev.koth.combatengine.client.gfx.sampler.SamplerInfo;
import org.lwjgl.opengl.GL33C;

public class OpenGlSampler extends Sampler {
   public final int samplerId = GL33C.glGenSamplers();

   public OpenGlSampler(SamplerInfo.Filter filter, SamplerInfo.MipmapMode mipMode, SamplerInfo.WrapMode wrap) {
      super(filter, mipMode, wrap);

      int magnification = switch (filter) {
         case NEAREST -> 9728;
         case LINEAR -> 9729;
      };

      int minification = switch (mipMode) {
         case NONE -> magnification;
         case NEAREST -> filter == SamplerInfo.Filter.NEAREST ? 9984 : 9985;
         case LINEAR -> filter == SamplerInfo.Filter.NEAREST ? 9986 : 9987;
      };

      int addressing = switch (wrap) {
         case REPEAT -> '⤁';
         case CLAMP_TO_EDGE -> '脯';
      };
      GL33C.glSamplerParameteri(this.samplerId, 10240, magnification);
      GL33C.glSamplerParameteri(this.samplerId, 10241, minification);
      GL33C.glSamplerParameteri(this.samplerId, 10242, addressing);
      GL33C.glSamplerParameteri(this.samplerId, 10243, addressing);
      GL33C.glSamplerParameteri(this.samplerId, 32882, addressing);
   }

   @Override
   public void destroy() {
      GL33C.glDeleteSamplers(this.samplerId);
   }
}
