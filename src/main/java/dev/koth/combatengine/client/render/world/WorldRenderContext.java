package dev.koth.combatengine.client.render.world;

import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.gfx.EffectBatch;
import dev.koth.combatengine.client.gfx.IndexedTextureEffectBatch;
import dev.koth.combatengine.client.gfx.buffer.Buffer;
import dev.koth.combatengine.client.gfx.buffer.BufferInfo;
import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.command.RenderPass;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.texture.Texture;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.gui.ClientScreen;
import dev.koth.combatengine.client.render.NativeMemoryWrites;
import dev.koth.combatengine.client.render.batch.MultiTextureEffectBatch;
import dev.koth.combatengine.client.render.bridge.GlTextureBridge;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.render.ui.GuiDimensions;
import dev.koth.combatengine.client.render.ui.GuiProjection;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public final class WorldRenderContext {
   private static final int UNIFORM_USAGE = 2;
   private static final long CAMERA_UNIFORM_BYTES = 160L;
   private static final long COMPOSITION_UNIFORM_BYTES = 64L;
   private static final int COLOR_TEXTURE_USAGE = 9;
   public Vec3d cameraPosition = Vec3d.ZERO;
   public Matrix4f viewProjectionMatrix;
   private final DepthTestedWorldGeometry depthTestedGeometry;
   private final OverlayWorldGeometry overlayGeometry;
   private final RenderDevice device;
   private final Buffer cameraUniforms;
   private final Buffer compositionUniforms;
   private final EffectBatch worldComposite;
   private final EffectBatch backgroundComposite;
   private Texture worldColorTexture;
   private GpuTextureView minecraftColorSource;
   private TextureView minecraftColorView;

   public WorldRenderContext(RenderDevice device) {
      this.device = device;
      this.cameraUniforms = device.createBuffer(BufferInfo.builder().usage(2).size(160L).mapped(true).dynamic(true).build());
      this.depthTestedGeometry = new DepthTestedWorldGeometry(device, this.cameraUniforms);
      this.overlayGeometry = new OverlayWorldGeometry(device, this.cameraUniforms);
      this.compositionUniforms = device.createBuffer(BufferInfo.builder().usage(2).size(64L).dynamic(true).mapped(true).build());
      this.worldComposite = (EffectBatch)(device.NativeCapabilities().sampledImageArrays()
         ? new MultiTextureEffectBatch(device, this.compositionUniforms, false, false, true)
         : new IndexedTextureEffectBatch(device, this.compositionUniforms, false, false, true));
      this.backgroundComposite = (EffectBatch)(device.NativeCapabilities().sampledImageArrays()
         ? new MultiTextureEffectBatch(device, this.compositionUniforms, true, false, false)
         : new IndexedTextureEffectBatch(device, this.compositionUniforms, true, false, false));
      this.allocateWorldColor();
   }

   private void allocateWorldColor() {
      Framebuffer framebuffer = MinecraftRenderState.getFramebuffer(MinecraftClient.getInstance());
      this.worldColorTexture = this.device
         .createTexture(
            TextureInfo.builder()
               .width(framebuffer.textureWidth)
               .height(framebuffer.textureHeight)
               .format(TextureInfo.TextureFormat.BGRA8Unorm)
               .usage(9)
               .build()
         );
      this.worldColorTexture.views[0].yFlipped = GlTextureBridge.isYFlipped();
   }

   public void setMatrices(Matrix4f view, Matrix4f projection) {
      Camera camera = MinecraftRenderState.getCamera(MinecraftClient.getInstance());
      this.cameraPosition = camera.getCameraPos();
      this.viewProjectionMatrix = new Matrix4f(projection).mul(view);
      long address = this.cameraUniforms.mappedAddress();
      NativeMemoryWrites.putMatrix4f(address, view);
      NativeMemoryWrites.putMatrix4f(address + 64L, projection);
      NativeMemoryWrites.putFloat3(address + 128L, (float)this.cameraPosition.x, (float)this.cameraPosition.y, (float)this.cameraPosition.z);
      Framebuffer framebuffer = MinecraftRenderState.getFramebuffer(MinecraftClient.getInstance());
      NativeMemoryWrites.putFloat2(address + 144L, framebuffer.textureWidth, framebuffer.textureHeight);
   }

   public void beginFrame() {
      Framebuffer framebuffer = MinecraftRenderState.getFramebuffer(MinecraftClient.getInstance());
      if (this.worldColorTexture.width != framebuffer.textureWidth || this.worldColorTexture.height != framebuffer.textureHeight) {
         this.device.release(this.worldColorTexture);
         this.allocateWorldColor();
      }

      long address = this.compositionUniforms.mappedAddress();
      Matrix4f projection = GlTextureBridge.isYFlipped()
         ? new Matrix4f().ortho(0.0F, GuiDimensions.width(), 0.0F, GuiDimensions.height(), -1000.0F, 1000.0F, this.device.isVulkan())
         : GuiProjection.create(this.device);
      NativeMemoryWrites.putMatrix4f(address, projection);
      this.depthTestedGeometry.beginFrame();
      this.overlayGeometry.beginFrame();
      this.worldComposite.reset();
      this.backgroundComposite.reset();
   }

   public void flush() {
      this.depthTestedGeometry.renderTo(this.worldColorTexture.views[0]);
      this.overlayGeometry.renderTo(this.worldColorTexture.views[0]);
      CommandEncoder commands = KothCombatClient.commandEncoder;
      if (!(MinecraftRenderState.getScreen() instanceof ClientScreen)) {
         KothCombatClient.uiRenderer.updateBackdrop(commands);
      }

      commands.transitionTexture(this.worldColorTexture.views[0], 2, TextureInfo.TextureAccess.SAMPLED, TextureInfo.TextureLayout.SHADER_READ_ONLY);
      this.worldComposite.draw(this.worldColorTexture.views[0], 0.0F, 0.0F, GuiDimensions.width(), GuiDimensions.height(), 0.0F, 1.0F, 0.0F);
      if (!KothCombatClient.externalRendererActive) {
         this.beginTarget(commands, this.mainColorTexture(), OptionalInt.empty());
      }
   }

   public void beginTarget(CommandEncoder commands, TextureView target, OptionalInt clearColor) {
      this.worldComposite.prepare(commands);
      commands.transitionTexture(target, 2, TextureInfo.TextureAccess.COLOR_ATTACHMENT, TextureInfo.TextureLayout.COLOR_ATTACHMENT);
      RenderPass pass = commands.beginRenderPass(target, clearColor, null, OptionalDouble.empty());
      this.device.setViewportToTexture(pass, target);
      this.worldComposite.draw(commands, pass);
      pass.end();
   }

   public void compositeToTarget(CommandEncoder commands, TextureView target, TextureView source) {
      commands.transitionTexture(source, 2, TextureInfo.TextureAccess.SAMPLED, TextureInfo.TextureLayout.SHADER_READ_ONLY);
      this.backgroundComposite.draw(source, 0.0F, 0.0F, GuiDimensions.width(), GuiDimensions.height(), 0.0F, 1.0F, 0, GlTextureBridge.isYFlipped(), 0.0F);
      this.backgroundComposite.prepare(commands);
      this.worldComposite.prepare(commands);
      commands.transitionTexture(target, 2, TextureInfo.TextureAccess.COLOR_ATTACHMENT, TextureInfo.TextureLayout.COLOR_ATTACHMENT);
      RenderPass pass = commands.beginRenderPass(target, OptionalInt.of(-16777216), null, OptionalDouble.empty());
      this.device.setViewportToTexture(pass, target);
      this.backgroundComposite.draw(commands, pass);
      this.worldComposite.draw(commands, pass);
      pass.end();
   }

   public TextureView mainColorTexture() {
      GpuTextureView source = MinecraftRenderState.getFramebuffer(MinecraftClient.getInstance()).getColorAttachmentView();
      if (source != this.minecraftColorSource) {
         this.minecraftColorSource = source;
         this.minecraftColorView = GlTextureBridge.importColor(this.device, source);
      }

      return this.minecraftColorView;
   }

   public void destroy() {
      this.worldComposite.destroy();
      this.backgroundComposite.destroy();
      this.depthTestedGeometry.destroy();
      this.overlayGeometry.destroy();
   }

   public DepthTestedWorldGeometry getDepthTestedGeometry() {
      return this.depthTestedGeometry;
   }

   public OverlayWorldGeometry getOverlayGeometry() {
      return this.overlayGeometry;
   }
}
