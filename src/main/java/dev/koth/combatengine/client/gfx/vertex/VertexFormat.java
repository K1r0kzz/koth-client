package dev.koth.combatengine.client.gfx.vertex;

public enum VertexFormat {
   Float(1, 4, VertexFormat.VertexScalarKind.Float),
   Float2(2, 8, VertexFormat.VertexScalarKind.Float),
   Float3(3, 12, VertexFormat.VertexScalarKind.Float),
   Float4(4, 16, VertexFormat.VertexScalarKind.Float),
   Int(1, 4, VertexFormat.VertexScalarKind.Int),
   Int2(2, 8, VertexFormat.VertexScalarKind.Int),
   Int3(3, 12, VertexFormat.VertexScalarKind.Int),
   Int4(4, 16, VertexFormat.VertexScalarKind.Int),
   Mat2(4, 16, VertexFormat.VertexScalarKind.Float),
   Mat3(9, 36, VertexFormat.VertexScalarKind.Float),
   Mat4(16, 64, VertexFormat.VertexScalarKind.Float);

   public final int components;
   public final int bytes;
   public final VertexFormat.VertexScalarKind kind;

   private VertexFormat(int components, int bytes, VertexFormat.VertexScalarKind kind) {
      this.components = components;
      this.bytes = bytes;
      this.kind = kind;
   }

   public record VertexAttribute(int location, VertexFormat format, int offset) {
   }

   public static enum VertexScalarKind {
      Float,
      Int;
   }

   public static enum VertexStepMode {
      VERTEX,
      INSTANCE;
   }
}
