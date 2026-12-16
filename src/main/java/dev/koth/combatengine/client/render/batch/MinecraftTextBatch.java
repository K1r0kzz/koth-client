package dev.koth.combatengine.client.render.batch;

import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.koth.combatengine.client.gfx.buffer.Buffer;
import dev.koth.combatengine.client.gfx.buffer.BufferAccess;
import dev.koth.combatengine.client.gfx.buffer.BufferInfo;
import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.command.RenderPass;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipeline;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipelineInfo;
import dev.koth.combatengine.client.gfx.sampler.Sampler;
import dev.koth.combatengine.client.gfx.sampler.SamplerInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.gfx.vertex.VertexFormat;
import dev.koth.combatengine.client.render.NativeMemoryWrites;
import dev.koth.combatengine.client.render.bridge.GlTextureBridge;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.BakedGlyph;
import net.minecraft.client.font.BakedGlyphImpl;
import net.minecraft.client.font.GlyphProvider;
import net.minecraft.text.StyleSpriteSource;

public class MinecraftTextBatch implements RenderBatch {
   private static final int STRIDE = 44;
   private static final int VERTEX_USAGE = 1;
   private static final int VERTEX_STAGE = 1;
   private static final String SHADER = "shaders/wgsl/mc_text.wgsl";
   private final RenderDevice device;
   private final Buffer cameraUniforms;
   private final GraphicsPipeline pipeline;
   private final Sampler sampler;
   private Buffer instances;
   private int capacity = 1024;
   private int firstInstance;
   private int pendingCount;
   private int firstTextureRun;
   private final List<TextureView> textureRuns = new ArrayList<>();
   private final IntList runStarts = new IntArrayList();
   private TextureView currentTexture;
   private final Map<GpuTextureView, TextureView> importedTextures = new HashMap<>();
   private static Field FONTS_FIELD;
   private static Field GLYPH_MIN_X;
   private static Field GLYPH_MIN_Y;
   private static Field GLYPH_MAX_X;
   private static Field GLYPH_MAX_Y;
   private static Field GLYPH_MIN_U;
   private static Field GLYPH_MIN_V;
   private static Field GLYPH_MAX_U;
   private static Field GLYPH_MAX_V;
   private static Field GLYPH_TEXTURE_VIEW;

   public MinecraftTextBatch(RenderDevice device, Buffer cameraUniforms) {
      this.device = device;
      this.cameraUniforms = cameraUniforms;
      GraphicsPipelineInfo info = new GraphicsPipelineInfo(device, "shaders/wgsl/mc_text.wgsl")
         .vertexAttribute(0, VertexFormat.Float4)
         .vertexAttribute(1, VertexFormat.Float4)
         .vertexAttribute(2, VertexFormat.Int2)
         .vertexAttribute(3, VertexFormat.Float);
      this.pipeline = device.createGraphicsPipeline(info);
      this.instances = device.createBuffer(BufferInfo.builder().usage(1).size(44L * this.capacity).dynamic(true).mapped(true).build());
      this.sampler = device.createSampler(SamplerInfo.builder().filter(SamplerInfo.Filter.NEAREST).build());
   }

   private static Field getField(Class<?> cls, String name) throws Exception {
      Field f = cls.getDeclaredField(name);
      f.setAccessible(true);
      return f;
   }

   private static float glyphField(Field f, BakedGlyphImpl g) {
      try {
         return f.getFloat(g);
      } catch (Exception var3) {
         return 0.0F;
      }
   }

   private static GlyphProvider getFonts() {
      try {
         Field f = MinecraftClient.getInstance().textRenderer.getClass().getDeclaredField("fonts");
         f.setAccessible(true);
         Object fontsObj = f.get(MinecraftClient.getInstance().textRenderer);
         Method m = fontsObj.getClass().getMethod("getGlyphs", StyleSpriteSource.class);
         return (GlyphProvider)m.invoke(fontsObj, StyleSpriteSource.DEFAULT);
      } catch (Exception var3) {
         throw new RuntimeException("Cannot access textRenderer.fonts", var3);
      }
   }

   public BakedGlyph[] bake(CharSequence text) {
      GlyphProvider provider = getFonts();
      BakedGlyph[] glyphs = new BakedGlyph[text.length()];

      for (int index = 0; index < text.length(); index++) {
         char character = text.charAt(index);
         if (character != '\n') {
            glyphs[index] = provider.get(character);
         }
      }

      return glyphs;
   }

   public float draw(BakedGlyph[] glyphs, float x, float y, float size, int color, float depth) {
      float scale = size / 8.0F;
      float lineStart = x;

      for (BakedGlyph glyph : glyphs) {
         if (glyph == null) {
            x = lineStart;
            y += this.fontHeight(size);
         } else {
            if (glyph instanceof BakedGlyphImpl drawable) {
               this.addGlyph(drawable, x, y, scale, color, depth);
            }

            x += glyph.getMetrics().getAdvance() * scale;
         }
      }

      return x;
   }

   public float measure(BakedGlyph[] glyphs, float size) {
      float scale = size / 8.0F;
      float lineWidth = 0.0F;
      float maximum = 0.0F;

      for (BakedGlyph glyph : glyphs) {
         if (glyph == null) {
            maximum = Math.max(maximum, lineWidth);
            lineWidth = 0.0F;
         } else {
            lineWidth += glyph.getMetrics().getAdvance() * scale;
         }
      }

      return Math.max(maximum, lineWidth);
   }

   public float fontHeight(float size) {
      Objects.requireNonNull(MinecraftClient.getInstance().textRenderer);
      return size * 9.0F / 8.0F;
   }

   private void addGlyph(BakedGlyphImpl glyph, float x, float y, float scale, int color, float depth) {
      if (this.firstInstance + this.pendingCount >= this.capacity) {
         this.grow();
      }

      GpuTextureView gpuTex = null;

      try {
         gpuTex = (GpuTextureView)GLYPH_TEXTURE_VIEW.get(glyph);
      } catch (Exception var20) {
      }

      TextureView texture = gpuTex != null ? this.importedTextures.computeIfAbsent(gpuTex, source -> GlTextureBridge.importColor(this.device, source)) : null;
      if (texture != this.currentTexture) {
         this.currentTexture = texture;
         if (texture != null) {
            this.textureRuns.add(texture);
         }

         this.runStarts.add(this.firstInstance + this.pendingCount);
      }

      int monochrome = gpuTex != null && gpuTex.texture().getFormat() == TextureFormat.RED8 ? 1 : 0;
      long address = this.instances.mappedAddress() + (this.firstInstance + this.pendingCount) * 44L;
      float minX = glyphField(GLYPH_MIN_X, glyph);
      float minY = glyphField(GLYPH_MIN_Y, glyph);
      float maxX = glyphField(GLYPH_MAX_X, glyph);
      float maxY = glyphField(GLYPH_MAX_Y, glyph);
      float minU = glyphField(GLYPH_MIN_U, glyph);
      float minV = glyphField(GLYPH_MIN_V, glyph);
      float maxU = glyphField(GLYPH_MAX_U, glyph);
      float maxV = glyphField(GLYPH_MAX_V, glyph);
      NativeMemoryWrites.putFloat4(address, x + minX * scale, y + minY * scale, (maxX - minX) * scale, (maxY - minY) * scale);
      NativeMemoryWrites.putFloat4(address + 16L, minU, minV, maxU, maxV);
      NativeMemoryWrites.putInt2(address + 32L, color, monochrome);
      NativeMemoryWrites.putFloat(address + 40L, depth);
      this.pendingCount++;
   }

   private void grow() {
      this.capacity *= 2;
      this.instances = this.device.reallocateMappedBuffer(this.instances, 44L * this.capacity, (this.firstInstance + this.pendingCount) * 44L);
   }

   @Override
   public void prepare(CommandEncoder commands) {
      commands.transitionBuffer(this.instances.wholeSlice(), 1, BufferAccess.VERTEX_READ);
   }

   @Override
   public void reset() {
      this.firstInstance = 0;
      this.pendingCount = 0;
      this.firstTextureRun = 0;
      this.currentTexture = null;
      this.textureRuns.clear();
      this.runStarts.clear();
      this.importedTextures.clear();
   }

   @Override
   public void draw(CommandEncoder commands, RenderPass pass) {
      if (this.pendingCount != 0) {
         int start = this.firstInstance;
         int end = this.firstInstance + this.pendingCount;
         pass.setPipeline(this.pipeline);
         pass.setBuffer(0, this.cameraUniforms.wholeSlice());
         pass.setSampler(2, this.sampler);
         int totalRuns = this.textureRuns.size();

         int run;
         for (run = this.firstTextureRun; run < totalRuns && this.runStarts.getInt(run) < end; run++) {
            int runStart = this.runStarts.getInt(run);
            int runEnd = run + 1 < totalRuns ? this.runStarts.getInt(run + 1) : end;
            int from = Math.max(runStart, start);
            int to = Math.min(runEnd, end);
            if (to > from) {
               pass.setVertexBuffer(this.instances.slice(from * 44L, (to - from) * 44L));
               pass.setTexture(1, this.textureRuns.get(run));
               pass.draw(4, to - from, 0);
            }

            if (run + 1 >= totalRuns || this.runStarts.getInt(run + 1) > end) {
               break;
            }
         }

         this.firstTextureRun = run;
         this.firstInstance = end;
         this.pendingCount = 0;
      }
   }

   @Override
   public void destroy() {
      this.pipeline.destroy();
      this.device.release(this.instances);
      this.device.release(this.sampler);
   }

   static {
      try {
         FONTS_FIELD = MinecraftClient.class.getDeclaredField("textRenderer");
      } catch (Exception var2) {
      }

      try {
         Class<?> cls = BakedGlyphImpl.class;
         GLYPH_MIN_X = getField(cls, "minX");
         GLYPH_MIN_Y = getField(cls, "minY");
         GLYPH_MAX_X = getField(cls, "maxX");
         GLYPH_MAX_Y = getField(cls, "maxY");
         GLYPH_MIN_U = getField(cls, "minU");
         GLYPH_MIN_V = getField(cls, "minV");
         GLYPH_MAX_U = getField(cls, "maxU");
         GLYPH_MAX_V = getField(cls, "maxV");
         GLYPH_TEXTURE_VIEW = getField(cls, "textureView");
      } catch (Exception var1) {
      }
   }
}
