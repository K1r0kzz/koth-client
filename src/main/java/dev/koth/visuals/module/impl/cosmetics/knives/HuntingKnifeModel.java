package dev.koth.visuals.module.impl.cosmetics.knives;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;

final class HuntingKnifeModel {
   static final int HANDLE = 0;
   static final int LOCK = 1;
   static final int BLADE = 2;
   static final int STEEL = 0;
   static final int WOOD = 1;
   static final int DARK = 2;
   final HuntingKnifeModel.ModelChunk[] parts;

   private HuntingKnifeModel(HuntingKnifeModel.ModelChunk[] parts) {
      this.parts = parts;
   }

   static HuntingKnifeModel read(InputStream resourceAsStream) throws IOException {
      HuntingKnifeModel huntingKnifeModel;
      try (DataInputStream dataInputStream = new DataInputStream(new GZIPInputStream(resourceAsStream, 65536))) {
         byte[] magic = new byte[4];
         dataInputStream.readFully(magic);
         if (magic[0] != 72 || magic[1] != 75 || magic[2] != 77 || magic[3] != 49) {
            throw new IOException("not a hunting knife model");
         }

         HuntingKnifeModel.ModelChunk[] parts = new HuntingKnifeModel.ModelChunk[dataInputStream.readInt()];

         for (int i = 0; i < parts.length; i++) {
            String utf = dataInputStream.readUTF();
            int vertexCount = dataInputStream.readInt();
            float[] positions = floats(dataInputStream, vertexCount * 3);
            float[] normals = floats(dataInputStream, vertexCount * 3);
            float[] uvs = floats(dataInputStream, vertexCount * 2);
            float[] metalWeights = new float[vertexCount];

            for (int j = 0; j < vertexCount; j++) {
               metalWeights[j] = dataInputStream.readUnsignedByte() / 255.0F;
            }

            byte[] zones = new byte[vertexCount];
            dataInputStream.readFully(zones);
            int[] quads = new int[dataInputStream.readInt() * 4];

            for (int k = 0; k < quads.length; k++) {
               quads[k] = dataInputStream.readInt();
            }

            parts[i] = new HuntingKnifeModel.ModelChunk(utf, positions, normals, uvs, metalWeights, zones, quads);
         }

         huntingKnifeModel = new HuntingKnifeModel(parts);
      }

      return huntingKnifeModel;
   }

   private static float[] floats(DataInputStream dataInputStream, int count) throws IOException {
      float[] floats = new float[count];

      for (int i = 0; i < count; i++) {
         floats[i] = dataInputStream.readFloat();
      }

      return floats;
   }

   static final class ModelChunk {
      final String name;
      final float[] pos;
      final float[] nor;
      final float[] uv;
      final float[] metal;
      final byte[] zone;
      final int[] quads;

      ModelChunk(String name, float[] pos, float[] nor, float[] uv, float[] metal, byte[] zone, int[] quads) {
         this.name = name;
         this.pos = pos;
         this.nor = nor;
         this.uv = uv;
         this.metal = metal;
         this.zone = zone;
         this.quads = quads;
      }

      int vertices() {
         return this.metal.length;
      }
   }
}
