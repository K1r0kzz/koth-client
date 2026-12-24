package dev.koth.visuals.render.fullbright;

import dev.koth.visuals.KothBase;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LanternBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.client.util.math.Vector2f;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.joml.Vector3fc;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class LampAssets {
   public static final int CLASSIC = 0;
   public static final int MODERN = 1;
   public static final int WALL = 2;
   public static final int LANTERN = 3;
   public static final int BODY = 0;
   public static final int GLASS = 255;
   public static final int LIT_TEXTURE = 64;
   public static final int GLOW_TEXTURE = 128;
   public static final int VERTEX_BYTES = 28;
   @Nullable
   private static List<LampAssets.LampModel> pack;
   private static ByteBuffer packVertices;
   private static ByteBuffer packIndices;
   private static int packVertexCount;
   private static boolean failed;
   @Nullable
   private static Object lanternSource;
   @Nullable
   private static LampAssets.LampModel lantern;
   @Nullable
   private static LampAssets.LampModel chain;
   private static int meshVersion;
   @Nullable
   private static LampAssets.MeshData lanternMesh;
   @Nullable
   private static LampAssets.MeshData lanternBuffers;

   private LampAssets() {
   }

   public static List<LampAssets.LampModel> pack() {
      if (pack == null && !failed) {
         try {
            load();
         } catch (RuntimeException | IOException iOException) {
            failed = true;
            pack = List.of();
            KothBase.LOGGER.error("KOTH fullbright: the lamps could not be loaded", iOException);
         }
      }

      return pack == null ? List.of() : pack;
   }

   public static List<LampAssets.LampModel> family(int familyIndex) {
      ArrayList<dev.koth.visuals.render.fullbright.LampAssets.LampModel> lampModels = new ArrayList<>();

      for (LampAssets.LampModel lampModel : pack()) {
         if (lampModel.family == familyIndex) {
            lampModels.add(lampModel);
         }
      }

      return lampModels;
   }

   @Nullable
   public static LampAssets.LampModel byName(String text) {
      for (LampAssets.LampModel lampModel : pack()) {
         if (lampModel.name.equals(text)) {
            return lampModel;
         }
      }

      return null;
   }

   private static void load() throws IOException {
      try (InputStream resourceAsStream = LampAssets.class.getResourceAsStream("/assets/kothgfx/fullbright/lamps.bin")) {
         if (resourceAsStream == null) {
            throw new IOException("fullbright/lamps.bin is missing");
         }

         byte[] allBytes = resourceAsStream.readAllBytes();
         ByteBuffer order = ByteBuffer.wrap(allBytes).order(ByteOrder.LITTLE_ENDIAN);
         if (order.get() != 80 || order.get() != 88 || order.get() != 76 || order.get() != 77) {
            throw new IOException("fullbright/lamps.bin is not a lamp file");
         }

         int version = order.getShort() & '\uffff';
         int lampCount = order.getShort() & '\uffff';
         if (version != 1) {
            throw new IOException("fullbright/lamps.bin version " + version);
         }

         ArrayList<dev.koth.visuals.render.fullbright.LampAssets.LampModel> lampModels = new ArrayList<>();
         ArrayList<ByteBuffer> slices = new ArrayList<>();
         ArrayList<ByteBuffer> byteBuffers = new ArrayList<>();
         int baseVertex = 0;
         int firstIndex = 0;

         for (int i = 0; i < lampCount; i++) {
            byte[] bytes = new byte[order.get() & 255];
            order.get(bytes);
            int family = order.get() & 255;
            int partCount = order.get() & 255;
            float[] bounds = new float[6];

            for (int k = 0; k < 6; k++) {
               bounds[k] = order.getFloat();
            }

            ArrayList<dev.koth.visuals.render.fullbright.LampAssets.LampBounds> lampAssetsList = new ArrayList<>();

            for (int j = 0; j < partCount; j++) {
               lampAssetsList.add(new LampAssets.LampBounds(order.getFloat(), order.getFloat(), order.getFloat(), order.getFloat()));
            }

            int quadCount = order.getInt();
            int indexCount = order.getInt();
            LampAssets.LampModel lampModel = new LampAssets.LampModel(i, new String(bytes, StandardCharsets.UTF_8), family, bounds, lampAssetsList);
            lampModel.baseVertex = baseVertex;
            lampModel.firstIndex = firstIndex;
            lampModel.indexCount = indexCount;
            ByteBuffer slice = order.slice(order.position(), quadCount * 28);
            order.position(order.position() + quadCount * 28);
            ByteBuffer byteBuffer = order.slice(order.position(), indexCount * 4);
            order.position(order.position() + indexCount * 4);
            slices.add(slice);
            byteBuffers.add(byteBuffer);
            baseVertex += quadCount;
            firstIndex += indexCount;
            lampModels.add(lampModel);
         }

         packVertices = MemoryUtil.memAlloc(baseVertex * 28).order(ByteOrder.LITTLE_ENDIAN);
         packIndices = MemoryUtil.memAlloc(firstIndex * 4).order(ByteOrder.LITTLE_ENDIAN);

         for (int index = 0; index < lampModels.size(); index++) {
            packVertices.put(slices.get(index));
            packIndices.put(byteBuffers.get(index));
         }

         packVertices.flip();
         packIndices.flip();
         packVertexCount = baseVertex;
         pack = Collections.unmodifiableList(lampModels);
         KothBase.LOGGER.info("KOTH fullbright: {} lamps, {} vertices", lampModels.size(), baseVertex);
      }
   }

   @Nullable
   public static LampAssets.LampModel lantern() {
      refreshLantern();
      return lantern;
   }

   @Nullable
   public static LampAssets.LampModel chain() {
      refreshLantern();
      return chain;
   }

   public static int meshVersion() {
      refreshLantern();
      return meshVersion;
   }

   private static BlockState hangingLantern() {
      return Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, true);
   }

   private static void refreshLantern() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.getBakedModelManager() != null) {
         BlockStateModel model;
         try {
            model = client.getBakedModelManager().getBlockModels().getModel(hangingLantern());
         } catch (RuntimeException exception) {
            return;
         }

         if (model != lanternSource) {
            lanternSource = model;
            meshVersion++;
            lanternMesh = null;
         }
      }
   }

   @Nullable
   public static LampAssets.MeshData mesh() {
      List list = pack();
      if (list.isEmpty()) {
         return null;
      } else {
         refreshLantern();
         if (lanternMesh != null) {
            return lanternMesh;
         } else {
            List items = quads(hangingLantern());
            List quads = quads(Blocks.IRON_CHAIN.getDefaultState());
            int itemsCount = (items.size() + quads.size()) * 4;
            int meshItemsCount = (items.size() + quads.size()) * 6;
            ByteBuffer order = MemoryUtil.memAlloc((packVertexCount + itemsCount) * 28).order(ByteOrder.LITTLE_ENDIAN);
            ByteBuffer byteBuffer = MemoryUtil.memAlloc(packIndices.remaining() + meshItemsCount * 4).order(ByteOrder.LITTLE_ENDIAN);
            order.put(packVertices.duplicate());
            byteBuffer.put(packIndices.duplicate());
            int baseVertex = packVertexCount;
            int firstIndex = packIndices.remaining() / 4;
            LampAssets.LampModel lampModel = null;
            LampAssets.LampModel meshChain = null;
            if (!items.isEmpty()) {
               float[] bounds = bounds(items, 1.0F);
               lampModel = new LampAssets.LampModel(list.size(), "lantern", 3, bounds, List.of(new LampAssets.LampBounds(0.0F, bounds[1] + 0.24F, 0.0F, 0.2F)));
               lampModel.baseVertex = baseVertex;
               lampModel.firstIndex = firstIndex;
               lampModel.indexCount = items.size() * 6;
               putQuads(order, byteBuffer, items, 1.0F, true);
               baseVertex += items.size() * 4;
               firstIndex += items.size() * 6;
            }

            if (!quads.isEmpty()) {
               meshChain = new LampAssets.LampModel(list.size() + 1, "chain", 3, bounds(quads, 1.0F), List.of());
               meshChain.baseVertex = baseVertex;
               meshChain.firstIndex = firstIndex;
               meshChain.indexCount = quads.size() * 6;
               putQuads(order, byteBuffer, quads, 1.0F, false);
            }

            order.flip();
            byteBuffer.flip();
            lantern = lampModel;
            chain = meshChain;
            if (lanternBuffers != null) {
               MemoryUtil.memFree(lanternBuffers.vertices());
               MemoryUtil.memFree(lanternBuffers.indices());
            }

            lanternMesh = new LampAssets.MeshData(order, byteBuffer, meshVersion);
            lanternBuffers = lanternMesh;
            return lanternMesh;
         }
      }
   }

   private static List<float[]> quads(BlockState hangingLantern) {
      ArrayList<float[]> quads = new ArrayList<>();

      try {
         BlockStateModel model = MinecraftClient.getInstance().getBakedModelManager().getBlockModels().getModel(hangingLantern);

         for (BlockModelPart part : model.getParts(Random.create(42L))) {
            for (Direction side : Direction.values()) {
               for (BakedQuad bakedQuad : part.getQuads(side)) {
                  quads.add(quad(bakedQuad));
               }
            }

            for (BakedQuad quad : part.getQuads(null)) {
               quads.add(quad(quad));
            }
         }
      } catch (RuntimeException exception) {
         KothBase.LOGGER.warn("KOTH fullbright: no model for {}", hangingLantern, exception);
      }

      return quads;
   }

   private static float[] quad(BakedQuad bakedQuad) {
      float[] quad = new float[23];

      for (int i = 0; i < 4; i++) {
         Vector3fc position = bakedQuad.getPosition(i);
         long texcoords = bakedQuad.getTexcoords(i);
         quad[i * 5] = position.x() - 0.5F;
         quad[i * 5 + 1] = position.y() - 1.0F;
         quad[i * 5 + 2] = position.z() - 0.5F;
         quad[i * 5 + 3] = Vector2f.getX(texcoords);
         quad[i * 5 + 4] = Vector2f.getY(texcoords);
      }

      float edge1X = quad[5] - quad[0];
      float edge1Y = quad[6] - quad[1];
      float edge1Z = quad[7] - quad[2];
      float edge2X = quad[10] - quad[0];
      float edge2Y = quad[11] - quad[1];
      float edge2Z = quad[12] - quad[2];
      float offsetX = edge1Y * edge2Z - edge1Z * edge2Y;
      float deltaDeltaValue = edge1Z * edge2X - edge1X * edge2Z;
      float offsetZ = edge1X * edge2Y - edge1Y * edge2X;
      float length = (float)Math.sqrt(offsetX * offsetX + deltaDeltaValue * deltaDeltaValue + offsetZ * offsetZ);
      if (length < 1.0E-6F) {
         Direction face = bakedQuad.face();
         offsetX = face.getOffsetX();
         deltaDeltaValue = face.getOffsetY();
         offsetZ = face.getOffsetZ();
         length = 1.0F;
      }

      quad[20] = offsetX / length;
      quad[21] = deltaDeltaValue / length;
      quad[22] = offsetZ / length;
      return quad;
   }

   private static float[] bounds(List<float[]> items, float scale) {
      float[] bounds = new float[]{Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};

      for (float[] quad : items) {
         for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 3; j++) {
               bounds[j] = Math.min(bounds[j], quad[i * 5 + j] * scale);
               bounds[j + 3] = Math.max(bounds[j + 3], quad[i * 5 + j] * scale);
            }
         }
      }

      return bounds;
   }

   private static void putQuads(ByteBuffer order, ByteBuffer byteBuffer, List<float[]> items, float scale, boolean enabled) {
      int base = 0;

      for (float[] quad : items) {
         for (int i = 0; i < 4; i++) {
            order.putFloat(quad[i * 5] * scale).putFloat(quad[i * 5 + 1] * scale).putFloat(quad[i * 5 + 2] * scale);
            order.putFloat(quad[i * 5 + 3]).putFloat(quad[i * 5 + 4]);
            order.put((byte)-1).put((byte)-1).put((byte)-1).put((byte)(enabled ? 128 : 64));
            order.put((byte)Math.round(quad[20] * 127.0F)).put((byte)Math.round(quad[21] * 127.0F)).put((byte)Math.round(quad[22] * 127.0F)).put((byte)0);
         }

         byteBuffer.putInt(base).putInt(base + 1).putInt(base + 2).putInt(base).putInt(base + 2).putInt(base + 3);
         base += 4;
      }
   }

   public record LampBounds(float x, float y, float z, float radius) {
   }

   public static final class LampModel {
      public final int index;
      public final String name;
      public final int family;
      public final float minX;
      public final float minY;
      public final float minZ;
      public final float maxX;
      public final float maxY;
      public final float maxZ;
      public final List<LampAssets.LampBounds> heads;
      int baseVertex;
      int firstIndex;
      int indexCount;

      LampModel(int index, String name, int family, float[] bounds, List<LampAssets.LampBounds> lampAssetsList) {
         this.index = index;
         this.name = name;
         this.family = family;
         this.minX = bounds[0];
         this.minY = bounds[1];
         this.minZ = bounds[2];
         this.maxX = bounds[3];
         this.maxY = bounds[4];
         this.maxZ = bounds[5];
         this.heads = List.copyOf(lampAssetsList);
      }

      public float height() {
         return this.maxY - this.minY;
      }

      public float reach() {
         return Math.max(Math.max(Math.abs(this.minX), Math.abs(this.maxX)), Math.max(Math.abs(this.minZ), Math.abs(this.maxZ)));
      }

      public boolean oneSided() {
         return this.maxZ > 0.45F && this.minZ > -0.45F;
      }
   }

   public record MeshData(ByteBuffer vertices, ByteBuffer indices, int version) {
   }
}
