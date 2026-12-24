package dev.koth.visuals.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.blaze3d.vertex.VertexFormatElement.Type;
import com.mojang.blaze3d.vertex.VertexFormatElement.Usage;

public final class VertexFormats {
   public static final VertexFormatElement POS_LOCAL = allocate(Type.FLOAT, Usage.GENERIC, 4);
   public static final VertexFormatElement UV_SIZE = allocate(Type.FLOAT, Usage.GENERIC, 4);
   public static final VertexFormatElement RADII = allocate(Type.FLOAT, Usage.GENERIC, 4);
   public static final VertexFormatElement PARAMS = allocate(Type.FLOAT, Usage.GENERIC, 4);
   public static final VertexFormatElement CLIP = allocate(Type.FLOAT, Usage.GENERIC, 4);
   public static final VertexFormatElement EXTRA = allocate(Type.FLOAT, Usage.GENERIC, 4);
   public static final VertexFormatElement SECOND_COLOR = allocate(Type.UBYTE, Usage.COLOR, 4);
   public static final VertexFormat UI = VertexFormat.builder()
      .add("PosLocal", POS_LOCAL)
      .add("UvSize", UV_SIZE)
      .add("Radii", RADII)
      .add("Params", PARAMS)
      .add("Clip", CLIP)
      .add("Extra", EXTRA)
      .add("Color", VertexFormatElement.COLOR)
      .add("Color2", SECOND_COLOR)
      .build();
   public static final int VERTEX_SIZE = UI.getVertexSize();
   public static final int QUAD_SIZE = VERTEX_SIZE * 4;
   public static final VertexFormat AMBIENCE = VertexFormat.builder()
      .add("Center", POS_LOCAL)
      .add("Shape", UV_SIZE)
      .add("Orient", RADII)
      .add("Color", VertexFormatElement.COLOR)
      .add("Color2", SECOND_COLOR)
      .build();
   public static final int AMBIENCE_VERTEX_SIZE = AMBIENCE.getVertexSize();
   public static final int OFF_POS_LOCAL = 0;
   public static final int OFF_UV_SIZE = 16;
   public static final int OFF_RADII = 32;
   public static final int OFF_PARAMS = 48;
   public static final int OFF_CLIP = 64;
   public static final int OFF_EXTRA = 80;
   public static final int OFF_COLOR = 96;
   public static final int OFF_SECOND_COLOR = 100;

   private VertexFormats() {
   }

   private static VertexFormatElement allocate(Type type, Usage usage, int count) {
      for (int i = 31; i > 6; i--) {
         if (VertexFormatElement.byId(i) == null) {
            return VertexFormatElement.register(i, 0, type, usage, count);
         }
      }

      throw new IllegalStateException("KOTH: no free vertex format element ids left");
   }

   static {
      if (VERTEX_SIZE != 104) {
         throw new IllegalStateException("Unexpected KOTH vertex size " + VERTEX_SIZE);
      } else if (AMBIENCE_VERTEX_SIZE != 56) {
         throw new IllegalStateException("Unexpected KOTH ambience vertex size " + AMBIENCE_VERTEX_SIZE);
      }
   }
}
