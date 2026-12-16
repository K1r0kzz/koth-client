package dev.koth.combatengine.client.render.world;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.gfx.TriangleBatch;
import dev.koth.combatengine.client.gfx.buffer.Buffer;
import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.command.RenderPass;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.texture.Texture;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.particle.ParticleUv;
import dev.koth.combatengine.client.render.batch.BoxBatch;
import dev.koth.combatengine.client.render.batch.LineBatch;
import dev.koth.combatengine.client.render.batch.ParticleBatch;
import dev.koth.combatengine.client.render.batch.RenderBatch;
import dev.koth.combatengine.client.render.batch.TracerBatch;
import dev.koth.combatengine.client.render.batch.VoxelBatch;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;

public final class OverlayWorldGeometry extends WorldGeometry {
   private final RenderDevice device;
   private final BoxBatch boxes;
   private final TracerBatch tracers;
   private final LineBatch lines;
   private final TriangleBatch triangles;
   private final ParticleBatch particles;
   private final List<RenderBatch> batches = new ArrayList<>();
   private Texture overlayDepth;

   public OverlayWorldGeometry(RenderDevice device, Buffer cameraUniforms) {
      this.device = device;
      this.boxes = new BoxBatch(device, cameraUniforms);
      this.tracers = new TracerBatch(device, cameraUniforms);
      this.lines = new LineBatch(device, cameraUniforms);
      this.triangles = new TriangleBatch(device, cameraUniforms);
      this.particles = new ParticleBatch(device, cameraUniforms);
      VoxelBatch voxels = new VoxelBatch(device, cameraUniforms);
      this.batches.add(this.boxes);
      this.batches.add(this.tracers);
      this.batches.add(this.lines);
      this.batches.add(this.triangles);
      this.batches.add(this.particles);
      this.batches.add(voxels);
      KothCombatClient.ChunkController.setListener(voxels);
      this.allocateDepth();
   }

   private void allocateDepth() {
      Framebuffer framebuffer = MinecraftRenderState.getFramebuffer(MinecraftClient.getInstance());
      this.overlayDepth = this.device
         .createTexture(
            TextureInfo.builder().width(framebuffer.textureWidth).height(framebuffer.textureHeight).format(this.device.depthFormat()).usage(8).build()
         );
   }

   @Override
   public void beginFrame() {
      Framebuffer framebuffer = MinecraftRenderState.getFramebuffer(MinecraftClient.getInstance());
      if (this.overlayDepth.width != framebuffer.textureWidth || this.overlayDepth.height != framebuffer.textureHeight) {
         this.device.release(this.overlayDepth);
         this.allocateDepth();
      }

      this.batches.forEach(RenderBatch::reset);
   }

   public void renderTo(TextureView colorTarget) {
      CommandEncoder commands = KothCombatClient.commandEncoder;
      this.batches.forEach(batch -> batch.prepare(commands));
      commands.transitionTexture(colorTarget, 2, TextureInfo.TextureAccess.COLOR_ATTACHMENT, TextureInfo.TextureLayout.COLOR_ATTACHMENT);
      commands.transitionTexture(this.overlayDepth.views[0], 8, TextureInfo.TextureAccess.DEPTH_ATTACHMENT, TextureInfo.TextureLayout.DEPTH_ATTACHMENT);
      double clearDepth = UiRenderer.NativeCapabilities.reversedDepth() ? 0.0 : 1.0;
      RenderPass pass = commands.beginRenderPass(colorTarget, OptionalInt.empty(), this.overlayDepth.views[0], OptionalDouble.of(clearDepth));
      this.device.setViewportToTexture(pass, colorTarget);
      this.batches.forEach(batch -> batch.draw(commands, pass));
      pass.end();
   }

   @Override
   public void destroy() {
      this.batches.forEach(RenderBatch::destroy);
      this.device.release(this.overlayDepth);
   }

   @Override
   public void drawBox(double x, double y, double z, double width, double height, double depth, int color) {
      this.boxes.add(x, y, z, width, height, depth, color);
   }

   @Override
   public void drawTracer(double x, double y, double z, int color) {
      this.tracers.add(x, y, z, color, KothCombatClient.worldRenderer.cameraPosition);
   }

   @Override
   public void drawLine(double x1, double y1, double z1, double x2, double y2, double z2, int color) {
      this.lines.add(x1, y1, z1, x2, y2, z2, color, KothCombatClient.worldRenderer.cameraPosition);
   }

   @Override
   public void drawTriangle(
      double x1, double y1, double z1, int color1, double x2, double y2, double z2, int color2, double x3, double y3, double z3, int color3
   ) {
      this.triangles.addTriangle(KothCombatClient.worldRenderer.cameraPosition, x1, y1, z1, color1, x2, y2, z2, color2, x3, y3, z3, color3);
   }

   @Override
   public void drawParticle(double x, double y, double z, float size, int color, ParticleUv uv, float rotation) {
      this.particles.add(x, y, z, size, color, uv, rotation, KothCombatClient.worldRenderer.cameraPosition);
   }
}
