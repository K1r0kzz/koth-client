package dev.koth.combatengine.client.render.ui;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.gfx.EffectBatch;
import dev.koth.combatengine.client.gfx.IndexedTextureEffectBatch;
import dev.koth.combatengine.client.gfx.QuadBatch;
import dev.koth.combatengine.client.gfx.buffer.Buffer;
import dev.koth.combatengine.client.gfx.buffer.BufferInfo;
import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.command.RenderPass;
import dev.koth.combatengine.client.gfx.device.DeviceCapabilities;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.effect.BackdropPass;
import dev.koth.combatengine.client.gfx.effect.ComputeBackdropEffect;
import dev.koth.combatengine.client.gfx.effect.RenderPassBackdropEffect;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.render.BackdropMode;
import dev.koth.combatengine.client.render.NativeMemoryWrites;
import dev.koth.combatengine.client.render.batch.ImmediateColorBatch;
import dev.koth.combatengine.client.render.batch.MinecraftTextBatch;
import dev.koth.combatengine.client.render.batch.MultiTextureEffectBatch;
import dev.koth.combatengine.client.render.batch.OutlineTextBatch;
import dev.koth.combatengine.client.render.batch.RenderBatch;
import dev.koth.combatengine.client.render.bridge.GlTextureBridge;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderPass;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.texture.ItemTextureCache;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Queue;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.BakedGlyph;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.util.Window;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import org.joml.Vector4i;

public class UiRenderer {
   private static final int IMAGE_BATCH = 0;
   private static final int SCREEN_IMAGE_BATCH = 1;
   private static final int QUAD_BATCH = 2;
   private static final int IMMEDIATE_BATCH = 3;
   private static final int OUTLINE_TEXT_BATCH = 4;
   private static final int MINECRAFT_TEXT_BATCH = 5;
   private static final long CAMERA_BUFFER_BYTES = 64L;
   private static final float DEPTH_STEP = 1.0E-5F;
   private final RenderDevice device;
   private final Buffer cameraBuffer;
   private final BackdropPass backdrop;
   private final EffectBatch images;
   private final EffectBatch screenImages;
   private final OutlineTextBatch text;
   private final MinecraftTextBatch minecraftText;
   private final QuadBatch quads;
   private final ImmediateColorBatch immediate;
   private final ItemTextureCache items;
   private final RenderBatch[] batches;
   private final Deque<Vector4i> scissors = new ArrayDeque<>();
   private final Queue<Runnable> frameCalls = new ArrayDeque<>();
   private final Queue<Runnable> retainedCalls = new ArrayDeque<>();
   private CommandEncoder commands;
   private RenderPass pass;
   private Supplier<RenderPass> passFactory;
   private float depth = 1.0F;
   private boolean frameActive;
   private int lastBatch = -1;
   public TextureView backdropTexture;
   public TextureView halfResolutionBackdrop;
   public TextureView fullResolutionBackdrop;
   public static DeviceCapabilities NativeCapabilities;
   private int dumpFrames = 0;

   public UiRenderer(RenderDevice device) {
      NativeCapabilities = device.NativeCapabilities();
      this.device = device;
      this.cameraBuffer = device.createBuffer(BufferInfo.builder().usage(2).size(64L).dynamic(true).mapped(true).build());
      if (NativeCapabilities.computeShaders() && NativeCapabilities.storageImages()) {
         this.backdrop = new ComputeBackdropEffect(device, 4);
         System.out.println("[KOTHDEBUG] backdrop=compute");
      } else {
         Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
         this.backdrop = new RenderPassBackdropEffect(device, 4, framebuffer.textureWidth, framebuffer.textureHeight);
         System.out.println("[KOTHDEBUG] backdrop=renderpass");
      }

      this.images = (EffectBatch)(NativeCapabilities.sampledImageArrays()
         ? new MultiTextureEffectBatch(device, this.cameraBuffer, false, true, false)
         : new IndexedTextureEffectBatch(device, this.cameraBuffer, false, true, false));
      this.screenImages = (EffectBatch)(NativeCapabilities.sampledImageArrays()
         ? new MultiTextureEffectBatch(device, this.cameraBuffer, true, true, false)
         : new IndexedTextureEffectBatch(device, this.cameraBuffer, true, true, false));
      this.text = new OutlineTextBatch(device, this.cameraBuffer);
      this.minecraftText = new MinecraftTextBatch(device, this.cameraBuffer);
      this.quads = new QuadBatch(device, this.cameraBuffer);
      this.immediate = new ImmediateColorBatch(device, this.cameraBuffer);
      this.items = new ItemTextureCache(device);
      this.batches = new RenderBatch[]{this.images, this.screenImages, this.quads, this.immediate, this.text, this.minecraftText};
   }

   private float nextDepth() {
      this.depth = this.depth + (NativeCapabilities.reversedDepth() ? 1.0E-5F : -1.0E-5F);
      return this.depth;
   }

   private double clearDepth() {
      return NativeCapabilities.reversedDepth() ? 0.0 : 1.0;
   }

   private void enqueue(Runnable call) {
      (this.frameActive ? this.frameCalls : this.retainedCalls).add(call);
   }

   private void enqueueBatch(int batch, Runnable call) {
      this.enqueue(() -> {
         this.selectBatch(batch);
         call.run();
      });
   }

   private void selectBatch(int batch) {
      if (batch < this.lastBatch) {
         this.flushBatches(this.commands, this.pass);
      }

      this.lastBatch = batch;
   }

   public void flushBatches(CommandEncoder commands, RenderPass pass) {
      for (RenderBatch batch : this.batches) {
         batch.prepare(commands);
      }

      for (RenderBatch batch : this.batches) {
         batch.draw(commands, pass);
      }

      this.lastBatch = -1;
   }

   private void reserveImage(EffectBatch batch) {
      if (batch.isFull()) {
         this.flushBatches(this.commands, this.pass);
      }
   }

   public void drawImage(TextureView image, float x, float y, float width, float height, float radius, float opacity) {
      this.enqueueBatch(0, () -> {
         this.reserveImage(this.images);
         this.images.draw(image, x, y, width, height, radius, opacity, -1, false, 0.0F, 0.0F, 1.0F, 1.0F, this.nextDepth());
      });
   }

   public void drawImage(TextureView image, float x, float y, float width, float height, float radius, float opacity, float u0, float v0, float u1, float v1) {
      this.enqueueBatch(0, () -> {
         this.reserveImage(this.images);
         this.images.draw(image, x, y, width, height, radius, opacity, -1, false, u0, v0, u1, v1, this.nextDepth());
      });
   }

   public void drawMaskedImage(TextureView image, float x, float y, float width, float height, float radius, float opacity, int color) {
      this.enqueueBatch(0, () -> {
         this.reserveImage(this.images);
         this.images.draw(image, x, y, width, height, radius, opacity, color, true, 0.0F, 0.0F, 1.0F, 1.0F, this.nextDepth());
      });
   }

   public void drawBackdrop(TextureView image, float x, float y, float width, float height, float radius, float opacity) {
      this.drawBackdrop(image, x, y, width, height, radius, opacity, false);
   }

   public void drawBackdrop(TextureView image, float x, float y, float width, float height, float radius, float opacity, boolean mask) {
      this.drawBackdrop(image, x, y, width, height, radius, opacity, mask, 0);
   }

   public void drawBackdrop(TextureView image, float x, float y, float width, float height, float radius, float opacity, boolean mask, int color) {
      this.enqueueBatch(1, () -> {
         this.reserveImage(this.screenImages);
         this.screenImages.draw(image, x, y, width, height, radius, opacity, color, mask, 0.0F, 0.0F, 1.0F, 1.0F, this.nextDepth());
      });
   }

   public float drawText(FontAsset font, CharSequence value, float x, float y, float size, int argb) {
      this.enqueueBatch(4, () -> this.text.draw(font.ordinal(), value, x, y, size, argb, this.nextDepth()));
      return this.text.advanceX(font.ordinal(), value, x, size);
   }

   public float drawTextWithShadow(FontAsset font, CharSequence value, float x, float y, float size, int argb) {
      int shadow = textShadowColor(argb);
      this.enqueueBatch(4, () -> this.text.draw(font.ordinal(), value, x + 0.75F, y + 0.75F, size, shadow, this.nextDepth()));
      this.enqueueBatch(4, () -> this.text.draw(font.ordinal(), value, x, y, size, argb, this.nextDepth()));
      return this.text.advanceX(font.ordinal(), value, x, size);
   }

   private static int textShadowColor(int argb) {
      return UiRenderMath.textShadowColor(argb);
   }

   public float measureText(FontAsset font, CharSequence value, float size) {
      return this.text.measureText(font.ordinal(), value, size);
   }

   public float measureFontHeight(FontAsset font, float size) {
      return this.text.fontHeight(font.ordinal(), size);
   }

   public float measureFontHeight(int font, float size) {
      return this.text.fontHeight(font, size);
   }

   public float drawMinecraftText(CharSequence value, float x, float y, float size, int argb) {
      BakedGlyph[] glyphs = this.minecraftText.bake(value);
      this.enqueueBatch(5, () -> this.minecraftText.draw(glyphs, x, y, size, argb, this.nextDepth()));
      return x + this.minecraftText.measure(glyphs, size);
   }

   public float measureMinecraftText(CharSequence value, float size) {
      return this.minecraftText.measure(this.minecraftText.bake(value), size);
   }

   public float measureMinecraftFontHeight(float size) {
      return this.minecraftText.fontHeight(size);
   }

   public void drawPixelAlignedRect(float x, float y, float width, float height, float radius, int argb, float borderWidth, int borderColor) {
      float left = snapPixel(x);
      float top = snapPixel(y);
      float right = snapPixel(x + width);
      float bottom = snapPixel(y + height);
      this.drawRoundedRect(left, top, right - left, bottom - top, radius, argb, borderWidth, borderColor);
   }

   public static float snapPixel(float coordinate) {
      return (float)(Math.round(coordinate * 2.0) / 2.0);
   }

   public void drawRoundedRect(float x, float y, float width, float height, float radius, int argb) {
      this.enqueueBatch(
         2, () -> this.quads.addRectangle(x, y, width, height, radius, radius, radius, radius, argb, argb, argb, argb, 0.0F, 0, this.nextDepth())
      );
   }

   public void drawRoundedRect(float x, float y, float width, float height, float topLeft, float topRight, float bottomLeft, float bottomRight, int argb) {
      this.enqueueBatch(
         2, () -> this.quads.addRectangle(x, y, width, height, topLeft, topRight, bottomLeft, bottomRight, argb, argb, argb, argb, 0.0F, 0, this.nextDepth())
      );
   }

   public void drawGradientRect(
      float x,
      float y,
      float width,
      float height,
      float topLeftRadius,
      float topRightRadius,
      float bottomLeftRadius,
      float bottomRightRadius,
      int topLeftColor,
      int topRightColor,
      int bottomLeftColor,
      int bottomRightColor
   ) {
      this.enqueueBatch(
         2,
         () -> this.quads
            .addRectangle(
               x,
               y,
               width,
               height,
               topLeftRadius,
               topRightRadius,
               bottomLeftRadius,
               bottomRightRadius,
               topLeftColor,
               topRightColor,
               bottomLeftColor,
               bottomRightColor,
               0.0F,
               0,
               this.nextDepth()
            )
      );
   }

   public void drawRoundedRect(
      float x,
      float y,
      float width,
      float height,
      float topLeft,
      float topRight,
      float bottomLeft,
      float bottomRight,
      int argb,
      float borderWidth,
      int borderColor
   ) {
      this.enqueueBatch(
         2,
         () -> this.quads
            .addRectangle(x, y, width, height, topLeft, topRight, bottomLeft, bottomRight, argb, argb, argb, argb, borderWidth, borderColor, this.nextDepth())
      );
   }

   public void drawRoundedRect(float x, float y, float width, float height, float radius, int argb, float borderWidth, int borderColor) {
      this.enqueueBatch(
         2,
         () -> this.quads.addRectangle(x, y, width, height, radius, radius, radius, radius, argb, argb, argb, argb, borderWidth, borderColor, this.nextDepth())
      );
   }

   public void drawQuadraticStroke(float startX, float startY, float controlX, float controlY, float endX, float endY, float width, int argb) {
      this.enqueueBatch(3, () -> this.immediate.quadraticStroke(startX, startY, controlX, controlY, endX, endY, width, 0.45F, 0.125F, argb, this.nextDepth()));
   }

   public void drawShadow(float x, float y, float width, float height, float radius, float sigma, int argb) {
      this.enqueueBatch(2, () -> this.quads.addShadow(x, y, width, height, radius, sigma, argb, this.nextDepth()));
   }

   public void drawHueStrip(float x, float y, float width, float height, float opacity) {
      this.enqueueBatch(2, () -> this.quads.addHueGradient(x, y, width, height, opacity, this.nextDepth()));
   }

   public void drawHueStrip(float x, float y, float width, float height, float radius, float opacity) {
      this.enqueueBatch(2, () -> this.quads.addHueGradient(x, y, width, height, radius, opacity, this.nextDepth()));
   }

   public void drawSaturationBrightness(float x, float y, float width, float height, float hue, float opacity) {
      this.enqueueBatch(2, () -> this.quads.addSaturationBrightnessGradient(x, y, width, height, hue, opacity, this.nextDepth()));
   }

   public void drawSaturationBrightness(float x, float y, float width, float height, float radius, float hue, float opacity) {
      this.enqueueBatch(2, () -> this.quads.addSaturationBrightnessGradient(x, y, width, height, radius, hue, opacity, this.nextDepth()));
   }

   public void drawAlphaStrip(float x, float y, float width, float height, float red, float green, float blue, float opacity) {
      this.enqueueBatch(2, () -> this.quads.addAlphaGradient(x, y, width, height, red, green, blue, opacity, this.nextDepth()));
   }

   public void drawAlphaStrip(float x, float y, float width, float height, float radius, float red, float green, float blue, float opacity) {
      this.enqueueBatch(2, () -> this.quads.addAlphaGradient(x, y, width, height, radius, red, green, blue, opacity, this.nextDepth()));
   }

   public void pushScissor(float x, float y, float width, float height) {
      this.enqueue(() -> {
         this.flushBatches(this.commands, this.pass);
         Vector4i rectangle = scissorPixels(x, y, width, height);
         if (!this.scissors.isEmpty()) {
            rectangle = intersectScissors(this.scissors.peek(), rectangle);
         }

         this.scissors.push(rectangle);
         this.pass.setScissor(rectangle.x, rectangle.y, rectangle.z, rectangle.w);
      });
   }

   public void popScissor() {
      this.enqueue(() -> {
         this.flushBatches(this.commands, this.pass);
         if (!this.scissors.isEmpty()) {
            this.scissors.pop();
         }

         if (!this.scissors.isEmpty()) {
            Vector4i rectangle = this.scissors.peek();
            this.pass.setScissor(rectangle.x, rectangle.y, rectangle.z, rectangle.w);
         } else {
            Window window = MinecraftClient.getInstance().getWindow();
            this.pass.setScissor(0, 0, window.getFramebufferWidth(), window.getFramebufferHeight());
         }
      });
   }

   private static Vector4i scissorPixels(float x, float y, float width, float height) {
      return UiRenderMath.scissorPixels(x, y, width, height);
   }

   private static Vector4i intersectScissors(Vector4i first, Vector4i second) {
      return UiRenderMath.intersectScissors(first, second);
   }

   public void flush() {
      this.enqueue(() -> this.flushBatches(this.commands, this.pass));
   }

   public void beginFrame() {
      if (!KothCombatClient.externalRendererActive) {
         this.resetFrame(KothCombatClient.commandEncoder);
         Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
         this.passFactory = () -> this.commands
            .beginExternalRenderPass(
               () -> new MinecraftRenderPass(
                  framebuffer.getColorAttachmentView(), OptionalInt.empty(), framebuffer.getDepthAttachmentView(), OptionalDouble.of(this.clearDepth())
               )
            );
         this.frameActive = true;
      }
   }

   public void beginFrame(CommandEncoder commands, TextureView color, TextureView depth, OptionalInt clearColor) {
      this.resetFrame(commands);
      this.passFactory = () -> {
         RenderPass created = commands.beginRenderPass(color, clearColor, depth, OptionalDouble.of(this.clearDepth()));
         this.device.setViewportToTexture(created, color);
         return created;
      };
      this.frameActive = true;
   }

   public void updateBackdrop(CommandEncoder commands) {
      this.updateBackdrop(commands, BackdropMode.FULL);
   }

   public void updateBackdrop() {
      if (!KothCombatClient.externalRendererActive) {
         this.updateBackdrop(KothCombatClient.commandEncoder);
      }
   }

   public void updateBackdrop(CommandEncoder commands, BackdropMode mode) {
      Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
      float scale = Math.min(framebuffer.textureWidth / 1920.0F, framebuffer.textureHeight / 1080.0F);
      TextureView source = GlTextureBridge.importColor(this.device, framebuffer.getColorAttachmentView());
      BackdropPass.BackdropTextures result = this.backdrop.render(commands, source, source.yFlipped, scale, mode);
      if (this.dumpFrames > 0 && --this.dumpFrames == 0) {
         DebugTextureDump.dump(source, "source");
         DebugTextureDump.dump(result.halfResolution(), "half");
         DebugTextureDump.dump(result.fullResolution(), "full");
      }

      this.halfResolutionBackdrop = result.halfResolution();
      this.fullResolutionBackdrop = result.fullResolution();
      this.backdropTexture = result.fullResolution();
   }

   private void resetFrame(CommandEncoder commands) {
      this.commands = commands;
      this.depth = NativeCapabilities.reversedDepth() ? 0.0F : 1.0F;
      this.lastBatch = -1;
      NativeMemoryWrites.putMatrix4f(this.cameraBuffer.mappedAddress(), GuiProjection.create(this.device));
      this.scissors.clear();

      for (RenderBatch batch : this.batches) {
         batch.reset();
      }

      for (RenderBatch batch : this.batches) {
         batch.prepare(commands);
      }
   }

   public void clearFrameQueues() {
      this.frameCalls.clear();
      this.retainedCalls.clear();
   }

   public void endFrame() {
      if (this.frameActive) {
         this.pass = this.passFactory.get();
         this.passFactory = null;

         while (!this.frameCalls.isEmpty()) {
            this.frameCalls.poll().run();
         }

         while (!this.retainedCalls.isEmpty()) {
            this.retainedCalls.poll().run();
         }

         this.flushBatches(this.commands, this.pass);
         this.pass.end();
         this.pass = null;
         this.frameActive = false;
      }
   }

   public void drawItem(ItemStack item, LivingEntity entity, int seed, float x, float y, float size, float opacity) {
      if (item != null && !item.isEmpty() && entity != null) {
         ItemTextureCache.Entry entry = this.items.request(item, entity, seed);
         if (entry != null) {
            this.drawImage(entry.texture(), x, y, size, size, 0.0F, opacity, entry.uLeft(), entry.vTop(), entry.uRight(), entry.vBottom());
         }
      }
   }

   public void renderPendingItems() {
      this.items.flush();
   }

   public void destroy() {
      for (RenderBatch batch : this.batches) {
         batch.destroy();
      }

      this.backdrop.close();
      this.device.release(this.cameraBuffer);
   }
}
