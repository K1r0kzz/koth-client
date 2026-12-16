package dev.koth.combatengine.client.gfx.opengl;

import java.nio.ByteBuffer;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryStack;

public class OpenGlStateSnapshot {
   private static final int TEXTURE_UNIT_COUNT = 16;
   public final boolean blendEnabled;
   public final boolean depthTestEnabled;
   public final boolean cullFaceEnabled;
   public final boolean scissorTestEnabled;
   private final int blendSourceRgb;
   private final int blendDestinationRgb;
   private final int blendSourceAlpha;
   private final int blendDestinationAlpha;
   private final int blendEquationRgb;
   private final int blendEquationAlpha;
   private final int depthFunction;
   public final boolean depthWriteEnabled;
   private final int cullFaceMode;
   private final int frontFaceWinding;
   private final int program;
   private final int vertexArray;
   private final int arrayBuffer;
   private final int uniformBuffer;
   private final int drawIndirectBuffer;
   public final int drawFramebuffer;
   public final float lineWidth;
   private final boolean[] colorWriteMask = new boolean[4];
   private final int activeTexture;
   private final int[] textures = new int[16];
   private final int[] samplers = new int[16];
   private final int[] textureBaseLevels = new int[16];
   private final int[] textureMaxLevels = new int[16];

   public OpenGlStateSnapshot() {
      this.blendEnabled = GL30C.glIsEnabledi(3042, 0);
      this.depthTestEnabled = GL33.glIsEnabled(2929);
      this.cullFaceEnabled = GL33.glIsEnabled(2884);
      this.scissorTestEnabled = GL33.glIsEnabled(3089);
      this.blendSourceRgb = GL33.glGetInteger(32969);
      this.blendDestinationRgb = GL33.glGetInteger(32968);
      this.blendSourceAlpha = GL33.glGetInteger(32971);
      this.blendDestinationAlpha = GL33.glGetInteger(32970);
      this.blendEquationRgb = GL33.glGetInteger(32777);
      this.blendEquationAlpha = GL33.glGetInteger(34877);
      this.depthFunction = GL33.glGetInteger(2932);
      this.depthWriteEnabled = GL33.glGetInteger(2930) != 0;
      this.cullFaceMode = GL33.glGetInteger(2885);
      this.frontFaceWinding = GL33.glGetInteger(2886);
      this.program = GL33.glGetInteger(35725);
      this.vertexArray = GL33.glGetInteger(34229);
      this.arrayBuffer = GL33.glGetInteger(34964);
      this.uniformBuffer = GL33.glGetInteger(35368);
      this.drawIndirectBuffer = GL33.glGetInteger(36675);
      this.drawFramebuffer = GL33.glGetInteger(36006);
      this.lineWidth = GL33.glGetFloat(2849);
      MemoryStack stack = MemoryStack.stackPush();

      try {
         ByteBuffer mask = stack.malloc(4);
         GL33.glGetBooleanv(3107, mask);

         for (int channel = 0; channel < this.colorWriteMask.length; channel++) {
            this.colorWriteMask[channel] = mask.get(channel) != 0;
         }
      } catch (Throwable var5) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var4) {
               var5.addSuppressed(var4);
            }
         }

         throw var5;
      }

      if (stack != null) {
         stack.close();
      }

      this.activeTexture = GL33.glGetInteger(34016);

      for (int unit = 0; unit < 16; unit++) {
         GL33.glActiveTexture(33984 + unit);
         this.textures[unit] = GL33.glGetInteger(32873);
         this.samplers[unit] = GL33.glGetInteger(35097);
         if (this.textures[unit] != 0) {
            this.textureBaseLevels[unit] = GL33.glGetTexParameteri(3553, 33084);
            this.textureMaxLevels[unit] = GL33.glGetTexParameteri(3553, 33085);
         }
      }

      GL33.glActiveTexture(this.activeTexture);
   }

   public void restore() {
      GL33.glUseProgram(this.program);
      GL33.glBindVertexArray(this.vertexArray);
      GL33.glBindBuffer(34962, this.arrayBuffer);
      GL33.glBindBuffer(35345, this.uniformBuffer);
      GL33.glBindBuffer(36671, this.drawIndirectBuffer);
      GL33.glLineWidth(this.lineWidth);
      setCapability(3042, this.blendEnabled);
      setCapability(2929, this.depthTestEnabled);
      setCapability(2884, this.cullFaceEnabled);
      setCapability(3089, this.scissorTestEnabled);
      GL33.glBlendFuncSeparate(this.blendSourceRgb, this.blendDestinationRgb, this.blendSourceAlpha, this.blendDestinationAlpha);
      GL33.glBlendEquationSeparate(this.blendEquationRgb, this.blendEquationAlpha);
      GL33.glDepthFunc(this.depthFunction);
      GL11C.glDepthMask(this.depthWriteEnabled);
      GL33.glCullFace(this.cullFaceMode);
      GL33.glFrontFace(this.frontFaceWinding);
      GL33.glColorMask(this.colorWriteMask[0], this.colorWriteMask[1], this.colorWriteMask[2], this.colorWriteMask[3]);

      for (int unit = 0; unit < 16; unit++) {
         GL33.glActiveTexture(33984 + unit);
         GL33.glBindTexture(3553, this.textures[unit]);
         if (this.textures[unit] != 0) {
            GL33.glTexParameteri(3553, 33084, this.textureBaseLevels[unit]);
            GL33.glTexParameteri(3553, 33085, this.textureMaxLevels[unit]);
         }

         GL33.glBindSampler(unit, this.samplers[unit]);
      }

      GL33.glActiveTexture(this.activeTexture);
   }

   private static void setCapability(int capability, boolean enabled) {
      if (enabled) {
         GL33.glEnable(capability);
      } else {
         GL33.glDisable(capability);
      }
   }
}
