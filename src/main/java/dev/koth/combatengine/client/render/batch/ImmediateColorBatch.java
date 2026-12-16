package dev.koth.combatengine.client.render.batch;

import dev.koth.combatengine.client.gfx.buffer.Buffer;
import dev.koth.combatengine.client.gfx.buffer.BufferAccess;
import dev.koth.combatengine.client.gfx.buffer.BufferInfo;
import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.command.RenderPass;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipeline;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipelineInfo;
import dev.koth.combatengine.client.gfx.vertex.VertexFormat;
import dev.koth.combatengine.client.render.ImmediatePoint;
import dev.koth.combatengine.client.render.NativeMemoryWrites;
import java.util.ArrayList;
import java.util.List;

public final class ImmediateColorBatch implements RenderBatch {
   private static final int VERTEX_BYTES = 20;
   private final RenderDevice device;
   private final Buffer cameraUniforms;
   private final GraphicsPipeline pipeline;
   private Buffer vertices;
   private int capacity = 4096;
   private int submittedVertices;
   private int pendingVertices;

   public ImmediateColorBatch(RenderDevice device, Buffer cameraUniforms) {
      this.device = device;
      this.cameraUniforms = cameraUniforms;
      GraphicsPipelineInfo info = new GraphicsPipelineInfo(device, "shaders/immediate/position_color.wgsl")
         .vertexAttribute(0, VertexFormat.Float4)
         .vertexAttribute(1, VertexFormat.Int)
         .vertexStepMode(VertexFormat.VertexStepMode.VERTEX);
      info.topology = GraphicsPipelineInfo.PrimitiveTopology.TRIANGLE_LIST;
      info.cullEnabled = false;
      info.blendEnabled = true;
      this.pipeline = device.createGraphicsPipeline(info);
      this.vertices = device.createBuffer(BufferInfo.builder().usage(1).size(this.capacity * 20L).dynamic(true).mapped(true).build());
   }

   public void quadraticStroke(
      float startX, float startY, float controlX, float controlY, float endX, float endY, float width, float feather, float tolerance, int color, float depth
   ) {
      List<ImmediatePoint> points = new ArrayList<>(32);
      ImmediatePoint start = new ImmediatePoint(startX, startY);
      ImmediatePoint control = new ImmediatePoint(controlX, controlY);
      ImmediatePoint end = new ImmediatePoint(endX, endY);
      points.add(start);
      flattenQuadratic(start, control, end, Math.max(0.001F, tolerance), 0, points);
      float radius = width * 0.5F;
      float fringe = Math.max(0.35F, feather);
      int transparentColor = color & 16777215;

      for (int index = 1; index < points.size(); index++) {
         this.segment(points.get(index - 1), points.get(index), radius, fringe, color, transparentColor, depth);
      }

      int segments = Math.max(12, Math.min(32, (int)Math.ceil(Math.PI * Math.sqrt(Math.max(1.0F, radius / Math.max(tolerance, 0.01F))))));

      for (ImmediatePoint point : points) {
         this.roundJoin(point, radius, fringe, segments, color, transparentColor, depth);
      }
   }

   private static void flattenQuadratic(
      ImmediatePoint start, ImmediatePoint control, ImmediatePoint end, float tolerance, int recursionDepth, List<ImmediatePoint> points
   ) {
      float dx = end.x() - start.x();
      float dy = end.y() - start.y();
      float length = (float)Math.sqrt(dx * dx + dy * dy);
      float deviation = length < 1.0E-5F
         ? distance(control, start)
         : Math.abs(dy * control.x() - dx * control.y() + end.x() * start.y() - end.y() * start.x()) / length;
      if (!(deviation <= tolerance) && recursionDepth < 12) {
         ImmediatePoint leftControl = midpoint(start, control);
         ImmediatePoint rightControl = midpoint(control, end);
         ImmediatePoint split = midpoint(leftControl, rightControl);
         flattenQuadratic(start, leftControl, split, tolerance, recursionDepth + 1, points);
         flattenQuadratic(split, rightControl, end, tolerance, recursionDepth + 1, points);
      } else {
         points.add(end);
      }
   }

   private void segment(ImmediatePoint start, ImmediatePoint end, float radius, float fringe, int color, int transparentColor, float depth) {
      float dx = end.x() - start.x();
      float dy = end.y() - start.y();
      float length = (float)Math.sqrt(dx * dx + dy * dy);
      if (!(length < 1.0E-5F)) {
         float normalX = -dy / length;
         float normalY = dx / length;
         ImmediatePoint startLeft = new ImmediatePoint(start.x() + normalX * radius, start.y() + normalY * radius);
         ImmediatePoint startRight = new ImmediatePoint(start.x() - normalX * radius, start.y() - normalY * radius);
         ImmediatePoint endLeft = new ImmediatePoint(end.x() + normalX * radius, end.y() + normalY * radius);
         ImmediatePoint endRight = new ImmediatePoint(end.x() - normalX * radius, end.y() - normalY * radius);
         this.quad(startLeft, startRight, endLeft, endRight, color, color, depth);
         ImmediatePoint outerStartLeft = new ImmediatePoint(start.x() + normalX * (radius + fringe), start.y() + normalY * (radius + fringe));
         ImmediatePoint outerEndLeft = new ImmediatePoint(end.x() + normalX * (radius + fringe), end.y() + normalY * (radius + fringe));
         this.quad(outerStartLeft, startLeft, outerEndLeft, endLeft, transparentColor, color, depth);
         ImmediatePoint outerStartRight = new ImmediatePoint(start.x() - normalX * (radius + fringe), start.y() - normalY * (radius + fringe));
         ImmediatePoint outerEndRight = new ImmediatePoint(end.x() - normalX * (radius + fringe), end.y() - normalY * (radius + fringe));
         this.quad(startRight, outerStartRight, endRight, outerEndRight, color, transparentColor, depth);
      }
   }

   private void roundJoin(ImmediatePoint center, float radius, float fringe, int segments, int color, int transparentColor, float depth) {
      for (int index = 0; index < segments; index++) {
         double angle = (Math.PI * 2) * index / segments;
         double nextAngle = (Math.PI * 2) * (index + 1) / segments;
         ImmediatePoint inner = pointOnCircle(center, radius, angle);
         ImmediatePoint nextInner = pointOnCircle(center, radius, nextAngle);
         this.triangle(center, inner, nextInner, color, color, color, depth);
         ImmediatePoint outer = pointOnCircle(center, radius + fringe, angle);
         ImmediatePoint nextOuter = pointOnCircle(center, radius + fringe, nextAngle);
         this.quad(inner, outer, nextInner, nextOuter, color, transparentColor, depth);
      }
   }

   private void quad(ImmediatePoint a, ImmediatePoint b, ImmediatePoint c, ImmediatePoint d, int firstColor, int secondColor, float depth) {
      this.triangle(a, b, c, firstColor, secondColor, firstColor, depth);
      this.triangle(c, b, d, firstColor, secondColor, secondColor, depth);
   }

   private void triangle(ImmediatePoint a, ImmediatePoint b, ImmediatePoint c, int colorA, int colorB, int colorC, float depth) {
      this.vertex(a, colorA, depth);
      this.vertex(b, colorB, depth);
      this.vertex(c, colorC, depth);
   }

   private void vertex(ImmediatePoint point, int color, float depth) {
      this.ensureCapacity(1);
      long address = this.vertices.mappedAddress() + (this.submittedVertices + this.pendingVertices) * 20L;
      NativeMemoryWrites.putFloat4(address, point.x(), point.y(), depth, 1.0F);
      NativeMemoryWrites.putInt(address + 16L, color);
      this.pendingVertices++;
   }

   private void ensureCapacity(int additionalVertices) {
      if (this.submittedVertices + this.pendingVertices + additionalVertices > this.capacity) {
         while (this.submittedVertices + this.pendingVertices + additionalVertices > this.capacity) {
            this.capacity *= 2;
         }

         this.vertices = this.device.reallocateMappedBuffer(this.vertices, this.capacity * 20L, (this.submittedVertices + this.pendingVertices) * 20L);
      }
   }

   @Override
   public void prepare(CommandEncoder commands) {
      if (this.pendingVertices > 0) {
         commands.transitionBuffer(this.vertices.wholeSlice(), 1, BufferAccess.VERTEX_READ);
      }
   }

   @Override
   public void reset() {
      this.submittedVertices = 0;
      this.pendingVertices = 0;
   }

   @Override
   public void draw(CommandEncoder commands, RenderPass pass) {
      if (this.pendingVertices != 0) {
         pass.setPipeline(this.pipeline);
         pass.setVertexBuffer(this.vertices.slice(this.submittedVertices * 20L, this.pendingVertices * 20L));
         pass.setBuffer(0, this.cameraUniforms.wholeSlice());
         pass.draw(this.pendingVertices, 1, 0);
         this.submittedVertices = this.submittedVertices + this.pendingVertices;
         this.pendingVertices = 0;
      }
   }

   @Override
   public void destroy() {
      this.pipeline.destroy();
      this.device.release(this.vertices);
   }

   private static ImmediatePoint midpoint(ImmediatePoint first, ImmediatePoint second) {
      return new ImmediatePoint((first.x() + second.x()) * 0.5F, (first.y() + second.y()) * 0.5F);
   }

   private static float distance(ImmediatePoint first, ImmediatePoint second) {
      float dx = first.x() - second.x();
      float dy = first.y() - second.y();
      return (float)Math.sqrt(dx * dx + dy * dy);
   }

   private static ImmediatePoint pointOnCircle(ImmediatePoint center, float radius, double angle) {
      return new ImmediatePoint(center.x() + (float)Math.cos(angle) * radius, center.y() + (float)Math.sin(angle) * radius);
   }
}
